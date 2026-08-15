package com.tomasrepcik.shipwing.core.database

import android.content.Context
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.security.KeystoreCipher
import java.security.SecureRandom

class DatabasePassphraseStore(
    context: Context,
    private val cipher: KeystoreCipher,
) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun getOrCreate(): AppResult<ByteArray> {
        val envelope = preferences.getString(ENVELOPE_KEY, null)
        if (envelope != null) {
            return cipher.decrypt(KeystoreCipher.DATABASE_ALIAS, envelope, KeystoreCipher.aad(DATABASE_NAME))
        }
        val passphrase = ByteArray(PASSPHRASE_BYTES).also(SecureRandom()::nextBytes)
        return when (
            val encrypted = cipher.encrypt(
                KeystoreCipher.DATABASE_ALIAS,
                passphrase,
                KeystoreCipher.aad(DATABASE_NAME),
            )
        ) {
            is AppResult.Success -> {
                val persisted = preferences.edit().putString(ENVELOPE_KEY, encrypted.value).commit()
                if (persisted) AppResult.Success(passphrase) else AppResult.Failure(persistenceError())
            }
            is AppResult.Failure -> encrypted
        }
    }

    fun clear(): AppResult<Unit> {
        val removed = preferences.edit().remove(ENVELOPE_KEY).commit()
        return if (!removed) {
            AppResult.Failure(persistenceError())
        } else {
            cipher.deleteKey(KeystoreCipher.DATABASE_ALIAS)
        }
    }

    private fun persistenceError() = AppError(
        code = AppErrorCode.STORAGE,
        diagnosticMessage = "Unable to persist encrypted database passphrase",
    )

    companion object {
        const val DATABASE_NAME = "shipwing.db"
        private const val PREFERENCES_NAME = "shipwing.database.envelope"
        private const val ENVELOPE_KEY = "passphrase"
        private const val PASSPHRASE_BYTES = 32
    }
}
