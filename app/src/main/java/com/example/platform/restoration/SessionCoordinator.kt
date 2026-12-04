package com.example.platform.restoration

import com.example.core.datastore.UserPreferencesRepository
import com.example.core.model.EnforcementMode
import com.example.core.model.PackageOperationStatus
import com.example.core.model.SessionStatus
import com.example.core.time.Clock
import com.example.core.time.TimerCalculator
import com.example.core.time.TimerPresets
import com.example.domain.model.LockSession
import com.example.domain.model.SessionAppResult
import com.example.domain.model.VaultSummary
import com.example.domain.repository.SessionRepository
import com.example.domain.repository.VaultRepository
import com.example.platform.alarms.TimerScheduler
import com.example.platform.devicepolicy.CapabilityChecker
import com.example.platform.devicepolicy.PackageEnforcementController
import com.example.platform.notifications.NotificationController
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

class SessionCoordinator(
    private val vaultRepository: VaultRepository,
    private val sessionRepository: SessionRepository,
    private val capabilityChecker: CapabilityChecker,
    private val enforcementController: PackageEnforcementController,
    private val timerScheduler: TimerScheduler,
    private val notificationController: NotificationController,
    private val preferencesRepository: UserPreferencesRepository? = null,
    private val clock: Clock,
) {
    private val stateMutex = Mutex()

    suspend fun startSession(
        vaultId: String,
        durationMinutes: Int,
        mode: EnforcementMode,
    ): Result<LockSession> = stateMutex.withLock {
        if (durationMinutes < TimerPresets.MIN_DURATION_MINUTES || durationMinutes > TimerPresets.MAX_DURATION_MINUTES) {
            return Result.failure(IllegalArgumentException("Duration must be between 1 minute and 7 days."))
        }

        val vault = vaultRepository.getVault(vaultId)
            ?: return Result.failure(NoSuchElementException("Vault not found."))
        if (vault.apps.isEmpty()) {
            return Result.failure(IllegalStateException("Add at least one app to the vault before starting a timer."))
        }
        val existingActive = sessionRepository.getActiveSessionForVault(vaultId)
        if (existingActive != null) {
            return Result.failure(IllegalStateException("This vault already has an active or pending session."))
        }

        // Never silently downgrade a requested strict mode.
        val capabilities = capabilityChecker.inspectCapabilities()
        val modeStatus = capabilities.statusForMode(mode)
        if (modeStatus.name != "AVAILABLE") {
            return Result.failure(
                IllegalStateException("${mode.shortLabel} is ${modeStatus.label.lowercase()} on this device. Choose an available mode."),
            )
        }

        val now = clock.nowMillis()
        val deadline = TimerCalculator.calculateDeadline(now, durationMinutes * 60_000L)
        val sessionId = UUID.randomUUID().toString()

        var session = LockSession(
            id = sessionId,
            vaultId = vault.id,
            vaultNameSnapshot = vault.name,
            startedAtEpochMillis = now,
            deadlineEpochMillis = deadline,
            completedAtEpochMillis = null,
            status = SessionStatus.VALIDATING,
            enforcementMode = mode,
            appCount = vault.apps.size,
            errorSummary = null,
            lastObservedClockMillis = now,
            createdAt = now,
            updatedAt = now,
        )
        sessionRepository.upsertSession(session)

        // Transition to APPLYING_LOCK
        session = session.copy(status = SessionStatus.APPLYING_LOCK, updatedAt = clock.nowMillis())
        sessionRepository.upsertSession(session)

        val appliedResults = mutableListOf<SessionAppResult>()
        val modifiedPairs = mutableListOf<Pair<String, String>>() // vaultAppId to originalState
        var failureReason: String? = null

        for (app in vault.apps) {
            val applyResult = enforcementController.applyLock(app.packageName, mode)
            val resultRow = SessionAppResult(
                id = UUID.randomUUID().toString(),
                sessionId = sessionId,
                packageName = app.packageName,
                appLabel = app.appLabel,
                originalState = applyResult.originalState,
                suspendAttempted = true,
                suspendVerified = applyResult.verified,
                restoreAttempted = false,
                restoreVerified = false,
                finalStatus = applyResult.status,
                lastErrorCode = applyResult.errorCode,
                updatedAt = clock.nowMillis(),
            )
            appliedResults.add(resultRow)

            if (applyResult.verified) {
                modifiedPairs.add(app.id to applyResult.originalState)
                vaultRepository.updateVaultAppOperationState(
                    id = app.id,
                    originalState = applyResult.originalState,
                    changedState = applyResult.changedState,
                    status = PackageOperationStatus.LOCKED,
                )
            } else {
                failureReason = "${app.appLabel}: ${applyResult.errorCode ?: applyResult.status.name}"
                break
            }
        }

        if (failureReason != null || appliedResults.none { it.suspendVerified }) {
            // Partial or full failure -> rollback ONLY operations successfully applied by this session.
            val partialSession = session.copy(
                status = SessionStatus.PARTIALLY_APPLIED,
                errorSummary = failureReason ?: "No selected apps could be locked.",
                updatedAt = clock.nowMillis(),
            )
            sessionRepository.saveSessionWithResults(partialSession, appliedResults)

            val rolledBackSession = rollbackModifiedPackages(
                session = partialSession,
                vault = vault,
                results = appliedResults,
            )
            return Result.failure(
                IllegalStateException(rolledBackSession.errorSummary ?: "Lock could not be verified and was rolled back."),
            )
        }

        val activeSession = session.copy(
            status = SessionStatus.ACTIVE_LOCK,
            updatedAt = clock.nowMillis(),
            appResults = appliedResults,
        )
        sessionRepository.saveSessionWithResults(activeSession, appliedResults)
        timerScheduler.scheduleSessionDeadline(activeSession.id, activeSession.deadlineEpochMillis, now)
        return Result.success(activeSession)
    }

    suspend fun reconcileActiveSessions(maxRetriesExceeded: Boolean = false) = stateMutex.withLock {
        val pending = sessionRepository.getPendingOrActiveSessions()
        val now = clock.nowMillis()

        for (session in pending) {
            val authorityOk = enforcementController.isAuthorityIntact(session.enforcementMode)
            if (!authorityOk && session.status == SessionStatus.ACTIVE_LOCK) {
                val broken = session.copy(
                    status = SessionStatus.RECOVERY_REQUIRED,
                    errorSummary = "Device Owner authority was removed before the deadline. Manual device settings verification may be required.",
                    updatedAt = now,
                )
                sessionRepository.upsertSession(broken)
                notifyIfEnabled(broken.vaultNameSnapshot, broken.errorSummary ?: "Authority lost", isComplete = false, restoredCount = 0)
                continue
            }

            // Detect significant backwards clock change (> 5 minutes earlier than last observed clock)
            val clockJumpSummary = if (now + 5 * 60_000L < session.lastObservedClockMillis) {
                "System clock moved backwards since session start; persisted deadline remains unchanged."
            } else {
                session.errorSummary
            }

            if (now >= session.deadlineEpochMillis ||
                session.status in setOf(
                    SessionStatus.RESTORING,
                    SessionStatus.PARTIALLY_APPLIED,
                    SessionStatus.RESTORE_RETRY,
                )
            ) {
                restoreSessionInternal(session.copy(errorSummary = clockJumpSummary), maxRetriesExceeded)
            } else if (session.status == SessionStatus.ACTIVE_LOCK) {
                // Re-arm scheduler on boot/time-change/app-launch and update observed clock watermark.
                val updatedClock = maxOf(session.lastObservedClockMillis, now)
                if (updatedClock != session.lastObservedClockMillis || clockJumpSummary != session.errorSummary) {
                    sessionRepository.upsertSession(
                        session.copy(
                            lastObservedClockMillis = updatedClock,
                            errorSummary = clockJumpSummary,
                            updatedAt = now,
                        ),
                    )
                }
                timerScheduler.scheduleSessionDeadline(session.id, session.deadlineEpochMillis, now)
            }
        }
    }

    suspend fun retryRestorationNow(sessionId: String): Result<LockSession> = stateMutex.withLock {
        val session = sessionRepository.getSession(sessionId)
            ?: return Result.failure(NoSuchElementException("Session not found."))
        val updated = restoreSessionInternal(session, maxRetriesExceeded = false)
        return Result.success(updated)
    }

    private suspend fun rollbackModifiedPackages(
        session: LockSession,
        vault: VaultSummary,
        results: List<SessionAppResult>,
    ): LockSession {
        val restoring = session.copy(status = SessionStatus.RESTORING, updatedAt = clock.nowMillis())
        sessionRepository.upsertSession(restoring)

        val vaultAppByPkg = vault.apps.associateBy { it.packageName }
        val updatedResults = results.map { row ->
            if (!row.suspendVerified) {
                row
            } else {
                val restoreRes = enforcementController.restoreLock(
                    packageName = row.packageName,
                    mode = session.enforcementMode,
                    originalState = row.originalState,
                )
                vaultAppByPkg[row.packageName]?.let { vApp ->
                    vaultRepository.updateVaultAppOperationState(
                        id = vApp.id,
                        originalState = "UNMODIFIED",
                        changedState = "NONE",
                        status = if (restoreRes.verified) PackageOperationStatus.READY else PackageOperationStatus.NEEDS_ATTENTION,
                    )
                }
                row.copy(
                    restoreAttempted = true,
                    restoreVerified = restoreRes.verified,
                    finalStatus = restoreRes.status,
                    lastErrorCode = restoreRes.errorCode ?: row.lastErrorCode,
                    updatedAt = clock.nowMillis(),
                )
            }
        }

        val rollbackClean = updatedResults.filter { it.suspendVerified }.all { it.restoreVerified }
        val finalSession = restoring.copy(
            status = if (rollbackClean) SessionStatus.FAILED_VALIDATION else SessionStatus.RESTORATION_REQUIRED,
            completedAtEpochMillis = if (rollbackClean) clock.nowMillis() else null,
            updatedAt = clock.nowMillis(),
            appResults = updatedResults,
        )
        sessionRepository.saveSessionWithResults(finalSession, updatedResults)
        return finalSession
    }

    private suspend fun restoreSessionInternal(
        session: LockSession,
        maxRetriesExceeded: Boolean,
    ): LockSession {
        val now = clock.nowMillis()
        val vault = vaultRepository.getVault(session.vaultId)
        val vaultAppByPkg = vault?.apps.orEmpty().associateBy { it.packageName }

        val restoring = session.copy(
            status = SessionStatus.RESTORING,
            updatedAt = now,
        )
        sessionRepository.upsertSession(restoring)

        val updatedResults = session.appResults.map { row ->
            if (!row.suspendVerified || row.restoreVerified) {
                row
            } else {
                val restore = enforcementController.restoreLock(
                    packageName = row.packageName,
                    mode = session.enforcementMode,
                    originalState = row.originalState,
                )
                vaultAppByPkg[row.packageName]?.let { vApp ->
                    val newStatus = if (restore.verified) {
                        PackageOperationStatus.READY
                    } else {
                        PackageOperationStatus.NEEDS_ATTENTION
                    }
                    vaultRepository.updateVaultAppOperationState(
                        id = vApp.id,
                        originalState = if (restore.verified) "UNMODIFIED" else vApp.originalState,
                        changedState = if (restore.verified) "NONE" else vApp.lockerChangedState,
                        status = newStatus,
                    )
                }
                row.copy(
                    restoreAttempted = true,
                    restoreVerified = restore.verified,
                    finalStatus = restore.status,
                    lastErrorCode = restore.errorCode,
                    updatedAt = clock.nowMillis(),
                )
            }
        }

        val allVerified = updatedResults.all { !it.suspendVerified || it.restoreVerified }
        val finishedAt = clock.nowMillis()

        val finalStatus = when {
            allVerified -> SessionStatus.COMPLETED
            maxRetriesExceeded -> SessionStatus.RESTORATION_REQUIRED
            else -> SessionStatus.RESTORE_RETRY
        }

        val errorSummary = if (allVerified) {
            null
        } else {
            val failedApps = updatedResults.filter { it.suspendVerified && !it.restoreVerified }
            "${failedApps.size} app(s) still require restoration (${failedApps.joinToString { it.appLabel }})."
        }

        val finalSession = restoring.copy(
            status = finalStatus,
            completedAtEpochMillis = if (allVerified) finishedAt else null,
            errorSummary = errorSummary,
            updatedAt = finishedAt,
            appResults = updatedResults,
        )
        sessionRepository.saveSessionWithResults(finalSession, updatedResults)

        if (allVerified) {
            timerScheduler.cancelSessionSchedule(finalSession.id)
            val restoredCount = updatedResults.count { it.suspendVerified }
            notifyIfEnabled(
                vaultName = finalSession.vaultNameSnapshot,
                reason = "",
                isComplete = true,
                restoredCount = restoredCount,
            )
        } else {
            if (!maxRetriesExceeded) {
                timerScheduler.scheduleRecoveryRetry(finalSession.id, delayMinutes = 5)
            }
            notifyIfEnabled(
                vaultName = finalSession.vaultNameSnapshot,
                reason = errorSummary ?: "Incomplete restoration",
                isComplete = false,
                restoredCount = 0,
            )
        }
        return finalSession
    }

    private suspend fun notifyIfEnabled(
        vaultName: String,
        reason: String,
        isComplete: Boolean,
        restoredCount: Int,
    ) {
        val enabled = preferencesRepository?.preferences?.first()?.notificationsEnabled ?: true
        if (!enabled) return
        if (isComplete) {
            notificationController.notifySessionCompleted(vaultName, restoredCount)
        } else {
            notificationController.notifyRestorationAttentionRequired(vaultName, reason)
        }
    }
}
