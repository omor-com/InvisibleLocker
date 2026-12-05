package com.example.feature

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.InvisibleLockerApplication
import com.example.core.datastore.UserPreferences
import com.example.core.model.AppLanguage
import com.example.core.model.CapabilityReport
import com.example.core.model.EnforcementMode
import com.example.core.model.IntegrityWarning
import com.example.core.model.LauncherMode
import com.example.core.model.SessionStatus
import com.example.core.model.ThemePreference
import com.example.core.time.TimerCalculator
import com.example.domain.model.InstalledAppInfo
import com.example.domain.model.LockSession
import com.example.domain.model.PermissionStatusRecord
import com.example.domain.model.VaultSummary
import com.example.platform.accessibility.InvisibleLockerAccessibilityService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LockerMainUiState(
    val preferences: UserPreferences = UserPreferences(),
    val preferencesLoaded: Boolean = false,
    val vaults: List<VaultSummary> = emptyList(),
    val sessions: List<LockSession> = emptyList(),
    val activeSessions: List<LockSession> = emptyList(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val permissionStatuses: List<PermissionStatusRecord> = emptyList(),
    val capabilityReport: CapabilityReport? = null,
    val integrityWarnings: List<IntegrityWarning> = emptyList(),
    val nowEpochMillis: Long = System.currentTimeMillis(),
    val isLoadingApps: Boolean = false,
    val bannerMessage: String? = null,
) {
    val protectedAppCount: Int
        get() = activeSessions
            .filter { it.status == SessionStatus.ACTIVE_LOCK }
            .sumOf { session ->
                session.appResults.count { it.suspendVerified && !it.restoreVerified }
                    .let { if (it > 0) it else session.appCount }
            }

    val needsAttentionSession: LockSession?
        get() = activeSessions.firstOrNull {
            it.status == SessionStatus.RECOVERING || it.status == SessionStatus.FAILED
        }

    val primaryActiveSession: LockSession?
        get() = activeSessions.firstOrNull { it.status == SessionStatus.ACTIVE_LOCK }

    val runningActiveSessions: List<LockSession>
        get() = activeSessions.filter {
            it.status == SessionStatus.ACTIVE_LOCK &&
                (it.scheduledStartEpochMillis == null || nowEpochMillis >= it.scheduledStartEpochMillis) &&
                nowEpochMillis < it.deadlineEpochMillis
        }

    val isFocusSessionRunning: Boolean
        get() = runningActiveSessions.isNotEmpty()

    /**
     * V3 Allowlist: packages explicitly permitted to run during active focus sessions.
     */
    val allowedPackageNamesInActiveSession: Set<String>
        get() {
            val vaultById = vaults.associateBy { it.id }
            return runningActiveSessions
                .flatMap { session ->
                    if (session.appResults.isNotEmpty()) {
                        session.appResults.map { it.packageName }
                    } else {
                        vaultById[session.vaultId]?.apps.orEmpty().map { it.packageName }
                    }
                }
                .toSet()
        }

    val shouldShowDailyDonateDialog: Boolean
        get() = preferencesLoaded &&
            preferences.onboardingCompleted &&
            (nowEpochMillis - preferences.lastDonatePromptEpochMillis) >= ONE_DAY_MILLIS

    companion object {
        const val ONE_DAY_MILLIS = 24L * 60L * 60L * 1000L
    }
}

class LockerViewModel(
    application: Application,
    private val container: AppContainer,
) : AndroidViewModel(application) {

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val _isLoadingApps = MutableStateFlow(false)
    private val _capabilityReport = MutableStateFlow(container.capabilityChecker.inspectCapabilities())
    private val _nowMillis = MutableStateFlow(container.clock.nowMillis())
    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    val uiState: StateFlow<LockerMainUiState> = combine(
        container.preferencesRepository.preferences,
        container.vaultRepository.observeVaults(),
        container.sessionRepository.observeAllSessions(),
        container.permissionStatusRepository.observePermissionStatuses(),
        _installedApps,
        _capabilityReport,
        _nowMillis,
        _isLoadingApps,
        _bannerMessage,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val prefs = values[0] as UserPreferences
        @Suppress("UNCHECKED_CAST")
        val vaults = values[1] as List<VaultSummary>
        @Suppress("UNCHECKED_CAST")
        val sessions = values[2] as List<LockSession>
        @Suppress("UNCHECKED_CAST")
        val permStatuses = values[3] as List<PermissionStatusRecord>
        @Suppress("UNCHECKED_CAST")
        val installed = values[4] as List<InstalledAppInfo>
        val capabilities = values[5] as CapabilityReport
        val now = values[6] as Long
        val loadingApps = values[7] as Boolean
        val banner = values[8] as String?

        val active = sessions.filter { it.status.isActiveOrPendingRestoration }
        val effectivePrefs = if (!prefs.onboardingCompleted && (vaults.isNotEmpty() || sessions.isNotEmpty())) {
            prefs.copy(onboardingCompleted = true, acknowledgedLimitations = true)
        } else {
            prefs
        }
        val warnings = computeIntegrityWarnings(capabilities, active, effectivePrefs)

        LockerMainUiState(
            preferences = effectivePrefs,
            preferencesLoaded = true,
            vaults = vaults,
            sessions = sessions,
            activeSessions = active,
            installedApps = installed,
            permissionStatuses = permStatuses,
            capabilityReport = capabilities,
            integrityWarnings = warnings,
            nowEpochMillis = now,
            isLoadingApps = loadingApps,
            bannerMessage = banner,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = LockerMainUiState(
            preferences = container.preferencesRepository.initialPreferencesSync(),
            preferencesLoaded = container.preferencesRepository.initialPreferencesSync().onboardingCompleted,
            capabilityReport = container.capabilityChecker.inspectCapabilities(),
        ),
    )

    init {
        refreshCapabilities()
        reconcileSessions()
        startClockTicker()
        observeAccessibilityChanges()
    }

    private fun observeAccessibilityChanges() {
        viewModelScope.launch {
            InvisibleLockerAccessibilityService.isRunning.collect {
                refreshCapabilities()
            }
        }
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (true) {
                val now = container.clock.nowMillis()
                _nowMillis.value = now
                val due = uiState.value.activeSessions.any {
                    it.status == SessionStatus.ACTIVE_LOCK && now >= it.deadlineEpochMillis
                }
                if (due) {
                    container.sessionCoordinator.reconcileActiveSessions()
                }
                delay(1000L)
            }
        }
    }

    fun refreshCapabilities() {
        val report = container.capabilityChecker.inspectCapabilities()
        _capabilityReport.value = report
        viewModelScope.launch {
            container.permissionStatusRepository.upsertPermissionStatuses(
                container.capabilityChecker.buildPermissionStatusRecords(),
            )
        }
    }

    fun reconcileSessions() {
        viewModelScope.launch {
            container.sessionCoordinator.reconcileActiveSessions()
            refreshCapabilities()
        }
    }

    fun loadInstalledApps() {
        viewModelScope.launch {
            _isLoadingApps.value = true
            try {
                val currentVaults = uiState.value.vaults
                _installedApps.value = container.installedAppRepository.getLaunchableApps(currentVaults)
            } finally {
                _isLoadingApps.value = false
            }
        }
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun showMessage(message: String) {
        _bannerMessage.value = message
    }

    fun markDonatePromptShown() {
        viewModelScope.launch {
            container.preferencesRepository.setLastDonatePromptEpochMillis(container.clock.nowMillis())
        }
    }

    fun completeOnboarding(mode: EnforcementMode, language: AppLanguage) {
        viewModelScope.launch {
            container.preferencesRepository.setLanguage(language)
            container.preferencesRepository.setPreferredEnforcementMode(mode)
            container.preferencesRepository.setLauncherMode(
                if (mode == EnforcementMode.LAUNCHER_AND_ACCESSIBILITY) {
                    LauncherMode.INVISIBLE_LAUNCHER
                } else {
                    LauncherMode.EXISTING_LAUNCHER
                },
            )
            container.preferencesRepository.setOnboardingCompleted(
                completed = true,
                acknowledgedLimitations = true,
            )
            loadInstalledApps()
        }
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch {
            container.preferencesRepository.setThemePreference(theme)
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            container.preferencesRepository.setLanguage(language)
        }
    }

    fun setLauncherMode(launcherMode: LauncherMode) {
        viewModelScope.launch {
            container.preferencesRepository.setLauncherMode(launcherMode)
            refreshCapabilities()
        }
    }

    fun setDefaultTimerMinutes(minutes: Int) {
        viewModelScope.launch {
            container.preferencesRepository.setDefaultTimerMinutes(minutes)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.preferencesRepository.setNotificationsEnabled(enabled)
            refreshCapabilities()
        }
    }

    fun createVault(name: String, onCreated: (String) -> Unit = {}) {
        viewModelScope.launch {
            val result = container.vaultRepository.createVault(name)
            result.onSuccess { vault ->
                _bannerMessage.value = "Focus profile \"${vault.name}\" created."
                onCreated(vault.id)
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Could not create focus profile."
            }
        }
    }

    fun renameVault(vaultId: String, newName: String) {
        viewModelScope.launch {
            val result = container.vaultRepository.renameVault(vaultId, newName)
            result.onSuccess {
                _bannerMessage.value = "Focus profile renamed."
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Could not rename focus profile."
            }
        }
    }

    fun deleteVault(vaultId: String) {
        viewModelScope.launch {
            val result = container.vaultRepository.deleteVault(vaultId)
            result.onSuccess {
                loadInstalledApps()
                _bannerMessage.value = "Focus profile deleted."
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Could not delete focus profile."
            }
        }
    }

    fun saveVaultAppSelection(
        vaultId: String,
        selectedPackages: List<Pair<String, String>>,
        onSaved: () -> Unit,
    ) {
        viewModelScope.launch {
            val result = container.vaultRepository.setVaultApps(vaultId, selectedPackages)
            result.onSuccess {
                loadInstalledApps()
                _bannerMessage.value = "Allowlist updated (${selectedPackages.size} app(s) allowed)."
                onSaved()
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Could not update allowed apps."
            }
        }
    }

    fun removeAppFromVault(vaultId: String, packageName: String) {
        viewModelScope.launch {
            val result = container.vaultRepository.removeAppFromVault(vaultId, packageName)
            result.onSuccess {
                loadInstalledApps()
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Cannot remove app while session is locked."
            }
        }
    }

    fun startLockSession(
        vaultId: String,
        durationMinutes: Int,
        mode: EnforcementMode,
        scheduledStartEpochMillis: Long? = null,
        onStarted: (String) -> Unit,
    ) {
        viewModelScope.launch {
            val result = container.sessionCoordinator.startSession(
                vaultId = vaultId,
                durationMinutes = durationMinutes,
                mode = mode,
                scheduledStartEpochMillis = scheduledStartEpochMillis,
            )
            result.onSuccess { session ->
                onStarted(session.id)
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Failed to start focus session."
            }
        }
    }

    fun retryRestoration(sessionId: String) {
        viewModelScope.launch {
            val result = container.sessionCoordinator.retryRestorationNow(sessionId)
            result.onSuccess { updated ->
                _bannerMessage.value = if (updated.status == SessionStatus.COMPLETED) {
                    "Session ended and all apps are unlocked."
                } else {
                    updated.errorSummary ?: "Restoration still incomplete."
                }
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Retry failed."
            }
        }
    }

    fun launchAllowedApp(packageName: String) {
        val snapshot = uiState.value
        if (snapshot.isFocusSessionRunning) {
            val isEssential = container.installedAppRepository.isDefaultEssentialPackage(packageName)
            val isAllowlisted = packageName in snapshot.allowedPackageNamesInActiveSession
            if (!isEssential && !isAllowlisted) {
                _bannerMessage.value = "Only allowed apps in your active session can be opened."
                return
            }
        }
        val launched = container.installedAppRepository.launchApp(packageName)
        if (!launched) {
            _bannerMessage.value = "Unable to launch selected app."
        }
    }

    fun buildDiagnosticReport(): String {
        val state = uiState.value
        val cap = state.capabilityReport ?: container.capabilityChecker.inspectCapabilities()
        return buildString {
            appendLine("=== Invisible Locker V3.1 Local Diagnostic Report ===")
            appendLine("Generated: ${TimerCalculator.formatDateTime(container.clock.nowMillis())}")
            appendLine("App Version: 3.1")
            appendLine("Android SDK: ${Build.VERSION.SDK_INT} (${Build.VERSION.RELEASE})")
            appendLine("Language: ${state.preferences.language.displayName}")
            appendLine("Launcher Mode: ${state.preferences.launcherMode.shortLabel}")
            appendLine("Settings & Uninstaller Lock: Always Active During Timers")
            appendLine("Accessibility Service Enabled: ${cap.accessibilityServiceEnabled}")
            appendLine("Device Admin Uninstall Guard Active: ${cap.deviceAdminEnabled}")
            appendLine("Notifications Granted: ${cap.notificationsGranted}")
            appendLine("Exact Alarm Permission: ${cap.exactAlarmAccessAvailable}")
            appendLine("Battery Optimization Ignored: ${cap.batteryOptimizationIgnored}")
            appendLine("Background Activity Unrestricted: ${cap.backgroundUnrestricted}")
            appendLine("Custom Launcher Default: ${cap.customLauncherDefault}")
            appendLine("Total Profiles: ${state.vaults.size}")
            appendLine("Active/Pending Sessions: ${state.activeSessions.size}")
            appendLine("Historical Sessions: ${state.sessions.size}")
            if (state.activeSessions.isNotEmpty()) {
                appendLine("--- Active / Pending Sessions ---")
                state.activeSessions.forEach { s ->
                    appendLine("- ${s.vaultNameSnapshot}: status=${s.status}, mode=${s.enforcementMode}, allowedApps=${s.appCount}, deadline=${TimerCalculator.formatShortDateTime(s.deadlineEpochMillis)}, note=${s.errorSummary ?: "none"}")
                }
            }
        }
    }

    private fun computeIntegrityWarnings(
        capabilities: CapabilityReport,
        activeSessions: List<LockSession>,
        prefs: UserPreferences,
    ): List<IntegrityWarning> {
        val list = mutableListOf<IntegrityWarning>()
        val hasActive = activeSessions.any { it.status == SessionStatus.ACTIVE_LOCK }

        if (!capabilities.accessibilityServiceEnabled) {
            list.add(
                IntegrityWarning(
                    code = "ACCESSIBILITY_DISABLED",
                    titleEn = if (hasActive) "Active Session Guard Disabled" else "Accessibility Service Off",
                    titleBn = if (hasActive) "সক্রিয় সেশন গার্ড বন্ধ রয়েছে" else "অ্যাক্সেসিবিলিটি সার্ভিস বন্ধ",
                    detailEn = if (hasActive) {
                        "Accessibility Service is off while a focus session is active. Re-enable it to resume Allowlist & Settings locking."
                    } else {
                        "Enable Invisible Locker App Guard in Accessibility Settings before starting a focus session."
                    },
                    detailBn = if (hasActive) {
                        "সক্রিয় সেশন চলাকালীন অ্যাক্সেসিবিলিটি সার্ভিস বন্ধ আছে। পুনরায় চালু না করা পর্যন্ত অ্যালাউলিস্ট ও সেটিংস লক কাজ করবে না।"
                    } else {
                        "ফোকাস সেশন শুরু করার আগে অ্যাক্সেসিবিলিটি সেটিংস থেকে ইনভিজিবল লকার অ্যাপ গার্ড চালু করুন।"
                    },
                ),
            )
        }

        if (!capabilities.deviceAdminEnabled) {
            list.add(
                IntegrityWarning(
                    code = "DEVICE_ADMIN_INACTIVE",
                    titleEn = "Uninstall Protection Off (Device Admin)",
                    titleBn = "আনইনস্টল সুরক্ষা বন্ধ (ডিভাইস অ্যাডমিন)",
                    detailEn = "Required before starting a timer so Invisible Locker cannot be uninstalled easily.",
                    detailBn = "টাইমার শুরু করার আগে ডিভাইস অ্যাডমিন চালু করা আবশ্যক, যাতে অ্যাপ সহজে ডিলিট করা না যায়।",
                ),
            )
        }

        if (!capabilities.notificationsGranted) {
            list.add(
                IntegrityWarning(
                    code = "NOTIFICATIONS_OFF",
                    titleEn = "Notifications Disabled",
                    titleBn = "নোটিফিকেশন বন্ধ রয়েছে",
                    detailEn = "Required for active Keep-Alive timer supervision and session alerts.",
                    detailBn = "সক্রিয় টাইমার কিপ-অ্যালাইভ ও সেশন অ্যালার্টের জন্য নোটিফিকেশন অনুমতি প্রয়োজন।",
                ),
            )
        }

        if (prefs.launcherMode == LauncherMode.INVISIBLE_LAUNCHER && !capabilities.customLauncherDefault) {
            list.add(
                IntegrityWarning(
                    code = "LAUNCHER_NOT_DEFAULT",
                    titleEn = "Focus Home Launcher Not Default",
                    titleBn = "ফোকাস হোম লঞ্চার ডিফল্ট নয়",
                    detailEn = "Mode B is selected. Set Invisible Locker Home as Default Launcher before starting a Mode B session.",
                    detailBn = "মোড B নির্বাচিত। সেশন শুরু করার আগে Invisible Locker Home-কে ডিফল্ট লঞ্চার সেট করুন।",
                ),
            )
        }

        if (activeSessions.any { it.status == SessionStatus.RECOVERING || it.status == SessionStatus.FAILED }) {
            list.add(
                IntegrityWarning(
                    code = "RECOVERY_NEEDED",
                    titleEn = "Session Recovery Incomplete",
                    titleBn = "সেশন পুনরুদ্ধার অসম্পূর্ণ",
                    detailEn = "One or more sessions need restoration verification in History.",
                    detailBn = "এক বা একাধিক সেশনের পুনরুদ্ধার যাচাই করা প্রয়োজন।",
                ),
            )
        }

        return list
    }

    companion object {
        fun factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                    val app = application as InvisibleLockerApplication
                    return LockerViewModel(application, app.container) as T
                }
            }
    }
}
