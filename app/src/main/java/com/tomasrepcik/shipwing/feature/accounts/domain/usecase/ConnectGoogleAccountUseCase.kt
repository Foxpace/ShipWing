package com.tomasrepcik.shipwing.feature.accounts.domain.usecase

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.GoogleAuthorizationRepository

class ConnectGoogleAccountUseCase(
    private val googleAuthorizationRepository: GoogleAuthorizationRepository,
    private val accountRepository: AccountRepository,
) {
    suspend operator fun invoke(accessToken: String): AppResult<AccountId> =
        when (val googleAccountEmailResult = googleAuthorizationRepository.loadEmailAddress(accessToken)) {
            is AppResult.Success -> accountRepository.saveGoogleAccount(
                googleAccountEmailResult.value,
                accessToken,
            )
            is AppResult.Failure -> googleAccountEmailResult
        }
}
