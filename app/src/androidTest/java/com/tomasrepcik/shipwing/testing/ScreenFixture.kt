package com.tomasrepcik.shipwing.testing

import android.content.pm.PackageManager
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.tomasrepcik.shipwing.app.ComposeTestActivity
import com.tomasrepcik.shipwing.platform.design.ShipWingTheme
import com.tomasrepcik.shipwing.settings.SettingsScreen
import com.tomasrepcik.shipwing.settings.SettingsUiState
import com.tomasrepcik.shipwing.settings.ShipWingSettings
import com.tomasrepcik.shipwing.storeapps.browse.ApplicationsScreen
import com.tomasrepcik.shipwing.storeapps.browse.ApplicationsUiState
import com.tomasrepcik.shipwing.storeapps.details.ApplicationDetailsScreen
import com.tomasrepcik.shipwing.storeapps.details.ApplicationDetailsUiState
import org.junit.Assume.assumeFalse
import org.junit.rules.TestRule

internal class ScreenFixture(
    private val compose: ComposeContentTestRule = createAndroidComposeRule<ComposeTestActivity>(),
) : TestRule by compose {
    val screens = ShipWingScreens(compose)
    val screenshots = ScreenshotRobot(compose)

    fun render(darkTheme: Boolean? = null, content: @Composable () -> Unit) {
        compose.setContent {
            ShipWingTheme(darkTheme = darkTheme ?: isSystemInDarkTheme(), content = content)
        }
    }

    fun showApplications(
        state: ApplicationsUiState = ApplicationsUiState(isLoading = false),
        darkTheme: Boolean? = null,
    ): ApplicationsScenarioState {
        val scenario = ApplicationsScenarioState(state)
        render(darkTheme) { ApplicationsScreen(scenario.uiState, scenario::onAction) }
        return scenario
    }

    fun showSettings(settings: ShipWingSettings = ShipWingSettings(), darkTheme: Boolean? = null) {
        render(darkTheme) {
            SettingsScreen(SettingsUiState(isLoading = false, settings = settings), {})
        }
    }

    fun showDetails(state: ApplicationDetailsUiState, darkTheme: Boolean? = null) {
        render(darkTheme) { ApplicationDetailsScreen(state) {} }
    }

    fun requirePhoneLayout() {
        val device = InstrumentationRegistry.getInstrumentation().targetContext.packageManager
        assumeFalse(device.hasSystemFeature(PackageManager.FEATURE_WATCH))
    }

    fun <T> onIdle(action: () -> T) = compose.runOnIdle(action)
}
