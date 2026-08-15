package com.tomasrepcik.shipwing.feature.applications.presentation

import androidx.lifecycle.SavedStateHandle
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.feature.applications.presentation.build.BuildDetailsAction
import com.tomasrepcik.shipwing.feature.applications.presentation.build.BuildDetailsEffect
import com.tomasrepcik.shipwing.feature.applications.presentation.build.BuildDetailsViewModel
import com.tomasrepcik.shipwing.test.FakeCatalogRepository
import com.tomasrepcik.shipwing.test.FakeDownloadRepository
import com.tomasrepcik.shipwing.test.MainDispatcherRule
import com.tomasrepcik.shipwing.test.TestFixtures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BuildDetailsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val catalog = FakeCatalogRepository()
    private val downloads = FakeDownloadRepository()
    private val sut = BuildDetailsViewModel(
        catalog,
        downloads,
        SavedStateHandle(
            mapOf(
                BuildDetailsViewModel.ACCOUNT_ID_ARG to TestFixtures.accountId.value,
                BuildDetailsViewModel.PACKAGE_ARG to TestFixtures.identity.packageName,
                BuildDetailsViewModel.VERSION_ARG to "42",
            ),
        ),
    )

    @Test
    fun `given a cached build with artifacts when started twice then the SUT loads it only once`() =
        runTest(mainDispatcherRule.dispatcher) {
            // Given

            // When
            sut.onAction(BuildDetailsAction.Started)
            sut.onAction(BuildDetailsAction.Started)
            advanceUntilIdle()

            // Then
            assertFalse(sut.state.value.isLoading)
            assertEquals(TestFixtures.build(), sut.state.value.build)
            assertEquals(listOf(42L), catalog.lookups)
        }

    @Test
    fun `given cellular approval is required when download is requested then the SUT asks for confirmation`() =
        runTest(mainDispatcherRule.dispatcher) {
            // Given
            sut.onAction(BuildDetailsAction.Started)
            advanceUntilIdle()
            downloads.requestResult = AppResult.Failure(
                AppError(
                    AppErrorCode.NETWORK,
                    "approval",
                    context = mapOf("cellularApprovalRequired" to "true"),
                ),
            )

            // When
            sut.onAction(BuildDetailsAction.DownloadClicked)
            advanceUntilIdle()

            // Then
            assertTrue(sut.state.value.showCellularConfirmation)
            assertEquals(false, downloads.requests.single().second)
        }

    @Test
    fun `given cellular confirmation when the retry succeeds then the SUT navigates to downloads`() =
        runTest(mainDispatcherRule.dispatcher) {
            // Given
            sut.onAction(BuildDetailsAction.Started)
            advanceUntilIdle()
            val effect = async { sut.effects.first() }

            // When
            sut.onAction(BuildDetailsAction.CellularDownloadConfirmed)
            advanceUntilIdle()

            // Then
            assertEquals(true, downloads.requests.single().second)
            assertEquals(BuildDetailsEffect.NavigateToDownloads, effect.await())
        }
}
