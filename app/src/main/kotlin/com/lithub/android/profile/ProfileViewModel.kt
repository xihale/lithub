package com.lithub.android.profile

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.R
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.LoadState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.UpdateUserProfileRequest
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.core.model.UserStatus
import com.lithub.android.core.model.loadStateOfSuccess
import com.lithub.android.core.model.toFailure
import com.lithub.android.core.model.toLoadingOrRefreshing
import com.lithub.android.notification.LitHubLiveUpdateManager
import com.lithub.android.widget.LitHubWidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject

@Immutable
data class EditProfileDraft(
    val name: String = "",
    val bio: String = "",
    val company: String = "",
    val location: String = "",
    val blog: String = "",
    val twitterUsername: String = "",
)

@Immutable
data class ProfileUiState(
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
    val unreadNotificationCount: Int = 0,
    val isSyncing: Boolean = false,
    val isSavingStatus: Boolean = false,
    val isClearingStatus: Boolean = false,
    val statusMutationError: String? = null,
    val isSavingProfile: Boolean = false,
    val profileEditError: String? = null,
    val statusMessage: String? = null,
    val statusActionLabel: String? = null,
    val statusEventId: Long = 0L,
)

private data class ProfileMutationBundle(
    val isSavingStatus: Boolean = false,
    val isClearingStatus: Boolean = false,
    val statusMutationError: String? = null,
    val isSavingProfile: Boolean = false,
    val profileEditError: String? = null,
)

private data class SyncStatusBundle(
    val isSyncing: Boolean,
    val statusMessage: String?,
    val statusActionLabel: String?,
    val statusEventId: Long,
    val mutation: ProfileMutationBundle = ProfileMutationBundle(),
)

private data class ProfileMetaBundle(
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
        _state.value =
            ProfileRemoteSectionsSnapshot(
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
        val job =
            scope.launch {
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

    fun updateProfileDetail(detail: UserProfileDetail) {
        _state.update { it.copy(profileDetailState = LoadState.Content(detail)) }
    }

    fun retryProfileDetail(login: String) {
        val currentGeneration = generation.get()
        profileDetailJob?.cancel()
        _state.update { it.copy(profileDetailState = it.profileDetailState.toLoadingOrRefreshing()) }
        profileDetailJob =
            scope.launch {
                fetchProfileDetailInternal(login, currentGeneration)
            }
    }

    fun retryContributionCalendar(login: String) {
        val currentGeneration = generation.get()
        calendarJob?.cancel()
        _state.update { it.copy(contributionCalendarState = it.contributionCalendarState.toLoadingOrRefreshing()) }
        calendarJob =
            scope.launch {
                fetchContributionCalendarInternal(login, currentGeneration)
            }
    }

    fun retryPinnedRepos(login: String) {
        val currentGeneration = generation.get()
        pinnedReposJob?.cancel()
        _state.update { it.copy(pinnedReposState = it.pinnedReposState.toLoadingOrRefreshing()) }
        pinnedReposJob =
            scope.launch {
                fetchPinnedReposInternal(login, currentGeneration)
            }
    }

    fun retryRecentEvents(login: String) {
        val currentGeneration = generation.get()
        recentEventsJob?.cancel()
        _state.update { it.copy(recentEventsState = it.recentEventsState.toLoadingOrRefreshing()) }
        recentEventsJob =
            scope.launch {
                fetchRecentEventsInternal(login, currentGeneration)
            }
    }

    private suspend fun fetchProfileDetailInternal(
        login: String,
        expectedGeneration: Long,
    ) {
        repository.getUserProfile(login).fold(
            onSuccess = { detail ->
                if (expectedGeneration == generation.get()) {
                    _state.update { it.copy(profileDetailState = LoadState.Content(detail)) }
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                if (expectedGeneration == generation.get()) {
                    val classified = GitHubErrorFormatter.classify(error)
                    _state.update {
                        it.copy(
                            profileDetailState = it.profileDetailState.toFailure(classified),
                        )
                    }
                }
            },
        )
    }

    private suspend fun fetchContributionCalendarInternal(
        login: String,
        expectedGeneration: Long,
    ) {
        repository.getUserContributionCalendar(login).fold(
            onSuccess = { calendar ->
                if (expectedGeneration == generation.get()) {
                    _state.update {
                        it.copy(
                            contributionCalendarState = loadStateOfSuccess(calendar) { cal -> cal.isEmpty },
                        )
                    }
                    onCalendarLoaded(login, calendar)
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                if (expectedGeneration == generation.get()) {
                    val classified = GitHubErrorFormatter.classify(error)
                    _state.update {
                        it.copy(
                            contributionCalendarState = it.contributionCalendarState.toFailure(classified),
                        )
                    }
                }
            },
        )
    }

    private suspend fun fetchPinnedReposInternal(
        login: String,
        expectedGeneration: Long,
    ) {
        repository.getUserPinnedRepos(login).fold(
            onSuccess = { pinned ->
                if (expectedGeneration == generation.get()) {
                    _state.update {
                        it.copy(
                            pinnedReposState = loadStateOfSuccess(pinned) { list -> list.isEmpty() },
                        )
                    }
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                if (expectedGeneration == generation.get()) {
                    val classified = GitHubErrorFormatter.classify(error)
                    _state.update {
                        it.copy(
                            pinnedReposState = it.pinnedReposState.toFailure(classified),
                        )
                    }
                }
            },
        )
    }

    private suspend fun fetchRecentEventsInternal(
        login: String,
        expectedGeneration: Long,
    ) {
        repository.getUserPublicEvents(login).fold(
            onSuccess = { events ->
                if (expectedGeneration == generation.get()) {
                    val trimmed = events.take(4)
                    _state.update {
                        it.copy(
                            recentEventsState = loadStateOfSuccess(trimmed) { list -> list.isEmpty() },
                        )
                    }
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                if (expectedGeneration == generation.get()) {
                    val classified = GitHubErrorFormatter.classify(error)
                    _state.update {
                        it.copy(
                            recentEventsState = it.recentEventsState.toFailure(classified),
                        )
                    }
                }
            },
        )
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

internal interface ProfilePreferencesAdapter : AccountPreferencesSource {
    suspend fun getAccessToken(): String?

    suspend fun saveCachedContributionCalendar(
        login: String,
        calendar: ContributionCalendar,
    )
}

private class DataStoreProfilePreferencesAdapter(
    userPreferences: UserPreferencesDataStore,
) : DataStoreAccountPreferencesSource(userPreferences),
    ProfilePreferencesAdapter {
    override suspend fun getAccessToken(): String? = userPreferences.getAccessToken()

    override suspend fun saveCachedContributionCalendar(
        login: String,
        calendar: ContributionCalendar,
    ) {
        userPreferences.saveCachedContributionCalendar(login, calendar)
    }
}

@HiltViewModel
class ProfileViewModel
    @VisibleForTesting
    internal constructor(
        private val appContext: Context?,
        private val repository: LitHubRepository,
        private val authRepository: AuthRepository,
        private val prefsAdapter: ProfilePreferencesAdapter,
        private val liveUpdateManager: LitHubLiveUpdateManager?,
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
        ) : this(
            appContext = appContext,
            repository = repository,
            authRepository = authRepository,
            prefsAdapter = DataStoreProfilePreferencesAdapter(userPreferences),
            liveUpdateManager = liveUpdateManager,
            customScope = null,
            computeDispatcher = Dispatchers.Default,
        )

        private val scope: CoroutineScope
            get() = customScope ?: viewModelScope

        private val statusMessage = MutableStateFlow<String?>(null)
        private val statusActionLabel = MutableStateFlow<String?>(null)
        private val statusEventIdFlow = MutableStateFlow(0L)
        private val mutationState = MutableStateFlow(ProfileMutationBundle())
        private var pendingStatusRetryAction: (() -> Unit)? = null
        private val remoteLoader =
            ProfileRemoteSectionLoader(
                repository = repository,
                scope = scope,
                onCalendarLoaded = { login, calendar ->
                    prefsAdapter.saveCachedContributionCalendar(login, calendar)
                },
            )

        private val accountCoordinator =
            ProfileAccountCoordinator(
                repository = repository,
                authRepository = authRepository,
                accountPrefs = prefsAdapter,
                liveUpdateManager = liveUpdateManager,
                scope = scope,
                updateWidgets = ::updateWidgets,
                onStatusMessage = { message -> statusMessage.value = message },
            )

        private val accountBundleFlow = accountCoordinator.accountBundleFlow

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
            val login =
                uiState.value.signedInUser
                    ?.login
                    ?.takeIf { it.isNotBlank() } ?: return
            remoteLoader.retryProfileDetail(login)
        }

        fun retryContributionCalendar() {
            val login =
                uiState.value.signedInUser
                    ?.login
                    ?.takeIf { it.isNotBlank() } ?: return
            remoteLoader.retryContributionCalendar(login)
        }

        fun retryPinnedRepos() {
            val login =
                uiState.value.signedInUser
                    ?.login
                    ?.takeIf { it.isNotBlank() } ?: return
            remoteLoader.retryPinnedRepos(login)
        }

        fun retryRecentEvents() {
            val login =
                uiState.value.signedInUser
                    ?.login
                    ?.takeIf { it.isNotBlank() } ?: return
            remoteLoader.retryRecentEvents(login)
        }

        private val metaBundleFlow =
            combine(
                repository.observeTopActivePullRequests(limit = 3),
                repository.observeUnreadNotificationCount(),
                repository.observeTopRepos(limit = 5),
            ) { topPrs, unread, topRepos ->
                ProfileMetaBundle(
                    activePullRequests = topPrs,
                    unreadNotificationCount = unread,
                    recentRepos = topRepos,
                )
            }

        private val remoteBundleFlow: StateFlow<ProfileRemoteSectionsSnapshot> = remoteLoader.state

        private val syncStatusFlow =
            combine(
                accountCoordinator.isSyncing,
                statusMessage,
                statusActionLabel,
                statusEventIdFlow,
                mutationState,
            ) { syncing, message, actionLabel, eventId, mutation ->
                SyncStatusBundle(
                    isSyncing = syncing,
                    statusMessage = message,
                    statusActionLabel = actionLabel,
                    statusEventId = eventId,
                    mutation = mutation,
                )
            }

        val uiState: StateFlow<ProfileUiState> =
            combine(
                accountBundleFlow,
                metaBundleFlow,
                remoteBundleFlow,
                syncStatusFlow,
            ) { accountBundle, meta, remote, syncStatus ->
                ProfileUiState(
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
                    unreadNotificationCount = meta.unreadNotificationCount,
                    isSyncing = syncStatus.isSyncing,
                    isSavingStatus = syncStatus.mutation.isSavingStatus,
                    isClearingStatus = syncStatus.mutation.isClearingStatus,
                    statusMutationError = syncStatus.mutation.statusMutationError,
                    isSavingProfile = syncStatus.mutation.isSavingProfile,
                    profileEditError = syncStatus.mutation.profileEditError,
                    statusMessage = syncStatus.statusMessage,
                    statusActionLabel = syncStatus.statusActionLabel,
                    statusEventId = syncStatus.statusEventId,
                )
            }.flowOn(computeDispatcher)
                .distinctUntilChanged()
                .stateIn(
                    scope = scope,
                    started = SharingStarted.WhileSubscribed(5_000),
                    initialValue =
                        ProfileUiState(
                            authState = authRepository.authState.value,
                            signedInUser = (authRepository.authState.value as? AuthState.SignedIn)?.user,
                            accounts = prefsAdapter.accounts.value,
                            activeAccountLogin = prefsAdapter.activeAccountLogin.value,
                            activeAccountKey = prefsAdapter.activeAccountKey.value,
                        ),
                )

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
            val initialLogin =
                uiState.value.signedInUser
                    ?.login
                    ?.takeIf { it.isNotBlank() }
            accountCoordinator.syncNow(
                onDuringRefreshAll =
                    initialLogin?.let { login ->
                        { fetchRemoteProfileData(login) }
                    },
                onAfterRefreshAll = {
                    liveUpdateManager?.showSyncProgress(
                        stepLabel = "Refreshing profile activity…",
                        progress = 75,
                    )
                    if (initialLogin == null) {
                        val refreshedLogin =
                            uiState.value.signedInUser
                                ?.login
                                ?.takeIf { it.isNotBlank() }
                                ?: (authRepository.authState.value as? AuthState.SignedIn)
                                    ?.user
                                    ?.login
                                    ?.takeIf { it.isNotBlank() }
                        if (refreshedLogin != null) {
                            fetchRemoteProfileData(refreshedLogin)
                        }
                    }
                },
            )
        }

        fun switchAccount(
            login: String,
            host: String? = null,
        ) {
            accountCoordinator.switchAccount(
                login = login,
                host = host,
                onBeforeWidgetUpdate = { switchedLogin ->
                    clearRemoteProfileData()
                    fetchRemoteProfileData(switchedLogin)
                },
            )
        }

        fun removeAccount(
            login: String,
            host: String? = null,
        ) {
            accountCoordinator.removeAccount(
                login = login,
                host = host,
                onSignedOutAfterRemoval = {
                    clearRemoteProfileData()
                },
                onSwitchedAfterRemoval = { nextActiveLogin ->
                    clearRemoteProfileData()
                    fetchRemoteProfileData(nextActiveLogin)
                },
            )
        }

        private data class UserStatusMutationRequest(
            val emoji: String?,
            val message: String?,
            val limitedAvailability: Boolean,
            val expiresAt: String?,
            val isClearing: Boolean,
        )

        fun saveUserStatus(
            emoji: String?,
            message: String?,
            limitedAvailability: Boolean,
            expiresAt: String? = null,
            onSuccess: () -> Unit = {},
        ) {
            mutateUserStatus(
                request =
                    UserStatusMutationRequest(
                        emoji = emoji,
                        message = message,
                        limitedAvailability = limitedAvailability,
                        expiresAt = expiresAt,
                        isClearing = false,
                    ),
                onSuccess = onSuccess,
            )
        }

        fun clearUserStatus(onSuccess: () -> Unit = {}) {
            mutateUserStatus(
                request =
                    UserStatusMutationRequest(
                        emoji = "",
                        message = "",
                        limitedAvailability = false,
                        expiresAt = null,
                        isClearing = true,
                    ),
                onSuccess = onSuccess,
            )
        }

        private fun mutateUserStatus(
            request: UserStatusMutationRequest,
            onSuccess: () -> Unit,
        ) {
            val current = mutationState.value
            if (current.isSavingStatus || current.isClearingStatus) return
            scope.launch {
                mutationState.update {
                    it.copy(
                        isSavingStatus = !request.isClearing,
                        isClearingStatus = request.isClearing,
                        statusMutationError = null,
                    )
                }
                repository
                    .changeUserStatus(
                        emoji = request.emoji,
                        message = request.message,
                        limitedAvailability = request.limitedAvailability,
                        expiresAt = request.expiresAt,
                    ).fold(
                        onSuccess = { updatedStatus ->
                            mutationState.update {
                                it.copy(
                                    isSavingStatus = false,
                                    isClearingStatus = false,
                                    statusMutationError = null,
                                )
                            }
                            applyUpdatedStatus(updatedStatus)
                            val feedback =
                                if (request.isClearing || updatedStatus == null) {
                                    resolveString(R.string.profile_status_cleared, "Status cleared")
                                } else {
                                    resolveString(R.string.profile_status_updated, "Status updated")
                                }
                            emitStatusSnackbar(feedback)
                            onSuccess()
                        },
                        onFailure = { error ->
                            if (error is CancellationException) throw error
                            mutationState.update {
                                it.copy(
                                    isSavingStatus = false,
                                    isClearingStatus = false,
                                    statusMutationError = formatProfileMutationError(error),
                                )
                            }
                        },
                    )
            }
        }

        fun updateProfile(
            draft: EditProfileDraft,
            onSuccess: () -> Unit = {},
        ) {
            if (mutationState.value.isSavingProfile) return
            val trimmedBio = draft.bio.trim()
            if (trimmedBio.length > UserProfileDetail.MAX_BIO_LENGTH) {
                mutationState.update {
                    it.copy(
                        profileEditError =
                            resolvePlural(
                                R.plurals.profile_field_bio_too_long,
                                UserProfileDetail.MAX_BIO_LENGTH,
                                "Bio must be ${UserProfileDetail.MAX_BIO_LENGTH} characters or fewer",
                                UserProfileDetail.MAX_BIO_LENGTH,
                            ),
                    )
                }
                return
            }

            val request = buildProfilePatchRequest(draft, trimmedBio)
            if (!request.hasChanges) {
                mutationState.update { it.copy(profileEditError = null) }
                onSuccess()
            } else {
                submitProfilePatch(request, onSuccess)
            }
        }

        private fun buildProfilePatchRequest(
            draft: EditProfileDraft,
            trimmedBio: String,
        ): UpdateUserProfileRequest {
            val currentDetail = remoteLoader.state.value.profileDetail
            val currentUser = uiState.value.signedInUser
            val initialName = currentDetail?.name ?: currentUser?.name.orEmpty()
            val initialBio = currentDetail?.bio ?: currentUser?.bio.orEmpty()
            val initialCompany = currentDetail?.company.orEmpty()
            val initialLocation = currentDetail?.location.orEmpty()
            val initialBlog = currentDetail?.blog.orEmpty()
            val initialTwitter = currentDetail?.twitterUsername.orEmpty()

            val trimmedTwitter = draft.twitterUsername.trim().removePrefix("@")
            return UpdateUserProfileRequest(
                name = draft.name.trim().takeIf { it != initialName.trim() },
                bio = trimmedBio.takeIf { it != initialBio.trim() },
                company = draft.company.trim().takeIf { it != initialCompany.trim() },
                location = draft.location.trim().takeIf { it != initialLocation.trim() },
                blog = draft.blog.trim().takeIf { it != initialBlog.trim() },
                twitterUsername = trimmedTwitter.takeIf { it != initialTwitter.trim().removePrefix("@") },
            )
        }

        private fun submitProfilePatch(
            request: UpdateUserProfileRequest,
            onSuccess: () -> Unit,
        ) {
            scope.launch {
                mutationState.update { it.copy(isSavingProfile = true, profileEditError = null) }
                repository.updateAuthenticatedUserProfile(request).fold(
                    onSuccess = { updatedDetail ->
                        mutationState.update { it.copy(isSavingProfile = false, profileEditError = null) }
                        val preservedStatus =
                            updatedDetail.status ?: remoteLoader.state.value.profileDetail
                                ?.status
                        remoteLoader.updateProfileDetail(updatedDetail.copy(status = preservedStatus))
                        emitStatusSnackbar(resolveString(R.string.profile_updated, "Profile updated"))
                        onSuccess()
                    },
                    onFailure = { error ->
                        if (error is CancellationException) throw error
                        mutationState.update {
                            it.copy(
                                isSavingProfile = false,
                                profileEditError = formatProfileMutationError(error),
                            )
                        }
                    },
                )
            }
        }

        fun clearStatusMutationError() {
            mutationState.update { it.copy(statusMutationError = null) }
        }

        fun clearProfileEditError() {
            mutationState.update { it.copy(profileEditError = null) }
        }

        private fun applyUpdatedStatus(updatedStatus: UserStatus?) {
            val currentDetail = remoteLoader.state.value.profileDetail
            if (currentDetail != null) {
                remoteLoader.updateProfileDetail(currentDetail.copy(status = updatedStatus))
            } else {
                val login =
                    uiState.value.signedInUser
                        ?.login
                        ?.takeIf { it.isNotBlank() }
                if (login != null) {
                    remoteLoader.retryProfileDetail(login)
                }
            }
        }

        private fun emitStatusSnackbar(message: String) {
            statusMessage.value = message
            statusEventIdFlow.update { it + 1L }
        }

        private fun formatProfileMutationError(error: Throwable): String {
            val classified = GitHubErrorFormatter.classify(error)
            return if (classified == GitHubError.Forbidden) {
                resolveString(
                    R.string.profile_permission_scope_error,
                    "Your token lacks the required 'user' permission to update your profile or status. " +
                        "Sign in again to grant access.",
                )
            } else {
                GitHubErrorFormatter.run { classified.defaultEnglish() }
            }
        }

        private fun resolveString(
            resId: Int,
            fallback: String,
            vararg args: Any,
        ): String =
            appContext?.let { ctx ->
                runCatching {
                    if (args.isEmpty()) ctx.getString(resId) else ctx.getString(resId, *args)
                }.getOrDefault(fallback)
            } ?: fallback

        private fun resolvePlural(
            resId: Int,
            quantity: Int,
            fallback: String,
            vararg args: Any,
        ): String =
            appContext?.let { ctx ->
                runCatching {
                    ctx.resources.getQuantityString(resId, quantity, *args)
                }.getOrDefault(fallback)
            } ?: fallback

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
    }
