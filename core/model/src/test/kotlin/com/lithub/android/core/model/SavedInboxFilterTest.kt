package com.lithub.android.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedInboxFilterTest {

    @Test
    fun `hasActiveCriteria rejects default ALL with no secondary filters or search query`() {
        assertFalse(
            SavedInboxFilter.hasActiveCriteria(
                baseFilterKey = "ALL",
                repoFullName = null,
                reason = null,
                searchQuery = "",
            ),
        )
        assertFalse(
            SavedInboxFilter.hasActiveCriteria(
                baseFilterKey = "  all  ",
                repoFullName = "   ",
                reason = null,
                searchQuery = "   ",
            ),
        )
        assertTrue(
            SavedInboxFilter.hasActiveCriteria(
                baseFilterKey = "UNREAD",
                repoFullName = null,
                reason = null,
                searchQuery = "",
            ),
        )
        assertTrue(
            SavedInboxFilter.hasActiveCriteria(
                baseFilterKey = "ALL",
                repoFullName = "octocat/hello-world",
                reason = null,
                searchQuery = "",
            ),
        )
        assertTrue(
            SavedInboxFilter.hasActiveCriteria(
                baseFilterKey = "ALL",
                repoFullName = null,
                reason = NotificationReason.REVIEW_REQUESTED,
                searchQuery = "",
            ),
        )
        assertTrue(
            SavedInboxFilter.hasActiveCriteria(
                baseFilterKey = "ALL",
                repoFullName = null,
                reason = null,
                searchQuery = "crash",
            ),
        )
    }

    @Test
    fun `InboxFilterSelection round-trips built-in and preset storage values`() {
        val builtIn = InboxFilterSelection.BuiltIn("review")
        assertEquals("BUILTIN:REVIEW", builtIn.toStorageValue())
        assertEquals(
            InboxFilterSelection.BuiltIn("REVIEW"),
            InboxFilterSelection.fromStorageValue(builtIn.toStorageValue()),
        )

        val preset = InboxFilterSelection.Preset(42L)
        assertEquals("PRESET:42", preset.toStorageValue())
        assertEquals(preset, InboxFilterSelection.fromStorageValue(preset.toStorageValue()))

        assertNull(InboxFilterSelection.fromStorageValue(null))
        assertNull(InboxFilterSelection.fromStorageValue("   "))
        assertNull(InboxFilterSelection.fromStorageValue("PRESET:0"))
        assertNull(InboxFilterSelection.fromStorageValue("PRESET:not-a-number"))
    }
}
