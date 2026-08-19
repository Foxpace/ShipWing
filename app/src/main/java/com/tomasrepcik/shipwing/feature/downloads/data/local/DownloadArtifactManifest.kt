package com.tomasrepcik.shipwing.feature.downloads.data.local

import com.tomasrepcik.shipwing.core.security.model.ArtifactId
import com.tomasrepcik.shipwing.core.security.model.ArtifactKey
import com.tomasrepcik.shipwing.core.security.model.ArtifactMetadata
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class DownloadArtifactManifest(
    val artifactIds: List<String>,
) {
    fun encode(): String = JSON.encodeToString(serializer(), this)

    fun keys(metadata: ArtifactMetadata): List<ArtifactKey> = artifactIds.map { id ->
        ArtifactKey(ArtifactId(id), metadata)
    }

    companion object {
        private val JSON = Json

        fun decode(value: String?): DownloadArtifactManifest = if (value.isNullOrBlank()) {
            DownloadArtifactManifest(emptyList())
        } else {
            JSON.decodeFromString(serializer(), value)
        }
    }
}

fun DownloadEntity.artifactMetadata(): ArtifactMetadata = ArtifactMetadata(
    accountId = accountId,
    packageName = packageName,
    versionCode = versionCode,
    expectedDigest = expectedDigest.orEmpty(),
)

fun DownloadEntity.artifactKeys(): List<ArtifactKey> =
    DownloadArtifactManifest.decode(artifactManifest).keys(artifactMetadata())
