package com.lithub.android.feature.user

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.core.model.UserSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class UserProfileTab(val label: String) {
    OVERVIEW("Overview"),
    REPOSITORIES("Repos"),
    STARRED("Starred"),
    SOCIAL("Social"),
    GISTS("Gists"),
}

enum class UserRepoSort(val apiValue: String, val label: String) {
    UPDATED("updated", "Updated"),
    STARS("stars", "Stars"),
    NAME("full_name", "Name"),
}

enum class UserSocialSegment(val label: String) {
    FOLLOWERS("Followers"),
    FOLLOWING("Following"),
}

@Immutable
data class UserProfileUiState(
    val username: String = "",
    val profile: UserProfileDetail? = null,
    val isLoadingProfile: Boolean = true,
    val isRefreshing: Boolean = false,
    val profileError: String? = null,
    val isFollowPending: Boolean = false,
    val selectedTab: UserProfileTab = UserProfileTab.OVERVIEW,
    val returnTabAfterSocial: UserProfileTab? = null,

    // Overview & Repositories
    val repos: ImmutableList<RepoSummary> = persistentListOf(),
    val repoSort: UserRepoSort = UserRepoSort.UPDATED,
    val isLoadingRepos: Boolean = false,
    val reposLoaded: Boolean = false,
    val reposError: String? = null,

    val events: ImmutableList<GitHubEventItem> = persistentListOf(),
    val isLoadingEvents: Boolean = false,
    val eventsLoaded: Boolean = false,
    val eventsError: String? = null,

    // Starred
    val starredRepos: ImmutableList<RepoSummary> = persistentListOf(),
    val isLoadingStarred: Boolean = false,
    val starredLoaded: Boolean = false,
    val starredError: String? = null,

    // Social
    val socialSegment: UserSocialSegment = UserSocialSegment.FOLLOWERS,
    val followers: ImmutableList<UserSummary> = persistentListOf(),
    val isLoadingFollowers: Boolean = false,
    val followersLoaded: Boolean = false,
    val followersError: String? = null,
    val following: ImmutableList<UserSummary> = persistentListOf(),
    val isLoadingFollowing: Boolean = false,
    val followingLoaded: Boolean = false,
    val followingError: String? = null,

    // Gists & Gist detail sheet
    val gists: ImmutableList<GistSummary> = persistentListOf(),
    val isLoadingGists: Boolean = false,
    val gistsLoaded: Boolean = false,
    val gistsError: String? = null,
    val selectedGist: GistSummary? = null,
    val isLoadingGistDetail: Boolean = false,
    val gistDetailError: String? = null,

    val snackbarMessage: String? = null,
) {
    val popularRepos: ImmutableList<RepoSummary>
        get() = repos
            .sortedByDescending { it.starsCount }
            .take(4)
            .toImmutableList()

    val sortedRepos: ImmutableList<RepoSummary>
        get() = when (repoSort) {
            UserRepoSort.UPDATED -> repos
            UserRepoSort.STARS -> repos.sortedByDescending { it.starsCount }.toImmutableList()
            UserRepoSort.NAME -> repos.sortedBy { it.name.lowercase() }.toImmutableList()
        }
}

@HiltViewModel
class UserProfileViewModel @Inject constructor(
    private val repository: LitHubRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(UserProfileUiState())
    val uiState: StateFlow<UserProfileUiState> = _uiState.asStateFlow()

    private var activeUsername: String = ""
    private var initialLoadJob: Job? = null
    private var reposJob: Job? = null
    private var eventsJob: Job? = null
    private var starredJob: Job? = null
    private var followersJob: Job? = null
    private var followingJob: Job? = null
    private var gistsJob: Job? = null
    private var gistDetailJob: Job? = null

    fun load(
        username: String,
        initialTab: UserProfileTab = UserProfileTab.OVERVIEW,
        initialSocialSegment: UserSocialSegment = UserSocialSegment.FOLLOWERS,
    ) {
        val clean = username.trim()
        if (clean.isEmpty()) return
        if (activeUsername.equals(clean, ignoreCase = true) &&
            (_uiState.value.profile != null || _uiState.value.isLoadingProfile)
        ) {
            if (_uiState.value.selectedTab != initialTab ||
                (initialTab == UserProfileTab.SOCIAL && _uiState.value.socialSegment != initialSocialSegment)
            ) {
                selectStatTarget(initialTab, initialSocialSegment)
            }
            return
        }

        cancelAllJobs()
        activeUsername = clean
        _uiState.value = UserProfileUiState(
            username = clean,
            isLoadingProfile = true,
            selectedTab = initialTab,
            socialSegment = initialSocialSegment,
            isLoadingRepos = initialTab == UserProfileTab.OVERVIEW || initialTab == UserProfileTab.REPOSITORIES,
            isLoadingEvents = initialTab == UserProfileTab.OVERVIEW,
            isLoadingStarred = initialTab == UserProfileTab.STARRED,
            isLoadingFollowers = initialTab == UserProfileTab.SOCIAL && initialSocialSegment == UserSocialSegment.FOLLOWERS,
            isLoadingFollowing = initialTab == UserProfileTab.SOCIAL && initialSocialSegment == UserSocialSegment.FOLLOWING,
            isLoadingGists = initialTab == UserProfileTab.GISTS,
        )

        initialLoadJob = viewModelScope.launch {
            coroutineScope {
                launch { fetchProfile(clean) }
                when (initialTab) {
                    UserProfileTab.OVERVIEW -> {
                        launch { fetchRepos(clean, sort = UserRepoSort.UPDATED, force = true) }
                        launch { fetchEvents(clean, force = true) }
                    }
                    UserProfileTab.REPOSITORIES -> {
                        launch { fetchRepos(clean, sort = UserRepoSort.UPDATED, force = true) }
                    }
                    UserProfileTab.STARRED -> {
                        launch { fetchStarredRepos(clean, force = true) }
                    }
                    UserProfileTab.SOCIAL -> {
                        when (initialSocialSegment) {
                            UserSocialSegment.FOLLOWERS -> launch { fetchFollowers(clean, force = true) }
                            UserSocialSegment.FOLLOWING -> launch { fetchFollowing(clean, force = true) }
                        }
                    }
                    UserProfileTab.GISTS -> {
                        launch { fetchGists(clean, force = true) }
                    }
                }
            }
        }
    }

    fun refresh() {
        val username = activeUsername
        if (username.isEmpty() || _uiState.value.isRefreshing) return

        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            try {
                coroutineScope {
                    val profileDeferred = async { fetchProfile(username) }
                    val tabDeferred = async {
                        when (_uiState.value.selectedTab) {
                            UserProfileTab.OVERVIEW -> {
                                launch { fetchRepos(username, sort = _uiState.value.repoSort, force = true) }
                                launch { fetchEvents(username, force = true) }
                            }
                            UserProfileTab.REPOSITORIES -> {
                                fetchRepos(username, sort = _uiState.value.repoSort, force = true)
                            }
                            UserProfileTab.STARRED -> {
                                fetchStarredRepos(username, force = true)
                            }
                            UserProfileTab.SOCIAL -> {
                                when (_uiState.value.socialSegment) {
                                    UserSocialSegment.FOLLOWERS -> fetchFollowers(username, force = true)
                                    UserSocialSegment.FOLLOWING -> fetchFollowing(username, force = true)
                                }
                            }
                            UserProfileTab.GISTS -> {
                                fetchGists(username, force = true)
                            }
                        }
                    }
                    profileDeferred.await()
                    tabDeferred.await()
                }
            } finally {
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    fun selectTab(tab: UserProfileTab) {
        _uiState.update {
            it.copy(
                selectedTab = tab,
                returnTabAfterSocial = if (tab == UserProfileTab.SOCIAL) it.returnTabAfterSocial else null,
            )
        }
        ensureTabLoaded(tab, _uiState.value.socialSegment)
    }

    fun openSocial(segment: UserSocialSegment) {
        _uiState.update {
            it.copy(
                returnTabAfterSocial = if (it.selectedTab != UserProfileTab.SOCIAL) {
                    it.selectedTab
                } else {
                    it.returnTabAfterSocial
                },
                selectedTab = UserProfileTab.SOCIAL,
                socialSegment = segment,
            )
        }
        ensureTabLoaded(UserProfileTab.SOCIAL, segment)
    }

    fun closeSocialSubview() {
        val targetTab = _uiState.value.returnTabAfterSocial ?: UserProfileTab.OVERVIEW
        _uiState.update {
            it.copy(
                selectedTab = targetTab,
                returnTabAfterSocial = null,
            )
        }
        ensureTabLoaded(targetTab, _uiState.value.socialSegment)
    }

    fun selectStatTarget(tab: UserProfileTab, socialSegment: UserSocialSegment? = null) {
        val targetSegment = socialSegment ?: _uiState.value.socialSegment
        _uiState.update {
            it.copy(
                selectedTab = tab,
                socialSegment = targetSegment,
                returnTabAfterSocial = if (tab == UserProfileTab.SOCIAL && it.selectedTab != UserProfileTab.SOCIAL) {
                    it.selectedTab
                } else if (tab != UserProfileTab.SOCIAL) {
                    null
                } else {
                    it.returnTabAfterSocial
                },
            )
        }
        ensureTabLoaded(tab, targetSegment)
    }

    fun selectSocialSegment(segment: UserSocialSegment) {
        _uiState.update { it.copy(socialSegment = segment) }
        val username = activeUsername
        if (username.isEmpty()) return
        when (segment) {
            UserSocialSegment.FOLLOWERS -> {
                if (!_uiState.value.followersLoaded && !_uiState.value.isLoadingFollowers) {
                    followersJob = viewModelScope.launch { fetchFollowers(username, force = false) }
                }
            }
            UserSocialSegment.FOLLOWING -> {
                if (!_uiState.value.followingLoaded && !_uiState.value.isLoadingFollowing) {
                    followingJob = viewModelScope.launch { fetchFollowing(username, force = false) }
                }
            }
        }
    }

    fun selectRepoSort(sort: UserRepoSort) {
        if (_uiState.value.repoSort == sort) return
        _uiState.update { it.copy(repoSort = sort) }
    }

    fun toggleFollow() {
        val currentProfile = _uiState.value.profile ?: return
        if (currentProfile.isCurrentUser || _uiState.value.isFollowPending) return

        val willFollow = !currentProfile.isFollowing
        val optimisticFollowers = (currentProfile.followers + if (willFollow) 1 else -1).coerceAtLeast(0)
        val optimisticProfile = currentProfile.copy(
            isFollowing = willFollow,
            followers = optimisticFollowers,
        )

        _uiState.update {
            it.copy(
                profile = optimisticProfile,
                isFollowPending = true,
            )
        }

        viewModelScope.launch {
            val result = if (willFollow) {
                repository.followUser(currentProfile.login)
            } else {
                repository.unfollowUser(currentProfile.login)
            }
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isFollowPending = false,
                            snackbarMessage = if (willFollow) {
                                "Following @${currentProfile.login}"
                            } else {
                                "Unfollowed @${currentProfile.login}"
                            },
                        )
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    _uiState.update {
                        it.copy(
                            profile = currentProfile,
                            isFollowPending = false,
                            snackbarMessage = GitHubErrorFormatter.format(error),
                        )
                    }
                },
            )
        }
    }

    fun openGist(gist: GistSummary) {
        gistDetailJob?.cancel()
        _uiState.update {
            it.copy(
                selectedGist = gist,
                isLoadingGistDetail = true,
                gistDetailError = null,
            )
        }
        gistDetailJob = viewModelScope.launch {
            repository.getGistDetail(gist.id).fold(
                onSuccess = { detail ->
                    _uiState.update {
                        if (it.selectedGist?.id == gist.id) {
                            it.copy(
                                selectedGist = detail,
                                isLoadingGistDetail = false,
                                gistDetailError = null,
                            )
                        } else {
                            it
                        }
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    _uiState.update {
                        if (it.selectedGist?.id == gist.id) {
                            it.copy(
                                isLoadingGistDetail = false,
                                gistDetailError = GitHubErrorFormatter.format(error),
                            )
                        } else {
                            it
                        }
                    }
                },
            )
        }
    }

    fun retryGistDetail() {
        val current = _uiState.value.selectedGist ?: return
        openGist(current)
    }

    fun dismissGist() {
        gistDetailJob?.cancel()
        _uiState.update {
            it.copy(
                selectedGist = null,
                isLoadingGistDetail = false,
                gistDetailError = null,
            )
        }
    }

    fun retryProfile() {
        val username = activeUsername
        if (username.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingProfile = true, profileError = null) }
            fetchProfile(username)
        }
    }

    fun retryRepos() {
        val username = activeUsername
        if (username.isEmpty()) return
        reposJob?.cancel()
        reposJob = viewModelScope.launch {
            fetchRepos(username, sort = _uiState.value.repoSort, force = true)
        }
    }

    fun retryEvents() {
        val username = activeUsername
        if (username.isEmpty()) return
        eventsJob?.cancel()
        eventsJob = viewModelScope.launch {
            fetchEvents(username, force = true)
        }
    }

    fun retryStarred() {
        val username = activeUsername
        if (username.isEmpty()) return
        starredJob?.cancel()
        starredJob = viewModelScope.launch {
            fetchStarredRepos(username, force = true)
        }
    }

    fun retrySocial() {
        val username = activeUsername
        if (username.isEmpty()) return
        when (_uiState.value.socialSegment) {
            UserSocialSegment.FOLLOWERS -> {
                followersJob?.cancel()
                followersJob = viewModelScope.launch { fetchFollowers(username, force = true) }
            }
            UserSocialSegment.FOLLOWING -> {
                followingJob?.cancel()
                followingJob = viewModelScope.launch { fetchFollowing(username, force = true) }
            }
        }
    }

    fun retryGists() {
        val username = activeUsername
        if (username.isEmpty()) return
        gistsJob?.cancel()
        gistsJob = viewModelScope.launch {
            fetchGists(username, force = true)
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun ensureTabLoaded(tab: UserProfileTab, socialSegment: UserSocialSegment) {
        val username = activeUsername
        if (username.isEmpty()) return
        val state = _uiState.value

        when (tab) {
            UserProfileTab.OVERVIEW -> {
                if (!state.reposLoaded && !state.isLoadingRepos) {
                    reposJob = viewModelScope.launch { fetchRepos(username, sort = state.repoSort, force = false) }
                }
                if (!state.eventsLoaded && !state.isLoadingEvents) {
                    eventsJob = viewModelScope.launch { fetchEvents(username, force = false) }
                }
            }
            UserProfileTab.REPOSITORIES -> {
                if (!state.reposLoaded && !state.isLoadingRepos) {
                    reposJob = viewModelScope.launch { fetchRepos(username, sort = state.repoSort, force = false) }
                }
            }
            UserProfileTab.STARRED -> {
                if (!state.starredLoaded && !state.isLoadingStarred) {
                    starredJob = viewModelScope.launch { fetchStarredRepos(username, force = false) }
                }
            }
            UserProfileTab.SOCIAL -> {
                when (socialSegment) {
                    UserSocialSegment.FOLLOWERS -> {
                        if (!state.followersLoaded && !state.isLoadingFollowers) {
                            followersJob = viewModelScope.launch { fetchFollowers(username, force = false) }
                        }
                    }
                    UserSocialSegment.FOLLOWING -> {
                        if (!state.followingLoaded && !state.isLoadingFollowing) {
                            followingJob = viewModelScope.launch { fetchFollowing(username, force = false) }
                        }
                    }
                }
            }
            UserProfileTab.GISTS -> {
                if (!state.gistsLoaded && !state.isLoadingGists) {
                    gistsJob = viewModelScope.launch { fetchGists(username, force = false) }
                }
            }
        }
    }

    private suspend fun fetchProfile(username: String) {
        repository.getUserProfile(username).fold(
            onSuccess = { detail ->
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        profile = detail,
                        isLoadingProfile = false,
                        profileError = null,
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        isLoadingProfile = false,
                        profileError = GitHubErrorFormatter.format(error),
                    )
                }
            },
        )
    }

    private suspend fun fetchRepos(username: String, sort: UserRepoSort, force: Boolean) {
        if (!force && _uiState.value.reposLoaded) return
        _uiState.update { it.copy(isLoadingRepos = true, reposError = null) }
        val apiSort = if (sort == UserRepoSort.NAME) "full_name" else "updated"
        repository.getUserRepos(username, sort = apiSort).fold(
            onSuccess = { list ->
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        repos = list.toImmutableList(),
                        isLoadingRepos = false,
                        reposLoaded = true,
                        reposError = null,
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        isLoadingRepos = false,
                        reposError = GitHubErrorFormatter.format(error),
                    )
                }
            },
        )
    }

    private suspend fun fetchEvents(username: String, force: Boolean) {
        if (!force && _uiState.value.eventsLoaded) return
        _uiState.update { it.copy(isLoadingEvents = true, eventsError = null) }
        repository.getUserPublicEvents(username).fold(
            onSuccess = { list ->
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        events = list.toImmutableList(),
                        isLoadingEvents = false,
                        eventsLoaded = true,
                        eventsError = null,
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        isLoadingEvents = false,
                        eventsError = GitHubErrorFormatter.format(error),
                    )
                }
            },
        )
    }

    private suspend fun fetchStarredRepos(username: String, force: Boolean) {
        if (!force && _uiState.value.starredLoaded) return
        _uiState.update { it.copy(isLoadingStarred = true, starredError = null) }
        repository.getUserStarredRepos(username).fold(
            onSuccess = { list ->
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        starredRepos = list.toImmutableList(),
                        isLoadingStarred = false,
                        starredLoaded = true,
                        starredError = null,
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        isLoadingStarred = false,
                        starredError = GitHubErrorFormatter.format(error),
                    )
                }
            },
        )
    }

    private suspend fun fetchFollowers(username: String, force: Boolean) {
        if (!force && _uiState.value.followersLoaded) return
        _uiState.update { it.copy(isLoadingFollowers = true, followersError = null) }
        repository.getUserFollowers(username).fold(
            onSuccess = { list ->
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        followers = list.toImmutableList(),
                        isLoadingFollowers = false,
                        followersLoaded = true,
                        followersError = null,
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        isLoadingFollowers = false,
                        followersError = GitHubErrorFormatter.format(error),
                    )
                }
            },
        )
    }

    private suspend fun fetchFollowing(username: String, force: Boolean) {
        if (!force && _uiState.value.followingLoaded) return
        _uiState.update { it.copy(isLoadingFollowing = true, followingError = null) }
        repository.getUserFollowing(username).fold(
            onSuccess = { list ->
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        following = list.toImmutableList(),
                        isLoadingFollowing = false,
                        followingLoaded = true,
                        followingError = null,
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        isLoadingFollowing = false,
                        followingError = GitHubErrorFormatter.format(error),
                    )
                }
            },
        )
    }

    private suspend fun fetchGists(username: String, force: Boolean) {
        if (!force && _uiState.value.gistsLoaded) return
        _uiState.update { it.copy(isLoadingGists = true, gistsError = null) }
        repository.getUserGists(username).fold(
            onSuccess = { list ->
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        gists = list.toImmutableList(),
                        isLoadingGists = false,
                        gistsLoaded = true,
                        gistsError = null,
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        isLoadingGists = false,
                        gistsError = GitHubErrorFormatter.format(error),
                    )
                }
            },
        )
    }

    private fun cancelAllJobs() {
        initialLoadJob?.cancel()
        reposJob?.cancel()
        eventsJob?.cancel()
        starredJob?.cancel()
        followersJob?.cancel()
        followingJob?.cancel()
        gistsJob?.cancel()
        gistDetailJob?.cancel()
    }
}
