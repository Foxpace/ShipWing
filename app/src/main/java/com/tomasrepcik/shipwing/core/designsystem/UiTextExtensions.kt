package com.tomasrepcik.shipwing.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.tomasrepcik.shipwing.core.common.UiText

@Composable
@Suppress("SpreadOperator")
fun UiText.resolveLocalizedText(): String = when (this) {
    is UiText.Resource -> stringResource(id, *formatArgs.toTypedArray())
}
