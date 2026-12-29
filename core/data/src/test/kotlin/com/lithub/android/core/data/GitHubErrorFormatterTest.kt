package com.lithub.android.core.data

import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorException
import com.lithub.android.core.model.GitHubErrorFormatter
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException

class GitHubErrorFormatterTest {
    private fun httpException(
        code: Int,
        headers: Map<String, String> = emptyMap(),
        body: String = "{}",
    ): HttpException {
        val rawResponse =
            okhttp3.Response
                .Builder()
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
    fun `classifies HTTP 401, 403, 404, 422, 429, and 5xx into typed errors`() {
        assertEquals(GitHubError.SessionExpired, GitHubErrorFormatter.classify(httpException(401)))
        assertEquals(
            GitHubError.RateLimited,
            GitHubErrorFormatter.classify(httpException(403, mapOf("X-RateLimit-Remaining" to "0"))),
        )
        assertEquals(
            GitHubError.RateLimited,
            GitHubErrorFormatter.classify(httpException(403, mapOf("Retry-After" to "60"))),
        )
        assertEquals(GitHubError.Forbidden, GitHubErrorFormatter.classify(httpException(403)))
        assertEquals(GitHubError.NotFound, GitHubErrorFormatter.classify(httpException(404)))
        assertEquals(GitHubError.ValidationFailed, GitHubErrorFormatter.classify(httpException(422)))
        assertEquals(GitHubError.RateLimited, GitHubErrorFormatter.classify(httpException(429)))
        assertEquals(GitHubError.ServerUnavailable, GitHubErrorFormatter.classify(httpException(503)))
    }

    @Test
    fun `classifies network, timeout, and SSL exceptions into typed errors`() {
        assertEquals(GitHubError.NoInternet, GitHubErrorFormatter.classify(UnknownHostException("api.github.com")))
        assertEquals(GitHubError.NoInternet, GitHubErrorFormatter.classify(ConnectException("Failed to connect")))
        assertEquals(GitHubError.Timeout, GitHubErrorFormatter.classify(SocketTimeoutException("timeout")))
        assertEquals(GitHubError.SslError, GitHubErrorFormatter.classify(SSLHandshakeException("handshake failed")))
        assertEquals(GitHubError.NetworkError, GitHubErrorFormatter.classify(IOException("stream reset")))
    }

    @Test
    fun `classifies raw HTTP status strings without leaking raw text`() {
        assertEquals(GitHubError.SessionExpired, GitHubErrorFormatter.classify(RuntimeException("HTTP 401 ")))
        assertEquals(GitHubError.Forbidden, GitHubErrorFormatter.classify(RuntimeException("HTTP 403 Forbidden")))
        assertEquals(
            GitHubError.Unknown,
            GitHubErrorFormatter.classify(RuntimeException("Unable to resolve host api.github.com")),
        )
    }

    @Test
    fun `classifies OAuth App org access restriction errors cleanly`() {
        val rawMessage =
            "Although you appear to have the correct authorization credentials, the `MeloX-Third` " +
                "organization has enabled OAuth App access restrictions, meaning that data access to " +
                "third-parties is limited. For more information on these restrictions, including how to " +
                "enable this app, visit https://docs.github.com/articles/" +
                "restricting-access-to-your-organization-s-data/"
        val error = IllegalStateException(rawMessage)
        assertTrue(GitHubErrorFormatter.isOAuthAppRestrictionError(error))
        assertEquals(
            GitHubError.OAuthOrgRestricted(orgName = "MeloX-Third"),
            GitHubErrorFormatter.classify(error),
        )

        val genericError = IllegalStateException("This org enabled OAuth App access restrictions.")
        assertTrue(GitHubErrorFormatter.isOAuthAppRestrictionError(genericError))
        assertEquals(
            GitHubError.OAuthOrgRestricted(orgName = null),
            GitHubErrorFormatter.classify(genericError),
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
            """{"message":"Although you appear to have the correct authorization credentials, the """ +
                """`MeloX-Third` organization has enabled OAuth App access restrictions."}"""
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

        val generic403 =
            httpException(
                code = 403,
                body = """{"message":"Organization has enabled OAuth App access restrictions."}""",
            )
        assertEquals(
            "This organization restricts OAuth App access. Request org approval or sign in with a classic PAT.",
            GitHubErrorFormatter.format(generic403),
        )
    }

    @Test
    fun `classifies HTTP 405 and 409 cleanly`() {
        assertEquals(
            GitHubError.Forbidden,
            GitHubErrorFormatter.classify(httpException(405)),
        )
        assertEquals(
            GitHubError.ValidationFailed,
            GitHubErrorFormatter.classify(httpException(409)),
        )
    }

    @Test
    fun `filters raw serialization error messages`() {
        val cases =
            listOf(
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

    @Test
    fun `classifies untyped exceptions default-safely without CustomMessage pass-through`() {
        val jargonInputs =
            listOf(
                IllegalArgumentException("Commit range SHAs must not be blank"),
                IllegalArgumentException("Comparison refs must not be blank"),
                IllegalArgumentException("Valid repository, issue number, and cursor are required"),
                IllegalArgumentException("Invalid workflow run ID."),
                IllegalArgumentException("Invalid release ID"),
            )
        jargonInputs.forEach { error ->
            val classified = GitHubErrorFormatter.classify(error)
            assertFalse(
                "Expected '${error.message}' not to pass through as CustomMessage",
                classified is GitHubError.CustomMessage,
            )
            assertEquals(GitHubError.ValidationFailed, classified)
        }

        val unrecognizedInputs =
            listOf(
                IllegalStateException("Branch protection requires a pull request."),
                IllegalStateException("Failed to create branch"),
                RuntimeException("Could not resolve current file SHA on main."),
            )
        unrecognizedInputs.forEach { error ->
            val classified = GitHubErrorFormatter.classify(error)
            assertFalse(
                "Expected '${error.message}' not to pass through as CustomMessage",
                classified is GitHubError.CustomMessage,
            )
            assertEquals(GitHubError.Unknown, classified)
        }

        assertEquals(GitHubError.Unknown, GitHubErrorFormatter.classify(null))
        assertEquals(GitHubError.Unknown, GitHubErrorFormatter.classify(RuntimeException()))
    }

    @Test
    fun `distinguishes transient network failures from permanent HTTP errors`() {
        assertTrue(GitHubErrorFormatter.isTransientNetworkFailure(UnknownHostException("api.github.com")))
        assertTrue(GitHubErrorFormatter.isTransientNetworkFailure(ConnectException("Failed to connect")))
        assertTrue(GitHubErrorFormatter.isTransientNetworkFailure(SocketTimeoutException("timeout")))
        assertTrue(GitHubErrorFormatter.isTransientNetworkFailure(IOException("stream reset")))
        assertTrue(GitHubErrorFormatter.isTransientNetworkFailure(httpException(500)))
        assertTrue(GitHubErrorFormatter.isTransientNetworkFailure(httpException(503)))

        assertFalse(GitHubErrorFormatter.isTransientNetworkFailure(httpException(401)))
        assertFalse(GitHubErrorFormatter.isTransientNetworkFailure(httpException(403)))
        assertFalse(
            GitHubErrorFormatter.isTransientNetworkFailure(
                httpException(
                    403,
                    mapOf(
                        "X-RateLimit-Remaining" to "0",
                    ),
                ),
            ),
        )
        assertFalse(GitHubErrorFormatter.isTransientNetworkFailure(httpException(404)))
        assertFalse(GitHubErrorFormatter.isTransientNetworkFailure(httpException(422)))
        assertFalse(GitHubErrorFormatter.isTransientNetworkFailure(httpException(429)))
        assertFalse(GitHubErrorFormatter.isTransientNetworkFailure(SSLHandshakeException("handshake failed")))
        assertFalse(GitHubErrorFormatter.isTransientNetworkFailure(IllegalStateException("Validation error")))
        assertFalse(GitHubErrorFormatter.isTransientNetworkFailure(null))
    }

    @Test
    fun `detects timeout failures including wrapped causes`() {
        assertTrue(GitHubErrorFormatter.isTimeoutFailure(SocketTimeoutException("read timed out")))
        assertTrue(
            GitHubErrorFormatter.isTimeoutFailure(
                IOException("Wrapped timeout", SocketTimeoutException("read timed out")),
            ),
        )
        assertFalse(GitHubErrorFormatter.isTimeoutFailure(UnknownHostException("api.github.com")))
        assertFalse(GitHubErrorFormatter.isTimeoutFailure(httpException(503)))
        assertFalse(GitHubErrorFormatter.isTimeoutFailure(null))
    }

    @Test
    fun `filters GraphQL, node ID, payload, and MediaStore technical messages away from CustomMessage`() {
        val rawMessages =
            listOf(
                "Missing GraphQL data",
                "GraphQL request failed",
                "Repository owner/repo is missing GraphQL node ID",
                "Pull request #42 is missing node_id",
                "Missing createDiscussion payload",
                "Failed to create MediaStore entry for app.apk",
                "Failed to open MediaStore output stream for app.apk",
            )
        rawMessages.forEach { raw ->
            val classified = GitHubErrorFormatter.classify(IllegalStateException(raw))
            assertFalse(
                "Expected '$raw' not to pass through as CustomMessage",
                classified is GitHubError.CustomMessage,
            )
            assertEquals(GitHubError.Unknown, classified)
        }
    }

    @Test
    fun `classifies typed GitHubErrorException directly and through cause chain`() {
        assertEquals(
            GitHubError.MissingOAuthClientId,
            GitHubErrorFormatter.classify(GitHubErrorException(GitHubError.MissingOAuthClientId)),
        )
        assertEquals(
            GitHubError.OAuthStateMismatch,
            GitHubErrorFormatter.classify(GitHubErrorException(GitHubError.OAuthStateMismatch)),
        )
        assertEquals(
            GitHubError.ServerUnavailable,
            GitHubErrorFormatter.classify(
                RuntimeException(
                    "wrapper",
                    GitHubErrorException(GitHubError.ServerUnavailable, "Missing GraphQL data"),
                ),
            ),
        )
    }

    @Test
    fun `MissingOAuthClientId default copy directs to sign-in dialog or PAT without mentioning Settings`() {
        val copy = GitHubErrorFormatter.run { GitHubError.MissingOAuthClientId.defaultEnglish() }
        assertTrue(copy.contains("sign-in dialog", ignoreCase = true))
        assertTrue(copy.contains("Personal Access Token", ignoreCase = true))
        assertFalse(copy.contains("Settings", ignoreCase = true))
    }

    @Test
    fun `extractGraphQlError maps GraphQL errors to typed localized GitHubError variants`() {
        val genericGraphQl =
            buildJsonObject {
                put(
                    "errors",
                    buildJsonArray {
                        add(buildJsonObject { put("message", "Field 'foo' doesn't exist on type 'Repository'") })
                    },
                )
            }
        assertEquals(GitHubError.ServerUnavailable, genericGraphQl.extractGraphQlError()?.first)

        val notFoundGraphQl =
            buildJsonObject {
                put(
                    "errors",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("type", "NOT_FOUND")
                                put("message", "Could not resolve to a Repository")
                            },
                        )
                    },
                )
            }
        assertEquals(GitHubError.NotFound, notFoundGraphQl.extractGraphQlError()?.first)
    }
}
