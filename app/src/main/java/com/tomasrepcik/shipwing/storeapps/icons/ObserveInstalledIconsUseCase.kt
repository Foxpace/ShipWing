package com.tomasrepcik.shipwing.storeapps.icons

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.recordFailure
import com.tomasrepcik.shipwing.storeapps.StoreAppPackage
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class ObserveInstalledIconsUseCase(private val icons: AppIconRepository) {
    operator fun invoke(apps: Flow<List<StoreAppPackage>>): Flow<Map<StoreAppPackageId, AppIconBytes>> = channelFlow {
        // Each screen keeps only its current installed versions. A version change cancels pending reads.
        val loaded = mutableMapOf<StoreAppPackageId, InstalledIcon>()
        apps.map { it.installedVersions() }.distinctUntilChanged().collectLatest { versions ->
            loaded.entries.removeAll { (id, icon) -> versions[id] != icon.version }
            send(loaded.mapValues { it.value.bytes })

            val missing = versions.keys - loaded.keys
            for (id in missing) {
                val icon = loadIcon(id, versions.getValue(id)) ?: continue
                loaded[id] = icon
            }
            send(loaded.mapValues { it.value.bytes })
        }
    }.distinctUntilChanged()

    private fun List<StoreAppPackage>.installedVersions() = mapNotNull { app ->
        app.installedVersionCode?.let { version -> app.storeAppPackageId to version }
    }.toMap()

    private suspend fun loadIcon(id: StoreAppPackageId, version: Long): InstalledIcon? =
        when (val icon = icons.load(id).recordFailure("loadAppIcon")) {
            is AppResult.Failure -> null
            is AppResult.Success -> icon.value?.let { InstalledIcon(version, AppIconBytes.from(it)) }
        }

    private data class InstalledIcon(val version: Long, val bytes: AppIconBytes)
}
