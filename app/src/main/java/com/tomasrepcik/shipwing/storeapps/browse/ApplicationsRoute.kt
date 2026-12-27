package com.tomasrepcik.shipwing.storeapps.browse

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tomasrepcik.shipwing.platform.design.UserNoticeEffect
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.storeapps.manage.InstallationConfirmation
import org.koin.androidx.compose.koinViewModel

@Composable
fun ApplicationsRoute(
    onAddAccount: () -> Unit,
    onIntroduction: () -> Unit,
    onSettings: () -> Unit = {},
    snackbarHostState: SnackbarHostState,
    onApplicationSelected: (StoreAppPackageId) -> Unit,
) {
    val viewModel: ApplicationsViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onAction(ApplicationsAction.ScreenOpened) }
    ApplicationNavigationEffects(viewModel, onAddAccount, onIntroduction, onSettings, onApplicationSelected)
    UserNoticeEffect(uiState.notice, snackbarHostState) { viewModel.onAction(ApplicationsAction.NoticeShown) }
    InstallationConfirmation(uiState.installationPrompt) { answer ->
        viewModel.onAction(ApplicationsAction.InstallationAnswered(answer))
    }
    ApplicationsScreen(uiState, viewModel::onAction)
}

@Composable
private fun ApplicationNavigationEffects(
    viewModel: ApplicationsViewModel,
    onAddAccount: () -> Unit,
    onIntroduction: () -> Unit,
    onSettings: () -> Unit,
    onApplicationSelected: (StoreAppPackageId) -> Unit,
) {
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                ApplicationsEffect.NavigateToOnboarding -> onAddAccount()
                ApplicationsEffect.NavigateToIntroduction -> onIntroduction()
                ApplicationsEffect.NavigateToSettings -> onSettings()
                is ApplicationsEffect.NavigateToDetails -> onApplicationSelected(effect.storeAppPackageId)
            }
        }
    }
}
