package com.tomasrepcik.shipwing.testing

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import org.junit.Assert.assertEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.storeapps.StoreAppPackage

internal class ApplicationsRobot(compose: ComposeTestRule) : ScreenRobot(compose) {
    fun openIntroduction() = tap(text(R.string.introduction_title))
    fun assertWelcome() = assertVisible(text(R.string.action_add_account))
    fun openSettings() = tap(icon(R.string.settings_title))
    fun addAccount() = tap(text(R.string.action_add_account))
    fun clearSearch() = tap(text(R.string.search_clear))

    fun searchFor(query: String) = apply {
        await(hasSetTextAction())
        compose.onNode(hasSetTextAction()).performTextReplacement(query)
    }

    fun find(target: StoreAppPackage) {
        searchFor(target.storeAppPackageId.packageName)
        compose.onNode(hasSetTextAction()).performImeAction()
        refreshArea().performScrollToNode(row(target))
        assertVisible(row(target) and hasText(target.displayName))
    }

    fun install(target: StoreAppPackage) = tapAction(target, R.string.action_install)
    fun update(target: StoreAppPackage) = tapAction(target, R.string.action_update_app)
    fun reinstall(target: StoreAppPackage) = tapAction(target, R.string.app_reinstall)
    fun openDetails(target: StoreAppPackage) = tap(row(target))

    fun assertReleaseVisible(target: StoreAppPackage) {
        val latest = checkNotNull(target.latestBuild)
        val label = context.getString(R.string.release_and_build, latest.releaseName, latest.versionCode)
        assertVisible(row(target) and hasText(label))
    }

    fun assertPackageHidden(target: StoreAppPackage) {
        compose.onNode(row(target) and hasText(target.storeAppPackageId.packageName)).assertDoesNotExist()
    }

    fun assertPackageVisible(target: StoreAppPackage) {
        assertVisible(row(target) and hasText(target.storeAppPackageId.packageName))
    }

    fun assertInstalled(target: StoreAppPackage) = assertStatus(target, R.string.app_installed)
    fun assertCancelled(target: StoreAppPackage) = assertStatus(target, R.string.install_result_cancelled)
    fun assertOffline(target: StoreAppPackage) = assertStatus(target, R.string.error_network)

    private fun assertStatus(target: StoreAppPackage, message: Int) =
        assertVisible(row(target) and text(message), 60_000)

    fun retryAfterCancellation(target: StoreAppPackage) = retryInstall(target, R.string.install_result_cancelled)
    fun retryAfterReconnecting(target: StoreAppPackage) = retryInstall(target, R.string.error_network)

    private fun retryInstall(target: StoreAppPackage, previousMessage: Int) {
        install(target)
        val previous = row(target) and text(previousMessage)
        compose.waitUntil(15_000) {
            compose.onAllNodes(previous).fetchSemanticsNodes(atLeastOneRootRequired = false).isEmpty()
        }
    }

    fun assertPermissionDenied() = assertVisible(text(R.string.install_source_required))

    fun pullToRefresh() {
        refreshArea().performTouchInput { swipeDown(durationMillis = 1_000) }
    }

    fun refreshEmptyAccount() = scrollAndTap(text(R.string.action_refresh_applications))

    fun assertNoAppsFor(label: String) {
        assertVisible(hasText(label))
        assertVisible(text(R.string.applications_empty_message))
        assertVisible(text(R.string.applications_access_steps))
        compose.onNode(text(R.string.applications_search_hint)).assertDoesNotExist()
    }

    fun assertNoAccountShortcut() = compose.onAllNodes(icon(R.string.action_add_account)).assertCountEquals(0)

    fun assertEmptyStateFillsList() {
        val list = refreshArea().fetchSemanticsNode().boundsInRoot
        val empty = compose.onNodeWithTag("applications-empty-state").fetchSemanticsNode().boundsInRoot
        assertEquals(list.top, empty.top, 1f)
        assertEquals(list.bottom, empty.bottom, 1f)
    }

    fun assertInstallInProgress(target: StoreAppPackage) {
        val button = icon(R.string.action_install) and hasAnyAncestor(row(target))
        compose.onNode(button).assertIsNotEnabled()
        compose.onNode(text(R.string.action_install)).assertDoesNotExist()
        val installing = context.getString(R.string.installing_status)
        compose.onNode(hasText(installing, substring = true)).assertDoesNotExist()
    }

    private fun refreshArea() = compose.onNodeWithTag("applications-refresh-content")

    fun assertApplicationVisible(name: String) = apply { assertVisible(hasText(name)) }

    fun assertApplicationHidden(name: String) = apply {
        compose.onAllNodesWithText(name).assertCountEquals(0)
    }

    fun assertTopBarActionsVisible() = apply { assertVisible(icon(R.string.settings_title)) }

    private fun tapAction(target: StoreAppPackage, label: Int) =
        tap(icon(label) and hasAnyAncestor(row(target)) and isEnabled())

    private fun row(target: StoreAppPackage) = with(target.storeAppPackageId) {
        hasTestTag("app:${accountId.value}:$packageName")
    }
}
