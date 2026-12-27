package com.tomasrepcik.shipwing.platform.network

import com.tomasrepcik.shipwing.platform.AppErrorCode
import com.tomasrepcik.shipwing.platform.toDiagnosticIssue
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class GoogleApiErrorTest {
    @Test
    fun `Given a disabled API when Google rejects refresh then its safe reason and endpoint are retained`() {
        // GIVEN
        val failure = httpFailure("""
            {"error":{"message":"secret account@example.com","details":[{
                "reason":"SERVICE_DISABLED",
                "metadata":{"service":"playdeveloperreporting.googleapis.com","consumer":"private-project"}
            }]}}
        """.trimIndent())

        // WHEN
        val error = failure.toNetworkError("metadata refresh")
        val snapshot = error.toDiagnosticIssue()

        // THEN
        assertEquals(AppErrorCode.FORBIDDEN, error.code)
        assertEquals("SERVICE_DISABLED", snapshot.context["googleReason"])
        assertEquals("playdeveloperreporting.googleapis.com", snapshot.context["googleService"])
        assertEquals("apps.search", snapshot.context["googleMethod"])
        assertFalse(snapshot.toString().contains("secret"))
        assertFalse(snapshot.toString().contains("private-project"))
    }

    @Test
    fun `Given insufficient scopes when Google rejects refresh then the specific reason is retained`() {
        // GIVEN
        val failure = httpFailure("""
            {"error":{"details":[{"reason":"ACCESS_TOKEN_SCOPE_INSUFFICIENT"}]}}
        """.trimIndent())

        // WHEN
        val error = failure.toNetworkError("metadata refresh")

        // THEN
        assertEquals("ACCESS_TOKEN_SCOPE_INSUFFICIENT", error.context["googleReason"])
    }

    @Test
    fun `Given malformed or unknown vendor data when rejected then the original status remains`() {
        for (body in listOf("not json", """{"error":{"details":[{"reason":"private-token"}]}}""")) {
            // GIVEN
            val failure = httpFailure(body)

            // WHEN
            val error = failure.toNetworkError("metadata refresh")

            // THEN
            assertEquals(AppErrorCode.FORBIDDEN, error.code)
            assertEquals("403", error.context["httpStatus"])
            assertFalse(error.context.containsKey("googleReason"))
        }
    }

    private fun httpFailure(body: String): HttpException {
        val request = Request.Builder()
            .url("https://playdeveloperreporting.googleapis.com/v1alpha1/apps:search")
            .build()
        val raw = okhttp3.Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
            .code(403).message("Forbidden").build()
        return HttpException(Response.error<Unit>(body.toResponseBody(), raw))
    }
}
