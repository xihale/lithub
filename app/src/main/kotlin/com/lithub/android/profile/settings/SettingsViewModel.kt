package com.lithub.android.profile.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CacheStorageStats
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.DnsOptimizationSnapshot
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.ZenModeConfig
import com.lithub.android.core.network.DohGitHubDns
import com.lithub.android.core.network.GitHubIpOptimizer
import com.lithub.android.core.network.NetworkAccelerationController
import com.lithub.android.notification.LitHubLiveUpdateManager
import com.lithub.android.widget.LitHubWidgetUpdater
import com.lithub.android.worker.DnsOptimizationScheduler
import com.lithub.android.worker.LitHubSyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class SettingsRouteUiState(
    val displayState: SettingsDisplayState = defaultSettingsDisplayState(),
    val signedInUser: GitHubUser? = null,
    val accounts: List<StoredAccount> = emptyList(),
    val activeAccountLogin: String? = null,
    val activeAccountKey: String? = null,
    val statusMessage: String? = null,
)

private fun defaultSettingsDisplayState(
    activeAccountLogin: String? = null,
    activeAccountDisplayName: String? = null,
    activeAccountAvatarUrl: String? = null,
    accountCount: Int = 0,
): SettingsDisplayState = SettingsDisplayState(
    zenMode = ZenModeConfig.Default,
    themeMode = ThemeMode.SYSTEM,
    pureBlackDarkMode = false,
    hideStatusBar = false,
    dynamicColor = false,
    themeContrast = UserPreferencesDataStore.CONTRAST_STANDARD,
    reducedMotionEnabled = false,
    hapticFeedbackEnabled = true,
    defaultStartTab = UserPreferencesDataStore.START_TAB_TODAY,
    appLanguageTag = "",
    svgDarkModeAdaptation = UserPreferencesDataStore.SVG_ADAPTATION_AUTO,
    codeTheme = CodeTheme.VITESSE,
    codeFontSizeSp = 13,
    codeWordWrapDefault = false,
    openLinksInCustomTabs = true,
    backgroundSyncEnabled = true,
    backgroundSyncIntervalMinutes = 30,
    isSyncing = false,
    isReplayingPending = false,
    pendingActionsCount = 0,
    cachedRepoCount = 0,
    cachedPrCount = 0,
    unreadNotificationCount = 0,
    dohEnabled = true,
    sniDisguiseEnabled = true,
    dnsOnlyMode = false,
    dnsAutoRefreshEnabled = true,
    dnsAutoRefreshIntervalMinutes = DnsOptimizationSnapshot.DEFAULT_AUTO_REFRESH_INTERVAL_MINUTES,
    dnsSnapshot = DnsOptimizationSnapshot(),
    activeHost = StoredAccount.DEFAULT_HOST,
    activeApiBaseUrl = StoredAccount.DEFAULT_API_BASE_URL,
    biometricLockEnabled = false,
    biometricLockTimeoutSeconds = 60,
    privacyScreenEnabled = false,
    cacheStorageStats = CacheStorageStats(),
    activeAccountLogin = activeAccountLogin,
    activeAccountDisplayName = activeAccountDisplayName,
    activeAccountAvatarUrl = activeAccountAvatarUrl,
    accountCount = accountCount,
    savedRepliesCount = 0,
)

private data class SettingsAccountBundle(
    val signedInUser: GitHubUser?,
    val accounts: List<StoredAccount>,
    val activeAccountLogin: String?,
    val activeAccountKey: String?,
    val activeHost: String,
    val activeApiBaseUrl: String,
)

private data class SettingsCountsBundle(
    val cachedRepoCount: Int,
    val cachedPrCount: Int,
    val unreadNotificationCount: Int,
    val savedRepliesCount: Int,
    val pendingActionsCount: Int,
)

private data class SettingsSyncStatusBundle(
    val isSyncing: Boolean,
    val isReplayingPending: Boolean,
    val statusMessage: String?,
    val cacheStorageStats: CacheStorageStats,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @param:ApplicationContext private val appContext: Context,
    private val repository: LitHubRepository,
    private val authRepository: AuthRepository,
    private val userPreferences: UserPreferencesDataStore,
    private val liveUpdateManager: LitHubLiveUpdateManager,
    private val syncScheduler: LitHubSyncScheduler,
    private val dnsOptimizationScheduler: DnsOptimizationScheduler,
    private val dohGitHubDns: DohGitHubDns,
    private val gitHubIpOptimizer: GitHubIpOptimizer,
    private val networkAccelerationController: NetworkAccelerationController,
) : ViewModel() {

    private val isSyncing = MutableStateFlow(false)
    private val isReplayingPending = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val cacheStorageStats = MutableStateFlow(CacheStorageStats())

    private val accountBundleFlow = combine(
        authRepository.authState,
        userPreferences.cachedUserFlow,
        userPreferences.accounts,
        userPreferences.activeAccountLogin,
        userPreferences.activeAccountKey,
    ) { authState, cachedUser, accounts, activeLogin, activeKey ->
        val effectiveUser = if (authState is AuthState.SignedIn) {
            cachedUser?.takeIf { it.login.equals(authState.user.login, ignoreCase = true) }
                ?: authState.user
        } else {
            null
        }
        val activeAccount = accounts.firstOrNull { account ->
            if (!activeKey.isNullOrBlank()) {
                account.accountKey == activeKey
            } else {
                account.login.equals(activeLogin ?: effectiveUser?.login, ignoreCase = true)
            }
        }
        SettingsAccountBundle(
            signedInUser = effectiveUser,
            accounts = accounts,
            activeAccountLogin = activeAccount?.login ?: activeLogin ?: effectiveUser?.login,
            activeAccountKey = activeKey ?: activeAccount?.accountKey,
            activeHost = activeAccount?.host?.takeIf { it.isNotBlank() } ?: userPreferences.host,
            activeApiBaseUrl = activeAccount?.apiBaseUrl?.takeIf { it.isNotBlank() } ?: userPreferences.apiBaseUrl,
        )
    }

    private val countsBundleFlow = combine(
        repository.observeAllRepos().map { it.size }.distinctUntilChanged(),
        repository.observeActivePullRequests().map { it.size }.distinctUntilChanged(),
        repository.observeNotifications().map { list ->
            list.count { it.isUnread && !it.isDone }
        }.distinctUntilChanged(),
        repository.observeSavedReplies().map { it.size }.distinctUntilChanged(),
        repository.observePendingActions().map { it.size }.distinctUntilChanged(),
    ) { repoCount, prCount, unreadCount, savedRepliesCount, pendingActionsCount ->
        SettingsCountsBundle(
            cachedRepoCount = repoCount,
            cachedPrCount = prCount,
            unreadNotificationCount = unreadCount,
            savedRepliesCount = savedRepliesCount,
            pendingActionsCount = pendingActionsCount,
        )
    }

    private val syncStatusFlow = combine(
        isSyncing,
        isReplayingPending,
        statusMessage,
        cacheStorageStats,
    ) { syncing, replaying, message, stats ->
        SettingsSyncStatusBundle(
            isSyncing = syncing,
            isReplayingPending = replaying,
            statusMessage = message,
            cacheStorageStats = stats,
        )
    }

    val uiState: StateFlow<SettingsRouteUiState> = combine(
        userPreferences.profilePrefsSnapshot,
        dohGitHubDns.snapshotFlow,
        accountBundleFlow,
        countsBundleFlow,
        syncStatusFlow,
    ) { prefs, dnsSnap, accountBundle, counts, syncStatus ->
        val rootTheme = prefs.rootTheme
        val signedInUser = accountBundle.signedInUser
        val activeAccount = accountBundle.accounts.firstOrNull { account ->
            if (!accountBundle.activeAccountKey.isNullOrBlank()) {
                account.accountKey == accountBundle.activeAccountKey
            } else {
                account.login.equals(accountBundle.activeAccountLogin, ignoreCase = true)
            }
        }
        val displayState = SettingsDisplayState(
            zenMode = rootTheme.zenMode,
            themeMode = rootTheme.themeMode,
            pureBlackDarkMode = rootTheme.pureBlackDarkMode,
            hideStatusBar = rootTheme.hideStatusBar,
            dynamicColor = rootTheme.dynamicColor,
            themeContrast = rootTheme.themeContrast,
            reducedMotionEnabled = rootTheme.reducedMotionEnabled,
            hapticFeedbackEnabled = rootTheme.hapticFeedbackEnabled,
            defaultStartTab = rootTheme.defaultStartTab,
            appLanguageTag = prefs.appLanguageTag,
            svgDarkModeAdaptation = rootTheme.svgDarkModeAdaptation,
            codeTheme = rootTheme.codeTheme,
            codeFontSizeSp = prefs.codeFontSizeSp,
            codeWordWrapDefault = prefs.codeWordWrapDefault,
            openLinksInCustomTabs = rootTheme.openLinksInCustomTabs,
            backgroundSyncEnabled = prefs.backgroundSyncEnabled,
            backgroundSyncIntervalMinutes = prefs.backgroundSyncIntervalMinutes,
            isSyncing = syncStatus.isSyncing,
            isReplayingPending = syncStatus.isReplayingPending,
            pendingActionsCount = counts.pendingActionsCount,
            cachedRepoCount = counts.cachedRepoCount,
            cachedPrCount = counts.cachedPrCount,
            unreadNotificationCount = counts.unreadNotificationCount,
            dohEnabled = prefs.dohEnabled,
            sniDisguiseEnabled = prefs.sniDisguiseEnabled,
            dnsOnlyMode = prefs.dnsOnlyMode,
            dnsAutoRefreshEnabled = prefs.dnsAutoRefreshEnabled,
            dnsAutoRefreshIntervalMinutes = prefs.dnsAutoRefreshIntervalMinutes,
            dnsSnapshot = dnsSnap.copy(
                dnsOnlyMode = prefs.dnsOnlyMode,
                autoRefreshEnabled = prefs.dnsAutoRefreshEnabled,
                autoRefreshIntervalMinutes = prefs.dnsAutoRefreshIntervalMinutes,
            ),
            activeHost = accountBundle.activeHost,
            activeApiBaseUrl = accountBundle.activeApiBaseUrl,
            biometricLockEnabled = prefs.biometricLockEnabled,
            biometricLockTimeoutSeconds = prefs.biometricLockTimeoutSeconds,
            privacyScreenEnabled = prefs.privacyScreenEnabled,
            cacheStorageStats = syncStatus.cacheStorageStats,
            activeAccountLogin = accountBundle.activeAccountLogin ?: signedInUser?.login,
            activeAccountDisplayName = signedInUser?.name?.takeIf { it.isNotBlank() }
                ?: activeAccount?.displayName,
            activeAccountAvatarUrl = signedInUser?.avatarUrl?.takeIf { it.isNotBlank() }
                ?: activeAccount?.avatarUrl,
            accountCount = accountBundle.accounts.size.coerceAtLeast(if (signedInUser != null) 1 else 0),
            savedRepliesCount = counts.savedRepliesCount,
        )
        SettingsRouteUiState(
            displayState = displayState,
            signedInUser = signedInUser,
            accounts = accountBundle.accounts,
            activeAccountLogin = accountBundle.activeAccountLogin,
            activeAccountKey = accountBundle.activeAccountKey,
            statusMessage = syncStatus.statusMessage,
        )
    }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = run {
                val initialUser = (authRepository.authState.value as? AuthState.SignedIn)?.user
                val initialAccounts = userPreferences.accounts.value
                val initialLogin = userPreferences.activeAccountLogin.value ?: initialUser?.login
                SettingsRouteUiState(
                    displayState = defaultSettingsDisplayState(
                        activeAccountLogin = initialLogin,
                        activeAccountDisplayName = initialUser?.name?.takeIf { it.isNotBlank() },
                        activeAccountAvatarUrl = initialUser?.avatarUrl?.takeIf { it.isNotBlank() },
                        accountCount = initialAccounts.size.coerceAtLeast(if (initialUser != null) 1 else 0),
                    ),
                    signedInUser = initialUser,
                    accounts = initialAccounts,
                    activeAccountLogin = initialLogin,
                    activeAccountKey = userPreferences.activeAccountKey.value,
                )
            },
        )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
            LitHubWidgetUpdater.updateAll(appContext)
        }
    }

    fun selectCodeTheme(theme: CodeTheme) {
        viewModelScope.launch {
            repository.setCodeTheme(theme)
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDynamicColor(enabled)
        }
    }

    fun refreshCacheStats() {
        viewModelScope.launch {
            cacheStorageStats.value = repository.getCacheStorageStats()
        }
    }

    fun syncNow() {
        if (isSyncing.value) return
        viewModelScope.launch {
            isSyncing.value = true
            try {
                liveUpdateManager.showSyncProgress(
                    stepLabel = "Fetching notifications, PRs, and repos…",
                    progress = 25,
                )
                val result = repository.refreshAll()
                LitHubWidgetUpdater.updateAll(appContext)
                liveUpdateManager.showSyncProgress(
                    stepLabel = if (result.isSuccess) "Everything is up to date" else "Sync encountered an error",
                    progress = 100,
                    isCompleted = true,
                    isSuccess = result.isSuccess,
                )
                statusMessage.value = if (result.isSuccess) "Synced" else "Sync failed"
            } finally {
                isSyncing.value = false
            }
        }
    }

    fun switchAccount(login: String, host: String? = null, onSwitched: () -> Unit = {}) {
        val targetKey = host?.takeIf { it.isNotBlank() }
            ?.let { "${StoredAccount.normalizeHostKey(it)}/${login.trim().lowercase()}" }
        val currentKey = userPreferences.activeAccountKey.value
        if (targetKey != null && targetKey == currentKey) return
        if (targetKey == null && login.equals(userPreferences.activeAccountLogin.value, ignoreCase = true)) return

        viewModelScope.launch {
            isSyncing.value = true
            try {
                val switched = authRepository.switchAccount(login = login, host = host)
                if (switched) {
                    LitHubWidgetUpdater.updateAll(appContext)
                    statusMessage.value = "Switched to @$login"
                    onSwitched()
                }
            } finally {
                isSyncing.value = false
            }
        }
    }

    fun removeAccount(login: String, host: String? = null, onRemoved: () -> Unit = {}) {
        viewModelScope.launch {
            val previousActiveKey = userPreferences.activeAccountKey.value
            val removed = authRepository.removeAccount(login = login, host = host)
            if (!removed) return@launch

            val nextActiveKey = userPreferences.activeAccountKey.value
            val nextActiveLogin = userPreferences.activeAccountLogin.value
            when {
                nextActiveKey == null -> {
                    LitHubWidgetUpdater.updateAll(appContext)
                }
                nextActiveKey != previousActiveKey && !nextActiveLogin.isNullOrBlank() -> {
                    LitHubWidgetUpdater.updateAll(appContext)
                    statusMessage.value = "Switched to @$nextActiveLogin"
                }
                else -> {
                    statusMessage.value = "Removed @$login"
                }
            }
            onRemoved()
        }
    }

    fun clearLocalCache() {
        viewModelScope.launch {
            repository.clearLocalData()
            cacheStorageStats.value = repository.getCacheStorageStats()
            LitHubWidgetUpdater.updateAll(appContext)
            statusMessage.value = "Local cache cleared"
        }
    }

    fun signOut(onSignedOut: () -> Unit = {}) {
        val activeKey = userPreferences.activeAccountKey.value
        val activeAccount = userPreferences.accounts.value.firstOrNull { account ->
            if (!activeKey.isNullOrBlank()) {
                account.accountKey == activeKey
            } else {
                account.login.equals(userPreferences.activeAccountLogin.value, ignoreCase = true)
            }
        }
        val activeLogin = activeAccount?.login
            ?: userPreferences.activeAccountLogin.value
            ?: uiState.value.signedInUser?.login
        if (!activeLogin.isNullOrBlank() && userPreferences.accounts.value.size > 1) {
            removeAccount(login = activeLogin, host = activeAccount?.host, onRemoved = onSignedOut)
        } else {
            viewModelScope.launch {
                authRepository.signOut()
                LitHubWidgetUpdater.updateAll(appContext)
                onSignedOut()
            }
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setBiometricLockEnabled(enabled)
        }
    }

    fun setBiometricLockTimeoutSeconds(seconds: Int) {
        viewModelScope.launch {
            userPreferences.setBiometricLockTimeoutSeconds(seconds)
        }
    }

    fun setPrivacyScreenEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setPrivacyScreenEnabled(enabled)
        }
    }

    fun setBackgroundSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setBackgroundSyncEnabled(enabled)
            if (enabled) {
                val interval = userPreferences.getBackgroundSyncIntervalMinutes()
                syncScheduler.schedulePeriodicSync(intervalMinutes = interval, replaceExisting = true)
            } else {
                syncScheduler.cancelPeriodicSync()
            }
        }
    }

    fun setBackgroundSyncIntervalMinutes(minutes: Int) {
        viewModelScope.launch {
            val clamped = minutes.coerceAtLeast(15)
            userPreferences.setBackgroundSyncIntervalMinutes(clamped)
            if (userPreferences.getBackgroundSyncEnabled()) {
                syncScheduler.schedulePeriodicSync(intervalMinutes = clamped, replaceExisting = true)
            }
        }
    }

    fun replayPendingActions() {
        if (isReplayingPending.value) return
        viewModelScope.launch {
            isReplayingPending.value = true
            val result = try {
                repository.replayPendingActions()
            } finally {
                isReplayingPending.value = false
            }
            statusMessage.value = result.fold(
                onSuccess = { count ->
                    when {
                        count <= 0 -> "No pending actions to sync"
                        count == 1 -> "Synced 1 pending action"
                        else -> "Synced $count pending actions"
                    }
                },
                onFailure = { "Failed to sync pending actions" },
            )
        }
    }

    fun setAppLanguageTag(tag: String) {
        viewModelScope.launch {
            userPreferences.setAppLanguageTag(tag)
        }
    }

    fun setCodeFontSizeSp(sizeSp: Int) {
        viewModelScope.launch {
            userPreferences.setCodeFontSizeSp(sizeSp.coerceIn(11, 18))
        }
    }

    fun setCodeWordWrapDefault(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setCodeWordWrapDefault(enabled)
        }
    }

    fun setDohEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setDohEnabled(enabled)
            networkAccelerationController.onSettingsChanged()
            if (enabled && userPreferences.getDnsAutoRefreshEnabled()) {
                dnsOptimizationScheduler.schedulePeriodicRefresh(
                    intervalMinutes = userPreferences.getDnsAutoRefreshIntervalMinutes(),
                    replaceExisting = false,
                )
            } else {
                dnsOptimizationScheduler.cancelPeriodicRefresh()
            }
        }
    }

    fun setSniDisguiseEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setSniDisguiseEnabled(enabled)
            networkAccelerationController.onSettingsChanged()
        }
    }

    fun refreshDnsNodes() {
        if (dohGitHubDns.snapshotFlow.value.isRefreshing) return
        viewModelScope.launch {
            val dnsOnly = userPreferences.getDnsOnlyMode()
            val result = runCatching {
                val snapshot = gitHubIpOptimizer.refreshAndOptimize(dnsOnlyMode = dnsOnly)
                userPreferences.setDnsOptimizationSnapshotJson(dohGitHubDns.exportSnapshotJson(snapshot))
                snapshot
            }
            statusMessage.value = result.fold(
                onSuccess = { snap ->
                    val fastlyPart = snap.fastlyBestRttMs?.let { "Fastly ${it}ms" }
                    val corePart = snap.coreBestRttMs?.let { "Core ${it}ms" }
                    val summary = listOfNotNull(fastlyPart, corePart).joinToString(" · ")
                    if (snap.dnsOnlyMode) {
                        "DNS records refreshed"
                    } else if (summary.isNotEmpty()) {
                        "Optimized · $summary"
                    } else {
                        "DNS nodes refreshed"
                    }
                },
                onFailure = { "DNS optimization failed" },
            )
        }
    }

    fun setDnsOnlyMode(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setDnsOnlyMode(enabled)
            dohGitHubDns.updateMetadata(dnsOnlyMode = enabled)
            if (enabled) {
                dohGitHubDns.clearPreferredNodes()
            }
            networkAccelerationController.onSettingsChanged()
            val snapshot = gitHubIpOptimizer.refreshAndOptimize(dnsOnlyMode = enabled)
            userPreferences.setDnsOptimizationSnapshotJson(dohGitHubDns.exportSnapshotJson(snapshot))
        }
    }

    fun setDnsAutoRefreshEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setDnsAutoRefreshEnabled(enabled)
            dohGitHubDns.updateMetadata(autoRefreshEnabled = enabled)
            if (enabled && userPreferences.isDohEnabled) {
                val interval = userPreferences.getDnsAutoRefreshIntervalMinutes()
                dnsOptimizationScheduler.schedulePeriodicRefresh(intervalMinutes = interval, replaceExisting = true)
            } else {
                dnsOptimizationScheduler.cancelPeriodicRefresh()
            }
        }
    }

    fun setDnsAutoRefreshIntervalMinutes(minutes: Int) {
        viewModelScope.launch {
            val clamped = minutes.coerceAtLeast(DnsOptimizationSnapshot.MIN_AUTO_REFRESH_INTERVAL_MINUTES)
            userPreferences.setDnsAutoRefreshIntervalMinutes(clamped)
            dohGitHubDns.updateMetadata(autoRefreshIntervalMinutes = clamped)
            if (userPreferences.isDohEnabled && userPreferences.getDnsAutoRefreshEnabled()) {
                dnsOptimizationScheduler.schedulePeriodicRefresh(intervalMinutes = clamped, replaceExisting = true)
            }
        }
    }

    fun copyDnsNodeIps(host: String, ipsText: String) {
        val clipboard = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(host, ipsText))
        statusMessage.value = "Copied $host IPs"
    }

    fun setPureBlackDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setPureBlackDarkMode(enabled)
        }
    }

    fun setHideStatusBar(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setHideStatusBar(enabled)
        }
    }

    fun setSvgDarkModeAdaptation(mode: String) {
        viewModelScope.launch {
            userPreferences.setSvgDarkModeAdaptation(mode)
        }
    }

    fun setHapticFeedbackEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setHapticFeedbackEnabled(enabled)
        }
    }

    fun setOpenLinksInCustomTabs(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setOpenLinksInCustomTabs(enabled)
        }
    }

    fun setReducedMotionEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setReducedMotionEnabled(enabled)
        }
    }

    fun setThemeContrast(contrast: String) {
        viewModelScope.launch {
            userPreferences.setThemeContrast(contrast)
        }
    }

    fun setDefaultStartTab(tab: String) {
        viewModelScope.launch {
            userPreferences.setDefaultStartTab(tab)
        }
    }

    fun setZenModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setZenModeEnabled(enabled)
        }
    }

    fun setZenHideSocialMetrics(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setZenHideSocialMetrics(enabled)
        }
    }

    fun setZenMinimalistUi(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setZenMinimalistUi(enabled)
        }
    }

    fun setZenImmersiveReading(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setZenImmersiveReading(enabled)
        }
    }

    fun setZenFocusFiltering(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setZenFocusFiltering(enabled)
        }
    }

    fun applyZenPreset(config: ZenModeConfig) {
        viewModelScope.launch {
            userPreferences.setZenModeConfig(config)
        }
    }
}
