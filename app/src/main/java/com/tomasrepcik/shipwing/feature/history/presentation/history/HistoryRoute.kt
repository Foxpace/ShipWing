package com.tomasrepcik.shipwing.feature.history.presentation.history

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

@Composable
fun HistoryRoute() {
    val viewModel: HistoryViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.onAction(HistoryAction.ScreenOpened) }
    HistoryScreen(uiState, viewModel::onAction)
}
