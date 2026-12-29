package com.lithub.android.feature.today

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
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.FollowingFeedPreferences
import com.lithub.android.core.model.RepoSummary
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TodayBulkClearDialogsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun pinnedReposSheet_clearAllRequiresConfirmation() {
        var clearCalls = 0
        val repo = sampleRepo()

        composeRule.setContent {
            LitHubTheme {
                PinnedReposSheetContent(
                    pinnedRepos = listOf(repo),
                    allRepos = listOf(repo),
                    onPinRepo = {},
                    onUnpinRepo = {},
                    onMoveUp = {},
                    onMoveDown = {},
                    onClearAll = { clearCalls++ },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Clear all").performClick()
        composeRule.waitForIdle()
        assertEquals(0, clearCalls)
        composeRule.onNodeWithText("Clear all pinned repositories?").assertIsDisplayed()

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Clear all pinned repositories?").assertDoesNotExist()
        assertEquals(0, clearCalls)

        composeRule.onNodeWithText("Clear all").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasText("Clear all") and hasAnyAncestor(isDialog())).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Clear all pinned repositories?").assertDoesNotExist()
        assertEquals(1, clearCalls)
    }

    @Test
    fun followingFeedFilterSheet_clearAllMutesRequiresConfirmation() {
        var clearCalls = 0
        val prefs = FollowingFeedPreferences(mutedOrgs = setOf("noisy-org"))

        composeRule.setContent {
            LitHubTheme {
                FollowingFeedFilterSheetContent(
                    preferences = prefs,
                    onToggleHideStarForkNoise = {},
                    onToggleCollapseRepeated = {},
                    onMuteOrg = {},
                    onUnmuteOrg = {},
                    onMuteRepo = {},
                    onUnmuteRepo = {},
                    onMuteActor = {},
                    onUnmuteActor = {},
                    onClearAllMutes = { clearCalls++ },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Clear all").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(0, clearCalls)
        composeRule.onNodeWithText("Clear all mutes?").assertIsDisplayed()

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Clear all mutes?").assertDoesNotExist()
        assertEquals(0, clearCalls)

        composeRule.onNodeWithText("Clear all").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasText("Clear all") and hasAnyAncestor(isDialog())).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Clear all mutes?").assertDoesNotExist()
        assertEquals(1, clearCalls)
    }

    @Test
    fun trackedMaintainedReposSheet_resetToAutoRequiresConfirmation() {
        var resetCalls = 0

        composeRule.setContent {
            LitHubTheme {
                TrackedMaintainedReposSheet(
                    watchedRepos = listOf("xihale/lithub"),
                    maintainedRepos = listOf(sampleRepo()),
                    isLoading = false,
                    error = null,
                    onLoadMaintainedRepos = {},
                    onToggleRepo = {},
                    onAddCustomRepo = { false },
                    onResetToAuto = { resetCalls++ },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Reset to Auto").performClick()
        composeRule.waitForIdle()
        assertEquals(0, resetCalls)
        composeRule.onNodeWithText("Reset watched repositories?").assertIsDisplayed()

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Reset watched repositories?").assertDoesNotExist()
        assertEquals(0, resetCalls)

        composeRule.onNodeWithText("Reset to Auto").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasText("Reset to Auto") and hasAnyAncestor(isDialog())).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Reset watched repositories?").assertDoesNotExist()
        assertEquals(1, resetCalls)
    }

    @Test
    fun followingFeedFilterSheet_preservesSelectedKindAndDraftAcrossStateRestoration() {
        val restorationTester = StateRestorationTester(composeRule)
        var mutedRepo: String? = null

        restorationTester.setContent {
            LitHubTheme {
                FollowingFeedFilterSheetContent(
                    preferences = FollowingFeedPreferences(),
                    onToggleHideStarForkNoise = {},
                    onToggleCollapseRepeated = {},
                    onMuteOrg = {},
                    onUnmuteOrg = {},
                    onMuteRepo = { mutedRepo = it },
                    onUnmuteRepo = {},
                    onMuteActor = {},
                    onUnmuteActor = {},
                    onClearAllMutes = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Repo").performScrollTo().performClick()
        composeRule.onNode(hasSetTextAction()).performScrollTo().performTextInput("xihale/lithub")
        composeRule.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("xihale/lithub").assertIsDisplayed()
        composeRule.onNodeWithText("Mute").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("xihale/lithub", mutedRepo)
    }

    @Test
    fun pinnedReposSheet_preservesSearchQueryAcrossStateRestoration() {
        val restorationTester = StateRestorationTester(composeRule)
        val repos = (1..6).map { sampleRepo(id = it.toString(), name = "repo-$it") }

        restorationTester.setContent {
            LitHubTheme {
                PinnedReposSheetContent(
                    pinnedRepos = emptyList(),
                    allRepos = repos,
                    onPinRepo = {},
                    onUnpinRepo = {},
                    onMoveUp = {},
                    onMoveDown = {},
                    onClearAll = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNode(hasSetTextAction()).performScrollTo().performTextInput("repo-4")
        composeRule.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("repo-4").assertIsDisplayed()
    }

    @Test
    fun trackedMaintainedReposSheet_preservesCustomInputAndSearchQueryAcrossStateRestoration() {
        val restorationTester = StateRestorationTester(composeRule)
        val repos = (1..7).map { sampleRepo(id = it.toString(), name = "maintained-$it") }

        restorationTester.setContent {
            LitHubTheme {
                TrackedMaintainedReposSheet(
                    watchedRepos = emptyList(),
                    maintainedRepos = repos,
                    isLoading = false,
                    error = null,
                    onLoadMaintainedRepos = {},
                    onToggleRepo = {},
                    onAddCustomRepo = { false },
                    onResetToAuto = {},
                    onDismiss = {},
                )
            }
        }

        val fields = composeRule.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("android/compose")
        fields[1].performScrollTo().performTextInput("maintained-3")
        composeRule.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("android/compose").assertIsDisplayed()
        composeRule.onNodeWithText("maintained-3").assertIsDisplayed()
    }

    private fun sampleRepo(
        id: String = "1",
        name: String = "lithub",
    ): RepoSummary =
        RepoSummary(
            id = id,
            owner = "xihale",
            name = name,
            description = "LitHub Android client",
            primaryLanguage = "Kotlin",
            languageColorHex = 0xFFA97BFF,
            starsCount = 42,
            forksCount = 5,
            openIssuesCount = 2,
            openPrsCount = 1,
            defaultBranch = "main",
            readmePreview = "# LitHub",
        )
}
