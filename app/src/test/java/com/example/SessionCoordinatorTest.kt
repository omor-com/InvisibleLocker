package com.example

import com.example.core.model.CapabilityReport
import com.example.core.model.EnforcementMode
import com.example.core.model.PackageOperationStatus
import com.example.core.model.SessionStatus
import com.example.core.time.Clock
import com.example.domain.model.LockSession
import com.example.domain.model.SessionAppResult
import com.example.domain.model.VaultAppItem
import com.example.domain.model.VaultSummary
import com.example.domain.repository.SessionRepository
import com.example.domain.repository.VaultRepository
import com.example.platform.alarms.TimerScheduler
import com.example.platform.devicepolicy.CapabilityChecker
import com.example.platform.devicepolicy.PackageEnforcementController
import com.example.platform.devicepolicy.PackageStateApplyResult
import com.example.platform.devicepolicy.PackageStateRestoreResult
import com.example.platform.notifications.NotificationController
import com.example.platform.restoration.SessionCoordinator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class SessionCoordinatorTest {

    private class FakeClock(var now: Long = 1_700_000_000_000L) : Clock {
        override fun nowMillis(): Long = now
    }

    private class FakeVaultRepository : VaultRepository {
        val vaults = MutableStateFlow<List<VaultSummary>>(emptyList())

        override fun observeVaults(): Flow<List<VaultSummary>> = vaults
        override fun observeVault(vaultId: String): Flow<VaultSummary?> =
            vaults.map { list -> list.firstOrNull { it.id == vaultId } }
        override fun observeAllVaultApps(): Flow<List<VaultAppItem>> =
            vaults.map { list -> list.flatMap { it.apps } }

        override suspend fun getVault(vaultId: String): VaultSummary? =
            vaults.value.firstOrNull { it.id == vaultId }

        override suspend fun createVault(name: String): Result<VaultSummary> {
            val v = VaultSummary(UUID.randomUUID().toString(), name, 0L, 0L, emptyList())
            vaults.value = vaults.value + v
            return Result.success(v)
        }

        override suspend fun renameVault(vaultId: String, newName: String): Result<Unit> = Result.success(Unit)
        override suspend fun deleteEmptyVault(vaultId: String): Result<Unit> = Result.success(Unit)

        override suspend fun setVaultApps(vaultId: String, selectedApps: List<Pair<String, String>>): Result<Unit> {
            vaults.value = vaults.value.map { v ->
                if (v.id == vaultId) {
                    v.copy(
                        apps = selectedApps.map { (pkg, lbl) ->
                            VaultAppItem(
                                id = UUID.randomUUID().toString(),
                                vaultId = vaultId,
                                packageName = pkg,
                                appLabel = lbl,
                                originalState = "UNMODIFIED",
                                lockerChangedState = "NONE",
                                operationStatus = PackageOperationStatus.READY,
                            )
                        },
                    )
                } else {
                    v
                }
            }
            return Result.success(Unit)
        }

        override suspend fun removeAppFromVault(vaultId: String, packageName: String): Result<Unit> = Result.success(Unit)

        override suspend fun updateVaultAppOperationState(
            id: String,
            originalState: String,
            changedState: String,
            status: PackageOperationStatus,
        ) {
            vaults.value = vaults.value.map { v ->
                v.copy(
                    apps = v.apps.map { app ->
                        if (app.id == id) {
                            app.copy(
                                originalState = originalState,
                                lockerChangedState = changedState,
                                operationStatus = status,
                            )
                        } else {
                            app
                        }
                    },
                )
            }
        }
    }

    private class FakeSessionRepository : SessionRepository {
        val sessions = MutableStateFlow<List<LockSession>>(emptyList())

        override fun observeAllSessions(): Flow<List<LockSession>> = sessions
        override fun observeActiveOrPendingSessions(): Flow<List<LockSession>> =
            sessions.map { list -> list.filter { it.status.isActiveOrPendingRestoration } }
        override fun observeSession(sessionId: String): Flow<LockSession?> =
            sessions.map { list -> list.firstOrNull { it.id == sessionId } }
        override suspend fun getAllSessions(): List<LockSession> = sessions.value
        override suspend fun getPendingOrActiveSessions(): List<LockSession> =
            sessions.value.filter { it.status.isActiveOrPendingRestoration }
        override suspend fun getSession(sessionId: String): LockSession? =
            sessions.value.firstOrNull { it.id == sessionId }
        override suspend fun getActiveSessionForVault(vaultId: String): LockSession? =
            sessions.value.firstOrNull { it.vaultId == vaultId && it.status.isActiveOrPendingRestoration }

        override suspend fun saveSessionWithResults(session: LockSession, results: List<SessionAppResult>) {
            upsertSession(session.copy(appResults = results))
        }

        override suspend fun upsertSession(session: LockSession) {
            val existing = sessions.value.indexOfFirst { it.id == session.id }
            sessions.value = if (existing >= 0) {
                sessions.value.toMutableList().apply { set(existing, session) }
            } else {
                sessions.value + session
            }
        }

        override suspend fun upsertAppResult(result: SessionAppResult) = Unit
    }

    private class FakeTimerScheduler : TimerScheduler {
        val scheduled = mutableListOf<String>()
        val retried = mutableListOf<String>()
        val cancelled = mutableListOf<String>()

        override fun scheduleSessionDeadline(sessionId: String, deadlineEpochMillis: Long, nowEpochMillis: Long) {
            scheduled.add(sessionId)
        }
        override fun scheduleRecoveryRetry(sessionId: String, delayMinutes: Long) {
            retried.add(sessionId)
        }
        override fun cancelSessionSchedule(sessionId: String) {
            cancelled.add(sessionId)
        }
    }

    private class FakeNotificationController : NotificationController {
        val completed = mutableListOf<String>()
        val attention = mutableListOf<String>()
        override fun ensureChannel() = Unit
        override fun notifySessionCompleted(vaultName: String, restoredCount: Int) {
            completed.add(vaultName)
        }
        override fun notifyRestorationAttentionRequired(vaultName: String, reason: String) {
            attention.add(vaultName)
        }
    }

    private class FakeEnforcementController : PackageEnforcementController {
        var authorityIntact = true
        val failingApply = mutableSetOf<String>()
        val failingRestore = mutableSetOf<String>()
        val uninstalledOnRestore = mutableSetOf<String>()
        val applyCalls = mutableListOf<String>()
        val restoreCalls = mutableListOf<String>()

        override fun applyLock(packageName: String, mode: EnforcementMode): PackageStateApplyResult {
            applyCalls.add(packageName)
            return if (packageName in failingApply) {
                PackageStateApplyResult(
                    packageName = packageName,
                    originalState = "CONFLICT",
                    changedState = "NONE",
                    verified = false,
                    status = PackageOperationStatus.CONFLICT,
                    errorCode = "ALREADY_SUSPENDED_EXTERNAL",
                )
            } else {
                PackageStateApplyResult(
                    packageName = packageName,
                    originalState = "NOT_SUSPENDED",
                    changedState = "SUSPENDED",
                    verified = true,
                    status = PackageOperationStatus.LOCKED,
                )
            }
        }

        override fun restoreLock(packageName: String, mode: EnforcementMode, originalState: String): PackageStateRestoreResult {
            restoreCalls.add(packageName)
            if (packageName in uninstalledOnRestore) {
                return PackageStateRestoreResult(packageName, verified = true, status = PackageOperationStatus.MISSING, errorCode = "PACKAGE_UNINSTALLED")
            }
            return if (packageName in failingRestore) {
                PackageStateRestoreResult(packageName, verified = false, status = PackageOperationStatus.STILL_SUSPENDED, errorCode = "UNSUSPEND_VERIFY_FAILED")
            } else {
                PackageStateRestoreResult(packageName, verified = true, status = PackageOperationStatus.RESTORED)
            }
        }

        override fun isAuthorityIntact(mode: EnforcementMode): Boolean = authorityIntact
    }

    private fun capabilityChecker(deviceOwner: Boolean): CapabilityChecker = object : CapabilityChecker {
        override fun inspectCapabilities() = CapabilityReport(
            ordinaryLauncherHidingAvailable = true,
            deviceOwnerAvailable = deviceOwner,
            packageSuspensionAvailable = deviceOwner,
            applicationHidingAvailable = deviceOwner,
            exactAlarmAccessAvailable = true,
            bootRecoveryAvailable = true,
            notificationsGranted = true,
            batteryOptimizationIgnored = true,
            unsupportedReasons = emptyList(),
        )
    }

    @Test
    fun `never silently downgrades requested device owner mode when unavailable`() = runTest {
        val clock = FakeClock()
        val vaultRepo = FakeVaultRepository()
        val sessionRepo = FakeSessionRepository()
        val vault = vaultRepo.createVault("Work").getOrThrow()
        vaultRepo.setVaultApps(vault.id, listOf("com.app.one" to "App One"))

        val coordinator = SessionCoordinator(
            vaultRepository = vaultRepo,
            sessionRepository = sessionRepo,
            capabilityChecker = capabilityChecker(deviceOwner = false),
            enforcementController = FakeEnforcementController(),
            timerScheduler = FakeTimerScheduler(),
            notificationController = FakeNotificationController(),
            clock = clock,
        )

        val result = coordinator.startSession(vault.id, 30, EnforcementMode.DEVICE_OWNER_SUSPEND)
        assertTrue(result.isFailure)
        assertTrue(sessionRepo.getAllSessions().isEmpty())
    }

    @Test
    fun `partial apply failure rolls back only already locked packages`() = runTest {
        val clock = FakeClock()
        val vaultRepo = FakeVaultRepository()
        val sessionRepo = FakeSessionRepository()
        val enforcement = FakeEnforcementController().apply {
            failingApply.add("com.app.two")
        }
        val vault = vaultRepo.createVault("Social").getOrThrow()
        vaultRepo.setVaultApps(vault.id, listOf("com.app.one" to "One", "com.app.two" to "Two"))

        val coordinator = SessionCoordinator(
            vaultRepository = vaultRepo,
            sessionRepository = sessionRepo,
            capabilityChecker = capabilityChecker(deviceOwner = true),
            enforcementController = enforcement,
            timerScheduler = FakeTimerScheduler(),
            notificationController = FakeNotificationController(),
            clock = clock,
        )

        val res = coordinator.startSession(vault.id, 30, EnforcementMode.DEVICE_OWNER_SUSPEND)
        assertTrue(res.isFailure)
        assertEquals(listOf("com.app.one"), enforcement.restoreCalls)
        val saved = sessionRepo.getAllSessions().first()
        assertEquals(SessionStatus.FAILED_VALIDATION, saved.status)
    }

    @Test
    fun `deadline restoration verifies each package and handles uninstalled apps`() = runTest {
        val clock = FakeClock(1_000_000L)
        val vaultRepo = FakeVaultRepository()
        val sessionRepo = FakeSessionRepository()
        val enforcement = FakeEnforcementController()
        val scheduler = FakeTimerScheduler()
        val notifier = FakeNotificationController()

        val vault = vaultRepo.createVault("Focus").getOrThrow()
        vaultRepo.setVaultApps(vault.id, listOf("com.app.a" to "App A", "com.app.b" to "App B"))

        val coordinator = SessionCoordinator(
            vaultRepository = vaultRepo,
            sessionRepository = sessionRepo,
            capabilityChecker = capabilityChecker(deviceOwner = true),
            enforcementController = enforcement,
            timerScheduler = scheduler,
            notificationController = notifier,
            clock = clock,
        )

        val started = coordinator.startSession(vault.id, 15, EnforcementMode.DEVICE_OWNER_SUSPEND).getOrThrow()
        assertEquals(SessionStatus.ACTIVE_LOCK, started.status)

        // Before deadline: stays active
        clock.now += 5 * 60_000L
        coordinator.reconcileActiveSessions()
        assertEquals(SessionStatus.ACTIVE_LOCK, sessionRepo.getSession(started.id)?.status)

        // App B uninstalled before deadline; advance past deadline
        enforcement.uninstalledOnRestore.add("com.app.b")
        clock.now += 15 * 60_000L
        coordinator.reconcileActiveSessions()

        val completed = sessionRepo.getSession(started.id)
        assertNotNull(completed)
        assertEquals(SessionStatus.COMPLETED, completed?.status)
        assertEquals(PackageOperationStatus.RESTORED, completed?.appResults?.first { it.packageName == "com.app.a" }?.finalStatus)
        assertEquals(PackageOperationStatus.MISSING, completed?.appResults?.first { it.packageName == "com.app.b" }?.finalStatus)
        assertTrue(scheduler.cancelled.contains(started.id))
        assertTrue(notifier.completed.contains("Focus"))
    }

    @Test
    fun `incomplete restoration schedules retry and never marks session completed`() = runTest {
        val clock = FakeClock(1_000_000L)
        val vaultRepo = FakeVaultRepository()
        val sessionRepo = FakeSessionRepository()
        val enforcement = FakeEnforcementController()
        val scheduler = FakeTimerScheduler()
        val notifier = FakeNotificationController()

        val vault = vaultRepo.createVault("Strict").getOrThrow()
        vaultRepo.setVaultApps(vault.id, listOf("com.app.a" to "App A"))

        val coordinator = SessionCoordinator(
            vaultRepository = vaultRepo,
            sessionRepository = sessionRepo,
            capabilityChecker = capabilityChecker(deviceOwner = true),
            enforcementController = enforcement,
            timerScheduler = scheduler,
            notificationController = notifier,
            clock = clock,
        )

        val started = coordinator.startSession(vault.id, 15, EnforcementMode.DEVICE_OWNER_SUSPEND).getOrThrow()
        enforcement.failingRestore.add("com.app.a")
        clock.now += 20 * 60_000L

        coordinator.reconcileActiveSessions(maxRetriesExceeded = false)
        val retrying = sessionRepo.getSession(started.id)
        assertEquals(SessionStatus.RESTORE_RETRY, retrying?.status)
        assertTrue(scheduler.retried.contains(started.id))
        assertTrue(notifier.attention.contains("Strict"))

        coordinator.reconcileActiveSessions(maxRetriesExceeded = true)
        val attention = sessionRepo.getSession(started.id)
        assertEquals(SessionStatus.RESTORATION_REQUIRED, attention?.status)
        assertFalse(attention?.status == SessionStatus.COMPLETED)
    }

    @Test
    fun `lost device owner authority transitions active session to recovery required`() = runTest {
        val clock = FakeClock(1_000_000L)
        val vaultRepo = FakeVaultRepository()
        val sessionRepo = FakeSessionRepository()
        val enforcement = FakeEnforcementController()
        val notifier = FakeNotificationController()

        val vault = vaultRepo.createVault("Managed").getOrThrow()
        vaultRepo.setVaultApps(vault.id, listOf("com.app.a" to "App A"))

        val coordinator = SessionCoordinator(
            vaultRepository = vaultRepo,
            sessionRepository = sessionRepo,
            capabilityChecker = capabilityChecker(deviceOwner = true),
            enforcementController = enforcement,
            timerScheduler = FakeTimerScheduler(),
            notificationController = notifier,
            clock = clock,
        )

        val started = coordinator.startSession(vault.id, 60, EnforcementMode.DEVICE_OWNER_SUSPEND).getOrThrow()
        enforcement.authorityIntact = false
        clock.now += 5 * 60_000L

        coordinator.reconcileActiveSessions()
        val updated = sessionRepo.getSession(started.id)
        assertEquals(SessionStatus.RECOVERY_REQUIRED, updated?.status)
        assertTrue(notifier.attention.contains("Managed"))
    }
}
