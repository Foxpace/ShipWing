package com.tomasrepcik.shipwing.feature.applications.presentation.build

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

@Composable
fun BuildDetailsRoute(
    onBack: () -> Unit,
    onDownloads: () -> Unit,
) {
    val viewModel: BuildDetailsViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.onAction(BuildDetailsAction.ScreenOpened)
        viewModel.effects.collect { effect ->
            when (effect) {
                BuildDetailsEffect.NavigateBack -> onBack()
                BuildDetailsEffect.NavigateToDownloads -> onDownloads()
            }
        }
    }
    BuildDetailsScreen(uiState, viewModel::onAction)
}
