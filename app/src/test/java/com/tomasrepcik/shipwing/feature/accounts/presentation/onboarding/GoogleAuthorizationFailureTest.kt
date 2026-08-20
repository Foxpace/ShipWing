package com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding

import com.google.android.gms.common.api.CommonStatusCodes
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.uiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleAuthorizationFailureTest {
    @Test
    fun `Given a Google internal error when mapped then authorization is retryable with a temporary failure message`() {
        // GIVEN
        val statusCode = CommonStatusCodes.INTERNAL_ERROR

        // WHEN
        val failure = googleAuthorizationFailure(statusCode)

        // THEN
        assertEquals(AppErrorCode.UNKNOWN, failure.code)
        assertTrue(failure.isRetryable)
        assertEquals(uiText(R.string.google_auth_internal_error), failure.message)
    }

    @Test
    fun `Given a Google developer error when mapped then authorization is a nonretryable unauthorized failure`() {
        // GIVEN
        val statusCode = CommonStatusCodes.DEVELOPER_ERROR

        // WHEN
        val failure = googleAuthorizationFailure(statusCode)

        // THEN
        assertEquals(AppErrorCode.UNAUTHORIZED, failure.code)
        assertFalse(failure.isRetryable)
    }
}
