package com.tomasrepcik.shipwing.feature.applications.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
@Suppress("TooManyFunctions")
interface StoreAppDao {
    @Transaction
    suspend fun replaceAccountStoreApps(
        applications: List<StoreAppPackageEntity>,
        storeAppBuilds: List<StoreAppBuildEntity>,
    ) {
        upsertStoreAppPackages(applications)
        upsertStoreAppBuilds(storeAppBuilds)
    }

    @Query(
        """
        SELECT store_app_packages.* FROM store_app_packages
        INNER JOIN accounts ON accounts.id = store_app_packages.accountId
        ORDER BY store_app_packages.storeAppName COLLATE NOCASE, accounts.label COLLATE NOCASE
        """,
    )
    fun observeStoreAppPackages(): Flow<List<StoreAppPackageEntity>>

    @Query("SELECT COUNT(*) FROM store_app_packages WHERE accountId = :accountId AND hasNotificationBaseline = 1")
    suspend fun establishedBaselineCount(accountId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStoreAppPackages(applications: List<StoreAppPackageEntity>)

    @Query(
        "UPDATE store_app_packages SET isFavorite = NOT isFavorite " +
            "WHERE accountId = :accountId AND packageName = :packageName",
    )
    suspend fun toggleFavorite(accountId: String, packageName: String)

    @Query(
        """
        UPDATE store_app_packages SET installedVersionCode = :versionCode
        WHERE accountId = :accountId AND packageName = :packageName
        """,
    )
    suspend fun markInstalled(accountId: String, packageName: String, versionCode: Long)

    @Query("SELECT * FROM store_app_packages WHERE accountId = :accountId AND packageName = :packageName")
    suspend fun storeAppPackage(accountId: String, packageName: String): StoreAppPackageEntity?

    @Query("SELECT * FROM store_app_packages WHERE accountId = :accountId AND packageName = :packageName")
    fun observeStoreAppPackage(accountId: String, packageName: String): Flow<StoreAppPackageEntity?>

    @Query("DELETE FROM store_app_packages")
    suspend fun deleteAll()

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
        AND versionCode = :versionCode LIMIT 1
        """,
    )
    suspend fun storeAppBuild(accountId: String, packageName: String, versionCode: Long): StoreAppBuildEntity?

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

    @Query(
        """
        UPDATE store_app_builds
        SET apkDownloadUrlsJson = :apkDownloadUrlsJson, expectedCertificateSha256 = :expectedCertificateSha256
        WHERE accountId = :accountId AND packageName = :packageName AND versionCode = :versionCode
        """,
    )
    suspend fun updateApkDetails(
        accountId: String,
        packageName: String,
        versionCode: Long,
        apkDownloadUrlsJson: String?,
        expectedCertificateSha256: String?,
    )

    @Transaction
    suspend fun updateStoreAppBuildApk(update: StoreAppBuildApkUpdate) {
        updateApkDetails(
            update.accountId,
            update.packageName,
            update.versionCode,
            update.apkDownloadUrlsJson,
            update.expectedCertificateSha256,
        )
        updateBuildState(
            update.accountId,
            update.packageName,
            update.versionCode,
            update.buildState,
            update.stateExplanation,
        )
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStoreAppBuilds(storeAppBuilds: List<StoreAppBuildEntity>)

    @Query(
        """
        UPDATE store_app_builds SET buildState = :buildState, stateExplanation = :stateExplanation
        WHERE accountId = :accountId AND packageName = :packageName AND versionCode = :versionCode
        """,
    )
    suspend fun updateBuildState(
        accountId: String,
        packageName: String,
        versionCode: Long,
        buildState: String,
        stateExplanation: String?,
    )

}
