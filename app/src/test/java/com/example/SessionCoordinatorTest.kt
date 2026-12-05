package com.example

import com.example.core.model.CapabilityReport
import com.example.core.model.EnforcementMode
import com.example.core.model.PackageOperationStatus
import com.example.core.model.SessionStatus
import com.example.core.time.Clock
import com.example.domain.model.LockSession
import com.example.domain.model.PermissionStatusRecord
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

        override suspend fun deleteVault(vaultId: String): Result<Unit> {
            vaults.value = vaults.value.filterNot { it.id == vaultId }
            return Result.success(Unit)
        }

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
                                originalState = "VISIBLE_UNBLOCKED",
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
        var protectionHealthy = true
        val failingApply = mutableSetOf<String>()
        val failingRestore = mutableSetOf<String>()
        val uninstalledOnRestore = mutableSetOf<String>()
        val applyCalls = mutableListOf<String>()
        val restoreCalls = mutableListOf<String>()

        override fun applyBlock(packageName: String, mode: EnforcementMode): PackageStateApplyResult {
            applyCalls.add(packageName)
            return if (packageName in failingApply) {
                PackageStateApplyResult(
                    packageName = packageName,
                    originalState = "PROTECTED",
                    changedState = "NONE",
                    verified = false,
                    status = PackageOperationStatus.FAILED,
                    errorCode = "PROTECTED_PACKAGE",
                )
            } else {
                PackageStateApplyResult(
                    packageName = packageName,
                    originalState = "VISIBLE_UNBLOCKED",
                    changedState = mode.name,
                    verified = true,
                    status = PackageOperationStatus.BLOCKED_IN_SESSION,
                )
            }
        }

        override fun restoreBlock(packageName: String, mode: EnforcementMode, originalState: String): PackageStateRestoreResult {
            restoreCalls.add(packageName)
            if (packageName in uninstalledOnRestore) {
                return PackageStateRestoreResult(packageName, verified = true, status = PackageOperationStatus.MISSING, errorCode = "PACKAGE_UNINSTALLED")
            }
            return if (packageName in failingRestore) {
                PackageStateRestoreResult(packageName, verified = false, status = PackageOperationStatus.NEEDS_ATTENTION, errorCode = "RESTORE_RETRY")
            } else {
                PackageStateRestoreResult(packageName, verified = true, status = PackageOperationStatus.RESTORED)
            }
        }

        override fun isProtectionHealthy(mode: EnforcementMode): Boolean = protectionHealthy
    }

    private fun capabilityChecker(
        accessibilityEnabled: Boolean,
        customLauncherDefault: Boolean = false,
        deviceAdminEnabled: Boolean = true,
        notificationsGranted: Boolean = true,
        batteryOptimizationIgnored: Boolean = true,
        backgroundUnrestricted: Boolean = true,
    ): CapabilityChecker = object : CapabilityChecker {
        override fun inspectCapabilities() = CapabilityReport(
            accessibilityServiceEnabled = accessibilityEnabled,
            deviceAdminEnabled = deviceAdminEnabled,
            notificationsGranted = notificationsGranted,
            exactAlarmAccessAvailable = true,
            batteryOptimizationIgnored = batteryOptimizationIgnored,
            backgroundUnrestricted = backgroundUnrestricted,
            customLauncherDefault = customLauncherDefault,
            packageVisibilityConfigured = true,
            bootRecoveryAvailable = true,
            unsupportedReasons = emptyList(),
        )

        override fun buildPermissionStatusRecords(): List<PermissionStatusRecord> = listOf(
            PermissionStatusRecord(
                id = "accessibility_service",
                permissionName = "Accessibility Service",
                currentStatus = if (accessibilityEnabled) "ENABLED" else "DISABLED",
                lastVerifiedAt = 1_700_000_000_000L,
            ),
        )
    }

    @Test
    fun `cannot start Accessibility blocking when AccessibilityService is disabled`() = runTest {
        val clock = FakeClock()
        val vaultRepo = FakeVaultRepository()
        val sessionRepo = FakeSessionRepository()
        val vault = vaultRepo.createVault("Work").getOrThrow()
        vaultRepo.setVaultApps(vault.id, listOf("com.app.one" to "App One"))

        val coordinator = SessionCoordinator(
            vaultRepository = vaultRepo,
            sessionRepository = sessionRepo,
            capabilityChecker = capabilityChecker(accessibilityEnabled = false),
            enforcementController = FakeEnforcementController(),
            timerScheduler = FakeTimerScheduler(),
            notificationController = FakeNotificationController(),
            clock = clock,
        )

        val result = coordinator.startSession(vault.id, 30, EnforcementMode.ACCESSIBILITY_BLOCK)
        assertTrue(result.isFailure)
        assertTrue(sessionRepo.getAllSessions().isEmpty())
    }

    @Test
    fun `V3 permission gate blocks start if Device Admin, Notifications, or Mode B Default Home is missing, while Battery Unrestricted stays optional`() = runTest {
        val clock = FakeClock()
        val vaultRepo = FakeVaultRepository()
        val sessionRepo = FakeSessionRepository()
        val vault = vaultRepo.createVault("Strict Focus").getOrThrow()
        vaultRepo.setVaultApps(vault.id, listOf("com.app.allowed" to "Allowed App"))

        val noAdminCoordinator = SessionCoordinator(
            vaultRepository = vaultRepo,
            sessionRepository = sessionRepo,
            capabilityChecker = capabilityChecker(accessibilityEnabled = true, deviceAdminEnabled = false),
            enforcementController = FakeEnforcementController(),
            timerScheduler = FakeTimerScheduler(),
            notificationController = FakeNotificationController(),
            clock = clock,
        )
        val noAdminRes = noAdminCoordinator.startSession(vault.id, 30, EnforcementMode.ACCESSIBILITY_BLOCK)
        assertTrue(noAdminRes.isFailure)
        assertTrue(noAdminRes.exceptionOrNull()?.message?.contains("Device Admin") == true)

        val noNotifCoordinator = SessionCoordinator(
            vaultRepository = vaultRepo,
            sessionRepository = sessionRepo,
            capabilityChecker = capabilityChecker(accessibilityEnabled = true, notificationsGranted = false),
            enforcementController = FakeEnforcementController(),
            timerScheduler = FakeTimerScheduler(),
            notificationController = FakeNotificationController(),
            clock = clock,
        )
        val notifRes = noNotifCoordinator.startSession(vault.id, 30, EnforcementMode.ACCESSIBILITY_BLOCK)
        assertTrue(notifRes.isFailure)
        assertTrue(notifRes.exceptionOrNull()?.message?.contains("Notifications") == true)

        val noHomeModeBCoordinator = SessionCoordinator(
            vaultRepository = vaultRepo,
            sessionRepository = sessionRepo,
            capabilityChecker = capabilityChecker(accessibilityEnabled = true, customLauncherDefault = false),
            enforcementController = FakeEnforcementController(),
            timerScheduler = FakeTimerScheduler(),
            notificationController = FakeNotificationController(),
            clock = clock,
        )
        val modeBRes = noHomeModeBCoordinator.startSession(vault.id, 30, EnforcementMode.LAUNCHER_AND_ACCESSIBILITY)
        assertTrue(modeBRes.isFailure)
        assertTrue(modeBRes.exceptionOrNull()?.message?.contains("Default Home Launcher") == true)

        assertTrue(sessionRepo.getAllSessions().isEmpty())

        // Battery optimization / background unrestricted is optional: session MUST start even when false.
        val restrictedBatteryCoordinator = SessionCoordinator(
            vaultRepository = vaultRepo,
            sessionRepository = sessionRepo,
            capabilityChecker = capabilityChecker(
                accessibilityEnabled = true,
                batteryOptimizationIgnored = false,
                backgroundUnrestricted = false,
            ),
            enforcementController = FakeEnforcementController(),
            timerScheduler = FakeTimerScheduler(),
            notificationController = FakeNotificationController(),
            clock = clock,
        )
        val batteryOptionalRes = restrictedBatteryCoordinator.startSession(vault.id, 30, EnforcementMode.ACCESSIBILITY_BLOCK)
        assertTrue(batteryOptionalRes.isSuccess)
        assertEquals(SessionStatus.ACTIVE_LOCK, batteryOptionalRes.getOrThrow().status)
    }

    @Test
    fun `prevents overlapping active sessions across two vaults containing the same package`() = runTest {
        val clock = FakeClock()
        val vaultRepo = FakeVaultRepository()
        val sessionRepo = FakeSessionRepository()
        val vault1 = vaultRepo.createVault("Social").getOrThrow()
        val vault2 = vaultRepo.createVault("Evening").getOrThrow()
        vaultRepo.setVaultApps(vault1.id, listOf("com.app.shared" to "Shared App"))
        vaultRepo.setVaultApps(vault2.id, listOf("com.app.shared" to "Shared App"))

        val coordinator = SessionCoordinator(
            vaultRepository = vaultRepo,
            sessionRepository = sessionRepo,
            capabilityChecker = capabilityChecker(accessibilityEnabled = true),
            enforcementController = FakeEnforcementController(),
            timerScheduler = FakeTimerScheduler(),
            notificationController = FakeNotificationController(),
            clock = clock,
        )

        assertTrue(coordinator.startSession(vault1.id, 30, EnforcementMode.ACCESSIBILITY_BLOCK).isSuccess)
        val overlapResult = coordinator.startSession(vault2.id, 30, EnforcementMode.ACCESSIBILITY_BLOCK)
        assertTrue(overlapResult.isFailure)
        assertEquals(1, sessionRepo.getPendingOrActiveSessions().size)
    }

    @Test
    fun `partial apply failure rolls back verified packages and sets FAILED`() = runTest {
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
            capabilityChecker = capabilityChecker(accessibilityEnabled = true),
            enforcementController = enforcement,
            timerScheduler = FakeTimerScheduler(),
            notificationController = FakeNotificationController(),
            clock = clock,
        )

        val res = coordinator.startSession(vault.id, 30, EnforcementMode.ACCESSIBILITY_BLOCK)
        assertTrue(res.isFailure)
        assertEquals(listOf("com.app.one"), enforcement.restoreCalls)
        val saved = sessionRepo.getAllSessions().first()
        assertEquals(SessionStatus.FAILED, saved.status)
    }

    @Test
    fun `deadline restoration verifies packages, handles missing uninstalled apps, and respects scheduled start`() = runTest {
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
            capabilityChecker = capabilityChecker(accessibilityEnabled = true),
            enforcementController = enforcement,
            timerScheduler = scheduler,
            notificationController = notifier,
            clock = clock,
        )

        val scheduledStart = clock.now + 10 * 60_000L
        val started = coordinator.startSession(
            vaultId = vault.id,
            durationMinutes = 15,
            mode = EnforcementMode.ACCESSIBILITY_BLOCK,
            scheduledStartEpochMillis = scheduledStart,
        ).getOrThrow()

        assertEquals(SessionStatus.ACTIVE_LOCK, started.status)
        assertEquals(scheduledStart, started.startedAtEpochMillis)
        assertEquals(scheduledStart + 15 * 60_000L, started.deadlineEpochMillis)

        // Advance before deadline: stays active
        clock.now += 15 * 60_000L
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
    fun `incomplete restoration schedules retry as RECOVERING then marks FAILED when maxRetriesExceeded`() = runTest {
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
            capabilityChecker = capabilityChecker(accessibilityEnabled = true),
            enforcementController = enforcement,
            timerScheduler = scheduler,
            notificationController = notifier,
            clock = clock,
        )

        val started = coordinator.startSession(vault.id, 15, EnforcementMode.ACCESSIBILITY_BLOCK).getOrThrow()
        enforcement.failingRestore.add("com.app.a")
        clock.now += 20 * 60_000L

        coordinator.reconcileActiveSessions(maxRetriesExceeded = false)
        val retrying = sessionRepo.getSession(started.id)
        assertEquals(SessionStatus.RECOVERING, retrying?.status)
        assertTrue(scheduler.retried.contains(started.id))
        assertTrue(notifier.attention.contains("Strict"))

        coordinator.reconcileActiveSessions(maxRetriesExceeded = true)
        val failed = sessionRepo.getSession(started.id)
        assertEquals(SessionStatus.FAILED, failed?.status)
        assertFalse(failed?.status == SessionStatus.COMPLETED)
    }

    @Test
    fun `settings guard records integrity warning, blocks early safeEndSession before deadline, and restores after deadline`() = runTest {
        val clock = FakeClock(1_000_000L)
        val vaultRepo = FakeVaultRepository()
        val sessionRepo = FakeSessionRepository()
        val enforcement = FakeEnforcementController()
        val scheduler = FakeTimerScheduler()

        val vault = vaultRepo.createVault("Deep Work").getOrThrow()
        vaultRepo.setVaultApps(vault.id, listOf("com.app.a" to "App A"))

        val coordinator = SessionCoordinator(
            vaultRepository = vaultRepo,
            sessionRepository = sessionRepo,
            capabilityChecker = capabilityChecker(accessibilityEnabled = true),
            enforcementController = enforcement,
            timerScheduler = scheduler,
            notificationController = FakeNotificationController(),
            clock = clock,
        )

        val started = coordinator.startSession(vault.id, 60, EnforcementMode.ACCESSIBILITY_BLOCK).getOrThrow()
        enforcement.protectionHealthy = false
        clock.now += 5 * 60_000L

        coordinator.reconcileActiveSessions()
        val warned = sessionRepo.getSession(started.id)
        assertEquals(SessionStatus.ACTIVE_LOCK, warned?.status)
        assertTrue(warned?.errorSummary?.contains("Settings Guard") == true)

        // Strict lock: cannot end session before deadline
        val earlyStop = coordinator.safeEndSession(started.id)
        assertTrue(earlyStop.isFailure)
        assertEquals(SessionStatus.ACTIVE_LOCK, sessionRepo.getSession(started.id)?.status)

        // Advance past 60 minute deadline: now restoration succeeds cleanly
        clock.now += 60 * 60_000L
        val ended = coordinator.safeEndSession(started.id).getOrThrow()
        assertEquals(SessionStatus.COMPLETED, ended.status)
        assertTrue(scheduler.cancelled.contains(started.id))
    }

    @Test
    fun `reconcileActiveSessions preserves allowed appResults and heals empty appResults from vault`() = runTest {
        val clock = FakeClock(1_000_000L)
        val vaultRepo = FakeVaultRepository()
        val sessionRepo = FakeSessionRepository()
        val enforcement = FakeEnforcementController()

        val vault = vaultRepo.createVault("DeepFocus").getOrThrow()
        vaultRepo.setVaultApps(
            vault.id,
            listOf("com.app.notes" to "Notes", "com.app.docs" to "Docs"),
        )

        val coordinator = SessionCoordinator(
            vaultRepository = vaultRepo,
            sessionRepository = sessionRepo,
            capabilityChecker = capabilityChecker(accessibilityEnabled = true, customLauncherDefault = true),
            enforcementController = enforcement,
            timerScheduler = FakeTimerScheduler(),
            notificationController = FakeNotificationController(),
            clock = clock,
        )

        val started = coordinator.startSession(vault.id, 60, EnforcementMode.LAUNCHER_AND_ACCESSIBILITY).getOrThrow()
        assertEquals(2, sessionRepo.getSession(started.id)?.appResults?.size)

        // Advance clock and reconcile: allowed apps remain intact
        clock.now += 10 * 60_000L
        coordinator.reconcileActiveSessions()
        assertEquals(2, sessionRepo.getSession(started.id)?.appResults?.size)

        // Simulate legacy session with empty appResults: reconcileActiveSessions heals from vault
        val corrupted = sessionRepo.getSession(started.id)!!.copy(appResults = emptyList(), appCount = 0)
        sessionRepo.upsertSession(corrupted)
        clock.now += 60_000L
        coordinator.reconcileActiveSessions()

        val healed = sessionRepo.getSession(started.id)!!
        assertEquals(2, healed.appResults.size)
        assertEquals(setOf("com.app.notes", "com.app.docs"), healed.appResults.map { it.packageName }.toSet())
    }
}
