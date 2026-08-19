package com.tomasrepcik.shipwing.feature.downloads.data.repository

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.model.ReleaseBuild
import com.tomasrepcik.shipwing.core.network.toNetworkError
import com.tomasrepcik.shipwing.core.security.EncryptedArtifactStore
import com.tomasrepcik.shipwing.core.security.model.ArtifactId
import com.tomasrepcik.shipwing.core.security.model.ArtifactKey
import com.tomasrepcik.shipwing.core.security.model.ArtifactMetadata
import com.tomasrepcik.shipwing.feature.accounts.data.remote.AccessTokenProvider
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadDao

internal class EncryptedArtifactDownloader(
    private val service: com.tomasrepcik.shipwing.feature.downloads.data.remote.ArtifactDownloadService,
    private val tokens: AccessTokenProvider,
    private val artifacts: EncryptedArtifactStore,
    private val downloads: DownloadDao,
) {
    suspend fun download(downloadId: String, build: ReleaseBuild): AppResult<DownloadedArtifacts> {
        val token = tokens.token(build.identity.accountId)
        if (token is AppResult.Failure) return token
        val metadata = ArtifactMetadata(
            accountId = build.identity.accountId.value,
            packageName = build.identity.packageName,
            versionCode = build.versionCode,
            expectedDigest = build.expectedCertificateSha256.orEmpty(),
        )
        return downloadArtifacts(downloadId, build, metadata, (token as AppResult.Success).value)
    }

    private suspend fun downloadArtifacts(
        downloadId: String,
        build: ReleaseBuild,
        metadata: ArtifactMetadata,
        token: String,
    ): AppResult<DownloadedArtifacts> {
        val keys = mutableListOf<ArtifactKey>()
        var totalDownloaded = 0L
        for (url in build.artifactUrls) {
            val response = suspendAppResultOf(
                { throwable -> throwable.toNetworkError("APK download") },
            ) {
                service.download(url, "Bearer $token")
            }
            if (response is AppResult.Failure) {
                keys.forEach(artifacts::delete)
                return response
            }
            val key = ArtifactKey(ArtifactId.create(), metadata)
            val stored = (response as AppResult.Success).value.use { body ->
                artifacts.write(key, body.byteStream()) { artifactBytes ->
                    downloads.updateProgress(downloadId, totalDownloaded + artifactBytes)
                }
            }
            if (stored is AppResult.Failure) {
                keys.forEach(artifacts::delete)
                return stored
            }
            keys += key
            totalDownloaded += (stored as AppResult.Success).value.plaintextBytes
        }
        return AppResult.Success(DownloadedArtifacts(keys, totalDownloaded))
    }
}

internal data class DownloadedArtifacts(
    val keys: List<ArtifactKey>,
    val plaintextBytes: Long,
)
