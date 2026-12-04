package com.example.platform.devicepolicy

import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.example.R

/**
 * Standard Android DeviceAdminReceiver used strictly for optional uninstall protection.
 * Prevents direct uninstallation of Invisible Locker until Device Admin is deactivated.
 * Never requests Device Owner, root, or wipe/lock policies.
 */
class LockerDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return context.getString(R.string.device_admin_disable_warning)
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
    }

    companion object {
        fun componentName(context: Context): ComponentName =
            ComponentName(context.applicationContext, LockerDeviceAdminReceiver::class.java)
    }
}
