package com.tomasrepcik.shipwing.storeapps.googleplay

import com.google.gson.annotations.SerializedName
import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.AppResult
import com.tomasrepcik.shipwing.platform.map
import com.tomasrepcik.shipwing.platform.network.googleBodyResult
import com.tomasrepcik.shipwing.platform.then
import com.tomasrepcik.shipwing.storeapps.ReportedBuildsRepository
import com.tomasrepcik.shipwing.storeapps.StoreAppPackageId
import java.time.LocalDate
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

internal class GooglePlayReportedBuildsRepository(
    private val client: AuthorizedGooglePlayClient,
    private val reports: PlayBuildHistoryService,
    private val publisher: AndroidPublisherService,
) : ReportedBuildsRepository {
    override suspend fun hasGeneratedApks(id: StoreAppPackageId, versionCode: Long): AppResult<Boolean> =
        client.executeResult(id.accountId, OPERATION) { authorization ->
            val result = publisher.fetchDownloadableApks(
                id.packageName, versionCode, authorization, fields = "generatedApks(certificateSha256Hash)",
            ).googleBodyResult(OPERATION)
            if (result is AppResult.Failure && result.error.code == AppErrorCode.NOT_FOUND) {
                AppResult.Success(false)
            } else {
                result.map { !it.apkSetsBySigningKey.isNullOrEmpty() }
            }
        }

    override suspend fun versionCodes(id: StoreAppPackageId): AppResult<Set<Long>> =
        client.executeResult(id.accountId, OPERATION) { authorization ->
            reports.availableDates(id.packageName, authorization).googleBodyResult(OPERATION).then { dates ->
                val end = dates.dailyEnd()
                if (end == null) AppResult.Success(emptySet())
                else loadVersionCodes(id.packageName, authorization, end)
            }
        }

    private suspend fun loadVersionCodes(
        packageName: String,
        authorization: String,
        end: ReportingDate,
    ): AppResult<Set<Long>> {
        val timeline = ReportingTimeline(end.minusDays(HISTORY_DAYS), end)
        val codes = mutableSetOf<Long>()
        var token: String? = null
        do {
            val request = ReportingBuildQuery(timeline, token)
            val page = reports.queryBuilds(packageName, authorization, request).googleBodyResult(OPERATION)
            if (page is AppResult.Failure) return page

            val result = (page as AppResult.Success).value
            result.rows.orEmpty()
                .flatMap { it.dimensions.orEmpty() }
                .mapNotNullTo(codes) { it.versionCode() }
            token = result.nextPageToken
        } while (!token.isNullOrBlank())
        return AppResult.Success(codes)
    }

    private companion object {
        const val OPERATION = "reportedBuilds"
        const val HISTORY_DAYS = 90L
    }
}

internal interface PlayBuildHistoryService {
    @GET("v1beta1/apps/{packageName}/crashRateMetricSet")
    suspend fun availableDates(
        @Path("packageName") packageName: String,
        @Header("Authorization") authorization: String,
    ): Response<ReportingDates>

    // This read-only query requests only version numbers, omitting metric values from the response.
    @POST("v1beta1/apps/{packageName}/crashRateMetricSet:query?fields=rows(dimensions),nextPageToken")
    suspend fun queryBuilds(
        @Path("packageName") packageName: String,
        @Header("Authorization") authorization: String,
        @Body query: ReportingBuildQuery,
    ): Response<ReportingBuildPage>
}

internal data class ReportingBuildQuery(
    val timelineSpec: ReportingTimeline,
    val pageToken: String?,
    val dimensions: List<String> = listOf("versionCode"),
    val metrics: List<String> = listOf("distinctUsers"),
    val pageSize: Int = 10000,
)

internal data class ReportingTimeline(
    val startTime: ReportingDate,
    val endTime: ReportingDate,
    val aggregationPeriod: String = "DAILY",
)

internal data class ReportingDates(val freshnessInfo: ReportingFreshnessInfo?) {
    fun dailyEnd(): ReportingDate? = freshnessInfo?.freshnesses.orEmpty()
        .firstOrNull { it.aggregationPeriod == "DAILY" }?.latestEndTime
}

internal data class ReportingFreshnessInfo(val freshnesses: List<ReportingFreshness>?)
internal data class ReportingFreshness(val aggregationPeriod: String?, val latestEndTime: ReportingDate?)
internal data class ReportingTimeZone(val id: String)

internal data class ReportingDate(val year: Int, val month: Int, val day: Int, val timeZone: ReportingTimeZone?) {
    fun minusDays(days: Long): ReportingDate {
        val earlier = LocalDate.of(year, month, day).minusDays(days)
        return ReportingDate(earlier.year, earlier.monthValue, earlier.dayOfMonth, timeZone)
    }
}

internal data class ReportingBuildPage(val rows: List<ReportingBuildRow>?, val nextPageToken: String?)
internal data class ReportingBuildRow(val dimensions: List<ReportingBuildDimension>?)

internal data class ReportingBuildDimension(
    val dimension: String?,
    @SerializedName("int64Value", alternate = ["stringValue"]) val value: String?,
) {
    fun versionCode(): Long? = value?.toLongOrNull()?.takeIf { dimension == "versionCode" && it > 0 }
}
