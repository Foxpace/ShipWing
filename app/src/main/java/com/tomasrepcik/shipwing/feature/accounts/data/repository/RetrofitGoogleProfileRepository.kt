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
    override suspend fun email(accessToken: String): AppResult<String> {
        val response = suspendAppResultOf(
            { throwable -> throwable.toNetworkError("Google account profile lookup") },
        ) {
            service.userInfo("Bearer $accessToken")
        }
        return when (response) {
            is AppResult.Failure -> response
            is AppResult.Success -> response.value.email?.takeIf(String::isNotBlank)
                ?.let { email -> AppResult.Success(email) }
                ?: AppResult.Failure(
                    AppError(
                        code = AppErrorCode.VALIDATION,
                        diagnosticMessage = "Google userinfo response did not contain an email address",
                    ),
                )
        }
    }
}
