package com.tomasrepcik.shipwing.core.common

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.logging.Handler
import java.util.logging.LogRecord
import java.util.logging.Logger

class AppDiagnosticsTest {
    @Test
    fun diagnosticMessageIsObviousAndRedactsUnknownContext() {
        val message = AppDiagnostics.message(
            error = AppError(
                code = AppErrorCode.UNAUTHORIZED,
                diagnosticMessage = "Authorization failed",
                cause = IllegalStateException("secret details"),
                context = mapOf(
                    "httpStatus" to "401",
                    "accessToken" to "must-not-be-logged",
                ),
            ),
            operation = "catalogRefresh",
        )

        assertTrue(message.contains("[SHIPWING_ERROR]"))
        assertTrue(message.contains("operation=catalogRefresh"))
        assertTrue(message.contains("code=UNAUTHORIZED"))
        assertTrue(message.contains("httpStatus=401"))
        assertTrue(message.contains("cause=IllegalStateException"))
        assertFalse(message.contains("must-not-be-logged"))
        assertFalse(message.contains("secret details"))
    }

    @Test
    fun everyFailureWritesExactlyOneObviousErrorRecord() {
        val records = mutableListOf<LogRecord>()
        val logger = Logger.getLogger("ShipWing")
        val handler = object : Handler() {
            override fun publish(record: LogRecord) {
                records += record
            }

            override fun flush() = Unit

            override fun close() = Unit
        }
        logger.addHandler(handler)

        try {
            val result = appResultOf(
                error = { cause ->
                    AppError(
                        code = AppErrorCode.STORAGE,
                        diagnosticMessage = "Storage failed",
                        cause = cause,
                    )
                },
            ) {
                error("database secret")
            }

            assertTrue(result is AppResult.Failure)
            assertEquals(1, records.count { record -> record.message.startsWith("[SHIPWING_ERROR]") })
            assertFalse(records.single().message.contains("database secret"))
        } finally {
            logger.removeHandler(handler)
        }
    }
}
