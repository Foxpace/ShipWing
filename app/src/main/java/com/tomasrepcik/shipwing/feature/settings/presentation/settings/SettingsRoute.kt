package com.tomasrepcik.shipwing.feature.settings.presentation.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tomasrepcik.shipwing.core.common.AppDiagnostics
import com.tomasrepcik.shipwing.core.common.resolve
import com.tomasrepcik.shipwing.core.security.BiometricAuthenticator
import org.koin.androidx.compose.koinViewModel

@Composable
fun SettingsRoute(
    snackbarHostState: SnackbarHostState,
    onRestart: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val biometricAuthenticator = remember(context) {
        BiometricAuthenticator(context as FragmentActivity)
    }
    val viewModel: SettingsViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    var isEraseConfirmationVisible by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {}
    LaunchedEffect(viewModel) {
        viewModel.onAction(SettingsAction.ScreenOpened)
        viewModel.effects.collect { effect ->
            when (effect) {
                is SettingsEffect.AuthenticatePrivacyLockChange ->
                    biometricAuthenticator.authenticateForPrivacyLockChange(
                        onSuccess = {
                            viewModel.onAction(
                                SettingsAction.PrivacyLockChangeAuthenticated(effect.enabled),
                            )
                        },
                        onFailure = { error ->
                            AppDiagnostics.recordError(error, operation = "privacyLockSettingAuthentication")
                            viewModel.onAction(SettingsAction.PrivacyLockChangeAuthenticationFailed)
                        },
                    )
                SettingsEffect.ConfirmEraseAll -> isEraseConfirmationVisible = true
                SettingsEffect.RestartAfterErase -> onRestart()
            }
        }
    }
    LaunchedEffect(uiState.notice) {
        uiState.notice?.let { notice ->
            snackbarHostState.showSnackbar(notice.resolve(resources))
            viewModel.onAction(SettingsAction.NoticeShown)
        }
    }
    SettingsScreen(
        state = uiState,
        onAction = { action ->
            if (action is SettingsAction.TrackNotificationsChanged && action.status.isEnabled &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (action == SettingsAction.EraseAllCancelled || action == SettingsAction.EraseAllConfirmed) {
                isEraseConfirmationVisible = false
            }
            viewModel.onAction(action)
        },
        showEraseConfirmation = isEraseConfirmationVisible,
    )
}
