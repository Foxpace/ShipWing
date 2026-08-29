package com.tomasrepcik.shipwing.feature.applications.presentation

import com.tomasrepcik.shipwing.feature.applications.domain.usecase.RefreshStoreAppsUseCase
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsAction
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsEffect
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsViewModel
import com.tomasrepcik.shipwing.test.FakeAccountRepository
import com.tomasrepcik.shipwing.test.FakeStoreAppRepository
import com.tomasrepcik.shipwing.test.FakeNetworkPolicy
import com.tomasrepcik.shipwing.test.StoreAppBuildNotificationsFixture
import com.tomasrepcik.shipwing.test.FakeSettingsRepository
import com.tomasrepcik.shipwing.test.MainDispatcherRule
import com.tomasrepcik.shipwing.test.TestFixtures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ApplicationsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var storeApps: FakeStoreAppRepository
    private lateinit var sut: ApplicationsViewModel

    @Before
    fun setUp() {
        val accounts = FakeAccountRepository()
        storeApps = FakeStoreAppRepository()
        sut = ApplicationsViewModel(
            storeApps,
            accounts,
            RefreshStoreAppsUseCase(
                accounts,
                storeApps,
                StoreAppBuildNotificationsFixture().useCase,
                FakeSettingsRepository(),
                FakeNetworkPolicy(),
            ),
        )
    }

    @Test
    fun `Given repository store apps when the ViewModel starts then it renders the package list`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val expected = listOf(TestFixtures.storeAppPackage())

            // WHEN
            sut.onAction(ApplicationsAction.ScreenOpened)
            advanceUntilIdle()

            // THEN
            assertFalse(sut.state.value.isLoading)
            assertEquals(expected, sut.state.value.applications)
        }

    @Test
    fun `Given a store app package ID when it is clicked then typed detail navigation is emitted`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val effect = async { sut.effects.first() }

            // WHEN
            sut.onAction(ApplicationsAction.ApplicationClicked(TestFixtures.storeAppPackageId))
            advanceUntilIdle()

            // THEN
            assertEquals(ApplicationsEffect.NavigateToDetails(TestFixtures.storeAppPackageId), effect.await())
        }

    @Test
    fun `Given rendered applications when refresh completes then content remains and refreshing stops`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            sut.onAction(ApplicationsAction.ScreenOpened)
            advanceUntilIdle()

            // WHEN
            sut.onAction(ApplicationsAction.RefreshClicked)
            advanceUntilIdle()

            // THEN
            assertFalse(sut.state.value.isRefreshing)
            assertEquals(1, storeApps.refreshedAccounts.size)
            assertEquals(listOf(TestFixtures.storeAppPackage()), sut.state.value.applications)
        }
}
