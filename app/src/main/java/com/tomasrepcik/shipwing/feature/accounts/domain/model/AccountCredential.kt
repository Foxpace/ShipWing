package com.tomasrepcik.shipwing.feature.accounts.domain.model

sealed interface AccountCredential {
    val email: String

    data class ServiceAccount(
        override val email: String,
        val projectId: String,
        val privateKeyPem: String,
        val tokenUri: String,
    ) : AccountCredential

    data class GoogleOAuth(
        override val email: String,
        val accessToken: String,
    ) : AccountCredential
}
