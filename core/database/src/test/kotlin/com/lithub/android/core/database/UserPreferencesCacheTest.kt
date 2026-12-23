package com.lithub.android.core.database

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.ContributionDay
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKey
import com.lithub.android.core.model.TrackedItemKind
import com.lithub.android.core.model.TrackedItemSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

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

    private fun sampleItem(number: Int, title: String = "Item $number"): TrackedItemSummary =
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

    private fun withStore(name: String, block: suspend (UserPreferencesDataStore, androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>) -> Unit) = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val dataStore = PreferenceDataStoreFactory.create(
                scope = scope,
                produceFile = { File(tempFolder.root, "$name.preferences_pb") },
            )
            val store = UserPreferencesDataStore(dataStore, TokenCrypto(TestKeyProvider()))
            block(store, dataStore)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `clearTransientDataStoreCaches clears caches while preserving widget and user config`() = withStore("clear_transient") { store, dataStore ->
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
    fun `clearAuthSession clears transient caches and manual tracked state`() = withStore("clear_auth") { store, dataStore ->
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
    fun `scoped tracked items cache isolates filters perPage watchedRepos accounts and bounds entries`() = withStore("scoped_tracked") { store, _ ->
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
            store.getCachedTrackedItems(TrackedFilter.ASSIGNED, TrackedItemKind.ALL, perPage = 20, accountKey = acctA)?.items?.single()?.title,
        )
        assertEquals(
            "Widget 10",
            store.getCachedTrackedItems(TrackedFilter.ASSIGNED, TrackedItemKind.ALL, perPage = 10, accountKey = acctA)?.items?.single()?.title,
        )
        assertEquals(
            "Authored PR",
            store.getCachedTrackedItems(TrackedFilter.AUTHORED, TrackedItemKind.PR, perPage = 20, accountKey = acctA)?.items?.single()?.title,
        )
        assertEquals(
            "Bob private",
            store.getCachedTrackedItems(TrackedFilter.ASSIGNED, TrackedItemKind.ALL, perPage = 20, accountKey = acctB)?.items?.single()?.title,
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
            store.getCachedTrackedItems(TrackedFilter.ASSIGNED, TrackedItemKind.ALL, perPage = 20, accountKey = acctA),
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
    fun `widget tracked and spotlight caches enforce account scoping and clearWidgetRepo`() = withStore("widget_caches") { store, dataStore ->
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
    fun `saveWidgetSpotlightCache strips readmePreview before persisting to DataStore`() = withStore("widget_spotlight_strip_readme") { store, dataStore ->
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
}
