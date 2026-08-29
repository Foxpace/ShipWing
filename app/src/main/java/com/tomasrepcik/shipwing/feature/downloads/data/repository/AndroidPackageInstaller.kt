package com.tomasrepcik.shipwing.feature.downloads.data.repository

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.IntentSender
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.runAsAppResult
import com.tomasrepcik.shipwing.core.common.runSuspendAsAppResult
import com.tomasrepcik.shipwing.core.security.StoredApkFileStore
import com.tomasrepcik.shipwing.feature.downloads.domain.model.DownloadedApkSet
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadedBuildInstaller
import com.tomasrepcik.shipwing.feature.downloads.domain.model.PACKAGE_OPERATION_CANCELLED_CONTEXT
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred

internal class AndroidPackageInstaller(
    context: Context,
    private val localApkFiles: StoredApkFileStore,
) : DownloadedBuildInstaller {
    private val applicationContext = context.applicationContext
    private val packageInstaller = applicationContext.packageManager.packageInstaller
    private val pendingPackageOperations = ConcurrentHashMap<String, CompletableDeferred<PackageOperationStatus>>()

    init {
        registerResultReceiver()
    }

    override fun isShipWingPackage(packageName: String): Boolean = packageName == applicationContext.packageName

    override suspend fun install(downloadedApkSet: DownloadedApkSet): AppResult<Unit> =
        commitInstallSession(downloadedApkSet)

    override suspend fun uninstall(packageName: String): AppResult<Unit> {
        val packageUninstallResult = runSuspendAsAppResult(::createPackageOperationError) {
            awaitPackageOperation("uninstall-${UUID.randomUUID()}") { resultIntentSender ->
                packageInstaller.uninstall(packageName, resultIntentSender)
            }
        }
        return packageUninstallResult.toOperationResult("Package uninstall failed or was cancelled")
    }

    private suspend fun commitInstallSession(
        downloadedApkSet: DownloadedApkSet,
    ): AppResult<Unit> {
        val localInstallSessionResult = runSuspendAsAppResult(::createPackageOperationError) {
            val installSessionParameters = createInstallSessionParameters(
                downloadedApkSet.storeAppPackageId.packageName,
            )
            val installSessionId = packageInstaller.createSession(installSessionParameters)
            OpenInstallSession(installSessionId, packageInstaller.openSession(installSessionId))
        }
        if (localInstallSessionResult is AppResult.Failure) return localInstallSessionResult

        val localInstallSession = (localInstallSessionResult as AppResult.Success).value
        return localInstallSession.session.use { installSession ->
            val apkWriteResult = writeApks(
                installSession,
                downloadedApkSet,
            )
            if (apkWriteResult is AppResult.Failure) {
                runCatching(installSession::abandon)
                return apkWriteResult
            }

            val packageCommitResult = runSuspendAsAppResult(::createPackageOperationError) {
                awaitPackageOperation("install-${localInstallSession.id}") { resultIntentSender ->
                    installSession.commit(resultIntentSender)
                }
            }

            packageCommitResult.toOperationResult("PackageInstaller rejected the APK set")
        }
    }

    private fun createInstallSessionParameters(packageName: String) =
        PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(packageName)
            setInstallReason(PackageManager.INSTALL_REASON_USER)
        }

    private fun writeApks(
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

    private suspend fun awaitPackageOperation(
        operationKey: String,
        startPackageOperation: (IntentSender) -> Unit,
    ): PackageOperationStatus {
        val resultIntentSender = createPackageResultIntent(operationKey).intentSender
        val pendingPackageOperation = CompletableDeferred<PackageOperationStatus>()
        check(pendingPackageOperations.putIfAbsent(operationKey, pendingPackageOperation) == null) {
            "Package operation identifier collision"
        }

        return try {
            startAndAwaitOperation(resultIntentSender, pendingPackageOperation, startPackageOperation)
        } finally {
            pendingPackageOperations.remove(operationKey)
        }
    }

    private fun createPackageResultIntent(operationKey: String): PendingIntent {
        val packageResultIntent = Intent(PACKAGE_RESULT_ACTION)
            .setPackage(applicationContext.packageName)
            .putExtra(OPERATION_KEY_EXTRA, operationKey)
        return PendingIntent.getBroadcast(
            applicationContext,
            operationKey.hashCode(),
            packageResultIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
    }

    private fun registerResultReceiver() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val operationKey = intent.getStringExtra(OPERATION_KEY_EXTRA) ?: return
                val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)

                if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                    extractConfirmationIntent(intent)
                        ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        ?.let(context::startActivity)
                } else {
                    pendingPackageOperations[operationKey]?.complete(
                        PackageOperationStatus(status, intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)),
                    )
                }
            }
        }

        val filter = IntentFilter(PACKAGE_RESULT_ACTION)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            applicationContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            applicationContext.registerReceiver(receiver, filter)
        }
    }

    private fun extractConfirmationIntent(intent: Intent): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_INTENT)
        }
}

private data class PackageOperationStatus(val status: Int, val message: String?)

private data class OpenInstallSession(
    val id: Int,
    val session: PackageInstaller.Session,
)

private suspend fun startAndAwaitOperation(
    intentSender: IntentSender,
    deferred: CompletableDeferred<PackageOperationStatus>,
    start: (IntentSender) -> Unit,
): PackageOperationStatus {
    start(intentSender)

    return deferred.await()
}

private fun AppResult<PackageOperationStatus>.toOperationResult(defaultMessage: String): AppResult<Unit> = when (this) {
    is AppResult.Failure -> this
    is AppResult.Success -> when (value.status) {
        PackageInstaller.STATUS_SUCCESS -> AppResult.Success(Unit)
        PackageInstaller.STATUS_FAILURE_ABORTED -> AppResult.Failure(
            createPackageOperationError(value.message ?: defaultMessage, cancelled = true),
        )
        else -> AppResult.Failure(createPackageOperationError(value.message ?: defaultMessage))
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
private const val OPERATION_KEY_EXTRA = "operationKey"
