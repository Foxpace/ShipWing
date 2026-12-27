package com.tomasrepcik.shipwing.downloads.installation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SuccessfulInstallSessionCallbackTest {
    @Test
    fun givenNoResultBroadcastWhenTheExpectedSessionFinishesThenInstallationCompletes() {
        // GIVEN
        var installed = false
        val callback = SuccessfulInstallSessionCallback(42) { installed = true }
        // WHEN
        callback.onFinished(42, true)
        // THEN
        assertTrue(installed)
    }

    @Test
    fun givenAnExistingPackageWhenAnotherSessionFinishesThenInstallationStaysPending() {
        // GIVEN
        var installed = false
        val callback = SuccessfulInstallSessionCallback(42) { installed = true }
        // WHEN
        callback.onFinished(41, true)
        callback.onProgressChanged(42, 1f)
        callback.onFinished(42, false)
        // THEN
        assertFalse(installed)
    }
}
