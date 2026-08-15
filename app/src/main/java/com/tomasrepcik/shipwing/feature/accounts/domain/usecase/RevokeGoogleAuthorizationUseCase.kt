package com.tomasrepcik.shipwing.feature.accounts.domain.usecase

import com.tomasrepcik.shipwing.core.common.AppError
import com.tomasrepcik.shipwing.core.common.AppErrorCode
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.GoogleAuthorizationRepository

class RevokeGoogleAuthorizationUseCase(
    private val accounts: AccountRepository,
    private val authorization: GoogleAuthorizationRepository,
) {
    suspend operator fun invoke(accountId: AccountId): AppResult<Unit> =
        when (val result = accounts.credential(accountId)) {
            is AppResult.Success -> revoke(accountId, result.value)
            is AppResult.Failure -> result
        }

    private suspend fun revoke(accountId: AccountId, credential: AccountCredential): AppResult<Unit> =
        if (credential is AccountCredential.GoogleOAuth) {
            when (val revokeResult = authorization.revoke(credential.email)) {
                is AppResult.Success -> accounts.disconnect(accountId)
                is AppResult.Failure -> revokeResult
            }
        } else {
            AppResult.Failure(
                AppError(AppErrorCode.VALIDATION, "Only Google accounts have revocable authorization"),
            )
        }
}
