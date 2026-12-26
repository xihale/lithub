package com.lithub.android.core.network

import okhttp3.HttpUrl
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

object PkceHelper {
    private val secureRandom = SecureRandom()
    private val urlEncoder: Base64.Encoder = Base64.getUrlEncoder().withoutPadding()

    fun generateCodeVerifier(byteLength: Int = 64): String {
        require(byteLength in 32..96) { "byteLength must be between 32 and 96" }
        val bytes = ByteArray(byteLength)
        secureRandom.nextBytes(bytes)
        return urlEncoder.encodeToString(bytes)
    }

    fun generateCodeChallenge(codeVerifier: String): String {
        val digest =
            MessageDigest
                .getInstance("SHA-256")
                .digest(codeVerifier.toByteArray(Charsets.US_ASCII))
        return urlEncoder.encodeToString(digest)
    }

    fun generateState(byteLength: Int = 32): String {
        require(byteLength >= 16) { "byteLength must be at least 16" }
        val bytes = ByteArray(byteLength)
        secureRandom.nextBytes(bytes)
        return urlEncoder.encodeToString(bytes)
    }

    fun buildAuthorizeUrl(
        clientId: String,
        redirectUri: String,
        codeChallenge: String,
        state: String,
        scope: String = GitHubOAuthApi.DEFAULT_OAUTH_SCOPE,
    ): String =
        HttpUrl
            .Builder()
            .scheme("https")
            .host("github.com")
            .addPathSegments("login/oauth/authorize")
            .addQueryParameter("client_id", clientId)
            .addQueryParameter("redirect_uri", redirectUri)
            .addQueryParameter("scope", scope)
            .addQueryParameter("state", state)
            .addQueryParameter("code_challenge", codeChallenge)
            .addQueryParameter("code_challenge_method", "S256")
            .build()
            .toString()
}
