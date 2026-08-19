package com.tomasrepcik.shipwing.feature.applications.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.ApplicationSummary
import com.tomasrepcik.shipwing.core.model.ReleaseBuild
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountDao
import com.tomasrepcik.shipwing.feature.applications.data.local.ApplicationEntity
import com.tomasrepcik.shipwing.feature.applications.data.local.CatalogDao
import com.tomasrepcik.shipwing.feature.applications.data.local.toDomain
import com.tomasrepcik.shipwing.feature.applications.data.remote.CatalogRemoteDataSource
import com.tomasrepcik.shipwing.feature.applications.data.remote.RemoteCatalog
import com.tomasrepcik.shipwing.feature.applications.domain.repository.CatalogRepository
import com.tomasrepcik.shipwing.feature.applications.domain.repository.RefreshSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal class OfflineFirstCatalogRepository(
    private val catalogDao: CatalogDao,
    private val accountDao: AccountDao,
    private val remote: CatalogRemoteDataSource,
    private val dispatchers: DispatchersProvider,
    private val refreshSnapshots: CatalogRefreshSnapshotFactory,
    private val artifactPersistence: CatalogArtifactPersistence,
) : CatalogRepository {
    override fun observeApplications(): Flow<AppResult<List<ApplicationSummary>>> = combine(
        catalogDao.observeApplications(),
        accountDao.observeAll(),
    ) { applications, accounts ->
        val labels = accounts.associate { account -> account.id to account.label }
        val result: AppResult<List<ApplicationSummary>> = AppResult.Success(
            applications.map { app -> app.toDomain(labels[app.accountId].orEmpty()) },
        )
        result
    }.catch { throwable -> emitStorageFailure(throwable, "Unable to observe applications") }

    override fun observeReleases(identity: AppIdentity): Flow<AppResult<List<ReleaseBuild>>> =
        catalogDao.observeReleases(identity.accountId.value, identity.packageName).map { releases ->
            val account = accountDao.account(identity.accountId.value)
            val application = catalogDao.application(identity.accountId.value, identity.packageName)
            val builds = releases.map { release ->
                release.toDomain(account?.label.orEmpty(), application?.displayName ?: identity.packageName)
            }
            val result: AppResult<List<ReleaseBuild>> = AppResult.Success(builds)
            result
        }.catch { throwable -> emitStorageFailure(throwable, "Unable to observe releases") }

    override suspend fun refresh(accountId: AccountId): AppResult<RefreshSummary> = withContext(dispatchers.io) {
        when (val result = remote.catalog(accountId)) {
            is AppResult.Success -> persistRefresh(accountId, result.value)
            is AppResult.Failure -> result
        }
    }

    override suspend fun addManualPackage(accountId: AccountId, packageName: String): AppResult<Unit> =
        withContext(dispatchers.io) {
            val normalized = packageName.trim()
            if (!PACKAGE_PATTERN.matches(normalized)) {
                return@withContext AppResult.Failure(
                    AppError(AppErrorCode.VALIDATION, "Manual package name is invalid"),
                )
            }
            suspendAppResultOf(::catalogStorageError) {
                catalogDao.upsertApplications(listOf(normalized.toManualEntity(accountId)))
            }
        }

    override suspend fun lookupVersion(identity: AppIdentity, versionCode: Long): AppResult<ReleaseBuild?> =
        withContext(dispatchers.io) {
            val cached = suspendAppResultOf(::catalogStorageError) {
                val release = catalogDao.release(identity.accountId.value, identity.packageName, versionCode)
                val account = accountDao.account(identity.accountId.value)
                val application = catalogDao.application(identity.accountId.value, identity.packageName)
                release?.toDomain(account?.label.orEmpty(), application?.displayName ?: identity.packageName)
            }
            if (cached is AppResult.Failure || (cached is AppResult.Success && cached.value != null)) {
                return@withContext cached
            }
            when (val remoteResult = remote.artifacts(identity.accountId, identity.packageName, versionCode)) {
                is AppResult.Success -> artifactPersistence.persistManualLookup(
                    identity,
                    versionCode,
                    remoteResult.value,
                )
                is AppResult.Failure -> if (remoteResult.error.code == AppErrorCode.NOT_FOUND) {
                    AppResult.Success(null)
                } else {
                    remoteResult
                }
            }
        }

    override suspend fun resolveArtifacts(identity: AppIdentity, versionCode: Long): AppResult<ReleaseBuild> =
        withContext(dispatchers.io) {
            when (val result = remote.artifacts(identity.accountId, identity.packageName, versionCode)) {
                is AppResult.Success -> artifactPersistence.persist(identity, versionCode, result.value)
                is AppResult.Failure -> artifactPersistence.persistFailure(identity, versionCode, result)
            }
        }

    override suspend fun toggleFavorite(identity: AppIdentity): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::catalogStorageError) {
            catalogDao.toggleFavorite(identity.accountId.value, identity.packageName)
        }
    }

    private suspend fun persistRefresh(accountId: AccountId, remoteCatalog: RemoteCatalog): AppResult<RefreshSummary> =
        suspendAppResultOf(::catalogStorageError) {
            val existing = remoteCatalog.applications.associate { application ->
                application.packageName to catalogDao.application(accountId.value, application.packageName)
            }
            val existingReleases = catalogDao.releases(accountId.value).associateBy { release ->
                release.releaseKey()
            }
            val baseline = catalogDao.establishedBaselineCount(accountId.value) == 0
            val snapshot = refreshSnapshots.create(accountId, remoteCatalog, existing, existingReleases, baseline)
            catalogDao.replaceAccountCatalog(snapshot.applications, snapshot.releases)
            accountDao.markSynced(accountId.value, snapshot.createdAtEpochMillis)
            snapshot.summary
        }

    private fun String.toManualEntity(accountId: AccountId) = ApplicationEntity(
        accountId = accountId.value,
        packageName = this,
        displayName = this,
        isFavorite = false,
        installedVersionCode = null,
        latestVersionCode = null,
        lastUpdatedAtEpochMillis = null,
        baselineEstablished = false,
    )

    private suspend fun <T> kotlinx.coroutines.flow.FlowCollector<AppResult<T>>.emitStorageFailure(
        throwable: Throwable,
        message: String,
    ) {
        if (throwable is CancellationException) throw throwable
        emit(AppResult.Failure(AppError(AppErrorCode.STORAGE, message, throwable)))
    }

    companion object {
        private val PACKAGE_PATTERN = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$")
    }
}
