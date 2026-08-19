package com.tomasrepcik.shipwing.feature.downloads

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.debug.ComposeTestActivity
import com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.DownloadsScreen
import com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.DownloadsUiState
import com.tomasrepcik.shipwing.test.robot.DownloadsRobot
import org.junit.Rule
import org.junit.Test

class DownloadsScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComposeTestActivity>()

    private val robot by lazy { DownloadsRobot(compose) }

    @Test
    fun givenAPendingDowngradeWhenRenderedThenTheRobotFindsTheDestructiveWarning() {
        // GIVEN
        compose.setContent {
            ShipWingTheme {
                DownloadsScreen(
                    state = DownloadsUiState(isLoading = false, pendingDowngradeId = "download"),
                    onAction = {},
                )
            }
        }

        // WHEN
        robot.assertDowngradeWarningVisible()

        // THEN
        // Assertions are encapsulated by the reusable robot.
    }
}
