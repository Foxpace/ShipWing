package com.tomasrepcik.shipwing.core.common

import kotlinx.coroutines.test.runTest
import kotlin.test.assertFailsWith
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import java.util.concurrent.CancellationException

class AppResultTest {
    @Test
    fun `Given a successful result when mapped then the transformed value is returned`() {
        // GIVEN
        val result: AppResult<Int> = AppResult.Success(21)

        // WHEN
        val mapped = result.map { value -> value * 2 }

        // THEN
        assertEquals(AppResult.Success(42), mapped)
    }

    @Test
    fun `Given a failed result when mapped then the original failure is preserved`() {
        // GIVEN
        val failure = AppResult.Failure(AppError(AppErrorCode.NETWORK, "offline"))

        // WHEN
        val mapped = failure.map { value: Int -> value * 2 }

        // THEN
        assertSame(failure, mapped)
    }

    @Test
    fun `Given an operation throws when guarded then its exception is mapped to an application failure`() {
        // GIVEN
        val exception = IllegalStateException("broken")

        // WHEN
        val result = appResultOf(
            error = { cause -> AppError(AppErrorCode.STORAGE, "write failed", cause) },
            block = { throw exception },
        )

        // THEN
        val failure = result as AppResult.Failure
        assertEquals(AppErrorCode.STORAGE, failure.error.code)
        assertSame(exception, failure.error.cause)
    }

    @Test
    fun `Given a synchronous operation is cancelled when guarded then cancellation is rethrown`() {
        // GIVEN
        val cancellation = CancellationException("stop")

        // WHEN
        val thrown = assertThrows(CancellationException::class.java) {
            appResultOf(
                error = { cause -> AppError(AppErrorCode.UNKNOWN, "unexpected", cause) },
                block = { throw cancellation },
            )
        }

        // THEN
        assertSame(cancellation, thrown)
    }

    @Test
    fun `Given a suspending operation is cancelled when guarded then cancellation is rethrown`() = runTest {
        // GIVEN
        val cancellation = CancellationException("stop")

        // WHEN
        val thrown = assertFailsWith<CancellationException> {
            suspendAppResultOf(
                error = { cause -> AppError(AppErrorCode.UNKNOWN, "unexpected", cause) },
                block = { throw cancellation },
            )
        }

        // THEN
        assertSame(cancellation, thrown)
    }

    @Test
    fun `Given every application error code when converted for display then it has a stable user message`() {
        // GIVEN
        val expected = mapOf(
            AppErrorCode.NETWORK to "Network unavailable. Cached data is still available.",
            AppErrorCode.TIMEOUT to "The request timed out. Please try again.",
            AppErrorCode.UNAUTHORIZED to "This account needs to be connected again.",
            AppErrorCode.FORBIDDEN to "This account does not have access to that item.",
            AppErrorCode.NOT_FOUND to "The requested build is no longer available.",
            AppErrorCode.VALIDATION to "The supplied information is not valid.",
            AppErrorCode.CONFLICT to "The operation conflicts with the installed application.",
            AppErrorCode.STORAGE to "Secure local storage is unavailable.",
            AppErrorCode.UNKNOWN to "Something went wrong. Please try again.",
        )

        // WHEN
        val messages = AppErrorCode.entries.associateWith { code -> AppError(code, "diagnostic").userMessage() }

        // THEN
        assertEquals(expected, messages)
    }
}
