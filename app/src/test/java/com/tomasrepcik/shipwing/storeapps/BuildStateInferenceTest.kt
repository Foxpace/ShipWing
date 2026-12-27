package com.tomasrepcik.shipwing.storeapps

import org.junit.Assert.assertEquals
import org.junit.Test

class BuildStateInferenceTest {
    @Test
    fun `Given a complete downloaded APK set when state is inferred then the build is downloaded`() {
        // GIVEN

        // WHEN
        val inferredStoreAppBuildState = inferObservedBuildState(
            BuildState.AVAILABLE,
            42,
            installedVersionCode = 40,
            hasDownloadedApkSet = true,
        )

        // THEN
        assertEquals(BuildState.DOWNLOADED, inferredStoreAppBuildState)
    }

    @Test
    fun `Given a downloaded build is installed when state is inferred then installed takes precedence`() {
        // GIVEN

        // WHEN
        val inferredStoreAppBuildState = inferObservedBuildState(
            BuildState.AVAILABLE,
            42,
            installedVersionCode = 42,
            hasDownloadedApkSet = true,
        )

        // THEN
        assertEquals(BuildState.INSTALLED, inferredStoreAppBuildState)
    }

    @Test
    fun `Given compatibility failed when state is inferred then downloaded data cannot hide the failure`() {
        // GIVEN

        // WHEN
        val inferredStoreAppBuildState = inferObservedBuildState(
            BuildState.INCOMPATIBLE,
            42,
            installedVersionCode = null,
            hasDownloadedApkSet = true,
        )

        // THEN
        assertEquals(BuildState.INCOMPATIBLE, inferredStoreAppBuildState)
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
            inferObservedBuildState(BuildState.AVAILABLE, remoteVersion, installedVersion, hasDownloadedApkSet = false)
        }

        // THEN
        assertEquals(
            listOf(BuildState.AVAILABLE, BuildState.INSTALLED, BuildState.UPDATE, BuildState.DOWNGRADE),
            buildStates,
        )
    }

    @Test
    fun `Given a requested version when comparing with the installed version then the operation matches`() {
        // GIVEN
        val installedVersions = listOf(null, 41L, 42L, 43L)

        // WHEN
        val actions = installedVersions.map { determineInstallationAction(42L, it) }

        // THEN
        assertEquals(
            listOf(
                InstallationAction.INSTALL,
                InstallationAction.UPDATE,
                InstallationAction.REINSTALL,
                InstallationAction.DOWNGRADE,
            ),
            actions,
        )
    }
}
