package com.lithub.android.core.model

import kotlinx.serialization.Serializable

@Serializable
data class GitHubUser(
    val login: String,
    val name: String,
    val avatarUrl: String,
    val bio: String = "",
    val publicRepos: Int = 0,
    val followers: Int = 0,
)

@Serializable
data class AuthSession(
    val user: GitHubUser,
    val host: String = "github.com",
    val apiBaseUrl: String = "https://api.github.com/",
    val webBaseUrl: String = "https://github.com/",
)

sealed interface AuthState {
    data object Restoring : AuthState

    data object SignedOut : AuthState

    data object RequestingCode : AuthState

    data class AwaitingDeviceApproval(
        val userCode: String,
        val verificationUri: String,
        val expiresInSec: Int,
    ) : AuthState

    data object SigningIn : AuthState

    data class SignedIn(
        val user: GitHubUser,
    ) : AuthState

    data class Error(
        val message: String = "",
        val error: GitHubError? = null,
    ) : AuthState {
        constructor(error: GitHubError) : this(message = "", error = error)
    }
}
