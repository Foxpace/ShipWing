package com.tomasrepcik.shipwing.feature.applications.data.remote

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId

interface CatalogRemoteDataSource {
    suspend fun catalog(accountId: AccountId): AppResult<RemoteCatalog>
    suspend fun artifacts(accountId: AccountId, packageName: String, versionCode: Long): AppResult<RemoteArtifactSet>
}
