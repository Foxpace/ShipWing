package com.tomasrepcik.shipwing.storeapps.details

import androidx.lifecycle.SavedStateHandle
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.storeapps.ReportedBuildsRepository
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.storeapps.icons.ObserveInstalledIconsUseCase
import com.tomasrepcik.shipwing.testing.AppInstallationFixture
import com.tomasrepcik.shipwing.testing.FakeNetworkPolicy
import com.tomasrepcik.shipwing.testing.FakeStoreAppRepository
import com.tomasrepcik.shipwing.testing.MainDispatcherRule
import com.tomasrepcik.shipwing.testing.TestFixtures
import kotlinx.coroutines.awaitCancellation
import org.junit.Rule

open class ApplicationDetailsFixture {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    protected val storeApps = FakeStoreAppRepository()
    protected val downloads = storeApps.downloads
    protected val settings = storeApps.settings
    protected val network = FakeNetworkPolicy()
    protected var reports: AppResult<Set<Long>> = AppResult.Success(emptySet())
    protected val checked = mutableListOf<Long>()
    protected val available = mutableSetOf<Long>()
    protected var failedCode: Long? = null
    protected var pendingCode: Long? = null
    private val play = object : ReportedBuildsRepository {
        override suspend fun versionCodes(id: StoreAppPackageId) = reports
        override suspend fun hasGeneratedApks(id: StoreAppPackageId, versionCode: Long): AppResult<Boolean> {
            checked += versionCode
            if (versionCode == pendingCode) awaitCancellation()
            if (versionCode == failedCode) return AppResult.Failure(AppError(AppErrorCode.NETWORK, "Offline"))
            return AppResult.Success(versionCode in available)
        }
    }
    protected val fixture = AppInstallationFixture(mainDispatcherRule.dispatcher, storeApps)
    private val currentState get() = sut.state.value
    protected val earlierRange get() = currentState.earlier?.range
    protected val history get() = currentState.history
    protected val sut by lazy {
        ApplicationDetailsViewModel(
            storeAppRepository = storeApps,
            settingsRepository = settings,
            savedStateHandle = SavedStateHandle(
                mapOf(
                    ApplicationDetailsViewModel.ACCOUNT_ID_ARG to TestFixtures.accountId.value,
                    ApplicationDetailsViewModel.PACKAGE_ARG to TestFixtures.storeAppPackageId.packageName,
                ),
            ),
            manageApp = fixture.useCase,
            observeIcons = ObserveInstalledIconsUseCase(fixture.icons),
            observeBuildHistory = ObserveBuildHistoryUseCase(
                storeApps,
                storeApps.installedApps,
                play,
                settings,
                network,
            ),
        )
    }
}
