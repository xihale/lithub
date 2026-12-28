package com.lithub.android.feature.user

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.GistCommentItem
import com.lithub.android.core.model.GistFileItem
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.RepoSummary
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UserProfileStatusPillAndGistRefreshTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun repositoriesTabItems_contentWithError_showsInlineStatusPillAndPreservesRepos() {
        var retryClicks = 0
        val repos =
            persistentListOf(
                RepoSummary(
                    id = "1",
                    owner = "octocat",
                    name = "hello-world",
                    description = "Sample repository",
                    primaryLanguage = "Kotlin",
                    languageColorHex = 0xFFA97BFFL,
                    starsCount = 12,
                    forksCount = 3,
                    openIssuesCount = 1,
                    openPrsCount = 0,
                ),
            )

        composeRule.setContent {
            LitHubTheme {
                LazyColumn {
                    repositoriesTabItems(
                        ownerLogin = "octocat",
                        repos = repos,
                        selectedSort = UserRepoSort.UPDATED,
                        isLoading = false,
                        errorMessage = GitHubError.CustomMessage("Could not refresh repositories"),
                        onSelectSort = {},
                        onRetry = { retryClicks++ },
                        onRepoClick = { _, _ -> },
                    )
                }
            }
        }

        composeRule.onNodeWithText("hello-world").assertIsDisplayed()
        composeRule.onNodeWithText("Could not refresh repositories").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").assertIsDisplayed().performClick()
        assertEquals(1, retryClicks)
    }

    @Test
    fun gistDetailScreen_contentWithError_preservesLoadedFileAndShowsInlineStatusPill() {
        var retryClicks = 0
        val loadedGist =
            GistSummary(
                id = "gist-1",
                description = "Sample snippet",
                isPublic = true,
                files =
                    listOf(
                        GistFileItem(
                            filename = "snippet.kt",
                            language = "Kotlin",
                            size = 32L,
                            content = "fun hello() = \"world\"",
                        ),
                    ),
            )

        composeRule.setContent {
            LitHubTheme {
                GistDetailScreen(
                    gist = loadedGist,
                    isLoading = false,
                    errorMessage = GitHubError.CustomMessage("Could not refresh gist"),
                    onRetry = { retryClicks++ },
                    isRefreshing = false,
                    onRefresh = {},
                    onOpenUrl = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("Could not refresh gist").assertIsDisplayed()
        composeRule.onNodeWithText("Sample snippet").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").assertIsDisplayed().performClick()
        assertEquals(1, retryClicks)
    }

    @Test
    fun gistDetailScreen_commentsWithError_preservesCommentsAndShowsInlineStatusPill() {
        var commentRetries = 0
        val loadedGist =
            GistSummary(
                id = "gist-1",
                description = "Sample snippet",
                isPublic = true,
                files =
                    listOf(
                        GistFileItem(
                            filename = "snippet.kt",
                            language = "Kotlin",
                            size = 32L,
                            content = "val answer = 42",
                        ),
                    ),
            )
        val comments =
            persistentListOf(
                GistCommentItem(
                    id = 10L,
                    authorLogin = "octocat",
                    body = "Looks great!",
                    createdAt = "2026-01-01T00:00:00Z",
                ),
            )

        composeRule.setContent {
            LitHubTheme {
                GistDetailScreen(
                    gist = loadedGist,
                    isLoading = false,
                    errorMessage = null,
                    onRetry = {},
                    isRefreshing = false,
                    onRefresh = {},
                    onOpenUrl = {},
                    onBack = {},
                    comments = comments,
                    isLoadingComments = false,
                    commentsError = GitHubError.CustomMessage("Could not refresh comments"),
                    onRetryComments = { commentRetries++ },
                )
            }
        }

        composeRule.onNodeWithText("Could not refresh comments").assertIsDisplayed()
        composeRule.onNodeWithText("Looks great!").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").assertIsDisplayed().performClick()
        assertEquals(1, commentRetries)
    }

    @Test
    fun viewModel_refreshGistDetail_preservesLoadedFilesAndCommentsOnFailure() {
        val loadedGist =
            GistSummary(
                id = "gist-42",
                description = "Loaded gist",
                isPublic = true,
                files =
                    listOf(
                        GistFileItem(
                            filename = "main.kt",
                            language = "Kotlin",
                            size = 24L,
                            content = "println(\"hello\")",
                        ),
                    ),
            )
        val loadedComments =
            listOf(
                GistCommentItem(
                    id = 1L,
                    authorLogin = "alice",
                    body = "Existing comment",
                    createdAt = "2026-01-01T00:00:00Z",
                ),
            )
        val repo =
            GistRefreshFakeRepository(
                gistDetail = loadedGist,
                gistComments = loadedComments,
            )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm = UserProfileViewModel(repo, scope)
            vm.openGist(loadedGist.copy(files = listOf(GistFileItem(filename = "main.kt"))))

            assertEquals(
                "println(\"hello\")",
                vm.uiState.value.selectedGist
                    ?.files
                    ?.first()
                    ?.content,
            )
            assertEquals(1, vm.uiState.value.gistComments.size)

            repo.failNextGistRefresh = true
            vm.refreshGistDetail()

            val afterFailure = vm.uiState.value
            assertFalse(afterFailure.isRefreshingGistDetail)
            assertNotNull(afterFailure.gistDetailError)
            assertNotNull(afterFailure.gistCommentsError)
            assertEquals(
                "println(\"hello\")",
                afterFailure.selectedGist
                    ?.files
                    ?.first()
                    ?.content,
            )
            assertEquals(1, afterFailure.gistComments.size)
        } finally {
            scope.cancel()
        }
    }
}

private class GistRefreshFakeRepository(
    private val gistDetail: GistSummary,
    private val gistComments: List<GistCommentItem>,
    private val delegate: LitHubRepository =
        Proxy.newProxyInstance(
            LitHubRepository::class.java.classLoader,
            arrayOf(LitHubRepository::class.java),
        ) { _, method, _ ->
            throw UnsupportedOperationException("Unexpected repository call: ${method.name}")
        } as LitHubRepository,
) : LitHubRepository by delegate {
    var failNextGistRefresh: Boolean = false

    override suspend fun <T> withForceRefresh(block: suspend () -> T): T = block()

    override suspend fun getGistDetail(gistId: String): Result<GistSummary> =
        if (failNextGistRefresh) {
            Result.failure(IOException("offline"))
        } else {
            Result.success(gistDetail)
        }

    override suspend fun getGistComments(
        gistId: String,
        page: Int,
        perPage: Int,
    ): Result<com.lithub.android.core.model.PagedResult<GistCommentItem>> =
        if (failNextGistRefresh) {
            Result.failure(IOException("offline"))
        } else {
            Result.success(
                com.lithub.android.core.model.PagedResult(
                    items = gistComments,
                    page = page,
                    hasNextPage = false,
                ),
            )
        }
}
