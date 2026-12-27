package com.tomasrepcik.shipwing.accounts.onboarding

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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.accounts.AccountType
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.design.AppTile
import com.tomasrepcik.shipwing.platform.design.ErrorDetailsDialog
import com.tomasrepcik.shipwing.platform.design.ShipWingCard
import com.tomasrepcik.shipwing.platform.design.ShipWingSpacing
import com.tomasrepcik.shipwing.platform.design.resolveLocalizedText
import com.tomasrepcik.shipwing.platform.toDiagnosticIssue
import com.tomasrepcik.shipwing.platform.toUserMessage

@Composable
internal fun GoogleAccountOption(
    state: OnboardingUiState,
    onConnect: () -> Unit,
) {
    ShipWingCard(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(ShipWingSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
        ) {
            AccountOptionHeader(
                title = stringResource(R.string.onboarding_google_account),
                icon = Icons.Outlined.AccountCircle,
            )
            Button(
                shape = MaterialTheme.shapes.small,
                onClick = onConnect,
                enabled = !state.isBusy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    stringResource(
                        if (state.isSaving && state.accountType == AccountType.GOOGLE) {
                            R.string.action_authorizing
                        } else R.string.action_continue_with_google,
                    ),
                )
            }
            if (state.accountType == AccountType.GOOGLE) state.error?.let { AccountError(it) }
        }
    }
}

@Composable
private fun AccountError(error: AppError) {
    var showDetails by remember(error) { mutableStateOf(false) }
    Text(
        error.toUserMessage().resolveLocalizedText(),
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodyMedium,
    )
    TextButton(onClick = { showDetails = true }) {
        Text(stringResource(R.string.diagnostics_view_error_details))
    }
    if (showDetails) ErrorDetailsDialog(error.toDiagnosticIssue()) { showDetails = false }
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
                title = stringResource(R.string.onboarding_service_account),
                icon = Icons.Outlined.Key,
            )
            OutlinedTextField(
                value = state.serviceAccountJson,
                onValueChange = onCredentialJsonChange,
                label = { Text(stringResource(R.string.onboarding_credential_json)) },
                minLines = 6,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isBusy,
            )
            if (state.accountType == AccountType.SERVICE_ACCOUNT) state.error?.let { AccountError(it) }
            Row(horizontalArrangement = Arrangement.spacedBy(ShipWingSpacing.compact)) {
                OutlinedButton(
                    shape = MaterialTheme.shapes.small,
                    onClick = onChooseFile,
                    enabled = !state.isBusy,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.action_choose_file))
                }
                Button(
                    shape = MaterialTheme.shapes.small,
                    onClick = onImport,
                    enabled = state.serviceAccountJson.isNotBlank() && !state.isBusy,
                    modifier = Modifier.weight(1f),
                ) {
                    val saving = state.isSaving && state.accountType == AccountType.SERVICE_ACCOUNT
                    Text(stringResource(if (saving) R.string.action_saving else R.string.action_import))
                }
            }
        }
    }
}

@Composable
private fun AccountOptionHeader(
    title: String,
    icon: ImageVector,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        AppTile(icon)
        Text(
            title,
            modifier = Modifier.weight(1f).padding(start = ShipWingSpacing.item),
            style = MaterialTheme.typography.titleMedium,
        )
    }
}
