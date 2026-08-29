package com.tomasrepcik.shipwing.testing

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.tomasrepcik.shipwing.app.ComposeTestActivity
import com.tomasrepcik.shipwing.testing.AndroidTestFixtures
import com.tomasrepcik.shipwing.testing.ApplicationsScenario
import com.tomasrepcik.shipwing.testing.ApplicationsScenarioState
import com.tomasrepcik.shipwing.testing.DownloadsScenario
import com.tomasrepcik.shipwing.testing.DownloadsScenarioState
import com.tomasrepcik.shipwing.testing.ApplicationsRobot
import com.tomasrepcik.shipwing.testing.DownloadsRobot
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
