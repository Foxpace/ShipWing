package com.tomasrepcik.shipwing.feature.accounts.data.repository

import android.accounts.Account
import android.content.Context
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.Scopes
import com.google.android.gms.common.api.Scope
import com.tomasrepcik.shipwing.core.common.AppResult
import com.tomasrepcik.shipwing.core.common.suspendAppResultOf
import com.tomasrepcik.shipwing.core.network.toNetworkError
import com.tomasrepcik.shipwing.feature.accounts.domain.repository.GoogleAuthorizationRepository
import kotlinx.coroutines.tasks.await

class GoogleIdentityAuthorizationRepository(context: Context) : GoogleAuthorizationRepository {
    private val client = Identity.getAuthorizationClient(context.applicationContext)

    override suspend fun revoke(email: String): AppResult<Unit> = suspendAppResultOf(
        { throwable -> throwable.toNetworkError("Google authorization revocation") },
    ) {
        val request = RevokeAccessRequest.builder()
            .setAccount(Account(email, GOOGLE_ACCOUNT_TYPE))
            .setScopes(REQUESTED_SCOPES)
            .build()
        client.revokeAccess(request).await()
    }

    private companion object {
        private const val GOOGLE_ACCOUNT_TYPE = "com.google"
        private const val ANDROID_PUBLISHER_SCOPE = "https://www.googleapis.com/auth/androidpublisher"
        private const val PLAY_REPORTING_SCOPE = "https://www.googleapis.com/auth/playdeveloperreporting"
        private val REQUESTED_SCOPES = listOf(
            Scope(ANDROID_PUBLISHER_SCOPE),
            Scope(PLAY_REPORTING_SCOPE),
            Scope(Scopes.EMAIL),
        )
    }
}
