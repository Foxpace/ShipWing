package com.tomasrepcik.shipwing.storeapps

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.storeapps.refresh.AccountStoreAppRefresh
import kotlinx.coroutines.flow.Flow

interface StoreAppRepository {
    fun observeStoreAppPackages(): Flow<AppResult<List<StoreAppPackage>>>
    fun observeStoreAppBuilds(storeAppPackageId: StoreAppPackageId): Flow<AppResult<List<StoreAppBuild>>>
    suspend fun refresh(accountId: AccountId): AppResult<AccountStoreAppRefresh>
    suspend fun addStoreAppPackage(accountId: AccountId, packageName: String): AppResult<Unit>
    suspend fun lookupStoreAppBuild(storeAppPackageId: StoreAppPackageId, versionCode: Long): AppResult<StoreAppBuild?>
    suspend fun resolveDownloadableApkSet(
        storeAppPackageId: StoreAppPackageId,
        versionCode: Long,
    ): AppResult<StoreAppBuild>
    suspend fun toggleFavorite(storeAppPackageId: StoreAppPackageId): AppResult<Unit>
}
