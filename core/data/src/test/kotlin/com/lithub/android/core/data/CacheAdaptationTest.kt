package com.lithub.android.core.data

import com.lithub.android.core.database.CacheKeyBuilders
import com.lithub.android.core.database.MaintainedReposCacheEntry
import com.lithub.android.core.database.NotificationDao
import com.lithub.android.core.database.NotificationEntity
import com.lithub.android.core.database.NotificationFlagProjection
import com.lithub.android.core.database.PendingPkceSession
import com.lithub.android.core.database.RepoDao
import com.lithub.android.core.database.RepoEntity
import com.lithub.android.core.database.RepoSummaryProjection
import com.lithub.android.core.database.TrackedItemsCacheEntry
import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKey
import com.lithub.android.core.model.TrackedItemKind
import com.lithub.android.core.model.TrackedItemSummary
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubOwnerDto
import com.lithub.android.core.network.GitHubRepoDto
import com.lithub.android.core.network.GitHubSearchIssueItemDto
import com.lithub.android.core.network.GitHubSearchIssuesResponseDto
import com.lithub.android.core.network.RepoPermissionsDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger

class CacheAdaptationTest {
    private class NoOpRepoDao : RepoDao {
        private val state = MutableStateFlow<List<RepoEntity>>(emptyList())

        override fun observeAll(): Flow<List<RepoEntity>> = state

        override fun observeAllSummaries(): Flow<List<RepoSummaryProjection>> =
            state.map { list -> list.map { it.toSummaryProjection() } }

        override fun observeCount(): Flow<Int> = state.map { it.size }

        override fun observeTopSummaries(limit: Int): Flow<List<RepoSummaryProjection>> =
            state.map { list -> list.take(limit).map { it.toSummaryProjection() } }

        override fun observeByFullName(
            owner: String,
            name: String,
        ): Flow<RepoEntity?> = flowOf(null)

        override suspend fun getAllOnce(): List<RepoEntity> = state.value

        override suspend fun getByFullName(
            owner: String,
            name: String,
        ): RepoEntity? = null

        override suspend fun upsertAll(repos: List<RepoEntity>) {}

        override suspend fun toggleStar(repoId: String) {}

        override suspend fun clearAllPinned() {}

        override suspend fun unpinNotIn(pinnedIds: List<String>) {}

        override suspend fun pinIds(pinnedIds: List<String>) {}

        override suspend fun count(): Int = 0

        override suspend fun deleteAll() {
            state.value = emptyList()
        }
    }

    private class NoOpNotificationDao : NotificationDao {
        private val state = MutableStateFlow<List<NotificationEntity>>(emptyList())

        override fun observeAll(): Flow<List<NotificationEntity>> = state

        override fun observeUnreadCount(): Flow<Int> = state.map { list -> list.count { it.isUnread && !it.isDone } }

        override suspend fun getAllOnce(): List<NotificationEntity> = state.value

        override suspend fun getFlagsByIds(ids: List<String>): List<NotificationFlagProjection> = emptyList()

        override suspend fun upsertAll(notifications: List<NotificationEntity>) {}

        override suspend fun markDone(id: String) {}

        override suspend fun unmarkDone(id: String) {}

        override suspend fun toggleSaved(id: String) {}

        override suspend fun markRead(id: String) {}

        override suspend fun markUnread(id: String) {}

        override suspend fun markDoneIds(ids: List<String>) {}

        override suspend fun markReadIds(ids: List<String>) {}

        override suspend fun markUnreadIds(ids: List<String>) {}

        override suspend fun toggleSavedIds(ids: List<String>) {}

        override suspend fun markAllRead() {}

        override suspend fun count(): Int = 0

        override suspend fun deleteAll() {
            state.value = emptyList()
        }
    }

    private class InMemoryPrefs(
        initialAccountKey: String = "github.com/alice",
    ) : UserPreferencesStore {
        private val accountKeyFlow = MutableStateFlow<String?>(initialAccountKey)
        override val activeAccountKey: StateFlow<String?> = accountKeyFlow
        override val oauthClientIdFlow: Flow<String?> = flowOf(null)
        override val cachedUserFlow: Flow<GitHubUser?> = flowOf(GitHubUser("alice", "Alice", ""))
        override val themeMode: Flow<ThemeMode> = flowOf(ThemeMode.LIGHT)

        override fun observeCodeTheme(): Flow<CodeTheme> = flowOf(CodeTheme.VITESSE)

        override suspend fun setThemeMode(mode: ThemeMode) {}

        override suspend fun setCodeTheme(theme: CodeTheme) {}

        override suspend fun getAccessToken(): String = "tok"

        override suspend fun setAccessToken(token: String?) {}

        override suspend fun setOAuthClientId(clientId: String?) {}

        override suspend fun setCachedUser(user: GitHubUser?) {}

        override suspend fun getPendingPkceSession(): PendingPkceSession? = null

        override suspend fun setPendingPkceSession(session: PendingPkceSession?) {}

        override suspend fun clearAuthSession() {
            clearTransientDataStoreCaches()
        }

        var maintainedCache: MaintainedReposCacheEntry? = null
        val trackedCaches = mutableMapOf<String, TrackedItemsCacheEntry>()
        private val trackedCachesFlow = MutableStateFlow<Map<String, TrackedItemsCacheEntry>>(emptyMap())
        val manualItems = MutableStateFlow<List<TrackedItemKey>>(emptyList())
        val watchedRepos = MutableStateFlow<List<String>>(emptyList())
        var transientClearCount: Int = 0

        fun switchActiveAccount(key: String) {
            accountKeyFlow.value = key
        }

        override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = manualItems

        override suspend fun setManualTrackedItems(items: List<TrackedItemKey>) {
            manualItems.value = items
        }

        override val trackedWatchedReposFlow: Flow<List<String>> = watchedRepos

        override suspend fun getTrackedWatchedRepos(): List<String> = watchedRepos.value

        override suspend fun saveTrackedWatchedRepos(repos: List<String>) {
            watchedRepos.value = repos
        }

        override suspend fun getMaintainedReposCache(accountKey: String): MaintainedReposCacheEntry? =
            maintainedCache?.takeIf { it.accountKey.equals(accountKey, ignoreCase = true) }

        override suspend fun saveMaintainedReposCache(
            accountKey: String,
            repos: List<RepoSummary>,
            updatedAtEpochMs: Long,
        ) {
            maintainedCache = MaintainedReposCacheEntry(accountKey, updatedAtEpochMs, repos)
        }

        override fun observeCachedTrackedItemsEntry(
            filter: TrackedFilter,
            kind: TrackedItemKind,
            watchedRepos: List<String>,
            perPage: Int,
            accountKey: String?,
        ): Flow<TrackedItemsCacheEntry?> =
            trackedCachesFlow.map { entries ->
                val acct = accountKey ?: accountKeyFlow.value ?: "default"
                val key = CacheKeyBuilders.trackedItemsKey(acct, filter, kind, watchedRepos, perPage)
                entries[key]?.takeIf { it.accountKey.equals(acct, ignoreCase = true) }
            }

        override suspend fun getCachedTrackedItems(
            filter: TrackedFilter,
            kind: TrackedItemKind,
            watchedRepos: List<String>,
            perPage: Int,
            accountKey: String?,
        ): TrackedItemsCacheEntry? {
            val acct = accountKey ?: accountKeyFlow.value ?: "default"
            val key = CacheKeyBuilders.trackedItemsKey(acct, filter, kind, watchedRepos, perPage)
            return trackedCaches[key]?.takeIf { it.accountKey.equals(acct, ignoreCase = true) }
        }

        override suspend fun saveCachedTrackedItems(
            filter: TrackedFilter,
            kind: TrackedItemKind,
            watchedRepos: List<String>,
            perPage: Int,
            items: List<TrackedItemSummary>,
            accountKey: String?,
            updatedAtEpochMs: Long,
        ) {
            val acct = accountKey ?: accountKeyFlow.value ?: "default"
            val key = CacheKeyBuilders.trackedItemsKey(acct, filter, kind, watchedRepos, perPage)
            trackedCaches[key] =
                TrackedItemsCacheEntry(
                    accountKey = acct,
                    filter = filter,
                    kind = kind,
                    watchedReposKey = CacheKeyBuilders.watchedReposHash(watchedRepos),
                    perPage = perPage,
                    updatedAtEpochMs = updatedAtEpochMs,
                    items = items,
                )
            trackedCachesFlow.value = trackedCaches.toMap()
        }

        override suspend fun clearTransientDataStoreCaches() {
            transientClearCount++
            maintainedCache = null
            trackedCaches.clear()
            trackedCachesFlow.value = emptyMap()
        }
    }

    private fun fakeApi(handler: (methodName: String, args: Array<Any?>?) -> Any?): GitHubApiService =
        Proxy.newProxyInstance(
            GitHubApiService::class.java.classLoader,
            arrayOf(GitHubApiService::class.java),
        ) { _, method, args -> handler(method.name, args) } as GitHubApiService

    private fun repoDto(
        id: Long,
        name: String,
    ): GitHubRepoDto =
        GitHubRepoDto(
            id = id,
            name = name,
            fullName = "alice/$name",
            owner = GitHubOwnerDto("alice"),
            description = null,
            language = "Kotlin",
            stargazersCount = 1,
            subscribersCount = 1,
            forksCount = 0,
            openIssuesCount = 0,
            defaultBranch = "main",
            private = false,
            updatedAt = "2026-12-20T00:00:00Z",
            permissions = RepoPermissionsDto(admin = true, maintain = true, push = true, pull = true),
        )

    private fun issueDto(
        number: Int,
        title: String,
    ): GitHubSearchIssueItemDto =
        GitHubSearchIssueItemDto(
            id = number.toLong(),
            number = number,
            title = title,
            state = "open",
            user = GitHubOwnerDto(login = "alice", avatarUrl = ""),
            body = "",
            labels = emptyList(),
            createdAt = "2026-12-20T00:00:00Z",
            updatedAt = "2026-12-20T00:00:00Z",
            repositoryUrl = "https://api.github.com/repos/alice/lithub",
        )

    @Test
    fun `fetchMaintainedRepos caches hit, bypasses on forceRefresh, and falls back to stale cache on failure`() =
        runBlocking {
            val prefs = InMemoryPrefs()
            val calls = AtomicInteger(0)
            var failNext = false
            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "getUserRepos" -> {
                            calls.incrementAndGet()
                            if (failNext) throw IOException("offline")
                            listOf(repoDto(1L, "repo-${calls.get()}"))
                        }
                        else -> throw UnsupportedOperationException(methodName)
                    }
                }
            val repo = DefaultLitHubRepository(NoOpRepoDao(), NoOpNotificationDao(), prefs, api)

            val first = repo.fetchMaintainedRepos().getOrThrow()
            assertEquals("repo-1", first.single().name)
            assertEquals(1, calls.get())

            // Memory cache hit
            val second = repo.fetchMaintainedRepos().getOrThrow()
            assertEquals("repo-1", second.single().name)
            assertEquals(1, calls.get())

            // Force refresh bypasses memory cache
            val refreshed = repo.fetchMaintainedRepos(forceRefresh = true).getOrThrow()
            assertEquals("repo-2", refreshed.single().name)
            assertEquals(2, calls.get())

            // Simulate process death with stale persisted entry + offline network -> serves stale fallback
            prefs.maintainedCache = prefs.maintainedCache!!.copy(updatedAtEpochMs = 1L)
            failNext = true
            val freshRepo = DefaultLitHubRepository(NoOpRepoDao(), NoOpNotificationDao(), prefs, api)
            val fallback = freshRepo.fetchMaintainedRepos().getOrThrow()
            assertEquals("repo-2", fallback.single().name)
            assertEquals(3, calls.get())
        }

    @Test
    fun `fetchTrackedItems isolates caches by filter, perPage, and account`() =
        runBlocking {
            val prefs = InMemoryPrefs("github.com/alice")
            val calls = AtomicInteger(0)
            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "searchIssuesPaged" -> {
                            val count = calls.incrementAndGet()
                            val query = args?.get(0) as? String ?: ""
                            val perPage = args?.get(3) as? Int ?: 20
                            Response.success(
                                GitHubSearchIssuesResponseDto(
                                    items = listOf(issueDto(count, "$query|pp=$perPage|call=$count")),
                                ),
                            )
                        }
                        else -> throw UnsupportedOperationException(methodName)
                    }
                }
            val repo = DefaultLitHubRepository(NoOpRepoDao(), NoOpNotificationDao(), prefs, api)

            val alice20 =
                repo
                    .fetchTrackedItems(
                        TrackedFilter.ASSIGNED,
                        TrackedItemKind.ALL,
                        perPage =
                        20,
                        persistCache = true,
                    ).getOrThrow()
            val alice10 =
                repo
                    .fetchTrackedItems(
                        TrackedFilter.ASSIGNED,
                        TrackedItemKind.ALL,
                        perPage =
                        10,
                        persistCache = true,
                    ).getOrThrow()
            val aliceAuthored =
                repo
                    .fetchTrackedItems(
                        TrackedFilter.AUTHORED,
                        TrackedItemKind.PR,
                        perPage =
                        20,
                        persistCache = true,
                    ).getOrThrow()

            assertTrue(alice20.single().title.contains("pp=20|call=1"))
            assertTrue(alice10.single().title.contains("pp=10|call=2"))
            assertTrue(aliceAuthored.single().title.contains("author:@me"))
            assertEquals(3, calls.get())

            // Repeat Today call hits cache
            val alice20Cached =
                repo
                    .fetchTrackedItems(
                        TrackedFilter.ASSIGNED,
                        TrackedItemKind.ALL,
                        perPage =
                        20,
                        persistCache = true,
                    ).getOrThrow()
            assertEquals(alice20.single().title, alice20Cached.single().title)
            assertEquals(3, calls.get())

            // Switch account -> must NOT return Alice's cached items
            prefs.switchActiveAccount("github.com/bob")
            val bob20 =
                repo
                    .fetchTrackedItems(
                        TrackedFilter.ASSIGNED,
                        TrackedItemKind.ALL,
                        perPage =
                        20,
                        persistCache = true,
                    ).getOrThrow()
            assertTrue(bob20.single().title.contains("call=4"))
            assertEquals(4, calls.get())

            // clearLocalData clears both memory and persistent transient caches
            repo.clearLocalData()
            assertEquals(1, prefs.transientClearCount)
            assertTrue(prefs.trackedCaches.isEmpty())
        }

    @Test
    fun `getCachedTrackedItemsSnapshot distinguishes cold miss, fresh hit, stale hit, and empty cached list`() =
        runBlocking {
            val prefs = InMemoryPrefs("github.com/alice")
            val calls = AtomicInteger(0)
            var returnEmpty = false
            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "searchIssuesPaged" -> {
                            val count = calls.incrementAndGet()
                            Response.success(
                                GitHubSearchIssuesResponseDto(
                                    items = if (returnEmpty) emptyList() else listOf(issueDto(count, "item-$count")),
                                ),
                            )
                        }
                        else -> throw UnsupportedOperationException(methodName)
                    }
                }
            val repo = DefaultLitHubRepository(NoOpRepoDao(), NoOpNotificationDao(), prefs, api)

            // True cold cache miss -> null
            assertNull(
                repo.getCachedTrackedItemsSnapshot(
                    TrackedFilter.ASSIGNED,
                    TrackedItemKind.ALL,
                    perPage = 15,
                ),
            )
            assertNull(
                repo
                    .observeCachedTrackedItemsSnapshot(
                        TrackedFilter.ASSIGNED,
                        TrackedItemKind.ALL,
                        perPage = 15,
                    ).first(),
            )

            // Fetch & persist -> fresh snapshot with 0 extra network calls on subsequent fetch
            val fetched =
                repo
                    .fetchTrackedItems(
                        TrackedFilter.ASSIGNED,
                        TrackedItemKind.ALL,
                        perPage =
                        15,
                        persistCache = true,
                    ).getOrThrow()
            assertEquals(1, calls.get())
            val freshSnap =
                repo.getCachedTrackedItemsSnapshot(
                    TrackedFilter.ASSIGNED,
                    TrackedItemKind.ALL,
                    perPage = 15,
                )
            assertNotNull(freshSnap)
            assertTrue(freshSnap!!.isFresh)
            assertEquals(fetched.single().title, freshSnap.items.single().title)
            assertEquals(1, calls.get())

            val repeatFresh =
                repo
                    .fetchTrackedItems(
                        TrackedFilter.ASSIGNED,
                        TrackedItemKind.ALL,
                        perPage =
                        15,
                        persistCache = true,
                    ).getOrThrow()
            assertEquals(fetched.single().title, repeatFresh.single().title)
            assertEquals(1, calls.get())

            // Simulate process death with stale persisted entry -> stale snapshot
            val key =
                CacheKeyBuilders.trackedItemsKey(
                    "github.com/alice",
                    TrackedFilter.ASSIGNED,
                    TrackedItemKind.ALL,
                    emptyList(),
                    15,
                )
            prefs.trackedCaches[key] = prefs.trackedCaches[key]!!.copy(updatedAtEpochMs = 1L)
            val coldProcessRepo = DefaultLitHubRepository(NoOpRepoDao(), NoOpNotificationDao(), prefs, api)
            val staleSnap =
                coldProcessRepo.getCachedTrackedItemsSnapshot(
                    TrackedFilter.ASSIGNED,
                    TrackedItemKind.ALL,
                    perPage = 15,
                )
            assertNotNull(staleSnap)
            assertFalse(staleSnap!!.isFresh)
            assertEquals(fetched.single().title, staleSnap.items.single().title)

            // Stale fetch revalidates from network
            val revalidated =
                coldProcessRepo
                    .fetchTrackedItems(
                        TrackedFilter.ASSIGNED,
                        TrackedItemKind.ALL,
                        perPage = 15,
                        persistCache = true,
                    ).getOrThrow()
            assertEquals("item-2", revalidated.single().title)
            assertEquals(2, calls.get())

            // Explicit forceRefresh bypasses fresh cache
            returnEmpty = true
            val forcedEmpty =
                coldProcessRepo
                    .fetchTrackedItems(
                        TrackedFilter.ASSIGNED,
                        TrackedItemKind.ALL,
                        perPage = 15,
                        persistCache = true,
                        forceRefresh = true,
                    ).getOrThrow()
            assertTrue(forcedEmpty.isEmpty())
            assertEquals(3, calls.get())

            // Cached empty list is NOT a cold miss
            val emptySnap =
                coldProcessRepo.getCachedTrackedItemsSnapshot(TrackedFilter.ASSIGNED, TrackedItemKind.ALL, perPage = 15)
            assertNotNull(emptySnap)
            assertTrue(emptySnap!!.isFresh)
            assertTrue(emptySnap.items.isEmpty())
            val observedEmpty =
                coldProcessRepo
                    .observeCachedTrackedItemsSnapshot(
                        TrackedFilter.ASSIGNED,
                        TrackedItemKind.ALL,
                        perPage =
                        15,
                    ).first()
            assertNotNull(observedEmpty)
            assertTrue(observedEmpty!!.items.isEmpty())
        }
}
