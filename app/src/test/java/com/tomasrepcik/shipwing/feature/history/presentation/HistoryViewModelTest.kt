package com.tomasrepcik.shipwing.feature.history.presentation

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.feature.history.presentation.history.HistoryAction
import com.tomasrepcik.shipwing.feature.history.presentation.history.HistoryViewModel
import com.tomasrepcik.shipwing.test.FakeHistoryRepository
import com.tomasrepcik.shipwing.test.MainDispatcherRule
import com.tomasrepcik.shipwing.test.TestFixtures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
            sut.onAction(HistoryAction.Started)
            advanceUntilIdle()

            // THEN
            assertFalse(sut.state.value.isLoading)
            assertEquals(listOf(TestFixtures.history()), sut.state.value.entries)
        }

    @Test
    fun `Given a storage failure when started then the SUT exposes diagnostic and stable user errors`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val error = AppError(AppErrorCode.STORAGE, "database unavailable")
            val repository = FakeHistoryRepository(AppResult.Failure(error))
            val sut = HistoryViewModel(repository)

            // WHEN
            sut.onAction(HistoryAction.Started)
            advanceUntilIdle()

            // THEN
            assertEquals(error, sut.state.value.error)
            assertNotNull(sut.state.value.userMessage)
        }
}
