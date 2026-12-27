package com.lithub.android.core.database

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.ContributionDay
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKey
import com.lithub.android.core.model.TrackedItemKind
import com.lithub.android.core.model.TrackedItemSummary
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Collections
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlin.system.measureNanoTime

class UserPreferencesCacheTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private class TestKeyProvider(
        private val key: SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey(),
    ) : TokenKeyProvider {
        override fun getExistingKey(): SecretKey = key

        override fun getOrCreateKey(): SecretKey = key

        override fun deleteKey() = Unit
    }

    private fun sampleItem(
        number: Int,
        title: String = "Item $number",
    ): TrackedItemSummary =
        TrackedItemSummary(
            owner = "xihale",
            repo = "lithub",
            number = number,
            title = title,
            state = "OPEN",
            isPullRequest = true,
            author = "octocat",
            updatedAt = "1m ago",
            labels = listOf("bug"),
            commentsCount = 1,
        )

    private fun sampleRepo(name: String = "lithub"): RepoSummary =
        RepoSummary(
            id = "1",
            owner = "xihale",
            name = name,
            description = "GitHub client",
            primaryLanguage = "Kotlin",
            languageColorHex = 0xFFA97BFFL,
            starsCount = 42,
            forksCount = 5,
            openIssuesCount = 3,
            openPrsCount = 1,
            defaultBranch = "main",
            updatedAtRelative = "1m ago",
            isStarred = true,
            isPrivate = false,
            isPinned = false,
        )

    private fun sampleCalendar(total: Int = 10): ContributionCalendar =
        ContributionCalendar(
            totalContributions = total,
            weeks = listOf(listOf(ContributionDay("2026-12-20", count = total, level = 2))),
        )

    private fun withStore(
        name: String,
        decodeObservers: DecodeObservers = DecodeObservers(),
        block: suspend CoroutineScope.(
            UserPreferencesDataStore,
            androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>,
        ) -> Unit,
    ) = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val dataStore =
                PreferenceDataStoreFactory.create(
                    scope = scope,
                    produceFile = { File(tempFolder.root, "$name.preferences_pb") },
                )
            val store = UserPreferencesDataStore(dataStore, TokenCrypto(TestKeyProvider()), decodeObservers)
            block(store, dataStore)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `clearTransientDataStoreCaches clears caches while preserving widget and user config`() =
        withStore("clear_transient") { store, dataStore ->
            val acct = "github.com/octocat"
            store.setWidgetRepo(10, "xihale/lithub")
            store.setWidgetTrackedFilter(20, TrackedFilter.REVIEW_REQUESTED)
            store.setWidgetTrackedKind(20, TrackedItemKind.PR)
            store.saveWidgetTrackedRepos(20, listOf("xihale/lithub"))
            store.setManualTrackedItems(listOf(TrackedItemKey("xihale", "lithub", 7, true)))
            store.saveTrackedWatchedRepos(listOf("xihale/lithub"))

            // Transient caches
            store.saveMaintainedReposCache(acct, listOf(sampleRepo()))
            store.saveCachedTrackedItems(
                filter = TrackedFilter.ASSIGNED,
                kind = TrackedItemKind.ALL,
                perPage = 20,
                items = listOf(sampleItem(1)),
                accountKey = acct,
            )
            store.saveWidgetTrackedCache(20, acct, listOf(sampleItem(2)))
            store.saveWidgetSpotlightCache(10, acct, sampleRepo())
            store.saveCachedContributionCalendarEntry(acct, sampleCalendar(15))
            store.setViewerStarListsCacheJson("{}")
            store.setRepoNodeIdsCacheJson("{}")

            store.clearTransientDataStoreCaches()

            val prefs = dataStore.data.first()
            // Transient keys removed
            assertFalse(prefs.contains(UserPreferencesDataStore.Keys.CACHED_TRACKED_ITEMS_JSON))
            assertFalse(prefs.contains(UserPreferencesDataStore.Keys.MAINTAINED_REPOS_CACHE_JSON))
            assertFalse(prefs.contains(UserPreferencesDataStore.Keys.WIDGET_CONTRIBUTION_CACHE))
            assertFalse(prefs.contains(UserPreferencesDataStore.Keys.VIEWER_STAR_LISTS_CACHE_JSON))
            assertFalse(prefs.contains(UserPreferencesDataStore.Keys.REPO_NODE_IDS_CACHE_JSON))
            assertFalse(prefs.contains(UserPreferencesDataStore.Keys.widgetTrackedCacheKey(20)))
            assertFalse(prefs.contains(UserPreferencesDataStore.Keys.widgetSpotlightCacheKey(10)))

            // Config keys preserved
            assertEquals("xihale/lithub", store.getWidgetRepo(10))
            assertEquals(TrackedFilter.REVIEW_REQUESTED, store.getWidgetTrackedFilter(20))
            assertEquals(TrackedItemKind.PR, store.getWidgetTrackedKind(20))
            assertEquals(listOf("xihale/lithub"), store.getWidgetTrackedRepos(20))
            assertEquals(1, store.observeManualTrackedItems().first().size)
            assertEquals(listOf("xihale/lithub"), store.getTrackedWatchedRepos())
        }

    @Test
    fun `clearAuthSession clears transient caches and manual tracked state`() =
        withStore("clear_auth") { store, dataStore ->
            val acct = "github.com/octocat"
            store.setManualTrackedItems(listOf(TrackedItemKey("xihale", "lithub", 7, true)))
            store.saveTrackedWatchedRepos(listOf("xihale/lithub"))
            store.saveMaintainedReposCache(acct, listOf(sampleRepo()))
            store.saveWidgetTrackedCache(5, acct, listOf(sampleItem(1)))
            store.saveWidgetSpotlightCache(6, acct, sampleRepo())
            store.setWidgetRepo(6, "xihale/lithub")

            store.clearAuthSession()

            val prefs = dataStore.data.first()
            assertFalse(prefs.contains(UserPreferencesDataStore.Keys.MANUAL_TRACKED_ITEMS_JSON))
            assertFalse(prefs.contains(UserPreferencesDataStore.Keys.TRACKED_WATCHED_REPOS_JSON))
            assertFalse(prefs.contains(UserPreferencesDataStore.Keys.MAINTAINED_REPOS_CACHE_JSON))
            assertFalse(prefs.contains(UserPreferencesDataStore.Keys.widgetTrackedCacheKey(5)))
            assertFalse(prefs.contains(UserPreferencesDataStore.Keys.widgetSpotlightCacheKey(6)))
            assertEquals("xihale/lithub", store.getWidgetRepo(6))
        }

    @Test
    fun `scoped tracked items cache isolates filters perPage watchedRepos accounts and bounds entries`() =
        withStore("scoped_tracked") { store, _ ->
            val acctA = "github.com/alice"
            val acctB = "github.com/bob"
            store.saveCachedTrackedItems(
                filter = TrackedFilter.ASSIGNED,
                kind = TrackedItemKind.ALL,
                perPage = 20,
                items = listOf(sampleItem(1, "Today 20")),
                accountKey = acctA,
                updatedAtEpochMs = 1000L,
            )
            store.saveCachedTrackedItems(
                filter = TrackedFilter.ASSIGNED,
                kind = TrackedItemKind.ALL,
                perPage = 10,
                items = listOf(sampleItem(2, "Widget 10")),
                accountKey = acctA,
                updatedAtEpochMs = 1001L,
            )
            store.saveCachedTrackedItems(
                filter = TrackedFilter.AUTHORED,
                kind = TrackedItemKind.PR,
                perPage = 20,
                items = listOf(sampleItem(3, "Authored PR")),
                accountKey = acctA,
                updatedAtEpochMs = 1002L,
            )
            store.saveCachedTrackedItems(
                filter = TrackedFilter.ASSIGNED,
                kind = TrackedItemKind.ALL,
                perPage = 20,
                items = listOf(sampleItem(4, "Bob private")),
                accountKey = acctB,
                updatedAtEpochMs = 1003L,
            )

            assertEquals(
                "Today 20",
                store
                    .getCachedTrackedItems(
                        TrackedFilter.ASSIGNED,
                        TrackedItemKind.ALL,
                        perPage =
                        20,
                        accountKey = acctA,
                    )?.items
                    ?.single()
                    ?.title,
            )
            assertEquals(
                "Widget 10",
                store
                    .getCachedTrackedItems(
                        TrackedFilter.ASSIGNED,
                        TrackedItemKind.ALL,
                        perPage =
                        10,
                        accountKey = acctA,
                    )?.items
                    ?.single()
                    ?.title,
            )
            assertEquals(
                "Authored PR",
                store
                    .getCachedTrackedItems(
                        TrackedFilter.AUTHORED,
                        TrackedItemKind.PR,
                        perPage =
                        20,
                        accountKey = acctA,
                    )?.items
                    ?.single()
                    ?.title,
            )
            assertEquals(
                "Bob private",
                store
                    .getCachedTrackedItems(
                        TrackedFilter.ASSIGNED,
                        TrackedItemKind.ALL,
                        perPage =
                        20,
                        accountKey = acctB,
                    )?.items
                    ?.single()
                    ?.title,
            )

            // Bound check: saving 20 more entries evicts oldest entries
            for (i in 1..20) {
                store.saveCachedTrackedItems(
                    filter = TrackedFilter.MAINTAINED,
                    kind = TrackedItemKind.ALL,
                    watchedRepos = listOf("org/repo-$i"),
                    perPage = 20,
                    items = listOf(sampleItem(100 + i)),
                    accountKey = acctA,
                    updatedAtEpochMs = 2000L + i,
                )
            }
            assertNull(
                store.getCachedTrackedItems(
                    TrackedFilter.ASSIGNED,
                    TrackedItemKind.ALL,
                    perPage = 20,
                    accountKey = acctA,
                ),
            )
            assertNotNull(
                store.getCachedTrackedItems(
                    TrackedFilter.MAINTAINED,
                    TrackedItemKind.ALL,
                    watchedRepos = listOf("org/repo-20"),
                    perPage = 20,
                    accountKey = acctA,
                ),
            )
        }

    @Test
    fun `widget tracked and spotlight caches enforce account scoping and clearWidgetRepo`() =
        withStore("widget_caches") { store, dataStore ->
            // Legacy plain JSON array must be ignored safely
            dataStore.edit { prefs ->
                prefs[UserPreferencesDataStore.Keys.widgetTrackedCacheKey(1)] = "[]"
            }
            assertNull(store.getWidgetTrackedCache(1, "github.com/alice"))

            store.saveWidgetTrackedCache(1, "github.com/alice", listOf(sampleItem(11)))
            assertEquals(1, store.getWidgetTrackedCache(1, "github.com/alice")?.items?.size)
            assertNull(store.getWidgetTrackedCache(1, "github.com/bob"))

            store.setWidgetRepo(7, "xihale/lithub")
            store.saveWidgetSpotlightCache(7, "github.com/alice", sampleRepo("lithub"))
            assertEquals("lithub", store.getWidgetSpotlightCache(7, "github.com/alice")?.repo?.name)
            assertNull(store.getWidgetSpotlightCache(7, "github.com/bob"))

            store.clearWidgetRepo(7)
            assertNull(store.getWidgetRepo(7))
            assertNull(store.getWidgetSpotlightCache(7, "github.com/alice"))
        }

    @Test
    fun `contribution calendar v2 codec validates accountKey and ttl freshness`() {
        val cal = sampleCalendar(total = 25)
        val now = 1_700_000_000_000L
        val encoded = ContributionCalendarCacheCodec.encodeEntry("ghe.corp/octocat", cal, updatedAtEpochMs = now)

        val same = ContributionCalendarCacheCodec.decodeEntry(encoded, "ghe.corp/octocat")
        assertNotNull(same)
        assertEquals(cal, same!!.calendar)
        assertTrue(same.isFresh(ttlMs = 60L * 60_000L, nowMs = now + 10_000L))
        assertFalse(same.isFresh(ttlMs = 60L * 60_000L, nowMs = now + 61L * 60_000L))

        // Different host with same login must NOT match
        assertNull(ContributionCalendarCacheCodec.decodeEntry(encoded, "github.com/octocat"))
        // Legacy plain format is ignored by decodeEntry
        val legacy = ContributionCalendarCacheCodec.encode("octocat", cal)
        assertNull(ContributionCalendarCacheCodec.decodeEntry(legacy, "github.com/octocat"))
        // Legacy decode() still reads v2 by login for backwards compatibility
        assertEquals(cal, ContributionCalendarCacheCodec.decode(encoded, "OctoCat"))
    }

    @Test
    fun `unrelated preference writes do not re-decode or re-emit cached json flows`() {
        val trackedItemsDecodes = AtomicInteger(0)
        val manualTrackedDecodes = AtomicInteger(0)
        val watchedReposDecodes = AtomicInteger(0)
        val observers =
            DecodeObservers(
                onDecodeTrackedItemsMap = { trackedItemsDecodes.incrementAndGet() },
                onDecodeManualTrackedItems = { manualTrackedDecodes.incrementAndGet() },
                onDecodeWatchedRepos = { watchedReposDecodes.incrementAndGet() },
            )

        withStore("unrelated_pref_dedupe", observers) { store, _ ->
            val acct = "github.com/octocat"
            store.saveCachedTrackedItems(
                filter = TrackedFilter.ASSIGNED,
                kind = TrackedItemKind.ALL,
                perPage = 20,
                items = listOf(sampleItem(1, "Tracked PR")),
                accountKey = acct,
                updatedAtEpochMs = 1_000L,
            )
            store.setManualTrackedItems(listOf(TrackedItemKey("xihale", "lithub", 42, isPullRequest = false)))
            store.saveTrackedWatchedRepos(listOf("xihale/lithub", "kotlin/kotlinx.coroutines"))
            store.saveCachedContributionCalendarEntry(acct, sampleCalendar(33))

            val cachedEntryEmissions = AtomicInteger(0)
            val manualEmissions = AtomicInteger(0)
            val watchedEmissions = AtomicInteger(0)
            val initialSignals = List(3) { CompletableDeferred<Unit>() }
            val jobs =
                listOf(
                    launch {
                        store
                            .observeCachedTrackedItemsEntry(
                                filter = TrackedFilter.ASSIGNED,
                                kind = TrackedItemKind.ALL,
                                perPage = 20,
                                accountKey = acct,
                            ).collect {
                                cachedEntryEmissions.incrementAndGet()
                                initialSignals[0].complete(Unit)
                            }
                    },
                    launch {
                        store.observeManualTrackedItems().collect {
                            manualEmissions.incrementAndGet()
                            initialSignals[1].complete(Unit)
                        }
                    },
                    launch {
                        store.trackedWatchedReposFlow.collect {
                            watchedEmissions.incrementAndGet()
                            initialSignals[2].complete(Unit)
                        }
                    },
                )

            try {
                withTimeout(5_000L) {
                    initialSignals.forEach { it.await() }
                }

                val trackedDecodesBefore = trackedItemsDecodes.get()
                val manualDecodesBefore = manualTrackedDecodes.get()
                val watchedDecodesBefore = watchedReposDecodes.get()

                // Mutate multiple unrelated preference keys.
                store.setThemeMode(ThemeMode.DARK)
                store.setDynamicColor(false)
                store.setHapticFeedbackEnabled(false)
                store.setThemeMode(ThemeMode.LIGHT)
                store.setDynamicColor(true)
                store.setHapticFeedbackEnabled(true)

                // Wait until DataStore has flushed the last unrelated write.
                withTimeout(5_000L) {
                    store.themeMode.first { it == ThemeMode.LIGHT }
                    store.hapticFeedbackEnabled.first { it }
                }

                assertEquals(trackedDecodesBefore, trackedItemsDecodes.get())
                assertEquals(manualDecodesBefore, manualTrackedDecodes.get())
                assertEquals(watchedDecodesBefore, watchedReposDecodes.get())

                assertEquals(1, cachedEntryEmissions.get())
                assertEquals(1, manualEmissions.get())
                assertEquals(1, watchedEmissions.get())
            } finally {
                jobs.forEach { it.cancel() }
            }
        }
    }

    @Test
    fun `json decoding flows execute on Dispatchers Default rather than collector thread`() {
        val manualDecodeThreads = Collections.synchronizedList(mutableListOf<String>())
        val watchedDecodeThreads = Collections.synchronizedList(mutableListOf<String>())
        val cachedEntryDecodeThreads = Collections.synchronizedList(mutableListOf<String>())
        val observers =
            DecodeObservers(
                onDecodeManualTrackedItems = { manualDecodeThreads.add(Thread.currentThread().name) },
                onDecodeWatchedRepos = { watchedDecodeThreads.add(Thread.currentThread().name) },
                onDecodeTrackedItemsMap = { cachedEntryDecodeThreads.add(Thread.currentThread().name) },
            )

        val collectorThreadName = "test-main-collector"
        val executor =
            Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, collectorThreadName)
            }
        val mainTestDispatcher = executor.asCoroutineDispatcher()
        try {
            withStore("dispatcher_check", observers) { store, _ ->
                val acct = "github.com/octocat"
                store.setManualTrackedItems(listOf(TrackedItemKey("xihale", "lithub", 9, isPullRequest = true)))
                store.saveTrackedWatchedRepos(listOf("xihale/lithub"))
                store.saveCachedTrackedItems(
                    filter = TrackedFilter.ASSIGNED,
                    kind = TrackedItemKind.ALL,
                    perPage = 20,
                    items = listOf(sampleItem(1)),
                    accountKey = acct,
                    updatedAtEpochMs = 2_000L,
                )

                val collectorThreads = Collections.synchronizedList(mutableListOf<String>())
                val done = List(3) { CompletableDeferred<Unit>() }
                val jobs =
                    listOf(
                        launch(mainTestDispatcher) {
                            store.observeManualTrackedItems().collect {
                                collectorThreads.add(Thread.currentThread().name)
                                done[0].complete(Unit)
                            }
                        },
                        launch(mainTestDispatcher) {
                            store.trackedWatchedReposFlow.collect {
                                collectorThreads.add(Thread.currentThread().name)
                                done[1].complete(Unit)
                            }
                        },
                        launch(mainTestDispatcher) {
                            store
                                .observeCachedTrackedItemsEntry(
                                    filter = TrackedFilter.ASSIGNED,
                                    kind = TrackedItemKind.ALL,
                                    perPage = 20,
                                    accountKey = acct,
                                ).collect {
                                    collectorThreads.add(Thread.currentThread().name)
                                    done[2].complete(Unit)
                                }
                        },
                    )

                try {
                    withTimeout(5_000L) {
                        done.forEach { it.await() }
                    }
                    assertTrue(
                        "Expected collector threads to start with $collectorThreadName, got $collectorThreads",
                        collectorThreads.all { it.startsWith(collectorThreadName) },
                    )
                    assertTrue(manualDecodeThreads.isNotEmpty())
                    assertTrue(watchedDecodeThreads.isNotEmpty())
                    assertTrue(cachedEntryDecodeThreads.isNotEmpty())
                    manualDecodeThreads.forEach { thread ->
                        assertFalse("Decode ran on collector thread: $thread", thread.startsWith(collectorThreadName))
                        assertTrue(
                            "Expected DefaultDispatcher thread, got $thread",
                            thread.contains("DefaultDispatcher"),
                        )
                    }
                    watchedDecodeThreads.forEach { thread ->
                        assertFalse("Decode ran on collector thread: $thread", thread.startsWith(collectorThreadName))
                        assertTrue(
                            "Expected DefaultDispatcher thread, got $thread",
                            thread.contains("DefaultDispatcher"),
                        )
                    }
                    cachedEntryDecodeThreads.forEach { thread ->
                        assertFalse("Decode ran on collector thread: $thread", thread.startsWith(collectorThreadName))
                        assertTrue(
                            "Expected DefaultDispatcher thread, got $thread",
                            thread.contains("DefaultDispatcher"),
                        )
                    }
                } finally {
                    jobs.forEach { it.cancel() }
                }
            }
        } finally {
            mainTestDispatcher.close()
            executor.shutdownNow()
        }
    }

    @Test
    fun `corrupt json strings fall back safely to empty or null`() =
        withStore("corrupt_json_fallback") { store, dataStore ->
            dataStore.edit { prefs ->
                prefs[UserPreferencesDataStore.Keys.MANUAL_TRACKED_ITEMS_JSON] = "{not-valid-json"
                prefs[UserPreferencesDataStore.Keys.TRACKED_WATCHED_REPOS_JSON] = "[broken"
                prefs[UserPreferencesDataStore.Keys.CACHED_TRACKED_ITEMS_JSON] = "{{corrupt"
                prefs[UserPreferencesDataStore.Keys.WIDGET_CONTRIBUTION_CACHE] = "bad-json"
            }

            assertEquals(emptyList<TrackedItemKey>(), store.observeManualTrackedItems().first())
            assertEquals(emptyList<String>(), store.trackedWatchedReposFlow.first())
            assertNull(
                store.getCachedTrackedItems(
                    filter = TrackedFilter.ASSIGNED,
                    kind = TrackedItemKind.ALL,
                    perPage = 20,
                    accountKey = "github.com/octocat",
                ),
            )
            assertNull(
                store
                    .observeCachedTrackedItemsEntry(
                        filter = TrackedFilter.ASSIGNED,
                        kind = TrackedItemKind.ALL,
                        perPage = 20,
                        accountKey = "github.com/octocat",
                    ).first(),
            )
        }

    @Test
    fun `benchmark 16 cached entries 800 items across 100 unrelated preference edits`() {
        val afterDecodeCount = AtomicInteger(0)
        val observers =
            DecodeObservers(
                onDecodeTrackedItemsMap = { afterDecodeCount.incrementAndGet() },
            )

        withStore("benchmark_800_items", observers) { store, dataStore ->
            val acct = "github.com/bench"
            for (entryIndex in 1..TrackedItemsCacheEntry.MAX_PERSISTED_ENTRIES) {
                val items =
                    (1..50).map { itemIdx ->
                        sampleItem(entryIndex * 100 + itemIdx, "Entry $entryIndex Item $itemIdx")
                    }
                store.saveCachedTrackedItems(
                    filter = TrackedFilter.MAINTAINED,
                    kind = TrackedItemKind.ALL,
                    watchedRepos = listOf("org/repo-$entryIndex"),
                    perPage = 50,
                    items = items,
                    accountKey = acct,
                    updatedAtEpochMs = 10_000L + entryIndex,
                )
            }

            val targetWatched = listOf("org/repo-16")
            val targetKey =
                CacheKeyBuilders.trackedItemsKey(
                    accountKey = acct,
                    filter = TrackedFilter.MAINTAINED,
                    kind = TrackedItemKind.ALL,
                    watchedRepos = targetWatched,
                    perPage = 50,
                )

            // Warm-up JVM JSON decoder once.
            val warmEntry =
                store.getCachedTrackedItems(
                    filter = TrackedFilter.MAINTAINED,
                    kind = TrackedItemKind.ALL,
                    watchedRepos = targetWatched,
                    perPage = 50,
                    accountKey = acct,
                )
            assertEquals(50, warmEntry?.items?.size)

            // Measure BEFORE pattern: decode on every DataStore emission before distinctUntilChanged.
            val unrelatedCounterKey = intPreferencesKey("bench_unrelated_counter")
            val beforeDecodeCount = AtomicInteger(0)
            val beforeInitial = CompletableDeferred<Unit>()
            val beforeDone = CompletableDeferred<Unit>()
            val beforeJob =
                launch(Dispatchers.Default) {
                    dataStore.data
                        .map { prefs ->
                            val raw = prefs[UserPreferencesDataStore.Keys.CACHED_TRACKED_ITEMS_JSON]
                            val current = beforeDecodeCount.incrementAndGet()
                            val decoded = CacheEnvelopeCodecs.decodeTrackedItemsMap(raw)[targetKey]
                            if (current == 1) beforeInitial.complete(Unit)
                            if (prefs[unrelatedCounterKey] == 100) {
                                beforeDone.complete(Unit)
                            }
                            decoded
                        }.distinctUntilChanged()
                        .collect { }
                }
            withTimeout(10_000L) { beforeInitial.await() }
            val beforeNs =
                measureNanoTime {
                    for (i in 1..100) {
                        dataStore.edit { prefs ->
                            prefs[unrelatedCounterKey] = i
                        }
                    }
                    withTimeout(30_000L) { beforeDone.await() }
                }
            beforeJob.cancel()

            // Measure AFTER pattern: observeCachedTrackedItemsEntry with pre-decode distinctUntilChanged +
            // flowOn(Default).
            afterDecodeCount.set(0)
            val afterInitial = CompletableDeferred<Unit>()
            val afterJob =
                launch {
                    store
                        .observeCachedTrackedItemsEntry(
                            filter = TrackedFilter.MAINTAINED,
                            kind = TrackedItemKind.ALL,
                            watchedRepos = targetWatched,
                            perPage = 50,
                            accountKey = acct,
                        ).collect {
                            afterInitial.complete(Unit)
                        }
                }
            withTimeout(10_000L) { afterInitial.await() }
            val afterNs =
                measureNanoTime {
                    for (i in 101..200) {
                        dataStore.edit { prefs ->
                            prefs[unrelatedCounterKey] = i
                        }
                    }
                    withTimeout(10_000L) {
                        dataStore.data.map { it[unrelatedCounterKey] }.first { it == 200 }
                    }
                }
            afterJob.cancel()

            val beforeMs = beforeNs / 1_000_000.0
            val afterMs = afterNs / 1_000_000.0
            println(
                "BENCHMARK_RESULT: beforeDecodes=${beforeDecodeCount.get()}, beforeMs=${"%.2f".format(beforeMs)}, " +
                    "afterDecodes=${afterDecodeCount.get()}, afterMs=${"%.2f".format(afterMs)}",
            )

            assertTrue(
                "Expected baseline to decode on every edit, got ${beforeDecodeCount.get()}",
                beforeDecodeCount.get() >= 50,
            )
            assertEquals("Expected only 1 initial decode after deduplication", 1, afterDecodeCount.get())
        }
    }

    @Test
    fun `saveWidgetSpotlightCache strips readmePreview before persisting to DataStore`() =
        withStore("widget_spotlight_strip_readme") { store, dataStore ->
            val largeReadme = "# LitHub\n" + "A".repeat(30_000)
            val repoWithReadme = sampleRepo("lithub").copy(readmePreview = largeReadme)

            store.saveWidgetSpotlightCache(
                appWidgetId = 99,
                accountKey = "github.com/alice",
                repo = repoWithReadme,
                updatedAtEpochMs = 1_700_000_000_000L,
            )

            val decoded = store.getWidgetSpotlightCache(99, "github.com/alice")
            assertNotNull(decoded)
            assertEquals("lithub", decoded!!.repo.name)
            assertEquals("", decoded.repo.readmePreview)

            val rawJson = dataStore.data.first()[UserPreferencesDataStore.Keys.widgetSpotlightCacheKey(99)].orEmpty()
            assertFalse("Raw DataStore payload must not serialize readmePreview blob", rawJson.contains("AAAAA"))
        }

    @Test
    fun `pending tracked widget preset returns fresh preset once and clears after consume`() =
        withStore("pending_tracked_preset_consume") { store, _ ->
            val createdAt = 1_700_000_000_000L
            store.savePendingTrackedWidgetPreset(
                filter = TrackedFilter.MAINTAINED,
                kind = TrackedItemKind.PR,
                createdAtEpochMs = createdAt,
            )

            val consumed =
                store.consumePendingTrackedWidgetPreset(
                    ttlMs = PendingTrackedWidgetPreset.DEFAULT_TTL_MS,
                    nowMs = createdAt + 30_000L,
                )
            assertNotNull(consumed)
            assertEquals(TrackedFilter.MAINTAINED, consumed!!.filter)
            assertEquals(TrackedItemKind.PR, consumed.kind)
            assertEquals(createdAt, consumed.createdAtEpochMs)

            val secondConsume =
                store.consumePendingTrackedWidgetPreset(
                    ttlMs = PendingTrackedWidgetPreset.DEFAULT_TTL_MS,
                    nowMs = createdAt + 31_000L,
                )
            assertNull(secondConsume)
        }

    @Test
    fun `pending tracked widget preset expires after ttl and normalizes review filter kind`() =
        withStore("pending_tracked_preset_expiry") { store, _ ->
            val createdAt = 1_700_000_000_000L
            store.savePendingTrackedWidgetPreset(
                filter = TrackedFilter.PINNED,
                kind = TrackedItemKind.ISSUE,
                createdAtEpochMs = createdAt,
            )

            val expired =
                store.consumePendingTrackedWidgetPreset(
                    ttlMs = PendingTrackedWidgetPreset.DEFAULT_TTL_MS,
                    nowMs = createdAt + PendingTrackedWidgetPreset.DEFAULT_TTL_MS + 1L,
                )
            assertNull(expired)

            store.savePendingTrackedWidgetPreset(
                filter = TrackedFilter.REVIEW_REQUESTED,
                kind = TrackedItemKind.ISSUE,
                createdAtEpochMs = createdAt,
            )
            val normalized =
                store.consumePendingTrackedWidgetPreset(
                    ttlMs = PendingTrackedWidgetPreset.DEFAULT_TTL_MS,
                    nowMs = createdAt + 1_000L,
                )
            assertNotNull(normalized)
            assertEquals(TrackedFilter.REVIEW_REQUESTED, normalized!!.filter)
            assertEquals(TrackedItemKind.PR, normalized.kind)
        }

    @Test
    fun `clearPendingTrackedWidgetPreset removes saved preset`() =
        withStore("pending_tracked_preset_clear") { store, _ ->
            val createdAt = 1_700_000_000_000L
            store.savePendingTrackedWidgetPreset(
                filter = TrackedFilter.MAINTAINED,
                kind = TrackedItemKind.ALL,
                createdAtEpochMs = createdAt,
            )
            store.clearPendingTrackedWidgetPreset()

            val consumed =
                store.consumePendingTrackedWidgetPreset(
                    ttlMs = PendingTrackedWidgetPreset.DEFAULT_TTL_MS,
                    nowMs = createdAt + 1_000L,
                )
            assertNull(consumed)
        }

    @Test
    fun `preload completes readiness signal and updates activeWebBaseUrl state flow`() =
        withStore("preload_readiness_web_base_url") { store, dataStore ->
            store.setActiveEndpoint(
                host = "git.corp.example",
                apiBaseUrl = "https://git.corp.example/api/v3/",
                webBaseUrl = "https://git.corp.example/",
            )
            assertEquals("https://git.corp.example/", store.activeWebBaseUrl.value)

            val freshStore = UserPreferencesDataStore(dataStore, TokenCrypto(TestKeyProvider()))
            assertFalse(freshStore.isPreloadComplete)
            assertEquals("https://github.com/", freshStore.activeWebBaseUrl.value)

            freshStore.awaitPreload()

            assertTrue(freshStore.isPreloadComplete)
            assertEquals("https://git.corp.example/", freshStore.webBaseUrl)
            assertEquals("https://git.corp.example/", freshStore.activeWebBaseUrl.value)
        }
}
