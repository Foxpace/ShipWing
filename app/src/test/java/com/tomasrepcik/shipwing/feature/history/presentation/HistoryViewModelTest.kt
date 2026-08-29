package com.tomasrepcik.shipwing.feature.history.presentation

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.InstallationAttempt
import com.tomasrepcik.shipwing.feature.history.domain.repository.HistoryRepository
import com.tomasrepcik.shipwing.feature.history.presentation.history.HistoryAction
import com.tomasrepcik.shipwing.feature.history.presentation.history.HistoryViewModel
import com.tomasrepcik.shipwing.test.FakeHistoryRepository
import com.tomasrepcik.shipwing.test.MainDispatcherRule
import com.tomasrepcik.shipwing.test.TestFixtures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `Given installation history when started then the SUT renders entries`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val repository = FakeHistoryRepository()
            val sut = HistoryViewModel(repository)

            // WHEN
            sut.onAction(HistoryAction.ScreenOpened)
            advanceUntilIdle()

            // THEN
            assertFalse(sut.state.value.isLoading)
            assertEquals(listOf(TestFixtures.history()), sut.state.value.entries)
        }

    @Test
    fun `Given a storage failure when started then the SUT exposes the AppError`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val error = AppError(AppErrorCode.STORAGE, "database unavailable")
            val repository = FakeHistoryRepository(AppResult.Failure(error))
            val sut = HistoryViewModel(repository)

            // WHEN
            sut.onAction(HistoryAction.ScreenOpened)
            advanceUntilIdle()

            // THEN
            assertEquals(error, sut.state.value.error)
        }

    @Test
    fun `Given a completed failed observation when retry is clicked then the SUT renders recovered history`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            var nextResult: AppResult<List<InstallationAttempt>> = AppResult.Failure(
                AppError(AppErrorCode.STORAGE, "database unavailable"),
            )
            val repository = object : HistoryRepository {
                override fun observeHistory() = flowOf(nextResult)
                override suspend fun record(attempt: InstallationAttempt) = AppResult.Success(Unit)
                override suspend fun cleanup() = AppResult.Success(Unit)
            }
            val sut = HistoryViewModel(repository)
            sut.onAction(HistoryAction.ScreenOpened)
            advanceUntilIdle()
            nextResult = AppResult.Success(listOf(TestFixtures.history()))

            // WHEN
            sut.onAction(HistoryAction.RetryClicked)
            advanceUntilIdle()

            // THEN
            assertFalse(sut.state.value.isLoading)
            assertEquals(listOf(TestFixtures.history()), sut.state.value.entries)
            assertEquals(null, sut.state.value.error)
        }
}
