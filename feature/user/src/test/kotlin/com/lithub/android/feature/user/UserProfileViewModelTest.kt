package com.lithub.android.feature.user

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.ContributionDay
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.OrgTeamSummary
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.core.model.UserProfileOverviewExtras
import com.lithub.android.core.model.UserSummary
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

class UserProfileViewModelTest {
    private fun createScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    @Test
    fun loadMoreRepos_failureSetsError_manualRetryRecovers_andSortOrRefreshClearsError() {
        val repo =
            FakeUserProfileRepository(
                profile = sampleUserProfile(login = "octocat", type = "User"),
                reposPages =
                    mapOf(
                        1 to
                            Result.success(
                                PagedResult(
                                    items = listOf(sampleRepo(id = "1", owner = "octocat", name = "alpha")),
                                    page = 1,
                                    hasNextPage = true,
                                ),
                            ),
                        2 to
                            Result.success(
                                PagedResult(
                                    items = listOf(sampleRepo(id = "2", owner = "octocat", name = "beta")),
                                    page = 2,
                                    hasNextPage = true,
                                ),
                            ),
                        3 to
                            Result.success(
                                PagedResult(
                                    items = listOf(sampleRepo(id = "3", owner = "octocat", name = "gamma")),
                                    page = 3,
                                    hasNextPage = false,
                                ),
                            ),
                    ),
            )
        val scope = createScope()
        try {
            val vm = UserProfileViewModel(repo, scope)
            vm.load("octocat", initialTab = UserProfileTab.REPOSITORIES)

            assertEquals(1, vm.uiState.value.repos.size)
            assertTrue(vm.uiState.value.hasMoreRepos)
            assertNull(vm.uiState.value.reposLoadMoreError)

            // Page 2 fails -> records reposLoadMoreError, preserves page 1 items and hasMoreRepos
            repo.failNextReposPage = true
            vm.loadMoreRepos()

            val failedState = vm.uiState.value
            assertFalse(failedState.isLoadingMoreRepos)
            assertTrue(failedState.hasMoreRepos)
            assertNotNull(failedState.reposLoadMoreError)
            assertEquals(failedState.reposLoadMoreError, failedState.snackbarError)
            assertEquals(1, failedState.repos.size)

            // Manual retry succeeds -> clears error and appends page 2
            vm.loadMoreRepos()

            val recoveredState = vm.uiState.value
            assertFalse(recoveredState.isLoadingMoreRepos)
            assertNull(recoveredState.reposLoadMoreError)
            assertEquals(2, recoveredState.reposPage)
            assertEquals(listOf("1", "2"), recoveredState.repos.map { it.id })

            // Page 3 fails, then changing sort order clears reposLoadMoreError
            repo.failNextReposPage = true
            vm.loadMoreRepos()
            assertNotNull(vm.uiState.value.reposLoadMoreError)

            vm.selectRepoSort(UserRepoSort.NAME)
            assertNull(vm.uiState.value.reposLoadMoreError)

            // Page 3 fails again, then pull-to-refresh clears reposLoadMoreError
            repo.failNextReposPage = true
            vm.loadMoreRepos()
            assertNotNull(vm.uiState.value.reposLoadMoreError)

            vm.refresh()
            assertNull(vm.uiState.value.reposLoadMoreError)
            assertEquals(1, vm.uiState.value.reposPage)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun loadMoreOrgMembers_failureSetsError_manualRetryRecovers_andRefreshClearsError() {
        val repo =
            FakeUserProfileRepository(
                profile = sampleUserProfile(login = "acme", type = "Organization"),
                orgMembersPages =
                    mapOf(
                        1 to
                            Result.success(
                                PagedResult(
                                    items = listOf(UserSummary(login = "alice", name = "Alice")),
                                    page = 1,
                                    hasNextPage = true,
                                ),
                            ),
                        2 to
                            Result.success(
                                PagedResult(
                                    items = listOf(UserSummary(login = "bob", name = "Bob")),
                                    page = 2,
                                    hasNextPage = true,
                                ),
                            ),
                    ),
            )
        val scope = createScope()
        try {
            val vm = UserProfileViewModel(repo, scope)
            vm.load("acme", initialTab = UserProfileTab.MEMBERS)

            assertEquals(
                listOf("alice"),
                vm.uiState.value.orgMembers
                    .map { it.login },
            )
            assertTrue(vm.uiState.value.hasMoreOrgMembers)
            assertNull(vm.uiState.value.orgMembersLoadMoreError)

            // Page 2 fails -> sets orgMembersLoadMoreError and preserves loaded members
            repo.failNextOrgMembersPage = true
            vm.loadMoreOrgMembers()

            val failedState = vm.uiState.value
            assertFalse(failedState.isLoadingMoreOrgMembers)
            assertTrue(failedState.hasMoreOrgMembers)
            assertNotNull(failedState.orgMembersLoadMoreError)
            assertEquals(failedState.orgMembersLoadMoreError, failedState.snackbarError)
            assertEquals(listOf("alice"), failedState.orgMembers.map { it.login })

            // Manual retry succeeds -> clears error and appends page 2
            vm.loadMoreOrgMembers()

            val recoveredState = vm.uiState.value
            assertFalse(recoveredState.isLoadingMoreOrgMembers)
            assertNull(recoveredState.orgMembersLoadMoreError)
            assertEquals(2, recoveredState.orgMembersPage)
            assertEquals(listOf("alice", "bob"), recoveredState.orgMembers.map { it.login })

            // Page 3 fails, then refresh clears orgMembersLoadMoreError
            repo.failNextOrgMembersPage = true
            vm.loadMoreOrgMembers()
            assertNotNull(vm.uiState.value.orgMembersLoadMoreError)

            vm.refresh()
            assertNull(vm.uiState.value.orgMembersLoadMoreError)
            assertEquals(1, vm.uiState.value.orgMembersPage)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun toggleFollow_isNoOpForOrganization_andWorksForUser() {
        val orgRepo =
            FakeUserProfileRepository(
                profile = sampleUserProfile(login = "acme", type = "Organization", followers = 42, isFollowing = false),
            )
        val orgScope = createScope()
        try {
            val orgVm = UserProfileViewModel(orgRepo, orgScope)
            orgVm.load("acme", initialTab = UserProfileTab.REPOSITORIES)

            orgVm.toggleFollow()

            val state = orgVm.uiState.value
            val profile = state.profile!!
            assertFalse(state.isFollowPending)
            assertFalse(profile.isFollowing)
            assertEquals(42, profile.followers)
            assertTrue(orgRepo.followCalls.isEmpty())
            assertTrue(orgRepo.unfollowCalls.isEmpty())
        } finally {
            orgScope.cancel()
        }

        val userRepo =
            FakeUserProfileRepository(
                profile = sampleUserProfile(login = "octocat", type = "User", followers = 10, isFollowing = false),
            )
        val userScope = createScope()
        try {
            val userVm = UserProfileViewModel(userRepo, userScope)
            userVm.load("octocat", initialTab = UserProfileTab.REPOSITORIES)

            userVm.toggleFollow()

            val state = userVm.uiState.value
            val profile = state.profile!!
            assertFalse(state.isFollowPending)
            assertTrue(profile.isFollowing)
            assertEquals(11, profile.followers)
            assertEquals(listOf("octocat"), userRepo.followCalls)
        } finally {
            userScope.cancel()
        }
    }

    @Test
    fun fetchOrgTeams_permissionErrorShowsPlainLanguage_andTransientErrorKeepsRetryableState() {
        val forbiddenRepo =
            FakeUserProfileRepository(
                profile = sampleUserProfile(login = "acme", type = "Organization"),
                orgTeamsResult = Result.failure(IllegalStateException("HTTP 403 Forbidden")),
            )
        val forbiddenScope = createScope()
        try {
            val vm = UserProfileViewModel(forbiddenRepo, forbiddenScope)
            vm.load("acme", initialTab = UserProfileTab.TEAMS)

            val state = vm.uiState.value
            assertTrue(state.orgTeamsScopeMissing)
            assertEquals(
                UiText.StringResource(R.string.user_org_teams_member_required_error),
                state.orgTeamsError,
            )
        } finally {
            forbiddenScope.cancel()
        }

        val transientRepo =
            FakeUserProfileRepository(
                profile = sampleUserProfile(login = "acme", type = "Organization"),
                orgTeamsResult = Result.failure(IOException("Network timeout")),
            )
        val transientScope = createScope()
        try {
            val vm = UserProfileViewModel(transientRepo, transientScope)
            vm.load("acme", initialTab = UserProfileTab.TEAMS)

            val state = vm.uiState.value
            assertFalse(state.orgTeamsScopeMissing)
            assertNotNull(state.orgTeamsError)
        } finally {
            transientScope.cancel()
        }
    }

    @Test
    fun loadMoreFollowersAndFollowing_failureSetsLoadMoreError_andRetryRecovers() {
        val repo =
            FakeUserProfileRepository(
                profile = sampleUserProfile(login = "octocat", type = "User"),
                followersPages =
                    mapOf(
                        1 to
                            Result.success(
                                PagedResult(
                                    listOf(UserSummary(login = "f1", name = "F1")),
                                    page = 1,
                                    hasNextPage = true,
                                ),
                            ),
                        2 to
                            Result.success(
                                PagedResult(
                                    listOf(UserSummary(login = "f2", name = "F2")),
                                    page = 2,
                                    hasNextPage = false,
                                ),
                            ),
                    ),
                followingPages =
                    mapOf(
                        1 to
                            Result.success(
                                PagedResult(
                                    listOf(UserSummary(login = "g1", name = "G1")),
                                    page = 1,
                                    hasNextPage = true,
                                ),
                            ),
                        2 to
                            Result.success(
                                PagedResult(
                                    listOf(UserSummary(login = "g2", name = "G2")),
                                    page = 2,
                                    hasNextPage = false,
                                ),
                            ),
                    ),
            )
        val scope = createScope()
        try {
            val vm = UserProfileViewModel(repo, scope)
            vm.load("octocat", initialTab = UserProfileTab.SOCIAL, initialSocialSegment = UserSocialSegment.FOLLOWERS)

            assertEquals(
                listOf("f1"),
                vm.uiState.value.followers
                    .map { it.login },
            )
            assertNull(vm.uiState.value.followersLoadMoreError)

            // Followers page 2 fails -> sets followersLoadMoreError
            repo.failNextFollowersPage = true
            vm.loadMoreSocial()
            assertFalse(vm.uiState.value.isLoadingMoreFollowers)
            assertNotNull(vm.uiState.value.followersLoadMoreError)
            assertEquals(
                listOf("f1"),
                vm.uiState.value.followers
                    .map { it.login },
            )

            // Followers retry recovers
            vm.loadMoreSocial()
            assertNull(vm.uiState.value.followersLoadMoreError)
            assertEquals(
                listOf("f1", "f2"),
                vm.uiState.value.followers
                    .map { it.login },
            )

            // Switch to following
            vm.selectSocialSegment(UserSocialSegment.FOLLOWING)
            assertEquals(
                listOf("g1"),
                vm.uiState.value.following
                    .map { it.login },
            )
            assertNull(vm.uiState.value.followingLoadMoreError)

            // Following page 2 fails -> sets followingLoadMoreError
            repo.failNextFollowingPage = true
            vm.loadMoreSocial()
            assertFalse(vm.uiState.value.isLoadingMoreFollowing)
            assertNotNull(vm.uiState.value.followingLoadMoreError)
            assertEquals(
                listOf("g1"),
                vm.uiState.value.following
                    .map { it.login },
            )

            // Following retry recovers
            vm.loadMoreSocial()
            assertNull(vm.uiState.value.followingLoadMoreError)
            assertEquals(
                listOf("g1", "g2"),
                vm.uiState.value.following
                    .map { it.login },
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun selectRepoSort_resetsPaginationAndFetchesPage1WithNewApiSort() {
        val repo =
            FakeUserProfileRepository(
                profile = sampleUserProfile(login = "octocat", type = "User"),
                reposPagesBySort =
                    mapOf(
                        ("updated" to 1) to
                            Result.success(
                                PagedResult(
                                    listOf(sampleRepo(id = "u1", owner = "octocat", name = "zebra")),
                                    page = 1,
                                    hasNextPage = true,
                                ),
                            ),
                        ("updated" to 2) to
                            Result.success(
                                PagedResult(
                                    listOf(sampleRepo(id = "u2", owner = "octocat", name = "middle")),
                                    page = 2,
                                    hasNextPage = true,
                                ),
                            ),
                        ("full_name" to 1) to
                            Result.success(
                                PagedResult(
                                    listOf(sampleRepo(id = "n1", owner = "octocat", name = "alpha")),
                                    page = 1,
                                    hasNextPage = true,
                                ),
                            ),
                        ("full_name" to 2) to
                            Result.success(
                                PagedResult(
                                    listOf(sampleRepo(id = "n2", owner = "octocat", name = "beta")),
                                    page = 2,
                                    hasNextPage = false,
                                ),
                            ),
                    ),
            )
        val scope = createScope()
        try {
            val vm = UserProfileViewModel(repo, scope)
            vm.load("octocat", initialTab = UserProfileTab.REPOSITORIES)
            vm.loadMoreRepos()

            assertEquals(2, vm.uiState.value.reposPage)
            assertEquals(
                listOf("u1", "u2"),
                vm.uiState.value.repos
                    .map { it.id },
            )

            // Switching from UPDATED to NAME resets reposPage to 1 and fetches page 1 with apiSort="full_name"
            vm.selectRepoSort(UserRepoSort.NAME)
            assertEquals(UserRepoSort.NAME, vm.uiState.value.repoSort)
            assertEquals(1, vm.uiState.value.reposPage)
            assertEquals(
                listOf("n1"),
                vm.uiState.value.repos
                    .map { it.id },
            )

            // Subsequent loadMoreRepos fetches page 2 with "full_name" instead of mixing sorts
            vm.loadMoreRepos()
            assertEquals(2, vm.uiState.value.reposPage)
            assertEquals(
                listOf("n1", "n2"),
                vm.uiState.value.repos
                    .map { it.id },
            )
            assertEquals(
                listOf("updated" to 1, "updated" to 2, "full_name" to 1, "full_name" to 2),
                repo.repoPageRequests,
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun overviewLoadAndRefresh_dispatchOverviewExtrasAndEventsBeforeProfileFinishes() {
        val initialProfileGate = CompletableDeferred<Unit>()
        val samplePinned = listOf(sampleRepo(id = "pin-1", owner = "octocat", name = "lithub"))
        val sampleCalendar =
            ContributionCalendar(
                totalContributions = 21,
                weeks = listOf(listOf(ContributionDay(date = "2026-12-20", count = 21, level = 4))),
            )
        val sampleEvents = listOf(samplePushEvent(actorLogin = "octocat", repoFullName = "octocat/lithub"))
        val repo =
            FakeUserProfileRepository(profile = sampleUserProfile(login = "octocat", type = "User")).apply {
                profileGate = initialProfileGate
                overviewExtrasResult =
                    Result.success(
                        UserProfileOverviewExtras(
                            pinnedRepos = samplePinned,
                            contributionCalendar = sampleCalendar,
                        ),
                    )
                eventsResult = Result.success(sampleEvents)
            }
        val scope = createScope()
        try {
            val vm = UserProfileViewModel(repo, scope)
            vm.load("octocat", initialTab = UserProfileTab.OVERVIEW)

            // Before getUserProfile completes, overview GraphQL and events have already dispatched in parallel.
            assertTrue(vm.uiState.value.isLoadingProfile)
            assertNull(vm.uiState.value.profile)
            assertEquals(listOf("octocat"), repo.overviewExtrasCalls)
            assertEquals(listOf("octocat" to false), repo.eventCalls)
            assertTrue(repo.pinnedReposCalls.isEmpty())
            assertTrue(repo.contributionCalendarCalls.isEmpty())
            assertEquals(samplePinned, vm.uiState.value.pinnedRepos)
            assertEquals(sampleCalendar, vm.uiState.value.contributionCalendar)
            assertEquals(sampleEvents, vm.uiState.value.events)

            initialProfileGate.complete(Unit)
            assertFalse(vm.uiState.value.isLoadingProfile)
            assertEquals(
                "octocat",
                vm.uiState.value.profile
                    ?.login,
            )

            // On refresh, overview GraphQL and events also start before getUserProfile completes.
            val refreshProfileGate = CompletableDeferred<Unit>()
            repo.profileGate = refreshProfileGate
            vm.refresh()

            assertTrue(vm.uiState.value.isRefreshing)
            assertEquals(listOf("octocat", "octocat"), repo.overviewExtrasCalls)
            assertEquals(listOf("octocat" to false, "octocat" to false), repo.eventCalls)
            assertTrue(repo.pinnedReposCalls.isEmpty())
            assertTrue(repo.contributionCalendarCalls.isEmpty())

            refreshProfileGate.complete(Unit)
            assertFalse(vm.uiState.value.isRefreshing)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun organizationOverview_suppressesContributionCalendarEvenWhenProfileResolvesLater_andPassesIsOrgOnRefresh() {
        val profileGate = CompletableDeferred<Unit>()
        val samplePinned = listOf(sampleRepo(id = "pin-org", owner = "acme", name = "platform"))
        val nonEmptyCalendar =
            ContributionCalendar(
                totalContributions = 9,
                weeks = listOf(listOf(ContributionDay(date = "2026-12-20", count = 9, level = 2))),
            )
        val repo =
            FakeUserProfileRepository(profile = sampleUserProfile(login = "acme", type = "Organization")).apply {
                this.profileGate = profileGate
                overviewExtrasResult =
                    Result.success(
                        UserProfileOverviewExtras(
                            pinnedRepos = samplePinned,
                            contributionCalendar = nonEmptyCalendar,
                        ),
                    )
                eventsResult = Result.success(emptyList())
            }
        val scope = createScope()
        try {
            val vm = UserProfileViewModel(repo, scope)
            vm.load("acme", initialTab = UserProfileTab.OVERVIEW)

            assertEquals(listOf("acme" to false), repo.eventCalls)
            assertEquals(samplePinned, vm.uiState.value.pinnedRepos)

            // Once the organization profile resolves, any contribution calendar must be cleared.
            profileGate.complete(Unit)
            assertEquals(
                "Organization",
                vm.uiState.value.profile
                    ?.type,
            )
            assertTrue(vm.uiState.value.contributionCalendar.isEmpty)

            // Refresh passes isOrganization = true and keeps contribution calendar empty.
            val refreshGate = CompletableDeferred<Unit>()
            repo.profileGate = refreshGate
            vm.refresh()

            assertEquals(listOf("acme" to false, "acme" to true), repo.eventCalls)
            assertTrue(vm.uiState.value.contributionCalendar.isEmpty)

            refreshGate.complete(Unit)
            assertFalse(vm.uiState.value.isRefreshing)
            assertTrue(vm.uiState.value.contributionCalendar.isEmpty)
        } finally {
            scope.cancel()
        }
    }

    private fun samplePushEvent(
        actorLogin: String,
        repoFullName: String,
    ): GitHubEventItem =
        GitHubEventItem(
            id = "ev-1",
            type = "PushEvent",
            actorLogin = actorLogin,
            actorAvatarUrl = "",
            repoFullName = repoFullName,
            summary = "Pushed 1 commit",
            createdAt = "2026-12-20T00:00:00Z",
        )

    private fun sampleUserProfile(
        login: String,
        type: String,
        followers: Int = 5,
        isFollowing: Boolean = false,
    ): UserProfileDetail =
        UserProfileDetail(
            login = login,
            name = login,
            avatarUrl = "",
            type = type,
            followers = followers,
            isFollowing = isFollowing,
        )

    private fun sampleRepo(
        id: String,
        owner: String,
        name: String,
    ): RepoSummary =
        RepoSummary(
            id = id,
            owner = owner,
            name = name,
            description = "",
            primaryLanguage = "Kotlin",
            languageColorHex = 0xFF7F52FF,
            starsCount = 1,
            forksCount = 0,
            openIssuesCount = 0,
            openPrsCount = 0,
        )

    private class FakeUserProfileRepository(
        private val profile: UserProfileDetail,
        private val reposPages: Map<Int, Result<PagedResult<RepoSummary>>> = emptyMap(),
        private val reposPagesBySort: Map<Pair<String, Int>, Result<PagedResult<RepoSummary>>> = emptyMap(),
        private val followersPages: Map<Int, Result<PagedResult<UserSummary>>> = emptyMap(),
        private val followingPages: Map<Int, Result<PagedResult<UserSummary>>> = emptyMap(),
        private val orgMembersPages: Map<Int, Result<PagedResult<UserSummary>>> = emptyMap(),
        private val orgTeamsResult: Result<List<OrgTeamSummary>> = Result.success(emptyList()),
    ) : LitHubRepository by unimplementedRepo {
        var profileGate: CompletableDeferred<Unit>? = null
        var overviewExtrasResult: Result<UserProfileOverviewExtras> = Result.success(UserProfileOverviewExtras())
        var eventsResult: Result<List<GitHubEventItem>> = Result.success(emptyList())
        var failNextReposPage: Boolean = false
        var failNextFollowersPage: Boolean = false
        var failNextFollowingPage: Boolean = false
        var failNextOrgMembersPage: Boolean = false
        val followCalls = mutableListOf<String>()
        val unfollowCalls = mutableListOf<String>()
        val repoPageRequests = mutableListOf<Pair<String, Int>>()
        val overviewExtrasCalls = mutableListOf<String>()
        val pinnedReposCalls = mutableListOf<String>()
        val contributionCalendarCalls = mutableListOf<String>()
        val eventCalls = mutableListOf<Pair<String, Boolean>>()

        override suspend fun <T> withForceRefresh(block: suspend () -> T): T = block()

        override suspend fun getUserProfile(username: String): Result<UserProfileDetail> {
            profileGate?.await()
            return Result.success(profile)
        }

        override suspend fun getUserProfileOverviewExtras(username: String): Result<UserProfileOverviewExtras> {
            overviewExtrasCalls += username
            return overviewExtrasResult
        }

        override suspend fun getUserPinnedRepos(username: String): Result<List<RepoSummary>> {
            pinnedReposCalls += username
            return Result.success(emptyList())
        }

        override suspend fun getUserContributionCalendar(username: String): Result<ContributionCalendar> {
            contributionCalendarCalls += username
            return Result.success(ContributionCalendar())
        }

        override suspend fun getUserPublicEvents(
            username: String,
            isOrganization: Boolean,
        ): Result<List<GitHubEventItem>> {
            eventCalls += username to isOrganization
            return eventsResult
        }

        override suspend fun getUserReposPaged(
            username: String,
            sort: String,
            page: Int,
            perPage: Int,
        ): Result<PagedResult<RepoSummary>> {
            repoPageRequests += sort to page
            if (failNextReposPage) {
                failNextReposPage = false
                return Result.failure(IOException("Failed to load more repos"))
            }
            return reposPagesBySort[sort to page]
                ?: reposPages[page]
                ?: Result.success(PagedResult(emptyList(), page = page, hasNextPage = false))
        }

        override suspend fun getUserFollowersPaged(
            username: String,
            page: Int,
            perPage: Int,
        ): Result<PagedResult<UserSummary>> {
            if (failNextFollowersPage) {
                failNextFollowersPage = false
                return Result.failure(IOException("Failed to load more followers"))
            }
            return followersPages[page] ?: Result.success(PagedResult(emptyList(), page = page, hasNextPage = false))
        }

        override suspend fun getUserFollowingPaged(
            username: String,
            page: Int,
            perPage: Int,
        ): Result<PagedResult<UserSummary>> {
            if (failNextFollowingPage) {
                failNextFollowingPage = false
                return Result.failure(IOException("Failed to load more following"))
            }
            return followingPages[page] ?: Result.success(PagedResult(emptyList(), page = page, hasNextPage = false))
        }

        override suspend fun getOrgMembersPaged(
            org: String,
            page: Int,
        ): Result<PagedResult<UserSummary>> {
            if (failNextOrgMembersPage) {
                failNextOrgMembersPage = false
                return Result.failure(IOException("Failed to load more members"))
            }
            return orgMembersPages[page] ?: Result.success(PagedResult(emptyList(), page = page, hasNextPage = false))
        }

        override suspend fun getOrgTeams(org: String): Result<List<OrgTeamSummary>> = orgTeamsResult

        override suspend fun followUser(username: String): Result<Unit> {
            followCalls += username
            return Result.success(Unit)
        }

        override suspend fun unfollowUser(username: String): Result<Unit> {
            unfollowCalls += username
            return Result.success(Unit)
        }
    }

    companion object {
        private val unimplementedRepo: LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                error("Unexpected call to LitHubRepository.${method.name}")
            } as LitHubRepository
    }
}
