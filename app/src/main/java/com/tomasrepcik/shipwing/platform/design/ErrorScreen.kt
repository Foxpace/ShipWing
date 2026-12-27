package com.tomasrepcik.shipwing.platform.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.toDiagnosticIssue
import com.tomasrepcik.shipwing.platform.toUserMessage

@Composable
fun ErrorScreen(
    error: AppError,
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    var showDetails by remember(error) { mutableStateOf(false) }
    if (showDetails) ErrorDetailsDialog(error.toDiagnosticIssue()) { showDetails = false }
    Column(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .padding(ShipWingSpacing.section),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.compact, Alignment.CenterVertically),
    ) {
        AppTile(Icons.Outlined.CloudOff)
        Text(
            title,
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            error.toUserMessage().resolveLocalizedText(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = { showDetails = true }) {
            Text(stringResource(R.string.diagnostics_view_error_details))
        }
        if (actionLabel != null && onActionClick != null) {
            Button(shape = MaterialTheme.shapes.small, onClick = onActionClick) {
                Text(actionLabel)
            }
        }
    }
}
