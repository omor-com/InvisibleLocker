package com.example.platform.boot

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.InvisibleLockerApplication
import com.example.platform.restoration.RestorationWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BootRecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        // 1. Enqueue durable WorkManager backup
        val request = OneTimeWorkRequestBuilder<RestorationWorker>()
            .setInputData(workDataOf(RestorationWorker.KEY_REASON to action))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "boot_or_time_recovery",
            ExistingWorkPolicy.REPLACE,
            request,
        )

        // 2. Immediately reconcile active sessions, re-arm alarms, and start Keep-Alive on boot
        val app = context.applicationContext as? InvisibleLockerApplication ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                app.container.sessionCoordinator.reconcileActiveSessions()
            } catch (_: Exception) {
                // Expedited WorkManager task above remains queued as backup
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_USER_UNLOCKED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}
