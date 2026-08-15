package com.tomasrepcik.shipwing.feature.accounts.domain.usecase

import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.model.AccountId
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.AccountRepository
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.GoogleProfileRepository

class ConnectGoogleAccountUseCase(
    private val profiles: GoogleProfileRepository,
    private val accounts: AccountRepository,
) {
    suspend operator fun invoke(accessToken: String): AppResult<AccountId> =
        when (val profile = profiles.email(accessToken)) {
            is AppResult.Success -> accounts.saveGoogleAccount(profile.value, accessToken)
            is AppResult.Failure -> profile
        }
}
