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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tomasrepcik.shipwing.core.common.resolve
import org.koin.androidx.compose.koinViewModel

@Composable
fun SettingsRoute(
    snackbarHostState: SnackbarHostState,
    onRestart: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val viewModel: SettingsViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showEraseConfirmation by remember { mutableStateOf(false) }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {}
    LaunchedEffect(viewModel) {
        viewModel.onAction(SettingsAction.Started)
        viewModel.effects.collect { effect ->
            when (effect) {
                SettingsEffect.ConfirmEraseAll -> showEraseConfirmation = true
                SettingsEffect.RestartAfterErase -> onRestart()
                is SettingsEffect.ShowMessage -> snackbarHostState.showSnackbar(
                    effect.message.resolve(resources),
                )
            }
        }
    }
    SettingsScreen(
        state = state,
        onAction = { action ->
            if (action is SettingsAction.TrackNotificationsChanged && action.status.isEnabled &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (action == SettingsAction.EraseAllCancelled || action == SettingsAction.EraseAllConfirmed) {
                showEraseConfirmation = false
            }
            viewModel.onAction(action)
        },
        showEraseConfirmation = showEraseConfirmation,
    )
}
