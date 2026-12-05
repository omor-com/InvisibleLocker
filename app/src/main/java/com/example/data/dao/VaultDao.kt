package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.entity.LockSessionEntity
import com.example.data.entity.PermissionStatusEntity
import com.example.data.entity.SessionAppResultEntity
import com.example.data.entity.VaultAppEntity
import com.example.data.entity.VaultEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultDao {
    @Query("SELECT * FROM vaults ORDER BY createdAt DESC")
    fun observeVaults(): Flow<List<VaultEntity>>

    @Query("SELECT * FROM vaults ORDER BY createdAt DESC")
    suspend fun getAllVaults(): List<VaultEntity>

    @Query("SELECT * FROM vaults WHERE id = :vaultId")
    fun observeVaultById(vaultId: String): Flow<VaultEntity?>

    @Query("SELECT * FROM vaults WHERE id = :vaultId")
    suspend fun getVaultById(vaultId: String): VaultEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertVault(vault: VaultEntity)

    @Update
    suspend fun updateVault(vault: VaultEntity)

    @Query("DELETE FROM vaults WHERE id = :vaultId")
    suspend fun deleteVaultById(vaultId: String)

    @Query("SELECT * FROM vault_apps ORDER BY appLabelSnapshot COLLATE NOCASE ASC")
    fun observeAllVaultApps(): Flow<List<VaultAppEntity>>

    @Query("SELECT * FROM vault_apps WHERE vaultId = :vaultId ORDER BY appLabelSnapshot COLLATE NOCASE ASC")
    fun observeVaultApps(vaultId: String): Flow<List<VaultAppEntity>>

    @Query("SELECT * FROM vault_apps WHERE vaultId = :vaultId ORDER BY appLabelSnapshot COLLATE NOCASE ASC")
    suspend fun getVaultApps(vaultId: String): List<VaultAppEntity>

    @Query("SELECT * FROM vault_apps WHERE packageName = :packageName")
    suspend fun findVaultAppsByPackage(packageName: String): List<VaultAppEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVaultApps(apps: List<VaultAppEntity>)

    @Query("DELETE FROM vault_apps WHERE vaultId = :vaultId AND packageName = :packageName")
    suspend fun removePackageFromVault(vaultId: String, packageName: String)

    @Query("DELETE FROM vault_apps WHERE vaultId = :vaultId")
    suspend fun clearVaultApps(vaultId: String)

    @Query("UPDATE vault_apps SET operationStatus = :status, lockerChangedState = :changedState, originalState = :originalState WHERE id = :id")
    suspend fun updateVaultAppState(
        id: String,
        originalState: String,
        changedState: String,
        status: String,
    )

    @Transaction
    suspend fun replaceVaultApps(vaultId: String, newApps: List<VaultAppEntity>, updatedAt: Long) {
        clearVaultApps(vaultId)
        if (newApps.isNotEmpty()) {
            upsertVaultApps(newApps)
        }
        val vault = getVaultById(vaultId)
        if (vault != null) {
            updateVault(vault.copy(updatedAt = updatedAt))
        }
    }
}

@Dao
interface LockSessionDao {
    @Query("SELECT * FROM lock_sessions ORDER BY createdAt DESC")
    fun observeAllSessions(): Flow<List<LockSessionEntity>>

    @Query("SELECT * FROM lock_sessions ORDER BY createdAt DESC")
    suspend fun getAllSessions(): List<LockSessionEntity>

    @Query(
        "SELECT * FROM lock_sessions WHERE status IN ('VALIDATING', 'APPLYING_BLOCK', 'APPLYING_LOCK', 'ACTIVE_LOCK', 'RECOVERING', 'RESTORING', 'PARTIALLY_APPLIED', 'RECOVERY_REQUIRED', 'RESTORE_RETRY', 'RESTORATION_REQUIRED') ORDER BY createdAt DESC"
    )
    fun observePendingOrActiveSessions(): Flow<List<LockSessionEntity>>

    @Query(
        "SELECT * FROM lock_sessions WHERE status IN ('VALIDATING', 'APPLYING_BLOCK', 'APPLYING_LOCK', 'ACTIVE_LOCK', 'RECOVERING', 'RESTORING', 'PARTIALLY_APPLIED', 'RECOVERY_REQUIRED', 'RESTORE_RETRY', 'RESTORATION_REQUIRED') ORDER BY createdAt DESC"
    )
    suspend fun getPendingOrActiveSessions(): List<LockSessionEntity>

    @Query("SELECT * FROM lock_sessions WHERE vaultId = :vaultId AND status IN ('VALIDATING', 'APPLYING_BLOCK', 'APPLYING_LOCK', 'ACTIVE_LOCK', 'RECOVERING', 'RESTORING', 'PARTIALLY_APPLIED', 'RECOVERY_REQUIRED', 'RESTORE_RETRY', 'RESTORATION_REQUIRED') LIMIT 1")
    suspend fun getActiveSessionForVault(vaultId: String): LockSessionEntity?

    @Query("SELECT * FROM lock_sessions WHERE id = :sessionId")
    fun observeSessionById(sessionId: String): Flow<LockSessionEntity?>

    @Query("SELECT * FROM lock_sessions WHERE id = :sessionId")
    suspend fun getSessionById(sessionId: String): LockSessionEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSessionIfAbsent(session: LockSessionEntity): Long

    @Update
    suspend fun updateSession(session: LockSessionEntity)

    @Transaction
    suspend fun upsertSession(session: LockSessionEntity) {
        val rowId = insertSessionIfAbsent(session)
        if (rowId == -1L) {
            updateSession(session)
        }
    }

    @Query("SELECT * FROM session_app_results WHERE sessionId = :sessionId ORDER BY appLabelSnapshot COLLATE NOCASE ASC")
    fun observeSessionAppResults(sessionId: String): Flow<List<SessionAppResultEntity>>

    @Query("SELECT * FROM session_app_results")
    fun observeAllSessionAppResults(): Flow<List<SessionAppResultEntity>>

    @Query("SELECT * FROM session_app_results WHERE sessionId = :sessionId ORDER BY appLabelSnapshot COLLATE NOCASE ASC")
    suspend fun getSessionAppResults(sessionId: String): List<SessionAppResultEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppResults(results: List<SessionAppResultEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppResult(result: SessionAppResultEntity)

    @Transaction
    suspend fun saveSessionWithResults(
        session: LockSessionEntity,
        results: List<SessionAppResultEntity>,
    ) {
        upsertSession(session)
        if (results.isNotEmpty()) {
            upsertAppResults(results)
        }
    }
}

@Dao
interface PermissionStatusDao {
    @Query("SELECT * FROM permission_statuses ORDER BY id ASC")
    fun observeAllStatuses(): Flow<List<PermissionStatusEntity>>

    @Query("SELECT * FROM permission_statuses ORDER BY id ASC")
    suspend fun getAllStatuses(): List<PermissionStatusEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStatuses(statuses: List<PermissionStatusEntity>)
}
