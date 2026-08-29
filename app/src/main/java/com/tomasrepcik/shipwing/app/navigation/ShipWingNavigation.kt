package com.tomasrepcik.shipwing.app.navigation

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.BuildNavigationTarget
import com.tomasrepcik.shipwing.core.model.StoreAppBuild
import com.tomasrepcik.shipwing.feature.accounts.presentation.accounts.AccountsRoute
import com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding.OnboardingRoute
import com.tomasrepcik.shipwing.feature.applications.presentation.applications.ApplicationsRoute
import com.tomasrepcik.shipwing.feature.applications.presentation.build.BuildDetailsRoute
import com.tomasrepcik.shipwing.feature.applications.presentation.details.ApplicationDetailsRoute
import com.tomasrepcik.shipwing.feature.downloads.presentation.downloads.DownloadsRoute
import com.tomasrepcik.shipwing.feature.history.presentation.history.HistoryRoute
import com.tomasrepcik.shipwing.feature.settings.presentation.settings.SettingsRoute

@Composable
fun ShipWingNavigation(
    onRestart: () -> Unit,
    notificationTarget: BuildNavigationTarget? = null,
    onNotificationHandled: () -> Unit = {},
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBottomBar = route in MAIN_DESTINATIONS.map(MainDestination::route)
    LaunchedEffect(notificationTarget) {
        notificationTarget ?: return@LaunchedEffect
        navController.navigate(notificationTarget.buildRoute()) { launchSingleTop = true }
        onNotificationHandled()
    }
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) MainNavigationBar(navController, route)
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = APPLICATIONS,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            composable(APPLICATIONS) {
                ApplicationsRoute(
                    snackbarHostState,
                    onApplicationSelected = { storeAppPackageId ->
                        navController.navigate(storeAppPackageId.buildDetailsRoute())
                    },
                )
            }
            composable(DOWNLOADS) { DownloadsRoute(snackbarHostState) }
            composable(HISTORY) { HistoryRoute() }
            composable(ACCOUNTS) {
                AccountsRoute(snackbarHostState) { navController.navigate(ONBOARDING) }
            }
            composable(SETTINGS) {
                SettingsRoute(
                    snackbarHostState = snackbarHostState,
                    onRestart = onRestart,
                )
            }
            composable(ONBOARDING) {
                OnboardingRoute { navController.popBackStack() }
            }
            composable(DETAILS_ROUTE) {
                ApplicationDetailsRoute(
                    onBack = { navController.popBackStack() },
                    onBuildSelected = { build -> navController.navigate(build.buildRoute()) },
                )
            }
            composable(BUILD_ROUTE) {
                BuildDetailsRoute(
                    onBack = { navController.popBackStack() },
                    onDownloads = { navController.navigate(DOWNLOADS) },
                )
            }
        }
    }
}

@Composable
private fun MainNavigationBar(navController: NavHostController, currentRoute: String?) {
    val navigationBarShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    NavigationBar(
        modifier = Modifier.fillMaxWidth()
            .shadow(2.dp, navigationBarShape)
            .clip(navigationBarShape),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        MAIN_DESTINATIONS.forEach { destination ->
            val label = stringResource(destination.labelRes)
            NavigationBarItem(
                selected = currentRoute == destination.route,
                onClick = {
                    navController.navigate(destination.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(destination.icon, contentDescription = label) },
                label = { Text(label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}

private fun StoreAppPackageId.buildDetailsRoute(): String =
    "details/${Uri.encode(accountId.value)}/${Uri.encode(packageName)}"

private fun StoreAppBuild.buildRoute(): String =
    "build/${Uri.encode(storeAppPackageId.accountId.value)}/${Uri.encode(storeAppPackageId.packageName)}/$versionCode"

private fun BuildNavigationTarget.buildRoute(): String =
    "build/${Uri.encode(accountId.value)}/${Uri.encode(packageName)}/$versionCode"

private data class MainDestination(
    val route: String,
    @param:StringRes val labelRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

private const val APPLICATIONS = "applications"
private const val DOWNLOADS = "downloads"
private const val HISTORY = "history"
private const val ACCOUNTS = "accounts"
private const val SETTINGS = "settings"
private const val ONBOARDING = "onboarding"
private const val DETAILS_ROUTE = "details/{accountId}/{packageName}"
private const val BUILD_ROUTE = "build/{accountId}/{packageName}/{versionCode}"

private val MAIN_DESTINATIONS = listOf(
    MainDestination(APPLICATIONS, R.string.nav_apps, Icons.Default.Apps),
    MainDestination(DOWNLOADS, R.string.nav_downloads, Icons.Default.Download),
    MainDestination(HISTORY, R.string.nav_history, Icons.Default.History),
    MainDestination(ACCOUNTS, R.string.nav_accounts, Icons.Default.ManageAccounts),
    MainDestination(SETTINGS, R.string.nav_settings, Icons.Default.Settings),
)
