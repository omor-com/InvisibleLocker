package com.example.data.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "vaults")
data class VaultEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "vault_apps",
    foreignKeys = [
        ForeignKey(
            entity = VaultEntity::class,
            parentColumns = ["id"],
            childColumns = ["vaultId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["vaultId"]),
        // V2: Non-unique index allows independent per-vault app lists; SessionCoordinator prevents overlapping active sessions.
        Index(value = ["packageName"]),
    ],
)
data class VaultAppEntity(
    @PrimaryKey val id: String,
    val vaultId: String,
    val packageName: String,
    val appLabelSnapshot: String,
    val originalState: String,
    val lockerChangedState: String,
    val operationStatus: String,
    val addedAt: Long = 0L,
)

@Entity(
    tableName = "lock_sessions",
    indices = [
        Index(value = ["vaultId"]),
        Index(value = ["status"]),
    ],
)
data class LockSessionEntity(
    @PrimaryKey val id: String,
    val vaultId: String,
    val vaultNameSnapshot: String,
    val startedAtEpochMillis: Long,
    val deadlineEpochMillis: Long,
    val completedAtEpochMillis: Long? = null,
    val status: String,
    val enforcementMode: String,
    val appCount: Int,
    val errorSummary: String? = null,
    val lastObservedClockMillis: Long = startedAtEpochMillis,
    val createdAt: Long,
    val updatedAt: Long,
    val scheduledStartEpochMillis: Long? = null,
)

@Entity(
    tableName = "session_app_results",
    foreignKeys = [
        ForeignKey(
            entity = LockSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["sessionId"]),
        Index(value = ["packageName"]),
    ],
)
data class SessionAppResultEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val packageName: String,
    val appLabelSnapshot: String,
    val originalState: String,
    val suspendAttempted: Boolean,
    val suspendVerified: Boolean,
    val restoreAttempted: Boolean,
    val restoreVerified: Boolean,
    val finalStatus: String,
    val lastErrorCode: String? = null,
    val updatedAt: Long,
    val blockingStatus: String = "PENDING",
    val restorationStatus: String = "PENDING",
    val lastCheckedAt: Long = 0L,
)

@Entity(tableName = "permission_statuses")
data class PermissionStatusEntity(
    @PrimaryKey val id: String,
    val permissionName: String,
    val currentStatus: String,
    val lastVerifiedAt: Long,
)
