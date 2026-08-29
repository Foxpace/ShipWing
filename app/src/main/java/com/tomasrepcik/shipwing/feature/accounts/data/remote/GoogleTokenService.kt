package com.tomasrepcik.shipwing.feature.accounts.data.remote

import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.POST
import retrofit2.http.Url

interface GoogleTokenService {
    @FormUrlEncoded
    @POST
    suspend fun exchangeServiceAccountToken(
        @Url tokenUrl: String,
        @Field("grant_type") grantType: String,
        @Field("assertion") assertion: String,
    ): TokenResponse

}
