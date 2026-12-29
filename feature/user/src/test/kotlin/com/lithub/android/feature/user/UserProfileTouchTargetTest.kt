package com.lithub.android.feature.user

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsToggleable
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class UserProfileTouchTargetTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun followActionButton_isAtLeast48dpAndInvokesClick() {
        var clicks = 0

        composeRule.setContent {
            LitHubTheme {
                FollowActionButton(
                    isFollowing = false,
                    isPending = false,
                    onClick = { clicks++ },
                )
            }
        }

        composeRule
            .onNodeWithText("Follow")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun repositorySortChips_areAtLeast48dpAndNonOverlapping() {
        val selectedSorts = mutableListOf<UserRepoSort>()

        composeRule.setContent {
            LitHubTheme {
                LazyColumn {
                    repositoriesTabItems(
                        ownerLogin = "octocat",
                        repos = persistentListOf(),
                        selectedSort = UserRepoSort.UPDATED,
                        isLoading = false,
                        errorMessage = null,
                        onSelectSort = { selectedSorts += it },
                        onRetry = {},
                        onRepoClick = { _, _ -> },
                    )
                }
            }
        }

        val entries = UserRepoSort.entries
        val nodes = entries.map { composeRule.onNodeWithText(it.label) }
        val touchBounds = nodes.map { it.fetchSemanticsNode().touchBoundsInRoot }
        with(composeRule.density) {
            touchBounds.forEachIndexed { idx, bounds ->
                org.junit.Assert.assertTrue(
                    "Sort chip ${entries[idx].label} touch width (${bounds.width.toDp()}) must be >= 48dp",
                    bounds.width.toDp() >= 48.dp,
                )
                org.junit.Assert.assertTrue(
                    "Sort chip ${entries[idx].label} touch height (${bounds.height.toDp()}) must be >= 48dp",
                    bounds.height.toDp() >= 48.dp,
                )
            }
        }
        for (i in 0 until touchBounds.lastIndex) {
            assertFalse(
                "Adjacent repo sort chips must not overlap",
                touchBounds[i].overlaps(touchBounds[i + 1]),
            )
        }

        nodes.last().performClick()
        assertEquals(listOf(entries.last()), selectedSorts)
    }

    @Test
    fun gistEditorDialog_visibilityToggleExposesMergedSwitchRoleAndTogglesOnLabelTap() {
        var isSubmitting by mutableStateOf(false)

        composeRule.setContent {
            LitHubTheme {
                GistEditorDialog(
                    existingGist = null,
                    isSubmitting = isSubmitting,
                    errorMessage = null,
                    onSave = { _, _, _, _, _ -> },
                    onDismiss = {},
                )
            }
        }

        val publicRow = composeRule.onNodeWithText("Public gist").performScrollTo()
        publicRow
            .assertHeightIsAtLeast(48.dp)
            .assertIsToggleable()
            .assertIsOn()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))

        publicRow.performClick()
        composeRule.waitForIdle()

        val secretRow = composeRule.onNodeWithText("Secret gist").performScrollTo()
        secretRow
            .assertHeightIsAtLeast(48.dp)
            .assertIsToggleable()
            .assertIsOff()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))

        isSubmitting = true
        composeRule.waitForIdle()
        secretRow.assertIsNotEnabled().performClick()
        composeRule.waitForIdle()
        secretRow.assertIsOff()
    }
}
