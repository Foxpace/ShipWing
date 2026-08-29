package com.tomasrepcik.shipwing.platform.security

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import java.util.UUID

@JvmInline
value class StoredApkFileId private constructor(val value: String) {
    companion object {
        fun create(): StoredApkFileId = StoredApkFileId(UUID.randomUUID().toString())

        fun parse(value: String): AppResult<StoredApkFileId> {
            val parsedId = runCatching { UUID.fromString(value) }.getOrNull()
            if (parsedId == null) {
                return AppResult.Failure(
                    AppError(
                        code = AppErrorCode.VALIDATION,
                        diagnosticMessage = "Stored APK file ID must be a UUID",
                    ),
                )
            }
            return AppResult.Success(StoredApkFileId(value))
        }
    }
}

data class StoredApkFileKey(
    val id: StoredApkFileId,
    val metadata: StoredApkFileMetadata,
)
