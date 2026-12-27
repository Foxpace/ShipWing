package com.tomasrepcik.shipwing.storeapps

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.pm.PackageInfoCompat

interface InstalledPackageProvider {
    fun installedVersion(packageName: String): InstalledVersion?
}

class AndroidInstalledPackageProvider(context: Context) : InstalledPackageProvider {
    private val packageManager = context.applicationContext.packageManager

    override fun installedVersion(packageName: String): InstalledVersion? = try {
        val info = packageManager.getPackageInfo(packageName, 0)
        InstalledVersion(PackageInfoCompat.getLongVersionCode(info), info.versionName?.trim()?.ifEmpty { null })
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }
}
