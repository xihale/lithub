package com.lithub.android.feature.today

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.FollowingFeedPreferences
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.IssuePrSortOption
import com.lithub.android.core.model.IssuePrStateFilter
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.SavedSearch
import com.lithub.android.core.model.SearchScope
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class TodayShortcutsViewModelTest {
    @Test
    fun observesPinnedShortcutsAndRefreshesCountsOnLoadAndPullToRefresh() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val vmScope = CoroutineScope(SupervisorJob() + dispatcher)
            val savedFlow =
                MutableStateFlow(
                    listOf(
                        sampleSavedSearch(id = 1L, name = "Pinned PRs", pinnedToHome = true, sortOrder = 0),
                        sampleSavedSearch(id = 2L, name = "Unpinned", pinnedToHome = false, sortOrder = 1),
                    ),
                )
            val repo = FakeShortcutsRepository(savedFlow)
            val viewModel =
                TodayViewModel(
                    repository = repo,
                    customScope = vmScope,
                    ioDispatcher = dispatcher,
                    computeDispatcher = dispatcher,
                    initialTrackedDelayMs = 0L,
                    initialFollowingDelayMs = 0L,
                )
            val collector = vmScope.launch { viewModel.uiState.collect {} }
            try {
                advanceUntilIdle()

                val state = viewModel.uiState.value
                assertEquals(listOf(1L), state.pinnedShortcuts.map { it.id })
                assertEquals(listOf(1L, 2L), state.allSavedSearches.map { it.id })
                assertEquals(listOf(false), repo.refreshCalls)

                viewModel.refresh()
                advanceUntilIdle()

                assertEquals(listOf(false, true), repo.refreshCalls)
            } finally {
                collector.cancel()
                vmScope.cancel()
            }
        }

    @Test
    fun reorderAndUnpinActionsDelegateToRepository() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val vmScope = CoroutineScope(SupervisorJob() + dispatcher)
            val savedFlow =
                MutableStateFlow(
                    listOf(
                        sampleSavedSearch(id = 10L, name = "First", pinnedToHome = true, sortOrder = 0),
                        sampleSavedSearch(id = 20L, name = "Second", pinnedToHome = true, sortOrder = 1),
                        sampleSavedSearch(id = 30L, name = "Saved Only", pinnedToHome = false, sortOrder = 2),
                    ),
                )
            val repo = FakeShortcutsRepository(savedFlow)
            val viewModel =
                TodayViewModel(
                    repository = repo,
                    customScope = vmScope,
                    ioDispatcher = dispatcher,
                    computeDispatcher = dispatcher,
                    initialTrackedDelayMs = 0L,
                    initialFollowingDelayMs = 0L,
                )
            val collector = vmScope.launch { viewModel.uiState.collect {} }
            try {
                advanceUntilIdle()

                viewModel.openShortcutsSheet()
                assertTrue(viewModel.sheetState.value.isShortcutsSheetOpen)

                viewModel.moveShortcutDown(10L)
                advanceUntilIdle()
                assertEquals(listOf(20L, 10L, 30L), repo.lastReorderedIds)

                viewModel.moveShortcutUp(10L)
                advanceUntilIdle()
                assertEquals(listOf(10L, 20L, 30L), repo.lastReorderedIds)

                viewModel.setShortcutPinned(id = 20L, pinnedToHome = false)
                advanceUntilIdle()
                assertEquals(20L to false, repo.lastPinChange)

                viewModel.dismissShortcutsSheet()
                assertFalse(viewModel.sheetState.value.isShortcutsSheetOpen)
            } finally {
                collector.cancel()
                vmScope.cancel()
            }
        }

    @Test
    fun countRefreshFailureKeepsCachedCountGracefully() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val vmScope = CoroutineScope(SupervisorJob() + dispatcher)
            val savedFlow =
                MutableStateFlow(
                    listOf(
                        sampleSavedSearch(
                            id = 1L,
                            name = "Offline Safe",
                            pinnedToHome = true,
                            sortOrder = 0,
                            lastMatchCount = 42,
                        ),
                    ),
                )
            val repo =
                FakeShortcutsRepository(savedFlow).apply {
                    failCountRefresh = true
                }
            val viewModel =
                TodayViewModel(
                    repository = repo,
                    customScope = vmScope,
                    ioDispatcher = dispatcher,
                    computeDispatcher = dispatcher,
                    initialTrackedDelayMs = 0L,
                    initialFollowingDelayMs = 0L,
                )
            val collector = vmScope.launch { viewModel.uiState.collect {} }
            try {
                advanceUntilIdle()

                val state = viewModel.uiState.value
                assertEquals(42, state.pinnedShortcuts.single().lastMatchCount)
                assertEquals(null, state.error)
            } finally {
                collector.cancel()
                vmScope.cancel()
            }
        }

    @Test
    fun unpinnedSavedSearchesKeepTodayInContentStateForShortcutsManagement() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val vmScope = CoroutineScope(SupervisorJob() + dispatcher)
            val savedFlow =
                MutableStateFlow(
                    listOf(
                        sampleSavedSearch(id = 2L, name = "Unpinned", pinnedToHome = false, sortOrder = 0),
                    ),
                )
            val repo = FakeShortcutsRepository(savedFlow)
            val viewModel =
                TodayViewModel(
                    repository = repo,
                    customScope = vmScope,
                    ioDispatcher = dispatcher,
                    computeDispatcher = dispatcher,
                    initialTrackedDelayMs = 0L,
                    initialFollowingDelayMs = 0L,
                )
            val collector = vmScope.launch { viewModel.uiState.collect {} }
            try {
                advanceUntilIdle()

                val state = viewModel.uiState.value
                assertTrue(state.pinnedShortcuts.isEmpty())
                assertEquals(listOf(2L), state.allSavedSearches.map { it.id })
                assertTrue(state.feedLoadState is com.lithub.android.core.model.LoadState.Content)
            } finally {
                collector.cancel()
                vmScope.cancel()
            }
        }

    @Test
    fun formatShortcutMatchCountFormatsSmallAndLargeNumbers() {
        assertEquals("0", formatShortcutMatchCount(0))
        assertEquals("42", formatShortcutMatchCount(42))
        assertEquals("999", formatShortcutMatchCount(999))
        assertEquals("1k", formatShortcutMatchCount(1_000))
        assertEquals("1.2k", formatShortcutMatchCount(1_250))
        assertEquals("125k", formatShortcutMatchCount(125_400))
    }

    private fun sampleSavedSearch(
        id: Long,
        name: String,
        pinnedToHome: Boolean,
        sortOrder: Int,
        lastMatchCount: Int? = null,
    ): SavedSearch =
        SavedSearch(
            id = id,
            name = name,
            query = "is:open label:bug",
            scope = SearchScope.ISSUES,
            issuePrStateFilter = IssuePrStateFilter.OPEN,
            issuePrSort = IssuePrSortOption.RECENTLY_UPDATED,
            pinnedToHome = pinnedToHome,
            sortOrder = sortOrder,
            lastMatchCount = lastMatchCount,
            lastCountUpdatedAtMs = null,
            createdAtMs = 1_000L,
            updatedAtMs = 1_000L,
        )

    private class FakeShortcutsRepository(
        private val savedFlow: MutableStateFlow<List<SavedSearch>>,
    ) : LitHubRepository by unimplementedRepo {
        val refreshCalls = mutableListOf<Boolean>()
        var lastReorderedIds: List<Long>? = null
        var lastPinChange: Pair<Long, Boolean>? = null
        var failCountRefresh: Boolean = false

        override fun observeActivePullRequests(): Flow<List<PullRequestDetail>> = flowOf(emptyList())

        override fun observeAllRepos(): Flow<List<RepoSummary>> = flowOf(emptyList())

        override fun observePinnedRepoIds(): Flow<List<String>> = flowOf(emptyList())

        override fun observeActivityEvents(): Flow<List<ActivityEvent>> = flowOf(emptyList())

        override fun observeFollowingEvents(): Flow<List<GitHubEventItem>> = flowOf(emptyList())

        override fun observeFollowingFeedPreferences(): Flow<FollowingFeedPreferences> =
            flowOf(FollowingFeedPreferences())

        override fun observeTrackedWatchedRepos(): Flow<List<String>> = flowOf(emptyList())

        override fun observeTrackedFilter(): Flow<TrackedFilter> = flowOf(TrackedFilter.ASSIGNED)

        override fun observeTrackedKind(): Flow<TrackedItemKind> = flowOf(TrackedItemKind.ALL)

        override fun observeCachedTrackedItemsSnapshot(
            filter: TrackedFilter,
            kind: TrackedItemKind,
            watchedReposOverride: List<String>?,
            perPage: Int,
        ) = flowOf(null)

        override suspend fun getCachedTrackedItemsSnapshot(
            filter: TrackedFilter,
            kind: TrackedItemKind,
            watchedReposOverride: List<String>?,
            perPage: Int,
        ) = null

        override suspend fun fetchTrackedItems(
            filter: TrackedFilter,
            kind: TrackedItemKind,
            perPage: Int,
            persistCache: Boolean,
            watchedReposOverride: List<String>?,
            forceRefresh: Boolean,
        ) = Result.success(emptyList<com.lithub.android.core.model.TrackedItemSummary>())

        override suspend fun getReceivedEvents(username: String?): Result<List<GitHubEventItem>> =
            Result.success(emptyList())

        override suspend fun refreshAll(force: Boolean): Result<Unit> = Result.success(Unit)

        override suspend fun <T> withForceRefresh(block: suspend () -> T): T = block()

        override fun observeSavedSearches(): Flow<List<SavedSearch>> = savedFlow

        override fun observePinnedSavedSearches(): Flow<List<SavedSearch>> =
            savedFlow.map { list -> list.filter { it.pinnedToHome } }

        override suspend fun setSavedSearchPinnedToHome(
            id: Long,
            pinnedToHome: Boolean,
        ): Result<Unit> {
            lastPinChange = id to pinnedToHome
            savedFlow.value = savedFlow.value.map { if (it.id == id) it.copy(pinnedToHome = pinnedToHome) else it }
            return Result.success(Unit)
        }

        override suspend fun reorderSavedSearches(orderedIds: List<Long>): Result<Unit> {
            lastReorderedIds = orderedIds
            val byId = savedFlow.value.associateBy { it.id }
            savedFlow.value = orderedIds.mapIndexedNotNull { idx, id -> byId[id]?.copy(sortOrder = idx) }
            return Result.success(Unit)
        }

        override suspend fun refreshPinnedSavedSearchCounts(
            forceRefresh: Boolean,
            ttlMs: Long,
        ): Result<Map<Long, Int>> {
            refreshCalls += forceRefresh
            return if (failCountRefresh) {
                Result.failure(IOException("offline"))
            } else {
                Result.success(emptyMap())
            }
        }
    }

    private companion object {
        val unimplementedRepo: LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                throw UnsupportedOperationException("Unexpected repository call: ${method.name}")
            } as LitHubRepository
    }
}
