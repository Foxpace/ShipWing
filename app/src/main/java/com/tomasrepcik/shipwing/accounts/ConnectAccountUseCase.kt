package com.tomasrepcik.shipwing.accounts

import com.tomasrepcik.shipwing.accounts.google.GoogleAuthorizationRepository
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.map
import com.tomasrepcik.shipwing.platform.recordFailure
import com.tomasrepcik.shipwing.platform.then
import com.tomasrepcik.shipwing.storeapps.refresh.RefreshStoreAppsUseCase

class ConnectAccountUseCase(
    private val google: GoogleAuthorizationRepository,
    private val accounts: AccountRepository,
    private val refreshApps: RefreshStoreAppsUseCase,
) {
    suspend fun connectGoogle(accessToken: String): AppResult<AccountId> =
        google.loadEmailAddress(accessToken)
            .then { email -> accounts.saveGoogleAccount(email) }
            .recordFailure("connectGoogleAccount")
            .then { refreshConnectedAccount(it) }

    suspend fun importServiceAccount(json: String): AppResult<AccountId> =
        accounts.importServiceAccount(json)
            .recordFailure("importServiceAccount")
            .then { refreshConnectedAccount(it) }

    private suspend fun refreshConnectedAccount(id: AccountId): AppResult<AccountId> =
        refreshApps.refreshConnectedAccount(id).map { id }
}
