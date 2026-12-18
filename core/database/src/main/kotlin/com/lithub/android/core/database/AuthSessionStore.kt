package com.lithub.android.core.database

import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow

data class PendingPkceSession(
    val clientId: String,
    val codeVerifier: String,
    val state: String,
    val redirectUri: String,
    val createdAtEpochMs: Long,
)

interface AuthSessionStore {
    val oauthClientIdFlow: Flow<String?>
    val cachedUserFlow: Flow<GitHubUser?>
    suspend fun getAccessToken(): String?
    suspend fun setAccessToken(token: String?)
    suspend fun setOAuthClientId(clientId: String?)
    suspend fun setCachedUser(user: GitHubUser?)
    suspend fun getPendingPkceSession(): PendingPkceSession?
    suspend fun setPendingPkceSession(session: PendingPkceSession?)
    suspend fun clearAuthSession()
}

interface UserPreferencesStore : AuthSessionStore {
    val themeMode: Flow<ThemeMode>
    fun observeCodeTheme(): Flow<CodeTheme>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setCodeTheme(theme: CodeTheme)
}
