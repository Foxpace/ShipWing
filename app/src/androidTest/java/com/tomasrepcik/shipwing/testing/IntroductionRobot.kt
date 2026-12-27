package com.tomasrepcik.shipwing.testing

import androidx.compose.ui.test.junit4.ComposeTestRule
import com.tomasrepcik.shipwing.R

internal class IntroductionRobot(compose: ComposeTestRule) : ScreenRobot(compose) {
    fun skipIfShown() {
        val skip = text(R.string.introduction_skip)
        await(skip or icon(R.string.settings_title))
        if (compose.onAllNodes(skip).fetchSemanticsNodes().isNotEmpty()) tap(skip)
    }

    fun assertPlayAccess() = assertVisible(text(R.string.intro_access_tip))
    fun assertIcons() = assertVisible(text(R.string.intro_icons_body))
    fun assertLanes() = assertVisible(text(R.string.intro_lanes_title))
    fun assertDataLossWarning() = assertVisible(text(R.string.intro_older_tip))
    fun next() = tap(text(R.string.introduction_next))
    fun previous() = tap(text(R.string.action_back))
    fun done() = tap(text(R.string.introduction_done))
    fun close() = tap(text(R.string.action_close))
}
