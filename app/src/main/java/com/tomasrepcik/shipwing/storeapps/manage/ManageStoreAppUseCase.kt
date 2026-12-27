package com.tomasrepcik.shipwing.storeapps.manage

import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.downloads.DownloadRepository
import com.tomasrepcik.shipwing.downloads.PACKAGE_OPERATION_CANCELLED_CONTEXT
import com.tomasrepcik.shipwing.downloads.PrepareBuildForInstallationUseCase
import com.tomasrepcik.shipwing.downloads.installation.PackageChange
import com.tomasrepcik.shipwing.downloads.installation.PackageInstallationQueue
import com.tomasrepcik.shipwing.downloads.removeSavedBuild
import com.tomasrepcik.shipwing.platform.recordFailure
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.map
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.platform.then
import com.tomasrepcik.shipwing.settings.SettingsRepository
import com.tomasrepcik.shipwing.storeapps.StoreAppBuild
import com.tomasrepcik.shipwing.storeapps.StoreAppBuildId
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.storeapps.StoreAppRepository
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

class ManageStoreAppUseCase(
    private val prepareBuild: PrepareBuildForInstallationUseCase,
    private val storeApps: StoreAppRepository,
    private val downloads: DownloadRepository,
    private val packageChanges: PackageInstallationQueue,
    private val settings: SettingsRepository,
    private val applicationScope: CoroutineScope,
) {
    private val mutableOperations = MutableStateFlow<Map<StoreAppPackageId, AppInstallationState>>(emptyMap())
    val operations = mutableOperations.asStateFlow()

    private val jobs = ConcurrentHashMap<StoreAppPackageId, Job>()
    private val approvals = InstallationApprovals(::show)

    fun install(build: StoreAppBuild) {
        val id = build.storeAppPackageId
        val preparing = AppInstallationState.Preparing(build)
        start(id, preparing) {
            if (!approvals.await(InstallationPrompt.Permission(build))) return@start installPermissionDenied()
            show(id, preparing)
            prepareBuild(
                build,
                approveCellular = { size -> approvals.requireApproval(InstallationPrompt.Cellular(build, size)) },
                onProgress = { show(id, AppInstallationState.Downloading(build, it.bytesDownloaded, it.totalBytes)) },
            ).then { downloadId -> installSavedBuild(build, downloadId) }
        }
    }

    fun uninstall(id: StoreAppPackageId) {
        start(id, AppInstallationState.Uninstalling) {
            packageChanges.uninstall(id.packageName).map { AppInstallationState.Uninstalled }
        }
    }

    fun answerInstallation(answer: InstallationAnswer) = approvals.answer(answer)

    suspend fun removeDownload(buildId: StoreAppBuildId): AppResult<Unit> = coroutineScope {
        val id = buildId.storeAppPackageId
        val removal = coroutineContext.job
        if (jobs.putIfAbsent(id, removal) != null) {
            return@coroutineScope AppResult.Failure(AppError(AppErrorCode.CONFLICT, "App operation in progress"))
        }
        try {
            downloads.removeSavedBuild(buildId)
        } finally {
            jobs.remove(id, removal)
        }
    }

    suspend fun stopManaging(accountId: AccountId): AppResult<Unit> {
        jobs.filterKeys { it.accountId == accountId }.values.forEach { it.cancelAndJoin() }
        mutableOperations.update { current -> current.filterKeys { it.accountId != accountId } }
        return downloads.cancelDownloadsForAccount(accountId)
    }

    private suspend fun installSavedBuild(build: StoreAppBuild, downloadId: String): AppResult<AppInstallationState> {
        val id = build.storeAppPackageId
        val installing = AppInstallationState.Installing(build)
        show(id, installing)
        var installation = packageChanges.install(downloadId, build.releaseName, olderBuildApproved = false)
        if (installation == AppResult.Success(PackageChange.AWAITING_DOWNGRADE_APPROVAL)) {
            approvals.requireApproval(InstallationPrompt.Downgrade(build))
            show(id, installing)
            installation = packageChanges.install(downloadId, build.releaseName, olderBuildApproved = true)
        }
        return installation.map {
            rememberDefaultLane(id)
            AppInstallationState.Installed(build)
        }
    }

    private suspend fun rememberDefaultLane(id: StoreAppPackageId) {
        val write = storeApps.observeStoreAppDetails(id).first().then { details ->
            val lane = details.latestBuild?.track
            if (lane == null || details.selectedTrack != null) AppResult.Success(Unit)
            else settings.rememberDefaultTrack(id, lane)
        }
        if (write is AppResult.Failure) write.error.recordFailure("rememberSelectedTrack")
    }

    private fun start(
        id: StoreAppPackageId,
        initial: AppInstallationState,
        change: suspend () -> AppResult<AppInstallationState>,
    ) {
        val job = applicationScope.launch(start = CoroutineStart.LAZY) {
            show(id, initial)
            val operation = runSuspendAsAppResult(::unexpectedOperationError, change).then { it }
            show(id, initial.completed(operation))
        }
        if (jobs.putIfAbsent(id, job) != null) {
            job.cancel()
            return
        }
        job.invokeOnCompletion { failure ->
            if (failure != null) mutableOperations.update { it - id }
            jobs.remove(id, job)
        }
        job.start()
    }

    private fun show(id: StoreAppPackageId, state: AppInstallationState) {
        mutableOperations.update { it + (id to state) }
    }
}

private fun installPermissionDenied() = AppResult.Failure(
    AppError(
        AppErrorCode.FORBIDDEN,
        "Install permission not granted",
        context = mapOf("installPermissionRequired" to "true", "operation" to "installation"),
    ),
)

private fun AppInstallationState.completed(operation: AppResult<AppInstallationState>): AppInstallationState =
    when (operation) {
        is AppResult.Success -> operation.value
        is AppResult.Failure -> if (operation.error.context[PACKAGE_OPERATION_CANCELLED_CONTEXT] == "true") {
            AppInstallationState.Cancelled(build)
        } else {
            operation.error.recordFailure()
            AppInstallationState.Failed(build, operation.error)
        }
    }

private fun unexpectedOperationError(cause: Throwable) = AppError(
    AppErrorCode.UNKNOWN,
    "App operation failed",
    cause,
    mapOf("operation" to "manage app"),
)
