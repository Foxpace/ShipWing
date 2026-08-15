package com.tomasrepcik.shipwing.feature.applications.data.repository

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.pm.PackageInfoCompat

interface InstalledPackageProvider {
    fun versionCode(packageName: String): Long?
}

class AndroidInstalledPackageProvider(context: Context) : InstalledPackageProvider {
    private val packageManager = context.applicationContext.packageManager

    override fun versionCode(packageName: String): Long? = try {
        PackageInfoCompat.getLongVersionCode(packageManager.getPackageInfo(packageName, 0))
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }
}
