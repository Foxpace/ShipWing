@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.tomasrepcik.shipwing.core.designsystem.ShipWingTheme

@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    onAction: (OnboardingAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Add account") },
                navigationIcon = {
                    IconButton(onClick = { onAction(OnboardingAction.BackClicked) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Google account", style = MaterialTheme.typography.titleLarge)
            Text("Use interactive OAuth with Android Publisher and Play Developer Reporting access.")
            Button(
                onClick = { onAction(OnboardingAction.ConnectGoogleAccountClicked) },
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (state.isSaving) "Authorizing…" else "Continue with Google")
            }
            Text("Service account", style = MaterialTheme.typography.titleLarge)
            Text("Import a Google service-account JSON key. The credential is encrypted before it is stored.")
            OutlinedTextField(
                value = state.serviceAccountJson,
                onValueChange = { value -> onAction(OnboardingAction.ServiceAccountJsonChanged(value)) },
                label = { Text("Credential JSON") },
                minLines = 6,
                modifier = Modifier.fillMaxWidth().weight(1f),
                supportingText = state.userMessage?.let { message -> ({ Text(message) }) },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onAction(OnboardingAction.ServiceAccountFilePickerClicked) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Choose file")
                }
                Button(
                    onClick = { onAction(OnboardingAction.ImportServiceAccountClicked) },
                    enabled = state.serviceAccountJson.isNotBlank() && !state.isSaving,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(if (state.isSaving) "Saving…" else "Import")
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingPreview() {
    ShipWingTheme { OnboardingScreen(OnboardingUiState(), onAction = {}) }
}
