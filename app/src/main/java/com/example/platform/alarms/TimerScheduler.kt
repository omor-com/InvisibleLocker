package com.example.platform.alarms

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.platform.restoration.RestorationWorker
import java.util.concurrent.TimeUnit

interface TimerScheduler {
    fun scheduleSessionDeadline(sessionId: String, deadlineEpochMillis: Long, nowEpochMillis: Long)
    fun scheduleRecoveryRetry(sessionId: String, delayMinutes: Long = 5)
    fun cancelSessionSchedule(sessionId: String)
}

class AndroidTimerScheduler(
    private val context: Context,
) : TimerScheduler {

    override fun scheduleSessionDeadline(
        sessionId: String,
        deadlineEpochMillis: Long,
        nowEpochMillis: Long,
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val pendingIntent = buildAlarmPendingIntent(sessionId)

        if (alarmManager != null) {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            try {
                if (canExact) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        deadlineEpochMillis,
                        pendingIntent,
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        deadlineEpochMillis,
                        pendingIntent,
                    )
                }
            } catch (_: SecurityException) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    deadlineEpochMillis,
                    pendingIntent,
                )
            }
        }

        // Durable WorkManager backup in case alarm is deferred or process is terminated.
        val delayMillis = (deadlineEpochMillis - nowEpochMillis).coerceAtLeast(0L)
        val workRequest = OneTimeWorkRequestBuilder<RestorationWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(RestorationWorker.KEY_SESSION_ID to sessionId))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueWorkName(sessionId),
            ExistingWorkPolicy.REPLACE,
            workRequest,
        )
    }

    override fun scheduleRecoveryRetry(sessionId: String, delayMinutes: Long) {
        val workRequest = OneTimeWorkRequestBuilder<RestorationWorker>()
            .setInitialDelay(delayMinutes.coerceAtLeast(1L), TimeUnit.MINUTES)
            .setInputData(workDataOf(RestorationWorker.KEY_SESSION_ID to sessionId))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 2, TimeUnit.MINUTES)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueWorkName(sessionId),
            ExistingWorkPolicy.REPLACE,
            workRequest,
        )
    }

    override fun cancelSessionSchedule(sessionId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        alarmManager?.cancel(buildAlarmPendingIntent(sessionId))
        WorkManager.getInstance(context).cancelUniqueWork(uniqueWorkName(sessionId))
    }

    private fun buildAlarmPendingIntent(sessionId: String): PendingIntent {
        val intent = Intent(context, DeadlineAlarmReceiver::class.java).apply {
            action = ACTION_DEADLINE_REACHED
            putExtra(EXTRA_SESSION_ID, sessionId)
        }
        return PendingIntent.getBroadcast(
            context,
            sessionId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun uniqueWorkName(sessionId: String): String = "restore_session_$sessionId"

    companion object {
        const val ACTION_DEADLINE_REACHED = "com.example.action.DEADLINE_REACHED"
        const val EXTRA_SESSION_ID = "extra_session_id"
    }
}
