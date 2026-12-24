package com.lithub.android.profile

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.ProfilePrefsSnapshot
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
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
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
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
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
    val pendingUndoSavedReply: SavedReply? = null,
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
    val pendingUndoSavedReply: SavedReply?,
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
    private val activeFetchLogin = AtomicReference<String?>(null)
    private var fetchAllJob: Job? = null
    private var profileDetailJob: Job? = null
    private var calendarJob: Job? = null
    private var pinnedReposJob: Job? = null
    private var recentEventsJob: Job? = null

    fun isFetching(login: String): Boolean =
        fetchAllJob?.isActive == true && activeFetchLogin.get().equals(login, ignoreCase = true)

    fun clear(isSignedOut: Boolean = false) {
        generation.incrementAndGet()
        activeFetchLogin.set(null)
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
        activeFetchLogin.set(login)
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
                    activeFetchLogin.set(null)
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
                    val classified = GitHubErrorFormatter.classify(error)
                    _state.update {
                        it.copy(
                            profileDetailState = it.profileDetailState.toFailure(
                                GitHubErrorFormatter.format(error),
                                classified,
                            ),
                        )
                    }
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
                    val classified = GitHubErrorFormatter.classify(error)
                    _state.update {
                        it.copy(
                            contributionCalendarState = it.contributionCalendarState.toFailure(
                                GitHubErrorFormatter.format(error),
                                classified,
                            ),
                        )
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
                    val classified = GitHubErrorFormatter.classify(error)
                    _state.update {
                        it.copy(
                            pinnedReposState = it.pinnedReposState.toFailure(
                                GitHubErrorFormatter.format(error),
                                classified,
                            ),
                        )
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
                    val classified = GitHubErrorFormatter.classify(error)
                    _state.update {
                        it.copy(
                            recentEventsState = it.recentEventsState.toFailure(
                                GitHubErrorFormatter.format(error),
                                classified,
                            ),
                        )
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

internal interface ProfilePreferencesAdapter {
    val cachedUserFlow: Flow<GitHubUser?>
    val accounts: StateFlow<List<StoredAccount>>
    val activeAccountLogin: StateFlow<String?>
    val activeAccountKey: StateFlow<String?>
    val host: String
    val apiBaseUrl: String
    val profilePrefsSnapshot: Flow<ProfilePrefsSnapshot>

    suspend fun getAccessToken(): String?
    suspend fun saveCachedContributionCalendar(login: String, calendar: ContributionCalendar)
}

private class DataStoreProfilePreferencesAdapter(
    private val userPreferences: UserPreferencesDataStore,
) : ProfilePreferencesAdapter {
    override val cachedUserFlow: Flow<GitHubUser?> get() = userPreferences.cachedUserFlow
    override val accounts: StateFlow<List<StoredAccount>> get() = userPreferences.accounts
    override val activeAccountLogin: StateFlow<String?> get() = userPreferences.activeAccountLogin
    override val activeAccountKey: StateFlow<String?> get() = userPreferences.activeAccountKey
    override val host: String get() = userPreferences.host
    override val apiBaseUrl: String get() = userPreferences.apiBaseUrl
    override val profilePrefsSnapshot: Flow<ProfilePrefsSnapshot> get() = userPreferences.profilePrefsSnapshot

    override suspend fun getAccessToken(): String? = userPreferences.getAccessToken()
    override suspend fun saveCachedContributionCalendar(login: String, calendar: ContributionCalendar) {
        userPreferences.saveCachedContributionCalendar(login, calendar)
    }
}

@HiltViewModel
class ProfileViewModel @VisibleForTesting internal constructor(
    private val appContext: Context?,
    private val repository: LitHubRepository,
    private val authRepository: AuthRepository,
    private val userPreferences: UserPreferencesDataStore?,
    private val prefsAdapter: ProfilePreferencesAdapter,
    private val liveUpdateManager: LitHubLiveUpdateManager?,
    private val syncScheduler: LitHubSyncScheduler?,
    private val dnsOptimizationScheduler: DnsOptimizationScheduler?,
    private val dohGitHubDns: DohGitHubDns?,
    private val gitHubIpOptimizer: GitHubIpOptimizer?,
    private val networkAccelerationController: NetworkAccelerationController?,
    private val dnsSnapshotFlow: StateFlow<DnsOptimizationSnapshot>,
    private val customScope: CoroutineScope?,
    private val computeDispatcher: CoroutineDispatcher,
    private val widgetUpdater: suspend () -> Unit = {
        appContext?.let { LitHubWidgetUpdater.updateAll(it) }
    },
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
        prefsAdapter = DataStoreProfilePreferencesAdapter(userPreferences),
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

    private val isSyncing = MutableStateFlow(false)
    private val isReplayingPending = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val statusActionLabel = MutableStateFlow<String?>(null)
    private val statusEventIdFlow = MutableStateFlow(0L)
    private val nextStatusEventId = AtomicLong(1L)
    private var pendingStatusRetryAction: (() -> Unit)? = null
    private val pendingUndoSavedReply = MutableStateFlow<SavedReply?>(null)
    private val latestSavedReplies = MutableStateFlow<List<SavedReply>>(emptyList())
    private val cacheStorageStats = MutableStateFlow(CacheStorageStats())
    private val remoteLoader = ProfileRemoteSectionLoader(
        repository = repository,
        scope = scope,
        onCalendarLoaded = { login, calendar ->
            prefsAdapter.saveCachedContributionCalendar(login, calendar)
        },
    )

    private val accountBundleFlow = combine(
        authRepository.authState,
        prefsAdapter.cachedUserFlow,
        prefsAdapter.accounts,
        prefsAdapter.activeAccountLogin,
        prefsAdapter.activeAccountKey,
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
            activeHost = activeAccount?.host?.takeIf { it.isNotBlank() } ?: prefsAdapter.host,
            activeApiBaseUrl = activeAccount?.apiBaseUrl?.takeIf { it.isNotBlank() } ?: prefsAdapter.apiBaseUrl,
        )
    }

    init {
        scope.launch {
            prefsAdapter.getAccessToken()
        }
        scope.launch {
            accountBundleFlow
                .map { it.activeAccountKey to it.signedInUser?.login }
                .distinctUntilChanged()
                .collectLatest { (_, login) ->
                    if (login.isNullOrBlank()) {
                        clearRemoteProfileData(isSignedOut = true)
                    } else if (!remoteLoader.isFetching(login)) {
                        clearRemoteProfileData(isSignedOut = false)
                        fetchRemoteProfileData(login)
                    }
                }
        }
    }

    private suspend fun updateWidgets() {
        widgetUpdater()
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
        scope.launch {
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
        latestSavedReplies.value = savedReplies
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
        pendingUndoSavedReply,
        cacheStorageStats,
    ) { syncing, replaying, (message, actionLabel, eventId), undoReply, stats ->
        SyncStatusBundle(
            isSyncing = syncing,
            isReplayingPending = replaying,
            statusMessage = message,
            statusActionLabel = actionLabel,
            statusEventId = eventId,
            pendingUndoSavedReply = undoReply,
            cacheStorageStats = stats,
        )
    }

    private val prefsAndLocalFlow = combine(
        prefsAdapter.profilePrefsSnapshot,
        localDataFlow,
        dnsSnapshotFlow,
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
            pendingUndoSavedReply = syncStatus.pendingUndoSavedReply,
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
        .flowOn(computeDispatcher)
        .distinctUntilChanged()
        .stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState(
            authState = authRepository.authState.value,
            signedInUser = (authRepository.authState.value as? AuthState.SignedIn)?.user,
            accounts = prefsAdapter.accounts.value,
            activeAccountLogin = prefsAdapter.activeAccountLogin.value,
            activeAccountKey = prefsAdapter.activeAccountKey.value,
        ),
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

    fun retryProfile() {
        val login = uiState.value.signedInUser?.login ?: uiState.value.activeAccountLogin
        if (!login.isNullOrBlank()) {
            scope.launch {
                fetchRemoteProfileData(login)
            }
        } else {
            syncNow()
        }
    }

    fun syncNow() {
        if (isSyncing.value) return
        scope.launch {
            isSyncing.value = true
            try {
                liveUpdateManager?.showSyncProgress(
                    stepLabel = "Fetching notifications, PRs, and repos…",
                    progress = 25,
                )
                val initialLogin = uiState.value.signedInUser?.login?.takeIf { it.isNotBlank() }
                val result = coroutineScope {
                    val refreshDeferred = async {
                        try {
                            repository.refreshAll()
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (t: Throwable) {
                            Result.failure(t)
                        }
                    }
                    if (initialLogin != null) {
                        launch {
                            fetchRemoteProfileData(initialLogin)
                        }
                    }
                    refreshDeferred.await()
                }
                liveUpdateManager?.showSyncProgress(
                    stepLabel = "Refreshing profile activity…",
                    progress = 75,
                )
                if (initialLogin == null) {
                    val refreshedLogin = uiState.value.signedInUser?.login?.takeIf { it.isNotBlank() }
                        ?: (authRepository.authState.value as? AuthState.SignedIn)?.user?.login
                            ?.takeIf { it.isNotBlank() }
                    if (refreshedLogin != null) {
                        fetchRemoteProfileData(refreshedLogin)
                    }
                }
                updateWidgets()
                liveUpdateManager?.showSyncProgress(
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
        val currentKey = prefsAdapter.activeAccountKey.value
        if (targetKey != null && targetKey == currentKey) return
        if (targetKey == null && login.equals(prefsAdapter.activeAccountLogin.value, ignoreCase = true)) return

        scope.launch {
            isSyncing.value = true
            try {
                val switched = authRepository.switchAccount(login = login, host = host)
                if (switched) {
                    clearRemoteProfileData()
                    fetchRemoteProfileData(login)
                    updateWidgets()
                    statusMessage.value = "Switched to @$login"
                } else {
                    statusMessage.value = "Could not switch to @$login. Please try again."
                }
            } finally {
                isSyncing.value = false
            }
        }
    }

    fun removeAccount(login: String, host: String? = null) {
        scope.launch {
            val previousActiveKey = prefsAdapter.activeAccountKey.value
            val removed = authRepository.removeAccount(login = login, host = host)
            if (!removed) {
                statusMessage.value = "Could not remove @$login. Please try again."
                return@launch
            }

            val nextActiveKey = prefsAdapter.activeAccountKey.value
            val nextActiveLogin = prefsAdapter.activeAccountLogin.value
            when {
                nextActiveKey == null -> {
                    clearRemoteProfileData()
                    updateWidgets()
                }
                nextActiveKey != previousActiveKey && !nextActiveLogin.isNullOrBlank() -> {
                    clearRemoteProfileData()
                    isSyncing.value = true
                    try {
                        fetchRemoteProfileData(nextActiveLogin)
                        updateWidgets()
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
        scope.launch {
            repository.clearLocalData()
            cacheStorageStats.value = repository.getCacheStorageStats()
            updateWidgets()
            statusMessage.value = "Local cache cleared"
        }
    }

    fun signOut() {
        val activeKey = prefsAdapter.activeAccountKey.value
        val activeAccount = prefsAdapter.accounts.value.firstOrNull { account ->
            if (!activeKey.isNullOrBlank()) {
                account.accountKey == activeKey
            } else {
                account.login.equals(prefsAdapter.activeAccountLogin.value, ignoreCase = true)
            }
        }
        val activeLogin = activeAccount?.login
            ?: prefsAdapter.activeAccountLogin.value
            ?: uiState.value.signedInUser?.login
        if (!activeLogin.isNullOrBlank() && prefsAdapter.accounts.value.size > 1) {
            removeAccount(login = activeLogin, host = activeAccount?.host)
        } else {
            scope.launch {
                authRepository.signOut()
                updateWidgets()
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
        scope.launch {
            val prefs = userPreferences ?: return@launch
            runCatching {
                prefs.setBiometricLockEnabled(enabled)
            }.onFailure {
                emitRetryableError("Couldn't update biometric app lock") {
                    setBiometricLockEnabled(enabled)
                }
            }
        }
    }

    fun setBiometricLockTimeoutSeconds(seconds: Int) {
        scope.launch {
            val prefs = userPreferences ?: return@launch
            runCatching {
                prefs.setBiometricLockTimeoutSeconds(seconds)
            }.onFailure {
                emitRetryableError("Couldn't save lock timeout") {
                    setBiometricLockTimeoutSeconds(seconds)
                }
            }
        }
    }

    fun setPrivacyScreenEnabled(enabled: Boolean) {
        scope.launch {
            val prefs = userPreferences ?: return@launch
            runCatching {
                prefs.setPrivacyScreenEnabled(enabled)
            }.onFailure {
                emitRetryableError("Couldn't update privacy screen") {
                    setPrivacyScreenEnabled(enabled)
                }
            }
        }
    }

    fun setBackgroundSyncEnabled(enabled: Boolean) {
        scope.launch {
            val prefs = userPreferences ?: return@launch
            runCatching {
                prefs.setBackgroundSyncEnabled(enabled)
                withContext(Dispatchers.IO) {
                    if (enabled) {
                        val interval = prefs.getBackgroundSyncIntervalMinutes()
                        syncScheduler?.schedulePeriodicSync(intervalMinutes = interval, replaceExisting = true)
                    } else {
                        syncScheduler?.cancelPeriodicSync()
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
        scope.launch {
            val prefs = userPreferences ?: return@launch
            val clamped = minutes.coerceAtLeast(15)
            runCatching {
                prefs.setBackgroundSyncIntervalMinutes(clamped)
                withContext(Dispatchers.IO) {
                    if (prefs.getBackgroundSyncEnabled()) {
                        syncScheduler?.schedulePeriodicSync(intervalMinutes = clamped, replaceExisting = true)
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
        scope.launch {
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
        val prefs = userPreferences ?: return
        if (dns.snapshotFlow.value.isRefreshing) return
        scope.launch {
            val dnsOnly = prefs.getDnsOnlyMode()
            val result = runCatching {
                val snapshot = optimizer.refreshAndOptimize(dnsOnlyMode = dnsOnly)
                prefs.setDnsOptimizationSnapshotJson(dns.exportSnapshotJson(snapshot))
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
        scope.launch {
            val prefs = userPreferences ?: return@launch
            val dns = dohGitHubDns ?: return@launch
            val optimizer = gitHubIpOptimizer ?: return@launch
            prefs.setDnsOnlyMode(enabled)
            dns.updateMetadata(dnsOnlyMode = enabled)
            if (enabled) {
                dns.clearPreferredNodes()
            }
            networkAccelerationController?.onSettingsChanged()
            val snapshot = optimizer.refreshAndOptimize(dnsOnlyMode = enabled)
            prefs.setDnsOptimizationSnapshotJson(dns.exportSnapshotJson(snapshot))
        }
    }

    fun setDnsAutoRefreshEnabled(enabled: Boolean) {
        scope.launch {
            val prefs = userPreferences ?: return@launch
            prefs.setDnsAutoRefreshEnabled(enabled)
            dohGitHubDns?.updateMetadata(autoRefreshEnabled = enabled)
            if (enabled && prefs.isDohEnabled) {
                val interval = prefs.getDnsAutoRefreshIntervalMinutes()
                dnsOptimizationScheduler?.schedulePeriodicRefresh(intervalMinutes = interval, replaceExisting = true)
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

    fun copyDnsNodeIps(host: String, ipsText: String) {
        val clipboard = appContext?.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
        clipboard?.setPrimaryClip(android.content.ClipData.newPlainText(host, ipsText))
        statusMessage.value = "Copied $host IPs"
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

    fun saveSavedReply(title: String, body: String, id: Long = 0L) {
        val trimmedTitle = title.trim()
        val trimmedBody = body.trim()
        if (trimmedTitle.isEmpty() || trimmedBody.isEmpty()) return
        scope.launch {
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
        val deletedReply = latestSavedReplies.value.firstOrNull { it.id == id }
            ?: uiState.value.savedReplies.firstOrNull { it.id == id }
        scope.launch {
            repository.deleteSavedReply(id)
                .onSuccess {
                    if (deletedReply != null) {
                        pendingUndoSavedReply.value = deletedReply
                    } else {
                        statusMessage.value = "Saved reply deleted"
                    }
                }
                .onFailure {
                    statusMessage.value = "Could not delete reply"
                }
        }
    }

    fun undoDeleteSavedReply() {
        val reply = pendingUndoSavedReply.value ?: return
        pendingUndoSavedReply.value = null
        saveSavedReply(title = reply.title, body = reply.body)
    }

    fun clearPendingUndoSavedReply() {
        pendingUndoSavedReply.value = null
    }
}
