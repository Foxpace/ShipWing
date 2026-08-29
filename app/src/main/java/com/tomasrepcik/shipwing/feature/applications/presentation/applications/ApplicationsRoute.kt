package com.tomasrepcik.shipwing.feature.applications.presentation.applications

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tomasrepcik.shipwing.core.common.resolve
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import org.koin.androidx.compose.koinViewModel

@Composable
fun ApplicationsRoute(
    snackbarHostState: SnackbarHostState,
    onApplicationSelected: (StoreAppPackageId) -> Unit,
) {
    val resources = LocalResources.current
    val viewModel: ApplicationsViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.onAction(ApplicationsAction.ScreenOpened)
        viewModel.effects.collect { effect ->
            when (effect) {
                is ApplicationsEffect.NavigateToDetails -> onApplicationSelected(effect.storeAppPackageId)
            }
        }
    }
    LaunchedEffect(uiState.notice) {
        uiState.notice?.let { notice ->
            snackbarHostState.showSnackbar(notice.resolve(resources))
            viewModel.onAction(ApplicationsAction.NoticeShown)
        }
    }
    ApplicationsScreen(uiState, viewModel::onAction)
}
