package com.tomasrepcik.shipwing.platform.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import okhttp3.HttpUrl
import java.io.IOException
import kotlinx.serialization.SerializationException

@Serializable
internal data class GoogleApiErrorResponse(val error: GoogleApiError? = null) {
    companion object {
        val codec = Json { ignoreUnknownKeys = true }
    }
}

@Serializable
internal data class GoogleApiError(
    val details: List<GoogleApiErrorDetail> = emptyList(),
    val errors: List<GoogleApiErrorDetail> = emptyList(),
)

@Serializable
internal data class GoogleApiErrorDetail(
    val reason: String? = null,
    val metadata: Map<String, String> = emptyMap(),
)

internal fun HttpException.googleErrorContext(): Map<String, String> {
    val context = googleRequestContext(response()?.raw()?.request?.url)
    try {
        addGoogleErrorBodyContext(context)
    } catch (_: IOException) {
        return context
    } catch (_: SerializationException) {
        return context
    } catch (_: IllegalStateException) {
        // A consumed response body cannot supply more context.
    }
    return context
}

private fun HttpException.addGoogleErrorBodyContext(context: MutableMap<String, String>) {
    val source = response()?.errorBody()?.source() ?: return
    // Read a bounded copy. Never retain messages, consumers, URLs, or the body itself.
    if (source.request(MAX_ERROR_BYTES + 1)) return
    val payload = source.peek().readUtf8()
    val failure = GoogleApiErrorResponse.codec.decodeFromString<GoogleApiErrorResponse>(payload).error
    val details = failure?.details.orEmpty() + failure?.errors.orEmpty()
    details.firstNotNullOfOrNull { it.reason?.takeIf(GOOGLE_ERROR_REASONS::contains) }?.let { reason ->
        context["googleReason"] = reason
    }
    details.firstNotNullOfOrNull { it.metadata["service"]?.takeIf(GOOGLE_API_SERVICES::contains) }?.let { service ->
        context["googleService"] = service
    }
}

private fun googleRequestContext(url: HttpUrl?): MutableMap<String, String> {
    val context = mutableMapOf<String, String>()
    if (url == null || url.host !in GOOGLE_API_SERVICES) return context
    context["googleService"] = url.host
    val method = when {
        url.encodedPath.endsWith("apps:search") -> "apps.search"
        url.encodedPath.endsWith(":fetchReleaseFilterOptions") -> "apps.fetchReleaseFilterOptions"
        url.encodedPath.contains("/generatedApks/") -> "generatedApks"
        else -> null
    }
    if (method != null) context["googleMethod"] = method
    return context
}

internal val GOOGLE_API_SERVICES = setOf(
    "playdeveloperreporting.googleapis.com", "androidpublisher.googleapis.com", "oauth2.googleapis.com",
)
internal val GOOGLE_ERROR_REASONS = setOf(
    "SERVICE_DISABLED", "ACCESS_TOKEN_SCOPE_INSUFFICIENT", "IAM_PERMISSION_DENIED",
    "RATE_LIMIT_EXCEEDED", "QUOTA_EXCEEDED", "BILLING_DISABLED", "CONSUMER_INVALID",
    "ACCESS_TOKEN_EXPIRED", "ACCESS_TOKEN_INVALID", "insufficientPermissions", "accessNotConfigured",
    "forbidden", "dailyLimitExceeded", "rateLimitExceeded", "userRateLimitExceeded",
)
private const val MAX_ERROR_BYTES = 16_384L
