package com.tomasrepcik.shipwing.feature.applications.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
@Suppress("TooManyFunctions")
interface CatalogDao {
    @Query(
        """
        SELECT applications.* FROM applications
        INNER JOIN accounts ON accounts.id = applications.accountId
        ORDER BY applications.displayName COLLATE NOCASE, accounts.label COLLATE NOCASE
        """,
    )
    fun observeApplications(): Flow<List<ApplicationEntity>>

    @Query(
        """
        SELECT * FROM releases WHERE accountId = :accountId AND packageName = :packageName
        ORDER BY discoveredAtEpochMillis DESC, versionCode DESC
        """,
    )
    fun observeReleases(accountId: String, packageName: String): Flow<List<ReleaseEntity>>

    @Query(
        """
        SELECT * FROM releases WHERE accountId = :accountId AND packageName = :packageName
        AND versionCode = :versionCode LIMIT 1
        """,
    )
    suspend fun release(accountId: String, packageName: String, versionCode: Long): ReleaseEntity?

    @Query(
        """
        SELECT * FROM releases WHERE accountId = :accountId AND packageName = :packageName
        AND track = :track AND versionCode = :versionCode LIMIT 1
        """,
    )
    suspend fun release(
        accountId: String,
        packageName: String,
        track: String,
        versionCode: Long,
    ): ReleaseEntity?

    @Query("SELECT * FROM releases WHERE accountId = :accountId")
    suspend fun releases(accountId: String): List<ReleaseEntity>

    @Query("SELECT COUNT(*) FROM applications WHERE accountId = :accountId AND baselineEstablished = 1")
    suspend fun establishedBaselineCount(accountId: String): Int

    @Query(
        """
        UPDATE releases SET artifactManifest = :manifest, compatibilityState = :state,
        compatibilityExplanation = :explanation, certificateSha256Hash = :certificateSha256Hash
        WHERE accountId = :accountId AND packageName = :packageName AND versionCode = :versionCode
        """,
    )
    @Suppress("LongParameterList")
    suspend fun updateArtifacts(
        accountId: String,
        packageName: String,
        versionCode: Long,
        manifest: String?,
        state: String,
        explanation: String?,
        certificateSha256Hash: String?,
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertApplications(applications: List<ApplicationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReleases(releases: List<ReleaseEntity>)

    @Query(
        "UPDATE applications SET isFavorite = NOT isFavorite " +
            "WHERE accountId = :accountId AND packageName = :packageName",
    )
    suspend fun toggleFavorite(accountId: String, packageName: String)

    @Query(
        """
        UPDATE applications SET installedVersionCode = :versionCode
        WHERE accountId = :accountId AND packageName = :packageName
        """,
    )
    suspend fun markInstalled(accountId: String, packageName: String, versionCode: Long)

    @Query(
        """
        UPDATE releases SET compatibilityState =
        CASE WHEN versionCode = :versionCode THEN 'INSTALLED' ELSE compatibilityState END
        WHERE accountId = :accountId AND packageName = :packageName
        """,
    )
    suspend fun markReleaseInstalled(accountId: String, packageName: String, versionCode: Long)

    @Query(
        """
        UPDATE releases SET compatibilityState = :state, compatibilityExplanation = :explanation
        WHERE accountId = :accountId AND packageName = :packageName AND versionCode = :versionCode
        """,
    )
    suspend fun updateBuildState(
        accountId: String,
        packageName: String,
        versionCode: Long,
        state: String,
        explanation: String?,
    )

    @Query("SELECT * FROM applications WHERE accountId = :accountId AND packageName = :packageName")
    suspend fun application(accountId: String, packageName: String): ApplicationEntity?

    @Transaction
    suspend fun replaceAccountCatalog(
        applications: List<ApplicationEntity>,
        releases: List<ReleaseEntity>,
    ) {
        upsertApplications(applications)
        upsertReleases(releases)
    }

    @Query("DELETE FROM applications")
    suspend fun deleteAll()
}
