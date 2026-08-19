package com.tomasrepcik.shipwing.feature.downloads.data.local

import com.tomasrepcik.shipwing.core.security.model.ArtifactId
import com.tomasrepcik.shipwing.test.DataFixtures
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadArtifactManifestTest {
    @Test
    fun `Given artifact IDs when the manifest is encoded and decoded then order and identity round trip`() {
        // GIVEN
        val manifest = DownloadArtifactManifest(listOf(DataFixtures.artifactId, SECOND_ID))

        // WHEN
        val decoded = DownloadArtifactManifest.decode(manifest.encode())

        // THEN
        assertEquals(manifest, decoded)
    }

    @Test
    fun `Given a legacy download without a manifest when decoded then it has no artifact IDs`() {
        // GIVEN
        val persistedManifest: String? = null

        // WHEN
        val decoded = DownloadArtifactManifest.decode(persistedManifest)

        // THEN
        assertEquals(emptyList<String>(), decoded.artifactIds)
    }

    @Test
    fun `Given a persisted download manifest when artifact keys are requested then shared metadata is attached`() {
        // GIVEN
        val manifest = DownloadArtifactManifest(listOf(DataFixtures.artifactId, SECOND_ID)).encode()
        val entity = DataFixtures.downloadEntity(artifactManifest = manifest)

        // WHEN
        val keys = entity.artifactKeys()

        // THEN
        assertEquals(listOf(ArtifactId(DataFixtures.artifactId), ArtifactId(SECOND_ID)), keys.map { key -> key.id })
        assertEquals(listOf(entity.artifactMetadata()), keys.map { key -> key.metadata }.distinct())
    }

    private companion object {
        const val SECOND_ID = "00000000-0000-0000-0000-000000000002"
    }
}
