package com.tomasrepcik.shipwing.testing

import androidx.compose.ui.test.junit4.ComposeTestRule
import com.tomasrepcik.shipwing.R
import org.junit.Assert.assertTrue

internal class SettingsRobot(compose: ComposeTestRule) : ScreenRobot(compose) {
    fun assertOpen() = assertVisible(text(R.string.settings_title))
    fun openIntroduction() = scrollAndTap(text(R.string.introduction_title))
    fun openAccounts() = tap(text(R.string.settings_manage_accounts))
    fun openDiagnostics() = scrollAndTap(text(R.string.diagnostics_title))

    fun assertSectionHierarchy() {
        val title = height(R.string.settings_title)
        val section = height(R.string.settings_privacy)
        val item = height(R.string.settings_privacy_lock)
        assertTrue(title > section)
        assertTrue(section > item)
        compose.onNode(text(R.string.accounts_title)).assertExists()
        compose.onNode(text(R.string.settings_manage_accounts)).assertExists()
        compose.onNode(text(R.string.settings_diagnostics)).assertExists()
        compose.onNode(text(R.string.diagnostics_title)).assertExists()
    }

    private fun height(label: Int) = compose.onNode(text(label))
        .fetchSemanticsNode().boundsInRoot.height
}
