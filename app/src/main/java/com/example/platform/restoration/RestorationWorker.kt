package com.example.platform.restoration

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.InvisibleLockerApplication
import com.example.core.model.SessionStatus

class RestorationWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? InvisibleLockerApplication
            ?: return Result.failure()

        return try {
            val exceeded = runAttemptCount >= MAX_ATTEMPTS
            app.container.sessionCoordinator.reconcileActiveSessions(maxRetriesExceeded = exceeded)

            val stillNeedsRetry = app.container.sessionRepository
                .getPendingOrActiveSessions()
                .any { it.status == SessionStatus.RECOVERING || it.status == SessionStatus.RESTORING }

            if (stillNeedsRetry && !exceeded) {
                Result.retry()
            } else {
                Result.success()
            }
        } catch (_: Exception) {
            if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val KEY_SESSION_ID = "session_id"
        const val KEY_REASON = "reason"
        private const val MAX_ATTEMPTS = 4
    }
}
