package com.tomasrepcik.shipwing.feature.downloads.data.repository

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.security.EncryptedArtifactStore
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadEntity
import com.tomasrepcik.shipwing.feature.downloads.data.local.artifactKeys
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred

internal class AndroidPackageInstaller(
    context: Context,
    private val artifacts: EncryptedArtifactStore,
) {
    private val applicationContext = context.applicationContext
    private val installer = applicationContext.packageManager.packageInstaller
    private val pendingOperations = ConcurrentHashMap<String, CompletableDeferred<PackageOperationStatus>>()

    init {
        registerResultReceiver()
    }

    fun isOwnPackage(packageName: String): Boolean = packageName == applicationContext.packageName

    suspend fun install(download: DownloadEntity): AppResult<Unit> {
        val openedArtifacts = mutableListOf<java.io.InputStream>()
        download.artifactKeys().forEach { key ->
            when (val opened = artifacts.open(key)) {
                is AppResult.Success -> openedArtifacts += opened.value
                is AppResult.Failure -> {
                    openedArtifacts.forEach(java.io.InputStream::close)
                    return opened
                }
            }
        }
        val committed = suspendAppResultOf(::packageOperationError) {
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(download.packageName)
                setInstallReason(PackageManager.INSTALL_REASON_USER)
            }
            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                openedArtifacts.forEachIndexed { index, input ->
                    input.use { decrypted ->
                        session.openWrite("split-$index.apk", 0, -1).use { output ->
                            decrypted.copyTo(output)
                            session.fsync(output)
                        }
                    }
                }
                awaitOperation("install-$sessionId") { sender -> session.commit(sender) }
            }
        }
        openedArtifacts.forEach(java.io.InputStream::close)
        return committed.operationResult("PackageInstaller rejected the APK set")
    }

    suspend fun uninstall(packageName: String): AppResult<Unit> {
        val operation = suspendAppResultOf(::packageOperationError) {
            awaitOperation("uninstall-${UUID.randomUUID()}") { sender -> installer.uninstall(packageName, sender) }
        }
        return operation.operationResult("Package uninstall failed or was cancelled")
    }

    private suspend fun awaitOperation(
        operationKey: String,
        start: (android.content.IntentSender) -> Unit,
    ): PackageOperationStatus {
        val deferred = CompletableDeferred<PackageOperationStatus>()
        check(pendingOperations.putIfAbsent(operationKey, deferred) == null) {
            "Package operation identifier collision"
        }
        return try {
            start(resultIntent(operationKey).intentSender)
            deferred.await()
        } finally {
            pendingOperations.remove(operationKey)
        }
    }

    private fun resultIntent(operationKey: String): PendingIntent {
        val intent = Intent(PACKAGE_RESULT_ACTION)
            .setPackage(applicationContext.packageName)
            .putExtra(OPERATION_KEY_EXTRA, operationKey)
        return PendingIntent.getBroadcast(
            applicationContext,
            operationKey.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
    }

    private fun registerResultReceiver() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val operationKey = intent.getStringExtra(OPERATION_KEY_EXTRA) ?: return
                val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
                if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                    confirmationIntent(intent)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)?.let(context::startActivity)
                } else {
                    pendingOperations[operationKey]?.complete(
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

    private fun confirmationIntent(intent: Intent): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_INTENT)
        }
}

private data class PackageOperationStatus(val status: Int, val message: String?)

private fun AppResult<PackageOperationStatus>.operationResult(defaultMessage: String): AppResult<Unit> = when (this) {
    is AppResult.Failure -> this
    is AppResult.Success -> when (value.status) {
        PackageInstaller.STATUS_SUCCESS -> AppResult.Success(Unit)
        PackageInstaller.STATUS_FAILURE_ABORTED -> AppResult.Failure(
            packageOperationError(value.message ?: defaultMessage, cancelled = true),
        )
        else -> AppResult.Failure(packageOperationError(value.message ?: defaultMessage))
    }
}

private fun packageOperationError(throwable: Throwable): AppError =
    packageOperationError(throwable.message ?: "Package operation failed", cause = throwable)

private fun packageOperationError(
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

internal const val PACKAGE_OPERATION_CANCELLED_CONTEXT = "cancelled"
private const val PACKAGE_RESULT_ACTION = "com.tomasrepcik.shipwing.PACKAGE_RESULT"
private const val OPERATION_KEY_EXTRA = "operationKey"
