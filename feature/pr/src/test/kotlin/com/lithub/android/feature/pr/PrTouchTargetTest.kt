package com.lithub.android.feature.pr

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PrTouchTargetTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun threadDetailTopBar_pinButtonIs48dpAndDoesNotOverlapOverflow() {
        var pinClicks = 0

        composeRule.setContent {
            LitHubTheme {
                ThreadDetailTopBar(
                    repoFullName = "xihale/lithub",
                    number = 128,
                    hasEntity = true,
                    entityLabel = "pull request",
                    isTracked = false,
                    showImmersiveToggle = true,
                    onBack = {},
                    onRepoClick = {},
                    onToggleTracked = { pinClicks++ },
                )
            }
        }

        val pinNode = composeRule.onNodeWithContentDescription("Track pull request")
        val moreNode = composeRule.onNodeWithContentDescription("More options")

        pinNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

        val pinTouchBounds = pinNode.fetchSemanticsNode().touchBoundsInRoot
        val moreTouchBounds = moreNode.fetchSemanticsNode().touchBoundsInRoot
        assertFalse(
            "PR pin button and More options button must not overlap",
            pinTouchBounds.overlaps(moreTouchBounds),
        )

        pinNode.performClick()
        assertEquals(1, pinClicks)
    }

    @Test
    fun commentOverflowMenu_triggerIs48dpAndOpensMenu() {
        var quoteClicks = 0

        composeRule.setContent {
            LitHubTheme {
                CommentOverflowMenu(
                    canEditOrDelete = true,
                    onQuoteReply = { quoteClicks++ },
                    onEdit = {},
                    onDelete = {},
                )
            }
        }

        val trigger = composeRule.onNodeWithContentDescription("Comment actions")
        trigger
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        composeRule.onNodeWithText("Quote reply").performClick()
        assertEquals(1, quoteClicks)
    }
}
