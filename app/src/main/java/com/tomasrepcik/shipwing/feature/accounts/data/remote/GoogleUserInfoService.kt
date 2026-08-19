package com.tomasrepcik.shipwing.feature.accounts.data.remote

import retrofit2.http.GET
import retrofit2.http.Header

interface GoogleUserInfoService {
    @GET("oauth2/v3/userinfo")
    suspend fun userInfo(
        @Header("Authorization") authorization: String,
    ): GoogleUserInfoDto
}

data class GoogleUserInfoDto(
    val email: String? = null,
)
