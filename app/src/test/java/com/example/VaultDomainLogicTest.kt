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
    fun `vault summary derives locked and editable states accurately`() {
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
                    originalState = "UNMODIFIED",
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
            enforcementMode = EnforcementMode.LAUNCHER_VAULT,
            appCount = 1,
            errorSummary = null,
            lastObservedClockMillis = 1000L,
            createdAt = 1000L,
            updatedAt = 1000L,
        )
        val lockedVault = readyVault.copy(activeSession = activeSession)
        assertEquals(VaultDisplayStatus.LOCKED, lockedVault.displayStatus)
        assertFalse(lockedVault.isEditable)

        val attentionVault = readyVault.copy(
            activeSession = activeSession.copy(status = SessionStatus.RESTORATION_REQUIRED),
        )
        assertEquals(VaultDisplayStatus.NEEDS_ATTENTION, attentionVault.displayStatus)
        assertFalse(attentionVault.isEditable)
    }
}
