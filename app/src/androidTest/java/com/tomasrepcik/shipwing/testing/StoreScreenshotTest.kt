package com.tomasrepcik.shipwing.testing

import com.tomasrepcik.shipwing.accounts.onboarding.OnboardingScreen
import com.tomasrepcik.shipwing.accounts.onboarding.OnboardingUiState
import org.junit.Rule
import org.junit.Test

internal class StoreScreenshotTest {
    @get:Rule val ui = ScreenFixture()

    @Test
    fun givenNoAccountWhenAddAccountOpensThenCaptureThePlayAccessInstructions() {
        // GIVEN
        val state = OnboardingUiState()

        // WHEN
        ui.render(darkTheme = false) { OnboardingScreen(state, onAction = {}) }

        // THEN
        ui.screens.onboarding.assertConnectionOptions()
        ui.screenshots.saveForReadme("add-account-light.png")
    }
}
