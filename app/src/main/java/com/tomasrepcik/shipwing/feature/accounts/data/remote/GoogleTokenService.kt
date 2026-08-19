package com.tomasrepcik.shipwing.feature.accounts.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.POST
import retrofit2.http.Url

interface GoogleTokenService {
    @FormUrlEncoded
    @POST
    suspend fun serviceAccountToken(
        @Url tokenUrl: String,
        @Field("grant_type") grantType: String,
        @Field("assertion") assertion: String,
    ): TokenResponse

}

data class TokenResponse(
    @SerializedName("access_token") val accessToken: String,
    @SerializedName("expires_in") val expiresInSeconds: Long,
    @SerializedName("token_type") val tokenType: String,
)
