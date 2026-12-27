package com.tomasrepcik.shipwing.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tomasrepcik.shipwing.platform.design.UserNoticeEffect
import com.tomasrepcik.shipwing.platform.security.BiometricAuthenticator
import org.koin.androidx.compose.koinViewModel

@Composable
fun SettingsRoute(
    snackbarHostState: SnackbarHostState,
    onRestart: () -> Unit,
    onNavigate: (SettingsEffect.Navigation) -> Unit,
) {
    val context = LocalContext.current
    val biometricAuthenticator = remember(context) {
        BiometricAuthenticator(context as FragmentActivity)
    }
    val viewModel: SettingsViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.onAction(SettingsAction.ScreenOpened)
        viewModel.effects.collect { effect ->
            when (effect) {
                is SettingsEffect.Navigation -> onNavigate(effect)
                is SettingsEffect.OpenPrivacyPolicy -> {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, effect.url.toUri()))
                    } catch (_: ActivityNotFoundException) {
                        viewModel.onAction(SettingsAction.PrivacyPolicyUnavailable)
                    }
                }
                is SettingsEffect.AuthenticatePrivacyLockChange ->
                    authenticatePrivacyLockChange(biometricAuthenticator, viewModel, effect.enabled)
                SettingsEffect.RestartAfterErase -> onRestart()
            }
        }
    }
    UserNoticeEffect(uiState.notice, snackbarHostState) { viewModel.onAction(SettingsAction.NoticeShown) }
    SettingsScreen(uiState, viewModel::onAction)
}

private fun authenticatePrivacyLockChange(
    biometricAuthenticator: BiometricAuthenticator,
    viewModel: SettingsViewModel,
    enabled: Boolean,
) {
    biometricAuthenticator.authenticateForPrivacyLockChange(
        onSuccess = {
            viewModel.onAction(SettingsAction.PrivacyLockChangeAuthenticated(enabled))
        },
        onFailure = { error ->
            viewModel.onAction(SettingsAction.PrivacyLockChangeAuthenticationFailed(error))
        },
    )
}
