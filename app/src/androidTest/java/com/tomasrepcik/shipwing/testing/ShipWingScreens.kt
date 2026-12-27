package com.tomasrepcik.shipwing.testing

import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.core.app.ActivityScenario
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import org.junit.rules.TestRule
import com.tomasrepcik.shipwing.app.MainActivity
import com.tomasrepcik.shipwing.storeapps.StoreAppPackage

internal class ShipWingScreens(compose: ComposeTestRule = createEmptyComposeRule()) : TestRule by compose {
    val introduction = IntroductionRobot(compose)
    val apps = ApplicationsRobot(compose)
    val details = ApplicationDetailsRobot(compose)
    val settings = SettingsRobot(compose)
    val accounts = AccountsRobot(compose)
    val onboarding = OnboardingRobot(compose)
    val diagnostics = DiagnosticsRobot(compose)
    val privacyLock = PrivacyLockRobot(compose)
    val error = ErrorScreenRobot(compose)
    val installer = AndroidInstallerRobot(compose)
    val externalApp = ExternalAppRobot()

    fun open(test: ShipWingScreens.() -> Unit) {
        ActivityScenario.launch(MainActivity::class.java).use {
            introduction.skipIfShown()
            test()
        }
    }

    fun install(target: StoreAppPackage) {
        apps.install(target)
        installer.confirmInstall(target)
    }

    fun reinstall(target: StoreAppPackage) {
        apps.reinstall(target)
        installer.confirmUpdate(target)
    }

    fun update(target: StoreAppPackage) {
        apps.update(target)
        installer.confirmUpdate(target)
    }

    fun assertInstalledOnOverview(target: StoreAppPackage) {
        apps.assertInstalled(target)
        installer.assertVersion(target, checkNotNull(target.latestBuild).versionCode)
    }

    fun assertInstalled(target: StoreAppPackage) {
        assertInstalledOnOverview(target)
        apps.openDetails(target)
        details.assertInstalled(checkNotNull(target.latestBuild).versionCode)
    }
}
