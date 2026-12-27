package com.tomasrepcik.shipwing.testing

import android.app.Application
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.AndroidJUnitRunner
import com.tomasrepcik.shipwing.app.di.DatabaseInitialization
import com.tomasrepcik.shipwing.app.di.shipWingModule
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.database.ShipWingDatabase
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.dsl.module

class ShipWingTestRunner : AndroidJUnitRunner() {
    override fun callApplicationOnCreate(app: Application) {
        val arguments = InstrumentationRegistry.getArguments()
        if (arguments.getString("liveBuildHistory") == "true") {
            check(arguments.getString("class") == LiveBuildHistoryTest::class.java.name)
            // Use the connected account without starting workers or refreshing other apps.
            startKoin {
                androidContext(app)
                modules(shipWingModule)
            }
            return
        }
        if (arguments.getString("liveInstall") == "true") {
            val test = arguments.getString("class").orEmpty()
            val liveTest = test.substringBefore('#') == LiveInstallTest::class.java.name
            val oneScenario = '#' in test && ',' !in test
            check(liveTest && oneScenario) {
                "Run one live installation scenario through scripts/test-play-install.sh"
            }
            super.callApplicationOnCreate(app)
            return
        }

        // Skip production startup, which schedules workers and refreshes the user's Google accounts.
        startKoin {
            androidContext(app)
            modules(shipWingModule, offlinePlayModule, module {
                single<java.time.Clock> { TestClock() }
                single {
                    val database = Room.inMemoryDatabaseBuilder(app, ShipWingDatabase::class.java).build()
                    DatabaseInitialization(AppResult.Success(database))
                }
            })
        }
    }
}
