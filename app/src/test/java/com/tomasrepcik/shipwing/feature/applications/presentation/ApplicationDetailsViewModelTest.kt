package com.tomasrepcik.shipwing.feature.applications.presentation

import androidx.lifecycle.SavedStateHandle
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.feature.applications.presentation.details.ApplicationDetailsAction
import com.tomasrepcik.shipwing.feature.applications.presentation.details.ApplicationDetailsViewModel
import com.tomasrepcik.shipwing.test.FakeCatalogRepository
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

    private val catalog = FakeCatalogRepository()
    private val settings = FakeSettingsRepository()
    private val sut = ApplicationDetailsViewModel(
        catalog,
        settings,
        SavedStateHandle(
            mapOf(
                ApplicationDetailsViewModel.ACCOUNT_ID_ARG to TestFixtures.accountId.value,
                ApplicationDetailsViewModel.PACKAGE_ARG to TestFixtures.identity.packageName,
            ),
        ),
    )

    @Test
    fun `given cached releases and application when started then the SUT combines all sources`() =
        runTest(mainDispatcherRule.dispatcher) {
            // Given

            // When
            sut.onAction(ApplicationDetailsAction.Started)
            advanceUntilIdle()

            // Then
            assertFalse(sut.state.value.isLoading)
            assertEquals(listOf(TestFixtures.build()), sut.state.value.releases)
            assertEquals(40L, sut.state.value.installedVersionCode)
        }

    @Test
    fun `given a nonnumeric version when lookup is requested then the SUT explains the validation error`() =
        runTest(mainDispatcherRule.dispatcher) {
            // Given
            sut.onAction(ApplicationDetailsAction.VersionLookupChanged("forty-two"))

            // When
            sut.onAction(ApplicationDetailsAction.LookupClicked)

            // Then
            assertEquals("Enter a numeric version code.", sut.state.value.lookupMessage)
            assertTrue(catalog.lookups.isEmpty())
        }

    @Test
    fun `given a missing numeric version when lookup completes then the SUT reports it unavailable`() =
        runTest(mainDispatcherRule.dispatcher) {
            // Given
            catalog.lookupResult = AppResult.Success(null)
            sut.onAction(ApplicationDetailsAction.VersionLookupChanged("99"))

            // When
            sut.onAction(ApplicationDetailsAction.LookupClicked)
            advanceUntilIdle()

            // Then
            assertEquals(listOf(99L), catalog.lookups)
            assertEquals(
                "Version 99 is unavailable from Google Play and the local cache.",
                sut.state.value.lookupMessage,
            )
        }

    @Test
    fun `given notification persistence fails when a track changes then the SUT shows a stable message`() =
        runTest(mainDispatcherRule.dispatcher) {
            // Given
            settings.saveNotificationsResult = AppResult.Failure(AppError(AppErrorCode.STORAGE, "disk"))

            // When
            sut.onAction(ApplicationDetailsAction.TrackNotificationChanged(TrackType.PRODUCTION, true))
            advanceUntilIdle()

            // Then
            assertTrue(settings.savedNotifications.single()!!.production)
            assertEquals("Notification override could not be saved.", sut.state.value.userMessage)
        }
}
