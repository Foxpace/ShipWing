package com.tomasrepcik.shipwing.feature.applications.domain.repository

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.ApplicationSummary
import com.tomasrepcik.shipwing.core.model.ReleaseBuild
import com.tomasrepcik.shipwing.core.model.ReleaseKey
import kotlinx.coroutines.flow.Flow

interface CatalogRepository {
    fun observeApplications(): Flow<AppResult<List<ApplicationSummary>>>
    fun observeReleases(identity: AppIdentity): Flow<AppResult<List<ReleaseBuild>>>
    suspend fun refresh(accountId: AccountId): AppResult<RefreshSummary>
    suspend fun addManualPackage(accountId: AccountId, packageName: String): AppResult<Unit>
    suspend fun lookupVersion(identity: AppIdentity, versionCode: Long): AppResult<ReleaseBuild?>
    suspend fun resolveArtifacts(identity: AppIdentity, versionCode: Long): AppResult<ReleaseBuild>
    suspend fun toggleFavorite(identity: AppIdentity): AppResult<Unit>
}

data class RefreshSummary(
    val applicationCount: Int,
    val releaseCount: Int,
    val newReleaseKeys: List<ReleaseKey>,
    val establishedBaseline: Boolean,
)
