package com.lithub.android.core.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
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
import com.lithub.android.core.model.DnsOptimizationSnapshot
import com.lithub.android.core.model.FollowingFeedPreferences
import com.lithub.android.core.model.GitHubEndpointProvider
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.NetworkAccelerationConfigProvider
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.TokenProvider
import com.lithub.android.core.model.WorkingHoursConfig
import com.lithub.android.core.model.ZenModeConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.time.DayOfWeek
import javax.inject.Inject
import javax.inject.Singleton

private val trackedItemsJson = Json { ignoreUnknownKeys = true }

private val Context.litHubDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lithub_user_preferences",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

internal data class DecodeObservers(
    val onDecodeTrackedItemsMap: () -> Unit = {},
    val onDecodeManualTrackedItems: () -> Unit = {},
    val onDecodeWatchedRepos: () -> Unit = {},
)

@Singleton
class UserPreferencesDataStore internal constructor(
    private val dataStore: DataStore<Preferences>,
    private val tokenCrypto: TokenCrypto,
    private val decodeObservers: DecodeObservers = DecodeObservers(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : TokenProvider,
    GitHubEndpointProvider,
    NetworkAccelerationConfigProvider,
    UserPreferencesStore {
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
        get() =
            GitHubEndpointProvider.extractAllowedHttpsHost(cachedApiBaseUrl)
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
        val WIDGET_PENDING_TRACKED_FILTER = stringPreferencesKey("widget_pending_tracked_filter")
        val WIDGET_PENDING_TRACKED_KIND = stringPreferencesKey("widget_pending_tracked_kind")
        val WIDGET_PENDING_TRACKED_CREATED_AT_MS = longPreferencesKey("widget_pending_tracked_created_at_ms")
        val VIEWER_STAR_LISTS_CACHE_JSON = stringPreferencesKey("viewer_star_lists_cache_json")
        val REPO_NODE_IDS_CACHE_JSON = stringPreferencesKey("repo_node_ids_cache_json")
        val BACKGROUND_SYNC_ENABLED = booleanPreferencesKey("background_sync_enabled")
        val BACKGROUND_SYNC_INTERVAL_MINUTES = intPreferencesKey("background_sync_interval_minutes")
        val LAST_NOTIFIED_TIMESTAMP_MS = longPreferencesKey("last_notified_timestamp_ms")
        val WORKING_HOURS_ENABLED = booleanPreferencesKey("working_hours_enabled")
        val WORKING_HOURS_ACTIVE_DAYS = stringSetPreferencesKey("working_hours_active_days")
        val WORKING_HOURS_START_MINUTE = intPreferencesKey("working_hours_start_minute")
        val WORKING_HOURS_END_MINUTE = intPreferencesKey("working_hours_end_minute")
        val WORKING_HOURS_DEFERRED_DIGEST = booleanPreferencesKey("working_hours_deferred_digest")
        val WORKING_HOURS_SECURITY_BYPASS = booleanPreferencesKey("working_hours_security_bypass")
        val NOTIFICATION_ALERT_REASONS = stringSetPreferencesKey("notification_alert_reasons")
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
        val HIDE_STATUS_BAR = booleanPreferencesKey("hide_status_bar")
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
        val TRACKED_FILTER = stringPreferencesKey("tracked_items_filter")
        val TRACKED_KIND = stringPreferencesKey("tracked_items_kind")
        val MANUAL_TRACKED_ITEMS_JSON = stringPreferencesKey("manual_tracked_items_json")
        val CACHED_TRACKED_ITEMS_JSON = stringPreferencesKey("cached_tracked_items_json")
        val MAINTAINED_REPOS_CACHE_JSON = stringPreferencesKey("maintained_repos_cache_json")
        val TRACKED_WATCHED_REPOS_JSON = stringPreferencesKey("tracked_watched_repos_json")
        val ZEN_MODE_ENABLED = booleanPreferencesKey("zen_mode_enabled")
        val ZEN_HIDE_SOCIAL_METRICS = booleanPreferencesKey("zen_mode_hide_social_metrics")
        val ZEN_MINIMALIST_UI = booleanPreferencesKey("zen_mode_minimalist_ui")
        val ZEN_IMMERSIVE_READING = booleanPreferencesKey("zen_mode_immersive_reading")
        val ZEN_FOCUS_FILTERING = booleanPreferencesKey("zen_mode_focus_filtering")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val INBOX_NOTIFICATION_PROMPT_DISMISSED =
            booleanPreferencesKey("inbox_notification_prompt_dismissed")
        val INBOX_LAST_SELECTED_FILTER =
            stringPreferencesKey("inbox_last_selected_filter")
        const val WIDGET_TRACKED_CACHE_PREFIX = "widget_tracked_cache_"
        const val WIDGET_SPOTLIGHT_CACHE_PREFIX = "widget_spotlight_cache_"

        fun widgetRepoKey(widgetId: Int) = stringPreferencesKey("widget_repo_$widgetId")

        fun widgetSpotlightCacheKey(widgetId: Int) = stringPreferencesKey("$WIDGET_SPOTLIGHT_CACHE_PREFIX$widgetId")

        fun widgetTrackedFilterKey(widgetId: Int) = stringPreferencesKey("widget_tracked_filter_$widgetId")

        fun widgetTrackedKindKey(widgetId: Int) = stringPreferencesKey("widget_tracked_kind_$widgetId")

        fun widgetTrackedReposKey(widgetId: Int) = stringPreferencesKey("widget_tracked_repos_$widgetId")

        fun widgetTrackedCacheKey(widgetId: Int) = stringPreferencesKey("$WIDGET_TRACKED_CACHE_PREFIX$widgetId")
    }

    override val themeMode: Flow<ThemeMode> =
        dataStore.data
            .map { prefs ->
                val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
                runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.SYSTEM)
            }.distinctUntilChanged()

    val codeTheme: Flow<CodeTheme> =
        dataStore.data
            .map { prefs ->
                val raw = prefs[Keys.CODE_THEME] ?: CodeTheme.VITESSE.name
                runCatching { CodeTheme.valueOf(raw) }.getOrDefault(CodeTheme.VITESSE)
            }.distinctUntilChanged()

    override fun observeCodeTheme(): Flow<CodeTheme> = codeTheme

    val dynamicColor: Flow<Boolean> =
        dataStore.data
            .map { prefs ->
                prefs[Keys.DYNAMIC_COLOR] ?: false
            }.distinctUntilChanged()

    override fun observeDynamicColor(): Flow<Boolean> = dynamicColor

    override fun observeFollowingFeedPreferences(): Flow<FollowingFeedPreferences> =
        dataStore.data
            .map { prefs ->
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

    override fun observePinnedRepoIds(): Flow<List<String>> =
        dataStore.data
            .map { prefs ->
                val raw = prefs[Keys.PINNED_REPO_IDS].orEmpty()
                if (raw.isBlank()) {
                    emptyList()
                } else {
                    raw
                        .lineSequence()
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                        .toList()
                }
            }.distinctUntilChanged()

    override suspend fun setPinnedRepoIds(ids: List<String>) {
        val normalized =
            ids
                .asSequence()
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

    override fun observeTrackedFilter(): Flow<com.lithub.android.core.model.TrackedFilter> =
        dataStore.data
            .map { prefs ->
                com.lithub.android.core.model.TrackedFilter
                    .fromStorageKey(prefs[Keys.TRACKED_FILTER])
            }.distinctUntilChanged()

    override suspend fun setTrackedFilter(filter: com.lithub.android.core.model.TrackedFilter) {
        dataStore.edit { store ->
            store[Keys.TRACKED_FILTER] = filter.storageKey
        }
    }

    override fun observeTrackedKind(): Flow<com.lithub.android.core.model.TrackedItemKind> =
        dataStore.data
            .map { prefs ->
                com.lithub.android.core.model.TrackedItemKind
                    .fromStorageKey(prefs[Keys.TRACKED_KIND])
            }.distinctUntilChanged()

    override suspend fun setTrackedKind(kind: com.lithub.android.core.model.TrackedItemKind) {
        dataStore.edit { store ->
            store[Keys.TRACKED_KIND] = kind.storageKey
        }
    }

    override fun observeManualTrackedItems(): Flow<List<com.lithub.android.core.model.TrackedItemKey>> =
        dataStore.data
            .map { prefs -> prefs[Keys.MANUAL_TRACKED_ITEMS_JSON] }
            .distinctUntilChanged()
            .map { raw ->
                if (raw.isNullOrBlank()) {
                    emptyList()
                } else {
                    decodeObservers.onDecodeManualTrackedItems()
                    runCatching {
                        trackedItemsJson.decodeFromString<List<com.lithub.android.core.model.TrackedItemKey>>(raw)
                    }.getOrDefault(emptyList())
                }
            }.distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    override suspend fun setManualTrackedItems(items: List<com.lithub.android.core.model.TrackedItemKey>) {
        val deduped = items.distinctBy { it.stableKey }
        dataStore.edit { store ->
            if (deduped.isEmpty()) {
                store.remove(Keys.MANUAL_TRACKED_ITEMS_JSON)
            } else {
                store[Keys.MANUAL_TRACKED_ITEMS_JSON] = trackedItemsJson.encodeToString(deduped)
            }
        }
    }

    private fun effectiveAccountKey(explicit: String?): String =
        explicit?.trim()?.takeIf { it.isNotBlank() }
            ?: _activeAccountKey.value?.trim()?.takeIf { it.isNotBlank() }
            ?: "default"

    override suspend fun getMaintainedReposCache(accountKey: String): MaintainedReposCacheEntry? {
        val targetAccountKey = effectiveAccountKey(accountKey)
        val raw = dataStore.data.first()[Keys.MAINTAINED_REPOS_CACHE_JSON].orEmpty()
        return CacheEnvelopeCodecs.decodeMaintainedRepos(raw, targetAccountKey)
    }

    override suspend fun saveMaintainedReposCache(
        accountKey: String,
        repos: List<com.lithub.android.core.model.RepoSummary>,
        updatedAtEpochMs: Long,
    ) {
        val targetAccountKey = effectiveAccountKey(accountKey)
        val encoded =
            CacheEnvelopeCodecs.encodeMaintainedRepos(
                MaintainedReposCacheEntry(
                    accountKey = targetAccountKey,
                    updatedAtEpochMs = updatedAtEpochMs,
                    repos = repos,
                ),
            )
        dataStore.edit { store ->
            store[Keys.MAINTAINED_REPOS_CACHE_JSON] = encoded
        }
    }

    override fun observeCachedTrackedItems(): Flow<List<com.lithub.android.core.model.TrackedItemSummary>> =
        dataStore.data
            .map { prefs -> effectiveAccountKey(null) to prefs[Keys.CACHED_TRACKED_ITEMS_JSON] }
            .distinctUntilChanged()
            .map { (targetAccount, raw) ->
                decodeObservers.onDecodeTrackedItemsMap()
                val entries = CacheEnvelopeCodecs.decodeTrackedItemsMap(raw)
                entries.values
                    .filter { it.accountKey.equals(targetAccount, ignoreCase = true) }
                    .maxByOrNull { it.updatedAtEpochMs }
                    ?.items
                    .orEmpty()
            }.distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    override fun observeCachedTrackedItems(
        filter: com.lithub.android.core.model.TrackedFilter,
        kind: com.lithub.android.core.model.TrackedItemKind,
        watchedRepos: List<String>,
        perPage: Int,
        accountKey: String?,
    ): Flow<List<com.lithub.android.core.model.TrackedItemSummary>> =
        observeCachedTrackedItemsEntry(
            filter = filter,
            kind = kind,
            watchedRepos = watchedRepos,
            perPage = perPage,
            accountKey = accountKey,
        ).map { it?.items.orEmpty() }
            .distinctUntilChanged()

    override fun observeCachedTrackedItemsEntry(
        filter: com.lithub.android.core.model.TrackedFilter,
        kind: com.lithub.android.core.model.TrackedItemKind,
        watchedRepos: List<String>,
        perPage: Int,
        accountKey: String?,
    ): Flow<TrackedItemsCacheEntry?> =
        dataStore.data
            .map { prefs -> effectiveAccountKey(accountKey) to prefs[Keys.CACHED_TRACKED_ITEMS_JSON] }
            .distinctUntilChanged()
            .map { (targetAccount, raw) ->
                val key =
                    CacheKeyBuilders.trackedItemsKey(
                        accountKey = targetAccount,
                        filter = filter,
                        kind = kind,
                        watchedRepos = watchedRepos,
                        perPage = perPage,
                    )
                decodeObservers.onDecodeTrackedItemsMap()
                val entries = CacheEnvelopeCodecs.decodeTrackedItemsMap(raw)
                entries[key]?.takeIf { it.accountKey.equals(targetAccount, ignoreCase = true) }
            }.distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    override suspend fun getCachedTrackedItems(
        filter: com.lithub.android.core.model.TrackedFilter,
        kind: com.lithub.android.core.model.TrackedItemKind,
        watchedRepos: List<String>,
        perPage: Int,
        accountKey: String?,
    ): TrackedItemsCacheEntry? {
        val targetAccount = effectiveAccountKey(accountKey)
        val key =
            CacheKeyBuilders.trackedItemsKey(
                accountKey = targetAccount,
                filter = filter,
                kind = kind,
                watchedRepos = watchedRepos,
                perPage = perPage,
            )
        val entries = CacheEnvelopeCodecs.decodeTrackedItemsMap(dataStore.data.first()[Keys.CACHED_TRACKED_ITEMS_JSON])
        return entries[key]?.takeIf { it.accountKey.equals(targetAccount, ignoreCase = true) }
    }

    override suspend fun saveCachedTrackedItems(items: List<com.lithub.android.core.model.TrackedItemSummary>) {
        val prefs = dataStore.data.first()
        val filter =
            com.lithub.android.core.model.TrackedFilter
                .fromStorageKey(prefs[Keys.TRACKED_FILTER])
        val kind =
            com.lithub.android.core.model.TrackedItemKind
                .fromStorageKey(prefs[Keys.TRACKED_KIND])
        val watchedRepos =
            if (filter == com.lithub.android.core.model.TrackedFilter.MAINTAINED) {
                decodeWatchedRepos(prefs[Keys.TRACKED_WATCHED_REPOS_JSON])
            } else {
                emptyList()
            }
        saveCachedTrackedItems(
            filter = filter,
            kind = kind,
            watchedRepos = watchedRepos,
            perPage = 20,
            items = items,
            accountKey = null,
        )
    }

    override suspend fun saveCachedTrackedItems(
        filter: com.lithub.android.core.model.TrackedFilter,
        kind: com.lithub.android.core.model.TrackedItemKind,
        watchedRepos: List<String>,
        perPage: Int,
        items: List<com.lithub.android.core.model.TrackedItemSummary>,
        accountKey: String?,
        updatedAtEpochMs: Long,
    ) {
        val targetAccount = effectiveAccountKey(accountKey)
        val normalizedWatched =
            if (filter == com.lithub.android.core.model.TrackedFilter.MAINTAINED) {
                CacheKeyBuilders.normalizeWatchedRepos(watchedRepos)
            } else {
                emptyList()
            }
        val key =
            CacheKeyBuilders.trackedItemsKey(
                accountKey = targetAccount,
                filter = filter,
                kind = kind,
                watchedRepos = normalizedWatched,
                perPage = perPage,
            )
        val watchedReposKey =
            if (filter == com.lithub.android.core.model.TrackedFilter.MAINTAINED) {
                CacheKeyBuilders.watchedReposHash(normalizedWatched)
            } else {
                "none"
            }
        val entry =
            TrackedItemsCacheEntry(
                accountKey = targetAccount,
                filter = filter,
                kind = kind,
                watchedReposKey = watchedReposKey,
                perPage = perPage.coerceIn(1, 50),
                updatedAtEpochMs = updatedAtEpochMs,
                items = items,
            )
        dataStore.edit { store ->
            val current =
                CacheEnvelopeCodecs
                    .decodeTrackedItemsMap(store[Keys.CACHED_TRACKED_ITEMS_JSON])
                    .toMutableMap()
            current[key] = entry
            val bounded =
                if (current.size > TrackedItemsCacheEntry.MAX_PERSISTED_ENTRIES) {
                    current.entries
                        .sortedByDescending { it.value.updatedAtEpochMs }
                        .take(TrackedItemsCacheEntry.MAX_PERSISTED_ENTRIES)
                        .associate { it.key to it.value }
                } else {
                    current
                }
            store[Keys.CACHED_TRACKED_ITEMS_JSON] = CacheEnvelopeCodecs.encodeTrackedItemsMap(bounded)
        }
    }

    private fun normalizeWatchedRepos(repos: List<String>): List<String> =
        repos
            .asSequence()
            .map { it.trim() }
            .filter { entry ->
                val slash = entry.indexOf('/')
                slash > 0 &&
                    slash < entry.lastIndex &&
                    entry.indexOf('/', slash + 1) == -1 &&
                    entry.none(Char::isWhitespace)
            }.distinctBy { it.lowercase() }
            .toList()

    private fun decodeWatchedRepos(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            normalizeWatchedRepos(trackedItemsJson.decodeFromString<List<String>>(raw))
        }.getOrDefault(emptyList())
    }

    override val trackedWatchedReposFlow: Flow<List<String>> =
        dataStore.data
            .map { prefs -> prefs[Keys.TRACKED_WATCHED_REPOS_JSON] }
            .distinctUntilChanged()
            .map { raw ->
                decodeObservers.onDecodeWatchedRepos()
                decodeWatchedRepos(raw)
            }.distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    override suspend fun getTrackedWatchedRepos(): List<String> = trackedWatchedReposFlow.first()

    override suspend fun saveTrackedWatchedRepos(repos: List<String>) {
        val normalized = normalizeWatchedRepos(repos)
        dataStore.edit { store ->
            if (normalized.isEmpty()) {
                store.remove(Keys.TRACKED_WATCHED_REPOS_JSON)
            } else {
                store[Keys.TRACKED_WATCHED_REPOS_JSON] = trackedItemsJson.encodeToString(normalized)
            }
        }
    }

    override suspend fun getWidgetTrackedFilter(widgetId: Int): com.lithub.android.core.model.TrackedFilter? {
        val raw = dataStore.data.first()[Keys.widgetTrackedFilterKey(widgetId)]
        return if (raw.isNullOrBlank()) {
            null
        } else {
            com.lithub.android.core.model.TrackedFilter
                .fromStorageKey(raw)
        }
    }

    override suspend fun setWidgetTrackedFilter(
        widgetId: Int,
        filter: com.lithub.android.core.model.TrackedFilter?,
    ) {
        dataStore.edit { prefs ->
            val key = Keys.widgetTrackedFilterKey(widgetId)
            if (filter == null) {
                prefs.remove(key)
            } else {
                prefs[key] = filter.storageKey
            }
        }
    }

    override suspend fun getWidgetTrackedKind(widgetId: Int): com.lithub.android.core.model.TrackedItemKind? {
        val raw = dataStore.data.first()[Keys.widgetTrackedKindKey(widgetId)]
        return if (raw.isNullOrBlank()) {
            null
        } else {
            com.lithub.android.core.model.TrackedItemKind
                .fromStorageKey(raw)
        }
    }

    override suspend fun setWidgetTrackedKind(
        widgetId: Int,
        kind: com.lithub.android.core.model.TrackedItemKind?,
    ) {
        dataStore.edit { prefs ->
            val key = Keys.widgetTrackedKindKey(widgetId)
            if (kind == null) {
                prefs.remove(key)
            } else {
                prefs[key] = kind.storageKey
            }
        }
    }

    override suspend fun getWidgetTrackedRepos(appWidgetId: Int): List<String>? {
        val raw = dataStore.data.first()[Keys.widgetTrackedReposKey(appWidgetId)]
        if (raw.isNullOrBlank()) return null
        return decodeWatchedRepos(raw).takeIf { it.isNotEmpty() }
    }

    override suspend fun saveWidgetTrackedRepos(
        appWidgetId: Int,
        repos: List<String>?,
    ) {
        val normalized = repos?.let(::normalizeWatchedRepos).orEmpty()
        dataStore.edit { prefs ->
            val key = Keys.widgetTrackedReposKey(appWidgetId)
            if (normalized.isEmpty()) {
                prefs.remove(key)
            } else {
                prefs[key] = trackedItemsJson.encodeToString(normalized)
            }
        }
    }

    override suspend fun getWidgetTrackedCache(
        appWidgetId: Int,
    ): List<com.lithub.android.core.model.TrackedItemSummary> =
        getWidgetTrackedCache(appWidgetId, effectiveAccountKey(null))?.items.orEmpty()

    override suspend fun getWidgetTrackedCache(
        appWidgetId: Int,
        accountKey: String,
    ): WidgetTrackedCacheEntry? {
        val targetAccount = effectiveAccountKey(accountKey)
        val raw = dataStore.data.first()[Keys.widgetTrackedCacheKey(appWidgetId)].orEmpty()
        return CacheEnvelopeCodecs.decodeWidgetTracked(raw, targetAccount)
    }

    override suspend fun saveWidgetTrackedCache(
        appWidgetId: Int,
        items: List<com.lithub.android.core.model.TrackedItemSummary>,
    ) {
        saveWidgetTrackedCache(appWidgetId, effectiveAccountKey(null), items)
    }

    override suspend fun saveWidgetTrackedCache(
        appWidgetId: Int,
        accountKey: String,
        items: List<com.lithub.android.core.model.TrackedItemSummary>,
        updatedAtEpochMs: Long,
    ) {
        val targetAccount = effectiveAccountKey(accountKey)
        dataStore.edit { prefs ->
            val key = Keys.widgetTrackedCacheKey(appWidgetId)
            if (items.isEmpty()) {
                prefs.remove(key)
            } else {
                prefs[key] =
                    CacheEnvelopeCodecs.encodeWidgetTracked(
                        WidgetTrackedCacheEntry(
                            accountKey = targetAccount,
                            updatedAtEpochMs = updatedAtEpochMs,
                            items = items,
                        ),
                    )
            }
        }
    }

    override suspend fun clearWidgetTrackedConfig(appWidgetId: Int) {
        dataStore.edit { prefs ->
            prefs.remove(Keys.widgetTrackedFilterKey(appWidgetId))
            prefs.remove(Keys.widgetTrackedKindKey(appWidgetId))
            prefs.remove(Keys.widgetTrackedReposKey(appWidgetId))
            prefs.remove(Keys.widgetTrackedCacheKey(appWidgetId))
        }
    }

    override suspend fun savePendingTrackedWidgetPreset(
        filter: com.lithub.android.core.model.TrackedFilter,
        kind: com.lithub.android.core.model.TrackedItemKind,
        createdAtEpochMs: Long,
    ) {
        val effectiveKind =
            if (filter == com.lithub.android.core.model.TrackedFilter.REVIEW_REQUESTED) {
                com.lithub.android.core.model.TrackedItemKind.PR
            } else {
                kind
            }
        dataStore.edit { prefs ->
            prefs[Keys.WIDGET_PENDING_TRACKED_FILTER] = filter.storageKey
            prefs[Keys.WIDGET_PENDING_TRACKED_KIND] = effectiveKind.storageKey
            prefs[Keys.WIDGET_PENDING_TRACKED_CREATED_AT_MS] = createdAtEpochMs
        }
    }

    override suspend fun consumePendingTrackedWidgetPreset(
        ttlMs: Long,
        nowMs: Long,
    ): PendingTrackedWidgetPreset? {
        var result: PendingTrackedWidgetPreset? = null
        dataStore.edit { prefs ->
            val rawFilter = prefs[Keys.WIDGET_PENDING_TRACKED_FILTER]
            val rawKind = prefs[Keys.WIDGET_PENDING_TRACKED_KIND]
            val createdAt = prefs[Keys.WIDGET_PENDING_TRACKED_CREATED_AT_MS] ?: 0L
            prefs.remove(Keys.WIDGET_PENDING_TRACKED_FILTER)
            prefs.remove(Keys.WIDGET_PENDING_TRACKED_KIND)
            prefs.remove(Keys.WIDGET_PENDING_TRACKED_CREATED_AT_MS)
            if (!rawFilter.isNullOrBlank() && !rawKind.isNullOrBlank() && createdAt > 0L) {
                val filter =
                    com.lithub.android.core.model.TrackedFilter
                        .fromStorageKey(rawFilter)
                val kind =
                    if (filter == com.lithub.android.core.model.TrackedFilter.REVIEW_REQUESTED) {
                        com.lithub.android.core.model.TrackedItemKind.PR
                    } else {
                        com.lithub.android.core.model.TrackedItemKind
                            .fromStorageKey(rawKind)
                    }
                val candidate =
                    PendingTrackedWidgetPreset(
                        filter = filter,
                        kind = kind,
                        createdAtEpochMs = createdAt,
                    )
                if (candidate.isFresh(ttlMs = ttlMs, nowMs = nowMs)) {
                    result = candidate
                }
            }
        }
        return result
    }

    override suspend fun clearPendingTrackedWidgetPreset() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.WIDGET_PENDING_TRACKED_FILTER)
            prefs.remove(Keys.WIDGET_PENDING_TRACKED_KIND)
            prefs.remove(Keys.WIDGET_PENDING_TRACKED_CREATED_AT_MS)
        }
    }

    val zenModeConfig: Flow<ZenModeConfig> =
        dataStore.data
            .map { prefs ->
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

    override val oauthClientIdFlow: Flow<String?> =
        dataStore.data
            .map { prefs ->
                prefs[Keys.OAUTH_CLIENT_ID]?.takeIf { it.isNotBlank() }
            }.distinctUntilChanged()

    override val cachedUserFlow: Flow<GitHubUser?> =
        dataStore.data
            .map { prefs ->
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

    suspend fun saveCachedContributionCalendar(
        login: String,
        calendar: ContributionCalendar,
    ) {
        val normalized = login.trim()
        if (normalized.isEmpty()) return
        val accountKey =
            _activeAccountKey.value?.takeIf { it.isNotBlank() }
                ?: StoredAccount.buildAccountKey(cachedHost, normalized)
        saveCachedContributionCalendarEntry(accountKey, calendar)
    }

    override suspend fun getCachedContributionCalendarEntry(accountKey: String): ContributionCalendarCacheEntry? {
        val normalized = accountKey.trim()
        if (normalized.isEmpty()) return null
        return ContributionCalendarCacheCodec.decodeEntry(
            dataStore.data.first()[Keys.WIDGET_CONTRIBUTION_CACHE],
            normalized,
        )
    }

    override suspend fun saveCachedContributionCalendarEntry(
        accountKey: String,
        calendar: ContributionCalendar,
        updatedAtEpochMs: Long,
    ) {
        val normalized = accountKey.trim()
        if (normalized.isEmpty()) return
        val encoded = ContributionCalendarCacheCodec.encodeEntry(normalized, calendar, updatedAtEpochMs)
        dataStore.edit { prefs ->
            prefs[Keys.WIDGET_CONTRIBUTION_CACHE] = encoded
        }
    }

    val spotlightRepoIndex: Flow<Int> =
        dataStore.data
            .map { prefs ->
                prefs[Keys.WIDGET_SPOTLIGHT_REPO_INDEX] ?: 0
            }.distinctUntilChanged()

    suspend fun setSpotlightRepoIndex(index: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.WIDGET_SPOTLIGHT_REPO_INDEX] = index.coerceAtLeast(0)
        }
    }

    override val backgroundSyncEnabled: Flow<Boolean> =
        dataStore.data
            .map { prefs ->
                prefs[Keys.BACKGROUND_SYNC_ENABLED] ?: true
            }.distinctUntilChanged()

    override val backgroundSyncIntervalMinutes: Flow<Int> =
        dataStore.data
            .map { prefs ->
                (prefs[Keys.BACKGROUND_SYNC_INTERVAL_MINUTES] ?: 30).coerceAtLeast(15)
            }.distinctUntilChanged()

    override val lastNotifiedTimestampMs: Flow<Long> =
        dataStore.data
            .map { prefs ->
                (prefs[Keys.LAST_NOTIFIED_TIMESTAMP_MS] ?: 0L).coerceAtLeast(0L)
            }.distinctUntilChanged()

    override val onboardingCompleted: Flow<Boolean> =
        dataStore.data
            .map { prefs ->
                prefs[Keys.ONBOARDING_COMPLETED] ?: false
            }.distinctUntilChanged()

    override suspend fun getOnboardingCompleted(): Boolean = onboardingCompleted.first()

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    override val inboxNotificationPromptDismissed: Flow<Boolean> =
        dataStore.data
            .map { prefs ->
                prefs[Keys.INBOX_NOTIFICATION_PROMPT_DISMISSED] ?: false
            }.distinctUntilChanged()

    override suspend fun getInboxNotificationPromptDismissed(): Boolean = inboxNotificationPromptDismissed.first()

    override suspend fun setInboxNotificationPromptDismissed(dismissed: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.INBOX_NOTIFICATION_PROMPT_DISMISSED] = dismissed
        }
    }

    override val inboxLastSelectedFilter: Flow<String?> =
        dataStore.data
            .map { prefs ->
                prefs[Keys.INBOX_LAST_SELECTED_FILTER]?.trim()?.takeIf(String::isNotBlank)
            }.distinctUntilChanged()

    override suspend fun getInboxLastSelectedFilter(): String? = inboxLastSelectedFilter.first()

    override suspend fun setInboxLastSelectedFilter(selection: String?) {
        val clean = selection?.trim()?.takeIf(String::isNotBlank)
        dataStore.edit { prefs ->
            if (clean == null) {
                prefs.remove(Keys.INBOX_LAST_SELECTED_FILTER)
            } else {
                prefs[Keys.INBOX_LAST_SELECTED_FILTER] = clean
            }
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

    val workingHoursConfig: Flow<WorkingHoursConfig> =
        dataStore.data
            .map { prefs ->
                extractWorkingHoursConfig(prefs)
            }.distinctUntilChanged()

    override fun observeWorkingHoursConfig(): Flow<WorkingHoursConfig> = workingHoursConfig

    override suspend fun getWorkingHoursConfig(): WorkingHoursConfig = workingHoursConfig.first()

    override suspend fun setWorkingHoursConfig(config: WorkingHoursConfig) {
        val normalized = config.normalized()
        dataStore.edit { prefs ->
            prefs[Keys.WORKING_HOURS_ENABLED] = normalized.enabled
            prefs[Keys.WORKING_HOURS_ACTIVE_DAYS] = normalized.activeDays.map { it.name }.toSet()
            prefs[Keys.WORKING_HOURS_START_MINUTE] = normalized.startMinuteOfDay
            prefs[Keys.WORKING_HOURS_END_MINUTE] = normalized.endMinuteOfDay
            prefs[Keys.WORKING_HOURS_DEFERRED_DIGEST] = normalized.deferredDigestEnabled
            prefs[Keys.WORKING_HOURS_SECURITY_BYPASS] = normalized.securityAlertsBypassWorkingHours
        }
    }

    val alertReasons: Flow<Set<NotificationReason>> =
        dataStore.data
            .map { prefs ->
                extractAlertReasons(prefs)
            }.distinctUntilChanged()

    override fun observeAlertReasons(): Flow<Set<NotificationReason>> = alertReasons

    override suspend fun getAlertReasons(): Set<NotificationReason> = alertReasons.first()

    override suspend fun setAlertReasons(reasons: Set<NotificationReason>) {
        dataStore.edit { prefs ->
            prefs[Keys.NOTIFICATION_ALERT_REASONS] = reasons.map { it.name }.toSet()
        }
    }

    private fun extractWorkingHoursConfig(prefs: Preferences): WorkingHoursConfig {
        val rawDays = prefs[Keys.WORKING_HOURS_ACTIVE_DAYS]
        val activeDays =
            if (rawDays == null) {
                WorkingHoursConfig.DEFAULT_ACTIVE_DAYS
            } else {
                rawDays
                    .mapNotNull { token ->
                        runCatching { DayOfWeek.valueOf(token.trim().uppercase()) }.getOrNull()
                    }.toSet()
            }
        return WorkingHoursConfig(
            enabled = prefs[Keys.WORKING_HOURS_ENABLED] ?: false,
            activeDays = activeDays,
            startMinuteOfDay =
                (prefs[Keys.WORKING_HOURS_START_MINUTE] ?: WorkingHoursConfig.DEFAULT_START_MINUTE)
                    .coerceIn(0, WorkingHoursConfig.MAX_MINUTE_OF_DAY),
            endMinuteOfDay =
                (prefs[Keys.WORKING_HOURS_END_MINUTE] ?: WorkingHoursConfig.DEFAULT_END_MINUTE)
                    .coerceIn(0, WorkingHoursConfig.MAX_MINUTE_OF_DAY),
            deferredDigestEnabled = prefs[Keys.WORKING_HOURS_DEFERRED_DIGEST] ?: true,
            securityAlertsBypassWorkingHours = prefs[Keys.WORKING_HOURS_SECURITY_BYPASS] ?: false,
        )
    }

    private fun extractAlertReasons(prefs: Preferences): Set<NotificationReason> {
        val rawReasons =
            prefs[Keys.NOTIFICATION_ALERT_REASONS]
                ?: return WorkingHoursConfig.DEFAULT_ALERT_REASONS
        return rawReasons
            .mapNotNull { token ->
                runCatching { NotificationReason.valueOf(token.trim().uppercase()) }.getOrNull()
            }.toSet()
    }

    override val biometricLockEnabled: Flow<Boolean> =
        dataStore.data
            .map { prefs ->
                prefs[Keys.BIOMETRIC_LOCK_ENABLED] ?: false
            }.distinctUntilChanged()

    override val biometricLockTimeoutSeconds: Flow<Int> =
        dataStore.data
            .map { prefs ->
                (prefs[Keys.BIOMETRIC_LOCK_TIMEOUT_SECONDS] ?: 60).coerceAtLeast(0)
            }.distinctUntilChanged()

    override val privacyScreenEnabled: Flow<Boolean> =
        dataStore.data
            .map { prefs ->
                prefs[Keys.PRIVACY_SCREEN_ENABLED] ?: false
            }.distinctUntilChanged()

    override val codeFontSizeSp: Flow<Int> =
        dataStore.data
            .map { prefs ->
                RootThemeSnapshot.clampCodeFontSizeSp(
                    prefs[Keys.CODE_FONT_SIZE_SP] ?: RootThemeSnapshot.DEFAULT_CODE_FONT_SIZE_SP,
                )
            }.distinctUntilChanged()

    override val codeWordWrapDefault: Flow<Boolean> =
        dataStore.data
            .map { prefs ->
                prefs[Keys.CODE_WORD_WRAP_DEFAULT] ?: false
            }.distinctUntilChanged()

    override val appLanguageTag: Flow<String> =
        dataStore.data
            .map { prefs ->
                prefs[Keys.APP_LANGUAGE_TAG].orEmpty()
            }.distinctUntilChanged()

    override val dohEnabled: Flow<Boolean> =
        dataStore.data
            .map { prefs ->
                val enabled = prefs[Keys.DOH_ENABLED] ?: NetworkAccelerationConfigProvider.DEFAULT_DOH_ENABLED
                cachedDohEnabled = enabled
                enabled
            }.distinctUntilChanged()

    override val sniDisguiseEnabled: Flow<Boolean> =
        dataStore.data
            .map { prefs ->
                val enabled =
                    prefs[Keys.SNI_DISGUISE_ENABLED] ?: NetworkAccelerationConfigProvider.DEFAULT_SNI_DISGUISE_ENABLED
                cachedSniDisguiseEnabled = enabled
                enabled
            }.distinctUntilChanged()

    override val dnsOnlyMode: Flow<Boolean> =
        dataStore.data
            .map { prefs ->
                val enabled = prefs[Keys.DNS_ONLY_MODE] ?: NetworkAccelerationConfigProvider.DEFAULT_DNS_ONLY_MODE
                cachedDnsOnlyMode = enabled
                enabled
            }.distinctUntilChanged()

    override val dnsAutoRefreshEnabled: Flow<Boolean> =
        dataStore.data
            .map { prefs ->
                prefs[Keys.DNS_AUTO_REFRESH_ENABLED] ?: true
            }.distinctUntilChanged()

    override val dnsAutoRefreshIntervalMinutes: Flow<Int> =
        dataStore.data
            .map { prefs ->
                (
                    prefs[Keys.DNS_AUTO_REFRESH_INTERVAL_MINUTES]
                        ?: com.lithub.android.core.model.DnsOptimizationSnapshot.DEFAULT_AUTO_REFRESH_INTERVAL_MINUTES
                ).coerceAtLeast(com.lithub.android.core.model.DnsOptimizationSnapshot.MIN_AUTO_REFRESH_INTERVAL_MINUTES)
            }.distinctUntilChanged()

    val pureBlackDarkMode: Flow<Boolean> =
        dataStore.data
            .map { prefs ->
                prefs[Keys.PURE_BLACK_DARK_MODE] ?: false
            }.distinctUntilChanged()

    val hideStatusBar: Flow<Boolean> =
        dataStore.data
            .map { prefs ->
                prefs[Keys.HIDE_STATUS_BAR] ?: false
            }.distinctUntilChanged()

    val svgDarkModeAdaptation: Flow<String> =
        dataStore.data
            .map { prefs ->
                normalizeSvgAdaptationMode(prefs[Keys.SVG_DARK_MODE_ADAPTATION])
            }.distinctUntilChanged()

    val hapticFeedbackEnabled: Flow<Boolean> =
        dataStore.data
            .map { prefs ->
                prefs[Keys.HAPTIC_FEEDBACK_ENABLED] ?: true
            }.distinctUntilChanged()

    val openLinksInCustomTabs: Flow<Boolean> =
        dataStore.data
            .map { prefs ->
                prefs[Keys.OPEN_LINKS_IN_CUSTOM_TABS] ?: true
            }.distinctUntilChanged()

    val reducedMotionEnabled: Flow<Boolean> =
        dataStore.data
            .map { prefs ->
                prefs[Keys.REDUCED_MOTION_ENABLED] ?: false
            }.distinctUntilChanged()

    val themeContrast: Flow<String> =
        dataStore.data
            .map { prefs ->
                normalizeThemeContrast(prefs[Keys.THEME_CONTRAST])
            }.distinctUntilChanged()

    val defaultStartTab: Flow<String> =
        dataStore.data
            .map { prefs ->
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
            prefs[Keys.CODE_FONT_SIZE_SP] = RootThemeSnapshot.clampCodeFontSizeSp(sizeSp)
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
        val clamped =
            minutes.coerceAtLeast(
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
        (
            dataStore.data.first()[Keys.DNS_AUTO_REFRESH_INTERVAL_MINUTES]
                ?: com.lithub.android.core.model.DnsOptimizationSnapshot.DEFAULT_AUTO_REFRESH_INTERVAL_MINUTES
        ).coerceAtLeast(com.lithub.android.core.model.DnsOptimizationSnapshot.MIN_AUTO_REFRESH_INTERVAL_MINUTES)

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

    suspend fun setHideStatusBar(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.HIDE_STATUS_BAR] = enabled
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

    override suspend fun setWidgetRepo(
        widgetId: Int,
        repoFullName: String?,
    ) {
        val trimmed = repoFullName?.trim()
        dataStore.edit { prefs ->
            val key = Keys.widgetRepoKey(widgetId)
            if (trimmed.isNullOrEmpty()) {
                prefs.remove(key)
                prefs.remove(Keys.widgetSpotlightCacheKey(widgetId))
            } else {
                val previous = prefs[key]
                prefs[key] = trimmed
                if (!previous.isNullOrBlank() && !previous.equals(trimmed, ignoreCase = true)) {
                    prefs.remove(Keys.widgetSpotlightCacheKey(widgetId))
                }
            }
        }
    }

    override suspend fun clearWidgetRepo(appWidgetId: Int) {
        dataStore.edit { prefs ->
            prefs.remove(Keys.widgetRepoKey(appWidgetId))
            prefs.remove(Keys.widgetSpotlightCacheKey(appWidgetId))
        }
    }

    override suspend fun getWidgetSpotlightCache(
        appWidgetId: Int,
        accountKey: String,
    ): WidgetSpotlightCacheEntry? {
        val targetAccount = effectiveAccountKey(accountKey)
        val raw = dataStore.data.first()[Keys.widgetSpotlightCacheKey(appWidgetId)].orEmpty()
        return CacheEnvelopeCodecs.decodeWidgetSpotlight(raw, targetAccount)
    }

    override suspend fun saveWidgetSpotlightCache(
        appWidgetId: Int,
        accountKey: String,
        repo: com.lithub.android.core.model.RepoSummary,
        updatedAtEpochMs: Long,
    ) {
        val targetAccount = effectiveAccountKey(accountKey)
        dataStore.edit { prefs ->
            prefs[Keys.widgetSpotlightCacheKey(appWidgetId)] =
                CacheEnvelopeCodecs.encodeWidgetSpotlight(
                    WidgetSpotlightCacheEntry(
                        accountKey = targetAccount,
                        updatedAtEpochMs = updatedAtEpochMs,
                        repo = repo.copy(readmePreview = ""),
                    ),
                )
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

    override suspend fun getRepoNodeIdsCacheJson(): String? = dataStore.data.first()[Keys.REPO_NODE_IDS_CACHE_JSON]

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

    override suspend fun clearTransientDataStoreCaches() {
        dataStore.edit { prefs ->
            prefs.removeTransientCaches()
        }
    }

    private fun MutablePreferences.removeTransientCaches() {
        remove(Keys.CACHED_TRACKED_ITEMS_JSON)
        remove(Keys.MAINTAINED_REPOS_CACHE_JSON)
        remove(Keys.WIDGET_CONTRIBUTION_CACHE)
        remove(Keys.WIDGET_SPOTLIGHT_REPO_INDEX)
        remove(Keys.VIEWER_STAR_LISTS_CACHE_JSON)
        remove(Keys.REPO_NODE_IDS_CACHE_JSON)
        remove(Keys.INBOX_LAST_SELECTED_FILTER)
        val dynamicKeys =
            asMap().keys.filter { key ->
                key.name.startsWith(Keys.WIDGET_TRACKED_CACHE_PREFIX) ||
                    key.name.startsWith(Keys.WIDGET_SPOTLIGHT_CACHE_PREFIX)
            }
        dynamicKeys.forEach { remove(it) }
    }

    override suspend fun setActiveEndpoint(
        host: String,
        apiBaseUrl: String,
        webBaseUrl: String,
    ) {
        val normalizedHost = host.trim().ifEmpty { StoredAccount.DEFAULT_HOST }
        val normalizedApiBaseUrl = apiBaseUrl.trim().ifEmpty { StoredAccount.DEFAULT_API_BASE_URL }
        val normalizedWebBaseUrl = webBaseUrl.trim().ifEmpty { StoredAccount.DEFAULT_WEB_BASE_URL }
        withContext(ioDispatcher) {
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
        withContext(ioDispatcher) {
            tokenMutex.withLock {
                val encryptedToken =
                    normalized?.let {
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
        withContext(ioDispatcher) {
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
                val nextState =
                    if (!activeToken.isNullOrBlank()) {
                        val targetKey = StoredAccount.buildAccountKey(cachedHost, user.login)
                        val existing = _accounts.value.firstOrNull { it.accountKey == targetKey }
                        val account =
                            existing?.copy(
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

                val encryptedAccounts =
                    nextState?.let { state ->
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
    }

    override suspend fun getPendingPkceSession(): PendingPkceSession? =
        withContext(ioDispatcher) {
            val prefs = dataStore.data.first()
            val clientId = prefs[Keys.PKCE_CLIENT_ID]?.takeIf { it.isNotBlank() } ?: return@withContext null
            val encryptedVerifier =
                prefs[Keys.PKCE_CODE_VERIFIER]?.takeIf { it.isNotBlank() } ?: return@withContext null
            val verifier =
                tokenCrypto.decrypt(encryptedVerifier, PURPOSE_PKCE_VERIFIER)?.takeIf { it.isNotBlank() }
                    ?: return@withContext null
            val state = prefs[Keys.PKCE_STATE]?.takeIf { it.isNotBlank() } ?: return@withContext null
            val redirectUri = prefs[Keys.PKCE_REDIRECT_URI]?.takeIf { it.isNotBlank() } ?: return@withContext null
            val createdAt = prefs[Keys.PKCE_CREATED_AT_EPOCH_MS] ?: return@withContext null
            PendingPkceSession(
                clientId = clientId,
                codeVerifier = verifier,
                state = state,
                redirectUri = redirectUri,
                createdAtEpochMs = createdAt,
            )
        }

    override suspend fun setPendingPkceSession(session: PendingPkceSession?) {
        withContext(ioDispatcher) {
            val encryptedVerifier =
                session?.let {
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
    }

    override suspend fun clearAuthSession() {
        withContext(ioDispatcher) {
            tokenMutex.withLock {
                clearAuthSessionLocked()
            }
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
            prefs.removeTransientCaches()
            prefs.remove(Keys.MANUAL_TRACKED_ITEMS_JSON)
            prefs.remove(Keys.TRACKED_WATCHED_REPOS_JSON)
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
    val rootThemeSnapshot: Flow<RootThemeSnapshot> =
        dataStore.data
            .map { prefs ->
                extractRootThemeSnapshot(prefs).also { cachedRootThemeSnapshot = it }
            }.distinctUntilChanged()

    val profilePrefsSnapshot: Flow<ProfilePrefsSnapshot> =
        dataStore.data
            .map { prefs ->
                val doh = prefs[Keys.DOH_ENABLED] ?: NetworkAccelerationConfigProvider.DEFAULT_DOH_ENABLED
                val sni =
                    prefs[Keys.SNI_DISGUISE_ENABLED]
                        ?: NetworkAccelerationConfigProvider.DEFAULT_SNI_DISGUISE_ENABLED
                val dnsOnly =
                    prefs[Keys.DNS_ONLY_MODE]
                        ?: NetworkAccelerationConfigProvider.DEFAULT_DNS_ONLY_MODE
                val dnsAutoEnabled = prefs[Keys.DNS_AUTO_REFRESH_ENABLED] ?: true
                val dnsAutoInterval =
                    (
                        prefs[Keys.DNS_AUTO_REFRESH_INTERVAL_MINUTES]
                            ?: DnsOptimizationSnapshot.DEFAULT_AUTO_REFRESH_INTERVAL_MINUTES
                    ).coerceAtLeast(
                        DnsOptimizationSnapshot.MIN_AUTO_REFRESH_INTERVAL_MINUTES,
                    )
                cachedDohEnabled = doh
                cachedSniDisguiseEnabled = sni
                cachedDnsOnlyMode = dnsOnly
                val rootTheme = extractRootThemeSnapshot(prefs).also { cachedRootThemeSnapshot = it }
                ProfilePrefsSnapshot(
                    rootTheme = rootTheme,
                    biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK_ENABLED] ?: false,
                    biometricLockTimeoutSeconds = (prefs[Keys.BIOMETRIC_LOCK_TIMEOUT_SECONDS] ?: 60).coerceAtLeast(0),
                    privacyScreenEnabled = prefs[Keys.PRIVACY_SCREEN_ENABLED] ?: false,
                    backgroundSyncEnabled = prefs[Keys.BACKGROUND_SYNC_ENABLED] ?: true,
                    backgroundSyncIntervalMinutes =
                        (prefs[Keys.BACKGROUND_SYNC_INTERVAL_MINUTES] ?: 30).coerceAtLeast(
                            15,
                        ),
                    appLanguageTag = prefs[Keys.APP_LANGUAGE_TAG].orEmpty(),
                    codeFontSizeSp = rootTheme.codeFontSizeSp,
                    codeWordWrapDefault = rootTheme.codeWordWrapDefault,
                    dohEnabled = doh,
                    sniDisguiseEnabled = sni,
                    dnsOnlyMode = dnsOnly,
                    dnsAutoRefreshEnabled = dnsAutoEnabled,
                    dnsAutoRefreshIntervalMinutes = dnsAutoInterval,
                    workingHours = extractWorkingHoursConfig(prefs),
                    alertReasons = extractAlertReasons(prefs),
                )
            }.distinctUntilChanged()

    fun getCachedRootThemeSnapshot(): RootThemeSnapshot? = cachedRootThemeSnapshot

    override fun getCachedFastSessionSnapshot(): FastSessionSnapshot? = cachedFastSessionSnapshot

    private fun extractRootThemeSnapshot(prefs: Preferences): RootThemeSnapshot {
        val rawThemeMode = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val rawCodeTheme = prefs[Keys.CODE_THEME] ?: CodeTheme.VITESSE.name
        return RootThemeSnapshot(
            themeMode = runCatching { ThemeMode.valueOf(rawThemeMode) }.getOrDefault(ThemeMode.SYSTEM),
            codeTheme = runCatching { CodeTheme.valueOf(rawCodeTheme) }.getOrDefault(CodeTheme.VITESSE),
            codeFontSizeSp =
                RootThemeSnapshot.clampCodeFontSizeSp(
                    prefs[Keys.CODE_FONT_SIZE_SP] ?: RootThemeSnapshot.DEFAULT_CODE_FONT_SIZE_SP,
                ),
            codeWordWrapDefault = prefs[Keys.CODE_WORD_WRAP_DEFAULT] ?: false,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            pureBlackDarkMode = prefs[Keys.PURE_BLACK_DARK_MODE] ?: false,
            hideStatusBar = prefs[Keys.HIDE_STATUS_BAR] ?: false,
            themeContrast = normalizeThemeContrast(prefs[Keys.THEME_CONTRAST]),
            reducedMotionEnabled = prefs[Keys.REDUCED_MOTION_ENABLED] ?: false,
            hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK_ENABLED] ?: true,
            svgDarkModeAdaptation = normalizeSvgAdaptationMode(prefs[Keys.SVG_DARK_MODE_ADAPTATION]),
            openLinksInCustomTabs = prefs[Keys.OPEN_LINKS_IN_CUSTOM_TABS] ?: true,
            defaultStartTab = normalizeStartTab(prefs[Keys.DEFAULT_START_TAB]),
            zenMode =
                ZenModeConfig(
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
        val hasStoredCredentials =
            !prefs[Keys.ENCRYPTED_ACCESS_TOKEN].isNullOrBlank() ||
                !prefs[Keys.LEGACY_ACCESS_TOKEN].isNullOrBlank() ||
                !prefs[Keys.ENCRYPTED_ACCOUNTS].isNullOrBlank()
        val cachedUser =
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
        }.getOrElse { }
    }

    override suspend fun getFastSessionSnapshot(): FastSessionSnapshot {
        val prefs = dataStore.data.first()
        return extractFastSessionSnapshot(prefs).also { cachedFastSessionSnapshot = it }
    }

    override suspend fun getAccessToken(): String? =
        when (val result = readAccessToken()) {
            is TokenReadResult.Present -> result.token
            TokenReadResult.Missing, is TokenReadResult.TransientError -> null
        }

    override suspend fun readAccessToken(): TokenReadResult {
        if (tokenLoaded && accountsLoaded) {
            return cachedToken?.takeIf { it.isNotBlank() }?.let(TokenReadResult::Present)
                ?: TokenReadResult.Missing
        }
        return withContext(ioDispatcher) {
            tokenMutex.withLock {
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
    }

    override suspend fun addOrUpdateAccount(account: StoredAccount) {
        withContext(ioDispatcher) {
            tokenMutex.withLock {
                ensureAccountsLoadedLocked()
                val currentState =
                    MultiAccountState(_accounts.value, _activeAccountLogin.value, _activeAccountKey.value)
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
    }

    override suspend fun commitSignedInAccount(
        account: StoredAccount,
        user: GitHubUser,
    ) {
        withContext(ioDispatcher) {
            tokenMutex.withLock {
                ensureAccountsLoadedLocked()
                val currentState =
                    MultiAccountState(_accounts.value, _activeAccountLogin.value, _activeAccountKey.value)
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
    }

    override suspend fun switchAccount(login: String): Boolean = switchAccount(login, host = null)

    override suspend fun switchAccount(
        login: String,
        host: String?,
    ): Boolean {
        return withContext(ioDispatcher) {
            tokenMutex.withLock {
                ensureAccountsLoadedLocked()
                val currentState =
                    MultiAccountState(_accounts.value, _activeAccountLogin.value, _activeAccountKey.value)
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
    }

    override suspend fun removeAccount(login: String): StoredAccount? = removeAccount(login, host = null)

    override suspend fun removeAccount(
        login: String,
        host: String?,
    ): StoredAccount? =
        withContext(ioDispatcher) {
            tokenMutex.withLock {
                ensureAccountsLoadedLocked()
                val currentState =
                    MultiAccountState(_accounts.value, _activeAccountLogin.value, _activeAccountKey.value)
                val previousActiveKey = currentState.activeAccount?.accountKey
                val (nextState, nextActive) = MultiAccountStoreLogic.removeAccount(currentState, login, host)
                val removedWasActive = previousActiveKey != null && nextActive?.accountKey != previousActiveKey
                when {
                    nextActive == null -> clearAuthSessionLocked()
                    removedWasActive ->
                        persistStateAndActiveAccountLocked(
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
        val encryptedLegacy =
            if (existingEncrypted == null && legacyPlaintext != null) {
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
        val decodedAccounts =
            if (!encryptedAccounts.isNullOrBlank()) {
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
        val initialState =
            MultiAccountState(
                accounts = decodedAccounts,
                activeAccountLogin = storedActiveLogin,
                activeAccountKey = storedActiveKey,
            )
        // Only decrypt ENCRYPTED_ACCESS_TOKEN if multi-account registry does not already provide
        // an active account token — avoids a redundant AndroidKeyStore TEE IPC on every cold start.
        val legacyToken =
            if (initialState.accounts.isEmpty() && !encryptedToken.isNullOrBlank()) {
                when (val result = tokenCrypto.decryptResult(encryptedToken, PURPOSE_ACCESS_TOKEN)) {
                    is TokenDecryptResult.Success -> result.plaintext
                    TokenDecryptResult.PermanentFailure -> null
                    is TokenDecryptResult.TransientFailure -> return result.cause
                }
            } else {
                null
            }
        val legacyUser =
            if (initialState.accounts.isEmpty()) {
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
        val migrated =
            MultiAccountStoreLogic.migrateLegacyIfNeeded(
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
            runCatching { persistAccountRegistryLocked(migrated) }.getOrElse { }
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
                    prefs.removeTransientCaches()
                }
            } else {
                prefs[Keys.USER_LOGIN] = active.login
                prefs[Keys.USER_NAME] = active.displayName.orEmpty().ifBlank { active.login }
                prefs[Keys.USER_AVATAR_URL] = active.avatarUrl.orEmpty()
                if (clearProfileStats) {
                    prefs.remove(Keys.USER_BIO)
                    prefs.remove(Keys.USER_PUBLIC_REPOS)
                    prefs.remove(Keys.USER_FOLLOWERS)
                    prefs.removeTransientCaches()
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

        fun normalizeSvgAdaptationMode(raw: String?): String =
            when (raw?.trim()?.uppercase()) {
                SVG_ADAPTATION_SMART_INVERT -> SVG_ADAPTATION_SMART_INVERT
                SVG_ADAPTATION_OFF -> SVG_ADAPTATION_OFF
                else -> SVG_ADAPTATION_AUTO
            }

        fun normalizeThemeContrast(raw: String?): String =
            when (raw?.trim()?.uppercase()) {
                CONTRAST_MEDIUM -> CONTRAST_MEDIUM
                CONTRAST_HIGH -> CONTRAST_HIGH
                else -> CONTRAST_STANDARD
            }

        fun normalizeStartTab(raw: String?): String =
            when (raw?.trim()?.uppercase()) {
                START_TAB_INBOX -> START_TAB_INBOX
                START_TAB_EXPLORE -> START_TAB_EXPLORE
                START_TAB_PROFILE -> START_TAB_PROFILE
                else -> START_TAB_TODAY
            }
    }
}

object ContributionCalendarCacheCodec {
    private const val VERSION_PREFIX = "v2"

    fun encode(
        login: String,
        calendar: ContributionCalendar,
    ): String {
        val cleanLogin = login.trim().replace("|", "")
        val weeksEncoded = encodeWeeks(calendar)
        return "$cleanLogin|${calendar.totalContributions}|$weeksEncoded"
    }

    fun encodeEntry(
        accountKey: String,
        calendar: ContributionCalendar,
        updatedAtEpochMs: Long = System.currentTimeMillis(),
    ): String {
        val cleanKey = accountKey.trim().replace("|", "")
        val weeksEncoded = encodeWeeks(calendar)
        return "$VERSION_PREFIX|$cleanKey|$updatedAtEpochMs|${calendar.totalContributions}|$weeksEncoded"
    }

    fun decodeEntry(
        raw: String?,
        expectedAccountKey: String,
    ): ContributionCalendarCacheEntry? {
        if (raw.isNullOrBlank()) return null
        if (!raw.startsWith("$VERSION_PREFIX|")) return null
        val parts = raw.split("|", limit = 5)
        if (parts.size != 5) return null
        val storedKey = parts[1].trim()
        if (!storedKey.equals(expectedAccountKey.trim(), ignoreCase = true)) return null
        val updatedAtMs = parts[2].toLongOrNull() ?: return null
        val total = parts[3].toIntOrNull() ?: return null
        val weeks = decodeWeeks(parts[4])
        return ContributionCalendarCacheEntry(
            accountKey = storedKey,
            updatedAtEpochMs = updatedAtMs,
            calendar = ContributionCalendar(totalContributions = total, weeks = weeks),
        )
    }

    fun decode(
        raw: String?,
        expectedLogin: String,
    ): ContributionCalendar? {
        if (raw.isNullOrBlank()) return null
        val targetLogin = expectedLogin.trim()
        if (targetLogin.isEmpty()) return null
        if (raw.startsWith("$VERSION_PREFIX|")) {
            val parts = raw.split("|", limit = 5)
            if (parts.size != 5) return null
            val storedLogin = StoredAccount.parseAccountKey(parts[1]).second
            if (!storedLogin.equals(targetLogin, ignoreCase = true)) return null
            val total = parts[3].toIntOrNull() ?: return null
            return ContributionCalendar(totalContributions = total, weeks = decodeWeeks(parts[4]))
        }
        val parts = raw.split("|", limit = 3)
        if (parts.size != 3) return null
        val storedLogin = parts[0].trim()
        if (!storedLogin.equals(targetLogin, ignoreCase = true)) return null
        val total = parts[1].toIntOrNull() ?: return null
        return ContributionCalendar(
            totalContributions = total,
            weeks = decodeWeeks(parts[2]),
        )
    }

    private fun encodeWeeks(calendar: ContributionCalendar): String =
        calendar.weeks.joinToString(";") { week ->
            week.joinToString(",") { day ->
                "${day.date}:${day.count}:${day.level.coerceIn(0, 4)}"
            }
        }

    private fun decodeWeeks(body: String): List<List<ContributionDay>> {
        if (body.isBlank()) return emptyList()
        return if (body.contains(';')) {
            body.split(";").mapNotNull { weekRaw ->
                if (weekRaw.isBlank()) return@mapNotNull emptyList()
                weekRaw.split(",").mapNotNull(::parseDay)
            }
        } else {
            body.split(",").mapNotNull(::parseDay).chunked(7)
        }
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

internal object CacheEnvelopeCodecs {
    fun encodeMaintainedRepos(entry: MaintainedReposCacheEntry): String {
        val obj =
            buildJsonObject {
                put("accountKey", entry.accountKey)
                put("updatedAtEpochMs", entry.updatedAtEpochMs)
                put("repos", trackedItemsJson.encodeToJsonElement(entry.repos))
            }
        return obj.toString()
    }

    fun decodeMaintainedRepos(
        raw: String?,
        expectedAccountKey: String,
    ): MaintainedReposCacheEntry? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val obj = trackedItemsJson.parseToJsonElement(raw) as? JsonObject ?: return null
            val storedAccount = obj["accountKey"]?.jsonPrimitive?.content ?: return null
            if (!storedAccount.equals(expectedAccountKey, ignoreCase = true)) return null
            val updatedAt = obj["updatedAtEpochMs"]?.jsonPrimitive?.longOrNull ?: return null
            val reposEl = obj["repos"] ?: return null
            val repos = trackedItemsJson.decodeFromJsonElement<List<com.lithub.android.core.model.RepoSummary>>(reposEl)
            MaintainedReposCacheEntry(
                accountKey = storedAccount,
                updatedAtEpochMs = updatedAt,
                repos = repos,
            )
        }.getOrNull()
    }

    fun encodeTrackedItemsMap(entries: Map<String, TrackedItemsCacheEntry>): String {
        val root =
            buildJsonObject {
                put(
                    "entries",
                    buildJsonObject {
                        entries.forEach { (key, entry) ->
                            put(
                                key,
                                buildJsonObject {
                                    put("accountKey", entry.accountKey)
                                    put("filter", entry.filter.storageKey)
                                    put("kind", entry.kind.storageKey)
                                    put("watchedReposKey", entry.watchedReposKey)
                                    put("perPage", entry.perPage)
                                    put("updatedAtEpochMs", entry.updatedAtEpochMs)
                                    put("items", trackedItemsJson.encodeToJsonElement(entry.items))
                                },
                            )
                        }
                    },
                )
            }
        return root.toString()
    }

    fun decodeTrackedItemsMap(raw: String?): Map<String, TrackedItemsCacheEntry> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = trackedItemsJson.parseToJsonElement(raw) as? JsonObject ?: return emptyMap()
            val entriesObj = root["entries"]?.jsonObject ?: return emptyMap()
            buildMap {
                entriesObj.forEach { (key, value) ->
                    val obj = value as? JsonObject ?: return@forEach
                    val accountKey = obj["accountKey"]?.jsonPrimitive?.content ?: return@forEach
                    val filter =
                        com.lithub.android.core.model.TrackedFilter.fromStorageKey(
                            obj["filter"]?.jsonPrimitive?.content,
                        )
                    val kind =
                        com.lithub.android.core.model.TrackedItemKind.fromStorageKey(
                            obj["kind"]?.jsonPrimitive?.content,
                        )
                    val watchedReposKey = obj["watchedReposKey"]?.jsonPrimitive?.content ?: "none"
                    val perPage = obj["perPage"]?.jsonPrimitive?.intOrNull ?: 20
                    val updatedAt = obj["updatedAtEpochMs"]?.jsonPrimitive?.longOrNull ?: return@forEach
                    val itemsEl = obj["items"] ?: return@forEach
                    val items =
                        trackedItemsJson
                            .decodeFromJsonElement<List<com.lithub.android.core.model.TrackedItemSummary>>(itemsEl)
                    put(
                        key,
                        TrackedItemsCacheEntry(
                            accountKey = accountKey,
                            filter = filter,
                            kind = kind,
                            watchedReposKey = watchedReposKey,
                            perPage = perPage,
                            updatedAtEpochMs = updatedAt,
                            items = items,
                        ),
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun encodeWidgetTracked(entry: WidgetTrackedCacheEntry): String {
        val obj =
            buildJsonObject {
                put("accountKey", entry.accountKey)
                put("updatedAtEpochMs", entry.updatedAtEpochMs)
                put("items", trackedItemsJson.encodeToJsonElement(entry.items))
            }
        return obj.toString()
    }

    fun decodeWidgetTracked(
        raw: String?,
        expectedAccountKey: String,
    ): WidgetTrackedCacheEntry? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val obj = trackedItemsJson.parseToJsonElement(raw) as? JsonObject ?: return null
            val storedAccount = obj["accountKey"]?.jsonPrimitive?.content ?: return null
            if (!storedAccount.equals(expectedAccountKey, ignoreCase = true)) return null
            val updatedAt = obj["updatedAtEpochMs"]?.jsonPrimitive?.longOrNull ?: return null
            val itemsEl = obj["items"] ?: return null
            val items =
                trackedItemsJson.decodeFromJsonElement<List<com.lithub.android.core.model.TrackedItemSummary>>(
                    itemsEl,
                )
            WidgetTrackedCacheEntry(
                accountKey = storedAccount,
                updatedAtEpochMs = updatedAt,
                items = items,
            )
        }.getOrNull()
    }

    fun encodeWidgetSpotlight(entry: WidgetSpotlightCacheEntry): String {
        val obj =
            buildJsonObject {
                put("accountKey", entry.accountKey)
                put("updatedAtEpochMs", entry.updatedAtEpochMs)
                put("repo", trackedItemsJson.encodeToJsonElement(entry.repo))
            }
        return obj.toString()
    }

    fun decodeWidgetSpotlight(
        raw: String?,
        expectedAccountKey: String,
    ): WidgetSpotlightCacheEntry? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val obj = trackedItemsJson.parseToJsonElement(raw) as? JsonObject ?: return null
            val storedAccount = obj["accountKey"]?.jsonPrimitive?.content ?: return null
            if (!storedAccount.equals(expectedAccountKey, ignoreCase = true)) return null
            val updatedAt = obj["updatedAtEpochMs"]?.jsonPrimitive?.longOrNull ?: return null
            val repoEl = obj["repo"] ?: return null
            val repo = trackedItemsJson.decodeFromJsonElement<com.lithub.android.core.model.RepoSummary>(repoEl)
            WidgetSpotlightCacheEntry(
                accountKey = storedAccount,
                updatedAtEpochMs = updatedAt,
                repo = repo,
            )
        }.getOrNull()
    }
}
