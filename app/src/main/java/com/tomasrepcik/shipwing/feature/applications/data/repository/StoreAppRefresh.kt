package com.tomasrepcik.shipwing.feature.applications.data.repository

import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.StoreAppBuildId
import com.tomasrepcik.shipwing.feature.applications.data.local.StoreAppBuildEntity
import com.tomasrepcik.shipwing.feature.applications.data.local.StoreAppPackageEntity
import com.tomasrepcik.shipwing.feature.applications.data.remote.RemoteStoreAppPackage
import com.tomasrepcik.shipwing.feature.applications.data.remote.RemoteStoreApps
import com.tomasrepcik.shipwing.feature.applications.data.remote.RemoteStoreAppBuild
import com.tomasrepcik.shipwing.feature.applications.domain.repository.AccountStoreAppRefresh

internal data class StoreAppRefresh(
    val refreshedAtEpochMillis: Long,
    val storeAppPackagesToWrite: List<StoreAppPackageEntity>,
    val storeAppBuildsToWrite: List<StoreAppBuildEntity>,
    val summary: AccountStoreAppRefresh,
)

internal data class ExistingStoreApps(
    val storeAppPackagesByPackageName: Map<String, StoreAppPackageEntity?>,
    val storeAppBuildsById: Map<StoreAppBuildId, StoreAppBuildEntity>,
)

internal fun RemoteStoreApps.refreshWith(
    accountId: AccountId,
    localStoreAppsBeforeRefresh: ExistingStoreApps,
    establishesBaseline: Boolean,
    localInstalledVersion: (String) -> Long?,
    refreshedAtEpochMillis: Long,
): StoreAppRefresh {
    val storeAppPackagesToWrite = storeAppPackages.map { remoteStoreAppPackage ->
        remoteStoreAppPackage.toStoreAppPackageEntity(
            accountId,
            storeAppBuilds,
            localStoreAppsBeforeRefresh.storeAppPackagesByPackageName[remoteStoreAppPackage.packageName],
            localInstalledVersion,
            refreshedAtEpochMillis,
        )
    }
    val storeAppBuildsToWrite = storeAppBuilds.map { remoteStoreAppBuild ->
        remoteStoreAppBuild.toStoreAppBuildEntity(
            accountId,
            localStoreAppsBeforeRefresh.storeAppBuildsById[remoteStoreAppBuild.id(accountId)],
            localInstalledVersion,
            refreshedAtEpochMillis,
        )
    }
    val newStoreAppBuildIds = storeAppBuildsToWrite.map(StoreAppBuildEntity::id)
        .filterNot(localStoreAppsBeforeRefresh.storeAppBuildsById::containsKey)
    return StoreAppRefresh(
        refreshedAtEpochMillis = refreshedAtEpochMillis,
        storeAppPackagesToWrite = storeAppPackagesToWrite,
        storeAppBuildsToWrite = storeAppBuildsToWrite,
        summary = AccountStoreAppRefresh(
            storeAppPackageCount = storeAppPackagesToWrite.size,
            storeAppBuildCount = storeAppBuildsToWrite.size,
            newStoreAppBuildIds = if (establishesBaseline) emptyList() else newStoreAppBuildIds,
            establishedBaseline = establishesBaseline,
        ),
    )
}

private fun RemoteStoreAppPackage.toStoreAppPackageEntity(
    accountId: AccountId,
    remoteStoreAppBuilds: List<RemoteStoreAppBuild>,
    localPreviousStoreAppPackage: StoreAppPackageEntity?,
    localInstalledVersion: (String) -> Long?,
    refreshedAtEpochMillis: Long,
) = StoreAppPackageEntity(
    accountId = accountId.value,
    packageName = packageName,
    storeAppName = displayName,
    isFavorite = localPreviousStoreAppPackage?.isFavorite ?: false,
    installedVersionCode = localInstalledVersion(packageName),
    latestVersionCode = listOfNotNull(
        localPreviousStoreAppPackage?.latestVersionCode,
        remoteStoreAppBuilds
            .filter { remoteStoreAppBuild -> remoteStoreAppBuild.packageName == packageName }
            .maxOfOrNull(RemoteStoreAppBuild::versionCode),
    ).maxOrNull(),
    lastUpdatedAtEpochMillis = refreshedAtEpochMillis,
    hasNotificationBaseline = true,
)

private fun RemoteStoreAppBuild.toStoreAppBuildEntity(
    accountId: AccountId,
    localPreviousStoreAppBuild: StoreAppBuildEntity?,
    localInstalledVersion: (String) -> Long?,
    refreshedAtEpochMillis: Long,
) = StoreAppBuildEntity(
    accountId = accountId.value,
    packageName = packageName,
    track = track,
    trackType = trackType.name,
    releaseName = releaseName,
    versionCode = versionCode,
    lifecycleStatus = lifecycleStatus,
    buildState = inferBuildState(versionCode, localInstalledVersion(packageName)).name,
    stateExplanation = null,
    releaseNotes = releaseNotes,
    downloadSizeBytes = null,
    apkDownloadUrlsJson = null,
    discoveredAtEpochMillis = localPreviousStoreAppBuild?.discoveredAtEpochMillis ?: refreshedAtEpochMillis,
    expectedCertificateSha256 = localPreviousStoreAppBuild?.expectedCertificateSha256,
)

internal fun inferBuildState(versionCode: Long, installedVersion: Long?): BuildState = when {
    installedVersion == null -> BuildState.AVAILABLE
    versionCode == installedVersion -> BuildState.INSTALLED
    versionCode > installedVersion -> BuildState.UPDATE
    else -> BuildState.DOWNGRADE
}

internal fun StoreAppBuildEntity.id() = StoreAppBuildId(AccountId(accountId), packageName, track, versionCode)

private fun RemoteStoreAppBuild.id(accountId: AccountId) = StoreAppBuildId(accountId, packageName, track, versionCode)
