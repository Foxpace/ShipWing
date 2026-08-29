package com.tomasrepcik.shipwing.feature.applications.data.repository

import com.tomasrepcik.shipwing.core.model.BuildState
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
}
