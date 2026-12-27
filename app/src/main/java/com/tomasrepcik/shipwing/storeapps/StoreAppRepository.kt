package com.tomasrepcik.shipwing.storeapps

import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.storeapps.refresh.AccountStoreAppRefresh
import kotlinx.coroutines.flow.Flow

interface StoreAppRepository {
    fun observeStoreAppPackages(): Flow<AppResult<List<StoreAppPackage>>>
    fun observeStoreAppDetails(id: StoreAppPackageId): Flow<AppResult<StoreAppDetails>>
    suspend fun refresh(accountId: AccountId): AppResult<AccountStoreAppRefresh>
    suspend fun rememberEarlierBuilds(id: StoreAppPackageId, versionCodes: Set<Long>): AppResult<Unit>
    suspend fun lookupStoreAppBuild(storeAppPackageId: StoreAppPackageId, versionCode: Long): AppResult<StoreAppBuild?>
    suspend fun resolveDownloadableApkSet(build: StoreAppBuild): AppResult<StoreAppBuild>
}
