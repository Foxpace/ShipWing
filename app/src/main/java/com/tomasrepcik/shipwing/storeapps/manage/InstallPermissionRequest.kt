package com.tomasrepcik.shipwing.storeapps.manage

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri

@Composable
fun InstallPermissionRequest(onReady: () -> Unit, onDenied: () -> Unit) {
    var requested by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val ready = rememberUpdatedState(onReady)
    val denied = rememberUpdatedState(onDenied)
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        ready.value()
    }
    val continueInstallation = {
        if (context.needsNotificationPermission()) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else ready.value()
    }
    val installPermission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (context.packageManager.canRequestPackageInstalls()) continueInstallation() else denied.value()
    }
    LaunchedEffect(Unit) {
        if (requested) return@LaunchedEffect
        requested = true
        if (context.packageManager.canRequestPackageInstalls()) continueInstallation() else {
            val permissionScreen = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri(),
            )
            installPermission.launch(permissionScreen)
        }
    }
}

private fun Context.needsNotificationPermission(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
