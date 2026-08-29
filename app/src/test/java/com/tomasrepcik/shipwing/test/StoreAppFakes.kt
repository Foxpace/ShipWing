package com.tomasrepcik.shipwing.test

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.StoreAppPackage
import com.tomasrepcik.shipwing.core.model.StoreAppBuild
import com.tomasrepcik.shipwing.core.model.StoreAppBuildId
import com.tomasrepcik.shipwing.core.network.NetworkPolicy
import com.tomasrepcik.shipwing.feature.applications.domain.repository.StoreAppRepository
import com.tomasrepcik.shipwing.feature.applications.domain.repository.AccountStoreAppRefresh
import com.tomasrepcik.shipwing.feature.notifications.domain.model.StoreAppBuildNotification
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.PublishedBuildNotificationRepository
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.StoreAppBuildNotificationPublisher
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.StoreAppBuildNotificationSource
import com.tomasrepcik.shipwing.feature.notifications.domain.usecase.StoreAppBuildNotificationPolicy
import com.tomasrepcik.shipwing.feature.notifications.domain.usecase.NotifyAboutStoreAppBuildsUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeStoreAppRepository(
    initialApplications: AppResult<List<StoreAppPackage>> = AppResult.Success(listOf(TestFixtures.storeAppPackage())),
    initialReleases: AppResult<List<StoreAppBuild>> = AppResult.Success(listOf(TestFixtures.build())),
) : StoreAppRepository {
    val applications = MutableStateFlow(initialApplications)
    val releases = MutableStateFlow(initialReleases)
    val refreshResults = mutableMapOf<AccountId, AppResult<AccountStoreAppRefresh>>()
    val refreshedAccounts = mutableListOf<AccountId>()
    var lookupResult: AppResult<StoreAppBuild?> = AppResult.Success(TestFixtures.build())
    var resolveResult: AppResult<StoreAppBuild> = AppResult.Success(TestFixtures.build())
    val lookups = mutableListOf<Long>()

    override fun observeStoreAppPackages(): Flow<AppResult<List<StoreAppPackage>>> = applications
    override fun observeStoreAppBuilds(
        storeAppPackageId: StoreAppPackageId,
    ): Flow<AppResult<List<StoreAppBuild>>> = releases

    override suspend fun refresh(accountId: AccountId): AppResult<AccountStoreAppRefresh> {
        refreshedAccounts += accountId
        return refreshResults[accountId] ?: AppResult.Success(AccountStoreAppRefresh(1, 1, emptyList(), false))
    }

    override suspend fun addStoreAppPackage(accountId: AccountId, packageName: String) = AppResult.Success(Unit)

    override suspend fun lookupStoreAppBuild(
        storeAppPackageId: StoreAppPackageId,
        versionCode: Long,
    ): AppResult<StoreAppBuild?> {
        lookups += versionCode
        return lookupResult
    }

    override suspend fun resolveDownloadableApkSet(
        storeAppPackageId: StoreAppPackageId,
        versionCode: Long,
    ): AppResult<StoreAppBuild> = resolveResult

    override suspend fun toggleFavorite(storeAppPackageId: StoreAppPackageId) = AppResult.Success(Unit)
}

class StoreAppBuildNotificationsFixture {
    val published = mutableListOf<StoreAppBuildId>()
    var publishResult: AppResult<Unit> = AppResult.Success(Unit)
    private val handled = mutableSetOf<StoreAppBuildId>()

    val useCase = NotifyAboutStoreAppBuildsUseCase(
        notificationSource = object : StoreAppBuildNotificationSource {
            override suspend fun notification(key: StoreAppBuildId): AppResult<StoreAppBuildNotification?> =
                AppResult.Success(
                    TestFixtures.notification(
                        storeAppPackageId = StoreAppPackageId(key.accountId, key.packageName),
                        track = key.track,
                        versionCode = key.versionCode,
                    ),
                )
        },
        notificationLedger = object : PublishedBuildNotificationRepository {
            override suspend fun wasHandled(key: StoreAppBuildId): AppResult<Boolean> =
                AppResult.Success(key in handled)

            override suspend fun markHandled(key: StoreAppBuildId): AppResult<Unit> {
                handled += key
                return AppResult.Success(Unit)
            }
        },
        notificationPolicy = StoreAppBuildNotificationPolicy(FakeSettingsRepository()),
        notificationPublisher = object : StoreAppBuildNotificationPublisher {
            override fun createChannel(): AppResult<Unit> = AppResult.Success(Unit)

            override fun publish(notification: StoreAppBuildNotification): AppResult<Unit> {
                published += notification.key
                return publishResult
            }
        },
    )
}

class FakeNetworkPolicy(var cellular: Boolean = false) : NetworkPolicy {
    override fun isCellular(): Boolean = cellular
}
