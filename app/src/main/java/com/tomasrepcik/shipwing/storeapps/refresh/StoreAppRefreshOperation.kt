package com.tomasrepcik.shipwing.storeapps.refresh

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.storage.AccountDao
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppDao
import com.tomasrepcik.shipwing.storeapps.googleplay.StoreAppRemoteDataSource
import com.tomasrepcik.shipwing.storeapps.googleplay.RemoteStoreApps
import com.tomasrepcik.shipwing.storeapps.InstalledPackageProvider
import com.tomasrepcik.shipwing.storeapps.mapStoreAppStorageError
import java.time.Clock

internal class StoreAppRefreshOperation(
    private val localStoreApps: StoreAppDao,
    private val localAccounts: AccountDao,
    private val remoteStoreAppSource: StoreAppRemoteDataSource,
    private val localInstalledPackages: InstalledPackageProvider,
    private val clock: Clock,
) {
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
            val localStoreAppsBeforeRefresh = ExistingStoreApps(
                storeAppPackagesByPackageName = remoteStoreApps.storeAppPackages.associate { remoteStoreAppPackage ->
                    remoteStoreAppPackage.packageName to localStoreApps.storeAppPackage(
                        accountId.value,
                        remoteStoreAppPackage.packageName,
                    )
                },
                storeAppBuildsById = localStoreApps
                    .storeAppBuilds(accountId.value)
                    .associateBy { localStoreAppBuild ->
                        localStoreAppBuild.id()
                },
            )

            val establishesLocalBaseline = localStoreApps.establishedBaselineCount(accountId.value) == 0
            val storeAppRefreshToWrite = remoteStoreApps.refreshWith(
                accountId = accountId,
                localStoreAppsBeforeRefresh = localStoreAppsBeforeRefresh,
                establishesBaseline = establishesLocalBaseline,
                localInstalledVersion = localInstalledPackages::versionCode,
                refreshedAtEpochMillis = clock.millis(),
            )

            localStoreApps.replaceAccountStoreApps(
                storeAppRefreshToWrite.storeAppPackagesToWrite,
                storeAppRefreshToWrite.storeAppBuildsToWrite,
            )
            localAccounts.markRefreshed(accountId.value, storeAppRefreshToWrite.refreshedAtEpochMillis)

            storeAppRefreshToWrite.summary
        }
}
