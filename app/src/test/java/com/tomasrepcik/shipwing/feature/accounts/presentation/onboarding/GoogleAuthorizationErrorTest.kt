package com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding

import com.google.android.gms.common.api.CommonStatusCodes
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleAuthorizationErrorTest {
    @Test
    fun `Given a Google internal error when mapped then AppError is retryable`() {
        // GIVEN
        val statusCode = CommonStatusCodes.INTERNAL_ERROR

        // WHEN
        val error = mapGoogleAuthorizationError(statusCode)

        // THEN
        assertEquals(AppErrorCode.UNKNOWN, error.code)
        assertTrue(error.isRetryable)
        assertEquals(statusCode.toString(), error.context["googleStatusCode"])
    }

    @Test
    fun `Given a Google developer error when mapped then AppError is unauthorized`() {
        // GIVEN
        val statusCode = CommonStatusCodes.DEVELOPER_ERROR

        // WHEN
        val error = mapGoogleAuthorizationError(statusCode)

        // THEN
        assertEquals(AppErrorCode.UNAUTHORIZED, error.code)
        assertFalse(error.isRetryable)
    }
}
