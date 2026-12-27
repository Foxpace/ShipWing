package com.tomasrepcik.shipwing.testing

import androidx.compose.ui.test.junit4.ComposeTestRule
import com.tomasrepcik.shipwing.R

internal class DiagnosticsRobot(compose: ComposeTestRule) : ScreenRobot(compose) {
    fun assertOpen() = assertVisible(text(R.string.diagnostics_title))
    fun assertEmpty() = assertVisible(text(R.string.diagnostics_empty))
    fun assertAccessDenied() = assertVisible(text(R.string.diagnostics_access_denied))
}
