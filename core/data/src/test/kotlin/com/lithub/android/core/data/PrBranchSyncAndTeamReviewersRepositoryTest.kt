package com.lithub.android.core.data

import com.lithub.android.core.database.NotificationDao
import com.lithub.android.core.database.RepoDao
import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubOrgTeamDto
import com.lithub.android.core.network.GitHubOwnerDto
import com.lithub.android.core.network.GitHubPullRequestBranchDto
import com.lithub.android.core.network.GitHubPullRequestDto
import com.lithub.android.core.network.GitHubRequestedReviewersRequestDto
import com.lithub.android.core.network.GitHubUpdateBranchRequestDto
import com.lithub.android.core.network.GitHubUpdateBranchResponseDto
import com.lithub.android.core.network.GitHubUserDto
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class PrBranchSyncAndTeamReviewersRepositoryTest {
    @Test
    fun `toPullRequestDetail maps mergeableState headSha and requestedTeamReviewers`() {
        val dto =
            GitHubPullRequestDto(
                id = 418L,
                number = 418,
                title = "Add OAuth token refresh interceptor",
                state = "open",
                user = GitHubOwnerDto(login = "alex"),
                head = GitHubPullRequestBranchDto(ref = "feat/token-refresh", sha = " abc123 "),
                base = GitHubPullRequestBranchDto(ref = "main", sha = "def456"),
                requestedReviewers = listOf(GitHubUserDto(login = "maya")),
                requestedTeams =
                    listOf(
                        GitHubOrgTeamDto(id = 1L, name = "Android Core", slug = "android-core"),
                        GitHubOrgTeamDto(id = 2L, name = "Duplicate", slug = " android-core "),
                        GitHubOrgTeamDto(id = 3L, name = "Blank", slug = "   "),
                    ),
                mergeableState = " BEHIND ",
            )

        val detail =
            dto.toPullRequestDetail(
                repoFullName = "acme/mobile-app",
                comments = emptyList(),
                checks = PrCheckSummary(passed = 4, total = 4, status = CheckStatus.PASSING),
                viewerLogin = "alex",
            )

        assertEquals("behind", detail.mergeableState)
        assertEquals("abc123", detail.headSha)
        assertEquals(listOf("maya"), detail.requestedReviewers)
        assertEquals(listOf("android-core"), detail.requestedTeamReviewers)
    }

    @Test
    fun `updatePullRequestBranch and reviewer mutations pass expected_head_sha and team_reviewers`() =
        runBlocking {
            var capturedUpdateBranchReq: GitHubUpdateBranchRequestDto? = null
            var capturedAddReq: GitHubRequestedReviewersRequestDto? = null
            var capturedRemoveReq: GitHubRequestedReviewersRequestDto? = null

            val api =
                Proxy.newProxyInstance(
                    GitHubApiService::class.java.classLoader,
                    arrayOf(GitHubApiService::class.java),
                ) { _, method, args ->
                    when (method.name) {
                        "updatePullRequestBranch" -> {
                            capturedUpdateBranchReq = args?.get(3) as GitHubUpdateBranchRequestDto
                            GitHubUpdateBranchResponseDto(message = "Updating pull request branch.")
                        }

                        "requestPullRequestReviewers" -> {
                            capturedAddReq = args?.get(3) as GitHubRequestedReviewersRequestDto
                            GitHubPullRequestDto(number = 418)
                        }

                        "removePullRequestReviewers" -> {
                            capturedRemoveReq = args?.get(3) as GitHubRequestedReviewersRequestDto
                            GitHubPullRequestDto(number = 418)
                        }

                        else -> throw UnsupportedOperationException("Unexpected API call: ${method.name}")
                    }
                } as GitHubApiService

            val repoDao =
                Proxy.newProxyInstance(
                    RepoDao::class.java.classLoader,
                    arrayOf(RepoDao::class.java),
                ) { _, method, _ ->
                    when (method.name) {
                        "toString" -> "UnusedRepoDao"
                        "hashCode" -> 0
                        "equals" -> false
                        else -> flowOf(emptyList<Any>())
                    }
                } as RepoDao

            val notificationDao =
                Proxy.newProxyInstance(
                    NotificationDao::class.java.classLoader,
                    arrayOf(NotificationDao::class.java),
                ) { _, method, _ ->
                    when (method.name) {
                        "toString" -> "UnusedNotificationDao"
                        "hashCode" -> 0
                        "equals" -> false
                        else -> flowOf(emptyList<Any>())
                    }
                } as NotificationDao

            val preferences =
                Proxy.newProxyInstance(
                    UserPreferencesStore::class.java.classLoader,
                    arrayOf(UserPreferencesStore::class.java),
                ) { _, method, _ ->
                    when (method.name) {
                        "getAccessToken" -> "gho_test_token"
                        "toString" -> "FakePreferences"
                        "hashCode" -> 0
                        "equals" -> false
                        else -> flowOf<Any>()
                    }
                } as UserPreferencesStore

            val repository =
                DefaultLitHubRepository(
                    repoDao = repoDao,
                    notificationDao = notificationDao,
                    preferences = preferences,
                    apiService = api,
                )

            assertTrue(repository.updatePullRequestBranch("acme", "mobile-app", 418, "sha-head-1").isSuccess)
            assertEquals("sha-head-1", capturedUpdateBranchReq?.expectedHeadSha)

            assertTrue(
                repository
                    .requestPullRequestReviewers(
                        owner = "acme",
                        repo = "mobile-app",
                        pullNumber = 418,
                        reviewers = listOf("maya", " maya "),
                        teamReviewers = listOf("android-core", " "),
                    ).isSuccess,
            )
            assertEquals(listOf("maya"), capturedAddReq?.reviewers)
            assertEquals(listOf("android-core"), capturedAddReq?.teamReviewers)

            assertTrue(
                repository
                    .removePullRequestReviewers(
                        owner = "acme",
                        repo = "mobile-app",
                        pullNumber = 418,
                        reviewers = emptyList(),
                        teamReviewers = listOf("security-review"),
                    ).isSuccess,
            )
            assertEquals(emptyList<String>(), capturedRemoveReq?.reviewers)
            assertEquals(listOf("security-review"), capturedRemoveReq?.teamReviewers)
        }
}
