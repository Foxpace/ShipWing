package com.tomasrepcik.shipwing.accounts.google

import retrofit2.http.GET
import retrofit2.http.Header

interface GoogleUserInfoService {
    @GET("oauth2/v3/userinfo")
    suspend fun fetchUserInfo(
        @Header("Authorization") authorization: String,
    ): GoogleUserInfoDto
}
