package com.tomasrepcik.shipwing.testing

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.storeapps.StoreAppPackage
import com.tomasrepcik.shipwing.storeapps.StoreAppRepository
import com.tomasrepcik.shipwing.storeapps.refresh.RefreshStoreAppsUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.koin.core.context.GlobalContext

internal object StoreAppFixture {
    fun findApp(packageName: String, accountLabel: String? = null): StoreAppPackage = runBlocking {
        val storeApps = GlobalContext.get().get<StoreAppRepository>()
        val observed = storeApps.observeStoreAppPackages().first()
        check(observed is AppResult.Success) { "Unable to load apps" }
        val matches = observed.value.filter { it.matches(packageName, accountLabel) }
        check(matches.isNotEmpty()) { "Target package missing from ${observed.value.size} accessible apps" }
        val target = matches.singleOrNull() ?: error("Choose a unique accountLabel for the target package")
        checkNotNull(target.latestBuild) { "No available builds on the selected lane" }
        target
    }

    fun refreshPlayApps() = runBlocking {
        val refresh = GlobalContext.get().get<RefreshStoreAppsUseCase>()
        val result = refresh()
        check(result is AppResult.Success) { "Refresh failed. Check ShipWing diagnostics." }
        check(result.value.firstAccountError == null) { "Play refresh failed: ${result.value.firstAccountError?.code}" }
        check(result.value.storeAppPackageCount > 0) {
            "Google Play returned no apps. Connect a Play Console profile with access to the target app."
        }
    }

    private fun StoreAppPackage.matches(packageName: String, label: String?) =
        storeAppPackageId.packageName == packageName && (label == null || accountLabel == label)
}
