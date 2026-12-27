package com.tomasrepcik.shipwing.notifications.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface BuildNotificationDeliveryDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun enqueue(builds: List<BuildNotificationDeliveryEntity>)

    @Query(
        """
        SELECT * FROM build_notification_deliveries WHERE accountId = :accountId AND pending = 1
        ORDER BY packageName, track, versionCode
        """,
    )
    suspend fun pending(accountId: String): List<BuildNotificationDeliveryEntity>

    @Query(
        """
        UPDATE build_notification_deliveries SET pending = 0
        WHERE accountId = :accountId AND packageName = :packageName AND track = :track AND versionCode = :versionCode
        """,
    )
    suspend fun markHandled(accountId: String, packageName: String, track: String, versionCode: Long)

    @Query("DELETE FROM build_notification_deliveries WHERE accountId = :accountId")
    suspend fun deleteForAccount(accountId: String)
}
