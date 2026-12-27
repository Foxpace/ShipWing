package com.tomasrepcik.shipwing.testing

import androidx.test.platform.app.InstrumentationRegistry
import com.tomasrepcik.shipwing.downloads.DownloadRepository
import com.tomasrepcik.shipwing.downloads.canInstall
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.storeapps.StoreAppPackage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.koin.core.context.GlobalContext

internal class LiveInstallFixture {
    private val args = InstrumentationRegistry.getArguments()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    val launchText = args.getString("launchText")?.takeIf(String::isNotBlank)

    fun requireLiveRun(expectAccess: Boolean) {
        assumeTrue(args.getString("liveInstall") == "true")
        check(context.packageManager.canRequestPackageInstalls() == expectAccess) {
            "Unexpected install-source setting. Run the emulator test script."
        }
    }

    fun loadTarget(): StoreAppPackage {
        val packageName = checkNotNull(args.getString("targetPackage")?.takeIf(String::isNotBlank))
        check(packageName != context.packageName)
        StoreAppFixture.refreshPlayApps()
        return StoreAppFixture.findApp(packageName, args.getString("accountLabel")?.takeIf(String::isNotBlank))
    }

    fun savedDownload(target: StoreAppPackage): String? = runBlocking {
        val downloads = GlobalContext.get().get<DownloadRepository>().observeDownloads().first()
        check(downloads is AppResult.Success)
        val build = checkNotNull(target.latestBuild)
        downloads.value.firstOrNull { it.canInstall(build) }?.id
    }
}
