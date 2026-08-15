package com.tomasrepcik.shipwing.feature.applications.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

interface PlayReportingService {
    @GET("v1alpha1/apps:search")
    suspend fun applications(
        @Header("Authorization") authorization: String,
        @Query("pageSize") pageSize: Int = MAX_APPLICATION_PAGE_SIZE,
        @Query("pageToken") pageToken: String? = null,
    ): ReportingAppsResponse

    @GET("v1beta1/apps/{packageName}:fetchReleaseFilterOptions")
    suspend fun releaseFilterOptions(
        @Path("packageName") packageName: String,
        @Header("Authorization") authorization: String,
    ): ReleaseFilterOptionsResponse

    private companion object {
        const val MAX_APPLICATION_PAGE_SIZE = 1000
    }
}

interface AndroidPublisherService {
    @GET("androidpublisher/v3/applications/{packageName}/generatedApks/{versionCode}")
    suspend fun generatedApks(
        @Path("packageName") packageName: String,
        @Path("versionCode") versionCode: Long,
        @Header("Authorization") authorization: String,
    ): GeneratedApksResponse
}

data class ReportingAppsResponse(
    val apps: List<ReportingApp> = emptyList(),
    val nextPageToken: String? = null,
)

data class ReportingApp(
    val packageName: String,
    val displayName: String? = null,
)

data class ReleaseFilterOptionsResponse(
    val tracks: List<ReportingTrackDto> = emptyList(),
)

data class ReportingTrackDto(
    val displayName: String,
    val type: String,
    val servingReleases: List<ReportingReleaseDto> = emptyList(),
)

data class ReportingReleaseDto(
    val displayName: String? = null,
    val versionCodes: List<String> = emptyList(),
)

data class GeneratedApksResponse(
    @SerializedName("generatedApks")
    val generatedApksPerSigningKey: List<GeneratedApksForKeyDto> = emptyList(),
)

data class GeneratedApksForKeyDto(
    val certificateSha256Hash: String? = null,
    val generatedSplitApks: List<GeneratedApkDto> = emptyList(),
    val generatedStandaloneApks: List<GeneratedApkDto> = emptyList(),
    val generatedUniversalApk: GeneratedApkDto? = null,
    val generatedAssetPackSlices: List<GeneratedAssetPackSliceDto> = emptyList(),
    val generatedRecoveryModules: List<GeneratedApkDto> = emptyList(),
    val targetingInfo: TargetingInfoDto? = null,
)

data class GeneratedApkDto(
    val downloadId: String,
    val moduleName: String? = null,
    val splitId: String? = null,
    val variantId: Int? = null,
)

data class GeneratedAssetPackSliceDto(
    val downloadId: String,
    val moduleName: String,
    val sliceId: String,
)

data class TargetingInfoDto(
    val variant: List<SplitApkVariantDto> = emptyList(),
)

data class SplitApkVariantDto(
    val targeting: ApkTargetingDto? = null,
    val variantNumber: Int,
)

data class ApkTargetingDto(
    val abiTargeting: AbiTargetingDto? = null,
    val screenDensityTargeting: DensityTargetingDto? = null,
    val sdkVersionTargeting: SdkTargetingDto? = null,
)

data class AbiTargetingDto(val value: List<AbiDto> = emptyList())

data class AbiDto(val alias: String? = null)

data class DensityTargetingDto(val value: List<DensityDto> = emptyList())

data class DensityDto(
    val densityAlias: String? = null,
    @SerializedName("densityDpi") val density: Int? = null,
)

data class SdkTargetingDto(val value: List<SdkDto> = emptyList())

data class SdkDto(val min: Int? = null)
