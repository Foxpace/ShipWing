package com.tomasrepcik.shipwing.testing

import android.app.UiAutomation
import android.graphics.Rect
import android.os.SystemClock
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo

internal fun confirmLocalFixture(automation: UiAutomation) {
    val window = automation.rootInActiveWindow ?: return
    if (window.packageName != "com.android.vending" || window.findText(FIXTURE_NAME) == null) return
    // The inert local fixture is unknown to Play Protect. Keep this test offline.
    val declineUpload = window.findText("Don’t send") ?: window.findText("Don't send")
    if (declineUpload != null) {
        val button = if (declineUpload.isClickable) declineUpload else declineUpload.parent
        button?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        return
    }
    window.findText("More details")?.parent?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    window.findText("Install without scanning")?.let { text ->
        val bounds = Rect()
        text.getBoundsInScreen(bounds)
        val now = SystemClock.uptimeMillis()
        val x = bounds.centerX().toFloat()
        val y = (bounds.bottom - 12).toFloat()
        automation.injectInputEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0), true)
        automation.injectInputEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_UP, x, y, 0), true)
    }
}

private fun AccessibilityNodeInfo.findText(label: String) = findNode { it.text?.contains(label) == true }
