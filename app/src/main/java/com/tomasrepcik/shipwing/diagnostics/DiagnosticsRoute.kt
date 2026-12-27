package com.tomasrepcik.shipwing.diagnostics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

@Composable
fun DiagnosticsRoute(onBack: () -> Unit) {
    val viewModel: DiagnosticsViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.onAction(DiagnosticsAction.ScreenOpened)
        viewModel.effects.collect { effect ->
            when (effect) {
                DiagnosticsEffect.NavigateBack -> onBack()
            }
        }
    }
    DiagnosticsScreen(state, viewModel::onAction)
}
