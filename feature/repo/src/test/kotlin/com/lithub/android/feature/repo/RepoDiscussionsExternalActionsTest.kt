package com.lithub.android.feature.repo

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.model.CursorPagedResult
import com.lithub.android.core.model.DiscussionCategory
import com.lithub.android.core.model.DiscussionSummary
import com.lithub.android.core.model.GitHubError
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepoDiscussionsExternalActionsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun discussionsSheetHeader_listState_exposesExternalActionsForCategorySlugOnGhes() {
        val sharedUrls = mutableListOf<String>()
        val copiedUrls = mutableListOf<String>()
        val openedUrls = mutableListOf<String>()
        val expectedUrl = "https://git.corp.example:8443/acme/service/discussions/categories/q-a"

        composeRule.setContent {
            CompositionLocalProvider(
                LocalGitHubWebBaseUrl provides "https://git.corp.example:8443/",
            ) {
                LitHubTheme {
                    DiscussionsSheetHeader(
                        owner = "acme",
                        repo = "service",
                        uiState = RepoDiscussionsUiState(owner = "acme", repo = "service"),
                        initialCategorySlug = "q-a",
                        onBack = {},
                        onNewDiscussion = {},
                        onShareUrl = { url, _, _ -> sharedUrls += url },
                        onCopyUrl = { copiedUrls += it },
                        onOpenExternal = { openedUrls += it },
                    )
                }
            }
        }

        composeRule.onNodeWithContentDescription("More options").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Share").assertIsDisplayed().performClick()

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Copy URL").assertIsDisplayed().performClick()

        composeRule.onNodeWithContentDescription("More options").performClick()
        composeRule.onNodeWithText("Open in browser").assertIsDisplayed().performClick()

        assertEquals(listOf(expectedUrl), sharedUrls)
        assertEquals(listOf(expectedUrl), copiedUrls)
        assertEquals(listOf(expectedUrl), openedUrls)
    }

    @Test
    fun discussionsSheetHeader_allCategorySelectedAfterLoad_usesRootDiscussionsUrl() {
        val openedUrls = mutableListOf<String>()

        composeRule.setContent {
            CompositionLocalProvider(
                LocalGitHubWebBaseUrl provides "https://git.corp.example/",
            ) {
                LitHubTheme {
                    DiscussionsSheetHeader(
                        owner = "acme",
                        repo = "service",
                        uiState =
                            RepoDiscussionsUiState(
                                owner = "acme",
                                repo = "service",
                                categories =
                                    persistentListOf(
                                        DiscussionCategory(id = "DIC_1", name = "Q&A", slug = "q-a"),
                                    ),
                                selectedCategoryId = null,
                            ),
                        initialCategorySlug = "q-a",
                        onBack = {},
                        onNewDiscussion = {},
                        onShareUrl = { _, _, _ -> },
                        onCopyUrl = {},
                        onOpenExternal = { openedUrls += it },
                    )
                }
            }
        }

        composeRule.onNodeWithContentDescription("More options").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Open in browser").assertIsDisplayed().performClick()

        assertEquals(listOf("https://git.corp.example/acme/service/discussions"), openedUrls)
    }

    @Test
    fun repoDiscussionsSheet_failedCategoryLoad_showsOpenInBrowserAndDispatchesToExternalOpener() {
        val openedExternalUrls = mutableListOf<String>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val viewModel = RepoDiscussionsViewModel(failingDiscussionsRepoProxy(), scope)

        try {
            composeRule.setContent {
                CompositionLocalProvider(
                    LocalGitHubWebBaseUrl provides "https://git.corp.example:8443/",
                    LocalExternalUrlOpener provides { url -> openedExternalUrls += url },
                ) {
                    LitHubTheme {
                        RepoDiscussionsSheet(
                            owner = "acme",
                            repo = "service",
                            initialCategorySlug = "q-a",
                            onDismiss = {},
                            viewModel = viewModel,
                        )
                    }
                }
            }

            composeRule.onNodeWithText("Try again").assertIsDisplayed()
            composeRule.onNodeWithText("Open in browser").assertIsDisplayed().performClick()

            assertEquals(
                listOf("https://git.corp.example:8443/acme/service/discussions/categories/q-a"),
                openedExternalUrls,
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun discussionsListBody_errorEmpty_rendersRetryAndOpenInBrowser() {
        var retryClicks = 0
        var openInBrowserClicks = 0

        composeRule.setContent {
            LitHubTheme {
                DiscussionsListBody(
                    uiState =
                        RepoDiscussionsUiState(
                            owner = "acme",
                            repo = "service",
                            listError = GitHubError.NoInternet,
                        ),
                    onSelectCategory = {},
                    onOpenDiscussion = {},
                    onUserClick = {},
                    onRetry = { retryClicks++ },
                    onLoadMore = {},
                    onNewDiscussion = {},
                    onOpenInBrowser = { openInBrowserClicks++ },
                )
            }
        }

        composeRule.onNodeWithText("Try again").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Open in browser").assertIsDisplayed().performClick()

        assertEquals(1, retryClicks)
        assertEquals(1, openInBrowserClicks)
    }

    private fun failingDiscussionsRepoProxy(): LitHubRepository {
        val delegate =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                when (method.name) {
                    "observeSavedReplies" -> emptyFlow<Any>()
                    else ->
                        when (method.returnType) {
                            java.lang.Boolean.TYPE -> false
                            java.lang.Integer.TYPE -> 0
                            java.lang.Long.TYPE -> 0L
                            else -> null
                        }
                }
            } as LitHubRepository
        return object : LitHubRepository by delegate {
            override suspend fun getRepoDiscussionCategories(
                owner: String,
                repo: String,
            ): Result<List<DiscussionCategory>> = Result.failure(IOException("GraphQL unavailable"))

            override suspend fun getRepoDiscussions(
                owner: String,
                repo: String,
                categoryId: String?,
                pageSize: Int,
                after: String?,
            ): Result<CursorPagedResult<DiscussionSummary>> = Result.failure(IOException("GraphQL unavailable"))
        }
    }
}
