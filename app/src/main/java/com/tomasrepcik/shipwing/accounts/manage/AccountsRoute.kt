package com.tomasrepcik.shipwing.accounts.manage

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tomasrepcik.shipwing.platform.design.UserNoticeEffect
import org.koin.androidx.compose.koinViewModel

@Composable
fun AccountsRoute(
    onBack: () -> Unit = {},
    snackbarHostState: SnackbarHostState,
    onAddAccount: () -> Unit,
) {
    val viewModel: AccountsViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.onAction(AccountsAction.ScreenOpened)
        viewModel.effects.collect { effect ->
            when (effect) {
                AccountsEffect.NavigateBack -> onBack()
                AccountsEffect.NavigateToOnboarding -> onAddAccount()
            }
        }
    }
    UserNoticeEffect(uiState.notice, snackbarHostState) { viewModel.onAction(AccountsAction.NoticeShown) }
    AccountsScreen(uiState, viewModel::onAction)
}
