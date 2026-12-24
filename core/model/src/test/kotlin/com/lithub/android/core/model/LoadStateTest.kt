package com.lithub.android.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoadStateTest {
    @Test
    fun loadingState_hasNoDataOrError() {
        val state: LoadState<List<String>> = LoadState.Loading
        assertTrue(state.isLoading)
        assertFalse(state.isRefreshing)
        assertFalse(state.hasData)
        assertNull(state.dataOrNull)
        assertNull(state.errorMessageOrNull)
    }

    @Test
    fun loadStateOfSuccess_distinguishesContentAndEmpty() {
        val nonEmpty = loadStateOfSuccess(listOf("a", "b")) { it.isEmpty() }
        assertEquals(LoadState.Content(listOf("a", "b"), isRefreshing = false), nonEmpty)
        assertTrue(nonEmpty.hasData)
        assertEquals(listOf("a", "b"), nonEmpty.dataOrNull)
        assertNull(nonEmpty.errorMessageOrNull)

        val empty = loadStateOfSuccess(emptyList<String>()) { it.isEmpty() }
        assertEquals(LoadState.Empty, empty)
        assertFalse(empty.hasData)
        assertNull(empty.dataOrNull)
        assertNull(empty.errorMessageOrNull)
    }

    @Test
    fun toFailure_preservesCachedDataAsStaleContent_orTransitionsToErrorWithoutCache() {
        val fromLoading: LoadState<List<String>> = LoadState.Loading
        assertEquals(LoadState.Error("No internet connection."), fromLoading.toFailure("No internet connection."))

        val fromEmpty: LoadState<List<String>> = LoadState.Empty
        assertEquals(LoadState.Error("Request timed out."), fromEmpty.toFailure("Request timed out."))

        val cached = listOf("cached-1")
        val fromContent: LoadState<List<String>> = LoadState.Content(cached, isRefreshing = true)
        val stale = fromContent.toFailure("No internet connection.")
        assertEquals(
            LoadState.StaleContent(
                data = cached,
                errorMessage = "No internet connection.",
                isRefreshing = false,
            ),
            stale,
        )
        assertTrue(stale.hasData)
        assertEquals(cached, stale.dataOrNull)
        assertEquals("No internet connection.", stale.errorMessageOrNull)
    }

    @Test
    fun toLoadingOrRefreshing_keepsCachedDataVisibleAndClearsStaleError() {
        val fromEmpty: LoadState<List<String>> = LoadState.Empty
        assertEquals(LoadState.Loading, fromEmpty.toLoadingOrRefreshing())

        val fromError: LoadState<List<String>> = LoadState.Error("boom")
        assertEquals(LoadState.Loading, fromError.toLoadingOrRefreshing())

        val stale: LoadState<List<String>> =
            LoadState.StaleContent(
                data = listOf("cached"),
                errorMessage = "No internet connection.",
            )
        val refreshing = stale.toLoadingOrRefreshing()
        assertEquals(LoadState.Content(listOf("cached"), isRefreshing = true), refreshing)
        assertTrue(refreshing.isRefreshing)
        assertNull(refreshing.errorMessageOrNull)
    }
}
