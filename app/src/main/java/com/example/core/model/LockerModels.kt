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
        titleEn = "Mode A — Allowlist App Guard",
        titleBn = "মোড A — অ্যালাউলিস্ট অ্যাপ গার্ড",
        descriptionEn = "Keep your current Home launcher. During a session, ONLY your selected allowed apps (+ Calls, Wi-Fi, Bluetooth, Data) work; all other apps & Settings are locked.",
        descriptionBn = "আপনার বর্তমান হোম লঞ্চার চালু থাকবে। সেশন চলাকালে শুধুমাত্র আপনার নির্বাচিত অনুমোদিত অ্যাপ (+ কল, ওয়াই-ফাই, ব্লুটুথ, ডাটা) চলবে; বাকি সব অ্যাপ ও সেটিংস লক থাকবে।",
    ),
    INVISIBLE_LAUNCHER(
        shortLabel = "Focus Launcher",
        titleEn = "Mode B — Dedicated Focus Home Launcher",
        titleBn = "মোড B — ডেডিকেটেড ফোকাস হোম লঞ্চার",
        descriptionEn = "Set Invisible Locker Home as Default Launcher. While a timer runs, the Home screen shows ONLY your allowed session apps + essential Call/Wi-Fi/BT shortcuts until deadline.",
        descriptionBn = "ইনভিজিবল লকার হোমকে ডিফল্ট লঞ্চার সেট করুন। টাইমার চলাকালে হোম স্ক্রিনে শুধুমাত্র অনুমোদিত অ্যাপ ও জরুরি কল/ওয়াই-ফাই/ব্লুটুথ শর্টকাট দেখাবে এবং টাইমার শেষ না হওয়া পর্যন্ত পরিবর্তন করা যাবে না।",
    ),
}

enum class EnforcementMode(
    val title: String,
    val shortLabel: String,
    val description: String,
) {
    ACCESSIBILITY_BLOCK(
        title = "Mode A — Allowlist App Guard",
        shortLabel = "Allowlist Guard",
        description = "Allows ONLY selected profile apps + essentials during the timer; blocks all other apps and Android Settings via AccessibilityService.",
    ),
    LAUNCHER_AND_ACCESSIBILITY(
        title = "Mode B — Dedicated Focus Home + Guard",
        shortLabel = "Focus Home",
        description = "Requires Invisible Locker Home as Default Launcher. Displays ONLY allowed session apps on Home while locking all other apps and Settings.",
    );

    companion object {
        /** Maps V1 persisted enforcement mode strings safely during V1 -> V3 migration. */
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
        /** Maps V1 persisted session status strings safely during V1 -> V3 migration. */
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
    val backgroundUnrestricted: Boolean = batteryOptimizationIgnored,
    val customLauncherDefault: Boolean,
    val packageVisibilityConfigured: Boolean,
    val bootRecoveryAvailable: Boolean,
    val unsupportedReasons: List<String>,
) {
    val isReadyForAppBlocking: Boolean
        get() = accessibilityServiceEnabled && deviceAdminEnabled && notificationsGranted

    val isReadyForCustomLauncher: Boolean
        get() = isReadyForAppBlocking && customLauncherDefault
}

data class IntegrityWarning(
    val code: String,
    val titleEn: String,
    val titleBn: String,
    val detailEn: String,
    val detailBn: String,
)
