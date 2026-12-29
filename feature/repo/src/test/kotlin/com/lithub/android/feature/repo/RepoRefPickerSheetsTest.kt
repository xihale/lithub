package com.lithub.android.feature.repo

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.RepoBranchItem
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp")
class RepoRefPickerSheetsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun branchTagSwitcherSheet_filtersBranchesAndTagsKeepsCountsAndClearsFilter() {
        val selectedRefs = mutableListOf<String>()
        var sheetState by mutableStateOf(
            RepoBranchSheetState(
                selectedTab = 0,
                branches =
                    persistentListOf(
                        RepoBranchItem(name = "main", sha = "abc1234", isProtected = true),
                        RepoBranchItem(name = "release/2.0", sha = "def5678", isProtected = false),
                        RepoBranchItem(name = "feat/search", sha = "1234567", isProtected = false),
                    ),
                tags =
                    persistentListOf(
                        RepoBranchItem(name = "v1.0.0", sha = "aaa1111"),
                        RepoBranchItem(name = "v2.0.0-rc1", sha = "bbb2222"),
                    ),
            ),
        )

        composeRule.setContent {
            LitHubTheme {
                BranchTagSwitcherSheet(
                    state = sheetState,
                    activeBranch = "main",
                    defaultBranch = "main",
                    onSelectTab = { tab -> sheetState = sheetState.copy(selectedTab = tab) },
                    onSelectRef = { selectedRefs += it },
                    onRetry = {},
                    onDismiss = {},
                )
            }
        }

        // Filter branches case-insensitively while keeping total tab counts accurate
        composeRule.onNode(hasSetTextAction()).performTextInput("RELEASE")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Branches (3)").assertIsDisplayed()
        composeRule.onNodeWithText("Tags (2)").assertIsDisplayed()
        composeRule.onNodeWithText("release/2.0").assertIsDisplayed()
        composeRule.onNodeWithText("main").assertDoesNotExist()

        // No-match empty state and clear-filter action
        composeRule.onNode(hasSetTextAction()).performTextInput("-nope")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No matching branches").assertIsDisplayed()
        composeRule.onNodeWithText("Clear filter").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("main").assertIsDisplayed()

        // Switch to Tags tab and filter tags
        composeRule.onNodeWithText("Tags (2)").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).performTextInput("rc1")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("v2.0.0-rc1").assertIsDisplayed()
        composeRule.onNodeWithText("v1.0.0").assertDoesNotExist()

        composeRule.onNodeWithText("v2.0.0-rc1").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("v2.0.0-rc1"), selectedRefs)
    }

    @Test
    fun branchTagSwitcherSheet_mutatingBranchLocksSwipeDismissAndDisablesSearch() {
        var dismissCount = 0
        val sheetState =
            RepoBranchSheetState(
                selectedTab = 0,
                branches =
                    persistentListOf(
                        RepoBranchItem(name = "main", sha = "abc1234", isProtected = true),
                        RepoBranchItem(name = "feat/lock", sha = "def5678", isProtected = false),
                    ),
                isMutatingBranch = true,
            )

        composeRule.setContent {
            LitHubTheme {
                BranchTagSwitcherSheet(
                    state = sheetState,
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

        composeRule.onNodeWithText("Filter branches…").assertIsDisplayed()
        composeRule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        composeRule.onNodeWithText("main").performTouchInput {
            swipeDown(startY = top, endY = bottom + 400f, durationMillis = 200)
        }
        composeRule.waitForIdle()

        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("Switch branch or tag").assertIsDisplayed()
    }

    @Test
    fun compareRefPickerSheet_filtersBranchesAndTagsKeepsCountsAndClearsFilter() {
        val selectedRefs = mutableListOf<String>()
        val compareState =
            RepoCompareSheetState(
                baseRef = "main",
                headRef = "feat/ui",
                branches =
                    persistentListOf(
                        RepoBranchItem(name = "main", sha = "abc1234"),
                        RepoBranchItem(name = "feat/ui", sha = "def5678"),
                        RepoBranchItem(name = "fix/login", sha = "1112222"),
                    ),
                tags =
                    persistentListOf(
                        RepoBranchItem(name = "v1.0.0", sha = "aaa1111"),
                        RepoBranchItem(name = "v2.1.0", sha = "bbb2222"),
                    ),
            )

        composeRule.setContent {
            LitHubTheme {
                CompareRefPickerSheet(
                    isBase = false,
                    defaultBranch = "main",
                    state = compareState,
                    onRetryRefs = {},
                    onDismiss = {},
                    onSelectRef = { selectedRefs += it },
                )
            }
        }

        composeRule.onNode(hasSetTextAction()).performTextInput("LOGIN")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Branches (3)").assertIsDisplayed()
        composeRule.onNodeWithText("Tags (2)").assertIsDisplayed()
        composeRule.onNodeWithText("fix/login").assertIsDisplayed()
        composeRule.onNodeWithText("main").assertDoesNotExist()

        // No-match empty state and clear-filter action
        composeRule.onNode(hasSetTextAction()).performTextInput("-missing")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No matching branches").assertIsDisplayed()
        composeRule.onNodeWithText("Clear filter").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("feat/ui").assertIsDisplayed()

        // Switch to Tags tab, filter, and select
        composeRule.onNodeWithText("Tags (2)").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).performTextInput("2.1")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("v2.1.0").assertIsDisplayed()
        composeRule.onNodeWithText("v1.0.0").assertDoesNotExist()
        composeRule.onNodeWithText("v2.1.0").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("v2.1.0"), selectedRefs)
    }
}
