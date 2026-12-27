package com.tomasrepcik.shipwing.platform.database

import android.database.sqlite.SQLiteException
import com.tomasrepcik.shipwing.platform.AppResult
import net.zetetic.database.sqlcipher.SQLiteConnection
import net.zetetic.database.sqlcipher.SQLiteDatabaseHook
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

internal class SqlCipherConnectionKey(
    private val decryptPassphrase: () -> AppResult<ByteArray>,
) : SQLiteDatabaseHook {
    // SQLCipher 4.22 shares this array across the pool and serializes connection opens.
    // The hooks run immediately before and after native keying, including for new WAL readers.
    private val buffer = ByteArray(DatabasePassphraseStore.PASSPHRASE_BYTES)

    fun openHelperFactory() = SupportOpenHelperFactory(buffer, this, false)

    override fun preKey(connection: SQLiteConnection) {
        connection.executeForLong("PRAGMA cipher_log_level = NONE", null, null)
        val passphrase = when (val decrypted = decryptPassphrase()) {
            is AppResult.Success -> decrypted.value
            is AppResult.Failure -> throw SQLiteException("Cannot decrypt database passphrase", decrypted.error.cause)
        }
        try {
            copyPassphrase(passphrase)
        } finally {
            passphrase.fill(0)
        }
    }

    private fun copyPassphrase(passphrase: ByteArray) {
        if (passphrase.size != buffer.size) throw SQLiteException("Invalid database passphrase length")
        passphrase.copyInto(buffer)
    }

    override fun postKey(connection: SQLiteConnection) = clear()

    fun clear() = buffer.fill(0)
}
