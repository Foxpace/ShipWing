package com.tomasrepcik.shipwing.core.security.model

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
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
