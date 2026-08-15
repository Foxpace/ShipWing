package com.tomasrepcik.shipwing

import android.content.Intent
import android.os.Build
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
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.tomasrepcik.shipwing.app.ShipWingApplication
import com.tomasrepcik.shipwing.app.di.DatabaseInitialization
import com.tomasrepcik.shipwing.app.navigation.ShipWingNavigation
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppSettings
import com.tomasrepcik.shipwing.core.model.BuildNavigationTarget
import com.tomasrepcik.shipwing.core.model.ThemeMode
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import org.koin.android.ext.android.inject
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SettingsRepository

class MainActivity : FragmentActivity() {
    private val databaseInitialization: DatabaseInitialization by inject()
    private val settings: SettingsRepository by inject()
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
        notificationTarget = intent.buildNotificationTarget()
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
        val settingsResult = settings.settings()
        val backgroundResult = settings.consumePrivacyBackgroundedAt()
        if (settingsResult !is AppResult.Success || backgroundResult !is AppResult.Success) {
            privacyInitializationError = AppErrorCode.STORAGE.name
            return false
        }
        isPrivacyLockEnabled = settingsResult.value.privacyLockEnabled
        themeMode = settingsResult.value.themeMode
        if (
            shouldPrivacyLock(
                enabled = isPrivacyLockEnabled,
                backgroundedAtEpochMillis = backgroundResult.value,
                nowEpochMillis = System.currentTimeMillis(),
            )
        ) {
            lockPrivacy()
        }
        isPrivacyStateReady = true
        if (!isPrivacyLocked) window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        return true
    }

    private suspend fun observePrivacySettings() {
        settings.observeSettings().collect(::applyPrivacySettings)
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
        notificationTarget = intent.buildNotificationTarget()
    }

    override fun onStart() {
        super.onStart()
        if (
            isPrivacyStateReady &&
            shouldPrivacyLock(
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
                settings.consumePrivacyBackgroundedAt()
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
                settings.setPrivacyBackgroundedAt(backgroundedAt)
            }
        }
        super.onStop()
    }

    private fun lockPrivacy() {
        isPrivacyLocked = true
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    private fun authenticate() {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    isPrivacyLocked = false
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    AppResult.Failure(
                        AppError(
                            code = AppErrorCode.UNAUTHORIZED,
                            diagnosticMessage = "Privacy authentication failed",
                            context = mapOf("biometricErrorCode" to errorCode.toString()),
                        ),
                    )
                }
            },
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock ShipWing")
            .setSubtitle("Use biometrics or your device screen lock")
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    setAllowedAuthenticators(authenticators)
                } else {
                    @Suppress("DEPRECATION")
                    setDeviceCredentialAllowed(true)
                }
            }.build()
        prompt.authenticate(promptInfo)
    }

}

internal const val PRIVACY_LOCK_TIMEOUT_MILLIS = 10 * 60 * 1000L

internal fun shouldPrivacyLock(
    enabled: Boolean,
    backgroundedAtEpochMillis: Long?,
    nowEpochMillis: Long,
): Boolean {
    if (!enabled || backgroundedAtEpochMillis == null) return false
    val elapsed = nowEpochMillis - backgroundedAtEpochMillis
    return elapsed < 0L || elapsed >= PRIVACY_LOCK_TIMEOUT_MILLIS
}

private fun Intent.buildNotificationTarget(): BuildNavigationTarget? {
    val accountId = getStringExtra(BuildNavigationTarget.ACCOUNT_ID_EXTRA)
    val packageName = getStringExtra(BuildNavigationTarget.PACKAGE_NAME_EXTRA)
    val versionCode = getLongExtra(BuildNavigationTarget.VERSION_CODE_EXTRA, -1L)
    return if (accountId != null && packageName != null && versionCode >= 0L) {
        BuildNavigationTarget(AccountId(accountId), packageName, versionCode)
    } else {
        null
    }
}

@Composable
private fun InitializationFailure(errorCode: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Secure storage unavailable", style = MaterialTheme.typography.headlineSmall)
        Text("ShipWing failed closed to protect local credentials and data. Error: $errorCode")
    }
}

@Composable
private fun PrivacyLockScreen(onUnlock: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("ShipWing is locked", style = MaterialTheme.typography.headlineSmall)
        Text("Metadata synchronization continues in the background.")
        Button(onClick = onUnlock, modifier = Modifier.padding(top = 24.dp)) { Text("Unlock") }
    }
}
