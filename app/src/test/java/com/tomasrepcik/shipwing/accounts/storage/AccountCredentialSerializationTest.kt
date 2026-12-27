package com.tomasrepcik.shipwing.accounts.storage

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.accounts.AccountCredential
import com.tomasrepcik.shipwing.testing.TestFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountCredentialSerializationTest {
    @Test
    fun `Given vendor service account JSON when decoded and encoded then ShipWing owned fields round trip`() {
        // GIVEN
        val encoded = TestFixtures.serviceAccountJson

        // WHEN
        val credential = (AccountCredential.decode(encoded) as AppResult.Success).value
        val decoded = (AccountCredential.decode(credential.encode()) as AppResult.Success).value

        // THEN
        assertEquals(
            TestFixtures.serviceAccountCredential(),
            decoded,
        )
    }

    @Test
    fun `Given a Google account when encoded then only the type and email are stored`() {
        // GIVEN
        val credential = TestFixtures.googleCredential()

        // WHEN
        val decoded = (AccountCredential.decode(credential.encode()) as AppResult.Success).value

        // THEN
        assertEquals("""{"type":"google_oauth","client_email":"qa@example.com"}""", credential.encode())
        assertEquals(credential, decoded)
    }

    @Test
    fun `Given a blank credential email when validated then a validation AppError is returned`() {
        // GIVEN
        val credential = AccountCredential.GoogleOAuth(email = "")

        // WHEN
        val validationResult = credential.validate()

        // THEN
        assertTrue(validationResult is AppResult.Failure)
        assertEquals(AppErrorCode.VALIDATION, (validationResult as AppResult.Failure).error.code)
    }
}
