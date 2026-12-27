package com.tomasrepcik.shipwing.platform

import com.tomasrepcik.shipwing.R
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import java.util.concurrent.CancellationException

class AppResultTest {
    @Test
    fun `Given a successful result when mapped then the transformed value is returned`() {
        // GIVEN
        val successfulNumber: AppResult<Int> = AppResult.Success(21)

        // WHEN
        val mappedNumber = successfulNumber.map { number -> number * 2 }

        // THEN
        assertEquals(AppResult.Success(42), mappedNumber)
    }

    @Test
    fun `Given a failed result when mapped then the original failure is preserved`() {
        // GIVEN
        val failure = AppResult.Failure(AppError(AppErrorCode.NETWORK, "offline"))

        // WHEN
        val mappedFailure = failure.map { number: Int -> number * 2 }

        // THEN
        assertSame(failure, mappedFailure)
    }

    @Test
    fun `Given an operation throws when guarded then its exception is mapped to an AppResult failure`() {
        // GIVEN
        val exception = IllegalStateException("broken")

        // WHEN
        val guardedOperationResult = runAsAppResult(
            error = { cause -> AppError(AppErrorCode.STORAGE, "write failed", cause) },
            block = { throw exception },
        )

        // THEN
        val failure = guardedOperationResult as AppResult.Failure
        assertEquals(AppErrorCode.STORAGE, failure.error.code)
        assertSame(exception, failure.error.cause)
    }

    @Test
    fun `Given a synchronous operation is cancelled when guarded then cancellation is rethrown`() {
        // GIVEN
        val cancellation = CancellationException("stop")

        // WHEN
        val thrown = assertThrows(CancellationException::class.java) {
            runAsAppResult(
                error = { cause -> AppError(AppErrorCode.UNKNOWN, "unexpected", cause) },
                block = { throw cancellation },
            )
        }

        // THEN
        assertSame(cancellation, thrown)
    }

    @Test
    fun `Given a suspending operation is cancelled when guarded then cancellation is rethrown`() {
        // GIVEN
        val cancellation = CancellationException("stop")

        // WHEN
        val thrown = assertThrows(CancellationException::class.java) {
            runTest {
                runSuspendAsAppResult(
                    error = { cause -> AppError(AppErrorCode.UNKNOWN, "unexpected", cause) },
                    block = { throw cancellation },
                )
            }
        }

        // THEN
        assertSame(cancellation, thrown)
    }

    @Test
    fun `Given a shared AppError when a suspending operation fails then AppResult retains its cause`() = runTest {
        // GIVEN
        val storageError = AppError(AppErrorCode.STORAGE, "write failed")
        val exception = IllegalStateException("broken")

        // WHEN
        val guardedOperationResult = runSuspendAsAppResult(storageError) { throw exception }

        // THEN
        val failure = guardedOperationResult as AppResult.Failure
        assertEquals(AppErrorCode.STORAGE, failure.error.code)
        assertSame(exception, failure.error.cause)
    }

    @Test
    fun `Given a stream fails when represented as AppResult then it emits an AppResult failure`() = runTest {
        // GIVEN
        val storageError = AppError(AppErrorCode.STORAGE, "observation failed")
        val exception = IllegalStateException("broken")

        // WHEN
        val observedResult = flow<Int> { throw exception }.asAppResult(storageError).single()

        // THEN
        val failure = observedResult as AppResult.Failure
        assertEquals(AppErrorCode.STORAGE, failure.error.code)
        assertSame(exception, failure.error.cause)
    }

    @Test
    fun `Given every app error code when converted for display then it has a stable user message`() {
        // GIVEN
        val expected = mapOf(
            AppErrorCode.NETWORK to createUiText(R.string.error_network),
            AppErrorCode.TIMEOUT to createUiText(R.string.error_timeout),
            AppErrorCode.UNAUTHORIZED to createUiText(R.string.error_unauthorized),
            AppErrorCode.FORBIDDEN to createUiText(R.string.error_forbidden),
            AppErrorCode.NOT_FOUND to createUiText(R.string.error_not_found),
            AppErrorCode.VALIDATION to createUiText(R.string.error_validation),
            AppErrorCode.CONFLICT to createUiText(R.string.error_conflict),
            AppErrorCode.STORAGE to createUiText(R.string.error_storage),
            AppErrorCode.UNKNOWN to createUiText(R.string.error_unknown),
        )

        // WHEN
        val messages = AppErrorCode.entries.associateWith { code -> AppError(code, "diagnostic").toUserMessage() }

        // THEN
        assertEquals(expected, messages)
    }
}
