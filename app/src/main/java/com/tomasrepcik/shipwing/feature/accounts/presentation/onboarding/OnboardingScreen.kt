@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tomasrepcik.shipwing.core.designsystem.AppTile
import com.tomasrepcik.shipwing.core.designsystem.ShipWingCard
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTopBar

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
                title = "Add account",
                subtitle = "Choose how to connect",
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                onNavigationClick = { onAction(OnboardingAction.BackClicked) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding)
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            GoogleAccountOption(state, onAction)
            ServiceAccountOption(state, onAction)
        }
    }
}

@Composable
private fun GoogleAccountOption(state: OnboardingUiState, onAction: (OnboardingAction) -> Unit) {
    ShipWingCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppTile("G", icon = Icons.Outlined.AccountCircle)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Google account", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Sign in with Android Publisher and Play Developer Reporting access.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Button(
                onClick = { onAction(OnboardingAction.ConnectGoogleAccountClicked) },
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (state.isSaving) "Authorizing…" else "Continue with Google") }
        }
    }
}

@Composable
private fun ServiceAccountOption(state: OnboardingUiState, onAction: (OnboardingAction) -> Unit) {
    ShipWingCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppTile("S", icon = Icons.Outlined.Key)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Service account", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Import a JSON key. ShipWing encrypts it before storage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedTextField(
                value = state.serviceAccountJson,
                onValueChange = { value -> onAction(OnboardingAction.ServiceAccountJsonChanged(value)) },
                label = { Text("Credential JSON") },
                minLines = 6,
                modifier = Modifier.fillMaxWidth(),
                supportingText = state.userMessage?.let { message -> ({ Text(message) }) },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onAction(OnboardingAction.ServiceAccountFilePickerClicked) },
                    modifier = Modifier.weight(1f),
                ) { Text("Choose file") }
                Button(
                    onClick = { onAction(OnboardingAction.ImportServiceAccountClicked) },
                    enabled = state.serviceAccountJson.isNotBlank() && !state.isSaving,
                    modifier = Modifier.weight(1f),
                ) { Text(if (state.isSaving) "Saving…" else "Import") }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingPreview() {
    ShipWingTheme { OnboardingScreen(OnboardingUiState(), onAction = {}) }
}
