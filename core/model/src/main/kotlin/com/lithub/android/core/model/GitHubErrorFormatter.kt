package com.lithub.android.core.model

import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

object GitHubErrorFormatter {

    private val rawHttpRegex = Regex("""(?i)\bHTTP\s+(\d{3})\b""")
    private val oauthOrgNameRegex = Regex("""the\s+`([^`]+)`\s+organization""", RegexOption.IGNORE_CASE)

    private data class HttpErrorInfo(
        val code: Int,
        val rateLimitRemaining: String? = null,
        val retryAfter: String? = null,
    )

    fun format(error: Throwable?): String {
        if (error == null) return DEFAULT_MESSAGE

        val httpInfo = extractHttpInfo(error)
        if (httpInfo != null) {
            return formatHttpCode(httpInfo, error.message)
        }

        val rootCause = findNetworkCause(error)
        if (rootCause != null) {
            return when (rootCause) {
                is UnknownHostException, is ConnectException -> "No internet connection."
                is SocketTimeoutException -> "Request timed out. Try again."
                is SSLException -> "Unable to establish a secure connection to GitHub."
                else -> "Network error. Please check your connection and try again."
            }
        }

        val message = error.message?.trim().orEmpty()
        if (message.isNotEmpty()) {
            if (isOAuthAppRestrictionMessage(message)) {
                return formatOAuthAppRestriction(message)
            }
            val match = rawHttpRegex.find(message)
            if (match != null) {
                val parsedCode = match.groupValues[1].toIntOrNull()
                if (parsedCode != null) {
                    return formatHttpCode(HttpErrorInfo(code = parsedCode), message)
                }
            }
            if (!looksLikeRawTechnicalMessage(message)) {
                return message
            }
        }

        return DEFAULT_MESSAGE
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

    private fun formatOAuthAppRestriction(message: String): String {
        val orgName = oauthOrgNameRegex.find(message)?.groupValues?.get(1)?.trim().orEmpty()
        return if (orgName.isNotEmpty()) {
            "$orgName restricts OAuth App access. Request org approval or sign in with a classic PAT."
        } else {
            "This organization restricts OAuth App access. Request org approval or sign in with a classic PAT."
        }
    }

    private fun formatHttpCode(info: HttpErrorInfo, message: String?): String = when (info.code) {
        401 -> "Your GitHub session expired. Please sign in again."
        403 -> {
            val isRateLimit = info.rateLimitRemaining == "0" ||
                !info.retryAfter.isNullOrBlank() ||
                message.orEmpty().contains("rate limit", ignoreCase = true) ||
                message.orEmpty().contains("abuse", ignoreCase = true)
            if (isRateLimit) {
                "GitHub rate limit reached. Try again shortly."
            } else {
                "You don't have permission to access this resource."
            }
        }
        404 -> "Not found on GitHub."
        422 -> "GitHub rejected this request. Please check your input."
        429 -> "GitHub rate limit reached. Try again shortly."
        in 500..599 -> "GitHub is temporarily unavailable. Try again shortly."
        else -> DEFAULT_MESSAGE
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

    private const val DEFAULT_MESSAGE = "Something went wrong. Please try again."
}
