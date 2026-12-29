package com.lithub.android.feature.pr

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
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
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.DiffFile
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
    fun threadDetailTopBar_subscribeBellIs48dpNonOverlappingAndRespectsVisibility() {
        var subscribeClicks = 0

        composeRule.setContent {
            LitHubTheme {
                ThreadDetailTopBar(
                    repoFullName = "xihale/lithub",
                    number = 248,
                    hasEntity = true,
                    entityLabel = "issue",
                    isTracked = false,
                    showSubscriptionToggle = true,
                    isSubscribed = true,
                    onBack = {},
                    onRepoClick = {},
                    onToggleSubscription = { subscribeClicks++ },
                )
            }
        }

        val bellNode = composeRule.onNodeWithContentDescription("Unsubscribe from GitHub notifications")
        val pinNode = composeRule.onNodeWithContentDescription("Track issue")

        bellNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        assertFalse(
            "Subscribe bell button and local pin button must not overlap",
            bellNode
                .fetchSemanticsNode()
                .touchBoundsInRoot
                .overlaps(pinNode.fetchSemanticsNode().touchBoundsInRoot),
        )

        bellNode.performClick()
        assertEquals(1, subscribeClicks)
    }

    @Test
    fun threadDetailTopBar_hidesSubscribeBellWhenNotAllowed() {
        composeRule.setContent {
            LitHubTheme {
                ThreadDetailTopBar(
                    repoFullName = "xihale/lithub",
                    number = 248,
                    hasEntity = true,
                    entityLabel = "issue",
                    showSubscriptionToggle = false,
                    onBack = {},
                    onRepoClick = {},
                )
            }
        }

        composeRule.onNodeWithContentDescription("Subscribe to GitHub notifications").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Unsubscribe from GitHub notifications").assertDoesNotExist()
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

    @Test
    fun diffStickyHeader_controlsAreAtLeast48dpAndNonOverlapping() {
        var viewedClicks = 0
        val selectedModes = mutableListOf<DiffViewMode>()
        var rangeClicks = 0
        var wrapClicks = 0

        composeRule.setContent {
            LitHubTheme {
                DiffStickyHeader(
                    file =
                        DiffFile(
                            path = "feature/pr/DiffReviewScreen.kt",
                            fileName = "DiffReviewScreen.kt",
                            status = "modified",
                            additions = 12,
                            deletions = 4,
                            isViewed = false,
                        ),
                    fileIndex = 0,
                    totalFiles = 3,
                    viewedCount = 1,
                    diffMode = DiffViewMode.UNIFIED,
                    wrapLines = false,
                    isSelectingRange = false,
                    rangeAnchorLine = null,
                    showImmersiveToggle = true,
                    onBack = {},
                    onToggleViewed = { viewedClicks++ },
                    onSelectDiffMode = { selectedModes += it },
                    onToggleWrap = { wrapClicks++ },
                    onToggleRangeSelect = { rangeClicks++ },
                    onCancelRangeSelect = {},
                )
            }
        }

        val immersiveNode = composeRule.onNodeWithContentDescription("Immersive reading")
        val viewedNode = composeRule.onNodeWithText("Viewed")
        val unifiedNode = composeRule.onNodeWithText("Unified")
        val splitNode = composeRule.onNodeWithText("Split")
        val rangeNode = composeRule.onNodeWithText("Range")
        val wrapNode = composeRule.onNodeWithText("Wrap")

        viewedNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        unifiedNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        splitNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        rangeNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        wrapNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

        assertFalse(
            "Immersive toggle and Viewed toggle must not overlap",
            immersiveNode
                .fetchSemanticsNode()
                .touchBoundsInRoot
                .overlaps(viewedNode.fetchSemanticsNode().touchBoundsInRoot),
        )
        assertFalse(
            "Unified and Split tabs must not overlap",
            unifiedNode
                .fetchSemanticsNode()
                .touchBoundsInRoot
                .overlaps(splitNode.fetchSemanticsNode().touchBoundsInRoot),
        )
        assertFalse(
            "Range and Wrap controls must not overlap",
            rangeNode
                .fetchSemanticsNode()
                .touchBoundsInRoot
                .overlaps(wrapNode.fetchSemanticsNode().touchBoundsInRoot),
        )

        viewedNode.performClick()
        splitNode.performClick()
        rangeNode.performClick()
        wrapNode.performClick()

        assertEquals(1, viewedClicks)
        assertEquals(listOf(DiffViewMode.SPLIT), selectedModes)
        assertEquals(1, rangeClicks)
        assertEquals(1, wrapClicks)
    }

    @Test
    fun diffReviewFloatingDock_filesAndReviewAreAtLeast48dpAndNonOverlapping() {
        var filesClicks = 0
        var reviewClicks = 0

        composeRule.setContent {
            LitHubTheme {
                DiffReviewFloatingDock(
                    canGoPrev = true,
                    canGoNext = true,
                    hasPendingReview = true,
                    pendingCommentCount = 2,
                    onPrevClick = {},
                    onFilesClick = { filesClicks++ },
                    onNextClick = {},
                    onReviewClick = { reviewClicks++ },
                )
            }
        }

        val prevNode = composeRule.onNodeWithContentDescription("Previous file")
        val filesNode = composeRule.onNodeWithText("Files")
        val nextNode = composeRule.onNodeWithContentDescription("Next file")
        val reviewNode = composeRule.onNodeWithText("Review")

        filesNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        reviewNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

        assertFalse(
            "Previous file and Files trigger must not overlap",
            prevNode
                .fetchSemanticsNode()
                .touchBoundsInRoot
                .overlaps(filesNode.fetchSemanticsNode().touchBoundsInRoot),
        )
        assertFalse(
            "Files trigger and Next file must not overlap",
            filesNode
                .fetchSemanticsNode()
                .touchBoundsInRoot
                .overlaps(nextNode.fetchSemanticsNode().touchBoundsInRoot),
        )

        filesNode.performClick()
        reviewNode.performClick()
        assertEquals(1, filesClicks)
        assertEquals(1, reviewClicks)
    }

    @Test
    fun prActionFloatingDock_filesCounterAndActionMenuAreAtLeast48dp() {
        var filesClicks = 0

        composeRule.setContent {
            LitHubTheme {
                val focusRequester = remember { FocusRequester() }
                PrActionFloatingDock(
                    draft = "",
                    isPosting = false,
                    focusRequester = focusRequester,
                    cursorToStartRequestId = 0,
                    additions = 24,
                    deletions = 8,
                    changedFilesCount = 4,
                    viewerCanMerge = true,
                    viewerCanReview = true,
                    isViewerAuthor = false,
                    reviewDecision = null,
                    hasPendingReview = false,
                    pendingCommentCount = 0,
                    onDraftChange = {},
                    onExpand = {},
                    onSend = {},
                    onFilesClick = { filesClicks++ },
                    onOpenReviewSheet = {},
                    onOpenMergeSheet = {},
                )
            }
        }

        val filesNode = composeRule.onNodeWithText("Files (4)", substring = true)
        val reviewActionNode = composeRule.onNodeWithText("Review")

        filesNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        reviewActionNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

        assertFalse(
            "PR dock Files counter and Review trigger must not overlap",
            filesNode
                .fetchSemanticsNode()
                .touchBoundsInRoot
                .overlaps(reviewActionNode.fetchSemanticsNode().touchBoundsInRoot),
        )

        filesNode.performClick()
        assertEquals(1, filesClicks)
    }

    @Test
    fun transferCreateLabelsToggleRow_exposesSingleSwitchRoleAndTogglesOnLabelTap() {
        var checked by mutableStateOf(false)
        var enabled by mutableStateOf(true)

        composeRule.setContent {
            LitHubTheme {
                TransferCreateLabelsToggleRow(
                    checked = checked,
                    enabled = enabled,
                    onCheckedChange = { checked = it },
                )
            }
        }

        val toggleRow = composeRule.onNodeWithText("Create missing labels")
        toggleRow
            .assertHeightIsAtLeast(48.dp)
            .assertIsToggleable()
            .assertIsOff()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))

        toggleRow.performClick()
        composeRule.waitForIdle()
        toggleRow.assertIsOn()

        enabled = false
        composeRule.waitForIdle()
        toggleRow.assertIsNotEnabled().performClick()
        composeRule.waitForIdle()
        toggleRow.assertIsOn()
    }
}
