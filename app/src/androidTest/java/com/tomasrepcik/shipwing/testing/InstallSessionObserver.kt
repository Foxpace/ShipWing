package com.tomasrepcik.shipwing.testing

import android.content.pm.PackageInstaller
import android.os.Handler
import android.os.Looper
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse

internal class InstallSessionObserver : PackageInstaller.SessionCallback(), AutoCloseable {
    private val installer = InstrumentationRegistry.getInstrumentation().targetContext.packageManager.packageInstaller
    private val previous = sessionIds()
    private val completed = CompletableDeferred<Boolean>()

    init {
        installer.registerSessionCallback(this, Handler(Looper.getMainLooper()))
    }

    suspend fun assertAbandoned() {
        assertFalse(withTimeout(10_000) { completed.await() })
        assertEquals(previous, sessionIds())
    }

    override fun onCreated(sessionId: Int) = Unit
    override fun onBadgingChanged(sessionId: Int) = Unit
    override fun onActiveChanged(sessionId: Int, active: Boolean) = Unit
    override fun onProgressChanged(sessionId: Int, progress: Float) = Unit

    override fun onFinished(sessionId: Int, success: Boolean) {
        if (sessionId !in previous) completed.complete(success)
    }

    override fun close() = installer.unregisterSessionCallback(this)

    private fun sessionIds() = installer.mySessions.map { it.sessionId }.toSet()
}
