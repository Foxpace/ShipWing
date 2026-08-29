package com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTopBar
import com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding.components.GoogleAccountOption
import com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding.components.ServiceAccountOption

@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    onAction: (OnboardingAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ShipWingTopBar(
                title = stringResource(R.string.onboarding_title),
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                onNavigationClick = { onAction(OnboardingAction.BackClicked) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding)
                .verticalScroll(rememberScrollState()).padding(ShipWingSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
        ) {
            GoogleAccountOption(
                isSaving = state.isSaving,
                onConnect = { onAction(OnboardingAction.ConnectGoogleAccountClicked) },
            )
            ServiceAccountOption(
                state = state,
                onCredentialJsonChange = { credentialJson ->
                    onAction(OnboardingAction.ServiceAccountJsonChanged(credentialJson))
                },
                onChooseFile = { onAction(OnboardingAction.ServiceAccountFilePickerClicked) },
                onImport = { onAction(OnboardingAction.ImportServiceAccountClicked) },
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingPreview() {
    ShipWingTheme { OnboardingScreen(OnboardingUiState(), onAction = {}) }
}
