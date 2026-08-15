package com.tomasrepcik.shipwing.feature.applications.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.ApplicationSummary
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.ReleaseBuild
import com.tomasrepcik.shipwing.core.model.ReleaseKey
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountDao
import com.tomasrepcik.shipwing.feature.applications.data.local.ApplicationEntity
import com.tomasrepcik.shipwing.feature.applications.data.local.CatalogDao
import com.tomasrepcik.shipwing.feature.applications.data.local.ReleaseEntity
import com.tomasrepcik.shipwing.feature.applications.data.mapper.toDomain
import com.tomasrepcik.shipwing.feature.applications.data.remote.CatalogRemoteDataSource
import com.tomasrepcik.shipwing.feature.applications.data.remote.ArtifactAvailabilityReason
import com.tomasrepcik.shipwing.feature.applications.data.remote.GoogleCatalogRemoteDataSource
import com.tomasrepcik.shipwing.feature.applications.data.remote.RemoteCatalog
import com.tomasrepcik.shipwing.feature.applications.data.remote.RemoteArtifactSet
import com.tomasrepcik.shipwing.feature.applications.data.remote.RemoteRelease
import com.tomasrepcik.shipwing.feature.applications.domain.repository.CatalogRepository
import com.tomasrepcik.shipwing.feature.applications.domain.repository.RefreshSummary
import java.time.Clock
import org.json.JSONArray
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@Suppress("TooManyFunctions")
class OfflineFirstCatalogRepository(
    private val catalogDao: CatalogDao,
    private val accountDao: AccountDao,
    private val remote: CatalogRemoteDataSource,
    private val installedPackages: InstalledPackageProvider,
    private val dispatchers: DispatchersProvider,
    private val clock: Clock = Clock.systemUTC(),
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
            suspendAppResultOf(::storageError) {
                catalogDao.upsertApplications(listOf(normalized.toManualEntity(accountId)))
            }
        }

    override suspend fun lookupVersion(identity: AppIdentity, versionCode: Long): AppResult<ReleaseBuild?> =
        withContext(dispatchers.io) {
            val cached = suspendAppResultOf(::storageError) {
                val release = catalogDao.release(identity.accountId.value, identity.packageName, versionCode)
                val account = accountDao.account(identity.accountId.value)
                val application = catalogDao.application(identity.accountId.value, identity.packageName)
                release?.toDomain(account?.label.orEmpty(), application?.displayName ?: identity.packageName)
            }
            if (cached is AppResult.Failure || (cached is AppResult.Success && cached.value != null)) {
                return@withContext cached
            }
            when (val remoteResult = remote.artifacts(identity.accountId, identity.packageName, versionCode)) {
                is AppResult.Success -> persistManualLookup(identity, versionCode, remoteResult.value)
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
                is AppResult.Success -> persistArtifacts(identity, versionCode, result.value)
                is AppResult.Failure -> persistArtifactFailure(identity, versionCode, result)
            }
        }

    override suspend fun toggleFavorite(identity: AppIdentity): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::storageError) {
            catalogDao.toggleFavorite(identity.accountId.value, identity.packageName)
        }
    }

    @Suppress("LongMethod")
    private suspend fun persistRefresh(accountId: AccountId, remoteCatalog: RemoteCatalog): AppResult<RefreshSummary> =
        suspendAppResultOf(::storageError) {
            val now = clock.millis()
            val existing = remoteCatalog.applications.associate { application ->
                application.packageName to catalogDao.application(accountId.value, application.packageName)
            }
            val existingReleases = catalogDao.releases(accountId.value).associateBy { release ->
                release.releaseKey()
            }
            val baseline = catalogDao.establishedBaselineCount(accountId.value) == 0
            val applications = remoteCatalog.applications.map { application ->
                val previous = existing[application.packageName]
                val installedVersion = installedPackages.versionCode(application.packageName)
                val latest = remoteCatalog.releases
                    .asSequence()
                    .filter { release -> release.packageName == application.packageName }
                    .maxOfOrNull { release -> release.versionCode }
                ApplicationEntity(
                    accountId = accountId.value,
                    packageName = application.packageName,
                    displayName = application.displayName,
                    isFavorite = previous?.isFavorite ?: false,
                    installedVersionCode = installedVersion,
                    latestVersionCode = listOfNotNull(previous?.latestVersionCode, latest).maxOrNull(),
                    lastUpdatedAtEpochMillis = now,
                    baselineEstablished = true,
                )
            }
            val releases = remoteCatalog.releases.map { release ->
                val installedVersion = installedPackages.versionCode(release.packageName)
                ReleaseEntity(
                    accountId = accountId.value,
                    packageName = release.packageName,
                    track = release.track,
                    trackType = release.trackType.name,
                    releaseName = release.releaseName,
                    versionCode = release.versionCode,
                    lifecycleStatus = release.lifecycleStatus,
                    compatibilityState = when {
                        installedVersion == null -> BuildState.AVAILABLE.name
                        release.versionCode == installedVersion -> BuildState.INSTALLED.name
                        release.versionCode > installedVersion -> BuildState.UPDATE.name
                        else -> BuildState.DOWNGRADE.name
                    },
                    compatibilityExplanation = null,
                    releaseNotes = release.releaseNotes,
                    downloadSizeBytes = null,
                    artifactManifest = null,
                    discoveredAtEpochMillis = existingReleases[release.releaseKey(accountId)]
                        ?.discoveredAtEpochMillis
                        ?: now,
                    certificateSha256Hash = existingReleases[release.releaseKey(accountId)]
                        ?.certificateSha256Hash,
                )
            }
            catalogDao.replaceAccountCatalog(applications, releases)
            accountDao.markSynced(accountId.value, now)
            RefreshSummary(
                applicationCount = applications.size,
                releaseCount = releases.size,
                newReleaseKeys = if (baseline) emptyList() else findNewReleaseKeys(releases, existingReleases.keys),
                establishedBaseline = baseline,
            )
        }

    private fun findNewReleaseKeys(
        releases: List<ReleaseEntity>,
        previousReleases: Set<ReleaseKey>,
    ): List<ReleaseKey> = releases.map { release -> release.releaseKey() }.filterNot(previousReleases::contains)

    private fun ReleaseEntity.releaseKey() = ReleaseKey(AccountId(accountId), packageName, track, versionCode)

    private fun RemoteRelease.releaseKey(accountId: AccountId) = ReleaseKey(accountId, packageName, track, versionCode)

    private suspend fun persistArtifacts(
        identity: AppIdentity,
        versionCode: Long,
        artifacts: RemoteArtifactSet,
    ): AppResult<ReleaseBuild> = suspendAppResultOf(::storageError) {
        catalogDao.updateArtifacts(
            accountId = identity.accountId.value,
            packageName = identity.packageName,
            versionCode = versionCode,
            manifest = JSONArray(artifacts.urls).toString(),
            state = BuildState.AVAILABLE.name,
            explanation = null,
            certificateSha256Hash = artifacts.certificateSha256Hash,
        )
        val release = requireNotNull(
            catalogDao.release(identity.accountId.value, identity.packageName, versionCode),
        ) { "Resolved release disappeared before persistence" }
        val account = accountDao.account(identity.accountId.value)
        val application = catalogDao.application(identity.accountId.value, identity.packageName)
        release.toDomain(account?.label.orEmpty(), application?.displayName ?: identity.packageName)
    }

    private suspend fun persistArtifactFailure(
        identity: AppIdentity,
        versionCode: Long,
        failure: AppResult.Failure,
    ): AppResult<ReleaseBuild> {
        val reason = failure.error.context[GoogleCatalogRemoteDataSource.ARTIFACT_REASON_CONTEXT]
            ?.let { value -> ArtifactAvailabilityReason.entries.firstOrNull { it.name == value } }
        val state = when {
            reason?.errorCode == AppErrorCode.NOT_FOUND -> BuildState.UNAVAILABLE
            reason?.errorCode == AppErrorCode.VALIDATION -> BuildState.INCOMPATIBLE
            else -> BuildState.FAILED
        }
        val persistence = suspendAppResultOf(::storageError) {
            catalogDao.updateArtifacts(
                accountId = identity.accountId.value,
                packageName = identity.packageName,
                versionCode = versionCode,
                manifest = null,
                state = state.name,
                explanation = reason?.explanation ?: "Artifact lookup failed. Try again.",
                certificateSha256Hash = null,
            )
        }
        return if (persistence is AppResult.Failure) persistence else failure
    }

    private suspend fun persistManualLookup(
        identity: AppIdentity,
        versionCode: Long,
        artifacts: RemoteArtifactSet,
    ): AppResult<ReleaseBuild?> = suspendAppResultOf(::storageError) {
        val application = requireNotNull(
            catalogDao.application(identity.accountId.value, identity.packageName),
        ) { "Manual package must be saved before version lookup" }
        val installedVersion = installedPackages.versionCode(identity.packageName)
        val entity = ReleaseEntity(
            accountId = identity.accountId.value,
            packageName = identity.packageName,
            track = MANUAL_TRACK,
            trackType = com.tomasrepcik.shipwing.core.model.TrackType.CLOSED.name,
            releaseName = "Version $versionCode",
            versionCode = versionCode,
            lifecycleStatus = "available",
            compatibilityState = when {
                installedVersion == null -> BuildState.AVAILABLE.name
                versionCode == installedVersion -> BuildState.INSTALLED.name
                versionCode > installedVersion -> BuildState.UPDATE.name
                else -> BuildState.DOWNGRADE.name
            },
            compatibilityExplanation = null,
            releaseNotes = NO_RELEASE_NOTES,
            downloadSizeBytes = null,
            artifactManifest = JSONArray(artifacts.urls).toString(),
            discoveredAtEpochMillis = clock.millis(),
            certificateSha256Hash = artifacts.certificateSha256Hash,
        )
        catalogDao.upsertReleases(listOf(entity))
        val account = accountDao.account(identity.accountId.value)
        entity.toDomain(account?.label.orEmpty(), application.displayName)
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

    private fun storageError(throwable: Throwable) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = "Catalog storage operation failed",
        cause = throwable,
    )

    companion object {
        private val PACKAGE_PATTERN = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$")
        private const val MANUAL_TRACK = "manual"
        private const val NO_RELEASE_NOTES = "No release notes provided"
    }
}
