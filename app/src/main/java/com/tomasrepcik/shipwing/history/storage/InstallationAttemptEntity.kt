package com.tomasrepcik.shipwing.history.storage

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import com.tomasrepcik.shipwing.storeapps.InstallationAction
import com.tomasrepcik.shipwing.history.InstallationResult
import com.tomasrepcik.shipwing.history.InstallationAttempt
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
