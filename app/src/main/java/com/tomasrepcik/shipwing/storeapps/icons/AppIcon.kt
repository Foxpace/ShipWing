package com.tomasrepcik.shipwing.storeapps.icons

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.tomasrepcik.shipwing.platform.design.AppTile

@Composable
fun AppIcon(icon: AppIconBytes?) {
    val bitmap = remember(icon) {
        icon?.copyBytes()?.let { bytes -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }
    }
    if (bitmap == null) {
        AppTile(Icons.Outlined.Widgets)
    } else {
        Image(bitmap, contentDescription = null, Modifier.size(44.dp).clip(MaterialTheme.shapes.medium))
    }
}
