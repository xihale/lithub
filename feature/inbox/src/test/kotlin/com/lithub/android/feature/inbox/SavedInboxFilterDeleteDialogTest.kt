package com.lithub.android.feature.inbox

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.SavedInboxFilter
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SavedInboxFilterDeleteDialogTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun manageInboxFiltersSheet_deleteRequiresConfirmationAndCancelsCleanly() {
        val deletedIds = mutableListOf<Long>()
        val preset =
            SavedInboxFilter(
                id = 7L,
                name = "Mentions in lithub",
                baseFilterKey = InboxFilter.ALL.name,
                repoFullName = "xihale/lithub",
                reason = null,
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

        // Open delete dialog and cancel
        composeRule.onNodeWithContentDescription("Delete filter").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Delete saved filter?").assertIsDisplayed()
        assertEquals(emptyList<Long>(), deletedIds)

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Delete saved filter?").assertDoesNotExist()
        assertEquals(emptyList<Long>(), deletedIds)

        // Open delete dialog and confirm
        composeRule.onNodeWithContentDescription("Delete filter").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Delete saved filter?").assertDoesNotExist()
        assertEquals(listOf(7L), deletedIds)
    }
}
