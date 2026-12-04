package com.example.platform.devicepolicy

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AlarmManager
import android.app.admin.DevicePolicyManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.core.model.CapabilityReport
import com.example.core.time.Clock
import com.example.domain.model.PermissionStatusRecord
import com.example.platform.accessibility.InvisibleLockerAccessibilityService

interface CapabilityChecker {
    fun inspectCapabilities(): CapabilityReport
    fun buildPermissionStatusRecords(): List<PermissionStatusRecord>
}

class AndroidCapabilityChecker(
    private val context: Context,
    private val clock: Clock,
) : CapabilityChecker {

    override fun inspectCapabilities(): CapabilityReport {
        val accessibilityEnabled = isAccessibilityServiceEnabled()
        val deviceAdminEnabled = isDeviceAdminActive()

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val exactAlarmGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                alarmManager?.canScheduleExactAlarms() == true
            } catch (_: Exception) {
                false
            }
        } else {
            true
        }

        val notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED &&
                NotificationManagerCompat.from(context).areNotificationsEnabled()
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryOptIgnored = try {
            powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
        } catch (_: Exception) {
            false
        }

        val customLauncherDefault = isCustomLauncherDefault()

        val reasons = buildList {
            if (!accessibilityEnabled) {
                add("Accessibility Service is disabled. App-launch and Settings blocking require Invisible Locker App Guard in Android Accessibility Settings.")
            }
            if (!deviceAdminEnabled) {
                add("Device Admin uninstall protection is inactive. Enable it in Permission Center so Invisible Locker cannot be deleted casually.")
            }
            if (!notificationsGranted) {
                add("Notification permission is off. Alerts for session completion and protection warnings will not appear.")
            }
            if (!exactAlarmGranted) {
                add("Exact alarm access is not granted. Deadline restoration falls back to inexact alarms and WorkManager, which Android Doze may delay.")
            }
            if (!batteryOptIgnored) {
                add("Battery optimization is active for Invisible Locker. Some OEMs may pause background services aggressively.")
            }
        }

        return CapabilityReport(
            accessibilityServiceEnabled = accessibilityEnabled,
            deviceAdminEnabled = deviceAdminEnabled,
            notificationsGranted = notificationsGranted,
            exactAlarmAccessAvailable = exactAlarmGranted,
            batteryOptimizationIgnored = batteryOptIgnored,
            customLauncherDefault = customLauncherDefault,
            packageVisibilityConfigured = true,
            bootRecoveryAvailable = true,
            unsupportedReasons = reasons,
        )
    }

    override fun buildPermissionStatusRecords(): List<PermissionStatusRecord> {
        val report = inspectCapabilities()
        val now = clock.nowMillis()
        return listOf(
            PermissionStatusRecord(
                id = "accessibility_service",
                permissionName = "Accessibility Service",
                currentStatus = if (report.accessibilityServiceEnabled) "ENABLED" else "DISABLED",
                lastVerifiedAt = now,
            ),
            PermissionStatusRecord(
                id = "device_admin",
                permissionName = "Device Admin Uninstall Protection",
                currentStatus = if (report.deviceAdminEnabled) "ACTIVE" else "INACTIVE",
                lastVerifiedAt = now,
            ),
            PermissionStatusRecord(
                id = "notifications",
                permissionName = "Notifications",
                currentStatus = if (report.notificationsGranted) "GRANTED" else "NOT_GRANTED",
                lastVerifiedAt = now,
            ),
            PermissionStatusRecord(
                id = "exact_alarm",
                permissionName = "Exact Alarms",
                currentStatus = if (report.exactAlarmAccessAvailable) "GRANTED" else "FALLBACK_WORKMANAGER",
                lastVerifiedAt = now,
            ),
            PermissionStatusRecord(
                id = "battery_optimization",
                permissionName = "Battery Optimization",
                currentStatus = if (report.batteryOptimizationIgnored) "UNRESTRICTED" else "OPTIMIZED",
                lastVerifiedAt = now,
            ),
            PermissionStatusRecord(
                id = "home_launcher",
                permissionName = "Optional Home Launcher",
                currentStatus = if (report.customLauncherDefault) "DEFAULT_HOME" else "OPTIONAL_NOT_SET",
                lastVerifiedAt = now,
            ),
            PermissionStatusRecord(
                id = "package_visibility",
                permissionName = "Package Visibility Queries",
                currentStatus = "CONFIGURED_MAIN_LAUNCHER",
                lastVerifiedAt = now,
            ),
        )
    }

    private fun isDeviceAdminActive(): Boolean {
        return try {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            dpm?.isAdminActive(LockerDeviceAdminReceiver.componentName(context)) == true
        } catch (_: Exception) {
            false
        }
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expectedComponent = ComponentName(context, InvisibleLockerAccessibilityService::class.java)
        val enabledServices = try {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            )
        } catch (_: Exception) {
            null
        }
        val listedInSecure = enabledServices
            ?.split(':')
            ?.any { ComponentName.unflattenFromString(it) == expectedComponent } == true
        if (listedInSecure) return true

        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        val activeMatch = am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            ?.any { info ->
                val si = info.resolveInfo?.serviceInfo
                si != null && si.packageName == context.packageName &&
                    si.name == InvisibleLockerAccessibilityService::class.java.name
            } == true
        return activeMatch || InvisibleLockerAccessibilityService.isRunning.value
    }

    private fun isCustomLauncherDefault(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(Context.ROLE_SERVICE) as? RoleManager
            if (roleManager != null && roleManager.isRoleHeld(RoleManager.ROLE_HOME)) {
                return true
            }
        }
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.resolveActivity(
                homeIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return resolved?.activityInfo?.packageName == context.packageName
    }
}
