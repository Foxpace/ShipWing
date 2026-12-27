package com.tomasrepcik.shipwing.storeapps.details

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.design.ErrorDetailsDialog
import com.tomasrepcik.shipwing.platform.design.resolveLocalizedText
import com.tomasrepcik.shipwing.platform.toDiagnosticIssue
import com.tomasrepcik.shipwing.platform.toUserMessage

@Composable
internal fun EarlierBuildControls(earlier: EarlierBuilds, onAction: (ApplicationDetailsAction) -> Unit) {
    val range = earlier.range
    val check = ApplicationDetailsAction.CheckEarlierBuilds
    when {
        earlier.error != null -> DetailsError(earlier.error, onAction, check)
        earlier.searching -> {
            Text(stringResource(R.string.checking_builds, range.first, range.last))
            TextButton(onClick = { onAction(ApplicationDetailsAction.StopCheckingBuilds) }) {
                Text(stringResource(R.string.action_cancel))
            }
        }
        else -> OutlinedButton(onClick = { onAction(check) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.check_earlier_builds, range.first, range.last))
        }
    }
}

@Composable
internal fun DetailsError(
    error: AppError,
    onAction: (ApplicationDetailsAction) -> Unit,
    retry: ApplicationDetailsAction = ApplicationDetailsAction.RetryClicked,
) {
    var showDetails by remember(error) { mutableStateOf(false) }
    if (showDetails) ErrorDetailsDialog(error.toDiagnosticIssue()) { showDetails = false }
    Text(error.toUserMessage().resolveLocalizedText())
    Row {
        TextButton(onClick = { onAction(retry) }) {
            Text(stringResource(R.string.action_retry))
        }
        TextButton(onClick = { showDetails = true }) {
            Text(stringResource(R.string.diagnostics_view_error_details))
        }
    }
}
