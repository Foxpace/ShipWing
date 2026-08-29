package com.tomasrepcik.shipwing.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountDao
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountEntity
import com.tomasrepcik.shipwing.feature.applications.data.local.StoreAppPackageEntity
import com.tomasrepcik.shipwing.feature.applications.data.local.StoreAppDao
import com.tomasrepcik.shipwing.feature.applications.data.local.StoreAppBuildEntity
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadedApkSetDao
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadedApkSetEntity
import com.tomasrepcik.shipwing.feature.history.data.local.InstallationAttemptDao
import com.tomasrepcik.shipwing.feature.history.data.local.InstallationAttemptEntity
import com.tomasrepcik.shipwing.feature.notifications.data.local.PublishedBuildNotificationDao
import com.tomasrepcik.shipwing.feature.notifications.data.local.PublishedBuildNotificationEntity
import com.tomasrepcik.shipwing.feature.settings.data.local.ShipWingSettingsDao
import com.tomasrepcik.shipwing.feature.settings.data.local.ShipWingSettingEntity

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
