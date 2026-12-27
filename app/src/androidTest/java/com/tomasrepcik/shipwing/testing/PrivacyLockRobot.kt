package com.tomasrepcik.shipwing.testing

import androidx.compose.ui.test.junit4.ComposeTestRule
import com.tomasrepcik.shipwing.R

internal class PrivacyLockRobot(compose: ComposeTestRule) : ScreenRobot(compose) {
    fun assertLocked() = assertVisible(text(R.string.privacy_locked))
    fun unlock() = tap(text(R.string.action_unlock))
}
