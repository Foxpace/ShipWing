package com.tomasrepcik.shipwing.testing

import org.junit.Rule
import org.junit.Test

internal class ReadmeScreenshotTest {
    @get:Rule val ui = ScreenFixture()

    @Test
    fun givenApplicationFixturesWhenCapturedThenTheLightReadmeImageIsWritten() {
        // GIVEN
        val apps = ReadmeFixtures.applications

        // WHEN
        ui.showApplications(apps, darkTheme = false)

        // THEN
        ui.screens.apps.assertTopBarActionsVisible()
        ui.screenshots.saveForReadme("applications-light.png")
    }

    @Test
    fun givenAReleaseFixtureWhenCapturedThenTheBuildReadmeImageIsWritten() {
        // GIVEN
        val builds = ReadmeFixtures.savedBuilds()

        // WHEN
        ui.showDetails(builds, darkTheme = false)

        // THEN
        ui.screens.details.assertSaved()
        ui.screenshots.saveForReadme("build-light.png")
    }

    @Test
    fun givenDarkSettingsWhenCapturedThenTheDarkReadmeImageIsWritten() {
        // GIVEN
        val settings = ReadmeFixtures.darkSettings

        // WHEN
        ui.showSettings(settings, darkTheme = true)

        // THEN
        ui.screens.settings.assertOpen()
        ui.screenshots.saveForReadme("settings-dark.png")
    }
}
