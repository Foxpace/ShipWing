package com.tomasrepcik.shipwing.feature.accounts.data

import com.tomasrepcik.shipwing.core.model.AccountType
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountEntity
import com.tomasrepcik.shipwing.feature.accounts.data.repository.refreshedAccountEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EncryptedAccountRepositoryTest {
    @Test
    fun repeatedRegistrationRefreshesExistingAccountWithoutChangingIdentityOrLabel() {
        val existing = AccountEntity(
            id = "existing-id",
            label = "QA team",
            type = AccountType.GOOGLE.name,
            email = "qa@example.com",
            credentialEnvelope = "old-envelope",
            isConnected = false,
            lastSyncedAtEpochMillis = 42L,
        )

        val refreshed = refreshedAccountEntity(
            existing = existing,
            type = AccountType.GOOGLE,
            email = "qa@example.com",
            credentialEnvelope = "new-envelope",
            newId = "must-not-be-used",
        )

        assertEquals("existing-id", refreshed.id)
        assertEquals("QA team", refreshed.label)
        assertEquals(42L, refreshed.lastSyncedAtEpochMillis)
        assertEquals("new-envelope", refreshed.credentialEnvelope)
        assertTrue(refreshed.isConnected)
    }

    @Test
    fun firstRegistrationUsesNewIdentityAndEmailAsDefaultLabel() {
        val account = refreshedAccountEntity(
            existing = null,
            type = AccountType.GOOGLE,
            email = "qa@example.com",
            credentialEnvelope = "envelope",
            newId = "new-id",
        )

        assertEquals("new-id", account.id)
        assertEquals("qa@example.com", account.label)
    }
}
