package com.tomasrepcik.shipwing.feature.applications.domain

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AccountType
import com.tomasrepcik.shipwing.core.model.AppSettings
import com.tomasrepcik.shipwing.core.model.ReleaseKey
import com.tomasrepcik.shipwing.feature.applications.domain.repository.RefreshSummary
import com.tomasrepcik.shipwing.feature.applications.domain.usecase.SyncCatalogUseCase
import com.tomasrepcik.shipwing.feature.applications.domain.usecase.SyncSummary
import com.tomasrepcik.shipwing.test.DataFixtures
import com.tomasrepcik.shipwing.test.FakeAccountRepository
import com.tomasrepcik.shipwing.test.FakeCatalogRepository
import com.tomasrepcik.shipwing.test.FakeNetworkPolicy
import com.tomasrepcik.shipwing.test.FakeNewBuildNotifier
import com.tomasrepcik.shipwing.test.FakeSettingsRepository
import com.tomasrepcik.shipwing.test.TestFixtures
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SyncCatalogUseCaseTest {
    private lateinit var accounts: FakeAccountRepository
    private lateinit var catalog: FakeCatalogRepository
    private lateinit var notifier: FakeNewBuildNotifier
    private lateinit var settings: FakeSettingsRepository
    private lateinit var network: FakeNetworkPolicy
    private lateinit var sut: SyncCatalogUseCase

    @Before
    fun setUp() {
        accounts = FakeAccountRepository(AppResult.Success(listOf(CONNECTED)))
        catalog = FakeCatalogRepository()
        notifier = FakeNewBuildNotifier()
        settings = FakeSettingsRepository()
        network = FakeNetworkPolicy()
        sut = SyncCatalogUseCase(accounts, catalog, notifier, settings, network)
    }

    @Test
    fun `Given mixed account states when syncing then only connected releases are notified`() = runTest {
        // GIVEN
        val key = releaseKey(CONNECTED.id)
        accounts.observed.value = AppResult.Success(listOf(CONNECTED, DISCONNECTED))
        catalog.refreshResults[CONNECTED.id] = AppResult.Success(RefreshSummary(3, 4, listOf(key), false))

        // WHEN
        val result = sut()

        // THEN
        assertEquals(listOf(CONNECTED.id), catalog.refreshedAccounts)
        assertEquals(listOf(listOf(key)), notifier.calls)
        assertEquals(AppResult.Success(SyncSummary(3, 4, emptyList())), result)
    }

    @Test
    fun `Given an account refresh fails when syncing then its label is reported in the summary`() = runTest {
        // GIVEN
        catalog.refreshResults[CONNECTED.id] = AppResult.Failure(AppError(AppErrorCode.NETWORK, "offline"))

        // WHEN
        val result = sut()

        // THEN
        assertTrue(result is AppResult.Success)
        assertEquals(listOf(CONNECTED.label), (result as AppResult.Success).value.failedAccountLabels)
    }

    @Test
    fun `Given cellular metadata is disabled when catalog sync runs on cellular then refresh is blocked`() = runTest {
        // GIVEN
        settings.settingsState.value = AppResult.Success(AppSettings(allowCellularMetadata = false))
        network.cellular = true

        // WHEN
        val result = sut()

        // THEN
        assertEquals(AppErrorCode.NETWORK, (result as AppResult.Failure).error.code)
        assertEquals("true", result.error.context["cellularBlocked"])
        assertTrue(catalog.refreshedAccounts.isEmpty())
    }

    private fun releaseKey(accountId: AccountId) = ReleaseKey(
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
