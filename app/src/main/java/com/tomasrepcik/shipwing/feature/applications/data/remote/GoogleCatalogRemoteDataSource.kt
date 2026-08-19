package com.tomasrepcik.shipwing.feature.applications.data.remote

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId

internal class GoogleCatalogRemoteDataSource(
    private val client: AuthorizedGooglePlayClient,
    private val reporting: PlayReportingService,
    private val publisher: AndroidPublisherService,
    private val artifactSelector: GeneratedArtifactSelector,
) : CatalogRemoteDataSource {
    override suspend fun catalog(accountId: AccountId): AppResult<RemoteCatalog> =
        client.execute(accountId, "metadata synchronization") { authorization ->
            val applications = loadApplications(authorization)
            val releases = applications.flatMap { application ->
                loadReleases(application.packageName, authorization)
            }
            RemoteCatalog(applications, releases)
        }

    override suspend fun artifacts(
        accountId: AccountId,
        packageName: String,
        versionCode: Long,
    ): AppResult<RemoteArtifactSet> {
        val response = client.execute(accountId, "artifact lookup") { authorization ->
            publisher.generatedApks(packageName, versionCode, authorization)
        }
        return when (response) {
            is AppResult.Success -> artifactSelector.select(response.value, packageName, versionCode)
            is AppResult.Failure -> response
        }
    }

    private suspend fun loadApplications(authorization: String): List<RemoteApplication> {
        val applications = mutableListOf<RemoteApplication>()
        var pageToken: String? = null
        do {
            val page = reporting.applications(authorization, pageToken = pageToken)
            applications += page.apps.map(ReportingApp::toRemote)
            pageToken = page.nextPageToken
        } while (!pageToken.isNullOrBlank())
        return applications
    }

    private suspend fun loadReleases(packageName: String, authorization: String): List<RemoteRelease> =
        reporting.releaseFilterOptions(packageName, authorization).tracks.flatMap { track ->
            track.servingReleases.flatMap { release -> release.toRemote(packageName, track) }
        }
}
