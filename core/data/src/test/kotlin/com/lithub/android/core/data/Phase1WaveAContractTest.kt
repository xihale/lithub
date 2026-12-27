package com.lithub.android.core.data

import com.lithub.android.core.database.NotificationDao
import com.lithub.android.core.database.NotificationEntity
import com.lithub.android.core.database.NotificationFlagProjection
import com.lithub.android.core.database.PendingPkceSession
import com.lithub.android.core.database.RepoDao
import com.lithub.android.core.database.RepoEntity
import com.lithub.android.core.database.RepoSummaryProjection
import com.lithub.android.core.database.SearchHistoryDao
import com.lithub.android.core.database.SearchHistoryEntity
import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubCommitAuthorDto
import com.lithub.android.core.network.GitHubCommitInnerDto
import com.lithub.android.core.network.GitHubCommitSearchItemDto
import com.lithub.android.core.network.GitHubIssueDto
import com.lithub.android.core.network.GitHubNotificationDto
import com.lithub.android.core.network.GitHubNotificationSubjectDto
import com.lithub.android.core.network.GitHubOwnerDto
import com.lithub.android.core.network.GitHubPullRequestFileDto
import com.lithub.android.core.network.GitHubRepoDto
import com.lithub.android.core.network.GitHubSearchCommitsResponseDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.lang.reflect.Proxy

class Phase1WaveAContractTest {
    private class InMemoryRepoDao : RepoDao {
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
        ): Flow<RepoEntity?> = MutableStateFlow(null)

        override suspend fun getAllOnce(): List<RepoEntity> = state.value

        override suspend fun getByFullName(
            owner: String,
            name: String,
        ): RepoEntity? = null

        override suspend fun upsertAll(repos: List<RepoEntity>) {
            state.value = repos
        }

        override suspend fun toggleStar(repoId: String) = Unit

        override suspend fun clearAllPinned() {
            state.value = state.value.map { if (it.isPinned) it.copy(isPinned = false) else it }
        }

        override suspend fun unpinNotIn(pinnedIds: List<String>) {
            val pinnedSet = pinnedIds.toSet()
            state.value = state.value.map { if (it.isPinned && it.id !in pinnedSet) it.copy(isPinned = false) else it }
        }

        override suspend fun pinIds(pinnedIds: List<String>) {
            val pinnedSet = pinnedIds.toSet()
            state.value = state.value.map { if (!it.isPinned && it.id in pinnedSet) it.copy(isPinned = true) else it }
        }

        override suspend fun count(): Int = state.value.size

        override suspend fun deleteAll() {
            state.value = emptyList()
        }
    }

    private class InMemoryNotificationDao : NotificationDao {
        val state = MutableStateFlow<List<NotificationEntity>>(emptyList())

        override fun observeAll(): Flow<List<NotificationEntity>> = state

        override fun observeUnreadCount(): Flow<Int> = state.map { list -> list.count { it.isUnread && !it.isDone } }

        override suspend fun getAllOnce(): List<NotificationEntity> = state.value

        override suspend fun getFlagsByIds(ids: List<String>): List<NotificationFlagProjection> {
            val idSet = ids.toSet()
            return state.value
                .filter { it.id in idSet }
                .map { NotificationFlagProjection(id = it.id, isSaved = it.isSaved, isDone = it.isDone) }
        }

        override suspend fun upsertAll(notifications: List<NotificationEntity>) {
            val map = state.value.associateBy { it.id }.toMutableMap()
            notifications.forEach { map[it.id] = it }
            state.value = map.values.toList()
        }

        override suspend fun markDone(id: String) {
            state.value = state.value.map { if (it.id == id) it.copy(isDone = true, isUnread = false) else it }
        }

        override suspend fun unmarkDone(id: String) {
            state.value = state.value.map { if (it.id == id) it.copy(isDone = false) else it }
        }

        override suspend fun toggleSaved(id: String) {
            state.value = state.value.map { if (it.id == id) it.copy(isSaved = !it.isSaved) else it }
        }

        override suspend fun markRead(id: String) {
            state.value = state.value.map { if (it.id == id) it.copy(isUnread = false) else it }
        }

        override suspend fun markUnread(id: String) {
            state.value = state.value.map { if (it.id == id) it.copy(isUnread = true) else it }
        }

        override suspend fun markDoneIds(ids: List<String>) {
            val idSet = ids.toSet()
            state.value = state.value.map { if (it.id in idSet) it.copy(isDone = true, isUnread = false) else it }
        }

        override suspend fun markReadIds(ids: List<String>) {
            val idSet = ids.toSet()
            state.value = state.value.map { if (it.id in idSet) it.copy(isUnread = false) else it }
        }

        override suspend fun markUnreadIds(ids: List<String>) {
            val idSet = ids.toSet()
            state.value = state.value.map { if (it.id in idSet) it.copy(isUnread = true) else it }
        }

        override suspend fun toggleSavedIds(ids: List<String>) {
            val idSet = ids.toSet()
            state.value = state.value.map { if (it.id in idSet) it.copy(isSaved = !it.isSaved) else it }
        }

        override suspend fun markAllRead() {
            state.value = state.value.map { it.copy(isUnread = false) }
        }

        override suspend fun count(): Int = state.value.size

        override suspend fun deleteAll() {
            state.value = emptyList()
        }
    }

    private class InMemorySearchHistoryDao : SearchHistoryDao {
        private var nextId = 1L
        private val state = MutableStateFlow<List<SearchHistoryEntity>>(emptyList())

        override fun observeRecent(limit: Int): Flow<List<SearchHistoryEntity>> =
            state.map { list -> list.sortedByDescending { it.updatedAtMs }.take(limit) }

        override suspend fun upsert(entry: SearchHistoryEntity): Long {
            val assignedId = if (entry.id > 0L) entry.id else nextId++
            val stored = entry.copy(id = assignedId)
            val filtered = state.value.filterNot { it.query == entry.query && it.scope == entry.scope }
            state.value = filtered + stored
            return assignedId
        }

        override suspend fun deleteById(id: Long) {
            state.value = state.value.filterNot { it.id == id }
        }

        override suspend fun clearAll() {
            state.value = emptyList()
        }
    }

    private class FakePreferences(
        var token: String? = "ghp_test",
    ) : UserPreferencesStore {
        override val oauthClientIdFlow: Flow<String?> = MutableStateFlow(null)
        override val cachedUserFlow: Flow<GitHubUser?> = MutableStateFlow(null)
        override val themeMode: Flow<ThemeMode> = MutableStateFlow(ThemeMode.LIGHT)

        override fun observeCodeTheme(): Flow<CodeTheme> = MutableStateFlow(CodeTheme.VITESSE)

        override suspend fun setThemeMode(mode: ThemeMode) = Unit

        override suspend fun setCodeTheme(theme: CodeTheme) = Unit

        override suspend fun getAccessToken(): String? = token

        override suspend fun setAccessToken(token: String?) {
            this.token = token
        }

        override suspend fun setOAuthClientId(clientId: String?) = Unit

        override suspend fun setCachedUser(user: GitHubUser?) = Unit

        override suspend fun getPendingPkceSession(): PendingPkceSession? = null

        override suspend fun setPendingPkceSession(session: PendingPkceSession?) = Unit

        override suspend fun clearAuthSession() {
            token = null
        }
    }

    private fun fakeApi(handler: (methodName: String, args: Array<Any?>?) -> Any?): GitHubApiService =
        Proxy.newProxyInstance(
            GitHubApiService::class.java.classLoader,
            arrayOf(GitHubApiService::class.java),
        ) { _, method, args ->
            handler(method.name, args)
        } as GitHubApiService

    private fun <T> responseWithLink(
        body: T,
        linkHeader: String? = null,
    ): Response<T> {
        val headersBuilder = Headers.Builder()
        if (linkHeader != null) headersBuilder.add("Link", linkHeader)
        val raw =
            okhttp3.Response
                .Builder()
                .code(200)
                .message("OK")
                .protocol(Protocol.HTTP_1_1)
                .request(Request.Builder().url("https://api.github.com/test").build())
                .headers(headersBuilder.build())
                .build()
        return Response.success(body, raw)
    }

    private fun errorResponse(code: Int): Response<Unit> =
        Response.error(code, """{"message":"err"}""".toResponseBody("application/json".toMediaType()))

    @Test
    fun `searchCommitsPaged maps CommitSearchResult and reads Link header`() =
        runBlocking {
            val api =
                fakeApi { method, _ ->
                    when (method) {
                        "searchCommitsPaged" ->
                            responseWithLink(
                                body =
                                    GitHubSearchCommitsResponseDto(
                                        totalCount = 42,
                                        items =
                                            listOf(
                                                GitHubCommitSearchItemDto(
                                                    sha = "abcdef1234567890",
                                                    htmlUrl =
                                                        "https://github.com/octocat/hello/commit/abcdef1234567890",
                                                    commit =
                                                        GitHubCommitInnerDto(
                                                            message = "feat: add commit search\n\ndetails",
                                                            author =
                                                                GitHubCommitAuthorDto(
                                                                    name = "Octocat",
                                                                    date = "2026-01-01T00:00:00Z",
                                                                ),
                                                        ),
                                                    author =
                                                        GitHubOwnerDto(
                                                            login = "octocat",
                                                            avatarUrl = "https://avatars.example/1",
                                                        ),
                                                    repository = GitHubRepoDto(fullName = "octocat/hello"),
                                                ),
                                            ),
                                    ),
                                linkHeader = """<https://api.github.com/search/commits?q=feat&page=2>; rel="next"""",
                            )
                        else -> error("Unexpected API call: $method")
                    }
                }
            val repo =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakePreferences(),
                    apiService = api,
                )

            val result = repo.searchCommitsPaged(query = "feat", page = 1, perPage = 20).getOrThrow()
            assertEquals(1, result.page)
            assertTrue(result.hasNextPage)
            assertEquals(1, result.items.size)
            val item = result.items.first()
            assertEquals("abcdef1234567890", item.sha)
            assertEquals("abcdef1", item.shortSha)
            assertEquals("feat: add commit search", item.messageHeadline)
            assertEquals("octocat/hello", item.repoFullName)
            assertEquals("Octocat", item.authorName)
            assertEquals("octocat", item.authorLogin)
            assertEquals("https://avatars.example/1", item.authorAvatarUrl)
            assertEquals("https://github.com/octocat/hello/commit/abcdef1234567890", item.htmlUrl)
        }

    @Test
    fun `getRepoIssuesPaged filters pull requests while preserving raw pagination signal`() =
        runBlocking {
            val api =
                fakeApi { method, _ ->
                    when (method) {
                        "getRepoIssuesPaged" ->
                            responseWithLink(
                                body =
                                    listOf(
                                        GitHubIssueDto(id = 1, number = 10, title = "Bug", state = "open"),
                                        GitHubIssueDto(
                                            id = 2,
                                            number = 11,
                                            title = "PR",
                                            state = "open",
                                            pullRequest = JsonObject(emptyMap()),
                                        ),
                                    ),
                                linkHeader = null,
                            )
                        else -> error("Unexpected API call: $method")
                    }
                }
            val repo =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakePreferences(),
                    apiService = api,
                )

            val paged =
                repo
                    .getRepoIssuesPaged(
                        owner = "octocat",
                        repo = "hello",
                        includePullRequests = false,
                        page = 1,
                        perPage = 2,
                    ).getOrThrow()

            assertEquals(1, paged.items.size)
            assertEquals(10, paged.items.first().number)
            assertTrue("Raw count (2) == perPage (2) should indicate hasNextPage", paged.hasNextPage)
        }

    @Test
    fun `getPullRequestFilesPaged merges page 2 into diff cache and preserves viewed state`() =
        runBlocking {
            val api =
                fakeApi { method, args ->
                    when (method) {
                        "getPullRequestFilesPaged" -> {
                            val page = args?.get(4) as Int
                            if (page == 1) {
                                responseWithLink(
                                    body = listOf(GitHubPullRequestFileDto(filename = "a.kt", additions = 2)),
                                    linkHeader =
                                        """<https://api.github.com/repos/o/r/pulls/1/files?page=2>; rel="next"""",
                                )
                            } else {
                                responseWithLink(
                                    body = listOf(GitHubPullRequestFileDto(filename = "b.kt", additions = 3)),
                                    linkHeader =
                                        """<https://api.github.com/repos/o/r/pulls/1/files?page=1>; rel="prev"""",
                                )
                            }
                        }
                        else -> error("Unexpected API call: $method")
                    }
                }
            val repo =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakePreferences(),
                    apiService = api,
                )

            val p1 = repo.getPullRequestFilesPaged("o/r", 1, page = 1, perPage = 1).getOrThrow()
            assertTrue(p1.hasNextPage)
            repo.toggleDiffFileViewed("o/r", 1, "a.kt")

            val p2 = repo.getPullRequestFilesPaged("o/r", 1, page = 2, perPage = 1).getOrThrow()
            assertFalse(p2.hasNextPage)

            val cached = repo.observeDiffFiles("o/r", 1).first()
            assertEquals(listOf("a.kt", "b.kt"), cached.map { it.path })
            assertTrue(cached.first { it.path == "a.kt" }.isViewed)
            assertFalse(cached.first { it.path == "b.kt" }.isViewed)
        }

    @Test
    fun `markNotificationsDoneRemote falls back to markRead on 405 and marks local done`() =
        runBlocking {
            var readFallbackCalled = false
            val notifDao =
                InMemoryNotificationDao().apply {
                    state.value =
                        listOf(
                            NotificationEntity(
                                id = "t1",
                                repoFullName = "o/r",
                                title = "Fix",
                                subjectType = "PullRequest",
                                subjectNumber = 7,
                                reason = "MENTION",
                                authorLogin = "o",
                                updatedAtRelative = "1m ago",
                                isUnread = true,
                                isSaved = false,
                                isDone = false,
                                groupSection = "TODAY",
                            ),
                        )
                }
            val api =
                fakeApi { method, _ ->
                    when (method) {
                        "markNotificationThreadDone" -> errorResponse(405)
                        "markNotificationThreadRead" -> {
                            readFallbackCalled = true
                            Unit
                        }
                        else -> error("Unexpected API call: $method")
                    }
                }
            val repo =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = notifDao,
                    preferences = FakePreferences(),
                    apiService = api,
                )

            val result = repo.markNotificationsDoneRemote(listOf("t1"))
            assertEquals(listOf("t1"), result.succeededIds)
            assertEquals(0, result.failedCount)
            assertTrue(readFallbackCalled)
            assertTrue(
                notifDao.state.value
                    .first()
                    .isDone,
            )
            assertFalse(
                notifDao.state.value
                    .first()
                    .isUnread,
            )
        }

    @Test
    fun `unsubscribeNotificationThreads calls DELETE subscription and marks local done`() =
        runBlocking {
            var deletedThreadId: String? = null
            val notifDao =
                InMemoryNotificationDao().apply {
                    state.value =
                        listOf(
                            NotificationEntity(
                                id = "t2",
                                repoFullName = "o/r",
                                title = "Issue",
                                subjectType = "Issue",
                                subjectNumber = 3,
                                reason = "ASSIGN",
                                authorLogin = "o",
                                updatedAtRelative = "2m ago",
                                isUnread = true,
                                isSaved = false,
                                isDone = false,
                                groupSection = "TODAY",
                            ),
                        )
                }
            val api =
                fakeApi { method, args ->
                    when (method) {
                        "unsubscribeNotificationThread" -> {
                            deletedThreadId = args?.get(0) as String
                            Response.success(Unit)
                        }
                        else -> error("Unexpected API call: $method")
                    }
                }
            val repo =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = notifDao,
                    preferences = FakePreferences(),
                    apiService = api,
                )

            val result = repo.unsubscribeNotificationThreads(listOf("t2"))
            assertEquals(listOf("t2"), result.succeededIds)
            assertEquals(0, result.failedCount)
            assertEquals("t2", deletedThreadId)
            assertTrue(
                notifDao.state.value
                    .first()
                    .isDone,
            )
        }

    @Test
    fun `syncNotificationsForBackground preserves saved flag and returns unread items`() =
        runBlocking {
            val notifDao =
                InMemoryNotificationDao().apply {
                    state.value =
                        listOf(
                            NotificationEntity(
                                id = "n1",
                                repoFullName = "o/r",
                                title = "Saved PR",
                                subjectType = "PullRequest",
                                subjectNumber = 12,
                                reason = "REVIEW_REQUESTED",
                                authorLogin = "o",
                                updatedAtRelative = "1h ago",
                                isUnread = true,
                                isSaved = true,
                                isDone = false,
                                groupSection = "TODAY",
                            ),
                        )
                }
            val api =
                fakeApi { method, _ ->
                    when (method) {
                        "getNotifications" ->
                            listOf(
                                GitHubNotificationDto(
                                    id = "n1",
                                    unread = true,
                                    reason = "review_requested",
                                    updatedAt = "2026-01-01T00:00:00Z",
                                    subject =
                                        GitHubNotificationSubjectDto(
                                            title = "Saved PR",
                                            type = "PullRequest",
                                            url = "https://api.github.com/repos/o/r/pulls/12",
                                        ),
                                    repository =
                                        GitHubRepoDto(
                                            fullName = "o/r",
                                            owner = GitHubOwnerDto(login = "o"),
                                        ),
                                ),
                            )
                        else -> error("Unexpected API call: $method")
                    }
                }
            val repo =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = notifDao,
                    preferences = FakePreferences(),
                    apiService = api,
                )

            val synced = repo.syncNotificationsForBackground().getOrThrow()
            assertEquals(1, synced.size)
            assertTrue(synced.first().isSaved)
            assertEquals(12, synced.first().subjectNumber)
        }

    @Test
    fun `search history records deduplicates deletes and clears entries`() =
        runBlocking {
            var now = 1000L
            val historyDao = InMemorySearchHistoryDao()
            val repo =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakePreferences(),
                    apiService = fakeApi { m, _ -> error("Unexpected $m") },
                    clock = { now },
                    searchHistoryDao = historyDao,
                )

            repo.recordSearchHistory("kotlin", "REPOS")
            now = 2000L
            repo.recordSearchHistory("compose", "CODE")
            now = 3000L
            repo.recordSearchHistory("kotlin", "REPOS") // duplicate -> moves to top

            val entries = repo.observeSearchHistory(limit = 10).first()
            assertEquals(2, entries.size)
            assertEquals("kotlin", entries[0].query)
            assertEquals(3000L, entries[0].updatedAtMs)
            assertEquals("compose", entries[1].query)

            repo.deleteSearchHistory(entries[0].id)
            assertEquals(listOf("compose"), repo.observeSearchHistory().first().map { it.query })

            repo.clearSearchHistory()
            assertTrue(repo.observeSearchHistory().first().isEmpty())
        }
}
