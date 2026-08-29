package com.tomasrepcik.shipwing.app

import android.app.Application
import com.tomasrepcik.shipwing.app.di.DatabaseInitialization
import com.tomasrepcik.shipwing.app.di.shipWingModule
import com.tomasrepcik.shipwing.core.work.WorkScheduler
import com.tomasrepcik.shipwing.feature.applications.domain.usecase.RefreshStoreAppsUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.koin.workManagerFactory
import org.koin.core.component.KoinComponent
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.qualifier.named

class ShipWingApplication : Application(), KoinComponent {
    override fun onCreate() {
        super.onCreate()

        startDependencyGraph()
        scheduleBackgroundWork()
        refreshStoreAppsAfterSecureStorageStarts()
    }

    private fun scheduleBackgroundWork() {
        WorkScheduler.schedule(this)
    }

    private fun refreshStoreAppsAfterSecureStorageStarts() {
        val initialization = getKoin().get<DatabaseInitialization>()
        if (initialization.databaseOrNull() == null) return

        val applicationScope = getKoin().get<CoroutineScope>(named(APPLICATION_SCOPE))
        val refreshStoreApps = getKoin().get<RefreshStoreAppsUseCase>()

        applicationScope.launch { refreshStoreApps() }
    }

    fun restartDependencyGraph() {
        getKoin().getOrNull<CoroutineScope>(named(APPLICATION_SCOPE))?.cancel()
        stopKoin()

        startDependencyGraph()
    }

    private fun startDependencyGraph() {
        startKoin {
            androidContext(this@ShipWingApplication)
            workManagerFactory()
            modules(shipWingModule)
        }
    }

    companion object {
        private const val APPLICATION_SCOPE = "applicationScope"
    }
}
