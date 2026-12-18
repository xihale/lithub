package com.lithub.android.core.database

import com.lithub.android.core.model.GitHubUser
import kotlinx.coroutines.flow.Flow

interface AuthSessionStore {
    val oauthClientIdFlow: Flow<String?>
    val cachedUserFlow: Flow<GitHubUser?>
    suspend fun getAccessToken(): String?
    suspend fun setAccessToken(token: String?)
    suspend fun setOAuthClientId(clientId: String?)
    suspend fun setCachedUser(user: GitHubUser?)
    suspend fun clearAuthSession()
}
