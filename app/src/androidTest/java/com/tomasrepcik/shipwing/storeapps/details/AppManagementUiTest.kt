package com.tomasrepcik.shipwing.storeapps.details

import androidx.compose.runtime.mutableStateOf
import com.tomasrepcik.shipwing.storeapps.BuildState
import com.tomasrepcik.shipwing.storeapps.browse.ApplicationsAction
import com.tomasrepcik.shipwing.testing.AndroidTestFixtures
import com.tomasrepcik.shipwing.testing.ScreenFixture
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

internal class AppManagementUiTest {
    @get:Rule val ui = ScreenFixture()
    private val details = ui.screens.details
    private val apps = ui.screens.apps

    @Test
    fun givenAnInstalledAppWhenBrowsingThenOnlyItsReleaseAndBuildIdentifyTheUpdate() {
        // GIVEN
        val app = AndroidTestFixtures.storeAppPackage().copy(installedVersionCode = 168, latestVersionCode = 36010160)
        val build = AndroidTestFixtures.storeAppBuild(app).copy(track = "wear:production")
        val target = app.copy(latestBuild = build)

        // WHEN
        ui.showApplications(AndroidTestFixtures.applications(target))

        // THEN
        apps.assertReleaseVisible(target)
        apps.assertPackageHidden(target)

        // WHEN
        apps.searchFor(target.storeAppPackageId.packageName)

        // THEN
        apps.assertPackageVisible(target)
    }

    @Test
    fun givenNoInstalledVersionNameWhenOpeningDetailsThenOnlyTheInstalledNumberAppears() {
        // GIVEN
        val app = AndroidTestFixtures.storeAppPackage().copy(installedVersionCode = 40)
        val latest = AndroidTestFixtures.storeAppBuild(app)

        // WHEN
        ui.showDetails(AndroidTestFixtures.savedBuild(latest, app))

        // THEN
        details.assertInstalledNumberOnly(40)
    }

    @Test
    fun givenAnInstalledAppWithManyBuildsWhenTappingUninstallWithoutScrollingThenConfirmationIsRequested() {
        // GIVEN
        val app = AndroidTestFixtures.storeAppPackage().copy(installedVersionCode = 40)
        val latest = AndroidTestFixtures.storeAppBuild(app)
        val builds = List(20) { latest.copy(versionCode = latest.versionCode - it) }
        val state = AndroidTestFixtures.savedBuild(latest, app, builds = builds)
        var action: ApplicationDetailsAction? = null
        ui.render { ApplicationDetailsScreen(state) { action = it } }

        // WHEN
        details.requestUninstall()

        // THEN
        ui.onIdle { assertEquals(ApplicationDetailsAction.UninstallClicked, action) }
    }

    @Test
    fun givenALongAppNameWhenOpeningDetailsThenTheTitleStaysOnOneLine() {
        // GIVEN
        val name = "Aurora Notes — Workspace and Notebook ".repeat(5).trim()
        val app = AndroidTestFixtures.storeAppPackage(name)
        val build = AndroidTestFixtures.storeAppBuild(app)

        // WHEN
        ui.showDetails(AndroidTestFixtures.savedBuild(build, app))

        // THEN
        details.assertSingleLineTitle(name)
    }

    @Test
    fun givenAGapAfterBuild136WhenCheckingEarlierNumbersThenTheNextRangeIsRequested() {
        // GIVEN
        val build = AndroidTestFixtures.storeAppBuild().copy(versionCode = 136)
        val range = EarlierBuilds.start(build.id, automatic = true).nextRange()
        val state = AndroidTestFixtures.savedBuild(build).copy(earlier = range)
        var action: ApplicationDetailsAction? = null
        ui.render { ApplicationDetailsScreen(state) { action = it } }

        // WHEN
        details.checkEarlierBuilds(81, 130)

        // THEN
        ui.onIdle { assertEquals(ApplicationDetailsAction.CheckEarlierBuilds, action) }
    }

    @Test
    fun givenDistinctWearAndPhoneBuildsWhenOpeningDetailsThenTheLikelyLaneIsAnEstimate() {
        // GIVEN
        val latest = AndroidTestFixtures.storeAppBuild().copy(versionCode = 236)
        val watch = latest.copy(track = "wear:qa", versionCode = 36010160)
        val earlier = latest.copy(track = "manual", lifecycleStatus = "available", versionCode = 230, releaseName = "")
        val saved = AndroidTestFixtures.savedBuild(latest)
        val history = saved.history.copy(
            builds = listOf(latest, watch, earlier),
            withoutLane = listOf(earlier),
            downloadedBuilds = emptySet(),
        )

        // WHEN
        ui.showDetails(saved.copy(history = history))

        // THEN
        details.assertLikelyLane(latest.track)
    }

    @Test
    fun givenABuildWithoutALaneWhenInstallingThenTheBuildGoesDirectlyToInstallation() {
        // GIVEN
        val app = AndroidTestFixtures.storeAppPackage()
        val latest = AndroidTestFixtures.storeAppBuild(app)
        val earlier = latest.copy(versionCode = 37, track = "manual", lifecycleStatus = "available", releaseName = "")
        val saved = AndroidTestFixtures.savedBuild(latest, app)
        val history = saved.history.copy(withoutLane = listOf(earlier), downloadedBuilds = emptySet())
        var action: ApplicationDetailsAction? = null
        ui.render { ApplicationDetailsScreen(saved.copy(history = history)) { action = it } }
        details.assertUnknownLane()

        // WHEN
        details.installOlderBuild()

        // THEN
        ui.onIdle { assertEquals(ApplicationDetailsAction.InstallClicked(earlier), action) }
    }

    @Test
    fun givenARetiredBuildWhenOpeningDetailsThenItsStatusIsVisible() {
        // GIVEN
        val retired = AndroidTestFixtures.storeAppBuild().copy(lifecycleStatus = "unlisted")
        val saved = AndroidTestFixtures.savedBuild(retired)

        // WHEN
        ui.showDetails(saved.copy(history = saved.history.copy(latestBuild = null)))

        // THEN
        details.assertUnlisted()
    }

    @Test
    fun givenAnIncompatibleBuildWhenOpeningDetailsThenTheSigningProblemIsExplained() {
        // GIVEN
        val build = AndroidTestFixtures.storeAppBuild().copy(
            buildState = BuildState.INCOMPATIBLE,
            compatibilityExplanation = "INSTALLED_CERTIFICATE",
        )

        // WHEN
        ui.showDetails(AndroidTestFixtures.savedBuild(build))

        // THEN
        details.assertIncompatibleCertificate()
    }

    @Test
    fun givenASavedBuildWhenRemovalIsClickedThenItRequestsRemovalAndDisablesDuringInstallation() {
        // GIVEN
        val build = AndroidTestFixtures.storeAppBuild()
        val state = mutableStateOf(AndroidTestFixtures.savedBuild(build))
        var action: ApplicationDetailsAction? = null
        ui.render { ApplicationDetailsScreen(state.value) { action = it } }

        // WHEN
        details.removeDownload()

        // THEN
        ui.onIdle {
            assertEquals(ApplicationDetailsAction.RemoveDownload(build.id), action)
            state.value = state.value.copy(installation = AndroidTestFixtures.installing(build))
        }
        details.assertRemovalDisabled()
    }

    @Test
    fun givenAnAppWhenItsActionIsClickedThenInstallationDoesNotOpenDetails() {
        // GIVEN
        val app = AndroidTestFixtures.availableApp()
        val scenario = ui.showApplications(AndroidTestFixtures.applications(app))

        // WHEN
        apps.install(app)

        // THEN
        val install = ApplicationsAction.InstallClicked(checkNotNull(app.latestBuild))
        ui.onIdle { assertEquals(install, scenario.actions.single()) }

        // WHEN
        apps.openDetails(app)

        // THEN
        val open = ApplicationsAction.ApplicationClicked(app.storeAppPackageId)
        ui.onIdle { assertEquals(listOf(install, open), scenario.actions) }
    }

    @Test
    fun givenAnInstallationInProgressWhenRenderedThenItsActionIsDisabled() {
        // GIVEN
        val app = AndroidTestFixtures.availableApp()
        val installing = AndroidTestFixtures.installing(checkNotNull(app.latestBuild))
        val state = AndroidTestFixtures.applications(app).copy(
            installations = mapOf(app.storeAppPackageId to installing),
        )

        // WHEN
        ui.showApplications(state)

        // THEN
        apps.assertInstallInProgress(app)
    }

    @Test
    fun givenBuildSearchWhenRenderedThenTheNumberFieldIsInADismissibleDialog() {
        // GIVEN
        var action: ApplicationDetailsAction? = null
        val state = ApplicationDetailsUiState(isLoading = false, showBuildSearch = true)

        // WHEN
        ui.render { ApplicationDetailsScreen(state) { action = it } }

        // THEN
        details.assertBuildSearchOpen()

        // WHEN
        details.closeBuildSearch()

        // THEN
        ui.onIdle { assertEquals(ApplicationDetailsAction.CloseBuildSearch, action) }
    }
}
