package com.tomasrepcik.shipwing.core.database

import android.content.Context
import androidx.room.Room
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
        AppResult.Success(openDatabase(passphrase))
    } catch (exception: Exception) {
        createDatabaseFailure(passphrase, exception)
    }

    private fun openDatabase(passphrase: ByteArray): ShipWingDatabase {
        System.loadLibrary(SQLCIPHER_LIBRARY)

        val factory = SupportOpenHelperFactory(passphrase)

        return Room.databaseBuilder(
            context,
            ShipWingDatabase::class.java,
            DatabasePassphraseStore.DATABASE_NAME,
        ).openHelperFactory(factory)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
            .build()
    }

    private fun createDatabaseFailure(passphrase: ByteArray, exception: Exception): AppResult<ShipWingDatabase> {
        passphrase.fill(0)

        return AppResult.Failure(
            AppError(
                code = AppErrorCode.STORAGE,
                diagnosticMessage = "Unable to initialize encrypted Room database",
                cause = exception,
            ),
        )
    }

    companion object {
        private const val SQLCIPHER_LIBRARY = "sqlcipher"
    }
}
