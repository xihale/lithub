package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubTheme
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
class LitHubTouchTargetPrimitivesTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun litHubMinTouchTarget_enforces48dpOnCompactChild() {
        composeRule.setContent {
            LitHubTheme {
                Box(
                    modifier =
                        Modifier
                            .testTag("compact-target")
                            .litHubMinTouchTarget(),
                ) {
                    Box(modifier = Modifier.size(18.dp))
                }
            }
        }

        composeRule
            .onNodeWithTag("compact-target")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun litHubIconActionButton_enforces48dpBounds_roleButton_andEnabledState() {
        var enabledClicks = 0
        var disabledClicks = 0

        composeRule.setContent {
            LitHubTheme {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    LitHubIconActionButton(
                        imageVector = LitHubIcons.Close,
                        contentDescription = "Remove item",
                        onClick = { enabledClicks++ },
                        iconSize = 13.dp,
                    )
                    LitHubIconActionButton(
                        imageVector = LitHubIcons.MoreVert,
                        contentDescription = "Disabled action",
                        onClick = { disabledClicks++ },
                        enabled = false,
                        iconSize = 18.dp,
                    )
                }
            }
        }

        val removeNode = composeRule.onNodeWithContentDescription("Remove item")
        val disabledNode = composeRule.onNodeWithContentDescription("Disabled action")

        removeNode
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()

        disabledNode
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()

        assertEquals(1, enabledClicks)
        assertEquals(0, disabledClicks)

        val removeBounds = removeNode.fetchSemanticsNode().touchBoundsInRoot
        val disabledBounds = disabledNode.fetchSemanticsNode().touchBoundsInRoot
        assertFalse(
            "Adjacent LitHubIconActionButton touch bounds must not overlap",
            removeBounds.overlaps(disabledBounds),
        )
    }

    @Test
    fun litHubInlineAction_enforces48dpBounds_withoutInflatingCompactPill() {
        var clicks = 0

        composeRule.setContent {
            LitHubTheme {
                LitHubInlineAction(
                    onClick = { clicks++ },
                    role = Role.Button,
                    modifier = Modifier.testTag("inline-action"),
                ) {
                    Surface(
                        modifier =
                            Modifier
                                .testTag("visual-pill")
                                .height(34.dp),
                    ) {
                        Text("Kotlin")
                    }
                }
            }
        }

        composeRule
            .onNodeWithTag("inline-action")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(1, clicks)

        val visualPillHeightPx =
            composeRule
                .onNodeWithTag("visual-pill", useUnmergedTree = true)
                .fetchSemanticsNode()
                .boundsInRoot.height
        val actionHeightPx =
            composeRule
                .onNodeWithTag("inline-action")
                .fetchSemanticsNode()
                .boundsInRoot.height
        assertTrue(
            "Visual pill ($visualPillHeightPx px) should remain shorter than 48dp touch target ($actionHeightPx px)",
            visualPillHeightPx < actionHeightPx,
        )
    }

    @Test
    fun litHubCommentComposerBar_exposes48dpNonOverlappingTargetsForAllControls() {
        var expandClicks = 0
        var submitClicks = 0

        composeRule.setContent {
            LitHubTheme {
                LitHubCommentComposerBar(
                    draft = "Looks good to me!",
                    onDraftChange = {},
                    onSubmit = { submitClicks++ },
                    placeholder = "Add a comment",
                    onExpand = { expandClicks++ },
                    previewContent = { Text("Preview body") },
                )
            }
        }

        val writeNode = composeRule.onNodeWithText("Write")
        val previewNode = composeRule.onNodeWithText("Preview")
        val expandNode = composeRule.onNodeWithContentDescription("Expand comment editor")
        val sendNode = composeRule.onNodeWithText("Send")

        writeNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        previewNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        expandNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        sendNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

        assertFalse(
            "Write and Preview tabs must not overlap",
            writeNode
                .fetchSemanticsNode()
                .touchBoundsInRoot
                .overlaps(previewNode.fetchSemanticsNode().touchBoundsInRoot),
        )
        assertFalse(
            "Expand and Send buttons must not overlap",
            expandNode
                .fetchSemanticsNode()
                .touchBoundsInRoot
                .overlaps(sendNode.fetchSemanticsNode().touchBoundsInRoot),
        )

        previewNode.performClick()
        composeRule.onNodeWithText("Preview body").assertExists()

        writeNode.performClick()
        expandNode.performClick()
        sendNode.performClick()

        assertEquals(1, expandClicks)
        assertEquals(1, submitClicks)
    }
}
