package com.lithub.android.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedSearchTest {
    @Test
    fun `normalizeName and normalizeQuery trim surrounding whitespace`() {
        assertEquals("Urgent PRs", SavedSearch.normalizeName("  Urgent PRs \n "))
        assertEquals("is:open is:pr label:urgent", SavedSearch.normalizeQuery("  is:open is:pr label:urgent  "))
    }

    @Test
    fun `defaultNameForQuery truncates to MAX_NAME_LENGTH`() {
        val longQuery = "a".repeat(SavedSearch.MAX_NAME_LENGTH + 15)
        val suggested = SavedSearch.defaultNameForQuery(longQuery)
        assertEquals(SavedSearch.MAX_NAME_LENGTH, suggested.length)
        assertEquals(SavedInboxFilter.MAX_NAME_LENGTH, SavedSearch.MAX_NAME_LENGTH)
    }

    @Test
    fun `supportsIssuePrFilters returns true only for issues and pull requests`() {
        assertTrue(SavedSearch.supportsIssuePrFilters(SearchScope.ISSUES))
        assertTrue(SavedSearch.supportsIssuePrFilters(SearchScope.PULL_REQUESTS))
        assertFalse(SavedSearch.supportsIssuePrFilters(SearchScope.REPOSITORIES))
        assertFalse(SavedSearch.supportsIssuePrFilters(SearchScope.USERS))
        assertFalse(SavedSearch.supportsIssuePrFilters(SearchScope.CODE))
        assertFalse(SavedSearch.supportsIssuePrFilters(SearchScope.COMMITS))
    }

    @Test
    fun `isCountFresh respects TTL window and missing metadata`() {
        val base =
            SavedSearch(
                id = 1L,
                name = "Reviews",
                query = "review-requested:@me",
                scope = SearchScope.PULL_REQUESTS,
                pinnedToHome = true,
                lastMatchCount = 4,
                lastCountUpdatedAtMs = 10_000L,
            )
        assertTrue(base.isCountFresh(nowMs = 10_000L + SavedSearch.COUNT_REFRESH_TTL_MS - 1L))
        assertFalse(base.isCountFresh(nowMs = 10_000L + SavedSearch.COUNT_REFRESH_TTL_MS))
        assertFalse(base.isCountFresh(nowMs = 9_999L))
        assertFalse(base.copy(lastMatchCount = null).isCountFresh(nowMs = 10_001L))
        assertFalse(base.copy(lastCountUpdatedAtMs = null).isCountFresh(nowMs = 10_001L))
    }
}
