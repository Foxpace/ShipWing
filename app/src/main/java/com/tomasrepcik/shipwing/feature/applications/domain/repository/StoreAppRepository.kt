package com.tomasrepcik.shipwing.feature.applications.domain.repository

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.StoreAppPackage
import com.tomasrepcik.shipwing.core.model.StoreAppBuild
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
