package com.lithub.android.feature.inbox

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.SavedInboxFilter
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
class InboxTouchTargetTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun notificationRow_bookmarkAndOverflowAre48dpAndNonOverlapping() {
        var bookmarkClicks = 0
        var rowClicks = 0

        val item =
            NotificationItem(
                id = "n-1",
                repoFullName = "xihale/lithub",
                title = "Introduce shared 48dp touch-target primitives",
                subjectType = "PullRequest",
                subjectNumber = 42,
                reason = NotificationReason.REVIEW_REQUESTED,
                authorLogin = "octocat",
                updatedAtRelative = "5m",
                isUnread = true,
                isSaved = false,
            )

        composeRule.setContent {
            LitHubTheme {
                NotificationRowContent(
                    item = item,
                    isSelectionMode = false,
                    isSelected = false,
                    onClick = { rowClicks++ },
                    onLongClick = {},
                    onMarkRead = {},
                    onMarkUnread = {},
                    onMarkDone = {},
                    onMoveToInbox = {},
                    onMute = {},
                    onUnsubscribe = {},
                    onToggleSaved = { bookmarkClicks++ },
                    onEnterSelection = {},
                )
            }
        }

        val bookmarkNode = composeRule.onNodeWithContentDescription("Save on this device")
        val overflowNode = composeRule.onNodeWithContentDescription("More notification actions")

        bookmarkNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        overflowNode.assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

        assertFalse(
            "Bookmark and overflow buttons must have non-overlapping touch bounds",
            bookmarkNode
                .fetchSemanticsNode()
                .touchBoundsInRoot
                .overlaps(overflowNode.fetchSemanticsNode().touchBoundsInRoot),
        )

        bookmarkNode.performClick()
        assertEquals(1, bookmarkClicks)
        assertEquals(0, rowClicks)

        overflowNode.performClick()
        composeRule.onNodeWithText("Mark as read").assertExists()
    }

    @Test
    fun manageInboxFiltersSheet_rendersPersistent48dpActionsAndGuardsDelete() {
        val deletedIds = mutableListOf<Long>()
        val preset =
            SavedInboxFilter(
                id = 42L,
                name = "Mobile reviews",
                baseFilterKey = InboxFilter.REVIEW.name,
                repoFullName = "xihale/lithub",
                reason = NotificationReason.REVIEW_REQUESTED,
                searchQuery = "",
                sortOrder = 0,
            )

        composeRule.setContent {
            LitHubTheme {
                ManageInboxFiltersSheet(
                    savedFilters = persistentListOf(preset),
                    activePresetId = null,
                    onSelectPreset = {},
                    onCreateNew = {},
                    onEditPreset = {},
                    onMovePreset = { _, _ -> },
                    onDeletePreset = { deletedIds += it },
                    onDismiss = {},
                )
            }
        }

        val moveUp = composeRule.onNodeWithContentDescription("Move filter up")
        val moveDown = composeRule.onNodeWithContentDescription("Move filter down")
        val edit = composeRule.onNodeWithContentDescription("Edit filter")
        val delete = composeRule.onNodeWithContentDescription("Delete filter")

        moveUp.assertIsNotEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        moveDown.assertIsNotEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        edit.assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        delete.assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)

        assertFalse(
            moveUp
                .fetchSemanticsNode()
                .touchBoundsInRoot
                .overlaps(moveDown.fetchSemanticsNode().touchBoundsInRoot),
        )
        assertFalse(
            edit
                .fetchSemanticsNode()
                .touchBoundsInRoot
                .overlaps(delete.fetchSemanticsNode().touchBoundsInRoot),
        )

        // Delete requires confirmation
        delete.performClick()
        composeRule.waitForIdle()
        assertEquals(emptyList<Long>(), deletedIds)
        composeRule.onNodeWithText("Delete saved filter?").assertIsDisplayed()

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        assertEquals(emptyList<Long>(), deletedIds)

        delete.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(42L), deletedIds)
    }
}
