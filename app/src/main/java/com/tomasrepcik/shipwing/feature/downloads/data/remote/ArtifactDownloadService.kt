package com.tomasrepcik.shipwing.feature.downloads.data.remote

import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Streaming
import retrofit2.http.Url

interface ArtifactDownloadService {
    @Streaming
    @GET
    suspend fun download(
        @Url url: String,
        @Header("Authorization") authorization: String,
    ): ResponseBody
}
