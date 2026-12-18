package com.lithub.android.core.data

import com.lithub.android.core.model.AuthSession
import com.lithub.android.core.model.AuthState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val authState: StateFlow<AuthState>
    val configuredClientId: Flow<String>

    suspend fun startDeviceFlow(clientIdOverride: String? = null)
    fun cancelDeviceFlow()
    suspend fun buildPkceAuthUri(clientIdOverride: String? = null): String?
    suspend fun completePkceCallback(code: String, state: String)
    suspend fun signInWithPersonalAccessToken(token: String)
    suspend fun signInWithEnterprisePat(host: String, token: String): Result<AuthSession> =
        Result.failure(UnsupportedOperationException("Enterprise PAT sign-in not supported"))
    suspend fun saveCustomClientId(clientId: String)
    suspend fun switchAccount(login: String, host: String? = null): Boolean = false
    suspend fun removeAccount(login: String, host: String? = null): Boolean = false
    suspend fun clearAccountData() {}
    suspend fun signOut()

    companion object {
        const val DEFAULT_REDIRECT_URI = "lithub://oauth/callback"
    }
}
