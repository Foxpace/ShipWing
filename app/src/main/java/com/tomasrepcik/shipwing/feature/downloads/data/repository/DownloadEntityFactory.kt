package com.tomasrepcik.shipwing.feature.downloads.data.repository

import com.tomasrepcik.shipwing.core.model.DownloadState
import com.tomasrepcik.shipwing.core.model.ReleaseBuild
import com.tomasrepcik.shipwing.core.security.model.ArtifactKey
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadArtifactManifest
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadEntity
import java.time.Clock

internal class DownloadEntityFactory(
    private val clock: Clock = Clock.systemUTC(),
) {
    fun queued(id: String, build: ReleaseBuild) = DownloadEntity(
        id = id,
        accountId = build.identity.accountId.value,
        packageName = build.identity.packageName,
        applicationName = build.applicationName,
        track = build.track,
        versionCode = build.versionCode,
        state = DownloadState.QUEUED.name,
        bytesDownloaded = 0,
        totalBytes = build.downloadSizeBytes,
        artifactManifest = null,
        expectedDigest = build.expectedCertificateSha256,
        lastUsedAtEpochMillis = clock.millis(),
        failureMessage = null,
    )

    fun completed(
        id: String,
        build: ReleaseBuild,
        files: List<ArtifactKey>,
        bytes: Long,
    ) = queued(id, build).copy(
        state = DownloadState.DOWNLOADED.name,
        bytesDownloaded = bytes,
        totalBytes = bytes,
        artifactManifest = DownloadArtifactManifest(files.map { key -> key.id.value }).encode(),
        lastUsedAtEpochMillis = clock.millis(),
    )
}
