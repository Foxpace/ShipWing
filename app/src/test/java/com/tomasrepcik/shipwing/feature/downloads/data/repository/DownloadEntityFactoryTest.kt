package com.tomasrepcik.shipwing.feature.downloads.data.repository

import com.tomasrepcik.shipwing.core.model.DownloadState
import com.tomasrepcik.shipwing.core.security.model.ArtifactId
import com.tomasrepcik.shipwing.feature.downloads.data.local.artifactKeys
import com.tomasrepcik.shipwing.test.DataFixtures
import com.tomasrepcik.shipwing.test.TestFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class DownloadEntityFactoryTest {
    private lateinit var factory: DownloadEntityFactory

    @Before
    fun setUp() {
        val clock = Clock.fixed(Instant.ofEpochMilli(1_234), ZoneOffset.UTC)
        factory = DownloadEntityFactory(clock)
    }

    @Test
    fun `Given a release build when a queued entity is created then its identity and pending state are persisted`() {
        // GIVEN
        val build = TestFixtures.build().copy(downloadSizeBytes = 200)

        // WHEN
        val entity = factory.queued("download", build)

        // THEN
        assertEquals(DownloadState.QUEUED.name, entity.state)
        assertEquals(TestFixtures.accountId.value, entity.accountId)
        assertEquals(TestFixtures.identity.packageName, entity.packageName)
        assertEquals(0L, entity.bytesDownloaded)
        assertEquals(200L, entity.totalBytes)
        assertEquals(1_234L, entity.lastUsedAtEpochMillis)
        assertNull(entity.artifactManifest)
    }

    @Test
    fun `Given downloaded artifacts when a completed entity is created then bytes and artifact IDs are persisted`() {
        // GIVEN
        val files = listOf(DataFixtures.artifactKey())

        // WHEN
        val entity = factory.completed("download", TestFixtures.build(), files, bytes = 150)

        // THEN
        assertEquals(DownloadState.DOWNLOADED.name, entity.state)
        assertEquals(150L, entity.bytesDownloaded)
        assertEquals(150L, entity.totalBytes)
        assertEquals(listOf(ArtifactId(DataFixtures.artifactId)), entity.artifactKeys().map { key -> key.id })
    }
}
