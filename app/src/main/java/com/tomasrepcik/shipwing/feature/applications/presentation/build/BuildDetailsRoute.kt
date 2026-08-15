package com.tomasrepcik.shipwing.feature.applications.presentation.build

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

@Composable
fun BuildDetailsRoute(
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onDownloads: () -> Unit,
) {
    val viewModel: BuildDetailsViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.onAction(BuildDetailsAction.Started)
        viewModel.effects.collect { effect ->
            when (effect) {
                BuildDetailsEffect.NavigateBack -> onBack()
                BuildDetailsEffect.NavigateToDownloads -> onDownloads()
                is BuildDetailsEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
            }
        }
    }
    BuildDetailsScreen(state, viewModel::onAction)
}
