package com.tomasrepcik.shipwing.feature.accounts.data.remote

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult

data class GoogleUserInfoDto(
    val email: String? = null,
)

internal fun GoogleUserInfoDto.toEmailResult(): AppResult<String> = email?.takeIf(String::isNotBlank)
    ?.let { validEmail -> AppResult.Success(validEmail) }
    ?: AppResult.Failure(
        AppError(
            code = AppErrorCode.VALIDATION,
            diagnosticMessage = "Google userinfo response did not contain an email address",
        ),
    )
