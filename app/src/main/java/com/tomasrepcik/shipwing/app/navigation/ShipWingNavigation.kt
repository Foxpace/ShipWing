package com.tomasrepcik.shipwing.app.navigation

import android.net.Uri
import com.tomasrepcik.shipwing.diagnostics.DiagnosticsRoute
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.navArgument
import com.tomasrepcik.shipwing.introduction.IntroductionRoute
import com.tomasrepcik.shipwing.introduction.REPLAY_INTRODUCTION
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.accounts.manage.AccountsRoute
import com.tomasrepcik.shipwing.accounts.onboarding.OnboardingRoute
import com.tomasrepcik.shipwing.storeapps.browse.ApplicationsRoute
import com.tomasrepcik.shipwing.storeapps.details.ApplicationDetailsRoute
import com.tomasrepcik.shipwing.settings.SettingsRoute
import com.tomasrepcik.shipwing.settings.SettingsEffect

@Composable
fun ShipWingNavigation(
    onRestart: () -> Unit,
    showIntroduction: Boolean,
    notificationTarget: BuildNavigationTarget? = null,
    onNotificationHandled: () -> Unit = {},
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(notificationTarget) {
        notificationTarget ?: return@LaunchedEffect
        val app = StoreAppPackageId(notificationTarget.accountId, notificationTarget.packageName)
        navController.navigate(app.createDetailsRoute()) { launchSingleTop = true }
        onNotificationHandled()
    }
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = APPLICATIONS,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding)
                .fillMaxWidth().wrapContentWidth().widthIn(max = 720.dp),
        ) {
            composable(APPLICATIONS) {
                if (showIntroduction) {
                    IntroductionRoute()
                    return@composable
                }
                ApplicationsRoute(
                    onIntroduction = { navController.navigate(INTRODUCTION) },
                    snackbarHostState = snackbarHostState,
                    onAddAccount = { navController.navigate(ONBOARDING) },
                    onSettings = { navController.navigate(SETTINGS) },
                    onApplicationSelected = { storeAppPackageId ->
                        navController.navigate(storeAppPackageId.createDetailsRoute())
                    },
                )
            }
            composable(
                INTRODUCTION,
                arguments = listOf(navArgument(REPLAY_INTRODUCTION) { defaultValue = true }),
            ) {
                IntroductionRoute(onClose = { navController.popBackStack() })
            }
            composable(ACCOUNTS) {
                AccountsRoute(
                    snackbarHostState = snackbarHostState,
                    onBack = { navController.popBackStack() },
                    onAddAccount = { navController.navigate(ONBOARDING) },
                )
            }
            composable(SETTINGS) {
                SettingsRoute(
                    snackbarHostState = snackbarHostState,
                    onRestart = onRestart,
                    onNavigate = { destination ->
                        when (destination) {
                            SettingsEffect.NavigateBack -> navController.popBackStack()
                            SettingsEffect.NavigateToAccounts -> navController.navigate(ACCOUNTS)
                            SettingsEffect.NavigateToIntroduction -> navController.navigate(INTRODUCTION)
                            SettingsEffect.NavigateToDiagnostics -> navController.navigate("diagnostics")
                        }
                    },
                )
            }
            composable("diagnostics") { DiagnosticsRoute { navController.popBackStack() } }
            composable(ONBOARDING) {
                OnboardingRoute(onAccountConnected = { navController.returnToApps() }, onBack = {
                    navController.popBackStack()
                })
            }
            composable(DETAILS_ROUTE) {
                ApplicationDetailsRoute(
                    onBack = { navController.popBackStack() },
                )
            }

        }
    }
}

private fun StoreAppPackageId.createDetailsRoute(): String =
    "details/${Uri.encode(accountId.value)}/${Uri.encode(packageName)}"


private const val INTRODUCTION = "introduction"
private const val APPLICATIONS = "applications"
private const val ACCOUNTS = "accounts"
private const val SETTINGS = "settings"
private const val ONBOARDING = "onboarding"
private const val DETAILS_ROUTE = "details/{accountId}/{packageName}"

internal fun NavHostController.returnToApps() {
    navigate(APPLICATIONS) {
        popUpTo(graph.findStartDestination().id)
        launchSingleTop = true
    }
}
