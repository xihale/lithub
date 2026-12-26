package com.lithub.android.feature.today

import com.lithub.android.core.data.TrackedItemsCacheSnapshot
import com.lithub.android.core.designsystem.component.LitHubLoadableSectionState
import com.lithub.android.core.designsystem.component.resolveLoadableSectionState
import com.lithub.android.core.model.TrackedItemSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayTrackedSwrTest {
    private fun sampleItem(number: Int) =
        TrackedItemSummary(
            owner = "alice",
            repo = "lithub",
            number = number,
            title = "Item #$number",
            isPullRequest = false,
            state = "open",
            author = "alice",
            updatedAt = "2026-12-20T00:00:00Z",
        )

    @Test
    fun freshCacheHit_showsItemsImmediatelyAndSkipsNetwork() {
        val cached = listOf(sampleItem(1))
        val transition =
            resolveTrackedCacheTransition(
                snapshot = TrackedItemsCacheSnapshot(items = cached, updatedAtEpochMs = 1_000L, isFresh = true),
                currentVisibleItems = null,
                forceRefresh = false,
            )

        assertEquals(TrackedCacheAction.SHOW_FRESH_SKIP_NETWORK, transition.action)
        assertEquals(cached, transition.items)
        assertFalse(transition.isLoading)
        assertFalse(transition.isRefreshing)
        assertFalse(transition.shouldFetch)
    }

    @Test
    fun staleCacheHit_showsCachedItemsImmediatelyAndRevalidatesInBackground() {
        val cached = listOf(sampleItem(2))
        val transition =
            resolveTrackedCacheTransition(
                snapshot = TrackedItemsCacheSnapshot(items = cached, updatedAtEpochMs = 100L, isFresh = false),
                currentVisibleItems = null,
                forceRefresh = false,
            )

        assertEquals(TrackedCacheAction.SHOW_STALE_AND_REVALIDATE, transition.action)
        assertEquals(cached, transition.items)
        assertFalse(transition.isLoading)
        assertTrue(transition.isRefreshing)
        assertTrue(transition.shouldFetch)
    }

    @Test
    fun coldCacheMiss_setsLoadingTrueAndFetches() {
        val transition =
            resolveTrackedCacheTransition(
                snapshot = null,
                currentVisibleItems = null,
                forceRefresh = false,
            )

        assertEquals(TrackedCacheAction.COLD_MISS_LOAD, transition.action)
        assertNull(transition.items)
        assertTrue(transition.isLoading)
        assertFalse(transition.isRefreshing)
        assertTrue(transition.shouldFetch)
    }

    @Test
    fun forceRefresh_bypassesFreshCacheWithoutWipingVisibleItems() {
        val visible = listOf(sampleItem(3))
        val transition =
            resolveTrackedCacheTransition(
                snapshot = TrackedItemsCacheSnapshot(items = visible, updatedAtEpochMs = 2_000L, isFresh = true),
                currentVisibleItems = visible,
                forceRefresh = true,
            )

        assertEquals(TrackedCacheAction.FORCE_REFRESH_KEEP_VISIBLE, transition.action)
        assertEquals(visible, transition.items)
        assertFalse(transition.isLoading)
        assertTrue(transition.isRefreshing)
        assertTrue(transition.shouldFetch)
    }

    @Test
    fun loadableSectionState_enforcesMutualExclusionAcrossLoadingErrorEmptyAndContent() {
        assertEquals(
            LitHubLoadableSectionState.LOADING,
            resolveLoadableSectionState(isLoading = true, isEmpty = true, errorMessage = null),
        )
        assertEquals(
            LitHubLoadableSectionState.ERROR_EMPTY,
            resolveLoadableSectionState(isLoading = false, isEmpty = true, errorMessage = "No internet connection."),
        )
        assertEquals(
            LitHubLoadableSectionState.CONTENT_WITH_ERROR,
            resolveLoadableSectionState(isLoading = false, isEmpty = false, errorMessage = "No internet connection."),
        )
        assertEquals(
            LitHubLoadableSectionState.EMPTY,
            resolveLoadableSectionState(isLoading = false, isEmpty = true, errorMessage = null),
        )
        assertEquals(
            LitHubLoadableSectionState.CONTENT,
            resolveLoadableSectionState(isLoading = false, isEmpty = false, errorMessage = null),
        )
    }
}
