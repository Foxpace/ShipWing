package com.tomasrepcik.shipwing.feature.downloads.data.repository

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.BuildState
import com.tomasrepcik.shipwing.core.model.DownloadState
import com.tomasrepcik.shipwing.core.model.InstallAction
import com.tomasrepcik.shipwing.core.model.InstallResult
import com.tomasrepcik.shipwing.core.security.ArtifactMetadata
import com.tomasrepcik.shipwing.core.security.EncryptedArtifactStore
import com.tomasrepcik.shipwing.feature.applications.data.local.CatalogDao
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadDao
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadEntity
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.InstallationRepository
import com.tomasrepcik.shipwing.feature.history.domain.repository.HistoryRepository
import com.tomasrepcik.shipwing.feature.history.domain.repository.InstallationAttempt
import java.time.Clock
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray

@Suppress("LongParameterList", "TooManyFunctions")
class PackageInstallerInstallationRepository(
    context: Context,
    private val dao: DownloadDao,
    private val catalogDao: CatalogDao,
    private val store: EncryptedArtifactStore,
    private val verifier: ApkSetVerifier,
    private val history: HistoryRepository,
    private val applicationScope: CoroutineScope,
    private val dispatchers: DispatchersProvider,
    private val clock: Clock = Clock.systemUTC(),
) : InstallationRepository {
    private val applicationContext = context.applicationContext
    private val installer = applicationContext.packageManager.packageInstaller
    private val queue = Channel<InstallRequest>(Channel.UNLIMITED)
    private val pendingOperations = ConcurrentHashMap<String, CompletableDeferred<OperationStatus>>()

    init {
        registerResultReceiver()
        applicationScope.launch(dispatchers.io) {
            for (request in queue) process(request)
        }
    }

    override suspend fun enqueue(downloadId: String): AppResult<Unit> = withContext(dispatchers.io) {
        val download = validatedDownload(downloadId) ?: return@withContext missingDownload()
        val action = installAction(download)
        if (action == InstallAction.DOWNGRADE) return@withContext downgradeConfirmation(download)
        queue.send(InstallRequest(download, action))
        AppResult.Success(Unit)
    }

    override suspend fun enqueueConfirmedDowngrade(downloadId: String): AppResult<Unit> =
        withContext(dispatchers.io) {
            val download = validatedDownload(downloadId) ?: return@withContext missingDownload()
            if (download.packageName == applicationContext.packageName) {
                return@withContext AppResult.Failure(
                    AppError(AppErrorCode.CONFLICT, "ShipWing cannot uninstall its own package"),
                )
            }
            if (installAction(download) != InstallAction.DOWNGRADE) {
                return@withContext AppResult.Failure(
                    AppError(AppErrorCode.CONFLICT, "The selected build is no longer a downgrade"),
                )
            }
            queue.send(InstallRequest(download, InstallAction.DOWNGRADE))
            AppResult.Success(Unit)
        }

    private suspend fun process(request: InstallRequest) {
        val verification = verifier.verify(request.download, request.download.encryptedFiles())
        if (verification is AppResult.Failure) {
            persistVerificationFailure(request.download, verification.error)
        }
        val result = when {
            verification is AppResult.Failure -> verification
            request.action == InstallAction.DOWNGRADE -> when (
                val uninstall = uninstall(request.download.packageName)
            ) {
                is AppResult.Success -> createAndCommitSession(request.download, alreadyVerified = true)
                is AppResult.Failure -> uninstall
            }
            else -> createAndCommitSession(request.download, alreadyVerified = true)
        }
        if (result is AppResult.Success) {
            dao.markUsed(request.download.id, clock.millis())
            catalogDao.markInstalled(
                request.download.accountId,
                request.download.packageName,
                request.download.versionCode,
            )
            catalogDao.markReleaseInstalled(
                request.download.accountId,
                request.download.packageName,
                request.download.versionCode,
            )
        }
        record(request, result)
    }

    private suspend fun persistVerificationFailure(download: DownloadEntity, error: AppError) {
        val reason = error.context[ApkSetVerifier.VERIFICATION_REASON_CONTEXT]
            ?.let { value -> ApkVerificationReason.entries.firstOrNull { it.name == value } }
        catalogDao.updateBuildState(
            download.accountId,
            download.packageName,
            download.versionCode,
            BuildState.INCOMPATIBLE.name,
            reason?.explanation ?: "The downloaded APK failed compatibility or integrity verification.",
        )
    }

    private suspend fun createAndCommitSession(
        download: DownloadEntity,
        alreadyVerified: Boolean,
    ): AppResult<Unit> {
        if (!alreadyVerified) {
            val verified = verifier.verify(download, download.encryptedFiles())
            if (verified is AppResult.Failure) return verified
        }
        return suspendAppResultOf(::installationError) {
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(download.packageName)
                setInstallReason(PackageManager.INSTALL_REASON_USER)
            }
            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                download.encryptedFiles().forEachIndexed { index, fileName ->
                    val source = store.open(fileName, download.metadata())
                    val input = (source as? AppResult.Success)?.value
                        ?: throw PackageOperationException("Encrypted APK authentication failed")
                    input.use { decrypted ->
                        session.openWrite("split-$index.apk", 0, -1).use { output ->
                            decrypted.copyTo(output)
                            session.fsync(output)
                        }
                    }
                }
                val operationKey = "install-$sessionId"
                val status = awaitOperation(operationKey) { intentSender -> session.commit(intentSender) }
                status.requireSuccess("PackageInstaller rejected the APK set")
            }
        }
    }

    private suspend fun uninstall(packageName: String): AppResult<Unit> = suspendAppResultOf(::installationError) {
        val operationKey = "uninstall-${UUID.randomUUID()}"
        val status = awaitOperation(operationKey) { intentSender ->
            installer.uninstall(packageName, intentSender)
        }
        status.requireSuccess("Package uninstall failed or was cancelled")
        check(installedVersion(packageName) == null) { "Package removal was not confirmed" }
    }

    private suspend fun awaitOperation(
        operationKey: String,
        start: (android.content.IntentSender) -> Unit,
    ): OperationStatus {
        val deferred = CompletableDeferred<OperationStatus>()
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
                        OperationStatus(status, intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)),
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

    private fun OperationStatus.requireSuccess(defaultMessage: String) {
        if (status == PackageInstaller.STATUS_SUCCESS) return
        if (status == PackageInstaller.STATUS_FAILURE_ABORTED) {
            throw PackageOperationCancelledException(message ?: defaultMessage)
        }
        throw PackageOperationException(message ?: defaultMessage)
    }

    private suspend fun record(request: InstallRequest, result: AppResult<Unit>) {
        val error = (result as? AppResult.Failure)?.error
        history.record(
            InstallationAttempt(
                identity = AppIdentity(AccountId(request.download.accountId), request.download.packageName),
                applicationName = request.download.applicationName,
                track = request.download.track,
                releaseName = "Version ${request.download.versionCode}",
                versionCode = request.download.versionCode,
                action = request.action,
                result = when {
                    result is AppResult.Success -> InstallResult.COMPLETED
                    error?.context?.get(CANCELLED_CONTEXT) == "true" -> InstallResult.CANCELLED
                    else -> InstallResult.FAILED
                },
                error = error,
            ),
        )
    }

    private suspend fun validatedDownload(downloadId: String): DownloadEntity? {
        val download = dao.download(downloadId) ?: return null
        return download.takeIf { entity ->
            entity.state == DownloadState.DOWNLOADED.name && entity.encryptedFiles().isNotEmpty()
        }
    }

    @Suppress("SwallowedException")
    private fun installedVersion(packageName: String): Long? = try {
        PackageInfoCompat.getLongVersionCode(applicationContext.packageManager.getPackageInfo(packageName, 0))
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    private fun installAction(download: DownloadEntity): InstallAction {
        val installed = installedVersion(download.packageName) ?: return InstallAction.INSTALL
        return when {
            download.versionCode > installed -> InstallAction.UPDATE
            download.versionCode == installed -> InstallAction.REINSTALL
            else -> InstallAction.DOWNGRADE
        }
    }

    private fun DownloadEntity.metadata() = ArtifactMetadata(
        accountId,
        packageName,
        versionCode,
        expectedDigest.orEmpty(),
    )

    private fun DownloadEntity.encryptedFiles(): List<String> {
        val manifest = encryptedFileName ?: return emptyList()
        val json = JSONArray(manifest)
        return List(json.length(), json::getString)
    }

    private fun downgradeConfirmation(download: DownloadEntity) = AppResult.Failure(
        AppError(
            AppErrorCode.CONFLICT,
            "Downgrade requires confirmed uninstall before installation",
            context = mapOf(
                "downgradeConfirmationRequired" to "true",
                "packageName" to download.packageName,
            ),
        ),
    )

    private fun missingDownload() = AppResult.Failure(
        AppError(AppErrorCode.NOT_FOUND, "A complete downloaded APK set does not exist"),
    )

    private fun installationError(throwable: Throwable) = AppError(
        code = if (throwable is PackageOperationCancelledException) AppErrorCode.CONFLICT else AppErrorCode.VALIDATION,
        diagnosticMessage = "Package operation failed: ${throwable.message}",
        cause = throwable,
        context = mapOf(
            "operation" to "packageInstall",
            CANCELLED_CONTEXT to (throwable is PackageOperationCancelledException).toString(),
        ),
    )

    private data class InstallRequest(val download: DownloadEntity, val action: InstallAction)

    private data class OperationStatus(val status: Int, val message: String?)

    private class PackageOperationException(message: String) : IllegalStateException(message)

    private class PackageOperationCancelledException(message: String) : IllegalStateException(message)

    private companion object {
        private const val PACKAGE_RESULT_ACTION = "com.tomasrepcik.shipwing.PACKAGE_RESULT"
        private const val OPERATION_KEY_EXTRA = "operationKey"
        private const val CANCELLED_CONTEXT = "cancelled"
    }
}
