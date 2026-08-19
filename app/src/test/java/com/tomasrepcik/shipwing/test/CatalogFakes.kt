package com.tomasrepcik.shipwing.test

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.ApplicationSummary
import com.tomasrepcik.shipwing.core.model.ReleaseBuild
import com.tomasrepcik.shipwing.core.model.ReleaseKey
import com.tomasrepcik.shipwing.core.network.NetworkPolicy
import com.tomasrepcik.shipwing.feature.applications.domain.repository.CatalogRepository
import com.tomasrepcik.shipwing.feature.applications.domain.repository.RefreshSummary
import com.tomasrepcik.shipwing.feature.notifications.domain.repository.NewBuildNotifier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeCatalogRepository(
    initialApplications: AppResult<List<ApplicationSummary>> = AppResult.Success(listOf(TestFixtures.application())),
    initialReleases: AppResult<List<ReleaseBuild>> = AppResult.Success(listOf(TestFixtures.build())),
) : CatalogRepository {
    val applications = MutableStateFlow(initialApplications)
    val releases = MutableStateFlow(initialReleases)
    val refreshResults = mutableMapOf<AccountId, AppResult<RefreshSummary>>()
    val refreshedAccounts = mutableListOf<AccountId>()
    var lookupResult: AppResult<ReleaseBuild?> = AppResult.Success(TestFixtures.build())
    var resolveResult: AppResult<ReleaseBuild> = AppResult.Success(TestFixtures.build())
    val lookups = mutableListOf<Long>()

    override fun observeApplications(): Flow<AppResult<List<ApplicationSummary>>> = applications
    override fun observeReleases(identity: AppIdentity): Flow<AppResult<List<ReleaseBuild>>> = releases

    override suspend fun refresh(accountId: AccountId): AppResult<RefreshSummary> {
        refreshedAccounts += accountId
        return refreshResults[accountId] ?: AppResult.Success(RefreshSummary(1, 1, emptyList(), false))
    }

    override suspend fun addManualPackage(accountId: AccountId, packageName: String) = AppResult.Success(Unit)

    override suspend fun lookupVersion(identity: AppIdentity, versionCode: Long): AppResult<ReleaseBuild?> {
        lookups += versionCode
        return lookupResult
    }

    override suspend fun resolveArtifacts(
        identity: AppIdentity,
        versionCode: Long,
    ): AppResult<ReleaseBuild> = resolveResult

    override suspend fun toggleFavorite(identity: AppIdentity) = AppResult.Success(Unit)
}

class FakeNewBuildNotifier : NewBuildNotifier {
    val calls = mutableListOf<List<ReleaseKey>>()

    override suspend fun notifyNewBuilds(releases: List<ReleaseKey>): AppResult<Unit> {
        calls += releases
        return AppResult.Success(Unit)
    }
}

class FakeNetworkPolicy(var cellular: Boolean = false) : NetworkPolicy {
    override fun isCellular(): Boolean = cellular
}
