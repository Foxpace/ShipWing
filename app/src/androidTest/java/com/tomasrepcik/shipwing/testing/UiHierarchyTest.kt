package com.tomasrepcik.shipwing.testing

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.tomasrepcik.shipwing.platform.design.ShipWingTheme
import com.tomasrepcik.shipwing.storeapps.browse.ApplicationsAction
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

internal class UiHierarchyTest {
    @get:Rule val ui = ScreenFixture()
    private val apps = ui.screens.apps

    @Test
    fun givenTheSettingsScreenWhenRenderedThenScreenSectionAndItemLevelsAreDistinct() {
        // GIVEN
        val settings = ui.screens.settings

        // WHEN
        ui.showSettings()

        // THEN
        settings.assertSectionHierarchy()
    }

    @Test
    fun givenNoAccountWhenAddAccountIsClickedThenOnboardingIsRequested() {
        // GIVEN
        val scenario = ui.showApplications()

        // WHEN
        apps.addAccount()

        // THEN
        ui.onIdle { assertEquals(ApplicationsAction.AddAccountClicked, scenario.actions.single()) }
        apps.assertTopBarActionsVisible()
        apps.assertNoAccountShortcut()
    }

    @Test
    fun givenTheApplicationsScreenWhenPulledDownThenRefreshIsRequested() {
        // GIVEN
        ui.requirePhoneLayout()
        val scenario = ui.showApplications()

        // WHEN
        apps.pullToRefresh()

        // THEN
        ui.onIdle { assertEquals(ApplicationsAction.RefreshClicked, scenario.actions.single()) }
    }

    @Test
    fun givenNoApplicationsWhenRenderedThenTheEmptyStateFillsTheRefreshArea() {
        // GIVEN
        ui.requirePhoneLayout()

        // WHEN
        ui.showApplications()

        // THEN
        apps.assertEmptyStateFillsList()
    }

    @Test
    fun givenLightAndDarkThemesWhenRenderedTogetherThenLightHasGreaterSurfaceLuminance() {
        // GIVEN
        val themes = listOf(false, true)

        // WHEN
        ui.render {
            Row(Modifier.fillMaxSize()) {
                themes.forEach { dark ->
                    ShipWingTheme(darkTheme = dark) {
                        Surface(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            color = MaterialTheme.colorScheme.background,
                        ) {}
                    }
                }
            }
        }

        // THEN
        ui.screenshots.assertLeftSurfaceIsLighter()
    }

    @Test
    fun givenAConnectedAccountWithNoAppsWhenRefreshIsClickedThenShipWingRequestsPlayDiscovery() {
        // GIVEN
        val scenario = ui.showApplications(AndroidTestFixtures.connectedApps())

        // WHEN
        apps.refreshEmptyAccount()

        // THEN
        ui.onIdle { assertEquals(ApplicationsAction.RefreshClicked, scenario.actions.single()) }
        apps.assertNoAppsFor(FIXTURE_ACCOUNT)
    }
}
