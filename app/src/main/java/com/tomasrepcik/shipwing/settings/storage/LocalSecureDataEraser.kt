package com.tomasrepcik.shipwing.settings.storage

import android.content.Context
import com.tomasrepcik.shipwing.diagnostics.storage.DiagnosticRecorder
import com.tomasrepcik.shipwing.downloads.DownloadRepository
import com.tomasrepcik.shipwing.platform.AppDiagnostics
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.DispatchersProvider
import com.tomasrepcik.shipwing.platform.database.DatabasePassphraseStore
import com.tomasrepcik.shipwing.platform.database.ShipWingDatabase
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.platform.security.DataEncryption
import com.tomasrepcik.shipwing.platform.then
import com.tomasrepcik.shipwing.settings.SecureDataEraser
import kotlinx.coroutines.withContext

class LocalSecureDataEraser(
    private val databaseEraser: LocalDatabaseEraser,
    private val localDownloads: DownloadRepository,
    private val localEncryption: DataEncryption,
    private val dispatchers: DispatchersProvider,
    private val diagnosticRecorder: DiagnosticRecorder,
) : SecureDataEraser {

    override suspend fun eraseAll(): AppResult<Unit> = withContext(dispatchers.io) {
        stopDiagnosticRecording()
        val eraseResult = eraseEncryptedLocalData()
        if (eraseResult is AppResult.Failure) {
            resumeDiagnosticRecording()
        }
        eraseResult
    }

    private suspend fun stopDiagnosticRecording() {
        AppDiagnostics.connectRecorder(null)
        diagnosticRecorder.stop()
    }

    private fun resumeDiagnosticRecording() {
        diagnosticRecorder.start()
        AppDiagnostics.connectRecorder(diagnosticRecorder::record)
    }

    private suspend fun eraseEncryptedLocalData(): AppResult<Unit> =
        localDownloads.eraseAll()
            .then { databaseEraser.erase() }
            .then { localEncryption.deleteAllKeys() }
            .then { clearDiagnosticHistory() }

    private suspend fun clearDiagnosticHistory(): AppResult<Unit> =
        runSuspendAsAppResult(::mapStorageError) { AppDiagnostics.clearRecentIssues() }
}

class LocalDatabaseEraser(
    context: Context,
    private val localDatabase: ShipWingDatabase,
    private val localPassphraseStore: DatabasePassphraseStore,
) {
    private val applicationContext = context.applicationContext

    suspend fun erase(): AppResult<Unit> = clearLocalDatabase()
        .then { closeLocalDatabase() }
        .then { deleteLocalDatabase() }
        .then { localPassphraseStore.clear() }

    private suspend fun clearLocalDatabase(): AppResult<Unit> =
        runSuspendAsAppResult(::mapStorageError) { localDatabase.clearAllTables() }

    private suspend fun closeLocalDatabase(): AppResult<Unit> =
        runSuspendAsAppResult(::mapStorageError) { localDatabase.close() }

    private suspend fun deleteLocalDatabase(): AppResult<Unit> {
        val databaseDeletion = runSuspendAsAppResult(::mapStorageError) {
            applicationContext.deleteDatabase(DatabasePassphraseStore.DATABASE_NAME)
        }
        return databaseDeletion.then { databaseDeleted ->
            if (databaseDeleted) AppResult.Success(Unit) else databaseDeletionFailure()
        }
    }

    private fun databaseDeletionFailure(): AppResult.Failure = AppResult.Failure(
        AppError(
            code = AppErrorCode.STORAGE,
            diagnosticMessage = "Encrypted database could not be deleted",
        ),
    )
}

private fun mapStorageError(throwable: Throwable) = AppError(
    code = AppErrorCode.STORAGE,
    diagnosticMessage = "Complete local data erase failed",
    cause = throwable,
)
