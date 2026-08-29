package com.tomasrepcik.shipwing.feature.applications.data.remote

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId

interface StoreAppRemoteDataSource {
    suspend fun fetchStoreApps(accountId: AccountId): AppResult<RemoteStoreApps>
    suspend fun fetchDownloadableApkSet(
        accountId: AccountId,
        packageName: String,
        versionCode: Long,
    ): AppResult<DownloadableApkSet>
}
