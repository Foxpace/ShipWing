package com.tomasrepcik.shipwing.downloads.transfer

import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Streaming
import retrofit2.http.Url

interface ApkDownloadService {
    @Streaming
    @GET
    suspend fun download(
        @Url url: String,
        @Header("Authorization") authorization: String,
    ): ResponseBody
}
