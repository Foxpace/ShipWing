package com.tomasrepcik.shipwing.feature.downloads.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao : DownloadReadDao, DownloadWriteDao

interface DownloadReadDao {
    @Query("SELECT * FROM downloads ORDER BY state, versionCode DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id")
    suspend fun download(id: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE accountId = :accountId")
    suspend fun forAccount(accountId: String): List<DownloadEntity>

    @Query("SELECT * FROM downloads WHERE lastUsedAtEpochMillis < :cutoffEpochMillis")
    suspend fun expired(cutoffEpochMillis: Long): List<DownloadEntity>

    @Query("SELECT COALESCE(SUM(totalBytes), 0) FROM downloads WHERE state = 'DOWNLOADED'")
    fun observeStorageBytes(): Flow<Long>

}

interface DownloadWriteDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(download: DownloadEntity)

    @Query("UPDATE downloads SET bytesDownloaded = :bytes, state = 'DOWNLOADING' WHERE id = :id")
    suspend fun updateProgress(id: String, bytes: Long)

    @Query("UPDATE downloads SET lastUsedAtEpochMillis = :usedAt WHERE id = :id")
    suspend fun markUsed(id: String, usedAt: Long)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM downloads WHERE accountId = :accountId")
    suspend fun deleteForAccount(accountId: String)

    @Query("DELETE FROM downloads WHERE lastUsedAtEpochMillis < :cutoffEpochMillis")
    suspend fun deleteExpired(cutoffEpochMillis: Long)

    @Query("DELETE FROM downloads")
    suspend fun deleteAll()
}
