package com.tomasrepcik.shipwing.feature.applications.data.repository

import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.ReleaseKey
import com.tomasrepcik.shipwing.feature.applications.data.local.ApplicationEntity
import com.tomasrepcik.shipwing.feature.applications.data.local.ReleaseEntity
import com.tomasrepcik.shipwing.test.DataFixtures
import com.tomasrepcik.shipwing.test.TestFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class CatalogRefreshSnapshotFactoryTest {
    private val installedVersions = mutableMapOf<String, Long?>()
    private lateinit var factory: CatalogRefreshSnapshotFactory

    @Before
    fun setUp() {
        installedVersions.clear()
        factory = CatalogRefreshSnapshotFactory(
            installedPackages = object : InstalledPackageProvider {
                override fun versionCode(packageName: String): Long? = installedVersions[packageName]
            },
            clock = Clock.fixed(Instant.ofEpochMilli(NOW), ZoneOffset.UTC),
        )
    }

    @Test
    fun `Given installed and remote versions when build state is derived then their ordering defines the state`() {
        // GIVEN
        val versions = listOf(
            42L to null,
            42L to 42L,
            43L to 42L,
            41L to 42L,
        )

        // WHEN
        val states = versions.map { (remote, installed) -> buildState(remote, installed) }

        // THEN
        assertEquals(
            listOf(BuildState.AVAILABLE, BuildState.INSTALLED, BuildState.UPDATE, BuildState.DOWNGRADE),
            states,
        )
    }

    @Test
    fun `Given an initial catalog refresh when a snapshot is created then no release is reported as new`() {
        // GIVEN
        val establishesBaseline = true

        // WHEN
        val snapshot = snapshot(establishesBaseline)

        // THEN
        assertTrue(snapshot.summary.newReleaseKeys.isEmpty())
        assertTrue(snapshot.summary.establishedBaseline)
        assertEquals(NOW, snapshot.createdAtEpochMillis)
    }

    @Test
    fun `Given a later catalog refresh when a new release appears then its exact key is reported`() {
        // GIVEN
        val establishesBaseline = false

        // WHEN
        val snapshot = snapshot(establishesBaseline)

        // THEN
        assertEquals(
            listOf(
                ReleaseKey(
                    TestFixtures.accountId,
                    DataFixtures.packageName,
                    DataFixtures.track,
                    DataFixtures.versionCode,
                ),
            ),
            snapshot.summary.newReleaseKeys,
        )
    }

    @Test
    fun `Given cached application choices when a snapshot is created then favorite and newest version are preserved`() {
        // GIVEN
        val existing = DataFixtures.applicationEntity(favorite = true, latestVersionCode = 50)
        installedVersions[DataFixtures.packageName] = 40

        // WHEN
        val snapshot = snapshot(existingApplications = mapOf(DataFixtures.packageName to existing))

        // THEN
        val application = snapshot.applications.single()
        assertTrue(application.isFavorite)
        assertEquals(40L, application.installedVersionCode)
        assertEquals(50L, application.latestVersionCode)
    }

    @Test
    fun `Given an existing release when a snapshot is created then discovery time and certificate are preserved`() {
        // GIVEN
        val existing = DataFixtures.releaseEntity(discoveredAt = 123L, certificate = "certificate")
        val key = existing.releaseKey()

        // WHEN
        val snapshot = snapshot(existingReleases = mapOf(key to existing))

        // THEN
        val release = snapshot.releases.single()
        assertEquals(123L, release.discoveredAtEpochMillis)
        assertEquals("certificate", release.certificateSha256Hash)
        assertTrue(snapshot.summary.newReleaseKeys.isEmpty())
    }

    private fun snapshot(
        establishesBaseline: Boolean = false,
        existingApplications: Map<String, ApplicationEntity?> = emptyMap(),
        existingReleases: Map<ReleaseKey, ReleaseEntity> = emptyMap(),
    ) = factory.create(
        TestFixtures.accountId,
        DataFixtures.remoteCatalog(),
        existingApplications,
        existingReleases,
        establishesBaseline,
    )

    private companion object {
        const val NOW = 1_000L
    }
}
