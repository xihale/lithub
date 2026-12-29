package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextRange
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
        val state = TextFieldState("hello", TextRange(0, 5))

        composeRule.setContent {
            LitHubTheme {
                LitHubMarkdownComposer(
                    state = state,
                )
            }
        }

        composeRule.onNodeWithContentDescription("Bold").performClick()
        composeRule.waitForIdle()

        assertEquals("**hello**", state.text.toString())
        assertEquals(TextRange(9), state.selection)
    }

    @Test
    fun savedRepliesPicker_insertsSelectedReplyAtCursor() {
        val state = TextFieldState("Hi ", TextRange(3))
        val replies =
            listOf(
                SavedReply(id = 1L, title = "Thanks", body = "Thanks for the PR!"),
                SavedReply(id = 2L, title = "Needs repro", body = "Please add reproduction steps."),
            )

        composeRule.setContent {
            LitHubTheme {
                LitHubMarkdownComposer(
                    state = state,
                    savedReplies = replies,
                )
            }
        }

        composeRule.onNodeWithContentDescription("Insert saved reply").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Thanks").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals("Hi Thanks for the PR!", state.text.toString())
        assertEquals(TextRange(state.text.length), state.selection)
    }

    @Test
    fun savedRepliesEmptyState_invokesOpenSettingsCallback() {
        var openedSettings = false
        val state = TextFieldState("")

        composeRule.setContent {
            LitHubTheme {
                LitHubMarkdownComposer(
                    state = state,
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
        val state = TextFieldState("## Heading", TextRange(10))

        composeRule.setContent {
            LitHubTheme {
                LitHubMarkdownComposer(
                    state = state,
                )
            }
        }

        composeRule.onNodeWithText("Preview").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Heading").assertIsDisplayed()
    }

    @Test
    fun autocompletePopup_replacesTriggerTokenOnSelection() {
        val state = TextFieldState("cc @ali", TextRange(7))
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
                    state = state,
                    suggestions = suggestions,
                )
            }
        }

        composeRule.onNodeWithText("@alice").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals("cc @alice ", state.text.toString())
        assertEquals(TextRange(10), state.selection)
    }

    @Test
    fun markdownComposer_forwardsBaseWebUrlToPreviewLinksAndAutolinks() {
        var text by mutableStateOf("See [Guide](docs/guide.md) and #123")

        composeRule.setContent {
            LitHubTheme {
                LitHubMarkdownComposer(
                    text = text,
                    onTextChange = { text = it },
                    baseWebUrl = "https://github.com/xihale/lithub/blob/main/",
                )
            }
        }

        composeRule.onNodeWithText("Preview").performClick()
        composeRule.waitForIdle()

        val urls = composeRule.onNodeWithText("Guide", substring = true).extractLinkUrls()
        assertTrue(urls.contains("https://github.com/xihale/lithub/blob/main/docs/guide.md"))
        assertTrue(urls.contains("https://github.com/xihale/lithub/issues/123"))
    }

    @Test
    fun commentComposerBar_forwardsBaseWebUrlToDefaultPreview() {
        var draft by mutableStateOf("Check [Spec](docs/spec.md) and GH-42")

        composeRule.setContent {
            LitHubTheme {
                LitHubCommentComposerBar(
                    draft = draft,
                    onDraftChange = { draft = it },
                    onSubmit = {},
                    baseWebUrl = "https://github.com/xihale/lithub/blob/HEAD/",
                )
            }
        }

        composeRule.onNodeWithText("Preview").performClick()
        composeRule.waitForIdle()

        val urls = composeRule.onNodeWithText("Spec", substring = true).extractLinkUrls()
        assertTrue(urls.contains("https://github.com/xihale/lithub/blob/HEAD/docs/spec.md"))
        assertTrue(urls.contains("https://github.com/xihale/lithub/issues/42"))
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

    private fun SemanticsNodeInteraction.extractLinkUrls(): List<String> {
        val texts = fetchSemanticsNode().config[SemanticsProperties.Text]
        return texts.flatMap { annotated ->
            val linkUrls =
                annotated
                    .getLinkAnnotations(0, annotated.length)
                    .mapNotNull { (it.item as? LinkAnnotation.Url)?.url }
            val stringUrls =
                annotated
                    .getStringAnnotations(0, annotated.length)
                    .map { it.item }
                    .filter { it.startsWith("http://") || it.startsWith("https://") }
            linkUrls + stringUrls
        }
    }
}
