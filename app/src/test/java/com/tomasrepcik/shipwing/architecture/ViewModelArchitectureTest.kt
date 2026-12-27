package com.tomasrepcik.shipwing.architecture

import com.tngtech.archunit.core.domain.JavaClass
import kotlin.metadata.KmClass
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmType
import kotlin.metadata.Modality
import kotlin.metadata.Visibility
import kotlin.metadata.isData
import kotlin.metadata.isSuspend
import kotlin.metadata.isVar
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.modality
import kotlin.metadata.visibility
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewModelArchitectureTest {
    @Test
    fun `Given ViewModels when reading the compiled contracts then only typed actions and streams are public`() {
        // GIVEN
        val models = ShipWingClasses.viewModels

        // WHEN
        for (model in models) {
            val type = model.declaration()
            val methods = type.functions.filter { it.visibility != Visibility.PRIVATE }
            val streams = type.properties.filter { it.visibility != Visibility.PRIVATE }

            // THEN
            assertEquals(model.name, listOf("onAction"), methods.map { it.name })
            val action = methods.single()
            assertTrue(model.name, !action.isSuspend)
            assertEquals(Unit::class.qualifiedName, action.returnType.className)
            val input = action.valueParameters.single().type
            assertEquals(model.contract("Action").name, input.className)
            assertEquals(Modality.SEALED, model.contract("Action").declaration().modality)
            assertTrue(model.name, streams.none { it.isVar })
            val actual = streams.associate { property ->
                val type = property.returnType
                val element = type.arguments.single().type
                property.name to (type.className to element?.className)
            }
            assertEquals(model.name, model.expectedStreams(), actual)
        }
    }

    @Test
    fun `Given screen state when checking its properties then it is a read-only data class`() {
        // GIVEN
        val states = ShipWingClasses.viewModels.map { it.contract("UiState").declaration() }

        // WHEN
        for (state in states) {
            val mutable = state.properties.filter { it.isVar || it.returnType.exposesMutableData() }

            // THEN
            assertTrue("${state.name} must be a data class", state.isData)
            assertTrue("${state.name} exposes mutable properties $mutable", mutable.isEmpty())
        }
    }

    private fun JavaClass.declaration(): KmClass {
        val metadata = getAnnotationOfType(Metadata::class.java)
        return (KotlinClassMetadata.readStrict(metadata) as KotlinClassMetadata.Class).kmClass
    }

    private fun JavaClass.contract(suffix: String) =
        ShipWingClasses.all.single { it.name == featureName + suffix }

    private fun JavaClass.expectedStreams() = buildMap {
        put("state", StateFlow::class.qualifiedName to contract("UiState").name)
        val effect = ShipWingClasses.all.find { it.name == featureName + "Effect" } ?: return@buildMap
        assertEquals(Modality.SEALED, effect.declaration().modality)
        put("effects", Flow::class.qualifiedName to effect.name)
    }

    private val KmType.className: String?
        get() = (classifier as? KmClassifier.Class)?.name?.replace('/', '.')

    private fun KmType.exposesMutableData(): Boolean {
        val name = className.orEmpty()
        if (name.startsWith("kotlin.collections.Mutable") || name.endsWith("Array")) return true
        val isStream = name.startsWith(Flow::class.java.packageName) && name.endsWith("Flow")
        return isStream || arguments.any { it.type?.exposesMutableData() == true }
    }
}
