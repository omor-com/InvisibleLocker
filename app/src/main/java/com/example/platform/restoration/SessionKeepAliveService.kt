package com.example.platform.restoration

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.InvisibleLockerApplication
import com.example.MainActivity
import com.example.core.model.SessionStatus
import com.example.core.time.TimerCalculator
import com.example.domain.model.LockSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

interface SessionKeepAliveController {
    fun syncKeepAlive(activeSessions: List<LockSession>)
}

class AndroidSessionKeepAliveController(
    private val context: Context,
) : SessionKeepAliveController {
    override fun syncKeepAlive(activeSessions: List<LockSession>) {
        val hasRunningOrPending = activeSessions.any {
            it.status == SessionStatus.ACTIVE_LOCK ||
                it.status == SessionStatus.APPLYING_BLOCK ||
                it.status == SessionStatus.RECOVERING ||
                it.status == SessionStatus.RESTORING
        }
        val intent = Intent(context, SessionKeepAliveService::class.java).apply {
            action = if (hasRunningOrPending) {
                SessionKeepAliveService.ACTION_START_OR_UPDATE
            } else {
                SessionKeepAliveService.ACTION_STOP
            }
        }
        try {
            if (hasRunningOrPending) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.stopService(intent)
            }
        } catch (_: Exception) {
            // Best-effort service sync; WorkManager + AlarmManager remain active backups.
        }
    }
}

/**
 * Play-compliant `specialUse` foreground service that keeps the active focus countdown visible,
 * prevents OEM background process freezing while AccessibilityService guards foreground transitions,
 * and periodically reconciles expired deadlines even if an alarm is delayed.
 */
class SessionKeepAliveService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification(
            title = "Invisible Locker Focus Active",
            body = "Allowlist focus guard & Settings lock active.",
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        startMonitoringLoop()
        return START_STICKY
    }

    private fun startMonitoringLoop() {
        if (monitorJob?.isActive == true) return
        val app = applicationContext as? InvisibleLockerApplication ?: return

        monitorJob = serviceScope.launch {
            while (isActive) {
                val active = app.container.sessionRepository.getPendingOrActiveSessions()
                val now = app.container.clock.nowMillis()
                val running = active.filter { it.status == SessionStatus.ACTIVE_LOCK }

                if (active.isEmpty()) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    break
                }

                if (running.any { now >= it.deadlineEpochMillis } ||
                    active.any { it.status == SessionStatus.RECOVERING || it.status == SessionStatus.RESTORING }
                ) {
                    app.container.sessionCoordinator.reconcileActiveSessions()
                } else if (running.isNotEmpty()) {
                    val primary = running.minByOrNull { it.deadlineEpochMillis }
                    if (primary != null) {
                        val remaining = TimerCalculator.remainingMillis(primary.deadlineEpochMillis, now)
                        val updated = buildNotification(
                            title = "${primary.vaultNameSnapshot} • ${TimerCalculator.formatCountdown(remaining)}",
                            body = "${primary.appCount} allowed app(s) • Settings & other apps locked",
                        )
                        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                        nm?.notify(NOTIFICATION_ID, updated)
                    }
                }
                delay(15_000L)
            }
        }
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Active Focus Timer Guard",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = "Keeps focus session countdown and Accessibility protection reliable in background."
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(title: String, body: String): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            102,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .build()
    }

    companion object {
        const val ACTION_START_OR_UPDATE = "com.example.action.KEEP_ALIVE_START"
        const val ACTION_STOP = "com.example.action.KEEP_ALIVE_STOP"
        private const val CHANNEL_ID = "invisible_locker_keep_alive"
        private const val NOTIFICATION_ID = 4109
    }
}
