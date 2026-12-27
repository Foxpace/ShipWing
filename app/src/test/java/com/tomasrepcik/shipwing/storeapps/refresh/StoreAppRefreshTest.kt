package com.tomasrepcik.shipwing.storeapps.refresh

import com.tomasrepcik.shipwing.storeapps.ApkAvailability
import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId
import com.tomasrepcik.shipwing.storeapps.UNLISTED
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppBuildEntity
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppPackageEntity
import com.tomasrepcik.shipwing.testing.DataFixtures
import com.tomasrepcik.shipwing.testing.TestFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class StoreAppRefreshTest {
    private val installedVersions = mutableMapOf<String, Long?>()

    @Before
    fun setUp() {
        installedVersions.clear()
    }

    @Test
    fun `Given an initial metadata refresh when data is merged then no release is reported as new`() {
        // GIVEN
        val establishesBaseline = true

        // WHEN
        val refresh = refresh(establishesBaseline)

        // THEN
        assertTrue(refresh.summary.newStoreAppBuildIds.isEmpty())
        assertTrue(refresh.summary.establishedBaseline)
        assertEquals(NOW, refresh.refreshedAtEpochMillis)
    }

    @Test
    fun `Given a later metadata refresh when a new store app build appears then its exact ID is reported`() {
        // GIVEN
        val establishesBaseline = false

        // WHEN
        val refresh = refresh(establishesBaseline)

        // THEN
        assertEquals(
            listOf(
                StoreAppBuildId(
                    TestFixtures.accountId,
                    DataFixtures.packageName,
                    DataFixtures.track,
                    DataFixtures.versionCode,
                ),
            ),
            refresh.summary.newStoreAppBuildIds,
        )
    }

    @Test
    fun `Given cached store app choices when refreshed then favorite and newest version are preserved`() {
        // GIVEN
        val localStoreAppPackage = DataFixtures.storeAppPackageEntity(favorite = true, latestVersionCode = 50)
        installedVersions[DataFixtures.packageName] = 40

        // WHEN
        val storeAppRefresh = refresh(
            localStoreAppPackages = mapOf(DataFixtures.packageName to localStoreAppPackage),
        )

        // THEN
        val storeAppPackageToWrite = storeAppRefresh.storeAppPackagesToWrite.single()
        assertTrue(storeAppPackageToWrite.isFavorite)
        assertEquals(40L, storeAppPackageToWrite.installedVersionCode)
        assertEquals(50L, storeAppPackageToWrite.latestVersionCode)
    }

    @Test
    fun `Given an existing store app build when refreshed then discovery metadata is preserved`() {
        // GIVEN
        val localStoreAppBuild = DataFixtures.storeAppBuildEntity(discoveredAt = 123L, certificate = "certificate")
        val storeAppBuildId = localStoreAppBuild.id()

        // WHEN
        val storeAppRefresh = refresh(localStoreAppBuilds = mapOf(storeAppBuildId to localStoreAppBuild))

        // THEN
        val storeAppBuildToWrite = storeAppRefresh.storeAppBuildsToWrite.single()
        assertEquals(123L, storeAppBuildToWrite.discoveredAtEpochMillis)
        assertEquals("certificate", storeAppBuildToWrite.expectedCertificateSha256)
        assertTrue(storeAppRefresh.summary.newStoreAppBuildIds.isEmpty())
    }

    @Test
    fun `Given a missing lane when refreshing then only its previously listed build becomes unlisted`() {
        // GIVEN
        val listed = DataFixtures.storeAppBuildEntity()
        val missing = listed.copy(track = "closed")
        val lookup = listed.copy(track = "manual", lifecycleStatus = "available")
        val other = listed.copy(packageName = "com.example.other")
        val previous = listOf(listed, missing, lookup, other).associateBy { it.id() }

        // WHEN
        val updated = refresh(localStoreAppBuilds = previous)

        // THEN
        assertEquals(listOf(listed.id(), missing.id()), updated.storeAppBuildsToWrite.map { it.id() })
        assertEquals(missing.copy(lifecycleStatus = UNLISTED), updated.storeAppBuildsToWrite.last())
        assertTrue(updated.summary.newStoreAppBuildIds.isEmpty())
    }

    @Test
    fun `Given a retired build when Play restores it then its first discovery and notification are preserved`() {
        // GIVEN
        val previous = DataFixtures.storeAppBuildEntity(discoveredAt = 123L).copy(lifecycleStatus = UNLISTED)

        // WHEN
        val updated = refresh(localStoreAppBuilds = mapOf(previous.id() to previous))

        // THEN
        val restored = updated.storeAppBuildsToWrite.single()
        assertEquals("serving", restored.lifecycleStatus)
        assertEquals(123L, restored.discoveredAtEpochMillis)
        assertTrue(updated.summary.newStoreAppBuildIds.isEmpty())
    }

    @Test
    fun `Given a rejected APK when metadata refreshes then its incompatibility and reason survive`() {
        // GIVEN
        val rejected = DataFixtures.storeAppBuildEntity().copy(
            apkAvailability = ApkAvailability.INCOMPATIBLE,
            stateExplanation = "Unsupported ABI",
        )
        installedVersions[DataFixtures.packageName] = 40

        // WHEN
        val refreshed = refresh(localStoreAppBuilds = mapOf(rejected.id() to rejected))

        // THEN
        val build = refreshed.storeAppBuildsToWrite.single()
        assertEquals(ApkAvailability.INCOMPATIBLE, build.apkAvailability)
        assertEquals(rejected.stateExplanation, build.stateExplanation)
    }

    private fun refresh(
        establishesBaseline: Boolean = false,
        localStoreAppPackages: Map<String, StoreAppPackageEntity?> = emptyMap(),
        localStoreAppBuilds: Map<StoreAppBuildId, StoreAppBuildEntity> = emptyMap(),
    ) = DataFixtures.remoteStoreApps().refreshWith(
        accountId = TestFixtures.accountId,
        localStoreAppsBeforeRefresh = ExistingStoreApps(localStoreAppPackages, localStoreAppBuilds),
        establishesBaseline = establishesBaseline,
        localInstalledVersion = installedVersions::get,
        refreshedAtEpochMillis = NOW,
    )

    private companion object {
        const val NOW = 1_000L
    }
}
