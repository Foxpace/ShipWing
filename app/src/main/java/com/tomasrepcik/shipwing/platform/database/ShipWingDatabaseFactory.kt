package com.tomasrepcik.shipwing.platform.database

import com.tomasrepcik.shipwing.platform.AppLogger as l
import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.runAsAppResult

class ShipWingDatabaseFactory(
    private val context: Context,
    private val passphraseStore: DatabasePassphraseStore,
) {
    fun create(): AppResult<ShipWingDatabase> =
        when (val encrypted = passphraseStore.getOrCreateEncryptedPassphrase()) {
            is AppResult.Failure -> encrypted
            is AppResult.Success -> openCompatibleDatabase(context, DatabasePassphraseStore.DATABASE_NAME) {
                passphraseStore.decrypt(encrypted.value)
            }
        }
}

/** Development storage is disposable when Room detects a changed schema. */
internal fun openCompatibleDatabase(
    context: Context,
    name: String,
    decryptPassphrase: () -> AppResult<ByteArray>,
): AppResult<ShipWingDatabase> {
    val opened = openValidatedDatabase(context, name, decryptPassphrase)
    val cause = (opened as? AppResult.Failure)?.error?.cause

    // Room's same-version identity check does not use destructive migration fallback.
    val schemaChanged = cause is IllegalStateException &&
        cause.message?.startsWith("Room cannot verify the data integrity.") == true
    if (!schemaChanged) return opened

    val deletion = runAsAppResult(::createDatabaseOpenError) { context.deleteDatabase(name) }
    return when {
        deletion is AppResult.Failure -> deletion
        deletion == AppResult.Success(true) -> {
            logSchemaReset()
            openValidatedDatabase(context, name, decryptPassphrase)
        }
        else -> AppResult.Failure(AppError(AppErrorCode.STORAGE, "Unable to remove incompatible database"))
    }
}

private fun openValidatedDatabase(
    context: Context,
    name: String,
    decryptPassphrase: () -> AppResult<ByteArray>,
): AppResult<ShipWingDatabase> = runAsAppResult(::createDatabaseOpenError) {
    System.loadLibrary("sqlcipher")
    val key = SqlCipherConnectionKey(decryptPassphrase)
    val database = Room.databaseBuilder(context, ShipWingDatabase::class.java, name)
        .openHelperFactory(key.openHelperFactory())
        .fallbackToDestructiveMigration(dropAllTables = true)
        .addCallback(object : RoomDatabase.Callback() {
            override fun onDestructiveMigration(db: SupportSQLiteDatabase) = logSchemaReset()
        })
        .build()
    var connection: SupportSQLiteDatabase? = null
    try {
        connection = database.openHelper.writableDatabase
    } finally {
        if (connection == null) {
            key.clear()
            database.close()
        }
    }
    database
}

private fun createDatabaseOpenError(exception: Throwable) = AppError(
    code = AppErrorCode.STORAGE,
    diagnosticMessage = "Unable to open encrypted Room database",
    cause = exception,
)

private fun logSchemaReset() {
    l.w("Reset the local database after a schema change.")
}
