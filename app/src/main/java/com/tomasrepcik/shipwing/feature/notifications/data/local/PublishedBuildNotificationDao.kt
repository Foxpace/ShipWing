package com.tomasrepcik.shipwing.feature.notifications.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface PublishedBuildNotificationDao {
    @Query(
        """
        SELECT COUNT(*) FROM published_build_notifications
        WHERE accountId = :accountId
        AND packageName = :packageName
        AND track = :track
        AND versionCode = :versionCode
        """,
    )
    suspend fun count(accountId: String, packageName: String, track: String, versionCode: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(notification: PublishedBuildNotificationEntity)

    @Query("DELETE FROM published_build_notifications WHERE accountId = :accountId")
    suspend fun deleteForAccount(accountId: String)

    @Query("DELETE FROM published_build_notifications")
    suspend fun deleteAll()
}
