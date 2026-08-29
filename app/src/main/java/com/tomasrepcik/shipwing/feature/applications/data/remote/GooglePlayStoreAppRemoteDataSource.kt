package com.tomasrepcik.shipwing.feature.applications.data.remote

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId

internal class GooglePlayStoreAppRemoteDataSource(
    private val authorizedGooglePlayClient: AuthorizedGooglePlayClient,
    private val playReportingService: PlayReportingService,
    private val androidPublisherService: AndroidPublisherService,
    private val downloadableApkSetSelector: DownloadableApkSetSelector,
) : StoreAppRemoteDataSource {
    override suspend fun fetchStoreApps(accountId: AccountId): AppResult<RemoteStoreApps> =
        authorizedGooglePlayClient.execute(accountId, "metadata refresh") { authorization ->
            val remoteStoreAppPackages = loadStoreAppPackages(authorization)
            val remoteStoreAppBuilds = remoteStoreAppPackages.flatMap { remoteStoreAppPackage ->
                loadStoreAppBuilds(remoteStoreAppPackage.packageName, authorization)
            }
            RemoteStoreApps(remoteStoreAppPackages, remoteStoreAppBuilds)
        }

    override suspend fun fetchDownloadableApkSet(
        accountId: AccountId,
        packageName: String,
        versionCode: Long,
    ): AppResult<DownloadableApkSet> {
        val googlePlayApksResult = authorizedGooglePlayClient.execute(
            accountId,
            "downloadable APK lookup",
        ) { authorization -> androidPublisherService.fetchDownloadableApks(packageName, versionCode, authorization) }
        return when (googlePlayApksResult) {
            is AppResult.Success -> downloadableApkSetSelector.selectForDevice(
                googlePlayApksResult.value,
                packageName,
                versionCode,
            )
            is AppResult.Failure -> googlePlayApksResult
        }
    }

    private suspend fun loadStoreAppPackages(authorization: String): List<RemoteStoreAppPackage> {
        val remoteStoreAppPackages = mutableListOf<RemoteStoreAppPackage>()
        var pageToken: String? = null
        do {
            val remoteStoreAppPackagePage = playReportingService.searchApplications(
                authorization,
                pageToken = pageToken,
            )
            remoteStoreAppPackages += remoteStoreAppPackagePage.apps.map(ReportingApp::toRemote)
            pageToken = remoteStoreAppPackagePage.nextPageToken
        } while (!pageToken.isNullOrBlank())
        return remoteStoreAppPackages
    }

    private suspend fun loadStoreAppBuilds(packageName: String, authorization: String): List<RemoteStoreAppBuild> =
        playReportingService.fetchReleaseFilterOptions(packageName, authorization).tracks.flatMap { remoteTrack ->
            remoteTrack.servingReleases.flatMap { remoteRelease ->
                remoteRelease.toRemote(packageName, remoteTrack)
            }
        }
}
