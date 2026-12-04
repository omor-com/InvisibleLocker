package com.example.feature

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.InvisibleLockerApplication
import com.example.core.datastore.UserPreferences
import com.example.core.model.CapabilityReport
import com.example.core.model.EnforcementMode
import com.example.core.model.SessionStatus
import com.example.core.model.ThemePreference
import com.example.core.time.TimerCalculator
import com.example.domain.model.InstalledAppInfo
import com.example.domain.model.LockSession
import com.example.domain.model.VaultSummary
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
    val vaults: List<VaultSummary> = emptyList(),
    val sessions: List<LockSession> = emptyList(),
    val activeSessions: List<LockSession> = emptyList(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val capabilityReport: CapabilityReport? = null,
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
            it.status in setOf(
                SessionStatus.RESTORATION_REQUIRED,
                SessionStatus.RECOVERY_REQUIRED,
                SessionStatus.RESTORE_RETRY,
            )
        }

    val primaryActiveSession: LockSession?
        get() = activeSessions.firstOrNull { it.status == SessionStatus.ACTIVE_LOCK }

    val lockedPackageNamesInAppVault: Set<String>
        get() = activeSessions
            .filter { it.status == SessionStatus.ACTIVE_LOCK || it.status == SessionStatus.RESTORING }
            .flatMap { session -> session.appResults.map { it.packageName } }
            .toSet()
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
        val installed = values[3] as List<InstalledAppInfo>
        val capabilities = values[4] as CapabilityReport
        val now = values[5] as Long
        val loadingApps = values[6] as Boolean
        val banner = values[7] as String?

        LockerMainUiState(
            preferences = prefs,
            vaults = vaults,
            sessions = sessions,
            activeSessions = sessions.filter { it.status.isActiveOrPendingRestoration },
            installedApps = installed,
            capabilityReport = capabilities,
            nowEpochMillis = now,
            isLoadingApps = loadingApps,
            bannerMessage = banner,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LockerMainUiState(
            capabilityReport = container.capabilityChecker.inspectCapabilities(),
        ),
    )

    init {
        refreshCapabilities()
        reconcileSessions()
        startClockTicker()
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
        _capabilityReport.value = container.capabilityChecker.inspectCapabilities()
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

    fun completeOnboarding(mode: EnforcementMode) {
        viewModelScope.launch {
            container.preferencesRepository.setPreferredEnforcementMode(mode)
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

    fun setPreferredMode(mode: EnforcementMode) {
        viewModelScope.launch {
            container.preferencesRepository.setPreferredEnforcementMode(mode)
        }
    }

    fun createVault(name: String, onCreated: (String) -> Unit = {}) {
        viewModelScope.launch {
            val result = container.vaultRepository.createVault(name)
            result.onSuccess { vault ->
                _bannerMessage.value = "Vault \"${vault.name}\" created."
                onCreated(vault.id)
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Could not create vault."
            }
        }
    }

    fun renameVault(vaultId: String, newName: String) {
        viewModelScope.launch {
            val result = container.vaultRepository.renameVault(vaultId, newName)
            result.onSuccess {
                _bannerMessage.value = "Vault renamed."
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Could not rename vault."
            }
        }
    }

    fun deleteEmptyVault(vaultId: String) {
        viewModelScope.launch {
            val result = container.vaultRepository.deleteEmptyVault(vaultId)
            result.onSuccess {
                _bannerMessage.value = "Vault deleted."
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Could not delete vault."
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
                _bannerMessage.value = "Vault apps updated (${selectedPackages.size} selected)."
                onSaved()
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Could not update vault apps."
            }
        }
    }

    fun removeAppFromVault(vaultId: String, packageName: String) {
        viewModelScope.launch {
            val result = container.vaultRepository.removeAppFromVault(vaultId, packageName)
            result.onSuccess {
                loadInstalledApps()
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Cannot remove app while locked."
            }
        }
    }

    fun startLockSession(
        vaultId: String,
        durationMinutes: Int,
        mode: EnforcementMode,
        onStarted: (String) -> Unit,
    ) {
        viewModelScope.launch {
            val result = container.sessionCoordinator.startSession(vaultId, durationMinutes, mode)
            result.onSuccess { session ->
                onStarted(session.id)
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Failed to start lock session."
            }
        }
    }

    fun retryRestoration(sessionId: String) {
        viewModelScope.launch {
            val result = container.sessionCoordinator.retryRestorationNow(sessionId)
            result.onSuccess { updated ->
                _bannerMessage.value = if (updated.status == SessionStatus.COMPLETED) {
                    "Restoration verified for all apps."
                } else {
                    updated.errorSummary ?: "Restoration still incomplete."
                }
            }.onFailure { err ->
                _bannerMessage.value = err.message ?: "Retry failed."
            }
        }
    }

    fun launchAllowedApp(packageName: String) {
        if (packageName in uiState.value.lockedPackageNamesInAppVault) {
            _bannerMessage.value = "This app is inside an active focus vault."
            return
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
            appendLine("=== Invisible Locker Local Diagnostic Report ===")
            appendLine("Generated: ${TimerCalculator.formatDateTime(container.clock.nowMillis())}")
            appendLine("App Version: 1.0")
            appendLine("Android SDK: ${Build.VERSION.SDK_INT} (${Build.VERSION.RELEASE})")
            appendLine("Device Owner Active: ${cap.deviceOwnerAvailable}")
            appendLine("Package Suspension Available: ${cap.packageSuspensionAvailable}")
            appendLine("Application Hiding Available: ${cap.applicationHidingAvailable}")
            appendLine("Exact Alarm Permission: ${cap.exactAlarmAccessAvailable}")
            appendLine("Notifications Enabled: ${cap.notificationsGranted}")
            appendLine("Battery Optimization Ignored: ${cap.batteryOptimizationIgnored}")
            appendLine("Total Vaults: ${state.vaults.size}")
            appendLine("Active/Pending Sessions: ${state.activeSessions.size}")
            appendLine("Historical Sessions: ${state.sessions.size}")
            if (state.activeSessions.isNotEmpty()) {
                appendLine("--- Active / Pending Sessions ---")
                state.activeSessions.forEach { s ->
                    appendLine("- ${s.vaultNameSnapshot}: status=${s.status}, mode=${s.enforcementMode}, apps=${s.appCount}, deadline=${TimerCalculator.formatShortDateTime(s.deadlineEpochMillis)}, error=${s.errorSummary ?: "none"}")
                }
            }
            if (cap.unsupportedReasons.isNotEmpty()) {
                appendLine("--- Disclosed Limitations ---")
                cap.unsupportedReasons.forEach { appendLine("- $it") }
            }
        }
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
