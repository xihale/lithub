package com.lithub.android.core.designsystem.component

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.ComposerSuggestion
import com.lithub.android.core.model.ComposerSuggestionKind
import com.lithub.android.core.model.SavedReply
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LitHubMarkdownComposerUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun toolbarBoldAction_wrapsSelectedText() {
        var value by mutableStateOf(TextFieldValue("hello", TextRange(0, 5)))

        composeRule.setContent {
            LitHubTheme {
                LitHubMarkdownComposer(
                    value = value,
                    onValueChange = { value = it },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Bold").performClick()
        composeRule.waitForIdle()

        assertEquals("**hello**", value.text)
        assertEquals(TextRange(9), value.selection)
    }

    @Test
    fun savedRepliesPicker_insertsSelectedReplyAtCursor() {
        var value by mutableStateOf(TextFieldValue("Hi ", TextRange(3)))
        val replies =
            listOf(
                SavedReply(id = 1L, title = "Thanks", body = "Thanks for the PR!"),
                SavedReply(id = 2L, title = "Needs repro", body = "Please add reproduction steps."),
            )

        composeRule.setContent {
            LitHubTheme {
                LitHubMarkdownComposer(
                    value = value,
                    onValueChange = { value = it },
                    savedReplies = replies,
                )
            }
        }

        composeRule.onNodeWithContentDescription("Insert saved reply").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Thanks").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals("Hi Thanks for the PR!", value.text)
        assertEquals(TextRange(value.text.length), value.selection)
    }

    @Test
    fun savedRepliesEmptyState_invokesOpenSettingsCallback() {
        var openedSettings = false
        var value by mutableStateOf(TextFieldValue(""))

        composeRule.setContent {
            LitHubTheme {
                LitHubMarkdownComposer(
                    value = value,
                    onValueChange = { value = it },
                    savedReplies = emptyList(),
                    onOpenSavedRepliesSettings = { openedSettings = true },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Insert saved reply").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Open Saved Replies").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertTrue(openedSettings)
    }

    @Test
    fun writePreviewToggle_switchesToRenderedMarkdownPreview() {
        var value by mutableStateOf(TextFieldValue("## Heading", TextRange(10)))

        composeRule.setContent {
            LitHubTheme {
                LitHubMarkdownComposer(
                    value = value,
                    onValueChange = { value = it },
                )
            }
        }

        composeRule.onNodeWithText("Preview").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Heading").assertIsDisplayed()
    }

    @Test
    fun autocompletePopup_replacesTriggerTokenOnSelection() {
        var value by mutableStateOf(TextFieldValue("cc @ali", TextRange(7)))
        val suggestions =
            listOf(
                ComposerSuggestion(
                    kind = ComposerSuggestionKind.USER,
                    insertToken = "@alice",
                    primaryText = "@alice",
                    secondaryText = "Participant",
                ),
            )

        composeRule.setContent {
            LitHubTheme {
                LitHubMarkdownComposer(
                    value = value,
                    onValueChange = { value = it },
                    suggestions = suggestions,
                )
            }
        }

        composeRule.onNodeWithText("@alice").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals("cc @alice ", value.text)
        assertEquals(TextRange(10), value.selection)
    }

    @Test
    fun previewTab_tappingLinkAndMention_invokesCallbacks() {
        val clickedLinks = mutableListOf<String>()
        val clickedUsers = mutableListOf<String>()
        var text by mutableStateOf("[Issue 42](https://github.com/xihale/lithub/issues/42)\n\n@octocat")

        composeRule.setContent {
            LitHubTheme {
                LitHubMarkdownComposer(
                    text = text,
                    onTextChange = { text = it },
                    onLinkClick = { clickedLinks += it },
                    onUserClick = { clickedUsers += it },
                )
            }
        }

        composeRule.onNodeWithText("Preview").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Issue 42").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("@octocat").assertIsDisplayed().performClick()

        assertEquals(listOf("https://github.com/xihale/lithub/issues/42"), clickedLinks)
        assertEquals(listOf("octocat"), clickedUsers)
    }

    @Test
    fun commentComposerBarPreview_tappingLinkAndMention_invokesCallbacks() {
        val clickedLinks = mutableListOf<String>()
        val clickedUsers = mutableListOf<String>()
        var draft by mutableStateOf("[PR 12](https://github.com/xihale/lithub/pull/12)\n\n@hubot")

        composeRule.setContent {
            LitHubTheme {
                LitHubCommentComposerBar(
                    draft = draft,
                    onDraftChange = { draft = it },
                    onSubmit = {},
                    onLinkClick = { clickedLinks += it },
                    onUserClick = { clickedUsers += it },
                )
            }
        }

        composeRule.onNodeWithText("Preview").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("PR 12").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("@hubot").assertIsDisplayed().performClick()

        assertEquals(listOf("https://github.com/xihale/lithub/pull/12"), clickedLinks)
        assertEquals(listOf("hubot"), clickedUsers)
    }
}
