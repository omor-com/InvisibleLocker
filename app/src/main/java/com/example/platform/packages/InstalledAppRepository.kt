package com.example.platform.packages

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.telecom.TelecomManager
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.InputMethodManager
import com.example.domain.model.InstalledAppInfo
import com.example.domain.model.VaultSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface InstalledAppRepository {
    suspend fun getLaunchableApps(existingVaults: List<VaultSummary>): List<InstalledAppInfo>
    fun getProtectedPackageReason(packageName: String): String?
    fun isDefaultEssentialPackage(packageName: String): Boolean
    fun getDynamicEssentialPackages(includeThirdPartyLauncher: Boolean = true): Set<String>
    fun resolveAppLabel(packageName: String): String
    fun loadAppIcon(packageName: String): Drawable?
    fun launchApp(packageName: String): Boolean
}

class AndroidInstalledAppRepository(
    private val context: Context,
) : InstalledAppRepository {

    private val packageManager: PackageManager = context.packageManager

    override suspend fun getLaunchableApps(
        existingVaults: List<VaultSummary>,
    ): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(launcherIntent, 0)
        }

        val membershipMap = mutableMapOf<String, MutableList<String>>()
        for (vault in existingVaults) {
            for (app in vault.apps) {
                membershipMap.getOrPut(app.packageName) { mutableListOf() }.add(vault.name)
            }
        }

        val protectedLookup = computeDynamicProtectedPackages()

        resolveInfos
            .asSequence()
            .mapNotNull { it.activityInfo?.packageName }
            .distinct()
            .filter { it != context.packageName }
            .map { pkg ->
                val label = resolveAppLabel(pkg)
                val reason = protectedLookup[pkg] ?: getStaticProtectedReason(pkg)
                val vaultsForApp = membershipMap[pkg].orEmpty()
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    isEligibleForBlocking = reason == null,
                    ineligibilityReason = reason,
                    vaultCount = vaultsForApp.size,
                    assignedVaultNames = vaultsForApp,
                )
            }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    override fun getProtectedPackageReason(packageName: String): String? {
        if (packageName == context.packageName) {
            return "Invisible Locker cannot block itself."
        }
        val dynamicReason = computeDynamicProtectedPackages()[packageName]
        if (dynamicReason != null) return dynamicReason
        return getStaticProtectedReason(packageName)
    }

    override fun isDefaultEssentialPackage(packageName: String): Boolean {
        if (packageName == context.packageName) return true
        if (packageName in ALWAYS_ALLOWED_ESSENTIAL_PACKAGES) return true
        val dynamic = computeDynamicProtectedPackages(includeThirdPartyLauncher = true)
        return packageName in dynamic
    }

    override fun getDynamicEssentialPackages(includeThirdPartyLauncher: Boolean): Set<String> {
        return ALWAYS_ALLOWED_ESSENTIAL_PACKAGES +
            computeDynamicProtectedPackages(includeThirdPartyLauncher = includeThirdPartyLauncher).keys
    }

    override fun resolveAppLabel(packageName: String): String {
        return try {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getApplicationInfo(
                    packageName,
                    PackageManager.ApplicationInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(packageName, 0)
            }
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            packageName
        }
    }

    override fun loadAppIcon(packageName: String): Drawable? {
        return try {
            packageManager.getApplicationIcon(packageName)
        } catch (_: Exception) {
            null
        }
    }

    override fun launchApp(packageName: String): Boolean {
        return try {
            val directIntent = packageManager.getLaunchIntentForPackage(packageName)
            val resolvedIntent = directIntent ?: run {
                val query = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    setPackage(packageName)
                }
                val match = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    packageManager.queryIntentActivities(
                        query,
                        PackageManager.ResolveInfoFlags.of(0),
                    ).firstOrNull()
                } else {
                    @Suppress("DEPRECATION")
                    packageManager.queryIntentActivities(query, 0).firstOrNull()
                }
                val activityInfo = match?.activityInfo ?: return false
                Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    setClassName(activityInfo.packageName, activityInfo.name)
                }
            }
            resolvedIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            context.startActivity(resolvedIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun computeDynamicProtectedPackages(
        includeThirdPartyLauncher: Boolean = true,
    ): Map<String, String> {
        val protected = mutableMapOf<String, String>()
        protected[context.packageName] = "Invisible Locker is always allowed."

        // Active default Phone / Caller / Dialer app (always unblocked for calls)
        try {
            val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            telecom?.defaultDialerPackage?.takeIf { it.isNotBlank() }?.let { dialerPkg ->
                protected[dialerPkg] = "Always allowed automatically (Default Caller / Dialer)."
            }
        } catch (_: Exception) {
            // Safe fallback below via ACTION_DIAL query
        }

        val dialIntent = Intent(Intent.ACTION_DIAL)
        val dialResolve = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.resolveActivity(
                dialIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.resolveActivity(dialIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        dialResolve?.activityInfo?.packageName?.let { dialPkg ->
            if (dialPkg != "android") {
                protected[dialPkg] = "Always allowed automatically (Default Caller / Dialer)."
            }
        }

        // Active default Home launcher (allowed in Mode A; locked down to Invisible Locker Home in Mode B)
        if (includeThirdPartyLauncher) {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
            }
            val homeResolve = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.resolveActivity(
                    homeIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            homeResolve?.activityInfo?.packageName?.let { homePkg ->
                if (homePkg != "android" && homePkg != context.packageName) {
                    protected[homePkg] = "Always allowed automatically (Active Home Launcher)."
                }
            }
        }

        // Enabled input methods (keyboards)
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.enabledInputMethodList?.forEach { ime ->
            protected[ime.packageName] = "Always allowed automatically (Active Keyboard)."
        }

        // Enabled accessibility services
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            ?.forEach { service ->
                service.resolveInfo?.serviceInfo?.packageName?.let { accPkg ->
                    if (accPkg != context.packageName) {
                        protected[accPkg] = "Enabled accessibility service is protected."
                    }
                }
            }

        return protected
    }

    private fun getStaticProtectedReason(packageName: String): String? {
        if (packageName in ALWAYS_ALLOWED_ESSENTIAL_PACKAGES) {
            return "Always allowed automatically (Caller, Wi-Fi, Bluetooth, Data, or Emergency)."
        }
        if (packageName in SETTINGS_AND_INSTALLER_PACKAGES) {
            return "Always locked during every active timer (except Wi-Fi, Bluetooth & Data panels)."
        }
        return try {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getApplicationInfo(
                    packageName,
                    PackageManager.ApplicationInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(packageName, 0)
            }
            val isPersistentSystem = (appInfo.flags and ApplicationInfo.FLAG_PERSISTENT) != 0 &&
                (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (isPersistentSystem) {
                "Persistent core OS component is protected."
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        /**
         * Packages that are ALWAYS allowed & never blockable by default:
         * SystemUI (Quick Settings: Wi-Fi, Bluetooth, Data), Bluetooth, NetworkStack,
         * Phone/Telecom/InCallUI/Emergency, and standard Dialer apps.
         */
        val ALWAYS_ALLOWED_ESSENTIAL_PACKAGES = setOf(
            "android",
            "com.android.systemui",
            "com.android.bluetooth",
            "com.google.android.bluetooth",
            "com.android.networkstack",
            "com.google.android.networkstack",
            "com.android.wifi.dialog",
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.emergency",
            "com.android.incallui",
            "com.samsung.android.incallui",
            "com.android.dialer",
            "com.google.android.dialer",
            "com.samsung.android.dialer",
            "com.android.contacts",
            "com.google.android.contacts",
            "com.samsung.android.app.contacts",
            "com.miui.contacts",
            "com.android.stk",
            "com.android.providers.telephony",
            "com.android.intentresolver",
            "com.android.documentsui",
            "com.google.android.documentsui",
            "com.android.captiveportallogin",
            "com.google.android.captiveportallogin",
            "com.android.webview",
            "com.google.android.webview",
            "com.google.android.gms",
        )

        /**
         * Settings & Package Installer apps guarded against mid-session tampering/uninstall
         * (while explicitly allowing Wi-Fi, Bluetooth, Mobile Data, and Internet Panels inside Settings).
         */
        val SETTINGS_AND_INSTALLER_PACKAGES = setOf(
            "com.android.settings",
            "com.samsung.android.settings",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.samsung.android.packageinstaller",
            "com.miui.packageinstaller",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
        )

        val CRITICAL_SYSTEM_PACKAGES = ALWAYS_ALLOWED_ESSENTIAL_PACKAGES + SETTINGS_AND_INSTALLER_PACKAGES

        private val SAFE_CONNECTIVITY_CLASS_TOKENS = listOf(
            "wifi",
            "bluetooth",
            "mobilenetwork",
            "networkprovider",
            "networkdashboard",
            "internetpanel",
            "settingspanel",
            "datausage",
            "tether",
            "hotspot",
            "apnsettings",
            "simsettings",
            "simstatus",
            "subscription",
            "connectivity",
        )

        private val SENSITIVE_SETTINGS_CLASS_TOKENS = listOf(
            "installedapp",
            "manageapplications",
            "appinfo",
            "deviceadmin",
            "accessibility",
            "uninstall",
            "packageinstaller",
            "security",
            "privacy",
            "developer",
            "homepage",
            "backup",
            "reset",
            "defaultapp",
            "role",
            "homesettings",
            "choosehome",
        )

        /**
         * Returns true ONLY when the Settings window class is clearly a safe Wi-Fi, Bluetooth,
         * Mobile Data, Hotspot, or Internet connectivity panel and NOT App Info / Admin / Uninstall / Home Role.
         */
        fun isSafeConnectivitySettingsClass(className: String?): Boolean {
            if (className.isNullOrBlank()) return false
            val lower = className.lowercase()
            if (SENSITIVE_SETTINGS_CLASS_TOKENS.any { lower.contains(it) }) {
                return false
            }
            return SAFE_CONNECTIVITY_CLASS_TOKENS.any { lower.contains(it) }
        }

        /**
         * Allows system runtime permission prompt dialogs for allowed apps without opening full
         * Permission Controller / Default Apps / Role management screens.
         */
        fun isSafeRuntimePermissionDialog(packageName: String, className: String?): Boolean {
            if (!packageName.contains("permissioncontroller")) return false
            val lower = className?.lowercase().orEmpty()
            return lower.contains("grantpermissions")
        }
    }
}
