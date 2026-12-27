package com.tomasrepcik.shipwing.platform

import com.tomasrepcik.shipwing.platform.AppLogger as l
import android.util.Log
import com.tomasrepcik.shipwing.app.LibraryLogging
import java.util.logging.Level
import java.util.logging.Logger
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import net.zetetic.database.Logger as SqlCipherLogger

class AppLoggerTest {
    private val entries = mutableListOf<Pair<Int, String>>()

    @After
    fun restoreLogging() {
        l.configure(debug = false) { _, _ -> }
    }

    @Test
    fun `Given a debug build when logging at all five levels then each reaches the output only`() {
        // GIVEN
        val issues = AppDiagnostics.recentIssues()
        l.configure(debug = true, ::record)

        // WHEN
        logAtEveryLevel()

        // THEN
        assertEquals(listOf(Log.VERBOSE, Log.DEBUG, Log.INFO, Log.WARN, Log.ERROR), entries.map { it.first })
        assertEquals("Encrypted storage is ready.", entries[1].second)
        assertEquals(issues, AppDiagnostics.recentIssues())
    }

    @Test
    fun `Given a release build when logging at all five levels then only warnings and errors reach the output`() {
        // GIVEN
        l.configure(debug = false, ::record)

        // WHEN
        logAtEveryLevel()

        // THEN
        assertEquals(listOf(Log.WARN, Log.ERROR), entries.map { it.first })
    }

    @Test
    fun `Given repeated library messages when debugging then only lower level duplicates are collapsed`() {
        // GIVEN
        l.configure(debug = true, ::record)
        val java = Logger.getAnonymousLogger().apply { useParentHandlers = false }
        LibraryLogging.configureJavaLogging(java)

        // WHEN
        repeat(2) { java.fine("private data") }
        repeat(2) { java.warning("private data") }
        repeat(2) { java.log(Level.SEVERE, "private data", IllegalStateException("secret")) }
        repeat(2) { l.d("Starting metadata refresh.") }

        // THEN
        val levels = listOf(Log.DEBUG, Log.WARN, Log.WARN, Log.ERROR, Log.ERROR)
        assertEquals(levels, entries.take(levels.size).map { it.first })
        assertTrue(entries.take(levels.size).all { it.second.startsWith("Java library") })
        assertFalse(entries.toString().contains("private data"))
        assertFalse(entries.toString().contains("secret"))
        assertEquals(List(2) { Log.DEBUG to "Starting metadata refresh." }, entries.drop(levels.size))
    }

    @Test
    fun `Given debug logging when libraries supply secrets then only the source and severity are emitted`() {
        // GIVEN
        l.configure(debug = true, ::record)

        // WHEN
        logLibraryMessages()

        // THEN
        assertTrue(LibraryLogging.database.isLoggable("tag", SqlCipherLogger.VERBOSE))
        assertEquals(
            listOf(Log.DEBUG, Log.WARN, Log.INFO, Log.ERROR, Log.VERBOSE, Log.WARN),
            entries.map { it.first },
        )
        assertLibraryMessages("Koin", "Koin", "WorkManager", "WorkManager", "SQLCipher", "SQLCipher")
    }

    @Test
    fun `Given release logging when libraries supply secrets then warnings and errors stay redacted`() {
        // GIVEN
        l.configure(debug = false, ::record)

        // WHEN
        logLibraryMessages()

        // THEN
        assertFalse(LibraryLogging.database.isLoggable("tag", SqlCipherLogger.INFO))
        assertEquals(listOf(Log.WARN, Log.ERROR, Log.WARN), entries.map { it.first })
        assertLibraryMessages("Koin", "WorkManager", "SQLCipher")
    }

    @Test
    fun `Given an exception when logging then Logcat receives its type and location without its message`() {
        // GIVEN
        l.configure(debug = false, ::record)
        val exception = IllegalStateException("private key")

        // WHEN
        l.e("Refresh failed.", exception)
        l.w(exception)

        // THEN
        assertTrue(entries.first().second.startsWith("Refresh failed. IllegalStateException at "))
        assertTrue(entries.last().second.startsWith("IllegalStateException at "))
        assertTrue(entries.all { it.second.contains("AppLoggerTest.kt") })
        assertFalse(entries.toString().contains("private key"))
    }

    @Test
    fun `Given runtime objects when logging then the output contains only safe summaries`() {
        // GIVEN
        l.configure(debug = true, ::record)
        val account = PrivateAccount("private@example.com")

        // WHEN
        l.d("Refresh result.", AppResult.Success(listOf(account)), true, 3)
        l.i(account)
        l.d("Account details.", "secret", account, null)

        // THEN
        assertEquals("Refresh result. Success(Collection(size=1)), true, 3", entries.first().second)
        assertEquals("PrivateAccount", entries[1].second)
        assertEquals("Account details. String, PrivateAccount, null", entries.last().second)
    }

    @Test
    fun `Given credentials when logging debug details then their values stay hidden`() {
        // GIVEN
        l.configure(debug = true, ::record)
        val token = "test-access-token"
        val headers = mapOf("Authorization" to "Bearer $token")

        // WHEN
        l.d("Authorization received.", token, headers)
        l.v(AppResult.Success(token))

        // THEN
        assertEquals("Authorization received. String, Map(size=1)", entries.first().second)
        assertEquals("Success(String)", entries.last().second)
    }

    @Test
    fun `Given a sensitive failure when logging in release then only safe error details remain`() {
        // GIVEN
        l.configure(debug = false, ::record)
        val error = AppError(
            code = AppErrorCode.UNAUTHORIZED,
            diagnosticMessage = "Rejected test-access-token",
            cause = IllegalStateException("test-private-key"),
            context = mapOf("httpStatus" to "401", "email" to "private@example.com"),
        )

        // WHEN
        l.w("Refresh failed.", error)
        l.e(AppResult.Failure(error))

        // THEN
        assertEquals(2, entries.size)
        for ((_, message) in entries) {
            assertTrue(message.contains("httpStatus=401"))
            assertFalse(message.contains("test-access-token"))
            assertFalse(message.contains("test-private-key"))
            assertFalse(message.contains("private@example.com"))
        }
    }

    private data class PrivateAccount(val email: String)

    private fun assertLibraryMessages(vararg sources: String) {
        assertEquals(sources.toList(), entries.map { it.second.substringBefore(" — ") })
        assertFalse(entries.toString().contains("sensitive SQL"))
    }

    private fun record(priority: Int, message: String) {
        entries += priority to message
    }

    private fun logAtEveryLevel() {
        l.v("No connected accounts to refresh.")
        l.d("Encrypted storage is ready.")
        l.i("ShipWing started.")
        l.w("Reset the local database after a schema change.")
        l.e("Could not write to local diagnostic storage.")
    }

    @Suppress("RestrictedApi")
    private fun logLibraryMessages() {
        val secret = "sensitive SQL, private key or URL"
        val error = IllegalStateException(secret)
        LibraryLogging.dependencies.debug(secret)
        LibraryLogging.dependencies.warn(secret)
        LibraryLogging.backgroundWork.info(secret, secret, error)
        LibraryLogging.backgroundWork.error(secret, secret, error)
        LibraryLogging.database.log(SqlCipherLogger.VERBOSE, secret, secret, error)
        LibraryLogging.database.log(SqlCipherLogger.WARN, secret, secret, error)
    }
}
