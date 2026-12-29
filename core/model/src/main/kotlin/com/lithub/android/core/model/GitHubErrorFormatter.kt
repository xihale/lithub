package com.lithub.android.core.model

import kotlinx.serialization.Serializable
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

@Serializable
sealed interface GitHubError {
    @Serializable
    data object NoInternet : GitHubError

    @Serializable
    data object Timeout : GitHubError

    @Serializable
    data object SslError : GitHubError

    @Serializable
    data object NetworkError : GitHubError

    @Serializable
    data object SessionExpired : GitHubError

    @Serializable
    data object RateLimited : GitHubError

    @Serializable
    data object Forbidden : GitHubError

    @Serializable
    data object NotFound : GitHubError

    @Serializable
    data object ValidationFailed : GitHubError

    @Serializable
    data object ServerUnavailable : GitHubError

    @Serializable
    data class OAuthOrgRestricted(
        val orgName: String? = null,
    ) : GitHubError

    @Serializable
    data object MissingOAuthClientId : GitHubError

    @Serializable
    data object OAuthStateMismatch : GitHubError

    @Serializable
    data object AuthCanceled : GitHubError

    @Serializable
    data object AuthCallbackIncomplete : GitHubError

    @Serializable
    data object AuthFailed : GitHubError

    @Serializable
    data object AuthStartFailed : GitHubError

    @Serializable
    data object AuthDeviceFlowInvalidResponse : GitHubError

    @Serializable
    data object AuthDeviceCodeExpired : GitHubError

    @Serializable
    data object AuthPkceSessionMissing : GitHubError

    @Serializable
    data object AuthPkceSessionExpired : GitHubError

    @Serializable
    data object AuthNoAccessToken : GitHubError

    @Serializable
    data object AuthEmptyToken : GitHubError

    @Serializable
    data object AuthInvalidTokenCharacters : GitHubError

    @Serializable
    data object AuthInvalidEnterpriseHost : GitHubError

    @Serializable
    data class CustomMessage(
        val message: String,
    ) : GitHubError

    @Serializable
    data object Unknown : GitHubError
}

class GitHubErrorException(
    val githubError: GitHubError,
    message: String? = null,
    cause: Throwable? = null,
) : IllegalStateException(
        message ?: GitHubErrorFormatter.run { githubError.defaultEnglish() },
        cause,
    )

object GitHubErrorFormatter {
    private val rawHttpRegex = Regex("""(?i)\bHTTP\s+(\d{3})\b""")
    private val oauthOrgNameRegex = Regex("""the\s+`([^`]+)`\s+organization""", RegexOption.IGNORE_CASE)

    private data class HttpErrorInfo(
        val code: Int,
        val rateLimitRemaining: String? = null,
        val retryAfter: String? = null,
        val errorBody: String? = null,
    )

    fun classify(error: Throwable?): GitHubError {
        if (error == null) return GitHubError.Unknown

        val typedError = findTypedGitHubError(error)
        if (typedError != null) {
            return typedError
        }

        val oauthRestrictionMessage = extractOAuthAppRestrictionMessage(error)
        if (oauthRestrictionMessage != null) {
            return classifyOAuthAppRestriction(oauthRestrictionMessage)
        }

        val httpInfo = extractHttpInfo(error)
        if (httpInfo != null) {
            val combinedMessage =
                listOfNotNull(error.message, httpInfo.errorBody)
                    .joinToString("\n")
                    .ifBlank { null }
            return classifyHttpCode(httpInfo, combinedMessage)
        }

        val rootCause = findNetworkCause(error)
        if (rootCause != null) {
            return when (rootCause) {
                is UnknownHostException, is ConnectException -> GitHubError.NoInternet
                is SocketTimeoutException -> GitHubError.Timeout
                is SSLException -> GitHubError.SslError
                else -> GitHubError.NetworkError
            }
        }

        val message = error.message?.trim().orEmpty()
        if (message.isNotEmpty()) {
            if (isOAuthAppRestrictionMessage(message)) {
                return classifyOAuthAppRestriction(message)
            }
            val match = rawHttpRegex.find(message)
            if (match != null) {
                val parsedCode = match.groupValues[1].toIntOrNull()
                if (parsedCode != null) {
                    return classifyHttpCode(HttpErrorInfo(code = parsedCode), message)
                }
            }
        }

        if (error is IllegalArgumentException) {
            return GitHubError.ValidationFailed
        }

        return GitHubError.Unknown
    }

    fun isNotFoundError(error: Throwable?): Boolean {
        if (error == null) return false
        val httpInfo = extractHttpInfo(error)
        if (httpInfo != null) {
            return httpInfo.code == 404
        }
        val message = error.message?.trim().orEmpty()
        if (message.isNotEmpty()) {
            val match = rawHttpRegex.find(message)
            if (match != null) {
                return match.groupValues[1].toIntOrNull() == 404
            }
        }
        return false
    }

    /**
     * Returns true when [error] represents a transient connectivity or server outage
     * (offline, timeout, generic I/O failure, or HTTP 5xx) that is safe to queue for
     * background offline replay. Permanent errors (401, 403, 404, 422, etc.) return false.
     */
    fun isTransientNetworkFailure(error: Throwable?): Boolean =
        when (classify(error)) {
            GitHubError.NoInternet,
            GitHubError.Timeout,
            GitHubError.NetworkError,
            GitHubError.ServerUnavailable,
            -> true
            else -> false
        }

    fun isTimeoutFailure(error: Throwable?): Boolean = classify(error) == GitHubError.Timeout

    fun isOAuthAppRestrictionError(error: Throwable?): Boolean = extractOAuthAppRestrictionMessage(error) != null

    private fun extractOAuthAppRestrictionMessage(error: Throwable?): String? {
        var current: Throwable? = error
        var depth = 0
        while (current != null && depth < 5) {
            val message = current.message
            if (isOAuthAppRestrictionMessage(message)) {
                return message
            }
            if (isRetrofitHttpException(current.javaClass)) {
                val body = extractRetrofitErrorBody(current)
                if (isOAuthAppRestrictionMessage(body)) {
                    return body
                }
            }
            current = current.cause
            depth++
        }
        return null
    }

    private fun isOAuthAppRestrictionMessage(message: String?): Boolean =
        message.orEmpty().contains("OAuth App access restrictions", ignoreCase = true)

    private fun classifyOAuthAppRestriction(message: String): GitHubError.OAuthOrgRestricted {
        val orgName =
            oauthOrgNameRegex
                .find(message)
                ?.groupValues
                ?.get(1)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
        return GitHubError.OAuthOrgRestricted(orgName = orgName)
    }

    private fun classifyHttpCode(
        info: HttpErrorInfo,
        message: String?,
    ): GitHubError =
        when (info.code) {
            401 -> GitHubError.SessionExpired
            403 -> {
                val isRateLimit =
                    info.rateLimitRemaining == "0" ||
                        !info.retryAfter.isNullOrBlank() ||
                        message.orEmpty().contains("rate limit", ignoreCase = true) ||
                        message.orEmpty().contains("abuse", ignoreCase = true)
                if (isRateLimit) {
                    GitHubError.RateLimited
                } else {
                    GitHubError.Forbidden
                }
            }
            404 -> GitHubError.NotFound
            405 -> GitHubError.Forbidden
            409 -> GitHubError.ValidationFailed
            422 -> GitHubError.ValidationFailed
            429 -> GitHubError.RateLimited
            in 500..599 -> GitHubError.ServerUnavailable
            else -> GitHubError.Unknown
        }

    /**
     * Canonical English fallback for non-Compose / legacy call sites.
     * Compose UI MUST use GitHubError.asString() / resolve(context) for localization.
     */
    fun format(error: Throwable?): String = classify(error).defaultEnglish()

    fun GitHubError.defaultEnglish(): String =
        when (this) {
            GitHubError.NoInternet -> "No internet connection."
            GitHubError.Timeout -> "Request timed out. Try again."
            GitHubError.SslError -> "Unable to establish a secure connection to GitHub."
            GitHubError.NetworkError -> "Network error. Please check your connection and try again."
            GitHubError.SessionExpired -> "Your GitHub session expired. Please sign in again."
            GitHubError.RateLimited -> "GitHub rate limit reached. Try again shortly."
            GitHubError.Forbidden -> "You don't have permission to access this resource."
            GitHubError.NotFound -> "Not found on GitHub."
            GitHubError.ValidationFailed -> "GitHub rejected this request. Please check your input."
            GitHubError.ServerUnavailable -> "GitHub is temporarily unavailable. Try again shortly."
            is GitHubError.OAuthOrgRestricted ->
                if (!orgName.isNullOrBlank()) {
                    "$orgName restricts OAuth App access. Request org approval or sign in with a classic PAT."
                } else {
                    "This organization restricts OAuth App access. Request org approval or sign in with a classic PAT."
                }
            GitHubError.MissingOAuthClientId ->
                "GitHub OAuth Client ID is not configured. Enter a Client ID in the sign-in dialog or sign in with a " +
                    "Personal Access Token."
            GitHubError.OAuthStateMismatch -> "Sign-in verification failed. Please try signing in again."
            GitHubError.AuthCanceled -> "GitHub sign-in was canceled. Please try again."
            GitHubError.AuthCallbackIncomplete ->
                "GitHub sign-in callback was incomplete. Please try signing in again."
            GitHubError.AuthFailed -> "GitHub sign-in could not be completed. Please try again."
            GitHubError.AuthStartFailed -> "Unable to start GitHub sign-in. Please try again."
            GitHubError.AuthDeviceFlowInvalidResponse -> "Invalid response from GitHub Device Flow."
            GitHubError.AuthDeviceCodeExpired -> "Device code expired. Please request a new code."
            GitHubError.AuthPkceSessionMissing ->
                "GitHub sign-in session expired or could not be found. Please try signing in again."
            GitHubError.AuthPkceSessionExpired -> "GitHub sign-in session expired. Please try signing in again."
            GitHubError.AuthNoAccessToken -> "GitHub did not return an access token."
            GitHubError.AuthEmptyToken -> "Personal access token cannot be empty."
            GitHubError.AuthInvalidTokenCharacters -> "Personal access token contains invalid characters."
            GitHubError.AuthInvalidEnterpriseHost ->
                "Enter a valid HTTPS GitHub Enterprise host (e.g. github.company.com)."
            is GitHubError.CustomMessage -> message
            GitHubError.Unknown -> "Something went wrong. Please try again."
        }

    fun httpStatusCode(error: Throwable): Int? = extractHttpInfo(error)?.code

    private fun extractHttpInfo(error: Throwable): HttpErrorInfo? {
        var current: Throwable? = error
        var depth = 0
        while (current != null && depth < 4) {
            if (isRetrofitHttpException(current.javaClass)) {
                val code =
                    runCatching {
                        current.javaClass.getMethod("code").invoke(current) as? Int
                    }.getOrNull()
                if (code != null) {
                    val response =
                        runCatching {
                            current.javaClass.getMethod("response").invoke(current)
                        }.getOrNull()
                    val headers =
                        response?.let { resp ->
                            runCatching { resp.javaClass.getMethod("headers").invoke(resp) }.getOrNull()
                        }
                    val rateLimitRemaining =
                        headers?.let { h ->
                            runCatching {
                                h.javaClass
                                    .getMethod("get", String::class.java)
                                    .invoke(h, "X-RateLimit-Remaining") as? String
                            }.getOrNull()
                        }
                    val retryAfter =
                        headers?.let { h ->
                            runCatching {
                                h.javaClass
                                    .getMethod("get", String::class.java)
                                    .invoke(h, "Retry-After") as? String
                            }.getOrNull()
                        }
                    val errorBody = extractRetrofitErrorBody(current, response)
                    return HttpErrorInfo(
                        code = code,
                        rateLimitRemaining = rateLimitRemaining,
                        retryAfter = retryAfter,
                        errorBody = errorBody,
                    )
                }
            }
            current = current.cause
            depth++
        }
        return null
    }

    private fun extractRetrofitErrorBody(
        httpException: Throwable,
        existingResponse: Any? = null,
    ): String? {
        val response =
            existingResponse ?: runCatching {
                httpException.javaClass.getMethod("response").invoke(httpException)
            }.getOrNull() ?: return null
        val errorBody =
            runCatching {
                response.javaClass.getMethod("errorBody").invoke(response)
            }.getOrNull() ?: return null

        val peeked =
            runCatching {
                val source = errorBody.javaClass.getMethod("source").invoke(errorBody) ?: return@runCatching null
                val peekSource = source.javaClass.getMethod("peek").invoke(source) ?: return@runCatching null
                peekSource.javaClass.getMethod("readUtf8").invoke(peekSource) as? String
            }.getOrNull()
        if (!peeked.isNullOrBlank()) return peeked

        return runCatching {
            errorBody.javaClass.getMethod("string").invoke(errorBody) as? String
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun isRetrofitHttpException(clazz: Class<*>): Boolean {
        var c: Class<*>? = clazz
        while (c != null) {
            if (c.name == "retrofit2.HttpException") return true
            c = c.superclass
        }
        return false
    }

    private fun findNetworkCause(error: Throwable): IOException? {
        var current: Throwable? = error
        var depth = 0
        while (current != null && depth < 5) {
            if (current is UnknownHostException ||
                current is ConnectException ||
                current is SocketTimeoutException ||
                current is SSLException
            ) {
                return current
            }
            current = current.cause
            depth++
        }
        current = error
        depth = 0
        while (current != null && depth < 5) {
            if (current is IOException) return current
            current = current.cause
            depth++
        }
        return null
    }

    private fun findTypedGitHubError(error: Throwable): GitHubError? {
        var current: Throwable? = error
        var depth = 0
        while (current != null && depth < 5) {
            if (current is GitHubErrorException) {
                return current.githubError
            }
            current = current.cause
            depth++
        }
        return null
    }
}
