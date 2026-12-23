package com.lithub.android.core.data

import com.lithub.android.core.database.NotificationDao
import com.lithub.android.core.database.NotificationEntity
import com.lithub.android.core.database.PendingPkceSession
import com.lithub.android.core.database.RepoDao
import com.lithub.android.core.database.RepoEntity
import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.RepoWatchState
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubCheckRunsResponseDto
import com.lithub.android.core.network.GitHubCreatePullRequestRequestDto
import com.lithub.android.core.network.GitHubCreateReactionRequestDto
import com.lithub.android.core.network.GitHubEventDto
import com.lithub.android.core.network.GitHubEventRepoDto
import com.lithub.android.core.network.GitHubIssueCommentDto
import com.lithub.android.core.network.GitHubIssueDto
import com.lithub.android.core.network.GitHubLabelDto
import com.lithub.android.core.network.GitHubMilestoneDto
import com.lithub.android.core.network.GitHubNotificationDto
import com.lithub.android.core.network.GitHubNotificationSubjectDto
import com.lithub.android.core.network.GitHubOwnerDto
import com.lithub.android.core.network.GitHubPullRequestBranchDto
import com.lithub.android.core.network.GitHubPullRequestDto
import com.lithub.android.core.network.GitHubPullRequestFileDto
import com.lithub.android.core.network.GitHubReactionItemDto
import com.lithub.android.core.network.GitHubReactionsDto
import com.lithub.android.core.network.GitHubReadmeDto
import com.lithub.android.core.network.GitHubRepoDto
import com.lithub.android.core.network.GitHubRepoSubscriptionDto
import com.lithub.android.core.network.GitHubRepoSubscriptionRequestDto
import com.lithub.android.core.network.GitHubRequestedReviewersRequestDto
import com.lithub.android.core.network.GitHubSearchIssuesResponseDto
import com.lithub.android.core.network.GitHubSetLabelsRequestDto
import com.lithub.android.core.network.GitHubUpdateCommentRequestDto
import com.lithub.android.core.network.GitHubUpdateIssueAssigneesRequestDto
import com.lithub.android.core.network.GitHubUpdateIssueMilestoneRequestDto
import com.lithub.android.core.network.GitHubUserDto
import com.lithub.android.core.network.GitHubWorkflowDispatchRequestDto
import com.lithub.android.core.network.GitHubWorkflowDto
import com.lithub.android.core.network.GitHubWorkflowsResponseDto
import com.lithub.android.core.network.GraphQlRequestDto
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.lang.reflect.Proxy

class DefaultLitHubRepositoryTest {

    private class InMemoryRepoDao : RepoDao {
        val state = MutableStateFlow<List<RepoEntity>>(emptyList())

        override fun observeAll(): Flow<List<RepoEntity>> = state
        override fun observePinned(): Flow<List<RepoEntity>> = state.map { list -> list.filter { it.isPinned } }
        override fun observeByFullName(owner: String, name: String): Flow<RepoEntity?> =
            state.map { list -> list.firstOrNull { it.owner == owner && it.name == name } }
        override suspend fun getAllOnce(): List<RepoEntity> = state.value
        override suspend fun getByFullName(owner: String, name: String): RepoEntity? =
            state.value.firstOrNull { it.owner == owner && it.name == name }

        override suspend fun upsertAll(repos: List<RepoEntity>) {
            val map = state.value.associateBy { it.id }.toMutableMap()
            repos.forEach { map[it.id] = it }
            state.value = map.values.toList()
        }

        override suspend fun toggleStar(repoId: String) {
            state.value = state.value.map { repo ->
                if (repo.id == repoId) {
                    val nowStarred = !repo.isStarred
                    repo.copy(
                        isStarred = nowStarred,
                        starsCount = if (nowStarred) repo.starsCount + 1 else repo.starsCount - 1,
                    )
                } else {
                    repo
                }
            }
        }

        override suspend fun count(): Int = state.value.size

        override suspend fun deleteAll() {
            state.value = emptyList()
        }
    }

    private class InMemoryNotificationDao : NotificationDao {
        val state = MutableStateFlow<List<NotificationEntity>>(emptyList())

        override fun observeAll(): Flow<List<NotificationEntity>> = state
        override suspend fun getAllOnce(): List<NotificationEntity> = state.value

        override suspend fun upsertAll(notifications: List<NotificationEntity>) {
            val map = state.value.associateBy { it.id }.toMutableMap()
            notifications.forEach { map[it.id] = it }
            state.value = map.values.toList()
        }

        override suspend fun markDone(id: String) {
            state.value = state.value.map { if (it.id == id) it.copy(isDone = true, isUnread = false) else it }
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

        override suspend fun markAllRead() {
            state.value = state.value.map { it.copy(isUnread = false) }
        }

        override suspend fun count(): Int = state.value.size

        override suspend fun deleteAll() {
            state.value = emptyList()
        }
    }

    private class FakeUserPreferencesStore(
        var token: String? = "ghp_test_token",
        initialUser: GitHubUser? = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = ""),
    ) : UserPreferencesStore {
        private val cachedUserState = MutableStateFlow(initialUser)
        private val clientIdState = MutableStateFlow<String?>(null)
        private val themeState = MutableStateFlow(ThemeMode.LIGHT)
        private val codeThemeState = MutableStateFlow(CodeTheme.VITESSE)
        private val dynamicColorState = MutableStateFlow(false)
        private var pendingPkce: PendingPkceSession? = null

        override val oauthClientIdFlow: Flow<String?> = clientIdState
        override val cachedUserFlow: Flow<GitHubUser?> = cachedUserState
        override val themeMode: Flow<ThemeMode> = themeState
        override fun observeCodeTheme(): Flow<CodeTheme> = codeThemeState
        override fun observeDynamicColor(): Flow<Boolean> = dynamicColorState
        override suspend fun setThemeMode(mode: ThemeMode) { themeState.value = mode }
        override suspend fun setCodeTheme(theme: CodeTheme) { codeThemeState.value = theme }
        override suspend fun setDynamicColor(enabled: Boolean) { dynamicColorState.value = enabled }
        override suspend fun getAccessToken(): String? = token
        override suspend fun setAccessToken(token: String?) { this.token = token }
        override suspend fun setOAuthClientId(clientId: String?) { clientIdState.value = clientId }
        override suspend fun setCachedUser(user: GitHubUser?) { cachedUserState.value = user }
        override suspend fun getPendingPkceSession(): PendingPkceSession? = pendingPkce
        override suspend fun setPendingPkceSession(session: PendingPkceSession?) { pendingPkce = session }
        override suspend fun clearAuthSession() {
            token = null
            cachedUserState.value = null
            pendingPkce = null
        }
    }

    private fun fakeApi(handler: (methodName: String, args: Array<Any?>?) -> Any?): GitHubApiService =
        Proxy.newProxyInstance(
            GitHubApiService::class.java.classLoader,
            arrayOf(GitHubApiService::class.java),
        ) { _, method, args ->
            handler(method.name, args)
        } as GitHubApiService

    private fun sampleRepoDto(
        id: Long = 101L,
        owner: String = "square",
        name: String = "okhttp",
        stars: Int = 42,
        subscribers: Int = 7,
    ): GitHubRepoDto = GitHubRepoDto(
        id = id,
        name = name,
        fullName = "$owner/$name",
        owner = GitHubOwnerDto(login = owner),
        description = "HTTP client",
        language = "Kotlin",
        stargazersCount = stars,
        subscribersCount = subscribers,
        forksCount = 10,
        openIssuesCount = 3,
        defaultBranch = "main",
        private = false,
        updatedAt = "2026-01-01T00:00:00Z",
    )

    @Test
    fun `refreshAll preserves existing notification isSaved and isDone flags`() = runBlocking {
        val repoDao = InMemoryRepoDao()
        val notificationDao = InMemoryNotificationDao()
        notificationDao.upsertAll(
            listOf(
                NotificationEntity(
                    id = "notif-1",
                    repoFullName = "octocat/hello-world",
                    title = "Old title",
                    subjectType = "Issue",
                    subjectNumber = 1,
                    reason = "MENTION",
                    authorLogin = "octocat",
                    updatedAtRelative = "1h ago",
                    isUnread = false,
                    isSaved = true,
                    isDone = true,
                    groupSection = "Today",
                ),
            ),
        )

        val api = fakeApi { methodName, _ ->
            when (methodName) {
                "getUserRepos" -> listOf(sampleRepoDto(id = 1L, owner = "octocat", name = "hello-world"))
                "getNotifications" -> listOf(
                    GitHubNotificationDto(
                        id = "notif-1",
                        unread = true,
                        reason = "mention",
                        updatedAt = "2026-01-02T00:00:00Z",
                        subject = GitHubNotificationSubjectDto(
                            title = "Updated title",
                            type = "Issue",
                            url = "https://api.github.com/repos/octocat/hello-world/issues/1",
                        ),
                        repository = sampleRepoDto(id = 1L, owner = "octocat", name = "hello-world"),
                    ),
                    GitHubNotificationDto(
                        id = "notif-2",
                        unread = true,
                        reason = "review_requested",
                        updatedAt = "2026-01-02T00:00:00Z",
                        subject = GitHubNotificationSubjectDto(
                            title = "Fresh PR",
                            type = "PullRequest",
                            url = "https://api.github.com/repos/octocat/hello-world/pulls/2",
                        ),
                        repository = sampleRepoDto(id = 1L, owner = "octocat", name = "hello-world"),
                    ),
                )
                "searchIssues" -> GitHubSearchIssuesResponseDto(items = emptyList())
                "getUserEvents" -> emptyList<GitHubEventDto>()
                else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
            }
        }

        val repository = DefaultLitHubRepository(
            repoDao = repoDao,
            notificationDao = notificationDao,
            preferences = FakeUserPreferencesStore(),
            apiService = api,
        )

        val result = repository.refreshAll()
        assertTrue(result.isSuccess)

        val stored = notificationDao.observeAll().first().associateBy { it.id }
        val preserved = stored["notif-1"]
        assertNotNull(preserved)
        assertTrue("Expected isSaved=true to be preserved", preserved!!.isSaved)
        assertTrue("Expected isDone=true to be preserved", preserved.isDone)
        assertEquals("Updated title", preserved.title)

        val fresh = stored["notif-2"]
        assertNotNull(fresh)
        assertFalse(fresh!!.isSaved)
        assertFalse(fresh.isDone)
    }

    @Test
    fun `getRepoOverview reflects real 204 and 404 star state for external repos`() = runBlocking {
        val repoDao = InMemoryRepoDao()
        val notificationDao = InMemoryNotificationDao()
        var starResponseCode = 204

        val api = fakeApi { methodName, _ ->
            when (methodName) {
                "getRepo" -> sampleRepoDto(id = 200L, owner = "square", name = "okhttp")
                "getRepoReadme" -> GitHubReadmeDto(content = "", encoding = "base64")
                "getRepoSubscription" -> Response.success(GitHubRepoSubscriptionDto(subscribed = false))
                "isRepoStarred" -> if (starResponseCode == 204) {
                    Response.success(204, Unit)
                } else {
                    Response.error<Unit>(404, "".toResponseBody("application/json".toMediaType()))
                }
                else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
            }
        }

        val repository = DefaultLitHubRepository(
            repoDao = repoDao,
            notificationDao = notificationDao,
            preferences = FakeUserPreferencesStore(),
            apiService = api,
        )

        val starredSummary = repository.getRepoOverview("square", "okhttp")
        assertNotNull(starredSummary)
        assertTrue("Expected isStarred=true for HTTP 204", starredSummary!!.isStarred)

        starResponseCode = 404
        val unstarredSummary = repository.withForceRefresh {
            repository.getRepoOverview("square", "okhttp")
        }
        assertNotNull(unstarredSummary)
        assertFalse("Expected isStarred=false for HTTP 404", unstarredSummary!!.isStarred)
    }

    @Test
    fun `toggleStar rolls back local star state and count when API call fails`() = runBlocking {
        val repoDao = InMemoryRepoDao()
        val notificationDao = InMemoryNotificationDao()
        repoDao.upsertAll(
            listOf(
                RepoEntity(
                    id = "101",
                    owner = "square",
                    name = "okhttp",
                    description = "HTTP client",
                    primaryLanguage = "Kotlin",
                    languageColorHex = 0xFFA97BFF,
                    starsCount = 100,
                    forksCount = 10,
                    openIssuesCount = 2,
                    openPrsCount = 1,
                    defaultBranch = "main",
                    isStarred = false,
                    isPinned = false,
                    isPrivate = false,
                    updatedAtRelative = "1d ago",
                    readmePreview = "",
                ),
            ),
        )

        val api = fakeApi { methodName, _ ->
            when (methodName) {
                "starRepository" -> throw IOException("Network error")
                else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
            }
        }

        val repository = DefaultLitHubRepository(
            repoDao = repoDao,
            notificationDao = notificationDao,
            preferences = FakeUserPreferencesStore(),
            apiService = api,
        )

        repository.toggleStar("square", "okhttp")

        val after = repoDao.observeByFullName("square", "okhttp").first()
        assertNotNull(after)
        assertFalse("Expected isStarred rolled back to false", after!!.isStarred)
        assertEquals(100, after.starsCount)
    }

    @Test
    fun `prDetailsCache and diffFilesCache cap at 20 entries and evict oldest`() = runBlocking {
        val repoDao = InMemoryRepoDao()
        val notificationDao = InMemoryNotificationDao()

        val api = fakeApi { methodName, args ->
            when (methodName) {
                "getPullRequest" -> {
                    val number = args?.get(2) as Int
                    GitHubPullRequestDto(
                        id = number.toLong(),
                        number = number,
                        title = "PR #$number",
                        state = "open",
                        user = GitHubOwnerDto(login = "octocat"),
                        head = GitHubPullRequestBranchDto(ref = "feat-$number", sha = "sha$number"),
                        base = GitHubPullRequestBranchDto(ref = "main"),
                    )
                }
                "getIssueComments" -> emptyList<GitHubIssueCommentDto>()
                "getCheckRuns" -> GitHubCheckRunsResponseDto(totalCount = 0, checkRuns = emptyList())
                "getRepo" -> sampleRepoDto(id = 1L, owner = "octocat", name = "repo")
                "getPullRequestFiles" -> {
                    val number = args?.get(2) as Int
                    listOf(
                        GitHubPullRequestFileDto(
                            filename = "File$number.kt",
                            status = "modified",
                            additions = 1,
                            deletions = 0,
                        ),
                    )
                }
                else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
            }
        }

        val repository = DefaultLitHubRepository(
            repoDao = repoDao,
            notificationDao = notificationDao,
            preferences = FakeUserPreferencesStore(),
            apiService = api,
        )

        for (i in 1..25) {
            repository.getPullRequestDetail("octocat/repo", i)
            repository.getDiffFiles("octocat/repo", i)
        }

        // Oldest 5 entries (1..5) should have been evicted; entries 6..25 remain
        assertNull(repository.observePullRequest("octocat/repo", 1).first())
        assertNull(repository.observePullRequest("octocat/repo", 5).first())
        assertNotNull(repository.observePullRequest("octocat/repo", 6).first())
        assertNotNull(repository.observePullRequest("octocat/repo", 25).first())

        assertTrue(repository.observeDiffFiles("octocat/repo", 1).first().isEmpty())
        assertTrue(repository.observeDiffFiles("octocat/repo", 5).first().isEmpty())
        assertEquals(1, repository.observeDiffFiles("octocat/repo", 6).first().size)
        assertEquals(1, repository.observeDiffFiles("octocat/repo", 25).first().size)
    }

    @Test
    fun `getRepoOverview maps 200 subscribed, 200 ignored, 404 unsubscribed and subscribers_count`() = runBlocking {
        val repoDao = InMemoryRepoDao()
        val notificationDao = InMemoryNotificationDao()
        var subscriptionResponse: Response<GitHubRepoSubscriptionDto> =
            Response.success(GitHubRepoSubscriptionDto(subscribed = true, ignored = false))

        val api = fakeApi { methodName, _ ->
            when (methodName) {
                "getRepo" -> sampleRepoDto(id = 300L, owner = "square", name = "okhttp", stars = 999, subscribers = 123)
                "getRepoReadme" -> GitHubReadmeDto(content = "", encoding = "base64")
                "getRepoSubscription" -> subscriptionResponse
                "isRepoStarred" -> Response.error<Unit>(404, "".toResponseBody("application/json".toMediaType()))
                else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
            }
        }

        val repository = DefaultLitHubRepository(
            repoDao = repoDao,
            notificationDao = notificationDao,
            preferences = FakeUserPreferencesStore(),
            apiService = api,
        )

        val watchingSummary = repository.getRepoOverview("square", "okhttp")
        assertNotNull(watchingSummary)
        assertEquals(RepoWatchState.WATCHING, watchingSummary!!.watchState)
        assertTrue(watchingSummary.isWatching)
        assertEquals(123, watchingSummary.watchersCount)

        subscriptionResponse = Response.success(GitHubRepoSubscriptionDto(subscribed = false, ignored = true))
        val ignoringSummary = repository.withForceRefresh {
            repository.getRepoOverview("square", "okhttp")
        }
        assertNotNull(ignoringSummary)
        assertEquals(RepoWatchState.IGNORING, ignoringSummary!!.watchState)
        assertFalse(ignoringSummary.isWatching)
        assertEquals(123, ignoringSummary.watchersCount)

        subscriptionResponse = Response.error(404, "".toResponseBody("application/json".toMediaType()))
        val notWatchingSummary = repository.withForceRefresh {
            repository.getRepoOverview("square", "okhttp")
        }
        assertNotNull(notWatchingSummary)
        assertEquals(RepoWatchState.NOT_WATCHING, notWatchingSummary!!.watchState)
        assertFalse(notWatchingSummary.isWatching)
    }

    @Test
    fun `setRepoWatchState sends PUT for watching and ignoring and DELETE for not watching`() = runBlocking {
        val repoDao = InMemoryRepoDao()
        val notificationDao = InMemoryNotificationDao()
        val recordedPutRequests = mutableListOf<GitHubRepoSubscriptionRequestDto>()
        var deleteCallCount = 0
        var deleteResponseCode = 204

        val api = fakeApi { methodName, args ->
            when (methodName) {
                "setRepoSubscription" -> {
                    val request = args?.get(2) as GitHubRepoSubscriptionRequestDto
                    recordedPutRequests += request
                    GitHubRepoSubscriptionDto(subscribed = request.subscribed, ignored = request.ignored)
                }
                "deleteRepoSubscription" -> {
                    deleteCallCount++
                    if (deleteResponseCode == 204) {
                        Response.success(204, Unit)
                    } else {
                        Response.error<Unit>(deleteResponseCode, "".toResponseBody("application/json".toMediaType()))
                    }
                }
                else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
            }
        }

        val repository = DefaultLitHubRepository(
            repoDao = repoDao,
            notificationDao = notificationDao,
            preferences = FakeUserPreferencesStore(),
            apiService = api,
        )

        val watchResult = repository.setRepoWatchState("square", "okhttp", RepoWatchState.WATCHING)
        assertTrue(watchResult.isSuccess)
        assertEquals(RepoWatchState.WATCHING, watchResult.getOrNull())

        val ignoreResult = repository.setRepoWatchState("square", "okhttp", RepoWatchState.IGNORING)
        assertTrue(ignoreResult.isSuccess)
        assertEquals(RepoWatchState.IGNORING, ignoreResult.getOrNull())

        val unwatch204 = repository.setRepoWatchState("square", "okhttp", RepoWatchState.NOT_WATCHING)
        assertTrue(unwatch204.isSuccess)
        assertEquals(RepoWatchState.NOT_WATCHING, unwatch204.getOrNull())

        deleteResponseCode = 404
        val unwatch404 = repository.setRepoWatchState("square", "okhttp", RepoWatchState.NOT_WATCHING)
        assertTrue(unwatch404.isSuccess)
        assertEquals(RepoWatchState.NOT_WATCHING, unwatch404.getOrNull())

        assertEquals(
            listOf(
                GitHubRepoSubscriptionRequestDto(subscribed = true, ignored = false),
                GitHubRepoSubscriptionRequestDto(subscribed = false, ignored = true),
            ),
            recordedPutRequests,
        )
        assertEquals(2, deleteCallCount)
    }

    @Test
    fun `getUserPublicEvents routes organizations to org events and handles 403 or 404 gracefully`() = runBlocking {
        val repoDao = InMemoryRepoDao()
        val notificationDao = InMemoryNotificationDao()
        val calledMethods = mutableListOf<String>()
        var orgBehavior: () -> List<GitHubEventDto> = {
            listOf(
                GitHubEventDto(
                    id = "evt-1",
                    type = "PushEvent",
                    actor = GitHubOwnerDto(login = "alice"),
                    repo = GitHubEventRepoDto(name = "zigcc/zig-course"),
                    createdAt = "2026-04-01T00:00:00Z",
                ),
            )
        }

        val api = fakeApi { methodName, _ ->
            calledMethods += methodName
            when (methodName) {
                "getOrgPublicEvents" -> orgBehavior()
                else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
            }
        }

        val repository = DefaultLitHubRepository(
            repoDao = repoDao,
            notificationDao = notificationDao,
            preferences = FakeUserPreferencesStore(),
            apiService = api,
        )

        val success = repository.getUserPublicEvents("zigcc", isOrganization = true)
        assertTrue(success.isSuccess)
        assertEquals(1, success.getOrNull()?.size)
        assertEquals("zigcc/zig-course", success.getOrNull()?.first()?.repoFullName)
        assertEquals(listOf("getOrgPublicEvents"), calledMethods)

        orgBehavior = {
            throw HttpException(
                Response.error<List<GitHubEventDto>>(
                    403,
                    """{"message":"Forbidden"}""".toResponseBody("application/json".toMediaType()),
                ),
            )
        }
        val forbiddenResult = repository.withForceRefresh {
            repository.getUserPublicEvents("zigcc", isOrganization = true)
        }
        assertTrue(forbiddenResult.isSuccess)
        assertTrue(forbiddenResult.getOrNull().orEmpty().isEmpty())

        orgBehavior = {
            throw HttpException(
                Response.error<List<GitHubEventDto>>(
                    404,
                    """{"message":"Not Found"}""".toResponseBody("application/json".toMediaType()),
                ),
            )
        }
        val notFoundResult = repository.withForceRefresh {
            repository.getUserPublicEvents("zigcc", isOrganization = true)
        }
        assertTrue(notFoundResult.isSuccess)
        assertTrue(notFoundResult.getOrNull().orEmpty().isEmpty())
    }

    @Test
    fun `getUserPublicEvents falls back to org events on non-rate-limit 403 but propagates rate-limit 403`() = runBlocking {
        val repoDao = InMemoryRepoDao()
        val notificationDao = InMemoryNotificationDao()
        val calledMethods = mutableListOf<String>()
        var rateLimited = false

        val api = fakeApi { methodName, _ ->
            calledMethods += methodName
            when (methodName) {
                "getUserPublicEvents" -> {
                    val rawResponse = okhttp3.Response.Builder()
                        .request(Request.Builder().url("https://api.github.com/users/zigcc/events/public").build())
                        .protocol(Protocol.HTTP_1_1)
                        .code(403)
                        .message("Forbidden")
                        .headers(
                            if (rateLimited) {
                                Headers.headersOf("X-RateLimit-Remaining", "0")
                            } else {
                                Headers.headersOf("X-RateLimit-Remaining", "59")
                            },
                        )
                        .build()
                    throw HttpException(
                        Response.error<List<GitHubEventDto>>(
                            """{"message":"Forbidden"}""".toResponseBody("application/json".toMediaType()),
                            rawResponse,
                        ),
                    )
                }
                "getOrgPublicEvents" -> listOf(
                    GitHubEventDto(
                        id = "evt-2",
                        type = "WatchEvent",
                        actor = GitHubOwnerDto(login = "bob"),
                        repo = GitHubEventRepoDto(name = "zigcc/zig-cookbook"),
                        createdAt = "2026-04-02T00:00:00Z",
                    ),
                )
                else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
            }
        }

        val repository = DefaultLitHubRepository(
            repoDao = repoDao,
            notificationDao = notificationDao,
            preferences = FakeUserPreferencesStore(),
            apiService = api,
        )

        val fallbackResult = repository.getUserPublicEvents("zigcc", isOrganization = false)
        assertTrue(fallbackResult.isSuccess)
        assertEquals("zigcc/zig-cookbook", fallbackResult.getOrNull()?.firstOrNull()?.repoFullName)
        assertEquals(listOf("getUserPublicEvents", "getOrgPublicEvents"), calledMethods)

        calledMethods.clear()
        rateLimited = true
        val rateLimitResult = repository.withForceRefresh {
            repository.getUserPublicEvents("zigcc", isOrganization = false)
        }
        assertTrue(rateLimitResult.isFailure)
        assertEquals(listOf("getUserPublicEvents"), calledMethods)
    }

    @Test
    fun `getUserProfile checks isFollowing for organizations`() = runBlocking {
        val repoDao = InMemoryRepoDao()
        val notificationDao = InMemoryNotificationDao()
        val preferences = FakeUserPreferencesStore().apply {
            setAccessToken("ghp_test_token")
        }

        val api = fakeApi { methodName, _ ->
            when (methodName) {
                "getUser" -> GitHubUserDto(
                    id = 42L,
                    login = "zigcc",
                    name = "ZigCC",
                    avatarUrl = "https://avatars.githubusercontent.com/u/42",
                    type = "Organization",
                    publicRepos = 18,
                    followers = 0,
                    following = 0,
                )
                "checkFollowingUser" -> Response.success(204, Unit)
                else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
            }
        }

        val repository = DefaultLitHubRepository(
            repoDao = repoDao,
            notificationDao = notificationDao,
            preferences = preferences,
            apiService = api,
        )

        val result = repository.getUserProfile("zigcc")
        assertTrue(result.isSuccess)
        val profile = result.getOrThrow()
        assertEquals("Organization", profile.type)
        assertEquals(18, profile.publicRepos)
        assertTrue(profile.isFollowing)
        assertFalse(profile.isCurrentUser)
    }

    @Test
    fun `getUserRepos fetches and maps organization repositories cleanly`() = runBlocking {
        val repoDao = InMemoryRepoDao()
        val notificationDao = InMemoryNotificationDao()
        var capturedUsername: String? = null
        var capturedSort: String? = null

        val api = fakeApi { methodName, args ->
            when (methodName) {
                "getPublicUserRepos" -> {
                    capturedUsername = args?.get(0) as? String
                    capturedSort = args?.get(1) as? String
                    listOf(
                        sampleRepoDto(id = 101L, owner = "zigcc", name = "zig-course", stars = 1200),
                        sampleRepoDto(id = 102L, owner = "zigcc", name = "zig-cookbook", stars = 540),
                    )
                }
                else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
            }
        }

        val repository = DefaultLitHubRepository(
            repoDao = repoDao,
            notificationDao = notificationDao,
            preferences = FakeUserPreferencesStore(),
            apiService = api,
        )

        val result = repository.getUserRepos(" zigcc ", sort = "updated")
        assertTrue(result.isSuccess)
        assertEquals("zigcc", capturedUsername)
        assertEquals("updated", capturedSort)
        val repos = result.getOrThrow()
        assertEquals(2, repos.size)
        assertEquals("zigcc/zig-course", repos[0].fullName)
        assertEquals(1200, repos[0].starsCount)
        assertEquals("zigcc/zig-cookbook", repos[1].fullName)
    }

    @Test
    fun `triage metadata queries and mutations map and forward payloads`() = runBlocking {
        var capturedLabels: List<String>? = null
        var capturedAssignees: List<String>? = null
        var capturedMilestone: Int? = -1
        var capturedRequestedReviewers: List<String>? = null
        var capturedRemovedReviewers: List<String>? = null

        val api = fakeApi { methodName, args ->
            when (methodName) {
                "getRepoLabels" -> listOf(
                    GitHubLabelDto(name = "bug", color = "d73a4a", description = "Something isn't working"),
                )
                "getRepoAssignees" -> listOf(
                    GitHubUserDto(login = "octocat", avatarUrl = "https://example.com/octocat.png"),
                )
                "getRepoMilestones" -> listOf(
                    GitHubMilestoneDto(number = 3, title = "v1.0", state = "open", openIssues = 4, closedIssues = 9),
                )
                "setIssueLabels" -> {
                    capturedLabels = (args?.get(3) as GitHubSetLabelsRequestDto).labels
                    listOf(GitHubLabelDto(name = "bug", color = "d73a4a"))
                }
                "updateIssueAssignees" -> {
                    capturedAssignees = (args?.get(3) as GitHubUpdateIssueAssigneesRequestDto).assignees
                    GitHubIssueDto(
                        id = 1L,
                        nodeId = "I_kwDO123",
                        number = 12,
                        title = "Fix crash",
                        assignees = listOf(GitHubOwnerDto(login = "octocat")),
                    )
                }
                "updateIssueMilestone" -> {
                    capturedMilestone = (args?.get(3) as GitHubUpdateIssueMilestoneRequestDto).milestone
                    GitHubIssueDto(
                        id = 1L,
                        nodeId = "I_kwDO123",
                        number = 12,
                        title = "Fix crash",
                        milestone = null,
                    )
                }
                "requestPullRequestReviewers" -> {
                    capturedRequestedReviewers = (args?.get(3) as GitHubRequestedReviewersRequestDto).reviewers
                    GitHubPullRequestDto(number = 12)
                }
                "removePullRequestReviewers" -> {
                    capturedRemovedReviewers = (args?.get(3) as GitHubRequestedReviewersRequestDto).reviewers
                    GitHubPullRequestDto(number = 12)
                }
                else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
            }
        }

        val repository = DefaultLitHubRepository(
            repoDao = InMemoryRepoDao(),
            notificationDao = InMemoryNotificationDao(),
            preferences = FakeUserPreferencesStore(),
            apiService = api,
        )

        val labels = repository.getRepoLabels("square", "okhttp").getOrThrow()
        assertEquals(1, labels.size)
        assertEquals("bug", labels[0].name)
        assertEquals("d73a4a", labels[0].colorHex)
        assertEquals("Something isn't working", labels[0].description)

        val assignees = repository.getRepoAssignees("square", "okhttp").getOrThrow()
        assertEquals(listOf("octocat"), assignees.map { it.login })

        val milestones = repository.getRepoMilestones("square", "okhttp").getOrThrow()
        assertEquals(3, milestones.single().number)
        assertEquals(4, milestones.single().openIssues)
        assertEquals(9, milestones.single().closedIssues)

        assertTrue(repository.setIssueLabels("square", "okhttp", 12, listOf("bug")).isSuccess)
        assertEquals(listOf("bug"), capturedLabels)

        val assignedIssue = repository.setIssueAssignees("square", "okhttp", 12, listOf("octocat")).getOrThrow()
        assertEquals(listOf("octocat"), capturedAssignees)
        assertEquals("I_kwDO123", assignedIssue.nodeId)
        assertEquals(listOf("octocat"), assignedIssue.assignees)

        val clearedMilestoneIssue = repository.setIssueMilestone("square", "okhttp", 12, null).getOrThrow()
        assertNull(capturedMilestone)
        assertNull(clearedMilestoneIssue.milestone)
        assertNull(clearedMilestoneIssue.milestoneNumber)

        assertTrue(repository.requestPullRequestReviewers("square", "okhttp", 12, listOf("alice")).isSuccess)
        assertEquals(listOf("alice"), capturedRequestedReviewers)

        assertTrue(repository.removePullRequestReviewers("square", "okhttp", 12, listOf("alice")).isSuccess)
        assertEquals(listOf("alice"), capturedRemovedReviewers)
    }

    @Test
    fun `graphql review threads and draft mutations parse responses and surface errors`() = runBlocking {
        val capturedRequests = mutableListOf<GraphQlRequestDto>()
        var failNext = false

        val api = fakeApi { methodName, args ->
            when (methodName) {
                "executeGraphQl" -> {
                    val req = args?.get(0) as GraphQlRequestDto
                    capturedRequests += req
                    if (failNext) {
                        Json.decodeFromString<JsonObject>(
                            """{"errors":[{"message":"Resource not accessible by integration"}]}""",
                        )
                    } else if (req.query.contains("reviewThreads")) {
                        Json.decodeFromString<JsonObject>(
                            """
                            {
                              "data": {
                                "repository": {
                                  "pullRequest": {
                                    "reviewThreads": {
                                      "nodes": [
                                        {
                                          "id": "PRRT_1",
                                          "isResolved": false,
                                          "comments": { "nodes": [ { "databaseId": 1001 }, { "databaseId": 1002 } ] }
                                        },
                                        {
                                          "id": "PRRT_2",
                                          "isResolved": true,
                                          "comments": { "nodes": [ { "databaseId": 2001 } ] }
                                        }
                                      ]
                                    }
                                  }
                                }
                              }
                            }
                            """.trimIndent(),
                        )
                    } else {
                        Json.decodeFromString<JsonObject>("""{"data":{}}""")
                    }
                }
                else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
            }
        }

        val repository = DefaultLitHubRepository(
            repoDao = InMemoryRepoDao(),
            notificationDao = InMemoryNotificationDao(),
            preferences = FakeUserPreferencesStore(),
            apiService = api,
        )

        val threads = repository.getPullRequestReviewThreads("square", "okhttp", 42).getOrThrow()
        assertEquals(2, threads.size)
        assertEquals("PRRT_1", threads[0].threadId)
        assertFalse(threads[0].isResolved)
        assertEquals(listOf(1001L, 1002L), threads[0].commentDatabaseIds)
        assertEquals("PRRT_2", threads[1].threadId)
        assertTrue(threads[1].isResolved)
        assertEquals(listOf(2001L), threads[1].commentDatabaseIds)

        assertTrue(repository.markPullRequestReadyForReview("PR_node_1").isSuccess)
        assertTrue(repository.convertPullRequestToDraft("PR_node_1").isSuccess)
        assertTrue(repository.resolveReviewThread("PRRT_1").isSuccess)
        assertTrue(repository.unresolveReviewThread("PRRT_2").isSuccess)
        assertEquals("PR_node_1", capturedRequests[1].variables?.get("pullRequestId")?.jsonPrimitive?.content)
        assertEquals("PRRT_1", capturedRequests[3].variables?.get("threadId")?.jsonPrimitive?.content)

        failNext = true
        val errorResult = repository.resolveReviewThread("PRRT_1")
        assertTrue(errorResult.isFailure)
        assertEquals("Resource not accessible by integration", errorResult.exceptionOrNull()?.message)
    }

    @Test
    fun `comment edit delete and toggle reaction handle add and remove paths`() = runBlocking {
        var existingReactions = mutableListOf(
            GitHubReactionItemDto(id = 77L, content = "+1", user = GitHubOwnerDto(login = "octocat")),
        )
        var deletedReactionId: Long? = null
        var createdReactionContent: String? = null
        var updatedCommentBody: String? = null
        var deletedCommentId: Long? = null

        val api = fakeApi { methodName, args ->
            when (methodName) {
                "updateIssueComment" -> {
                    updatedCommentBody = (args?.get(3) as GitHubUpdateCommentRequestDto).body
                    GitHubIssueCommentDto(
                        id = 55L,
                        user = GitHubOwnerDto(login = "octocat"),
                        body = updatedCommentBody,
                        reactions = GitHubReactionsDto(plusOne = 2, heart = 1),
                    )
                }
                "deleteIssueComment" -> {
                    deletedCommentId = args?.get(2) as Long
                    Response.success(204, Unit)
                }
                "getIssueCommentReactions" -> existingReactions.toList()
                "deleteIssueCommentReaction" -> {
                    deletedReactionId = args?.get(3) as Long
                    existingReactions.removeAll { it.id == deletedReactionId }
                    Response.success(204, Unit)
                }
                "createIssueCommentReaction" -> {
                    createdReactionContent = (args?.get(3) as GitHubCreateReactionRequestDto).content
                    GitHubReactionItemDto(id = 88L, content = createdReactionContent, user = GitHubOwnerDto(login = "octocat"))
                }
                else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
            }
        }

        val repository = DefaultLitHubRepository(
            repoDao = InMemoryRepoDao(),
            notificationDao = InMemoryNotificationDao(),
            preferences = FakeUserPreferencesStore(),
            apiService = api,
        )

        val edited = repository.updateIssueComment("square", "okhttp", 55L, "  Updated body  ").getOrThrow()
        assertEquals("Updated body", updatedCommentBody)
        assertEquals(55L, edited.databaseId)
        assertEquals(mapOf("+1" to 2, "heart" to 1), edited.reactions)

        val removedToggle = repository.toggleIssueCommentReaction("square", "okhttp", 55L, "+1").getOrThrow()
        assertFalse(removedToggle)
        assertEquals(77L, deletedReactionId)

        val addedToggle = repository.toggleIssueCommentReaction("square", "okhttp", 55L, "rocket").getOrThrow()
        assertTrue(addedToggle)
        assertEquals("rocket", createdReactionContent)

        assertTrue(repository.deleteIssueComment("square", "okhttp", 55L).isSuccess)
        assertEquals(55L, deletedCommentId)
    }

    @Test
    fun `createPullRequest and workflow write controls forward requests and map responses`() = runBlocking {
        var capturedPrRequest: GitHubCreatePullRequestRequestDto? = null
        var capturedDispatchRef: String? = null
        val calledActions = mutableListOf<String>()

        val api = fakeApi { methodName, args ->
            when (methodName) {
                "createPullRequest" -> {
                    capturedPrRequest = args?.get(2) as GitHubCreatePullRequestRequestDto
                    GitHubPullRequestDto(
                        id = 900L,
                        nodeId = "PR_kwDO900",
                        number = 99,
                        title = capturedPrRequest.title,
                        body = capturedPrRequest.body,
                        draft = capturedPrRequest.draft,
                        user = GitHubOwnerDto(login = "octocat"),
                        head = GitHubPullRequestBranchDto(ref = capturedPrRequest.head),
                        base = GitHubPullRequestBranchDto(ref = capturedPrRequest.base),
                        assignees = listOf(GitHubOwnerDto(login = "octocat")),
                        milestone = GitHubMilestoneDto(number = 2, title = "v2.0"),
                        requestedReviewers = listOf(GitHubUserDto(login = "alice")),
                    )
                }
                "getRepoWorkflows" -> GitHubWorkflowsResponseDto(
                    totalCount = 1,
                    workflows = listOf(
                        GitHubWorkflowDto(id = 301L, name = "CI", path = ".github/workflows/ci.yml", state = "active"),
                    ),
                )
                "rerunWorkflowRun", "rerunWorkflowFailedJobs", "cancelWorkflowRun" -> {
                    calledActions += methodName
                    Response.success(201, Unit)
                }
                "dispatchWorkflow" -> {
                    calledActions += methodName
                    capturedDispatchRef = (args?.get(3) as GitHubWorkflowDispatchRequestDto).ref
                    Response.success(204, Unit)
                }
                else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
            }
        }

        val repository = DefaultLitHubRepository(
            repoDao = InMemoryRepoDao(),
            notificationDao = InMemoryNotificationDao(),
            preferences = FakeUserPreferencesStore(),
            apiService = api,
        )

        val pr = repository.createPullRequest(
            owner = "square",
            repo = "okhttp",
            title = "Add actions control",
            body = "Summary",
            head = "feat/actions",
            base = "main",
            draft = true,
        ).getOrThrow()
        assertEquals("feat/actions", capturedPrRequest?.head)
        assertEquals(true, capturedPrRequest?.draft)
        assertEquals("PR_kwDO900", pr.nodeId)
        assertTrue(pr.isDraft)
        assertEquals(listOf("octocat"), pr.assignees)
        assertEquals("v2.0", pr.milestone)
        assertEquals(2, pr.milestoneNumber)
        assertEquals(listOf("alice"), pr.requestedReviewers)

        val workflows = repository.getRepoWorkflows("square", "okhttp").getOrThrow()
        assertEquals(1, workflows.size)
        assertEquals(301L, workflows[0].id)
        assertEquals(".github/workflows/ci.yml", workflows[0].path)

        assertTrue(repository.rerunWorkflowRun("square", "okhttp", 10L).isSuccess)
        assertTrue(repository.rerunWorkflowFailedJobs("square", "okhttp", 10L).isSuccess)
        assertTrue(repository.cancelWorkflowRun("square", "okhttp", 10L).isSuccess)
        assertTrue(repository.dispatchWorkflow("square", "okhttp", 301L, "main").isSuccess)
        assertEquals("main", capturedDispatchRef)
        assertEquals(
            listOf("rerunWorkflowRun", "rerunWorkflowFailedJobs", "cancelWorkflowRun", "dispatchWorkflow"),
            calledActions,
        )
    }

    @Test
    fun `loadMoreNotifications upserts pages, preserves local flags, clamps perPage to 50, and stops on short page`() = runBlocking {
        val repoDao = InMemoryRepoDao()
        val notificationDao = InMemoryNotificationDao()
        notificationDao.upsertAll(
            listOf(
                NotificationEntity(
                    id = "notif-p1-1",
                    repoFullName = "octocat/hello-world",
                    title = "Page 1 item",
                    subjectType = "PullRequest",
                    subjectNumber = 1,
                    reason = "REVIEW_REQUESTED",
                    authorLogin = "octocat",
                    updatedAtRelative = "5m ago",
                    isUnread = false,
                    isSaved = true,
                    isDone = false,
                    groupSection = "Today",
                ),
                NotificationEntity(
                    id = "notif-p2-1",
                    repoFullName = "octocat/hello-world",
                    title = "Old cached page 2 item",
                    subjectType = "Issue",
                    subjectNumber = 2,
                    reason = "MENTION",
                    authorLogin = "octocat",
                    updatedAtRelative = "2h ago",
                    isUnread = true,
                    isSaved = true,
                    isDone = true,
                    groupSection = "Today",
                ),
            ),
        )

        val recordedCalls = mutableListOf<Triple<Boolean, Int, Int>>()
        val api = fakeApi { methodName, args ->
            when (methodName) {
                "getNotifications" -> {
                    val all = args?.get(0) as Boolean
                    val perPage = args[1] as Int
                    val page = args[2] as Int
                    recordedCalls += Triple(all, perPage, page)
                    when (page) {
                        2 -> listOf(
                            GitHubNotificationDto(
                                id = "notif-p2-1",
                                unread = true,
                                reason = "mention",
                                updatedAt = "2026-01-01T10:00:00Z",
                                subject = GitHubNotificationSubjectDto(
                                    title = "Updated page 2 item",
                                    type = "Issue",
                                    url = "https://api.github.com/repos/octocat/hello-world/issues/2",
                                ),
                                repository = sampleRepoDto(id = 1L, owner = "octocat", name = "hello-world"),
                            ),
                            GitHubNotificationDto(
                                id = "notif-p2-2",
                                unread = true,
                                reason = "assign",
                                updatedAt = "2026-01-01T09:00:00Z",
                                subject = GitHubNotificationSubjectDto(
                                    title = "Older unread PR",
                                    type = "PullRequest",
                                    url = "https://api.github.com/repos/acme/mobile/pulls/99",
                                ),
                                repository = sampleRepoDto(id = 2L, owner = "acme", name = "mobile"),
                            ),
                        )
                        3 -> listOf(
                            GitHubNotificationDto(
                                id = "notif-p3-1",
                                unread = true,
                                reason = "comment",
                                updatedAt = "2025-12-31T08:00:00Z",
                                subject = GitHubNotificationSubjectDto(
                                    title = "Last item",
                                    type = "Issue",
                                    url = "https://api.github.com/repos/acme/mobile/issues/100",
                                ),
                                repository = sampleRepoDto(id = 2L, owner = "acme", name = "mobile"),
                            ),
                        )
                        else -> emptyList<GitHubNotificationDto>()
                    }
                }
                else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
            }
        }

        val repository = DefaultLitHubRepository(
            repoDao = repoDao,
            notificationDao = notificationDao,
            preferences = FakeUserPreferencesStore(),
            apiService = api,
        )

        // Page 2 with perPage = 2 returns 2 items -> hasNextPage = true
        val page2 = repository.loadMoreNotifications(page = 2, perPage = 2).getOrThrow()
        assertEquals(2, page2.page)
        assertEquals(2, page2.items.size)
        assertTrue(page2.hasNextPage)

        val storedAfterPage2 = notificationDao.observeAll().first().associateBy { it.id }
        assertEquals(setOf("notif-p1-1", "notif-p2-1", "notif-p2-2"), storedAfterPage2.keys)
        assertEquals("Updated page 2 item", storedAfterPage2["notif-p2-1"]?.title)
        assertTrue(storedAfterPage2["notif-p2-1"]?.isSaved == true)
        assertTrue(storedAfterPage2["notif-p2-1"]?.isDone == true)
        assertTrue(storedAfterPage2["notif-p1-1"]?.isSaved == true)

        // Page 3 with perPage = 80 (clamped to 50) returns 1 item (< 50) -> hasNextPage = false
        val page3 = repository.loadMoreNotifications(page = 3, perPage = 80).getOrThrow()
        assertEquals(3, page3.page)
        assertEquals(1, page3.items.size)
        assertFalse(page3.hasNextPage)

        assertEquals(
            listOf(Triple(true, 2, 2), Triple(true, 50, 3)),
            recordedCalls,
        )
        assertEquals(4, notificationDao.observeAll().first().size)
    }

    @Test
    fun `loadMoreNotifications failure preserves cached notifications`() = runBlocking {
        val notificationDao = InMemoryNotificationDao()
        notificationDao.upsertAll(
            listOf(
                NotificationEntity(
                    id = "cached-1",
                    repoFullName = "octocat/hello-world",
                    title = "Cached notification",
                    subjectType = "Issue",
                    subjectNumber = 7,
                    reason = "MENTION",
                    authorLogin = "octocat",
                    updatedAtRelative = "5m ago",
                    isUnread = true,
                    isSaved = false,
                    isDone = false,
                    groupSection = "Today",
                ),
            ),
        )

        val api = fakeApi { methodName, _ ->
            when (methodName) {
                "getNotifications" -> throw IOException("Network offline")
                else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
            }
        }

        val repository = DefaultLitHubRepository(
            repoDao = InMemoryRepoDao(),
            notificationDao = notificationDao,
            preferences = FakeUserPreferencesStore(),
            apiService = api,
        )

        val result = repository.loadMoreNotifications(page = 2)
        assertTrue(result.isFailure)
        assertEquals(listOf("cached-1"), notificationDao.observeAll().first().map { it.id })
    }

    @Test
    fun `refreshAll requests page 1 with perPage 50 and preserves older cached page items`() = runBlocking {
        val repoDao = InMemoryRepoDao()
        val notificationDao = InMemoryNotificationDao()
        notificationDao.upsertAll(
            listOf(
                NotificationEntity(
                    id = "older-p2",
                    repoFullName = "acme/mobile",
                    title = "Older page 2 notification",
                    subjectType = "PullRequest",
                    subjectNumber = 55,
                    reason = "REVIEW_REQUESTED",
                    authorLogin = "acme",
                    updatedAtRelative = "3d ago",
                    isUnread = true,
                    isSaved = true,
                    isDone = false,
                    groupSection = "Earlier",
                ),
            ),
        )

        var capturedNotifArgs: Triple<Boolean, Int, Int>? = null
        val api = fakeApi { methodName, args ->
            when (methodName) {
                "getUserRepos" -> emptyList<GitHubRepoDto>()
                "getNotifications" -> {
                    capturedNotifArgs = Triple(args?.get(0) as Boolean, args[1] as Int, args[2] as Int)
                    listOf(
                        GitHubNotificationDto(
                            id = "fresh-p1",
                            unread = true,
                            reason = "mention",
                            updatedAt = "2026-01-02T00:00:00Z",
                            subject = GitHubNotificationSubjectDto(
                                title = "Fresh page 1 item",
                                type = "Issue",
                                url = "https://api.github.com/repos/octocat/hello-world/issues/1",
                            ),
                            repository = sampleRepoDto(id = 1L, owner = "octocat", name = "hello-world"),
                        ),
                    )
                }
                "searchIssues" -> GitHubSearchIssuesResponseDto(items = emptyList())
                "getUserEvents" -> emptyList<GitHubEventDto>()
                else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
            }
        }

        val repository = DefaultLitHubRepository(
            repoDao = repoDao,
            notificationDao = notificationDao,
            preferences = FakeUserPreferencesStore(),
            apiService = api,
        )

        assertTrue(repository.refreshAll().isSuccess)
        assertEquals(Triple(true, 50, 1), capturedNotifArgs)
        val stored = notificationDao.observeAll().first().associateBy { it.id }
        assertTrue("fresh-p1" in stored)
        assertTrue("older-p2" in stored)
        assertTrue(stored["older-p2"]?.isSaved == true)
    }
}
