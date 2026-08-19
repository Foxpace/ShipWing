package com.tomasrepcik.shipwing.feature.accounts.data

import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import com.tomasrepcik.shipwing.test.TestFixtures
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountCredentialSerializationTest {
    @Test
    fun `Given vendor service account JSON when decoded and encoded then ShipWing owned fields round trip`() {
        // GIVEN
        val encoded = TestFixtures.serviceAccountJson

        // WHEN
        val credential = AccountCredential.decode(encoded)
        val decoded = AccountCredential.decode(credential.encode())

        // THEN
        assertEquals(
            TestFixtures.serviceAccountCredential(),
            decoded,
        )
    }

    @Test
    fun `Given a Google OAuth credential when encoded and decoded then every field round trips`() {
        // GIVEN
        val credential = TestFixtures.googleCredential()

        // WHEN
        val decoded = AccountCredential.decode(credential.encode())

        // THEN
        assertEquals(credential, decoded)
    }
}
