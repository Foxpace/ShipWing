package com.tomasrepcik.shipwing.accounts

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.AccountRepository
import com.tomasrepcik.shipwing.accounts.google.GoogleAuthorizationRepository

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
