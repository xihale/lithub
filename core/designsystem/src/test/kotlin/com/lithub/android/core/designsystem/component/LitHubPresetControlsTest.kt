package com.lithub.android.core.designsystem.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsToggleable
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.SearchScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LitHubPresetControlsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun searchScopeIcon_mapsAllScopesConsistentlyIncludingIssues() {
        assertEquals(LitHubIcons.Folder, searchScopeIcon(SearchScope.REPOSITORIES))
        assertEquals(LitHubIcons.Person, searchScopeIcon(SearchScope.USERS))
        assertEquals(LitHubIcons.IssueOpened, searchScopeIcon(SearchScope.ISSUES))
        assertEquals(LitHubIcons.GitPullRequest, searchScopeIcon(SearchScope.PULL_REQUESTS))
        assertEquals(LitHubIcons.Code, searchScopeIcon(SearchScope.CODE))
        assertEquals(LitHubIcons.Commit, searchScopeIcon(SearchScope.COMMITS))
    }

    @Test
    fun presetRowActions_rendersPersistentReorderControlsAndNonOverlapping48dpTargets() {
        var moveUpClicks = 0
        var moveDownClicks = 0
        var editClicks = 0
        var deleteClicks = 0

        composeRule.setContent {
            LitHubTheme {
                LitHubPresetRowActions(
                    canMoveUp = false,
                    canMoveDown = true,
                    onMoveUp = { moveUpClicks++ },
                    onMoveDown = { moveDownClicks++ },
                    moveUpContentDescription = "Move up",
                    moveDownContentDescription = "Move down",
                    onEdit = { editClicks++ },
                    editContentDescription = "Edit preset",
                    onDelete = { deleteClicks++ },
                    deleteContentDescription = "Delete preset",
                )
            }
        }

        val upNode = composeRule.onNodeWithContentDescription("Move up")
        val downNode = composeRule.onNodeWithContentDescription("Move down")
        val editNode = composeRule.onNodeWithContentDescription("Edit preset")
        val deleteNode = composeRule.onNodeWithContentDescription("Delete preset")

        upNode.assertIsNotEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        downNode.assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        editNode.assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        deleteNode.assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

        val nodes = listOf(upNode, downNode, editNode, deleteNode)
        for (i in 0 until nodes.lastIndex) {
            val left = nodes[i].fetchSemanticsNode().touchBoundsInRoot
            val right = nodes[i + 1].fetchSemanticsNode().touchBoundsInRoot
            assertFalse("Adjacent preset action buttons must not overlap", left.overlaps(right))
        }

        downNode.performClick()
        editNode.performClick()
        deleteNode.performClick()

        assertEquals(0, moveUpClicks)
        assertEquals(1, moveDownClicks)
        assertEquals(1, editClicks)
        assertEquals(1, deleteClicks)
    }

    @Test
    fun presetRowActions_supportsUnpinAction() {
        var unpinClicks = 0

        composeRule.setContent {
            LitHubTheme {
                LitHubPresetRowActions(
                    canMoveUp = true,
                    canMoveDown = false,
                    onMoveUp = {},
                    onMoveDown = {},
                    moveUpContentDescription = "Move up",
                    moveDownContentDescription = "Move down",
                    onUnpin = { unpinClicks++ },
                    unpinContentDescription = "Unpin",
                )
            }
        }

        val unpinNode = composeRule.onNodeWithContentDescription("Unpin")
        unpinNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1, unpinClicks)
    }

    @Test
    fun switchRow_exposesMergedSwitchRoleAndTogglesOnRowClick() {
        var checked by mutableStateOf(false)

        composeRule.setContent {
            LitHubTheme {
                LitHubSwitchRow(
                    title = "Pin to Today Shortcuts",
                    subtitle = "Show this saved search on Today",
                    checked = checked,
                    onCheckedChange = { checked = it },
                )
            }
        }

        val switchRow = composeRule.onNodeWithText("Pin to Today Shortcuts")
        switchRow
            .assertHeightIsAtLeast(48.dp)
            .assertIsToggleable()
            .assertIsOff()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))

        switchRow.performClick()
        composeRule.waitForIdle()

        assertTrue(checked)
        switchRow.assertIsOn()
    }
}
