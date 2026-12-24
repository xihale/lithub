package com.lithub.android.core.data

import com.lithub.android.core.model.DiffLineType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiffPatchParserTest {
    @Test
    fun `null empty and blank patches return empty hunks`() {
        assertTrue(parseUnifiedDiffPatch(null).isEmpty())
        assertTrue(parseUnifiedDiffPatch("").isEmpty())
        assertTrue(parseUnifiedDiffPatch("   \n\t  ").isEmpty())
    }

    @Test
    fun `parses single hunk with context deletions additions and line numbers`() {
        val patch =
            """
            @@ -10,5 +10,6 @@ fun greet(name: String) {
             val prefix = "Hello"
            -println(prefix)
            +val message = "${'$'}prefix, ${'$'}name!"
            +println(message)
             return
            }
            """.trimIndent()

        val hunks = parseUnifiedDiffPatch(patch)
        assertEquals(1, hunks.size)

        val hunk = hunks.single()
        assertEquals("@@ -10,5 +10,6 @@ fun greet(name: String) {", hunk.header)
        assertEquals(6, hunk.lines.size)

        // Context line at 10 / 10
        assertEquals(DiffLineType.CONTEXT, hunk.lines[0].type)
        assertEquals(10, hunk.lines[0].oldLineNumber)
        assertEquals(10, hunk.lines[0].newLineNumber)
        assertEquals("""val prefix = "Hello"""", hunk.lines[0].content)

        // Deletion at old 11 / new null
        assertEquals(DiffLineType.DELETE, hunk.lines[1].type)
        assertEquals(11, hunk.lines[1].oldLineNumber)
        assertNull(hunk.lines[1].newLineNumber)
        assertEquals("println(prefix)", hunk.lines[1].content)

        // Addition 1 at old null / new 11
        assertEquals(DiffLineType.ADD, hunk.lines[2].type)
        assertNull(hunk.lines[2].oldLineNumber)
        assertEquals(11, hunk.lines[2].newLineNumber)
        assertEquals("""val message = "${'$'}prefix, ${'$'}name!"""", hunk.lines[2].content)

        // Addition 2 at old null / new 12
        assertEquals(DiffLineType.ADD, hunk.lines[3].type)
        assertNull(hunk.lines[3].oldLineNumber)
        assertEquals(12, hunk.lines[3].newLineNumber)
        assertEquals("println(message)", hunk.lines[3].content)

        // Context line at old 12 / new 13
        assertEquals(DiffLineType.CONTEXT, hunk.lines[4].type)
        assertEquals(12, hunk.lines[4].oldLineNumber)
        assertEquals(13, hunk.lines[4].newLineNumber)
        assertEquals("return", hunk.lines[4].content)
    }

    @Test
    fun `parses multiple hunks and resets line numbers per hunk header`() {
        val patch =
            """
            @@ -1,3 +1,3 @@
             import kotlin.io
            -val a = 1
            +val a = 2
             val b = 3
            @@ -42,2 +42,3 @@ class Foo
             fun bar() {}
            +fun baz() {}
             // end
            """.trimIndent()

        val hunks = parseUnifiedDiffPatch(patch)
        assertEquals(2, hunks.size)

        assertEquals("@@ -1,3 +1,3 @@", hunks[0].header)
        assertEquals(4, hunks[0].lines.size)
        assertEquals(1, hunks[0].lines[0].oldLineNumber)
        assertEquals(2, hunks[0].lines[2].newLineNumber)

        assertEquals("@@ -42,2 +42,3 @@ class Foo", hunks[1].header)
        assertEquals(3, hunks[1].lines.size)
        assertEquals(42, hunks[1].lines[0].oldLineNumber)
        assertEquals(42, hunks[1].lines[0].newLineNumber)
        assertEquals(DiffLineType.ADD, hunks[1].lines[1].type)
        assertNull(hunks[1].lines[1].oldLineNumber)
        assertEquals(43, hunks[1].lines[1].newLineNumber)
        assertEquals(43, hunks[1].lines[2].oldLineNumber)
        assertEquals(44, hunks[1].lines[2].newLineNumber)
    }

    @Test
    fun `ignores no newline at end of file marker and handles single-line hunk headers`() {
        val patch =
            """
            @@ -1 +1 @@
            -old
            \ No newline at end of file
            +new
            \ No newline at end of file
            """.trimIndent()

        val hunks = parseUnifiedDiffPatch(patch)
        assertEquals(1, hunks.size)

        val lines = hunks.single().lines
        assertEquals(2, lines.size)
        assertEquals(DiffLineType.DELETE, lines[0].type)
        assertEquals(1, lines[0].oldLineNumber)
        assertNull(lines[0].newLineNumber)
        assertEquals("old", lines[0].content)

        assertEquals(DiffLineType.ADD, lines[1].type)
        assertNull(lines[1].oldLineNumber)
        assertEquals(1, lines[1].newLineNumber)
        assertEquals("new", lines[1].content)
    }

    @Test
    fun `handles newly added file patch with zero old lines`() {
        val patch =
            """
            @@ -0,0 +1,2 @@
            +line one
            +line two
            """.trimIndent()

        val hunks = parseUnifiedDiffPatch(patch)
        assertEquals(1, hunks.size)
        val lines = hunks.single().lines
        assertEquals(2, lines.size)
        assertEquals(1, lines[0].newLineNumber)
        assertEquals(2, lines[1].newLineNumber)
        assertTrue(lines.all { it.type == DiffLineType.ADD && it.oldLineNumber == null })
    }
}
