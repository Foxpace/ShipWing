package com.tomasrepcik.shipwing.testing

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import com.tomasrepcik.shipwing.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

internal class ApplicationDetailsRobot(compose: ComposeTestRule) : ScreenRobot(compose) {
    fun assertSingleLineTitle(name: String) {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNode(hasText(name)).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { getLayout ->
            assertTrue(getLayout(layouts))
        }
        val title = layouts.single()
        assertEquals(1, title.lineCount)
        assertTrue(title.isLineEllipsized(0))
    }

    fun assertInstalled(versionCode: Long) {
        await(text(R.string.app_find_build))
        val label = context.getString(R.string.app_installed_build, versionCode)
        assertVisible(hasText(label) or hasText("$label · ", substring = true))
    }

    fun assertInstalledVersion(versionCode: Long, name: String) {
        assertVisible(hasText(context.getString(R.string.app_installed_build_version, versionCode, name)))
    }

    fun assertInstalledNumberOnly(versionCode: Long) {
        assertVisible(hasText(context.getString(R.string.app_installed_build, versionCode)))
    }

    fun requestUninstall() {
        assertVisible(text(R.string.app_uninstall))
        tap(text(R.string.app_uninstall))
    }

    fun assertIncompatibleCertificate() = assertVisible(text(R.string.build_issue_installed_certificate))
    fun assertSaved() = assertVisible(text(R.string.saved_on_device))
    fun removeDownload() = scrollAndTap(text(R.string.app_remove_download))
    fun assertRemovalDisabled() = compose.onNode(text(R.string.app_remove_download)).assertIsNotEnabled()
    fun assertBuildSearchOpen() = assertVisible(text(R.string.app_find_build_number))
    fun assertUnlisted() = assertVisible(text(R.string.build_unlisted))
    fun assertLikelyLane(track: String) = assertVisible(hasText(context.getString(R.string.build_lane_likely, track)))
    fun assertUnknownLane() = assertVisible(text(R.string.build_lane_unknown))
    fun checkEarlierBuilds(first: Long, last: Long) =
        scrollAndTap(hasText(context.getString(R.string.check_earlier_builds, first, last)))
    fun closeBuildSearch() = tap(text(R.string.action_close))
    fun installOlderBuild() = tap(icon(R.string.install_older_short))

    fun confirmDowngrade() {
        assertVisible(text(R.string.downloads_downgrade_message))
        tap(text(R.string.downloads_uninstall_and_install))
    }
}
