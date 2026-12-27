package com.tomasrepcik.shipwing.testing

import androidx.compose.ui.test.junit4.ComposeTestRule
import com.tomasrepcik.shipwing.R

internal class OnboardingRobot(compose: ComposeTestRule) : ScreenRobot(compose) {
    fun assertConnectionOptions() {
        assertVisible(text(R.string.onboarding_play_access))
        assertVisible(text(R.string.action_continue_with_google))
        assertVisible(text(R.string.onboarding_service_account))
    }

    fun connectGoogleAccount() = tap(text(R.string.action_continue_with_google))
}
