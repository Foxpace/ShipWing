package com.tomasrepcik.shipwing.testing

import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.platform.app.InstrumentationRegistry

internal class ExternalAppRobot {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    fun assertLaunches(packageName: String, expectedText: String) {
        val intent = checkNotNull(context.packageManager.getLaunchIntentForPackage(packageName)) {
            "No launcher activity for $packageName"
        }
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))

        val deadline = SystemClock.elapsedRealtime() + 20_000
        var visibleSince: Long? = null
        var foreground: String? = null
        while (SystemClock.elapsedRealtime() < deadline) {
            val window = instrumentation.uiAutomation.rootInActiveWindow
            foreground = window?.packageName?.toString()
            check(foreground != "com.android.vending") {
                "Google Play opened instead of $packageName. Check the build's installation protection."
            }
            val visible = foreground == packageName &&
                window?.showsLabel(expectedText) == true
            val now = SystemClock.elapsedRealtime()
            visibleSince = if (visible) visibleSince ?: now else null
            if (visibleSince != null && now - visibleSince >= 2_000) return
            SystemClock.sleep(200)
        }
        error("Expected '$expectedText' in $packageName after launch. Foreground package was $foreground.")
    }

    private fun AccessibilityNodeInfo.showsLabel(label: String) = findNode { node ->
        node.isVisibleToUser && (node.text?.toString() == label || node.contentDescription?.toString() == label)
    } != null
}
