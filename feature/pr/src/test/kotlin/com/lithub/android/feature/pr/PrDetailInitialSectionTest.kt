package com.lithub.android.feature.pr

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PendingPullRequestReview
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSettings
import com.lithub.android.core.model.TrackedItemKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class PrDetailInitialSectionTest {
    private class FakePrRepository : LitHubRepository by unimplementedRepo() {
        val samplePr =
            PullRequestDetail(
                id = "pr-42",
                repoFullName = "xihale/lithub",
                number = 42,
                title = "Deep-link routes",
                authorLogin = "alice",
                authorAvatarUrl = "",
                state = PrState.OPEN,
                body = "PR body",
                createdAtRelative = "1h ago",
                additions = 10,
                deletions = 2,
                changedFilesCount = 3,
                sourceBranch = "feature/deep-links",
                targetBranch = "main",
                checks = PrCheckSummary(passed = 2, total = 2, status = CheckStatus.PASSING),
                comments = emptyList(),
            )

        val sampleCommits =
            listOf(
                CommitSummary(
                    sha = "abc1234567890",
                    shortSha = "abc1234",
                    messageHeadline = "Map native deep links",
                    authorName = "Alice",
                    authorLogin = "alice",
                    authoredAt = "2026-01-01T00:00:00Z",
                ),
            )

        override fun observePullRequest(
            repoFullName: String,
            number: Int,
        ): Flow<PullRequestDetail?> = flowOf(samplePr.copy(repoFullName = repoFullName, number = number))

        override suspend fun getPullRequestDetail(
            repoFullName: String,
            number: Int,
        ): PullRequestDetail = samplePr.copy(repoFullName = repoFullName, number = number)

        override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = flowOf(emptyList())

        override fun observePendingPullRequestReview(
            repoFullName: String,
            prNumber: Int,
        ): Flow<PendingPullRequestReview?> = flowOf(null)

        override suspend fun getPendingPullRequestReview(
            owner: String,
            repo: String,
            number: Int,
        ): Result<PendingPullRequestReview?> = Result.success(null)

        override suspend fun getIssueTimelinePaged(
            owner: String,
            repo: String,
            number: Int,
            page: Int,
        ): Result<PagedResult<PrTimelineEvent>> =
            Result.success(PagedResult(items = emptyList(), page = page, hasNextPage = false))

        override suspend fun getPullRequestReviews(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<PrReviewSummary>> = Result.success(emptyList())

        override suspend fun getRepoSettings(
            owner: String,
            repo: String,
        ): Result<RepoSettings> = Result.success(RepoSettings(owner = owner, name = repo))

        override suspend fun getPullRequestCommits(
            repoFullName: String,
            prNumber: Int,
        ): Result<List<CommitSummary>> = Result.success(sampleCommits)
    }

    private fun createViewModel(scope: CoroutineScope): PrDetailViewModel {
        val authRepo =
            object : AuthRepository by unimplementedAuth() {
                override val authState: StateFlow<AuthState> =
                    MutableStateFlow(
                        AuthState.SignedIn(GitHubUser(login = "alice", name = "Alice", avatarUrl = "")),
                    )
            }
        return PrDetailViewModel(
            repository = FakePrRepository(),
            authRepository = authRepo,
            externalScope = scope,
            computeDispatcher = Dispatchers.Unconfined,
        )
    }

    @Test
    fun `bind with COMMITS opens commits sheet and loads commits`() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val viewModel = createViewModel(scope)
            val collector = scope.launch { viewModel.uiState.collect {} }
            try {
                viewModel.bind(
                    repoFullName = "xihale/lithub",
                    prNumber = 42,
                    initialSection = PrDetailInitialSection.COMMITS,
                )
                repeat(50) {
                    if (viewModel.uiState.value.isCommitsSheetOpen &&
                        viewModel.uiState.value.commits
                            .isNotEmpty()
                    ) {
                        return@repeat
                    }
                    delay(20)
                }
                assertTrue(viewModel.uiState.value.isCommitsSheetOpen)
                assertEquals(1, viewModel.uiState.value.commits.size)
                assertFalse(viewModel.uiState.value.checksExpanded)
            } finally {
                collector.cancel()
                scope.cancel()
            }
        }

    @Test
    fun `bind with CHECKS expands checks section`() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val viewModel = createViewModel(scope)
            val collector = scope.launch { viewModel.uiState.collect {} }
            try {
                viewModel.bind(
                    repoFullName = "xihale/lithub",
                    prNumber = 42,
                    initialSection = PrDetailInitialSection.CHECKS,
                )
                repeat(50) {
                    if (viewModel.uiState.value.checksExpanded) {
                        return@repeat
                    }
                    delay(20)
                }
                assertTrue(viewModel.uiState.value.checksExpanded)
                assertFalse(viewModel.uiState.value.isCommitsSheetOpen)
            } finally {
                collector.cancel()
                scope.cancel()
            }
        }

    companion object {
        private fun unimplementedRepo(): LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                when (method.returnType) {
                    Flow::class.java -> flowOf<Any>()
                    Boolean::class.javaPrimitiveType -> false
                    Int::class.javaPrimitiveType -> 0
                    else -> null
                }
            } as LitHubRepository

        private fun unimplementedAuth(): AuthRepository =
            Proxy.newProxyInstance(
                AuthRepository::class.java.classLoader,
                arrayOf(AuthRepository::class.java),
            ) { _, _, _ -> null } as AuthRepository
    }
}
