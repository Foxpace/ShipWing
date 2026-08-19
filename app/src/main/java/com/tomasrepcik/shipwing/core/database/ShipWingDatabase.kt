package com.tomasrepcik.shipwing.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountDao
import com.tomasrepcik.shipwing.feature.accounts.data.local.AccountEntity
import com.tomasrepcik.shipwing.feature.applications.data.local.ApplicationEntity
import com.tomasrepcik.shipwing.feature.applications.data.local.CatalogDao
import com.tomasrepcik.shipwing.feature.applications.data.local.ReleaseEntity
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadDao
import com.tomasrepcik.shipwing.feature.downloads.data.local.DownloadEntity
import com.tomasrepcik.shipwing.feature.history.data.local.HistoryDao
import com.tomasrepcik.shipwing.feature.history.data.local.HistoryEntity
import com.tomasrepcik.shipwing.feature.settings.data.local.PreferenceDao
import com.tomasrepcik.shipwing.feature.settings.data.local.PreferenceEntity

@Database(
    entities = [
        AccountEntity::class,
        ApplicationEntity::class,
        ReleaseEntity::class,
        DownloadEntity::class,
        HistoryEntity::class,
        PreferenceEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class ShipWingDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun catalogDao(): CatalogDao
    abstract fun downloadDao(): DownloadDao
    abstract fun historyDao(): HistoryDao
    abstract fun preferenceDao(): PreferenceDao
}
