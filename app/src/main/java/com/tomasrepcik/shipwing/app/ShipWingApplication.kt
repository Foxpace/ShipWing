package com.tomasrepcik.shipwing.app

import android.app.Application
import com.tomasrepcik.shipwing.app.di.DatabaseInitialization
import com.tomasrepcik.shipwing.app.di.shipWingModule
import com.tomasrepcik.shipwing.core.work.WorkScheduler
import com.tomasrepcik.shipwing.feature.applications.domain.usecase.SyncCatalogUseCase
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
        WorkScheduler.schedule(this)
        val initialization = getKoin().get<DatabaseInitialization>()
        if (initialization.databaseOrNull() != null) {
            val applicationScope = getKoin().get<CoroutineScope>(named(APPLICATION_SCOPE))
            val syncCatalog = getKoin().get<SyncCatalogUseCase>()
            applicationScope.launch { syncCatalog() }
        }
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
