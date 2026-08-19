package com.tomasrepcik.shipwing.feature.applications.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.ReleaseBuild
import com.tomasrepcik.shipwing.core.model.TrackType
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountDao
import com.tomasrepcik.shipwing.feature.applications.data.local.ArtifactUrlManifest
import com.tomasrepcik.shipwing.feature.applications.data.local.ArtifactPersistenceUpdate
import com.tomasrepcik.shipwing.feature.applications.data.local.CatalogDao
import com.tomasrepcik.shipwing.feature.applications.data.local.ReleaseEntity
import com.tomasrepcik.shipwing.feature.applications.data.local.toDomain
import com.tomasrepcik.shipwing.feature.applications.data.remote.ArtifactAvailabilityReason
import com.tomasrepcik.shipwing.feature.applications.data.remote.GeneratedArtifactSelector
import com.tomasrepcik.shipwing.feature.applications.data.remote.RemoteArtifactSet
import java.time.Clock

internal class CatalogArtifactPersistence(
    private val catalog: CatalogDao,
    private val accounts: AccountDao,
    private val installedPackages: InstalledPackageProvider,
    private val clock: Clock = Clock.systemUTC(),
) {
    suspend fun persist(
        identity: AppIdentity,
        versionCode: Long,
        artifacts: RemoteArtifactSet,
    ): AppResult<ReleaseBuild> = suspendAppResultOf(::catalogStorageError) {
        catalog.updateArtifacts(
            ArtifactPersistenceUpdate(
            accountId = identity.accountId.value,
            packageName = identity.packageName,
            versionCode = versionCode,
            manifest = ArtifactUrlManifest(artifacts.urls).encode(),
            state = BuildState.AVAILABLE.name,
            explanation = null,
            certificateSha256Hash = artifacts.certificateSha256Hash,
            ),
        )
        val release = requireNotNull(catalog.release(identity.accountId.value, identity.packageName, versionCode)) {
            "Resolved release disappeared before persistence"
        }
        release.toDomain(
            accounts.account(identity.accountId.value)?.label.orEmpty(),
            catalog.application(identity.accountId.value, identity.packageName)?.displayName ?: identity.packageName,
        )
    }

    suspend fun persistFailure(
        identity: AppIdentity,
        versionCode: Long,
        failure: AppResult.Failure,
    ): AppResult<ReleaseBuild> {
        val reason = failure.error.context[GeneratedArtifactSelector.ARTIFACT_REASON_CONTEXT]
            ?.let { value -> ArtifactAvailabilityReason.entries.firstOrNull { it.name == value } }
        val state = when (reason?.errorCode) {
            AppErrorCode.NOT_FOUND -> BuildState.UNAVAILABLE
            AppErrorCode.VALIDATION -> BuildState.INCOMPATIBLE
            null,
            AppErrorCode.NETWORK,
            AppErrorCode.TIMEOUT,
            AppErrorCode.UNAUTHORIZED,
            AppErrorCode.FORBIDDEN,
            AppErrorCode.CONFLICT,
            AppErrorCode.STORAGE,
            AppErrorCode.UNKNOWN,
            -> BuildState.FAILED
        }
        val saved = suspendAppResultOf(::catalogStorageError) {
            catalog.updateArtifacts(
                ArtifactPersistenceUpdate(
                    accountId = identity.accountId.value,
                    packageName = identity.packageName,
                    versionCode = versionCode,
                    manifest = null,
                    state = state.name,
                    explanation = reason?.explanation ?: "Artifact lookup failed. Try again.",
                    certificateSha256Hash = null,
                ),
            )
        }
        return if (saved is AppResult.Failure) saved else failure
    }

    suspend fun persistManualLookup(
        identity: AppIdentity,
        versionCode: Long,
        artifacts: RemoteArtifactSet,
    ): AppResult<ReleaseBuild?> = suspendAppResultOf(::catalogStorageError) {
        val application = requireNotNull(catalog.application(identity.accountId.value, identity.packageName)) {
            "Manual package must be saved before version lookup"
        }
        val entity = ReleaseEntity(
            accountId = identity.accountId.value,
            packageName = identity.packageName,
            track = MANUAL_TRACK,
            trackType = TrackType.CLOSED.name,
            releaseName = "Version $versionCode",
            versionCode = versionCode,
            lifecycleStatus = "available",
            compatibilityState = buildState(versionCode, installedPackages.versionCode(identity.packageName)).name,
            compatibilityExplanation = null,
            releaseNotes = NO_RELEASE_NOTES,
            downloadSizeBytes = null,
            artifactManifest = ArtifactUrlManifest(artifacts.urls).encode(),
            discoveredAtEpochMillis = clock.millis(),
            certificateSha256Hash = artifacts.certificateSha256Hash,
        )
        catalog.upsertReleases(listOf(entity))
        entity.toDomain(accounts.account(identity.accountId.value)?.label.orEmpty(), application.displayName)
    }
}

internal fun catalogStorageError(throwable: Throwable) = AppError(
    code = AppErrorCode.STORAGE,
    diagnosticMessage = "Catalog storage operation failed",
    cause = throwable,
)

private const val MANUAL_TRACK = "manual"
private const val NO_RELEASE_NOTES = "No release notes provided"
