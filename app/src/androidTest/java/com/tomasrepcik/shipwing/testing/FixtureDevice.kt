package com.tomasrepcik.shipwing.testing

import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry

/** Only the bundled, inert app is installed or removed by these test setup commands. */
internal class FixtureDevice : AutoCloseable {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val automation get() = instrumentation.uiAutomation

    fun prepare(allowInstalls: Boolean = true) {
        shell("pm uninstall $FIXTURE_PACKAGE")
        if (allowInstalls) {
            val shipWing = instrumentation.targetContext.packageName
            shell("appops set $shipWing REQUEST_INSTALL_PACKAGES allow")
        }
        automation.setOnAccessibilityEventListener { confirmLocalFixture(automation) }
    }

    override fun close() {
        automation.setOnAccessibilityEventListener(null)
        shell("pm uninstall $FIXTURE_PACKAGE")
    }

    private fun shell(command: String) {
        val output = automation.executeShellCommand(command)
        ParcelFileDescriptor.AutoCloseInputStream(output).use { stream ->
            val buffer = ByteArray(1024)
            while (stream.read(buffer) >= 0) {
                // Wait for the shell command to finish.
            }
        }
    }
}
