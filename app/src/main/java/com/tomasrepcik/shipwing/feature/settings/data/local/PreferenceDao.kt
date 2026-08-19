package com.tomasrepcik.shipwing.feature.settings.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface PreferenceDao {
    @Query("SELECT * FROM preferences")
    fun observeAll(): Flow<List<PreferenceEntity>>

    @Query("SELECT * FROM preferences")
    suspend fun all(): List<PreferenceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(preference: PreferenceEntity)

    @Query("DELETE FROM preferences WHERE `key` = :key")
    suspend fun delete(key: String)

    @Query("SELECT value FROM preferences WHERE `key` = :key")
    suspend fun value(key: String): String?

    @Transaction
    suspend fun consume(key: String): String? {
        val value = value(key)
        delete(key)
        return value
    }

    @Query(
        """
        DELETE FROM preferences
        WHERE `key` LIKE 'application_notifications:' || :accountId || '|%'
        OR `key` LIKE 'notification_sent:' || :accountId || '|%'
        """,
    )
    suspend fun deleteForAccount(accountId: String)

    @Query("DELETE FROM preferences")
    suspend fun deleteAll()
}
