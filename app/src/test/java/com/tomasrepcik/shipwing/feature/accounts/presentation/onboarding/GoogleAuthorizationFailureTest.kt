package com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding

import com.google.android.gms.common.api.CommonStatusCodes
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleAuthorizationFailureTest {
    @Test
    fun internalErrorIsRetryableAndUsesTemporaryFailureMessage() {
        val failure = googleAuthorizationFailure(CommonStatusCodes.INTERNAL_ERROR)

        assertEquals(AppErrorCode.UNKNOWN, failure.code)
        assertTrue(failure.isRetryable)
        assertEquals("Google authorization is temporarily unavailable. Please try again.", failure.message)
    }

    @Test
    fun developerErrorRemainsNonRetryableUnauthorized() {
        val failure = googleAuthorizationFailure(CommonStatusCodes.DEVELOPER_ERROR)

        assertEquals(AppErrorCode.UNAUTHORIZED, failure.code)
        assertFalse(failure.isRetryable)
    }
}
