package com.tomasrepcik.shipwing.feature.applications.presentation

import com.tomasrepcik.shipwing.feature.applications.domain.usecase.SyncCatalogUseCase
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsAction
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsEffect
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsViewModel
import com.tomasrepcik.shipwing.test.FakeAccountRepository
import com.tomasrepcik.shipwing.test.FakeCatalogRepository
import com.tomasrepcik.shipwing.test.FakeNetworkPolicy
import com.tomasrepcik.shipwing.test.FakeNewBuildNotifier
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

    private lateinit var catalog: FakeCatalogRepository
    private lateinit var sut: ApplicationsViewModel

    @Before
    fun setUp() {
        val accounts = FakeAccountRepository()
        catalog = FakeCatalogRepository()
        sut = ApplicationsViewModel(
            catalog,
            accounts,
            SyncCatalogUseCase(
                accounts,
                catalog,
                FakeNewBuildNotifier(),
                FakeSettingsRepository(),
                FakeNetworkPolicy(),
            ),
        )
    }

    @Test
    fun `Given repository applications when the ViewModel starts then it renders the application list`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val expected = listOf(TestFixtures.application())

            // WHEN
            sut.onAction(ApplicationsAction.Started)
            advanceUntilIdle()

            // THEN
            assertFalse(sut.state.value.isLoading)
            assertEquals(expected, sut.state.value.applications)
        }

    @Test
    fun `Given an application identity when it is clicked then typed detail navigation is emitted`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val effect = async { sut.effects.first() }

            // WHEN
            sut.onAction(ApplicationsAction.ApplicationClicked(TestFixtures.identity))
            advanceUntilIdle()

            // THEN
            assertEquals(ApplicationsEffect.NavigateToDetails(TestFixtures.identity), effect.await())
        }

    @Test
    fun `Given rendered applications when refresh completes then content remains and refreshing stops`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            sut.onAction(ApplicationsAction.Started)
            advanceUntilIdle()

            // WHEN
            sut.onAction(ApplicationsAction.RefreshClicked)
            advanceUntilIdle()

            // THEN
            assertFalse(sut.state.value.isRefreshing)
            assertEquals(1, catalog.refreshedAccounts.size)
            assertEquals(listOf(TestFixtures.application()), sut.state.value.applications)
        }
}
