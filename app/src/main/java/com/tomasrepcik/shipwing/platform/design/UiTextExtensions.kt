package com.tomasrepcik.shipwing.platform.design

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import com.tomasrepcik.shipwing.platform.resolve
import com.tomasrepcik.shipwing.platform.UiText

@Composable
fun UiText.resolveLocalizedText(): String = resolve(LocalResources.current)
