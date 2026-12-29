package com.lithub.android.feature.inbox

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.InboxFilterSelection
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.SavedInboxFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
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
                timingConfig = InboxTimingConfig(undoTimeoutMs = 0L, searchDebounceMs = 0L),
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
            val searchQueries = List(SEARCH_UPDATE_COUNT) { i -> "review  repo-${i % 20}  #${100 + i}" }
            val baseline = createBenchmarkHarness(testScheduler, items, searchDebounceMs = 0L)
            val debounced =
                createBenchmarkHarness(
                    testScheduler,
                    items,
                    searchDebounceMs = InboxViewModel.DEFAULT_SEARCH_DEBOUNCE_MS,
                )

            try {
                runCurrent()
                assertEquals(BENCHMARK_ITEM_COUNT, baseline.vm.uiState.value.visibleCount)
                assertEquals(BENCHMARK_ITEM_COUNT, debounced.vm.uiState.value.visibleCount)

                warmupBaseline(baseline.vm)
                val (baselineStage2Delta, baselineElapsedMs) = measureBaselineRapidSearch(baseline.vm, searchQueries)
                val (debouncedStage2Delta, debouncedElapsedMs) =
                    measureDebouncedRapidSearch(debounced.vm, searchQueries)

                assertEquals(SEARCH_UPDATE_COUNT, baselineStage2Delta)
                assertEquals(1, debouncedStage2Delta)
                assertTrue(debouncedStage2Delta < baselineStage2Delta)
                assertEquals(searchQueries.last(), debounced.vm.searchQuery.value)
                assertEquals(searchQueries.last(), debounced.vm.uiState.value.searchQuery)
                assertTrue(debounced.vm.uiState.value.hasSearchQuery)
                assertEquals(baseline.vm.uiState.value.visibleCount, debounced.vm.uiState.value.visibleCount)

                println(
                    "INBOX_SEARCH_DEBOUNCE_BENCHMARK: items=$BENCHMARK_ITEM_COUNT, " +
                        "rapidUpdates=$SEARCH_UPDATE_COUNT, " +
                        "baselineStage2=$baselineStage2Delta (${"%.2f".format(baselineElapsedMs)}ms), " +
                        "debouncedStage2=$debouncedStage2Delta (${"%.2f".format(debouncedElapsedMs)}ms)",
                )
            } finally {
                baseline.close()
                debounced.close()
            }
        }

    private class BenchmarkHarness(
        val vm: InboxViewModel,
        val scope: CoroutineScope,
        val collector: Job,
    ) {
        fun close() {
            collector.cancel()
            scope.cancel()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun createBenchmarkHarness(
        testScheduler: TestCoroutineScheduler,
        items: List<NotificationItem>,
        searchDebounceMs: Long,
    ): BenchmarkHarness {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher)
        val vm =
            InboxViewModel(
                repository = BenchmarkInboxRepository(items),
                customScope = scope,
                computeDispatcher = dispatcher,
                timingConfig = InboxTimingConfig(undoTimeoutMs = 0L, searchDebounceMs = searchDebounceMs),
            )
        val collector = scope.launch { vm.uiState.collect {} }
        return BenchmarkHarness(vm = vm, scope = scope, collector = collector)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun TestScope.warmupBaseline(vm: InboxViewModel) {
        repeat(WARMUP_ITERATIONS) { i ->
            vm.updateSearchQuery("review repo-${i % 10}")
            runCurrent()
        }
        vm.clearSearchQuery()
        runCurrent()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun TestScope.measureBaselineRapidSearch(
        vm: InboxViewModel,
        queries: List<String>,
    ): Pair<Int, Double> {
        val stage1Before = vm.stage1ComputeCount
        val stage2Before = vm.stage2ComputeCount
        val startNs = System.nanoTime()
        queries.forEach { query ->
            vm.updateSearchQuery(query)
            runCurrent()
        }
        val elapsedMs = (System.nanoTime() - startNs) / NANOS_PER_MILLI
        assertEquals(stage1Before, vm.stage1ComputeCount)
        return (vm.stage2ComputeCount - stage2Before) to elapsedMs
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun TestScope.measureDebouncedRapidSearch(
        vm: InboxViewModel,
        queries: List<String>,
    ): Pair<Int, Double> {
        val stage1Before = vm.stage1ComputeCount
        val stage2Before = vm.stage2ComputeCount
        val startNs = System.nanoTime()
        queries.forEachIndexed { index, query ->
            vm.updateSearchQuery(query)
            assertEquals(query, vm.searchQuery.value)
            if (index < queries.lastIndex) {
                advanceTimeBy(RAPID_KEYSTROKE_INTERVAL_MS)
                runCurrent()
                assertEquals(stage2Before, vm.stage2ComputeCount)
            }
        }
        advanceTimeBy(InboxViewModel.DEFAULT_SEARCH_DEBOUNCE_MS)
        runCurrent()
        val elapsedMs = (System.nanoTime() - startNs) / NANOS_PER_MILLI
        assertEquals(stage1Before, vm.stage1ComputeCount)
        return (vm.stage2ComputeCount - stage2Before) to elapsedMs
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
