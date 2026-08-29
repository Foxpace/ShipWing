package com.tomasrepcik.shipwing.platform.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.tomasrepcik.shipwing.accounts.storage.AccountDao
import com.tomasrepcik.shipwing.accounts.storage.AccountEntity
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppPackageEntity
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppDao
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppBuildEntity
import com.tomasrepcik.shipwing.downloads.storage.DownloadedApkSetDao
import com.tomasrepcik.shipwing.downloads.storage.DownloadedApkSetEntity
import com.tomasrepcik.shipwing.history.storage.InstallationAttemptDao
import com.tomasrepcik.shipwing.history.storage.InstallationAttemptEntity
import com.tomasrepcik.shipwing.notifications.storage.PublishedBuildNotificationDao
import com.tomasrepcik.shipwing.notifications.storage.PublishedBuildNotificationEntity
import com.tomasrepcik.shipwing.settings.storage.ShipWingSettingsDao
import com.tomasrepcik.shipwing.settings.storage.ShipWingSettingEntity

@Database(
    entities = [
        AccountEntity::class,
        StoreAppPackageEntity::class,
        StoreAppBuildEntity::class,
        DownloadedApkSetEntity::class,
        InstallationAttemptEntity::class,
        ShipWingSettingEntity::class,
        PublishedBuildNotificationEntity::class,
    ],
    version = 7,
    exportSchema = true,
)
abstract class ShipWingDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun storeAppDao(): StoreAppDao
    abstract fun downloadedApkSetDao(): DownloadedApkSetDao
    abstract fun installationAttemptDao(): InstallationAttemptDao
    abstract fun settingsDao(): ShipWingSettingsDao
    abstract fun publishedBuildNotificationDao(): PublishedBuildNotificationDao
}
