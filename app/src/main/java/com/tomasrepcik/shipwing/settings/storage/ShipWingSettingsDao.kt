package com.tomasrepcik.shipwing.settings.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ShipWingSettingsDao {
    @Query("SELECT * FROM shipwing_settings")
    fun observeAll(): Flow<List<ShipWingSettingEntity>>

    @Query("SELECT * FROM shipwing_settings")
    suspend fun all(): List<ShipWingSettingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(setting: ShipWingSettingEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(setting: ShipWingSettingEntity)

    @Query("DELETE FROM shipwing_settings WHERE `key` = :key")
    suspend fun delete(key: String)

    @Query("SELECT value FROM shipwing_settings WHERE `key` = :key")
    suspend fun value(key: String): String?

    @Transaction
    suspend fun consume(key: String): String? {
        val localSettingValue = value(key)
        delete(key)
        return localSettingValue
    }

    @Query(
        """
        DELETE FROM shipwing_settings
        WHERE `key` LIKE 'application_notifications:' || :accountId || '|%'
        OR `key` LIKE 'selected_track:' || :accountId || '|%'
        """,
    )
    suspend fun deleteForAccount(accountId: String)
}
