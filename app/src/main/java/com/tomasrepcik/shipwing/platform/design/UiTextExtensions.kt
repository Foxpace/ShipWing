package com.tomasrepcik.shipwing.platform.design

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.platform.UiText

@Composable
@Suppress("SpreadOperator")
fun UiText.resolveLocalizedText(): String = when (this) {
    is UiText.Resource -> stringResource(id, *formatArgs.toTypedArray())
}
