package com.tomasrepcik.shipwing.platform.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.platform.DiagnosticIssue

@Composable
fun ErrorDetailsDialog(issue: DiagnosticIssue, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.diagnostics_details)) },
        text = {
            SelectionContainer {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(ShipWingSpacing.compact),
                ) {
                    GoogleErrorGuidance(issue)
                    Text(stringResource(R.string.diagnostics_code, issue.code.name))
                    issue.operation?.let { Text(stringResource(R.string.diagnostics_operation, it)) }
                    issue.causeType?.let { Text(stringResource(R.string.diagnostics_cause, it)) }
                    issue.sourceLocation?.let { Text(stringResource(R.string.diagnostics_location, it)) }
                    Text(stringResource(
                        if (issue.isRetryable) R.string.diagnostics_retryable else R.string.diagnostics_not_retryable,
                    ))
                    issue.context.toSortedMap().forEach { (key, value) -> Text("$key: $value") }
                    Text(stringResource(R.string.diagnostics_privacy))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.diagnostics_close)) }
        },
    )
}

@Composable
private fun GoogleErrorGuidance(issue: DiagnosticIssue) {
    val message = when (issue.context["googleReason"]) {
        "SERVICE_DISABLED", "accessNotConfigured" -> R.string.diagnostics_api_disabled
        "ACCESS_TOKEN_SCOPE_INSUFFICIENT", "insufficientPermissions" -> R.string.diagnostics_scopes_missing
        "IAM_PERMISSION_DENIED", "forbidden" -> R.string.diagnostics_permission_denied
        else -> null
    }
    if (message != null) Text(stringResource(message))
}
