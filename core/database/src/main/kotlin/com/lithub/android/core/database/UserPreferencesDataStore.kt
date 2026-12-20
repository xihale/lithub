package com.lithub.android.core.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.ContributionDay
import com.lithub.android.core.model.FollowingFeedPreferences
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.ZenModeConfig
import com.lithub.android.core.model.GitHubEndpointProvider
import com.lithub.android.core.model.NetworkAccelerationConfigProvider
import com.lithub.android.core.model.TokenProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

private val Context.litHubDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lithub_user_preferences",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

@Singleton
class UserPreferencesDataStore internal constructor(
    private val dataStore: DataStore<Preferences>,
    private val tokenCrypto: TokenCrypto,
) : TokenProvider, GitHubEndpointProvider, NetworkAccelerationConfigProvider, UserPreferencesStore {

    @Inject
    constructor(
        @ApplicationContext context: Context,
        tokenCrypto: TokenCrypto,
    ) : this(
        dataStore = context.litHubDataStore,
        tokenCrypto = tokenCrypto,
    )

    private val tokenMutex = Mutex()

    @Volatile
    private var cachedToken: String? = null

    @Volatile
    private var tokenLoaded: Boolean = false

    @Volatile
    private var accountsLoaded: Boolean = false

    @Volatile
    private var cachedHost: String = StoredAccount.DEFAULT_HOST

    @Volatile
    private var cachedApiBaseUrl: String = StoredAccount.DEFAULT_API_BASE_URL

    @Volatile
    private var cachedWebBaseUrl: String = StoredAccount.DEFAULT_WEB_BASE_URL

    @Volatile
    private var cachedDohEnabled: Boolean = NetworkAccelerationConfigProvider.DEFAULT_DOH_ENABLED

    @Volatile
    private var cachedSniDisguiseEnabled: Boolean = NetworkAccelerationConfigProvider.DEFAULT_SNI_DISGUISE_ENABLED

    @Volatile
    private var cachedDnsOnlyMode: Boolean = NetworkAccelerationConfigProvider.DEFAULT_DNS_ONLY_MODE

    @Volatile
    private var cachedFastSessionSnapshot: FastSessionSnapshot? = null

    @Volatile
    private var cachedRootThemeSnapshot: RootThemeSnapshot? = null

    override val isDohEnabled: Boolean
        get() = cachedDohEnabled

    override val isSniDisguiseEnabled: Boolean
        get() = cachedSniDisguiseEnabled

    override val isDnsOnlyMode: Boolean
        get() = cachedDnsOnlyMode

    override val host: String
        get() = cachedHost

    override val apiBaseUrl: String
        get() = cachedApiBaseUrl

    override val webBaseUrl: String
        get() = cachedWebBaseUrl

    override val allowedApiHost: String
        get() = GitHubEndpointProvider.extractAllowedHttpsHost(cachedApiBaseUrl)
            ?: GitHubEndpointProvider.DEFAULT_API_HOST

    private val _accounts = MutableStateFlow<List<StoredAccount>>(emptyList())
    override val accounts: StateFlow<List<StoredAccount>> = _accounts.asStateFlow()

    private val _activeAccountLogin = MutableStateFlow<String?>(null)
    override val activeAccountLogin: StateFlow<String?> = _activeAccountLogin.asStateFlow()

    private val _activeAccountKey = MutableStateFlow<String?>(null)
    override val activeAccountKey: StateFlow<String?> = _activeAccountKey.asStateFlow()

    internal object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CODE_THEME = stringPreferencesKey("code_theme")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val ENCRYPTED_ACCESS_TOKEN = stringPreferencesKey("encrypted_access_token")
        val LEGACY_ACCESS_TOKEN = stringPreferencesKey("github_access_token")
        val ENCRYPTED_ACCOUNTS = stringPreferencesKey("encrypted_accounts")
        val ACTIVE_ACCOUNT_LOGIN = stringPreferencesKey("active_account_login")
        val ACTIVE_ACCOUNT_KEY = stringPreferencesKey("active_account_key")
        val ACTIVE_ENDPOINT_HOST = stringPreferencesKey("active_endpoint_host")
        val ACTIVE_ENDPOINT_API_BASE_URL = stringPreferencesKey("active_endpoint_api_base_url")
        val ACTIVE_ENDPOINT_WEB_BASE_URL = stringPreferencesKey("active_endpoint_web_base_url")
        val OAUTH_CLIENT_ID = stringPreferencesKey("oauth_client_id")
        val USER_LOGIN = stringPreferencesKey("github_user_login")
        val USER_NAME = stringPreferencesKey("github_user_name")
        val USER_AVATAR_URL = stringPreferencesKey("github_user_avatar_url")
        val USER_BIO = stringPreferencesKey("github_user_bio")
        val USER_PUBLIC_REPOS = intPreferencesKey("github_user_public_repos")
        val USER_FOLLOWERS = intPreferencesKey("github_user_followers")
        val PKCE_CLIENT_ID = stringPreferencesKey("pkce_client_id")
        val PKCE_CODE_VERIFIER = stringPreferencesKey("pkce_code_verifier")
        val PKCE_STATE = stringPreferencesKey("pkce_state")
        val PKCE_REDIRECT_URI = stringPreferencesKey("pkce_redirect_uri")
        val PKCE_CREATED_AT_EPOCH_MS = longPreferencesKey("pkce_created_at_epoch_ms")
        val WIDGET_CONTRIBUTION_CACHE = stringPreferencesKey("widget_contribution_cache")
        val WIDGET_SPOTLIGHT_REPO_INDEX = intPreferencesKey("widget_spotlight_repo_index")
        val VIEWER_STAR_LISTS_CACHE_JSON = stringPreferencesKey("viewer_star_lists_cache_json")
        val REPO_NODE_IDS_CACHE_JSON = stringPreferencesKey("repo_node_ids_cache_json")
        val BACKGROUND_SYNC_ENABLED = booleanPreferencesKey("background_sync_enabled")
        val BACKGROUND_SYNC_INTERVAL_MINUTES = intPreferencesKey("background_sync_interval_minutes")
        val LAST_NOTIFIED_TIMESTAMP_MS = longPreferencesKey("last_notified_timestamp_ms")
        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val BIOMETRIC_LOCK_TIMEOUT_SECONDS = intPreferencesKey("biometric_lock_timeout_seconds")
        val PRIVACY_SCREEN_ENABLED = booleanPreferencesKey("privacy_screen_enabled")
        val CODE_FONT_SIZE_SP = intPreferencesKey("code_font_size_sp")
        val CODE_WORD_WRAP_DEFAULT = booleanPreferencesKey("code_word_wrap_default")
        val APP_LANGUAGE_TAG = stringPreferencesKey("app_language_tag")
        val DOH_ENABLED = booleanPreferencesKey("network_doh_enabled")
        val SNI_DISGUISE_ENABLED = booleanPreferencesKey("network_sni_disguise_enabled")
        val DNS_ONLY_MODE = booleanPreferencesKey("network_dns_only_mode")
        val DNS_AUTO_REFRESH_ENABLED = booleanPreferencesKey("network_dns_auto_refresh_enabled")
        val DNS_AUTO_REFRESH_INTERVAL_MINUTES = intPreferencesKey("network_dns_auto_refresh_interval_minutes")
        val DNS_OPTIMIZATION_SNAPSHOT_JSON = stringPreferencesKey("network_dns_optimization_snapshot_json")
        val PURE_BLACK_DARK_MODE = booleanPreferencesKey("pure_black_dark_mode")
        val SVG_DARK_MODE_ADAPTATION = stringPreferencesKey("svg_dark_mode_adaptation")
        val HAPTIC_FEEDBACK_ENABLED = booleanPreferencesKey("haptic_feedback_enabled")
        val OPEN_LINKS_IN_CUSTOM_TABS = booleanPreferencesKey("open_links_in_custom_tabs")
        val REDUCED_MOTION_ENABLED = booleanPreferencesKey("reduced_motion_enabled")
        val THEME_CONTRAST = stringPreferencesKey("theme_contrast")
        val DEFAULT_START_TAB = stringPreferencesKey("default_start_tab")
        val FOLLOWING_MUTED_ORGS = stringSetPreferencesKey("following_muted_orgs")
        val FOLLOWING_MUTED_REPOS = stringSetPreferencesKey("following_muted_repos")
        val FOLLOWING_MUTED_ACTORS = stringSetPreferencesKey("following_muted_actors")
        val FOLLOWING_HIDE_STAR_FORK_NOISE = booleanPreferencesKey("following_hide_star_fork_noise")
        val FOLLOWING_COLLAPSE_REPEATED = booleanPreferencesKey("following_collapse_repeated")
        val PINNED_REPO_IDS = stringPreferencesKey("pinned_repo_ids")
        val ZEN_MODE_ENABLED = booleanPreferencesKey("zen_mode_enabled")
        val ZEN_HIDE_SOCIAL_METRICS = booleanPreferencesKey("zen_mode_hide_social_metrics")
        val ZEN_MINIMALIST_UI = booleanPreferencesKey("zen_mode_minimalist_ui")
        val ZEN_IMMERSIVE_READING = booleanPreferencesKey("zen_mode_immersive_reading")
        val ZEN_FOCUS_FILTERING = booleanPreferencesKey("zen_mode_focus_filtering")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        fun widgetRepoKey(widgetId: Int) = stringPreferencesKey("widget_repo_$widgetId")
    }

    override val themeMode: Flow<ThemeMode> = dataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.SYSTEM)
    }.distinctUntilChanged()

    val codeTheme: Flow<CodeTheme> = dataStore.data.map { prefs ->
        val raw = prefs[Keys.CODE_THEME] ?: CodeTheme.VITESSE.name
        runCatching { CodeTheme.valueOf(raw) }.getOrDefault(CodeTheme.VITESSE)
    }.distinctUntilChanged()

    override fun observeCodeTheme(): Flow<CodeTheme> = codeTheme

    val dynamicColor: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.DYNAMIC_COLOR] ?: false
    }.distinctUntilChanged()

    override fun observeDynamicColor(): Flow<Boolean> = dynamicColor

    override fun observeFollowingFeedPreferences(): Flow<FollowingFeedPreferences> = dataStore.data.map { prefs ->
        FollowingFeedPreferences(
            mutedOrgs = prefs[Keys.FOLLOWING_MUTED_ORGS] ?: emptySet(),
            mutedRepos = prefs[Keys.FOLLOWING_MUTED_REPOS] ?: emptySet(),
            mutedActors = prefs[Keys.FOLLOWING_MUTED_ACTORS] ?: emptySet(),
            hideStarForkNoise = prefs[Keys.FOLLOWING_HIDE_STAR_FORK_NOISE] ?: true,
            collapseRepeatedEvents = prefs[Keys.FOLLOWING_COLLAPSE_REPEATED] ?: true,
        ).normalized()
    }.distinctUntilChanged()

    override suspend fun setFollowingFeedPreferences(prefs: FollowingFeedPreferences) {
        val normalized = prefs.normalized()
        dataStore.edit { store ->
            store[Keys.FOLLOWING_MUTED_ORGS] = normalized.mutedOrgs
            store[Keys.FOLLOWING_MUTED_REPOS] = normalized.mutedRepos
            store[Keys.FOLLOWING_MUTED_ACTORS] = normalized.mutedActors
            store[Keys.FOLLOWING_HIDE_STAR_FORK_NOISE] = normalized.hideStarForkNoise
            store[Keys.FOLLOWING_COLLAPSE_REPEATED] = normalized.collapseRepeatedEvents
        }
    }

    override fun observePinnedRepoIds(): Flow<List<String>> = dataStore.data.map { prefs ->
        val raw = prefs[Keys.PINNED_REPO_IDS].orEmpty()
        if (raw.isBlank()) {
            emptyList()
        } else {
            raw.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .toList()
        }
    }.distinctUntilChanged()

    override suspend fun setPinnedRepoIds(ids: List<String>) {
        val normalized = ids.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()
        dataStore.edit { store ->
            if (normalized.isEmpty()) {
                store.remove(Keys.PINNED_REPO_IDS)
            } else {
                store[Keys.PINNED_REPO_IDS] = normalized.joinToString("\n")
            }
        }
    }

    val zenModeConfig: Flow<ZenModeConfig> = dataStore.data.map { prefs ->
        ZenModeConfig(
            enabled = prefs[Keys.ZEN_MODE_ENABLED] ?: true,
            hideSocialMetrics = prefs[Keys.ZEN_HIDE_SOCIAL_METRICS] ?: true,
            minimalistUi = prefs[Keys.ZEN_MINIMALIST_UI] ?: true,
            immersiveReading = prefs[Keys.ZEN_IMMERSIVE_READING] ?: true,
            focusFiltering = prefs[Keys.ZEN_FOCUS_FILTERING] ?: true,
        )
    }.distinctUntilChanged()

    override fun observeZenModeConfig(): Flow<ZenModeConfig> = zenModeConfig

    override suspend fun setZenModeConfig(config: ZenModeConfig) {
        dataStore.edit { prefs ->
            prefs[Keys.ZEN_MODE_ENABLED] = config.enabled
            prefs[Keys.ZEN_HIDE_SOCIAL_METRICS] = config.hideSocialMetrics
            prefs[Keys.ZEN_MINIMALIST_UI] = config.minimalistUi
            prefs[Keys.ZEN_IMMERSIVE_READING] = config.immersiveReading
            prefs[Keys.ZEN_FOCUS_FILTERING] = config.focusFiltering
        }
    }

    override suspend fun setZenModeEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.ZEN_MODE_ENABLED] = enabled
        }
    }

    override suspend fun setZenHideSocialMetrics(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.ZEN_HIDE_SOCIAL_METRICS] = enabled
        }
    }

    override suspend fun setZenMinimalistUi(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.ZEN_MINIMALIST_UI] = enabled
        }
    }

    override suspend fun setZenImmersiveReading(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.ZEN_IMMERSIVE_READING] = enabled
        }
    }

    override suspend fun setZenFocusFiltering(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.ZEN_FOCUS_FILTERING] = enabled
        }
    }

    val accessTokenFlow: Flow<String?> = dataStore.data
        .map { prefs -> prefs[Keys.ENCRYPTED_ACCESS_TOKEN] }
        .distinctUntilChanged()
        .map { encrypted ->
            if (!encrypted.isNullOrBlank()) {
                tokenCrypto.decrypt(encrypted, PURPOSE_ACCESS_TOKEN)
            } else {
                null
            }
        }
        .distinctUntilChanged()

    override val oauthClientIdFlow: Flow<String?> = dataStore.data.map { prefs ->
        prefs[Keys.OAUTH_CLIENT_ID]?.takeIf { it.isNotBlank() }
    }.distinctUntilChanged()

    override val cachedUserFlow: Flow<GitHubUser?> = dataStore.data.map { prefs ->
        val login = prefs[Keys.USER_LOGIN]?.takeIf { it.isNotBlank() } ?: return@map null
        GitHubUser(
            login = login,
            name = prefs[Keys.USER_NAME].orEmpty().ifBlank { login },
            avatarUrl = prefs[Keys.USER_AVATAR_URL].orEmpty(),
            bio = prefs[Keys.USER_BIO].orEmpty(),
            publicRepos = prefs[Keys.USER_PUBLIC_REPOS] ?: 0,
            followers = prefs[Keys.USER_FOLLOWERS] ?: 0,
        )
    }.distinctUntilChanged()

    fun observeCachedContributionCalendar(login: String): Flow<ContributionCalendar?> {
        val normalized = login.trim()
        if (normalized.isEmpty()) return flowOf(null)
        return dataStore.data.map { prefs ->
            ContributionCalendarCacheCodec.decode(prefs[Keys.WIDGET_CONTRIBUTION_CACHE], normalized)
        }.distinctUntilChanged()
    }

    suspend fun saveCachedContributionCalendar(login: String, calendar: ContributionCalendar) {
        val normalized = login.trim()
        if (normalized.isEmpty()) return
        val encoded = ContributionCalendarCacheCodec.encode(normalized, calendar)
        dataStore.edit { prefs ->
            prefs[Keys.WIDGET_CONTRIBUTION_CACHE] = encoded
        }
    }

    val spotlightRepoIndex: Flow<Int> = dataStore.data.map { prefs ->
        prefs[Keys.WIDGET_SPOTLIGHT_REPO_INDEX] ?: 0
    }.distinctUntilChanged()

    suspend fun setSpotlightRepoIndex(index: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.WIDGET_SPOTLIGHT_REPO_INDEX] = index.coerceAtLeast(0)
        }
    }

    override val backgroundSyncEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.BACKGROUND_SYNC_ENABLED] ?: true
    }.distinctUntilChanged()

    override val backgroundSyncIntervalMinutes: Flow<Int> = dataStore.data.map { prefs ->
        (prefs[Keys.BACKGROUND_SYNC_INTERVAL_MINUTES] ?: 30).coerceAtLeast(15)
    }.distinctUntilChanged()

    override val lastNotifiedTimestampMs: Flow<Long> = dataStore.data.map { prefs ->
        (prefs[Keys.LAST_NOTIFIED_TIMESTAMP_MS] ?: 0L).coerceAtLeast(0L)
    }.distinctUntilChanged()

    override val onboardingCompleted: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.ONBOARDING_COMPLETED] ?: false
    }.distinctUntilChanged()

    override suspend fun getOnboardingCompleted(): Boolean = onboardingCompleted.first()

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    override suspend fun getBackgroundSyncEnabled(): Boolean = backgroundSyncEnabled.first()

    override suspend fun setBackgroundSyncEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.BACKGROUND_SYNC_ENABLED] = enabled
        }
    }

    override suspend fun getBackgroundSyncIntervalMinutes(): Int = backgroundSyncIntervalMinutes.first()

    override suspend fun setBackgroundSyncIntervalMinutes(minutes: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.BACKGROUND_SYNC_INTERVAL_MINUTES] = minutes.coerceAtLeast(15)
        }
    }

    override suspend fun getLastNotifiedTimestampMs(): Long = lastNotifiedTimestampMs.first()

    override suspend fun setLastNotifiedTimestampMs(timestampMs: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_NOTIFIED_TIMESTAMP_MS] = timestampMs.coerceAtLeast(0L)
        }
    }

    override val biometricLockEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.BIOMETRIC_LOCK_ENABLED] ?: false
    }.distinctUntilChanged()

    override val biometricLockTimeoutSeconds: Flow<Int> = dataStore.data.map { prefs ->
        (prefs[Keys.BIOMETRIC_LOCK_TIMEOUT_SECONDS] ?: 60).coerceAtLeast(0)
    }.distinctUntilChanged()

    override val privacyScreenEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.PRIVACY_SCREEN_ENABLED] ?: false
    }.distinctUntilChanged()

    override val codeFontSizeSp: Flow<Int> = dataStore.data.map { prefs ->
        (prefs[Keys.CODE_FONT_SIZE_SP] ?: 13).coerceIn(10, 24)
    }.distinctUntilChanged()

    override val codeWordWrapDefault: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.CODE_WORD_WRAP_DEFAULT] ?: false
    }.distinctUntilChanged()

    override val appLanguageTag: Flow<String> = dataStore.data.map { prefs ->
        prefs[Keys.APP_LANGUAGE_TAG].orEmpty()
    }.distinctUntilChanged()

    override val dohEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        val enabled = prefs[Keys.DOH_ENABLED] ?: NetworkAccelerationConfigProvider.DEFAULT_DOH_ENABLED
        cachedDohEnabled = enabled
        enabled
    }.distinctUntilChanged()

    override val sniDisguiseEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        val enabled = prefs[Keys.SNI_DISGUISE_ENABLED] ?: NetworkAccelerationConfigProvider.DEFAULT_SNI_DISGUISE_ENABLED
        cachedSniDisguiseEnabled = enabled
        enabled
    }.distinctUntilChanged()

    override val dnsOnlyMode: Flow<Boolean> = dataStore.data.map { prefs ->
        val enabled = prefs[Keys.DNS_ONLY_MODE] ?: NetworkAccelerationConfigProvider.DEFAULT_DNS_ONLY_MODE
        cachedDnsOnlyMode = enabled
        enabled
    }.distinctUntilChanged()

    override val dnsAutoRefreshEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.DNS_AUTO_REFRESH_ENABLED] ?: true
    }.distinctUntilChanged()

    override val dnsAutoRefreshIntervalMinutes: Flow<Int> = dataStore.data.map { prefs ->
        (prefs[Keys.DNS_AUTO_REFRESH_INTERVAL_MINUTES]
            ?: com.lithub.android.core.model.DnsOptimizationSnapshot.DEFAULT_AUTO_REFRESH_INTERVAL_MINUTES)
            .coerceAtLeast(com.lithub.android.core.model.DnsOptimizationSnapshot.MIN_AUTO_REFRESH_INTERVAL_MINUTES)
    }.distinctUntilChanged()

    val pureBlackDarkMode: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.PURE_BLACK_DARK_MODE] ?: false
    }.distinctUntilChanged()

    val svgDarkModeAdaptation: Flow<String> = dataStore.data.map { prefs ->
        normalizeSvgAdaptationMode(prefs[Keys.SVG_DARK_MODE_ADAPTATION])
    }.distinctUntilChanged()

    val hapticFeedbackEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.HAPTIC_FEEDBACK_ENABLED] ?: true
    }.distinctUntilChanged()

    val openLinksInCustomTabs: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.OPEN_LINKS_IN_CUSTOM_TABS] ?: true
    }.distinctUntilChanged()

    val reducedMotionEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.REDUCED_MOTION_ENABLED] ?: false
    }.distinctUntilChanged()

    val themeContrast: Flow<String> = dataStore.data.map { prefs ->
        normalizeThemeContrast(prefs[Keys.THEME_CONTRAST])
    }.distinctUntilChanged()

    val defaultStartTab: Flow<String> = dataStore.data.map { prefs ->
        normalizeStartTab(prefs[Keys.DEFAULT_START_TAB])
    }.distinctUntilChanged()

    override suspend fun setBiometricLockEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.BIOMETRIC_LOCK_ENABLED] = enabled
        }
    }

    override suspend fun setBiometricLockTimeoutSeconds(seconds: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.BIOMETRIC_LOCK_TIMEOUT_SECONDS] = seconds.coerceAtLeast(0)
        }
    }

    override suspend fun setPrivacyScreenEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.PRIVACY_SCREEN_ENABLED] = enabled
        }
    }

    override suspend fun setCodeFontSizeSp(sizeSp: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.CODE_FONT_SIZE_SP] = sizeSp.coerceIn(10, 24)
        }
    }

    override suspend fun setCodeWordWrapDefault(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.CODE_WORD_WRAP_DEFAULT] = enabled
        }
    }

    override suspend fun setAppLanguageTag(tag: String) {
        dataStore.edit { prefs ->
            val trimmed = tag.trim()
            if (trimmed.isEmpty()) {
                prefs.remove(Keys.APP_LANGUAGE_TAG)
            } else {
                prefs[Keys.APP_LANGUAGE_TAG] = trimmed
            }
        }
    }

    override suspend fun setDohEnabled(enabled: Boolean) {
        cachedDohEnabled = enabled
        dataStore.edit { prefs ->
            prefs[Keys.DOH_ENABLED] = enabled
        }
    }

    override suspend fun setSniDisguiseEnabled(enabled: Boolean) {
        cachedSniDisguiseEnabled = enabled
        dataStore.edit { prefs ->
            prefs[Keys.SNI_DISGUISE_ENABLED] = enabled
        }
    }

    override suspend fun setDnsOnlyMode(enabled: Boolean) {
        cachedDnsOnlyMode = enabled
        dataStore.edit { prefs ->
            prefs[Keys.DNS_ONLY_MODE] = enabled
        }
    }

    override suspend fun setDnsAutoRefreshEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.DNS_AUTO_REFRESH_ENABLED] = enabled
        }
    }

    override suspend fun setDnsAutoRefreshIntervalMinutes(minutes: Int) {
        val clamped = minutes.coerceAtLeast(
            com.lithub.android.core.model.DnsOptimizationSnapshot.MIN_AUTO_REFRESH_INTERVAL_MINUTES,
        )
        dataStore.edit { prefs ->
            prefs[Keys.DNS_AUTO_REFRESH_INTERVAL_MINUTES] = clamped
        }
    }

    override suspend fun getDnsOnlyMode(): Boolean =
        dataStore.data.first()[Keys.DNS_ONLY_MODE] ?: NetworkAccelerationConfigProvider.DEFAULT_DNS_ONLY_MODE

    override suspend fun getDnsAutoRefreshEnabled(): Boolean =
        dataStore.data.first()[Keys.DNS_AUTO_REFRESH_ENABLED] ?: true

    override suspend fun getDnsAutoRefreshIntervalMinutes(): Int =
        (dataStore.data.first()[Keys.DNS_AUTO_REFRESH_INTERVAL_MINUTES]
            ?: com.lithub.android.core.model.DnsOptimizationSnapshot.DEFAULT_AUTO_REFRESH_INTERVAL_MINUTES)
            .coerceAtLeast(com.lithub.android.core.model.DnsOptimizationSnapshot.MIN_AUTO_REFRESH_INTERVAL_MINUTES)

    override suspend fun getDnsOptimizationSnapshotJson(): String? =
        dataStore.data.first()[Keys.DNS_OPTIMIZATION_SNAPSHOT_JSON]?.takeIf { it.isNotBlank() }

    override suspend fun setDnsOptimizationSnapshotJson(json: String) {
        dataStore.edit { prefs ->
            prefs[Keys.DNS_OPTIMIZATION_SNAPSHOT_JSON] = json
        }
    }

    suspend fun setPureBlackDarkMode(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.PURE_BLACK_DARK_MODE] = enabled
        }
    }

    suspend fun setSvgDarkModeAdaptation(mode: String) {
        val normalized = normalizeSvgAdaptationMode(mode)
        dataStore.edit { prefs ->
            prefs[Keys.SVG_DARK_MODE_ADAPTATION] = normalized
        }
    }

    suspend fun setHapticFeedbackEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.HAPTIC_FEEDBACK_ENABLED] = enabled
        }
    }

    suspend fun setOpenLinksInCustomTabs(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.OPEN_LINKS_IN_CUSTOM_TABS] = enabled
        }
    }

    suspend fun setReducedMotionEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.REDUCED_MOTION_ENABLED] = enabled
        }
    }

    suspend fun setThemeContrast(contrast: String) {
        val normalized = normalizeThemeContrast(contrast)
        dataStore.edit { prefs ->
            prefs[Keys.THEME_CONTRAST] = normalized
        }
    }

    suspend fun setDefaultStartTab(tab: String) {
        val normalized = normalizeStartTab(tab)
        dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_START_TAB] = normalized
        }
    }

    override suspend fun getWidgetRepo(widgetId: Int): String? {
        val prefs = dataStore.data.first()
        return prefs[Keys.widgetRepoKey(widgetId)]?.takeIf { it.isNotBlank() }
    }

    override suspend fun setWidgetRepo(widgetId: Int, repoFullName: String?) {
        val trimmed = repoFullName?.trim()
        dataStore.edit { prefs ->
            val key = Keys.widgetRepoKey(widgetId)
            if (trimmed.isNullOrEmpty()) {
                prefs.remove(key)
            } else {
                prefs[key] = trimmed
            }
        }
    }

    override suspend fun getViewerStarListsCacheJson(): String? =
        dataStore.data.first()[Keys.VIEWER_STAR_LISTS_CACHE_JSON]

    override suspend fun setViewerStarListsCacheJson(json: String?) {
        dataStore.edit { prefs ->
            if (json.isNullOrBlank()) {
                prefs.remove(Keys.VIEWER_STAR_LISTS_CACHE_JSON)
            } else {
                prefs[Keys.VIEWER_STAR_LISTS_CACHE_JSON] = json
            }
        }
    }

    override suspend fun getRepoNodeIdsCacheJson(): String? =
        dataStore.data.first()[Keys.REPO_NODE_IDS_CACHE_JSON]

    override suspend fun setRepoNodeIdsCacheJson(json: String?) {
        dataStore.edit { prefs ->
            if (json.isNullOrBlank()) {
                prefs.remove(Keys.REPO_NODE_IDS_CACHE_JSON)
            } else {
                prefs[Keys.REPO_NODE_IDS_CACHE_JSON] = json
            }
        }
    }

    override suspend fun clearStarListsCache() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.VIEWER_STAR_LISTS_CACHE_JSON)
            prefs.remove(Keys.REPO_NODE_IDS_CACHE_JSON)
        }
    }

    override suspend fun setActiveEndpoint(
        host: String,
        apiBaseUrl: String,
        webBaseUrl: String,
    ) {
        val normalizedHost = host.trim().ifEmpty { StoredAccount.DEFAULT_HOST }
        val normalizedApiBaseUrl = apiBaseUrl.trim().ifEmpty { StoredAccount.DEFAULT_API_BASE_URL }
        val normalizedWebBaseUrl = webBaseUrl.trim().ifEmpty { StoredAccount.DEFAULT_WEB_BASE_URL }
        tokenMutex.withLock {
            dataStore.edit { prefs ->
                prefs[Keys.ACTIVE_ENDPOINT_HOST] = normalizedHost
                prefs[Keys.ACTIVE_ENDPOINT_API_BASE_URL] = normalizedApiBaseUrl
                prefs[Keys.ACTIVE_ENDPOINT_WEB_BASE_URL] = normalizedWebBaseUrl
            }
            cachedHost = normalizedHost
            cachedApiBaseUrl = normalizedApiBaseUrl
            cachedWebBaseUrl = normalizedWebBaseUrl
        }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.DYNAMIC_COLOR] = enabled
        }
    }

    override suspend fun setCodeTheme(theme: CodeTheme) {
        dataStore.edit { prefs ->
            prefs[Keys.CODE_THEME] = theme.name
        }
    }

    override suspend fun setAccessToken(token: String?) {
        val normalized = token?.takeIf { it.isNotBlank() }
        tokenMutex.withLock {
            val encryptedToken = normalized?.let {
                tokenCrypto.encrypt(it, PURPOSE_ACCESS_TOKEN)
            }
            dataStore.edit { prefs ->
                prefs.remove(Keys.LEGACY_ACCESS_TOKEN)
                if (encryptedToken == null) {
                    prefs.remove(Keys.ENCRYPTED_ACCESS_TOKEN)
                } else {
                    prefs[Keys.ENCRYPTED_ACCESS_TOKEN] = encryptedToken
                }
            }
            cachedToken = normalized
            tokenLoaded = true
        }
    }

    override suspend fun setOAuthClientId(clientId: String?) {
        val trimmed = clientId?.trim()
        dataStore.edit { prefs ->
            if (trimmed.isNullOrEmpty()) {
                prefs.remove(Keys.OAUTH_CLIENT_ID)
            } else {
                prefs[Keys.OAUTH_CLIENT_ID] = trimmed
            }
        }
    }

    override suspend fun setCachedUser(user: GitHubUser?) {
        tokenMutex.withLock {
            if (user == null) {
                dataStore.edit { prefs ->
                    prefs.remove(Keys.USER_LOGIN)
                    prefs.remove(Keys.USER_NAME)
                    prefs.remove(Keys.USER_AVATAR_URL)
                    prefs.remove(Keys.USER_BIO)
                    prefs.remove(Keys.USER_PUBLIC_REPOS)
                    prefs.remove(Keys.USER_FOLLOWERS)
                }
                return@withLock
            }

            ensureAccountsLoadedLocked()
            val activeToken = cachedToken
            val nextState = if (!activeToken.isNullOrBlank()) {
                val targetKey = StoredAccount.buildAccountKey(cachedHost, user.login)
                val existing = _accounts.value.firstOrNull { it.accountKey == targetKey }
                val account = existing?.copy(
                    login = user.login,
                    displayName = user.name.takeIf { it.isNotBlank() },
                    avatarUrl = user.avatarUrl.takeIf { it.isNotBlank() },
                    accessToken = activeToken,
                ) ?: StoredAccount(
                    login = user.login,
                    displayName = user.name.takeIf { it.isNotBlank() },
                    avatarUrl = user.avatarUrl.takeIf { it.isNotBlank() },
                    accessToken = activeToken,
                    authMethod = "token",
                    host = cachedHost,
                    apiBaseUrl = cachedApiBaseUrl,
                    webBaseUrl = cachedWebBaseUrl,
                )
                MultiAccountStoreLogic.addOrUpdate(
                    MultiAccountState(_accounts.value, _activeAccountLogin.value, _activeAccountKey.value),
                    account,
                )
            } else {
                null
            }

            val encryptedAccounts = nextState?.let { state ->
                val encoded = MultiAccountStoreLogic.encode(state.accounts)
                if (encoded.isEmpty()) "" else tokenCrypto.encrypt(encoded, PURPOSE_ACCOUNTS)
            }

            dataStore.edit { prefs ->
                prefs[Keys.USER_LOGIN] = user.login
                prefs[Keys.USER_NAME] = user.name
                prefs[Keys.USER_AVATAR_URL] = user.avatarUrl
                prefs[Keys.USER_BIO] = user.bio
                prefs[Keys.USER_PUBLIC_REPOS] = user.publicRepos
                prefs[Keys.USER_FOLLOWERS] = user.followers
                if (nextState != null && encryptedAccounts != null) {
                    writeAccountRegistryToPrefs(prefs, nextState, encryptedAccounts)
                }
            }

            if (nextState != null) {
                _accounts.value = nextState.accounts
                _activeAccountLogin.value = nextState.activeAccountLogin
                _activeAccountKey.value = nextState.activeAccountKey
            }
        }
    }

    override suspend fun getPendingPkceSession(): PendingPkceSession? {
        val prefs = dataStore.data.first()
        val clientId = prefs[Keys.PKCE_CLIENT_ID]?.takeIf { it.isNotBlank() } ?: return null
        val encryptedVerifier = prefs[Keys.PKCE_CODE_VERIFIER]?.takeIf { it.isNotBlank() } ?: return null
        val verifier = tokenCrypto.decrypt(encryptedVerifier, PURPOSE_PKCE_VERIFIER)?.takeIf { it.isNotBlank() }
            ?: return null
        val state = prefs[Keys.PKCE_STATE]?.takeIf { it.isNotBlank() } ?: return null
        val redirectUri = prefs[Keys.PKCE_REDIRECT_URI]?.takeIf { it.isNotBlank() } ?: return null
        val createdAt = prefs[Keys.PKCE_CREATED_AT_EPOCH_MS] ?: return null
        return PendingPkceSession(
            clientId = clientId,
            codeVerifier = verifier,
            state = state,
            redirectUri = redirectUri,
            createdAtEpochMs = createdAt,
        )
    }

    override suspend fun setPendingPkceSession(session: PendingPkceSession?) {
        val encryptedVerifier = session?.let {
            tokenCrypto.encrypt(it.codeVerifier, PURPOSE_PKCE_VERIFIER)
        }
        dataStore.edit { prefs ->
            if (session == null) {
                prefs.remove(Keys.PKCE_CLIENT_ID)
                prefs.remove(Keys.PKCE_CODE_VERIFIER)
                prefs.remove(Keys.PKCE_STATE)
                prefs.remove(Keys.PKCE_REDIRECT_URI)
                prefs.remove(Keys.PKCE_CREATED_AT_EPOCH_MS)
            } else {
                prefs[Keys.PKCE_CLIENT_ID] = session.clientId
                prefs[Keys.PKCE_CODE_VERIFIER] = encryptedVerifier!!
                prefs[Keys.PKCE_STATE] = session.state
                prefs[Keys.PKCE_REDIRECT_URI] = session.redirectUri
                prefs[Keys.PKCE_CREATED_AT_EPOCH_MS] = session.createdAtEpochMs
            }
        }
    }

    override suspend fun clearAuthSession() {
        tokenMutex.withLock {
            clearAuthSessionLocked()
        }
    }

    private suspend fun clearAuthSessionLocked() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.ENCRYPTED_ACCESS_TOKEN)
            prefs.remove(Keys.LEGACY_ACCESS_TOKEN)
            prefs.remove(Keys.ENCRYPTED_ACCOUNTS)
            prefs.remove(Keys.ACTIVE_ACCOUNT_LOGIN)
            prefs.remove(Keys.ACTIVE_ACCOUNT_KEY)
            prefs.remove(Keys.ACTIVE_ENDPOINT_HOST)
            prefs.remove(Keys.ACTIVE_ENDPOINT_API_BASE_URL)
            prefs.remove(Keys.ACTIVE_ENDPOINT_WEB_BASE_URL)
            prefs.remove(Keys.USER_LOGIN)
            prefs.remove(Keys.USER_NAME)
            prefs.remove(Keys.USER_AVATAR_URL)
            prefs.remove(Keys.USER_BIO)
            prefs.remove(Keys.USER_PUBLIC_REPOS)
            prefs.remove(Keys.USER_FOLLOWERS)
            prefs.remove(Keys.PKCE_CLIENT_ID)
            prefs.remove(Keys.PKCE_CODE_VERIFIER)
            prefs.remove(Keys.PKCE_STATE)
            prefs.remove(Keys.PKCE_REDIRECT_URI)
            prefs.remove(Keys.PKCE_CREATED_AT_EPOCH_MS)
            prefs.remove(Keys.WIDGET_CONTRIBUTION_CACHE)
            prefs.remove(Keys.WIDGET_SPOTLIGHT_REPO_INDEX)
            prefs.remove(Keys.VIEWER_STAR_LISTS_CACHE_JSON)
            prefs.remove(Keys.REPO_NODE_IDS_CACHE_JSON)
        }
        cachedToken = null
        tokenLoaded = true
        accountsLoaded = true
        _accounts.value = emptyList()
        _activeAccountLogin.value = null
        _activeAccountKey.value = null
        cachedHost = StoredAccount.DEFAULT_HOST
        cachedApiBaseUrl = StoredAccount.DEFAULT_API_BASE_URL
        cachedWebBaseUrl = StoredAccount.DEFAULT_WEB_BASE_URL
    }

    override fun getCachedAccessToken(): String? = cachedToken

    override fun isTokenCacheReady(): Boolean = tokenLoaded

    /**
     * Triggers an asynchronous read of the preferences file into DataStore's in-memory cache
     * without touching AndroidKeyStore. Safe to call on Dispatchers.IO during Application.onCreate
     * so Activity startup reads hit warm in-memory state.
     */
    val rootThemeSnapshot: Flow<RootThemeSnapshot> = dataStore.data
        .map { prefs ->
            extractRootThemeSnapshot(prefs).also { cachedRootThemeSnapshot = it }
        }
        .distinctUntilChanged()

    val profilePrefsSnapshot: Flow<ProfilePrefsSnapshot> = dataStore.data
        .map { prefs ->
            val doh = prefs[Keys.DOH_ENABLED] ?: NetworkAccelerationConfigProvider.DEFAULT_DOH_ENABLED
            val sni = prefs[Keys.SNI_DISGUISE_ENABLED]
                ?: NetworkAccelerationConfigProvider.DEFAULT_SNI_DISGUISE_ENABLED
            val dnsOnly = prefs[Keys.DNS_ONLY_MODE]
                ?: NetworkAccelerationConfigProvider.DEFAULT_DNS_ONLY_MODE
            val dnsAutoEnabled = prefs[Keys.DNS_AUTO_REFRESH_ENABLED] ?: true
            val dnsAutoInterval = (prefs[Keys.DNS_AUTO_REFRESH_INTERVAL_MINUTES]
                ?: com.lithub.android.core.model.DnsOptimizationSnapshot.DEFAULT_AUTO_REFRESH_INTERVAL_MINUTES)
                .coerceAtLeast(com.lithub.android.core.model.DnsOptimizationSnapshot.MIN_AUTO_REFRESH_INTERVAL_MINUTES)
            cachedDohEnabled = doh
            cachedSniDisguiseEnabled = sni
            cachedDnsOnlyMode = dnsOnly
            ProfilePrefsSnapshot(
                rootTheme = extractRootThemeSnapshot(prefs).also { cachedRootThemeSnapshot = it },
                biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK_ENABLED] ?: false,
                biometricLockTimeoutSeconds = (prefs[Keys.BIOMETRIC_LOCK_TIMEOUT_SECONDS] ?: 60).coerceAtLeast(0),
                privacyScreenEnabled = prefs[Keys.PRIVACY_SCREEN_ENABLED] ?: false,
                backgroundSyncEnabled = prefs[Keys.BACKGROUND_SYNC_ENABLED] ?: true,
                backgroundSyncIntervalMinutes = (prefs[Keys.BACKGROUND_SYNC_INTERVAL_MINUTES] ?: 30).coerceAtLeast(15),
                appLanguageTag = prefs[Keys.APP_LANGUAGE_TAG].orEmpty(),
                codeFontSizeSp = (prefs[Keys.CODE_FONT_SIZE_SP] ?: 13).coerceIn(10, 24),
                codeWordWrapDefault = prefs[Keys.CODE_WORD_WRAP_DEFAULT] ?: false,
                dohEnabled = doh,
                sniDisguiseEnabled = sni,
                dnsOnlyMode = dnsOnly,
                dnsAutoRefreshEnabled = dnsAutoEnabled,
                dnsAutoRefreshIntervalMinutes = dnsAutoInterval,
            )
        }
        .distinctUntilChanged()

    fun getCachedRootThemeSnapshot(): RootThemeSnapshot? = cachedRootThemeSnapshot

    override fun getCachedFastSessionSnapshot(): FastSessionSnapshot? = cachedFastSessionSnapshot

    private fun extractRootThemeSnapshot(prefs: Preferences): RootThemeSnapshot {
        val rawThemeMode = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val rawCodeTheme = prefs[Keys.CODE_THEME] ?: CodeTheme.VITESSE.name
        return RootThemeSnapshot(
            themeMode = runCatching { ThemeMode.valueOf(rawThemeMode) }.getOrDefault(ThemeMode.SYSTEM),
            codeTheme = runCatching { CodeTheme.valueOf(rawCodeTheme) }.getOrDefault(CodeTheme.VITESSE),
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            pureBlackDarkMode = prefs[Keys.PURE_BLACK_DARK_MODE] ?: false,
            themeContrast = normalizeThemeContrast(prefs[Keys.THEME_CONTRAST]),
            reducedMotionEnabled = prefs[Keys.REDUCED_MOTION_ENABLED] ?: false,
            hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK_ENABLED] ?: true,
            svgDarkModeAdaptation = normalizeSvgAdaptationMode(prefs[Keys.SVG_DARK_MODE_ADAPTATION]),
            openLinksInCustomTabs = prefs[Keys.OPEN_LINKS_IN_CUSTOM_TABS] ?: true,
            defaultStartTab = normalizeStartTab(prefs[Keys.DEFAULT_START_TAB]),
            zenMode = ZenModeConfig(
                enabled = prefs[Keys.ZEN_MODE_ENABLED] ?: true,
                hideSocialMetrics = prefs[Keys.ZEN_HIDE_SOCIAL_METRICS] ?: true,
                minimalistUi = prefs[Keys.ZEN_MINIMALIST_UI] ?: true,
                immersiveReading = prefs[Keys.ZEN_IMMERSIVE_READING] ?: true,
                focusFiltering = prefs[Keys.ZEN_FOCUS_FILTERING] ?: true,
            ),
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
        )
    }

    private fun extractFastSessionSnapshot(prefs: Preferences): FastSessionSnapshot {
        val hasStoredCredentials = !prefs[Keys.ENCRYPTED_ACCESS_TOKEN].isNullOrBlank() ||
            !prefs[Keys.LEGACY_ACCESS_TOKEN].isNullOrBlank() ||
            !prefs[Keys.ENCRYPTED_ACCOUNTS].isNullOrBlank()
        val cachedUser = prefs[Keys.USER_LOGIN]?.takeIf { it.isNotBlank() }?.let { login ->
            GitHubUser(
                login = login,
                name = prefs[Keys.USER_NAME].orEmpty().ifBlank { login },
                avatarUrl = prefs[Keys.USER_AVATAR_URL].orEmpty(),
                bio = prefs[Keys.USER_BIO].orEmpty(),
                publicRepos = prefs[Keys.USER_PUBLIC_REPOS] ?: 0,
                followers = prefs[Keys.USER_FOLLOWERS] ?: 0,
            )
        }
        return FastSessionSnapshot(
            hasStoredCredentials = hasStoredCredentials,
            cachedUser = cachedUser,
        )
    }

    suspend fun preload() {
        runCatching {
            val prefs = dataStore.data.first()
            cachedDohEnabled = prefs[Keys.DOH_ENABLED] ?: NetworkAccelerationConfigProvider.DEFAULT_DOH_ENABLED
            cachedSniDisguiseEnabled = prefs[Keys.SNI_DISGUISE_ENABLED]
                ?: NetworkAccelerationConfigProvider.DEFAULT_SNI_DISGUISE_ENABLED
            cachedDnsOnlyMode = prefs[Keys.DNS_ONLY_MODE]
                ?: NetworkAccelerationConfigProvider.DEFAULT_DNS_ONLY_MODE
            prefs[Keys.ACTIVE_ENDPOINT_HOST]?.trim()?.ifEmpty { StoredAccount.DEFAULT_HOST }?.let {
                cachedHost = it
            }
            prefs[Keys.ACTIVE_ENDPOINT_API_BASE_URL]?.trim()?.ifEmpty { StoredAccount.DEFAULT_API_BASE_URL }?.let {
                cachedApiBaseUrl = it
            }
            prefs[Keys.ACTIVE_ENDPOINT_WEB_BASE_URL]?.trim()?.ifEmpty { StoredAccount.DEFAULT_WEB_BASE_URL }?.let {
                cachedWebBaseUrl = it
            }
            cachedRootThemeSnapshot = extractRootThemeSnapshot(prefs)
            cachedFastSessionSnapshot = extractFastSessionSnapshot(prefs)
        }
    }

    override suspend fun getFastSessionSnapshot(): FastSessionSnapshot {
        val prefs = dataStore.data.first()
        return extractFastSessionSnapshot(prefs).also { cachedFastSessionSnapshot = it }
    }

    override suspend fun getAccessToken(): String? = when (val result = readAccessToken()) {
        is TokenReadResult.Present -> result.token
        TokenReadResult.Missing, is TokenReadResult.TransientError -> null
    }

    override suspend fun readAccessToken(): TokenReadResult {
        if (tokenLoaded && accountsLoaded) {
            return cachedToken?.takeIf { it.isNotBlank() }?.let(TokenReadResult::Present)
                ?: TokenReadResult.Missing
        }
        return tokenMutex.withLock {
            val transientError = ensureAccountsLoadedLocked()
            if (transientError != null || !accountsLoaded) {
                return@withLock TokenReadResult.TransientError(transientError)
            }
            if (tokenLoaded) {
                return@withLock cachedToken?.takeIf { it.isNotBlank() }?.let(TokenReadResult::Present)
                    ?: TokenReadResult.Missing
            }
            val prefs = migrateLegacyPlaintextTokenLocked(dataStore.data.first())
            val encrypted = prefs[Keys.ENCRYPTED_ACCESS_TOKEN]
            if (encrypted.isNullOrBlank()) {
                cachedToken = null
                tokenLoaded = true
                return@withLock TokenReadResult.Missing
            }
            when (val decrypted = tokenCrypto.decryptResult(encrypted, PURPOSE_ACCESS_TOKEN)) {
                is TokenDecryptResult.Success -> {
                    cachedToken = decrypted.plaintext
                    tokenLoaded = true
                    TokenReadResult.Present(decrypted.plaintext)
                }
                TokenDecryptResult.PermanentFailure -> {
                    clearAuthSessionLocked()
                    TokenReadResult.Missing
                }
                is TokenDecryptResult.TransientFailure -> {
                    // Keep persisted ciphertext intact and leave tokenLoaded = false so a later call can retry.
                    TokenReadResult.TransientError(decrypted.cause)
                }
            }
        }
    }

    override suspend fun addOrUpdateAccount(account: StoredAccount) {
        tokenMutex.withLock {
            ensureAccountsLoadedLocked()
            val currentState = MultiAccountState(_accounts.value, _activeAccountLogin.value, _activeAccountKey.value)
            val nextState = MultiAccountStoreLogic.addOrUpdate(currentState, account)
            val active = nextState.activeAccount ?: return@withLock
            val accountChanged = currentState.activeAccount?.accountKey != active.accountKey
            persistStateAndActiveAccountLocked(
                state = nextState,
                active = active,
                cachedUser = null,
                clearProfileStats = accountChanged,
            )
        }
    }

    override suspend fun commitSignedInAccount(account: StoredAccount, user: GitHubUser) {
        tokenMutex.withLock {
            ensureAccountsLoadedLocked()
            val currentState = MultiAccountState(_accounts.value, _activeAccountLogin.value, _activeAccountKey.value)
            val nextState = MultiAccountStoreLogic.addOrUpdate(currentState, account)
            val active = nextState.activeAccount ?: return@withLock
            val accountChanged = currentState.activeAccount?.accountKey != active.accountKey
            persistStateAndActiveAccountLocked(
                state = nextState,
                active = active,
                cachedUser = user,
                clearProfileStats = accountChanged,
            )
        }
    }

    override suspend fun switchAccount(login: String): Boolean = switchAccount(login, host = null)

    override suspend fun switchAccount(login: String, host: String?): Boolean {
        return tokenMutex.withLock {
            ensureAccountsLoadedLocked()
            val currentState = MultiAccountState(_accounts.value, _activeAccountLogin.value, _activeAccountKey.value)
            val (nextState, target) = MultiAccountStoreLogic.switchAccount(currentState, login, host)
            if (target == null) return@withLock false
            val changed = currentState.activeAccount?.accountKey != target.accountKey
            persistStateAndActiveAccountLocked(
                state = nextState,
                active = target,
                cachedUser = null,
                clearProfileStats = changed,
            )
            true
        }
    }

    override suspend fun removeAccount(login: String): StoredAccount? = removeAccount(login, host = null)

    override suspend fun removeAccount(login: String, host: String?): StoredAccount? {
        return tokenMutex.withLock {
            ensureAccountsLoadedLocked()
            val currentState = MultiAccountState(_accounts.value, _activeAccountLogin.value, _activeAccountKey.value)
            val previousActiveKey = currentState.activeAccount?.accountKey
            val (nextState, nextActive) = MultiAccountStoreLogic.removeAccount(currentState, login, host)
            val removedWasActive = previousActiveKey != null && nextActive?.accountKey != previousActiveKey
            when {
                nextActive == null -> clearAuthSessionLocked()
                removedWasActive -> persistStateAndActiveAccountLocked(
                    state = nextState,
                    active = nextActive,
                    cachedUser = null,
                    clearProfileStats = true,
                )
                else -> persistAccountRegistryLocked(nextState)
            }
            nextActive
        }
    }

    private suspend fun migrateLegacyPlaintextTokenLocked(initialPrefs: Preferences): Preferences {
        if (!initialPrefs.contains(Keys.LEGACY_ACCESS_TOKEN)) return initialPrefs
        val legacyPlaintext = initialPrefs[Keys.LEGACY_ACCESS_TOKEN]?.takeIf { it.isNotBlank() }
        val existingEncrypted = initialPrefs[Keys.ENCRYPTED_ACCESS_TOKEN]?.takeIf { it.isNotBlank() }
        val encryptedLegacy = if (existingEncrypted == null && legacyPlaintext != null) {
            runCatching { tokenCrypto.encrypt(legacyPlaintext, PURPOSE_ACCESS_TOKEN) }.getOrNull()
        } else {
            null
        }
        return dataStore.edit { mutablePrefs ->
            if (existingEncrypted == null && encryptedLegacy != null) {
                mutablePrefs[Keys.ENCRYPTED_ACCESS_TOKEN] = encryptedLegacy
            }
            mutablePrefs.remove(Keys.LEGACY_ACCESS_TOKEN)
        }
    }

    private suspend fun ensureAccountsLoadedLocked(): Throwable? {
        if (accountsLoaded) return null
        val prefs = migrateLegacyPlaintextTokenLocked(dataStore.data.first())
        val encryptedAccounts = prefs[Keys.ENCRYPTED_ACCOUNTS]
        val decodedAccounts = if (!encryptedAccounts.isNullOrBlank()) {
            when (val result = tokenCrypto.decryptResult(encryptedAccounts, PURPOSE_ACCOUNTS)) {
                is TokenDecryptResult.Success -> MultiAccountStoreLogic.decode(result.plaintext)
                TokenDecryptResult.PermanentFailure -> emptyList()
                is TokenDecryptResult.TransientFailure -> return result.cause
            }
        } else {
            emptyList()
        }
        val storedActiveLogin = prefs[Keys.ACTIVE_ACCOUNT_LOGIN]?.takeIf { it.isNotBlank() }
        val storedActiveKey = prefs[Keys.ACTIVE_ACCOUNT_KEY]?.takeIf { it.isNotBlank() }

        val encryptedToken = prefs[Keys.ENCRYPTED_ACCESS_TOKEN]
        val initialState = MultiAccountState(
            accounts = decodedAccounts,
            activeAccountLogin = storedActiveLogin,
            activeAccountKey = storedActiveKey,
        )
        // Only decrypt ENCRYPTED_ACCESS_TOKEN if multi-account registry does not already provide
        // an active account token — avoids a redundant AndroidKeyStore TEE IPC on every cold start.
        val legacyToken = if (initialState.accounts.isEmpty() && !encryptedToken.isNullOrBlank()) {
            when (val result = tokenCrypto.decryptResult(encryptedToken, PURPOSE_ACCESS_TOKEN)) {
                is TokenDecryptResult.Success -> result.plaintext
                TokenDecryptResult.PermanentFailure -> null
                is TokenDecryptResult.TransientFailure -> return result.cause
            }
        } else {
            null
        }
        val legacyUser = if (initialState.accounts.isEmpty()) {
            prefs[Keys.USER_LOGIN]?.takeIf { it.isNotBlank() }?.let { login ->
                GitHubUser(
                    login = login,
                    name = prefs[Keys.USER_NAME].orEmpty().ifBlank { login },
                    avatarUrl = prefs[Keys.USER_AVATAR_URL].orEmpty(),
                    bio = prefs[Keys.USER_BIO].orEmpty(),
                    publicRepos = prefs[Keys.USER_PUBLIC_REPOS] ?: 0,
                    followers = prefs[Keys.USER_FOLLOWERS] ?: 0,
                )
            }
        } else {
            null
        }
        val migrated = MultiAccountStoreLogic.migrateLegacyIfNeeded(
            state = initialState,
            legacyToken = legacyToken,
            legacyUser = legacyUser,
        )

        accountsLoaded = true
        _accounts.value = migrated.accounts
        _activeAccountLogin.value = migrated.activeAccountLogin
        _activeAccountKey.value = migrated.activeAccountKey
        migrated.activeAccount?.let { active ->
            cachedHost = active.host.ifBlank { StoredAccount.DEFAULT_HOST }
            cachedApiBaseUrl = active.apiBaseUrl.ifBlank { StoredAccount.DEFAULT_API_BASE_URL }
            cachedWebBaseUrl = active.webBaseUrl.ifBlank { StoredAccount.DEFAULT_WEB_BASE_URL }
        }
        prefs[Keys.ACTIVE_ENDPOINT_HOST]?.trim()?.ifEmpty { StoredAccount.DEFAULT_HOST }?.let {
            cachedHost = it
        }
        prefs[Keys.ACTIVE_ENDPOINT_API_BASE_URL]?.trim()?.ifEmpty { StoredAccount.DEFAULT_API_BASE_URL }?.let {
            cachedApiBaseUrl = it
        }
        prefs[Keys.ACTIVE_ENDPOINT_WEB_BASE_URL]?.trim()?.ifEmpty { StoredAccount.DEFAULT_WEB_BASE_URL }?.let {
            cachedWebBaseUrl = it
        }

        if (migrated != initialState && migrated.accounts.isNotEmpty()) {
            runCatching { persistAccountRegistryLocked(migrated) }
        }

        if (!tokenLoaded) {
            val activeToken = migrated.activeAccount?.accessToken ?: legacyToken
            if (activeToken == null && !encryptedToken.isNullOrBlank()) {
                clearAuthSessionLocked()
            } else {
                cachedToken = activeToken
                tokenLoaded = true
            }
        }
        return null
    }

    private fun writeAccountRegistryToPrefs(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        state: MultiAccountState,
        encryptedAccounts: String,
    ) {
        if (encryptedAccounts.isEmpty()) {
            prefs.remove(Keys.ENCRYPTED_ACCOUNTS)
        } else {
            prefs[Keys.ENCRYPTED_ACCOUNTS] = encryptedAccounts
        }
        val activeLogin = state.activeAccountLogin
        if (activeLogin.isNullOrBlank()) {
            prefs.remove(Keys.ACTIVE_ACCOUNT_LOGIN)
        } else {
            prefs[Keys.ACTIVE_ACCOUNT_LOGIN] = activeLogin
        }
        val activeKey = state.activeAccountKey
        if (activeKey.isNullOrBlank()) {
            prefs.remove(Keys.ACTIVE_ACCOUNT_KEY)
        } else {
            prefs[Keys.ACTIVE_ACCOUNT_KEY] = activeKey
        }
    }

    private suspend fun persistAccountRegistryLocked(state: MultiAccountState) {
        val encoded = MultiAccountStoreLogic.encode(state.accounts)
        val encryptedAccounts = if (encoded.isEmpty()) "" else tokenCrypto.encrypt(encoded, PURPOSE_ACCOUNTS)
        dataStore.edit { prefs ->
            writeAccountRegistryToPrefs(prefs, state, encryptedAccounts)
        }
        _accounts.value = state.accounts
        _activeAccountLogin.value = state.activeAccountLogin
        _activeAccountKey.value = state.activeAccountKey
    }

    private suspend fun persistStateAndActiveAccountLocked(
        state: MultiAccountState,
        active: StoredAccount,
        cachedUser: GitHubUser?,
        clearProfileStats: Boolean,
    ) {
        val encoded = MultiAccountStoreLogic.encode(state.accounts)
        val encryptedAccounts = if (encoded.isEmpty()) "" else tokenCrypto.encrypt(encoded, PURPOSE_ACCOUNTS)
        val encryptedToken = tokenCrypto.encrypt(active.accessToken, PURPOSE_ACCESS_TOKEN)
        dataStore.edit { prefs ->
            writeAccountRegistryToPrefs(prefs, state, encryptedAccounts)
            prefs[Keys.ACTIVE_ENDPOINT_HOST] = active.host.ifBlank { StoredAccount.DEFAULT_HOST }
            prefs[Keys.ACTIVE_ENDPOINT_API_BASE_URL] = active.apiBaseUrl.ifBlank { StoredAccount.DEFAULT_API_BASE_URL }
            prefs[Keys.ACTIVE_ENDPOINT_WEB_BASE_URL] = active.webBaseUrl.ifBlank { StoredAccount.DEFAULT_WEB_BASE_URL }
            prefs.remove(Keys.LEGACY_ACCESS_TOKEN)
            prefs[Keys.ENCRYPTED_ACCESS_TOKEN] = encryptedToken
            if (cachedUser != null) {
                prefs[Keys.USER_LOGIN] = cachedUser.login
                prefs[Keys.USER_NAME] = cachedUser.name
                prefs[Keys.USER_AVATAR_URL] = cachedUser.avatarUrl
                prefs[Keys.USER_BIO] = cachedUser.bio
                prefs[Keys.USER_PUBLIC_REPOS] = cachedUser.publicRepos
                prefs[Keys.USER_FOLLOWERS] = cachedUser.followers
                if (clearProfileStats) {
                    prefs.remove(Keys.WIDGET_SPOTLIGHT_REPO_INDEX)
                }
            } else {
                prefs[Keys.USER_LOGIN] = active.login
                prefs[Keys.USER_NAME] = active.displayName.orEmpty().ifBlank { active.login }
                prefs[Keys.USER_AVATAR_URL] = active.avatarUrl.orEmpty()
                if (clearProfileStats) {
                    prefs.remove(Keys.USER_BIO)
                    prefs.remove(Keys.USER_PUBLIC_REPOS)
                    prefs.remove(Keys.USER_FOLLOWERS)
                    prefs.remove(Keys.WIDGET_SPOTLIGHT_REPO_INDEX)
                }
            }
        }
        // Update in-memory caches and StateFlows ONLY after DataStore commit succeeds.
        cachedToken = active.accessToken
        tokenLoaded = true
        accountsLoaded = true
        cachedHost = active.host.ifBlank { StoredAccount.DEFAULT_HOST }
        cachedApiBaseUrl = active.apiBaseUrl.ifBlank { StoredAccount.DEFAULT_API_BASE_URL }
        cachedWebBaseUrl = active.webBaseUrl.ifBlank { StoredAccount.DEFAULT_WEB_BASE_URL }
        _accounts.value = state.accounts
        _activeAccountLogin.value = state.activeAccountLogin
        _activeAccountKey.value = state.activeAccountKey
    }

    companion object {
        private const val PURPOSE_ACCESS_TOKEN = "access_token"
        private const val PURPOSE_PKCE_VERIFIER = "pkce_code_verifier"
        private const val PURPOSE_ACCOUNTS = "accounts_registry"

        const val SVG_ADAPTATION_AUTO = "AUTO"
        const val SVG_ADAPTATION_SMART_INVERT = "SMART_INVERT"
        const val SVG_ADAPTATION_OFF = "OFF"

        const val CONTRAST_STANDARD = "STANDARD"
        const val CONTRAST_MEDIUM = "MEDIUM"
        const val CONTRAST_HIGH = "HIGH"

        const val START_TAB_TODAY = "TODAY"
        const val START_TAB_INBOX = "INBOX"
        const val START_TAB_EXPLORE = "EXPLORE"
        const val START_TAB_PROFILE = "PROFILE"

        fun normalizeSvgAdaptationMode(raw: String?): String = when (raw?.trim()?.uppercase()) {
            SVG_ADAPTATION_SMART_INVERT -> SVG_ADAPTATION_SMART_INVERT
            SVG_ADAPTATION_OFF -> SVG_ADAPTATION_OFF
            else -> SVG_ADAPTATION_AUTO
        }

        fun normalizeThemeContrast(raw: String?): String = when (raw?.trim()?.uppercase()) {
            CONTRAST_MEDIUM -> CONTRAST_MEDIUM
            CONTRAST_HIGH -> CONTRAST_HIGH
            else -> CONTRAST_STANDARD
        }

        fun normalizeStartTab(raw: String?): String = when (raw?.trim()?.uppercase()) {
            START_TAB_INBOX -> START_TAB_INBOX
            START_TAB_EXPLORE -> START_TAB_EXPLORE
            START_TAB_PROFILE -> START_TAB_PROFILE
            else -> START_TAB_TODAY
        }
    }
}

object ContributionCalendarCacheCodec {
    fun encode(login: String, calendar: ContributionCalendar): String {
        val cleanLogin = login.trim().replace("|", "")
        val weeksEncoded = calendar.weeks.joinToString(";") { week ->
            week.joinToString(",") { day ->
                "${day.date}:${day.count}:${day.level.coerceIn(0, 4)}"
            }
        }
        return "$cleanLogin|${calendar.totalContributions}|$weeksEncoded"
    }

    fun decode(raw: String?, expectedLogin: String): ContributionCalendar? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split("|", limit = 3)
        if (parts.size != 3) return null
        val storedLogin = parts[0].trim()
        if (!storedLogin.equals(expectedLogin.trim(), ignoreCase = true)) return null
        val total = parts[1].toIntOrNull() ?: return null
        val body = parts[2]
        if (body.isBlank()) {
            return ContributionCalendar(totalContributions = total, weeks = emptyList())
        }
        val weeks: List<List<ContributionDay>> = if (body.contains(';')) {
            body.split(";").mapNotNull { weekRaw ->
                if (weekRaw.isBlank()) return@mapNotNull emptyList()
                weekRaw.split(",").mapNotNull(::parseDay)
            }
        } else {
            body.split(",").mapNotNull(::parseDay).chunked(7)
        }
        return ContributionCalendar(
            totalContributions = total,
            weeks = weeks,
        )
    }

    private fun parseDay(token: String): ContributionDay? {
        val segs = token.split(":")
        if (segs.size != 3) return null
        val date = segs[0].trim()
        val count = segs[1].toIntOrNull() ?: return null
        val level = segs[2].toIntOrNull()?.coerceIn(0, 4) ?: return null
        if (date.isEmpty()) return null
        return ContributionDay(date = date, count = count, level = level)
    }
}
