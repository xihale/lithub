package com.lithub.android.core.data

import com.lithub.android.core.model.GitHubErrorFormatter
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class GitHubErrorFormatterTest {

    private fun httpException(code: Int, headers: Map<String, String> = emptyMap()): HttpException {
        val rawResponse = okhttp3.Response.Builder()
            .request(Request.Builder().url("https://api.github.com/user").build())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("Error $code")
            .headers(Headers.Builder().apply { headers.forEach { (k, v) -> add(k, v) } }.build())
            .body("{}".toResponseBody("application/json".toMediaType()))
            .build()
        return HttpException(Response.error<Any>("{}".toResponseBody("application/json".toMediaType()), rawResponse))
    }

    @Test
    fun `formats HTTP 401, 403, 404, 422, and 5xx cleanly`() {
        assertEquals(
            "Your GitHub session expired. Please sign in again.",
            GitHubErrorFormatter.format(httpException(401)),
        )
        assertEquals(
            "GitHub rate limit reached. Try again shortly.",
            GitHubErrorFormatter.format(httpException(403, mapOf("X-RateLimit-Remaining" to "0"))),
        )
        assertEquals(
            "You don't have permission to access this resource.",
            GitHubErrorFormatter.format(httpException(403)),
        )
        assertEquals(
            "Not found on GitHub.",
            GitHubErrorFormatter.format(httpException(404)),
        )
        assertEquals(
            "GitHub rejected this request. Please check your input.",
            GitHubErrorFormatter.format(httpException(422)),
        )
        assertEquals(
            "GitHub is temporarily unavailable. Try again shortly.",
            GitHubErrorFormatter.format(httpException(503)),
        )
    }

    @Test
    fun `formats network exceptions cleanly`() {
        assertEquals(
            "No internet connection.",
            GitHubErrorFormatter.format(UnknownHostException("api.github.com")),
        )
        assertEquals(
            "No internet connection.",
            GitHubErrorFormatter.format(ConnectException("Failed to connect")),
        )
        assertEquals(
            "Request timed out. Try again.",
            GitHubErrorFormatter.format(SocketTimeoutException("timeout")),
        )
    }

    @Test
    fun `never leaks raw HTTP status strings`() {
        val formatted401 = GitHubErrorFormatter.format(RuntimeException("HTTP 401 "))
        assertEquals("Your GitHub session expired. Please sign in again.", formatted401)
        assertFalse(formatted401.contains("HTTP 401"))

        val formatted403 = GitHubErrorFormatter.format(RuntimeException("HTTP 403 Forbidden"))
        assertEquals("You don't have permission to access this resource.", formatted403)
        assertFalse(formatted403.contains("HTTP 403"))
    }
}
