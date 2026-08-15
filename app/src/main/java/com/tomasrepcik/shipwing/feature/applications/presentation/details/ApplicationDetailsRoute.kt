package com.tomasrepcik.shipwing.feature.applications.presentation.details

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tomasrepcik.shipwing.core.model.ReleaseBuild
import org.koin.androidx.compose.koinViewModel

@Composable
fun ApplicationDetailsRoute(
    onBack: () -> Unit,
    onBuildSelected: (ReleaseBuild) -> Unit,
) {
    val viewModel: ApplicationDetailsViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.onAction(ApplicationDetailsAction.Started)
        viewModel.effects.collect { effect ->
            when (effect) {
                ApplicationDetailsEffect.NavigateBack -> onBack()
                is ApplicationDetailsEffect.NavigateToBuild -> onBuildSelected(effect.build)
            }
        }
    }
    ApplicationDetailsScreen(state, viewModel::onAction)
}
