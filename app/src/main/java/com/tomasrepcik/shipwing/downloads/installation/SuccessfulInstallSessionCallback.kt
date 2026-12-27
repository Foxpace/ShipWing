package com.tomasrepcik.shipwing.downloads.installation

import android.content.pm.PackageInstaller

/** Completes the exact session even when its result broadcast is not delivered. */
internal class SuccessfulInstallSessionCallback(
    private val expectedSessionId: Int,
    private val onInstalled: () -> Unit,
) : PackageInstaller.SessionCallback() {
    override fun onFinished(sessionId: Int, success: Boolean) {
        // Failure details and cancellation classification still come from the result broadcast.
        if (sessionId == expectedSessionId && success) onInstalled()
    }

    override fun onCreated(sessionId: Int) = Unit
    override fun onBadgingChanged(sessionId: Int) = Unit
    override fun onActiveChanged(sessionId: Int, active: Boolean) = Unit
    override fun onProgressChanged(sessionId: Int, progress: Float) = Unit
}
