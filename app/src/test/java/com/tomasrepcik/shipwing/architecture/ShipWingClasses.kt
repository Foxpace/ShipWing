package com.tomasrepcik.shipwing.architecture

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import com.tomasrepcik.shipwing.R
import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tomasrepcik.shipwing.app.MainViewModel

internal object ShipWingClasses {
    // Use the app's runtime output. The test classpath also contains fakes in production packages.
    private val domain = MainViewModel::class.java.protectionDomain
    private val appOutput = checkNotNull(domain?.codeSource?.location) { "Cannot locate ShipWing classes" }
    val appPackage: String = R::class.java.packageName
    val all = ClassFileImporter().importUrl(appOutput).filter { it.name.startsWith("$appPackage.") }

    val calls = all.flatMap { it.methodCallsFromSelf }
    val viewModels = all.filter { it.isAssignableTo(ViewModel::class.java) }
    val screenViewModels = viewModels.filterNot { it.isEquivalentTo(MainViewModel::class.java) }
    val composables = all.flatMap { it.methods }.filter { it.isAnnotatedWith(Composable::class.java) }

    init {
        check(screenViewModels.isNotEmpty()) { "No screen ViewModels found in $appOutput" }
        check(composables.isNotEmpty()) { "No Compose UI found in $appOutput" }
    }
}

internal val JavaClass.featureName: String
    get() = name.removeSuffix("ViewModel")

// Kotlin compiles suspend bodies, callback objects and Compose lambdas into additional classes.
internal val JavaClass.ownerName: String
    get() = name.substringBefore('$')

internal val JavaClass.sourceFile: String
    get() = "$packageName/${sourceCodeLocation.sourceFileName}"
