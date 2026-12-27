package com.tomasrepcik.shipwing.accounts.onboarding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@Composable
fun OnboardingRoute(
    onBack: () -> Unit,
    onAccountConnected: () -> Unit = onBack,
) {
    val viewModel: OnboardingViewModel = koinViewModel()
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.onAction(OnboardingAction.ServiceAccountFileSelected(uri.toString()))
    }
    val authorize = rememberGoogleAuthorization(koinInject(), viewModel::onAction)

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                OnboardingEffect.OpenServiceAccountFilePicker -> filePicker.launch("application/json")
                OnboardingEffect.RequestGoogleAuthorization -> authorize()
                OnboardingEffect.NavigateBack -> onBack()
                OnboardingEffect.AccountConnected -> onAccountConnected()
            }
        }
    }
    OnboardingScreen(uiState, viewModel::onAction)
}
