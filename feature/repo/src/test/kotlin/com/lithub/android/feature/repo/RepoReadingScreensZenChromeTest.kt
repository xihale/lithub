package com.lithub.android.feature.repo

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.BlameRange
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.CursorPagedResult
import com.lithub.android.core.model.DiscussionCategory
import com.lithub.android.core.model.DiscussionSummary
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.RepoComparison
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.WorkflowRunItem
import com.lithub.android.core.model.ZenModeConfig
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepoReadingScreensZenChromeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun repoCompareScreen_collapsesTopBarOnScrollInZenModeAndRestoresOnTabSwitchOrZenOff() {
        var selectedTab by mutableIntStateOf(0)
        var zenMode by mutableStateOf(ZenModeConfig.Default)
        val commits =
            List(40) { index ->
                CommitSummary(
                    sha = "abcdef1234567890abcdef1234567890abcdef%02d".format(index),
                    shortSha = "abcde%02d".format(index),
                    messageHeadline = "Commit message number $index",
                    authorName = "Alice",
                    authorLogin = "alice",
                    authoredAt = "2026-01-01T00:00:00Z",
                )
            }
        val comparison =
            RepoComparison(
                baseRef = "main",
                headRef = "feature/zen",
                status = "ahead",
                aheadBy = commits.size,
                behindBy = 0,
                totalCommits = commits.size,
                commits = commits,
                files = emptyList(),
            )

        composeRule.setContent {
            LitHubTheme(reducedMotion = true, zenMode = zenMode) {
                Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                    RepoCompareScreen(
                        owner = "xihale",
                        repoName = "lithub",
                        defaultBranch = "main",
                        state =
                            RepoCompareSheetState(
                                baseRef = "main",
                                headRef = "feature/zen",
                                selectedTab = selectedTab,
                                comparison = comparison,
                                branches = persistentListOf(),
                                tags = persistentListOf(),
                            ),
                        onSelectBase = {},
                        onSelectHead = {},
                        onSwapRefs = {},
                        onSelectTab = { selectedTab = it },
                        onSelectCommit = {},
                        onCreatePullRequest = { _, _ -> },
                        onOpenInBrowser = {},
                        onRefresh = {},
                        onRetry = {},
                        onUserClick = {},
                        onDismiss = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        val initialTitleBounds = composeRule.onNodeWithContentDescription("Back").getBoundsInRoot()
        assertTrue(initialTitleBounds.bottom > 0.dp)

        composeRule.onRoot().performTouchInput {
            swipeUp(startY = bottom * 0.85f, endY = top + 120f, durationMillis = 150)
        }
        composeRule.waitForIdle()
        val collapsedBounds = composeRule.onNodeWithContentDescription("Back").getBoundsInRoot()
        assertTrue(
            "Expected Compare top bar to move up on downward scroll in Zen mode, was $collapsedBounds vs $initialTitleBounds",
            collapsedBounds.bottom < initialTitleBounds.bottom,
        )

        // Switching tab restores top chrome
        composeRule.runOnIdle { selectedTab = 1 }
        composeRule.waitForIdle()
        val restoredTabBounds = composeRule.onNodeWithContentDescription("Back").getBoundsInRoot()
        assertEquals(initialTitleBounds.bottom.value, restoredTabBounds.bottom.value, 1f)

        // Turning off Zen mode keeps header fixed on downward scroll
        composeRule.runOnIdle {
            selectedTab = 0
            zenMode = ZenModeConfig.Off
        }
        composeRule.waitForIdle()
        composeRule.onRoot().performTouchInput {
            swipeUp(startY = bottom * 0.85f, endY = top + 120f, durationMillis = 150)
        }
        composeRule.waitForIdle()
        val zenOffBounds = composeRule.onNodeWithContentDescription("Back").getBoundsInRoot()
        assertEquals(initialTitleBounds.bottom.value, zenOffBounds.bottom.value, 1f)
    }

    @Test
    fun repoActionsScreen_collapsesTopBarOnScrollInZenModeAndRestoresOnScrollUp() {
        val runs =
            List(35) { index ->
                WorkflowRunItem(
                    id = "${1000 + index}",
                    name = "CI",
                    displayTitle = "Build and test run #$index",
                    runNumber = index + 1,
                    conclusion = "success",
                    branch = "main",
                    event = "push",
                    actorLogin = "octocat",
                    updatedAt = "2026-01-01T00:00:00Z",
                )
            }.toPersistentList()

        composeRule.setContent {
            LitHubTheme(reducedMotion = true, zenMode = ZenModeConfig.Default) {
                Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                    RepoActionsScreen(
                        repoFullName = "xihale/lithub",
                        defaultBranch = "main",
                        activeBranch = "main",
                        canManageActions = false,
                        state = RepoActionsSheetState(runs = runs),
                        onRetry = {},
                        onRefresh = {},
                        onOpenRun = {},
                        onOpenJobLogs = {},
                        onRetryJobs = {},
                        onRetryJobLogs = {},
                        onCopyLogs = {},
                        onOpenUrl = {},
                        onCancelRun = {},
                        onRerunAll = {},
                        onRerunFailedJobs = {},
                        onOpenDispatchSheet = {},
                        onDismissDispatchSheet = {},
                        onRetryWorkflows = {},
                        onDispatchWorkflow = { _, _, _ -> },
                        onNavigateUp = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        val initialTitleBounds = composeRule.onNodeWithText("Actions").getBoundsInRoot()
        assertTrue(initialTitleBounds.bottom > 0.dp)

        composeRule.onRoot().performTouchInput {
            swipeUp(startY = bottom * 0.85f, endY = top + 120f, durationMillis = 150)
        }
        composeRule.waitForIdle()
        val collapsedBounds = composeRule.onNodeWithText("Actions").getBoundsInRoot()
        assertTrue(
            "Expected Actions title to collapse on downward scroll in Zen mode",
            collapsedBounds.bottom < initialTitleBounds.bottom,
        )

        composeRule.onRoot().performTouchInput {
            swipeDown(startY = top + 180f, endY = bottom * 0.85f, durationMillis = 150)
        }
        composeRule.waitForIdle()
        val restoredBounds = composeRule.onNodeWithText("Actions").getBoundsInRoot()
        assertEquals(initialTitleBounds.bottom.value, restoredBounds.bottom.value, 1f)
    }

    @Test
    fun codeBrowserScreen_keepsTopBarVisibleOnShortOrEmptyFileAndCollapsesOnLongFile() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val powerViewModel =
            RepoCodePowerViewModel(
                repository = noopRepoProxy(),
                customScope = scope,
            )
        var selectedFile by mutableStateOf(
            CodeFile(
                repoFullName = "xihale/lithub",
                path = "short.kt",
                branch = "main",
                language = "Kotlin",
                lines = listOf("fun main() = Unit"),
            ),
        )

        try {
            composeRule.setContent {
                LitHubTheme(reducedMotion = true, zenMode = ZenModeConfig.Default) {
                    Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                        CodeBrowserScreen(
                            owner = "xihale",
                            repoName = "lithub",
                            branch = "main",
                            browserState =
                                RepoCodeBrowserState(
                                    currentPath = selectedFile.path,
                                    entries = persistentListOf(),
                                    selectedFile = selectedFile,
                                    isLoading = false,
                                    isRefreshing = false,
                                ),
                            onNavigateUp = {},
                            onNavigateToPath = {},
                            onOpenItem = {},
                            onRetry = {},
                            onRefresh = {},
                            onCopyFile = {},
                            onOpenInBrowser = {},
                            powerViewModel = powerViewModel,
                        )
                    }
                }
            }

            composeRule.waitForIdle()
            val initialBackBounds = composeRule.onNodeWithContentDescription("Back").getBoundsInRoot()
            assertTrue(initialBackBounds.bottom > 0.dp)

            // Short non-scrollable file must keep top bar visible
            composeRule.onRoot().performTouchInput {
                swipeUp(startY = bottom * 0.85f, endY = top + 120f, durationMillis = 150)
            }
            composeRule.waitForIdle()
            val shortFileBounds = composeRule.onNodeWithContentDescription("Back").getBoundsInRoot()
            assertEquals(initialBackBounds.bottom.value, shortFileBounds.bottom.value, 1f)

            // Empty file must keep top bar visible
            composeRule.runOnIdle {
                selectedFile =
                    CodeFile(
                        repoFullName = "xihale/lithub",
                        path = "empty.kt",
                        branch = "main",
                        language = "Kotlin",
                        lines = emptyList(),
                    )
            }
            composeRule.waitForIdle()
            composeRule.onRoot().performTouchInput {
                swipeUp(startY = bottom * 0.85f, endY = top + 120f, durationMillis = 150)
            }
            composeRule.waitForIdle()
            val emptyFileBounds = composeRule.onNodeWithContentDescription("Back").getBoundsInRoot()
            assertEquals(initialBackBounds.bottom.value, emptyFileBounds.bottom.value, 1f)

            // Long scrollable file collapses top bar on downward scroll and restores on upward scroll
            composeRule.runOnIdle {
                selectedFile =
                    CodeFile(
                        repoFullName = "xihale/lithub",
                        path = "long.kt",
                        branch = "main",
                        language = "Kotlin",
                        lines = List(120) { index -> "val line$index = $index" },
                    )
            }
            composeRule.waitForIdle()
            composeRule.onRoot().performTouchInput {
                swipeUp(startY = bottom * 0.85f, endY = top + 120f, durationMillis = 150)
            }
            composeRule.waitForIdle()
            val collapsedBounds = composeRule.onNodeWithContentDescription("Back").getBoundsInRoot()
            assertTrue(
                "Expected top bar to collapse on long file scroll",
                collapsedBounds.bottom < initialBackBounds.bottom,
            )

            composeRule.onRoot().performTouchInput {
                swipeDown(startY = top + 180f, endY = bottom * 0.85f, durationMillis = 150)
            }
            composeRule.waitForIdle()
            val restoredBounds = composeRule.onNodeWithContentDescription("Back").getBoundsInRoot()
            assertEquals(initialBackBounds.bottom.value, restoredBounds.bottom.value, 1f)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun repoDiscussionsSheet_collapsesTopBarOnScrollInZenModeAndRestoresOnScrollUpOrZenOff() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val discussions =
            List(30) { index ->
                DiscussionSummary(
                    id = "D_$index",
                    number = index + 1,
                    title = "Discussion topic #$index about Zen reading chrome",
                    authorLogin = "octocat",
                    categoryName = "General",
                    updatedAt = "2026-01-01T00:00:00Z",
                )
            }
        val viewModel =
            RepoDiscussionsViewModel(
                repository = fakeDiscussionsRepo(discussions),
                viewModelScope = scope,
            )
        var zenMode by mutableStateOf(ZenModeConfig.Default)

        try {
            composeRule.setContent {
                LitHubTheme(reducedMotion = true, zenMode = zenMode) {
                    Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                        RepoDiscussionsSheet(
                            owner = "xihale",
                            repo = "lithub",
                            onDismiss = {},
                            viewModel = viewModel,
                        )
                    }
                }
            }

            composeRule.waitForIdle()
            val initialTitleBounds = composeRule.onNodeWithText("Discussions").getBoundsInRoot()
            assertTrue(initialTitleBounds.bottom > 0.dp)

            composeRule.onRoot().performTouchInput {
                swipeUp(startY = bottom * 0.85f, endY = top + 120f, durationMillis = 150)
            }
            composeRule.waitForIdle()
            val collapsedBounds = composeRule.onNodeWithText("Discussions").getBoundsInRoot()
            assertTrue(
                "Expected Discussions header to collapse on downward scroll in Zen mode",
                collapsedBounds.bottom < initialTitleBounds.bottom,
            )

            composeRule.onRoot().performTouchInput {
                swipeDown(startY = top + 180f, endY = bottom * 0.85f, durationMillis = 150)
            }
            composeRule.waitForIdle()
            val restoredBounds = composeRule.onNodeWithText("Discussions").getBoundsInRoot()
            assertEquals(initialTitleBounds.bottom.value, restoredBounds.bottom.value, 1f)

            composeRule.runOnIdle { zenMode = ZenModeConfig.Off }
            composeRule.waitForIdle()
            composeRule.onRoot().performTouchInput {
                swipeUp(startY = bottom * 0.85f, endY = top + 120f, durationMillis = 150)
            }
            composeRule.waitForIdle()
            val zenOffBounds = composeRule.onNodeWithText("Discussions").getBoundsInRoot()
            assertEquals(initialTitleBounds.bottom.value, zenOffBounds.bottom.value, 1f)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun codeBrowserScreen_overflowMenu_exposesSecondaryActionsAndTogglesBlameState() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val powerViewModel = RepoCodePowerViewModel(repository = fakeCodeActionsRepo(), customScope = scope)
        val file =
            CodeFile(
                repoFullName = "xihale/lithub",
                path = "src/App.kt",
                branch = "main",
                language = "Kotlin",
                lines = listOf("package com.lithub", "fun main() = Unit"),
            )

        try {
            composeRule.setContent {
                LitHubTheme(reducedMotion = true, zenMode = ZenModeConfig.Default) {
                    Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                        CodeBrowserScreen(
                            owner = "xihale",
                            repoName = "lithub",
                            branch = "main",
                            browserState = RepoCodeBrowserState(currentPath = file.path, selectedFile = file),
                            canEditCode = true,
                            onNavigateUp = {},
                            onNavigateToPath = {},
                            onOpenItem = {},
                            onRetry = {},
                            onRefresh = {},
                            onCopyFile = {},
                            onOpenInBrowser = {},
                            powerViewModel = powerViewModel,
                        )
                    }
                }
            }

            composeRule.onNodeWithContentDescription("More options").performClick()
            composeRule.onNodeWithText("Show Git Blame").assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            assertTrue(powerViewModel.uiState.value.blame.isEnabled)

            composeRule.onNodeWithContentDescription("More options").performClick()
            composeRule.onNodeWithText("Hide Git Blame").assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            assertFalse(powerViewModel.uiState.value.blame.isEnabled)

            composeRule.onNodeWithContentDescription("More options").performClick()
            composeRule.onNodeWithText("Edit file").assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            assertTrue(powerViewModel.uiState.value.editSheet.isOpen)
            composeRule.runOnIdle { powerViewModel.dismissEditSheet() }

            composeRule.onNodeWithContentDescription("More options").performClick()
            composeRule.onNodeWithText("File history").assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            assertTrue(powerViewModel.uiState.value.isFileHistoryOpen)
            composeRule.runOnIdle { powerViewModel.closeFileHistory() }

            composeRule.onNodeWithContentDescription("More options").performClick()
            composeRule.onNodeWithText("Immersive reading").assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Show controls").assertIsDisplayed()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun codeBrowserScreen_overflowMenu_respectsEligibilityGuards() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val powerViewModel = RepoCodePowerViewModel(repository = fakeCodeActionsRepo(), customScope = scope)
        val binaryImage =
            CodeFile(
                repoFullName = "xihale/lithub",
                path = "assets/logo.png",
                branch = "main",
                language = "",
                lines = emptyList(),
            )

        try {
            composeRule.setContent {
                LitHubTheme(reducedMotion = true, zenMode = ZenModeConfig.Off) {
                    Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                        CodeBrowserScreen(
                            owner = "xihale",
                            repoName = "lithub",
                            branch = "main",
                            browserState =
                                RepoCodeBrowserState(
                                    currentPath = binaryImage.path,
                                    selectedFile = binaryImage,
                                ),
                            canEditCode = true,
                            onNavigateUp = {},
                            onNavigateToPath = {},
                            onOpenItem = {},
                            onRetry = {},
                            onRefresh = {},
                            onCopyFile = {},
                            onOpenInBrowser = {},
                            powerViewModel = powerViewModel,
                        )
                    }
                }
            }

            composeRule.onNodeWithContentDescription("More options").performClick()
            composeRule.onNodeWithText("Show Git Blame").assertDoesNotExist()
            composeRule.onNodeWithText("Hide Git Blame").assertDoesNotExist()
            composeRule.onNodeWithText("Edit file").assertDoesNotExist()
            composeRule.onNodeWithText("Immersive reading").assertDoesNotExist()
            composeRule.onNodeWithText("File history").assertIsDisplayed()
            composeRule.onNodeWithText("Jump to file / Search").assertIsDisplayed()
            composeRule.onNodeWithText("Copy file").assertIsDisplayed()
            composeRule.onNodeWithText("Delete file").assertIsDisplayed()
        } finally {
            scope.cancel()
        }
    }

    private fun fakeCodeActionsRepo(): LitHubRepository {
        val delegate = noopRepoProxy()
        return object : LitHubRepository by delegate {
            override suspend fun getRepoFileBlame(
                owner: String,
                repo: String,
                path: String,
                ref: String,
            ): Result<List<BlameRange>> = Result.success(emptyList())

            override suspend fun getRepoFileCommitsPaged(
                owner: String,
                repo: String,
                path: String,
                ref: String?,
                page: Int,
            ): Result<PagedResult<CommitSummary>> =
                Result.success(PagedResult(items = emptyList(), page = page, hasNextPage = false))
        }
    }

    private fun fakeDiscussionsRepo(discussions: List<DiscussionSummary>): LitHubRepository {
        val delegate = noopRepoProxy()
        return object : LitHubRepository by delegate {
            override suspend fun <T> withForceRefresh(block: suspend () -> T): T = block()

            override fun observeSavedReplies() = MutableStateFlow(emptyList<SavedReply>())

            override suspend fun getRepoDiscussionCategories(
                owner: String,
                repo: String,
            ): Result<List<DiscussionCategory>> =
                Result.success(listOf(DiscussionCategory(id = "DIC_1", name = "General", slug = "general")))

            override suspend fun getRepoDiscussions(
                owner: String,
                repo: String,
                categoryId: String?,
                pageSize: Int,
                after: String?,
            ): Result<CursorPagedResult<DiscussionSummary>> =
                Result.success(
                    CursorPagedResult(
                        items = discussions,
                        hasNextPage = false,
                        endCursor = null,
                    ),
                )
        }
    }

    private fun noopRepoProxy(): LitHubRepository =
        Proxy.newProxyInstance(
            LitHubRepository::class.java.classLoader,
            arrayOf(LitHubRepository::class.java),
        ) { _, method, _ ->
            when (method.returnType) {
                Boolean::class.javaPrimitiveType -> false
                Int::class.javaPrimitiveType -> 0
                Long::class.javaPrimitiveType -> 0L
                else -> null
            }
        } as LitHubRepository
}
