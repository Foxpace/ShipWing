package com.tomasrepcik.shipwing.feature.downloads.presentation.downloads

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

@Composable
fun DownloadsRoute(snackbarHostState: SnackbarHostState) {
    val viewModel: DownloadsViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.onAction(DownloadsAction.Started)
        viewModel.effects.collect { effect ->
            when (effect) {
                is DownloadsEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
            }
        }
    }
    DownloadsScreen(state, viewModel::onAction)
}
