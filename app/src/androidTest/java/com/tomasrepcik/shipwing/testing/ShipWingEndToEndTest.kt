package com.tomasrepcik.shipwing.testing

import com.tomasrepcik.shipwing.storeapps.browse.ApplicationsAction
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

internal class ShipWingEndToEndTest {
    @get:Rule val ui = ScreenFixture()
    private val apps = ui.screens.apps

    @Test
    fun givenStoreAppsWhenAUserSearchesAndOpensAResultThenTheSelectedPackageIdIsEmitted() {
        // GIVEN
        val target = AndroidTestFixtures.storeAppPackage()
        val other = AndroidTestFixtures.storeAppPackage("Other", "dev.other.app")
        val scenario = ui.showApplications(AndroidTestFixtures.applications(target, other))

        // WHEN
        apps.assertTopBarActionsVisible()
        apps.searchFor("example")
        apps.assertApplicationVisible(target.displayName)
        apps.assertApplicationHidden(other.displayName)
        apps.openDetails(target)

        // THEN
        val expected = ApplicationsAction.ApplicationClicked(target.storeAppPackageId)
        ui.onIdle { assertEquals(expected, scenario.actions.last()) }
    }

    @Test
    fun givenAnUnmatchedQueryWhenSearchIsClearedThenAllAppsReturn() {
        // GIVEN
        val app = AndroidTestFixtures.storeAppPackage()
        val scenario = ui.showApplications(AndroidTestFixtures.applications(app))
        apps.searchFor("missing")
        apps.assertApplicationHidden(app.displayName)

        // WHEN
        apps.clearSearch()

        // THEN
        apps.assertApplicationVisible(app.displayName)
        ui.onIdle { assertEquals("", scenario.uiState.query) }
    }
}
