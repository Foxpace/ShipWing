package com.tomasrepcik.shipwing.storeapps.googleplay

import com.tomasrepcik.shipwing.platform.network.googleBodyResult
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.storeapps.TrackType
import com.tomasrepcik.shipwing.accounts.AccountId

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
        trackType: TrackType,
    ): AppResult<DownloadableApkSet> {
        val googlePlayApksResult = authorizedGooglePlayClient.executeResult(
            accountId,
            "downloadable APK lookup",
        ) { authorization ->
            androidPublisherService.fetchDownloadableApks(packageName, versionCode, authorization)
                .googleBodyResult("downloadable APK lookup")
        }
        return when (googlePlayApksResult) {
            is AppResult.Success -> downloadableApkSetSelector.selectForDevice(
                googlePlayApksResult.value,
                packageName,
                versionCode,
                trackType,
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
            remoteStoreAppPackages += remoteStoreAppPackagePage.apps.orEmpty().map(ReportingApp::toRemote)
            pageToken = remoteStoreAppPackagePage.nextPageToken
        } while (!pageToken.isNullOrBlank())
        return remoteStoreAppPackages
    }

    private suspend fun loadStoreAppBuilds(packageName: String, authorization: String): List<RemoteStoreAppBuild> {
        val remoteFilterOptions = playReportingService.fetchReleaseFilterOptions(packageName, authorization)
        return remoteFilterOptions.tracks.orEmpty().flatMap { remoteTrack ->
            remoteTrack.servingReleases.orEmpty().flatMap { remoteRelease ->
                remoteRelease.toRemote(packageName, remoteTrack)
            }
        }
    }
}
