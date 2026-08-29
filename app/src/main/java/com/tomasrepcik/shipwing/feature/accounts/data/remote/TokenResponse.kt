package com.tomasrepcik.shipwing.feature.accounts.data.remote

import com.google.gson.annotations.SerializedName

data class TokenResponse(
    @SerializedName("access_token") val accessToken: String,
    @SerializedName("expires_in") val expiresInSeconds: Long,
    @SerializedName("token_type") val tokenType: String,
)
