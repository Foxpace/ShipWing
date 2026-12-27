package com.tomasrepcik.shipwing.testing

import androidx.test.platform.app.InstrumentationRegistry
import com.tomasrepcik.shipwing.downloads.DownloadedApkSet
import com.tomasrepcik.shipwing.downloads.installation.AndroidPackageInstaller
import com.tomasrepcik.shipwing.downloads.installation.PackageConfirmationRequests
import com.tomasrepcik.shipwing.downloads.installation.PackageInstallationCallbacks
import com.tomasrepcik.shipwing.downloads.verification.DownloadedApkSetVerifier
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.DefaultDispatchersProvider
import com.tomasrepcik.shipwing.platform.security.AndroidEncryptionKeyProvider
import com.tomasrepcik.shipwing.platform.security.DataEncryption
import com.tomasrepcik.shipwing.platform.security.StoredApkFileKey
import com.tomasrepcik.shipwing.platform.security.StoredApkFileStore
import com.tomasrepcik.shipwing.storeapps.icons.SystemAppIconRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.koin.core.context.GlobalContext

internal class PackageInstallerFixture(
    confirmations: PackageConfirmationRequests = GlobalContext.get().get(),
) : AutoCloseable {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val device = FixtureDevice()
    private val files = StoredApkFileStore(context, DataEncryption(AndroidEncryptionKeyProvider()))
    private val storedKeys = mutableListOf<StoredApkFileKey>()
    private val callbacks = GlobalContext.get().get<PackageInstallationCallbacks>()
    private val icons = SystemAppIconRepository(context, DefaultDispatchersProvider())
    private val verifier = DownloadedApkSetVerifier(context, files)
    val installer = AndroidPackageInstaller(context, files, confirmations, callbacks)
    val app = AndroidTestFixtures.storeAppPackage(FIXTURE_NAME, FIXTURE_PACKAGE)

    suspend fun prepare(): DownloadedApkSet {
        device.prepare()
        return store(FixtureBuild.FIRST)
    }

    suspend fun store(build: FixtureBuild, installedVersion: Long? = null): DownloadedApkSet {
        val id = app.storeAppPackageId
        val key = build.storeIn(files, id.accountId.value)
        storedKeys += key
        return DownloadedApkSet(
            "fixture-${build.code}", id, app.displayName, "internal", build.code, listOf(key), null, installedVersion,
        )
    }

    fun deleteFiles(apkSet: DownloadedApkSet) {
        apkSet.storedApkFileKeys.forEach { key ->
            assertEquals(AppResult.Success(Unit), files.delete(key))
            storedKeys.remove(key)
        }
    }

    suspend fun installedIcon() = (icons.load(app.storeAppPackageId) as AppResult.Success).value

    suspend fun install(apkSet: DownloadedApkSet, confirm: () -> Unit) {
        assertEquals(AppResult.Success(Unit), verifier.verifyInstallable(apkSet))
        confirmOperation(confirm) { installer.install(apkSet) }
    }

    suspend fun uninstall(confirm: () -> Unit) =
        confirmOperation(confirm) { installer.uninstall(FIXTURE_PACKAGE) }

    private suspend fun confirmOperation(confirm: () -> Unit, operation: suspend () -> AppResult<Unit>) =
        coroutineScope {
            val result = async(DefaultDispatchersProvider().io) { withTimeout(30_000) { operation() } }
            confirm()
            assertEquals(AppResult.Success(Unit), result.await())
        }

    override fun close() {
        try {
            storedKeys.forEach { files.delete(it) }
        } finally {
            device.close()
        }
    }
}
