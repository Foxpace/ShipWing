package com.tomasrepcik.shipwing.feature.applications.presentation

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AccountProfile
import com.tomasrepcik.shipwing.core.model.AccountType
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.AppSettings
import com.tomasrepcik.shipwing.core.model.ApplicationNotificationPreferences
import com.tomasrepcik.shipwing.core.model.ApplicationSummary
import com.tomasrepcik.shipwing.core.model.NotificationPreferences
import com.tomasrepcik.shipwing.core.model.ReleaseBuild
import com.tomasrepcik.shipwing.core.model.ThemeMode
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.core.network.NetworkPolicy
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import com.tomasrepcik.shipwing.feature.applications.domain.repository.CatalogRepository
import com.tomasrepcik.shipwing.feature.applications.domain.repository.RefreshSummary
import com.tomasrepcik.shipwing.feature.applications.domain.usecase.SyncCatalogUseCase
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.NewBuildNotifier
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SettingsRepository
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsAction
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsEffect
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ApplicationsViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun startedRendersRepositoryApplications() = runTest(dispatcher) {
        val catalog = FakeCatalogRepository()
        val viewModel = viewModel(catalog)

        viewModel.onAction(ApplicationsAction.Started)
        advanceUntilIdle()

        assertFalse(viewModel.state.value.isLoading)
        assertEquals(listOf(TEST_APPLICATION), viewModel.state.value.applications)
    }

    @Test
    fun applicationClickEmitsTypedNavigationEffect() = runTest(dispatcher) {
        val viewModel = viewModel(FakeCatalogRepository())
        val effect = async { viewModel.effects.first() }

        viewModel.onAction(ApplicationsAction.ApplicationClicked(TEST_IDENTITY))
        advanceUntilIdle()

        assertEquals(ApplicationsEffect.NavigateToDetails(TEST_IDENTITY), effect.await())
    }

    @Test
    fun refreshCompletesAndRetainsContent() = runTest(dispatcher) {
        val catalog = FakeCatalogRepository()
        val viewModel = viewModel(catalog)
        viewModel.onAction(ApplicationsAction.Started)
        advanceUntilIdle()

        viewModel.onAction(ApplicationsAction.RefreshClicked)
        advanceUntilIdle()

        assertFalse(viewModel.state.value.isRefreshing)
        assertEquals(1, catalog.refreshCount)
        assertEquals(listOf(TEST_APPLICATION), viewModel.state.value.applications)
    }

    private fun viewModel(catalog: FakeCatalogRepository) = ApplicationsViewModel(
        catalog,
        FakeAccountRepository(),
        SyncCatalogUseCase(
            FakeAccountRepository(),
            catalog,
            FakeNewBuildNotifier,
            FakeSettingsRepository,
            FakeNetworkPolicy,
        ),
    )

    private object FakeNewBuildNotifier : NewBuildNotifier {
        override suspend fun notifyNewBuilds(
            releases: List<com.tomasrepcik.shipwing.core.model.ReleaseKey>,
        ): AppResult<Unit> = AppResult.Success(Unit)
    }

    private object FakeNetworkPolicy : NetworkPolicy {
        override fun isCellular(): Boolean = false
    }

    private object FakeSettingsRepository : SettingsRepository {
        override fun observeSettings(): Flow<AppResult<AppSettings>> =
            MutableStateFlow(AppResult.Success(AppSettings()))
        override fun observeApplicationNotifications(
            identity: AppIdentity,
        ): Flow<AppResult<ApplicationNotificationPreferences>> = error("Not used")

        override suspend fun settings(): AppResult<AppSettings> = AppResult.Success(AppSettings())
        override suspend fun setPrivacyLock(enabled: Boolean): AppResult<Unit> = error("Not used")
        override suspend fun setAllowCellularMetadata(enabled: Boolean): AppResult<Unit> = error("Not used")
        override suspend fun setThemeMode(themeMode: ThemeMode): AppResult<Unit> = error("Not used")
        override suspend fun consumePrivacyBackgroundedAt(): AppResult<Long?> = error("Not used")
        override suspend fun setPrivacyBackgroundedAt(epochMillis: Long): AppResult<Unit> = error("Not used")
        override suspend fun setTrackNotifications(trackType: TrackType, enabled: Boolean): AppResult<Unit> =
            error("Not used")

        override suspend fun setApplicationNotifications(
            identity: AppIdentity,
            preferences: NotificationPreferences?,
        ): AppResult<Unit> = error("Not used")

        override suspend fun deleteForAccount(accountId: AccountId): AppResult<Unit> = error("Not used")
    }
}

private class FakeCatalogRepository : CatalogRepository {
    private val applications = MutableStateFlow<AppResult<List<ApplicationSummary>>>(
        AppResult.Success(listOf(TEST_APPLICATION)),
    )
    var refreshCount: Int = 0
        private set

    override fun observeApplications(): Flow<AppResult<List<ApplicationSummary>>> = applications

    override fun observeReleases(identity: AppIdentity): Flow<AppResult<List<ReleaseBuild>>> =
        MutableStateFlow(AppResult.Success(emptyList()))

    override suspend fun refresh(accountId: AccountId): AppResult<RefreshSummary> {
        refreshCount += 1
        return AppResult.Success(RefreshSummary(1, 0, emptyList(), false))
    }

    override suspend fun addManualPackage(accountId: AccountId, packageName: String): AppResult<Unit> =
        AppResult.Success(Unit)

    override suspend fun lookupVersion(identity: AppIdentity, versionCode: Long): AppResult<ReleaseBuild?> =
        AppResult.Success(null)

    override suspend fun resolveArtifacts(identity: AppIdentity, versionCode: Long): AppResult<ReleaseBuild> =
        error("Not used by this ViewModel test")

    override suspend fun toggleFavorite(identity: AppIdentity): AppResult<Unit> = AppResult.Success(Unit)
}

private class FakeAccountRepository : AccountRepository {
    override fun observeAccounts(): Flow<AppResult<List<AccountProfile>>> =
        MutableStateFlow(AppResult.Success(listOf(TEST_ACCOUNT)))

    override suspend fun accounts(): AppResult<List<AccountProfile>> = AppResult.Success(listOf(TEST_ACCOUNT))
    override suspend fun importServiceAccount(json: String): AppResult<AccountId> = AppResult.Success(TEST_ACCOUNT.id)
        override suspend fun saveGoogleAccount(email: String, accessToken: String): AppResult<AccountId> =
        AppResult.Success(TEST_ACCOUNT.id)

    override suspend fun credential(accountId: AccountId): AppResult<AccountCredential> =
        AppResult.Failure(com.tomasrepcik.shipwing.core.common.AppError(
            com.tomasrepcik.shipwing.core.common.AppErrorCode.NOT_FOUND,
            "Not used by this ViewModel test",
        ))

    override suspend fun updateLabel(accountId: AccountId, label: String): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun disconnect(accountId: AccountId): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun markSynced(accountId: AccountId): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun remove(accountId: AccountId): AppResult<Unit> = AppResult.Success(Unit)
}

private val TEST_IDENTITY = AppIdentity(AccountId("account"), "com.example.app")
private val TEST_ACCOUNT = AccountProfile(
    TEST_IDENTITY.accountId,
    "QA",
    AccountType.SERVICE_ACCOUNT,
    "qa@example.com",
    true,
    null,
)
private val TEST_APPLICATION = ApplicationSummary(
    TEST_IDENTITY,
    "Example",
    "QA",
    false,
    null,
    42,
    null,
)
