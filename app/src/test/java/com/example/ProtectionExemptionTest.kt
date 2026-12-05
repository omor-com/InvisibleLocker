package com.example

import com.example.platform.packages.AndroidInstalledAppRepository
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtectionExemptionTest {

    @Test
    fun `wifi bluetooth mobile data and internet settings classes stay exempt during active sessions`() {
        val allowedClasses = listOf(
            "com.android.settings.Settings\$WifiSettingsActivity",
            "com.android.settings.Settings\$BluetoothSettingsActivity",
            "com.android.settings.Settings\$MobileNetworkListActivity",
            "com.android.settings.Settings\$NetworkDashboardActivity",
            "com.android.settings.wifi.WifiDialogActivity",
            "com.android.settings.panel.InternetPanelActivity",
            "com.android.settings.TetherSettings",
            "com.android.settings.datausage.DataUsageSummaryActivity",
        )

        allowedClasses.forEach { cls ->
            assertTrue(
                "Expected $cls to stay allowed",
                AndroidInstalledAppRepository.isSafeConnectivitySettingsClass(cls),
            )
        }
    }

    @Test
    fun `settings home, app info, device admin, accessibility, and uninstaller classes are guarded`() {
        val blockedClasses = listOf(
            null,
            "",
            "com.android.settings.Settings",
            "com.android.settings.homepage.SettingsHomepageActivity",
            "com.android.settings.applications.InstalledAppDetails",
            "com.android.settings.Settings\$ManageApplicationsActivity",
            "com.android.settings.DeviceAdminSettings",
            "com.android.settings.accessibility.AccessibilitySettings",
            "com.android.packageinstaller.UninstallerActivity",
            "com.android.settings.security.SecuritySettings",
            "com.android.settings.applications.DefaultAppSettings",
            "com.android.settings.applications.ManageDefaultApps",
            "com.android.settings.HomeSettings",
            "com.android.permissioncontroller.role.ui.DefaultAppActivity",
        )

        blockedClasses.forEach { cls ->
            assertFalse(
                "Expected $cls to be blocked during active session",
                AndroidInstalledAppRepository.isSafeConnectivitySettingsClass(cls),
            )
        }
    }

    @Test
    fun `runtime permission prompt is allowed while permission controller role or manager screens stay blocked`() {
        assertTrue(
            AndroidInstalledAppRepository.isSafeRuntimePermissionDialog(
                "com.google.android.permissioncontroller",
                "com.android.permissioncontroller.permission.ui.GrantPermissionsActivity",
            ),
        )
        assertFalse(
            AndroidInstalledAppRepository.isSafeRuntimePermissionDialog(
                "com.google.android.permissioncontroller",
                "com.android.permissioncontroller.role.ui.DefaultAppActivity",
            ),
        )
        assertFalse(
            AndroidInstalledAppRepository.isSafeRuntimePermissionDialog(
                "com.android.settings",
                "com.android.settings.permission.ui.GrantPermissionsActivity",
            ),
        )
    }

    @Test
    fun `essential caller, quick settings, bluetooth, network stack, and emergency packages are always exempt`() {
        val requiredExempt = listOf(
            "com.android.systemui",
            "com.android.bluetooth",
            "com.google.android.bluetooth",
            "com.android.networkstack",
            "com.google.android.networkstack",
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.emergency",
            "com.android.dialer",
            "com.google.android.dialer",
            "com.samsung.android.dialer",
        )

        requiredExempt.forEach { pkg ->
            assertTrue(
                "Expected $pkg to be in ALWAYS_ALLOWED_ESSENTIAL_PACKAGES",
                pkg in AndroidInstalledAppRepository.ALWAYS_ALLOWED_ESSENTIAL_PACKAGES,
            )
        }
    }
}
