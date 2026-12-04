package com.example.core.model

enum class ThemePreference {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class EnforcementMode(
    val title: String,
    val shortLabel: String,
    val description: String,
    val isSystemLevel: Boolean,
) {
    LAUNCHER_VAULT(
        title = "Mode A — In-App Vault Hiding",
        shortLabel = "In-App Vault",
        description = "Hides selected apps inside Invisible Locker's own app shelf during a timer. Other device launchers, Android Settings, search, and direct intents can still access those apps.",
        isSystemLevel = false,
    ),
    DEVICE_OWNER_SUSPEND(
        title = "Mode B — Device Owner Suspension",
        shortLabel = "Device Owner Suspend",
        description = "Uses Android DevicePolicyManager.setPackagesSuspended() to suspend selected apps at the OS level until the deadline. Requires verified Device Owner authority.",
        isSystemLevel = true,
    ),
    DEVICE_OWNER_HIDE(
        title = "Mode B+ — Device Owner App Hiding",
        shortLabel = "Device Owner Hide",
        description = "Uses Android DevicePolicyManager.setApplicationHidden() where supported on a Device Owner managed device. Requires verified Device Owner authority.",
        isSystemLevel = true,
    ),
}

enum class SessionStatus {
    DRAFT,
    VALIDATING,
    APPLYING_LOCK,
    ACTIVE_LOCK,
    RESTORING,
    COMPLETED,
    FAILED_VALIDATION,
    PARTIALLY_APPLIED,
    RECOVERY_REQUIRED,
    RESTORE_RETRY,
    RESTORATION_REQUIRED;

    val isActiveOrPendingRestoration: Boolean
        get() = this in setOf(
            VALIDATING,
            APPLYING_LOCK,
            ACTIVE_LOCK,
            RESTORING,
            PARTIALLY_APPLIED,
            RECOVERY_REQUIRED,
            RESTORE_RETRY,
            RESTORATION_REQUIRED,
        )

    val isVaultLocked: Boolean
        get() = this in setOf(
            VALIDATING,
            APPLYING_LOCK,
            ACTIVE_LOCK,
            RESTORING,
            PARTIALLY_APPLIED,
            RECOVERY_REQUIRED,
            RESTORE_RETRY,
            RESTORATION_REQUIRED,
        )
}

enum class PackageOperationStatus {
    READY,
    LOCKED,
    RESTORING,
    RESTORED,
    STILL_SUSPENDED,
    MISSING,
    NEEDS_ATTENTION,
    CONFLICT,
    FAILED,
}

enum class CapabilityItemStatus(val label: String) {
    AVAILABLE("Available"),
    NOT_CONFIGURED("Not configured"),
    UNSUPPORTED("Unsupported"),
    PERMISSION_REQUIRED("Permission required"),
    OPERATION_FAILED("Operation failed"),
    VERIFIED("Operation succeeded & verified"),
}

data class CapabilityReport(
    val ordinaryLauncherHidingAvailable: Boolean,
    val deviceOwnerAvailable: Boolean,
    val packageSuspensionAvailable: Boolean,
    val applicationHidingAvailable: Boolean,
    val exactAlarmAccessAvailable: Boolean,
    val bootRecoveryAvailable: Boolean,
    val notificationsGranted: Boolean,
    val batteryOptimizationIgnored: Boolean,
    val unsupportedReasons: List<String>,
) {
    fun statusForMode(mode: EnforcementMode): CapabilityItemStatus = when (mode) {
        EnforcementMode.LAUNCHER_VAULT ->
            if (ordinaryLauncherHidingAvailable) CapabilityItemStatus.AVAILABLE else CapabilityItemStatus.UNSUPPORTED
        EnforcementMode.DEVICE_OWNER_SUSPEND -> when {
            !deviceOwnerAvailable -> CapabilityItemStatus.NOT_CONFIGURED
            !packageSuspensionAvailable -> CapabilityItemStatus.UNSUPPORTED
            else -> CapabilityItemStatus.AVAILABLE
        }
        EnforcementMode.DEVICE_OWNER_HIDE -> when {
            !deviceOwnerAvailable -> CapabilityItemStatus.NOT_CONFIGURED
            !applicationHidingAvailable -> CapabilityItemStatus.UNSUPPORTED
            else -> CapabilityItemStatus.AVAILABLE
        }
    }
}
