package com.tomasrepcik.shipwing.storeapps

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppDiagnostics
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.AccountType
import com.tomasrepcik.shipwing.settings.ShipWingSettings
import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId
import com.tomasrepcik.shipwing.storeapps.AccountStoreAppRefresh
import com.tomasrepcik.shipwing.storeapps.RefreshStoreAppsUseCase
import com.tomasrepcik.shipwing.storeapps.StoreAppRefreshSummary
import com.tomasrepcik.shipwing.testing.DataFixtures
import com.tomasrepcik.shipwing.testing.FakeAccountRepository
import com.tomasrepcik.shipwing.testing.FakeStoreAppRepository
import com.tomasrepcik.shipwing.testing.FakeNetworkPolicy
import com.tomasrepcik.shipwing.testing.StoreAppBuildNotificationsFixture
import com.tomasrepcik.shipwing.testing.FakeSettingsRepository
import com.tomasrepcik.shipwing.testing.TestFixtures
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RefreshStoreAppsUseCaseTest {
    private lateinit var accounts: FakeAccountRepository
    private lateinit var storeApps: FakeStoreAppRepository
    private lateinit var notifications: StoreAppBuildNotificationsFixture
    private lateinit var settings: FakeSettingsRepository
    private lateinit var network: FakeNetworkPolicy
    private lateinit var sut: RefreshStoreAppsUseCase

    @Before
    fun setUp() {
        AppDiagnostics.clearRecentIssues()
        accounts = FakeAccountRepository(AppResult.Success(listOf(CONNECTED)))
        storeApps = FakeStoreAppRepository()
        notifications = StoreAppBuildNotificationsFixture()
        settings = FakeSettingsRepository()
        network = FakeNetworkPolicy()
        sut = RefreshStoreAppsUseCase(accounts, storeApps, notifications.useCase, settings, network)
    }

    @After
    fun tearDown() {
        AppDiagnostics.clearRecentIssues()
    }

    @Test
    fun `Given notification publishing fails after refresh then the SUT reports and records the secondary issue`() =
        runTest {
            // GIVEN
            val newStoreAppBuildKey = storeAppBuildId(CONNECTED.id)
            val notificationError = AppError(AppErrorCode.UNKNOWN, "notification unavailable")
            storeApps.refreshResults[CONNECTED.id] = AppResult.Success(
                AccountStoreAppRefresh(3, 4, listOf(newStoreAppBuildKey), false),
            )
            notifications.publishResult = AppResult.Failure(notificationError)

            // WHEN
            val storeAppRefreshResult = sut()

            // THEN
            assertTrue(storeAppRefreshResult is AppResult.Success)
            assertEquals(
                listOf(CONNECTED.label),
                (storeAppRefreshResult as AppResult.Success).value.failedAccountLabels,
            )
            val recordedIssue = AppDiagnostics.recentIssues().single { issue ->
                issue.operation == "publishStoreAppBuildNotification"
            }
            assertEquals(notificationError.code, recordedIssue.code)
        }

    @Test
    fun `Given mixed account states when refreshing then only connected releases are notified`() = runTest {
        // GIVEN
        val newStoreAppBuildKey = storeAppBuildId(CONNECTED.id)
        accounts.observed.value = AppResult.Success(listOf(CONNECTED, DISCONNECTED))
        storeApps.refreshResults[CONNECTED.id] = AppResult.Success(
            AccountStoreAppRefresh(3, 4, listOf(newStoreAppBuildKey), false),
        )

        // WHEN
        val storeAppRefreshResult = sut()

        // THEN
        assertEquals(listOf(CONNECTED.id), storeApps.refreshedAccounts)
        assertEquals(listOf(newStoreAppBuildKey), notifications.published)
        assertEquals(AppResult.Success(StoreAppRefreshSummary(3, 4, emptyList())), storeAppRefreshResult)
    }

    @Test
    fun `Given an account refresh fails when refreshing then its label is reported in the summary`() = runTest {
        // GIVEN
        storeApps.refreshResults[CONNECTED.id] = AppResult.Failure(AppError(AppErrorCode.NETWORK, "offline"))

        // WHEN
        val storeAppRefreshResult = sut()

        // THEN
        assertTrue(storeAppRefreshResult is AppResult.Success)
        assertEquals(
            listOf(CONNECTED.label),
            (storeAppRefreshResult as AppResult.Success).value.failedAccountLabels,
        )
    }

    @Test
    fun `Given cellular metadata is disabled when refresh runs on cellular then refresh is blocked`() = runTest {
        // GIVEN
        settings.settingsState.value = AppResult.Success(ShipWingSettings(allowCellularMetadata = false))
        network.cellular = true

        // WHEN
        val storeAppRefreshResult = sut()

        // THEN
        assertEquals(AppErrorCode.NETWORK, (storeAppRefreshResult as AppResult.Failure).error.code)
        assertEquals("true", storeAppRefreshResult.error.context["cellularBlocked"])
        assertTrue(storeApps.refreshedAccounts.isEmpty())
    }

    private fun storeAppBuildId(accountId: AccountId) = StoreAppBuildId(
        accountId,
        DataFixtures.packageName,
        "internal",
        DataFixtures.versionCode,
    )

    private companion object {
        val CONNECTED = TestFixtures.account(id = AccountId("connected")).copy(type = AccountType.GOOGLE)
        val DISCONNECTED = TestFixtures.account(id = AccountId("disconnected"), connected = false)
    }
}
