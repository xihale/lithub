package com.lithub.android.feature.pr

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CommentReaction
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.RepoSettings
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.TrackedItemKey
import com.lithub.android.core.model.ZenModeConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class IssueDetailPullRequestRedirectTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun issueDetailScreen_redirectsToPullRequestWithTargetCommentId_whenLoadedIssueIsPullRequest() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val issue =
            IssueDetail(
                owner = "xihale",
                repo = "lithub",
                number = 123,
                title = "Pull request opened via /issues/123",
                body = "PR body",
                state = "OPEN",
                author = "alice",
                isPullRequest = true,
            )
        val vm =
            IssueDetailViewModel(
                repository = FakeIssueRepository(issueDetail = issue),
                authRepository = FakeAuthRepository("alice"),
                externalScope = scope,
            )
        val redirects = mutableListOf<Triple<String, Int, Long?>>()

        try {
            composeRule.setContent {
                LitHubTheme(zenMode = ZenModeConfig.Default) {
                    IssueDetailScreen(
                        owner = "xihale",
                        repo = "lithub",
                        issueNumber = 123,
                        targetCommentId = 987654321L,
                        onBack = {},
                        onRedirectToPullRequest = { repoFullName, number, commentId ->
                            redirects += Triple(repoFullName, number, commentId)
                        },
                        viewModel = vm,
                    )
                }
            }

            composeRule.waitForIdle()

            assertEquals(listOf(Triple("xihale/lithub", 123, 987654321L)), redirects)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun issueDetailScreen_doesNotRedirect_whenLoadedIssueIsRegularIssue() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val issue =
            IssueDetail(
                owner = "xihale",
                repo = "lithub",
                number = 456,
                title = "Regular issue",
                body = "Issue body",
                state = "OPEN",
                author = "alice",
                isPullRequest = false,
            )
        val vm =
            IssueDetailViewModel(
                repository = FakeIssueRepository(issueDetail = issue),
                authRepository = FakeAuthRepository("alice"),
                externalScope = scope,
            )
        val redirects = mutableListOf<Triple<String, Int, Long?>>()

        try {
            composeRule.setContent {
                LitHubTheme(zenMode = ZenModeConfig.Default) {
                    IssueDetailScreen(
                        owner = "xihale",
                        repo = "lithub",
                        issueNumber = 456,
                        targetCommentId = 111L,
                        onBack = {},
                        onRedirectToPullRequest = { repoFullName, number, commentId ->
                            redirects += Triple(repoFullName, number, commentId)
                        },
                        viewModel = vm,
                    )
                }
            }

            composeRule.waitForIdle()

            assertTrue(redirects.isEmpty())
        } finally {
            scope.cancel()
        }
    }

    private class FakeAuthRepository(
        login: String,
    ) : AuthRepository by unimplementedAuthRepo {
        override val authState: StateFlow<AuthState> =
            MutableStateFlow(
                AuthState.SignedIn(GitHubUser(login = login, name = login, avatarUrl = "")),
            )
    }

    private class FakeIssueRepository(
        private val issueDetail: IssueDetail,
    ) : LitHubRepository by unimplementedRepo {
        override suspend fun getIssueDetail(
            owner: String,
            repo: String,
            number: Int,
        ): Result<IssueDetail> = Result.success(issueDetail)

        override suspend fun getIssueTimelinePaged(
            owner: String,
            repo: String,
            number: Int,
            page: Int,
        ): Result<PagedResult<PrTimelineEvent>> =
            Result.success(PagedResult(emptyList(), page = page, hasNextPage = false))

        override suspend fun getIssueReactions(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<CommentReaction>> = Result.success(emptyList())

        override fun observeSavedReplies(): Flow<List<SavedReply>> = flowOf(emptyList())

        override suspend fun getRepoSettings(
            owner: String,
            repo: String,
        ): Result<RepoSettings> = Result.failure(UnsupportedOperationException("Not needed"))

        override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = flowOf(emptyList())

        override suspend fun getIssueRelationships(
            owner: String,
            repo: String,
            number: Int,
            first: Int,
        ): Result<com.lithub.android.core.model.IssueRelationships> =
            Result.success(
                com.lithub.android.core.model
                    .IssueRelationships(),
            )
    }

    companion object {
        private val unimplementedRepo: LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                error("Unexpected call to LitHubRepository.${method.name}")
            } as LitHubRepository

        private val unimplementedAuthRepo: AuthRepository =
            Proxy.newProxyInstance(
                AuthRepository::class.java.classLoader,
                arrayOf(AuthRepository::class.java),
            ) { _, method, _ ->
                error("Unexpected call to AuthRepository.${method.name}")
            } as AuthRepository
    }
}
