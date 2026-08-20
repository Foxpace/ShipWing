package com.tomasrepcik.shipwing

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.tomasrepcik.shipwing.app.ShipWingApplication
import com.tomasrepcik.shipwing.app.di.DatabaseInitialization
import com.tomasrepcik.shipwing.app.navigation.ShipWingNavigation
import com.tomasrepcik.shipwing.app.navigation.notificationTarget
import com.tomasrepcik.shipwing.core.common.AppDiagnostics
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AppSettings
import com.tomasrepcik.shipwing.core.model.BuildNavigationTarget
import com.tomasrepcik.shipwing.core.model.ThemeMode
import com.tomasrepcik.shipwing.core.security.BiometricAuthenticator
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import org.koin.android.ext.android.inject
import com.tomasrepcik.shipwing.feature.settings.domain.usecase.PrivacyLockCoordinator

class MainActivity : FragmentActivity() {
    private val databaseInitialization: DatabaseInitialization by inject()
    private val privacyLock: PrivacyLockCoordinator by inject()
    private val biometricAuthenticator by lazy { BiometricAuthenticator(this) }
    private var isPrivacyLockEnabled = false
    private var themeMode by mutableStateOf(ThemeMode.SYSTEM)
    private var isStartupReadyForDisplay = false
    private var isPrivacyStateReady by mutableStateOf(false)
    private var isPrivacyLocked by mutableStateOf(false)
    private var privacyInitializationError by mutableStateOf<String?>(null)
    private var backgroundAtEpochMillis: Long? = null
    private var persistBackgroundJob: Job? = null
    private var notificationTarget by mutableStateOf<BuildNavigationTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        splashScreen.setKeepOnScreenCondition { !isStartupReadyForDisplay }
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        notificationTarget = intent.notificationTarget()
        val application = application as ShipWingApplication
        render(application)
        initializePrivacySettings()
    }

    private fun render(application: ShipWingApplication) {
        setContent {
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            ShipWingTheme(darkTheme = darkTheme) {
                val initializationError = privacyInitializationError
                if (databaseInitialization.databaseOrNull() == null) {
                    val error = databaseInitialization.result as? AppResult.Failure
                    val errorCode = error
                        ?.error
                        ?.code
                        ?.name
                        .orEmpty()
                    InitializationFailure(errorCode)
                } else if (initializationError != null) {
                    InitializationFailure(initializationError)
                } else if (isPrivacyStateReady && isPrivacyLocked) {
                    PrivacyLockScreen(::authenticate)
                } else if (isPrivacyStateReady) {
                    ShipWingNavigation(
                        onRestart = {
                            application.restartDependencyGraph()
                            recreate()
                        },
                        notificationTarget = notificationTarget,
                        onNotificationHandled = { notificationTarget = null },
                    )
                }
            }
        }
    }

    private fun initializePrivacySettings() {
        if (databaseInitialization.databaseOrNull() == null) {
            isStartupReadyForDisplay = true
            return
        }
        lifecycleScope.launch {
            val initialized = try {
                loadInitialPrivacyState()
            } finally {
                isStartupReadyForDisplay = true
            }
            if (initialized) observePrivacySettings()
        }
    }

    private suspend fun loadInitialPrivacyState(): Boolean {
        return when (val startup = privacyLock.initialize(System.currentTimeMillis())) {
            is AppResult.Failure -> {
                privacyInitializationError = startup.error.code.name
                false
            }
            is AppResult.Success -> {
                isPrivacyLockEnabled = startup.value.settings.privacyLockEnabled
                themeMode = startup.value.settings.themeMode
                if (startup.value.shouldLock) lockPrivacy()
                isPrivacyStateReady = true
                if (!isPrivacyLocked) window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                true
            }
        }
    }

    private suspend fun observePrivacySettings() {
        privacyLock.observeSettings().collect(::applyPrivacySettings)
    }

    private fun applyPrivacySettings(result: AppResult<AppSettings>) {
        when (result) {
            is AppResult.Success -> {
                isPrivacyLockEnabled = result.value.privacyLockEnabled
                themeMode = result.value.themeMode
                if (!isPrivacyLockEnabled) {
                    isPrivacyLocked = false
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            is AppResult.Failure -> {
                privacyInitializationError = result.error.code.name
                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        notificationTarget = intent.notificationTarget()
    }

    override fun onStart() {
        super.onStart()
        if (
            isPrivacyStateReady &&
            privacyLock.shouldLock(
                enabled = isPrivacyLockEnabled,
                backgroundedAtEpochMillis = backgroundAtEpochMillis,
                nowEpochMillis = System.currentTimeMillis(),
            )
        ) {
            lockPrivacy()
        } else if (isPrivacyStateReady && !isPrivacyLocked) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        backgroundAtEpochMillis = null
        if (isPrivacyStateReady) {
            lifecycleScope.launch {
                persistBackgroundJob?.join()
                privacyLock.consumeBackgroundedAt()
                persistBackgroundJob = null
            }
        }
    }

    override fun onStop() {
        if (isPrivacyLockEnabled && !isChangingConfigurations) {
            val backgroundedAt = System.currentTimeMillis()
            backgroundAtEpochMillis = backgroundedAt
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            persistBackgroundJob = lifecycleScope.launch {
                privacyLock.recordBackgroundedAt(backgroundedAt)
            }
        }
        super.onStop()
    }

    private fun lockPrivacy() {
        isPrivacyLocked = true
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    private fun authenticate() {
        biometricAuthenticator.authenticate(
            onSuccess = {
                isPrivacyLocked = false
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            },
            onFailure = { error -> AppDiagnostics.error(error, operation = "privacyAuthentication") },
        )
    }

}

@Composable
private fun InitializationFailure(errorCode: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(stringResource(R.string.secure_storage_unavailable), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.secure_storage_failure, errorCode))
    }
}

@Composable
private fun PrivacyLockScreen(onUnlock: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(stringResource(R.string.privacy_locked), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.privacy_sync_continues))
        Button(onClick = onUnlock, modifier = Modifier.padding(top = 24.dp)) {
            Text(stringResource(R.string.action_unlock))
        }
    }
}
