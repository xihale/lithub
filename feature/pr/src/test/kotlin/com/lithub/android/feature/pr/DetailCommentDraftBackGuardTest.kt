package com.lithub.android.feature.pr

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CommentReaction
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PendingPullRequestReview
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.PullRequestReviewThread
import com.lithub.android.core.model.RepoSettings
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DetailCommentDraftBackGuardTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun prDetailScreen_guardsCommentDraftOnBack_andPrioritizesExplicitImmersiveExit() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            PrDetailViewModel(
                repository = FakeDetailRepository(prDetail = samplePr()),
                authRepository = FakeAuthRepository("alice"),
                externalScope = scope,
                computeDispatcher = Dispatchers.Unconfined,
            )
        var backCount = 0

        try {
            composeRule.setContent {
                LitHubTheme(zenMode = ZenModeConfig.Default) {
                    PrDetailScreen(
                        repoFullName = "octocat/hello",
                        prNumber = 42,
                        onBack = { backCount++ },
                        viewModel = vm,
                    )
                }
            }

            // Clean top-bar back exits immediately with no prompt
            composeRule.onNodeWithContentDescription("Back").performClick()
            assertEquals(1, backCount)
            composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()

            // Enter immersive mode AND type a comment draft -> first Back exits immersive mode first
            composeRule.onNodeWithContentDescription("Immersive reading").performClick()
            composeRule.runOnIdle { vm.updateCommentDraft("Unsent PR reply") }
            composeRule.waitForIdle()

            composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()
            assertEquals("Unsent PR reply", vm.commentDraft.value)

            // Second Back shows discard confirmation dialog
            composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
            composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()

            // Keep editing preserves draft
            composeRule.onNodeWithText("Keep editing").performClick()
            composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()
            assertEquals("Unsent PR reply", vm.commentDraft.value)
            assertEquals(1, backCount)

            // Discard clears draft and navigates back
            composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
            composeRule.onNodeWithText("Discard").performClick()
            assertEquals("", vm.commentDraft.value)
            assertEquals(2, backCount)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun issueDetailScreen_guardsCommentDraftOnBack_andPrioritizesExplicitImmersiveExit() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val issue =
            IssueDetail(
                owner = "octocat",
                repo = "hello",
                number = 7,
                title = "Guard Issue comment drafts",
                body = "Issue body",
                state = "OPEN",
                author = "alice",
                viewerCanEdit = true,
            )
        val vm =
            IssueDetailViewModel(
                repository = FakeDetailRepository(issueDetail = issue),
                authRepository = FakeAuthRepository("alice"),
                externalScope = scope,
            )
        var backCount = 0

        try {
            composeRule.setContent {
                LitHubTheme(zenMode = ZenModeConfig.Default) {
                    IssueDetailScreen(
                        owner = "octocat",
                        repo = "hello",
                        issueNumber = 7,
                        onBack = { backCount++ },
                        viewModel = vm,
                    )
                }
            }

            // Clean top-bar back exits immediately with no prompt
            composeRule.onNodeWithContentDescription("Back").performClick()
            assertEquals(1, backCount)
            composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()

            // Enter immersive mode AND type a comment draft -> first Back exits immersive mode first
            composeRule.onNodeWithContentDescription("Immersive reading").performClick()
            composeRule.runOnIdle { vm.updateCommentDraft("Unsent issue reply") }
            composeRule.waitForIdle()

            composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()
            assertEquals("Unsent issue reply", vm.uiState.value.commentDraft)

            // Second Back shows discard confirmation dialog
            composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
            composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()

            // Keep editing preserves draft
            composeRule.onNodeWithText("Keep editing").performClick()
            assertEquals("Unsent issue reply", vm.uiState.value.commentDraft)
            assertEquals(1, backCount)

            // Discard clears draft and navigates back
            composeRule.runOnIdle { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
            composeRule.onNodeWithText("Discard").performClick()
            assertEquals("", vm.uiState.value.commentDraft)
            assertEquals(2, backCount)
        } finally {
            scope.cancel()
        }
    }

    private fun samplePr(): PullRequestDetail =
        PullRequestDetail(
            id = "pr-42",
            repoFullName = "octocat/hello",
            number = 42,
            title = "Guard PR comment drafts",
            body = "Description",
            authorLogin = "alice",
            state = PrState.OPEN,
            sourceBranch = "feat",
            targetBranch = "main",
            createdAtRelative = "5m ago",
            additions = 10,
            deletions = 2,
            changedFilesCount = 1,
            checks = PrCheckSummary(passed = 1, total = 1, status = CheckStatus.PASSING),
        )

    private class FakeAuthRepository(
        login: String,
    ) : AuthRepository by unimplementedAuthRepo {
        override val authState: StateFlow<AuthState> =
            MutableStateFlow(
                AuthState.SignedIn(GitHubUser(login = login, name = login, avatarUrl = "")),
            )
    }

    private class FakeDetailRepository(
        private val prDetail: PullRequestDetail? = null,
        private val issueDetail: IssueDetail? = null,
    ) : LitHubRepository by unimplementedRepo {
        override fun observePullRequest(
            repoFullName: String,
            number: Int,
        ): Flow<PullRequestDetail?> = flowOf(prDetail)

        override suspend fun getPullRequestDetail(
            repoFullName: String,
            number: Int,
        ): PullRequestDetail? = prDetail

        override suspend fun getPullRequestFilesPaged(
            repoFullName: String,
            prNumber: Int,
            page: Int,
            perPage: Int,
        ): Result<PagedResult<DiffFile>> = Result.success(PagedResult(emptyList(), page = page, hasNextPage = false))

        override suspend fun getPullRequestCommits(
            repoFullName: String,
            prNumber: Int,
        ): Result<List<CommitSummary>> = Result.success(emptyList())

        override suspend fun getPullRequestReviews(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<PrReviewSummary>> = Result.success(emptyList())

        override suspend fun getPullRequestReviewThreads(
            owner: String,
            repo: String,
            number: Int,
        ): Result<List<PullRequestReviewThread>> = Result.success(emptyList())

        override suspend fun getIssueDetail(
            owner: String,
            repo: String,
            number: Int,
        ): Result<IssueDetail> =
            issueDetail?.let { Result.success(it) } ?: Result.failure(IllegalStateException("Missing issue"))

        override suspend fun getIssueTimeline(
            owner: String,
            repo: String,
            number: Int,
            page: Int,
        ): Result<List<PrTimelineEvent>> = Result.success(emptyList())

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

        override fun observeSavedReplies(): Flow<List<com.lithub.android.core.model.SavedReply>> =
            kotlinx.coroutines.flow.flowOf(emptyList())

        override fun observePendingPullRequestReview(
            repoFullName: String,
            prNumber: Int,
        ): Flow<PendingPullRequestReview?> = flowOf(null)

        override suspend fun getPendingPullRequestReview(
            owner: String,
            repo: String,
            number: Int,
        ): Result<PendingPullRequestReview?> = Result.success(null)

        override suspend fun getRepoSettings(
            owner: String,
            repo: String,
        ): Result<RepoSettings> = Result.failure(UnsupportedOperationException("Not needed"))

        override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = flowOf(emptyList())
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
