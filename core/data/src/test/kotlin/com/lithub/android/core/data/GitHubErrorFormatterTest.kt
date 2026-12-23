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

    private fun httpException(
        code: Int,
        headers: Map<String, String> = emptyMap(),
        body: String = "{}",
    ): HttpException {
        val rawResponse = okhttp3.Response.Builder()
            .request(Request.Builder().url("https://api.github.com/user").build())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("Error $code")
            .headers(Headers.Builder().apply { headers.forEach { (k, v) -> add(k, v) } }.build())
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
        return HttpException(Response.error<Any>(body.toResponseBody("application/json".toMediaType()), rawResponse))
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

    @Test
    fun `formats OAuth App org access restriction errors cleanly`() {
        val rawMessage =
            "Although you appear to have the correct authorization credentials, the `MeloX-Third` " +
                "organization has enabled OAuth App access restrictions, meaning that data access to " +
                "third-parties is limited. For more information on these restrictions, including how to " +
                "enable this app, visit https://docs.github.com/articles/restricting-access-to-your-organization-s-data/"
        val error = IllegalStateException(rawMessage)
        assertEquals(true, GitHubErrorFormatter.isOAuthAppRestrictionError(error))
        assertEquals(
            "MeloX-Third restricts OAuth App access. Request org approval or sign in with a classic PAT.",
            GitHubErrorFormatter.format(error),
        )

        val genericError = IllegalStateException("This org enabled OAuth App access restrictions.")
        assertEquals(true, GitHubErrorFormatter.isOAuthAppRestrictionError(genericError))
        assertEquals(
            "This organization restricts OAuth App access. Request org approval or sign in with a classic PAT.",
            GitHubErrorFormatter.format(genericError),
        )
        assertFalse(GitHubErrorFormatter.isOAuthAppRestrictionError(RuntimeException("Network timeout")))
    }

    @Test
    fun `detects HTTP 404 not found errors cleanly`() {
        assertEquals(true, GitHubErrorFormatter.isNotFoundError(httpException(404)))
        assertEquals(true, GitHubErrorFormatter.isNotFoundError(RuntimeException("HTTP 404 Not Found")))
        assertFalse(GitHubErrorFormatter.isNotFoundError(httpException(403)))
        assertFalse(GitHubErrorFormatter.isNotFoundError(httpException(500)))
        assertFalse(GitHubErrorFormatter.isNotFoundError(UnknownHostException("api.github.com")))
        assertFalse(GitHubErrorFormatter.isNotFoundError(null))
    }

    @Test
    fun `formats Retrofit HTTP 403 OAuth App org restriction from error body and cause chain`() {
        val orgBody =
            """{"message":"Although you appear to have the correct authorization credentials, the `MeloX-Third` organization has enabled OAuth App access restrictions."}"""
        val http403 = httpException(code = 403, body = orgBody)

        assertEquals(true, GitHubErrorFormatter.isOAuthAppRestrictionError(http403))
        assertEquals(
            "MeloX-Third restricts OAuth App access. Request org approval or sign in with a classic PAT.",
            GitHubErrorFormatter.format(http403),
        )

        val wrapped = IllegalStateException("Sync failed", http403)
        assertEquals(true, GitHubErrorFormatter.isOAuthAppRestrictionError(wrapped))
        assertEquals(
            "MeloX-Third restricts OAuth App access. Request org approval or sign in with a classic PAT.",
            GitHubErrorFormatter.format(wrapped),
        )

        val generic403 = httpException(
            code = 403,
            body = """{"message":"Organization has enabled OAuth App access restrictions."}""",
        )
        assertEquals(
            "This organization restricts OAuth App access. Request org approval or sign in with a classic PAT.",
            GitHubErrorFormatter.format(generic403),
        )
    }

    @Test
    fun `formats HTTP 405 and 409 cleanly`() {
        assertEquals(
            "This action isn't allowed on GitHub.",
            GitHubErrorFormatter.format(httpException(405)),
        )
        assertEquals(
            "This resource has a conflict or is out of date. Refresh and try again.",
            GitHubErrorFormatter.format(httpException(409)),
        )
    }

    @Test
    fun `filters raw serialization error messages`() {
        val cases = listOf(
            "kotlinx.serialization.json.internal.JsonDecodingException: Unexpected JSON token at offset 12",
            "Fields [id, login] are required for type with serial name 'UserDto', but they were missing",
            "com.google.gson.JsonSyntaxException: Expected BEGIN_OBJECT but was STRING",
            "Illegal input: Unexpected EOF",
        )
        cases.forEach { raw ->
            assertEquals(
                "Something went wrong. Please try again.",
                GitHubErrorFormatter.format(IllegalStateException(raw)),
            )
        }
    }
}
