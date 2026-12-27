package com.tomasrepcik.shipwing.storeapps.details

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tomasrepcik.shipwing.storeapps.manage.InstallationConfirmation
import org.koin.androidx.compose.koinViewModel

@Composable
fun ApplicationDetailsRoute(
    onBack: () -> Unit,
) {
    val viewModel: ApplicationDetailsViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onAction(ApplicationDetailsAction.ScreenOpened) }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                ApplicationDetailsEffect.NavigateBack -> onBack()
            }
        }
    }
    InstallationConfirmation(uiState.installationPrompt) { answer ->
        viewModel.onAction(ApplicationDetailsAction.InstallationAnswered(answer))
    }
    ApplicationDetailsScreen(uiState, viewModel::onAction)
}
