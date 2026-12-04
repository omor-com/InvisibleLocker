package com.example.platform.alarms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.platform.restoration.RestorationWorker

class DeadlineAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val sessionId = intent.getStringExtra(AndroidTimerScheduler.EXTRA_SESSION_ID)
        val request = OneTimeWorkRequestBuilder<RestorationWorker>()
            .setInputData(
                workDataOf(
                    RestorationWorker.KEY_SESSION_ID to (sessionId ?: ""),
                    RestorationWorker.KEY_REASON to "alarm_deadline",
                ),
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "alarm_dispatch_${sessionId ?: "all"}",
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }
}
