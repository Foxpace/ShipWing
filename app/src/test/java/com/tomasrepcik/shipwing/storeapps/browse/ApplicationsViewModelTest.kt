package com.tomasrepcik.shipwing.storeapps.browse

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.toUserNotice
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.storeapps.icons.AppIconBytes
import com.tomasrepcik.shipwing.storeapps.icons.ObserveInstalledIconsUseCase
import com.tomasrepcik.shipwing.testing.AppInstallationFixture
import com.tomasrepcik.shipwing.testing.FakeAccountRepository
import com.tomasrepcik.shipwing.testing.FakeAppIcons
import com.tomasrepcik.shipwing.testing.FakeStoreAppRepository
import com.tomasrepcik.shipwing.testing.MainDispatcherRule
import com.tomasrepcik.shipwing.testing.TestFixtures
import com.tomasrepcik.shipwing.testing.refreshAppsFixture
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

    private val icons = FakeAppIcons()
    private val accounts = FakeAccountRepository()
    private lateinit var storeApps: FakeStoreAppRepository
    private lateinit var sut: ApplicationsViewModel

    @Before
    fun setUp() {
        storeApps = FakeStoreAppRepository()
        sut = ApplicationsViewModel(
            ObserveApplicationsUseCase(storeApps, accounts),
            refreshAppsFixture(accounts, storeApps),
            AppInstallationFixture(mainDispatcherRule.dispatcher, storeApps).useCase,
            ObserveInstalledIconsUseCase(icons),
            storeApps.installedApps,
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

    @Test
    fun `Given authorization fails when refreshing then the reason is shown and cached apps remain`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            sut.onAction(ApplicationsAction.ScreenOpened)
            advanceUntilIdle()
            val authorizationError = AppError(AppErrorCode.UNAUTHORIZED, "consent required")
            storeApps.refreshResults[TestFixtures.accountId] = AppResult.Failure(authorizationError)

            // WHEN
            sut.onAction(ApplicationsAction.RefreshClicked)
            advanceUntilIdle()

            // THEN
            assertFalse(sut.state.value.isRefreshing)
            assertEquals(authorizationError, sut.state.value.error)
            assertEquals(authorizationError.toUserNotice(), sut.state.value.notice)
            assertEquals(listOf(TestFixtures.storeAppPackage()), sut.state.value.applications)
        }

    @Test
    fun `Given the overview when adding an account then onboarding opens directly`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val effect = async { sut.effects.first() }

            // WHEN
            sut.onAction(ApplicationsAction.AddAccountClicked)

            // THEN
            assertEquals(ApplicationsEffect.NavigateToOnboarding, effect.await())
        }

    @Test
    fun `Given a failed refresh when retry is tapped then Play is queried again`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val error = AppError(AppErrorCode.NETWORK, "offline")
            storeApps.refreshResults[TestFixtures.accountId] = AppResult.Failure(error)
            sut.onAction(ApplicationsAction.RefreshClicked)
            advanceUntilIdle()
            assertEquals(error, sut.state.value.error)

            // WHEN
            storeApps.refreshResults.clear()
            sut.onAction(ApplicationsAction.RetryClicked)
            advanceUntilIdle()

            // THEN
            assertEquals(2, storeApps.refreshedAccounts.size)
            assertEquals(null, sut.state.value.error)
        }

    @Test
    fun `Given a cached overview when accounts fail then the apps stay visible with the error`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            sut.onAction(ApplicationsAction.ScreenOpened)
            advanceUntilIdle()
            val error = AppError(AppErrorCode.STORAGE, "accounts unavailable")

            // WHEN
            accounts.observed.value = AppResult.Failure(error)
            advanceUntilIdle()

            // THEN
            assertEquals(error, sut.state.value.error)
            assertEquals(error.toUserNotice(), sut.state.value.notice)
            assertEquals(listOf(TestFixtures.storeAppPackage()), sut.state.value.applications)
        }

    @Test
    fun `Given an installed app when uninstalled then its icon disappears without another device read`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            val bytes = byteArrayOf(1)
            icons.bytes = bytes
            sut.onAction(ApplicationsAction.ScreenOpened)
            advanceUntilIdle()
            bytes[0] = 2
            val icon = sut.state.value.icons[TestFixtures.storeAppPackageId]
            assertEquals(AppIconBytes.from(byteArrayOf(1)), icon)

            // WHEN
            val uninstalled = TestFixtures.storeAppPackage(installedVersionCode = null)
            storeApps.applications.value = AppResult.Success(listOf(uninstalled))
            advanceUntilIdle()

            // THEN
            assertEquals(emptyMap<StoreAppPackageId, AppIconBytes>(), sut.state.value.icons)
            assertEquals(listOf(TestFixtures.storeAppPackageId), icons.requested)
        }

    @Test
    fun `Given a removed profile when its apps reappear then stale icons are not reused`() =
        runTest(mainDispatcherRule.dispatcher) {
            // GIVEN
            icons.bytes = byteArrayOf(1)
            sut.onAction(ApplicationsAction.ScreenOpened)
            advanceUntilIdle()
            storeApps.applications.value = AppResult.Success(emptyList())
            advanceUntilIdle()
            assertEquals(emptyMap<StoreAppPackageId, AppIconBytes>(), sut.state.value.icons)

            // WHEN
            icons.bytes = byteArrayOf(2)
            storeApps.applications.value = AppResult.Success(listOf(TestFixtures.storeAppPackage()))
            advanceUntilIdle()

            // THEN
            val icon = sut.state.value.icons[TestFixtures.storeAppPackageId]
            assertEquals(AppIconBytes.from(byteArrayOf(2)), icon)
        }
}
