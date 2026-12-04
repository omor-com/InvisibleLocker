package com.example.domain.repository

import com.example.core.model.PackageOperationStatus
import com.example.domain.model.LockSession
import com.example.domain.model.PermissionStatusRecord
import com.example.domain.model.SessionAppResult
import com.example.domain.model.VaultAppItem
import com.example.domain.model.VaultSummary
import kotlinx.coroutines.flow.Flow

interface VaultRepository {
    fun observeVaults(): Flow<List<VaultSummary>>
    fun observeVault(vaultId: String): Flow<VaultSummary?>
    fun observeAllVaultApps(): Flow<List<VaultAppItem>>
    suspend fun getVault(vaultId: String): VaultSummary?
    suspend fun createVault(name: String): Result<VaultSummary>
    suspend fun renameVault(vaultId: String, newName: String): Result<Unit>
    suspend fun deleteVault(vaultId: String): Result<Unit>
    suspend fun setVaultApps(vaultId: String, selectedApps: List<Pair<String, String>>): Result<Unit>
    suspend fun removeAppFromVault(vaultId: String, packageName: String): Result<Unit>
    suspend fun updateVaultAppOperationState(
        id: String,
        originalState: String,
        changedState: String,
        status: PackageOperationStatus,
    )
}

interface SessionRepository {
    fun observeAllSessions(): Flow<List<LockSession>>
    fun observeActiveOrPendingSessions(): Flow<List<LockSession>>
    fun observeSession(sessionId: String): Flow<LockSession?>
    suspend fun getAllSessions(): List<LockSession>
    suspend fun getPendingOrActiveSessions(): List<LockSession>
    suspend fun getSession(sessionId: String): LockSession?
    suspend fun getActiveSessionForVault(vaultId: String): LockSession?
    suspend fun saveSessionWithResults(session: LockSession, results: List<SessionAppResult>)
    suspend fun upsertSession(session: LockSession)
    suspend fun upsertAppResult(result: SessionAppResult)
}

interface PermissionStatusRepository {
    fun observePermissionStatuses(): Flow<List<PermissionStatusRecord>>
    suspend fun upsertPermissionStatuses(statuses: List<PermissionStatusRecord>)
}
