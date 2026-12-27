package com.tomasrepcik.shipwing.accounts.google

import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import org.junit.Assert.assertEquals
import org.junit.Test

class GoogleAuthorizationResultTest {
    @Test
    fun `Given both Play scopes when authorization completes then the access token is accepted`() {
        // GIVEN
        val authorization = authorization(GOOGLE_PLAY_SCOPE_URIS)

        // WHEN
        val tokenResult = authorization.toAccessTokenResult()

        // THEN
        assertEquals(AppResult.Success("access-token"), tokenResult)
    }

    @Test
    fun `Given either Play scope is missing when authorization completes then reconnection is required`() {
        for (missingScope in GOOGLE_PLAY_SCOPE_URIS) {
            // GIVEN
            val authorization = authorization(GOOGLE_AUTHORIZATION_SCOPE_URIS - missingScope)

            // WHEN
            val tokenResult = authorization.toAccessTokenResult()

            // THEN
            assertEquals(AppErrorCode.UNAUTHORIZED, (tokenResult as AppResult.Failure).error.code)
            assertEquals("true", tokenResult.error.context["reauthorizationRequired"])
        }
    }

    @Test
    fun `Given a blank token when authorization completes then the token is rejected`() {
        // GIVEN
        val authorization = authorization(GOOGLE_PLAY_SCOPE_URIS, " ")

        // WHEN
        val tokenResult = authorization.toAccessTokenResult()

        // THEN
        assertEquals(AppErrorCode.UNAUTHORIZED, (tokenResult as AppResult.Failure).error.code)
    }

    @Suppress("DEPRECATION")
    private fun authorization(scopes: List<String>, token: String = "access-token") =
        AuthorizationResult(null, token, null, scopes, null, null)
}
