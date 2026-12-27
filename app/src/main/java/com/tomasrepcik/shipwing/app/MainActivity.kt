package com.tomasrepcik.shipwing.app

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.app.di.DatabaseInitialization
import com.tomasrepcik.shipwing.app.navigation.BuildNavigationTarget
import com.tomasrepcik.shipwing.app.navigation.ShipWingNavigation
import com.tomasrepcik.shipwing.app.navigation.parseNotificationTarget
import com.tomasrepcik.shipwing.downloads.installation.PackageConfirmationRequests
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.design.ErrorScreen
import com.tomasrepcik.shipwing.platform.design.ShipWingTheme
import com.tomasrepcik.shipwing.platform.security.BiometricAuthenticator
import com.tomasrepcik.shipwing.settings.ThemeMode
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : FragmentActivity() {
    private val databaseInitialization: DatabaseInitialization by inject()
    private val mainViewModel: MainViewModel by viewModel()
    private val biometricAuthenticator by lazy { BiometricAuthenticator(this) }
    private var notificationTarget by mutableStateOf<BuildNavigationTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        configureSplashScreen()
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        notificationTarget = intent.parseNotificationTarget()

        if (databaseInitialization.databaseOrNull() == null) {
            setContent {
                ShipWingTheme {
                    ErrorScreen(
                        error = findDatabaseError(),
                        title = stringResource(R.string.secure_storage_unavailable),
                        actionLabel = stringResource(R.string.action_retry),
                        onActionClick = ::restartApplication,
                    )
                }
            }
            return
        }

        observePackageConfirmations()
        observeWindowSecurity()
        renderApplication()
        mainViewModel.onAction(MainAction.ApplicationCreated)
    }

    private fun configureSplashScreen() {
        installSplashScreen().setKeepOnScreenCondition {
            databaseInitialization.databaseOrNull() != null &&
                !mainViewModel.state.value.isReady && mainViewModel.state.value.error == null
        }
    }

    private fun observeWindowSecurity() {
        lifecycleScope.launch {
            mainViewModel.state.collect { currentMainState ->
                if (currentMainState.protectWindow) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
        }
    }

    private fun renderApplication() {
        setContent {
            val currentMainState by mainViewModel.state.collectAsStateWithLifecycle()
            val useDarkTheme = when (currentMainState.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val startupError = currentMainState.error

            LaunchedEffect(useDarkTheme) {
                val bars = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) {
                    useDarkTheme
                }
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            ShipWingTheme(darkTheme = useDarkTheme) {
                when {
                    startupError != null -> ErrorScreen(
                        error = startupError,
                        title = stringResource(R.string.secure_storage_unavailable),
                        actionLabel = stringResource(R.string.action_retry),
                        onActionClick = ::restartApplication,
                    )
                    currentMainState.isReady && currentMainState.isLocked -> {
                        LaunchedEffect(Unit) {
                            authenticate()
                        }
                        PrivacyLockScreen(::authenticate)
                    }
                    currentMainState.isReady -> ShipWingNavigation(
                        onRestart = {
                            restartApplication()
                        },
                        showIntroduction = currentMainState.showIntroduction,
                        notificationTarget = notificationTarget,
                        onNotificationHandled = {
                            notificationTarget = null
                            intent.removeExtra(BuildNavigationTarget.ACCOUNT_ID_EXTRA)
                            intent.removeExtra(BuildNavigationTarget.PACKAGE_NAME_EXTRA)
                            intent.removeExtra(BuildNavigationTarget.VERSION_CODE_EXTRA)
                        },
                    )
                }
            }
        }
    }

    private fun findDatabaseError(): AppError {
        val databaseInitializationFailure = databaseInitialization.databaseResult as? AppResult.Failure
        return databaseInitializationFailure?.error ?: AppError(
            code = AppErrorCode.STORAGE,
            diagnosticMessage = "Database is unavailable without an initialization failure",
        )
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)

        setIntent(intent)
        notificationTarget = intent.parseNotificationTarget()
    }

    override fun onStart() {
        super.onStart()
        if (databaseInitialization.databaseOrNull() != null) {
            mainViewModel.onAction(MainAction.ApplicationEnteredForeground)
        }
    }

    override fun onStop() {
        if (!isChangingConfigurations && databaseInitialization.databaseOrNull() != null) {
            mainViewModel.onAction(MainAction.ApplicationEnteredBackground)

            if (mainViewModel.state.value.isPrivacyLockEnabled) {
                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }

        super.onStop()
    }

    private fun restartApplication() {
        (application as ShipWingApplication).restartDependencyGraph()
        viewModelStore.clear()
        recreate()
    }

    private fun authenticate() {
        biometricAuthenticator.authenticateToUnlock(
            onSuccess = { mainViewModel.onAction(MainAction.PrivacyAuthenticationSucceeded) },
            onFailure = { error -> mainViewModel.onAction(MainAction.PrivacyAuthenticationFailed(error)) },
        )
    }
}

private fun MainActivity.observePackageConfirmations() {
    val requests: PackageConfirmationRequests by inject()
    lifecycleScope.launch {
        repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            requests.requests.collect { request ->
                if (request.isActive()) {
                    runCatching { startActivity(request.intent) }.onFailure { request.onFailure() }
                }
            }
        }
    }
}
