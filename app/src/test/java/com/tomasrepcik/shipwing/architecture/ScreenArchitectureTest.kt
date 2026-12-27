package com.tomasrepcik.shipwing.architecture

import com.tngtech.archunit.core.domain.JavaMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenArchitectureTest {
    @Test
    fun `Given screen ViewModels when matching Compose routes then every destination has one root and screen`() {
        // GIVEN
        val destinations = ShipWingClasses.screenViewModels.map { it.featureName }.sorted()

        // WHEN
        val routes = ShipWingClasses.composables.filter { it.name.endsWith("Route") }
        val screens = ShipWingClasses.composables.filter { it.name.endsWith("Screen") }

        // THEN
        assertEquals(destinations, routes.map { it.qualifiedName.removeSuffix("Route") }.sorted())
        for (destination in destinations) {
            val screen = screens.singleOrNull { it.qualifiedName == destination + "Screen" }
            checkNotNull(screen) { "$destination needs one matching @Composable Screen" }
            assertScreenParameters(screen, destination)
        }
    }

    @Test
    fun `Given each route when rendering then it observes its ViewModel with the lifecycle and calls its screen`() {
        // GIVEN
        val routes = ShipWingClasses.composables.filter { it.name.endsWith("Route") }

        // WHEN
        for (route in routes) {
            val feature = route.qualifiedName.removeSuffix("Route")
            val targets = route.methodCallsFromSelf.map { it.target }

            // THEN
            assertTrue("$feature route must read its own state", targets.any {
                it.owner.name == feature + "ViewModel" && it.name == "getState"
            })
            assertTrue("$feature route must use collectAsStateWithLifecycle", targets.any {
                it.owner.packageName == "androidx.lifecycle.compose" && it.name == "collectAsStateWithLifecycle"
            })
            assertTrue("$feature route must render its screen", targets.any {
                it.owner.packageName + "." + it.name == feature + "Screen"
            })
        }
    }

    private fun assertScreenParameters(screen: JavaMethod, feature: String) {
        val parameters = screen.parameterTypes
        assertTrue("$feature screen must receive its UiState", parameters.any { it.name == feature + "UiState" })
        assertTrue("$feature screen must receive (Action) -> Unit", parameters.any { parameter ->
            val types = parameter.allInvolvedRawTypes.map { it.name }
            Function1::class.java.name in types && feature + "Action" in types && Unit::class.java.name in types
        })
    }

    private val JavaMethod.qualifiedName: String get() = owner.packageName + "." + name
}
