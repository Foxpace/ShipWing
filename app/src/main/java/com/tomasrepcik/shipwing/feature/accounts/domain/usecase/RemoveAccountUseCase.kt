package com.tomasrepcik.shipwing.feature.accounts.domain.usecase

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.feature.accounts.domain.model.AccountCredential
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.GoogleAuthorizationRepository
import com.tomasrepcik.shipwing.feature.downloads.domain.repository.DownloadRepository
import com.tomasrepcik.shipwing.feature.history.domain.repository.HistoryRepository
import com.tomasrepcik.shipwing.feature.settings.domain.repository.SettingsRepository

class RemoveAccountUseCase(
    private val accounts: AccountRepository,
    private val downloads: DownloadRepository,
    private val history: HistoryRepository,
    private val settings: SettingsRepository,
    private val authorization: GoogleAuthorizationRepository,
) {
    suspend operator fun invoke(accountId: AccountId): AppResult<Unit> =
        revokeGoogleAuthorization(accountId)
            .andThen { downloads.deleteForAccount(accountId) }
            .andThen { history.deleteForAccount(accountId) }
            .andThen { settings.deleteForAccount(accountId) }
            .andThen { accounts.remove(accountId) }

    private suspend fun revokeGoogleAuthorization(accountId: AccountId): AppResult<Unit> =
        when (val result = accounts.credential(accountId)) {
            is AppResult.Success -> when (val credential = result.value) {
                is AccountCredential.GoogleOAuth -> authorization.revoke(credential.email)
                is AccountCredential.ServiceAccount -> AppResult.Success(Unit)
            }
            is AppResult.Failure -> result
        }

    private suspend fun AppResult<Unit>.andThen(
        block: suspend () -> AppResult<Unit>,
    ): AppResult<Unit> = when (this) {
        is AppResult.Success -> block()
        is AppResult.Failure -> this
    }
}
