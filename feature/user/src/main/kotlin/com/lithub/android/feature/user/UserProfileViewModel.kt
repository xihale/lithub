package com.lithub.android.feature.user

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.designsystem.component.toUiText
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.GistCommentItem
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.OrgTeamSummary
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.core.model.UserSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class UserProfileTab(
    val label: String,
) {
    OVERVIEW("Overview"),
    REPOSITORIES("Repos"),
    STARRED("Starred"),
    SOCIAL("Social"),
    GISTS("Gists"),
    MEMBERS("Members"),
    TEAMS("Teams"),
}

enum class UserRepoSort(
    val apiValue: String,
    val label: String,
) {
    UPDATED("updated", "Updated"),
    STARS("stars", "Stars"),
    NAME("full_name", "Name"),
}

enum class UserSocialSegment(
    val label: String,
) {
    FOLLOWERS("Followers"),
    FOLLOWING("Following"),
}

@Immutable
data class UserProfileUiState(
    val username: String = "",
    val profile: UserProfileDetail? = null,
    val isLoadingProfile: Boolean = true,
    val isRefreshing: Boolean = false,
    val profileError: GitHubError? = null,
    val isFollowPending: Boolean = false,
    val selectedTab: UserProfileTab = UserProfileTab.OVERVIEW,
    val returnTabAfterSocial: UserProfileTab? = null,
    // Overview & Repositories
    val repos: ImmutableList<RepoSummary> = persistentListOf(),
    val repoSort: UserRepoSort = UserRepoSort.UPDATED,
    val isLoadingRepos: Boolean = false,
    val reposLoaded: Boolean = false,
    val reposError: GitHubError? = null,
    val reposPage: Int = 1,
    val hasMoreRepos: Boolean = false,
    val isLoadingMoreRepos: Boolean = false,
    val reposLoadMoreError: GitHubError? = null,
    val events: ImmutableList<GitHubEventItem> = persistentListOf(),
    val contributionCalendar: ContributionCalendar = ContributionCalendar(),
    val isLoadingEvents: Boolean = false,
    val eventsLoaded: Boolean = false,
    val eventsError: GitHubError? = null,
    // Starred
    val starredRepos: ImmutableList<RepoSummary> = persistentListOf(),
    val isLoadingStarred: Boolean = false,
    val starredLoaded: Boolean = false,
    val starredError: GitHubError? = null,
    val starredPage: Int = 1,
    val hasMoreStarred: Boolean = false,
    val isLoadingMoreStarred: Boolean = false,
    val starredLoadMoreError: GitHubError? = null,
    // Social
    val socialSegment: UserSocialSegment = UserSocialSegment.FOLLOWERS,
    val followers: ImmutableList<UserSummary> = persistentListOf(),
    val isLoadingFollowers: Boolean = false,
    val followersLoaded: Boolean = false,
    val followersError: GitHubError? = null,
    val followersPage: Int = 1,
    val hasMoreFollowers: Boolean = false,
    val isLoadingMoreFollowers: Boolean = false,
    val followersLoadMoreError: GitHubError? = null,
    val following: ImmutableList<UserSummary> = persistentListOf(),
    val isLoadingFollowing: Boolean = false,
    val followingLoaded: Boolean = false,
    val followingError: GitHubError? = null,
    val followingPage: Int = 1,
    val hasMoreFollowing: Boolean = false,
    val isLoadingMoreFollowing: Boolean = false,
    val followingLoadMoreError: GitHubError? = null,
    // Gists & Gist detail sheet (B5)
    val gists: ImmutableList<GistSummary> = persistentListOf(),
    val isLoadingGists: Boolean = false,
    val gistsLoaded: Boolean = false,
    val gistsError: GitHubError? = null,
    val gistsPage: Int = 1,
    val hasMoreGists: Boolean = false,
    val isLoadingMoreGists: Boolean = false,
    val gistsLoadMoreError: GitHubError? = null,
    val selectedGist: GistSummary? = null,
    val isLoadingGistDetail: Boolean = false,
    val isRefreshingGistDetail: Boolean = false,
    val gistDetailError: GitHubError? = null,
    val gistComments: ImmutableList<GistCommentItem> = persistentListOf(),
    val isLoadingGistComments: Boolean = false,
    val gistCommentsError: GitHubError? = null,
    val gistCommentsPage: Int = 1,
    val hasMoreGistComments: Boolean = false,
    val isLoadingMoreGistComments: Boolean = false,
    val gistCommentsLoadMoreError: GitHubError? = null,
    val isPostingGistComment: Boolean = false,
    val isCreateGistDialogVisible: Boolean = false,
    val isCreatingGist: Boolean = false,
    val createGistError: UiText? = null,
    val editingGist: GistSummary? = null,
    val isUpdatingGist: Boolean = false,
    val updateGistError: UiText? = null,
    val deletingGist: GistSummary? = null,
    val isDeletingGist: Boolean = false,
    // Organization members & teams (B8)
    val orgMembers: ImmutableList<UserSummary> = persistentListOf(),
    val isLoadingOrgMembers: Boolean = false,
    val orgMembersLoaded: Boolean = false,
    val orgMembersError: GitHubError? = null,
    val orgMembersPage: Int = 1,
    val hasMoreOrgMembers: Boolean = false,
    val isLoadingMoreOrgMembers: Boolean = false,
    val orgMembersLoadMoreError: GitHubError? = null,
    val orgTeams: ImmutableList<OrgTeamSummary> = persistentListOf(),
    val isLoadingOrgTeams: Boolean = false,
    val orgTeamsLoaded: Boolean = false,
    val orgTeamsError: UiText? = null,
    val orgTeamsScopeMissing: Boolean = false,
    val snackbarMessage: UiText? = null,
    val snackbarError: GitHubError? = null,
    val pinnedRepos: ImmutableList<RepoSummary> = persistentListOf(),
    val popularRepos: ImmutableList<RepoSummary> = persistentListOf(),
    val sortedRepos: ImmutableList<RepoSummary> = persistentListOf(),
)

private fun computePopularRepos(repos: ImmutableList<RepoSummary>): ImmutableList<RepoSummary> =
    repos
        .sortedByDescending { it.starsCount }
        .take(4)
        .toImmutableList()

private fun computeSortedRepos(
    repos: ImmutableList<RepoSummary>,
    repoSort: UserRepoSort,
): ImmutableList<RepoSummary> =
    when (repoSort) {
        UserRepoSort.UPDATED -> repos
        UserRepoSort.STARS -> repos.sortedByDescending { it.starsCount }.toImmutableList()
        UserRepoSort.NAME -> repos.sortedBy { it.name.lowercase() }.toImmutableList()
    }

@HiltViewModel
class UserProfileViewModel : ViewModel {
    private val repository: LitHubRepository

    @Inject
    constructor(repository: LitHubRepository) : super() {
        this.repository = repository
    }

    internal constructor(
        repository: LitHubRepository,
        viewModelScope: CoroutineScope,
    ) : super(viewModelScope) {
        this.repository = repository
    }

    private val _uiState = MutableStateFlow(UserProfileUiState())
    val uiState: StateFlow<UserProfileUiState> = _uiState.asStateFlow()

    private var activeUsername: String = ""
    private var initialLoadJob: Job? = null
    private var refreshJob: Job? = null
    private var profileJob: Job? = null
    private var reposJob: Job? = null
    private var loadMoreReposJob: Job? = null
    private var eventsJob: Job? = null
    private var starredJob: Job? = null
    private var followersJob: Job? = null
    private var followingJob: Job? = null
    private var gistsJob: Job? = null
    private var loadMoreGistsJob: Job? = null
    private var gistDetailJob: Job? = null
    private var gistCommentsJob: Job? = null
    private var loadMoreGistCommentsJob: Job? = null
    private var orgMembersJob: Job? = null
    private var orgTeamsJob: Job? = null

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
        _uiState.value =
            UserProfileUiState(
                username = clean,
                isLoadingProfile = true,
                selectedTab = initialTab,
                socialSegment = initialSocialSegment,
                isLoadingRepos = initialTab == UserProfileTab.OVERVIEW || initialTab == UserProfileTab.REPOSITORIES,
                isLoadingEvents = initialTab == UserProfileTab.OVERVIEW,
                isLoadingStarred = initialTab == UserProfileTab.STARRED,
                isLoadingFollowers =
                    initialTab == UserProfileTab.SOCIAL && initialSocialSegment == UserSocialSegment.FOLLOWERS,
                isLoadingFollowing =
                    initialTab == UserProfileTab.SOCIAL && initialSocialSegment == UserSocialSegment.FOLLOWING,
                isLoadingGists = initialTab == UserProfileTab.GISTS,
                isLoadingOrgMembers = initialTab == UserProfileTab.MEMBERS,
                isLoadingOrgTeams = initialTab == UserProfileTab.TEAMS,
            )

        initialLoadJob =
            viewModelScope.launch {
                coroutineScope {
                    val profileDeferred = async { fetchProfile(clean) }
                    when (initialTab) {
                        UserProfileTab.OVERVIEW -> {
                            launch { fetchRepos(clean, sort = UserRepoSort.UPDATED, force = true) }
                            launch { fetchPinnedRepos(clean) }
                            launch {
                                val profile = profileDeferred.await()
                                val isOrg = profile?.type.equals("Organization", ignoreCase = true)
                                if (!isOrg) {
                                    launch { fetchContributionCalendar(clean) }
                                }
                                fetchEvents(clean, force = true, isOrganization = isOrg)
                            }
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
                        UserProfileTab.MEMBERS -> {
                            launch { fetchOrgMembers(clean, force = true) }
                        }
                        UserProfileTab.TEAMS -> {
                            launch { fetchOrgTeams(clean, force = true) }
                        }
                    }
                }
            }
    }

    fun refresh() {
        val username = activeUsername
        if (username.isEmpty() || _uiState.value.isRefreshing) return

        refreshJob?.cancel()
        refreshJob =
            viewModelScope.launch {
                _uiState.update { it.copy(isRefreshing = true) }
                try {
                    repository.withForceRefresh {
                        coroutineScope {
                            val profileDeferred = async { fetchProfile(username) }
                            val tabDeferred =
                                async {
                                    when (_uiState.value.selectedTab) {
                                        UserProfileTab.OVERVIEW -> {
                                            launch {
                                                fetchRepos(
                                                    username,
                                                    sort = _uiState.value.repoSort,
                                                    force = true,
                                                )
                                            }
                                            launch { fetchPinnedRepos(username) }
                                            launch {
                                                val profile = profileDeferred.await() ?: _uiState.value.profile
                                                val isOrg = profile?.type.equals("Organization", ignoreCase = true)
                                                if (!isOrg) {
                                                    launch { fetchContributionCalendar(username) }
                                                }
                                                fetchEvents(username, force = true, isOrganization = isOrg)
                                            }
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
                                        UserProfileTab.MEMBERS -> {
                                            fetchOrgMembers(username, force = true)
                                        }
                                        UserProfileTab.TEAMS -> {
                                            fetchOrgTeams(username, force = true)
                                        }
                                    }
                                }
                            profileDeferred.await()
                            tabDeferred.await()
                        }
                    }
                } finally {
                    if (activeUsername.equals(username, ignoreCase = true)) {
                        _uiState.update { it.copy(isRefreshing = false) }
                    }
                }
            }
    }

    fun selectTab(tab: UserProfileTab) {
        val resolvedTab =
            if (isOrgProfile() && !isOrgSupportedTab(tab)) {
                UserProfileTab.OVERVIEW
            } else {
                tab
            }
        _uiState.update {
            it.copy(
                selectedTab = resolvedTab,
                returnTabAfterSocial = if (resolvedTab == UserProfileTab.SOCIAL) it.returnTabAfterSocial else null,
            )
        }
        ensureTabLoaded(resolvedTab, _uiState.value.socialSegment)
    }

    fun openSocial(segment: UserSocialSegment) {
        if (isOrgProfile()) return
        _uiState.update {
            it.copy(
                returnTabAfterSocial =
                    if (it.selectedTab != UserProfileTab.SOCIAL) {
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
        val rawTarget = _uiState.value.returnTabAfterSocial ?: UserProfileTab.OVERVIEW
        val targetTab =
            if (isOrgProfile() && !isOrgSupportedTab(rawTarget)) {
                UserProfileTab.OVERVIEW
            } else {
                rawTarget
            }
        _uiState.update {
            it.copy(
                selectedTab = targetTab,
                returnTabAfterSocial = null,
            )
        }
        ensureTabLoaded(targetTab, _uiState.value.socialSegment)
    }

    fun selectStatTarget(
        tab: UserProfileTab,
        socialSegment: UserSocialSegment? = null,
    ) {
        val resolvedTab =
            if (isOrgProfile() && !isOrgSupportedTab(tab)) {
                UserProfileTab.OVERVIEW
            } else {
                tab
            }
        val targetSegment = socialSegment ?: _uiState.value.socialSegment
        _uiState.update {
            it.copy(
                selectedTab = resolvedTab,
                socialSegment = targetSegment,
                returnTabAfterSocial =
                    if (resolvedTab == UserProfileTab.SOCIAL &&
                        it.selectedTab != UserProfileTab.SOCIAL
                    ) {
                        it.selectedTab
                    } else if (resolvedTab != UserProfileTab.SOCIAL) {
                        null
                    } else {
                        it.returnTabAfterSocial
                    },
            )
        }
        ensureTabLoaded(resolvedTab, targetSegment)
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
        val current = _uiState.value
        if (current.repoSort == sort) return
        val currentApiSort = if (current.repoSort == UserRepoSort.NAME) "full_name" else "updated"
        val nextApiSort = if (sort == UserRepoSort.NAME) "full_name" else "updated"
        val needsServerRefetch = current.hasMoreRepos || currentApiSort != nextApiSort

        if (!needsServerRefetch) {
            _uiState.update { state ->
                state.copy(
                    repoSort = sort,
                    sortedRepos = computeSortedRepos(state.repos, sort),
                    reposLoadMoreError = null,
                )
            }
            return
        }

        val username = activeUsername
        loadMoreReposJob?.cancel()
        _uiState.update { state ->
            state.copy(
                repoSort = sort,
                sortedRepos = computeSortedRepos(state.repos, sort),
                reposPage = 1,
                hasMoreRepos = false,
                isLoadingMoreRepos = false,
                reposLoadMoreError = null,
            )
        }
        if (username.isNotEmpty()) {
            reposJob?.cancel()
            reposJob =
                viewModelScope.launch {
                    fetchRepos(username, sort = sort, force = true)
                }
        }
    }

    fun toggleFollow() {
        val currentProfile = _uiState.value.profile ?: return
        if (currentProfile.isCurrentUser || isOrgProfile(currentProfile) || _uiState.value.isFollowPending) return

        val willFollow = !currentProfile.isFollowing
        val optimisticFollowers = (currentProfile.followers + if (willFollow) 1 else -1).coerceAtLeast(0)
        val optimisticProfile =
            currentProfile.copy(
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
            val result =
                if (willFollow) {
                    repository.followUser(currentProfile.login)
                } else {
                    repository.unfollowUser(currentProfile.login)
                }
            result.fold(
                onSuccess = {
                    if (!activeUsername.equals(currentProfile.login, ignoreCase = true)) return@fold
                    _uiState.update {
                        it.copy(
                            isFollowPending = false,
                            snackbarMessage =
                                UiText.StringResource(
                                    if (willFollow) {
                                        R.string.user_snackbar_following
                                    } else {
                                        R.string.user_snackbar_unfollowed
                                    },
                                    currentProfile.login,
                                ),
                        )
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    if (!activeUsername.equals(currentProfile.login, ignoreCase = true)) return@fold
                    _uiState.update {
                        it.copy(
                            profile = currentProfile,
                            isFollowPending = false,
                            snackbarError = GitHubErrorFormatter.classify(error),
                            snackbarMessage = null,
                        )
                    }
                },
            )
        }
    }

    // --- B5: Gist Detail, Comments & CRUD ---

    fun openGist(gist: GistSummary) {
        gistDetailJob?.cancel()
        gistCommentsJob?.cancel()
        loadMoreGistCommentsJob?.cancel()
        _uiState.update {
            it.copy(
                selectedGist = gist,
                isLoadingGistDetail = true,
                isRefreshingGistDetail = false,
                gistDetailError = null,
                gistComments = persistentListOf(),
                isLoadingGistComments = true,
                gistCommentsError = null,
                gistCommentsPage = 1,
                hasMoreGistComments = false,
                isLoadingMoreGistComments = false,
                gistCommentsLoadMoreError = null,
                isPostingGistComment = false,
            )
        }
        gistDetailJob =
            viewModelScope.launch {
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
                                    gistDetailError = GitHubErrorFormatter.classify(error),
                                )
                            } else {
                                it
                            }
                        }
                    },
                )
            }
        gistCommentsJob =
            viewModelScope.launch {
                fetchGistComments(gist.id)
            }
    }

    fun refreshGistDetail() {
        val current = _uiState.value.selectedGist ?: return
        if (_uiState.value.isRefreshingGistDetail) return
        gistDetailJob?.cancel()
        gistCommentsJob?.cancel()
        _uiState.update {
            if (it.selectedGist?.id == current.id) {
                it.copy(
                    isRefreshingGistDetail = true,
                    gistDetailError = null,
                    gistCommentsError = null,
                )
            } else {
                it
            }
        }
        gistDetailJob =
            viewModelScope.launch {
                try {
                    repository.withForceRefresh {
                        coroutineScope {
                            val detailDeferred = async { repository.getGistDetail(current.id) }
                            val commentsDeferred = async { fetchGistComments(current.id) }
                            detailDeferred.await().fold(
                                onSuccess = { detail ->
                                    _uiState.update {
                                        if (it.selectedGist?.id == current.id) {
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
                                        if (it.selectedGist?.id == current.id) {
                                            it.copy(
                                                isLoadingGistDetail = false,
                                                gistDetailError = GitHubErrorFormatter.classify(error),
                                            )
                                        } else {
                                            it
                                        }
                                    }
                                },
                            )
                            commentsDeferred.await()
                        }
                    }
                } finally {
                    _uiState.update {
                        if (it.selectedGist?.id == current.id) {
                            it.copy(isRefreshingGistDetail = false)
                        } else {
                            it
                        }
                    }
                }
            }
    }

    fun retryGistDetail() {
        val current = _uiState.value.selectedGist ?: return
        if (current.files.any { it.content != null }) {
            refreshGistDetail()
        } else {
            openGist(current)
        }
    }

    fun retryGistComments() {
        val gistId = _uiState.value.selectedGist?.id ?: return
        gistCommentsJob?.cancel()
        loadMoreGistCommentsJob?.cancel()
        gistCommentsJob =
            viewModelScope.launch {
                fetchGistComments(gistId)
            }
    }

    fun loadMoreGistComments() {
        val state = _uiState.value
        val gistId = state.selectedGist?.id ?: return
        if (!state.hasMoreGistComments || state.isLoadingMoreGistComments || state.isLoadingGistComments) return
        val nextPage = state.gistCommentsPage + 1
        _uiState.update {
            if (it.selectedGist?.id == gistId) {
                it.copy(isLoadingMoreGistComments = true, gistCommentsLoadMoreError = null)
            } else {
                it
            }
        }
        loadMoreGistCommentsJob?.cancel()
        loadMoreGistCommentsJob =
            viewModelScope.launch {
                repository.getGistComments(gistId, page = nextPage).fold(
                    onSuccess = { paged ->
                        _uiState.update { current ->
                            if (current.selectedGist?.id != gistId) return@update current
                            val existingIds = current.gistComments.mapTo(HashSet()) { it.id }
                            val appended = paged.items.filterNot { it.id in existingIds }
                            current.copy(
                                gistComments = (current.gistComments + appended).toImmutableList(),
                                gistCommentsPage = paged.page,
                                hasMoreGistComments = paged.hasNextPage,
                                isLoadingMoreGistComments = false,
                                gistCommentsLoadMoreError = null,
                            )
                        }
                    },
                    onFailure = { error ->
                        if (error is CancellationException) throw error
                        _uiState.update { current ->
                            if (current.selectedGist?.id != gistId) return@update current
                            current.copy(
                                isLoadingMoreGistComments = false,
                                gistCommentsLoadMoreError = GitHubErrorFormatter.classify(error),
                            )
                        }
                    },
                )
            }
    }

    fun postGistComment(
        body: String,
        onSuccess: () -> Unit = {},
    ) {
        val gist = _uiState.value.selectedGist ?: return
        val trimmed = body.trim()
        if (trimmed.isEmpty() || _uiState.value.isPostingGistComment) return

        val username = activeUsername
        _uiState.update { it.copy(isPostingGistComment = true) }
        viewModelScope.launch {
            repository.addGistComment(gist.id, trimmed).fold(
                onSuccess = { created ->
                    if (!activeUsername.equals(username, ignoreCase = true)) return@fold
                    var appended = false
                    _uiState.update { current ->
                        if (current.selectedGist?.id != gist.id) {
                            current.copy(isPostingGistComment = false)
                        } else {
                            appended = true
                            val updatedSelected =
                                current.selectedGist.copy(
                                    commentsCount = current.selectedGist.commentsCount + 1,
                                )
                            val updatedGists =
                                current.gists
                                    .map { item ->
                                        if (item.id == gist.id) {
                                            item.copy(commentsCount = item.commentsCount + 1)
                                        } else {
                                            item
                                        }
                                    }.toImmutableList()
                            current.copy(
                                selectedGist = updatedSelected,
                                gists = updatedGists,
                                gistComments = (current.gistComments + created).toImmutableList(),
                                isPostingGistComment = false,
                                snackbarMessage = UiText.StringResource(R.string.user_gist_snackbar_comment_posted),
                            )
                        }
                    }
                    if (appended) {
                        onSuccess()
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    if (!activeUsername.equals(username, ignoreCase = true)) return@fold
                    _uiState.update {
                        it.copy(
                            isPostingGistComment = false,
                            snackbarError = GitHubErrorFormatter.classify(error),
                            snackbarMessage = null,
                        )
                    }
                },
            )
        }
    }

    fun openCreateGistDialog() {
        if (_uiState.value.profile?.isCurrentUser != true) return
        _uiState.update {
            it.copy(
                isCreateGistDialogVisible = true,
                createGistError = null,
            )
        }
    }

    fun dismissCreateGistDialog() {
        if (_uiState.value.isCreatingGist) return
        _uiState.update {
            it.copy(
                isCreateGistDialogVisible = false,
                createGistError = null,
            )
        }
    }

    fun createGist(
        description: String,
        filename: String,
        content: String,
        isPublic: Boolean,
    ) {
        if (_uiState.value.isCreatingGist) return
        val cleanFilename = filename.trim()
        if (cleanFilename.isEmpty()) {
            _uiState.update {
                it.copy(createGistError = UiText.StringResource(R.string.user_gist_validation_filename_required))
            }
            return
        }
        if (content.isBlank()) {
            _uiState.update {
                it.copy(createGistError = UiText.StringResource(R.string.user_gist_validation_content_required))
            }
            return
        }

        val username = activeUsername
        _uiState.update { it.copy(isCreatingGist = true, createGistError = null) }
        viewModelScope.launch {
            repository
                .createGist(
                    description = description.trim(),
                    files = mapOf(cleanFilename to content),
                    isPublic = isPublic,
                ).fold(
                    onSuccess = { created ->
                        if (!activeUsername.equals(username, ignoreCase = true)) return@fold
                        _uiState.update { current ->
                            val updatedList =
                                (listOf(created) + current.gists.filterNot { it.id == created.id })
                                    .toImmutableList()
                            current.copy(
                                gists = updatedList,
                                gistsLoaded = true,
                                isCreateGistDialogVisible = false,
                                isCreatingGist = false,
                                createGistError = null,
                                snackbarMessage = UiText.StringResource(R.string.user_gist_snackbar_created),
                            )
                        }
                    },
                    onFailure = { error ->
                        if (error is CancellationException) throw error
                        if (!activeUsername.equals(username, ignoreCase = true)) return@fold
                        _uiState.update {
                            it.copy(
                                isCreatingGist = false,
                                createGistError = GitHubErrorFormatter.classify(error).toUiText(),
                            )
                        }
                    },
                )
        }
    }

    fun openEditGistDialog(gist: GistSummary) {
        if (_uiState.value.profile?.isCurrentUser != true) return
        _uiState.update {
            it.copy(
                editingGist = gist,
                updateGistError = null,
            )
        }
    }

    fun dismissEditGistDialog() {
        if (_uiState.value.isUpdatingGist) return
        _uiState.update {
            it.copy(
                editingGist = null,
                updateGistError = null,
            )
        }
    }

    fun updateGist(
        gistId: String,
        description: String,
        originalFilename: String?,
        filename: String,
        content: String,
    ) {
        if (_uiState.value.isUpdatingGist) return
        val cleanFilename = filename.trim()
        if (cleanFilename.isEmpty()) {
            _uiState.update {
                it.copy(updateGistError = UiText.StringResource(R.string.user_gist_validation_filename_required))
            }
            return
        }
        if (content.isBlank()) {
            _uiState.update {
                it.copy(updateGistError = UiText.StringResource(R.string.user_gist_validation_content_required))
            }
            return
        }

        val filesPayload =
            buildMap<String, String?> {
                if (!originalFilename.isNullOrBlank() && originalFilename != cleanFilename) {
                    put(originalFilename, null)
                }
                put(cleanFilename, content)
            }

        val username = activeUsername
        _uiState.update { it.copy(isUpdatingGist = true, updateGistError = null) }
        viewModelScope.launch {
            repository
                .updateGist(
                    gistId = gistId,
                    description = description.trim(),
                    files = filesPayload,
                ).fold(
                    onSuccess = { updated ->
                        if (!activeUsername.equals(username, ignoreCase = true)) return@fold
                        _uiState.update { current ->
                            val updatedList =
                                current.gists
                                    .map { item ->
                                        if (item.id == updated.id) updated else item
                                    }.toImmutableList()
                            current.copy(
                                gists = updatedList,
                                selectedGist =
                                    if (current.selectedGist?.id ==
                                        updated.id
                                    ) {
                                        updated
                                    } else {
                                        current.selectedGist
                                    },
                                editingGist = null,
                                isUpdatingGist = false,
                                updateGistError = null,
                                snackbarMessage = UiText.StringResource(R.string.user_gist_snackbar_updated),
                            )
                        }
                    },
                    onFailure = { error ->
                        if (error is CancellationException) throw error
                        if (!activeUsername.equals(username, ignoreCase = true)) return@fold
                        _uiState.update {
                            it.copy(
                                isUpdatingGist = false,
                                updateGistError = GitHubErrorFormatter.classify(error).toUiText(),
                            )
                        }
                    },
                )
        }
    }

    fun requestDeleteGist(gist: GistSummary) {
        if (_uiState.value.profile?.isCurrentUser != true) return
        _uiState.update { it.copy(deletingGist = gist) }
    }

    fun dismissDeleteGistDialog() {
        if (_uiState.value.isDeletingGist) return
        _uiState.update { it.copy(deletingGist = null) }
    }

    fun confirmDeleteGist() {
        val target = _uiState.value.deletingGist ?: return
        if (_uiState.value.isDeletingGist) return
        val username = activeUsername
        _uiState.update { it.copy(isDeletingGist = true) }
        viewModelScope.launch {
            repository.deleteGist(target.id).fold(
                onSuccess = {
                    if (!activeUsername.equals(username, ignoreCase = true)) return@fold
                    gistDetailJob?.cancel()
                    gistCommentsJob?.cancel()
                    _uiState.update { current ->
                        current.copy(
                            gists = current.gists.filterNot { it.id == target.id }.toImmutableList(),
                            selectedGist = if (current.selectedGist?.id == target.id) null else current.selectedGist,
                            gistComments =
                                if (current.selectedGist?.id ==
                                    target.id
                                ) {
                                    persistentListOf()
                                } else {
                                    current.gistComments
                                },
                            deletingGist = null,
                            isDeletingGist = false,
                            snackbarMessage = UiText.StringResource(R.string.user_gist_snackbar_deleted),
                        )
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    if (!activeUsername.equals(username, ignoreCase = true)) return@fold
                    _uiState.update {
                        it.copy(
                            deletingGist = null,
                            isDeletingGist = false,
                            snackbarError = GitHubErrorFormatter.classify(error),
                            snackbarMessage = null,
                        )
                    }
                },
            )
        }
    }

    fun dismissGist() {
        gistDetailJob?.cancel()
        gistCommentsJob?.cancel()
        loadMoreGistCommentsJob?.cancel()
        _uiState.update {
            it.copy(
                selectedGist = null,
                isLoadingGistDetail = false,
                isRefreshingGistDetail = false,
                gistDetailError = null,
                gistComments = persistentListOf(),
                isLoadingGistComments = false,
                gistCommentsError = null,
                gistCommentsPage = 1,
                hasMoreGistComments = false,
                isLoadingMoreGistComments = false,
                gistCommentsLoadMoreError = null,
                isPostingGistComment = false,
            )
        }
    }

    fun retryProfile() {
        val username = activeUsername
        if (username.isEmpty()) return
        profileJob?.cancel()
        profileJob =
            viewModelScope.launch {
                _uiState.update { it.copy(isLoadingProfile = true, profileError = null) }
                fetchProfile(username)
            }
    }

    fun retryRepos() {
        val username = activeUsername
        if (username.isEmpty()) return
        reposJob?.cancel()
        reposJob =
            viewModelScope.launch {
                fetchRepos(username, sort = _uiState.value.repoSort, force = true)
            }
    }

    fun retryEvents() {
        val username = activeUsername
        if (username.isEmpty()) return
        eventsJob?.cancel()
        eventsJob =
            viewModelScope.launch {
                fetchEvents(username, force = true)
            }
    }

    fun retryStarred() {
        val username = activeUsername
        if (username.isEmpty()) return
        starredJob?.cancel()
        starredJob =
            viewModelScope.launch {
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
        loadMoreGistsJob?.cancel()
        gistsJob =
            viewModelScope.launch {
                fetchGists(username, force = true)
            }
    }

    fun loadMoreGists() {
        val username = activeUsername
        val state = _uiState.value
        if (username.isEmpty() || !state.hasMoreGists) return
        if (state.isLoadingMoreGists || state.isLoadingGists) return
        val nextPage = state.gistsPage + 1
        _uiState.update { it.copy(isLoadingMoreGists = true, gistsLoadMoreError = null) }
        loadMoreGistsJob?.cancel()
        loadMoreGistsJob =
            viewModelScope.launch {
                repository.getUserGists(username, page = nextPage).fold(
                    onSuccess = { paged ->
                        if (!activeUsername.equals(username, ignoreCase = true)) return@fold
                        _uiState.update { current ->
                            val existingIds = current.gists.mapTo(HashSet()) { it.id }
                            val appended = paged.items.filterNot { it.id in existingIds }
                            current.copy(
                                gists = (current.gists + appended).toImmutableList(),
                                gistsPage = paged.page,
                                hasMoreGists = paged.hasNextPage,
                                isLoadingMoreGists = false,
                                gistsLoadMoreError = null,
                            )
                        }
                    },
                    onFailure = { error ->
                        if (error is CancellationException) throw error
                        if (!activeUsername.equals(username, ignoreCase = true)) return@fold
                        _uiState.update {
                            it.copy(
                                isLoadingMoreGists = false,
                                gistsLoadMoreError = GitHubErrorFormatter.classify(error),
                            )
                        }
                    },
                )
            }
    }

    fun refreshGistsIfLoaded() {
        val username = activeUsername
        val state = _uiState.value
        if (username.isEmpty() || (!state.gistsLoaded && state.selectedTab != UserProfileTab.GISTS)) {
            return
        }
        gistsJob?.cancel()
        gistsJob =
            viewModelScope.launch {
                repository.withForceRefresh {
                    fetchGists(username, force = true)
                }
            }
    }

    fun retryOrgMembers() {
        val username = activeUsername
        if (username.isEmpty()) return
        orgMembersJob?.cancel()
        orgMembersJob =
            viewModelScope.launch {
                fetchOrgMembers(username, force = true)
            }
    }

    fun retryOrgTeams() {
        val username = activeUsername
        if (username.isEmpty()) return
        orgTeamsJob?.cancel()
        orgTeamsJob =
            viewModelScope.launch {
                fetchOrgTeams(username, force = true)
            }
    }

    fun loadMoreOrgMembers() {
        val username = activeUsername
        val state = _uiState.value
        if (username.isEmpty() ||
            !state.hasMoreOrgMembers ||
            state.isLoadingMoreOrgMembers ||
            state.isLoadingOrgMembers
        ) {
            return
        }
        val nextPage = state.orgMembersPage + 1
        _uiState.update { it.copy(isLoadingMoreOrgMembers = true, orgMembersLoadMoreError = null) }
        viewModelScope.launch {
            repository.getOrgMembersPaged(username, page = nextPage).fold(
                onSuccess = { paged ->
                    if (!activeUsername.equals(username, ignoreCase = true)) return@fold
                    _uiState.update { current ->
                        val existingLogins = current.orgMembers.mapTo(HashSet()) { it.login.lowercase() }
                        val appended = paged.items.filterNot { it.login.lowercase() in existingLogins }
                        current.copy(
                            orgMembers = (current.orgMembers + appended).toImmutableList(),
                            orgMembersPage = paged.page,
                            hasMoreOrgMembers = paged.hasNextPage,
                            isLoadingMoreOrgMembers = false,
                            orgMembersLoadMoreError = null,
                        )
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    if (!activeUsername.equals(username, ignoreCase = true)) return@fold
                    _uiState.update {
                        it.copy(
                            isLoadingMoreOrgMembers = false,
                            orgMembersLoadMoreError = GitHubErrorFormatter.classify(error),
                            snackbarError = GitHubErrorFormatter.classify(error),
                            snackbarMessage = null,
                        )
                    }
                },
            )
        }
    }

    fun loadMoreRepos() {
        val username = activeUsername
        val state = _uiState.value
        if (username.isEmpty() || !state.hasMoreRepos || state.isLoadingMoreRepos || state.isLoadingRepos) return
        val nextPage = state.reposPage + 1
        val expectedSort = state.repoSort
        val apiSort = if (expectedSort == UserRepoSort.NAME) "full_name" else "updated"
        _uiState.update { it.copy(isLoadingMoreRepos = true, reposLoadMoreError = null) }
        loadMoreReposJob?.cancel()
        loadMoreReposJob =
            viewModelScope.launch {
                repository.getUserReposPaged(username, sort = apiSort, page = nextPage).fold(
                    onSuccess = { paged ->
                        if (!activeUsername.equals(username, ignoreCase = true) ||
                            _uiState.value.repoSort != expectedSort
                        ) {
                            return@fold
                        }
                        _uiState.update { current ->
                            val existingIds = current.repos.mapTo(HashSet()) { it.id }
                            val appended = paged.items.filterNot { it.id in existingIds }
                            val updatedRepos = (current.repos + appended).toImmutableList()
                            current.copy(
                                repos = updatedRepos,
                                popularRepos = computePopularRepos(updatedRepos),
                                sortedRepos = computeSortedRepos(updatedRepos, current.repoSort),
                                reposPage = paged.page,
                                hasMoreRepos = paged.hasNextPage,
                                isLoadingMoreRepos = false,
                                reposLoadMoreError = null,
                            )
                        }
                    },
                    onFailure = { error ->
                        if (error is CancellationException) throw error
                        if (!activeUsername.equals(username, ignoreCase = true) ||
                            _uiState.value.repoSort != expectedSort
                        ) {
                            return@fold
                        }
                        val classified = GitHubErrorFormatter.classify(error)
                        _uiState.update {
                            it.copy(
                                isLoadingMoreRepos = false,
                                reposLoadMoreError = classified,
                                snackbarError = classified,
                                snackbarMessage = null,
                            )
                        }
                    },
                )
            }
    }

    fun loadMoreStarred() {
        val username = activeUsername
        val state = _uiState.value
        if (username.isEmpty() || !state.hasMoreStarred || state.isLoadingMoreStarred || state.isLoadingStarred) return
        val nextPage = state.starredPage + 1
        val useAuthenticated = state.profile?.isCurrentUser == true
        _uiState.update { it.copy(isLoadingMoreStarred = true, starredLoadMoreError = null) }
        viewModelScope.launch {
            val result =
                if (useAuthenticated) {
                    repository.getAuthenticatedUserStarredReposPaged(page = nextPage)
                } else {
                    repository.getUserStarredReposPaged(username, page = nextPage)
                }
            result.fold(
                onSuccess = { paged ->
                    if (!activeUsername.equals(username, ignoreCase = true)) return@fold
                    _uiState.update { current ->
                        val existingIds = current.starredRepos.mapTo(HashSet()) { it.id }
                        val appended = paged.items.filterNot { it.id in existingIds }
                        current.copy(
                            starredRepos = (current.starredRepos + appended).toImmutableList(),
                            starredPage = paged.page,
                            hasMoreStarred = paged.hasNextPage,
                            isLoadingMoreStarred = false,
                            starredLoadMoreError = null,
                        )
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    if (!activeUsername.equals(username, ignoreCase = true)) return@fold
                    val classified = GitHubErrorFormatter.classify(error)
                    _uiState.update {
                        it.copy(
                            isLoadingMoreStarred = false,
                            starredLoadMoreError = classified,
                            snackbarError = classified,
                            snackbarMessage = null,
                        )
                    }
                },
            )
        }
    }

    fun loadMoreFollowers() {
        val username = activeUsername
        val state = _uiState.value
        if (username.isEmpty() ||
            !state.hasMoreFollowers ||
            state.isLoadingMoreFollowers ||
            state.isLoadingFollowers
        ) {
            return
        }
        val nextPage = state.followersPage + 1
        _uiState.update { it.copy(isLoadingMoreFollowers = true, followersLoadMoreError = null) }
        viewModelScope.launch {
            repository.getUserFollowersPaged(username, page = nextPage).fold(
                onSuccess = { paged ->
                    if (!activeUsername.equals(username, ignoreCase = true)) return@fold
                    _uiState.update { current ->
                        val existingLogins = current.followers.mapTo(HashSet()) { it.login.lowercase() }
                        val appended = paged.items.filterNot { it.login.lowercase() in existingLogins }
                        current.copy(
                            followers = (current.followers + appended).toImmutableList(),
                            followersPage = paged.page,
                            hasMoreFollowers = paged.hasNextPage,
                            isLoadingMoreFollowers = false,
                            followersLoadMoreError = null,
                        )
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    if (!activeUsername.equals(username, ignoreCase = true)) return@fold
                    val classified = GitHubErrorFormatter.classify(error)
                    _uiState.update {
                        it.copy(
                            isLoadingMoreFollowers = false,
                            followersLoadMoreError = classified,
                            snackbarError = classified,
                            snackbarMessage = null,
                        )
                    }
                },
            )
        }
    }

    fun loadMoreFollowing() {
        val username = activeUsername
        val state = _uiState.value
        if (username.isEmpty() ||
            !state.hasMoreFollowing ||
            state.isLoadingMoreFollowing ||
            state.isLoadingFollowing
        ) {
            return
        }
        val nextPage = state.followingPage + 1
        _uiState.update { it.copy(isLoadingMoreFollowing = true, followingLoadMoreError = null) }
        viewModelScope.launch {
            repository.getUserFollowingPaged(username, page = nextPage).fold(
                onSuccess = { paged ->
                    if (!activeUsername.equals(username, ignoreCase = true)) return@fold
                    _uiState.update { current ->
                        val existingLogins = current.following.mapTo(HashSet()) { it.login.lowercase() }
                        val appended = paged.items.filterNot { it.login.lowercase() in existingLogins }
                        current.copy(
                            following = (current.following + appended).toImmutableList(),
                            followingPage = paged.page,
                            hasMoreFollowing = paged.hasNextPage,
                            isLoadingMoreFollowing = false,
                            followingLoadMoreError = null,
                        )
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    if (!activeUsername.equals(username, ignoreCase = true)) return@fold
                    val classified = GitHubErrorFormatter.classify(error)
                    _uiState.update {
                        it.copy(
                            isLoadingMoreFollowing = false,
                            followingLoadMoreError = classified,
                            snackbarError = classified,
                            snackbarMessage = null,
                        )
                    }
                },
            )
        }
    }

    fun loadMoreSocial() {
        when (_uiState.value.socialSegment) {
            UserSocialSegment.FOLLOWERS -> loadMoreFollowers()
            UserSocialSegment.FOLLOWING -> loadMoreFollowing()
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null, snackbarError = null) }
    }

    private fun ensureTabLoaded(
        tab: UserProfileTab,
        socialSegment: UserSocialSegment,
    ) {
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
            UserProfileTab.MEMBERS -> {
                if (!state.orgMembersLoaded && !state.isLoadingOrgMembers) {
                    orgMembersJob = viewModelScope.launch { fetchOrgMembers(username, force = false) }
                }
            }
            UserProfileTab.TEAMS -> {
                if (!state.orgTeamsLoaded && !state.isLoadingOrgTeams) {
                    orgTeamsJob = viewModelScope.launch { fetchOrgTeams(username, force = false) }
                }
            }
        }
    }

    private suspend fun fetchProfile(username: String): UserProfileDetail? {
        return repository.getUserProfile(username).fold(
            onSuccess = { detail ->
                if (!activeUsername.equals(username, ignoreCase = true)) return null
                val isOrg = isOrgProfile(detail)
                var resetToOverview = false
                _uiState.update { current ->
                    val mergedDetail =
                        if (current.isFollowPending && current.profile != null && !isOrg) {
                            detail.copy(
                                isFollowing = current.profile.isFollowing,
                                followers = current.profile.followers,
                            )
                        } else {
                            detail
                        }
                    val needsTabReset = isOrg && !isOrgSupportedTab(current.selectedTab)
                    if (needsTabReset) resetToOverview = true
                    current.copy(
                        profile = mergedDetail,
                        isLoadingProfile = false,
                        profileError = null,
                        selectedTab = if (needsTabReset) UserProfileTab.OVERVIEW else current.selectedTab,
                        returnTabAfterSocial = if (needsTabReset) null else current.returnTabAfterSocial,
                        isLoadingStarred = if (isOrg) false else current.isLoadingStarred,
                        isLoadingGists = if (isOrg) false else current.isLoadingGists,
                        isLoadingFollowers = if (isOrg) false else current.isLoadingFollowers,
                        isLoadingFollowing = if (isOrg) false else current.isLoadingFollowing,
                    )
                }
                if (resetToOverview) {
                    starredJob?.cancel()
                    gistsJob?.cancel()
                    followersJob?.cancel()
                    followingJob?.cancel()
                    ensureTabLoaded(UserProfileTab.OVERVIEW, _uiState.value.socialSegment)
                }
                detail
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                if (!activeUsername.equals(username, ignoreCase = true)) return null
                _uiState.update {
                    it.copy(
                        isLoadingProfile = false,
                        profileError = GitHubErrorFormatter.classify(error),
                    )
                }
                null
            },
        )
    }

    private suspend fun fetchRepos(
        username: String,
        sort: UserRepoSort,
        force: Boolean,
    ) {
        if (!force && _uiState.value.reposLoaded) return
        _uiState.update {
            it.copy(
                isLoadingRepos = true,
                reposError = null,
                isLoadingMoreRepos = false,
                reposLoadMoreError = null,
            )
        }
        val apiSort = if (sort == UserRepoSort.NAME) "full_name" else "updated"
        repository.getUserReposPaged(username, sort = apiSort, page = 1).fold(
            onSuccess = { paged ->
                if (!activeUsername.equals(username, ignoreCase = true)) return
                val loadedRepos = paged.items.toImmutableList()
                _uiState.update { current ->
                    current.copy(
                        repos = loadedRepos,
                        popularRepos = computePopularRepos(loadedRepos),
                        sortedRepos = computeSortedRepos(loadedRepos, current.repoSort),
                        isLoadingRepos = false,
                        reposLoaded = true,
                        reposError = null,
                        reposPage = paged.page,
                        hasMoreRepos = paged.hasNextPage,
                        isLoadingMoreRepos = false,
                        reposLoadMoreError = null,
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        isLoadingRepos = false,
                        reposError = GitHubErrorFormatter.classify(error),
                        hasMoreRepos = false,
                        isLoadingMoreRepos = false,
                        reposLoadMoreError = null,
                    )
                }
            },
        )
    }

    private suspend fun fetchContributionCalendar(username: String) {
        repository
            .getUserContributionCalendar(username)
            .onSuccess { calendar ->
                if (activeUsername.equals(username, ignoreCase = true)) {
                    _uiState.update { it.copy(contributionCalendar = calendar) }
                }
            }
    }

    private suspend fun fetchPinnedRepos(username: String) {
        repository
            .getUserPinnedRepos(username)
            .onSuccess { pinned ->
                if (activeUsername.equals(username, ignoreCase = true)) {
                    _uiState.update { it.copy(pinnedRepos = pinned.toImmutableList()) }
                }
            }
    }

    private suspend fun fetchEvents(
        username: String,
        force: Boolean,
        isOrganization: Boolean =
            _uiState.value.profile
                ?.type
                .equals("Organization", ignoreCase = true) == true,
    ) {
        if (!force && _uiState.value.eventsLoaded) return
        _uiState.update { it.copy(isLoadingEvents = true, eventsError = null) }
        repository.getUserPublicEvents(username, isOrganization = isOrganization).fold(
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
                        eventsError = GitHubErrorFormatter.classify(error),
                    )
                }
            },
        )
    }

    private suspend fun fetchStarredRepos(
        username: String,
        force: Boolean,
    ) {
        if (!force && _uiState.value.starredLoaded) return
        _uiState.update {
            it.copy(
                isLoadingStarred = true,
                starredError = null,
                isLoadingMoreStarred = false,
                starredLoadMoreError = null,
            )
        }
        val useAuthenticated = _uiState.value.profile?.isCurrentUser == true
        val result =
            if (useAuthenticated) {
                repository.getAuthenticatedUserStarredReposPaged(page = 1)
            } else {
                repository.getUserStarredReposPaged(username, page = 1)
            }
        result.fold(
            onSuccess = { paged ->
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        starredRepos = paged.items.toImmutableList(),
                        isLoadingStarred = false,
                        starredLoaded = true,
                        starredError = null,
                        starredPage = paged.page,
                        hasMoreStarred = paged.hasNextPage,
                        isLoadingMoreStarred = false,
                        starredLoadMoreError = null,
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        isLoadingStarred = false,
                        starredError = GitHubErrorFormatter.classify(error),
                        hasMoreStarred = false,
                        isLoadingMoreStarred = false,
                        starredLoadMoreError = null,
                    )
                }
            },
        )
    }

    private suspend fun fetchFollowers(
        username: String,
        force: Boolean,
    ) {
        if (!force && _uiState.value.followersLoaded) return
        _uiState.update {
            it.copy(
                isLoadingFollowers = true,
                followersError = null,
                isLoadingMoreFollowers = false,
                followersLoadMoreError = null,
            )
        }
        repository.getUserFollowersPaged(username, page = 1).fold(
            onSuccess = { paged ->
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        followers = paged.items.toImmutableList(),
                        isLoadingFollowers = false,
                        followersLoaded = true,
                        followersError = null,
                        followersPage = paged.page,
                        hasMoreFollowers = paged.hasNextPage,
                        isLoadingMoreFollowers = false,
                        followersLoadMoreError = null,
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        isLoadingFollowers = false,
                        followersError = GitHubErrorFormatter.classify(error),
                        hasMoreFollowers = false,
                        isLoadingMoreFollowers = false,
                        followersLoadMoreError = null,
                    )
                }
            },
        )
    }

    private suspend fun fetchFollowing(
        username: String,
        force: Boolean,
    ) {
        if (!force && _uiState.value.followingLoaded) return
        _uiState.update {
            it.copy(
                isLoadingFollowing = true,
                followingError = null,
                isLoadingMoreFollowing = false,
                followingLoadMoreError = null,
            )
        }
        repository.getUserFollowingPaged(username, page = 1).fold(
            onSuccess = { paged ->
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        following = paged.items.toImmutableList(),
                        isLoadingFollowing = false,
                        followingLoaded = true,
                        followingError = null,
                        followingPage = paged.page,
                        hasMoreFollowing = paged.hasNextPage,
                        isLoadingMoreFollowing = false,
                        followingLoadMoreError = null,
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        isLoadingFollowing = false,
                        followingError = GitHubErrorFormatter.classify(error),
                        hasMoreFollowing = false,
                        isLoadingMoreFollowing = false,
                        followingLoadMoreError = null,
                    )
                }
            },
        )
    }

    private suspend fun fetchGists(
        username: String,
        force: Boolean,
    ) {
        if (!force && _uiState.value.gistsLoaded) return
        loadMoreGistsJob?.cancel()
        _uiState.update {
            it.copy(
                isLoadingGists = true,
                gistsError = null,
                isLoadingMoreGists = false,
                gistsLoadMoreError = null,
            )
        }
        repository.getUserGists(username, page = 1).fold(
            onSuccess = { paged ->
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        gists = paged.items.distinctBy { gist -> gist.id }.toImmutableList(),
                        isLoadingGists = false,
                        gistsLoaded = true,
                        gistsError = null,
                        gistsPage = paged.page,
                        hasMoreGists = paged.hasNextPage,
                        isLoadingMoreGists = false,
                        gistsLoadMoreError = null,
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                if (!activeUsername.equals(username, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        isLoadingGists = false,
                        gistsError = GitHubErrorFormatter.classify(error),
                        hasMoreGists = false,
                        isLoadingMoreGists = false,
                        gistsLoadMoreError = null,
                    )
                }
            },
        )
    }

    private suspend fun fetchGistComments(gistId: String) {
        loadMoreGistCommentsJob?.cancel()
        _uiState.update {
            if (it.selectedGist?.id == gistId) {
                it.copy(
                    isLoadingGistComments = true,
                    gistCommentsError = null,
                    isLoadingMoreGistComments = false,
                    gistCommentsLoadMoreError = null,
                )
            } else {
                it
            }
        }
        repository.getGistComments(gistId, page = 1).fold(
            onSuccess = { paged ->
                _uiState.update {
                    if (it.selectedGist?.id == gistId) {
                        it.copy(
                            gistComments = paged.items.distinctBy { comment -> comment.id }.toImmutableList(),
                            isLoadingGistComments = false,
                            gistCommentsError = null,
                            gistCommentsPage = paged.page,
                            hasMoreGistComments = paged.hasNextPage,
                            isLoadingMoreGistComments = false,
                            gistCommentsLoadMoreError = null,
                        )
                    } else {
                        it
                    }
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                _uiState.update {
                    if (it.selectedGist?.id == gistId) {
                        it.copy(
                            isLoadingGistComments = false,
                            gistCommentsError = GitHubErrorFormatter.classify(error),
                            hasMoreGistComments = false,
                            isLoadingMoreGistComments = false,
                            gistCommentsLoadMoreError = null,
                        )
                    } else {
                        it
                    }
                }
            },
        )
    }

    private suspend fun fetchOrgMembers(
        org: String,
        force: Boolean,
    ) {
        if (!force && _uiState.value.orgMembersLoaded) return
        _uiState.update {
            it.copy(
                isLoadingOrgMembers = true,
                orgMembersError = null,
                isLoadingMoreOrgMembers = false,
                orgMembersLoadMoreError = null,
            )
        }
        repository.getOrgMembersPaged(org, page = 1).fold(
            onSuccess = { paged ->
                if (!activeUsername.equals(org, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        orgMembers = paged.items.toImmutableList(),
                        isLoadingOrgMembers = false,
                        orgMembersLoaded = true,
                        orgMembersError = null,
                        orgMembersPage = paged.page,
                        hasMoreOrgMembers = paged.hasNextPage,
                        isLoadingMoreOrgMembers = false,
                        orgMembersLoadMoreError = null,
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                if (!activeUsername.equals(org, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        isLoadingOrgMembers = false,
                        orgMembersError = GitHubErrorFormatter.classify(error),
                        hasMoreOrgMembers = false,
                        isLoadingMoreOrgMembers = false,
                        orgMembersLoadMoreError = null,
                    )
                }
            },
        )
    }

    private suspend fun fetchOrgTeams(
        org: String,
        force: Boolean,
    ) {
        if (!force && _uiState.value.orgTeamsLoaded) return
        _uiState.update {
            it.copy(
                isLoadingOrgTeams = true,
                orgTeamsError = null,
                orgTeamsScopeMissing = false,
            )
        }
        repository.getOrgTeams(org).fold(
            onSuccess = { teams ->
                if (!activeUsername.equals(org, ignoreCase = true)) return
                _uiState.update {
                    it.copy(
                        orgTeams = teams.toImmutableList(),
                        isLoadingOrgTeams = false,
                        orgTeamsLoaded = true,
                        orgTeamsError = null,
                        orgTeamsScopeMissing = false,
                    )
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                if (!activeUsername.equals(org, ignoreCase = true)) return
                val rawMessage = error.message.orEmpty()
                val classified = GitHubErrorFormatter.classify(error)
                val isScopeOrForbidden =
                    classified is GitHubError.Forbidden ||
                        classified is GitHubError.SessionExpired ||
                        classified is GitHubError.OAuthOrgRestricted ||
                        rawMessage.contains("403", ignoreCase = true) ||
                        rawMessage.contains("401", ignoreCase = true) ||
                        rawMessage.contains("forbidden", ignoreCase = true) ||
                        rawMessage.contains("read:org", ignoreCase = true)
                _uiState.update {
                    it.copy(
                        isLoadingOrgTeams = false,
                        orgTeamsError =
                            if (isScopeOrForbidden) {
                                UiText.StringResource(R.string.user_org_teams_member_required_error)
                            } else {
                                classified.toUiText()
                            },
                        orgTeamsScopeMissing = isScopeOrForbidden,
                    )
                }
            },
        )
    }

    private fun isOrgProfile(profile: UserProfileDetail? = _uiState.value.profile): Boolean =
        profile?.type.equals("Organization", ignoreCase = true)

    private fun isOrgSupportedTab(tab: UserProfileTab): Boolean =
        tab == UserProfileTab.OVERVIEW ||
            tab == UserProfileTab.REPOSITORIES ||
            tab == UserProfileTab.MEMBERS ||
            tab == UserProfileTab.TEAMS

    private fun cancelAllJobs() {
        initialLoadJob?.cancel()
        refreshJob?.cancel()
        profileJob?.cancel()
        reposJob?.cancel()
        eventsJob?.cancel()
        starredJob?.cancel()
        followersJob?.cancel()
        followingJob?.cancel()
        gistsJob?.cancel()
        loadMoreGistsJob?.cancel()
        gistDetailJob?.cancel()
        gistCommentsJob?.cancel()
        loadMoreGistCommentsJob?.cancel()
        orgMembersJob?.cancel()
        orgTeamsJob?.cancel()
    }
}
