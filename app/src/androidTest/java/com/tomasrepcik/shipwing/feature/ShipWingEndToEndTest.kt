package com.tomasrepcik.shipwing.feature

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.tomasrepcik.shipwing.debug.ComposeTestActivity
import com.tomasrepcik.shipwing.test.AndroidTestFixtures
import com.tomasrepcik.shipwing.test.ApplicationsScenario
import com.tomasrepcik.shipwing.test.ApplicationsScenarioState
import com.tomasrepcik.shipwing.test.DownloadsScenario
import com.tomasrepcik.shipwing.test.DownloadsScenarioState
import com.tomasrepcik.shipwing.test.robot.ApplicationsRobot
import com.tomasrepcik.shipwing.test.robot.DownloadsRobot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class ShipWingEndToEndTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComposeTestActivity>()

    private val applicationsRobot by lazy { ApplicationsRobot(compose) }
    private val downloadsRobot by lazy { DownloadsRobot(compose) }

    @Test
    fun `Given a populated catalog when a user searches and opens a result then the selected identity is emitted`() {
        // GIVEN
        val state = ApplicationsScenarioState(
            applications = listOf(
                AndroidTestFixtures.application("Example", "com.example.app"),
                AndroidTestFixtures.application("Other", "dev.other.app"),
            ),
        )
        compose.setContent { ApplicationsScenario(state) }

        // WHEN
        applicationsRobot
            .assertTopBarActionsVisible()
            .searchFor("example")
            .assertApplicationVisible("Example")
            .assertApplicationHidden("Other")
            .openApplication("Example")

        // THEN
        compose.runOnIdle { assertEquals(AndroidTestFixtures.identity(), state.selected) }
    }

    @Test
    fun `Given a downloaded downgrade when a user confirms installation then the reusable robot completes the flow`() {
        // GIVEN
        val state = DownloadsScenarioState()
        compose.setContent { DownloadsScenario(state) }

        // WHEN
        downloadsRobot
            .installDownloadedBuild()
            .assertDowngradeWarningVisible()
            .confirmDowngrade()
            .assertDowngradeWarningHidden()

        // THEN
        compose.runOnIdle {
            assertNull(state.pendingId)
            assertEquals(1, state.confirmations)
        }
    }
}
