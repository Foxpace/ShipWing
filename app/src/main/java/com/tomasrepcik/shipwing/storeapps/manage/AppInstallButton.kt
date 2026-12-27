package com.tomasrepcik.shipwing.storeapps.manage

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.storeapps.InstallationAction

@Composable
fun AppInstallButton(
    state: InstallButtonState,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val actionLabel = stringResource(state.action.label())
    Button(
        colors = when {
            !state.isLatest -> ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.secondary)
            state.isPrimary -> ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            else -> ButtonDefaults.filledTonalButtonColors()
        },
        onClick = onClick,
        enabled = state.enabled,
        shape = MaterialTheme.shapes.small,
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 8.dp),
        modifier = modifier.widthIn(min = 84.dp).semantics { contentDescription = actionLabel },
    ) {
        if (state.showProgress) {
            InstallationProgressCircle(state.progress)
        } else {
            Text(actionLabel)
        }
    }
}

private fun InstallationAction.label(): Int = when (this) {
    InstallationAction.INSTALL -> R.string.action_install
    InstallationAction.UPDATE -> R.string.action_update_app
    InstallationAction.REINSTALL -> R.string.app_reinstall
    InstallationAction.DOWNGRADE -> R.string.install_older_short
}

@Composable
private fun InstallationProgressCircle(progress: Float?) {
    val modifier = Modifier.size(22.dp).clearAndSetSemantics {}
    if (progress != null) {
        CircularProgressIndicator(progress = { progress }, modifier = modifier, strokeWidth = 2.dp)
    } else {
        CircularProgressIndicator(modifier = modifier, strokeWidth = 2.dp)
    }
}
