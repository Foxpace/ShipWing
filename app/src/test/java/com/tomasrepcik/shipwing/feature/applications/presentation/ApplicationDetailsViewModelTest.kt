package com.tomasrepcik.shipwing.feature.applications.presentation

import androidx.lifecycle.SavedStateHandle
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.createUiText
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.core.model.NotificationStatus
import com.tomasrepcik.shipwing.feature.applications.presentation.details.ApplicationDetailsAction
import com.tomasrepcik.shipwing.feature.applications.presentation.details.ApplicationDetailsViewModel
import com.tomasrepcik.shipwing.test.FakeStoreAppRepository
import com.tomasrepcik.shipwing.test.FakeSettingsRepository
import com.tomasrepcik.shipwing.test.MainDispatcherRule
import com.tomasrepcik.shipwing.test.TestFixtures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ApplicationDetailsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val storeApps = FakeStoreAppRepository()
    private val settings = FakeSettingsRepository()
    private val sut = ApplicationDetailsViewModel(
        storeApps,
        settings,
        SavedStateHandle(
            mapOf(
                ApplicationDetailsViewModel.ACCOUNT_ID_ARG to TestFixtures.accountId.value,
                ApplicationDetailsViewModel.PACKAGE_ARG to TestFixtures.storeAppPackageId.packageName,
            ),
        ),
    )

    @Test
    fun `Given cached builds and a store app package when started then the SUT combines all sources`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN

            // WHEN
            sut.onAction(ApplicationDetailsAction.ScreenOpened)
            advanceUntilIdle()

            // THEN
            assertFalse(sut.state.value.isLoading)
            assertEquals(listOf(TestFixtures.build()), sut.state.value.releases)
            assertEquals(40L, sut.state.value.installedVersionCode)
        }

    @Test
    fun `Given a nonnumeric version when lookup is requested then the SUT explains the validation error`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            sut.onAction(ApplicationDetailsAction.VersionLookupChanged("forty-two"))

            // WHEN
            sut.onAction(ApplicationDetailsAction.LookupClicked)

            // THEN
            assertEquals(createUiText(R.string.details_numeric_version_required), sut.state.value.lookupMessage)
            assertTrue(storeApps.lookups.isEmpty())
        }

    @Test
    fun `Given a missing numeric version when lookup completes then the SUT reports it unavailable`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            storeApps.lookupResult = AppResult.Success(null)
            sut.onAction(ApplicationDetailsAction.VersionLookupChanged("99"))

            // WHEN
            sut.onAction(ApplicationDetailsAction.LookupClicked)
            advanceUntilIdle()

            // THEN
            assertEquals(listOf(99L), storeApps.lookups)
            assertEquals(
                createUiText(R.string.details_version_unavailable, 99L),
                sut.state.value.lookupMessage,
            )
        }

    @Test
    fun `Given notification persistence fails when a track changes then the SUT keeps the AppError`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val error = AppError(AppErrorCode.STORAGE, "disk")
            settings.saveStoreAppNotificationsResult = AppResult.Failure(error)

            // WHEN
            sut.onAction(
                ApplicationDetailsAction.TrackNotificationChanged(
                    TrackType.PRODUCTION,
                    NotificationStatus.ENABLED,
                ),
            )
            advanceUntilIdle()

            // THEN
            assertEquals(NotificationStatus.ENABLED, settings.savedTrackRules.single()!!.production)
            assertEquals(error, sut.state.value.error)
        }
}
