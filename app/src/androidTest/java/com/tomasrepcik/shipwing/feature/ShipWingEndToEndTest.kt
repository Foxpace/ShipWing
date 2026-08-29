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
    fun givenStoreAppsWhenAUserSearchesAndOpensAResultThenTheSelectedPackageIdIsEmitted() {
        // GIVEN
        val applicationsScenarioState = ApplicationsScenarioState(
            applications = listOf(
                AndroidTestFixtures.storeAppPackage("Example", "com.example.app"),
                AndroidTestFixtures.storeAppPackage("Other", "dev.other.app"),
            ),
        )
        compose.setContent { ApplicationsScenario(applicationsScenarioState) }

        // WHEN
        applicationsRobot
            .assertTopBarActionsVisible()
            .searchFor("example")
            .assertApplicationVisible("Example")
            .assertApplicationHidden("Other")
            .openApplication("Example")

        // THEN
        compose.runOnIdle {
            assertEquals(AndroidTestFixtures.storeAppPackageId(), applicationsScenarioState.selected)
        }
    }

    @Test
    fun givenADownloadedDowngradeWhenAUserConfirmsInstallationThenTheReusableRobotCompletesTheFlow() {
        // GIVEN
        val downloadsScenarioState = DownloadsScenarioState()
        compose.setContent { DownloadsScenario(downloadsScenarioState) }

        // WHEN
        downloadsRobot
            .installDownloadedBuild()
            .assertDowngradeWarningVisible()
            .confirmDowngrade()
            .assertDowngradeWarningHidden()

        // THEN
        compose.runOnIdle {
            assertNull(downloadsScenarioState.pendingId)
            assertEquals(1, downloadsScenarioState.confirmations)
        }
    }
}
