package com.example.platform.packages

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.InputMethodManager
import com.example.domain.model.InstalledAppInfo
import com.example.domain.model.VaultSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface InstalledAppRepository {
    suspend fun getLaunchableApps(existingVaults: List<VaultSummary>): List<InstalledAppInfo>
    fun getProtectedPackageReason(packageName: String): String?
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

        val membershipMap = buildMap<String, Pair<String, String>> {
            for (vault in existingVaults) {
                for (app in vault.apps) {
                    put(app.packageName, vault.id to vault.name)
                }
            }
        }

        val protectedLookup = computeDynamicProtectedPackages()

        resolveInfos
            .asSequence()
            .mapNotNull { it.activityInfo?.packageName }
            .distinct()
            .filter { it != context.packageName }
            .map { pkg ->
                val label = resolveLabel(pkg)
                val reason = protectedLookup[pkg] ?: getStaticProtectedReason(pkg)
                val membership = membershipMap[pkg]
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    isEligibleForSuspension = reason == null,
                    ineligibilityReason = reason,
                    assignedVaultId = membership?.first,
                    assignedVaultName = membership?.second,
                )
            }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    override fun getProtectedPackageReason(packageName: String): String? {
        if (packageName == context.packageName) {
            return "Invisible Locker cannot lock itself."
        }
        val dynamicReason = computeDynamicProtectedPackages()[packageName]
        if (dynamicReason != null) return dynamicReason
        return getStaticProtectedReason(packageName)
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
            val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveLabel(packageName: String): String {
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

    private fun computeDynamicProtectedPackages(): Map<String, String> {
        val protected = mutableMapOf<String, String>()
        protected[context.packageName] = "Invisible Locker cannot lock itself."

        // Active default Home launcher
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
            if (homePkg != "android") {
                protected[homePkg] = "Active home launcher is protected for safe device navigation."
            }
        }

        // Enabled input methods (keyboards)
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.enabledInputMethodList?.forEach { ime ->
            protected[ime.packageName] = "Active keyboard/input method is protected."
        }

        // Enabled accessibility services
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            ?.forEach { service ->
                service.resolveInfo?.serviceInfo?.packageName?.let { accPkg ->
                    protected[accPkg] = "Enabled accessibility service is protected."
                }
            }

        return protected
    }

    private fun getStaticProtectedReason(packageName: String): String? {
        if (packageName in CRITICAL_SYSTEM_PACKAGES) {
            return "Critical system, emergency, or installer component cannot be restricted."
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
        private val CRITICAL_SYSTEM_PACKAGES = setOf(
            "android",
            "com.android.systemui",
            "com.android.settings",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.emergency",
            "com.android.dialer",
            "com.google.android.dialer",
            "com.android.stk",
            "com.android.providers.telephony",
        )
    }
}
