package com.tomasrepcik.shipwing.feature.accounts.presentation.accounts

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tomasrepcik.shipwing.core.common.resolve
import org.koin.androidx.compose.koinViewModel

@Composable
fun AccountsRoute(
    snackbarHostState: SnackbarHostState,
    onAddAccount: () -> Unit,
) {
    val resources = LocalResources.current
    val viewModel: AccountsViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.onAction(AccountsAction.ScreenOpened)
        viewModel.effects.collect { effect ->
            when (effect) {
                AccountsEffect.NavigateToOnboarding -> onAddAccount()
            }
        }
    }
    LaunchedEffect(uiState.notice) {
        uiState.notice?.let { notice ->
            snackbarHostState.showSnackbar(notice.resolve(resources))
            viewModel.onAction(AccountsAction.NoticeShown)
        }
    }
    AccountsScreen(uiState, viewModel::onAction)
}
