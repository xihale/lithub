package com.lithub.android.core.designsystem.component

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.lithub.android.core.model.ComposerTriggerKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LitHubMarkdownComposerLogicTest {

    @Test
    fun detectComposerTrigger_mentionAtStartAndAfterWhitespace() {
        val start = detectComposerTrigger(TextFieldValue("@octo", TextRange(5)))
        assertEquals(
            ComposerTriggerToken(ComposerTriggerKind.MENTION, query = "octo", startIndex = 0, endIndex = 5),
            start,
        )

        val afterSpace = detectComposerTrigger(TextFieldValue("cc @alice", TextRange(9)))
        assertEquals(
            ComposerTriggerToken(ComposerTriggerKind.MENTION, query = "alice", startIndex = 3, endIndex = 9),
            afterSpace,
        )

        val bareTrigger = detectComposerTrigger(TextFieldValue("hi @", TextRange(4)))
        assertEquals(
            ComposerTriggerToken(ComposerTriggerKind.MENTION, query = "", startIndex = 3, endIndex = 4),
            bareTrigger,
        )
    }

    @Test
    fun detectComposerTrigger_referenceAtBoundary() {
        val numeric = detectComposerTrigger(TextFieldValue("Fixes #42", TextRange(9)))
        assertEquals(
            ComposerTriggerToken(ComposerTriggerKind.REFERENCE, query = "42", startIndex = 6, endIndex = 9),
            numeric,
        )

        val keyword = detectComposerTrigger(TextFieldValue("See #bug-fix", TextRange(12)))
        assertEquals(
            ComposerTriggerToken(ComposerTriggerKind.REFERENCE, query = "bug-fix", startIndex = 4, endIndex = 12),
            keyword,
        )
    }

    @Test
    fun detectComposerTrigger_ignoresMidWordEmailsWhitespaceAndSelections() {
        assertNull(detectComposerTrigger(TextFieldValue("user@example", TextRange(12))))
        assertNull(detectComposerTrigger(TextFieldValue("foo#12", TextRange(6))))
        assertNull(detectComposerTrigger(TextFieldValue("@alice ", TextRange(7))))
        assertNull(detectComposerTrigger(TextFieldValue("@ali!ce", TextRange(7))))
        assertNull(detectComposerTrigger(TextFieldValue("@alice", TextRange(1, 6))))
    }

    @Test
    fun applyMarkdownFormat_collapsedCursorPlacementForAllActions() {
        val empty = TextFieldValue("", TextRange(0))

        val bold = applyMarkdownFormat(empty, MarkdownFormatAction.BOLD)
        assertEquals("****", bold.text)
        assertEquals(TextRange(2), bold.selection)

        val italic = applyMarkdownFormat(empty, MarkdownFormatAction.ITALIC)
        assertEquals("**", italic.text)
        assertEquals(TextRange(1), italic.selection)

        val strike = applyMarkdownFormat(empty, MarkdownFormatAction.STRIKETHROUGH)
        assertEquals("~~~~", strike.text)
        assertEquals(TextRange(2), strike.selection)

        val inlineCode = applyMarkdownFormat(empty, MarkdownFormatAction.INLINE_CODE)
        assertEquals("``", inlineCode.text)
        assertEquals(TextRange(1), inlineCode.selection)

        val codeBlock = applyMarkdownFormat(empty, MarkdownFormatAction.CODE_BLOCK)
        assertEquals("```\n\n```", codeBlock.text)
        assertEquals(TextRange(4), codeBlock.selection)

        val heading = applyMarkdownFormat(empty, MarkdownFormatAction.HEADING)
        assertEquals("## ", heading.text)
        assertEquals(TextRange(3), heading.selection)

        val quote = applyMarkdownFormat(empty, MarkdownFormatAction.QUOTE)
        assertEquals("> ", quote.text)
        assertEquals(TextRange(2), quote.selection)

        val bullet = applyMarkdownFormat(empty, MarkdownFormatAction.BULLET_LIST)
        assertEquals("- ", bullet.text)
        assertEquals(TextRange(2), bullet.selection)

        val task = applyMarkdownFormat(empty, MarkdownFormatAction.TASK_LIST)
        assertEquals("- [ ] ", task.text)
        assertEquals(TextRange(6), task.selection)

        val link = applyMarkdownFormat(empty, MarkdownFormatAction.LINK)
        assertEquals("[](url)", link.text)
        assertEquals(TextRange(1), link.selection)
    }

    @Test
    fun applyMarkdownFormat_wrapsSelectedText() {
        val selected = TextFieldValue("hello world", TextRange(6, 11))

        val bold = applyMarkdownFormat(selected, MarkdownFormatAction.BOLD)
        assertEquals("hello **world**", bold.text)
        assertEquals(TextRange(15), bold.selection)

        val link = applyMarkdownFormat(selected, MarkdownFormatAction.LINK)
        assertEquals("hello [world](url)", link.text)
        assertEquals(TextRange(14, 17), link.selection)

        val multiline = TextFieldValue("first\nsecond", TextRange(0, 12))
        val taskList = applyMarkdownFormat(multiline, MarkdownFormatAction.TASK_LIST)
        assertEquals("- [ ] first\n- [ ] second", taskList.text)
    }

    @Test
    fun insertSnippetAtCursor_insertsAndReplacesSelection() {
        val collapsed = TextFieldValue("Hello ", TextRange(6))
        val inserted = insertSnippetAtCursor(collapsed, "Thanks for reporting!")
        assertEquals("Hello Thanks for reporting!", inserted.text)
        assertEquals(TextRange(27), inserted.selection)

        val selected = TextFieldValue("Hello old!", TextRange(6, 9))
        val replaced = insertSnippetAtCursor(selected, "new")
        assertEquals("Hello new!", replaced.text)
        assertEquals(TextRange(9), replaced.selection)
    }

    @Test
    fun applyComposerSuggestion_replacesTriggerTokenWithTrailingSpace() {
        val value = TextFieldValue("Please check @ali and #4", TextRange(17))
        val token = detectComposerTrigger(value)!!
        val updated = applyComposerSuggestion(value, token, "@alice")
        assertEquals("Please check @alice and #4", updated.text)
        assertEquals(TextRange(20), updated.selection)

        val atEnd = TextFieldValue("cc @ali", TextRange(7))
        val endToken = detectComposerTrigger(atEnd)!!
        val updatedEnd = applyComposerSuggestion(atEnd, endToken, "@alice")
        assertEquals("cc @alice ", updatedEnd.text)
        assertEquals(TextRange(10), updatedEnd.selection)
    }
}
