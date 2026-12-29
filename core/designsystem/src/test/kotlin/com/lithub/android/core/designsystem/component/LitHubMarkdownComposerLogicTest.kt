package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.text.TextRange
import com.lithub.android.core.model.ComposerTriggerKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LitHubMarkdownComposerLogicTest {
    @Test
    fun detectComposerTrigger_mentionAtStartAndAfterWhitespace() {
        val start = detectComposerTrigger(TextFieldState("@octo", TextRange(5)))
        assertEquals(
            ComposerTriggerToken(ComposerTriggerKind.MENTION, query = "octo", startIndex = 0, endIndex = 5),
            start,
        )

        val afterSpace = detectComposerTrigger(TextFieldState("cc @alice", TextRange(9)))
        assertEquals(
            ComposerTriggerToken(ComposerTriggerKind.MENTION, query = "alice", startIndex = 3, endIndex = 9),
            afterSpace,
        )

        val bareTrigger = detectComposerTrigger(TextFieldState("hi @", TextRange(4)))
        assertEquals(
            ComposerTriggerToken(ComposerTriggerKind.MENTION, query = "", startIndex = 3, endIndex = 4),
            bareTrigger,
        )
    }

    @Test
    fun detectComposerTrigger_referenceAtBoundary() {
        val numeric = detectComposerTrigger(TextFieldState("Fixes #42", TextRange(9)))
        assertEquals(
            ComposerTriggerToken(ComposerTriggerKind.REFERENCE, query = "42", startIndex = 6, endIndex = 9),
            numeric,
        )

        val keyword = detectComposerTrigger(TextFieldState("See #bug-fix", TextRange(12)))
        assertEquals(
            ComposerTriggerToken(ComposerTriggerKind.REFERENCE, query = "bug-fix", startIndex = 4, endIndex = 12),
            keyword,
        )
    }

    @Test
    fun detectComposerTrigger_ignoresMidWordEmailsWhitespaceAndSelections() {
        assertNull(detectComposerTrigger(TextFieldState("user@example", TextRange(12))))
        assertNull(detectComposerTrigger(TextFieldState("foo#12", TextRange(6))))
        assertNull(detectComposerTrigger(TextFieldState("@alice ", TextRange(7))))
        assertNull(detectComposerTrigger(TextFieldState("@ali!ce", TextRange(7))))
        assertNull(detectComposerTrigger(TextFieldState("@alice", TextRange(1, 6))))
    }

    @Test
    fun applyMarkdownFormat_collapsedCursorPlacementForAllActions() {
        val bold = TextFieldState("", TextRange(0)).also { applyMarkdownFormat(it, MarkdownFormatAction.BOLD) }
        assertEquals("****", bold.text.toString())
        assertEquals(TextRange(2), bold.selection)

        val italic = TextFieldState("", TextRange(0)).also { applyMarkdownFormat(it, MarkdownFormatAction.ITALIC) }
        assertEquals("**", italic.text.toString())
        assertEquals(TextRange(1), italic.selection)

        val strike =
            TextFieldState("", TextRange(0)).also { applyMarkdownFormat(it, MarkdownFormatAction.STRIKETHROUGH) }
        assertEquals("~~~~", strike.text.toString())
        assertEquals(TextRange(2), strike.selection)

        val inlineCode =
            TextFieldState("", TextRange(0)).also { applyMarkdownFormat(it, MarkdownFormatAction.INLINE_CODE) }
        assertEquals("``", inlineCode.text.toString())
        assertEquals(TextRange(1), inlineCode.selection)

        val codeBlock =
            TextFieldState("", TextRange(0)).also { applyMarkdownFormat(it, MarkdownFormatAction.CODE_BLOCK) }
        assertEquals("```\n\n```", codeBlock.text.toString())
        assertEquals(TextRange(4), codeBlock.selection)

        val heading = TextFieldState("", TextRange(0)).also { applyMarkdownFormat(it, MarkdownFormatAction.HEADING) }
        assertEquals("## ", heading.text.toString())
        assertEquals(TextRange(3), heading.selection)

        val quote = TextFieldState("", TextRange(0)).also { applyMarkdownFormat(it, MarkdownFormatAction.QUOTE) }
        assertEquals("> ", quote.text.toString())
        assertEquals(TextRange(2), quote.selection)

        val bullet =
            TextFieldState("", TextRange(0)).also { applyMarkdownFormat(it, MarkdownFormatAction.BULLET_LIST) }
        assertEquals("- ", bullet.text.toString())
        assertEquals(TextRange(2), bullet.selection)

        val task = TextFieldState("", TextRange(0)).also { applyMarkdownFormat(it, MarkdownFormatAction.TASK_LIST) }
        assertEquals("- [ ] ", task.text.toString())
        assertEquals(TextRange(6), task.selection)

        val link = TextFieldState("", TextRange(0)).also { applyMarkdownFormat(it, MarkdownFormatAction.LINK) }
        assertEquals("[](url)", link.text.toString())
        assertEquals(TextRange(1), link.selection)
    }

    @Test
    fun applyMarkdownFormat_wrapsSelectedText() {
        val bold =
            TextFieldState("hello world", TextRange(6, 11)).also {
                applyMarkdownFormat(it, MarkdownFormatAction.BOLD)
            }
        assertEquals("hello **world**", bold.text.toString())
        assertEquals(TextRange(15), bold.selection)

        val link =
            TextFieldState("hello world", TextRange(6, 11)).also {
                applyMarkdownFormat(it, MarkdownFormatAction.LINK)
            }
        assertEquals("hello [world](url)", link.text.toString())
        assertEquals(TextRange(14, 17), link.selection)

        val taskList =
            TextFieldState("first\nsecond", TextRange(0, 12)).also {
                applyMarkdownFormat(it, MarkdownFormatAction.TASK_LIST)
            }
        assertEquals("- [ ] first\n- [ ] second", taskList.text.toString())
    }

    @Test
    fun insertSnippetAtCursor_insertsAndReplacesSelection() {
        val collapsed =
            TextFieldState("Hello ", TextRange(6)).also {
                insertSnippetAtCursor(it, "Thanks for reporting!")
            }
        assertEquals("Hello Thanks for reporting!", collapsed.text.toString())
        assertEquals(TextRange(27), collapsed.selection)

        val selected =
            TextFieldState("Hello old!", TextRange(6, 9)).also {
                insertSnippetAtCursor(it, "new")
            }
        assertEquals("Hello new!", selected.text.toString())
        assertEquals(TextRange(9), selected.selection)
    }

    @Test
    fun applyComposerSuggestion_replacesTriggerTokenWithTrailingSpace() {
        val state = TextFieldState("Please check @ali and #4", TextRange(17))
        val token = detectComposerTrigger(state)!!
        applyComposerSuggestion(state, token, "@alice")
        assertEquals("Please check @alice and #4", state.text.toString())
        assertEquals(TextRange(20), state.selection)

        val atEnd = TextFieldState("cc @ali", TextRange(7))
        val endToken = detectComposerTrigger(atEnd)!!
        applyComposerSuggestion(atEnd, endToken, "@alice")
        assertEquals("cc @alice ", atEnd.text.toString())
        assertEquals(TextRange(10), atEnd.selection)
    }
}
