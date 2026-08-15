package com.tomasrepcik.shipwing.feature.downloads.presentation

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.DownloadsAction
import com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.DownloadsEffect
import com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.DownloadsViewModel
import com.tomasrepcik.shipwing.test.FakeDownloadRepository
import com.tomasrepcik.shipwing.test.FakeInstallationRepository
import com.tomasrepcik.shipwing.test.MainDispatcherRule
import com.tomasrepcik.shipwing.test.TestFixtures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DownloadsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val downloads = FakeDownloadRepository()
    private val installation = FakeInstallationRepository()
    private val sut = DownloadsViewModel(downloads, installation)

    @Test
    fun `given downloads and storage usage when started then the SUT renders both streams`() =
        runTest(mainDispatcherRule.dispatcher) {
            // Given

            // When
            sut.onAction(DownloadsAction.Started)
            advanceUntilIdle()

            // Then
            assertFalse(sut.state.value.isLoading)
            assertEquals(listOf(TestFixtures.download()), sut.state.value.downloads)
            assertEquals(1_024L, sut.state.value.storageBytes)
        }

    @Test
    fun `given installation requires downgrade confirmation when install is clicked then the SUT stores its id`() =
        runTest(mainDispatcherRule.dispatcher) {
            // Given
            installation.enqueueResult = AppResult.Failure(
                AppError(
                    AppErrorCode.CONFLICT,
                    "downgrade",
                    context = mapOf("downgradeConfirmationRequired" to "true"),
                ),
            )

            // When
            sut.onAction(DownloadsAction.InstallClicked("download-id"))
            advanceUntilIdle()

            // Then
            assertEquals("download-id", sut.state.value.pendingDowngradeId)
        }

    @Test
    fun `given a pending downgrade when confirmed then the SUT queues it and emits feedback`() =
        runTest(mainDispatcherRule.dispatcher) {
            // Given
            installation.enqueueResult = AppResult.Failure(
                AppError(
                    AppErrorCode.CONFLICT,
                    "downgrade",
                    context = mapOf("downgradeConfirmationRequired" to "true"),
                ),
            )
            sut.onAction(DownloadsAction.InstallClicked("download-id"))
            advanceUntilIdle()
            val effect = async { sut.effects.first() }

            // When
            sut.onAction(DownloadsAction.DowngradeConfirmed)
            advanceUntilIdle()

            // Then
            assertNull(sut.state.value.pendingDowngradeId)
            assertEquals(listOf("download-id"), installation.confirmed)
            assertEquals(DownloadsEffect.ShowMessage("Downgrade queued."), effect.await())
        }
}
