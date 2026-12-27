package com.tomasrepcik.shipwing.storeapps.storage

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.DispatchersProvider
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.storeapps.InstalledAppsRepository
import com.tomasrepcik.shipwing.storeapps.InstalledPackageProvider
import com.tomasrepcik.shipwing.storeapps.InstalledVersion
import com.tomasrepcik.shipwing.storeapps.mapStoreAppStorageError
import kotlinx.coroutines.withContext

class DeviceInstalledAppsRepository(
    private val apps: StoreAppPackageQueries,
    private val device: InstalledPackageProvider,
    private val dispatchers: DispatchersProvider,
) : InstalledAppsRepository {
    override fun versionCode(packageName: String): Long? = device.installedVersion(packageName)?.code

    override suspend fun refreshAll(): AppResult<Unit> = withContext(dispatchers.io) {
        runSuspendAsAppResult(::mapStoreAppStorageError) {
            apps.packageNames().forEach { updatePackage(it) }
        }
    }

    override suspend fun refreshPackage(packageName: String): AppResult<InstalledVersion?> =
        withContext(dispatchers.io) {
            runSuspendAsAppResult(::mapStoreAppStorageError) { updatePackage(packageName) }
        }

    private suspend fun updatePackage(packageName: String): InstalledVersion? {
        val installed = device.installedVersion(packageName)
        apps.updateInstalledVersion(packageName, installed?.code)
        return installed
    }
}
