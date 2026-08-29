package com.tomasrepcik.shipwing.feature.applications.data.repository

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.runSuspendAsAppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountDao
import com.tomasrepcik.shipwing.feature.applications.data.local.StoreAppDao
import com.tomasrepcik.shipwing.feature.applications.data.remote.StoreAppRemoteDataSource
import com.tomasrepcik.shipwing.feature.applications.data.remote.RemoteStoreApps
import com.tomasrepcik.shipwing.feature.applications.domain.repository.AccountStoreAppRefresh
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
