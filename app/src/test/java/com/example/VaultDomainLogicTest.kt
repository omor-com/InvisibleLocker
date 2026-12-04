package com.example

import com.example.core.model.EnforcementMode
import com.example.core.model.PackageOperationStatus
import com.example.core.model.SessionStatus
import com.example.domain.model.LockSession
import com.example.domain.model.VaultAppItem
import com.example.domain.model.VaultDisplayStatus
import com.example.domain.model.VaultSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultDomainLogicTest {

    @Test
    fun `vault summary derives locked restoring and needs-attention states accurately`() {
        val readyVault = VaultSummary(
            id = "v1",
            name = "Focus",
            createdAt = 1L,
            updatedAt = 1L,
            apps = listOf(
                VaultAppItem(
                    id = "a1",
                    vaultId = "v1",
                    packageName = "com.example.chat",
                    appLabel = "Chat",
                    originalState = "VISIBLE_UNBLOCKED",
                    lockerChangedState = "NONE",
                    operationStatus = PackageOperationStatus.READY,
                ),
            ),
            activeSession = null,
        )
        assertEquals(VaultDisplayStatus.READY, readyVault.displayStatus)
        assertTrue(readyVault.isEditable)

        val activeSession = LockSession(
            id = "s1",
            vaultId = "v1",
            vaultNameSnapshot = "Focus",
            startedAtEpochMillis = 1000L,
            deadlineEpochMillis = 60_000L,
            completedAtEpochMillis = null,
            status = SessionStatus.ACTIVE_LOCK,
            enforcementMode = EnforcementMode.ACCESSIBILITY_BLOCK,
            appCount = 1,
            errorSummary = null,
            lastObservedClockMillis = 1000L,
            createdAt = 1000L,
            updatedAt = 1000L,
        )
        val lockedVault = readyVault.copy(activeSession = activeSession)
        assertEquals(VaultDisplayStatus.LOCKED, lockedVault.displayStatus)
        assertFalse(lockedVault.isEditable)

        val restoringVault = readyVault.copy(
            activeSession = activeSession.copy(status = SessionStatus.RESTORING),
        )
        assertEquals(VaultDisplayStatus.RESTORING, restoringVault.displayStatus)
        assertFalse(restoringVault.isEditable)

        val recoveringVault = readyVault.copy(
            activeSession = activeSession.copy(status = SessionStatus.RECOVERING),
        )
        assertEquals(VaultDisplayStatus.NEEDS_ATTENTION, recoveringVault.displayStatus)
        assertFalse(recoveringVault.isEditable)
    }

    @Test
    fun `V1 persisted enforcement modes and session statuses map safely to V2`() {
        assertEquals(EnforcementMode.ACCESSIBILITY_BLOCK, EnforcementMode.fromPersisted("LAUNCHER_VAULT"))
        assertEquals(EnforcementMode.ACCESSIBILITY_BLOCK, EnforcementMode.fromPersisted("DEVICE_OWNER_SUSPEND"))
        assertEquals(EnforcementMode.LAUNCHER_AND_ACCESSIBILITY, EnforcementMode.fromPersisted("LAUNCHER_AND_ACCESSIBILITY"))

        assertEquals(SessionStatus.APPLYING_BLOCK, SessionStatus.fromPersisted("APPLYING_LOCK"))
        assertEquals(SessionStatus.RESTORING, SessionStatus.fromPersisted("PARTIALLY_APPLIED"))
        assertEquals(SessionStatus.RECOVERING, SessionStatus.fromPersisted("RECOVERY_REQUIRED"))
        assertEquals(SessionStatus.RECOVERING, SessionStatus.fromPersisted("RESTORATION_REQUIRED"))
        assertEquals(SessionStatus.RECOVERING, SessionStatus.fromPersisted("RESTORE_RETRY"))
        assertEquals(SessionStatus.FAILED, SessionStatus.fromPersisted("FAILED_VALIDATION"))
        assertEquals(SessionStatus.COMPLETED, SessionStatus.fromPersisted("COMPLETED"))
    }
}
