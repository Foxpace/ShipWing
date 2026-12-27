package com.tomasrepcik.shipwing.testing

import com.tomasrepcik.shipwing.downloads.DownloadedApkSet
import com.tomasrepcik.shipwing.downloads.PrepareBuildForInstallationUseCase
import com.tomasrepcik.shipwing.downloads.installation.DownloadedBuildInstaller
import com.tomasrepcik.shipwing.downloads.installation.DownloadedBuildVerifier
import com.tomasrepcik.shipwing.downloads.installation.PackageInstallationQueue
import com.tomasrepcik.shipwing.downloads.installation.RecordInstallationAttempt
import com.tomasrepcik.shipwing.history.HistoryRepository
import com.tomasrepcik.shipwing.history.InstallationAttempt
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.storeapps.icons.AppIconRepository
import com.tomasrepcik.shipwing.storeapps.manage.AppInstallationState
import com.tomasrepcik.shipwing.storeapps.manage.InstallationAnswer
import com.tomasrepcik.shipwing.storeapps.manage.InstallationPrompt
import com.tomasrepcik.shipwing.storeapps.manage.ManageStoreAppUseCase
import com.tomasrepcik.shipwing.storeapps.refresh.RefreshStoreAppsUseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent

class AppInstallationFixture(
    dispatcher: CoroutineDispatcher,
    val apps: FakeStoreAppRepository = FakeStoreAppRepository(),
    scope: CoroutineScope = CoroutineScope(dispatcher),
    installResults: List<AppResult<Unit>> = emptyList(),
) {
    val settings = apps.settings
    val downloads = apps.downloads
    val installer = RecordingAppInstaller(installResults)
    val attempts = mutableListOf<InstallationAttempt>()
    val icons = FakeAppIcons()
    private val dispatchers = TestDispatchers(dispatcher)
    private val verifier = object : DownloadedBuildVerifier {
        override fun verifyInstallable(downloadedApkSet: DownloadedApkSet) = AppResult.Success(Unit)
    }
    private val history = object : HistoryRepository {
        override fun observeHistory() = flowOf(AppResult.Success(attempts.toList()))
        override suspend fun record(attempt: InstallationAttempt): AppResult<Unit> {
            attempts += attempt
            return AppResult.Success(Unit)
        }
        override suspend fun cleanup() = AppResult.Success(Unit)
    }
    val useCase = ManageStoreAppUseCase(
        PrepareBuildForInstallationUseCase(apps, downloads), apps, downloads,
        PackageInstallationQueue(downloads, verifier, installer, RecordInstallationAttempt(history, TestClock()),
            dispatchers,
            apps.installedApps),
        settings, scope,
    )
}

fun AppInstallationFixture.currentOperation(id: StoreAppPackageId = TestFixtures.storeAppPackageId) =
    useCase.operations.value.getValue(id)

fun AppInstallationFixture.answer(state: AppInstallationState, approved: Boolean = true) {
    useCase.answerInstallation(InstallationAnswer(state as InstallationPrompt, approved))
}

@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.installWithPermission(fixture: AppInstallationFixture, build: StoreAppBuild = TestFixtures.build()) {
    fixture.useCase.install(build)
    runCurrent()
    val permission = fixture.currentOperation(build.storeAppPackageId)
    check(permission is InstallationPrompt.Permission)
    fixture.answer(permission)
}

class RecordingAppInstaller(private val results: List<AppResult<Unit>>) : DownloadedBuildInstaller {
    val installed = mutableListOf<DownloadedApkSet>()
    val uninstalled = mutableListOf<String>()
    override fun isShipWingPackage(packageName: String) = false
    override suspend fun install(downloadedApkSet: DownloadedApkSet): AppResult<Unit> {
        installed += downloadedApkSet
        return results.getOrElse(installed.lastIndex) { AppResult.Success(Unit) }
    }
    override suspend fun uninstall(packageName: String): AppResult<Unit> {
        uninstalled += packageName
        return AppResult.Success(Unit)
    }
}

class FakeAppIcons : AppIconRepository {
    val requested = mutableListOf<StoreAppPackageId>()
    var bytes: ByteArray? = null
    override suspend fun load(id: StoreAppPackageId): AppResult<ByteArray?> {
        requested += id
        return AppResult.Success(bytes)
    }
}

fun refreshAppsFixture(accounts: FakeAccountRepository, apps: FakeStoreAppRepository = FakeStoreAppRepository()) =
    RefreshStoreAppsUseCase(accounts,
        apps,
        StoreAppBuildNotificationsFixture().useCase,
        FakeSettingsRepository(),
        FakeNetworkPolicy())
