package com.tomasrepcik.shipwing.accounts.onboarding

import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.DispatchersProvider
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceAccountFileReaderTest {
    @Test
    fun `Given a readable file when selected then its text is returned and its stream closes`() = runTest {
        // GIVEN
        var closed = false
        val stream = object : ByteArrayInputStream("{credentials}".toByteArray()) {
            override fun close() { closed = true; super.close() }
        }
        val reader = reader { stream }
        // WHEN
        val result = reader.read("file")
        // THEN
        assertEquals(AppResult.Success("{credentials}"), result)
        assertTrue(closed)
    }

    @Test
    fun `Given a provider open failure when selected then a storage error is returned`() = runTest {
        // GIVEN
        val reader = reader { throw IOException("Unavailable") }
        // WHEN
        val result = reader.read("file")
        // THEN
        assertEquals(AppErrorCode.STORAGE, (result as AppResult.Failure).error.code)
    }

    @Test
    fun `Given revoked file access when selected then a permission error is returned`() = runTest {
        // GIVEN
        val reader = reader { throw SecurityException("Revoked") }
        // WHEN
        val result = reader.read("file")
        // THEN
        assertEquals(AppErrorCode.FORBIDDEN, (result as AppResult.Failure).error.code)
    }

    @Test
    fun `Given a missing stream when selected then an unavailable error is returned`() = runTest {
        // GIVEN
        val reader = reader { null }
        // WHEN
        val result = reader.read("file")
        // THEN
        assertEquals(AppErrorCode.NOT_FOUND, (result as AppResult.Failure).error.code)
    }

    @Test
    fun `Given a failing stream when read then it closes and reports storage failure`() = runTest {
        // GIVEN
        var closed = false
        val stream = object : InputStream() {
            override fun read(): Int = throw IOException("Interrupted read")
            override fun close() { closed = true }
        }
        val reader = reader { stream }
        // WHEN
        val result = reader.read("file")
        // THEN
        assertEquals(AppErrorCode.STORAGE, (result as AppResult.Failure).error.code)
        assertTrue(closed)
    }

    @Test
    fun `Given an oversized file when read then it is rejected before import`() = runTest {
        // GIVEN
        val reader = reader { ByteArray(1024 * 1024 + 1) { 'a'.code.toByte() }.inputStream() }
        // WHEN
        val result = reader.read("file")
        // THEN
        assertEquals(AppErrorCode.VALIDATION, (result as AppResult.Failure).error.code)
    }

    @Test(expected = CancellationException::class)
    fun `Given a cancelled read when selected then cancellation propagates`() = runTest {
        // GIVEN
        val reader = reader { throw CancellationException("Cancelled") }
        // WHEN
        reader.read("file")
        // THEN cancellation escapes to the caller.
    }

    private fun TestScope.reader(openFile: (String) -> InputStream?): ServiceAccountFileReader {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dispatchers = object : DispatchersProvider {
            override val io = dispatcher
            override val default = dispatcher
        }
        return ServiceAccountFileReader(openFile, dispatchers)
    }
}
