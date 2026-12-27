package com.tomasrepcik.shipwing.platform

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AppDiagnosticsTest {
    private val records = mutableListOf<String>()

    @Before
    fun setUp() {
        AppDiagnostics.clearRecentIssues()
        AppLogger.configure(debug = true) { _, message -> records += message }
    }

    @After
    fun tearDown() {
        AppDiagnostics.connectRecorder(null)
        AppDiagnostics.clearRecentIssues()
        AppLogger.configure(debug = false) { _, _ -> }
    }

    @Test
    fun `Given sensitive error context when diagnostics are formatted then only allowlisted context is exposed`() {
        // GIVEN
        val error = AppError(
            code = AppErrorCode.UNAUTHORIZED,
            diagnosticMessage = "Authorization failed",
            cause = IllegalStateException("secret details"),
            context = mapOf(
                "httpStatus" to "401",
                "apkVerificationReason" to "PACKAGE_NAME",
                "packageOperationCancelled" to "true",
                "accessToken" to "must-not-be-logged",
            ),
        )

        // WHEN
        error.recordFailure("refreshAccount")
        val message = records.single()

        // THEN
        assertTrue(message.contains("[SHIPWING_ERROR]"))
        assertTrue(message.contains("operation=refreshAccount"))
        assertTrue(message.contains("code=UNAUTHORIZED"))
        assertTrue(message.contains("httpStatus=401"))
        assertTrue(message.contains("apkVerificationReason=PACKAGE_NAME"))
        assertTrue(message.contains("packageOperationCancelled=true"))
        assertTrue(message.contains("cause=IllegalStateException"))
        assertFalse(message.contains("must-not-be-logged"))
        assertFalse(message.contains("secret details"))
    }

    @Test
    fun `Given a secret matching a valid name when reporting an error then neither output includes it`() {
        // GIVEN
        val secret = "SensitiveValue"
        val error = AppError(
            AppErrorCode.STORAGE,
            secret,
            IllegalStateException(secret),
            mapOf(
                "operation" to secret,
                "apkVerificationReason" to secret,
                "responseReason" to secret,
                "packageName" to "com.$secret",
            ),
        )

        // WHEN
        error.recordFailure(secret)

        // THEN
        assertFalse(records.single().contains(secret))
        assertFalse(AppDiagnostics.recentIssues().single().toString().contains(secret))
    }

    @Test
    fun `Given a storage failure when logging then only the known passphrase reason is exposed`() {
        // GIVEN
        val error = AppError(
            AppErrorCode.STORAGE,
            "Storage failed",
            context = mapOf("storageReason" to "MISSING_PASSPHRASE"),
        )
        val unknown = error.copy(context = mapOf("storageReason" to "sensitive"))

        // WHEN
        error.recordFailure("openDatabase")
        unknown.recordFailure("openDatabase")

        // THEN
        assertTrue(records.first().contains("storageReason=MISSING_PASSPHRASE"))
        assertFalse(records.last().contains("sensitive"))
    }

    @Test
    fun `Given a failed guarded operation when it is executed then one redacted diagnostic record is written`() {
        // GIVEN
        val error = { cause: Throwable ->
            AppError(AppErrorCode.STORAGE, "Storage failed", cause)
        }

        // WHEN
        val guardedOperationResult = runAsAppResult(error) { error("database secret") }.recordFailure("openDatabase")

        // THEN
        assertTrue(guardedOperationResult is AppResult.Failure)
        assertEquals(1, records.count { record -> record.startsWith("[SHIPWING_ERROR]") })
        assertFalse(records.single().contains("database secret"))
        assertEquals(AppErrorCode.STORAGE, AppDiagnostics.recentIssues().single().code)
        assertEquals("IllegalStateException", AppDiagnostics.recentIssues().single().causeType)
    }
    @Test
    fun `Given secret text and invalid context when captured then the snapshot excludes both`() {
        // GIVEN
        val error = AppError(
            AppErrorCode.UNAUTHORIZED,
            "secret token and qa@example.com",
            IllegalStateException("secret server body").apply { stackTrace = emptyArray() },
            mapOf("httpStatus" to "secret-token", "operation" to "qa@example.com", "accessToken" to "secret"),
        )

        // WHEN
        val snapshot = error.toDiagnosticIssue()

        // THEN
        assertFalse(snapshot.toString().contains("secret"))
        assertFalse(snapshot.toString().contains("qa@example.com"))
        assertTrue(snapshot.context.isEmpty())
    }

    @Test
    fun `Given a notice when another error is recorded then its details still describe the original error`() {
        // GIVEN
        val original = AppError(
            AppErrorCode.UNAUTHORIZED, "authorization failed", context = mapOf("httpStatus" to "401"),
        )
        val notice = original.toUserNotice()

        // WHEN
        AppError(AppErrorCode.STORAGE, "storage failed").recordFailure()

        // THEN
        assertEquals(AppErrorCode.UNAUTHORIZED, notice.issue?.code)
        assertEquals("401", notice.issue?.context?.get("httpStatus"))
    }

    @Test
    fun `Given a failure value when constructed then nothing is logged implicitly`() {
        // GIVEN
        val error = AppError(AppErrorCode.STORAGE, "test")

        // WHEN
        AppResult.Failure(error)

        // THEN
        assertTrue(records.isEmpty())
        assertTrue(AppDiagnostics.recentIssues().isEmpty())
    }

    @Test
    fun `Given a reattached recorder when startup issues are drained then each issue arrives once`() {
        // GIVEN
        val delivered = mutableListOf<AppErrorCode>()
        AppError(AppErrorCode.STORAGE, "startup").recordFailure()
        AppDiagnostics.connectRecorder { delivered += it.code }
        AppError(AppErrorCode.NETWORK, "online").recordFailure()

        // WHEN
        AppDiagnostics.connectRecorder(null)
        AppError(AppErrorCode.TIMEOUT, "offline").recordFailure()
        AppDiagnostics.connectRecorder { delivered += it.code }

        // THEN
        assertEquals(listOf(AppErrorCode.STORAGE, AppErrorCode.NETWORK, AppErrorCode.TIMEOUT), delivered)
    }
}
