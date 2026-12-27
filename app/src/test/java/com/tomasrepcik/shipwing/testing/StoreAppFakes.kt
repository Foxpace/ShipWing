package com.tomasrepcik.shipwing.testing

import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.downloads.ApkSetDownloadState
import com.tomasrepcik.shipwing.downloads.buildId
import com.tomasrepcik.shipwing.notifications.BuildNotificationDeliveryRepository
import com.tomasrepcik.shipwing.notifications.NotifyAboutStoreAppBuildsUseCase
import com.tomasrepcik.shipwing.notifications.StoreAppBuildNotification
import com.tomasrepcik.shipwing.notifications.StoreAppBuildNotificationPublisher
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.network.NetworkPolicy
import com.tomasrepcik.shipwing.storeapps.InstalledAppsRepository
import com.tomasrepcik.shipwing.storeapps.InstalledVersion
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId
import com.tomasrepcik.shipwing.storeapps.StoreAppDetails
import com.tomasrepcik.shipwing.storeapps.StoreAppPackage
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.storeapps.StoreAppRepository
import com.tomasrepcik.shipwing.storeapps.TrackType
import com.tomasrepcik.shipwing.storeapps.refresh.AccountStoreAppRefresh
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

class FakeStoreAppRepository(
    initialApplications: AppResult<List<StoreAppPackage>> = AppResult.Success(listOf(TestFixtures.storeAppPackage())),
    initialBuilds: AppResult<List<StoreAppBuild>> = AppResult.Success(listOf(TestFixtures.build())),
    val settings: FakeSettingsRepository = FakeSettingsRepository(),
    val downloads: FakeDownloadRepository = FakeDownloadRepository(),
) : StoreAppRepository {
    val installedApps = FakeInstalledAppsRepository {
        (downloads.downloadedApkSetResult as? AppResult.Success)?.value?.installedVersionCode
    }
    val applications = MutableStateFlow(initialApplications)
    val builds = MutableStateFlow(initialBuilds)
    val refreshResults = mutableMapOf<AccountId, AppResult<AccountStoreAppRefresh>>()
    val pendingNotifications = mutableSetOf<StoreAppBuildId>()
    val refreshedAccounts = mutableListOf<AccountId>()
    var lookupResult: AppResult<StoreAppBuild?> = AppResult.Success(TestFixtures.build())
    var resolveResult: AppResult<StoreAppBuild> = AppResult.Success(TestFixtures.build())
    val lookups = mutableListOf<Long>()

    override fun observeStoreAppPackages(): Flow<AppResult<List<StoreAppPackage>>> = applications
    val observedDetails = mutableListOf<StoreAppPackageId>()

    override fun observeStoreAppDetails(id: StoreAppPackageId): Flow<AppResult<StoreAppDetails>> {
        observedDetails += id
        return combine(applications, builds, settings.selectedTracks, downloads.observeDownloads()) {
                apps, versions, tracks, transfers ->
            val packages = apps.valueOr { return@combine it }
            val builds = versions.valueOr { return@combine it }
            val selected = tracks.valueOr { return@combine it }
            val downloads = transfers.valueOr { return@combine it }
            val saved = downloads.filter {
                it.storeAppPackageId == id && it.state == ApkSetDownloadState.DOWNLOADED
            }.mapTo(mutableSetOf()) { it.buildId }
            val details = StoreAppDetails(
                app = packages.find { it.storeAppPackageId == id },
                builds = builds.filter { it.storeAppPackageId == id },
                selectedTrack = selected[id],
                downloadedBuilds = saved,
            )
            AppResult.Success(details)
        }
    }

    private inline fun <T> AppResult<T>.valueOr(failed: (AppResult.Failure) -> Nothing): T = when (this) {
        is AppResult.Success -> value
        is AppResult.Failure -> failed(this)
    }

    override suspend fun refresh(accountId: AccountId): AppResult<AccountStoreAppRefresh> {
        refreshedAccounts += accountId
        val refreshed = refreshResults[accountId] ?: AppResult.Success(AccountStoreAppRefresh(1, 1, emptyList(), false))
        if (refreshed is AppResult.Success) pendingNotifications += refreshed.value.newStoreAppBuildIds
        return refreshed
    }

    override suspend fun rememberEarlierBuilds(id: StoreAppPackageId, versionCodes: Set<Long>): AppResult<Unit> {
        val known = builds.value.valueOr { return it }
        val existing = known.filter { it.storeAppPackageId == id }.map { it.versionCode }
        val earlier = (versionCodes - existing.toSet()).map { code ->
            TestFixtures.build(id, code, emptyList()).copy(
                track = "manual",
                trackType = TrackType.CLOSED,
                releaseName = "",
                lifecycleStatus = "available",
            )
        }
        builds.value = AppResult.Success(known + earlier)
        return AppResult.Success(Unit)
    }

    override suspend fun lookupStoreAppBuild(
        storeAppPackageId: StoreAppPackageId,
        versionCode: Long,
    ): AppResult<StoreAppBuild?> {
        lookups += versionCode
        return lookupResult
    }

    override suspend fun resolveDownloadableApkSet(build: StoreAppBuild): AppResult<StoreAppBuild> = resolveResult

}

class StoreAppBuildNotificationsFixture(val apps: FakeStoreAppRepository = FakeStoreAppRepository()) {
    val published = mutableListOf<StoreAppBuildId>()
    var publishResult: AppResult<Unit> = AppResult.Success(Unit)
    val handled = mutableSetOf<StoreAppBuildId>()

    private val firstFailures = mutableSetOf<StoreAppBuildId>()

    fun failFirstPublication(key: StoreAppBuildId) {
        firstFailures += key
    }

    suspend fun notify(keys: List<StoreAppBuildId>): AppResult<Unit> {
        apps.pendingNotifications += keys
        return useCase(TestFixtures.accountId)
    }

    val useCase = NotifyAboutStoreAppBuildsUseCase(
        storeApps = apps,
        notificationLedger = object : BuildNotificationDeliveryRepository {
            override suspend fun pending(accountId: AccountId) = AppResult.Success(
                apps.pendingNotifications.filter { it.accountId == accountId && it !in handled },
            )

            override suspend fun markHandled(key: StoreAppBuildId): AppResult<Unit> {
                handled += key
                return AppResult.Success(Unit)
            }
        },
        notificationPublisher = object : StoreAppBuildNotificationPublisher {
            override fun createChannel(): AppResult<Unit> = AppResult.Success(Unit)

            override fun publish(notification: StoreAppBuildNotification): AppResult<Unit> {
                published += notification.key
                if (firstFailures.remove(notification.key)) return AppResult.Failure(
                    AppError(AppErrorCode.STORAGE, "Publisher unavailable"),
                )
                return publishResult
            }
        },
    )
}

class FakeNetworkPolicy(var cellular: Boolean = false) : NetworkPolicy {
    override fun isCellular(): Boolean = cellular
}

class FakeInstalledAppsRepository(private val installedVersion: () -> Long?) : InstalledAppsRepository {
    val refreshedPackages = mutableListOf<String>()
    var fullRefreshes = 0
        private set

    override fun versionCode(packageName: String): Long? = installedVersion()

    override suspend fun refreshAll(): AppResult<Unit> {
        fullRefreshes++
        return AppResult.Success(Unit)
    }

    var deviceVersion: InstalledVersion? = null

    override suspend fun refreshPackage(packageName: String): AppResult<InstalledVersion?> {
        refreshedPackages += packageName
        return AppResult.Success(deviceVersion)
    }
}
