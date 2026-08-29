package com.tomasrepcik.shipwing.feature.settings.data.repository

import android.content.Context
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppDiagnostics
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.common.runSuspendAsAppResult
import com.tomasrepcik.shipwing.core.database.DatabasePassphraseStore
import com.tomasrepcik.shipwing.core.database.ShipWingDatabase
import com.tomasrepcik.shipwing.core.security.DataEncryption
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadRepository
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SecureDataEraser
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
