package com.tomasrepcik.shipwing.test.robot

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput

class ApplicationsRobot(private val compose: ComposeContentTestRule) {
    fun searchFor(query: String) = apply {
        compose.onNodeWithText("Search name or package").performTextInput(query)
    }

    fun openApplication(name: String) = apply {
        compose.onNodeWithText(name).performClick()
    }

    fun assertApplicationVisible(name: String) = apply {
        compose.onNodeWithText(name).assertIsDisplayed()
    }

    fun assertApplicationHidden(name: String) = apply {
        compose.onAllNodesWithText(name).assertCountEquals(0)
    }

    fun assertTopBarActionsVisible() = apply {
        compose.onNodeWithContentDescription("Enter package name").assertIsDisplayed()
        compose.onNodeWithContentDescription("Add account").assertIsDisplayed()
    }
}

class DownloadsRobot(private val compose: ComposeContentTestRule) {
    fun installDownloadedBuild() = apply {
        compose.onNodeWithText("Install").performClick()
    }

    fun confirmDowngrade() = apply {
        compose.onNodeWithText("Uninstall and install").performClick()
    }

    fun cancelDowngrade() = apply {
        compose.onNodeWithText("Cancel").performClick()
    }

    fun assertDowngradeWarningVisible() = apply {
        compose.onNodeWithText(
            "Installing this older build requires uninstalling the current app. " +
                "All locally stored app data may be deleted. ShipWing cannot undo this action.",
        ).assertIsDisplayed()
        compose.onNodeWithText("Uninstall and install").assertIsDisplayed()
    }

    fun assertDowngradeWarningHidden() = apply {
        compose.onAllNodesWithText("Uninstall and install").assertCountEquals(0)
    }
}
