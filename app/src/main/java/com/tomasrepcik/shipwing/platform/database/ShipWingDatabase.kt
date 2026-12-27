package com.tomasrepcik.shipwing.platform.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.tomasrepcik.shipwing.accounts.storage.AccountDao
import com.tomasrepcik.shipwing.accounts.storage.AccountEntity
import com.tomasrepcik.shipwing.diagnostics.storage.DiagnosticIssueDao
import com.tomasrepcik.shipwing.diagnostics.storage.DiagnosticIssueEntity
import com.tomasrepcik.shipwing.downloads.storage.DownloadedApkSetDao
import com.tomasrepcik.shipwing.downloads.storage.DownloadedApkSetEntity
import com.tomasrepcik.shipwing.history.storage.InstallationAttemptDao
import com.tomasrepcik.shipwing.history.storage.InstallationAttemptEntity
import com.tomasrepcik.shipwing.notifications.storage.BuildNotificationDeliveryDao
import com.tomasrepcik.shipwing.notifications.storage.BuildNotificationDeliveryEntity
import com.tomasrepcik.shipwing.settings.storage.ShipWingSettingEntity
import com.tomasrepcik.shipwing.settings.storage.ShipWingSettingsDao
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppBuildEntity
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppDao
import com.tomasrepcik.shipwing.storeapps.storage.StoreAppPackageEntity

@Database(
    entities = [
        DiagnosticIssueEntity::class,
        AccountEntity::class,
        StoreAppPackageEntity::class,
        StoreAppBuildEntity::class,
        DownloadedApkSetEntity::class,
        InstallationAttemptEntity::class,
        ShipWingSettingEntity::class,
        BuildNotificationDeliveryEntity::class,
    ],
    version = 9,
    exportSchema = true,
)
abstract class ShipWingDatabase : RoomDatabase() {
    abstract fun diagnosticIssueDao(): DiagnosticIssueDao
    abstract fun accountDao(): AccountDao
    abstract fun storeAppDao(): StoreAppDao
    abstract fun downloadedApkSetDao(): DownloadedApkSetDao
    abstract fun installationAttemptDao(): InstallationAttemptDao
    abstract fun settingsDao(): ShipWingSettingsDao
    abstract fun buildNotificationDeliveryDao(): BuildNotificationDeliveryDao
}
