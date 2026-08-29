package com.tomasrepcik.shipwing.storeapps.build

import androidx.lifecycle.SavedStateHandle
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.storeapps.build.BuildDetailsAction
import com.tomasrepcik.shipwing.storeapps.build.BuildDetailsEffect
import com.tomasrepcik.shipwing.storeapps.build.BuildDetailsViewModel
import com.tomasrepcik.shipwing.testing.FakeStoreAppRepository
import com.tomasrepcik.shipwing.testing.FakeDownloadRepository
import com.tomasrepcik.shipwing.testing.MainDispatcherRule
import com.tomasrepcik.shipwing.testing.TestFixtures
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

    private val storeApps = FakeStoreAppRepository()
    private val downloads = FakeDownloadRepository()
    private val sut = BuildDetailsViewModel(
        storeApps,
        downloads,
        SavedStateHandle(
            mapOf(
                BuildDetailsViewModel.ACCOUNT_ID_ARG to TestFixtures.accountId.value,
                BuildDetailsViewModel.PACKAGE_ARG to TestFixtures.storeAppPackageId.packageName,
                BuildDetailsViewModel.VERSION_ARG to "42",
            ),
        ),
    )

    @Test
    fun `Given a build with a downloadable APK set when started twice then the SUT loads it only once`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN

            // WHEN
            sut.onAction(BuildDetailsAction.ScreenOpened)
            sut.onAction(BuildDetailsAction.ScreenOpened)
            advanceUntilIdle()

            // THEN
            assertFalse(sut.state.value.isLoading)
            assertEquals(TestFixtures.build(), sut.state.value.build)
            assertEquals(listOf(42L), storeApps.lookups)
        }

    @Test
    fun `Given a failed build load when retry is clicked then the SUT renders the recovered build`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            storeApps.lookupResult = AppResult.Failure(AppError(AppErrorCode.NETWORK, "offline"))
            sut.onAction(BuildDetailsAction.ScreenOpened)
            advanceUntilIdle()
            storeApps.lookupResult = AppResult.Success(TestFixtures.build())

            // WHEN
            sut.onAction(BuildDetailsAction.RetryClicked)
            advanceUntilIdle()

            // THEN
            assertFalse(sut.state.value.isLoading)
            assertEquals(TestFixtures.build(), sut.state.value.build)
            assertEquals(null, sut.state.value.error)
        }

    @Test
    fun `Given cellular approval is required when download is requested then the SUT asks for confirmation`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            sut.onAction(BuildDetailsAction.ScreenOpened)
            advanceUntilIdle()
            downloads.downloadBuildResult = AppResult.Failure(
                AppError(
                    AppErrorCode.NETWORK,
                    "approval",
                    context = mapOf("cellularApprovalRequired" to "true"),
                ),
            )

            // WHEN
            sut.onAction(BuildDetailsAction.DownloadClicked)
            advanceUntilIdle()

            // THEN
            assertTrue(sut.state.value.showCellularConfirmation)
            assertEquals(false, downloads.requests.single().second)
        }

    @Test
    fun `Given cellular confirmation when the retry succeeds then the SUT navigates to downloads`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            sut.onAction(BuildDetailsAction.ScreenOpened)
            advanceUntilIdle()
            val effect = async { sut.effects.first() }

            // WHEN
            sut.onAction(BuildDetailsAction.CellularDownloadConfirmed)
            advanceUntilIdle()

            // THEN
            assertEquals(true, downloads.requests.single().second)
            assertEquals(BuildDetailsEffect.NavigateToDownloads, effect.await())
        }
}
