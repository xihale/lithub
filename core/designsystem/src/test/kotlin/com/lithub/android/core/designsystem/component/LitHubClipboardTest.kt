package com.lithub.android.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LitHubClipboardTest {
    @Test
    fun `sanitizeClipboardPayload returns original text when within limit`() {
        val (payload, truncated) = sanitizeClipboardPayload("https://github.com/xihale/lithub", maxChars = 64)

        assertEquals("https://github.com/xihale/lithub", payload)
        assertFalse(truncated)
    }

    @Test
    fun `sanitizeClipboardPayload returns original text at exact limit`() {
        val text = "a".repeat(16)
        val (payload, truncated) = sanitizeClipboardPayload(text, maxChars = 16)

        assertEquals(text, payload)
        assertFalse(truncated)
    }

    @Test
    fun `sanitizeClipboardPayload clamps text exceeding limit`() {
        val text = "a".repeat(MAX_CLIPBOARD_CHARS + 25)
        val (payload, truncated) = sanitizeClipboardPayload(text)

        assertEquals(MAX_CLIPBOARD_CHARS, payload.length)
        assertTrue(truncated)
    }

    @Test
    fun `sanitizeClipboardPayload treats negative limit as zero`() {
        val (payload, truncated) = sanitizeClipboardPayload("hello", maxChars = -5)

        assertEquals("", payload)
        assertTrue(truncated)
    }

    @Test
    fun `copyToClipboardInternal writes non-sensitive clip with clamped payload`() {
        var writtenLabel: String? = null
        var writtenPayload: String? = null
        var writtenSensitive: Boolean? = null

        val result =
            copyToClipboardInternal(
                clipboard = Any(),
                label = "Gist file",
                text = "abcdefghij",
                maxChars = 6,
                sensitive = false,
            ) { _, label, payload, sensitive ->
                writtenLabel = label
                writtenPayload = payload
                writtenSensitive = sensitive
            }

        assertEquals(ClipboardCopyResult(copied = true, truncated = true), result)
        assertEquals("Gist file", writtenLabel)
        assertEquals("abcdef", writtenPayload)
        assertEquals(false, writtenSensitive)
    }

    @Test
    fun `copyToClipboardInternal preserves sensitive flag when copying sensitive text`() {
        var writtenSensitive: Boolean? = null

        val result =
            copyToClipboardInternal(
                clipboard = Any(),
                label = "logs",
                text = "secret-token",
                sensitive = true,
            ) { _, _, _, sensitive ->
                writtenSensitive = sensitive
            }

        assertEquals(ClipboardCopyResult(copied = true, truncated = false), result)
        assertEquals(true, writtenSensitive)
    }

    @Test
    fun `copyToClipboardInternal returns not copied when ClipboardManager is unavailable`() {
        var writerInvoked = false

        val result =
            copyToClipboardInternal<Any>(
                clipboard = null,
                label = "Repository URL",
                text = "https://github.com/xihale/lithub",
                sensitive = false,
            ) { _, _, _, _ ->
                writerInvoked = true
            }

        assertEquals(ClipboardCopyResult(copied = false, truncated = false), result)
        assertFalse(writerInvoked)
    }

    @Test
    fun `copyToClipboardInternal catches write exceptions and reports failure safely`() {
        val result =
            copyToClipboardInternal(
                clipboard = Any(),
                label = "Commit SHA",
                text = "1234567890",
                maxChars = 7,
                sensitive = false,
            ) { _, _, _, _ ->
                throw SecurityException("Clipboard write denied")
            }

        assertEquals(ClipboardCopyResult(copied = false, truncated = true), result)
    }
}
