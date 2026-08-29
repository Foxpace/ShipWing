package com.tomasrepcik.shipwing.feature.accounts.data

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import com.tomasrepcik.shipwing.test.TestFixtures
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
    fun `Given a Google OAuth credential when encoded and decoded then every field round trips`() {
        // GIVEN
        val credential = TestFixtures.googleCredential()

        // WHEN
        val decoded = (AccountCredential.decode(credential.encode()) as AppResult.Success).value

        // THEN
        assertEquals(credential, decoded)
    }

    @Test
    fun `Given a blank credential email when validated then a validation AppError is returned`() {
        // GIVEN
        val credential = AccountCredential.GoogleOAuth(email = "", accessToken = "token")

        // WHEN
        val validationResult = credential.validate()

        // THEN
        assertTrue(validationResult is AppResult.Failure)
        assertEquals(AppErrorCode.VALIDATION, (validationResult as AppResult.Failure).error.code)
    }
}
