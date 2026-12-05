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
import com.example.domain.repository.PermissionStatusRepository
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
    private val permissionStatusRepository: PermissionStatusRepository? = null,
    private val preferencesRepository: UserPreferencesRepository? = null,
    private val keepAliveController: SessionKeepAliveController? = null,
    private val clock: Clock,
) {
    private val stateMutex = Mutex()

    suspend fun startSession(
        vaultId: String,
        durationMinutes: Int,
        mode: EnforcementMode,
        scheduledStartEpochMillis: Long? = null,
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

        // Prevent duplicate / overlapping active sessions across multiple vaults for the same package.
        val activeSessions = sessionRepository.getPendingOrActiveSessions()
        val busyPackages = activeSessions
            .flatMap { it.appResults.map { res -> res.packageName } }
            .toSet()
        val overlap = vault.apps.firstOrNull { it.packageName in busyPackages }
        if (overlap != null) {
            return Result.failure(
                IllegalStateException("${overlap.appLabel} is already in another active session."),
            )
        }

        // V3 Strict Pre-Start Permission Gate: verify all mandatory permissions before starting.
        val capabilities = capabilityChecker.inspectCapabilities()
        permissionStatusRepository?.upsertPermissionStatuses(capabilityChecker.buildPermissionStatusRecords())
        val missingReasons = buildList {
            if (!capabilities.accessibilityServiceEnabled) {
                add("Accessibility Service")
            }
            if (!capabilities.deviceAdminEnabled) {
                add("Device Admin Uninstall Protection")
            }
            if (!capabilities.notificationsGranted) {
                add("Notifications")
            }
            if (mode == EnforcementMode.LAUNCHER_AND_ACCESSIBILITY && !capabilities.customLauncherDefault) {
                add("Default Home Launcher (Mode B)")
            }
        }
        if (missingReasons.isNotEmpty()) {
            return Result.failure(
                IllegalStateException(
                    "Missing required permissions before starting: ${missingReasons.joinToString(", ")}. Grant them in the gate above.",
                ),
            )
        }

        val now = clock.nowMillis()
        val effectiveStart = scheduledStartEpochMillis?.takeIf { it > now } ?: now
        val deadline = TimerCalculator.calculateDeadline(effectiveStart, durationMinutes * 60_000L)
        val sessionId = UUID.randomUUID().toString()

        var session = LockSession(
            id = sessionId,
            vaultId = vault.id,
            vaultNameSnapshot = vault.name,
            startedAtEpochMillis = effectiveStart,
            deadlineEpochMillis = deadline,
            completedAtEpochMillis = null,
            status = SessionStatus.VALIDATING,
            enforcementMode = mode,
            appCount = vault.apps.size,
            errorSummary = null,
            lastObservedClockMillis = now,
            createdAt = now,
            updatedAt = now,
            scheduledStartEpochMillis = scheduledStartEpochMillis?.takeIf { it > now },
        )
        sessionRepository.upsertSession(session)

        // Transition to APPLYING_BLOCK
        session = session.copy(status = SessionStatus.APPLYING_BLOCK, updatedAt = clock.nowMillis())
        sessionRepository.upsertSession(session)

        val appliedResults = mutableListOf<SessionAppResult>()
        var failureReason: String? = null

        for (app in vault.apps) {
            val applyResult = enforcementController.applyBlock(app.packageName, mode)
            val checkedAt = clock.nowMillis()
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
                updatedAt = checkedAt,
                blockingStatus = if (applyResult.verified) "ACTIVE" else "FAILED",
                restorationStatus = "PENDING",
                lastCheckedAt = checkedAt,
            )
            appliedResults.add(resultRow)

            if (applyResult.verified) {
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
            val failedSession = rollbackModifiedPackages(
                session = session.copy(
                    status = SessionStatus.RESTORING,
                    errorSummary = failureReason ?: "No selected apps could be protected.",
                    updatedAt = clock.nowMillis(),
                ),
                vault = vault,
                results = appliedResults,
            )
            return Result.failure(
                IllegalStateException(failedSession.errorSummary ?: "Session validation failed."),
            )
        }

        val activeSession = session.copy(
            status = SessionStatus.ACTIVE_LOCK,
            updatedAt = clock.nowMillis(),
            appResults = appliedResults,
        )
        sessionRepository.saveSessionWithResults(activeSession, appliedResults)
        timerScheduler.scheduleSessionDeadline(activeSession.id, activeSession.deadlineEpochMillis, now)
        keepAliveController?.syncKeepAlive(sessionRepository.getPendingOrActiveSessions())
        return Result.success(activeSession)
    }

    suspend fun reconcileActiveSessions(maxRetriesExceeded: Boolean = false) = stateMutex.withLock {
        val pending = sessionRepository.getPendingOrActiveSessions()
        val now = clock.nowMillis()
        permissionStatusRepository?.upsertPermissionStatuses(capabilityChecker.buildPermissionStatusRecords())

        for (session in pending) {
            val clockJumpSummary = if (now + 5 * 60_000L < session.lastObservedClockMillis) {
                "System clock moved backwards since session start; persisted deadline remains unchanged."
            } else {
                session.errorSummary
            }

            if (now >= session.deadlineEpochMillis ||
                session.status in setOf(SessionStatus.RESTORING, SessionStatus.RECOVERING)
            ) {
                restoreSessionInternal(session.copy(errorSummary = clockJumpSummary), maxRetriesExceeded)
            } else if (session.status == SessionStatus.ACTIVE_LOCK) {
                var workingSession = session
                if (workingSession.appResults.isEmpty()) {
                    val vault = vaultRepository.getVault(workingSession.vaultId)
                    if (vault != null && vault.apps.isNotEmpty()) {
                        val healedResults = vault.apps.map { vApp ->
                            SessionAppResult(
                                id = UUID.randomUUID().toString(),
                                sessionId = workingSession.id,
                                packageName = vApp.packageName,
                                appLabel = vApp.appLabel,
                                originalState = vApp.originalState,
                                suspendAttempted = true,
                                suspendVerified = true,
                                restoreAttempted = false,
                                restoreVerified = false,
                                finalStatus = PackageOperationStatus.BLOCKED_IN_SESSION,
                                lastErrorCode = null,
                                updatedAt = now,
                                blockingStatus = "ACTIVE",
                                restorationStatus = "PENDING",
                                lastCheckedAt = now,
                            )
                        }
                        workingSession = workingSession.copy(
                            appCount = healedResults.size,
                            appResults = healedResults,
                            updatedAt = now,
                        )
                        sessionRepository.saveSessionWithResults(workingSession, healedResults)
                    }
                }
                val healthy = enforcementController.isProtectionHealthy(workingSession.enforcementMode)
                val updatedWarning = if (!healthy) {
                    "Settings Guard: Protection service became unavailable during this active session."
                } else {
                    clockJumpSummary
                }
                val updatedClock = maxOf(workingSession.lastObservedClockMillis, now)
                if (updatedClock != workingSession.lastObservedClockMillis || updatedWarning != workingSession.errorSummary) {
                    sessionRepository.upsertSession(
                        workingSession.copy(
                            lastObservedClockMillis = updatedClock,
                            errorSummary = updatedWarning,
                            updatedAt = now,
                        ),
                    )
                }
                timerScheduler.scheduleSessionDeadline(workingSession.id, workingSession.deadlineEpochMillis, now)
            }
        }
        keepAliveController?.syncKeepAlive(sessionRepository.getPendingOrActiveSessions())
    }

    suspend fun retryRestorationNow(sessionId: String): Result<LockSession> = stateMutex.withLock {
        val session = sessionRepository.getSession(sessionId)
            ?: return Result.failure(NoSuchElementException("Session not found."))
        val updated = restoreSessionInternal(session, maxRetriesExceeded = false)
        return Result.success(updated)
    }

    /**
     * Post-deadline recovery path: ends and cleans up sessions ONLY after their deadline has
     * elapsed or if restoration is stuck in RECOVERING/RESTORING/FAILED. Active running timers
     * cannot be stopped early before `deadlineEpochMillis`.
     */
    suspend fun safeEndSession(sessionId: String): Result<LockSession> = stateMutex.withLock {
        val session = sessionRepository.getSession(sessionId)
            ?: return Result.failure(NoSuchElementException("Session not found."))
        val now = clock.nowMillis()
        if (session.status == SessionStatus.ACTIVE_LOCK && now < session.deadlineEpochMillis) {
            return Result.failure(
                IllegalStateException(
                    "Timer is strictly locked until ${TimerCalculator.formatDateTime(session.deadlineEpochMillis)} and cannot be stopped early.",
                ),
            )
        }
        val restored = restoreSessionInternal(
            session = session.copy(
                errorSummary = "Recovered after timer completion.",
            ),
            maxRetriesExceeded = false,
        )
        keepAliveController?.syncKeepAlive(sessionRepository.getPendingOrActiveSessions())
        return Result.success(restored)
    }

    private suspend fun rollbackModifiedPackages(
        session: LockSession,
        vault: VaultSummary,
        results: List<SessionAppResult>,
    ): LockSession {
        val vaultAppByPkg = vault.apps.associateBy { it.packageName }
        val updatedResults = results.map { row ->
            if (!row.suspendVerified) {
                row
            } else {
                val restoreRes = enforcementController.restoreBlock(
                    packageName = row.packageName,
                    mode = session.enforcementMode,
                    originalState = row.originalState,
                )
                vaultAppByPkg[row.packageName]?.let { vApp ->
                    vaultRepository.updateVaultAppOperationState(
                        id = vApp.id,
                        originalState = "VISIBLE_UNBLOCKED",
                        changedState = "NONE",
                        status = if (restoreRes.verified) PackageOperationStatus.READY else PackageOperationStatus.NEEDS_ATTENTION,
                    )
                }
                val ts = clock.nowMillis()
                row.copy(
                    restoreAttempted = true,
                    restoreVerified = restoreRes.verified,
                    finalStatus = restoreRes.status,
                    lastErrorCode = restoreRes.errorCode ?: row.lastErrorCode,
                    updatedAt = ts,
                    restorationStatus = if (restoreRes.verified) "RESTORED" else "FAILED",
                    lastCheckedAt = ts,
                )
            }
        }

        val rollbackClean = updatedResults.filter { it.suspendVerified }.all { it.restoreVerified }
        val finalSession = session.copy(
            status = if (rollbackClean) SessionStatus.FAILED else SessionStatus.RECOVERING,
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
                val restore = enforcementController.restoreBlock(
                    packageName = row.packageName,
                    mode = session.enforcementMode,
                    originalState = row.originalState,
                )
                vaultAppByPkg[row.packageName]?.let { vApp ->
                    vaultRepository.updateVaultAppOperationState(
                        id = vApp.id,
                        originalState = "VISIBLE_UNBLOCKED",
                        changedState = "NONE",
                        status = if (restore.verified) PackageOperationStatus.READY else PackageOperationStatus.NEEDS_ATTENTION,
                    )
                }
                val ts = clock.nowMillis()
                row.copy(
                    restoreAttempted = true,
                    restoreVerified = restore.verified,
                    finalStatus = restore.status,
                    lastErrorCode = restore.errorCode,
                    updatedAt = ts,
                    blockingStatus = if (restore.verified) "ENDED" else row.blockingStatus,
                    restorationStatus = if (restore.verified) restore.status.name else "NEEDS_ATTENTION",
                    lastCheckedAt = ts,
                )
            }
        }

        val allVerified = updatedResults.all { !it.suspendVerified || it.restoreVerified }
        val finishedAt = clock.nowMillis()

        val finalStatus = when {
            allVerified -> SessionStatus.COMPLETED
            maxRetriesExceeded -> SessionStatus.FAILED
            else -> SessionStatus.RECOVERING
        }

        val errorSummary = if (allVerified) {
            session.errorSummary?.takeIf { it.startsWith("Ended safely") }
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
