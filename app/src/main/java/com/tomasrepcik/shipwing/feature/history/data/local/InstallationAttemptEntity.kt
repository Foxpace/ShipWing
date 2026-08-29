package com.tomasrepcik.shipwing.feature.history.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.core.model.StoreAppPackageId
import com.tomasrepcik.shipwing.core.model.InstallationAction
import com.tomasrepcik.shipwing.core.model.InstallationResult
import com.tomasrepcik.shipwing.core.model.InstallationAttempt
import java.time.Instant

@Entity(tableName = "installation_history")
data class InstallationAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: String,
    val packageName: String,
    val storeAppName: String,
    val track: String,
    val releaseName: String,
    val versionCode: Long,
    val timestampEpochMillis: Long,
    val action: String,
    val result: String,
    val errorCode: String?,
    val errorDiagnosticMessage: String?,
)

fun InstallationAttemptEntity.toDomain() = InstallationAttempt(
    id = id,
    storeAppPackageId = StoreAppPackageId(AccountId(accountId), packageName),
    storeAppName = storeAppName,
    track = track,
    releaseName = releaseName,
    versionCode = versionCode,
    occurredAt = Instant.ofEpochMilli(timestampEpochMillis),
    action = InstallationAction.valueOf(action),
    result = InstallationResult.valueOf(result),
    error = errorCode?.let { storedErrorCode ->
        AppError(
            code = AppErrorCode.entries.firstOrNull { appErrorCode -> appErrorCode.name == storedErrorCode }
                ?: AppErrorCode.UNKNOWN,
            diagnosticMessage = errorDiagnosticMessage.orEmpty(),
        )
    },
)
