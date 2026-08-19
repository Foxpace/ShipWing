package com.tomasrepcik.shipwing.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.logging.Handler
import java.util.logging.LogRecord
import java.util.logging.Logger

class AppDiagnosticsTest {
    private val records = mutableListOf<LogRecord>()
    private lateinit var logger: Logger
    private lateinit var handler: Handler

    @Before
    fun setUp() {
        records.clear()
        logger = Logger.getLogger("ShipWing")
        handler = object : Handler() {
            override fun publish(record: LogRecord) {
                records += record
            }

            override fun flush() = Unit

            override fun close() = Unit
        }
        logger.addHandler(handler)
    }

    @After
    fun tearDown() {
        logger.removeHandler(handler)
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
                "accessToken" to "must-not-be-logged",
            ),
        )

        // WHEN
        val message = AppDiagnostics.message(
            error = error,
            operation = "catalogRefresh",
        )

        // THEN
        assertTrue(message.contains("[SHIPWING_ERROR]"))
        assertTrue(message.contains("operation=catalogRefresh"))
        assertTrue(message.contains("code=UNAUTHORIZED"))
        assertTrue(message.contains("httpStatus=401"))
        assertTrue(message.contains("cause=IllegalStateException"))
        assertFalse(message.contains("must-not-be-logged"))
        assertFalse(message.contains("secret details"))
    }

    @Test
    fun `Given a failed guarded operation when it is executed then one redacted diagnostic record is written`() {
        // GIVEN
        val error = { cause: Throwable ->
            AppError(AppErrorCode.STORAGE, "Storage failed", cause)
        }

        // WHEN
        val result = appResultOf(error) { error("database secret") }

        // THEN
        assertTrue(result is AppResult.Failure)
        assertEquals(1, records.count { record -> record.message.startsWith("[SHIPWING_ERROR]") })
        assertFalse(records.single().message.contains("database secret"))
    }
}
