package com.tomasrepcik.shipwing.architecture

import com.tngtech.archunit.core.domain.JavaMethodCall
import com.tomasrepcik.shipwing.app.LibraryLogging
import com.tomasrepcik.shipwing.app.di.DatabaseInitialization
import com.tomasrepcik.shipwing.platform.AppLogger
import com.tomasrepcik.shipwing.platform.DefaultDispatchersProvider
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertTrue
import org.junit.Test

class InfrastructureArchitectureTest {
    @Test
    fun `Given production code when writing logs then only the shared logging system accesses loggers`() {
        // GIVEN
        val logger = AppLogger::class.java.name
        val adapters = LibraryLogging::class.java.name

        // WHEN
        val violations = ShipWingClasses.calls.filter { call ->
            when (call.target.owner.name) {
                android.util.Log::class.java.name -> call.originOwner.ownerName != logger
                java.util.logging.Logger::class.java.name -> call.originOwner.ownerName != adapters
                else -> false
            }
        }

        // THEN
        assertTrue("Use AppLogger instead of $violations", violations.isEmpty())
    }

    @Test
    fun `Given production code when reading the time then the clock comes from the composition root`() {
        // GIVEN
        val outsideRoot = ShipWingClasses.calls.filterNot {
            it.originOwner.packageName == DatabaseInitialization::class.java.packageName
        }

        // WHEN
        val violations = outsideRoot.filter { it.readsSystemTime() }

        // THEN
        assertTrue("Use the injected Clock instead of $violations", violations.isEmpty())
    }

    @Test
    fun `Given production code when choosing a dispatcher then only the provider reads global dispatchers`() {
        // GIVEN
        val outsideProvider = ShipWingClasses.calls.filterNot {
            it.originOwner.ownerName == DefaultDispatchersProvider::class.java.name
        }

        // WHEN
        val violations = outsideProvider.filter { it.target.owner.isEquivalentTo(Dispatchers::class.java) }

        // THEN
        assertTrue("Use the injected DispatchersProvider instead of $violations", violations.isEmpty())
    }

    private fun JavaMethodCall.readsSystemTime(): Boolean = when (target.owner.name) {
        Clock::class.java.name -> target.name.startsWith("system")
        Instant::class.java.name -> target.name == "now" && target.rawParameterTypes.isEmpty()
        else -> false
    }
}
