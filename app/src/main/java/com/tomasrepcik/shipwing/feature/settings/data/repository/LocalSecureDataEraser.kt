package com.tomasrepcik.shipwing.feature.settings.data.repository

import android.content.Context
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.database.DatabasePassphraseStore
import com.tomasrepcik.shipwing.core.database.ShipWingDatabase
import com.tomasrepcik.shipwing.core.security.KeystoreCipher
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadRepository
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SecureDataEraser
import kotlinx.coroutines.withContext

class LocalSecureDataEraser(
    context: Context,
    private val database: ShipWingDatabase,
    private val downloads: DownloadRepository,
    private val passphraseStore: DatabasePassphraseStore,
    private val cipher: KeystoreCipher,
    private val dispatchers: DispatchersProvider,
) : SecureDataEraser {
    private val applicationContext = context.applicationContext

    override suspend fun eraseAll(): AppResult<Unit> = withContext(dispatchers.io) {
        suspendAppResultOf(::storageError) {
            check(downloads.eraseAll() is AppResult.Success) { "Encrypted downloads could not be erased" }
            database.clearAllTables()
            database.close()
            check(applicationContext.deleteDatabase(DatabasePassphraseStore.DATABASE_NAME)) {
                "Encrypted database could not be deleted"
            }
            check(passphraseStore.clear() is AppResult.Success) { "Database key envelope could not be erased" }
            check(cipher.deleteKey(KeystoreCipher.CREDENTIAL_ALIAS) is AppResult.Success) {
                "Credential encryption key could not be erased"
            }
            check(cipher.deleteKey(KeystoreCipher.ARTIFACT_ALIAS) is AppResult.Success) {
                "Artifact encryption key could not be erased"
            }
        }
    }

    private fun storageError(throwable: Throwable) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = "Complete local data erase failed",
        cause = throwable,
    )
}
