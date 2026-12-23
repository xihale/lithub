package com.lithub.android.profile

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.network.DohGitHubDns
import com.lithub.android.core.network.GitHubIpOptimizer
import com.lithub.android.core.network.NetworkAccelerationController
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CacheStorageStats
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.DnsOptimizationSnapshot
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.fallbackMessage
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.LoadState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.core.model.ZenModeConfig
import com.lithub.android.core.model.loadStateOfSuccess
import com.lithub.android.core.model.toFailure
import com.lithub.android.core.model.toLoadingOrRefreshing
import com.lithub.android.notification.LitHubLiveUpdateManager
import com.lithub.android.widget.LitHubWidgetUpdater
import com.lithub.android.worker.DnsOptimizationScheduler
import com.lithub.android.worker.LitHubSyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

@Immutable
data class ProfileUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val codeTheme: CodeTheme = CodeTheme.VITESSE,
    val dynamicColor: Boolean = false,
    val cacheStorageStats: CacheStorageStats = CacheStorageStats(),
    val authState: AuthState = AuthState.Restoring,
    val signedInUser: GitHubUser? = null,
    val accounts: List<StoredAccount> = emptyList(),
    val activeAccountLogin: String? = null,
    val activeAccountKey: String? = null,
    val profileDetail: UserProfileDetail? = null,
    val profileDetailLoadState: LoadState<UserProfileDetail> = LoadState.Loading,
    val recentRepos: List<RepoSummary> = emptyList(),
    val pinnedReposLoadState: LoadState<List<RepoSummary>> = LoadState.Loading,
    val activePullRequests: List<PullRequestDetail> = emptyList(),
    val recentEvents: List<GitHubEventItem> = emptyList(),
    val recentEventsLoadState: LoadState<List<GitHubEventItem>> = LoadState.Loading,
    val contributionCalendar: ContributionCalendar = ContributionCalendar(),
    val contributionCalendarLoadState: LoadState<ContributionCalendar> = LoadState.Loading,
    val isLoadingActivity: Boolean = false,
    val cachedRepoCount: Int = 0,
    val cachedPrCount: Int = 0,
    val unreadNotificationCount: Int = 0,
    val isSyncing: Boolean = false,
    val isReplayingPending: Boolean = false,
    val statusMessage: String? = null,
    val statusActionLabel: String? = null,
    val statusEventId: Long = 0L,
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
    val dnsOnlyMode: Boolean = false,
    val dnsAutoRefreshEnabled: Boolean = true,
    val dnsAutoRefreshIntervalMinutes: Int = DnsOptimizationSnapshot.DEFAULT_AUTO_REFRESH_INTERVAL_MINUTES,
    val dnsSnapshot: DnsOptimizationSnapshot = DnsOptimizationSnapshot(),
    val pureBlackDarkMode: Boolean = false,
    val hideStatusBar: Boolean = false,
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

private data class LocalDataBundle(
    val savedReplies: List<SavedReply>,
    val pendingActionsCount: Int,
)

private data class SyncStatusBundle(
    val isSyncing: Boolean,
    val isReplayingPending: Boolean,
    val statusMessage: String?,
    val statusActionLabel: String?,
    val statusEventId: Long,
    val cacheStorageStats: CacheStorageStats,
)

private data class ProfileMetaBundle(
    val cachedRepoCount: Int,
    val cachedPrCount: Int,
    val activePullRequests: List<PullRequestDetail>,
    val unreadNotificationCount: Int,
    val recentRepos: List<RepoSummary>,
)

internal data class ProfileRemoteSectionsSnapshot(
    val profileDetailState: LoadState<UserProfileDetail> = LoadState.Loading,
    val contributionCalendarState: LoadState<ContributionCalendar> = LoadState.Loading,
    val pinnedReposState: LoadState<List<RepoSummary>> = LoadState.Loading,
    val recentEventsState: LoadState<List<GitHubEventItem>> = LoadState.Loading,
    val isLoadingActivity: Boolean = false,
) {
    val profileDetail: UserProfileDetail?
        get() = profileDetailState.dataOrNull

    val contributionCalendar: ContributionCalendar
        get() = contributionCalendarState.dataOrNull ?: ContributionCalendar()

    val remotePinnedRepos: List<RepoSummary>
        get() = pinnedReposState.dataOrNull.orEmpty()

    val recentEvents: List<GitHubEventItem>
        get() = recentEventsState.dataOrNull.orEmpty()
}

internal class ProfileRemoteSectionLoader(
    private val repository: LitHubRepository,
    private val scope: CoroutineScope,
    private val onCalendarLoaded: suspend (login: String, calendar: ContributionCalendar) -> Unit = { _, _ -> },
) {
    private val _state = MutableStateFlow(ProfileRemoteSectionsSnapshot())
    val state: StateFlow<ProfileRemoteSectionsSnapshot> = _state.asStateFlow()

    private val generation = AtomicLong(0L)
    private var fetchAllJob: Job? = null
    private var profileDetailJob: Job? = null
    private var calendarJob: Job? = null
    private var pinnedReposJob: Job? = null
    private var recentEventsJob: Job? = null

    fun clear(isSignedOut: Boolean = false) {
        generation.incrementAndGet()
        cancelJobs()
        val resetState = if (isSignedOut) LoadState.Empty else LoadState.Loading
        _state.value = ProfileRemoteSectionsSnapshot(
            profileDetailState = resetState,
            contributionCalendarState = resetState,
            pinnedReposState = resetState,
            recentEventsState = resetState,
            isLoadingActivity = false,
        )
    }

    suspend fun fetchAll(login: String) {
        val currentGeneration = generation.incrementAndGet()
        cancelJobs()
        _state.update { current ->
            current.copy(
                profileDetailState = current.profileDetailState.toLoadingOrRefreshing(),
                contributionCalendarState = current.contributionCalendarState.toLoadingOrRefreshing(),
                pinnedReposState = current.pinnedReposState.toLoadingOrRefreshing(),
                recentEventsState = current.recentEventsState.toLoadingOrRefreshing(),
                isLoadingActivity = true,
            )
        }
        val job = scope.launch {
            try {
                coroutineScope {
                    launch { fetchProfileDetailInternal(login, currentGeneration) }
                    launch { fetchContributionCalendarInternal(login, currentGeneration) }
                    launch { fetchPinnedReposInternal(login, currentGeneration) }
                    launch { fetchRecentEventsInternal(login, currentGeneration) }
                }
            } finally {
                if (currentGeneration == generation.get()) {
                    _state.update { it.copy(isLoadingActivity = false) }
                }
            }
        }
        fetchAllJob = job
        job.join()
    }

    fun retryProfileDetail(login: String) {
        val currentGeneration = generation.get()
        profileDetailJob?.cancel()
        _state.update { it.copy(profileDetailState = it.profileDetailState.toLoadingOrRefreshing()) }
        profileDetailJob = scope.launch {
            fetchProfileDetailInternal(login, currentGeneration)
        }
    }

    fun retryContributionCalendar(login: String) {
        val currentGeneration = generation.get()
        calendarJob?.cancel()
        _state.update { it.copy(contributionCalendarState = it.contributionCalendarState.toLoadingOrRefreshing()) }
        calendarJob = scope.launch {
            fetchContributionCalendarInternal(login, currentGeneration)
        }
    }

    fun retryPinnedRepos(login: String) {
        val currentGeneration = generation.get()
        pinnedReposJob?.cancel()
        _state.update { it.copy(pinnedReposState = it.pinnedReposState.toLoadingOrRefreshing()) }
        pinnedReposJob = scope.launch {
            fetchPinnedReposInternal(login, currentGeneration)
        }
    }

    fun retryRecentEvents(login: String) {
        val currentGeneration = generation.get()
        recentEventsJob?.cancel()
        _state.update { it.copy(recentEventsState = it.recentEventsState.toLoadingOrRefreshing()) }
        recentEventsJob = scope.launch {
            fetchRecentEventsInternal(login, currentGeneration)
        }
    }

    private suspend fun fetchProfileDetailInternal(login: String, expectedGeneration: Long) {
        repository.getUserProfile(login)
            .onSuccess { detail ->
                if (expectedGeneration == generation.get()) {
                    _state.update { it.copy(profileDetailState = LoadState.Content(detail)) }
                }
            }
            .onFailure { error ->
                if (error is CancellationException) throw error
                if (expectedGeneration == generation.get()) {
                    val formatted = GitHubErrorFormatter.classify(error).fallbackMessage()
                    _state.update { it.copy(profileDetailState = it.profileDetailState.toFailure(formatted)) }
                }
            }
    }

    private suspend fun fetchContributionCalendarInternal(login: String, expectedGeneration: Long) {
        repository.getUserContributionCalendar(login)
            .onSuccess { calendar ->
                if (expectedGeneration == generation.get()) {
                    _state.update {
                        it.copy(
                            contributionCalendarState = loadStateOfSuccess(calendar) { cal -> cal.isEmpty },
                        )
                    }
                    onCalendarLoaded(login, calendar)
                }
            }
            .onFailure { error ->
                if (error is CancellationException) throw error
                if (expectedGeneration == generation.get()) {
                    val formatted = GitHubErrorFormatter.classify(error).fallbackMessage()
                    _state.update {
                        it.copy(contributionCalendarState = it.contributionCalendarState.toFailure(formatted))
                    }
                }
            }
    }

    private suspend fun fetchPinnedReposInternal(login: String, expectedGeneration: Long) {
        repository.getUserPinnedRepos(login)
            .onSuccess { pinned ->
                if (expectedGeneration == generation.get()) {
                    _state.update {
                        it.copy(
                            pinnedReposState = loadStateOfSuccess(pinned) { list -> list.isEmpty() },
                        )
                    }
                }
            }
            .onFailure { error ->
                if (error is CancellationException) throw error
                if (expectedGeneration == generation.get()) {
                    val formatted = GitHubErrorFormatter.classify(error).fallbackMessage()
                    _state.update {
                        it.copy(pinnedReposState = it.pinnedReposState.toFailure(formatted))
                    }
                }
            }
    }

    private suspend fun fetchRecentEventsInternal(login: String, expectedGeneration: Long) {
        repository.getUserPublicEvents(login)
            .onSuccess { events ->
                if (expectedGeneration == generation.get()) {
                    val trimmed = events.take(4)
                    _state.update {
                        it.copy(
                            recentEventsState = loadStateOfSuccess(trimmed) { list -> list.isEmpty() },
                        )
                    }
                }
            }
            .onFailure { error ->
                if (error is CancellationException) throw error
                if (expectedGeneration == generation.get()) {
                    val formatted = GitHubErrorFormatter.classify(error).fallbackMessage()
                    _state.update {
                        it.copy(recentEventsState = it.recentEventsState.toFailure(formatted))
                    }
                }
            }
    }

    private fun cancelJobs() {
        fetchAllJob?.cancel()
        fetchAllJob = null
        profileDetailJob?.cancel()
        profileDetailJob = null
        calendarJob?.cancel()
        calendarJob = null
        pinnedReposJob?.cancel()
        pinnedReposJob = null
        recentEventsJob?.cancel()
        recentEventsJob = null
    }
}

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
    private val statusActionLabel = MutableStateFlow<String?>(null)
    private val statusEventIdFlow = MutableStateFlow(0L)
    private val nextStatusEventId = AtomicLong(1L)
    private var pendingStatusRetryAction: (() -> Unit)? = null
    private val cacheStorageStats = MutableStateFlow(CacheStorageStats())
    private val remoteLoader = ProfileRemoteSectionLoader(
        repository = repository,
        scope = viewModelScope,
        onCalendarLoaded = { login, calendar ->
            userPreferences.saveCachedContributionCalendar(login, calendar)
        },
    )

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
                        clearRemoteProfileData(isSignedOut = true)
                    } else {
                        clearRemoteProfileData(isSignedOut = false)
                        fetchRemoteProfileData(login)
                    }
                }
        }
    }

    private fun clearRemoteProfileData(isSignedOut: Boolean = false) {
        remoteLoader.clear(isSignedOut = isSignedOut)
    }

    private suspend fun fetchRemoteProfileData(login: String) {
        remoteLoader.fetchAll(login)
    }

    fun retryProfileDetail() {
        val login = uiState.value.signedInUser?.login?.takeIf { it.isNotBlank() } ?: return
        remoteLoader.retryProfileDetail(login)
    }

    fun retryContributionCalendar() {
        val login = uiState.value.signedInUser?.login?.takeIf { it.isNotBlank() } ?: return
        remoteLoader.retryContributionCalendar(login)
    }

    fun retryPinnedRepos() {
        val login = uiState.value.signedInUser?.login?.takeIf { it.isNotBlank() } ?: return
        remoteLoader.retryPinnedRepos(login)
    }

    fun retryRecentEvents() {
        val login = uiState.value.signedInUser?.login?.takeIf { it.isNotBlank() } ?: return
        remoteLoader.retryRecentEvents(login)
    }

    fun retryAllProfileSections() {
        val login = uiState.value.signedInUser?.login?.takeIf { it.isNotBlank() }
            ?: uiState.value.activeAccountLogin?.takeIf { it.isNotBlank() }
            ?: return
        viewModelScope.launch {
            fetchRemoteProfileData(login)
        }
    }

    private val metaBundleFlow = combine(
        repository.observeAllRepos(),
        repository.observeActivePullRequests(),
        repository.observeNotifications().map { list -> list.count { it.isUnread && !it.isDone } }.distinctUntilChanged(),
    ) { allRepos, prs, unread ->
        ProfileMetaBundle(
            cachedRepoCount = allRepos.size,
            cachedPrCount = prs.size,
            activePullRequests = prs.take(3),
            unreadNotificationCount = unread,
            recentRepos = allRepos.take(5),
        )
    }

    private val remoteBundleFlow: StateFlow<ProfileRemoteSectionsSnapshot> = remoteLoader.state

    private val localDataFlow = combine(
        repository.observeSavedReplies(),
        repository.observePendingActions().map { it.size }.distinctUntilChanged(),
    ) { savedReplies, pendingCount ->
        LocalDataBundle(
            savedReplies = savedReplies,
            pendingActionsCount = pendingCount,
        )
    }

    private val statusFeedbackFlow = combine(
        statusMessage,
        statusActionLabel,
        statusEventIdFlow,
    ) { message, actionLabel, eventId ->
        Triple(message, actionLabel, eventId)
    }

    private val syncStatusFlow = combine(
        isSyncing,
        isReplayingPending,
        statusFeedbackFlow,
        cacheStorageStats,
    ) { syncing, replaying, (message, actionLabel, eventId), stats ->
        SyncStatusBundle(
            isSyncing = syncing,
            isReplayingPending = replaying,
            statusMessage = message,
            statusActionLabel = actionLabel,
            statusEventId = eventId,
            cacheStorageStats = stats,
        )
    }

    private val prefsAndLocalFlow = combine(
        userPreferences.profilePrefsSnapshot,
        localDataFlow,
        dohGitHubDns.snapshotFlow,
    ) { prefs, local, dnsSnap -> Triple(prefs, local, dnsSnap) }

    val uiState: StateFlow<ProfileUiState> = combine(
        prefsAndLocalFlow,
        accountBundleFlow,
        metaBundleFlow,
        remoteBundleFlow,
        syncStatusFlow,
    ) { (prefs, local, dnsSnap), accountBundle, meta, remote, syncStatus ->
        val rootTheme = prefs.rootTheme
        ProfileUiState(
            themeMode = rootTheme.themeMode,
            codeTheme = rootTheme.codeTheme,
            dynamicColor = rootTheme.dynamicColor,
            cacheStorageStats = syncStatus.cacheStorageStats,
            authState = accountBundle.authState,
            signedInUser = accountBundle.signedInUser,
            accounts = accountBundle.accounts,
            activeAccountLogin = accountBundle.activeAccountLogin,
            activeAccountKey = accountBundle.activeAccountKey,
            profileDetail = remote.profileDetail,
            profileDetailLoadState = remote.profileDetailState,
            recentRepos = remote.remotePinnedRepos.ifEmpty { meta.recentRepos },
            pinnedReposLoadState = remote.pinnedReposState,
            activePullRequests = meta.activePullRequests,
            recentEvents = remote.recentEvents,
            recentEventsLoadState = remote.recentEventsState,
            contributionCalendar = remote.contributionCalendar,
            contributionCalendarLoadState = remote.contributionCalendarState,
            isLoadingActivity = remote.isLoadingActivity,
            cachedRepoCount = meta.cachedRepoCount,
            cachedPrCount = meta.cachedPrCount,
            unreadNotificationCount = meta.unreadNotificationCount,
            isSyncing = syncStatus.isSyncing,
            isReplayingPending = syncStatus.isReplayingPending,
            statusMessage = syncStatus.statusMessage,
            statusActionLabel = syncStatus.statusActionLabel,
            statusEventId = syncStatus.statusEventId,
            biometricLockEnabled = prefs.biometricLockEnabled,
            biometricLockTimeoutSeconds = prefs.biometricLockTimeoutSeconds,
            privacyScreenEnabled = prefs.privacyScreenEnabled,
            backgroundSyncEnabled = prefs.backgroundSyncEnabled,
            backgroundSyncIntervalMinutes = prefs.backgroundSyncIntervalMinutes,
            pendingActionsCount = local.pendingActionsCount,
            appLanguageTag = prefs.appLanguageTag,
            codeFontSizeSp = prefs.codeFontSizeSp,
            codeWordWrapDefault = prefs.codeWordWrapDefault,
            savedReplies = local.savedReplies,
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
            pureBlackDarkMode = rootTheme.pureBlackDarkMode,
            hideStatusBar = rootTheme.hideStatusBar,
            svgDarkModeAdaptation = rootTheme.svgDarkModeAdaptation,
            hapticFeedbackEnabled = rootTheme.hapticFeedbackEnabled,
            openLinksInCustomTabs = rootTheme.openLinksInCustomTabs,
            reducedMotionEnabled = rootTheme.reducedMotionEnabled,
            themeContrast = rootTheme.themeContrast,
            defaultStartTab = rootTheme.defaultStartTab,
            zenMode = rootTheme.zenMode,
            activeHost = accountBundle.activeHost,
            activeApiBaseUrl = accountBundle.activeApiBaseUrl,
        )
    }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(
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

    fun retryProfile() {
        val login = uiState.value.signedInUser?.login ?: uiState.value.activeAccountLogin
        if (!login.isNullOrBlank()) {
            viewModelScope.launch {
                fetchRemoteProfileData(login)
            }
        } else {
            syncNow()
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
                    LitHubWidgetUpdater.updateAll(appContext)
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
            LitHubWidgetUpdater.updateAll(appContext)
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
                LitHubWidgetUpdater.updateAll(appContext)
            }
        }
    }

    fun clearStatusMessage() {
        pendingStatusRetryAction = null
        statusActionLabel.value = null
        statusMessage.value = null
    }

    fun onStatusSnackbarAction() {
        val action = pendingStatusRetryAction
        pendingStatusRetryAction = null
        clearStatusMessage()
        action?.invoke()
    }

    private fun emitRetryableError(message: String, retry: () -> Unit) {
        pendingStatusRetryAction = retry
        statusActionLabel.value = "Retry"
        statusEventIdFlow.value = nextStatusEventId.getAndIncrement()
        statusMessage.value = message
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            runCatching {
                userPreferences.setBiometricLockEnabled(enabled)
            }.onFailure {
                emitRetryableError("Couldn't update biometric app lock") {
                    setBiometricLockEnabled(enabled)
                }
            }
        }
    }

    fun setBiometricLockTimeoutSeconds(seconds: Int) {
        viewModelScope.launch {
            runCatching {
                userPreferences.setBiometricLockTimeoutSeconds(seconds)
            }.onFailure {
                emitRetryableError("Couldn't save lock timeout") {
                    setBiometricLockTimeoutSeconds(seconds)
                }
            }
        }
    }

    fun setPrivacyScreenEnabled(enabled: Boolean) {
        viewModelScope.launch {
            runCatching {
                userPreferences.setPrivacyScreenEnabled(enabled)
            }.onFailure {
                emitRetryableError("Couldn't update privacy screen") {
                    setPrivacyScreenEnabled(enabled)
                }
            }
        }
    }

    fun setBackgroundSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            runCatching {
                userPreferences.setBackgroundSyncEnabled(enabled)
                withContext(Dispatchers.IO) {
                    if (enabled) {
                        val interval = userPreferences.getBackgroundSyncIntervalMinutes()
                        syncScheduler.schedulePeriodicSync(intervalMinutes = interval, replaceExisting = true)
                    } else {
                        syncScheduler.cancelPeriodicSync()
                    }
                }
            }.onFailure {
                emitRetryableError("Couldn't update background sync") {
                    setBackgroundSyncEnabled(enabled)
                }
            }
        }
    }

    fun setBackgroundSyncIntervalMinutes(minutes: Int) {
        viewModelScope.launch {
            val clamped = minutes.coerceAtLeast(15)
            runCatching {
                userPreferences.setBackgroundSyncIntervalMinutes(clamped)
                withContext(Dispatchers.IO) {
                    if (userPreferences.getBackgroundSyncEnabled()) {
                        syncScheduler.schedulePeriodicSync(intervalMinutes = clamped, replaceExisting = true)
                    }
                }
            }.onFailure {
                emitRetryableError("Couldn't update sync interval") {
                    setBackgroundSyncIntervalMinutes(clamped)
                }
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
        val clipboard = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
        clipboard?.setPrimaryClip(android.content.ClipData.newPlainText(host, ipsText))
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
