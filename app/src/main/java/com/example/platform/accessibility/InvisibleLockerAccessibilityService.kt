package com.example.platform.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.example.InvisibleLockerApplication
import com.example.core.model.EnforcementMode
import com.example.core.model.SessionStatus
import com.example.domain.model.LockSession
import com.example.feature.blocking.BlockingActivity
import com.example.platform.packages.AndroidInstalledAppRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * V3 Allowlist AccessibilityService that observes only TYPE_WINDOW_STATE_CHANGED
 * package/window transitions during active focus sessions.
 *
 * - Never collects typed text, passwords, messages, or screen content (`canRetrieveWindowContent=false`).
 * - During an active session, ONLY allows:
 *   1. Invisible Locker itself
 *   2. Always-allowed essentials: Default Caller/Dialer, Emergency, SystemUI (Quick Settings: Wi-Fi, Bluetooth, Data),
 *      Active Keyboards (IME), and (in Mode A) the active Home Launcher
 *   3. Connectivity panels inside Settings (Wi-Fi, Bluetooth, Mobile Data, Hotspot) & runtime permission grant dialogs
 *   4. Apps explicitly selected inside the active session's Allowlist
 * - ALL other apps, Android Settings, Package Installers, and Home/Role switchers are ALWAYS blocked until the timer ends.
 */
class InvisibleLockerAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var sessionJob: Job? = null

    @Volatile
    private var activeSessionsSnapshot: List<LockSession> = emptyList()

    @Volatile
    private var essentialPackagesModeASnapshot: Set<String> =
        AndroidInstalledAppRepository.ALWAYS_ALLOWED_ESSENTIAL_PACKAGES

    @Volatile
    private var essentialPackagesModeBSnapshot: Set<String> =
        AndroidInstalledAppRepository.ALWAYS_ALLOWED_ESSENTIAL_PACKAGES

    @Volatile
    private var vaultAppsByVaultIdSnapshot: Map<String, Set<String>> = emptyMap()

    @Volatile
    private var lastBlockedPackage: String? = null

    @Volatile
    private var lastBlockedLaunchMillis: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        _isRunning.value = true

        val app = applicationContext as? InvisibleLockerApplication ?: return
        refreshEssentialsCache(app)

        sessionJob?.cancel()
        sessionJob = serviceScope.launch {
            launch {
                app.container.vaultRepository.observeVaults().collect { vaults ->
                    vaultAppsByVaultIdSnapshot = vaults.associate { vault ->
                        vault.id to vault.apps.map { it.packageName }.toSet()
                    }
                }
            }
            app.container.sessionRepository.observeActiveOrPendingSessions().collect { sessions ->
                activeSessionsSnapshot = sessions
                refreshEssentialsCache(app)
                app.container.keepAliveController.syncKeepAlive(sessions)
            }
        }
        serviceScope.launch {
            app.container.sessionCoordinator.reconcileActiveSessions()
        }
    }

    private fun refreshEssentialsCache(app: InvisibleLockerApplication) {
        serviceScope.launch {
            essentialPackagesModeASnapshot =
                app.container.installedAppRepository.getDynamicEssentialPackages(includeThirdPartyLauncher = true)
            essentialPackagesModeBSnapshot =
                app.container.installedAppRepository.getDynamicEssentialPackages(includeThirdPartyLauncher = false)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return
        val cls = event.className?.toString()

        // 1. Invisible Locker itself is always allowed
        if (pkg == packageName) return

        val app = applicationContext as? InvisibleLockerApplication ?: return
        val now = app.container.clock.nowMillis()
        val runningSessions = activeSessionsSnapshot.filter { session ->
            session.status == SessionStatus.ACTIVE_LOCK &&
                (session.scheduledStartEpochMillis == null || now >= session.scheduledStartEpochMillis)
        }
        if (runningSessions.isEmpty()) return

        // Reconcile any expired active sessions before deciding to block
        val expiredSession = runningSessions.firstOrNull { now >= it.deadlineEpochMillis }
        if (expiredSession != null) {
            serviceScope.launch {
                app.container.sessionCoordinator.reconcileActiveSessions()
            }
        }

        val nonExpiredSessions = runningSessions.filter { now < it.deadlineEpochMillis }
        if (nonExpiredSessions.isEmpty()) return

        val primarySession = nonExpiredSessions.minByOrNull { it.deadlineEpochMillis } ?: nonExpiredSessions.first()
        val isModeBActive = nonExpiredSessions.any { it.enforcementMode == EnforcementMode.LAUNCHER_AND_ACCESSIBILITY }

        // 2. Always-allowed essentials (O(1) memory cache, zero IPC on main Accessibility thread)
        val essentials = if (isModeBActive) essentialPackagesModeBSnapshot else essentialPackagesModeASnapshot
        if (pkg in essentials) {
            return
        }

        // 3. Safe Wi-Fi / Bluetooth / Mobile Data Settings panels & runtime permission prompt dialogs
        val isSettingsOrInstaller = pkg in AndroidInstalledAppRepository.SETTINGS_AND_INSTALLER_PACKAGES
        if (isSettingsOrInstaller &&
            (AndroidInstalledAppRepository.isSafeConnectivitySettingsClass(cls) ||
                AndroidInstalledAppRepository.isSafeRuntimePermissionDialog(pkg, cls))
        ) {
            return
        }

        // 4. V3 Allowlist check: if NOT Settings/Installer and package is explicitly allowed in active session -> ALLOW
        if (!isSettingsOrInstaller) {
            val isAllowedInActiveSession = nonExpiredSessions.any { session ->
                session.appResults.any { it.packageName == pkg } ||
                    (session.appResults.isEmpty() && pkg in vaultAppsByVaultIdSnapshot[session.vaultId].orEmpty())
            }
            if (isAllowedInActiveSession) {
                return
            }
        }

        // 5. Everything else (any unselected app OR Settings / Package Installer / Role chooser) -> BLOCK!
        if (pkg == lastBlockedPackage && now - lastBlockedLaunchMillis < 700L) {
            return
        }
        lastBlockedPackage = pkg
        lastBlockedLaunchMillis = now

        val blockIntent = Intent(this, BlockingActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
            putExtra(BlockingActivity.EXTRA_PACKAGE_NAME, pkg)
            putExtra(BlockingActivity.EXTRA_SESSION_ID, primarySession.id)
            putExtra(BlockingActivity.EXTRA_REASON_SETTINGS_LOCK, isSettingsOrInstaller)
        }
        startActivity(blockIntent)
    }

    override fun onInterrupt() {
        // No transient state to tear down; active sessions remain persisted in Room.
    }

    override fun onUnbind(intent: Intent?): Boolean {
        _isRunning.value = false
        notifyIfSessionActiveOnDisconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        _isRunning.value = false
        sessionJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun notifyIfSessionActiveOnDisconnect() {
        val app = applicationContext as? InvisibleLockerApplication ?: return
        val hasActive = activeSessionsSnapshot.any { it.status == SessionStatus.ACTIVE_LOCK }
        if (hasActive) {
            app.container.notificationController.notifyRestorationAttentionRequired(
                vaultName = "App Guard Disabled",
                reason = "Accessibility Service stopped while a focus session is active. Re-enable Accessibility & set Battery -> Unrestricted.",
            )
        }
    }

    companion object {
        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()
    }
}
