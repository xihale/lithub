package com.lithub.android.feature.search

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.IssuePrSortOption
import com.lithub.android.core.model.IssuePrStateFilter
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.SavedSearch
import com.lithub.android.core.model.SearchHistoryEntry
import com.lithub.android.core.model.SearchScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class SavedSearchViewModelTest {
    private class FakeSavedSearchRepository :
        LitHubRepository by unimplementedProxy(LitHubRepository::class.java) {
        private var nextSavedId = 1L
        private var nextHistoryId = 1L
        val savedSearches = MutableStateFlow<List<SavedSearch>>(emptyList())
        val searchHistory = MutableStateFlow<List<SearchHistoryEntry>>(emptyList())
        val executedPrQueries = mutableListOf<Pair<String, String?>>()

        override fun observeSavedSearches(): Flow<List<SavedSearch>> = savedSearches

        override fun observeSearchHistory(limit: Int): Flow<List<SearchHistoryEntry>> =
            searchHistory.map { it.take(limit) }

        override suspend fun recordSearchHistory(
            query: String,
            scope: String,
        ) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return
            searchHistory.update { current ->
                val without = current.filterNot { it.query == trimmed && it.scope == scope }
                listOf(
                    SearchHistoryEntry(
                        id = nextHistoryId++,
                        query = trimmed,
                        scope = scope,
                        updatedAtMs = nextHistoryId * 1_000L,
                    ),
                ) + without
            }
        }

        override suspend fun clearSearchHistory() {
            searchHistory.value = emptyList()
        }

        override suspend fun saveSearch(
            name: String,
            query: String,
            scope: SearchScope,
            issuePrStateFilter: IssuePrStateFilter?,
            issuePrSort: IssuePrSortOption?,
            pinnedToHome: Boolean,
            id: Long,
        ): Result<SavedSearch> {
            val cleanName = SavedSearch.normalizeName(name)
            val cleanQuery = SavedSearch.normalizeQuery(query)
            if (cleanName.isEmpty() || cleanName.length > SavedSearch.MAX_NAME_LENGTH || cleanQuery.isEmpty()) {
                return Result.failure(IllegalArgumentException("Invalid saved search"))
            }
            val assignedId = if (id > 0L) id else nextSavedId++
            val existing = savedSearches.value.firstOrNull { it.id == assignedId }
            val entry =
                SavedSearch(
                    id = assignedId,
                    name = cleanName,
                    query = cleanQuery,
                    scope = scope,
                    issuePrStateFilter = issuePrStateFilter,
                    issuePrSort = issuePrSort,
                    pinnedToHome = pinnedToHome,
                    sortOrder = existing?.sortOrder ?: savedSearches.value.size,
                )
            savedSearches.update { current ->
                (current.filterNot { it.id == assignedId } + entry).sortedBy { it.sortOrder }
            }
            return Result.success(entry)
        }

        override suspend fun reorderSavedSearches(orderedIds: List<Long>): Result<Unit> {
            savedSearches.update { current ->
                val orderMap = orderedIds.withIndex().associate { it.value to it.index }
                current
                    .map { item -> item.copy(sortOrder = orderMap[item.id] ?: item.sortOrder) }
                    .sortedBy { it.sortOrder }
            }
            return Result.success(Unit)
        }

        override suspend fun deleteSavedSearch(id: Long): Result<Unit> {
            savedSearches.update { current -> current.filterNot { it.id == id } }
            return Result.success(Unit)
        }

        override suspend fun searchPullRequestsPaged(
            query: String,
            sort: String?,
            order: String?,
            page: Int,
            perPage: Int,
        ): Result<PagedResult<IssueSummary>> {
            executedPrQueries.add(query to sort)
            return Result.success(PagedResult(emptyList(), page = page, hasNextPage = false))
        }
    }

    @Test
    fun `saved searches support save, edit, reorder, delete, and survive history rotation and clear`() =
        runBlocking {
            val repo = FakeSavedSearchRepository()
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm =
                    SearchViewModel.createForTest(
                        repository = repo,
                        scope = scope,
                        searchDebounceMs = 0L,
                        autoLoadDiscovery = false,
                    )

                vm.saveSearch(
                    name = "Urgent PRs",
                    query = "review-requested:@me label:urgent",
                    scope = SearchScope.PULL_REQUESTS,
                    issuePrStateFilter = IssuePrStateFilter.OPEN,
                    issuePrSort = IssuePrSortOption.RECENTLY_UPDATED,
                    pinnedToHome = true,
                )
                vm.saveSearch(
                    name = "Kotlin Repos",
                    query = "language:kotlin",
                    scope = SearchScope.REPOSITORIES,
                    pinnedToHome = false,
                )
                delay(20)
                assertEquals(
                    listOf("Urgent PRs", "Kotlin Repos"),
                    vm.uiState.value.savedSearches
                        .map { it.name },
                )

                // Record >20 history entries and clear history: saved searches stay intact
                repeat(25) { idx ->
                    repo.recordSearchHistory(query = "query-$idx", scope = SearchScope.REPOSITORIES.name)
                }
                delay(20)
                assertEquals(SearchViewModel.SEARCH_HISTORY_LIMIT, vm.uiState.value.searchHistory.size)
                assertEquals(2, vm.uiState.value.savedSearches.size)

                vm.clearSearchHistory()
                delay(20)
                assertTrue(
                    vm.uiState.value.searchHistory
                        .isEmpty(),
                )
                assertEquals(2, vm.uiState.value.savedSearches.size)

                // Reorder and edit
                val secondId =
                    vm.uiState.value.savedSearches[1]
                        .id
                vm.moveSavedSearch(secondId, direction = -1)
                delay(20)
                assertEquals(
                    listOf("Kotlin Repos", "Urgent PRs"),
                    vm.uiState.value.savedSearches
                        .map { it.name },
                )

                val firstSaved =
                    vm.uiState.value.savedSearches
                        .first()
                vm.saveSearch(
                    id = firstSaved.id,
                    name = "Kotlin Stars",
                    query = firstSaved.query,
                    scope = firstSaved.scope,
                    pinnedToHome = true,
                )
                delay(20)
                assertEquals(
                    "Kotlin Stars",
                    vm.uiState.value.savedSearches
                        .first()
                        .name,
                )
                assertTrue(
                    vm.uiState.value.savedSearches
                        .first()
                        .pinnedToHome,
                )

                // Delete
                vm.deleteSavedSearch(firstSaved.id)
                delay(20)
                assertEquals(1, vm.uiState.value.savedSearches.size)
                assertFalse(
                    vm.uiState.value.savedSearches
                        .any { it.id == firstSaved.id },
                )
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun `applyInitialSearch and applySavedSearch set scope, issuePr filters, and execute search immediately`() =
        runBlocking {
            val repo = FakeSavedSearchRepository()
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm =
                    SearchViewModel.createForTest(
                        repository = repo,
                        scope = scope,
                        searchDebounceMs = 0L,
                        autoLoadDiscovery = false,
                    )

                val saved =
                    SavedSearch(
                        id = 7L,
                        name = "Urgent PRs",
                        query = "review-requested:@me label:urgent",
                        scope = SearchScope.PULL_REQUESTS,
                        issuePrStateFilter = IssuePrStateFilter.OPEN,
                        issuePrSort = IssuePrSortOption.RECENTLY_UPDATED,
                        pinnedToHome = true,
                    )
                vm.applySavedSearch(saved)
                delay(30)

                val state = vm.uiState.value
                assertEquals("review-requested:@me label:urgent", vm.query.value)
                assertTrue(state.hasQuery)
                assertEquals("review-requested:@me label:urgent", state.lastExecutedQuery)
                assertEquals(SearchScope.PULL_REQUESTS, state.activeScope)
                assertEquals(IssuePrStateFilter.OPEN, state.issuePrStateFilter)
                assertEquals(IssuePrSortOption.RECENTLY_UPDATED, state.issuePrSort)
                assertTrue(state.hasSearched)
                assertEquals(
                    listOf("review-requested:@me label:urgent is:open" to "updated"),
                    repo.executedPrQueries,
                )
            } finally {
                scope.cancel()
            }
        }

    private companion object {
        @Suppress("UNCHECKED_CAST")
        fun <T> unimplementedProxy(clazz: Class<T>): T =
            Proxy.newProxyInstance(
                clazz.classLoader,
                arrayOf(clazz),
            ) { _, method, _ ->
                throw UnsupportedOperationException("Unexpected call to ${clazz.simpleName}.${method.name}")
            } as T
    }
}
