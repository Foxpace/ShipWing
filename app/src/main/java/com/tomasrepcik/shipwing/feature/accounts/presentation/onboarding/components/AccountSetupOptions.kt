package com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.common.toUserMessage
import com.tomasrepcik.shipwing.core.designsystem.AppTile
import com.tomasrepcik.shipwing.core.designsystem.ShipWingCard
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.core.designsystem.resolveLocalizedText
import com.tomasrepcik.shipwing.feature.accounts.presentation.onboarding.OnboardingUiState

@Composable
internal fun GoogleAccountOption(
    isSaving: Boolean,
    onConnect: () -> Unit,
) {
    ShipWingCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(ShipWingSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
        ) {
            AccountOptionHeader(
                tileLabel = "G",
                title = stringResource(R.string.onboarding_google_account),
                description = stringResource(R.string.onboarding_google_description),
                icon = Icons.Outlined.AccountCircle,
            )
            Button(
                onClick = onConnect,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    stringResource(
                        if (isSaving) R.string.action_authorizing else R.string.action_continue_with_google,
                    ),
                )
            }
        }
    }
}

@Composable
internal fun ServiceAccountOption(
    state: OnboardingUiState,
    onCredentialJsonChange: (String) -> Unit,
    onChooseFile: () -> Unit,
    onImport: () -> Unit,
) {
    ShipWingCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(ShipWingSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
        ) {
            AccountOptionHeader(
                tileLabel = "S",
                title = stringResource(R.string.onboarding_service_account),
                description = stringResource(R.string.onboarding_service_description),
                icon = Icons.Outlined.Key,
            )
            OutlinedTextField(
                value = state.serviceAccountJson,
                onValueChange = onCredentialJsonChange,
                label = { Text(stringResource(R.string.onboarding_credential_json)) },
                minLines = 6,
                modifier = Modifier.fillMaxWidth(),
                supportingText = state.error?.let { visibleError ->
                    { Text(visibleError.toUserMessage().resolveLocalizedText()) }
                },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(ShipWingSpacing.compact)) {
                OutlinedButton(
                    onClick = onChooseFile,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.action_choose_file))
                }
                Button(
                    onClick = onImport,
                    enabled = state.serviceAccountJson.isNotBlank() && !state.isSaving,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(if (state.isSaving) R.string.action_saving else R.string.action_import))
                }
            }
        }
    }
}

@Composable
private fun AccountOptionHeader(
    tileLabel: String,
    title: String,
    description: String,
    icon: ImageVector,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        AppTile(tileLabel, icon = icon)
        Column(Modifier.weight(1f).padding(start = ShipWingSpacing.item)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
