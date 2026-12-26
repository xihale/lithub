package com.lithub.android.feature.pr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SuggestionApplierTest {
    @Test
    fun apply_singleLineReplacement_preservesLfAndTrailingNewline() {
        val original = "line1\nline2\nline3\n"
        val result =
            SuggestionApplier.apply(
                originalContent = original,
                startLine = null,
                endLine = 2,
                suggestedLines = listOf("updated2"),
            )
        assertEquals(
            SuggestionApplyResult.Applied("line1\nupdated2\nline3\n"),
            result,
        )
    }

    @Test
    fun apply_singleLineReplacement_preservesNoTrailingNewline() {
        val original = "line1\nline2\nline3"
        val result =
            SuggestionApplier.apply(
                originalContent = original,
                startLine = null,
                endLine = 3,
                suggestedLines = listOf("updated3"),
            )
        assertEquals(
            SuggestionApplyResult.Applied("line1\nline2\nupdated3"),
            result,
        )
    }

    @Test
    fun apply_multiLineReplacement_replacesRangeWithDifferentLineCount() {
        val original = "a\nb\nc\nd\ne\n"
        val result =
            SuggestionApplier.apply(
                originalContent = original,
                startLine = 2,
                endLine = 4,
                suggestedLines = listOf("x", "y"),
            )
        assertEquals(
            SuggestionApplyResult.Applied("a\nx\ny\ne\n"),
            result,
        )
    }

    @Test
    fun apply_emptySuggestion_deletesTargetedLinesAndPreservesCrlf() {
        val original = "first\r\nsecond\r\nthird\r\nfourth\r\n"
        val result =
            SuggestionApplier.apply(
                originalContent = original,
                startLine = 2,
                endLine = 3,
                suggestedLines = emptyList(),
            )
        assertEquals(
            SuggestionApplyResult.Applied("first\r\nfourth\r\n"),
            result,
        )
    }

    @Test
    fun apply_emptySuggestion_deletingAllLinesReturnsEmptyString() {
        val original = "onlyLine\n"
        val result =
            SuggestionApplier.apply(
                originalContent = original,
                startLine = null,
                endLine = 1,
                suggestedLines = emptyList(),
            )
        assertEquals(
            SuggestionApplyResult.Applied(""),
            result,
        )
    }

    @Test
    fun apply_crlfPreservedWhenExpandingSingleLine() {
        val original = "alpha\r\nbeta\r\ngamma"
        val result =
            SuggestionApplier.apply(
                originalContent = original,
                startLine = null,
                endLine = 2,
                suggestedLines = listOf("beta1", "beta2"),
            )
        assertEquals(
            SuggestionApplyResult.Applied("alpha\r\nbeta1\r\nbeta2\r\ngamma"),
            result,
        )
    }

    @Test
    fun apply_outOfBoundsGuardsReturnOutOfBoundsResult() {
        val original = "one\ntwo\n"

        assertEquals(
            SuggestionApplyResult.OutOfBounds(startLine = 3, endLine = 3, totalLines = 2),
            SuggestionApplier.apply(original, startLine = null, endLine = 3, suggestedLines = listOf("x")),
        )
        assertEquals(
            SuggestionApplyResult.OutOfBounds(startLine = 0, endLine = 1, totalLines = 2),
            SuggestionApplier.apply(original, startLine = 0, endLine = 1, suggestedLines = listOf("x")),
        )
        assertEquals(
            SuggestionApplyResult.OutOfBounds(startLine = 2, endLine = 1, totalLines = 2),
            SuggestionApplier.apply(original, startLine = 2, endLine = 1, suggestedLines = listOf("x")),
        )
        assertEquals(
            SuggestionApplyResult.OutOfBounds(startLine = 1, endLine = 1, totalLines = 0),
            SuggestionApplier.apply("", startLine = null, endLine = 1, suggestedLines = listOf("x")),
        )
    }

    @Test
    fun commitMessageFormatting_defaultsAndCoAuthorTrailer() {
        assertEquals("Update Main.kt", SuggestionApplier.defaultCommitTitle("src/main/kotlin/Main.kt"))
        assertEquals("Update README.md", SuggestionApplier.defaultCommitTitle("README.md"))
        assertNull(SuggestionApplier.buildCoAuthorTrailer(""))
        assertNull(SuggestionApplier.buildCoAuthorTrailer("ghost"))
        assertEquals(
            "Co-authored-by: alice <alice@users.noreply.github.com>",
            SuggestionApplier.buildCoAuthorTrailer("@alice"),
        )

        assertEquals(
            "Update Main.kt\n\nCo-authored-by: alice <alice@users.noreply.github.com>",
            SuggestionApplier.formatCommitMessage(
                title = "  Update Main.kt  ",
                description = "",
                suggestionAuthorLogin = "alice",
            ),
        )

        assertEquals(
            "Fix typo\n\nApply reviewer feedback\n\nCo-authored-by: alice <alice@users.noreply.github.com>",
            SuggestionApplier.formatCommitMessage(
                title = "Fix typo",
                description = "  Apply reviewer feedback  ",
                suggestionAuthorLogin = "alice",
            ),
        )
    }
}
