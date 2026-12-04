package com.example.platform.boot

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.platform.restoration.RestorationWorker

class BootRecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action in SUPPORTED_ACTIONS) {
            val request = OneTimeWorkRequestBuilder<RestorationWorker>()
                .setInputData(workDataOf(RestorationWorker.KEY_REASON to action))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                "boot_or_time_recovery",
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }

    companion object {
        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}
