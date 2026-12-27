package com.tomasrepcik.shipwing.storeapps

import com.tomasrepcik.shipwing.platform.AppResult

data class InstalledVersion(val code: Long, val name: String?)

interface InstalledAppsRepository {
    suspend fun refreshAll(): AppResult<Unit>
    suspend fun refreshPackage(packageName: String): AppResult<InstalledVersion?>
    fun versionCode(packageName: String): Long?
}
