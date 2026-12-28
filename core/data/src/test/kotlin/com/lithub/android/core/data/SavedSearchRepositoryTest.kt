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
import com.lithub.android.core.network.GitHubSearchCodeResponseDto
import com.lithub.android.core.network.GitHubSearchCommitsResponseDto
import com.lithub.android.core.network.GitHubSearchIssuesResponseDto
import com.lithub.android.core.network.GitHubSearchReposResponseDto
import com.lithub.android.core.network.GitHubSearchUsersResponseDto
import com.lithub.android.core.network.GraphQlRequestDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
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
        val singleMatchCountUpdateCalls = AtomicInteger(0)
        val batchMatchCountUpdateCalls = AtomicInteger(0)

        val totalMatchCountWriteTransactions: Int
            get() = singleMatchCountUpdateCalls.get() + batchMatchCountUpdateCalls.get()

        fun resetWriteCounters() {
            singleMatchCountUpdateCalls.set(0)
            batchMatchCountUpdateCalls.set(0)
        }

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
            singleMatchCountUpdateCalls.incrementAndGet()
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

        override suspend fun updateMatchCounts(
            countsById: Map<Long, Int>,
            lastCountUpdatedAtMs: Long,
        ) {
            if (countsById.isEmpty()) return
            batchMatchCountUpdateCalls.incrementAndGet()
            items.update { current ->
                current.map { entity ->
                    val updatedCount = countsById[entity.id]
                    if (updatedCount != null) {
                        entity.copy(
                            lastMatchCount = updatedCount,
                            lastCountUpdatedAtMs = lastCountUpdatedAtMs,
                        )
                    } else {
                        entity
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

    private suspend fun seedSixEligiblePinnedSearches(repo: DefaultLitHubRepository): List<SavedSearch> =
        listOf(
            repo.saveSearch("Kotlin", "language:kotlin", SearchScope.REPOSITORIES, pinnedToHome = true).getOrThrow(),
            repo
                .saveSearch("Maintainers", "type:user org:jetbrains", SearchScope.USERS, pinnedToHome = true)
                .getOrThrow(),
            repo
                .saveSearch("Open Bugs", "label:bug", SearchScope.ISSUES, IssuePrStateFilter.OPEN, pinnedToHome = true)
                .getOrThrow(),
            repo
                .saveSearch(
                    "Review PRs",
                    "review-requested:@me",
                    SearchScope.PULL_REQUESTS,
                    IssuePrStateFilter.OPEN,
                    pinnedToHome = true,
                ).getOrThrow(),
            repo.saveSearch("Compose", "topic:compose", SearchScope.REPOSITORIES, pinnedToHome = true).getOrThrow(),
            repo
                .saveSearch(
                    "Closed PRs",
                    "author:@me",
                    SearchScope.PULL_REQUESTS,
                    IssuePrStateFilter.CLOSED,
                    pinnedToHome = true,
                ).getOrThrow(),
        )

    private fun createSixSearchGraphQlOnlyApi(
        graphQlRequests: CopyOnWriteArrayList<GraphQlRequestDto>,
        restCalls: AtomicInteger,
    ): GitHubApiService =
        object : GitHubApiService by unimplementedProxy(GitHubApiService::class.java) {
            override suspend fun executeGraphQl(request: GraphQlRequestDto): JsonObject {
                graphQlRequests.add(request)
                return buildJsonObject {
                    putJsonObject("data") {
                        putJsonObject("s0") { put("repositoryCount", 120) }
                        putJsonObject("s1") { put("userCount", 15) }
                        putJsonObject("s2") { put("issueCount", 8) }
                        putJsonObject("s3") { put("issueCount", 23) }
                        putJsonObject("s4") { put("repositoryCount", 45) }
                        putJsonObject("s5") { put("issueCount", 4) }
                    }
                }
            }

            override suspend fun searchRepositoriesPaged(
                query: String,
                sort: String?,
                order: String?,
                perPage: Int,
                page: Int,
            ): Response<GitHubSearchReposResponseDto> {
                restCalls.incrementAndGet()
                error("REST search should not be called when GraphQL succeeds")
            }

            override suspend fun searchIssuesPaged(
                query: String,
                sort: String?,
                order: String?,
                perPage: Int,
                page: Int,
            ): Response<GitHubSearchIssuesResponseDto> {
                restCalls.incrementAndGet()
                error("REST search should not be called when GraphQL succeeds")
            }

            override suspend fun searchUsersPaged(
                query: String,
                sort: String?,
                order: String?,
                perPage: Int,
                page: Int,
            ): Response<GitHubSearchUsersResponseDto> {
                restCalls.incrementAndGet()
                error("REST search should not be called when GraphQL succeeds")
            }
        }

    @Test
    fun `refreshPinnedSavedSearchCounts batches eligible scopes into one GraphQL call and one Room transaction`() =
        runBlocking {
            val dao = InMemorySavedSearchDao()
            val graphQlRequests = CopyOnWriteArrayList<GraphQlRequestDto>()
            val restCalls = AtomicInteger(0)
            val api = createSixSearchGraphQlOnlyApi(graphQlRequests, restCalls)
            val repo = createRepository(savedSearchDao = dao, apiService = api, clock = { 200_000L })
            val searches = seedSixEligiblePinnedSearches(repo)

            val observedEmissions = AtomicInteger(0)
            val collectJob =
                launch(Dispatchers.Unconfined) {
                    repo.observeSavedSearches().collect { observedEmissions.incrementAndGet() }
                }
            try {
                assertEquals(1, observedEmissions.get())
                dao.resetWriteCounters()

                val counts = repo.refreshPinnedSavedSearchCounts().getOrThrow()
                assertEquals(listOf(120, 15, 8, 23, 45, 4), searches.map { counts[it.id] })

                // Regression assertions for N = 6:
                // Before: 6 REST requests (3 waves), 6 single Room writes, 6 observer emissions
                // After:  1 GraphQL request, 0 REST requests, 1 batched Room write, 1 observer emission
                assertEquals("Expected 1 batched GraphQL request for N=6", 1, graphQlRequests.size)
                assertEquals("Expected 0 REST calls when GraphQL succeeds", 0, restCalls.get())
                assertEquals("Expected 0 per-item updateMatchCount calls", 0, dao.singleMatchCountUpdateCalls.get())
                assertEquals(1, dao.batchMatchCountUpdateCalls.get())
                assertEquals("Expected 1 total Room write transaction", 1, dao.totalMatchCountWriteTransactions)
                assertEquals("Expected exactly 1 new observer emission after initial", 2, observedEmissions.get())

                val request = graphQlRequests.single()
                assertTrue(
                    request.query.contains("s0: search(query: \$q0, type: REPOSITORY, first: 1) { repositoryCount }"),
                )
                assertTrue(request.query.contains("s1: search(query: \$q1, type: USER, first: 1) { userCount }"))
                assertTrue(request.query.contains("s2: search(query: \$q2, type: ISSUE, first: 1) { issueCount }"))
                assertTrue(request.query.contains("s3: search(query: \$q3, type: ISSUE, first: 1) { issueCount }"))
                val vars = request.variables!!
                assertEquals("language:kotlin", vars["q0"]?.jsonPrimitive?.content)
                assertEquals("type:user org:jetbrains", vars["q1"]?.jsonPrimitive?.content)
                assertEquals("label:bug is:open is:issue", vars["q2"]?.jsonPrimitive?.content)
                assertEquals("review-requested:@me is:open is:pr", vars["q3"]?.jsonPrimitive?.content)
                assertEquals("topic:compose", vars["q4"]?.jsonPrimitive?.content)
                assertEquals("author:@me is:closed is:pr", vars["q5"]?.jsonPrimitive?.content)
            } finally {
                collectJob.cancel()
            }
        }

    @Test
    fun `refreshPinnedSavedSearchCounts routes CODE and COMMITS to REST and falls back on partial GraphQL errors`() =
        runBlocking {
            val dao = InMemorySavedSearchDao()
            val graphQlRequests = CopyOnWriteArrayList<GraphQlRequestDto>()
            val restRepoQueries = CopyOnWriteArrayList<String>()
            val restCodeQueries = CopyOnWriteArrayList<String>()
            val restCommitQueries = CopyOnWriteArrayList<String>()

            val api =
                object : GitHubApiService by unimplementedProxy(GitHubApiService::class.java) {
                    override suspend fun executeGraphQl(request: GraphQlRequestDto): JsonObject {
                        graphQlRequests.add(request)
                        return buildJsonObject {
                            putJsonObject("data") {
                                putJsonObject("s0") { put("repositoryCount", 99) }
                                // s1 omitted/null due to partial GraphQL error
                                put("s1", JsonNull)
                            }
                            put(
                                "errors",
                                buildJsonArray {
                                    add(
                                        buildJsonObject {
                                            put("message", "Partial search failure for s1")
                                        },
                                    )
                                },
                            )
                        }
                    }

                    override suspend fun searchRepositoriesPaged(
                        query: String,
                        sort: String?,
                        order: String?,
                        perPage: Int,
                        page: Int,
                    ): Response<GitHubSearchReposResponseDto> {
                        restRepoQueries.add(query)
                        return Response.success(GitHubSearchReposResponseDto(totalCount = 77, items = emptyList()))
                    }

                    override suspend fun searchCodePaged(
                        query: String,
                        perPage: Int,
                        page: Int,
                    ): Response<GitHubSearchCodeResponseDto> {
                        restCodeQueries.add(query)
                        return Response.success(GitHubSearchCodeResponseDto(totalCount = 13, items = emptyList()))
                    }

                    override suspend fun searchCommitsPaged(
                        query: String,
                        sort: String?,
                        order: String?,
                        perPage: Int,
                        page: Int,
                    ): Response<GitHubSearchCommitsResponseDto> {
                        restCommitQueries.add(query)
                        return Response.success(GitHubSearchCommitsResponseDto(totalCount = 5, items = emptyList()))
                    }
                }

            val repo = createRepository(savedSearchDao = dao, apiService = api)
            val repoOk =
                repo
                    .saveSearch(
                        name = "Repos OK",
                        query = "topic:android",
                        scope = SearchScope.REPOSITORIES,
                        pinnedToHome = true,
                    ).getOrThrow()
            val repoPartialErr =
                repo
                    .saveSearch(
                        name = "Repos Fallback",
                        query = "topic:kotlin",
                        scope = SearchScope.REPOSITORIES,
                        pinnedToHome = true,
                    ).getOrThrow()
            val codeSearch =
                repo
                    .saveSearch(
                        name = "Code",
                        query = "SavedSearchDao language:kotlin",
                        scope = SearchScope.CODE,
                        pinnedToHome = true,
                    ).getOrThrow()
            val commitSearch =
                repo
                    .saveSearch(
                        name = "Commits",
                        query = "fix: graphql",
                        scope = SearchScope.COMMITS,
                        pinnedToHome = true,
                    ).getOrThrow()

            dao.resetWriteCounters()
            val counts = repo.refreshPinnedSavedSearchCounts().getOrThrow()

            assertEquals(99, counts[repoOk.id])
            assertEquals(77, counts[repoPartialErr.id])
            assertEquals(13, counts[codeSearch.id])
            assertEquals(5, counts[commitSearch.id])

            // GraphQL only received the 2 eligible entries (never CODE or COMMITS)
            assertEquals(1, graphQlRequests.size)
            val vars = graphQlRequests.single().variables!!
            assertEquals(2, vars.size)
            assertEquals("topic:android", vars["q0"]?.jsonPrimitive?.content)
            assertEquals("topic:kotlin", vars["q1"]?.jsonPrimitive?.content)

            // REST handled CODE, COMMITS, and only the single omitted GraphQL alias
            assertEquals(listOf("topic:kotlin"), restRepoQueries)
            assertEquals(listOf("SavedSearchDao language:kotlin"), restCodeQueries)
            assertEquals(listOf("fix: graphql"), restCommitQueries)

            // All 4 counts committed together in 1 Room transaction
            assertEquals(0, dao.singleMatchCountUpdateCalls.get())
            assertEquals(1, dao.batchMatchCountUpdateCalls.get())
        }

    @Test
    fun `refreshPinnedSavedSearchCounts chunks GraphQL requests at 20 aliases and skips writes on empty updates`() =
        runBlocking {
            val dao = InMemorySavedSearchDao()
            val chunkSizes = CopyOnWriteArrayList<Int>()
            var failAll = false

            val api =
                object : GitHubApiService by unimplementedProxy(GitHubApiService::class.java) {
                    override suspend fun executeGraphQl(request: GraphQlRequestDto): JsonObject {
                        if (failAll) throw IOException("Offline")
                        val count = request.variables?.size ?: 0
                        chunkSizes.add(count)
                        return buildJsonObject {
                            putJsonObject("data") {
                                repeat(count) { index ->
                                    putJsonObject("s$index") { put("repositoryCount", index + 1) }
                                }
                            }
                        }
                    }

                    override suspend fun searchRepositoriesPaged(
                        query: String,
                        sort: String?,
                        order: String?,
                        perPage: Int,
                        page: Int,
                    ): Response<GitHubSearchReposResponseDto> {
                        if (failAll) throw IOException("Offline")
                        return Response.success(GitHubSearchReposResponseDto(totalCount = 1, items = emptyList()))
                    }
                }

            val repo = createRepository(savedSearchDao = dao, apiService = api)
            repeat(25) { index ->
                assertTrue(
                    repo
                        .saveSearch(
                            name = "Repo $index",
                            query = "topic:chunk$index",
                            scope = SearchScope.REPOSITORIES,
                            pinnedToHome = true,
                        ).isSuccess,
                )
            }

            dao.resetWriteCounters()
            val counts = repo.refreshPinnedSavedSearchCounts().getOrThrow()
            assertEquals(25, counts.size)
            assertEquals(listOf(20, 5), chunkSizes)
            assertEquals(1, dao.totalMatchCountWriteTransactions)

            // Zero-update refresh (offline + forceRefresh) triggers 0 Room write transactions
            dao.resetWriteCounters()
            failAll = true
            val offlineCounts = repo.refreshPinnedSavedSearchCounts(forceRefresh = true).getOrThrow()
            assertEquals(25, offlineCounts.size)
            assertEquals(0, dao.totalMatchCountWriteTransactions)
        }

    @Test
    fun `refreshPinnedSavedSearchCounts propagates cancellation from GraphQL without falling back`() =
        runBlocking {
            val dao = InMemorySavedSearchDao()
            val restCalls = AtomicInteger(0)
            val api =
                object : GitHubApiService by unimplementedProxy(GitHubApiService::class.java) {
                    override suspend fun executeGraphQl(request: GraphQlRequestDto): JsonObject =
                        throw CancellationException("Cancelled")

                    override suspend fun searchRepositoriesPaged(
                        query: String,
                        sort: String?,
                        order: String?,
                        perPage: Int,
                        page: Int,
                    ): Response<GitHubSearchReposResponseDto> {
                        restCalls.incrementAndGet()
                        return Response.success(GitHubSearchReposResponseDto(totalCount = 1, items = emptyList()))
                    }
                }
            val repo = createRepository(savedSearchDao = dao, apiService = api)
            assertTrue(
                repo
                    .saveSearch(
                        name = "Cancel Me",
                        query = "topic:cancel",
                        scope = SearchScope.REPOSITORIES,
                        pinnedToHome = true,
                    ).isSuccess,
            )

            dao.resetWriteCounters()
            var cancelled = false
            try {
                repo.refreshPinnedSavedSearchCounts()
            } catch (_: CancellationException) {
                cancelled = true
            }
            assertTrue("Expected CancellationException to propagate", cancelled)
            assertEquals(0, restCalls.get())
            assertEquals(0, dao.totalMatchCountWriteTransactions)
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
