package com.lithub.android.feature.repo

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.CursorPagedResult
import com.lithub.android.core.model.DiscussionCategory
import com.lithub.android.core.model.DiscussionSummary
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
        setCompareScreenContent(
            comparison = sampleRepoComparison(),
            selectedTab = { selectedTab },
            zenMode = { zenMode },
            onSelectTab = { selectedTab = it },
        )

        composeRule.waitForIdle()
        val initialTitleBounds = composeRule.onNodeWithContentDescription("Back").getBoundsInRoot()
        assertTrue(initialTitleBounds.bottom > 0.dp)

        swipeUpToCollapse()
        val collapsedBounds = composeRule.onNodeWithContentDescription("Back").getBoundsInRoot()
        assertTrue(
            "Expected Compare top bar to move up on downward scroll in Zen mode, " +
                "was $collapsedBounds vs $initialTitleBounds",
            collapsedBounds.bottom < initialTitleBounds.bottom,
        )

        // Switching tab restores top chrome
        composeRule.runOnIdle { selectedTab = 1 }
        composeRule.waitForIdle()
        assertEquals(
            initialTitleBounds.bottom.value,
            composeRule
                .onNodeWithContentDescription("Back")
                .getBoundsInRoot()
                .bottom.value,
            1f,
        )

        // Turning off Zen mode keeps header fixed on downward scroll
        composeRule.runOnIdle {
            selectedTab = 0
            zenMode = ZenModeConfig.Off
        }
        composeRule.waitForIdle()
        swipeUpToCollapse()
        assertEquals(
            initialTitleBounds.bottom.value,
            composeRule
                .onNodeWithContentDescription("Back")
                .getBoundsInRoot()
                .bottom.value,
            1f,
        )
    }

    @Test
    fun repoActionsScreen_collapsesTopBarOnScrollInZenModeAndRestoresOnScrollUp() {
        val runs = sampleWorkflowRuns()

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

        swipeUpToCollapse()
        val collapsedBounds = composeRule.onNodeWithText("Actions").getBoundsInRoot()
        assertTrue(
            "Expected Actions title to collapse on downward scroll in Zen mode",
            collapsedBounds.bottom < initialTitleBounds.bottom,
        )

        swipeDownToRestore()
        assertEquals(
            initialTitleBounds.bottom.value,
            composeRule
                .onNodeWithText("Actions")
                .getBoundsInRoot()
                .bottom.value,
            1f,
        )
    }

    @Test
    fun codeBrowserScreen_keepsTopBarVisibleOnShortOrEmptyFileAndCollapsesOnLongFile() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val powerViewModel = RepoCodePowerViewModel(repository = noopRepoProxy(), customScope = scope)
        var selectedFile by mutableStateOf(sampleCodeFile("short.kt", listOf("fun main() = Unit")))

        try {
            setCodeBrowserContent(selectedFile = { selectedFile }, powerViewModel = powerViewModel)

            composeRule.waitForIdle()
            val initialBackBounds = composeRule.onNodeWithContentDescription("Back").getBoundsInRoot()
            assertTrue(initialBackBounds.bottom > 0.dp)

            // Short non-scrollable file must keep top bar visible
            swipeUpToCollapse()
            assertEquals(
                initialBackBounds.bottom.value,
                composeRule
                    .onNodeWithContentDescription("Back")
                    .getBoundsInRoot()
                    .bottom.value,
                1f,
            )

            // Empty file must keep top bar visible
            composeRule.runOnIdle { selectedFile = sampleCodeFile("empty.kt", emptyList()) }
            composeRule.waitForIdle()
            swipeUpToCollapse()
            assertEquals(
                initialBackBounds.bottom.value,
                composeRule
                    .onNodeWithContentDescription("Back")
                    .getBoundsInRoot()
                    .bottom.value,
                1f,
            )

            // Long scrollable file collapses top bar on downward scroll and restores on upward scroll
            composeRule.runOnIdle {
                selectedFile = sampleCodeFile("long.kt", List(120) { index -> "val line$index = $index" })
            }
            composeRule.waitForIdle()
            swipeUpToCollapse()
            val collapsedBounds = composeRule.onNodeWithContentDescription("Back").getBoundsInRoot()
            assertTrue(
                "Expected top bar to collapse on long file scroll",
                collapsedBounds.bottom < initialBackBounds.bottom,
            )

            swipeDownToRestore()
            assertEquals(
                initialBackBounds.bottom.value,
                composeRule
                    .onNodeWithContentDescription("Back")
                    .getBoundsInRoot()
                    .bottom.value,
                1f,
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun repoDiscussionsSheet_collapsesTopBarOnScrollInZenModeAndRestoresOnScrollUpOrZenOff() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val viewModel =
            RepoDiscussionsViewModel(
                repository = fakeDiscussionsRepo(sampleDiscussions()),
                viewModelScope = scope,
            )
        var zenMode by mutableStateOf(ZenModeConfig.Default)

        try {
            composeRule.setContent {
                LitHubTheme(reducedMotion = true, zenMode = zenMode) {
                    Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                        RepoDiscussionsSheet(owner = "xihale", repo = "lithub", onDismiss = {}, viewModel = viewModel)
                    }
                }
            }

            composeRule.waitForIdle()
            val initialTitleBounds = composeRule.onNodeWithText("Discussions").getBoundsInRoot()
            assertTrue(initialTitleBounds.bottom > 0.dp)

            swipeUpToCollapse()
            val collapsedBounds = composeRule.onNodeWithText("Discussions").getBoundsInRoot()
            assertTrue(
                "Expected Discussions header to collapse on downward scroll in Zen mode",
                collapsedBounds.bottom < initialTitleBounds.bottom,
            )

            swipeDownToRestore()
            assertEquals(
                initialTitleBounds.bottom.value,
                composeRule
                    .onNodeWithText("Discussions")
                    .getBoundsInRoot()
                    .bottom.value,
                1f,
            )

            composeRule.runOnIdle { zenMode = ZenModeConfig.Off }
            composeRule.waitForIdle()
            swipeUpToCollapse()
            assertEquals(
                initialTitleBounds.bottom.value,
                composeRule
                    .onNodeWithText("Discussions")
                    .getBoundsInRoot()
                    .bottom.value,
                1f,
            )
        } finally {
            scope.cancel()
        }
    }

    private fun setCompareScreenContent(
        comparison: RepoComparison,
        selectedTab: () -> Int,
        zenMode: () -> ZenModeConfig,
        onSelectTab: (Int) -> Unit,
    ) {
        composeRule.setContent {
            LitHubTheme(reducedMotion = true, zenMode = zenMode()) {
                Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                    RepoCompareScreen(
                        owner = "xihale",
                        repoName = "lithub",
                        defaultBranch = "main",
                        state =
                            RepoCompareSheetState(
                                baseRef = "main",
                                headRef = "feature/zen",
                                selectedTab = selectedTab(),
                                comparison = comparison,
                                branches = persistentListOf(),
                                tags = persistentListOf(),
                            ),
                        onSelectBase = {},
                        onSelectHead = {},
                        onSwapRefs = {},
                        onSelectTab = onSelectTab,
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
    }

    private fun setCodeBrowserContent(
        selectedFile: () -> CodeFile,
        powerViewModel: RepoCodePowerViewModel,
    ) {
        composeRule.setContent {
            val file = selectedFile()
            LitHubTheme(reducedMotion = true, zenMode = ZenModeConfig.Default) {
                Box(modifier = Modifier.width(360.dp).height(640.dp)) {
                    CodeBrowserScreen(
                        owner = "xihale",
                        repoName = "lithub",
                        branch = "main",
                        browserState =
                            RepoCodeBrowserState(
                                currentPath = file.path,
                                entries = persistentListOf(),
                                selectedFile = file,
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
    }

    private fun swipeUpToCollapse() {
        composeRule.onRoot().performTouchInput {
            swipeUp(startY = bottom * 0.85f, endY = top + 120f, durationMillis = 150)
        }
        composeRule.waitForIdle()
    }

    private fun swipeDownToRestore() {
        composeRule.onRoot().performTouchInput {
            swipeDown(startY = top + 180f, endY = bottom * 0.85f, durationMillis = 150)
        }
        composeRule.waitForIdle()
    }

    private fun sampleRepoComparison(): RepoComparison {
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
        return RepoComparison(
            baseRef = "main",
            headRef = "feature/zen",
            status = "ahead",
            aheadBy = commits.size,
            behindBy = 0,
            totalCommits = commits.size,
            commits = commits,
            files = emptyList(),
        )
    }

    private fun sampleWorkflowRuns() =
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

    private fun sampleCodeFile(
        path: String,
        lines: List<String>,
    ) = CodeFile(
        repoFullName = "xihale/lithub",
        path = path,
        branch = "main",
        language = "Kotlin",
        lines = lines,
    )

    private fun sampleDiscussions() =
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
