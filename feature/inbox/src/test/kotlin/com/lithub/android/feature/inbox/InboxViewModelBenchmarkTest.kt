package com.lithub.android.feature.inbox

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.InboxFilterSelection
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.SavedInboxFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class InboxViewModelBenchmarkTest {
    @Test
    fun benchmark_2000Notifications_50SelectionToggles_and_20SearchUpdates() {
        val items = syntheticNotifications(BENCHMARK_ITEM_COUNT)
        val repo = BenchmarkInboxRepository(items)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val vm =
            InboxViewModel(
                repository = repo,
                customScope = scope,
                computeDispatcher = Dispatchers.Unconfined,
                undoTimeoutMs = 0L,
                searchDebounceMs = 0L,
            )
        val collector = scope.launch { vm.uiState.collect {} }

        try {
            assertEquals(BENCHMARK_ITEM_COUNT, vm.uiState.value.visibleCount)

            // Warmup JIT
            repeat(WARMUP_ITERATIONS) { i ->
                vm.toggleSelection("n-$i")
                vm.updateSearchQuery("review repo-${i % 10}")
            }
            vm.clearSelection()
            vm.clearSearchQuery()

            // Measure 50 selection toggles
            val stage1BeforeSelection = vm.stage1ComputeCount
            val stage2BeforeSelection = vm.stage2ComputeCount
            val selectionStartNs = System.nanoTime()
            repeat(SELECTION_TOGGLE_COUNT) { i ->
                vm.toggleSelection("n-$i")
            }
            val selectionElapsedMs = (System.nanoTime() - selectionStartNs) / NANOS_PER_MILLI
            assertEquals(SELECTION_TOGGLE_COUNT, vm.uiState.value.selectedCount)
            assertEquals(stage1BeforeSelection, vm.stage1ComputeCount)
            assertEquals(stage2BeforeSelection, vm.stage2ComputeCount)
            vm.clearSelection()

            // Measure 20 search query updates
            val stage1BeforeSearch = vm.stage1ComputeCount
            val stage2BeforeSearch = vm.stage2ComputeCount
            val searchQueries =
                List(SEARCH_UPDATE_COUNT) { i ->
                    "review  repo-${i % 20}  #${100 + i}"
                }
            val searchStartNs = System.nanoTime()
            searchQueries.forEach { query ->
                vm.updateSearchQuery(query)
            }
            val searchElapsedMs = (System.nanoTime() - searchStartNs) / NANOS_PER_MILLI
            assertTrue(vm.uiState.value.hasSearchQuery)
            assertEquals(stage1BeforeSearch, vm.stage1ComputeCount)
            assertEquals(stage2BeforeSearch + SEARCH_UPDATE_COUNT, vm.stage2ComputeCount)

            println(
                "INBOX_BENCHMARK: items=$BENCHMARK_ITEM_COUNT, " +
                    "selectionToggles($SELECTION_TOGGLE_COUNT)=${"%.2f".format(selectionElapsedMs)}ms, " +
                    "searchUpdates($SEARCH_UPDATE_COUNT)=${"%.2f".format(searchElapsedMs)}ms",
            )
        } finally {
            collector.cancel()
            scope.cancel()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun benchmark_2000Notifications_20RapidSearchUpdates_baselineVsDebounced() =
        runTest {
            val items = syntheticNotifications(BENCHMARK_ITEM_COUNT)
            val searchQueries =
                List(SEARCH_UPDATE_COUNT) { i ->
                    "review  repo-${i % 20}  #${100 + i}"
                }

            // Baseline: no debounce (searchDebounceMs = 0L) -> 1 Stage 2 compute per keystroke
            val baselineDispatcher = StandardTestDispatcher(testScheduler)
            val baselineScope = CoroutineScope(SupervisorJob() + baselineDispatcher)
            val baselineVm =
                InboxViewModel(
                    repository = BenchmarkInboxRepository(items),
                    customScope = baselineScope,
                    computeDispatcher = baselineDispatcher,
                    undoTimeoutMs = 0L,
                    searchDebounceMs = 0L,
                )
            val baselineCollector = baselineScope.launch { baselineVm.uiState.collect {} }

            // Post-fix: debounced (150ms) -> 1 Stage 2 compute for the entire rapid burst
            val debouncedDispatcher = StandardTestDispatcher(testScheduler)
            val debouncedScope = CoroutineScope(SupervisorJob() + debouncedDispatcher)
            val debouncedVm =
                InboxViewModel(
                    repository = BenchmarkInboxRepository(items),
                    customScope = debouncedScope,
                    computeDispatcher = debouncedDispatcher,
                    undoTimeoutMs = 0L,
                    searchDebounceMs = InboxViewModel.DEFAULT_SEARCH_DEBOUNCE_MS,
                )
            val debouncedCollector = debouncedScope.launch { debouncedVm.uiState.collect {} }

            try {
                runCurrent()
                assertEquals(BENCHMARK_ITEM_COUNT, baselineVm.uiState.value.visibleCount)
                assertEquals(BENCHMARK_ITEM_COUNT, debouncedVm.uiState.value.visibleCount)

                // Warmup JIT
                repeat(WARMUP_ITERATIONS) { i ->
                    baselineVm.updateSearchQuery("review repo-${i % 10}")
                    runCurrent()
                }
                baselineVm.clearSearchQuery()
                runCurrent()

                val baselineStage1Before = baselineVm.stage1ComputeCount
                val baselineStage2Before = baselineVm.stage2ComputeCount
                val baselineStartNs = System.nanoTime()
                searchQueries.forEach { query ->
                    baselineVm.updateSearchQuery(query)
                    runCurrent()
                }
                val baselineElapsedMs = (System.nanoTime() - baselineStartNs) / NANOS_PER_MILLI
                val baselineStage2Delta = baselineVm.stage2ComputeCount - baselineStage2Before

                val debouncedStage1Before = debouncedVm.stage1ComputeCount
                val debouncedStage2Before = debouncedVm.stage2ComputeCount
                val debouncedStartNs = System.nanoTime()
                searchQueries.forEachIndexed { index, query ->
                    debouncedVm.updateSearchQuery(query)
                    assertEquals(query, debouncedVm.searchQuery.value)
                    if (index < searchQueries.lastIndex) {
                        advanceTimeBy(RAPID_KEYSTROKE_INTERVAL_MS)
                        runCurrent()
                        assertEquals(debouncedStage2Before, debouncedVm.stage2ComputeCount)
                    }
                }
                advanceTimeBy(InboxViewModel.DEFAULT_SEARCH_DEBOUNCE_MS)
                runCurrent()
                val debouncedElapsedMs = (System.nanoTime() - debouncedStartNs) / NANOS_PER_MILLI
                val debouncedStage2Delta = debouncedVm.stage2ComputeCount - debouncedStage2Before

                assertEquals(baselineStage1Before, baselineVm.stage1ComputeCount)
                assertEquals(debouncedStage1Before, debouncedVm.stage1ComputeCount)
                assertEquals(SEARCH_UPDATE_COUNT, baselineStage2Delta)
                assertEquals(1, debouncedStage2Delta)
                assertTrue(debouncedStage2Delta < baselineStage2Delta)
                assertEquals(searchQueries.last(), debouncedVm.searchQuery.value)
                assertEquals(searchQueries.last(), debouncedVm.uiState.value.searchQuery)
                assertTrue(debouncedVm.uiState.value.hasSearchQuery)
                assertEquals(baselineVm.uiState.value.visibleCount, debouncedVm.uiState.value.visibleCount)

                println(
                    "INBOX_SEARCH_DEBOUNCE_BENCHMARK: items=$BENCHMARK_ITEM_COUNT, " +
                        "rapidUpdates=$SEARCH_UPDATE_COUNT, " +
                        "baselineStage2=$baselineStage2Delta (${"%.2f".format(baselineElapsedMs)}ms), " +
                        "debouncedStage2=$debouncedStage2Delta (${"%.2f".format(debouncedElapsedMs)}ms)",
                )
            } finally {
                baselineCollector.cancel()
                baselineScope.cancel()
                debouncedCollector.cancel()
                debouncedScope.cancel()
            }
        }

    private fun syntheticNotifications(count: Int): List<NotificationItem> {
        val reasons = NotificationReason.entries
        return List(count) { i ->
            NotificationItem(
                id = "n-$i",
                repoFullName = "org-${i % 5}/repo-${i % 40}",
                title = "Review pull request #$i for module-${i % 15} performance update",
                subjectType = if (i % 2 == 0) "PullRequest" else "Issue",
                subjectNumber = i,
                reason = reasons[i % reasons.size],
                authorLogin = "dev-${i % 50}",
                updatedAtRelative = "${i % 60}m ago",
                isUnread = i % 3 == 0,
                isSaved = i % 7 == 0,
                isDone = false,
            )
        }
    }

    private class BenchmarkInboxRepository(
        initialItems: List<NotificationItem>,
    ) : LitHubRepository by unimplementedRepo {
        private val itemsFlow = MutableStateFlow(initialItems)
        private val promptDismissedFlow = MutableStateFlow(false)
        private val savedFiltersFlow = MutableStateFlow<List<SavedInboxFilter>>(emptyList())
        private val lastSelectedFilterFlow = MutableStateFlow<InboxFilterSelection?>(null)

        override fun observeNotifications(): Flow<List<NotificationItem>> = itemsFlow

        override fun observeInboxNotificationPromptDismissed(): Flow<Boolean> = promptDismissedFlow

        override fun observeSavedInboxFilters(): Flow<List<SavedInboxFilter>> = savedFiltersFlow

        override fun observeLastSelectedInboxFilter(): Flow<InboxFilterSelection?> = lastSelectedFilterFlow
    }

    companion object {
        private const val BENCHMARK_ITEM_COUNT = 2_000
        private const val WARMUP_ITERATIONS = 5
        private const val SELECTION_TOGGLE_COUNT = 50
        private const val SEARCH_UPDATE_COUNT = 20
        private const val RAPID_KEYSTROKE_INTERVAL_MS = 20L
        private const val NANOS_PER_MILLI = 1_000_000.0

        private val unimplementedRepo: LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                error("Unexpected call to LitHubRepository.${method.name}")
            } as LitHubRepository
    }
}
