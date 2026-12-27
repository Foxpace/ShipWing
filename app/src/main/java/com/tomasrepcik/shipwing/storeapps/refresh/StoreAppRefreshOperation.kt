package com.tomasrepcik.shipwing.storeapps.refresh

import androidx.room.withTransaction
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.notifications.storage.BuildNotificationDeliveryEntity
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.database.ShipWingDatabase
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.storeapps.InstalledAppsRepository
import com.tomasrepcik.shipwing.storeapps.googleplay.RemoteStoreApps
import com.tomasrepcik.shipwing.storeapps.googleplay.StoreAppRemoteDataSource
import com.tomasrepcik.shipwing.storeapps.mapStoreAppStorageError
import java.time.Clock

internal class StoreAppRefreshOperation(
    private val database: ShipWingDatabase,
    private val remoteStoreAppSource: StoreAppRemoteDataSource,
    private val localInstalledPackages: InstalledAppsRepository,
    private val clock: Clock,
) {
    private val localStoreApps = database.storeAppDao()

    suspend fun refresh(accountId: AccountId): AppResult<AccountStoreAppRefresh> =
        when (val remoteStoreAppsResult = remoteStoreAppSource.fetchStoreApps(accountId)) {
            is AppResult.Success -> writeRemoteStoreApps(accountId, remoteStoreAppsResult.value)
            is AppResult.Failure -> remoteStoreAppsResult
        }

    private suspend fun writeRemoteStoreApps(
        accountId: AccountId,
        remoteStoreApps: RemoteStoreApps,
    ): AppResult<AccountStoreAppRefresh> =
        runSuspendAsAppResult(::mapStoreAppStorageError) {
            val installedVersions = remoteStoreApps.storeAppPackages
                .associate { it.packageName to localInstalledPackages.versionCode(it.packageName) }

            database.withTransaction {
                val account = database.accountDao().account(accountId.value)
                val refresh = remoteStoreApps.refreshWith(
                    accountId = accountId,
                    localStoreAppsBeforeRefresh = loadPreviousApps(accountId),
                    establishesBaseline = account?.lastRefreshedAtEpochMillis == null,
                    localInstalledVersion = installedVersions::get,
                    refreshedAtEpochMillis = clock.millis(),
                )
                localStoreApps.upsertStoreAppPackages(refresh.storeAppPackagesToWrite)
                localStoreApps.upsertStoreAppBuilds(refresh.storeAppBuildsToWrite)
                val deliveries = refresh.summary.newStoreAppBuildIds.map { key ->
                    BuildNotificationDeliveryEntity(accountId.value, key.packageName, key.track, key.versionCode)
                }
                database.buildNotificationDeliveryDao().enqueue(deliveries)
                database.accountDao().markRefreshed(accountId.value, refresh.refreshedAtEpochMillis)
                refresh.summary
            }
        }

    private suspend fun loadPreviousApps(accountId: AccountId) = ExistingStoreApps(
        storeAppPackagesByPackageName = localStoreApps.storeAppPackages(accountId.value)
            .associateBy { it.packageName },
        storeAppBuildsById = localStoreApps.storeAppBuilds(accountId.value).associateBy { it.id() },
    )
}
