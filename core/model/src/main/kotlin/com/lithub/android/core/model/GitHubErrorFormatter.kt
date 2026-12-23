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
    data class OAuthOrgRestricted(val orgName: String? = null) : GitHubError

    @Serializable
    data class CustomMessage(val message: String) : GitHubError

    @Serializable
    data object Unknown : GitHubError
}

object GitHubErrorFormatter {

    private val rawHttpRegex = Regex("""(?i)\bHTTP\s+(\d{3})\b""")
    private val oauthOrgNameRegex = Regex("""the\s+`([^`]+)`\s+organization""", RegexOption.IGNORE_CASE)

    private data class HttpErrorInfo(
        val code: Int,
        val rateLimitRemaining: String? = null,
        val retryAfter: String? = null,
    )

    fun classify(error: Throwable?): GitHubError {
        if (error == null) return GitHubError.Unknown

        val httpInfo = extractHttpInfo(error)
        if (httpInfo != null) {
            return classifyHttpCode(httpInfo, error.message)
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
            if (!looksLikeRawTechnicalMessage(message)) {
                return GitHubError.CustomMessage(message)
            }
        }

        return GitHubError.Unknown
    }

    fun isOAuthAppRestrictionError(error: Throwable?): Boolean {
        var current: Throwable? = error
        var depth = 0
        while (current != null && depth < 4) {
            if (isOAuthAppRestrictionMessage(current.message)) return true
            current = current.cause
            depth++
        }
        return false
    }

    private fun isOAuthAppRestrictionMessage(message: String?): Boolean =
        message.orEmpty().contains("OAuth App access restrictions", ignoreCase = true)

    private fun classifyOAuthAppRestriction(message: String): GitHubError.OAuthOrgRestricted {
        val orgName = oauthOrgNameRegex.find(message)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
        return GitHubError.OAuthOrgRestricted(orgName = orgName)
    }

    private fun classifyHttpCode(info: HttpErrorInfo, message: String?): GitHubError = when (info.code) {
        401 -> GitHubError.SessionExpired
        403 -> {
            val isRateLimit = info.rateLimitRemaining == "0" ||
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
        422 -> GitHubError.ValidationFailed
        429 -> GitHubError.RateLimited
        in 500..599 -> GitHubError.ServerUnavailable
        else -> GitHubError.Unknown
    }

    private fun extractHttpInfo(error: Throwable): HttpErrorInfo? {
        var current: Throwable? = error
        var depth = 0
        while (current != null && depth < 4) {
            if (isRetrofitHttpException(current.javaClass)) {
                val code = runCatching {
                    current.javaClass.getMethod("code").invoke(current) as? Int
                }.getOrNull()
                if (code != null) {
                    val response = runCatching {
                        current.javaClass.getMethod("response").invoke(current)
                    }.getOrNull()
                    val headers = response?.let { resp ->
                        runCatching { resp.javaClass.getMethod("headers").invoke(resp) }.getOrNull()
                    }
                    val rateLimitRemaining = headers?.let { h ->
                        runCatching {
                            h.javaClass.getMethod("get", String::class.java)
                                .invoke(h, "X-RateLimit-Remaining") as? String
                        }.getOrNull()
                    }
                    val retryAfter = headers?.let { h ->
                        runCatching {
                            h.javaClass.getMethod("get", String::class.java)
                                .invoke(h, "Retry-After") as? String
                        }.getOrNull()
                    }
                    return HttpErrorInfo(
                        code = code,
                        rateLimitRemaining = rateLimitRemaining,
                        retryAfter = retryAfter,
                    )
                }
            }
            current = current.cause
            depth++
        }
        return null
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

    private fun looksLikeRawTechnicalMessage(message: String): Boolean {
        val trimmed = message.trim()
        if (rawHttpRegex.containsMatchIn(trimmed)) return true
        if (trimmed.contains("java.net.") || trimmed.contains("javax.net.") || trimmed.contains("okhttp3.")) {
            return true
        }
        if (trimmed.startsWith("Failed to connect to", ignoreCase = true) ||
            trimmed.startsWith("Unable to resolve host", ignoreCase = true)
        ) {
            return true
        }
        return false
    }
}
