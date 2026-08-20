package com.tomasrepcik.shipwing.core.common

import com.tomasrepcik.shipwing.R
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
            AppErrorCode.NETWORK to uiText(R.string.error_network),
            AppErrorCode.TIMEOUT to uiText(R.string.error_timeout),
            AppErrorCode.UNAUTHORIZED to uiText(R.string.error_unauthorized),
            AppErrorCode.FORBIDDEN to uiText(R.string.error_forbidden),
            AppErrorCode.NOT_FOUND to uiText(R.string.error_not_found),
            AppErrorCode.VALIDATION to uiText(R.string.error_validation),
            AppErrorCode.CONFLICT to uiText(R.string.error_conflict),
            AppErrorCode.STORAGE to uiText(R.string.error_storage),
            AppErrorCode.UNKNOWN to uiText(R.string.error_unknown),
        )

        // WHEN
        val messages = AppErrorCode.entries.associateWith { code -> AppError(code, "diagnostic").userMessage() }

        // THEN
        assertEquals(expected, messages)
    }
}
