package com.tomasrepcik.shipwing.accounts

import com.tomasrepcik.shipwing.accounts.google.GoogleAuthorizationRepository
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.then
import com.tomasrepcik.shipwing.storeapps.manage.ManageStoreAppUseCase

class RemoveAccountUseCase(
    private val accountRepository: AccountRepository,
    private val googleAuthorizationRepository: GoogleAuthorizationRepository,
    private val manageApp: ManageStoreAppUseCase,
    private val localAccountDataRemover: AccountDataRemover,
) {
    suspend operator fun invoke(accountId: AccountId): AppResult<Unit> =
        revokeGoogleAuthorization(accountId)
            .then { manageApp.stopManaging(accountId) }
            .then { localAccountDataRemover.removeAccountData(accountId) }

    private suspend fun revokeGoogleAuthorization(accountId: AccountId): AppResult<Unit> {
        val localCredentialResult = accountRepository.credential(accountId)
        if (localCredentialResult is AppResult.Failure) return localCredentialResult

        return when (val credential = (localCredentialResult as AppResult.Success).value) {
            is AccountCredential.GoogleOAuth -> googleAuthorizationRepository.revoke(credential.email)
            is AccountCredential.ServiceAccount -> AppResult.Success(Unit)
        }
    }
}
