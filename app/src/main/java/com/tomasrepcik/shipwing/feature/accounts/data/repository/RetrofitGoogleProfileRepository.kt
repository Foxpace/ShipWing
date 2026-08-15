package com.tomasrepcik.shipwing.feature.accounts.data.repository

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.network.toNetworkError
import com.tomasrepcik.shipwing.feature.accounts.data.remote.GoogleUserInfoService
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.GoogleProfileRepository

class RetrofitGoogleProfileRepository(
    private val service: GoogleUserInfoService,
) : GoogleProfileRepository {
    override suspend fun email(accessToken: String): AppResult<String> = suspendAppResultOf(::profileError) {
        service.userInfo("Bearer $accessToken").email
            ?.takeIf(String::isNotBlank)
            ?: throw MissingGoogleEmailException()
    }

    private fun profileError(throwable: Throwable): AppError =
        if (throwable is MissingGoogleEmailException) {
            AppError(
                code = AppErrorCode.VALIDATION,
                diagnosticMessage = "Google userinfo response did not contain an email address",
                cause = throwable,
            )
        } else {
            throwable.toNetworkError("Google account profile lookup")
        }

    private class MissingGoogleEmailException : IllegalStateException("Google email unavailable")
}
