package com.tomasrepcik.shipwing.test

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AccountProfile
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.AppSettings
import com.tomasrepcik.shipwing.core.model.ApplicationNotificationPreferences
import com.tomasrepcik.shipwing.core.model.ApplicationSummary
import com.tomasrepcik.shipwing.core.model.DownloadRecord
import com.tomasrepcik.shipwing.core.model.InstallationHistory
import com.tomasrepcik.shipwing.core.model.NotificationPreferences
import com.tomasrepcik.shipwing.core.model.ReleaseBuild
import com.tomasrepcik.shipwing.core.model.ThemeMode
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import com.tomasrepcik.shipwing.feature.applications.domain.repository.CatalogRepository
import com.tomasrepcik.shipwing.feature.applications.domain.repository.RefreshSummary
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadRepository
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.InstallationRepository
import com.tomasrepcik.shipwing.feature.history.domain.repository.HistoryRepository
import com.tomasrepcik.shipwing.feature.history.domain.repository.InstallationAttempt
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

val testFailure = AppResult.Failure(AppError(AppErrorCode.NETWORK, "Test failure"))

class FakeAccountRepository(
    initial: AppResult<List<AccountProfile>> = AppResult.Success(listOf(TestFixtures.account())),
) : AccountRepository {
    val observed = MutableStateFlow(initial)
    var updateLabelResult: AppResult<Unit> = AppResult.Success(Unit)
    val renamed = mutableListOf<Pair<AccountId, String>>()

    override fun observeAccounts(): Flow<AppResult<List<AccountProfile>>> = observed
    override suspend fun accounts(): AppResult<List<AccountProfile>> = observed.value
    override suspend fun importServiceAccount(json: String): AppResult<AccountId> =
        AppResult.Success(TestFixtures.accountId)
    override suspend fun saveGoogleAccount(email: String, accessToken: String): AppResult<AccountId> =
        AppResult.Success(TestFixtures.accountId)
    override suspend fun credential(accountId: AccountId): AppResult<AccountCredential> =
        AppResult.Success(AccountCredential.ServiceAccount("qa@example.com", "project", "private-key", "token-uri"))
    override suspend fun updateLabel(accountId: AccountId, label: String): AppResult<Unit> {
        renamed += accountId to label
        return updateLabelResult
    }
    override suspend fun disconnect(accountId: AccountId): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun markSynced(accountId: AccountId): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun remove(accountId: AccountId): AppResult<Unit> = AppResult.Success(Unit)
}

class FakeCatalogRepository : CatalogRepository {
    val applications = MutableStateFlow<AppResult<List<ApplicationSummary>>>(
        AppResult.Success(listOf(TestFixtures.application())),
    )
    val releases = MutableStateFlow<AppResult<List<ReleaseBuild>>>(AppResult.Success(listOf(TestFixtures.build())))
    var lookupResult: AppResult<ReleaseBuild?> = AppResult.Success(TestFixtures.build())
    var resolveResult: AppResult<ReleaseBuild> = AppResult.Success(TestFixtures.build())
    val lookups = mutableListOf<Long>()

    override fun observeApplications(): Flow<AppResult<List<ApplicationSummary>>> = applications
    override fun observeReleases(identity: AppIdentity): Flow<AppResult<List<ReleaseBuild>>> = releases
    override suspend fun refresh(accountId: AccountId) = AppResult.Success(RefreshSummary(1, 1, emptyList(), false))
    override suspend fun addManualPackage(accountId: AccountId, packageName: String) = AppResult.Success(Unit)
    override suspend fun lookupVersion(identity: AppIdentity, versionCode: Long): AppResult<ReleaseBuild?> {
        lookups += versionCode
        return lookupResult
    }
    override suspend fun resolveArtifacts(
        identity: AppIdentity,
        versionCode: Long,
    ): AppResult<ReleaseBuild> = resolveResult
    override suspend fun toggleFavorite(identity: AppIdentity) = AppResult.Success(Unit)
}

class FakeSettingsRepository : SettingsRepository {
    val notifications = MutableStateFlow<AppResult<ApplicationNotificationPreferences>>(
        AppResult.Success(ApplicationNotificationPreferences()),
    )
    var saveNotificationsResult: AppResult<Unit> = AppResult.Success(Unit)
    val savedNotifications = mutableListOf<NotificationPreferences?>()

    override fun observeSettings(): Flow<AppResult<AppSettings>> = MutableStateFlow(AppResult.Success(AppSettings()))
    override fun observeApplicationNotifications(identity: AppIdentity) = notifications
    override suspend fun settings(): AppResult<AppSettings> = AppResult.Success(AppSettings())
    override suspend fun setPrivacyLock(enabled: Boolean) = AppResult.Success(Unit)
    override suspend fun setAllowCellularMetadata(enabled: Boolean) = AppResult.Success(Unit)
    override suspend fun setThemeMode(themeMode: ThemeMode) = AppResult.Success(Unit)
    override suspend fun consumePrivacyBackgroundedAt(): AppResult<Long?> = AppResult.Success(null)
    override suspend fun setPrivacyBackgroundedAt(epochMillis: Long) = AppResult.Success(Unit)
    override suspend fun setTrackNotifications(trackType: TrackType, enabled: Boolean) = AppResult.Success(Unit)
    override suspend fun setApplicationNotifications(
        identity: AppIdentity,
        preferences: NotificationPreferences?,
    ): AppResult<Unit> {
        savedNotifications += preferences
        return saveNotificationsResult
    }
    override suspend fun deleteForAccount(accountId: AccountId) = AppResult.Success(Unit)
}

class FakeDownloadRepository : DownloadRepository {
    val downloads = MutableStateFlow<AppResult<List<DownloadRecord>>>(
        AppResult.Success(listOf(TestFixtures.download())),
    )
    val storageBytes = MutableStateFlow(1_024L)
    var requestResult: AppResult<String> = AppResult.Success("download-id")
    var deleteResult: AppResult<Unit> = AppResult.Success(Unit)
    val requests = mutableListOf<Pair<ReleaseBuild, Boolean>>()

    override fun observeDownloads(): Flow<AppResult<List<DownloadRecord>>> = downloads
    override fun observeStorageBytes(): Flow<Long> = storageBytes
    override suspend fun request(build: ReleaseBuild, cellularApproved: Boolean): AppResult<String> {
        requests += build to cellularApproved
        return requestResult
    }
    override suspend fun delete(downloadId: String) = deleteResult
    override suspend fun deleteForAccount(accountId: AccountId) = AppResult.Success(Unit)
    override suspend fun cleanupExpired() = AppResult.Success(Unit)
    override suspend fun eraseAll() = AppResult.Success(Unit)
}

class FakeInstallationRepository : InstallationRepository {
    var enqueueResult: AppResult<Unit> = AppResult.Success(Unit)
    var confirmedResult: AppResult<Unit> = AppResult.Success(Unit)
    val enqueued = mutableListOf<String>()
    val confirmed = mutableListOf<String>()

    override suspend fun enqueue(downloadId: String): AppResult<Unit> {
        enqueued += downloadId
        return enqueueResult
    }
    override suspend fun enqueueConfirmedDowngrade(downloadId: String): AppResult<Unit> {
        confirmed += downloadId
        return confirmedResult
    }
}

class FakeHistoryRepository(
    initial: AppResult<List<InstallationHistory>> = AppResult.Success(listOf(TestFixtures.history())),
) : HistoryRepository {
    val history = MutableStateFlow(initial)
    override fun observeHistory(): Flow<AppResult<List<InstallationHistory>>> = history
    override suspend fun record(attempt: InstallationAttempt) = AppResult.Success(Unit)
    override suspend fun deleteForAccount(accountId: AccountId) = AppResult.Success(Unit)
    override suspend fun cleanup() = AppResult.Success(Unit)
}
