package com.lithub.android.core.data

import com.lithub.android.core.model.AuthSession
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.GitHubError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow

interface AuthRepository {
    val authState: StateFlow<AuthState>
    val configuredClientId: Flow<String>
    val secondaryAuthErrors: Flow<String>
        get() = emptyFlow()
    val secondaryAuthGitHubErrors: Flow<GitHubError>
        get() = emptyFlow()
    val signInCompletions: Flow<AuthSession>
        get() = emptyFlow()

    suspend fun startDeviceFlow(clientIdOverride: String? = null): Result<Unit>

    fun cancelDeviceFlow()

    suspend fun buildPkceAuthUri(clientIdOverride: String? = null): String?

    suspend fun completePkceCallback(
        code: String,
        state: String,
    ): Result<AuthSession>

    suspend fun reportPkceCallbackError(
        error: String? = null,
        errorDescription: String? = null,
    ) {}

    suspend fun signInWithPersonalAccessToken(token: String): Result<AuthSession>

    suspend fun signInWithEnterprisePat(
        host: String,
        token: String,
    ): Result<AuthSession> = Result.failure(UnsupportedOperationException("Enterprise PAT sign-in not supported"))

    suspend fun saveCustomClientId(clientId: String)

    suspend fun switchAccount(
        login: String,
        host: String? = null,
    ): Boolean = false

    suspend fun removeAccount(
        login: String,
        host: String? = null,
    ): Boolean = false

    suspend fun signOut()

    companion object {
        const val DEFAULT_REDIRECT_URI = "lithub://oauth/callback"
    }
}
