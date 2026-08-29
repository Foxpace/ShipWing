package com.tomasrepcik.shipwing.storeapps.details

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import org.koin.androidx.compose.koinViewModel

@Composable
fun ApplicationDetailsRoute(
    onBack: () -> Unit,
    onBuildSelected: (StoreAppBuild) -> Unit,
) {
    val viewModel: ApplicationDetailsViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.onAction(ApplicationDetailsAction.ScreenOpened)
        viewModel.effects.collect { effect ->
            when (effect) {
                ApplicationDetailsEffect.NavigateBack -> onBack()
                is ApplicationDetailsEffect.NavigateToBuild -> onBuildSelected(effect.build)
            }
        }
    }
    ApplicationDetailsScreen(uiState, viewModel::onAction)
}
