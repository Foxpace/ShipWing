package com.tomasrepcik.shipwing.testing

import org.junit.Rule
import org.junit.Test

internal class ScreenNavigationTest {
    @get:Rule val screens = ShipWingScreens()

    @Test
    fun givenTheOverviewWhenAddingAnAccountThroughSettingsThenBothConnectionMethodsAreVisible() {
        // GIVEN
        screens.open {
            // WHEN
            apps.openSettings()
            settings.openAccounts()
            accounts.addAccount()

            // THEN
            onboarding.assertConnectionOptions()
            onboarding.goBack()
            accounts.assertEmpty()
        }
    }

    @Test
    fun givenSettingsWhenClosingTheIntroductionThenSettingsRemainOpen() {
        // GIVEN
        screens.open {
            apps.openSettings()

            // WHEN
            settings.openIntroduction()
            introduction.assertPlayAccess()
            introduction.close()

            // THEN
            settings.assertOpen()
        }
    }

    @Test
    fun givenTheOverviewWhenOpeningLocalDiagnosticsThenBackReturnsToSettings() {
        // GIVEN
        screens.open {
            // WHEN
            apps.openSettings()
            settings.openDiagnostics()

            // THEN
            diagnostics.assertOpen()
            diagnostics.goBack()
            settings.openAccounts()
            accounts.assertEmpty()
        }
    }
}
