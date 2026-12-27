package com.tomasrepcik.shipwing.downloads.installation

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.IntentCompat
import com.tomasrepcik.shipwing.downloads.DownloadedApkSet
import com.tomasrepcik.shipwing.downloads.PACKAGE_OPERATION_CANCELLED_CONTEXT
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.recordFailure
import com.tomasrepcik.shipwing.platform.runAsAppResult
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.platform.security.StoredApkFileStore
import com.tomasrepcik.shipwing.platform.then
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

internal class AndroidPackageInstaller(
    context: Context,
    private val localApkFiles: StoredApkFileStore,
    private val confirmations: PackageConfirmationRequests,
    private val callbacks: PackageInstallationCallbacks,
) : DownloadedBuildInstaller {
    private val applicationContext = context.applicationContext
    private val packageInstaller = applicationContext.packageManager.packageInstaller

    override fun isShipWingPackage(packageName: String): Boolean = packageName == applicationContext.packageName

    override suspend fun uninstall(packageName: String): AppResult<Unit> {
        val packageUninstallResult = runSuspendAsAppResult(::createPackageOperationError) {
            startPackageOperationAndAwaitResult("uninstall-${UUID.randomUUID()}") { resultIntentSender ->
                packageInstaller.uninstall(packageName, resultIntentSender)
            }
        }
        return packageUninstallResult.toPackageOperationResult("Package uninstall failed or was cancelled")
    }

    override suspend fun install(
        downloadedApkSet: DownloadedApkSet,
    ): AppResult<Unit> {
        if (!applicationContext.packageManager.canRequestPackageInstalls()) {
            return AppResult.Failure(AppError(
                AppErrorCode.FORBIDDEN, "Allow ShipWing to install apps",
                context = mapOf("operation" to "installation", "installPermissionRequired" to "true"),
            ))
        }
        val packageName = downloadedApkSet.storeAppPackageId.packageName
        return packageInstaller.createAndOpenInstallSession(packageName).then { opened ->
            installAndClose(opened, downloadedApkSet)
        }
    }

    private suspend fun installAndClose(opened: OpenInstallSession, apks: DownloadedApkSet): AppResult<Unit> {
        var result: AppResult<Unit>? = null
        try {
            result = opened.session.use { stageAndCommit(opened, apks) }
        } finally {
            if (result !is AppResult.Success) packageInstaller.abandonIncompleteSession(opened.id)
        }
        return result
    }

    private suspend fun stageAndCommit(opened: OpenInstallSession, apks: DownloadedApkSet): AppResult<Unit> =
        writeApksToSession(opened.session, apks).then { commitInstallSession(opened) }

    private suspend fun commitInstallSession(installSession: OpenInstallSession): AppResult<Unit> {
        val commitResult = runSuspendAsAppResult(::createPackageOperationError) {
            startPackageOperationAndAwaitResult(
                operationKey = "install-${UUID.randomUUID()}",
                sessionId = installSession.id,
            ) { resultIntentSender -> installSession.session.commit(resultIntentSender) }
        }
        return commitResult.toPackageOperationResult("PackageInstaller rejected the APK set")
    }

    private fun writeApksToSession(
        installSession: PackageInstaller.Session,
        downloadedApkSet: DownloadedApkSet,
    ): AppResult<Unit> {
        downloadedApkSet.storedApkFileKeys.forEachIndexed { apkIndex, localApkFileKey ->
            val apkWriteResult = localApkFiles.read(localApkFileKey) { decryptedApkStream ->
                runAsAppResult(::createPackageOperationError) {
                    installSession.openWrite("split-$apkIndex.apk", 0, -1).use { installOutputStream ->
                        decryptedApkStream.copyTo(installOutputStream)
                        installSession.fsync(installOutputStream)
                    }
                    Unit
                }
            }
            if (apkWriteResult is AppResult.Failure) return apkWriteResult
        }

        return AppResult.Success(Unit)
    }

    private suspend fun startPackageOperationAndAwaitResult(
        operationKey: String,
        sessionId: Int? = null,
        startPackageOperation: (IntentSender) -> Unit,
    ): PackageOperationStatus {
        val resultIntentSender = createPackageResultPendingIntent(operationKey).intentSender
        val pendingPackageOperation = CompletableDeferred<PackageOperationStatus>()
        val registered = callbacks.register(operationKey) { intent ->
            handlePackageOperationResult(intent, pendingPackageOperation)
        }
        if (!registered) return packageOperationCollision()

        val sessionCompletion = sessionId?.let { id ->
            SuccessfulInstallSessionCallback(id) {
                pendingPackageOperation.complete(PackageOperationStatus(PackageInstaller.STATUS_SUCCESS, null))
            }
        }
        return try {
            startAndAwaitResult(sessionCompletion, resultIntentSender, pendingPackageOperation, startPackageOperation)
        } finally {
            callbacks.remove(operationKey)
            pendingPackageOperation.cancel()
            sessionCompletion?.let(packageInstaller::unregisterSessionCallback)
        }
    }

    private suspend fun startAndAwaitResult(
        callback: PackageInstaller.SessionCallback?,
        sender: IntentSender,
        result: CompletableDeferred<PackageOperationStatus>,
        start: (IntentSender) -> Unit,
    ): PackageOperationStatus {
        if (callback != null) packageInstaller.registerSessionCallback(callback, Handler(Looper.getMainLooper()))
        start(sender)
        return withTimeoutOrNull(PACKAGE_OPERATION_TIMEOUT_MILLIS) { result.await() }
            ?: PackageOperationStatus(PackageInstaller.STATUS_FAILURE, null, timedOut = true)
    }

    private fun createPackageResultPendingIntent(operationKey: String): PendingIntent {
        val packageResultIntent = Intent(PACKAGE_RESULT_ACTION)
            .setClass(applicationContext, PackageInstallationReceiver::class.java)
            .putExtra(OPERATION_KEY_EXTRA, operationKey)
        return PendingIntent.getBroadcast(
            applicationContext,
            operationKey.hashCode(),
            packageResultIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
    }

    private fun handlePackageOperationResult(intent: Intent, result: CompletableDeferred<PackageOperationStatus>) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status != PackageInstaller.STATUS_PENDING_USER_ACTION) {
            val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
            result.complete(PackageOperationStatus(status, message))
            return
        }

        val confirmation = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
        val failed = PackageOperationStatus(PackageInstaller.STATUS_FAILURE, null)
        if (confirmation == null) {
            result.complete(failed)
            return
        }
        confirmations.show(confirmation, onFailure = { result.complete(failed) }, isActive = { result.isActive })
    }
}

private data class PackageOperationStatus(val status: Int, val message: String?, val timedOut: Boolean = false)

private fun packageOperationCollision() = PackageOperationStatus(
    status = PackageInstaller.STATUS_FAILURE_CONFLICT,
    message = "Package operation identifier collision",
)

private data class OpenInstallSession(
    val id: Int,
    val session: PackageInstaller.Session,
)

private fun AppResult<PackageOperationStatus>.toPackageOperationResult(defaultMessage: String): AppResult<Unit> {
    if (this is AppResult.Failure) return this

    val operationStatus = (this as AppResult.Success).value
    if (operationStatus.timedOut) {
        return AppResult.Failure(
            AppError(
                code = AppErrorCode.TIMEOUT,
                diagnosticMessage = "Android did not complete the package operation",
                context = mapOf("operation" to "installation", "responseReason" to "INSTALLER_TIMEOUT"),
                isRetryable = true,
            ),
        )
    }

    val failureMessage = operationStatus.message ?: defaultMessage
    return when (operationStatus.status) {
        PackageInstaller.STATUS_SUCCESS -> AppResult.Success(Unit)
        PackageInstaller.STATUS_FAILURE_ABORTED ->
            AppResult.Failure(createPackageOperationError(failureMessage, cancelled = true))
        else -> AppResult.Failure(createPackageOperationError(failureMessage))
    }
}

private fun createPackageOperationError(throwable: Throwable): AppError =
    createPackageOperationError(throwable.message ?: "Package operation failed", cause = throwable)

private fun createPackageOperationError(
    message: String,
    cancelled: Boolean = false,
    cause: Throwable? = null,
) = AppError(
    code = if (cancelled) AppErrorCode.CONFLICT else AppErrorCode.VALIDATION,
    diagnosticMessage = "Package operation failed: $message",
    cause = cause,
    context = mapOf(
        "operation" to "packageInstall",
        PACKAGE_OPERATION_CANCELLED_CONTEXT to cancelled.toString(),
    ),
)

private const val PACKAGE_RESULT_ACTION = "com.tomasrepcik.shipwing.PACKAGE_RESULT"

private const val PACKAGE_OPERATION_TIMEOUT_MILLIS = 300_000L

private suspend fun PackageInstaller.createAndOpenInstallSession(packageName: String): AppResult<OpenInstallSession> =
    runSuspendAsAppResult(::createPackageOperationError) {
        val parameters = createInstallSessionParameters(packageName)
        val sessionId = createSession(parameters)
        var opened: OpenInstallSession? = null
        try {
            opened = OpenInstallSession(sessionId, openSession(sessionId))
        } finally {
            if (opened == null) abandonIncompleteSession(sessionId)
        }
        opened
    }

private fun PackageInstaller.abandonIncompleteSession(sessionId: Int) {
    runAsAppResult(::createPackageOperationError) { abandonSession(sessionId) }
        .recordFailure("abandonInstallSession")
}

private fun createInstallSessionParameters(packageName: String) =
    PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
        setAppPackageName(packageName)
        setInstallReason(PackageManager.INSTALL_REASON_USER)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
        }
    }
