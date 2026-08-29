package com.tomasrepcik.shipwing.feature.accounts.domain.usecase

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.then
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.GoogleAuthorizationRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountDataRemover
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadRepository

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
