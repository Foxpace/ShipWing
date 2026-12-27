package com.tomasrepcik.shipwing.history.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface InstallationAttemptDao {
    @Query("SELECT * FROM installation_history ORDER BY timestampEpochMillis DESC LIMIT 100")
    fun observeRecent(): Flow<List<InstallationAttemptEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM accounts WHERE id = :accountId)")
    suspend fun accountExists(accountId: String): Boolean

    @Insert
    suspend fun insert(entry: InstallationAttemptEntity)

    @Query("DELETE FROM installation_history WHERE timestampEpochMillis < :cutoffEpochMillis")
    suspend fun deleteOlderThan(cutoffEpochMillis: Long)

    @Query(
        """
        DELETE FROM installation_history WHERE id NOT IN (
            SELECT id FROM installation_history ORDER BY timestampEpochMillis DESC LIMIT 100
        )
        """,
    )
    suspend fun trimToLimit()

    @Query("DELETE FROM installation_history WHERE accountId = :accountId")
    suspend fun deleteForAccount(accountId: String)

    @Transaction
    suspend fun recordAndPrune(
        installationAttemptToWrite: InstallationAttemptEntity,
        historyCutoffEpochMillis: Long,
    ) {
        // A late Android result cannot recreate history after account removal.
        if (accountExists(installationAttemptToWrite.accountId)) {
            insert(installationAttemptToWrite)
            prune(historyCutoffEpochMillis)
        }
    }

    @Transaction
    suspend fun prune(historyCutoffEpochMillis: Long) {
        trimToLimit()
        deleteOlderThan(historyCutoffEpochMillis)
    }
}
