package com.tomasrepcik.shipwing.feature.downloads.presentation

import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.common.createUiText
import com.tomasrepcik.shipwing.feature.downloads.domain.model.DownloadedApkSet
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadedBuildInstaller
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadedBuildInstallation
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadedBuildVerifier
import com.tomasrepcik.shipwing.feature.downloads.domain.usecase.InstallDownloadedBuildUseCase
import com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.DownloadsAction
import com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.DownloadsViewModel
import com.tomasrepcik.shipwing.test.FakeDownloadRepository
import com.tomasrepcik.shipwing.test.FakeHistoryRepository
import com.tomasrepcik.shipwing.test.MainDispatcherRule
import com.tomasrepcik.shipwing.test.TestFixtures
import java.time.Clock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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

    @Test
    fun `Given downloads and storage usage when started then the ViewModel renders both streams`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val fixture = downloadsFixture()

            // WHEN
            fixture.viewModel.onAction(DownloadsAction.ScreenOpened)
            advanceUntilIdle()

            // THEN
            val currentDownloadsState = fixture.viewModel.state.value
            assertFalse(currentDownloadsState.isLoading)
            assertEquals(listOf(TestFixtures.download()), currentDownloadsState.downloads)
            assertEquals(1_024L, currentDownloadsState.storageBytes)
        }

    @Test
    fun `Given an older downloaded build when install is clicked then the ViewModel requests confirmation`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val fixture = downloadsFixture()

            // WHEN
            fixture.viewModel.onAction(DownloadsAction.InstallClicked("download-id"))
            advanceUntilIdle()

            // THEN
            val currentDownloadsState = fixture.viewModel.state.value
            assertEquals("download-id", currentDownloadsState.pendingDowngradeId)
        }

    @Test
    fun `Given an older build awaiting confirmation when confirmed then installation starts and feedback is stated`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val fixture = downloadsFixture()
            fixture.viewModel.onAction(DownloadsAction.InstallClicked("download-id"))
            advanceUntilIdle()
            // WHEN
            fixture.viewModel.onAction(DownloadsAction.DowngradeConfirmed)
            advanceUntilIdle()

            // THEN
            val currentDownloadsState = fixture.viewModel.state.value
            assertNull(currentDownloadsState.pendingDowngradeId)
            assertEquals(listOf("download-id"), fixture.downloadRepository.installed)
            assertEquals(createUiText(R.string.download_downgrade_queued), currentDownloadsState.notice)
        }

    @Test
    fun `Given an active download when cancel is clicked then the ViewModel cancels it explicitly`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val fixture = downloadsFixture()

            // WHEN
            fixture.viewModel.onAction(DownloadsAction.CancelClicked("download-id"))
            advanceUntilIdle()

            // THEN
            assertEquals(listOf("download-id"), fixture.downloadRepository.cancelled)
        }

    private fun TestScope.downloadsFixture(): DownloadsFixture {
        val fakeDownloadRepository = FakeDownloadRepository()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val installDownloadedBuild = InstallDownloadedBuildUseCase(
            downloadRepository = fakeDownloadRepository,
            downloadedBuildInstallation = DownloadedBuildInstallation(SuccessfulVerifier, SuccessfulInstaller),
            historyRepository = FakeHistoryRepository(),
            applicationScope = backgroundScope,
            dispatchers = TestDispatchers(dispatcher),
            clock = Clock.systemUTC(),
        )
        return DownloadsFixture(
            fakeDownloadRepository,
            DownloadsViewModel(fakeDownloadRepository, installDownloadedBuild),
        )
    }

    private data class DownloadsFixture(
        val downloadRepository: FakeDownloadRepository,
        val viewModel: DownloadsViewModel,
    )

    private data object SuccessfulVerifier : DownloadedBuildVerifier {
        override fun verifyInstallable(downloadedApkSet: DownloadedApkSet): AppResult<Unit> =
            AppResult.Success(Unit)
    }

    private data object SuccessfulInstaller : DownloadedBuildInstaller {
        override fun isShipWingPackage(packageName: String): Boolean = false
        override suspend fun install(downloadedApkSet: DownloadedApkSet): AppResult<Unit> =
            AppResult.Success(Unit)
        override suspend fun uninstall(packageName: String): AppResult<Unit> = AppResult.Success(Unit)
    }

    private class TestDispatchers(
        override val io: CoroutineDispatcher,
    ) : DispatchersProvider {
        override val default: CoroutineDispatcher = io
    }
}
