package com.tomasrepcik.shipwing.testing

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.test.platform.app.InstrumentationRegistry
import com.tomasrepcik.shipwing.storeapps.AndroidInstalledPackageProvider
import com.tomasrepcik.shipwing.storeapps.StoreAppPackage
import com.tomasrepcik.shipwing.storeapps.manage.AppInstallationState
import com.tomasrepcik.shipwing.storeapps.manage.ManageStoreAppUseCase
import org.junit.Assert.assertEquals
import org.koin.core.context.GlobalContext

internal class AndroidInstallerRobot(private val compose: ComposeTestRule) {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val automation get() = instrumentation.uiAutomation
    private val installed = AndroidInstalledPackageProvider(context)

    fun version(target: StoreAppPackage) = installed.installedVersion(target.storeAppPackageId.packageName)?.code

    fun assertVersion(target: StoreAppPackage, expected: Long?) {
        assertEquals(expected, version(target))
    }

    fun confirmInstall(target: StoreAppPackage) = answerAndroidInstaller(target, "Install")
    fun confirmUpdate(target: StoreAppPackage) = answerAndroidInstaller(target, "Update")
    fun cancel(target: StoreAppPackage) = answerAndroidInstaller(target, "Cancel")

    fun leaveInstallPermissionOff() {
        compose.waitUntil(15_000) { automation.rootInActiveWindow?.packageName == "com.android.settings" }
        check(automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
    }

    fun confirmFixtureRemoval() {
        compose.waitUntil(20_000) {
            val window = automation.rootInActiveWindow ?: return@waitUntil false
            if (window.packageName !in INSTALLERS) return@waitUntil false
            if (window.findAccessibilityNodeInfosByText(FIXTURE_NAME).isEmpty()) return@waitUntil false
            val button = window.findButton("Uninstall") ?: window.findButton("OK")
            button?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        }
    }

    fun awaitFailureBeforeInstallation(target: StoreAppPackage) {
        val operations = GlobalContext.get().get<ManageStoreAppUseCase>().operations
        compose.waitUntil(15_000) {
            automation.rootInActiveWindow?.let { declineNotificationPermission(it) }
            operations.value[target.storeAppPackageId] is AppInstallationState.Failed
        }
    }

    private fun declineNotificationPermission(window: AccessibilityNodeInfo) {
        if (window.packageName !in PERMISSION_CONTROLLERS) return
        val deny = window.findButton("Don’t allow") ?: window.findButton("Don't allow")
        deny?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun answerAndroidInstaller(target: StoreAppPackage, label: String) {
        val operations = GlobalContext.get().get<ManageStoreAppUseCase>().operations
        compose.waitUntil(300_000) {
            val failure = operations.value[target.storeAppPackageId] as? AppInstallationState.Failed
            if (failure != null) {
                error("Installation stopped before confirmation (${failure.error.code}). Check ShipWing diagnostics.")
            }
            val window = automation.rootInActiveWindow ?: return@waitUntil false
            when (window.packageName.toString()) {
                in PERMISSION_CONTROLLERS -> {
                    declineNotificationPermission(window)
                    false
                }
                in INSTALLERS -> {
                    val sessions = context.packageManager.packageInstaller.mySessions
                    val expected = sessions.any { it.appPackageName == target.storeAppPackageId.packageName }
                    expected && window.findButton(label)?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
                }
                else -> false
            }
        }
    }

    private fun AccessibilityNodeInfo.findButton(label: String) = findNode { node ->
        node.isClickable && node.isEnabled && node.text?.toString().equals(label, ignoreCase = true)
    }

    private companion object {
        val PERMISSION_CONTROLLERS = setOf(
            "com.google.android.permissioncontroller",
            "com.android.permissioncontroller",
        )
        val INSTALLERS = setOf("com.google.android.packageinstaller", "com.android.packageinstaller")
    }
}
