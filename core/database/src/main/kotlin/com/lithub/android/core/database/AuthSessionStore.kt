package com.lithub.android.core.database

import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.WorkingHoursConfig
import com.lithub.android.core.model.ZenModeConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.Locale

data class PendingPkceSession(
    val clientId: String,
    val codeVerifier: String,
    val state: String,
    val redirectUri: String,
    val createdAtEpochMs: Long,
)

data class StoredAccount(
    val login: String,
    val displayName: String?,
    val avatarUrl: String?,
    val accessToken: String,
    val authMethod: String,
    val host: String = DEFAULT_HOST,
    val apiBaseUrl: String = DEFAULT_API_BASE_URL,
    val webBaseUrl: String = DEFAULT_WEB_BASE_URL,
    val refreshToken: String? = null,
    val accessTokenExpiresAtEpochMs: Long? = null,
    val oauthClientId: String? = null,
) {
    val normalizedHost: String
        get() = normalizeHostKey(host)

    val accountKey: String
        get() = buildAccountKey(host = host, login = login)

    companion object {
        const val DEFAULT_HOST = "github.com"
        const val DEFAULT_API_BASE_URL = "https://api.github.com/"
        const val DEFAULT_WEB_BASE_URL = "https://github.com/"

        fun normalizeHostKey(host: String?): String =
            host?.trim()?.lowercase(Locale.ROOT)?.ifEmpty { DEFAULT_HOST } ?: DEFAULT_HOST

        fun buildAccountKey(
            host: String?,
            login: String,
        ): String = "${normalizeHostKey(host)}/${login.trim().lowercase(Locale.ROOT)}"

        /**
         * Parses a composite account key `"host/login"` or legacy `"login"` into `(normalizedHost?, login)`.
         */
        fun parseAccountKey(keyOrLogin: String): Pair<String?, String> {
            val trimmed = keyOrLogin.trim()
            val slashIdx = trimmed.indexOf('/')
            return if (slashIdx > 0 && slashIdx < trimmed.lastIndex) {
                normalizeHostKey(trimmed.substring(0, slashIdx)) to trimmed.substring(slashIdx + 1).trim()
            } else {
                null to trimmed
            }
        }
    }
}

data class MultiAccountState(
    val accounts: List<StoredAccount> = emptyList(),
    val activeAccountLogin: String? = null,
    val activeAccountKey: String? = null,
) {
    val activeAccount: StoredAccount?
        get() {
            val byKey =
                activeAccountKey?.takeIf { it.isNotBlank() }?.let { key ->
                    findAccount(accounts, key)
                }
            if (byKey != null) return byKey
            return activeAccountLogin?.takeIf { it.isNotBlank() }?.let { active ->
                findAccount(accounts, active)
            }
        }

    companion object {
        internal fun findAccount(
            accounts: List<StoredAccount>,
            keyOrLogin: String,
            host: String? = null,
        ): StoredAccount? {
            if (!host.isNullOrBlank()) {
                val normalizedHost = StoredAccount.normalizeHostKey(host)
                val trimmedLogin = keyOrLogin.trim()
                return accounts.firstOrNull {
                    it.normalizedHost == normalizedHost && it.login.equals(trimmedLogin, ignoreCase = true)
                }
            }
            val (parsedHost, parsedLogin) = StoredAccount.parseAccountKey(keyOrLogin)
            return if (parsedHost != null) {
                accounts.firstOrNull {
                    it.normalizedHost == parsedHost && it.login.equals(parsedLogin, ignoreCase = true)
                }
            } else {
                accounts.firstOrNull { it.login.equals(parsedLogin, ignoreCase = true) }
            }
        }
    }
}

/**
 * Pure JVM state transitions & serialization for multi-account storage.
 * Accounts are uniquely keyed by `(normalizedHost, login)` with backward-compatible
 * parsing/migration for legacy login-only selectors.
 * Encrypted at rest by [UserPreferencesDataStore] via [TokenCrypto].
 */
object MultiAccountStoreLogic {
    private const val FIELD_SEP = "|"
    private const val RECORD_SEP = "\n"

    fun migrateLegacyIfNeeded(
        state: MultiAccountState,
        legacyToken: String?,
        legacyUser: GitHubUser?,
    ): MultiAccountState {
        if (state.accounts.isNotEmpty()) {
            val resolvedActive = state.activeAccount ?: state.accounts.first()
            return if (resolvedActive.login == state.activeAccountLogin &&
                resolvedActive.accountKey == state.activeAccountKey
            ) {
                state
            } else {
                state.copy(
                    activeAccountLogin = resolvedActive.login,
                    activeAccountKey = resolvedActive.accountKey,
                )
            }
        }
        val token = legacyToken?.trim()?.takeIf { it.isNotEmpty() } ?: return state
        val login = legacyUser?.login?.trim()?.takeIf { it.isNotEmpty() } ?: return state
        val migrated =
            StoredAccount(
                login = login,
                displayName = legacyUser.name.trim().takeIf { it.isNotEmpty() },
                avatarUrl = legacyUser.avatarUrl.trim().takeIf { it.isNotEmpty() },
                accessToken = token,
                authMethod = "token",
            )
        return MultiAccountState(
            accounts = listOf(migrated),
            activeAccountLogin = migrated.login,
            activeAccountKey = migrated.accountKey,
        )
    }

    fun addOrUpdate(
        state: MultiAccountState,
        account: StoredAccount,
    ): MultiAccountState {
        val login = account.login.trim()
        val token = account.accessToken.trim()
        if (login.isEmpty() || token.isEmpty()) return state

        val normalized =
            account.copy(
                login = login,
                displayName = account.displayName?.trim()?.takeIf { it.isNotEmpty() },
                avatarUrl = account.avatarUrl?.trim()?.takeIf { it.isNotEmpty() },
                accessToken = token,
                authMethod = account.authMethod.trim().ifEmpty { "token" },
                host = StoredAccount.normalizeHostKey(account.host),
                apiBaseUrl = account.apiBaseUrl.trim().ifEmpty { StoredAccount.DEFAULT_API_BASE_URL },
                webBaseUrl = account.webBaseUrl.trim().ifEmpty { StoredAccount.DEFAULT_WEB_BASE_URL },
                refreshToken = account.refreshToken?.trim()?.takeIf { it.isNotEmpty() },
                accessTokenExpiresAtEpochMs = account.accessTokenExpiresAtEpochMs?.takeIf { it > 0L },
                oauthClientId = account.oauthClientId?.trim()?.takeIf { it.isNotEmpty() },
            )

        val existingIndex = state.accounts.indexOfFirst { it.accountKey == normalized.accountKey }
        val updated =
            if (existingIndex >= 0) {
                state.accounts.toMutableList().apply { this[existingIndex] = normalized }
            } else {
                state.accounts + normalized
            }

        return MultiAccountState(
            accounts = updated,
            activeAccountLogin = normalized.login,
            activeAccountKey = normalized.accountKey,
        )
    }

    fun switchAccount(
        state: MultiAccountState,
        login: String,
        host: String? = null,
    ): Pair<MultiAccountState, StoredAccount?> {
        val target =
            MultiAccountState.findAccount(state.accounts, login, host)
                ?: return state to null
        return state.copy(
            activeAccountLogin = target.login,
            activeAccountKey = target.accountKey,
        ) to target
    }

    fun removeAccount(
        state: MultiAccountState,
        login: String,
        host: String? = null,
    ): Pair<MultiAccountState, StoredAccount?> {
        val (parsedHost, parsedLogin) =
            if (!host.isNullOrBlank()) {
                StoredAccount.normalizeHostKey(host) to login.trim()
            } else {
                StoredAccount.parseAccountKey(login)
            }
        val remaining =
            if (parsedHost != null) {
                state.accounts.filterNot {
                    it.normalizedHost == parsedHost && it.login.equals(parsedLogin, ignoreCase = true)
                }
            } else {
                state.accounts.filterNot { it.login.equals(parsedLogin, ignoreCase = true) }
            }
        if (remaining.size == state.accounts.size) {
            return state to state.activeAccount
        }

        val previousActive = state.activeAccount
        val removedWasActive =
            previousActive != null &&
                remaining.none { it.accountKey == previousActive.accountKey }
        val nextActive =
            if (removedWasActive || previousActive == null) {
                remaining.firstOrNull()
            } else {
                remaining.firstOrNull { it.accountKey == previousActive.accountKey }
                    ?: remaining.firstOrNull()
            }
        return MultiAccountState(
            accounts = remaining,
            activeAccountLogin = nextActive?.login,
            activeAccountKey = nextActive?.accountKey,
        ) to nextActive
    }

    fun encode(accounts: List<StoredAccount>): String {
        if (accounts.isEmpty()) return ""
        return accounts.joinToString(RECORD_SEP) { account ->
            listOf(
                b64Encode(account.login),
                b64Encode(account.displayName.orEmpty()),
                b64Encode(account.avatarUrl.orEmpty()),
                b64Encode(account.accessToken),
                b64Encode(account.authMethod),
                if (account.displayName != null) "1" else "0",
                if (account.avatarUrl != null) "1" else "0",
                b64Encode(account.host.ifBlank { StoredAccount.DEFAULT_HOST }),
                b64Encode(account.apiBaseUrl.ifBlank { StoredAccount.DEFAULT_API_BASE_URL }),
                b64Encode(account.webBaseUrl.ifBlank { StoredAccount.DEFAULT_WEB_BASE_URL }),
                b64Encode(account.refreshToken.orEmpty()),
                account.accessTokenExpiresAtEpochMs
                    ?.takeIf { it > 0L }
                    ?.toString()
                    .orEmpty(),
                b64Encode(account.oauthClientId.orEmpty()),
            ).joinToString(FIELD_SEP)
        }
    }

    fun decode(serialized: String?): List<StoredAccount> {
        if (serialized.isNullOrBlank()) return emptyList()
        return serialized.split(RECORD_SEP).mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            val parts = line.split(FIELD_SEP)
            if (parts.size < 7) return@mapNotNull null
            val login = b64Decode(parts[0])?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val rawDisplayName = b64Decode(parts[1]) ?: return@mapNotNull null
            val rawAvatarUrl = b64Decode(parts[2]) ?: return@mapNotNull null
            val accessToken = b64Decode(parts[3])?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val authMethod = b64Decode(parts[4])?.takeIf { it.isNotBlank() } ?: "token"
            val hasDisplayName = parts[5] == "1"
            val hasAvatarUrl = parts[6] == "1"
            val host =
                if (parts.size >= 8) {
                    b64Decode(parts[7])?.takeIf { it.isNotBlank() } ?: StoredAccount.DEFAULT_HOST
                } else {
                    StoredAccount.DEFAULT_HOST
                }
            val apiBaseUrl =
                if (parts.size >= 9) {
                    b64Decode(parts[8])?.takeIf { it.isNotBlank() } ?: StoredAccount.DEFAULT_API_BASE_URL
                } else {
                    StoredAccount.DEFAULT_API_BASE_URL
                }
            val webBaseUrl =
                if (parts.size >= 10) {
                    b64Decode(parts[9])?.takeIf { it.isNotBlank() } ?: StoredAccount.DEFAULT_WEB_BASE_URL
                } else {
                    StoredAccount.DEFAULT_WEB_BASE_URL
                }
            val refreshToken =
                if (parts.size >= 11) {
                    b64Decode(parts[10])?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
            val accessTokenExpiresAtEpochMs =
                if (parts.size >= 12) {
                    parts[11].toLongOrNull()?.takeIf { it > 0L }
                } else {
                    null
                }
            val oauthClientId =
                if (parts.size >= 13) {
                    b64Decode(parts[12])?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
            StoredAccount(
                login = login,
                displayName = if (hasDisplayName) rawDisplayName else null,
                avatarUrl = if (hasAvatarUrl) rawAvatarUrl else null,
                accessToken = accessToken,
                authMethod = authMethod,
                host = host,
                apiBaseUrl = apiBaseUrl,
                webBaseUrl = webBaseUrl,
                refreshToken = refreshToken,
                accessTokenExpiresAtEpochMs = accessTokenExpiresAtEpochMs,
                oauthClientId = oauthClientId,
            )
        }
    }

    private fun b64Encode(value: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(StandardCharsets.UTF_8))

    private fun b64Decode(encoded: String): String? =
        runCatching {
            String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8)
        }.getOrNull()
}

data class FastSessionSnapshot(
    val hasStoredCredentials: Boolean,
    val cachedUser: GitHubUser?,
)

data class RootThemeSnapshot(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val codeTheme: CodeTheme = CodeTheme.VITESSE,
    val codeFontSizeSp: Int = DEFAULT_CODE_FONT_SIZE_SP,
    val codeWordWrapDefault: Boolean = false,
    val dynamicColor: Boolean = false,
    val pureBlackDarkMode: Boolean = false,
    val hideStatusBar: Boolean = false,
    val themeContrast: String = "STANDARD",
    val reducedMotionEnabled: Boolean = false,
    val hapticFeedbackEnabled: Boolean = true,
    val svgDarkModeAdaptation: String = "AUTO",
    val openLinksInCustomTabs: Boolean = true,
    val defaultStartTab: String = "TODAY",
    val zenMode: ZenModeConfig = ZenModeConfig.Default,
    val onboardingCompleted: Boolean = false,
) {
    companion object {
        const val MIN_CODE_FONT_SIZE_SP = 11
        const val MAX_CODE_FONT_SIZE_SP = 18
        const val DEFAULT_CODE_FONT_SIZE_SP = 13

        fun clampCodeFontSizeSp(sizeSp: Int): Int = sizeSp.coerceIn(MIN_CODE_FONT_SIZE_SP, MAX_CODE_FONT_SIZE_SP)
    }
}

data class ProfilePrefsSnapshot(
    val rootTheme: RootThemeSnapshot = RootThemeSnapshot(),
    val biometricLockEnabled: Boolean = false,
    val biometricLockTimeoutSeconds: Int = 60,
    val privacyScreenEnabled: Boolean = false,
    val backgroundSyncEnabled: Boolean = true,
    val backgroundSyncIntervalMinutes: Int = 30,
    val appLanguageTag: String = "",
    val codeFontSizeSp: Int = 13,
    val codeWordWrapDefault: Boolean = false,
    val dohEnabled: Boolean = true,
    val sniDisguiseEnabled: Boolean = true,
    val dnsOnlyMode: Boolean = false,
    val dnsAutoRefreshEnabled: Boolean = true,
    val dnsAutoRefreshIntervalMinutes: Int =
        com.lithub.android.core.model.DnsOptimizationSnapshot.DEFAULT_AUTO_REFRESH_INTERVAL_MINUTES,
    val workingHours: WorkingHoursConfig = WorkingHoursConfig.Default,
    val alertReasons: Set<NotificationReason> = WorkingHoursConfig.DEFAULT_ALERT_REASONS,
)

sealed interface TokenReadResult {
    data class Present(
        val token: String,
    ) : TokenReadResult

    data object Missing : TokenReadResult

    data class TransientError(
        val cause: Throwable? = null,
    ) : TokenReadResult
}

interface AuthSessionStore {
    val oauthClientIdFlow: Flow<String?>
    val cachedUserFlow: Flow<GitHubUser?>
    val accounts: StateFlow<List<StoredAccount>>
        get() = MutableStateFlow(emptyList())
    val activeAccountLogin: StateFlow<String?>
        get() = MutableStateFlow(null)
    val activeAccountKey: StateFlow<String?>
        get() = MutableStateFlow(null)

    /**
     * Returns a previously preloaded [FastSessionSnapshot] without disk or Keystore IO, or null
     * if preload has not completed yet.
     */
    fun getCachedFastSessionSnapshot(): FastSessionSnapshot? = null

    /**
     * Fast, zero-Keystore startup check returning whether credentials exist and the cached user
     * from a single DataStore snapshot. Returns null when not supported by a test double.
     */
    suspend fun getFastSessionSnapshot(): FastSessionSnapshot? = null

    suspend fun getAccessToken(): String?

    /**
     * Reads the active access token while distinguishing transient Keystore/storage errors
     * from genuinely absent credentials.
     */
    suspend fun readAccessToken(): TokenReadResult =
        getAccessToken()?.takeIf { it.isNotBlank() }?.let(TokenReadResult::Present) ?: TokenReadResult.Missing

    suspend fun setAccessToken(token: String?)

    suspend fun setOAuthClientId(clientId: String?)

    suspend fun setCachedUser(user: GitHubUser?)

    suspend fun getPendingPkceSession(): PendingPkceSession?

    suspend fun setPendingPkceSession(session: PendingPkceSession?)

    suspend fun clearAuthSession()

    suspend fun addOrUpdateAccount(account: StoredAccount) {}

    /**
     * Atomically commits a validated sign-in (account registry + active endpoint/token + cached user)
     * in a single DataStore transaction.
     */
    suspend fun commitSignedInAccount(
        account: StoredAccount,
        user: GitHubUser,
    ) {
        setActiveEndpoint(
            host = account.host,
            apiBaseUrl = account.apiBaseUrl,
            webBaseUrl = account.webBaseUrl,
        )
        setAccessToken(account.accessToken)
        addOrUpdateAccount(account)
        setCachedUser(user)
    }

    suspend fun switchAccount(login: String): Boolean = false

    suspend fun switchAccount(
        login: String,
        host: String?,
    ): Boolean = switchAccount(if (!host.isNullOrBlank()) StoredAccount.buildAccountKey(host, login) else login)

    suspend fun removeAccount(login: String): StoredAccount? = null

    suspend fun removeAccount(
        login: String,
        host: String?,
    ): StoredAccount? = removeAccount(if (!host.isNullOrBlank()) StoredAccount.buildAccountKey(host, login) else login)

    suspend fun setActiveEndpoint(
        host: String = StoredAccount.DEFAULT_HOST,
        apiBaseUrl: String = StoredAccount.DEFAULT_API_BASE_URL,
        webBaseUrl: String = StoredAccount.DEFAULT_WEB_BASE_URL,
    ) {}
}

interface UserPreferencesStore : AuthSessionStore {
    val themeMode: Flow<ThemeMode>

    fun observeCodeTheme(): Flow<CodeTheme>

    fun observeDynamicColor(): Flow<Boolean> = kotlinx.coroutines.flow.flowOf(false)

    val backgroundSyncEnabled: Flow<Boolean>
        get() = kotlinx.coroutines.flow.flowOf(true)
    val backgroundSyncIntervalMinutes: Flow<Int>
        get() = kotlinx.coroutines.flow.flowOf(30)
    val lastNotifiedTimestampMs: Flow<Long>
        get() = kotlinx.coroutines.flow.flowOf(0L)
    val biometricLockEnabled: Flow<Boolean>
        get() = kotlinx.coroutines.flow.flowOf(false)
    val biometricLockTimeoutSeconds: Flow<Int>
        get() = kotlinx.coroutines.flow.flowOf(60)
    val privacyScreenEnabled: Flow<Boolean>
        get() = kotlinx.coroutines.flow.flowOf(false)
    val codeFontSizeSp: Flow<Int>
        get() = kotlinx.coroutines.flow.flowOf(13)
    val codeWordWrapDefault: Flow<Boolean>
        get() = kotlinx.coroutines.flow.flowOf(false)
    val appLanguageTag: Flow<String>
        get() = kotlinx.coroutines.flow.flowOf("")
    val dohEnabled: Flow<Boolean>
        get() = kotlinx.coroutines.flow.flowOf(true)
    val sniDisguiseEnabled: Flow<Boolean>
        get() = kotlinx.coroutines.flow.flowOf(true)
    val dnsOnlyMode: Flow<Boolean>
        get() = kotlinx.coroutines.flow.flowOf(false)
    val dnsAutoRefreshEnabled: Flow<Boolean>
        get() = kotlinx.coroutines.flow.flowOf(true)
    val dnsAutoRefreshIntervalMinutes: Flow<Int>
        get() =
            kotlinx.coroutines.flow.flowOf(
                com.lithub.android.core.model.DnsOptimizationSnapshot.DEFAULT_AUTO_REFRESH_INTERVAL_MINUTES,
            )
    val onboardingCompleted: Flow<Boolean>
        get() = kotlinx.coroutines.flow.flowOf(false)
    val inboxNotificationPromptDismissed: Flow<Boolean>
        get() = kotlinx.coroutines.flow.flowOf(false)
    val inboxLastSelectedFilter: Flow<String?>
        get() = kotlinx.coroutines.flow.flowOf(null)

    suspend fun setThemeMode(mode: ThemeMode)

    suspend fun setCodeTheme(theme: CodeTheme)

    suspend fun setDynamicColor(enabled: Boolean) {}

    suspend fun getBackgroundSyncEnabled(): Boolean = true

    suspend fun setBackgroundSyncEnabled(enabled: Boolean) {}

    suspend fun getBackgroundSyncIntervalMinutes(): Int = 30

    suspend fun setBackgroundSyncIntervalMinutes(minutes: Int) {}

    suspend fun getLastNotifiedTimestampMs(): Long = 0L

    suspend fun setLastNotifiedTimestampMs(timestampMs: Long) {}

    suspend fun setBiometricLockEnabled(enabled: Boolean) {}

    suspend fun setBiometricLockTimeoutSeconds(seconds: Int) {}

    suspend fun setPrivacyScreenEnabled(enabled: Boolean) {}

    suspend fun setCodeFontSizeSp(sizeSp: Int) {}

    suspend fun setCodeWordWrapDefault(enabled: Boolean) {}

    suspend fun setAppLanguageTag(tag: String) {}

    suspend fun setDohEnabled(enabled: Boolean) {}

    suspend fun setSniDisguiseEnabled(enabled: Boolean) {}

    suspend fun setDnsOnlyMode(enabled: Boolean) {}

    suspend fun setDnsAutoRefreshEnabled(enabled: Boolean) {}

    suspend fun setDnsAutoRefreshIntervalMinutes(minutes: Int) {}

    suspend fun getDnsOnlyMode(): Boolean = false

    suspend fun getDnsAutoRefreshEnabled(): Boolean = true

    suspend fun getDnsAutoRefreshIntervalMinutes(): Int =
        com.lithub.android.core.model.DnsOptimizationSnapshot.DEFAULT_AUTO_REFRESH_INTERVAL_MINUTES

    suspend fun getDnsOptimizationSnapshotJson(): String? = null

    suspend fun setDnsOptimizationSnapshotJson(json: String) {}

    suspend fun getOnboardingCompleted(): Boolean = false

    suspend fun setOnboardingCompleted(completed: Boolean) {}

    suspend fun getInboxNotificationPromptDismissed(): Boolean = false

    suspend fun setInboxNotificationPromptDismissed(dismissed: Boolean) {}

    suspend fun getInboxLastSelectedFilter(): String? = null

    suspend fun setInboxLastSelectedFilter(selection: String?) {}

    suspend fun getWidgetRepo(widgetId: Int): String? = null

    suspend fun setWidgetRepo(
        widgetId: Int,
        repoFullName: String?,
    ) {}

    suspend fun getViewerStarListsCacheJson(): String? = null

    suspend fun setViewerStarListsCacheJson(json: String?) {}

    suspend fun getRepoNodeIdsCacheJson(): String? = null

    suspend fun setRepoNodeIdsCacheJson(json: String?) {}

    suspend fun clearStarListsCache() {
        setViewerStarListsCacheJson(null)
        setRepoNodeIdsCacheJson(null)
    }

    suspend fun clearTransientDataStoreCaches() {
        clearStarListsCache()
    }

    suspend fun getMaintainedReposCache(accountKey: String): MaintainedReposCacheEntry? = null

    suspend fun saveMaintainedReposCache(
        accountKey: String,
        repos: List<com.lithub.android.core.model.RepoSummary>,
        updatedAtEpochMs: Long = System.currentTimeMillis(),
    ) {}

    suspend fun clearWidgetRepo(appWidgetId: Int) {
        setWidgetRepo(appWidgetId, null)
    }

    suspend fun getWidgetSpotlightCache(
        appWidgetId: Int,
        accountKey: String,
    ): WidgetSpotlightCacheEntry? = null

    suspend fun saveWidgetSpotlightCache(
        appWidgetId: Int,
        accountKey: String,
        repo: com.lithub.android.core.model.RepoSummary,
        updatedAtEpochMs: Long = System.currentTimeMillis(),
    ) {}

    suspend fun getCachedContributionCalendarEntry(accountKey: String): ContributionCalendarCacheEntry? = null

    suspend fun saveCachedContributionCalendarEntry(
        accountKey: String,
        calendar: com.lithub.android.core.model.ContributionCalendar,
        updatedAtEpochMs: Long = System.currentTimeMillis(),
    ) {}

    fun observeFollowingFeedPreferences(): Flow<com.lithub.android.core.model.FollowingFeedPreferences> =
        kotlinx.coroutines.flow.flowOf(
            com.lithub.android.core.model
                .FollowingFeedPreferences(),
        )

    suspend fun setFollowingFeedPreferences(prefs: com.lithub.android.core.model.FollowingFeedPreferences) {}

    fun observePinnedRepoIds(): Flow<List<String>> = kotlinx.coroutines.flow.flowOf(emptyList())

    suspend fun setPinnedRepoIds(ids: List<String>) {}

    fun observeTrackedFilter(): Flow<com.lithub.android.core.model.TrackedFilter> =
        kotlinx.coroutines.flow.flowOf(com.lithub.android.core.model.TrackedFilter.ASSIGNED)

    suspend fun setTrackedFilter(filter: com.lithub.android.core.model.TrackedFilter) {}

    fun observeTrackedKind(): Flow<com.lithub.android.core.model.TrackedItemKind> =
        kotlinx.coroutines.flow.flowOf(com.lithub.android.core.model.TrackedItemKind.ALL)

    suspend fun setTrackedKind(kind: com.lithub.android.core.model.TrackedItemKind) {}

    fun observeManualTrackedItems(): Flow<List<com.lithub.android.core.model.TrackedItemKey>> =
        kotlinx.coroutines.flow.flowOf(emptyList())

    suspend fun setManualTrackedItems(items: List<com.lithub.android.core.model.TrackedItemKey>) {}

    fun observeCachedTrackedItems(): Flow<List<com.lithub.android.core.model.TrackedItemSummary>> =
        kotlinx.coroutines.flow.flowOf(emptyList())

    fun observeCachedTrackedItems(
        filter: com.lithub.android.core.model.TrackedFilter,
        kind: com.lithub.android.core.model.TrackedItemKind,
        watchedRepos: List<String> = emptyList(),
        perPage: Int = 20,
        accountKey: String? = null,
    ): Flow<List<com.lithub.android.core.model.TrackedItemSummary>> = observeCachedTrackedItems()

    fun observeCachedTrackedItemsEntry(
        filter: com.lithub.android.core.model.TrackedFilter,
        kind: com.lithub.android.core.model.TrackedItemKind,
        watchedRepos: List<String> = emptyList(),
        perPage: Int = 20,
        accountKey: String? = null,
    ): Flow<TrackedItemsCacheEntry?> = kotlinx.coroutines.flow.flowOf(null)

    suspend fun getCachedTrackedItems(
        filter: com.lithub.android.core.model.TrackedFilter,
        kind: com.lithub.android.core.model.TrackedItemKind,
        watchedRepos: List<String> = emptyList(),
        perPage: Int = 20,
        accountKey: String? = null,
    ): TrackedItemsCacheEntry? = null

    suspend fun saveCachedTrackedItems(items: List<com.lithub.android.core.model.TrackedItemSummary>) {}

    suspend fun saveCachedTrackedItems(
        filter: com.lithub.android.core.model.TrackedFilter,
        kind: com.lithub.android.core.model.TrackedItemKind,
        watchedRepos: List<String> = emptyList(),
        perPage: Int = 20,
        items: List<com.lithub.android.core.model.TrackedItemSummary>,
        accountKey: String? = null,
        updatedAtEpochMs: Long = System.currentTimeMillis(),
    ) {}

    val trackedWatchedReposFlow: Flow<List<String>>
        get() = kotlinx.coroutines.flow.flowOf(emptyList())

    suspend fun getTrackedWatchedRepos(): List<String> = emptyList()

    suspend fun saveTrackedWatchedRepos(repos: List<String>) {}

    suspend fun getWidgetTrackedFilter(widgetId: Int): com.lithub.android.core.model.TrackedFilter? = null

    suspend fun setWidgetTrackedFilter(
        widgetId: Int,
        filter: com.lithub.android.core.model.TrackedFilter?,
    ) {}

    suspend fun getWidgetTrackedKind(widgetId: Int): com.lithub.android.core.model.TrackedItemKind? = null

    suspend fun setWidgetTrackedKind(
        widgetId: Int,
        kind: com.lithub.android.core.model.TrackedItemKind?,
    ) {}

    suspend fun getWidgetTrackedRepos(appWidgetId: Int): List<String>? = null

    suspend fun saveWidgetTrackedRepos(
        appWidgetId: Int,
        repos: List<String>?,
    ) {}

    suspend fun getWidgetTrackedCache(appWidgetId: Int): List<com.lithub.android.core.model.TrackedItemSummary> =
        emptyList()

    suspend fun getWidgetTrackedCache(
        appWidgetId: Int,
        accountKey: String,
    ): WidgetTrackedCacheEntry? = null

    suspend fun saveWidgetTrackedCache(
        appWidgetId: Int,
        items: List<com.lithub.android.core.model.TrackedItemSummary>,
    ) {}

    suspend fun saveWidgetTrackedCache(
        appWidgetId: Int,
        accountKey: String,
        items: List<com.lithub.android.core.model.TrackedItemSummary>,
        updatedAtEpochMs: Long = System.currentTimeMillis(),
    ) {}

    suspend fun clearWidgetTrackedConfig(appWidgetId: Int) {}

    suspend fun savePendingTrackedWidgetPreset(
        filter: com.lithub.android.core.model.TrackedFilter,
        kind: com.lithub.android.core.model.TrackedItemKind,
        createdAtEpochMs: Long = System.currentTimeMillis(),
    ) {}

    suspend fun consumePendingTrackedWidgetPreset(
        ttlMs: Long = PendingTrackedWidgetPreset.DEFAULT_TTL_MS,
        nowMs: Long = System.currentTimeMillis(),
    ): PendingTrackedWidgetPreset? = null

    suspend fun clearPendingTrackedWidgetPreset() {}

    fun observeZenModeConfig(): Flow<ZenModeConfig> = kotlinx.coroutines.flow.flowOf(ZenModeConfig.Default)

    suspend fun setZenModeConfig(config: ZenModeConfig) {}

    suspend fun setZenModeEnabled(enabled: Boolean) {}

    suspend fun setZenHideSocialMetrics(enabled: Boolean) {}

    suspend fun setZenMinimalistUi(enabled: Boolean) {}

    suspend fun setZenImmersiveReading(enabled: Boolean) {}

    suspend fun setZenFocusFiltering(enabled: Boolean) {}

    fun observeWorkingHoursConfig(): Flow<WorkingHoursConfig> =
        kotlinx.coroutines.flow.flowOf(WorkingHoursConfig.Default)

    suspend fun getWorkingHoursConfig(): WorkingHoursConfig = WorkingHoursConfig.Default

    suspend fun setWorkingHoursConfig(config: WorkingHoursConfig) {}

    fun observeAlertReasons(): Flow<Set<NotificationReason>> =
        kotlinx.coroutines.flow.flowOf(WorkingHoursConfig.DEFAULT_ALERT_REASONS)

    suspend fun getAlertReasons(): Set<NotificationReason> = WorkingHoursConfig.DEFAULT_ALERT_REASONS

    suspend fun setAlertReasons(reasons: Set<NotificationReason>) {}
}

data class MaintainedReposCacheEntry(
    val accountKey: String,
    val updatedAtEpochMs: Long,
    val repos: List<com.lithub.android.core.model.RepoSummary>,
) {
    fun isFresh(
        ttlMs: Long = DEFAULT_TTL_MS,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean = updatedAtEpochMs > 0L && (nowMs - updatedAtEpochMs) in 0L..ttlMs

    companion object {
        const val DEFAULT_TTL_MS = 10L * 60_000L
    }
}

data class TrackedItemsCacheEntry(
    val accountKey: String,
    val filter: com.lithub.android.core.model.TrackedFilter,
    val kind: com.lithub.android.core.model.TrackedItemKind,
    val watchedReposKey: String,
    val perPage: Int,
    val updatedAtEpochMs: Long,
    val items: List<com.lithub.android.core.model.TrackedItemSummary>,
) {
    fun isFresh(
        ttlMs: Long = DEFAULT_TTL_MS,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean = updatedAtEpochMs > 0L && (nowMs - updatedAtEpochMs) in 0L..ttlMs

    companion object {
        const val DEFAULT_TTL_MS = 2L * 60_000L
        const val MAX_PERSISTED_ENTRIES = 16
    }
}

data class WidgetTrackedCacheEntry(
    val accountKey: String,
    val updatedAtEpochMs: Long,
    val items: List<com.lithub.android.core.model.TrackedItemSummary>,
) {
    fun isFresh(
        ttlMs: Long = DEFAULT_TTL_MS,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean = updatedAtEpochMs > 0L && (nowMs - updatedAtEpochMs) in 0L..ttlMs

    companion object {
        const val DEFAULT_TTL_MS = 15L * 60_000L
    }
}

data class PendingTrackedWidgetPreset(
    val filter: com.lithub.android.core.model.TrackedFilter,
    val kind: com.lithub.android.core.model.TrackedItemKind,
    val createdAtEpochMs: Long,
) {
    fun isFresh(
        ttlMs: Long = DEFAULT_TTL_MS,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean = createdAtEpochMs > 0L && (nowMs - createdAtEpochMs) in 0L..ttlMs

    companion object {
        const val DEFAULT_TTL_MS = 2L * 60_000L
    }
}

data class WidgetSpotlightCacheEntry(
    val accountKey: String,
    val updatedAtEpochMs: Long,
    val repo: com.lithub.android.core.model.RepoSummary,
) {
    fun isFresh(
        ttlMs: Long = DEFAULT_TTL_MS,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean = updatedAtEpochMs > 0L && (nowMs - updatedAtEpochMs) in 0L..ttlMs

    companion object {
        const val DEFAULT_TTL_MS = 30L * 60_000L
    }
}

data class ContributionCalendarCacheEntry(
    val accountKey: String,
    val updatedAtEpochMs: Long,
    val calendar: com.lithub.android.core.model.ContributionCalendar,
) {
    fun isFresh(
        ttlMs: Long = DEFAULT_TTL_MS,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean = updatedAtEpochMs > 0L && (nowMs - updatedAtEpochMs) in 0L..ttlMs

    companion object {
        const val DEFAULT_TTL_MS = 60L * 60_000L
    }
}

object CacheKeyBuilders {
    fun normalizeWatchedRepos(repos: List<String>): List<String> =
        repos
            .asSequence()
            .map { it.trim() }
            .filter { entry ->
                val slash = entry.indexOf('/')
                slash > 0 &&
                    slash < entry.lastIndex &&
                    entry.indexOf('/', slash + 1) == -1 &&
                    entry.none(Char::isWhitespace)
            }.distinctBy { it.lowercase(Locale.ROOT) }
            .toList()

    fun watchedReposHash(repos: List<String>): String {
        val normalized =
            normalizeWatchedRepos(repos)
                .map { it.lowercase(Locale.ROOT) }
                .sorted()
        if (normalized.isEmpty()) return "auto"
        return normalized
            .joinToString(",")
            .hashCode()
            .toUInt()
            .toString(16)
    }

    fun trackedItemsKey(
        accountKey: String,
        filter: com.lithub.android.core.model.TrackedFilter,
        kind: com.lithub.android.core.model.TrackedItemKind,
        watchedRepos: List<String> = emptyList(),
        perPage: Int = 20,
    ): String {
        val acct = accountKey.trim().lowercase(Locale.ROOT).ifBlank { "default" }
        val repoHash =
            if (filter == com.lithub.android.core.model.TrackedFilter.MAINTAINED) {
                watchedReposHash(watchedRepos)
            } else {
                "none"
            }
        return "$acct|${filter.storageKey}|${kind.storageKey}|$repoHash|${perPage.coerceIn(1, 50)}"
    }
}
