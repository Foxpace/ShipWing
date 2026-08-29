package com.tomasrepcik.shipwing.accounts.google

import com.tomasrepcik.shipwing.platform.AppError
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult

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
