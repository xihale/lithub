package com.lithub.android.feature.repo

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.WorkflowDispatchInput
import com.lithub.android.core.model.WorkflowDispatchInputType
import com.lithub.android.core.model.WorkflowSummary
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp")
class RepoDraftStateRestorationTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun dispatchWorkflowSheet_preservesSelectionBranchAndInputsAcrossStateRestoration() {
        val restorationTester = StateRestorationTester(composeRule)
        var dispatchedWorkflowId: Long? = null
        var dispatchedRef: String? = null
        var dispatchedInputs: Map<String, String>? = null
        val state = sampleDispatchState()

        restorationTester.setContent {
            LitHubTheme {
                RepoActionsScreen(
                    repoFullName = "xihale/lithub",
                    defaultBranch = "main",
                    activeBranch = "main",
                    canManageActions = true,
                    state = state,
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
                    onDispatchWorkflow = { id, ref, inputs ->
                        dispatchedWorkflowId = id
                        dispatchedRef = ref
                        dispatchedInputs = inputs
                    },
                    onNavigateUp = {},
                )
            }
        }

        composeRule.onNodeWithText("Release").performScrollTo().performClick()
        composeRule.onNodeWithText("main").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("release/v2").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).performScrollTo().performTextInput("prod")
        composeRule.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("prod").assertIsDisplayed()
        composeRule
            .onAllNodes(hasText("Run workflow"))[1]
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        assertEquals(20L, dispatchedWorkflowId)
        assertEquals("release/v2", dispatchedRef)
        assertEquals(mapOf("environment" to "prod"), dispatchedInputs)
    }

    @Test
    fun starListsSheet_preservesCreateFormDraftAcrossStateRestoration() {
        val restorationTester = StateRestorationTester(composeRule)
        var createdName: String? = null
        var createdDesc: String? = null
        var createdPrivate: Boolean? = null

        restorationTester.setContent {
            LitHubTheme {
                StarListsSheet(
                    repoFullName = "xihale/lithub",
                    state = RepoStarListsSheetState(),
                    onToggleList = {},
                    onCreateList = { name, desc, isPrivate ->
                        createdName = name
                        createdDesc = desc
                        createdPrivate = isPrivate
                    },
                    onSave = {},
                    onUnstar = {},
                    onRetry = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("New list").performClick()
        composeRule.waitForIdle()
        val fields = composeRule.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("Android tools")
        fields[1].performTextInput("Daily drivers")
        composeRule.onNodeWithText("Private list").performClick()
        composeRule.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Android tools").assertIsDisplayed()
        composeRule.onNodeWithText("Daily drivers").assertIsDisplayed()
        composeRule.onNodeWithText("Create list").performClick()
        composeRule.waitForIdle()

        assertEquals("Android tools", createdName)
        assertEquals("Daily drivers", createdDesc)
        assertEquals(true, createdPrivate)
    }

    @Test
    fun branchTagSwitcherSheet_preservesNewBranchDraftAndGuardsDismissal() {
        val restorationTester = StateRestorationTester(composeRule)
        var dismissCount = 0

        restorationTester.setContent {
            LitHubTheme {
                BranchTagSwitcherSheet(
                    state = sampleBranchSheetState(),
                    activeBranch = "main",
                    defaultBranch = "main",
                    canManageBranches = true,
                    onSelectTab = {},
                    onSelectRef = {},
                    onRetry = {},
                    onDismiss = { dismissCount++ },
                )
            }
        }

        composeRule.onNodeWithText("New branch").performClick()
        composeRule.waitForIdle()
        composeRule
            .onNode(hasSetTextAction() and hasText("New branch name"))
            .performTextInput("feat/saveable")
        composeRule.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("feat/saveable").assertIsDisplayed()

        composeRule.onNodeWithText("Switch branch or tag").performTouchInput {
            swipeDown(startY = top, endY = top + 600f, durationMillis = 200)
        }
        composeRule.waitForIdle()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()

        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.waitForIdle()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("feat/saveable").assertIsDisplayed()

        composeRule.onNodeWithText("Switch branch or tag").performTouchInput {
            swipeDown(startY = top, endY = top + 600f, durationMillis = 200)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Discard").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissCount)
    }

    @Test
    fun branchTagSwitcherSheet_blocksDismissalWhileMutatingOrDeletingBranch() {
        var dismissCount = 0

        composeRule.setContent {
            LitHubTheme {
                BranchTagSwitcherSheet(
                    state = sampleBranchSheetState(isMutatingBranch = true, deletingBranchName = "feat/old"),
                    activeBranch = "main",
                    defaultBranch = "main",
                    canManageBranches = true,
                    onSelectTab = {},
                    onSelectRef = {},
                    onRetry = {},
                    onDismiss = { dismissCount++ },
                )
            }
        }

        composeRule.onNodeWithText("Switch branch or tag").performTouchInput {
            swipeDown(startY = top, endY = top + 600f, durationMillis = 200)
        }
        composeRule.waitForIdle()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("Switch branch or tag").assertIsDisplayed()
    }

    @Test
    fun repoLabelFilterPicker_preservesCustomInputAcrossStateRestoration() {
        val restorationTester = StateRestorationTester(composeRule)
        var appliedLabel: String? = null

        restorationTester.setContent {
            LitHubTheme {
                RepoListFilterBar(
                    searchQueryFlow = MutableStateFlow(""),
                    searchPlaceholder = "Search issues",
                    labelFilter = null,
                    authorFilter = null,
                    sortOption = RepoIssueSort.entries.first(),
                    availableLabels = persistentListOf(RepoLabel(name = "bug", colorHex = "D73A4A")),
                    isLoadingLabels = false,
                    hasActiveFilters = false,
                    onSearchQueryChange = {},
                    onSearchSubmit = {},
                    onLabelFilterChange = { appliedLabel = it },
                    onAuthorFilterChange = {},
                    onSortOptionChange = {},
                    onClearFilters = {},
                )
            }
        }

        composeRule.onNodeWithText("Label").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).performTextInput("triage")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("triage").assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("triage").assertIsDisplayed()
        composeRule.onNodeWithText("Apply").performClick()
        composeRule.waitForIdle()
        assertEquals("triage", appliedLabel)
    }

    @Test
    fun repoAuthorFilterDialog_preservesAuthorInputAcrossStateRestoration() {
        val restorationTester = StateRestorationTester(composeRule)
        var appliedAuthor: String? = null

        restorationTester.setContent {
            LitHubTheme {
                RepoListFilterBar(
                    searchQueryFlow = MutableStateFlow(""),
                    searchPlaceholder = "Search issues",
                    labelFilter = null,
                    authorFilter = null,
                    sortOption = RepoIssueSort.entries.first(),
                    availableLabels = persistentListOf(RepoLabel(name = "bug", colorHex = "D73A4A")),
                    isLoadingLabels = false,
                    hasActiveFilters = false,
                    onSearchQueryChange = {},
                    onSearchSubmit = {},
                    onLabelFilterChange = {},
                    onAuthorFilterChange = { appliedAuthor = it },
                    onSortOptionChange = {},
                    onClearFilters = {},
                )
            }
        }

        composeRule.onNodeWithText("Author").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).performTextInput("octocat")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("octocat").assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("octocat").assertIsDisplayed()
        composeRule.onNodeWithText("Apply").performClick()
        composeRule.waitForIdle()
        assertEquals("octocat", appliedAuthor)
    }

    private fun sampleDispatchState(): RepoActionsSheetState =
        RepoActionsSheetState(
            isDispatchSheetOpen = true,
            workflows =
                persistentListOf(
                    WorkflowSummary(id = 10L, name = "CI", path = ".github/workflows/ci.yml", state = "active"),
                    WorkflowSummary(
                        id = 20L,
                        name = "Release",
                        path = ".github/workflows/release.yml",
                        state = "active",
                    ),
                ),
            dispatchBranches =
                persistentListOf(
                    RepoBranchItem(name = "main", sha = "1111111", isProtected = true),
                    RepoBranchItem(name = "release/v2", sha = "2222222", isProtected = false),
                ),
            dispatchInputsState =
                DispatchWorkflowInputsState(
                    workflowPath = ".github/workflows/release.yml",
                    ref = "release/v2",
                    hasWorkflowDispatchTrigger = true,
                    inputs =
                        persistentListOf(
                            WorkflowDispatchInput(
                                key = "environment",
                                description = "Target environment",
                                type = WorkflowDispatchInputType.STRING,
                            ),
                        ),
                ),
        )

    private fun sampleBranchSheetState(
        isMutatingBranch: Boolean = false,
        deletingBranchName: String? = null,
    ): RepoBranchSheetState =
        RepoBranchSheetState(
            branches = persistentListOf(RepoBranchItem(name = "main", sha = "1111111", isProtected = true)),
            isMutatingBranch = isMutatingBranch,
            deletingBranchName = deletingBranchName,
        )
}
