package com.tomasrepcik.shipwing.feature.applications.presentation.applications

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tomasrepcik.shipwing.core.model.AppIdentity
import org.koin.androidx.compose.koinViewModel

@Composable
fun ApplicationsRoute(
    snackbarHostState: SnackbarHostState,
    onApplicationSelected: (AppIdentity) -> Unit,
    onAddAccount: () -> Unit,
) {
    val viewModel: ApplicationsViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.onAction(ApplicationsAction.Started)
        viewModel.effects.collect { effect ->
            when (effect) {
                is ApplicationsEffect.NavigateToDetails -> onApplicationSelected(effect.identity)
                ApplicationsEffect.NavigateToOnboarding -> onAddAccount()
                is ApplicationsEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
            }
        }
    }
    ApplicationsScreen(state, viewModel::onAction)
}
