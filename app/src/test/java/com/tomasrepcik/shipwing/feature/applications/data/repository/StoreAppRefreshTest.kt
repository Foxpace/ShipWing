package com.tomasrepcik.shipwing.feature.applications.data.repository

import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.StoreAppBuildId
import com.tomasrepcik.shipwing.feature.applications.data.local.StoreAppBuildEntity
import com.tomasrepcik.shipwing.feature.applications.data.local.StoreAppPackageEntity
import com.tomasrepcik.shipwing.test.DataFixtures
import com.tomasrepcik.shipwing.test.TestFixtures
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
    fun `Given installed and remote versions when build state is derived then their ordering defines the state`() {
        // GIVEN
        val remoteAndInstalledVersions = listOf(
            42L to null,
            42L to 42L,
            43L to 42L,
            41L to 42L,
        )

        // WHEN
        val buildStates = remoteAndInstalledVersions.map { (remoteVersion, installedVersion) ->
            inferBuildState(remoteVersion, installedVersion)
        }

        // THEN
        assertEquals(
            listOf(BuildState.AVAILABLE, BuildState.INSTALLED, BuildState.UPDATE, BuildState.DOWNGRADE),
            buildStates,
        )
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
