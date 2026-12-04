package com.example.core.model

enum class ThemePreference {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class AppLanguage(val displayName: String, val nativeName: String) {
    ENGLISH("English", "English"),
    BENGALI("Bengali", "বাংলা"),
}

enum class LauncherMode(
    val shortLabel: String,
    val titleEn: String,
    val titleBn: String,
    val descriptionEn: String,
    val descriptionBn: String,
) {
    EXISTING_LAUNCHER(
        shortLabel = "Existing Launcher",
        titleEn = "Mode A — Existing Home Launcher",
        titleBn = "মোড A — বর্তমান হোম লঞ্চার",
        descriptionEn = "Keep your current Home launcher. Invisible Locker blocks selected apps when opened using Accessibility Service. It does not remove icons from third-party launchers.",
        descriptionBn = "আপনার বর্তমান হোম লঞ্চার ব্যবহার করুন। অ্যাক্সেসিবিলিটি সার্ভিসের মাধ্যমে নির্বাচিত অ্যাপ খুললে ব্লকিং স্ক্রিন দেখাবে। অন্য লঞ্চার থেকে আইকন লুকায় না।",
    ),
    INVISIBLE_LAUNCHER(
        shortLabel = "Invisible Launcher",
        titleEn = "Mode B — Invisible Locker Launcher",
        titleBn = "মোড B — ইনভিজিবল লকার লঞ্চার",
        descriptionEn = "Use Invisible Locker's lightweight monochrome Home launcher to hide selected vault apps from its drawer until the timer ends, alongside Accessibility blocking.",
        descriptionBn = "টাইমার শেষ না হওয়া পর্যন্ত ইনভিজিবল লকারের নিজস্ব হালকা কালো-সাদা হোম লঞ্চার থেকে ভল্টের অ্যাপ লুকিয়ে রাখে এবং অ্যাক্সেসিবিলিটি ব্লকিং ব্যবহার করে।",
    ),
}

enum class EnforcementMode(
    val title: String,
    val shortLabel: String,
    val description: String,
) {
    ACCESSIBILITY_BLOCK(
        title = "Mode A — Accessibility App Guard",
        shortLabel = "App Guard",
        description = "Detects foreground app launches via AccessibilityService and presents the blocking screen until the session deadline.",
    ),
    LAUNCHER_AND_ACCESSIBILITY(
        title = "Mode B — Custom Launcher + App Guard",
        shortLabel = "Launcher + Guard",
        description = "Hides selected vault apps inside the optional Invisible Locker Home launcher and blocks direct launches via AccessibilityService.",
    );

    companion object {
        /** Maps V1 persisted enforcement mode strings safely during V1 -> V2 migration. */
        fun fromPersisted(raw: String?): EnforcementMode {
            return when (raw) {
                ACCESSIBILITY_BLOCK.name -> ACCESSIBILITY_BLOCK
                LAUNCHER_AND_ACCESSIBILITY.name -> LAUNCHER_AND_ACCESSIBILITY
                "LAUNCHER_VAULT" -> ACCESSIBILITY_BLOCK
                else -> ACCESSIBILITY_BLOCK
            }
        }
    }
}

enum class SessionStatus {
    DRAFT,
    VALIDATING,
    APPLYING_BLOCK,
    ACTIVE_LOCK,
    RECOVERING,
    RESTORING,
    COMPLETED,
    FAILED;

    val isActiveOrPendingRestoration: Boolean
        get() = this in setOf(
            VALIDATING,
            APPLYING_BLOCK,
            ACTIVE_LOCK,
            RECOVERING,
            RESTORING,
        )

    val isVaultLocked: Boolean
        get() = isActiveOrPendingRestoration

    companion object {
        /** Maps V1 persisted session status strings safely during V1 -> V2 migration. */
        fun fromPersisted(raw: String?): SessionStatus {
            return when (raw) {
                DRAFT.name -> DRAFT
                VALIDATING.name -> VALIDATING
                APPLYING_BLOCK.name, "APPLYING_LOCK" -> APPLYING_BLOCK
                ACTIVE_LOCK.name -> ACTIVE_LOCK
                RECOVERING.name, "RECOVERY_REQUIRED", "RESTORE_RETRY", "RESTORATION_REQUIRED" -> RECOVERING
                RESTORING.name, "PARTIALLY_APPLIED" -> RESTORING
                COMPLETED.name -> COMPLETED
                FAILED.name, "FAILED_VALIDATION" -> FAILED
                else -> RECOVERING
            }
        }
    }
}

enum class PackageOperationStatus {
    READY,
    LOCKED,
    BLOCKED_IN_SESSION,
    RESTORING,
    RESTORED,
    MISSING,
    NEEDS_ATTENTION,
    FAILED,
}

enum class CapabilityItemStatus(val label: String) {
    AVAILABLE("Available"),
    NOT_CONFIGURED("Not configured"),
    UNSUPPORTED("Unsupported"),
    PERMISSION_REQUIRED("Permission required"),
    OPERATION_FAILED("Operation failed"),
    VERIFIED("Verified"),
}

data class CapabilityReport(
    val accessibilityServiceEnabled: Boolean,
    val deviceAdminEnabled: Boolean = false,
    val notificationsGranted: Boolean,
    val exactAlarmAccessAvailable: Boolean,
    val batteryOptimizationIgnored: Boolean,
    val customLauncherDefault: Boolean,
    val packageVisibilityConfigured: Boolean,
    val bootRecoveryAvailable: Boolean,
    val unsupportedReasons: List<String>,
) {
    val isReadyForAppBlocking: Boolean
        get() = accessibilityServiceEnabled

    val isReadyForCustomLauncher: Boolean
        get() = customLauncherDefault
}

data class IntegrityWarning(
    val code: String,
    val titleEn: String,
    val titleBn: String,
    val detailEn: String,
    val detailBn: String,
)
