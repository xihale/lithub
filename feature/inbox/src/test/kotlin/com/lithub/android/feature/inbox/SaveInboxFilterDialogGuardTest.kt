package com.lithub.android.feature.inbox

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.NotificationReason
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SaveInboxFilterDialogGuardTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun saveInboxFilterDialog_cleanCancelDismissesImmediately() {
        var dismissCount = 0

        composeRule.setContent {
            LitHubTheme {
                SaveInboxFilterDialog(
                    draft = InboxFilterEditorDraft(initialName = "Mentions", baseFilter = InboxFilter.ALL),
                    availableRepos = persistentListOf("xihale/lithub"),
                    onDismiss = { dismissCount++ },
                    onSave = { _, _, _, _, _, _ -> },
                )
            }
        }

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()

        assertEquals(1, dismissCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertDoesNotExist()
    }

    @Test
    fun saveInboxFilterDialog_dirtyCancelShowsPrompt_keepEditingAndConfirmDiscard() {
        var dismissCount = 0

        composeRule.setContent {
            LitHubTheme {
                SaveInboxFilterDialog(
                    draft = InboxFilterEditorDraft(initialName = "", baseFilter = InboxFilter.ALL),
                    availableRepos = persistentListOf("xihale/lithub"),
                    onDismiss = { dismissCount++ },
                    onSave = { _, _, _, _, _, _ -> },
                )
            }
        }

        composeRule.onAllNodes(hasSetTextAction())[0].performTextInput("CI alerts")
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("Discard unsaved changes?").assertIsDisplayed()

        // Keep editing preserves typed filter name
        composeRule.onNodeWithText("Keep editing").performClick()
        composeRule.waitForIdle()
        assertEquals(0, dismissCount)
        composeRule.onNodeWithText("CI alerts").assertIsDisplayed()

        // Confirm discard invokes onDismiss
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Discard").performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissCount)
    }

    @Test
    fun saveInboxFilterDialog_preservesAllFilterCriteriaAcrossStateRestoration() {
        val restorationTester = StateRestorationTester(composeRule)
        var savedName: String? = null
        var savedBaseFilter: InboxFilter? = null
        var savedRepo: String? = null
        var savedReason: NotificationReason? = null
        var savedQuery: String? = null

        restorationTester.setContent {
            LitHubTheme {
                SaveInboxFilterDialog(
                    draft = InboxFilterEditorDraft(initialName = "", baseFilter = InboxFilter.ALL),
                    availableRepos = persistentListOf("xihale/lithub", "android/compose"),
                    onDismiss = {},
                    onSave = { name, baseFilter, repo, reason, query, _ ->
                        savedName = name
                        savedBaseFilter = baseFilter
                        savedRepo = repo
                        savedReason = reason
                        savedQuery = query
                    },
                )
            }
        }

        val fields = composeRule.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("Critical reviews")
        fields[1].performTextInput("release")
        composeRule.onNodeWithText("Unread").performScrollTo().performClick()
        composeRule.onNodeWithText("Repository").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("xihale/lithub").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Reason").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Mentioned you").performClick()
        composeRule.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()

        assertEquals("Critical reviews", savedName)
        assertEquals(InboxFilter.UNREAD, savedBaseFilter)
        assertEquals("xihale/lithub", savedRepo)
        assertEquals(NotificationReason.MENTION, savedReason)
        assertEquals("release", savedQuery)
    }
}
