package com.tomasrepcik.shipwing.core.database

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.DispatchersProvider
import com.tomasrepcik.shipwing.core.security.DataEncryption
import com.tomasrepcik.shipwing.core.security.EncryptionKey
import java.security.SecureRandom
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

private val Context.databaseEnvelopeDataStore by preferencesDataStore(name = "shipwing.database.envelope")

class DatabasePassphraseStore(
    context: Context,
    private val encryption: DataEncryption,
    private val dispatchers: DispatchersProvider,
) {
    private val dataStore = context.applicationContext.databaseEnvelopeDataStore

    fun getOrCreate(): AppResult<ByteArray> {
        val envelope = runBlocking(dispatchers.io) { dataStore.data.first()[ENVELOPE_KEY] }
        if (envelope != null) {
            return encryption.decrypt(
                EncryptionKey.DATABASE_PASSPHRASE,
                envelope,
                DataEncryption.associatedData(DATABASE_NAME),
            )
        }
        val passphrase = ByteArray(PASSPHRASE_BYTES).also(SecureRandom()::nextBytes)
        return when (
            val encrypted = encryption.encrypt(
                EncryptionKey.DATABASE_PASSPHRASE,
                passphrase,
                DataEncryption.associatedData(DATABASE_NAME),
            )
        ) {
            is AppResult.Success -> {
                val persisted = runCatching {
                    runBlocking(dispatchers.io) {
                        dataStore.edit { values -> values[ENVELOPE_KEY] = encrypted.value }
                    }
                }
                if (persisted.isSuccess) AppResult.Success(passphrase) else {
                    passphrase.fill(0)
                    AppResult.Failure(persistenceError(persisted.exceptionOrNull()))
                }
            }
            is AppResult.Failure -> encrypted
        }
    }

    fun clear(): AppResult<Unit> {
        val removed = runCatching {
            runBlocking(dispatchers.io) {
                dataStore.edit { values -> values.remove(ENVELOPE_KEY) }
            }
        }
        return if (removed.isFailure) {
            AppResult.Failure(persistenceError(removed.exceptionOrNull()))
        } else {
            encryption.deleteKey(EncryptionKey.DATABASE_PASSPHRASE)
        }
    }

    private fun persistenceError(cause: Throwable?) = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = "Unable to persist encrypted database passphrase",
        cause = cause,
    )

    companion object {
        const val DATABASE_NAME = "shipwing.db"
        private val ENVELOPE_KEY = stringPreferencesKey("passphrase")
        private const val PASSPHRASE_BYTES = 32
    }
}
