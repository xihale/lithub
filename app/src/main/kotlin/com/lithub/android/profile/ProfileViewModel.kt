package com.lithub.android.profile

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.network.NetworkAccelerationController
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CacheStorageStats
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.core.model.ZenModeConfig
import com.lithub.android.notification.LitHubLiveUpdateManager
import com.lithub.android.widget.LitHubWidgetUpdater
import com.lithub.android.worker.LitHubSyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

data class ProfileUiState(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val codeTheme: CodeTheme = CodeTheme.VITESSE,
    val dynamicColor: Boolean = false,
    val cacheStorageStats: CacheStorageStats = CacheStorageStats(),
    val authState: AuthState = AuthState.Restoring,
    val signedInUser: GitHubUser? = null,
    val accounts: List<StoredAccount> = emptyList(),
    val activeAccountLogin: String? = null,
    val activeAccountKey: String? = null,
    val profileDetail: UserProfileDetail? = null,
    val recentRepos: List<RepoSummary> = emptyList(),
    val activePullRequests: List<PullRequestDetail> = emptyList(),
    val recentEvents: List<GitHubEventItem> = emptyList(),
    val contributionCalendar: ContributionCalendar = ContributionCalendar(),
    val isLoadingActivity: Boolean = false,
    val cachedRepoCount: Int = 0,
    val cachedPrCount: Int = 0,
    val unreadNotificationCount: Int = 0,
    val isSyncing: Boolean = false,
    val isReplayingPending: Boolean = false,
    val statusMessage: String? = null,
    val biometricLockEnabled: Boolean = false,
    val biometricLockTimeoutSeconds: Int = 60,
    val privacyScreenEnabled: Boolean = false,
    val backgroundSyncEnabled: Boolean = true,
    val backgroundSyncIntervalMinutes: Int = 30,
    val pendingActionsCount: Int = 0,
    val appLanguageTag: String = "",
    val codeFontSizeSp: Int = 13,
    val codeWordWrapDefault: Boolean = false,
    val savedReplies: List<SavedReply> = emptyList(),
    val dohEnabled: Boolean = true,
    val sniDisguiseEnabled: Boolean = true,
    val pureBlackDarkMode: Boolean = false,
    val svgDarkModeAdaptation: String = UserPreferencesDataStore.SVG_ADAPTATION_AUTO,
    val hapticFeedbackEnabled: Boolean = true,
    val openLinksInCustomTabs: Boolean = true,
    val reducedMotionEnabled: Boolean = false,
    val themeContrast: String = UserPreferencesDataStore.CONTRAST_STANDARD,
    val defaultStartTab: String = UserPreferencesDataStore.START_TAB_TODAY,
    val zenMode: ZenModeConfig = ZenModeConfig.Default,
    val activeHost: String = StoredAccount.DEFAULT_HOST,
    val activeApiBaseUrl: String = StoredAccount.DEFAULT_API_BASE_URL,
)

private data class ExperiencePrefsBundle(
    val pureBlackDarkMode: Boolean,
    val svgDarkModeAdaptation: String,
    val hapticFeedbackEnabled: Boolean,
    val openLinksInCustomTabs: Boolean,
    val reducedMotionEnabled: Boolean,
)

private data class NavigationAndContrastBundle(
    val themeContrast: String,
    val defaultStartTab: String,
)

private data class SecurityAndSyncBundle(
    val biometricLockEnabled: Boolean,
    val biometricLockTimeoutSeconds: Int,
    val privacyScreenEnabled: Boolean,
    val backgroundSyncEnabled: Boolean,
    val backgroundSyncIntervalMinutes: Int,
)

private data class ReadingAndLocalBundle(
    val appLanguageTag: String,
    val codeFontSizeSp: Int,
    val codeWordWrapDefault: Boolean,
    val savedReplies: List<SavedReply>,
    val pendingActionsCount: Int,
)

private data class SyncStatusBundle(
    val isSyncing: Boolean,
    val isReplayingPending: Boolean,
    val statusMessage: String?,
    val cacheStorageStats: CacheStorageStats,
)

private data class ProfileMetaBundle(
    val cachedRepoCount: Int,
    val cachedPrCount: Int,
    val activePullRequests: List<PullRequestDetail>,
    val unreadNotificationCount: Int,
    val recentRepos: List<RepoSummary>,
)

private data class ProfileRemoteBundle(
    val profileDetail: UserProfileDetail?,
    val recentEvents: List<GitHubEventItem>,
    val contributionCalendar: ContributionCalendar,
    val isLoadingActivity: Boolean,
)

private data class AccountBundle(
    val authState: AuthState,
    val signedInUser: GitHubUser?,
    val accounts: List<StoredAccount>,
    val activeAccountLogin: String?,
    val activeAccountKey: String?,
    val activeHost: String,
    val activeApiBaseUrl: String,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val repository: LitHubRepository,
    private val authRepository: AuthRepository,
    private val userPreferences: UserPreferencesDataStore,
    private val liveUpdateManager: LitHubLiveUpdateManager,
    private val syncScheduler: LitHubSyncScheduler,
    private val networkAccelerationController: NetworkAccelerationController,
) : ViewModel() {

    private val isSyncing = MutableStateFlow(false)
    private val isReplayingPending = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val cacheStorageStats = MutableStateFlow(CacheStorageStats())
    private val profileDetail = MutableStateFlow<UserProfileDetail?>(null)
    private val recentEvents = MutableStateFlow<List<GitHubEventItem>>(emptyList())
    private val contributionCalendar = MutableStateFlow(ContributionCalendar())
    private val isLoadingActivity = MutableStateFlow(false)
    private val profileFetchGeneration = AtomicLong(0L)
    private var profileFetchJob: Job? = null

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
        AccountBundle(
            authState = authState,
            signedInUser = effectiveUser,
            accounts = accounts,
            activeAccountLogin = activeAccount?.login ?: activeLogin ?: effectiveUser?.login,
            activeAccountKey = activeKey ?: activeAccount?.accountKey,
            activeHost = activeAccount?.host?.takeIf { it.isNotBlank() } ?: userPreferences.host,
            activeApiBaseUrl = activeAccount?.apiBaseUrl?.takeIf { it.isNotBlank() } ?: userPreferences.apiBaseUrl,
        )
    }

    init {
        viewModelScope.launch {
            userPreferences.getAccessToken()
        }
        viewModelScope.launch {
            accountBundleFlow
                .map { it.activeAccountKey to it.signedInUser?.login }
                .distinctUntilChanged()
                .collectLatest { (_, login) ->
                    if (login.isNullOrBlank()) {
                        clearRemoteProfileData()
                    } else {
                        clearRemoteProfileData()
                        fetchRemoteProfileData(login)
                    }
                }
        }
    }

    private fun clearRemoteProfileData() {
        profileFetchGeneration.incrementAndGet()
        profileFetchJob?.cancel()
        profileFetchJob = null
        profileDetail.value = null
        recentEvents.value = emptyList()
        contributionCalendar.value = ContributionCalendar()
        isLoadingActivity.value = false
    }

    private suspend fun fetchRemoteProfileData(login: String) {
        val generation = profileFetchGeneration.incrementAndGet()
        profileFetchJob?.cancel()
        isLoadingActivity.value = true
        val job = viewModelScope.launch {
            try {
                coroutineScope {
                    launch {
                        repository.getUserProfile(login)
                            .onSuccess { detail ->
                                if (generation == profileFetchGeneration.get()) {
                                    profileDetail.value = detail
                                }
                            }
                    }
                    launch {
                        repository.getUserContributionCalendar(login)
                            .onSuccess { calendar ->
                                if (generation == profileFetchGeneration.get()) {
                                    contributionCalendar.value = calendar
                                    userPreferences.saveCachedContributionCalendar(login, calendar)
                                }
                            }
                    }
                    launch {
                        repository.getUserPublicEvents(login)
                            .onSuccess { events ->
                                if (generation == profileFetchGeneration.get()) {
                                    recentEvents.value = events.take(4)
                                }
                            }
                    }
                }
            } finally {
                if (generation == profileFetchGeneration.get()) {
                    isLoadingActivity.value = false
                }
            }
        }
        profileFetchJob = job
        job.join()
    }

    private val recentReposFlow = combine(
        repository.observePinnedRepos(),
        repository.observeAllRepos(),
    ) { pinned, all ->
        val source = if (pinned.isNotEmpty()) pinned else all
        source.take(5)
    }

    private val metaBundleFlow = combine(
        repository.observeAllRepos().map { it.size },
        repository.observeActivePullRequests(),
        repository.observeNotifications().map { list -> list.count { it.isUnread && !it.isDone } },
        recentReposFlow,
    ) { repos, prs, unread, recent ->
        ProfileMetaBundle(
            cachedRepoCount = repos,
            cachedPrCount = prs.size,
            activePullRequests = prs.take(3),
            unreadNotificationCount = unread,
            recentRepos = recent,
        )
    }

    private val remoteBundleFlow = combine(
        profileDetail,
        recentEvents,
        contributionCalendar,
        isLoadingActivity,
    ) { detail, events, calendar, loadingActivity ->
        ProfileRemoteBundle(
            profileDetail = detail,
            recentEvents = events,
            contributionCalendar = calendar,
            isLoadingActivity = loadingActivity,
        )
    }

    private val themePrefsFlow = combine(
        repository.observeThemeMode(),
        repository.observeCodeTheme(),
        repository.observeDynamicColor(),
    ) { themeMode, codeTheme, dynamicColor -> Triple(themeMode, codeTheme, dynamicColor) }

    private val securityAndSyncFlow = combine(
        userPreferences.biometricLockEnabled,
        userPreferences.biometricLockTimeoutSeconds,
        userPreferences.privacyScreenEnabled,
        userPreferences.backgroundSyncEnabled,
        userPreferences.backgroundSyncIntervalMinutes,
    ) { biometricEnabled, biometricTimeout, privacyScreen, bgSyncEnabled, bgSyncInterval ->
        SecurityAndSyncBundle(
            biometricLockEnabled = biometricEnabled,
            biometricLockTimeoutSeconds = biometricTimeout,
            privacyScreenEnabled = privacyScreen,
            backgroundSyncEnabled = bgSyncEnabled,
            backgroundSyncIntervalMinutes = bgSyncInterval,
        )
    }

    private val readingAndLocalFlow = combine(
        userPreferences.appLanguageTag,
        userPreferences.codeFontSizeSp,
        userPreferences.codeWordWrapDefault,
        repository.observeSavedReplies(),
        repository.observePendingActions().map { it.size },
    ) { languageTag, codeFontSizeSp, wordWrap, savedReplies, pendingCount ->
        ReadingAndLocalBundle(
            appLanguageTag = languageTag,
            codeFontSizeSp = codeFontSizeSp,
            codeWordWrapDefault = wordWrap,
            savedReplies = savedReplies,
            pendingActionsCount = pendingCount,
        )
    }

    private val syncStatusFlow = combine(
        isSyncing,
        isReplayingPending,
        statusMessage,
        cacheStorageStats,
    ) { syncing, replaying, message, stats ->
        SyncStatusBundle(
            isSyncing = syncing,
            isReplayingPending = replaying,
            statusMessage = message,
            cacheStorageStats = stats,
        )
    }

    private val networkAccelFlow = combine(
        userPreferences.dohEnabled,
        userPreferences.sniDisguiseEnabled,
    ) { doh, sni -> doh to sni }

    private val experiencePrefsFlow = combine(
        userPreferences.pureBlackDarkMode,
        userPreferences.svgDarkModeAdaptation,
        userPreferences.hapticFeedbackEnabled,
        userPreferences.openLinksInCustomTabs,
        userPreferences.reducedMotionEnabled,
    ) { pureBlack, svgMode, haptics, customTabs, reducedMotion ->
        ExperiencePrefsBundle(
            pureBlackDarkMode = pureBlack,
            svgDarkModeAdaptation = svgMode,
            hapticFeedbackEnabled = haptics,
            openLinksInCustomTabs = customTabs,
            reducedMotionEnabled = reducedMotion,
        )
    }

    private val navigationAndContrastFlow = combine(
        userPreferences.themeContrast,
        userPreferences.defaultStartTab,
    ) { contrast, startTab ->
        NavigationAndContrastBundle(
            themeContrast = contrast,
            defaultStartTab = startTab,
        )
    }

    private val extraPrefsFlow = combine(
        networkAccelFlow,
        experiencePrefsFlow,
        navigationAndContrastFlow,
        userPreferences.zenModeConfig,
    ) { networkAccel, experience, navContrast, zenMode ->
        ExtraPrefsBundle(
            dohEnabled = networkAccel.first,
            sniDisguiseEnabled = networkAccel.second,
            experience = experience,
            navContrast = navContrast,
            zenMode = zenMode,
        )
    }

    private data class ExtraPrefsBundle(
        val dohEnabled: Boolean,
        val sniDisguiseEnabled: Boolean,
        val experience: ExperiencePrefsBundle,
        val navContrast: NavigationAndContrastBundle,
        val zenMode: ZenModeConfig,
    )

    private val settingsBundleFlow = combine(
        themePrefsFlow,
        securityAndSyncFlow,
        readingAndLocalFlow,
        extraPrefsFlow,
    ) { themeTriple, securitySync, readingLocal, extraPrefs ->
        listOf(themeTriple, securitySync, readingLocal, extraPrefs)
    }

    @Suppress("UNCHECKED_CAST")
    val uiState: StateFlow<ProfileUiState> = combine(
        settingsBundleFlow,
        accountBundleFlow,
        metaBundleFlow,
        remoteBundleFlow,
        syncStatusFlow,
    ) { settingsList, accountBundle, meta, remote, syncStatus ->
        val (themeMode, codeTheme, dynamicColor) = settingsList[0] as Triple<ThemeMode, CodeTheme, Boolean>
        val securitySync = settingsList[1] as SecurityAndSyncBundle
        val readingLocal = settingsList[2] as ReadingAndLocalBundle
        val extraPrefs = settingsList[3] as ExtraPrefsBundle
        val experience = extraPrefs.experience
        val navContrast = extraPrefs.navContrast
        ProfileUiState(
            themeMode = themeMode,
            codeTheme = codeTheme,
            dynamicColor = dynamicColor,
            cacheStorageStats = syncStatus.cacheStorageStats,
            authState = accountBundle.authState,
            signedInUser = accountBundle.signedInUser,
            accounts = accountBundle.accounts,
            activeAccountLogin = accountBundle.activeAccountLogin,
            activeAccountKey = accountBundle.activeAccountKey,
            profileDetail = remote.profileDetail,
            recentRepos = meta.recentRepos,
            activePullRequests = meta.activePullRequests,
            recentEvents = remote.recentEvents,
            contributionCalendar = remote.contributionCalendar,
            isLoadingActivity = remote.isLoadingActivity,
            cachedRepoCount = meta.cachedRepoCount,
            cachedPrCount = meta.cachedPrCount,
            unreadNotificationCount = meta.unreadNotificationCount,
            isSyncing = syncStatus.isSyncing,
            isReplayingPending = syncStatus.isReplayingPending,
            statusMessage = syncStatus.statusMessage,
            biometricLockEnabled = securitySync.biometricLockEnabled,
            biometricLockTimeoutSeconds = securitySync.biometricLockTimeoutSeconds,
            privacyScreenEnabled = securitySync.privacyScreenEnabled,
            backgroundSyncEnabled = securitySync.backgroundSyncEnabled,
            backgroundSyncIntervalMinutes = securitySync.backgroundSyncIntervalMinutes,
            pendingActionsCount = readingLocal.pendingActionsCount,
            appLanguageTag = readingLocal.appLanguageTag,
            codeFontSizeSp = readingLocal.codeFontSizeSp,
            codeWordWrapDefault = readingLocal.codeWordWrapDefault,
            savedReplies = readingLocal.savedReplies,
            dohEnabled = extraPrefs.dohEnabled,
            sniDisguiseEnabled = extraPrefs.sniDisguiseEnabled,
            pureBlackDarkMode = experience.pureBlackDarkMode,
            svgDarkModeAdaptation = experience.svgDarkModeAdaptation,
            hapticFeedbackEnabled = experience.hapticFeedbackEnabled,
            openLinksInCustomTabs = experience.openLinksInCustomTabs,
            reducedMotionEnabled = experience.reducedMotionEnabled,
            themeContrast = navContrast.themeContrast,
            defaultStartTab = navContrast.defaultStartTab,
            zenMode = extraPrefs.zenMode,
            activeHost = accountBundle.activeHost,
            activeApiBaseUrl = accountBundle.activeApiBaseUrl,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState(
            authState = authRepository.authState.value,
            signedInUser = (authRepository.authState.value as? AuthState.SignedIn)?.user,
            accounts = userPreferences.accounts.value,
            activeAccountLogin = userPreferences.activeAccountLogin.value,
            activeAccountKey = userPreferences.activeAccountKey.value,
        ),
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
                liveUpdateManager.showSyncProgress(
                    stepLabel = "Refreshing profile activity…",
                    progress = 75,
                )
                val login = uiState.value.signedInUser?.login
                if (!login.isNullOrBlank()) {
                    fetchRemoteProfileData(login)
                }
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

    fun switchAccount(login: String, host: String? = null) {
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
                    clearRemoteProfileData()
                    fetchRemoteProfileData(login)
                    LitHubWidgetUpdater.updateAll(appContext)
                    statusMessage.value = "Switched to @$login"
                }
            } finally {
                isSyncing.value = false
            }
        }
    }

    fun removeAccount(login: String, host: String? = null) {
        viewModelScope.launch {
            val previousActiveKey = userPreferences.activeAccountKey.value
            val removed = authRepository.removeAccount(login = login, host = host)
            if (!removed) return@launch

            val nextActiveKey = userPreferences.activeAccountKey.value
            val nextActiveLogin = userPreferences.activeAccountLogin.value
            when {
                nextActiveKey == null -> {
                    clearRemoteProfileData()
                }
                nextActiveKey != previousActiveKey && !nextActiveLogin.isNullOrBlank() -> {
                    clearRemoteProfileData()
                    isSyncing.value = true
                    try {
                        fetchRemoteProfileData(nextActiveLogin)
                        LitHubWidgetUpdater.updateAll(appContext)
                    } finally {
                        isSyncing.value = false
                    }
                    statusMessage.value = "Switched to @$nextActiveLogin"
                }
                else -> {
                    statusMessage.value = "Removed @$login"
                }
            }
        }
    }

    fun clearLocalCache() {
        viewModelScope.launch {
            repository.clearLocalData()
            cacheStorageStats.value = repository.getCacheStorageStats()
            statusMessage.value = "Local cache cleared"
        }
    }

    fun signOut() {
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
            removeAccount(login = activeLogin, host = activeAccount?.host)
        } else {
            viewModelScope.launch {
                authRepository.signOut()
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
        }
    }

    fun setSniDisguiseEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setSniDisguiseEnabled(enabled)
            networkAccelerationController.onSettingsChanged()
        }
    }

    fun setPureBlackDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            userPreferences.setPureBlackDarkMode(enabled)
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

    fun saveSavedReply(title: String, body: String, id: Long = 0L) {
        val trimmedTitle = title.trim()
        val trimmedBody = body.trim()
        if (trimmedTitle.isEmpty() || trimmedBody.isEmpty()) return
        viewModelScope.launch {
            repository.saveSavedReply(title = trimmedTitle, body = trimmedBody, id = id)
                .onSuccess {
                    statusMessage.value = "Saved reply stored on this device"
                }
                .onFailure {
                    statusMessage.value = "Could not save reply"
                }
        }
    }

    fun deleteSavedReply(id: Long) {
        viewModelScope.launch {
            repository.deleteSavedReply(id)
                .onSuccess {
                    statusMessage.value = "Saved reply deleted"
                }
                .onFailure {
                    statusMessage.value = "Could not delete reply"
                }
        }
    }
}
