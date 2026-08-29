package com.tomasrepcik.shipwing.accounts

import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.then
import com.tomasrepcik.shipwing.accounts.AccountId
import com.tomasrepcik.shipwing.accounts.AccountCredential
import com.tomasrepcik.shipwing.accounts.AccountRepository
import com.tomasrepcik.shipwing.accounts.google.GoogleAuthorizationRepository
import com.tomasrepcik.shipwing.accounts.AccountDataRemover
import com.tomasrepcik.shipwing.downloads.DownloadRepository

class RemoveAccountUseCase(
    private val accountRepository: AccountRepository,
    private val googleAuthorizationRepository: GoogleAuthorizationRepository,
    private val downloadRepository: DownloadRepository,
    private val localAccountDataRemover: AccountDataRemover,
) {
    suspend operator fun invoke(accountId: AccountId): AppResult<Unit> =
        revokeGoogleAuthorization(accountId)
            .then { downloadRepository.cancelDownloadsForAccount(accountId) }
            .then { localAccountDataRemover.removeAccountData(accountId) }

    private suspend fun revokeGoogleAuthorization(accountId: AccountId): AppResult<Unit> =
        when (val localCredentialResult = accountRepository.credential(accountId)) {
            is AppResult.Success -> when (val accountCredential = localCredentialResult.value) {
                is AccountCredential.GoogleOAuth -> googleAuthorizationRepository.revoke(accountCredential.email)
                is AccountCredential.ServiceAccount -> AppResult.Success(Unit)
            }
            is AppResult.Failure -> localCredentialResult
        }
}
