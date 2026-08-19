package com.tomasrepcik.shipwing.feature.applications.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao : ApplicationCatalogDao, ReleaseCatalogDao {
    @Transaction
    suspend fun replaceAccountCatalog(
        applications: List<ApplicationEntity>,
        releases: List<ReleaseEntity>,
    ) {
        upsertApplications(applications)
        upsertReleases(releases)
    }
}

interface ApplicationCatalogDao {
    @Query(
        """
        SELECT applications.* FROM applications
        INNER JOIN accounts ON accounts.id = applications.accountId
        ORDER BY applications.displayName COLLATE NOCASE, accounts.label COLLATE NOCASE
        """,
    )
    fun observeApplications(): Flow<List<ApplicationEntity>>

    @Query("SELECT COUNT(*) FROM applications WHERE accountId = :accountId AND baselineEstablished = 1")
    suspend fun establishedBaselineCount(accountId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertApplications(applications: List<ApplicationEntity>)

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

    @Query("SELECT * FROM applications WHERE accountId = :accountId AND packageName = :packageName")
    suspend fun application(accountId: String, packageName: String): ApplicationEntity?

    @Query("DELETE FROM applications")
    suspend fun deleteAll()
}

interface ReleaseCatalogDao {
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

    @Query(
        """
        UPDATE releases SET artifactManifest = :manifest, certificateSha256Hash = :certificateSha256Hash
        WHERE accountId = :accountId AND packageName = :packageName AND versionCode = :versionCode
        """,
    )
    suspend fun updateArtifactLocation(
        accountId: String,
        packageName: String,
        versionCode: Long,
        manifest: String?,
        certificateSha256Hash: String?,
    )

    @Query(
        """
        UPDATE releases SET compatibilityState = :state, compatibilityExplanation = :explanation
        WHERE accountId = :accountId AND packageName = :packageName AND versionCode = :versionCode
        """,
    )
    suspend fun updateArtifactState(
        accountId: String,
        packageName: String,
        versionCode: Long,
        state: String,
        explanation: String?,
    )

    @Transaction
    suspend fun updateArtifacts(update: ArtifactPersistenceUpdate) {
        updateArtifactLocation(
            update.accountId,
            update.packageName,
            update.versionCode,
            update.manifest,
            update.certificateSha256Hash,
        )
        updateArtifactState(
            update.accountId,
            update.packageName,
            update.versionCode,
            update.state,
            update.explanation,
        )
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReleases(releases: List<ReleaseEntity>)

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

}

data class ArtifactPersistenceUpdate(
    val accountId: String,
    val packageName: String,
    val versionCode: Long,
    val manifest: String?,
    val state: String,
    val explanation: String?,
    val certificateSha256Hash: String?,
)
