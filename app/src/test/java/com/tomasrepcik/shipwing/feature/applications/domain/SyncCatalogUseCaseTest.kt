package com.tomasrepcik.shipwing.feature.applications.domain

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AccountProfile
import com.tomasrepcik.shipwing.core.model.AccountType
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.AppSettings
import com.tomasrepcik.shipwing.core.model.ApplicationNotificationPreferences
import com.tomasrepcik.shipwing.core.model.NotificationPreferences
import com.tomasrepcik.shipwing.core.model.ApplicationSummary
import com.tomasrepcik.shipwing.core.model.ReleaseBuild
import com.tomasrepcik.shipwing.core.model.ReleaseKey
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncCatalogUseCaseTest {
    @Test
    fun syncsOnlyConnectedAccountsAndNotifiesExactNewReleaseKeys() = runTest {
        val releaseKey = ReleaseKey(CONNECTED.id, "com.example.app", "internal", 42)
        val catalog = FakeCatalog(
            mapOf(CONNECTED.id to AppResult.Success(RefreshSummary(3, 4, listOf(releaseKey), false))),
        )
        val notifier = RecordingNotifier()

        val result = SyncCatalogUseCase(
            FakeAccounts(listOf(CONNECTED, DISCONNECTED)),
            catalog,
            notifier,
            FakeSettings(),
            FakeNetworkPolicy(),
        )()

        assertEquals(listOf(CONNECTED.id), catalog.refreshedAccounts)
        assertEquals(listOf(listOf(releaseKey)), notifier.calls)
        assertEquals(
            AppResult.Success(
                com.tomasrepcik.shipwing.feature.applications.domain.usecase.SyncSummary(3, 4, emptyList()),
            ),
            result,
        )
    }

    @Test
    fun preservesSuccessfulTotalsAndReportsFailedAccountLabels() = runTest {
        val failure = AppResult.Failure(AppError(AppErrorCode.NETWORK, "offline"))
        val catalog = FakeCatalog(mapOf(CONNECTED.id to failure))

        val result = SyncCatalogUseCase(
            FakeAccounts(listOf(CONNECTED)),
            catalog,
            RecordingNotifier(),
            FakeSettings(),
            FakeNetworkPolicy(),
        )()

        assertTrue(result is AppResult.Success)
        assertEquals(listOf(CONNECTED.label), (result as AppResult.Success).value.failedAccountLabels)
    }

    @Test
    fun blocksMetadataSyncWhenCellularDataIsDisabled() = runTest {
        val catalog = FakeCatalog(emptyMap())

        val result = SyncCatalogUseCase(
            FakeAccounts(listOf(CONNECTED)),
            catalog,
            RecordingNotifier(),
            FakeSettings(AppSettings(allowCellularMetadata = false)),
            FakeNetworkPolicy(isCellular = true),
        )()

        assertTrue(result is AppResult.Failure)
        assertEquals(AppErrorCode.NETWORK, (result as AppResult.Failure).error.code)
        assertEquals("true", result.error.context["cellularBlocked"])
        assertTrue(catalog.refreshedAccounts.isEmpty())
    }

    private class RecordingNotifier : NewBuildNotifier {
        val calls = mutableListOf<List<ReleaseKey>>()

        override suspend fun notifyNewBuilds(releases: List<ReleaseKey>): AppResult<Unit> {
            calls += releases
            return AppResult.Success(Unit)
        }
    }

    private class FakeCatalog(
        private val refreshResults: Map<AccountId, AppResult<RefreshSummary>>,
    ) : CatalogRepository {
        val refreshedAccounts = mutableListOf<AccountId>()

        override suspend fun refresh(accountId: AccountId): AppResult<RefreshSummary> {
            refreshedAccounts += accountId
            return refreshResults.getValue(accountId)
        }

        override fun observeApplications(): Flow<AppResult<List<ApplicationSummary>>> = emptyFlow()
        override fun observeReleases(identity: AppIdentity): Flow<AppResult<List<ReleaseBuild>>> = emptyFlow()
        override suspend fun addManualPackage(accountId: AccountId, packageName: String) = AppResult.Success(Unit)
        override suspend fun lookupVersion(identity: AppIdentity, versionCode: Long) = AppResult.Success(null)
        override suspend fun resolveArtifacts(identity: AppIdentity, versionCode: Long): AppResult<ReleaseBuild> =
            error("Not used")

        override suspend fun toggleFavorite(identity: AppIdentity) = AppResult.Success(Unit)
    }

    private class FakeAccounts(private val profiles: List<AccountProfile>) : AccountRepository {
        override suspend fun accounts() = AppResult.Success(profiles)
        override fun observeAccounts(): Flow<AppResult<List<AccountProfile>>> = emptyFlow()
        override suspend fun importServiceAccount(json: String) = error("Not used")
        override suspend fun saveGoogleAccount(email: String, accessToken: String) = error("Not used")
        override suspend fun credential(accountId: AccountId): AppResult<AccountCredential> = error("Not used")
        override suspend fun updateLabel(accountId: AccountId, label: String) = error("Not used")
        override suspend fun disconnect(accountId: AccountId) = error("Not used")
        override suspend fun markSynced(accountId: AccountId) = error("Not used")
        override suspend fun remove(accountId: AccountId) = error("Not used")
    }

    private class FakeSettings(
        private val value: AppSettings = AppSettings(),
    ) : SettingsRepository {
        override fun observeSettings(): Flow<AppResult<AppSettings>> = emptyFlow()
        override fun observeApplicationNotifications(
            identity: AppIdentity,
        ): Flow<AppResult<ApplicationNotificationPreferences>> = emptyFlow()

        override suspend fun settings(): AppResult<AppSettings> = AppResult.Success(value)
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

    private class FakeNetworkPolicy(private val isCellular: Boolean = false) : NetworkPolicy {
        override fun isCellular(): Boolean = isCellular
    }

    private companion object {
        val CONNECTED = AccountProfile(
            id = AccountId("connected"),
            label = "QA",
            type = AccountType.GOOGLE,
            email = "qa@example.com",
            isConnected = true,
            lastSyncedAt = null,
        )
        val DISCONNECTED = CONNECTED.copy(id = AccountId("disconnected"), isConnected = false)
    }
}
