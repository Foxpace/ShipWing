package com.tomasrepcik.shipwing.storeapps.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface StoreAppDao : StoreAppPackageQueries {
    @Query("SELECT * FROM store_app_builds ORDER BY versionCode DESC")
    fun observeAllBuilds(): Flow<List<StoreAppBuildEntity>>

    @Query(
        """
        SELECT * FROM store_app_builds WHERE accountId = :accountId AND packageName = :packageName
        ORDER BY discoveredAtEpochMillis DESC, versionCode DESC
        """,
    )
    fun observeStoreAppBuilds(accountId: String, packageName: String): Flow<List<StoreAppBuildEntity>>

    @Query(
        """
        SELECT * FROM store_app_builds WHERE accountId = :accountId AND packageName = :packageName
        AND track = :track AND versionCode = :versionCode LIMIT 1
        """,
    )
    suspend fun storeAppBuild(
        accountId: String,
        packageName: String,
        track: String,
        versionCode: Long,
    ): StoreAppBuildEntity?

    @Query("SELECT * FROM store_app_builds WHERE accountId = :accountId")
    suspend fun storeAppBuilds(accountId: String): List<StoreAppBuildEntity>

    @Transaction
    suspend fun updateStoreAppBuildApk(update: StoreAppBuildApkUpdate): StoreAppBuildEntity? {
        updateApkDetails(update)
        return storeAppBuild(update.accountId, update.packageName, update.track, update.versionCode)
    }

    @Update(entity = StoreAppBuildEntity::class)
    suspend fun updateApkDetails(update: StoreAppBuildApkUpdate)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStoreAppBuilds(storeAppBuilds: List<StoreAppBuildEntity>)

    @Query(
        """
        SELECT DISTINCT versionCode FROM store_app_builds
        WHERE accountId = :accountId AND packageName = :packageName
        """,
    )
    suspend fun knownVersions(accountId: String, packageName: String): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEarlierBuilds(builds: List<StoreAppBuildEntity>)

    @Transaction
    suspend fun rememberEarlierBuilds(accountId: String, packageName: String, builds: List<StoreAppBuildEntity>) {
        val known = knownVersions(accountId, packageName).toSet()
        val missing = builds.filterNot { it.versionCode in known }
        if (missing.isNotEmpty()) insertEarlierBuilds(missing)
    }

    @Update(entity = StoreAppBuildEntity::class)
    suspend fun updateBuildState(update: StoreAppBuildStateUpdate)
}

interface StoreAppPackageQueries {
    @Query(
        """
        UPDATE store_app_packages SET installedVersionCode = :versionCode
        WHERE packageName = :packageName AND installedVersionCode IS NOT :versionCode
        """,
    )
    suspend fun updateInstalledVersion(packageName: String, versionCode: Long?)

    @Query("SELECT * FROM store_app_packages WHERE accountId = :accountId")
    suspend fun storeAppPackages(accountId: String): List<StoreAppPackageEntity>

    @Query(
        """
        SELECT store_app_packages.* FROM store_app_packages
        INNER JOIN accounts ON accounts.id = store_app_packages.accountId
        ORDER BY store_app_packages.storeAppName COLLATE NOCASE, accounts.label COLLATE NOCASE
        """,
    )
    fun observeStoreAppPackages(): Flow<List<StoreAppPackageEntity>>

    @Upsert
    suspend fun upsertStoreAppPackages(applications: List<StoreAppPackageEntity>)

    @Query("SELECT DISTINCT packageName FROM store_app_packages")
    suspend fun packageNames(): List<String>

    @Query("SELECT * FROM store_app_packages WHERE accountId = :accountId AND packageName = :packageName")
    suspend fun storeAppPackage(accountId: String, packageName: String): StoreAppPackageEntity?

    @Query("SELECT * FROM store_app_packages WHERE accountId = :accountId AND packageName = :packageName")
    fun observeStoreAppPackage(accountId: String, packageName: String): Flow<StoreAppPackageEntity?>

    @Query("DELETE FROM store_app_packages")
    suspend fun deleteAll()
}
