package com.tomasrepcik.shipwing.settings.storage

import android.content.Context
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppDiagnostics
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.DispatchersProvider
import com.tomasrepcik.shipwing.platform.runSuspendAsAppResult
import com.tomasrepcik.shipwing.platform.database.DatabasePassphraseStore
import com.tomasrepcik.shipwing.platform.database.ShipWingDatabase
import com.tomasrepcik.shipwing.platform.security.DataEncryption
import com.tomasrepcik.shipwing.downloads.DownloadRepository
import com.tomasrepcik.shipwing.settings.SecureDataEraser
import kotlinx.coroutines.withContext

class LocalSecureDataEraser(
    context: Context,
    private val localDatabase: ShipWingDatabase,
    private val localDownloads: DownloadRepository,
    private val localPassphraseStore: DatabasePassphraseStore,
    private val localEncryption: DataEncryption,
    private val dispatchers: DispatchersProvider,
) : SecureDataEraser {
    private val applicationContext = context.applicationContext

    override suspend fun eraseAll(): AppResult<Unit> = withContext(dispatchers.io) {
        runSuspendAsAppResult(::mapStorageError) {
            check(localDownloads.eraseAll() is AppResult.Success) { "Encrypted downloads could not be erased" }

            localDatabase.clearAllTables()
            localDatabase.close()

            check(applicationContext.deleteDatabase(DatabasePassphraseStore.DATABASE_NAME)) {
                "Encrypted database could not be deleted"
            }

            check(localPassphraseStore.clear() is AppResult.Success) {
                "Encrypted database passphrase could not be erased"
            }

            check(localEncryption.deleteAllKeys() is AppResult.Success) {
                "Encryption keys could not be erased"
            }

            AppDiagnostics.clearRecentIssues()
        }
    }

    private fun mapStorageError(throwable: Throwable) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = "Complete local data erase failed",
        cause = throwable,
    )
}
