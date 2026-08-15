package com.tomasrepcik.shipwing.feature.accounts.presentation.accounts

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

@Composable
fun AccountsRoute(
    snackbarHostState: SnackbarHostState,
    onAddAccount: () -> Unit,
) {
    val viewModel: AccountsViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.onAction(AccountsAction.Started)
        viewModel.effects.collect { effect ->
            when (effect) {
                AccountsEffect.NavigateToOnboarding -> onAddAccount()
                is AccountsEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
            }
        }
    }
    AccountsScreen(state, viewModel::onAction)
}
