package com.tomasrepcik.shipwing.storeapps.refresh

import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.storeapps.ApkAvailability
import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId
import com.tomasrepcik.shipwing.storeapps.UNLISTED
import com.tomasrepcik.shipwing.storeapps.isManualLookup
import com.tomasrepcik.shipwing.storeapps.googleplay.RemoteStoreAppBuild
import com.tomasrepcik.shipwing.storeapps.googleplay.RemoteStoreAppPackage
import com.tomasrepcik.shipwing.storeapps.googleplay.RemoteStoreApps
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppBuildEntity
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppPackageEntity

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
            refreshedAtEpochMillis,
        )
    }
    val listedIds = storeAppBuildsToWrite.mapTo(mutableSetOf(), StoreAppBuildEntity::id)
    val newStoreAppBuildIds = listedIds
        .filterNot(localStoreAppsBeforeRefresh.storeAppBuildsById::containsKey)
    val refreshedPackages = storeAppPackages.mapTo(mutableSetOf(), RemoteStoreAppPackage::packageName)
    val unlisted = localStoreAppsBeforeRefresh.storeAppBuildsById.values
        .filter { it.packageName in refreshedPackages && it.id() !in listedIds }
        .filterNot { it.lifecycleStatus == UNLISTED || isManualLookup(it.track, it.lifecycleStatus) }
        .map { it.copy(lifecycleStatus = UNLISTED) }
    return StoreAppRefresh(
        refreshedAtEpochMillis = refreshedAtEpochMillis,
        storeAppPackagesToWrite = storeAppPackagesToWrite,
        storeAppBuildsToWrite = storeAppBuildsToWrite + unlisted,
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
    refreshedAtEpochMillis: Long,
) = StoreAppBuildEntity(
    accountId = accountId.value,
    packageName = packageName,
    track = track,
    trackType = trackType.name,
    releaseName = releaseName,
    versionCode = versionCode,
    lifecycleStatus = lifecycleStatus,
    apkAvailability = localPreviousStoreAppBuild?.apkAvailability ?: ApkAvailability.AVAILABLE,
    stateExplanation = localPreviousStoreAppBuild?.stateExplanation,
    downloadSizeBytes = null,
    apkDownloadUrlsJson = null,
    discoveredAtEpochMillis = localPreviousStoreAppBuild?.discoveredAtEpochMillis ?: refreshedAtEpochMillis,
    expectedCertificateSha256 = localPreviousStoreAppBuild?.expectedCertificateSha256,
)

internal fun StoreAppBuildEntity.id() = StoreAppBuildId(AccountId(accountId), packageName, track, versionCode)

private fun RemoteStoreAppBuild.id(accountId: AccountId) = StoreAppBuildId(accountId, packageName, track, versionCode)
