package com.lithub.android.core.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.network.TokenProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

private val Context.litHubDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lithub_user_preferences",
)

@Singleton
class UserPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tokenCrypto: TokenCrypto,
) : TokenProvider, AuthSessionStore {

    private val tokenMutex = Mutex()

    @Volatile
    private var cachedToken: String? = null

    @Volatile
    private var tokenLoaded: Boolean = false

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CODE_THEME = stringPreferencesKey("code_theme")
        val ENCRYPTED_ACCESS_TOKEN = stringPreferencesKey("encrypted_access_token")
        val LEGACY_ACCESS_TOKEN = stringPreferencesKey("github_access_token")
        val OAUTH_CLIENT_ID = stringPreferencesKey("oauth_client_id")
        val USER_LOGIN = stringPreferencesKey("github_user_login")
        val USER_NAME = stringPreferencesKey("github_user_name")
        val USER_AVATAR_URL = stringPreferencesKey("github_user_avatar_url")
        val USER_BIO = stringPreferencesKey("github_user_bio")
        val USER_PUBLIC_REPOS = intPreferencesKey("github_user_public_repos")
        val USER_FOLLOWERS = intPreferencesKey("github_user_followers")
    }

    val themeMode: Flow<ThemeMode> = context.litHubDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.LIGHT.name
        runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.LIGHT)
    }

    val codeTheme: Flow<CodeTheme> = context.litHubDataStore.data.map { prefs ->
        val raw = prefs[Keys.CODE_THEME] ?: CodeTheme.VITESSE.name
        runCatching { CodeTheme.valueOf(raw) }.getOrDefault(CodeTheme.VITESSE)
    }

    fun observeCodeTheme(): Flow<CodeTheme> = codeTheme

    val accessTokenFlow: Flow<String?> = context.litHubDataStore.data.map { prefs ->
        val encrypted = prefs[Keys.ENCRYPTED_ACCESS_TOKEN]
        if (!encrypted.isNullOrBlank()) {
            tokenCrypto.decrypt(encrypted)
        } else {
            null
        }
    }

    override val oauthClientIdFlow: Flow<String?> = context.litHubDataStore.data.map { prefs ->
        prefs[Keys.OAUTH_CLIENT_ID]?.takeIf { it.isNotBlank() }
    }

    override val cachedUserFlow: Flow<GitHubUser?> = context.litHubDataStore.data.map { prefs ->
        val login = prefs[Keys.USER_LOGIN]?.takeIf { it.isNotBlank() } ?: return@map null
        GitHubUser(
            login = login,
            name = prefs[Keys.USER_NAME].orEmpty().ifBlank { login },
            avatarUrl = prefs[Keys.USER_AVATAR_URL].orEmpty(),
            bio = prefs[Keys.USER_BIO].orEmpty(),
            publicRepos = prefs[Keys.USER_PUBLIC_REPOS] ?: 0,
            followers = prefs[Keys.USER_FOLLOWERS] ?: 0,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.litHubDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setCodeTheme(theme: CodeTheme) {
        context.litHubDataStore.edit { prefs ->
            prefs[Keys.CODE_THEME] = theme.name
        }
    }

    override suspend fun setAccessToken(token: String?) {
        val normalized = token?.takeIf { it.isNotBlank() }
        tokenMutex.withLock {
            context.litHubDataStore.edit { prefs ->
                prefs.remove(Keys.LEGACY_ACCESS_TOKEN)
                if (normalized == null) {
                    prefs.remove(Keys.ENCRYPTED_ACCESS_TOKEN)
                } else {
                    prefs[Keys.ENCRYPTED_ACCESS_TOKEN] = tokenCrypto.encrypt(normalized)
                }
            }
            cachedToken = normalized
            tokenLoaded = true
        }
    }

    override suspend fun setOAuthClientId(clientId: String?) {
        val trimmed = clientId?.trim()
        context.litHubDataStore.edit { prefs ->
            if (trimmed.isNullOrEmpty()) {
                prefs.remove(Keys.OAUTH_CLIENT_ID)
            } else {
                prefs[Keys.OAUTH_CLIENT_ID] = trimmed
            }
        }
    }

    override suspend fun setCachedUser(user: GitHubUser?) {
        context.litHubDataStore.edit { prefs ->
            if (user == null) {
                prefs.remove(Keys.USER_LOGIN)
                prefs.remove(Keys.USER_NAME)
                prefs.remove(Keys.USER_AVATAR_URL)
                prefs.remove(Keys.USER_BIO)
                prefs.remove(Keys.USER_PUBLIC_REPOS)
                prefs.remove(Keys.USER_FOLLOWERS)
            } else {
                prefs[Keys.USER_LOGIN] = user.login
                prefs[Keys.USER_NAME] = user.name
                prefs[Keys.USER_AVATAR_URL] = user.avatarUrl
                prefs[Keys.USER_BIO] = user.bio
                prefs[Keys.USER_PUBLIC_REPOS] = user.publicRepos
                prefs[Keys.USER_FOLLOWERS] = user.followers
            }
        }
    }

    override suspend fun clearAuthSession() {
        tokenMutex.withLock {
            clearAuthSessionLocked()
        }
    }

    private suspend fun clearAuthSessionLocked() {
        cachedToken = null
        tokenLoaded = true
        context.litHubDataStore.edit { prefs ->
            prefs.remove(Keys.ENCRYPTED_ACCESS_TOKEN)
            prefs.remove(Keys.LEGACY_ACCESS_TOKEN)
            prefs.remove(Keys.USER_LOGIN)
            prefs.remove(Keys.USER_NAME)
            prefs.remove(Keys.USER_AVATAR_URL)
            prefs.remove(Keys.USER_BIO)
            prefs.remove(Keys.USER_PUBLIC_REPOS)
            prefs.remove(Keys.USER_FOLLOWERS)
        }
    }

    override fun getCachedAccessToken(): String? = cachedToken

    override fun isTokenCacheReady(): Boolean = tokenLoaded

    override suspend fun getAccessToken(): String? {
        if (tokenLoaded) return cachedToken
        return tokenMutex.withLock {
            if (tokenLoaded) return@withLock cachedToken
            val prefs = context.litHubDataStore.data.first()
            val encrypted = prefs[Keys.ENCRYPTED_ACCESS_TOKEN]
            if (encrypted.isNullOrBlank()) {
                cachedToken = null
                tokenLoaded = true
                return@withLock null
            }
            val decrypted = tokenCrypto.decrypt(encrypted)
            if (decrypted == null) {
                clearAuthSessionLocked()
            } else {
                cachedToken = decrypted
                tokenLoaded = true
            }
            decrypted
        }
    }
}
