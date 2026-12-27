package com.tomasrepcik.shipwing.storeapps.manage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

@Composable
fun BuildAction(
    button: InstallButtonState,
    onInstall: () -> Unit,
    buildInfo: @Composable () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stackAction = maxWidth < 276.dp * LocalDensity.current.fontScale
        if (stackAction) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                buildInfo()
                AppInstallButton(button, Modifier.fillMaxWidth(), onInstall)
            }
        } else {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) { buildInfo() }
                AppInstallButton(button, onClick = onInstall)
            }
        }
    }
}
