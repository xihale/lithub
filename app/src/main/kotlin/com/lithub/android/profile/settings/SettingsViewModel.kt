package com.lithub.android.profile.settings

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.R
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.ProfilePrefsSnapshot
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.designsystem.component.copyTextToClipboard
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CacheStorageStats
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.DnsOptimizationSnapshot
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.OfflinePendingAction
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKind
import com.lithub.android.core.model.WorkingHoursConfig
import com.lithub.android.core.model.ZenModeConfig
import com.lithub.android.core.network.DohGitHubDns
import com.lithub.android.core.network.GitHubIpOptimizer
import com.lithub.android.core.network.NetworkAccelerationController
import com.lithub.android.notification.LitHubLiveUpdateManager
import com.lithub.android.profile.AccountPreferencesSource
import com.lithub.android.profile.DataStoreAccountPreferencesSource
import com.lithub.android.profile.ProfileAccountCoordinator
import com.lithub.android.widget.LitHubWidgetUpdater
import com.lithub.android.worker.DnsOptimizationScheduler
import com.lithub.android.worker.LitHubSyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import javax.inject.Inject

@Immutable
data class SettingsRouteUiState(
    val displayState: SettingsDisplayState = defaultSettingsDisplayState(),
    val signedInUser: GitHubUser? = null,
    val accounts: List<StoredAccount> = emptyList(),
    val activeAccountLogin: String? = null,
    val activeAccountKey: String? = null,
    val statusMessage: UiText? = null,
)

private fun defaultSettingsDisplayState(
    activeAccountLogin: String? = null,
    activeAccountDisplayName: String? = null,
    activeAccountAvatarUrl: String? = null,
    accountCount: Int = 0,
): SettingsDisplayState =
    SettingsDisplayState(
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
        workingHours = WorkingHoursConfig.Default,
        alertReasons = WorkingHoursConfig.DEFAULT_ALERT_REASONS,
        isSyncing = false,
        isReplayingPending = false,
        pendingActionsCount = 0,
        failedActionsCount = 0,
        offlineQueueActions = emptyList(),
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

internal interface DnsPreferencesSource {
    suspend fun getDnsOnlyMode(): Boolean

    suspend fun setDnsOnlyMode(enabled: Boolean)

    suspend fun setDnsOptimizationSnapshotJson(snapshotJson: String)
}

private class DataStoreDnsPreferencesSource(
    private val userPreferences: UserPreferencesDataStore,
) : DnsPreferencesSource {
    override suspend fun getDnsOnlyMode(): Boolean = userPreferences.getDnsOnlyMode()

    override suspend fun setDnsOnlyMode(enabled: Boolean) {
        userPreferences.setDnsOnlyMode(enabled)
    }

    override suspend fun setDnsOptimizationSnapshotJson(snapshotJson: String) {
        userPreferences.setDnsOptimizationSnapshotJson(snapshotJson)
    }
}

private data class SettingsCountsBundle(
    val cachedRepoCount: Int,
    val cachedPrCount: Int,
    val unreadNotificationCount: Int,
    val savedRepliesCount: Int,
    val pendingActionsCount: Int,
    val failedActionsCount: Int,
    val offlineQueueActions: List<OfflinePendingAction>,
)

private data class SettingsSyncStatusBundle(
    val isSyncing: Boolean,
    val isReplayingPending: Boolean,
    val statusMessage: UiText?,
    val cacheStorageStats: CacheStorageStats,
)

@HiltViewModel
class SettingsViewModel
    @VisibleForTesting
    internal constructor(
        private val appContext: Context?,
        private val repository: LitHubRepository,
        private val authRepository: AuthRepository,
        private val userPreferences: UserPreferencesDataStore?,
        private val accountPrefs: AccountPreferencesSource,
        private val profilePrefsSnapshotFlow: Flow<ProfilePrefsSnapshot>,
        private val liveUpdateManager: LitHubLiveUpdateManager?,
        private val syncScheduler: LitHubSyncScheduler?,
        private val dnsOptimizationScheduler: DnsOptimizationScheduler?,
        private val dohGitHubDns: DohGitHubDns?,
        private val gitHubIpOptimizer: GitHubIpOptimizer?,
        private val networkAccelerationController: NetworkAccelerationController?,
        private val dnsSnapshotFlow: StateFlow<DnsOptimizationSnapshot>,
        private val customScope: CoroutineScope?,
        private val computeDispatcher: CoroutineDispatcher,
    ) : ViewModel() {
        @Inject
        constructor(
            @ApplicationContext appContext: Context,
            repository: LitHubRepository,
            authRepository: AuthRepository,
            userPreferences: UserPreferencesDataStore,
            liveUpdateManager: LitHubLiveUpdateManager,
            syncScheduler: LitHubSyncScheduler,
            dnsOptimizationScheduler: DnsOptimizationScheduler,
            dohGitHubDns: DohGitHubDns,
            gitHubIpOptimizer: GitHubIpOptimizer,
            networkAccelerationController: NetworkAccelerationController,
        ) : this(
            appContext = appContext,
            repository = repository,
            authRepository = authRepository,
            userPreferences = userPreferences,
            accountPrefs = DataStoreAccountPreferencesSource(userPreferences),
            profilePrefsSnapshotFlow = userPreferences.profilePrefsSnapshot,
            liveUpdateManager = liveUpdateManager,
            syncScheduler = syncScheduler,
            dnsOptimizationScheduler = dnsOptimizationScheduler,
            dohGitHubDns = dohGitHubDns,
            gitHubIpOptimizer = gitHubIpOptimizer,
            networkAccelerationController = networkAccelerationController,
            dnsSnapshotFlow = dohGitHubDns.snapshotFlow,
            customScope = null,
            computeDispatcher = Dispatchers.Default,
        )

        private val scope: CoroutineScope
            get() = customScope ?: viewModelScope

        private val isReplayingPending = MutableStateFlow(false)
        private val statusMessage = MutableStateFlow<UiText?>(null)
        private val cacheStorageStats = MutableStateFlow(CacheStorageStats())
        private var activeDnsJob: Job? = null
        private val defaultDnsPrefs: DnsPreferencesSource? = userPreferences?.let(::DataStoreDnsPreferencesSource)

        @VisibleForTesting
        internal var dnsPrefsOverride: DnsPreferencesSource? = null

        private val activeDnsPrefs: DnsPreferencesSource?
            get() = dnsPrefsOverride ?: defaultDnsPrefs

        private val accountCoordinator =
            ProfileAccountCoordinator(
                repository = repository,
                authRepository = authRepository,
                accountPrefs = accountPrefs,
                liveUpdateManager = liveUpdateManager,
                scope = scope,
                updateWidgets = ::updateWidgets,
                onStatusMessage = { message -> statusMessage.value = message },
            )

        private val accountBundleFlow = accountCoordinator.accountBundleFlow

        private suspend fun updateWidgets() {
            val ctx = appContext ?: return
            LitHubWidgetUpdater.updateAll(ctx)
        }

        suspend fun savePendingTrackedWidgetPreset(
            filter: TrackedFilter,
            kind: TrackedItemKind,
        ) {
            userPreferences?.savePendingTrackedWidgetPreset(filter = filter, kind = kind)
        }

        suspend fun clearPendingTrackedWidgetPreset() {
            userPreferences?.clearPendingTrackedWidgetPreset()
        }

        private val countsBundleFlow =
            combine(
                repository.observeRepoCount(),
                repository.observeActivePullRequestCount(),
                repository.observeUnreadNotificationCount(),
                repository.observeSavedReplyCount(),
                repository.observePendingActions(),
            ) { repoCount, prCount, unreadCount, savedRepliesCount, queueActions ->
                val pendingCount = queueActions.count { it.status == OfflinePendingAction.STATUS_PENDING }
                val failedCount = queueActions.count { it.status == OfflinePendingAction.STATUS_FAILED }
                SettingsCountsBundle(
                    cachedRepoCount = repoCount,
                    cachedPrCount = prCount,
                    unreadNotificationCount = unreadCount,
                    savedRepliesCount = savedRepliesCount,
                    pendingActionsCount = pendingCount,
                    failedActionsCount = failedCount,
                    offlineQueueActions = queueActions,
                )
            }

        private val syncStatusFlow =
            combine(
                accountCoordinator.isSyncing,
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

        val uiState: StateFlow<SettingsRouteUiState> =
            combine(
                profilePrefsSnapshotFlow,
                dnsSnapshotFlow,
                accountBundleFlow,
                countsBundleFlow,
                syncStatusFlow,
            ) { prefs, dnsSnap, accountBundle, counts, syncStatus ->
                val rootTheme = prefs.rootTheme
                val signedInUser = accountBundle.signedInUser
                val activeAccount =
                    accountBundle.accounts.firstOrNull { account ->
                        if (!accountBundle.activeAccountKey.isNullOrBlank()) {
                            account.accountKey == accountBundle.activeAccountKey
                        } else {
                            account.login.equals(accountBundle.activeAccountLogin, ignoreCase = true)
                        }
                    }
                val displayState =
                    SettingsDisplayState(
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
                        workingHours = prefs.workingHours,
                        alertReasons = prefs.alertReasons,
                        isSyncing = syncStatus.isSyncing,
                        isReplayingPending = syncStatus.isReplayingPending,
                        pendingActionsCount = counts.pendingActionsCount,
                        failedActionsCount = counts.failedActionsCount,
                        offlineQueueActions = counts.offlineQueueActions,
                        cachedRepoCount = counts.cachedRepoCount,
                        cachedPrCount = counts.cachedPrCount,
                        unreadNotificationCount = counts.unreadNotificationCount,
                        dohEnabled = prefs.dohEnabled,
                        sniDisguiseEnabled = prefs.sniDisguiseEnabled,
                        dnsOnlyMode = prefs.dnsOnlyMode,
                        dnsAutoRefreshEnabled = prefs.dnsAutoRefreshEnabled,
                        dnsAutoRefreshIntervalMinutes = prefs.dnsAutoRefreshIntervalMinutes,
                        dnsSnapshot =
                            dnsSnap.copy(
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
                        activeAccountDisplayName =
                            signedInUser?.name?.takeIf { it.isNotBlank() }
                                ?: activeAccount?.displayName,
                        activeAccountAvatarUrl =
                            signedInUser?.avatarUrl?.takeIf { it.isNotBlank() }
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
            }.flowOn(computeDispatcher)
                .distinctUntilChanged()
                .stateIn(
                    scope = scope,
                    started = SharingStarted.WhileSubscribed(5_000),
                    initialValue =
                        run {
                            val initialUser = (authRepository.authState.value as? AuthState.SignedIn)?.user
                            val initialAccounts = accountPrefs.accounts.value
                            val initialLogin = accountPrefs.activeAccountLogin.value ?: initialUser?.login
                            SettingsRouteUiState(
                                displayState =
                                    defaultSettingsDisplayState(
                                        activeAccountLogin = initialLogin,
                                        activeAccountDisplayName = initialUser?.name?.takeIf { it.isNotBlank() },
                                        activeAccountAvatarUrl = initialUser?.avatarUrl?.takeIf { it.isNotBlank() },
                                        accountCount =
                                            initialAccounts.size.coerceAtLeast(
                                                if (initialUser !=
                                                    null
                                                ) {
                                                    1
                                                } else {
                                                    0
                                                },
                                            ),
                                    ),
                                signedInUser = initialUser,
                                accounts = initialAccounts,
                                activeAccountLogin = initialLogin,
                                activeAccountKey = accountPrefs.activeAccountKey.value,
                            )
                        },
                )

        fun setThemeMode(mode: ThemeMode) {
            scope.launch {
                repository.setThemeMode(mode)
                updateWidgets()
            }
        }

        fun selectCodeTheme(theme: CodeTheme) {
            scope.launch {
                repository.setCodeTheme(theme)
            }
        }

        fun setDynamicColor(enabled: Boolean) {
            scope.launch {
                repository.setDynamicColor(enabled)
            }
        }

        fun refreshCacheStats() {
            scope.launch {
                cacheStorageStats.value = repository.getCacheStorageStats()
            }
        }

        fun syncNow() {
            accountCoordinator.syncNow()
        }

        fun switchAccount(
            login: String,
            host: String? = null,
            onSwitched: () -> Unit = {},
        ) {
            accountCoordinator.switchAccount(
                login = login,
                host = host,
                onSwitched = onSwitched,
            )
        }

        fun removeAccount(
            login: String,
            host: String? = null,
            onRemoved: () -> Unit = {},
        ) {
            accountCoordinator.removeAccount(
                login = login,
                host = host,
                onRemoved = onRemoved,
            )
        }

        fun clearLocalCache() {
            scope.launch {
                repository.clearLocalData()
                cacheStorageStats.value = repository.getCacheStorageStats()
                updateWidgets()
                statusMessage.value = UiText.StringResource(R.string.settings_status_cache_cleared)
            }
        }

        fun signOut(onSignedOut: () -> Unit = {}) {
            val activeKey = accountPrefs.activeAccountKey.value
            val activeAccount =
                accountPrefs.accounts.value.firstOrNull { account ->
                    if (!activeKey.isNullOrBlank()) {
                        account.accountKey == activeKey
                    } else {
                        account.login.equals(accountPrefs.activeAccountLogin.value, ignoreCase = true)
                    }
                }
            val activeLogin =
                activeAccount?.login
                    ?: accountPrefs.activeAccountLogin.value
                    ?: uiState.value.signedInUser?.login
            if (!activeLogin.isNullOrBlank() && accountPrefs.accounts.value.size > 1) {
                removeAccount(login = activeLogin, host = activeAccount?.host, onRemoved = onSignedOut)
            } else {
                scope.launch {
                    authRepository.signOut()
                    updateWidgets()
                    onSignedOut()
                }
            }
        }

        fun clearStatusMessage() {
            statusMessage.value = null
        }

        fun setBiometricLockEnabled(enabled: Boolean) {
            scope.launch {
                userPreferences?.setBiometricLockEnabled(enabled)
            }
        }

        fun setBiometricLockTimeoutSeconds(seconds: Int) {
            scope.launch {
                userPreferences?.setBiometricLockTimeoutSeconds(seconds)
            }
        }

        fun setPrivacyScreenEnabled(enabled: Boolean) {
            scope.launch {
                userPreferences?.setPrivacyScreenEnabled(enabled)
            }
        }

        fun setBackgroundSyncEnabled(enabled: Boolean) {
            scope.launch {
                val prefs = userPreferences ?: return@launch
                prefs.setBackgroundSyncEnabled(enabled)
                if (enabled) {
                    val interval = prefs.getBackgroundSyncIntervalMinutes()
                    syncScheduler?.schedulePeriodicSync(intervalMinutes = interval, replaceExisting = true)
                } else {
                    syncScheduler?.cancelPeriodicSync()
                }
            }
        }

        fun setBackgroundSyncIntervalMinutes(minutes: Int) {
            scope.launch {
                val prefs = userPreferences ?: return@launch
                val clamped = minutes.coerceAtLeast(15)
                prefs.setBackgroundSyncIntervalMinutes(clamped)
                if (prefs.getBackgroundSyncEnabled()) {
                    syncScheduler?.schedulePeriodicSync(intervalMinutes = clamped, replaceExisting = true)
                }
            }
        }

        fun setWorkingHoursEnabled(enabled: Boolean) {
            scope.launch {
                val prefs = userPreferences ?: return@launch
                val current = prefs.getWorkingHoursConfig()
                prefs.setWorkingHoursConfig(current.copy(enabled = enabled))
            }
        }

        fun toggleWorkingHoursDay(day: DayOfWeek) {
            scope.launch {
                val prefs = userPreferences ?: return@launch
                val current = prefs.getWorkingHoursConfig()
                val updatedDays =
                    if (day in current.activeDays) {
                        current.activeDays - day
                    } else {
                        current.activeDays + day
                    }
                prefs.setWorkingHoursConfig(current.copy(activeDays = updatedDays))
            }
        }

        fun setWorkingHoursStartMinute(minuteOfDay: Int) {
            scope.launch {
                val prefs = userPreferences ?: return@launch
                val current = prefs.getWorkingHoursConfig()
                prefs.setWorkingHoursConfig(
                    current.copy(
                        startMinuteOfDay = minuteOfDay.coerceIn(0, WorkingHoursConfig.MAX_MINUTE_OF_DAY),
                    ),
                )
            }
        }

        fun setWorkingHoursEndMinute(minuteOfDay: Int) {
            scope.launch {
                val prefs = userPreferences ?: return@launch
                val current = prefs.getWorkingHoursConfig()
                prefs.setWorkingHoursConfig(
                    current.copy(
                        endMinuteOfDay = minuteOfDay.coerceIn(0, WorkingHoursConfig.MAX_MINUTE_OF_DAY),
                    ),
                )
            }
        }

        fun setDeferredDigestEnabled(enabled: Boolean) {
            scope.launch {
                val prefs = userPreferences ?: return@launch
                val current = prefs.getWorkingHoursConfig()
                prefs.setWorkingHoursConfig(current.copy(deferredDigestEnabled = enabled))
            }
        }

        fun setSecurityAlertsBypassWorkingHours(enabled: Boolean) {
            scope.launch {
                val prefs = userPreferences ?: return@launch
                val current = prefs.getWorkingHoursConfig()
                prefs.setWorkingHoursConfig(current.copy(securityAlertsBypassWorkingHours = enabled))
            }
        }

        fun setAlertReasonEnabled(
            reason: NotificationReason,
            enabled: Boolean,
        ) {
            scope.launch {
                val prefs = userPreferences ?: return@launch
                val current = prefs.getAlertReasons()
                val updated = if (enabled) current + reason else current - reason
                prefs.setAlertReasons(updated)
            }
        }

        fun replayPendingActions() {
            if (isReplayingPending.value) return
            scope.launch {
                isReplayingPending.value = true
                val result =
                    try {
                        repository.replayPendingActions()
                    } finally {
                        isReplayingPending.value = false
                    }
                statusMessage.value =
                    result.fold(
                        onSuccess = { count ->
                            if (count <= 0) {
                                UiText.StringResource(R.string.settings_status_no_pending_actions)
                            } else {
                                UiText.PluralResource(
                                    R.plurals.settings_status_synced_pending_actions,
                                    count,
                                    count,
                                )
                            }
                        },
                        onFailure = { UiText.StringResource(R.string.settings_status_sync_pending_failed) },
                    )
            }
        }

        fun retryFailedAction(actionId: Long) {
            if (isReplayingPending.value) return
            scope.launch {
                isReplayingPending.value = true
                val result =
                    try {
                        repository.retryFailedAction(actionId)
                    } finally {
                        isReplayingPending.value = false
                    }
                statusMessage.value =
                    result.fold(
                        onSuccess = { synced ->
                            if (synced > 0) {
                                UiText.StringResource(R.string.settings_status_retried_failed_action)
                            } else {
                                UiText.StringResource(R.string.settings_status_queued_failed_action)
                            }
                        },
                        onFailure = { UiText.StringResource(R.string.settings_status_retry_action_failed) },
                    )
            }
        }

        fun retryAllFailedActions() {
            if (isReplayingPending.value) return
            scope.launch {
                isReplayingPending.value = true
                val result =
                    try {
                        repository.retryAllFailedActions()
                    } finally {
                        isReplayingPending.value = false
                    }
                statusMessage.value =
                    result.fold(
                        onSuccess = { synced ->
                            if (synced <= 0) {
                                UiText.StringResource(R.string.settings_status_queued_failed_actions)
                            } else {
                                UiText.PluralResource(
                                    R.plurals.settings_status_retried_actions,
                                    synced,
                                    synced,
                                )
                            }
                        },
                        onFailure = { UiText.StringResource(R.string.settings_status_retry_actions_failed) },
                    )
            }
        }

        fun discardOfflineAction(actionId: Long) {
            scope.launch {
                val result = repository.discardPendingAction(actionId)
                statusMessage.value =
                    result.fold(
                        onSuccess = { UiText.StringResource(R.string.settings_status_discarded_action) },
                        onFailure = { UiText.StringResource(R.string.settings_status_discard_action_failed) },
                    )
            }
        }

        fun discardAllFailedActions() {
            scope.launch {
                val result = repository.discardAllFailedActions()
                statusMessage.value =
                    result.fold(
                        onSuccess = { count ->
                            if (count <= 0) {
                                UiText.StringResource(R.string.settings_status_no_failed_actions_to_discard)
                            } else {
                                UiText.PluralResource(
                                    R.plurals.settings_status_discarded_failed_actions,
                                    count,
                                    count,
                                )
                            }
                        },
                        onFailure = { UiText.StringResource(R.string.settings_status_discard_failed_actions_failed) },
                    )
            }
        }

        fun setAppLanguageTag(tag: String) {
            scope.launch {
                userPreferences?.setAppLanguageTag(tag)
            }
        }

        fun setCodeFontSizeSp(sizeSp: Int) {
            scope.launch {
                userPreferences?.setCodeFontSizeSp(sizeSp.coerceIn(11, 18))
            }
        }

        fun setCodeWordWrapDefault(enabled: Boolean) {
            scope.launch {
                userPreferences?.setCodeWordWrapDefault(enabled)
            }
        }

        fun setDohEnabled(enabled: Boolean) {
            scope.launch {
                val prefs = userPreferences ?: return@launch
                prefs.setDohEnabled(enabled)
                networkAccelerationController?.onSettingsChanged()
                if (enabled && prefs.getDnsAutoRefreshEnabled()) {
                    dnsOptimizationScheduler?.schedulePeriodicRefresh(
                        intervalMinutes = prefs.getDnsAutoRefreshIntervalMinutes(),
                        replaceExisting = false,
                    )
                } else {
                    dnsOptimizationScheduler?.cancelPeriodicRefresh()
                }
            }
        }

        fun setSniDisguiseEnabled(enabled: Boolean) {
            scope.launch {
                userPreferences?.setSniDisguiseEnabled(enabled)
                networkAccelerationController?.onSettingsChanged()
            }
        }

        fun refreshDnsNodes() {
            val dns = dohGitHubDns ?: return
            val optimizer = gitHubIpOptimizer ?: return
            val prefs = activeDnsPrefs ?: return
            if (activeDnsJob?.isActive == true) return
            activeDnsJob =
                scope.launch {
                    val dnsOnly = prefs.getDnsOnlyMode()
                    val result =
                        runCatching {
                            val snapshot = optimizer.refreshAndOptimize(dnsOnlyMode = dnsOnly)
                            prefs.setDnsOptimizationSnapshotJson(dns.exportSnapshotJson(snapshot))
                            snapshot
                        }.onFailure { error ->
                            if (error is CancellationException) throw error
                        }
                    statusMessage.value =
                        result.fold(
                            onSuccess = { snap ->
                                val fastlyPart = snap.fastlyBestRttMs?.let { "Fastly ${it}ms" }
                                val corePart = snap.coreBestRttMs?.let { "Core ${it}ms" }
                                val summary = listOfNotNull(fastlyPart, corePart).joinToString(" · ")
                                if (snap.dnsOnlyMode) {
                                    UiText.StringResource(R.string.settings_status_dns_records_refreshed)
                                } else if (summary.isNotEmpty()) {
                                    UiText.StringResource(R.string.settings_status_dns_optimized_summary, summary)
                                } else {
                                    UiText.StringResource(R.string.settings_status_dns_nodes_refreshed)
                                }
                            },
                            onFailure = { UiText.StringResource(R.string.settings_status_dns_optimization_failed) },
                        )
                }
        }

        fun setDnsOnlyMode(enabled: Boolean) {
            activeDnsJob?.cancel()
            activeDnsJob =
                scope.launch {
                    val prefs = activeDnsPrefs ?: return@launch
                    val dns = dohGitHubDns ?: return@launch
                    val optimizer = gitHubIpOptimizer ?: return@launch
                    prefs.setDnsOnlyMode(enabled)
                    dns.updateMetadata(dnsOnlyMode = enabled)
                    if (enabled) {
                        dns.clearPreferredNodes()
                    }
                    networkAccelerationController?.onSettingsChanged()
                    val result =
                        runCatching {
                            val snapshot = optimizer.refreshAndOptimize(dnsOnlyMode = enabled)
                            prefs.setDnsOptimizationSnapshotJson(dns.exportSnapshotJson(snapshot))
                            snapshot
                        }.onFailure { error ->
                            if (error is CancellationException) throw error
                        }
                    if (result.isFailure) {
                        statusMessage.value = UiText.StringResource(R.string.settings_status_dns_optimization_failed)
                    }
                }
        }

        fun setDnsAutoRefreshEnabled(enabled: Boolean) {
            scope.launch {
                val prefs = userPreferences ?: return@launch
                prefs.setDnsAutoRefreshEnabled(enabled)
                dohGitHubDns?.updateMetadata(autoRefreshEnabled = enabled)
                if (enabled && prefs.isDohEnabled) {
                    val interval = prefs.getDnsAutoRefreshIntervalMinutes()
                    dnsOptimizationScheduler?.schedulePeriodicRefresh(
                        intervalMinutes = interval,
                        replaceExisting = true,
                    )
                } else {
                    dnsOptimizationScheduler?.cancelPeriodicRefresh()
                }
            }
        }

        fun setDnsAutoRefreshIntervalMinutes(minutes: Int) {
            scope.launch {
                val prefs = userPreferences ?: return@launch
                val clamped = minutes.coerceAtLeast(DnsOptimizationSnapshot.MIN_AUTO_REFRESH_INTERVAL_MINUTES)
                prefs.setDnsAutoRefreshIntervalMinutes(clamped)
                dohGitHubDns?.updateMetadata(autoRefreshIntervalMinutes = clamped)
                if (prefs.isDohEnabled && prefs.getDnsAutoRefreshEnabled()) {
                    dnsOptimizationScheduler?.schedulePeriodicRefresh(intervalMinutes = clamped, replaceExisting = true)
                }
            }
        }

        fun copyDnsNodeIps(
            host: String,
            ipsText: String,
        ) {
            val context = appContext ?: return
            val result = copyTextToClipboard(context = context, label = host, text = ipsText)
            statusMessage.value =
                if (result.copied) {
                    UiText.StringResource(R.string.settings_status_copied_dns_ips, host)
                } else {
                    UiText.StringResource(R.string.settings_status_copy_dns_ips_failed, host)
                }
        }

        fun setPureBlackDarkMode(enabled: Boolean) {
            scope.launch {
                userPreferences?.setPureBlackDarkMode(enabled)
            }
        }

        fun setHideStatusBar(enabled: Boolean) {
            scope.launch {
                userPreferences?.setHideStatusBar(enabled)
            }
        }

        fun setSvgDarkModeAdaptation(mode: String) {
            scope.launch {
                userPreferences?.setSvgDarkModeAdaptation(mode)
            }
        }

        fun setHapticFeedbackEnabled(enabled: Boolean) {
            scope.launch {
                userPreferences?.setHapticFeedbackEnabled(enabled)
            }
        }

        fun setOpenLinksInCustomTabs(enabled: Boolean) {
            scope.launch {
                userPreferences?.setOpenLinksInCustomTabs(enabled)
            }
        }

        fun setReducedMotionEnabled(enabled: Boolean) {
            scope.launch {
                userPreferences?.setReducedMotionEnabled(enabled)
            }
        }

        fun setThemeContrast(contrast: String) {
            scope.launch {
                userPreferences?.setThemeContrast(contrast)
            }
        }

        fun setDefaultStartTab(tab: String) {
            scope.launch {
                userPreferences?.setDefaultStartTab(tab)
            }
        }

        fun setZenModeEnabled(enabled: Boolean) {
            scope.launch {
                userPreferences?.setZenModeEnabled(enabled)
            }
        }

        fun setZenHideSocialMetrics(enabled: Boolean) {
            scope.launch {
                userPreferences?.setZenHideSocialMetrics(enabled)
            }
        }

        fun setZenMinimalistUi(enabled: Boolean) {
            scope.launch {
                userPreferences?.setZenMinimalistUi(enabled)
            }
        }

        fun setZenImmersiveReading(enabled: Boolean) {
            scope.launch {
                userPreferences?.setZenImmersiveReading(enabled)
            }
        }

        fun setZenFocusFiltering(enabled: Boolean) {
            scope.launch {
                userPreferences?.setZenFocusFiltering(enabled)
            }
        }

        fun applyZenPreset(config: ZenModeConfig) {
            scope.launch {
                userPreferences?.setZenModeConfig(config)
            }
        }
    }
