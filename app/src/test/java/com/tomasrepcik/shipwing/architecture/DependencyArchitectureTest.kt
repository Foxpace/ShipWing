package com.tomasrepcik.shipwing.architecture

import com.tngtech.archunit.core.domain.JavaClass
import com.tomasrepcik.shipwing.architecture.ShipWingClasses.all
import org.junit.Assert.assertTrue
import org.junit.Test
import com.tomasrepcik.shipwing.R
import com.tomasrepcik.shipwing.app.MainActivity
import com.tomasrepcik.shipwing.app.navigation.BuildNavigationTarget

class DependencyArchitectureTest {
    private val composeFiles = ShipWingClasses.composables.map { it.owner.sourceFile }.toSet()
    private val ui = all.filter { it.sourceFile in composeFiles }
    private val viewModels = ShipWingClasses.viewModels.mapTo(mutableSetOf()) { it.name }
    private val screenContracts = ShipWingClasses.viewModels.flatMap { model ->
        listOf("UiState", "Action", "Effect").map { suffix -> model.featureName + suffix }
    }.toSet()
    private val useCases = all.filter { it.simpleName.endsWith("UseCase") }
    private val repositories = all.filter { it.simpleName.endsWith("Repository") }

    @Test
    fun `Given Compose UI when reading data then screens and routes cannot bypass the ViewModel`() {
        // GIVEN
        val contracts = all.filter { it.ownerName in screenContracts }

        // WHEN
        val violations = (ui + contracts).dependenciesMatching { target ->
            target.isInfrastructure() || target.isRepository() || target.ownerName.endsWith("UseCase")
        }

        // THEN
        assertNoViolations("Send a typed action to the ViewModel instead of accessing data from Compose", violations)
    }

    @Test
    fun `Given reusable Compose UI when rendering then ViewModels and navigation stay in the root`() {
        // GIVEN
        val screens = ui.filterNot { it.isUiRoot() }

        // WHEN
        val violations = screens.dependenciesMatching { target ->
            target.ownerName in viewModels || target.inPackages("org.koin", "androidx.lifecycle", "androidx.navigation")
        }

        // THEN
        assertNoViolations("Pass state and callbacks to Compose children", violations)
    }

    @Test
    fun `Given ViewModels when coordinating work then they stay independent of storage transport and Android UI`() {
        // GIVEN
        val models = ShipWingClasses.viewModels.withNestedClasses()

        // WHEN
        val violations = models.dependenciesMatching { target ->
            target.isInfrastructure() || target.isUiDependency() || target.isRepositoryAdapter() ||
                target.sourceFile in composeFiles || target.ownerName in viewModels
        }

        // THEN
        assertNoViolations("Inject a repository contract, use case or platform port into the ViewModel", violations)
    }

    @Test
    fun `Given use cases and repository contracts when resolving their dependencies then they remain independent`() {
        // GIVEN
        val contracts = repositories.filter { it.isInterface }
        val domain = (useCases + contracts).withNestedClasses()
        check(useCases.isNotEmpty() && contracts.isNotEmpty()) { "Missing use cases or repository interfaces" }

        // WHEN
        val violations = domain.dependenciesMatching { target ->
            target.isInfrastructure() || target.isPresentation() || target.isRepositoryAdapter()
        }

        // THEN
        assertNoViolations("Keep use cases and repository contracts free of UI and implementation types", violations)
    }

    @Test
    fun `Given repositories when accessing data then they cannot depend on presentation or call use cases`() {
        // GIVEN
        val dataAccess = repositories.withNestedClasses()

        // WHEN
        val violations = dataAccess.dependenciesMatching {
            it.isScreenType() || it.ownerName.endsWith("UseCase") || it.inPackages("androidx.compose")
        }

        // THEN
        assertNoViolations("Move workflow and screen decisions out of repositories", violations)
    }

    private fun List<JavaClass>.withNestedClasses(): List<JavaClass> {
        val owners = mapTo(mutableSetOf()) { it.name }
        return all.filter { it.ownerName in owners }
    }

    private fun List<JavaClass>.dependenciesMatching(forbidden: (JavaClass) -> Boolean): List<String> {
        check(isNotEmpty()) { "No production classes matched this rule" }
        return flatMap { it.directDependenciesFromSelf }
            // The Compose compiler adds this annotation to ordinary Kotlin classes too.
            .filterNot { dependency ->
                dependency.sourceCodeLocation.lineNumber == 0 &&
                    dependency.targetClass.inPackages("androidx.compose.runtime.internal")
            }
            .filter { it.originClass.ownerName != it.targetClass.ownerName }
            .filter { forbidden(it.targetClass) }
            .map { "${it.originClass.ownerName} -> ${it.targetClass.name} ${it.sourceCodeLocation}" }
            .distinct()
            .sorted()
    }

    private fun assertNoViolations(rule: String, violations: List<String>) {
        assertTrue(violations.joinToString("\n", prefix = "$rule\n"), violations.isEmpty())
    }

    private fun JavaClass.isUiRoot() =
        sourceFile.endsWith("Route.kt") ||
            sourceFile.endsWith("/${MainActivity::class.java.simpleName}.kt") ||
            packageName == BuildNavigationTarget::class.java.packageName

    private fun JavaClass.isScreenType() =
        ownerName in viewModels || sourceFile in composeFiles || ownerName in screenContracts

    private fun JavaClass.isPresentation() =
        isScreenType() || isUiDependency() || inPackages("androidx.lifecycle") ||
            ownerName == R::class.java.name

    private fun JavaClass.isUiDependency() =
        inPackages("android", "androidx.compose", "androidx.navigation", "androidx.fragment", "org.koin")

    private fun JavaClass.isInfrastructure() =
        inPackages("androidx.room", "androidx.sqlite", "retrofit2", "okhttp3", "java.io", "java.nio.file") ||
            ".storage." in name || ".database." in name || isAdapterType()

    private fun JavaClass.isAdapterType(): Boolean {
        if (!name.startsWith("${ShipWingClasses.appPackage}.")) return false
        return listOf("Dao", "Dto", "Entity", "Service", "DataSource").any { ownerName.endsWith(it) }
    }

    private fun JavaClass.isRepository() =
        ownerName.endsWith("Repository") || isRepositoryAdapter()

    private fun JavaClass.isRepositoryAdapter() =
        !isInterface && allRawInterfaces.any { it.simpleName.endsWith("Repository") }

    private fun JavaClass.inPackages(vararg names: String) =
        names.any { packageName == it || packageName.startsWith("$it.") }
}
