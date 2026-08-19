package com.tomasrepcik.shipwing.feature.applications.data.repository

import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.ReleaseKey
import com.tomasrepcik.shipwing.feature.applications.data.local.ApplicationEntity
import com.tomasrepcik.shipwing.feature.applications.data.local.ReleaseEntity
import com.tomasrepcik.shipwing.feature.applications.data.remote.RemoteApplication
import com.tomasrepcik.shipwing.feature.applications.data.remote.RemoteCatalog
import com.tomasrepcik.shipwing.feature.applications.data.remote.RemoteRelease
import com.tomasrepcik.shipwing.feature.applications.domain.repository.RefreshSummary
import java.time.Clock

internal class CatalogRefreshSnapshotFactory(
    private val installedPackages: InstalledPackageProvider,
    private val clock: Clock = Clock.systemUTC(),
) {
    fun create(
        accountId: AccountId,
        remote: RemoteCatalog,
        existingApplications: Map<String, ApplicationEntity?>,
        existingReleases: Map<ReleaseKey, ReleaseEntity>,
        establishesBaseline: Boolean,
    ): CatalogRefreshSnapshot {
        val now = clock.millis()
        val applications = remote.applications.map { application ->
            application.toEntity(accountId, remote.releases, existingApplications[application.packageName], now)
        }
        val releases = remote.releases.map { release ->
            release.toEntity(accountId, existingReleases[release.releaseKey(accountId)], now)
        }
        val newReleaseKeys = releases.map(ReleaseEntity::releaseKey).filterNot(existingReleases::containsKey)
        return CatalogRefreshSnapshot(
            createdAtEpochMillis = now,
            applications = applications,
            releases = releases,
            summary = RefreshSummary(
                applicationCount = applications.size,
                releaseCount = releases.size,
                newReleaseKeys = if (establishesBaseline) emptyList() else newReleaseKeys,
                establishedBaseline = establishesBaseline,
            ),
        )
    }

    private fun RemoteApplication.toEntity(
        accountId: AccountId,
        releases: List<RemoteRelease>,
        previous: ApplicationEntity?,
        now: Long,
    ) = ApplicationEntity(
        accountId = accountId.value,
        packageName = packageName,
        displayName = displayName,
        isFavorite = previous?.isFavorite ?: false,
        installedVersionCode = installedPackages.versionCode(packageName),
        latestVersionCode = listOfNotNull(
            previous?.latestVersionCode,
            releases.filter { release -> release.packageName == packageName }.maxOfOrNull(RemoteRelease::versionCode),
        ).maxOrNull(),
        lastUpdatedAtEpochMillis = now,
        baselineEstablished = true,
    )

    private fun RemoteRelease.toEntity(
        accountId: AccountId,
        previous: ReleaseEntity?,
        now: Long,
    ): ReleaseEntity {
        val installedVersion = installedPackages.versionCode(packageName)
        return ReleaseEntity(
            accountId = accountId.value,
            packageName = packageName,
            track = track,
            trackType = trackType.name,
            releaseName = releaseName,
            versionCode = versionCode,
            lifecycleStatus = lifecycleStatus,
            compatibilityState = buildState(versionCode, installedVersion).name,
            compatibilityExplanation = null,
            releaseNotes = releaseNotes,
            downloadSizeBytes = null,
            artifactManifest = null,
            discoveredAtEpochMillis = previous?.discoveredAtEpochMillis ?: now,
            certificateSha256Hash = previous?.certificateSha256Hash,
        )
    }
}

internal data class CatalogRefreshSnapshot(
    val createdAtEpochMillis: Long,
    val applications: List<ApplicationEntity>,
    val releases: List<ReleaseEntity>,
    val summary: RefreshSummary,
)

internal fun buildState(versionCode: Long, installedVersion: Long?): BuildState = when {
    installedVersion == null -> BuildState.AVAILABLE
    versionCode == installedVersion -> BuildState.INSTALLED
    versionCode > installedVersion -> BuildState.UPDATE
    else -> BuildState.DOWNGRADE
}

internal fun ReleaseEntity.releaseKey() = ReleaseKey(AccountId(accountId), packageName, track, versionCode)

private fun RemoteRelease.releaseKey(accountId: AccountId) = ReleaseKey(accountId, packageName, track, versionCode)
