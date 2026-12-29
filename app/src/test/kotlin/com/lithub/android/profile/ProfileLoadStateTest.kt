package com.lithub.android.profile

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.ContributionDay
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.LoadState
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.core.model.UserProfileOverviewExtras
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class ProfileLoadStateTest {
    private fun sampleProfile() =
        UserProfileDetail(
            login = "octocat",
            name = "The Octocat",
            avatarUrl = "https://example.com/avatar.png",
            publicRepos = 8,
            followers = 100,
            following = 10,
        )

    private fun sampleCalendar() =
        ContributionCalendar(
            totalContributions = 12,
            weeks =
                listOf(
                    listOf(
                        ContributionDay(date = "2026-12-20", count = 12, level = 3),
                    ),
                ),
        )

    private fun sampleRepo() =
        RepoSummary(
            id = "repo-1",
            owner = "octocat",
            name = "lithub",
            description = "Fast GitHub client",
            primaryLanguage = "Kotlin",
            languageColorHex = 0xFFA97BFFL,
            starsCount = 42,
            forksCount = 5,
            openIssuesCount = 2,
            openPrsCount = 1,
            updatedAtRelative = "1h ago",
        )

    private fun sampleEvent() =
        GitHubEventItem(
            id = "ev-1",
            type = "PushEvent",
            actorLogin = "octocat",
            actorAvatarUrl = "",
            repoFullName = "octocat/lithub",
            summary = "Pushed 2 commits",
            createdAt = "2026-12-20T00:00:00Z",
        )

    @Test
    fun initialSnapshot_startsInLoadingStateForAllSections() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val loader =
                ProfileRemoteSectionLoader(
                    repository = FakeProfileRepository(),
                    scope = scope,
                )
            val initial = loader.state.value
            assertEquals(LoadState.Loading, initial.profileDetailState)
            assertEquals(LoadState.Loading, initial.contributionCalendarState)
            assertEquals(LoadState.Loading, initial.pinnedReposState)
            assertEquals(LoadState.Loading, initial.recentEventsState)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun partialFailure_preservesSuccessfulSectionsAndMarksFailedSectionsWithFormattedErrors() =
        runBlocking {
            val repo =
                FakeProfileRepository(
                    profileResult = Result.success(sampleProfile()),
                    calendarResult = Result.failure(SocketTimeoutException("timeout")),
                    pinnedReposResult = Result.failure(UnknownHostException("api.github.com")),
                    eventsResult = Result.success(listOf(sampleEvent())),
                )
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val loader = ProfileRemoteSectionLoader(repository = repo, scope = scope)
                loader.fetchAll("octocat")

                val state = loader.state.value
                assertFalse(state.isLoadingActivity)
                assertEquals(LoadState.Content(sampleProfile()), state.profileDetailState)
                assertEquals(
                    LoadState.Error("Request timed out. Try again.", GitHubError.Timeout),
                    state.contributionCalendarState,
                )
                assertEquals(
                    LoadState.Error("Request timed out. Try again.", GitHubError.Timeout),
                    state.pinnedReposState,
                )
                assertEquals(LoadState.Content(listOf(sampleEvent())), state.recentEventsState)

                // Targeted retry recovers only the failed section without disturbing others
                repo.calendarResult = Result.success(sampleCalendar())
                loader.retryContributionCalendar("octocat")
                assertEquals(LoadState.Content(sampleCalendar()), loader.state.value.contributionCalendarState)
                assertEquals(
                    LoadState.Error("Request timed out. Try again.", GitHubError.Timeout),
                    loader.state.value.pinnedReposState,
                )

                repo.pinnedReposResult = Result.success(listOf(sampleRepo()))
                loader.retryPinnedRepos("octocat")
                assertEquals(LoadState.Content(listOf(sampleRepo())), loader.state.value.pinnedReposState)
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun refreshFailureAfterCachedLoad_transitionsSectionsToStaleContent() =
        runBlocking {
            val repo =
                FakeProfileRepository(
                    profileResult = Result.success(sampleProfile()),
                    calendarResult = Result.success(sampleCalendar()),
                    pinnedReposResult = Result.success(listOf(sampleRepo())),
                    eventsResult = Result.success(listOf(sampleEvent())),
                )
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val loader = ProfileRemoteSectionLoader(repository = repo, scope = scope)
                loader.fetchAll("octocat")

                repo.profileResult = Result.failure(UnknownHostException("api.github.com"))
                repo.calendarResult = Result.failure(UnknownHostException("api.github.com"))
                repo.pinnedReposResult = Result.failure(UnknownHostException("api.github.com"))
                repo.eventsResult = Result.failure(UnknownHostException("api.github.com"))
                loader.fetchAll("octocat")

                val stale = loader.state.value
                assertTrue(stale.profileDetailState is LoadState.StaleContent)
                assertEquals(sampleProfile(), stale.profileDetail)
                assertTrue(stale.contributionCalendarState is LoadState.StaleContent)
                assertEquals(sampleCalendar(), stale.contributionCalendar)
                assertTrue(stale.pinnedReposState is LoadState.StaleContent)
                assertEquals(listOf(sampleRepo()), stale.remotePinnedRepos)
                assertTrue(stale.recentEventsState is LoadState.StaleContent)
                assertEquals(listOf(sampleEvent()), stale.recentEvents)
            } finally {
                scope.cancel()
            }
        }

    private class FakeProfileRepository(
        var profileResult: Result<UserProfileDetail> =
            Result.success(
                UserProfileDetail(
                    login = "octocat",
                    name = "The Octocat",
                    avatarUrl = "",
                ),
            ),
        var calendarResult: Result<ContributionCalendar> = Result.success(ContributionCalendar()),
        var pinnedReposResult: Result<List<RepoSummary>> = Result.success(emptyList()),
        var eventsResult: Result<List<GitHubEventItem>> = Result.success(emptyList()),
    ) : LitHubRepository by unimplementedRepo {
        override suspend fun getUserProfile(username: String): Result<UserProfileDetail> = profileResult

        override suspend fun getUserContributionCalendar(username: String): Result<ContributionCalendar> =
            calendarResult

        override suspend fun getUserPinnedRepos(username: String): Result<List<RepoSummary>> = pinnedReposResult

        override suspend fun getUserProfileOverviewExtras(username: String): Result<UserProfileOverviewExtras> {
            if (calendarResult.isFailure && pinnedReposResult.isFailure) {
                return Result.failure(
                    calendarResult.exceptionOrNull()
                        ?: pinnedReposResult.exceptionOrNull()
                        ?: IllegalStateException("Failed to fetch overview extras"),
                )
            }
            return Result.success(
                UserProfileOverviewExtras(
                    pinnedRepos = pinnedReposResult.getOrDefault(emptyList()),
                    contributionCalendar = calendarResult.getOrNull(),
                ),
            )
        }

        override suspend fun getUserPublicEvents(
            username: String,
            isOrganization: Boolean,
        ): Result<List<GitHubEventItem>> = eventsResult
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
