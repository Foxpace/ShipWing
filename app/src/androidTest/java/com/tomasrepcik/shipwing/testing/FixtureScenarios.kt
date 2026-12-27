package com.tomasrepcik.shipwing.testing

import androidx.test.platform.app.InstrumentationRegistry
import com.tomasrepcik.shipwing.storeapps.StoreAppPackage
import org.junit.Assume.assumeFalse

internal fun ShipWingScreens.withFixture(
    build: FixtureBuild = FixtureBuild.FIRST,
    allowInstalls: Boolean = true,
    test: ShipWingScreens.(OfflineInstallFixture) -> Unit,
) {
    assumeFalse(InstrumentationRegistry.getArguments().getString("liveInstall") == "true")
    if (!allowInstalls) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeFalse(context.packageManager.canRequestPackageInstalls())
    }
    OfflineInstallFixture().use { fixture ->
        fixture.prepare(build, allowInstalls)
        open { test(fixture) }
    }
}

internal fun ShipWingScreens.findFixture(): StoreAppPackage =
    StoreAppFixture.findApp(FIXTURE_PACKAGE).also(apps::find)

internal fun ShipWingScreens.installFixture(): StoreAppPackage {
    val target = findFixture()
    install(target)
    assertInstalledOnOverview(target)
    return target
}
