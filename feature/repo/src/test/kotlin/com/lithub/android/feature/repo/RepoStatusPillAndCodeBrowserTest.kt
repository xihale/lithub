package com.lithub.android.feature.repo

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.RepoContentItem
import com.lithub.android.core.model.ZenModeConfig
import kotlinx.collections.immutable.persistentListOf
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
class RepoStatusPillAndCodeBrowserTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun repoWorkItemListScaffold_contentWithError_rendersStatusPillAndPreservesItems() {
        var retryClicks = 0

        composeRule.setContent {
            LitHubTheme {
                RepoWorkItemListScaffold(
                    title = "Issues",
                    subtitle = "xihale/lithub",
                    filterState = "open",
                    searchQueryFlow = MutableStateFlow(""),
                    searchPlaceholder = "Search issues",
                    labelFilter = null,
                    authorFilter = null,
                    sortOption = RepoIssueSort.UPDATED,
                    availableLabels = persistentListOf(),
                    isLoadingLabels = false,
                    hasActiveFilters = false,
                    items = persistentListOf("Fix status pill"),
                    isLoading = false,
                    isRefreshing = false,
                    errorMessage = GitHubError.CustomMessage("Issues refresh failed"),
                    hasMore = false,
                    isLoadingMore = false,
                    loadMoreError = null,
                    isComposerOpen = false,
                    onSelectFilter = {},
                    onSearchQueryChange = {},
                    onSearchSubmit = {},
                    onLabelFilterChange = {},
                    onAuthorFilterChange = {},
                    onSortOptionChange = {},
                    onClearFilters = {},
                    onRetry = { retryClicks++ },
                    onRefresh = {},
                    onLoadMore = {},
                    onDismiss = {},
                    itemKey = { it },
                    itemContentType = { "issue" },
                    primaryAction = {},
                    emptyContent = {},
                    composerContent = {},
                    itemContent = { item -> Text(item) },
                )
            }
        }

        composeRule.onNodeWithText("Fix status pill").assertIsDisplayed()
        composeRule.onNodeWithText("Issues refresh failed").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").assertIsDisplayed().performClick()
        assertEquals(1, retryClicks)
    }

    @Test
    fun codeBrowserScreen_fileView_preservesFileUnderStatusPill_andKeepsBreadcrumbAndBranchInteractive() {
        var retryClicks = 0
        var branchClicks = 0
        val navigatedPaths = mutableListOf<String>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val powerViewModel =
            RepoCodePowerViewModel(
                repository = noopRepoProxy(),
                customScope = scope,
            )

        val browserState =
            RepoCodeBrowserState(
                currentPath = "src/main/App.kt",
                entries = persistentListOf(),
                selectedFile =
                    CodeFile(
                        repoFullName = "xihale/lithub",
                        branch = "release/v1",
                        path = "src/main/App.kt",
                        language = "kotlin",
                        lines = listOf("package com.lithub", "fun main() = Unit"),
                    ),
                isLoading = false,
                isRefreshing = false,
                errorMessage = GitHubError.CustomMessage("Could not refresh file"),
            )

        try {
            composeRule.setContent {
                LitHubTheme {
                    CodeBrowserScreen(
                        owner = "xihale",
                        repoName = "lithub",
                        branch = "release/v1",
                        browserState = browserState,
                        onNavigateUp = {},
                        onNavigateToPath = { navigatedPaths += it },
                        onOpenItem = {},
                        onOpenBranchSwitcher = { branchClicks++ },
                        onRetry = { retryClicks++ },
                        onRefresh = {},
                        onCopyFile = {},
                        onOpenInBrowser = {},
                        powerViewModel = powerViewModel,
                    )
                }
            }

            composeRule.onNodeWithText("Could not refresh file").assertIsDisplayed()
            composeRule.onNodeWithText("Retry").assertIsDisplayed().performClick()
            assertEquals(1, retryClicks)

            // Breadcrumb bar remains visible and interactive while viewing a file
            composeRule.onNodeWithText("src").assertIsDisplayed().performClick()
            assertEquals(listOf("src"), navigatedPaths)

            // Branch switcher remains visible and interactive while viewing a file
            composeRule.onNodeWithText("release/v1").assertIsDisplayed().performClick()
            assertEquals(1, branchClicks)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun codeBrowserScreen_directoryView_preservesEntriesUnderStatusPillOnError() {
        var retryClicks = 0
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val powerViewModel =
            RepoCodePowerViewModel(
                repository = noopRepoProxy(),
                customScope = scope,
            )

        val browserState =
            RepoCodeBrowserState(
                currentPath = "src",
                entries =
                    persistentListOf(
                        RepoContentItem(
                            name = "Main.kt",
                            path = "src/Main.kt",
                            type = "file",
                            size = 128L,
                        ),
                    ),
                selectedFile = null,
                isLoading = false,
                isRefreshing = false,
                errorMessage = GitHubError.CustomMessage("Directory refresh failed"),
            )

        try {
            composeRule.setContent {
                LitHubTheme {
                    CodeBrowserScreen(
                        owner = "xihale",
                        repoName = "lithub",
                        branch = "main",
                        browserState = browserState,
                        onNavigateUp = {},
                        onNavigateToPath = {},
                        onOpenItem = {},
                        onOpenBranchSwitcher = {},
                        onRetry = { retryClicks++ },
                        onRefresh = {},
                        onCopyFile = {},
                        onOpenInBrowser = {},
                        powerViewModel = powerViewModel,
                    )
                }
            }

            composeRule.onNodeWithText("Main.kt").assertIsDisplayed()
            composeRule.onNodeWithText("Directory refresh failed").assertIsDisplayed()
            composeRule.onNodeWithText("Retry").assertIsDisplayed().performClick()
            assertEquals(1, retryClicks)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun formatDiscussionBannerMessage_preservesScopeErrorHint() {
        var scopeMessage = ""
        var plainMessage = ""

        composeRule.setContent {
            LitHubTheme {
                scopeMessage =
                    formatDiscussionBannerMessage(
                        error = GitHubError.CustomMessage("Request forbidden"),
                        isScopeError = true,
                    )
                plainMessage =
                    formatDiscussionBannerMessage(
                        error = GitHubError.CustomMessage("Network unavailable"),
                        isScopeError = false,
                    )
            }
        }

        assertTrue(scopeMessage.contains("Missing permission"))
        assertTrue(scopeMessage.contains("Request forbidden"))
        assertEquals("Network unavailable", plainMessage)
    }

    @Test
    fun codeBrowserScreen_selectedFileTopBar_rendersTrailingMetaAndSwitchableBranch() {
        var branchClicks = 0
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val browserState =
            RepoCodeBrowserState(
                currentPath = "src/main/App.kt",
                selectedFile =
                    CodeFile(
                        repoFullName = "xihale/lithub",
                        branch = "main",
                        path = "src/main/App.kt",
                        language = "kotlin",
                        lines = listOf("package com.lithub", "fun main() = Unit"),
                    ),
            )

        try {
            setCodeBrowserContent(
                browserState = browserState,
                branch = "release/v2",
                onOpenBranchSwitcher = { branchClicks++ },
                scope = scope,
            )

            composeRule.onAllNodesWithText("App.kt").onFirst().assertIsDisplayed()
            composeRule.onNodeWithText("release/v2").assertIsDisplayed().performClick()
            composeRule.onNodeWithText("· 2 lines").assertIsDisplayed()
            assertEquals(1, branchClicks)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun codeBrowserScreen_selectedFileTopBar_disablesBranchSwitchAndShowsCombinedFallback() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val browserState =
            RepoCodeBrowserState(
                currentPath = "src/main/App.kt",
                selectedFile =
                    CodeFile(
                        repoFullName = "xihale/lithub",
                        branch = "main",
                        path = "src/main/App.kt",
                        language = "kotlin",
                        lines = listOf("package com.lithub", "fun main() = Unit"),
                    ),
            )

        try {
            setCodeBrowserContent(
                browserState = browserState,
                branch = "release/v2",
                onOpenBranchSwitcher = null,
                scope = scope,
            )

            composeRule.onAllNodesWithText("App.kt").onFirst().assertIsDisplayed()
            composeRule.onNodeWithText("release/v2 · 2 lines").assertIsDisplayed().assertHasNoClickAction()
            composeRule.onNodeWithContentDescription("Switch branch or tag").assertDoesNotExist()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun codeBrowserScreen_initialFilePathTopBar_rendersLoadingFileAndBlankBranchFallback() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val browserState = RepoCodeBrowserState(isLoading = true)

        try {
            setCodeBrowserContent(
                browserState = browserState,
                branch = "",
                initialFilePath = "src/main/Loader.kt",
                onOpenBranchSwitcher = {},
                scope = scope,
            )

            composeRule.onAllNodesWithText("Loader.kt").onFirst().assertIsDisplayed()
            composeRule.onNodeWithText("src/main/Loader.kt").assertIsDisplayed().assertHasNoClickAction()
            composeRule.onNodeWithContentDescription("Switch branch or tag").assertDoesNotExist()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun codeBrowserScreen_directoryTopBar_fallsBackToRepoNameAndDisablesBranchSwitch() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val browserState = RepoCodeBrowserState(currentPath = "")

        try {
            setCodeBrowserContent(
                browserState = browserState,
                branch = "release/v2",
                onOpenBranchSwitcher = null,
                scope = scope,
            )

            composeRule.onNodeWithText("lithub").assertIsDisplayed()
            composeRule.onNodeWithText("release/v2").assertIsDisplayed().assertHasNoClickAction()
            composeRule.onNodeWithContentDescription("Switch branch or tag").assertDoesNotExist()
        } finally {
            scope.cancel()
        }
    }

    private fun setCodeBrowserContent(
        browserState: RepoCodeBrowserState,
        branch: String = "main",
        initialFilePath: String? = null,
        onOpenBranchSwitcher: (() -> Unit)? = null,
        scope: CoroutineScope,
    ) {
        val powerViewModel =
            RepoCodePowerViewModel(
                repository = noopRepoProxy(),
                customScope = scope,
            )
        composeRule.setContent {
            LitHubTheme(zenMode = ZenModeConfig.Off) {
                CodeBrowserScreen(
                    owner = "xihale",
                    repoName = "lithub",
                    branch = branch,
                    browserState = browserState,
                    onNavigateUp = {},
                    onNavigateToPath = {},
                    onOpenItem = {},
                    onOpenBranchSwitcher = onOpenBranchSwitcher,
                    onRetry = {},
                    onRefresh = {},
                    onCopyFile = {},
                    onOpenInBrowser = {},
                    initialFilePath = initialFilePath,
                    powerViewModel = powerViewModel,
                )
            }
        }
    }

    private fun noopRepoProxy(): LitHubRepository =
        Proxy.newProxyInstance(
            LitHubRepository::class.java.classLoader,
            arrayOf(LitHubRepository::class.java),
        ) { _, method, _ ->
            throw UnsupportedOperationException("Unexpected repository call: ${method.name}")
        } as LitHubRepository
}
