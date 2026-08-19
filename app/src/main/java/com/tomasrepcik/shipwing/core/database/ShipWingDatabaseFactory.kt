package com.tomasrepcik.shipwing.core.database

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

class ShipWingDatabaseFactory(
    private val context: Context,
    private val passphraseStore: DatabasePassphraseStore,
) {
    fun create(): AppResult<ShipWingDatabase> = when (val passphrase = passphraseStore.getOrCreate()) {
        is AppResult.Success -> createDatabase(passphrase.value)
        is AppResult.Failure -> passphrase
    }

    @Suppress("TooGenericExceptionCaught")
    private fun createDatabase(passphrase: ByteArray): AppResult<ShipWingDatabase> = try {
        System.loadLibrary(SQLCIPHER_LIBRARY)
        val factory = SupportOpenHelperFactory(passphrase)
        AppResult.Success(
            Room.databaseBuilder(
                context,
                ShipWingDatabase::class.java,
                DatabasePassphraseStore.DATABASE_NAME,
            ).openHelperFactory(factory)
                .addMigrations(MIGRATION_1_2)
                .build(),
        )
    } catch (exception: Exception) {
        passphrase.fill(0)
        AppResult.Failure(
            AppError(
                code = AppErrorCode.STORAGE,
                diagnosticMessage = "Unable to initialize encrypted Room database",
                cause = exception,
            ),
        )
    }

    companion object {
        private const val SQLCIPHER_LIBRARY = "sqlcipher"
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE releases ADD COLUMN certificateSha256Hash TEXT")
            }
        }
    }
}
