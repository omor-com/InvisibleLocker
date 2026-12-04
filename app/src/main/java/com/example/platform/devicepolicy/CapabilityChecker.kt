package com.example.platform.devicepolicy

import android.app.AlarmManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.core.model.CapabilityReport

interface CapabilityChecker {
    fun inspectCapabilities(): CapabilityReport
}

class AndroidCapabilityChecker(
    private val context: Context,
) : CapabilityChecker {

    override fun inspectCapabilities(): CapabilityReport {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        val isDeviceOwner = try {
            dpm?.isDeviceOwnerApp(context.packageName) == true
        } catch (_: Exception) {
            false
        }

        val packageSuspensionSupported = isDeviceOwner
        val applicationHidingSupported = isDeviceOwner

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

        val reasons = buildList {
            if (!isDeviceOwner) {
                add("Device Owner authority is not active. Ordinary APK installation supports Mode A (in-app vault hiding) only; OS-level package suspension requires Device Owner provisioning on a dedicated/managed device.")
            }
            if (!exactAlarmGranted) {
                add("Exact alarm permission is not granted. Timer restoration falls back to inexact alarms and WorkManager, which may experience Android Doze delays.")
            }
            if (!notificationsGranted) {
                add("Notification permission is not granted. Invisible Locker cannot alert you when restoration completes or needs manual attention.")
            }
        }

        return CapabilityReport(
            ordinaryLauncherHidingAvailable = true,
            deviceOwnerAvailable = isDeviceOwner,
            packageSuspensionAvailable = packageSuspensionSupported,
            applicationHidingAvailable = applicationHidingSupported,
            exactAlarmAccessAvailable = exactAlarmGranted,
            bootRecoveryAvailable = true,
            notificationsGranted = notificationsGranted,
            batteryOptimizationIgnored = batteryOptIgnored,
            unsupportedReasons = reasons,
        )
    }
}
