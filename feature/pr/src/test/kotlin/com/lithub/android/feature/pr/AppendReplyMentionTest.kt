package com.lithub.android.feature.pr

import org.junit.Assert.assertEquals
import org.junit.Test

class AppendReplyMentionTest {

    @Test
    fun `blank draft gets mention prefix with trailing space`() {
        assertEquals("@mira ", appendReplyMention("", "mira"))
        assertEquals("@mira ", appendReplyMention("   ", "mira"))
    }

    @Test
    fun `non-blank draft appends mention after trimmed content`() {
        assertEquals("Looks good @mira ", appendReplyMention("Looks good", "mira"))
        assertEquals("Looks good @mira ", appendReplyMention("Looks good   ", "mira"))
    }

    @Test
    fun `existing mention is not duplicated regardless of case`() {
        assertEquals("@mira thanks!", appendReplyMention("@mira thanks!", "mira"))
        assertEquals("Thanks @Mira!", appendReplyMention("Thanks @Mira!", "mira"))
    }

    @Test
    fun `prefix-similar username is not falsely treated as duplicate`() {
        assertEquals("cc @mira2 @mira ", appendReplyMention("cc @mira2", "mira"))
    }

    @Test
    fun `null or blank author returns draft unchanged`() {
        assertEquals("Existing draft", appendReplyMention("Existing draft", null))
        assertEquals("Existing draft", appendReplyMention("Existing draft", "   "))
        assertEquals("", appendReplyMention("", null))
    }
}
