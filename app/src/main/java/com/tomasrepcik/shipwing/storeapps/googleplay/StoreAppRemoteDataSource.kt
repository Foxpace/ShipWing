package com.tomasrepcik.shipwing.storeapps.googleplay

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.storeapps.TrackType
import com.tomasrepcik.shipwing.accounts.AccountId

interface StoreAppRemoteDataSource {
    suspend fun fetchStoreApps(accountId: AccountId): AppResult<RemoteStoreApps>
    suspend fun fetchDownloadableApkSet(
        accountId: AccountId,
        packageName: String,
        versionCode: Long,
        trackType: TrackType,
    ): AppResult<DownloadableApkSet>
}
