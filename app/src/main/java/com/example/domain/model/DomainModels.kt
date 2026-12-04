package com.example.domain.model

import com.example.core.model.EnforcementMode
import com.example.core.model.PackageOperationStatus
import com.example.core.model.SessionStatus

enum class VaultDisplayStatus(val label: String) {
    READY("Ready"),
    LOCKED("Locked"),
    RESTORING("Restoring"),
    NEEDS_ATTENTION("Needs Attention"),
}

data class VaultAppItem(
    val id: String,
    val vaultId: String,
    val packageName: String,
    val appLabel: String,
    val originalState: String,
    val lockerChangedState: String,
    val operationStatus: PackageOperationStatus,
    val addedAt: Long = 0L,
)

data class VaultSummary(
    val id: String,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
    val apps: List<VaultAppItem>,
    val activeSession: LockSession? = null,
) {
    val displayStatus: VaultDisplayStatus
        get() = when (activeSession?.status) {
            null -> VaultDisplayStatus.READY
            SessionStatus.VALIDATING,
            SessionStatus.APPLYING_BLOCK,
            SessionStatus.ACTIVE_LOCK,
            -> VaultDisplayStatus.LOCKED
            SessionStatus.RESTORING -> VaultDisplayStatus.RESTORING
            SessionStatus.RECOVERING,
            SessionStatus.FAILED,
            -> VaultDisplayStatus.NEEDS_ATTENTION
            SessionStatus.COMPLETED,
            SessionStatus.DRAFT,
            -> VaultDisplayStatus.READY
        }

    val isEditable: Boolean
        get() = activeSession == null || !activeSession.status.isVaultLocked
}

data class SessionAppResult(
    val id: String,
    val sessionId: String,
    val packageName: String,
    val appLabel: String,
    val originalState: String,
    val suspendAttempted: Boolean,
    val suspendVerified: Boolean,
    val restoreAttempted: Boolean,
    val restoreVerified: Boolean,
    val finalStatus: PackageOperationStatus,
    val lastErrorCode: String?,
    val updatedAt: Long,
    val blockingStatus: String = "PENDING",
    val restorationStatus: String = "PENDING",
    val lastCheckedAt: Long = updatedAt,
)

data class LockSession(
    val id: String,
    val vaultId: String,
    val vaultNameSnapshot: String,
    val startedAtEpochMillis: Long,
    val deadlineEpochMillis: Long,
    val completedAtEpochMillis: Long?,
    val status: SessionStatus,
    val enforcementMode: EnforcementMode,
    val appCount: Int,
    val errorSummary: String?,
    val lastObservedClockMillis: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val scheduledStartEpochMillis: Long? = null,
    val appResults: List<SessionAppResult> = emptyList(),
)

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isEligibleForBlocking: Boolean,
    val ineligibilityReason: String? = null,
    val vaultCount: Int = 0,
    val assignedVaultNames: List<String> = emptyList(),
)

data class PermissionStatusRecord(
    val id: String,
    val permissionName: String,
    val currentStatus: String,
    val lastVerifiedAt: Long,
)
