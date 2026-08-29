package com.tomasrepcik.shipwing.app

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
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
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.app.MainViewModel
import com.tomasrepcik.shipwing.app.MainAction
import com.tomasrepcik.shipwing.app.PrivacyLockScreen
import com.tomasrepcik.shipwing.app.ShipWingApplication
import com.tomasrepcik.shipwing.app.di.DatabaseInitialization
import com.tomasrepcik.shipwing.app.navigation.ShipWingNavigation
import com.tomasrepcik.shipwing.app.navigation.parseNotificationTarget
import com.tomasrepcik.shipwing.platform.AppDiagnostics
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.design.ErrorScreen
import com.tomasrepcik.shipwing.platform.design.ShipWingTheme
import com.tomasrepcik.shipwing.app.navigation.BuildNavigationTarget
import com.tomasrepcik.shipwing.settings.ThemeMode
import com.tomasrepcik.shipwing.platform.security.BiometricAuthenticator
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
        readNotificationTarget(intent)

        observeWindowSecurity()
        renderApplication()
        initializePrivacySession()
    }

    private fun configureSplashScreen() {
        installSplashScreen().setKeepOnScreenCondition {
            databaseInitialization.databaseOrNull() != null && !mainViewModel.state.value.isReady
        }
    }

    private fun readNotificationTarget(intent: Intent) {
        notificationTarget = intent.parseNotificationTarget()
    }

    private fun observeWindowSecurity() {
        lifecycleScope.launch {
            mainViewModel.state.collect { currentMainState ->
                val shouldProtectWindow = databaseInitialization.databaseOrNull() == null ||
                    !currentMainState.isReady ||
                    currentMainState.error != null ||
                    currentMainState.isLocked

                if (shouldProtectWindow) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
        }
    }

    private fun renderApplication() {
        val shipWingApplication = application as ShipWingApplication
        setContent {
            val currentMainState by mainViewModel.state.collectAsStateWithLifecycle()
            val useDarkTheme = when (currentMainState.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val startupError = currentMainState.error

            ShipWingTheme(darkTheme = useDarkTheme) {
                when {
                    databaseInitialization.databaseOrNull() == null ->
                        ErrorScreen(
                            error = findDatabaseError(),
                            title = stringResource(R.string.secure_storage_unavailable),
                        )
                    startupError != null -> ErrorScreen(
                        error = startupError,
                        title = stringResource(R.string.secure_storage_unavailable),
                    )
                    currentMainState.isReady && currentMainState.isLocked -> {
                        LaunchedEffect(Unit) {
                            authenticate()
                        }
                        PrivacyLockScreen(::authenticate)
                    }
                    currentMainState.isReady -> ShipWingNavigation(
                        onRestart = {
                            shipWingApplication.restartDependencyGraph()
                            recreate()
                        },
                        notificationTarget = notificationTarget,
                        onNotificationHandled = { notificationTarget = null },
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

    private fun initializePrivacySession() {
        if (databaseInitialization.databaseOrNull() != null) {
            mainViewModel.onAction(MainAction.ApplicationCreated)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)

        setIntent(intent)
        readNotificationTarget(intent)
    }

    override fun onStart() {
        super.onStart()
        mainViewModel.onAction(MainAction.ApplicationEnteredForeground)
    }

    override fun onStop() {
        if (!isChangingConfigurations) {
            mainViewModel.onAction(MainAction.ApplicationEnteredBackground)

            if (mainViewModel.state.value.isPrivacyLockEnabled) {
                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }

        super.onStop()
    }

    private fun authenticate() {
        biometricAuthenticator.authenticateToUnlock(
            onSuccess = { mainViewModel.onAction(MainAction.PrivacyAuthenticationSucceeded) },
            onFailure = { error -> AppDiagnostics.recordError(error, operation = "privacyAuthentication") },
        )
    }
}
