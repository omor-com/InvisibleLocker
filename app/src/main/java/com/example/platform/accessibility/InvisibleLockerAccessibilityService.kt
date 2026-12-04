package com.example.platform.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.example.InvisibleLockerApplication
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
 * Minimal-capability AccessibilityService that observes only TYPE_WINDOW_STATE_CHANGED
 * package/window transitions during active focus sessions.
 *
 * - Never collects typed text, passwords, messages, or screen content (`canRetrieveWindowContent=false`).
 * - Always exempts SystemUI (Quick Settings: Wi-Fi, Bluetooth, Mobile Data), Default Dialer/Phone,
 *   Emergency calls, Keyboards, Active Launcher, and connectivity Settings panels.
 * - Guards Android Settings & Package Installer during active sessions (when enabled) so users
 *   cannot easily force-stop or uninstall Invisible Locker before the timer finishes.
 */
class InvisibleLockerAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var sessionJob: Job? = null
    private var prefsJob: Job? = null

    @Volatile
    private var activeSessionsSnapshot: List<LockSession> = emptyList()

    @Volatile
    private var blockSettingsDuringSession: Boolean = true

    @Volatile
    private var lastBlockedPackage: String? = null

    @Volatile
    private var lastBlockedLaunchMillis: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        _isRunning.value = true

        val app = applicationContext as? InvisibleLockerApplication ?: return
        sessionJob?.cancel()
        sessionJob = serviceScope.launch {
            app.container.sessionRepository.observeActiveOrPendingSessions().collect { sessions ->
                activeSessionsSnapshot = sessions
            }
        }
        prefsJob?.cancel()
        prefsJob = serviceScope.launch {
            app.container.preferencesRepository.preferences.collect { prefs ->
                blockSettingsDuringSession = prefs.blockSettingsDuringSession
            }
        }
        serviceScope.launch {
            app.container.sessionCoordinator.reconcileActiveSessions()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return
        val cls = event.className?.toString()

        // 1. Always allow Invisible Locker itself, SystemUI (Quick Settings: Wi-Fi/Bluetooth/Data),
        // Default Caller/Dialer, Emergency, Keyboards, and Active Launcher.
        if (pkg == packageName) return
        val app = applicationContext as? InvisibleLockerApplication ?: return
        if (app.container.installedAppRepository.isDefaultEssentialPackage(pkg)) {
            return
        }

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

        // 2. Check if foreground package is inside an active Vault session
        val matchedVaultSession = nonExpiredSessions.firstOrNull { session ->
            session.appResults.any { it.packageName == pkg }
        }

        // 3. Otherwise check Settings & Uninstaller guard during active sessions (exempting Wi-Fi/BT/Data panels)
        val isSettingsTamperTarget = matchedVaultSession == null &&
            blockSettingsDuringSession &&
            pkg in AndroidInstalledAppRepository.SETTINGS_AND_INSTALLER_PACKAGES &&
            !AndroidInstalledAppRepository.isSafeConnectivitySettingsClass(cls)

        val targetSession = matchedVaultSession ?: if (isSettingsTamperTarget) nonExpiredSessions.first() else null
        targetSession ?: return

        // Throttle duplicate launches for rapid window transitions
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
            putExtra(BlockingActivity.EXTRA_SESSION_ID, targetSession.id)
            putExtra(BlockingActivity.EXTRA_REASON_SETTINGS_LOCK, isSettingsTamperTarget)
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
        prefsJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun notifyIfSessionActiveOnDisconnect() {
        val app = applicationContext as? InvisibleLockerApplication ?: return
        val hasActive = activeSessionsSnapshot.any { it.status == SessionStatus.ACTIVE_LOCK }
        if (hasActive) {
            app.container.notificationController.notifyRestorationAttentionRequired(
                vaultName = "App Guard Disabled",
                reason = "Accessibility Service was disabled while a focus session is active. Re-enable it to resume app and Settings protection.",
            )
        }
    }

    companion object {
        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()
    }
}
