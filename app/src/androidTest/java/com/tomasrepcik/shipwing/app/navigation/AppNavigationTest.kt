package com.tomasrepcik.shipwing.app.navigation

import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.tomasrepcik.shipwing.accounts.manage.AccountsAction
import com.tomasrepcik.shipwing.accounts.manage.AccountsScreen
import com.tomasrepcik.shipwing.accounts.manage.AccountsUiState
import com.tomasrepcik.shipwing.accounts.onboarding.OnboardingAction
import com.tomasrepcik.shipwing.accounts.onboarding.OnboardingScreen
import com.tomasrepcik.shipwing.accounts.onboarding.OnboardingUiState
import com.tomasrepcik.shipwing.storeapps.browse.ApplicationsScreen
import com.tomasrepcik.shipwing.testing.AndroidTestFixtures
import com.tomasrepcik.shipwing.testing.ScreenFixture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

internal class AppNavigationTest {
    @get:Rule val ui = ScreenFixture()

    @Test
    fun givenAccountOnboardingWhenConnectedThenBackDoesNotReturnToOnboarding() {
        // GIVEN
        val navigation = openAccountsFromDetails()

        // WHEN
        ui.screens.accounts.addAccount()
        ui.screens.onboarding.connectGoogleAccount()

        // THEN
        ui.screens.apps.assertTopBarActionsVisible()
        ui.onIdle {
            assertEquals("applications", navigation.currentDestination?.route)
            assertFalse(navigation.popBackStack())
        }
    }

    private fun openAccountsFromDetails(): NavHostController {
        lateinit var navigation: NavHostController
        ui.render {
            navigation = rememberNavController()
            NavHost(navigation, startDestination = "applications") {
                composable("applications") { ApplicationsScreen(AndroidTestFixtures.applications(), {}) }
                composable("details") {}
                composable("accounts") {
                    AccountsScreen(AccountsUiState(isLoading = false), { action ->
                        if (action == AccountsAction.AddClicked) navigation.navigate("onboarding")
                    })
                }
                composable("onboarding") {
                    // Simulate successful connection without invoking Google during this navigation test.
                    OnboardingScreen(OnboardingUiState(), { action ->
                        if (action == OnboardingAction.ConnectGoogleAccountClicked) navigation.returnToApps()
                    })
                }
            }
        }
        ui.onIdle {
            navigation.navigate("details")
            navigation.navigate("accounts")
        }
        return navigation
    }
}
