package com.example.data.repository

import com.example.core.model.EnforcementMode
import com.example.core.model.PackageOperationStatus
import com.example.core.model.SessionStatus
import com.example.core.time.Clock
import com.example.data.dao.LockSessionDao
import com.example.data.dao.PermissionStatusDao
import com.example.data.dao.VaultDao
import com.example.data.entity.LockSessionEntity
import com.example.data.entity.PermissionStatusEntity
import com.example.data.entity.SessionAppResultEntity
import com.example.data.entity.VaultAppEntity
import com.example.data.entity.VaultEntity
import com.example.domain.model.LockSession
import com.example.domain.model.PermissionStatusRecord
import com.example.domain.model.SessionAppResult
import com.example.domain.model.VaultAppItem
import com.example.domain.model.VaultSummary
import com.example.domain.repository.PermissionStatusRepository
import com.example.domain.repository.SessionRepository
import com.example.domain.repository.VaultRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

class RoomVaultRepository(
    private val vaultDao: VaultDao,
    private val sessionDao: LockSessionDao,
    private val clock: Clock,
) : VaultRepository {

    override fun observeVaults(): Flow<List<VaultSummary>> {
        return combine(
            vaultDao.observeVaults(),
            vaultDao.observeAllVaultApps(),
            sessionDao.observePendingOrActiveSessions(),
        ) { vaults, apps, activeSessions ->
            val appsByVault = apps.groupBy { it.vaultId }
            val sessionByVault = activeSessions.associateBy { it.vaultId }
            vaults.map { vault ->
                val activeSessionEntity = sessionByVault[vault.id]
                vault.toDomain(
                    apps = appsByVault[vault.id].orEmpty().map { it.toDomain() },
                    activeSession = activeSessionEntity?.toDomain(emptyList()),
                )
            }
        }
    }

    override fun observeVault(vaultId: String): Flow<VaultSummary?> {
        return combine(
            vaultDao.observeVaultById(vaultId),
            vaultDao.observeVaultApps(vaultId),
            sessionDao.observePendingOrActiveSessions(),
        ) { vault, apps, activeSessions ->
            vault ?: return@combine null
            val activeSession = activeSessions.firstOrNull { it.vaultId == vaultId }?.toDomain(emptyList())
            vault.toDomain(
                apps = apps.map { it.toDomain() },
                activeSession = activeSession,
            )
        }
    }

    override fun observeAllVaultApps(): Flow<List<VaultAppItem>> {
        return vaultDao.observeAllVaultApps().map { list -> list.map { it.toDomain() } }
    }

    override suspend fun getVault(vaultId: String): VaultSummary? {
        val vault = vaultDao.getVaultById(vaultId) ?: return null
        val apps = vaultDao.getVaultApps(vaultId).map { it.toDomain() }
        val activeSession = sessionDao.getActiveSessionForVault(vaultId)?.let { entity ->
            val results = sessionDao.getSessionAppResults(entity.id).map { it.toDomain() }
            entity.toDomain(results)
        }
        return vault.toDomain(apps, activeSession)
    }

    override suspend fun createVault(name: String): Result<VaultSummary> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Vault name cannot be empty."))
        }
        if (trimmed.length > 40) {
            return Result.failure(IllegalArgumentException("Vault name must be 40 characters or fewer."))
        }
        val now = clock.nowMillis()
        val entity = VaultEntity(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            createdAt = now,
            updatedAt = now,
        )
        vaultDao.insertVault(entity)
        return Result.success(entity.toDomain(emptyList(), null))
    }

    override suspend fun renameVault(vaultId: String, newName: String): Result<Unit> {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Vault name cannot be empty."))
        }
        if (trimmed.length > 40) {
            return Result.failure(IllegalArgumentException("Vault name must be 40 characters or fewer."))
        }
        val activeSession = sessionDao.getActiveSessionForVault(vaultId)
        if (activeSession != null) {
            return Result.failure(IllegalStateException("Vault cannot be renamed while locked until restoration."))
        }
        val vault = vaultDao.getVaultById(vaultId)
            ?: return Result.failure(NoSuchElementException("Vault not found."))
        vaultDao.updateVault(vault.copy(name = trimmed, updatedAt = clock.nowMillis()))
        return Result.success(Unit)
    }

    override suspend fun deleteVault(vaultId: String): Result<Unit> {
        val activeSession = sessionDao.getActiveSessionForVault(vaultId)
        if (activeSession != null) {
            return Result.failure(IllegalStateException("Cannot delete a vault while it has an active or pending session."))
        }
        vaultDao.deleteVaultById(vaultId)
        return Result.success(Unit)
    }

    override suspend fun setVaultApps(
        vaultId: String,
        selectedApps: List<Pair<String, String>>,
    ): Result<Unit> {
        val activeSession = sessionDao.getActiveSessionForVault(vaultId)
        if (activeSession != null) {
            return Result.failure(IllegalStateException("Vault is locked until the timer finishes and restoration completes."))
        }
        vaultDao.getVaultById(vaultId)
            ?: return Result.failure(NoSuchElementException("Vault not found."))

        val now = clock.nowMillis()
        val distinctApps = selectedApps.distinctBy { it.first }
        val currentByPackage = vaultDao.getVaultApps(vaultId).associateBy { it.packageName }
        val newEntities = distinctApps.map { (pkg, label) ->
            val prev = currentByPackage[pkg]
            VaultAppEntity(
                id = prev?.id ?: UUID.randomUUID().toString(),
                vaultId = vaultId,
                packageName = pkg,
                appLabelSnapshot = label,
                originalState = prev?.originalState ?: "VISIBLE",
                lockerChangedState = prev?.lockerChangedState ?: "NONE",
                operationStatus = PackageOperationStatus.READY.name,
                addedAt = prev?.addedAt?.takeIf { it > 0L } ?: now,
            )
        }
        vaultDao.replaceVaultApps(vaultId, newEntities, now)
        return Result.success(Unit)
    }

    override suspend fun removeAppFromVault(vaultId: String, packageName: String): Result<Unit> {
        val activeSession = sessionDao.getActiveSessionForVault(vaultId)
        if (activeSession != null) {
            return Result.failure(IllegalStateException("Vault is locked until restoration completes."))
        }
        vaultDao.removePackageFromVault(vaultId, packageName)
        vaultDao.getVaultById(vaultId)?.let { vault ->
            vaultDao.updateVault(vault.copy(updatedAt = clock.nowMillis()))
        }
        return Result.success(Unit)
    }

    override suspend fun updateVaultAppOperationState(
        id: String,
        originalState: String,
        changedState: String,
        status: PackageOperationStatus,
    ) {
        vaultDao.updateVaultAppState(
            id = id,
            originalState = originalState,
            changedState = changedState,
            status = status.name,
        )
    }
}

class RoomSessionRepository(
    private val sessionDao: LockSessionDao,
) : SessionRepository {

    override fun observeAllSessions(): Flow<List<LockSession>> {
        return combine(
            sessionDao.observeAllSessions(),
            sessionDao.observeAllSessionAppResults(),
        ) { sessions, results ->
            val bySession = results.groupBy { it.sessionId }
            sessions.map { entity ->
                entity.toDomain(bySession[entity.id].orEmpty().map { it.toDomain() })
            }
        }
    }

    override fun observeActiveOrPendingSessions(): Flow<List<LockSession>> {
        return combine(
            sessionDao.observePendingOrActiveSessions(),
            sessionDao.observeAllSessionAppResults(),
        ) { sessions, results ->
            val bySession = results.groupBy { it.sessionId }
            sessions.map { entity ->
                entity.toDomain(bySession[entity.id].orEmpty().map { it.toDomain() })
            }
        }
    }

    override fun observeSession(sessionId: String): Flow<LockSession?> {
        return combine(
            sessionDao.observeSessionById(sessionId),
            sessionDao.observeSessionAppResults(sessionId),
        ) { session, results ->
            session?.toDomain(results.map { it.toDomain() })
        }
    }

    override suspend fun getAllSessions(): List<LockSession> {
        return sessionDao.getAllSessions().map { entity ->
            val results = sessionDao.getSessionAppResults(entity.id).map { it.toDomain() }
            entity.toDomain(results)
        }
    }

    override suspend fun getPendingOrActiveSessions(): List<LockSession> {
        return sessionDao.getPendingOrActiveSessions().map { entity ->
            val results = sessionDao.getSessionAppResults(entity.id).map { it.toDomain() }
            entity.toDomain(results)
        }
    }

    override suspend fun getSession(sessionId: String): LockSession? {
        val entity = sessionDao.getSessionById(sessionId) ?: return null
        val results = sessionDao.getSessionAppResults(sessionId).map { it.toDomain() }
        return entity.toDomain(results)
    }

    override suspend fun getActiveSessionForVault(vaultId: String): LockSession? {
        val entity = sessionDao.getActiveSessionForVault(vaultId) ?: return null
        val results = sessionDao.getSessionAppResults(entity.id).map { it.toDomain() }
        return entity.toDomain(results)
    }

    override suspend fun saveSessionWithResults(
        session: LockSession,
        results: List<SessionAppResult>,
    ) {
        sessionDao.saveSessionWithResults(
            session = session.toEntity(),
            results = results.map { it.toEntity() },
        )
    }

    override suspend fun upsertSession(session: LockSession) {
        sessionDao.upsertSession(session.toEntity())
    }

    override suspend fun upsertAppResult(result: SessionAppResult) {
        sessionDao.upsertAppResult(result.toEntity())
    }
}

class RoomPermissionStatusRepository(
    private val dao: PermissionStatusDao,
) : PermissionStatusRepository {
    override fun observePermissionStatuses(): Flow<List<PermissionStatusRecord>> {
        return dao.observeAllStatuses().map { list ->
            list.map {
                PermissionStatusRecord(
                    id = it.id,
                    permissionName = it.permissionName,
                    currentStatus = it.currentStatus,
                    lastVerifiedAt = it.lastVerifiedAt,
                )
            }
        }
    }

    override suspend fun upsertPermissionStatuses(statuses: List<PermissionStatusRecord>) {
        dao.upsertStatuses(
            statuses.map {
                PermissionStatusEntity(
                    id = it.id,
                    permissionName = it.permissionName,
                    currentStatus = it.currentStatus,
                    lastVerifiedAt = it.lastVerifiedAt,
                )
            },
        )
    }
}

private fun VaultEntity.toDomain(apps: List<VaultAppItem>, activeSession: LockSession?): VaultSummary {
    return VaultSummary(
        id = id,
        name = name,
        createdAt = createdAt,
        updatedAt = updatedAt,
        apps = apps,
        activeSession = activeSession,
    )
}

private fun VaultAppEntity.toDomain(): VaultAppItem {
    val status = PackageOperationStatus.entries.firstOrNull { it.name == operationStatus }
        ?: PackageOperationStatus.READY
    return VaultAppItem(
        id = id,
        vaultId = vaultId,
        packageName = packageName,
        appLabel = appLabelSnapshot,
        originalState = originalState,
        lockerChangedState = lockerChangedState,
        operationStatus = status,
        addedAt = addedAt,
    )
}

private fun LockSessionEntity.toDomain(appResults: List<SessionAppResult>): LockSession {
    return LockSession(
        id = id,
        vaultId = vaultId,
        vaultNameSnapshot = vaultNameSnapshot,
        startedAtEpochMillis = startedAtEpochMillis,
        deadlineEpochMillis = deadlineEpochMillis,
        completedAtEpochMillis = completedAtEpochMillis,
        status = SessionStatus.fromPersisted(status),
        enforcementMode = EnforcementMode.fromPersisted(enforcementMode),
        appCount = appCount,
        errorSummary = errorSummary,
        lastObservedClockMillis = lastObservedClockMillis,
        createdAt = createdAt,
        updatedAt = updatedAt,
        scheduledStartEpochMillis = scheduledStartEpochMillis,
        appResults = appResults,
    )
}

private fun LockSession.toEntity(): LockSessionEntity {
    return LockSessionEntity(
        id = id,
        vaultId = vaultId,
        vaultNameSnapshot = vaultNameSnapshot,
        startedAtEpochMillis = startedAtEpochMillis,
        deadlineEpochMillis = deadlineEpochMillis,
        completedAtEpochMillis = completedAtEpochMillis,
        status = status.name,
        enforcementMode = enforcementMode.name,
        appCount = appCount,
        errorSummary = errorSummary,
        lastObservedClockMillis = lastObservedClockMillis,
        createdAt = createdAt,
        updatedAt = updatedAt,
        scheduledStartEpochMillis = scheduledStartEpochMillis,
    )
}

private fun SessionAppResultEntity.toDomain(): SessionAppResult {
    val status = PackageOperationStatus.entries.firstOrNull { it.name == finalStatus }
        ?: PackageOperationStatus.NEEDS_ATTENTION
    return SessionAppResult(
        id = id,
        sessionId = sessionId,
        packageName = packageName,
        appLabel = appLabelSnapshot,
        originalState = originalState,
        suspendAttempted = suspendAttempted,
        suspendVerified = suspendVerified,
        restoreAttempted = restoreAttempted,
        restoreVerified = restoreVerified,
        finalStatus = status,
        lastErrorCode = lastErrorCode,
        updatedAt = updatedAt,
        blockingStatus = blockingStatus,
        restorationStatus = restorationStatus,
        lastCheckedAt = lastCheckedAt,
    )
}

private fun SessionAppResult.toEntity(): SessionAppResultEntity {
    return SessionAppResultEntity(
        id = id,
        sessionId = sessionId,
        packageName = packageName,
        appLabelSnapshot = appLabel,
        originalState = originalState,
        suspendAttempted = suspendAttempted,
        suspendVerified = suspendVerified,
        restoreAttempted = restoreAttempted,
        restoreVerified = restoreVerified,
        finalStatus = finalStatus.name,
        lastErrorCode = lastErrorCode,
        updatedAt = updatedAt,
        blockingStatus = blockingStatus,
        restorationStatus = restorationStatus,
        lastCheckedAt = lastCheckedAt,
    )
}
