package com.tomasrepcik.shipwing.feature.applications.presentation.details.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.core.common.UiText
import com.tomasrepcik.shipwing.core.designsystem.ShipWingSpacing
import com.tomasrepcik.shipwing.core.designsystem.resolveLocalizedText

@Composable
internal fun VersionLookup(
    versionCodeInput: String,
    lookupMessage: UiText?,
    onVersionCodeInputChange: (String) -> Unit,
    onLookup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(
                horizontal = ShipWingSpacing.screen,
                vertical = ShipWingSpacing.compact,
            ),
            horizontalArrangement = Arrangement.spacedBy(ShipWingSpacing.item),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = versionCodeInput,
                onValueChange = onVersionCodeInputChange,
                label = { Text(stringResource(R.string.details_version_code)) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(onClick = onLookup) {
                Text(stringResource(R.string.action_look_up))
            }
        }
        lookupMessage?.let { message ->
            Text(
                message.resolveLocalizedText(),
                modifier = Modifier.padding(horizontal = ShipWingSpacing.screen),
            )
        }
    }
}
