package com.tomasrepcik.shipwing.app

import com.tomasrepcik.shipwing.platform.AppLogger as l
import android.app.Application
import android.content.pm.ApplicationInfo
import androidx.work.Configuration
import com.tomasrepcik.shipwing.platform.AppDiagnostics
import com.tomasrepcik.shipwing.diagnostics.storage.DiagnosticRecorder
import com.tomasrepcik.shipwing.app.di.DatabaseInitialization
import com.tomasrepcik.shipwing.app.di.shipWingModule
import com.tomasrepcik.shipwing.platform.WorkScheduler
import com.tomasrepcik.shipwing.storeapps.refresh.RefreshStoreAppsUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.factory.KoinWorkerFactory
import org.koin.core.component.KoinComponent
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.qualifier.named

class ShipWingApplication : Application(), KoinComponent, Configuration.Provider {
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(KoinWorkerFactory())
            .setMinimumLoggingLevel(l.minimumLevel)
            .build()

    override fun onCreate() {
        super.onCreate()
        l.configure(debug = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0)
        LibraryLogging.configure()
        l.i("ShipWing started.")

        startDependencyGraph()
        scheduleBackgroundWork()
        refreshStoreAppsAfterSecureStorageStarts()
    }

    private fun scheduleBackgroundWork() {
        val applicationScope = getKoin().get<CoroutineScope>(named(APPLICATION_SCOPE))
        applicationScope.launch { WorkScheduler.schedule(this@ShipWingApplication) }
    }

    private fun refreshStoreAppsAfterSecureStorageStarts() {
        val initialization = getKoin().get<DatabaseInitialization>()
        if (initialization.databaseOrNull() == null) return

        val applicationScope = getKoin().get<CoroutineScope>(named(APPLICATION_SCOPE))
        val refreshStoreApps = getKoin().get<RefreshStoreAppsUseCase>()

        applicationScope.launch { refreshStoreApps() }
    }

    fun restartDependencyGraph() {
        AppDiagnostics.connectRecorder(null)
        getKoin().getOrNull<CoroutineScope>(named(APPLICATION_SCOPE))?.cancel()
        getKoin().get<DatabaseInitialization>().databaseOrNull()?.close()
        stopKoin()

        startDependencyGraph()
    }

    private fun startDependencyGraph() {
        startKoin {
            logger(LibraryLogging.dependencies)
            androidContext(this@ShipWingApplication)
            modules(shipWingModule)
        }
        val isDatabaseInitialized = getKoin().get<DatabaseInitialization>().databaseOrNull() != null
        if (isDatabaseInitialized) {
            l.d("Encrypted storage is ready.")
            val recorder = getKoin().get<DiagnosticRecorder>()
            recorder.start()
            AppDiagnostics.connectRecorder(recorder::record)
        }
    }

    companion object {
        private const val APPLICATION_SCOPE = "applicationScope"
    }
}
