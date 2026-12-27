package com.tomasrepcik.shipwing.diagnostics

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.toDiagnosticIssue
import com.tomasrepcik.shipwing.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DiagnosticsViewModelTest {
    @get:Rule val dispatcher = MainDispatcherRule()

    @Test
    fun `Given saved errors when selected then details open and dismiss`() = runTest(dispatcher.dispatcher) {
        // GIVEN
        val issue = SavedDiagnosticIssue("first", 1L, AppError(AppErrorCode.NETWORK, "offline").toDiagnosticIssue())
        val repository = FakeDiagnostics(AppResult.Success(listOf(issue)))
        val viewModel = DiagnosticsViewModel(repository)
        viewModel.onAction(DiagnosticsAction.ScreenOpened)
        advanceUntilIdle()

        // WHEN
        viewModel.onAction(DiagnosticsAction.IssueClicked(issue.id))

        // THEN
        assertEquals(issue, viewModel.state.value.selectedIssue)

        // WHEN
        viewModel.onAction(DiagnosticsAction.DetailsDismissed)

        // THEN
        assertNull(viewModel.state.value.selectedIssue)
    }

    @Test
    fun `Given loading failed when retried then the error clears and saved errors are shown`() =
        runTest(dispatcher.dispatcher) {
            // GIVEN
            val error = AppError(AppErrorCode.STORAGE, "unavailable")
            val repository = FakeDiagnostics(AppResult.Failure(error))
            val viewModel = DiagnosticsViewModel(repository)
            viewModel.onAction(DiagnosticsAction.ScreenOpened)
            advanceUntilIdle()
            assertEquals(error, viewModel.state.value.error)

            // WHEN
            repository.rows.value = AppResult.Success(emptyList())
            viewModel.onAction(DiagnosticsAction.RetryClicked)
            advanceUntilIdle()

            // THEN
            assertNull(viewModel.state.value.error)
            assertEquals(false, viewModel.state.value.isLoading)
        }

    @Test
    fun `Given diagnostics when back is clicked then the route returns to settings`() =
        runTest(dispatcher.dispatcher) {
            // GIVEN
            val viewModel = DiagnosticsViewModel(FakeDiagnostics(AppResult.Success(emptyList())))

            // WHEN
            viewModel.onAction(DiagnosticsAction.BackClicked)

            // THEN
            assertEquals(DiagnosticsEffect.NavigateBack, viewModel.effects.first())
        }

    private class FakeDiagnostics(initial: AppResult<List<SavedDiagnosticIssue>>) : DiagnosticRepository {
        val rows = MutableStateFlow(initial)
        override fun observeIssues() = rows
    }
}
