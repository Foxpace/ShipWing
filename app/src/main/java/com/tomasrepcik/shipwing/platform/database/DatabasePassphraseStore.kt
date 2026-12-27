package com.tomasrepcik.shipwing.platform.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.DispatchersProvider
import com.tomasrepcik.shipwing.platform.runAsAppResult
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
    private val localStore: DataStore<Preferences> = context.applicationContext.databasePassphraseDataStore,
) {
    private val databaseFile = context.getDatabasePath(DATABASE_NAME)
    private val associatedData = DataEncryption.encodeAssociatedData(DATABASE_NAME)

    fun getOrCreateEncryptedPassphrase(): AppResult<String> {
        val stored = runAsAppResult(::mapPersistenceError) {
            runBlocking(dispatchers.io) { localStore.data.first()[ENCRYPTED_PASSPHRASE_KEY] }
        }
        if (stored is AppResult.Failure) return stored
        val encrypted = (stored as AppResult.Success).value
        return when {
            encrypted != null -> AppResult.Success(encrypted)
            databaseFile.exists() -> AppResult.Failure(
                AppError(
                    AppErrorCode.STORAGE,
                    "Missing passphrase for existing encrypted database",
                    context = mapOf("storageReason" to "MISSING_PASSPHRASE"),
                ),
            )
            else -> createAndSavePassphrase()
        }
    }

    internal fun decrypt(encrypted: String): AppResult<ByteArray> =
        dataEncryption.decrypt(EncryptionKey.DATABASE_PASSPHRASE, encrypted, associatedData)

    private fun createAndSavePassphrase(): AppResult<String> {
        val keyCreation = dataEncryption.createKeyIfMissing(EncryptionKey.DATABASE_PASSPHRASE)
        if (keyCreation is AppResult.Failure) return keyCreation

        val passphrase = ByteArray(PASSPHRASE_BYTES).also(SecureRandom()::nextBytes)
        val encrypted = try {
            dataEncryption.encrypt(EncryptionKey.DATABASE_PASSPHRASE, passphrase, associatedData)
        } finally {
            passphrase.fill(0)
        }
        return when (encrypted) {
            is AppResult.Failure -> encrypted
            is AppResult.Success -> saveIfMissing(encrypted.value)
        }
    }

    private fun saveIfMissing(encrypted: String): AppResult<String> = runAsAppResult(::mapPersistenceError) {
        runBlocking(dispatchers.io) {
            val saved = localStore.edit { values ->
                if (values[ENCRYPTED_PASSPHRASE_KEY] == null) values[ENCRYPTED_PASSPHRASE_KEY] = encrypted
            }
            saved[ENCRYPTED_PASSPHRASE_KEY] ?: encrypted
        }
    }

    fun clear(): AppResult<Unit> {
        val removal = runAsAppResult(::mapPersistenceError) {
            runBlocking(dispatchers.io) { localStore.edit { it.remove(ENCRYPTED_PASSPHRASE_KEY) } }
        }
        if (removal is AppResult.Failure) return removal
        return dataEncryption.deleteKey(EncryptionKey.DATABASE_PASSPHRASE)
    }

    private fun mapPersistenceError(cause: Throwable) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = "Unable to access encrypted database passphrase",
        cause = cause,
    )

    companion object {
        const val DATABASE_NAME = "shipwing.db"
        internal const val PASSPHRASE_BYTES = 32
        private val ENCRYPTED_PASSPHRASE_KEY = stringPreferencesKey("passphrase")
    }
}

// This persisted name must remain stable so existing encrypted databases keep their passphrase.
private const val DATABASE_PASSPHRASE_STORE_NAME = "shipwing.database.envelope"
