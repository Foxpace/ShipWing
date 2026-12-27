package com.tomasrepcik.shipwing.storeapps.googleplay

import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

interface PlayReportingService {
    @GET("v1alpha1/apps:search")
    suspend fun searchApplications(
        @Header("Authorization") authorization: String,
        @Query("pageSize") pageSize: Int = MAX_APPLICATION_PAGE_SIZE,
        @Query("pageToken") pageToken: String? = null,
    ): ReportingAppsResponse

    @GET("v1beta1/apps/{packageName}:fetchReleaseFilterOptions")
    suspend fun fetchReleaseFilterOptions(
        @Path("packageName") packageName: String,
        @Header("Authorization") authorization: String,
    ): ReleaseFilterOptionsResponse

    private companion object {
        const val MAX_APPLICATION_PAGE_SIZE = 1000
    }
}

interface AndroidPublisherService {
    @GET("androidpublisher/v3/applications/{packageName}/generatedApks/{versionCode}")
    suspend fun fetchDownloadableApks(
        @Path("packageName") packageName: String,
        @Path("versionCode") versionCode: Long,
        @Header("Authorization") authorization: String,
        @Query("fields") fields: String? = null,
    ): retrofit2.Response<GooglePlayApksResponse>
}
