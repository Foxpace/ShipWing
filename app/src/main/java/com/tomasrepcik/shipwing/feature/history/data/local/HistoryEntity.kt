package com.tomasrepcik.shipwing.feature.history.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.AppIdentity
import com.tomasrepcik.shipwing.core.model.InstallAction
import com.tomasrepcik.shipwing.core.model.InstallResult
import com.tomasrepcik.shipwing.core.model.InstallationHistory
import java.time.Instant

@Entity(tableName = "installation_history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: String,
    val packageName: String,
    val applicationName: String,
    val track: String,
    val releaseName: String,
    val versionCode: Long,
    val timestampEpochMillis: Long,
    val action: String,
    val result: String,
    val errorCode: String?,
    val safeDiagnostic: String?,
)

fun HistoryEntity.toDomain() = InstallationHistory(
    id = id,
    identity = AppIdentity(AccountId(accountId), packageName),
    applicationName = applicationName,
    track = track,
    releaseName = releaseName,
    versionCode = versionCode,
    timestamp = Instant.ofEpochMilli(timestampEpochMillis),
    action = InstallAction.valueOf(action),
    result = InstallResult.valueOf(result),
    errorCode = errorCode,
    safeDiagnostic = safeDiagnostic,
)
