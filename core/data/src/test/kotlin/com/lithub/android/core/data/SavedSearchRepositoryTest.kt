package com.lithub.android.core.data

import com.lithub.android.core.database.NotificationDao
import com.lithub.android.core.database.RepoDao
import com.lithub.android.core.database.SavedSearchDao
import com.lithub.android.core.database.SavedSearchEntity
import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.IssuePrSortOption
import com.lithub.android.core.model.IssuePrStateFilter
import com.lithub.android.core.model.SavedSearch
import com.lithub.android.core.model.SearchScope
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubSearchIssuesResponseDto
import com.lithub.android.core.network.GitHubSearchReposResponseDto
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import java.lang.reflect.Proxy
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

class SavedSearchRepositoryTest {
    private class InMemorySavedSearchDao : SavedSearchDao {
        private var nextId = 1L
        private val items = MutableStateFlow<List<SavedSearchEntity>>(emptyList())

        override fun observeAll(): Flow<List<SavedSearchEntity>> =
            items.map { list -> list.sortedWith(compareBy<SavedSearchEntity> { it.sortOrder }.thenBy { it.id }) }

        override fun observePinnedToHome(): Flow<List<SavedSearchEntity>> =
            items.map { list ->
                list
                    .filter { it.pinnedToHome }
                    .sortedWith(compareBy<SavedSearchEntity> { it.sortOrder }.thenBy { it.id })
            }

        override suspend fun getAllOnce(): List<SavedSearchEntity> =
            items.value.sortedWith(compareBy<SavedSearchEntity> { it.sortOrder }.thenBy { it.id })

        override suspend fun getPinnedToHomeOnce(): List<SavedSearchEntity> =
            items.value
                .filter { it.pinnedToHome }
                .sortedWith(compareBy<SavedSearchEntity> { it.sortOrder }.thenBy { it.id })

        override suspend fun getById(id: Long): SavedSearchEntity? = items.value.firstOrNull { it.id == id }

        override suspend fun getMaxSortOrder(): Int = items.value.maxOfOrNull { it.sortOrder } ?: -1

        override suspend fun upsert(entity: SavedSearchEntity): Long {
            val assignedId = if (entity.id > 0L) entity.id else nextId++
            val stored = entity.copy(id = assignedId)
            items.update { current -> current.filterNot { it.id == assignedId } + stored }
            return assignedId
        }

        override suspend fun updateSortOrder(
            id: Long,
            sortOrder: Int,
            updatedAtMs: Long,
        ) {
            items.update { current ->
                current.map { if (it.id == id) it.copy(sortOrder = sortOrder, updatedAtMs = updatedAtMs) else it }
            }
        }

        override suspend fun setPinnedToHome(
            id: Long,
            pinnedToHome: Boolean,
            updatedAtMs: Long,
        ) {
            items.update { current ->
                current.map {
                    if (it.id == id) it.copy(pinnedToHome = pinnedToHome, updatedAtMs = updatedAtMs) else it
                }
            }
        }

        override suspend fun updateMatchCount(
            id: Long,
            lastMatchCount: Int,
            lastCountUpdatedAtMs: Long,
        ) {
            items.update { current ->
                current.map {
                    if (it.id == id) {
                        it.copy(lastMatchCount = lastMatchCount, lastCountUpdatedAtMs = lastCountUpdatedAtMs)
                    } else {
                        it
                    }
                }
            }
        }

        override suspend fun deleteById(id: Long) {
            items.update { current -> current.filterNot { it.id == id } }
        }

        override suspend fun deleteAll() {
            items.value = emptyList()
        }
    }

    private class FakePreferencesStore :
        UserPreferencesStore by unimplementedProxy(UserPreferencesStore::class.java) {
        override val themeMode: Flow<ThemeMode> = MutableStateFlow(ThemeMode.SYSTEM)

        override suspend fun setThemeMode(mode: ThemeMode) = Unit

        override suspend fun setCodeTheme(theme: CodeTheme) = Unit
    }

    private fun createRepository(
        savedSearchDao: SavedSearchDao = InMemorySavedSearchDao(),
        apiService: GitHubApiService = unimplementedProxy(GitHubApiService::class.java),
        clock: () -> Long = { 10_000L },
    ): DefaultLitHubRepository {
        val repoDao =
            object : RepoDao by unimplementedProxy(RepoDao::class.java) {
                override suspend fun deleteAll() = Unit
            }
        val notificationDao =
            object : NotificationDao by unimplementedProxy(NotificationDao::class.java) {
                override suspend fun deleteAll() = Unit
            }
        return DefaultLitHubRepository(
            repoDao = repoDao,
            notificationDao = notificationDao,
            preferences = FakePreferencesStore(),
            apiService = apiService,
            savedSearchDao = savedSearchDao,
            clock = clock,
        )
    }

    @Test
    fun `saveSearch validates name, query, normalizes whitespace, and clears cached count when criteria change`() =
        runBlocking {
            var now = 1_000L
            val dao = InMemorySavedSearchDao()
            val repo = createRepository(savedSearchDao = dao, clock = { now })

            assertTrue(repo.saveSearch(name = "   ", query = "compose", scope = SearchScope.REPOSITORIES).isFailure)
            assertTrue(
                repo
                    .saveSearch(
                        name = "a".repeat(SavedSearch.MAX_NAME_LENGTH + 1),
                        query = "compose",
                        scope = SearchScope.REPOSITORIES,
                    ).isFailure,
            )
            assertTrue(repo.saveSearch(name = "Valid", query = "   ", scope = SearchScope.REPOSITORIES).isFailure)

            val saved =
                repo
                    .saveSearch(
                        name = "  Urgent PRs  ",
                        query = "  review-requested:@me label:urgent  ",
                        scope = SearchScope.PULL_REQUESTS,
                        issuePrStateFilter = IssuePrStateFilter.OPEN,
                        issuePrSort = IssuePrSortOption.RECENTLY_UPDATED,
                        pinnedToHome = true,
                    ).getOrThrow()

            assertEquals("Urgent PRs", saved.name)
            assertEquals("review-requested:@me label:urgent", saved.query)
            assertEquals(SearchScope.PULL_REQUESTS, saved.scope)
            assertEquals(IssuePrStateFilter.OPEN, saved.issuePrStateFilter)
            assertEquals(IssuePrSortOption.RECENTLY_UPDATED, saved.issuePrSort)
            assertTrue(saved.pinnedToHome)

            // Seed cached count
            dao.updateMatchCount(saved.id, lastMatchCount = 9, lastCountUpdatedAtMs = 2_000L)

            // Renaming keeps cached count
            now = 3_000L
            val renamed =
                repo
                    .saveSearch(
                        id = saved.id,
                        name = "Team Urgent PRs",
                        query = saved.query,
                        scope = saved.scope,
                        issuePrStateFilter = saved.issuePrStateFilter,
                        issuePrSort = saved.issuePrSort,
                        pinnedToHome = true,
                    ).getOrThrow()
            assertEquals(9, renamed.lastMatchCount)
            assertEquals(2_000L, renamed.lastCountUpdatedAtMs)

            // Changing query invalidates cached count
            now = 4_000L
            val editedQuery =
                repo
                    .saveSearch(
                        id = saved.id,
                        name = "Team Urgent PRs",
                        query = "review-requested:@me label:p0",
                        scope = saved.scope,
                        issuePrStateFilter = saved.issuePrStateFilter,
                        issuePrSort = saved.issuePrSort,
                        pinnedToHome = true,
                    ).getOrThrow()
            assertNull(editedQuery.lastMatchCount)
            assertNull(editedQuery.lastCountUpdatedAtMs)
        }

    @Test
    fun `reorderSavedSearches, setSavedSearchPinnedToHome, and deleteSavedSearch update streams`() =
        runBlocking {
            val repo = createRepository()
            val first =
                repo
                    .saveSearch(
                        name = "First",
                        query = "kotlin",
                        scope = SearchScope.REPOSITORIES,
                        pinnedToHome = true,
                    ).getOrThrow()
            val second =
                repo
                    .saveSearch(
                        name = "Second",
                        query = "compose",
                        scope = SearchScope.REPOSITORIES,
                        pinnedToHome = true,
                    ).getOrThrow()

            repo.reorderSavedSearches(listOf(second.id, first.id)).getOrThrow()
            assertEquals(listOf(second.id, first.id), repo.observeSavedSearches().first().map { it.id })
            assertEquals(listOf(second.id, first.id), repo.observePinnedSavedSearches().first().map { it.id })

            repo.setSavedSearchPinnedToHome(second.id, pinnedToHome = false).getOrThrow()
            assertEquals(listOf(first.id), repo.observePinnedSavedSearches().first().map { it.id })
            assertFalse(
                repo
                    .observeSavedSearches()
                    .first()
                    .first { it.id == second.id }
                    .pinnedToHome,
            )

            repo.deleteSavedSearch(first.id).getOrThrow()
            assertEquals(listOf(second.id), repo.observeSavedSearches().first().map { it.id })
        }

    @Test
    fun `refreshPinnedSavedSearchCounts uses perPage 1, respects TTL, bounds concurrency, and falls back offline`() =
        runBlocking {
            var now = 100_000L
            val recordedQueries = CopyOnWriteArrayList<Pair<String, Int>>()
            val inFlight = AtomicInteger(0)
            val maxInFlight = AtomicInteger(0)
            var failOffline = false

            val api =
                object : GitHubApiService by unimplementedProxy(GitHubApiService::class.java) {
                    override suspend fun searchIssuesPaged(
                        query: String,
                        sort: String?,
                        order: String?,
                        perPage: Int,
                        page: Int,
                    ): Response<GitHubSearchIssuesResponseDto> {
                        if (failOffline) throw IOException("No network")
                        val current = inFlight.incrementAndGet()
                        maxInFlight.updateAndGet { prev -> maxOf(prev, current) }
                        try {
                            delay(20)
                            recordedQueries.add(query to perPage)
                            return Response.success(GitHubSearchIssuesResponseDto(totalCount = 17, items = emptyList()))
                        } finally {
                            inFlight.decrementAndGet()
                        }
                    }

                    override suspend fun searchRepositoriesPaged(
                        query: String,
                        sort: String?,
                        order: String?,
                        perPage: Int,
                        page: Int,
                    ): Response<GitHubSearchReposResponseDto> {
                        if (failOffline) throw IOException("No network")
                        val current = inFlight.incrementAndGet()
                        maxInFlight.updateAndGet { prev -> maxOf(prev, current) }
                        try {
                            delay(20)
                            recordedQueries.add(query to perPage)
                            return Response.success(GitHubSearchReposResponseDto(totalCount = 42, items = emptyList()))
                        } finally {
                            inFlight.decrementAndGet()
                        }
                    }
                }

            val repo = createRepository(apiService = api, clock = { now })
            val prShortcut =
                repo
                    .saveSearch(
                        name = "Urgent PRs",
                        query = "review-requested:@me",
                        scope = SearchScope.PULL_REQUESTS,
                        issuePrStateFilter = IssuePrStateFilter.OPEN,
                        pinnedToHome = true,
                    ).getOrThrow()
            val repoShortcut =
                repo
                    .saveSearch(
                        name = "Kotlin Repos",
                        query = "language:kotlin",
                        scope = SearchScope.REPOSITORIES,
                        pinnedToHome = true,
                    ).getOrThrow()
            val thirdShortcut =
                repo
                    .saveSearch(
                        name = "Android Repos",
                        query = "topic:android",
                        scope = SearchScope.REPOSITORIES,
                        pinnedToHome = true,
                    ).getOrThrow()
            // Unpinned should not be queried
            assertTrue(
                repo
                    .saveSearch(
                        name = "Unpinned",
                        query = "topic:rust",
                        scope = SearchScope.REPOSITORIES,
                        pinnedToHome = false,
                    ).isSuccess,
            )

            val counts = repo.refreshPinnedSavedSearchCounts().getOrThrow()
            assertEquals(17, counts[prShortcut.id])
            assertEquals(42, counts[repoShortcut.id])
            assertEquals(42, counts[thirdShortcut.id])
            assertEquals(3, recordedQueries.size)
            assertTrue(recordedQueries.all { it.second == 1 })
            assertTrue(recordedQueries.any { it.first == "review-requested:@me is:open is:pr" })
            assertTrue("Concurrency should be bounded <= 2, was ${maxInFlight.get()}", maxInFlight.get() <= 2)

            // Within TTL: no additional network calls
            recordedQueries.clear()
            now += SavedSearch.COUNT_REFRESH_TTL_MS - 1_000L
            val cachedCounts = repo.refreshPinnedSavedSearchCounts().getOrThrow()
            assertEquals(17, cachedCounts[prShortcut.id])
            assertTrue(recordedQueries.isEmpty())

            // Past TTL + offline: preserves cached counts without failing
            now += 2_000L
            failOffline = true
            val offlineCounts = repo.refreshPinnedSavedSearchCounts().getOrThrow()
            assertEquals(17, offlineCounts[prShortcut.id])
            assertEquals(42, offlineCounts[repoShortcut.id])
        }

    @Test
    fun `refreshPinnedSavedSearchCounts stops issuing requests when rate limited`() =
        runBlocking {
            val calls = AtomicInteger(0)
            val api =
                object : GitHubApiService by unimplementedProxy(GitHubApiService::class.java) {
                    override suspend fun searchRepositoriesPaged(
                        query: String,
                        sort: String?,
                        order: String?,
                        perPage: Int,
                        page: Int,
                    ): Response<GitHubSearchReposResponseDto> {
                        calls.incrementAndGet()
                        return Response.error(
                            429,
                            "rate limit exceeded".toResponseBody("application/json".toMediaType()),
                        )
                    }
                }
            val repo = createRepository(apiService = api)
            repeat(4) { index ->
                assertTrue(
                    repo
                        .saveSearch(
                            name = "Repo $index",
                            query = "topic:repo$index",
                            scope = SearchScope.REPOSITORIES,
                            pinnedToHome = true,
                        ).isSuccess,
                )
            }

            val result = repo.refreshPinnedSavedSearchCounts().getOrThrow()
            assertTrue(result.isEmpty())
            assertTrue("Expected rate-limit short circuit, calls=${calls.get()}", calls.get() <= 2)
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
