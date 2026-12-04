package com.example.platform.devicepolicy

import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import android.content.Context

class LockerDeviceAdminReceiver : DeviceAdminReceiver() {
    companion object {
        fun componentName(context: Context): ComponentName {
            return ComponentName(context, LockerDeviceAdminReceiver::class.java)
        }
    }
}
