package com.lithub.android.core.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.network.TokenProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.litHubDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lithub_user_preferences",
)

@Singleton
class UserPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) : TokenProvider {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCESS_TOKEN = stringPreferencesKey("github_access_token")
    }

    val themeMode: Flow<ThemeMode> = context.litHubDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.LIGHT.name
        runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.LIGHT)
    }

    val accessTokenFlow: Flow<String?> = context.litHubDataStore.data.map { prefs ->
        prefs[Keys.ACCESS_TOKEN]
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.litHubDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setAccessToken(token: String?) {
        context.litHubDataStore.edit { prefs ->
            if (token.isNullOrBlank()) {
                prefs.remove(Keys.ACCESS_TOKEN)
            } else {
                prefs[Keys.ACCESS_TOKEN] = token
            }
        }
    }

    override suspend fun getAccessToken(): String? = accessTokenFlow.first()
}
