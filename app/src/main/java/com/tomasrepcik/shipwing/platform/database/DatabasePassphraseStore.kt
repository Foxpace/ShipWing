package com.tomasrepcik.shipwing.platform.database

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.DispatchersProvider
import com.tomasrepcik.shipwing.platform.security.DataEncryption
import com.tomasrepcik.shipwing.platform.security.EncryptionKey
import java.security.SecureRandom
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

private val Context.databasePassphraseDataStore by preferencesDataStore(
    name = DATABASE_PASSPHRASE_STORE_NAME,
)

class DatabasePassphraseStore(
    context: Context,
    private val dataEncryption: DataEncryption,
    private val dispatchers: DispatchersProvider,
) {
    private val localEncryptedPassphraseStore = context.applicationContext.databasePassphraseDataStore

    fun getOrCreate(): AppResult<ByteArray> {
        val localEncryptedPassphrase = runBlocking(dispatchers.io) {
            localEncryptedPassphraseStore.data.first()[ENCRYPTED_PASSPHRASE_KEY]
        }

        if (localEncryptedPassphrase != null) {
            return dataEncryption.decrypt(
                EncryptionKey.DATABASE_PASSPHRASE,
                localEncryptedPassphrase,
                DataEncryption.encodeAssociatedData(DATABASE_NAME),
            )
        }

        val keyCreationResult = dataEncryption.createKeyIfMissing(EncryptionKey.DATABASE_PASSPHRASE)
        if (keyCreationResult is AppResult.Failure) return keyCreationResult

        val newPassphrase = ByteArray(PASSPHRASE_BYTES).also(SecureRandom()::nextBytes)

        return when (
            val encryptedPassphraseResult = dataEncryption.encrypt(
                EncryptionKey.DATABASE_PASSPHRASE,
                newPassphrase,
                DataEncryption.encodeAssociatedData(DATABASE_NAME),
            )
        ) {
            is AppResult.Success -> {
                val localWriteResult = runCatching {
                    runBlocking(dispatchers.io) {
                        localEncryptedPassphraseStore.edit { localPassphraseValues ->
                            localPassphraseValues[ENCRYPTED_PASSPHRASE_KEY] = encryptedPassphraseResult.value
                        }
                    }
                }

                if (localWriteResult.isSuccess) AppResult.Success(newPassphrase) else {
                    newPassphrase.fill(0)
                    AppResult.Failure(mapPersistenceError(localWriteResult.exceptionOrNull()))
                }
            }

            is AppResult.Failure -> encryptedPassphraseResult
        }
    }

    fun clear(): AppResult<Unit> {
        val localRemovalResult = runCatching {
            runBlocking(dispatchers.io) {
                localEncryptedPassphraseStore.edit { localPassphraseValues ->
                    localPassphraseValues.remove(ENCRYPTED_PASSPHRASE_KEY)
                }
            }
        }

        return if (localRemovalResult.isFailure) {
            AppResult.Failure(mapPersistenceError(localRemovalResult.exceptionOrNull()))
        } else {
            dataEncryption.deleteKey(EncryptionKey.DATABASE_PASSPHRASE)
        }
    }

    private fun mapPersistenceError(cause: Throwable?) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = "Unable to persist encrypted database passphrase",
        cause = cause,
    )

    companion object {
        const val DATABASE_NAME = "shipwing.db"
        private val ENCRYPTED_PASSPHRASE_KEY = stringPreferencesKey("passphrase")
        private const val PASSPHRASE_BYTES = 32
    }
}

// This persisted name must remain stable so existing encrypted databases keep their passphrase.
private const val DATABASE_PASSPHRASE_STORE_NAME = "shipwing.database.envelope"
