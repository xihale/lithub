package com.lithub.android.core.data

import com.lithub.android.core.database.ActivePrEntity
import com.lithub.android.core.database.ActivePrSummaryProjection
import com.lithub.android.core.database.ActivityEventEntity
import com.lithub.android.core.database.CacheMetadataEntity
import com.lithub.android.core.database.FollowingEventEntity
import com.lithub.android.core.database.HomeCacheDao
import com.lithub.android.core.database.NotificationDao
import com.lithub.android.core.database.NotificationEntity
import com.lithub.android.core.database.NotificationFlagProjection
import com.lithub.android.core.database.OfflinePendingActionDao
import com.lithub.android.core.database.OfflinePendingActionEntity
import com.lithub.android.core.database.PendingPkceSession
import com.lithub.android.core.database.RepoDao
import com.lithub.android.core.database.RepoEntity
import com.lithub.android.core.database.RepoSummaryProjection
import com.lithub.android.core.database.SavedReplyDao
import com.lithub.android.core.database.SavedReplyEntity
import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueTemplate
import com.lithub.android.core.model.RepoWatchState
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.UpdateRepoSettingsRequest
import com.lithub.android.core.model.UpdateUserProfileRequest
import com.lithub.android.core.model.UserStatus
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubCheckRunDto
import com.lithub.android.core.network.GitHubCheckRunsResponseDto
import com.lithub.android.core.network.GitHubContentItemDto
import com.lithub.android.core.network.GitHubCreateIssueRequestDto
import com.lithub.android.core.network.GitHubCreatePullRequestRequestDto
import com.lithub.android.core.network.GitHubCreateReactionRequestDto
import com.lithub.android.core.network.GitHubCreatedIssueDto
import com.lithub.android.core.network.GitHubEnvironmentDto
import com.lithub.android.core.network.GitHubEnvironmentsResponseDto
import com.lithub.android.core.network.GitHubEventDto
import com.lithub.android.core.network.GitHubEventRepoDto
import com.lithub.android.core.network.GitHubIssueCommentDto
import com.lithub.android.core.network.GitHubIssueDto
import com.lithub.android.core.network.GitHubLabelDto
import com.lithub.android.core.network.GitHubMergePullRequestRequestDto
import com.lithub.android.core.network.GitHubMergePullRequestResponseDto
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
import com.lithub.android.core.network.GitHubReleaseDto
import com.lithub.android.core.network.GitHubRepoDto
import com.lithub.android.core.network.GitHubRepoSubscriptionDto
import com.lithub.android.core.network.GitHubRepoSubscriptionRequestDto
import com.lithub.android.core.network.GitHubRequestedReviewersRequestDto
import com.lithub.android.core.network.GitHubSearchIssueItemDto
import com.lithub.android.core.network.GitHubSearchIssuesResponseDto
import com.lithub.android.core.network.GitHubSetLabelsRequestDto
import com.lithub.android.core.network.GitHubThreadSubscriptionRequestDto
import com.lithub.android.core.network.GitHubUpdateCommentRequestDto
import com.lithub.android.core.network.GitHubUpdateIssueAssigneesRequestDto
import com.lithub.android.core.network.GitHubUpdateIssueMilestoneRequestDto
import com.lithub.android.core.network.GitHubUpdateRepoRequestDto
import com.lithub.android.core.network.GitHubUserDto
import com.lithub.android.core.network.GitHubWorkflowDispatchRequestDto
import com.lithub.android.core.network.GitHubWorkflowDto
import com.lithub.android.core.network.GitHubWorkflowRunDto
import com.lithub.android.core.network.GitHubWorkflowRunsResponseDto
import com.lithub.android.core.network.GitHubWorkflowsResponseDto
import com.lithub.android.core.network.GraphQlRequestDto
import com.lithub.android.core.network.HttpCacheController
import com.lithub.android.core.network.RepoPermissionsDto
import com.lithub.android.core.network.UpdateAuthenticatedUserRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.Headers
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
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
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

class DefaultLitHubRepositoryTest {
    private class InMemoryRepoDao : RepoDao {
        val state = MutableStateFlow<List<RepoEntity>>(emptyList())
        var writeCount: Int = 0

        override fun observeAll(): Flow<List<RepoEntity>> = state

        override fun observeAllSummaries(): Flow<List<RepoSummaryProjection>> =
            state.map { list -> list.map { it.toSummaryProjection() } }

        override fun observeCount(): Flow<Int> = state.map { it.size }

        override fun observeTopSummaries(limit: Int): Flow<List<RepoSummaryProjection>> =
            state.map { list ->
                list
                    .sortedWith(compareByDescending<RepoEntity> { it.isPinned }.thenByDescending { it.starsCount })
                    .take(limit)
                    .map { it.toSummaryProjection() }
            }

        override fun observeByFullName(
            owner: String,
            name: String,
        ): Flow<RepoEntity?> = state.map { list -> list.firstOrNull { it.owner == owner && it.name == name } }

        override suspend fun getAllOnce(): List<RepoEntity> = state.value

        override suspend fun getByFullName(
            owner: String,
            name: String,
        ): RepoEntity? = state.value.firstOrNull { it.owner == owner && it.name == name }

        override suspend fun upsertAll(repos: List<RepoEntity>) {
            writeCount++
            val map = state.value.associateBy { it.id }.toMutableMap()
            repos.forEach { map[it.id] = it }
            state.value = map.values.toList()
        }

        override suspend fun toggleStar(repoId: String) {
            state.value =
                state.value.map { repo ->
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
        var singleRowWriteCount: Int = 0
        var batchWriteCount: Int = 0
        val batchChunkSizes = mutableListOf<Int>()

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

        override suspend fun unmarkDone(id: String) {
            state.value = state.value.map { if (it.id == id) it.copy(isDone = false) else it }
        }

        override suspend fun toggleSaved(id: String) {
            singleRowWriteCount++
            state.value = state.value.map { if (it.id == id) it.copy(isSaved = !it.isSaved) else it }
        }

        override suspend fun markRead(id: String) {
            singleRowWriteCount++
            state.value = state.value.map { if (it.id == id) it.copy(isUnread = false) else it }
        }

        override suspend fun markUnread(id: String) {
            singleRowWriteCount++
            state.value = state.value.map { if (it.id == id) it.copy(isUnread = true) else it }
        }

        override suspend fun markDoneIds(ids: List<String>) {
            batchWriteCount++
            batchChunkSizes += ids.size
            val idSet = ids.toSet()
            state.value = state.value.map { if (it.id in idSet) it.copy(isDone = true, isUnread = false) else it }
        }

        override suspend fun markReadIds(ids: List<String>) {
            batchWriteCount++
            batchChunkSizes += ids.size
            val idSet = ids.toSet()
            state.value = state.value.map { if (it.id in idSet) it.copy(isUnread = false) else it }
        }

        override suspend fun markUnreadIds(ids: List<String>) {
            batchWriteCount++
            batchChunkSizes += ids.size
            val idSet = ids.toSet()
            state.value = state.value.map { if (it.id in idSet) it.copy(isUnread = true) else it }
        }

        override suspend fun toggleSavedIds(ids: List<String>) {
            batchWriteCount++
            batchChunkSizes += ids.size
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

    private class FakeUserPreferencesStore(
        var token: String? = "ghp_test_token",
        initialUser: GitHubUser? = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = ""),
    ) : UserPreferencesStore {
        var accessTokenReads: Int = 0
        private val cachedUserState = MutableStateFlow(initialUser)
        private val clientIdState = MutableStateFlow<String?>(null)
        private val themeState = MutableStateFlow(ThemeMode.LIGHT)
        private val codeThemeState = MutableStateFlow(CodeTheme.VITESSE)
        private val dynamicColorState = MutableStateFlow(false)
        private val pinnedRepoIdsState = MutableStateFlow<List<String>>(emptyList())
        private var pendingPkce: PendingPkceSession? = null

        override val oauthClientIdFlow: Flow<String?> = clientIdState
        override val cachedUserFlow: Flow<GitHubUser?> = cachedUserState
        override val themeMode: Flow<ThemeMode> = themeState

        override fun observePinnedRepoIds(): Flow<List<String>> = pinnedRepoIdsState

        override suspend fun setPinnedRepoIds(ids: List<String>) {
            pinnedRepoIdsState.value = ids
        }

        override suspend fun setThemeMode(mode: ThemeMode) {
            themeState.value = mode
        }

        override suspend fun setCodeTheme(theme: CodeTheme) {
            codeThemeState.value = theme
        }

        override suspend fun setDynamicColor(enabled: Boolean) {
            dynamicColorState.value = enabled
        }

        override suspend fun getAccessToken(): String? {
            accessTokenReads++
            return token
        }

        override suspend fun setAccessToken(token: String?) {
            this.token = token
        }

        override suspend fun setOAuthClientId(clientId: String?) {
            clientIdState.value = clientId
        }

        override suspend fun setCachedUser(user: GitHubUser?) {
            cachedUserState.value = user
        }

        override suspend fun getPendingPkceSession(): PendingPkceSession? = pendingPkce

        override suspend fun setPendingPkceSession(session: PendingPkceSession?) {
            pendingPkce = session
        }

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
    ): GitHubRepoDto =
        GitHubRepoDto(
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
    fun `refreshAll preserves existing notification isSaved and isDone flags`() =
        runBlocking {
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

            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "getUserRepos" -> listOf(sampleRepoDto(id = 1L, owner = "octocat", name = "hello-world"))
                        "getNotifications" ->
                            listOf(
                                GitHubNotificationDto(
                                    id = "notif-1",
                                    unread = true,
                                    reason = "mention",
                                    updatedAt = "2026-01-02T00:00:00Z",
                                    subject =
                                        GitHubNotificationSubjectDto(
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
                                    subject =
                                        GitHubNotificationSubjectDto(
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

            val repository =
                DefaultLitHubRepository(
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
    fun `getRepoOverview reflects real 204 and 404 star state for external repos`() =
        runBlocking {
            val repoDao = InMemoryRepoDao()
            val notificationDao = InMemoryNotificationDao()
            var starResponseCode = 204

            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "getRepo" -> sampleRepoDto(id = 200L, owner = "square", name = "okhttp")
                        "getRepoReadme" -> GitHubReadmeDto(content = "", encoding = "base64")
                        "getRepoSubscription" -> Response.success(GitHubRepoSubscriptionDto(subscribed = false))
                        "isRepoStarred" ->
                            if (starResponseCode == 204) {
                                Response.success(204, Unit)
                            } else {
                                Response.error<Unit>(404, "".toResponseBody("application/json".toMediaType()))
                            }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = repoDao,
                    notificationDao = notificationDao,
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val starredSummary = repository.getRepoOverview("square", "okhttp")
            assertNotNull(starredSummary)
            assertTrue("Expected isStarred=true for HTTP 204", starredSummary!!.isStarred)

            starResponseCode = 404
            val unstarredSummary =
                repository.withForceRefresh {
                    repository.getRepoOverview("square", "okhttp")
                }
            assertNotNull(unstarredSummary)
            assertFalse("Expected isStarred=false for HTTP 404", unstarredSummary!!.isStarred)
        }

    @Test
    fun `toggleStar rolls back local star state and count when API call fails`() =
        runBlocking {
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

            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "starRepository" -> throw IOException("Network error")
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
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
    fun `prDetailsCache and diffFilesCache cap at 20 entries and evict oldest`() =
        runBlocking {
            val repoDao = InMemoryRepoDao()
            val notificationDao = InMemoryNotificationDao()

            val api =
                fakeApi { methodName, args ->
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

            val repository =
                DefaultLitHubRepository(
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
    fun `getRepoOverview maps 200 subscribed, 200 ignored, 404 unsubscribed and subscribers_count`() =
        runBlocking {
            val repoDao = InMemoryRepoDao()
            val notificationDao = InMemoryNotificationDao()
            var subscriptionResponse: Response<GitHubRepoSubscriptionDto> =
                Response.success(GitHubRepoSubscriptionDto(subscribed = true, ignored = false))

            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "getRepo" ->
                            sampleRepoDto(
                                id = 300L,
                                owner = "square",
                                name = "okhttp",
                                stars = 999,
                                subscribers = 123,
                            )
                        "getRepoReadme" -> GitHubReadmeDto(content = "", encoding = "base64")
                        "getRepoSubscription" -> subscriptionResponse
                        "isRepoStarred" ->
                            Response.error<Unit>(
                                404,
                                "".toResponseBody("application/json".toMediaType()),
                            )
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = repoDao,
                    notificationDao = notificationDao,
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val watchingSummary = repository.getRepoOverview("square", "okhttp")
            assertNotNull(watchingSummary)
            assertEquals(RepoWatchState.WATCHING, watchingSummary!!.watchState)
            assertEquals(123, watchingSummary.watchersCount)

            subscriptionResponse = Response.success(GitHubRepoSubscriptionDto(subscribed = false, ignored = true))
            val ignoringSummary =
                repository.withForceRefresh {
                    repository.getRepoOverview("square", "okhttp")
                }
            assertNotNull(ignoringSummary)
            assertEquals(RepoWatchState.IGNORING, ignoringSummary!!.watchState)
            assertEquals(123, ignoringSummary.watchersCount)

            subscriptionResponse = Response.error(404, "".toResponseBody("application/json".toMediaType()))
            val notWatchingSummary =
                repository.withForceRefresh {
                    repository.getRepoOverview("square", "okhttp")
                }
            assertNotNull(notWatchingSummary)
            assertEquals(RepoWatchState.NOT_WATCHING, notWatchingSummary!!.watchState)
        }

    @Test
    fun `setRepoWatchState sends PUT for watching and ignoring and DELETE for not watching`() =
        runBlocking {
            val repoDao = InMemoryRepoDao()
            val notificationDao = InMemoryNotificationDao()
            val recordedPutRequests = mutableListOf<GitHubRepoSubscriptionRequestDto>()
            var deleteCallCount = 0
            var deleteResponseCode = 204

            val api =
                fakeApi { methodName, args ->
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
                                Response.error<Unit>(
                                    deleteResponseCode,
                                    "".toResponseBody("application/json".toMediaType()),
                                )
                            }
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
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
    fun `getUserPublicEvents routes organizations to org events and handles 403 or 404 gracefully`() =
        runBlocking {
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

            val api =
                fakeApi { methodName, _ ->
                    calledMethods += methodName
                    when (methodName) {
                        "getOrgPublicEvents" -> orgBehavior()
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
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
            val forbiddenResult =
                repository.withForceRefresh {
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
            val notFoundResult =
                repository.withForceRefresh {
                    repository.getUserPublicEvents("zigcc", isOrganization = true)
                }
            assertTrue(notFoundResult.isSuccess)
            assertTrue(notFoundResult.getOrNull().orEmpty().isEmpty())
        }

    @Test
    fun `getUserPublicEvents falls back to org events on non-rate-limit 403 but propagates rate-limit 403`() =
        runBlocking {
            val repoDao = InMemoryRepoDao()
            val notificationDao = InMemoryNotificationDao()
            val calledMethods = mutableListOf<String>()
            var rateLimited = false

            val api =
                fakeApi { methodName, _ ->
                    calledMethods += methodName
                    when (methodName) {
                        "getUserPublicEvents" -> {
                            val rawResponse =
                                okhttp3.Response
                                    .Builder()
                                    .request(
                                        Request
                                            .Builder()
                                            .url(
                                                "https://api.github.com/users/zigcc/events/public",
                                            ).build(),
                                    ).protocol(Protocol.HTTP_1_1)
                                    .code(403)
                                    .message("Forbidden")
                                    .headers(
                                        if (rateLimited) {
                                            Headers.headersOf("X-RateLimit-Remaining", "0")
                                        } else {
                                            Headers.headersOf("X-RateLimit-Remaining", "59")
                                        },
                                    ).build()
                            throw HttpException(
                                Response.error<List<GitHubEventDto>>(
                                    """{"message":"Forbidden"}""".toResponseBody("application/json".toMediaType()),
                                    rawResponse,
                                ),
                            )
                        }
                        "getOrgPublicEvents" ->
                            listOf(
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

            val repository =
                DefaultLitHubRepository(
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
            val rateLimitResult =
                repository.withForceRefresh {
                    repository.getUserPublicEvents("zigcc", isOrganization = false)
                }
            assertTrue(rateLimitResult.isFailure)
            assertEquals(listOf("getUserPublicEvents"), calledMethods)
        }

    @Test
    fun `getUserProfile checks isFollowing for organizations`() =
        runBlocking {
            val repoDao = InMemoryRepoDao()
            val notificationDao = InMemoryNotificationDao()
            val preferences =
                FakeUserPreferencesStore().apply {
                    setAccessToken("ghp_test_token")
                }

            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "getUser" ->
                            GitHubUserDto(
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

            val repository =
                DefaultLitHubRepository(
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
    fun `triage metadata queries and mutations map and forward payloads`() =
        runBlocking {
            var capturedLabels: List<String>? = null
            var capturedAssignees: List<String>? = null
            var capturedMilestone: Int? = -1
            var capturedRequestedReviewers: List<String>? = null
            var capturedRemovedReviewers: List<String>? = null

            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "getRepoLabels" ->
                            listOf(
                                GitHubLabelDto(name = "bug", color = "d73a4a", description = "Something isn't working"),
                            )
                        "getRepoAssignees" ->
                            listOf(
                                GitHubUserDto(login = "octocat", avatarUrl = "https://example.com/octocat.png"),
                            )
                        "getRepoMilestones" ->
                            listOf(
                                GitHubMilestoneDto(
                                    number = 3,
                                    title = "v1.0",
                                    state = "open",
                                    openIssues = 4,
                                    closedIssues = 9,
                                ),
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

            val repository =
                DefaultLitHubRepository(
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
    fun `graphql review threads and draft mutations parse responses and surface errors`() =
        runBlocking {
            val capturedRequests = mutableListOf<GraphQlRequestDto>()
            var failNext = false

            val api =
                fakeApi { methodName, args ->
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

            val repository =
                DefaultLitHubRepository(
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
            assertEquals(
                "PR_node_1",
                capturedRequests[1]
                    .variables
                    ?.get("pullRequestId")
                    ?.jsonPrimitive
                    ?.content,
            )
            assertEquals(
                "PRRT_1",
                capturedRequests[3]
                    .variables
                    ?.get("threadId")
                    ?.jsonPrimitive
                    ?.content,
            )

            failNext = true
            val errorResult = repository.resolveReviewThread("PRRT_1")
            assertTrue(errorResult.isFailure)
            assertEquals("Resource not accessible by integration", errorResult.exceptionOrNull()?.message)
        }

    @Test
    fun `comment edit delete and toggle reaction handle add and remove paths`() =
        runBlocking {
            val existingReactions =
                mutableListOf(
                    GitHubReactionItemDto(id = 77L, content = "+1", user = GitHubOwnerDto(login = "octocat")),
                )
            val calledMethods = mutableListOf<String>()
            var deletedReactionId: Long? = null
            var createdReactionContent: String? = null
            var updatedCommentBody: String? = null
            var deletedCommentId: Long? = null

            val api =
                fakeApi { methodName, args ->
                    calledMethods += methodName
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
                        "deleteIssueCommentReaction" -> {
                            deletedReactionId = args?.get(3) as Long
                            existingReactions.removeAll { it.id == deletedReactionId }
                            Response.success(204, Unit)
                        }
                        "createIssueCommentReaction" -> {
                            val content = (args?.get(3) as GitHubCreateReactionRequestDto).content
                            createdReactionContent = content
                            val existing =
                                existingReactions.firstOrNull {
                                    it.content.equals(content, ignoreCase = true) &&
                                        it.user.login.equals("octocat", ignoreCase = true)
                                }
                            if (existing != null) {
                                Response.success(200, existing)
                            } else {
                                val created =
                                    GitHubReactionItemDto(
                                        id = 88L,
                                        content = content,
                                        user = GitHubOwnerDto(login = "octocat"),
                                    )
                                existingReactions += created
                                Response.success(201, created)
                            }
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val edited = repository.updateIssueComment("square", "okhttp", 55L, "  Updated body  ").getOrThrow()
            assertEquals("Updated body", updatedCommentBody)
            assertEquals(55L, edited.databaseId)
            assertEquals(mapOf("+1" to 2, "heart" to 1), edited.reactions)

            calledMethods.clear()
            val removedToggle = repository.toggleIssueCommentReaction("square", "okhttp", 55L, "+1").getOrThrow()
            assertFalse(removedToggle)
            assertEquals(77L, deletedReactionId)
            assertEquals(listOf("createIssueCommentReaction", "deleteIssueCommentReaction"), calledMethods)

            calledMethods.clear()
            val addedToggle = repository.toggleIssueCommentReaction("square", "okhttp", 55L, "rocket").getOrThrow()
            assertTrue(addedToggle)
            assertEquals("rocket", createdReactionContent)
            assertEquals(listOf("createIssueCommentReaction"), calledMethods)

            assertTrue(repository.deleteIssueComment("square", "okhttp", 55L).isSuccess)
            assertEquals(55L, deletedCommentId)
        }

    @Test
    fun `issue reactions get delete and toggle handle add remove and signed out paths`() =
        runBlocking {
            val existingReactions =
                mutableListOf(
                    GitHubReactionItemDto(id = 101L, content = "+1", user = GitHubOwnerDto(login = "octocat")),
                    GitHubReactionItemDto(id = 102L, content = "heart", user = GitHubOwnerDto(login = "alice")),
                )
            val calledMethods = mutableListOf<String>()
            var deletedReactionId: Long? = null
            var createdReactionContent: String? = null

            val api =
                fakeApi { methodName, args ->
                    calledMethods += methodName
                    when (methodName) {
                        "getIssueReactions" -> existingReactions.toList()
                        "deleteIssueReaction" -> {
                            deletedReactionId = args?.get(3) as Long
                            existingReactions.removeAll { it.id == deletedReactionId }
                            Response.success(204, Unit)
                        }
                        "createIssueReaction" -> {
                            val content = (args?.get(3) as GitHubCreateReactionRequestDto).content
                            createdReactionContent = content
                            val existing =
                                existingReactions.firstOrNull {
                                    it.content.equals(content, ignoreCase = true) &&
                                        it.user.login.equals("octocat", ignoreCase = true)
                                }
                            if (existing != null) {
                                Response.success(200, existing)
                            } else {
                                val created =
                                    GitHubReactionItemDto(
                                        id = 103L,
                                        content = content,
                                        user = GitHubOwnerDto(login = "octocat"),
                                    )
                                existingReactions += created
                                Response.success(201, created)
                            }
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val preferences = FakeUserPreferencesStore()
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = preferences,
                    apiService = api,
                )

            val fetched = repository.getIssueReactions("square", "okhttp", 42).getOrThrow()
            assertEquals(2, fetched.size)
            assertEquals(101L, fetched[0].id)
            assertEquals("+1", fetched[0].content)
            assertEquals("octocat", fetched[0].userLogin)

            calledMethods.clear()
            val removedToggle = repository.toggleIssueReaction("square", "okhttp", 42, "+1").getOrThrow()
            assertFalse(removedToggle)
            assertEquals(101L, deletedReactionId)
            assertEquals(listOf("createIssueReaction", "deleteIssueReaction"), calledMethods)

            calledMethods.clear()
            val addedToggle = repository.toggleIssueReaction("square", "okhttp", 42, "confused").getOrThrow()
            assertTrue(addedToggle)
            assertEquals("confused", createdReactionContent)
            assertEquals(listOf("createIssueReaction"), calledMethods)

            // Signed-out user can still read reactions but cannot toggle
            preferences.token = null
            calledMethods.clear()
            assertTrue(repository.getIssueReactions("square", "okhttp", 42).isSuccess)
            assertTrue(repository.toggleIssueReaction("square", "okhttp", 42, "+1").isFailure)
            assertEquals(listOf("getIssueReactions"), calledMethods)
        }

    @Test
    fun `reaction toggles avoid upfront list and user fetches even on user cache miss`() =
        runBlocking {
            val calledMethods = mutableListOf<String>()
            val deletedIssueIds = mutableListOf<Long>()
            val deletedCommentIds = mutableListOf<Long>()

            val api =
                fakeApi { methodName, args ->
                    calledMethods += methodName
                    when (methodName) {
                        "createIssueReaction" -> {
                            val content = (args?.get(3) as GitHubCreateReactionRequestDto).content
                            if (content == "+1") {
                                Response.success(
                                    200,
                                    GitHubReactionItemDto(
                                        id = 501L,
                                        content = content,
                                        user = GitHubOwnerDto(login = "octocat"),
                                    ),
                                )
                            } else {
                                Response.success(
                                    201,
                                    GitHubReactionItemDto(
                                        id = 502L,
                                        content = content,
                                        user = GitHubOwnerDto(login = "octocat"),
                                    ),
                                )
                            }
                        }
                        "deleteIssueReaction" -> {
                            deletedIssueIds += args?.get(3) as Long
                            Response.success(204, Unit)
                        }
                        "createIssueCommentReaction" -> {
                            val content = (args?.get(3) as GitHubCreateReactionRequestDto).content
                            if (content == "heart") {
                                Response.success(
                                    200,
                                    GitHubReactionItemDto(
                                        id = 601L,
                                        content = content,
                                        user = GitHubOwnerDto(login = "octocat"),
                                    ),
                                )
                            } else {
                                Response.success(
                                    201,
                                    GitHubReactionItemDto(
                                        id = 602L,
                                        content = content,
                                        user = GitHubOwnerDto(login = "octocat"),
                                    ),
                                )
                            }
                        }
                        "deleteIssueCommentReaction" -> {
                            deletedCommentIds += args?.get(3) as Long
                            Response.success(204, Unit)
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(initialUser = null),
                    apiService = api,
                )

            calledMethods.clear()
            assertTrue(repository.toggleIssueReaction("square", "okhttp", 42, "rocket").getOrThrow())
            assertEquals(1, calledMethods.size)
            assertEquals(listOf("createIssueReaction"), calledMethods)

            calledMethods.clear()
            assertFalse(repository.toggleIssueReaction("square", "okhttp", 42, "+1").getOrThrow())
            assertEquals(2, calledMethods.size)
            assertEquals(listOf("createIssueReaction", "deleteIssueReaction"), calledMethods)
            assertEquals(listOf(501L), deletedIssueIds)

            calledMethods.clear()
            assertTrue(repository.toggleIssueCommentReaction("square", "okhttp", 55L, "eyes").getOrThrow())
            assertEquals(1, calledMethods.size)
            assertEquals(listOf("createIssueCommentReaction"), calledMethods)

            calledMethods.clear()
            assertFalse(repository.toggleIssueCommentReaction("square", "okhttp", 55L, "heart").getOrThrow())
            assertEquals(2, calledMethods.size)
            assertEquals(listOf("createIssueCommentReaction", "deleteIssueCommentReaction"), calledMethods)
            assertEquals(listOf(601L), deletedCommentIds)

            assertFalse(calledMethods.contains("getIssueReactions"))
            assertFalse(calledMethods.contains("getAuthenticatedUser"))
        }

    @Test
    fun `reaction toggles fail cleanly on invalid input signed out callers and bad HTTP responses`() =
        runBlocking {
            val calledMethods = mutableListOf<String>()
            var createResponse: Response<GitHubReactionItemDto> =
                Response.success(
                    201,
                    GitHubReactionItemDto(id = 1L, content = "+1"),
                )
            var deleteResponse: Response<Unit> = Response.success(204, Unit)

            val api =
                fakeApi { methodName, _ ->
                    calledMethods += methodName
                    when (methodName) {
                        "createIssueReaction", "createIssueCommentReaction" -> createResponse
                        "deleteIssueReaction", "deleteIssueCommentReaction" -> deleteResponse
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val preferences = FakeUserPreferencesStore()
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = preferences,
                    apiService = api,
                )

            // Blank content makes 0 HTTP calls
            assertTrue(repository.toggleIssueReaction("square", "okhttp", 42, "   ").isFailure)
            assertTrue(repository.toggleIssueCommentReaction("square", "okhttp", 55L, "   ").isFailure)
            assertTrue(calledMethods.isEmpty())

            // Signed-out caller makes 0 HTTP calls
            preferences.token = null
            assertTrue(repository.toggleIssueReaction("square", "okhttp", 42, "+1").isFailure)
            assertTrue(repository.toggleIssueCommentReaction("square", "okhttp", 55L, "+1").isFailure)
            assertTrue(calledMethods.isEmpty())
            preferences.token = "ghp_test_token"

            // Non-2xx create response fails without calling delete
            createResponse =
                Response.error(
                    422,
                    """{"message":"Validation Failed"}""".toResponseBody("application/json".toMediaType()),
                )
            calledMethods.clear()
            assertTrue(repository.toggleIssueReaction("square", "okhttp", 42, "+1").isFailure)
            assertEquals(listOf("createIssueReaction"), calledMethods)
            calledMethods.clear()
            assertTrue(repository.toggleIssueCommentReaction("square", "okhttp", 55L, "+1").isFailure)
            assertEquals(listOf("createIssueCommentReaction"), calledMethods)

            // HTTP 200 with null body fails without calling delete
            createResponse = Response.success(200, null as GitHubReactionItemDto?)
            calledMethods.clear()
            assertTrue(repository.toggleIssueReaction("square", "okhttp", 42, "+1").isFailure)
            assertEquals(listOf("createIssueReaction"), calledMethods)
            calledMethods.clear()
            assertTrue(repository.toggleIssueCommentReaction("square", "okhttp", 55L, "+1").isFailure)
            assertEquals(listOf("createIssueCommentReaction"), calledMethods)

            // HTTP 200 with non-positive reaction ID (0L and -5L) fails without calling delete
            for (invalidId in listOf(0L, -5L)) {
                createResponse = Response.success(200, GitHubReactionItemDto(id = invalidId, content = "+1"))
                calledMethods.clear()
                assertTrue(repository.toggleIssueReaction("square", "okhttp", 42, "+1").isFailure)
                assertEquals(listOf("createIssueReaction"), calledMethods)
                calledMethods.clear()
                assertTrue(repository.toggleIssueCommentReaction("square", "okhttp", 55L, "+1").isFailure)
                assertEquals(listOf("createIssueCommentReaction"), calledMethods)
            }

            // Failed delete response after HTTP 200 create fails
            createResponse = Response.success(200, GitHubReactionItemDto(id = 99L, content = "+1"))
            deleteResponse =
                Response.error(
                    500,
                    """{"message":"Internal Server Error"}""".toResponseBody("application/json".toMediaType()),
                )
            calledMethods.clear()
            assertTrue(repository.toggleIssueReaction("square", "okhttp", 42, "+1").isFailure)
            assertEquals(listOf("createIssueReaction", "deleteIssueReaction"), calledMethods)
            calledMethods.clear()
            assertTrue(repository.toggleIssueCommentReaction("square", "okhttp", 55L, "+1").isFailure)
            assertEquals(listOf("createIssueCommentReaction", "deleteIssueCommentReaction"), calledMethods)
        }

    @Test
    fun `createPullRequest and workflow write controls forward requests and map responses`() =
        runBlocking {
            var capturedPrRequest: GitHubCreatePullRequestRequestDto? = null
            var capturedDispatchRef: String? = null
            val calledActions = mutableListOf<String>()

            val api =
                fakeApi { methodName, args ->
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
                        "getRepoWorkflows" ->
                            GitHubWorkflowsResponseDto(
                                totalCount = 1,
                                workflows =
                                    listOf(
                                        GitHubWorkflowDto(
                                            id = 301L,
                                            name = "CI",
                                            path = ".github/workflows/ci.yml",
                                            state = "active",
                                        ),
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

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val pr =
                repository
                    .createPullRequest(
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
    fun `dispatchWorkflow forwards inputs when non-empty and omits when empty`() =
        runBlocking {
            val capturedRequests = mutableListOf<GitHubWorkflowDispatchRequestDto>()
            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "dispatchWorkflow" -> {
                            capturedRequests += args?.get(3) as GitHubWorkflowDispatchRequestDto
                            Response.success(204, Unit)
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            assertTrue(repository.dispatchWorkflow("square", "okhttp", 301L, "main", emptyMap()).isSuccess)
            assertTrue(
                repository
                    .dispatchWorkflow(
                        owner = "square",
                        repo = "okhttp",
                        workflowId = 301L,
                        ref = "release/v1",
                        inputs = mapOf("env" to "staging", "dry_run" to "true"),
                    ).isSuccess,
            )

            assertEquals(2, capturedRequests.size)
            assertEquals("main", capturedRequests[0].ref)
            assertEquals(null, capturedRequests[0].inputs)
            assertEquals("release/v1", capturedRequests[1].ref)
            assertEquals(mapOf("env" to "staging", "dry_run" to "true"), capturedRequests[1].inputs)
        }

    @Test
    fun `getRepoEnvironments caches 200 responses and bypasses cache on withForceRefresh`() =
        runBlocking {
            var environmentCalls = 0
            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "getRepoEnvironments" -> {
                            environmentCalls += 1
                            Response.success(
                                GitHubEnvironmentsResponseDto(
                                    totalCount = 2,
                                    environments =
                                        listOf(
                                            GitHubEnvironmentDto(id = 1L, name = "staging"),
                                            GitHubEnvironmentDto(id = 2L, name = "production"),
                                        ),
                                ),
                            )
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            assertEquals(
                listOf("staging", "production"),
                repository.getRepoEnvironments("square", "okhttp").getOrThrow(),
            )
            assertEquals(
                listOf("staging", "production"),
                repository.getRepoEnvironments("square", "okhttp").getOrThrow(),
            )
            assertEquals(1, environmentCalls)

            assertEquals(
                listOf("staging", "production"),
                repository.withForceRefresh { repository.getRepoEnvironments("square", "okhttp") }.getOrThrow(),
            )
            assertEquals(2, environmentCalls)
        }

    @Test
    fun `getRepoEnvironments caches 403 and 404 empty responses and skips caching 5xx errors`() =
        runBlocking {
            val statusByRepo =
                mapOf(
                    "square/forbidden" to 403,
                    "square/missing" to 404,
                    "square/broken" to 500,
                )
            val callsByRepo = mutableMapOf<String, Int>()
            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "getRepoEnvironments" -> {
                            val key = "${args?.get(0)}/${args?.get(1)}"
                            callsByRepo[key] = (callsByRepo[key] ?: 0) + 1
                            Response.error<GitHubEnvironmentsResponseDto>(
                                statusByRepo.getValue(key),
                                "".toResponseBody("application/json".toMediaType()),
                            )
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            assertEquals(emptyList<String>(), repository.getRepoEnvironments("square", "forbidden").getOrThrow())
            assertEquals(emptyList<String>(), repository.getRepoEnvironments("square", "forbidden").getOrThrow())
            assertEquals(1, callsByRepo["square/forbidden"])

            assertEquals(emptyList<String>(), repository.getRepoEnvironments("square", "missing").getOrThrow())
            assertEquals(emptyList<String>(), repository.getRepoEnvironments("square", "missing").getOrThrow())
            assertEquals(1, callsByRepo["square/missing"])

            assertTrue(repository.getRepoEnvironments("square", "broken").isFailure)
            assertTrue(repository.getRepoEnvironments("square", "broken").isFailure)
            assertEquals(2, callsByRepo["square/broken"])
        }

    @Test
    fun `getRepoWorkflows caches responses and bypasses cache on withForceRefresh`() =
        runBlocking {
            var workflowCalls = 0
            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "getRepoWorkflows" -> {
                            workflowCalls += 1
                            GitHubWorkflowsResponseDto(
                                totalCount = 1,
                                workflows =
                                    listOf(
                                        GitHubWorkflowDto(
                                            id = workflowCalls.toLong(),
                                            name = "CI #$workflowCalls",
                                            path = ".github/workflows/ci.yml",
                                            state = "active",
                                        ),
                                    ),
                            )
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val first = repository.getRepoWorkflows("square", "okhttp").getOrThrow()
            val second = repository.getRepoWorkflows("square", "okhttp").getOrThrow()
            assertEquals(1, workflowCalls)
            assertEquals("CI #1", first.single().name)
            assertEquals("CI #1", second.single().name)

            val refreshed = repository.withForceRefresh { repository.getRepoWorkflows("square", "okhttp") }.getOrThrow()
            assertEquals(2, workflowCalls)
            assertEquals("CI #2", refreshed.single().name)
        }

    @Test
    fun `resolveArtifactDownloadUrl accepts HTTPS redirect targets and rejects non-HTTPS targets`() =
        runBlocking {
            val api =
                fakeApi { methodName, _ ->
                    throw UnsupportedOperationException("Unexpected API call: $methodName")
                }

            fun repositoryWithLocation(locationHeader: String): DefaultLitHubRepository {
                val client =
                    OkHttpClient
                        .Builder()
                        .addInterceptor { chain ->
                            okhttp3.Response
                                .Builder()
                                .request(chain.request())
                                .protocol(Protocol.HTTP_1_1)
                                .code(302)
                                .message("Found")
                                .header("Location", locationHeader)
                                .body("".toResponseBody("text/plain".toMediaType()))
                                .build()
                        }.build()
                return DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                    okHttpClient = client,
                )
            }

            val httpsTarget = "https://pipelines.actions.githubusercontent.com/artifact-123.zip"
            val httpsResult =
                repositoryWithLocation(httpsTarget)
                    .resolveArtifactDownloadUrl("square", "okhttp", 123L)
            assertTrue(httpsResult.isSuccess)
            assertEquals(httpsTarget, httpsResult.getOrThrow())

            val relativeResult =
                repositoryWithLocation("/downloads/artifact-123.zip")
                    .resolveArtifactDownloadUrl("square", "okhttp", 123L)
            assertTrue(relativeResult.isSuccess)
            assertEquals("https://api.github.com/downloads/artifact-123.zip", relativeResult.getOrThrow())

            val httpResult =
                repositoryWithLocation("http://insecure.example.com/artifact-123.zip")
                    .resolveArtifactDownloadUrl("square", "okhttp", 123L)
            assertTrue(httpResult.isFailure)

            val ftpResult =
                repositoryWithLocation("ftp://example.com/artifact-123.zip")
                    .resolveArtifactDownloadUrl("square", "okhttp", 123L)
            assertTrue(ftpResult.isFailure)
        }

    private fun sampleNotificationEntities(count: Int): List<NotificationEntity> =
        (1..count).map { index ->
            NotificationEntity(
                id = "notif-$index",
                repoFullName = "octocat/hello-world",
                title = "Notification #$index",
                subjectType = "Issue",
                subjectNumber = index,
                reason = "MENTION",
                authorLogin = "octocat",
                updatedAtRelative = "5m ago",
                isUnread = true,
                isSaved = false,
                isDone = false,
                groupSection = "TODAY",
            )
        }

    private fun suspendingNotificationApi(
        delayMs: Long = 30L,
        onDone: suspend (String) -> Response<Unit> = { Response.success(Unit) },
        onRead: suspend (String) -> Unit = { },
        onUnsubscribe: suspend (String) -> Response<Unit> = { Response.success(Unit) },
        onMute: suspend (
            String,
            GitHubThreadSubscriptionRequestDto,
        ) -> Response<Unit> = { _, _ -> Response.success(Unit) },
    ): Pair<GitHubApiService, AtomicInteger> {
        val inFlight = AtomicInteger(0)
        val maxInFlight = AtomicInteger(0)

        suspend fun <T> tracked(block: suspend () -> T): T {
            val current = inFlight.incrementAndGet()
            maxInFlight.accumulateAndGet(current, Math::max)
            try {
                if (delayMs > 0L) delay(delayMs)
                return block()
            } finally {
                inFlight.decrementAndGet()
            }
        }

        val delegate =
            fakeApi { methodName, _ ->
                error("Unexpected API call: $methodName")
            }
        val api =
            object : GitHubApiService by delegate {
                override suspend fun markNotificationThreadDone(threadId: String): Response<Unit> =
                    tracked { onDone(threadId) }

                override suspend fun markNotificationThreadRead(threadId: String) {
                    tracked { onRead(threadId) }
                }

                override suspend fun unsubscribeNotificationThread(threadId: String): Response<Unit> =
                    tracked { onUnsubscribe(threadId) }

                override suspend fun setNotificationThreadSubscription(
                    threadId: String,
                    request: GitHubThreadSubscriptionRequestDto,
                ): Response<Unit> = tracked { onMute(threadId, request) }
            }
        return api to maxInFlight
    }

    @Test
    fun `remote batch notification methods cap concurrency at 6 with one batch write`() =
        runBlocking(Dispatchers.Default) {
            val ids = (1..12).map { "notif-$it" }

            suspend fun verifyRemoteBatch(
                label: String,
                action: suspend (DefaultLitHubRepository, List<String>) -> NotificationBatchResult,
                verifyEntity: (NotificationEntity) -> Boolean,
            ) {
                val notificationDao =
                    InMemoryNotificationDao().apply {
                        state.value = sampleNotificationEntities(12)
                    }
                val preferences = FakeUserPreferencesStore()
                val (api, maxInFlight) = suspendingNotificationApi(delayMs = 30L)
                val repository =
                    DefaultLitHubRepository(
                        repoDao = InMemoryRepoDao(),
                        notificationDao = notificationDao,
                        preferences = preferences,
                        apiService = api,
                    )

                val emissions = AtomicInteger(0)
                val collector =
                    launch(Dispatchers.Unconfined) {
                        repository.observeNotifications().collect { emissions.incrementAndGet() }
                    }
                val emissionsBefore = emissions.get()

                val result = action(repository, ids)
                collector.cancel()

                assertEquals("$label succeededCount", 12, result.succeededCount)
                assertEquals("$label failedCount", 0, result.failedCount)
                assertNull("$label lastError", result.lastError)
                assertTrue(
                    "$label expected concurrent execution (> 1) but maxInFlight was ${maxInFlight.get()}",
                    maxInFlight.get() > 1,
                )
                assertTrue(
                    "$label expected maxInFlight <= $MAX_CONCURRENT_NOTIFICATION_BATCH_REQUESTS but was ${maxInFlight.get()}",
                    maxInFlight.get() <= MAX_CONCURRENT_NOTIFICATION_BATCH_REQUESTS,
                )
                assertEquals("$label must not perform single-row DAO writes", 0, notificationDao.singleRowWriteCount)
                assertEquals("$label must perform exactly 1 batch DAO write", 1, notificationDao.batchWriteCount)
                assertEquals("$label must check access token once per batch", 1, preferences.accessTokenReads)
                assertEquals("$label must emit 1 observeNotifications update", 1, emissions.get() - emissionsBefore)
                assertTrue("$label persisted entities", notificationDao.state.value.all(verifyEntity))
            }

            verifyRemoteBatch(
                label = "markNotificationsDoneRemote",
                action = { repo, batchIds -> repo.markNotificationsDoneRemote(batchIds) },
                verifyEntity = { it.isDone && !it.isUnread },
            )
            verifyRemoteBatch(
                label = "markNotificationsReadResult",
                action = { repo, batchIds -> repo.markNotificationsReadResult(batchIds) },
                verifyEntity = { !it.isUnread },
            )
            verifyRemoteBatch(
                label = "unsubscribeNotificationThreads",
                action = { repo, batchIds -> repo.unsubscribeNotificationThreads(batchIds) },
                verifyEntity = { it.isDone && !it.isUnread },
            )
            verifyRemoteBatch(
                label = "muteNotificationThreads",
                action = { repo, batchIds -> repo.muteNotificationThreads(batchIds) },
                verifyEntity = { it.isDone && !it.isUnread },
            )
        }

    @Test
    fun `markNotificationsDoneRemote preserves 404 and 405 fallback to markRead`() =
        runBlocking(Dispatchers.Default) {
            val fallbackIds = java.util.Collections.synchronizedList(mutableListOf<String>())
            val notificationDao =
                InMemoryNotificationDao().apply {
                    state.value = sampleNotificationEntities(3)
                }
            val (api, _) =
                suspendingNotificationApi(
                    delayMs = 5L,
                    onDone = { id ->
                        when (id) {
                            "notif-1" -> Response.error(404, "not found".toResponseBody("text/plain".toMediaType()))
                            "notif-2" ->
                                Response.error(
                                    405,
                                    "method not allowed".toResponseBody("text/plain".toMediaType()),
                                )
                            else -> Response.success(Unit)
                        }
                    },
                    onRead = { id -> fallbackIds += id },
                )
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = notificationDao,
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val result = repository.markNotificationsDoneRemote(listOf("notif-1", "notif-2", "notif-3"))

            assertEquals(3, result.succeededCount)
            assertEquals(0, result.failedCount)
            assertEquals(setOf("notif-1", "notif-2"), fallbackIds.toSet())
            assertEquals(0, notificationDao.singleRowWriteCount)
            assertEquals(1, notificationDao.batchWriteCount)
            assertTrue(notificationDao.state.value.all { it.isDone && !it.isUnread })
        }

    @Test
    fun `markNotificationsDoneRemote partial failure keeps failed IDs`() =
        runBlocking(Dispatchers.Default) {
            val notificationDao =
                InMemoryNotificationDao().apply {
                    state.value = sampleNotificationEntities(5)
                }
            val (api, _) =
                suspendingNotificationApi(
                    delayMs = 10L,
                    onDone = { id ->
                        if (id == "notif-2" || id == "notif-4") {
                            throw IOException("Network failure for $id")
                        }
                        Response.success(Unit)
                    },
                )
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = notificationDao,
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val result = repository.markNotificationsDoneRemote((1..5).map { "notif-$it" })

            assertEquals(listOf("notif-1", "notif-3", "notif-5"), result.succeededIds)
            assertEquals(2, result.failedCount)
            assertNotNull(result.lastError)
            assertEquals(0, notificationDao.singleRowWriteCount)
            assertEquals(1, notificationDao.batchWriteCount)

            val byId = notificationDao.state.value.associateBy { it.id }
            assertTrue(byId["notif-1"]!!.isDone)
            assertTrue(byId["notif-3"]!!.isDone)
            assertTrue(byId["notif-5"]!!.isDone)
            assertFalse(byId["notif-2"]!!.isDone)
            assertTrue(byId["notif-2"]!!.isUnread)
            assertFalse(byId["notif-4"]!!.isDone)
            assertTrue(byId["notif-4"]!!.isUnread)
        }

    @Test
    fun `local-only batch unread and toggleSaved execute one batch DAO write with zero network calls`() =
        runBlocking {
            val notificationDao =
                InMemoryNotificationDao().apply {
                    state.value = sampleNotificationEntities(8).map { it.copy(isUnread = false, isSaved = false) }
                }
            val strictApi =
                fakeApi { methodName, _ ->
                    error("Local-only batch must not call network API: $methodName")
                }
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = notificationDao,
                    preferences = FakeUserPreferencesStore(),
                    apiService = strictApi,
                )
            val ids = (1..8).map { "notif-$it" }

            val emissions = AtomicInteger(0)
            val collector =
                launch(Dispatchers.Unconfined) {
                    repository.observeNotifications().collect { emissions.incrementAndGet() }
                }
            val beforeUnread = emissions.get()

            val unreadResult = repository.markNotificationsUnreadResult(ids)
            assertEquals(8, unreadResult.succeededCount)
            assertEquals(0, unreadResult.failedCount)
            assertEquals(0, notificationDao.singleRowWriteCount)
            assertEquals(1, notificationDao.batchWriteCount)
            assertEquals(1, emissions.get() - beforeUnread)
            assertTrue(notificationDao.state.value.all { it.isUnread })

            val beforeToggle = emissions.get()
            repository.toggleNotificationsSaved(ids)
            collector.cancel()

            assertEquals(0, notificationDao.singleRowWriteCount)
            assertEquals(2, notificationDao.batchWriteCount)
            assertEquals(1, emissions.get() - beforeToggle)
            assertTrue(notificationDao.state.value.all { it.isSaved })
        }

    @Test
    fun `NotificationDao batch methods chunk large ID lists into slices of 500`() =
        runBlocking {
            val notificationDao = InMemoryNotificationDao()
            val largeIds = (1..1200).map { "notif-$it" }

            notificationDao.markDoneBatch(largeIds)

            assertEquals(listOf(500, 500, 200), notificationDao.batchChunkSizes)
        }

    @Test
    fun `benchmark batch remote fan-out reduces latency by at least 3x vs sequential`() =
        runBlocking(Dispatchers.Default) {
            val ids = (1..20).map { "notif-$it" }

            val (seqApi, _) = suspendingNotificationApi(delayMs = 50L)
            val seqRepo =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao().apply { state.value = sampleNotificationEntities(20) },
                    preferences = FakeUserPreferencesStore(),
                    apiService = seqApi,
                )
            val seqStartNs = System.nanoTime()
            ids.forEach { id -> seqRepo.markNotificationsDoneRemote(listOf(id)) }
            val sequentialMs = (System.nanoTime() - seqStartNs) / 1_000_000.0

            val batchDao = InMemoryNotificationDao().apply { state.value = sampleNotificationEntities(20) }
            val (batchApi, maxInFlight) = suspendingNotificationApi(delayMs = 50L)
            val batchRepo =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = batchDao,
                    preferences = FakeUserPreferencesStore(),
                    apiService = batchApi,
                )
            val batchStartNs = System.nanoTime()
            val result = batchRepo.markNotificationsDoneRemote(ids)
            val batchMs = (System.nanoTime() - batchStartNs) / 1_000_000.0

            assertEquals(20, result.succeededCount)
            assertEquals(0, result.failedCount)
            assertEquals(0, batchDao.singleRowWriteCount)
            assertEquals(1, batchDao.batchWriteCount)
            assertTrue("Expected concurrent execution <= 6, got ${maxInFlight.get()}", maxInFlight.get() in 2..6)
            assertTrue(
                "Expected >= 3x speedup (sequential=${sequentialMs}ms, batch=${batchMs}ms)",
                sequentialMs >= batchMs * 3.0,
            )
        }

    @Test
    fun `list observers use lightweight projections while detail observers preserve full content`() =
        runBlocking {
            val fullReadme = "# Full README\n" + "X".repeat(20_000)
            val fullPrBody = "## Detailed PR body\n" + "Y".repeat(10_000)

            var observeAllCalls = 0
            var observeAllSummariesCalls = 0
            val repoState =
                MutableStateFlow(
                    listOf(
                        RepoEntity(
                            id = "r1",
                            owner = "xihale",
                            name = "lithub",
                            description = "Android GitHub client",
                            primaryLanguage = "Kotlin",
                            languageColorHex = 0xFFA97BFFL,
                            starsCount = 500,
                            forksCount = 40,
                            openIssuesCount = 3,
                            openPrsCount = 1,
                            defaultBranch = "main",
                            isStarred = true,
                            isPinned = false,
                            isPrivate = false,
                            updatedAtRelative = "5m ago",
                            readmePreview = fullReadme,
                        ),
                    ),
                )
            val countingRepoDao =
                object : RepoDao {
                    override fun observeAll(): Flow<List<RepoEntity>> {
                        observeAllCalls += 1
                        throw AssertionError("List paths must not call RepoDao.observeAll()")
                    }

                    override fun observeAllSummaries(): Flow<List<RepoSummaryProjection>> {
                        observeAllSummariesCalls += 1
                        return repoState.map { list -> list.map { it.toSummaryProjection() } }
                    }

                    override fun observeCount(): Flow<Int> = repoState.map { it.size }

                    override fun observeTopSummaries(limit: Int): Flow<List<RepoSummaryProjection>> =
                        repoState.map { list -> list.take(limit).map { it.toSummaryProjection() } }

                    override fun observeByFullName(
                        owner: String,
                        name: String,
                    ): Flow<RepoEntity?> =
                        repoState.map { list ->
                            list.firstOrNull {
                                it.owner.equals(owner, ignoreCase = true) && it.name.equals(name, ignoreCase = true)
                            }
                        }

                    override suspend fun getAllOnce(): List<RepoEntity> = repoState.value

                    override suspend fun getByFullName(
                        owner: String,
                        name: String,
                    ): RepoEntity? =
                        repoState.value.firstOrNull {
                            it.owner.equals(owner, ignoreCase = true) && it.name.equals(name, ignoreCase = true)
                        }

                    override suspend fun upsertAll(repos: List<RepoEntity>) {
                        repoState.value = repos
                    }

                    override suspend fun toggleStar(repoId: String) = Unit

                    override suspend fun clearAllPinned() {
                        repoState.value = repoState.value.map { if (it.isPinned) it.copy(isPinned = false) else it }
                    }

                    override suspend fun unpinNotIn(pinnedIds: List<String>) {
                        val pinnedSet = pinnedIds.toSet()
                        repoState.value =
                            repoState.value.map {
                                if (it.isPinned && it.id !in pinnedSet) it.copy(isPinned = false) else it
                            }
                    }

                    override suspend fun pinIds(pinnedIds: List<String>) {
                        val pinnedSet = pinnedIds.toSet()
                        repoState.value =
                            repoState.value.map {
                                if (!it.isPinned && it.id in pinnedSet) it.copy(isPinned = true) else it
                            }
                    }

                    override suspend fun count(): Int = repoState.value.size

                    override suspend fun deleteAll() {
                        repoState.value = emptyList()
                    }
                }

            var observeActivePrSummariesCalls = 0
            var observeActivePrByKeyCalls = 0
            val prState =
                MutableStateFlow(
                    listOf(
                        ActivePrEntity(
                            id = "pr-42",
                            repoFullName = "xihale/lithub",
                            number = 42,
                            title = "Add Room projections",
                            body = fullPrBody,
                            authorLogin = "octocat",
                            authorAvatarUrl = "https://example.com/a.png",
                            state = "OPEN",
                            sourceBranch = "feat/projections",
                            targetBranch = "main",
                            createdAtRelative = "10m ago",
                            additions = 80,
                            deletions = 20,
                            changedFilesCount = 4,
                            checksPassed = 3,
                            checksTotal = 3,
                            checksStatus = "SUCCESS",
                            labelsJoined = "perf",
                            isDraft = false,
                            orderIndex = 0,
                        ),
                    ),
                )
            val countingHomeCacheDao =
                object : HomeCacheDao {
                    override fun observeActivePrSummaries(): Flow<List<ActivePrSummaryProjection>> {
                        observeActivePrSummariesCalls += 1
                        return prState.map { list -> list.map { it.toSummaryProjection() } }
                    }

                    override fun observeActivePrCount(): Flow<Int> = prState.map { it.size }

                    override fun observeTopActivePrSummaries(limit: Int): Flow<List<ActivePrSummaryProjection>> =
                        prState.map { list -> list.take(limit).map { it.toSummaryProjection() } }

                    override fun observeActivePrByKey(
                        repoFullName: String,
                        number: Int,
                    ): Flow<ActivePrEntity?> {
                        observeActivePrByKeyCalls += 1
                        return prState.map { list ->
                            list.firstOrNull {
                                it.repoFullName.equals(repoFullName, ignoreCase = true) && it.number == number
                            }
                        }
                    }

                    override suspend fun getActivePrsOnce(): List<ActivePrEntity> = prState.value

                    override suspend fun upsertActivePrs(items: List<ActivePrEntity>) {
                        prState.value = items
                    }

                    override suspend fun deleteAllActivePrs() {
                        prState.value = emptyList()
                    }

                    override fun observeActivityEvents(): Flow<List<ActivityEventEntity>> =
                        MutableStateFlow(emptyList())

                    override suspend fun getActivityEventsOnce(): List<ActivityEventEntity> = emptyList()

                    override suspend fun upsertActivityEvents(items: List<ActivityEventEntity>) = Unit

                    override suspend fun deleteAllActivityEvents() = Unit

                    override fun observeFollowingEvents(): Flow<List<FollowingEventEntity>> =
                        MutableStateFlow(emptyList())

                    override suspend fun getFollowingEventsOnce(): List<FollowingEventEntity> = emptyList()

                    override suspend fun upsertFollowingEvents(items: List<FollowingEventEntity>) = Unit

                    override suspend fun deleteAllFollowingEvents() = Unit

                    override suspend fun getMetadata(key: String): CacheMetadataEntity? = null

                    override suspend fun upsertMetadata(entity: CacheMetadataEntity) = Unit

                    override suspend fun deleteAllMetadata() = Unit
                }

            val prefs = FakeUserPreferencesStore()
            prefs.setPinnedRepoIds(listOf("r1"))
            val api =
                fakeApi { methodName, _ ->
                    throw UnsupportedOperationException("Unexpected API call: $methodName")
                }
            val repository =
                DefaultLitHubRepository(
                    repoDao = countingRepoDao,
                    notificationDao = InMemoryNotificationDao(),
                    preferences = prefs,
                    apiService = api,
                    homeCacheDao = countingHomeCacheDao,
                )

            val allRepos = repository.observeAllRepos().first()
            assertEquals(0, observeAllCalls)
            assertEquals(1, observeAllSummariesCalls)
            assertEquals(1, allRepos.size)
            assertEquals("", allRepos.first().readmePreview)
            assertTrue(allRepos.first().isPinned)

            // Detail repo observer still reads full cached README.
            val detailRepo = repository.observeRepo("xihale", "lithub").first()
            assertNotNull(detailRepo)
            assertEquals(fullReadme, detailRepo!!.readmePreview)

            // Active PR list observer uses summary projection with empty body.
            val activePrs = repository.observeActivePullRequests().first()
            assertEquals(1, observeActivePrSummariesCalls)
            assertEquals(1, activePrs.size)
            assertEquals("", activePrs.first().body)

            // Detail PR observer falls back to observeActivePrByKey and preserves full body
            // when prDetailsCache is empty.
            val detailPr = repository.observePullRequest("XIHALE/LITHUB", 42).first()
            assertEquals(1, observeActivePrByKeyCalls)
            assertNotNull(detailPr)
            assertEquals(fullPrBody, detailPr!!.body)
        }

    @Test
    fun `previously unprotected suspend methods propagate CancellationException`() =
        runBlocking {
            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "markNotificationThreadRead",
                        "markAllNotificationsRead",
                        "getRepoBranches",
                        -> throw CancellationException("cancelled $methodName")
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val readCancelled =
                try {
                    repository.markNotificationReadResult("thread-2")
                    false
                } catch (_: CancellationException) {
                    true
                }
            assertTrue("markNotificationReadResult should rethrow CancellationException", readCancelled)

            val markAllCancelled =
                try {
                    repository.markAllNotificationsRead()
                    false
                } catch (_: CancellationException) {
                    true
                }
            assertTrue("markAllNotificationsRead should rethrow CancellationException", markAllCancelled)

            val branchesCancelled =
                try {
                    repository.getRepoBranches("square", "okhttp")
                    false
                } catch (_: CancellationException) {
                    true
                }
            assertTrue("getRepoBranches should rethrow CancellationException", branchesCancelled)
        }

    @Test
    fun `paged list endpoints clamp page below 1 and compute hasNextPage from Link header`() =
        runBlocking {
            val requestedPages = mutableListOf<Int>()
            var nextLinkHeader: String? =
                """<https://api.github.com/users/octocat/followers?page=2>; rel="next", """ +
                    """<https://api.github.com/users/octocat/followers?page=3>; rel="last""""

            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "getUserFollowersPaged" -> {
                            val page = args?.get(2) as Int
                            requestedPages += page
                            val rawResponse =
                                okhttp3.Response
                                    .Builder()
                                    .request(
                                        Request
                                            .Builder()
                                            .url(
                                                "https://api.github.com/users/octocat/followers?page=$page",
                                            ).build(),
                                    ).protocol(Protocol.HTTP_1_1)
                                    .code(200)
                                    .message("OK")
                                    .apply {
                                        nextLinkHeader?.let { header("Link", it) }
                                    }.build()
                            Response.success(
                                listOf(GitHubUserDto(id = 1L, login = "alice")),
                                rawResponse,
                            )
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val firstPage =
                repository
                    .getUserFollowersPaged(
                        username = " octocat ",
                        page = 0,
                        perPage = 30,
                    ).getOrThrow()
            assertEquals(1, firstPage.page)
            assertEquals(listOf(1), requestedPages)
            assertTrue("Expected hasNextPage=true when Link header contains rel=\"next\"", firstPage.hasNextPage)
            assertEquals(listOf("alice"), firstPage.items.map { it.login })

            nextLinkHeader = null
            val lastPage =
                repository
                    .getUserFollowersPaged(
                        username = "octocat",
                        page = -5,
                        perPage = 30,
                    ).getOrThrow()
            assertEquals(1, lastPage.page)
            assertEquals(listOf(1, 1), requestedPages)
            assertFalse(
                "Expected hasNextPage=false when Link header is absent and itemCount < perPage",
                lastPage.hasNextPage,
            )
        }

    @Test
    fun `paged search returns empty result for blank queries and respects Link header`() =
        runBlocking {
            var apiCalls = 0
            var capturedQuery: String? = null
            var capturedPage: Int? = null

            val api =
                fakeApi { methodName, args ->
                    apiCalls++
                    when (methodName) {
                        "searchIssuesPaged" -> {
                            capturedQuery = args?.get(0) as String
                            capturedPage = args[4] as Int
                            val rawResponse =
                                okhttp3.Response
                                    .Builder()
                                    .request(Request.Builder().url("https://api.github.com/search/issues").build())
                                    .protocol(Protocol.HTTP_1_1)
                                    .code(200)
                                    .message("OK")
                                    .header("Link", """<https://api.github.com/search/issues?page=2>; rel="next"""")
                                    .build()
                            Response.success(
                                GitHubSearchIssuesResponseDto(
                                    totalCount = 50,
                                    items =
                                        listOf(
                                            GitHubSearchIssueItemDto(
                                                id = 10L,
                                                number = 42,
                                                title = "Fix pagination",
                                                state = "open",
                                                user = GitHubOwnerDto(login = "octocat"),
                                                repositoryUrl = "https://api.github.com/repos/square/okhttp",
                                            ),
                                        ),
                                ),
                                rawResponse,
                            )
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val emptyRepos = repository.searchReposPaged(query = "   ", page = -3, perPage = 30).getOrThrow()
            assertTrue(emptyRepos.items.isEmpty())
            assertEquals(1, emptyRepos.page)
            assertFalse(emptyRepos.hasNextPage)

            val emptyIssues = repository.searchIssuesPaged(query = "", page = 0, perPage = 30).getOrThrow()
            assertTrue(emptyIssues.items.isEmpty())
            assertEquals(1, emptyIssues.page)
            assertFalse(emptyIssues.hasNextPage)
            assertEquals("Blank search queries must not invoke the API", 0, apiCalls)

            val nonEmptyIssues = repository.searchIssuesPaged(query = "pagination", page = 0, perPage = 30).getOrThrow()
            assertEquals(1, apiCalls)
            assertEquals("pagination is:issue", capturedQuery)
            assertEquals(1, capturedPage)
            assertEquals(1, nonEmptyIssues.page)
            assertTrue(nonEmptyIssues.hasNextPage)
            assertEquals(1, nonEmptyIssues.items.size)
            assertEquals(42, nonEmptyIssues.items.first().number)
        }

    @Test
    fun `searchPullRequestsPaged short-circuits blanks, clamps page, and preserves type qualifiers`() =
        runBlocking {
            val capturedCalls = mutableListOf<Pair<String, Int>>()
            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "searchIssuesPaged" -> {
                            capturedCalls += (args?.get(0) as String) to (args[4] as Int)
                            Response.success(GitHubSearchIssuesResponseDto(totalCount = 0, items = emptyList()))
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val blankResult = repository.searchPullRequestsPaged(query = "   ", page = -2).getOrThrow()
            assertTrue(blankResult.items.isEmpty())
            assertEquals(1, blankResult.page)
            assertFalse(blankResult.hasNextPage)
            assertTrue("Blank PR queries must not invoke the API", capturedCalls.isEmpty())

            val expectedByInput =
                listOf(
                    "  refactor search  " to "refactor search is:pr",
                    "refactor is:pr" to "refactor is:pr",
                    "refactor TYPE:PR" to "refactor TYPE:PR",
                    "refactor is:issue" to "refactor is:issue",
                    "refactor type:issue" to "refactor type:issue",
                )
            expectedByInput.forEach { (input, expectedQuery) ->
                val result = repository.searchPullRequestsPaged(query = input, page = 0).getOrThrow()
                assertEquals(1, result.page)
                assertEquals(expectedQuery to 1, capturedCalls.last())
            }
            assertEquals(expectedByInput.size, capturedCalls.size)
        }

    @Test
    fun `loadMoreNotifications upserts pages, preserves flags, clamps perPage, and stops`() =
        runBlocking {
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
            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "getNotifications" -> {
                            val all = args?.get(0) as Boolean
                            val perPage = args[1] as Int
                            val page = args[2] as Int
                            recordedCalls += Triple(all, perPage, page)
                            when (page) {
                                2 ->
                                    listOf(
                                        GitHubNotificationDto(
                                            id = "notif-p2-1",
                                            unread = true,
                                            reason = "mention",
                                            updatedAt = "2026-01-01T10:00:00Z",
                                            subject =
                                                GitHubNotificationSubjectDto(
                                                    title = "Updated page 2 item",
                                                    type = "Issue",
                                                    url = "https://api.github.com/repos/octocat/hello-world/issues/2",
                                                ),
                                            repository =
                                                sampleRepoDto(
                                                    id = 1L,
                                                    owner = "octocat",
                                                    name = "hello-world",
                                                ),
                                        ),
                                        GitHubNotificationDto(
                                            id = "notif-p2-2",
                                            unread = true,
                                            reason = "assign",
                                            updatedAt = "2026-01-01T09:00:00Z",
                                            subject =
                                                GitHubNotificationSubjectDto(
                                                    title = "Older unread PR",
                                                    type = "PullRequest",
                                                    url = "https://api.github.com/repos/acme/mobile/pulls/99",
                                                ),
                                            repository = sampleRepoDto(id = 2L, owner = "acme", name = "mobile"),
                                        ),
                                    )
                                3 ->
                                    listOf(
                                        GitHubNotificationDto(
                                            id = "notif-p3-1",
                                            unread = true,
                                            reason = "comment",
                                            updatedAt = "2025-12-31T08:00:00Z",
                                            subject =
                                                GitHubNotificationSubjectDto(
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

            val repository =
                DefaultLitHubRepository(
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
    fun `loadMoreNotifications failure preserves cached notifications`() =
        runBlocking {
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

            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "getNotifications" -> throw IOException("Network offline")
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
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
    fun `refreshAll requests page 1 with perPage 50 and preserves older cached page items`() =
        runBlocking {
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
            val api =
                fakeApi { methodName, args ->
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
                                    subject =
                                        GitHubNotificationSubjectDto(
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

            val repository =
                DefaultLitHubRepository(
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

    @Test
    fun `getRepoWorkflowRunsPaged forwards server-side filters and routes workflow-scoped requests`() =
        runBlocking {
            val capturedCalls = mutableListOf<Pair<String, List<Any?>>>()

            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "getRepoWorkflowRunsPaged" -> {
                            capturedCalls += methodName to args.orEmpty().dropLast(1)
                            Response.success(
                                GitHubWorkflowRunsResponseDto(
                                    totalCount = 1,
                                    workflowRuns =
                                        listOf(
                                            GitHubWorkflowRunDto(
                                                id = 501L,
                                                name = "CI",
                                                headBranch = "feat/filters",
                                                event = "push",
                                                status = "completed",
                                                conclusion = "failure",
                                                actor = GitHubOwnerDto(login = "octocat"),
                                            ),
                                        ),
                                ),
                                Headers.headersOf(
                                    "Link",
                                    "<https://api.github.com/repos/square/okhttp/actions/runs?page=2>; rel=\"next\"",
                                ),
                            )
                        }
                        "getWorkflowRunsByWorkflowPaged" -> {
                            capturedCalls += methodName to args.orEmpty().dropLast(1)
                            Response.success(
                                GitHubWorkflowRunsResponseDto(
                                    totalCount = 1,
                                    workflowRuns =
                                        listOf(
                                            GitHubWorkflowRunDto(
                                                id = 502L,
                                                name = "Release",
                                                headBranch = "main",
                                                event = "workflow_dispatch",
                                                status = "completed",
                                                conclusion = "success",
                                                actor = GitHubOwnerDto(login = "alice"),
                                            ),
                                        ),
                                ),
                            )
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val repoRunsPage1 =
                repository
                    .getRepoWorkflowRunsPaged(
                        owner = "square",
                        repo = "okhttp",
                        page = 1,
                        perPage = 25,
                        branch = " feat/filters ",
                        status = "failure",
                        event = "push",
                        actor = "   ",
                    ).getOrThrow()

            assertEquals(1, repoRunsPage1.items.size)
            assertEquals("501", repoRunsPage1.items.first().id)
            assertTrue(repoRunsPage1.hasNextPage)

            val workflowRunsPage2 =
                repository
                    .getRepoWorkflowRunsPaged(
                        owner = "square",
                        repo = "okhttp",
                        page = 2,
                        perPage = 25,
                        workflowId = 301L,
                        branch = "main",
                        status = "success",
                        event = "workflow_dispatch",
                        actor = "alice",
                    ).getOrThrow()

            assertEquals(1, workflowRunsPage2.items.size)
            assertEquals("502", workflowRunsPage2.items.first().id)
            assertFalse(workflowRunsPage2.hasNextPage)

            assertEquals(2, capturedCalls.size)
            // getRepoWorkflowRunsPaged(owner, repo, perPage, page, actor, branch, event, status)
            assertEquals("getRepoWorkflowRunsPaged", capturedCalls[0].first)
            assertEquals(
                listOf("square", "okhttp", 25, 1, null, "feat/filters", "push", "failure"),
                capturedCalls[0].second,
            )
            // getWorkflowRunsByWorkflowPaged(owner, repo, workflowId, perPage, page, actor, branch, event, status)
            assertEquals("getWorkflowRunsByWorkflowPaged", capturedCalls[1].first)
            assertEquals(
                listOf("square", "okhttp", 301L, 25, 2, "alice", "main", "workflow_dispatch", "success"),
                capturedCalls[1].second,
            )
        }

    @Test
    fun `getWorkflowRunById fetches single run endpoint and maps dto to WorkflowRunItem`() =
        runBlocking {
            val capturedCalls = mutableListOf<Pair<String, List<Any?>>>()

            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "getWorkflowRunById" -> {
                            capturedCalls += methodName to args.orEmpty().dropLast(1)
                            GitHubWorkflowRunDto(
                                id = 987654321L,
                                name = "Android CI",
                                displayTitle = "Fix workflow run hydration",
                                runNumber = 412,
                                headBranch = "main",
                                event = "pull_request",
                                status = "completed",
                                conclusion = "success",
                                actor = GitHubOwnerDto(login = "xihale"),
                                updatedAt = "2026-06-01T12:00:00Z",
                                htmlUrl = "https://github.com/xihale/lithub/actions/runs/987654321",
                            )
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val run =
                repository
                    .getWorkflowRunById(
                        owner = "xihale",
                        repo = "lithub",
                        runId = 987654321L,
                    ).getOrThrow()

            assertEquals(1, capturedCalls.size)
            assertEquals("getWorkflowRunById", capturedCalls[0].first)
            assertEquals(listOf("xihale", "lithub", 987654321L), capturedCalls[0].second)
            assertEquals("987654321", run.id)
            assertEquals("Android CI", run.name)
            assertEquals("Fix workflow run hydration", run.displayTitle)
            assertEquals(412, run.runNumber)
            assertEquals("main", run.branch)
            assertEquals("pull_request", run.event)
            assertEquals(CheckStatus.PASSING, run.status)
            assertEquals("success", run.conclusion)
            assertEquals("xihale", run.actorLogin)
            assertEquals("2026-06-01T12:00:00Z", run.updatedAt)
            assertEquals("https://github.com/xihale/lithub/actions/runs/987654321", run.htmlUrl)
        }

    @Test
    fun `mergePullRequest forwards commit title and message and omits them for blanks or rebase`() =
        runBlocking {
            val capturedRequests = mutableListOf<GitHubMergePullRequestRequestDto>()
            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "mergePullRequest" -> {
                            capturedRequests += args?.get(3) as GitHubMergePullRequestRequestDto
                            GitHubMergePullRequestResponseDto(sha = "abc123", merged = true, message = "Merged")
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            repository
                .mergePullRequest(
                    repoFullName = "xihale/lithub",
                    prNumber = 42,
                    mergeMethod = "squash",
                    commitTitle = "  feat: add merge fields (#42)  ",
                    commitMessage = "  Extended changelog body  ",
                ).getOrThrow()

            repository
                .mergePullRequest(
                    repoFullName = "xihale/lithub",
                    prNumber = 43,
                    mergeMethod = "merge",
                    commitTitle = "   ",
                    commitMessage = "",
                ).getOrThrow()

            repository
                .mergePullRequest(
                    repoFullName = "xihale/lithub",
                    prNumber = 44,
                    mergeMethod = "rebase",
                    commitTitle = "Should be omitted",
                    commitMessage = "Should also be omitted",
                ).getOrThrow()

            assertEquals(3, capturedRequests.size)
            assertEquals(
                GitHubMergePullRequestRequestDto(
                    mergeMethod = "squash",
                    commitTitle = "feat: add merge fields (#42)",
                    commitMessage = "Extended changelog body",
                ),
                capturedRequests[0],
            )
            assertEquals(
                GitHubMergePullRequestRequestDto(
                    mergeMethod = "merge",
                    commitTitle = null,
                    commitMessage = null,
                ),
                capturedRequests[1],
            )
            assertEquals(
                GitHubMergePullRequestRequestDto(
                    mergeMethod = "rebase",
                    commitTitle = null,
                    commitMessage = null,
                ),
                capturedRequests[2],
            )
        }

    @Test
    fun `count and bounded flows delegate to dedicated DAO queries, deduplicate, and preserve fallbacks`() =
        runBlocking {
            val repoState =
                MutableStateFlow(
                    List(8) { idx ->
                        RepoEntity(
                            id = "r-$idx",
                            owner = "xihale",
                            name = "repo-$idx",
                            description = "Repo $idx",
                            primaryLanguage = "Kotlin",
                            languageColorHex = 0xFFA97BFFL,
                            starsCount = 100 - idx,
                            forksCount = 1,
                            openIssuesCount = 0,
                            openPrsCount = 0,
                            defaultBranch = "main",
                            isStarred = true,
                            isPinned = idx == 0,
                            isPrivate = false,
                            updatedAtRelative = "1h ago",
                            readmePreview = "LARGE_README",
                        )
                    },
                )
            val prState =
                MutableStateFlow(
                    List(6) { idx ->
                        ActivePrEntity(
                            id = "pr-$idx",
                            repoFullName = "xihale/repo-$idx",
                            number = idx + 1,
                            title = "PR #$idx",
                            body = "LARGE_BODY",
                            authorLogin = "octocat",
                            authorAvatarUrl = "https://example.com/a.png",
                            state = "OPEN",
                            sourceBranch = "feat/$idx",
                            targetBranch = "main",
                            createdAtRelative = "1h ago",
                            additions = 10,
                            deletions = 2,
                            changedFilesCount = 1,
                            checksPassed = 1,
                            checksTotal = 1,
                            checksStatus = "SUCCESS",
                            labelsJoined = "",
                            isDraft = false,
                            orderIndex = idx,
                        )
                    },
                )
            val notificationState =
                MutableStateFlow(
                    listOf(
                        NotificationEntity(
                            id = "n1",
                            repoFullName = "xihale/lithub",
                            title = "Unread open",
                            subjectType = "PullRequest",
                            subjectNumber = 1,
                            reason = "mention",
                            authorLogin = "octocat",
                            updatedAtRelative = "1m ago",
                            isUnread = true,
                            isSaved = false,
                            isDone = false,
                            groupSection = "TODAY",
                        ),
                        NotificationEntity(
                            id = "n2",
                            repoFullName = "xihale/lithub",
                            title = "Read open",
                            subjectType = "Issue",
                            subjectNumber = 2,
                            reason = "comment",
                            authorLogin = "octocat",
                            updatedAtRelative = "2m ago",
                            isUnread = false,
                            isSaved = false,
                            isDone = false,
                            groupSection = "TODAY",
                        ),
                    ),
                )
            val savedReplyState =
                MutableStateFlow(
                    listOf(SavedReplyEntity(id = 1L, title = "LGTM", body = "Looks good", updatedAtMs = 1L)),
                )
            val pendingActionState =
                MutableStateFlow(
                    listOf(
                        OfflinePendingActionEntity(
                            id = 1L,
                            accountLogin = "octocat",
                            actionType = "STAR",
                            targetKey = "xihale/lithub",
                            payloadJson = "{}",
                            status = "PENDING",
                            retryCount = 0,
                            createdAtMs = 1L,
                        ),
                    ),
                )

            var repoCountCalls = 0
            var repoTopCalls = 0
            var prCountCalls = 0
            var prTopCalls = 0
            var notifUnreadCountCalls = 0
            var savedReplyCountCalls = 0

            val strictRepoDao =
                object : RepoDao {
                    override fun observeAll(): Flow<List<RepoEntity>> =
                        throw AssertionError("Must not call RepoDao.observeAll()")

                    override fun observeAllSummaries(): Flow<List<RepoSummaryProjection>> =
                        throw AssertionError("Must not call RepoDao.observeAllSummaries()")

                    override fun observeCount(): Flow<Int> {
                        repoCountCalls += 1
                        return repoState.map { it.size }
                    }

                    override fun observeTopSummaries(limit: Int): Flow<List<RepoSummaryProjection>> {
                        repoTopCalls += 1
                        return repoState.map { list ->
                            list
                                .sortedWith(
                                    compareByDescending<RepoEntity> { it.isPinned }.thenByDescending { it.starsCount },
                                ).take(limit)
                                .map { it.toSummaryProjection() }
                        }
                    }

                    override fun observeByFullName(
                        owner: String,
                        name: String,
                    ): Flow<RepoEntity?> = MutableStateFlow(null)

                    override suspend fun getAllOnce(): List<RepoEntity> = repoState.value

                    override suspend fun getByFullName(
                        owner: String,
                        name: String,
                    ): RepoEntity? = null

                    override suspend fun upsertAll(repos: List<RepoEntity>) {
                        repoState.value = repos
                    }

                    override suspend fun toggleStar(repoId: String) = Unit

                    override suspend fun clearAllPinned() {
                        repoState.value = repoState.value.map { if (it.isPinned) it.copy(isPinned = false) else it }
                    }

                    override suspend fun unpinNotIn(pinnedIds: List<String>) {
                        val pinnedSet = pinnedIds.toSet()
                        repoState.value =
                            repoState.value.map {
                                if (it.isPinned && it.id !in pinnedSet) it.copy(isPinned = false) else it
                            }
                    }

                    override suspend fun pinIds(pinnedIds: List<String>) {
                        val pinnedSet = pinnedIds.toSet()
                        repoState.value =
                            repoState.value.map {
                                if (!it.isPinned && it.id in pinnedSet) it.copy(isPinned = true) else it
                            }
                    }

                    override suspend fun count(): Int = repoState.value.size

                    override suspend fun deleteAll() {
                        repoState.value = emptyList()
                    }
                }

            val strictHomeCacheDao =
                object : HomeCacheDao {
                    override fun observeActivePrSummaries(): Flow<List<ActivePrSummaryProjection>> =
                        throw AssertionError("Must not call HomeCacheDao.observeActivePrSummaries()")

                    override fun observeActivePrCount(): Flow<Int> {
                        prCountCalls += 1
                        return prState.map { it.size }
                    }

                    override fun observeTopActivePrSummaries(limit: Int): Flow<List<ActivePrSummaryProjection>> {
                        prTopCalls += 1
                        return prState.map { list ->
                            list.sortedBy { it.orderIndex }.take(limit).map { it.toSummaryProjection() }
                        }
                    }

                    override fun observeActivePrByKey(
                        repoFullName: String,
                        number: Int,
                    ): Flow<ActivePrEntity?> = MutableStateFlow(null)

                    override suspend fun getActivePrsOnce(): List<ActivePrEntity> = prState.value

                    override suspend fun upsertActivePrs(items: List<ActivePrEntity>) {
                        prState.value = items
                    }

                    override suspend fun deleteAllActivePrs() {
                        prState.value = emptyList()
                    }

                    override fun observeActivityEvents(): Flow<List<ActivityEventEntity>> =
                        MutableStateFlow(emptyList())

                    override suspend fun getActivityEventsOnce(): List<ActivityEventEntity> = emptyList()

                    override suspend fun upsertActivityEvents(items: List<ActivityEventEntity>) = Unit

                    override suspend fun deleteAllActivityEvents() = Unit

                    override fun observeFollowingEvents(): Flow<List<FollowingEventEntity>> =
                        MutableStateFlow(emptyList())

                    override suspend fun getFollowingEventsOnce(): List<FollowingEventEntity> = emptyList()

                    override suspend fun upsertFollowingEvents(items: List<FollowingEventEntity>) = Unit

                    override suspend fun deleteAllFollowingEvents() = Unit

                    override suspend fun getMetadata(key: String): CacheMetadataEntity? = null

                    override suspend fun upsertMetadata(entity: CacheMetadataEntity) = Unit

                    override suspend fun deleteAllMetadata() = Unit
                }

            val strictNotificationDao =
                object : NotificationDao {
                    override fun observeAll(): Flow<List<NotificationEntity>> =
                        throw AssertionError("Must not call NotificationDao.observeAll()")

                    override fun observeUnreadCount(): Flow<Int> {
                        notifUnreadCountCalls += 1
                        return notificationState.map { list -> list.count { it.isUnread && !it.isDone } }
                    }

                    override suspend fun getAllOnce(): List<NotificationEntity> = notificationState.value

                    override suspend fun getFlagsByIds(ids: List<String>): List<NotificationFlagProjection> {
                        val idSet = ids.toSet()
                        return notificationState.value
                            .filter { it.id in idSet }
                            .map { NotificationFlagProjection(id = it.id, isSaved = it.isSaved, isDone = it.isDone) }
                    }

                    override suspend fun upsertAll(notifications: List<NotificationEntity>) {
                        notificationState.value = notifications
                    }

                    override suspend fun unmarkDone(id: String) = Unit

                    override suspend fun toggleSaved(id: String) = Unit

                    override suspend fun markRead(id: String) = Unit

                    override suspend fun markUnread(id: String) = Unit

                    override suspend fun markDoneIds(ids: List<String>) = Unit

                    override suspend fun markReadIds(ids: List<String>) = Unit

                    override suspend fun markUnreadIds(ids: List<String>) = Unit

                    override suspend fun toggleSavedIds(ids: List<String>) = Unit

                    override suspend fun markAllRead() = Unit

                    override suspend fun count(): Int = notificationState.value.size

                    override suspend fun deleteAll() {
                        notificationState.value = emptyList()
                    }
                }

            val strictSavedReplyDao =
                object : SavedReplyDao {
                    override fun observeAll(): Flow<List<SavedReplyEntity>> =
                        throw AssertionError("Must not call SavedReplyDao.observeAll()")

                    override fun observeCount(): Flow<Int> {
                        savedReplyCountCalls += 1
                        return savedReplyState.map { it.size }
                    }

                    override suspend fun upsert(entity: SavedReplyEntity): Long = 1L

                    override suspend fun deleteById(id: Long) = Unit

                    override suspend fun deleteAll() {
                        savedReplyState.value = emptyList()
                    }
                }

            val strictPendingActionDao =
                object : OfflinePendingActionDao {
                    override fun observeAll(): Flow<List<OfflinePendingActionEntity>> =
                        throw AssertionError("Must not call OfflinePendingActionDao.observeAll()")

                    override suspend fun getByStatus(status: String): List<OfflinePendingActionEntity> = emptyList()

                    override suspend fun getByAccountLoginsAndStatus(
                        accountLogins: List<String>,
                        status: String,
                    ): List<OfflinePendingActionEntity> = emptyList()

                    override suspend fun insert(entity: OfflinePendingActionEntity): Long = 1L

                    override suspend fun insertAll(entities: List<OfflinePendingActionEntity>): List<Long> =
                        List(entities.size) { index -> index.toLong() + 1L }

                    override suspend fun updateStatus(
                        id: Long,
                        status: String,
                        retryCount: Int,
                    ) = Unit

                    override suspend fun updateStatusByIds(
                        ids: List<Long>,
                        status: String,
                        retryCount: Int,
                    ) = Unit

                    override suspend fun deleteById(id: Long) = Unit

                    override suspend fun deleteByIds(ids: List<Long>) = Unit

                    override suspend fun deleteAll() {
                        pendingActionState.value = emptyList()
                    }
                }

            val prefs = FakeUserPreferencesStore()
            prefs.setPinnedRepoIds(listOf("r-0", "r-2"))
            val api =
                fakeApi { methodName, _ ->
                    throw UnsupportedOperationException("Unexpected API call: $methodName")
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = strictRepoDao,
                    notificationDao = strictNotificationDao,
                    preferences = prefs,
                    apiService = api,
                    homeCacheDao = strictHomeCacheDao,
                    savedReplyDao = strictSavedReplyDao,
                    offlinePendingActionDao = strictPendingActionDao,
                )

            assertEquals(8, repository.observeRepoCount().first())
            assertEquals(6, repository.observeActivePullRequestCount().first())
            assertEquals(1, repository.observeUnreadNotificationCount().first())
            assertEquals(1, repository.observeSavedReplyCount().first())

            val topRepos = repository.observeTopRepos(5).first()
            assertEquals(5, topRepos.size)
            assertTrue(topRepos.first { it.id == "r-0" }.isPinned)
            assertTrue(topRepos.first { it.id == "r-2" }.isPinned)
            assertFalse(topRepos.first { it.id == "r-1" }.isPinned)
            assertEquals(emptyList<Any>(), repository.observeTopRepos(0).first())

            val topPrs = repository.observeTopActivePullRequests(3).first()
            assertEquals(listOf("pr-0", "pr-1", "pr-2"), topPrs.map { it.id })
            assertEquals(emptyList<Any>(), repository.observeTopActivePullRequests(-1).first())

            assertEquals(1, repoCountCalls)
            assertEquals(1, repoTopCalls)
            assertEquals(1, prCountCalls)
            assertEquals(1, prTopCalls)
            assertEquals(1, notifUnreadCountCalls)
            assertEquals(1, savedReplyCountCalls)

            // Verify distinctUntilChanged() suppresses redundant emissions when count does not change
            val emittedUnreadCounts = mutableListOf<Int>()
            val collectJob =
                launch(Dispatchers.Unconfined) {
                    repository.observeUnreadNotificationCount().collect { emittedUnreadCounts += it }
                }
            // Mutating an already-read notification leaves unread count at 1 -> no new emission
            notificationState.value =
                notificationState.value.map {
                    if (it.id == "n2") it.copy(isSaved = true) else it
                }
            // Marking unread notification as done drops unread count to 0 -> emits 0
            notificationState.value =
                notificationState.value.map {
                    if (it.id == "n1") it.copy(isDone = true) else it
                }
            collectJob.cancel()
            assertEquals(listOf(1, 0), emittedUnreadCounts)

            // Verify nullable-DAO fallbacks when optional DAOs are absent
            val fallbackRepository =
                DefaultLitHubRepository(
                    repoDao = strictRepoDao,
                    notificationDao = strictNotificationDao,
                    preferences = prefs,
                    apiService = api,
                    homeCacheDao = null,
                    savedReplyDao = null,
                    offlinePendingActionDao = null,
                )
            assertEquals(0, fallbackRepository.observeActivePullRequestCount().first())
            assertEquals(emptyList<Any>(), fallbackRepository.observeTopActivePullRequests(3).first())
            assertEquals(0, fallbackRepository.observeSavedReplyCount().first())
        }

    @Test
    fun `concurrent getPullRequestDetail and getRepoSettings share a single getRepo call`() =
        runBlocking {
            val getRepoCalls = AtomicInteger(0)
            val getRepoStarted = CompletableDeferred<Unit>()
            val releaseGetRepo = CompletableDeferred<Unit>()
            var repoVersion = 1

            val baseApi =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "getPullRequest" ->
                            GitHubPullRequestDto(
                                id = 500L,
                                number = 42,
                                title = "Share repo fetch",
                                body = "Body",
                                state = "open",
                                user = GitHubOwnerDto(login = "alice"),
                                head = GitHubPullRequestBranchDto(ref = "feat/cache", sha = "sha-42"),
                                base = GitHubPullRequestBranchDto(ref = "main"),
                            )
                        "getCheckRuns" -> GitHubCheckRunsResponseDto(totalCount = 0, checkRuns = emptyList())
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }
            val api =
                object : GitHubApiService by baseApi {
                    override suspend fun getRepo(
                        owner: String,
                        repo: String,
                    ): GitHubRepoDto {
                        val count = getRepoCalls.incrementAndGet()
                        if (count == 1) {
                            getRepoStarted.complete(Unit)
                            releaseGetRepo.await()
                        }
                        return sampleRepoDto(id = 10L, owner = owner, name = repo).copy(
                            allowMergeCommit = repoVersion == 1,
                            allowSquashMerge = true,
                            allowRebaseMerge = repoVersion > 1,
                            permissions = RepoPermissionsDto(admin = true, push = true, pull = true),
                        )
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val prDeferred = async { repository.getPullRequestDetail("xihale/lithub", 42) }
            val settingsDeferred = async { repository.getRepoSettings("xihale", "lithub") }
            getRepoStarted.await()
            // Give the second coroutine a moment to join the in-flight SingleFlight request
            delay(30)
            releaseGetRepo.complete(Unit)

            val detail = prDeferred.await()
            val settings = settingsDeferred.await().getOrThrow()

            assertNotNull(detail)
            assertTrue(detail!!.viewerCanMerge)
            assertTrue(settings.allowMergeCommit)
            assertFalse(settings.allowRebaseMerge)
            assertEquals("Concurrent PR load + repo settings should share 1 GET /repos call", 1, getRepoCalls.get())

            // Subsequent merge-sheet settings read within TTL reuses cached repo metadata
            // (still 1 GET /repos call total, down from 3)
            val cachedSettings = repository.getRepoSettings("xihale", "lithub").getOrThrow()
            assertEquals(settings, cachedSettings)
            assertEquals(1, getRepoCalls.get())

            // Force-refresh fetches fresh repository metadata once and shares it across concurrent callers
            repoVersion = 2
            val forceRefreshStarted = CompletableDeferred<Unit>()
            val releaseForceRefresh = CompletableDeferred<Unit>()
            val forceRefreshApi =
                object : GitHubApiService by baseApi {
                    override suspend fun getRepo(
                        owner: String,
                        repo: String,
                    ): GitHubRepoDto {
                        getRepoCalls.incrementAndGet()
                        forceRefreshStarted.complete(Unit)
                        releaseForceRefresh.await()
                        return sampleRepoDto(id = 10L, owner = owner, name = repo).copy(
                            allowMergeCommit = false,
                            allowSquashMerge = true,
                            allowRebaseMerge = true,
                            permissions = RepoPermissionsDto(admin = true, push = true, pull = true),
                        )
                    }
                }
            val refreshRepo =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = forceRefreshApi,
                )
            // Seed cache before force refresh
            val refreshStartCalls = getRepoCalls.get()
            val refreshedPair =
                refreshRepo.withForceRefresh {
                    val d1 = async { refreshRepo.getPullRequestDetail("xihale/lithub", 42) }
                    val d2 = async { refreshRepo.getRepoSettings("xihale", "lithub") }
                    forceRefreshStarted.await()
                    delay(30)
                    releaseForceRefresh.complete(Unit)
                    d1.await() to d2.await().getOrThrow()
                }
            assertEquals(1, getRepoCalls.get() - refreshStartCalls)
            assertFalse(refreshedPair.second.allowMergeCommit)
            assertTrue(refreshedPair.second.allowRebaseMerge)
        }

    @Test
    fun `getPullRequestDetail returns before check runs finish and observePullRequest emits summary`() =
        runBlocking {
            val checkRunsStarted = CompletableDeferred<Unit>()
            val releaseCheckRuns = CompletableDeferred<Unit>()
            val checkRunsCompleted = CompletableDeferred<Unit>()

            val baseApi =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "getPullRequest" ->
                            GitHubPullRequestDto(
                                id = 600L,
                                number = 7,
                                title = "Decoupled checks",
                                body = "Body",
                                state = "open",
                                user = GitHubOwnerDto(login = "alice"),
                                head = GitHubPullRequestBranchDto(ref = "feat/checks", sha = "sha-checks-1"),
                                base = GitHubPullRequestBranchDto(ref = "main"),
                            )
                        "getRepo" -> sampleRepoDto(id = 20L, owner = "xihale", name = "lithub")
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }
            val api =
                object : GitHubApiService by baseApi {
                    override suspend fun getCheckRuns(
                        owner: String,
                        repo: String,
                        ref: String,
                        perPage: Int,
                    ): GitHubCheckRunsResponseDto {
                        checkRunsStarted.complete(Unit)
                        releaseCheckRuns.await()
                        checkRunsCompleted.complete(Unit)
                        return GitHubCheckRunsResponseDto(
                            totalCount = 2,
                            checkRuns =
                                listOf(
                                    GitHubCheckRunDto(
                                        id = 1L,
                                        name = "build",
                                        status = "completed",
                                        conclusion = "success",
                                    ),
                                    GitHubCheckRunDto(
                                        id = 2L,
                                        name = "test",
                                        status = "completed",
                                        conclusion = "success",
                                    ),
                                ),
                        )
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            // Initial PR detail returns after 1 blocking round trip while getCheckRuns is still suspended
            val initialDetail = repository.getPullRequestDetail("xihale/lithub", 7)
            assertNotNull(initialDetail)
            assertFalse(
                "getPullRequestDetail must return before delayed getCheckRuns finishes",
                checkRunsCompleted.isCompleted,
            )
            assertEquals(CheckStatus.PENDING, initialDetail!!.checks.status)
            assertEquals(0, initialDetail.checks.total)

            checkRunsStarted.await()
            releaseCheckRuns.complete(Unit)

            // observePullRequest emits the updated PrCheckSummary once background check runs complete
            val updated =
                repository
                    .observePullRequest("xihale/lithub", 7)
                    .first { it?.checks?.total == 2 }
            assertNotNull(updated)
            assertEquals(2, updated!!.checks.passed)
            assertEquals(2, updated.checks.total)
            assertEquals(CheckStatus.PASSING, updated.checks.status)
        }

    @Test
    fun `force refresh preserves cached check summary until new check runs arrive and ignores stale check runs`() =
        runBlocking {
            val firstRefreshChecksStarted = CompletableDeferred<Unit>()
            val releaseFirstRefreshChecks = CompletableDeferred<Unit>()
            val currentSha = MutableStateFlow("sha-initial")

            val baseApi =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "getPullRequest" ->
                            GitHubPullRequestDto(
                                id = 601L,
                                number = 8,
                                title = "Refresh checks",
                                body = "Body",
                                state = "open",
                                user = GitHubOwnerDto(login = "alice"),
                                head = GitHubPullRequestBranchDto(ref = "feat/refresh", sha = currentSha.value),
                                base = GitHubPullRequestBranchDto(ref = "main"),
                            )
                        "getRepo" -> sampleRepoDto(id = 21L, owner = "xihale", name = "lithub")
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }
            val api =
                object : GitHubApiService by baseApi {
                    override suspend fun getCheckRuns(
                        owner: String,
                        repo: String,
                        ref: String,
                        perPage: Int,
                    ): GitHubCheckRunsResponseDto =
                        when (ref) {
                            "sha-initial" ->
                                GitHubCheckRunsResponseDto(
                                    totalCount = 1,
                                    checkRuns =
                                        listOf(
                                            GitHubCheckRunDto(
                                                id = 1L,
                                                name = "ci",
                                                status = "completed",
                                                conclusion = "success",
                                            ),
                                        ),
                                )
                            "sha-stale" -> {
                                firstRefreshChecksStarted.complete(Unit)
                                releaseFirstRefreshChecks.await()
                                GitHubCheckRunsResponseDto(
                                    totalCount = 1,
                                    checkRuns =
                                        listOf(
                                            GitHubCheckRunDto(
                                                id = 2L,
                                                name = "ci",
                                                status = "completed",
                                                conclusion = "failure",
                                            ),
                                        ),
                                )
                            }
                            else ->
                                GitHubCheckRunsResponseDto(
                                    totalCount = 3,
                                    checkRuns =
                                        listOf(
                                            GitHubCheckRunDto(
                                                id = 3L,
                                                name = "ci-1",
                                                status = "completed",
                                                conclusion = "success",
                                            ),
                                            GitHubCheckRunDto(
                                                id = 4L,
                                                name = "ci-2",
                                                status = "completed",
                                                conclusion = "success",
                                            ),
                                            GitHubCheckRunDto(
                                                id = 5L,
                                                name = "ci-3",
                                                status = "completed",
                                                conclusion = "success",
                                            ),
                                        ),
                                )
                        }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            repository.getPullRequestDetail("xihale/lithub", 8)
            repository.observePullRequest("xihale/lithub", 8).first { it?.checks?.total == 1 }

            // Refresh 1 (slow check runs): immediate return preserves previous cached check summary (no flicker)
            currentSha.value = "sha-stale"
            val refresh1 =
                repository.withForceRefresh {
                    repository.getPullRequestDetail("xihale/lithub", 8)
                }
            assertEquals(1, refresh1!!.checks.passed)
            assertEquals(CheckStatus.PASSING, refresh1.checks.status)
            firstRefreshChecksStarted.await()

            // Refresh 2 (newer refresh completes before refresh 1's check runs)
            currentSha.value = "sha-latest"
            repository.withForceRefresh {
                repository.getPullRequestDetail("xihale/lithub", 8)
            }
            val latest = repository.observePullRequest("xihale/lithub", 8).first { it?.checks?.total == 3 }
            assertEquals(CheckStatus.PASSING, latest!!.checks.status)

            // Release the stale check-runs response; it must be cancelled/ignored and never overwrite latest checks
            releaseFirstRefreshChecks.complete(Unit)
            delay(50)
            val afterStale = repository.observePullRequest("xihale/lithub", 8).first()
            assertEquals(3, afterStale!!.checks.total)
            assertEquals(CheckStatus.PASSING, afterStale.checks.status)
        }

    @Test
    fun `getPullRequestDetailResult returns real failure cause on force refresh error while preserving cache`() =
        runBlocking {
            var shouldFailPr = false
            val baseApi =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "getRepo" -> sampleRepoDto(id = 22L, owner = "xihale", name = "lithub")
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }
            val api =
                object : GitHubApiService by baseApi {
                    override suspend fun getPullRequest(
                        owner: String,
                        repo: String,
                        pullNumber: Int,
                    ): GitHubPullRequestDto {
                        if (shouldFailPr) throw IOException("Connection reset")
                        return GitHubPullRequestDto(
                            id = 900L + pullNumber,
                            number = pullNumber,
                            title = "Cached PR #$pullNumber",
                            body = "Body",
                            state = "open",
                            user = GitHubOwnerDto(login = "octocat"),
                            head = GitHubPullRequestBranchDto(ref = "feat", sha = ""),
                            base = GitHubPullRequestBranchDto(ref = "main"),
                            createdAt = "2026-01-01T00:00:00Z",
                        )
                    }
                }
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val initial = repository.getPullRequestDetailResult("xihale/lithub", 12)
            assertTrue(initial.isSuccess)
            assertEquals("Cached PR #12", initial.getOrThrow().title)

            shouldFailPr = true
            val failedRefresh =
                repository.withForceRefresh {
                    repository.getPullRequestDetailResult("xihale/lithub", 12)
                }
            assertTrue(failedRefresh.isFailure)
            assertTrue(failedRefresh.exceptionOrNull() is IOException)

            val fallbackCached =
                repository.withForceRefresh {
                    repository.getPullRequestDetail("xihale/lithub", 12)
                }
            assertEquals("Cached PR #12", fallbackCached?.title)
        }

    @Test
    fun `updateRepoSettings invalidates cached repoMetadata so reads fetch updated settings`() =
        runBlocking {
            val getRepoCalls = AtomicInteger(0)
            var allowMergeCommit = true

            val baseApi =
                fakeApi { methodName, _ ->
                    throw UnsupportedOperationException("Unexpected API call: $methodName")
                }
            val api =
                object : GitHubApiService by baseApi {
                    override suspend fun getRepo(
                        owner: String,
                        repo: String,
                    ): GitHubRepoDto {
                        getRepoCalls.incrementAndGet()
                        return sampleRepoDto(id = 30L, owner = owner, name = repo).copy(
                            allowMergeCommit = allowMergeCommit,
                            allowSquashMerge = true,
                            allowRebaseMerge = true,
                        )
                    }

                    override suspend fun updateRepo(
                        owner: String,
                        repo: String,
                        request: GitHubUpdateRepoRequestDto,
                    ): GitHubRepoDto {
                        allowMergeCommit = request.allowMergeCommit ?: allowMergeCommit
                        return sampleRepoDto(id = 30L, owner = owner, name = repo).copy(
                            allowMergeCommit = allowMergeCommit,
                            allowSquashMerge = true,
                            allowRebaseMerge = true,
                        )
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val initial = repository.getRepoSettings("xihale", "lithub").getOrThrow()
            assertTrue(initial.allowMergeCommit)
            assertEquals(1, getRepoCalls.get())

            // Cached read within TTL does not hit network
            assertTrue(repository.getRepoSettings("xihale", "lithub").getOrThrow().allowMergeCommit)
            assertEquals(1, getRepoCalls.get())

            // Mutation invalidates cached repoMetadata
            assertTrue(
                repository
                    .updateRepoSettings(
                        owner = "xihale",
                        repo = "lithub",
                        request = UpdateRepoSettingsRequest(allowMergeCommit = false),
                    ).isSuccess,
            )

            // Subsequent read fetches updated settings from API
            val updated = repository.getRepoSettings("xihale", "lithub").getOrThrow()
            assertFalse(updated.allowMergeCommit)
            assertEquals(2, getRepoCalls.get())
        }

    @Test
    fun `getIssueTemplates discovers directory templates with config and reuses cache`() =
        runBlocking {
            val dirCalls = AtomicInteger(0)
            val fileCalls = AtomicInteger(0)
            val configYaml =
                """
                blank_issues_enabled: false
                contact_links:
                  - name: Discussions
                    url: https://github.com/xihale/lithub/discussions
                    about: Ask questions
                """.trimIndent()
            val bugYaml =
                """
                name: Bug Report
                description: Report a bug
                labels: ["bug"]
                body:
                  - type: input
                    id: version
                    attributes:
                      label: Version
                    validations:
                      required: true
                """.trimIndent()
            val featureMd =
                """
                ---
                name: Feature Request
                about: Suggest an idea
                ---
                Describe the feature.
                """.trimIndent()

            fun encodeBase64(text: String): String =
                java.util.Base64
                    .getEncoder()
                    .encodeToString(text.toByteArray(Charsets.UTF_8))

            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "getRepoDirectoryContents" -> {
                            dirCalls.incrementAndGet()
                            val path = args?.get(2) as String
                            assertEquals(".github/ISSUE_TEMPLATE", path)
                            listOf(
                                GitHubContentItemDto(
                                    name = "config.yml",
                                    path = ".github/ISSUE_TEMPLATE/config.yml",
                                    type = "file",
                                ),
                                GitHubContentItemDto(
                                    name = "bug.yml",
                                    path = ".github/ISSUE_TEMPLATE/bug.yml",
                                    type = "file",
                                ),
                                GitHubContentItemDto(
                                    name = "feature.md",
                                    path = ".github/ISSUE_TEMPLATE/feature.md",
                                    type = "file",
                                ),
                                GitHubContentItemDto(
                                    name = "README.txt",
                                    path = ".github/ISSUE_TEMPLATE/README.txt",
                                    type = "file",
                                ),
                            )
                        }

                        "getRepoFileContent" -> {
                            fileCalls.incrementAndGet()
                            val path = args?.get(2) as String
                            val raw =
                                when (path) {
                                    ".github/ISSUE_TEMPLATE/config.yml" -> configYaml
                                    ".github/ISSUE_TEMPLATE/bug.yml" -> bugYaml
                                    ".github/ISSUE_TEMPLATE/feature.md" -> featureMd
                                    else -> error("Unexpected file path: $path")
                                }
                            GitHubContentItemDto(
                                name = path.substringAfterLast('/'),
                                path = path,
                                type = "file",
                                encoding = "base64",
                                content = encodeBase64(raw),
                            )
                        }

                        else -> error("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val first = repository.getIssueTemplates("xihale", "lithub").getOrThrow()
            assertFalse(first.config.blankIssuesEnabled)
            assertEquals(1, first.config.contactLinks.size)
            assertEquals(2, first.templates.size)
            assertTrue(first.templates.any { it is IssueTemplate.YamlForm && it.name == "Bug Report" })
            assertTrue(first.templates.any { it is IssueTemplate.Markdown && it.name == "Feature Request" })
            assertEquals(1, dirCalls.get())
            assertEquals(3, fileCalls.get())

            // Second call hits memoryCache.repoDirectories / memoryCache.repoFiles
            val second = repository.getIssueTemplates("xihale", "lithub").getOrThrow()
            assertEquals(first, second)
            assertEquals(1, dirCalls.get())
            assertEquals(3, fileCalls.get())
        }

    @Test
    fun `getIssueTemplates falls back to legacy root markdown file on 404`() =
        runBlocking {
            fun notFound(): HttpException =
                HttpException(
                    Response.error<Any>(404, "Not Found".toResponseBody("text/plain".toMediaType())),
                )

            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "getRepoDirectoryContents" -> throw notFound()
                        "getRepoFileContent" -> {
                            val path = args?.get(2) as String
                            if (path == ".github/ISSUE_TEMPLATE.md") {
                                val content = "## Steps to reproduce\n1. "
                                GitHubContentItemDto(
                                    name = "ISSUE_TEMPLATE.md",
                                    path = path,
                                    type = "file",
                                    encoding = "base64",
                                    content =
                                        java.util.Base64
                                            .getEncoder()
                                            .encodeToString(content.toByteArray()),
                                )
                            } else {
                                throw notFound()
                            }
                        }

                        else -> error("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val result = repository.getIssueTemplates("xihale", "lithub").getOrThrow()
            assertTrue(result.config.blankIssuesEnabled)
            assertEquals(1, result.templates.size)
            val legacyTemplate = result.templates.first() as IssueTemplate.Markdown
            assertEquals(".github/ISSUE_TEMPLATE.md", legacyTemplate.path)
            assertTrue(legacyTemplate.body.contains("Steps to reproduce"))
        }

    @Test
    fun `getPullRequestTemplates passes base branch ref and discovers directory templates`() =
        runBlocking {
            val observedRefs = mutableListOf<String?>()

            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "getRepoDirectoryContents" -> {
                            observedRefs += args?.get(3) as? String
                            listOf(
                                GitHubContentItemDto(
                                    name = "bugfix.md",
                                    path = ".github/PULL_REQUEST_TEMPLATE/bugfix.md",
                                    type = "file",
                                ),
                            )
                        }

                        "getRepoFileContent" -> {
                            observedRefs += args?.get(3) as? String
                            val body = "## Bugfix Checklist\n- [ ] Added test"
                            GitHubContentItemDto(
                                name = "bugfix.md",
                                path = ".github/PULL_REQUEST_TEMPLATE/bugfix.md",
                                type = "file",
                                encoding = "base64",
                                content =
                                    java.util.Base64
                                        .getEncoder()
                                        .encodeToString(body.toByteArray()),
                            )
                        }

                        else -> error("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val templates = repository.getPullRequestTemplates("xihale", "lithub", ref = "release/2.0").getOrThrow()
            assertEquals(1, templates.size)
            assertEquals("Bugfix", templates.first().name)
            assertTrue(templates.first().body.contains("Bugfix Checklist"))
            assertEquals(listOf("release/2.0", "release/2.0"), observedRefs)
        }

    @Test
    fun `getPullRequestTemplates runs fallback probes in parallel and caches 404 misses per ref`() =
        runBlocking {
            val dirCalls = AtomicInteger(0)
            val fileCalls = AtomicInteger(0)
            val inFlight = AtomicInteger(0)
            val maxInFlight = AtomicInteger(0)
            val baseApi = fakeApi { methodName, _ -> error("Unexpected API call: $methodName") }
            val api =
                object : GitHubApiService by baseApi {
                    override suspend fun getRepoDirectoryContents(
                        owner: String,
                        repo: String,
                        path: String,
                        ref: String?,
                    ): List<GitHubContentItemDto> {
                        dirCalls.incrementAndGet()
                        delay(20)
                        throw httpError(404)
                    }

                    override suspend fun getRepoFileContent(
                        owner: String,
                        repo: String,
                        path: String,
                        ref: String?,
                    ): GitHubContentItemDto {
                        fileCalls.incrementAndGet()
                        val active = inFlight.incrementAndGet()
                        maxInFlight.updateAndGet { prev -> maxOf(prev, active) }
                        try {
                            delay(80)
                            throw httpError(404)
                        } finally {
                            inFlight.decrementAndGet()
                        }
                    }
                }
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val startNs = System.nanoTime()
            val first = repository.getPullRequestTemplates("xihale", "lithub", ref = "main").getOrThrow()
            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

            assertTrue(first.isEmpty())
            assertEquals(1, dirCalls.get())
            assertEquals(6, fileCalls.get())
            assertTrue("Expected concurrent fallback probes, maxInFlight=${maxInFlight.get()}", maxInFlight.get() >= 2)
            assertTrue("Expected parallel latency (<350ms vs ~500ms serial), was ${elapsedMs}ms", elapsedMs < 350L)

            // Repeated call for same ref hits 404 negative cache with zero additional probes
            val cached = repository.getPullRequestTemplates("xihale", "lithub", ref = "main").getOrThrow()
            assertTrue(cached.isEmpty())
            assertEquals(1, dirCalls.get())
            assertEquals(6, fileCalls.get())

            // Switching base branch ref probes the new ref once and caches it too
            val otherBranch = repository.getPullRequestTemplates("xihale", "lithub", ref = "develop").getOrThrow()
            assertTrue(otherBranch.isEmpty())
            assertEquals(2, dirCalls.get())
            assertEquals(12, fileCalls.get())
        }

    @Test
    fun `getIssueTemplates runs fallback probes in parallel and preserves canonical precedence`() =
        runBlocking {
            val inFlight = AtomicInteger(0)
            val maxInFlight = AtomicInteger(0)
            val baseApi = fakeApi { methodName, _ -> error("Unexpected API call: $methodName") }
            val api =
                object : GitHubApiService by baseApi {
                    override suspend fun getRepoDirectoryContents(
                        owner: String,
                        repo: String,
                        path: String,
                        ref: String?,
                    ): List<GitHubContentItemDto> = throw httpError(404)

                    override suspend fun getRepoFileContent(
                        owner: String,
                        repo: String,
                        path: String,
                        ref: String?,
                    ): GitHubContentItemDto {
                        val active = inFlight.incrementAndGet()
                        maxInFlight.updateAndGet { prev -> maxOf(prev, active) }
                        try {
                            return when (path) {
                                "ISSUE_TEMPLATE.md" -> {
                                    delay(60)
                                    encodedContentDto(path, "Root issue template")
                                }
                                "docs/ISSUE_TEMPLATE.md" -> {
                                    delay(5)
                                    encodedContentDto(path, "Docs issue template")
                                }
                                else -> {
                                    delay(60)
                                    throw httpError(404)
                                }
                            }
                        } finally {
                            inFlight.decrementAndGet()
                        }
                    }
                }
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val result = repository.getIssueTemplates("xihale", "lithub").getOrThrow()
            assertTrue("Expected parallel issue fallback probes", maxInFlight.get() >= 2)
            assertEquals(1, result.templates.size)
            val selected = result.templates.first() as IssueTemplate.Markdown
            assertEquals("ISSUE_TEMPLATE.md", selected.path)
            assertEquals("Root issue template", selected.body)
        }

    @Test
    fun `getPullRequestTemplates preserves canonical fallback precedence when multiple files exist`() =
        runBlocking {
            val baseApi = fakeApi { methodName, _ -> error("Unexpected API call: $methodName") }
            val api =
                object : GitHubApiService by baseApi {
                    override suspend fun getRepoDirectoryContents(
                        owner: String,
                        repo: String,
                        path: String,
                        ref: String?,
                    ): List<GitHubContentItemDto> = throw httpError(404)

                    override suspend fun getRepoFileContent(
                        owner: String,
                        repo: String,
                        path: String,
                        ref: String?,
                    ): GitHubContentItemDto =
                        when (path) {
                            "PULL_REQUEST_TEMPLATE.md" -> {
                                delay(60)
                                encodedContentDto(path, "Root PR template")
                            }
                            "docs/pull_request_template.md" -> {
                                delay(5)
                                encodedContentDto(path, "Docs PR template")
                            }
                            else -> throw httpError(404)
                        }
                }
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val templates = repository.getPullRequestTemplates("xihale", "lithub", ref = "main").getOrThrow()
            assertEquals(1, templates.size)
            assertEquals("PULL_REQUEST_TEMPLATE.md", templates.first().path)
            assertEquals("Root PR template", templates.first().body)
        }

    @Test
    fun `getIssueTemplates caches confirmed 404 misses and bypasses cache on forceRefresh`() =
        runBlocking {
            val dirCalls = AtomicInteger(0)
            val fileCalls = AtomicInteger(0)
            var templateAvailable = false
            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "getRepoDirectoryContents" -> {
                            dirCalls.incrementAndGet()
                            throw httpError(404)
                        }
                        "getRepoFileContent" -> {
                            fileCalls.incrementAndGet()
                            val path = args?.get(2) as String
                            if (templateAvailable && path == ".github/ISSUE_TEMPLATE.md") {
                                encodedContentDto(path, "Fresh issue template")
                            } else {
                                throw httpError(404)
                            }
                        }
                        else -> error("Unexpected API call: $methodName")
                    }
                }
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            assertTrue(
                repository
                    .getIssueTemplates("xihale", "lithub")
                    .getOrThrow()
                    .templates
                    .isEmpty(),
            )
            assertEquals(1, dirCalls.get())
            assertEquals(3, fileCalls.get())

            // Cached 404 miss avoids re-probing
            assertTrue(
                repository
                    .getIssueTemplates("xihale", "lithub")
                    .getOrThrow()
                    .templates
                    .isEmpty(),
            )
            assertEquals(1, dirCalls.get())
            assertEquals(3, fileCalls.get())

            // Force refresh bypasses cached miss and discovers new template
            templateAvailable = true
            val refreshed =
                repository
                    .withForceRefresh { repository.getIssueTemplates("xihale", "lithub") }
                    .getOrThrow()
            assertEquals(1, refreshed.templates.size)
            assertEquals(".github/ISSUE_TEMPLATE.md", (refreshed.templates.first() as IssueTemplate.Markdown).path)
            assertEquals(2, dirCalls.get())
            assertEquals(6, fileCalls.get())
        }

    @Test
    fun `template discovery does not cache empty results when a probe fails with transient non-404 error`() =
        runBlocking {
            val issueDirCalls = AtomicInteger(0)
            val prDirCalls = AtomicInteger(0)
            var failTransiently = true
            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "getRepoDirectoryContents" -> {
                            val path = args?.get(2) as String
                            if (path == ".github/ISSUE_TEMPLATE") {
                                issueDirCalls.incrementAndGet()
                                throw httpError(404)
                            } else {
                                prDirCalls.incrementAndGet()
                                if (failTransiently) throw httpError(503) else throw httpError(404)
                            }
                        }
                        "getRepoFileContent" -> {
                            val path = args?.get(2) as String
                            when {
                                failTransiently && path == "ISSUE_TEMPLATE.md" -> throw java.io.IOException("Timeout")
                                !failTransiently && path == "ISSUE_TEMPLATE.md" ->
                                    encodedContentDto(path, "Recovered issue template")
                                !failTransiently && path == "PULL_REQUEST_TEMPLATE.md" ->
                                    encodedContentDto(path, "Recovered PR template")
                                else -> throw httpError(404)
                            }
                        }
                        else -> error("Unexpected API call: $methodName")
                    }
                }
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            // First calls see transient IOException / 503 -> issue templates fail without caching;
            // PR templates stay empty without caching.
            val issueFirst = repository.getIssueTemplates("xihale", "lithub")
            assertTrue(issueFirst.isFailure)
            val issueError = issueFirst.exceptionOrNull()
            assertTrue(
                "Expected IOException in cause chain, got: $issueError",
                generateSequence(issueError) { it.cause }.any { it is java.io.IOException },
            )
            assertTrue(repository.getPullRequestTemplates("xihale", "lithub", ref = "main").getOrThrow().isEmpty())
            assertEquals(1, issueDirCalls.get())
            assertEquals(1, prDirCalls.get())

            // Second calls retry discovery and find the templates
            failTransiently = false
            val issueRetry = repository.getIssueTemplates("xihale", "lithub").getOrThrow()
            val prRetry = repository.getPullRequestTemplates("xihale", "lithub", ref = "main").getOrThrow()
            assertEquals(1, issueRetry.templates.size)
            assertEquals(1, prRetry.size)
            assertEquals(2, issueDirCalls.get())
            assertEquals(2, prDirCalls.get())
        }

    @Test
    fun `getIssueTemplates propagates non-404 directory errors without caching and recovers on retry`() =
        runBlocking {
            val dirCalls = AtomicInteger(0)
            val fileCalls = AtomicInteger(0)
            var failDirectory = true
            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "getRepoDirectoryContents" -> {
                            dirCalls.incrementAndGet()
                            if (failDirectory) {
                                throw httpError(500)
                            } else {
                                throw httpError(404)
                            }
                        }
                        "getRepoFileContent" -> {
                            fileCalls.incrementAndGet()
                            val path = args?.get(2) as String
                            if (path == ".github/ISSUE_TEMPLATE.md") {
                                encodedContentDto(path, "Legacy fallback after recovery")
                            } else {
                                throw httpError(404)
                            }
                        }
                        else -> error("Unexpected API call: $methodName")
                    }
                }
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val first = repository.getIssueTemplates("xihale", "lithub")
            assertTrue(first.isFailure)
            assertEquals(1, dirCalls.get())
            assertEquals(0, fileCalls.get())

            // Retry after directory returns 404 falls back to legacy template
            failDirectory = false
            val recovered = repository.getIssueTemplates("xihale", "lithub").getOrThrow()
            assertEquals(1, recovered.templates.size)
            assertEquals(
                ".github/ISSUE_TEMPLATE.md",
                (recovered.templates.first() as IssueTemplate.Markdown).path,
            )
            assertEquals(2, dirCalls.get())
            assertEquals(3, fileCalls.get())
        }

    @Test
    fun `getIssueTemplates propagates HTTP 500 from fallback probe instead of returning empty success`() =
        runBlocking {
            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "getRepoDirectoryContents" -> throw httpError(404)
                        "getRepoFileContent" -> {
                            val path = args?.get(2) as String
                            if (path == "docs/ISSUE_TEMPLATE.md") {
                                throw httpError(500)
                            } else {
                                throw httpError(404)
                            }
                        }
                        else -> error("Unexpected API call: $methodName")
                    }
                }
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val result = repository.getIssueTemplates("xihale", "lithub")
            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is HttpException)
            assertEquals(500, (result.exceptionOrNull() as HttpException).code())
        }

    @Test
    fun `template GraphQL query builders pass sanitized ref expressions as variables`() {
        val untrustedRef = """release/1.0" ) { viewer { login } } #"""
        val issueDefault = buildIssueTemplatesGraphQlRequest("xihale", "lithub", ref = "   ")
        val issueVars = requireNotNull(issueDefault.variables)
        assertEquals("xihale", issueVars["owner"]?.jsonPrimitive?.content)
        assertEquals("lithub", issueVars["repo"]?.jsonPrimitive?.content)
        assertEquals("HEAD:.github/ISSUE_TEMPLATE", issueVars["dirExpr"]?.jsonPrimitive?.content)
        assertEquals("HEAD:.github/ISSUE_TEMPLATE.md", issueVars["fallback0"]?.jsonPrimitive?.content)
        assertEquals("HEAD:ISSUE_TEMPLATE.md", issueVars["fallback1"]?.jsonPrimitive?.content)
        assertEquals("HEAD:docs/ISSUE_TEMPLATE.md", issueVars["fallback2"]?.jsonPrimitive?.content)
        assertTrue(issueDefault.query.contains("dir: object(expression: \$dirExpr)"))
        assertTrue(issueDefault.query.contains("fallback2: object(expression: \$fallback2)"))

        val prCustomRef = buildPullRequestTemplatesGraphQlRequest("xihale", "lithub", ref = untrustedRef)
        val prVars = requireNotNull(prCustomRef.variables)
        assertFalse(
            "Untrusted ref must never be interpolated into GraphQL query text",
            prCustomRef.query.contains(untrustedRef),
        )
        assertEquals("$untrustedRef:.github/PULL_REQUEST_TEMPLATE", prVars["dirExpr"]?.jsonPrimitive?.content)
        assertEquals("$untrustedRef:.github/pull_request_template.md", prVars["fallback0"]?.jsonPrimitive?.content)
        assertEquals("$untrustedRef:.github/PULL_REQUEST_TEMPLATE.md", prVars["fallback1"]?.jsonPrimitive?.content)
        assertEquals("$untrustedRef:pull_request_template.md", prVars["fallback2"]?.jsonPrimitive?.content)
        assertEquals("$untrustedRef:PULL_REQUEST_TEMPLATE.md", prVars["fallback3"]?.jsonPrimitive?.content)
        assertEquals("$untrustedRef:docs/pull_request_template.md", prVars["fallback4"]?.jsonPrimitive?.content)
        assertEquals("$untrustedRef:docs/PULL_REQUEST_TEMPLATE.md", prVars["fallback5"]?.jsonPrimitive?.content)
    }

    @Test
    fun `getIssueTemplates resolves directory templates with config via single GraphQL call`() =
        runBlocking {
            val graphQlCalls = AtomicInteger(0)
            val restCalls = AtomicInteger(0)
            val configYaml =
                """
                blank_issues_enabled: false
                contact_links:
                  - name: Discussions
                    url: https://github.com/xihale/lithub/discussions
                    about: Ask questions
                """.trimIndent()
            val bugYaml =
                """
                name: Bug Report
                description: Report a bug
                labels: ["bug"]
                body:
                  - type: input
                    id: version
                    attributes:
                      label: Version
                    validations:
                      required: true
                """.trimIndent()
            val featureMd =
                """
                ---
                name: Feature Request
                about: Suggest an idea
                ---
                Describe the feature.
                """.trimIndent()

            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "executeGraphQl" -> {
                            graphQlCalls.incrementAndGet()
                            val req = args?.get(0) as GraphQlRequestDto
                            assertEquals(
                                "HEAD:.github/ISSUE_TEMPLATE",
                                req.variables
                                    ?.get("dirExpr")
                                    ?.jsonPrimitive
                                    ?.content,
                            )
                            graphQlRepositoryResponse {
                                putJsonObject("dir") {
                                    putJsonArray("entries") {
                                        add(
                                            graphQlTreeBlobEntry(
                                                "feature.md",
                                                ".github/ISSUE_TEMPLATE/feature.md",
                                                featureMd,
                                            ),
                                        )
                                        add(
                                            graphQlTreeBlobEntry(
                                                "config.yml",
                                                ".github/ISSUE_TEMPLATE/config.yml",
                                                configYaml,
                                            ),
                                        )
                                        add(
                                            graphQlTreeBlobEntry(
                                                "bug.yml",
                                                ".github/ISSUE_TEMPLATE/bug.yml",
                                                bugYaml,
                                            ),
                                        )
                                        add(
                                            graphQlTreeBlobEntry(
                                                "README.txt",
                                                ".github/ISSUE_TEMPLATE/README.txt",
                                                "ignore me",
                                            ),
                                        )
                                        add(
                                            buildJsonObject {
                                                put("name", "nested")
                                                put("path", ".github/ISSUE_TEMPLATE/nested")
                                                put("type", "tree")
                                                put("object", JsonNull)
                                            },
                                        )
                                    }
                                }
                                put("fallback0", JsonNull)
                                put("fallback1", JsonNull)
                                put("fallback2", JsonNull)
                            }
                        }
                        "getRepoDirectoryContents", "getRepoFileContent" -> {
                            restCalls.incrementAndGet()
                            error("REST should not be called when GraphQL succeeds")
                        }
                        else -> error("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(token = "ghp_signed_in"),
                    apiService = api,
                )

            val first = repository.getIssueTemplates("xihale", "lithub").getOrThrow()
            assertFalse(first.config.blankIssuesEnabled)
            assertEquals(1, first.config.contactLinks.size)
            assertEquals(2, first.templates.size)
            assertTrue(first.templates[0] is IssueTemplate.YamlForm)
            assertEquals("Bug Report", (first.templates[0] as IssueTemplate.YamlForm).name)
            assertTrue(first.templates[1] is IssueTemplate.Markdown)
            assertEquals("Feature Request", (first.templates[1] as IssueTemplate.Markdown).name)
            assertEquals(1, graphQlCalls.get())
            assertEquals(0, restCalls.get())

            // Cached result avoids another GraphQL round trip
            val second = repository.getIssueTemplates("xihale", "lithub").getOrThrow()
            assertEquals(first, second)
            assertEquals(1, graphQlCalls.get())
            assertEquals(0, restCalls.get())
        }

    @Test
    fun `getIssueTemplates resolves canonical fallback and caches confirmed misses via single GraphQL call`() =
        runBlocking {
            val graphQlCalls = AtomicInteger(0)
            val restCalls = AtomicInteger(0)
            var returnFallback = false

            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "executeGraphQl" -> {
                            graphQlCalls.incrementAndGet()
                            graphQlRepositoryResponse {
                                put("dir", JsonNull)
                                put("fallback0", JsonNull)
                                if (returnFallback) {
                                    putJsonObject("fallback1") { put("text", "Root issue template") }
                                    putJsonObject("fallback2") { put("text", "Docs issue template") }
                                } else {
                                    put("fallback1", JsonNull)
                                    put("fallback2", JsonNull)
                                }
                            }
                        }
                        "getRepoDirectoryContents", "getRepoFileContent" -> {
                            restCalls.incrementAndGet()
                            error("REST should not be called on GraphQL path")
                        }
                        else -> error("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(token = "ghp_signed_in"),
                    apiService = api,
                )

            // Confirmed miss cached in 1 GraphQL call, 0 REST calls
            assertTrue(
                repository
                    .getIssueTemplates("xihale", "lithub")
                    .getOrThrow()
                    .templates
                    .isEmpty(),
            )
            assertEquals(1, graphQlCalls.get())
            assertEquals(0, restCalls.get())

            assertTrue(
                repository
                    .getIssueTemplates("xihale", "lithub")
                    .getOrThrow()
                    .templates
                    .isEmpty(),
            )
            assertEquals(1, graphQlCalls.get())

            // Force refresh fetches canonical fallback (ISSUE_TEMPLATE.md over docs/ISSUE_TEMPLATE.md)
            returnFallback = true
            val refreshed =
                repository
                    .withForceRefresh { repository.getIssueTemplates("xihale", "lithub") }
                    .getOrThrow()
            assertEquals(2, graphQlCalls.get())
            assertEquals(0, restCalls.get())
            assertEquals(1, refreshed.templates.size)
            val selected = refreshed.templates.first() as IssueTemplate.Markdown
            assertEquals("ISSUE_TEMPLATE.md", selected.path)
            assertEquals("Root issue template", selected.body)
        }

    @Test
    fun `getPullRequestTemplates resolves directory, canonical fallback, and misses via single GraphQL call`() =
        runBlocking {
            val graphQlCalls = AtomicInteger(0)
            val restCalls = AtomicInteger(0)
            val observedDirExprs = mutableListOf<String?>()

            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "executeGraphQl" -> {
                            graphQlCalls.incrementAndGet()
                            val req = args?.get(0) as GraphQlRequestDto
                            val dirExpr =
                                req.variables
                                    ?.get("dirExpr")
                                    ?.jsonPrimitive
                                    ?.content
                            observedDirExprs += dirExpr
                            when (dirExpr) {
                                "release/2.0:.github/PULL_REQUEST_TEMPLATE" ->
                                    graphQlRepositoryResponse {
                                        putJsonObject("dir") {
                                            putJsonArray("entries") {
                                                add(
                                                    graphQlTreeBlobEntry(
                                                        "bugfix.md",
                                                        ".github/PULL_REQUEST_TEMPLATE/bugfix.md",
                                                        "\n## Bugfix Checklist\r\n- [ ] Added test",
                                                    ),
                                                )
                                            }
                                        }
                                        repeat(6) { put("fallback$it", JsonNull) }
                                    }

                                "main:.github/PULL_REQUEST_TEMPLATE" ->
                                    graphQlRepositoryResponse {
                                        put("dir", JsonNull)
                                        put("fallback0", JsonNull)
                                        put("fallback1", JsonNull)
                                        put("fallback2", JsonNull)
                                        putJsonObject("fallback3") { put("text", "Root PR template") }
                                        putJsonObject("fallback4") { put("text", "Docs PR template") }
                                        put("fallback5", JsonNull)
                                    }

                                else ->
                                    graphQlRepositoryResponse {
                                        put("dir", JsonNull)
                                        repeat(6) { put("fallback$it", JsonNull) }
                                    }
                            }
                        }
                        "getRepoDirectoryContents", "getRepoFileContent" -> {
                            restCalls.incrementAndGet()
                            error("REST should not be called on GraphQL path")
                        }
                        else -> error("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(token = "ghp_signed_in"),
                    apiService = api,
                )

            val dirTemplates = repository.getPullRequestTemplates("xihale", "lithub", ref = "release/2.0").getOrThrow()
            assertEquals(1, dirTemplates.size)
            assertEquals("Bugfix", dirTemplates.first().name)
            assertEquals("## Bugfix Checklist\n- [ ] Added test", dirTemplates.first().body)
            assertEquals(1, graphQlCalls.get())
            assertEquals(0, restCalls.get())

            val fallbackTemplates = repository.getPullRequestTemplates("xihale", "lithub", ref = "main").getOrThrow()
            assertEquals(1, fallbackTemplates.size)
            assertEquals("PULL_REQUEST_TEMPLATE.md", fallbackTemplates.first().path)
            assertEquals("Root PR template", fallbackTemplates.first().body)
            assertEquals(2, graphQlCalls.get())
            assertEquals(0, restCalls.get())

            // Confirmed miss cached per ref
            assertTrue(repository.getPullRequestTemplates("xihale", "lithub", ref = "develop").getOrThrow().isEmpty())
            assertEquals(3, graphQlCalls.get())
            assertTrue(repository.getPullRequestTemplates("xihale", "lithub", ref = "develop").getOrThrow().isEmpty())
            assertEquals(3, graphQlCalls.get())
            assertEquals(0, restCalls.get())
            assertEquals(
                listOf(
                    "release/2.0:.github/PULL_REQUEST_TEMPLATE",
                    "main:.github/PULL_REQUEST_TEMPLATE",
                    "develop:.github/PULL_REQUEST_TEMPLATE",
                ),
                observedDirExprs,
            )
        }

    @Test
    fun `template discovery skips GraphQL when signed out and falls back on transport error or missing data`() =
        runBlocking {
            val graphQlCalls = AtomicInteger(0)
            val restCalls = AtomicInteger(0)
            var graphQlMode = "io_error"

            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "executeGraphQl" -> {
                            graphQlCalls.incrementAndGet()
                            when (graphQlMode) {
                                "io_error" -> throw IOException("GraphQL offline")
                                "missing_data" ->
                                    Json.decodeFromString<JsonObject>(
                                        """{"errors":[{"message":"Bad credentials"}]}""",
                                    )
                                "partial_error" ->
                                    buildJsonObject {
                                        putJsonObject("data") {
                                            putJsonObject("repository") {
                                                put("dir", JsonNull)
                                                repeat(6) { put("fallback$it", JsonNull) }
                                            }
                                        }
                                        putJsonArray("errors") {
                                            add(buildJsonObject { put("message", "Partial backend timeout") })
                                        }
                                    }
                                else ->
                                    graphQlRepositoryResponse {
                                        put("dir", JsonNull)
                                        putJsonObject("fallback0") { put("text", "Recovered via GraphQL") }
                                        put("fallback1", JsonNull)
                                        put("fallback2", JsonNull)
                                        put("fallback3", JsonNull)
                                        put("fallback4", JsonNull)
                                        put("fallback5", JsonNull)
                                    }
                            }
                        }
                        "getRepoDirectoryContents" -> {
                            restCalls.incrementAndGet()
                            throw httpError(404)
                        }
                        "getRepoFileContent" -> {
                            restCalls.incrementAndGet()
                            val path = args?.get(2) as String
                            when (path) {
                                ".github/ISSUE_TEMPLATE.md" -> encodedContentDto(path, "REST issue fallback")
                                ".github/pull_request_template.md" -> encodedContentDto(path, "REST PR fallback")
                                else -> throw httpError(404)
                            }
                        }
                        else -> error("Unexpected API call: $methodName")
                    }
                }

            // 1. Signed out skips GraphQL completely
            val signedOutRepo =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(token = null),
                    apiService = api,
                )
            val signedOutIssues = signedOutRepo.getIssueTemplates("xihale", "lithub").getOrThrow()
            assertEquals(1, signedOutIssues.templates.size)
            assertEquals(0, graphQlCalls.get())
            assertTrue(restCalls.get() > 0)

            // 2. Signed in + GraphQL IOException falls back to REST
            restCalls.set(0)
            val signedInRepo =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(token = "ghp_signed_in"),
                    apiService = api,
                )
            val afterIoError = signedInRepo.getIssueTemplates("xihale", "lithub", ref = "io-ref").getOrThrow()
            assertEquals(1, afterIoError.templates.size)
            assertEquals(1, graphQlCalls.get())
            assertEquals(4, restCalls.get())

            // 3. Signed in + missing data payload falls back to REST
            graphQlMode = "missing_data"
            restCalls.set(0)
            val afterMissingData =
                signedInRepo.getPullRequestTemplates("xihale", "lithub", ref = "missing-ref").getOrThrow()
            assertEquals(1, afterMissingData.size)
            assertEquals("REST PR fallback", afterMissingData.first().body)
            assertEquals(2, graphQlCalls.get())
            assertEquals(7, restCalls.get())

            // 4. Partial GraphQL errors do not cache empty results and recover on retry
            graphQlMode = "partial_error"
            restCalls.set(0)
            assertTrue(
                signedInRepo
                    .getIssueTemplates("xihale", "lithub", ref = "partial-ref")
                    .getOrThrow()
                    .templates
                    .isEmpty(),
            )
            assertEquals(3, graphQlCalls.get())
            assertEquals(0, restCalls.get())

            graphQlMode = "recovered"
            val recovered = signedInRepo.getIssueTemplates("xihale", "lithub", ref = "partial-ref").getOrThrow()
            assertEquals(4, graphQlCalls.get())
            assertEquals(0, restCalls.get())
            assertEquals("Recovered via GraphQL", (recovered.templates.first() as IssueTemplate.Markdown).body)
        }

    @Test
    fun `template discovery GraphQL path reduces request count and round trips vs REST baseline`() =
        runBlocking {
            val restRequests = AtomicInteger(0)
            val restHttp404s = AtomicInteger(0)
            val restRoundTrips = AtomicInteger(0)
            val graphQlRequests = AtomicInteger(0)

            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "executeGraphQl" -> {
                            graphQlRequests.incrementAndGet()
                            graphQlRepositoryResponse {
                                put("dir", JsonNull)
                                repeat(6) { put("fallback$it", JsonNull) }
                            }
                        }
                        "getRepoDirectoryContents" -> {
                            restRequests.incrementAndGet()
                            restRoundTrips.incrementAndGet()
                            restHttp404s.incrementAndGet()
                            throw httpError(404)
                        }
                        "getRepoFileContent" -> {
                            restRequests.incrementAndGet()
                            restHttp404s.incrementAndGet()
                            throw httpError(404)
                        }
                        else -> error("Unexpected API call: $methodName")
                    }
                }

            val restRepo =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(token = null),
                    apiService = api,
                )
            val graphQlRepo =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(token = "ghp_signed_in"),
                    apiService = api,
                )

            // Before (REST baseline): issue miss = 4 requests (1 dir + 3 fallbacks), 2 RTTs, 4 HTTP 404s
            assertTrue(
                restRepo
                    .getIssueTemplates("xihale", "lithub", ref = "main")
                    .getOrThrow()
                    .templates
                    .isEmpty(),
            )
            val restIssueRequests = restRequests.getAndSet(0)
            val restIssue404s = restHttp404s.getAndSet(0)
            val restIssueRtts = restRoundTrips.getAndSet(0) + 1 // +1 parallel fallback RTT
            assertEquals(4, restIssueRequests)
            assertEquals(4, restIssue404s)
            assertEquals(2, restIssueRtts)

            // After (GraphQL path): issue miss = 1 request, 1 RTT, 0 HTTP 404s
            assertTrue(
                graphQlRepo
                    .getIssueTemplates("xihale", "lithub", ref = "main")
                    .getOrThrow()
                    .templates
                    .isEmpty(),
            )
            val graphQlIssueRequests = graphQlRequests.getAndSet(0)
            assertEquals(1, graphQlIssueRequests)
            assertEquals(0, restRequests.get())
            assertEquals(0, restHttp404s.get())

            // Before (REST baseline): PR miss = 7 requests (1 dir + 6 fallbacks), 2 RTTs, 7 HTTP 404s
            assertTrue(restRepo.getPullRequestTemplates("xihale", "lithub", ref = "main").getOrThrow().isEmpty())
            val restPrRequests = restRequests.getAndSet(0)
            val restPr404s = restHttp404s.getAndSet(0)
            val restPrRtts = restRoundTrips.getAndSet(0) + 1 // +1 parallel fallback RTT
            assertEquals(7, restPrRequests)
            assertEquals(7, restPr404s)
            assertEquals(2, restPrRtts)

            // After (GraphQL path): PR miss = 1 request, 1 RTT, 0 HTTP 404s
            assertTrue(graphQlRepo.getPullRequestTemplates("xihale", "lithub", ref = "main").getOrThrow().isEmpty())
            val graphQlPrRequests = graphQlRequests.getAndSet(0)
            assertEquals(1, graphQlPrRequests)
            assertEquals(0, restRequests.get())
            assertEquals(0, restHttp404s.get())
        }

    private fun graphQlRepositoryResponse(
        builder: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit,
    ): JsonObject =
        buildJsonObject {
            putJsonObject("data") {
                putJsonObject("repository", builder)
            }
        }

    private fun graphQlTreeBlobEntry(
        name: String,
        path: String,
        text: String,
    ): JsonObject =
        buildJsonObject {
            put("name", name)
            put("path", path)
            put("type", "blob")
            putJsonObject("object") {
                put("text", text)
            }
        }

    private fun httpError(code: Int): HttpException =
        HttpException(
            Response.error<Any>(code, "HTTP $code".toResponseBody("text/plain".toMediaType())),
        )

    private fun encodedContentDto(
        path: String,
        body: String,
    ): GitHubContentItemDto =
        GitHubContentItemDto(
            name = path.substringAfterLast('/'),
            path = path,
            type = "file",
            encoding = "base64",
            content =
                java.util.Base64
                    .getEncoder()
                    .encodeToString(body.toByteArray(Charsets.UTF_8)),
        )

    @Test
    fun `createIssue omits empty triage fields and forwards normalized triage values`() =
        runBlocking {
            val capturedRequests = mutableListOf<GitHubCreateIssueRequestDto>()
            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "createIssue" -> {
                            capturedRequests += args?.get(2) as GitHubCreateIssueRequestDto
                            GitHubCreatedIssueDto(id = 1L, number = capturedRequests.size, title = "Issue")
                        }

                        else -> error("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            assertTrue(
                repository
                    .createIssue(
                        owner = "xihale",
                        repo = "lithub",
                        title = "Plain issue",
                        body = "Details",
                        labels = listOf("  "),
                        assignees = emptyList(),
                        milestone = 0,
                    ).isSuccess,
            )

            assertTrue(
                repository
                    .createIssue(
                        owner = "xihale",
                        repo = "lithub",
                        title = "Triaged issue",
                        body = "Details",
                        labels = listOf(" bug ", "bug", "p1"),
                        assignees = listOf(" octocat "),
                        milestone = 4,
                    ).isSuccess,
            )

            assertEquals(2, capturedRequests.size)
            assertNull(capturedRequests[0].labels)
            assertNull(capturedRequests[0].assignees)
            assertNull(capturedRequests[0].milestone)

            assertEquals(listOf("bug", "p1"), capturedRequests[1].labels)
            assertEquals(listOf("octocat"), capturedRequests[1].assignees)
            assertEquals(4, capturedRequests[1].milestone)
        }

    private fun createTimelineDetailRepository(
        getIssueTimelineCalls: AtomicInteger,
        updateIssueCalls: AtomicInteger,
    ): DefaultLitHubRepository {
        val commentJson =
            """
            {"id":9001,"event":"commented",
             "actor":{"login":"bob","avatar_url":"https://avatars.example/bob.png"},
             "created_at":"2026-04-01T12:00:00Z","body":"Timeline comment",
             "author_association":"MEMBER","reactions":{"+1":2,"heart":1}}
            """.trimIndent()
        val api =
            fakeApi { methodName, _ ->
                when (methodName) {
                    "getPullRequest" ->
                        GitHubPullRequestDto(
                            id = 601L,
                            number = 42,
                            title = "Timeline single source",
                            body = "PR body",
                            state = "open",
                            user = GitHubOwnerDto(login = "alice"),
                            head = GitHubPullRequestBranchDto(ref = "feat/timeline", sha = "sha-601"),
                            base = GitHubPullRequestBranchDto(ref = "main"),
                        )
                    "getIssue" ->
                        GitHubIssueDto(
                            id = 701L,
                            number = 99,
                            title = "Initial issue title",
                            body = "Initial body",
                            state = "open",
                            user = GitHubOwnerDto(login = "alice"),
                        )
                    "updateIssue" -> {
                        updateIssueCalls.incrementAndGet()
                        GitHubIssueDto(
                            id = 701L,
                            number = 99,
                            title = "Updated issue title",
                            body = "Updated body",
                            state = "closed",
                            user = GitHubOwnerDto(login = "alice"),
                        )
                    }
                    "getIssueTimeline" -> {
                        getIssueTimelineCalls.incrementAndGet()
                        Response.success(listOf(Json.parseToJsonElement(commentJson) as JsonObject))
                    }
                    "getRepo" -> sampleRepoDto(id = 10L, owner = "xihale", name = "lithub")
                    "getCheckRuns" -> GitHubCheckRunsResponseDto(totalCount = 0, checkRuns = emptyList())
                    else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                }
            }
        return DefaultLitHubRepository(
            repoDao = InMemoryRepoDao(),
            notificationDao = InMemoryNotificationDao(),
            preferences = FakeUserPreferencesStore(token = "token-123"),
            apiService = api,
        )
    }

    private fun buildCommentTimelinePayload(count: Int): String =
        buildString {
            append('[')
            for (i in 1..count) {
                if (i > 1) append(',')
                append(
                    """
                    {
                      "id": ${10_000 + i},
                      "event": "commented",
                      "actor": { "login": "user$i", "avatar_url": "https://avatars.example/u$i.png" },
                      "created_at": "2026-04-01T12:00:00Z",
                      "body": "Comment body #$i with markdown details and review feedback.",
                      "author_association": "${if (i % 2 == 0) "OWNER" else "CONTRIBUTOR"}",
                      "reactions": { "+1": $i, "heart": ${i % 3}, "rocket": 1 }
                    }
                    """.trimIndent(),
                )
            }
            append(']')
        }

    @Test
    fun `getPullRequestDetail getIssueDetail and updateIssue leave comments empty while timeline supplies metadata`() =
        runBlocking {
            val getIssueTimelineCalls = AtomicInteger(0)
            val updateIssueCalls = AtomicInteger(0)
            val repository = createTimelineDetailRepository(getIssueTimelineCalls, updateIssueCalls)

            // PR detail open + force refresh
            val prOpen = repository.getPullRequestDetailResult("xihale/lithub", 42).getOrThrow()
            assertTrue(prOpen.comments.isEmpty())
            val prRefresh =
                repository
                    .withForceRefresh {
                        repository.getPullRequestDetailResult("xihale/lithub", 42)
                    }.getOrThrow()
            assertTrue(prRefresh.comments.isEmpty())

            // Issue detail open + force refresh
            val issueOpen = repository.getIssueDetail("xihale", "lithub", 99).getOrThrow()
            assertTrue(issueOpen.comments.isEmpty())
            val issueRefresh =
                repository
                    .withForceRefresh {
                        repository.getIssueDetail("xihale", "lithub", 99)
                    }.getOrThrow()
            assertTrue(issueRefresh.comments.isEmpty())

            // Issue metadata edit (PATCH)
            val updatedIssue =
                repository
                    .updateIssue(
                        owner = "xihale",
                        repo = "lithub",
                        number = 99,
                        title = "Updated issue title",
                        body = "Updated body",
                        state = "closed",
                    ).getOrThrow()
            assertEquals("Updated issue title", updatedIssue.title)
            assertEquals("CLOSED", updatedIssue.state)
            assertEquals(1, updateIssueCalls.get())

            // Timeline page 1 supplies comment with role and reactions
            val timelinePage = repository.getIssueTimelinePaged("xihale", "lithub", 99, page = 1).getOrThrow()
            assertEquals(1, getIssueTimelineCalls.get())
            assertEquals(1, timelinePage.items.size)
            assertEquals("Member", timelinePage.items.single().authorRole)
            assertEquals(mapOf("+1" to 2, "heart" to 1), timelinePage.items.single().reactions)
        }

    @Test
    fun `50-comment detail load parses timeline once with empty detail comments`() =
        runBlocking {
            val getIssueTimelineCalls = AtomicInteger(0)
            val json = Json { ignoreUnknownKeys = true }
            val timelineJsonPayload = buildCommentTimelinePayload(count = 50)

            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "getPullRequest" ->
                            GitHubPullRequestDto(
                                id = 801L,
                                number = 50,
                                title = "50-comment PR",
                                body = "Body",
                                state = "open",
                                user = GitHubOwnerDto(login = "alice"),
                                head = GitHubPullRequestBranchDto(ref = "feat/50", sha = "sha-50"),
                                base = GitHubPullRequestBranchDto(ref = "main"),
                            )
                        "getIssueTimeline" -> {
                            getIssueTimelineCalls.incrementAndGet()
                            val elements = json.decodeFromString<List<JsonObject>>(timelineJsonPayload)
                            Response.success(elements)
                        }
                        "getRepo" -> sampleRepoDto(id = 10L, owner = "xihale", name = "lithub")
                        "getCheckRuns" -> GitHubCheckRunsResponseDto(totalCount = 0, checkRuns = emptyList())
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(token = "token-123"),
                    apiService = api,
                )

            val detail = repository.getPullRequestDetailResult("xihale/lithub", 50).getOrThrow()
            val timeline = repository.getIssueTimelinePaged("xihale", "lithub", 50, page = 1).getOrThrow()

            assertEquals(1, getIssueTimelineCalls.get())
            assertTrue(detail.comments.isEmpty())
            assertEquals(50, timeline.items.size)
            assertEquals("Contributor", timeline.items.first().authorRole)
            assertEquals("Owner", timeline.items[1].authorRole)
            assertEquals(mapOf("+1" to 1, "heart" to 1, "rocket" to 1), timeline.items.first().reactions)
        }

    @Test
    fun `getRepoReadme passes ref decodes Base64 and returns null on HTTP 404`() =
        runBlocking {
            val capturedRefs = mutableListOf<String?>()
            val encodedReadme =
                java.util.Base64
                    .getEncoder()
                    .encodeToString("# Release Notes\nHello from feature branch".toByteArray())
            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "getRepoReadme" -> {
                            val ref = args?.get(2) as String?
                            capturedRefs += ref
                            when (ref) {
                                "feature/readme-v2" -> GitHubReadmeDto(content = encodedReadme, encoding = "base64")
                                "no-readme" -> throw HttpException(
                                    Response.error<GitHubReadmeDto>(
                                        404,
                                        """{"message":"Not Found"}""".toResponseBody("application/json".toMediaType()),
                                    ),
                                )
                                "server-error" -> throw HttpException(
                                    Response.error<GitHubReadmeDto>(
                                        500,
                                        """{"message":"Internal Server Error"}""".toResponseBody(
                                            "application/json".toMediaType(),
                                        ),
                                    ),
                                )
                                else -> GitHubReadmeDto(content = "", encoding = "base64")
                            }
                        }
                        else -> error("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val branchResult = repository.getRepoReadme("xihale", "lithub", ref = "feature/readme-v2")
            assertTrue(branchResult.isSuccess)
            assertEquals("# Release Notes\nHello from feature branch", branchResult.getOrNull())

            val missingResult = repository.getRepoReadme("xihale", "lithub", ref = "no-readme")
            assertTrue(missingResult.isSuccess)
            assertNull(missingResult.getOrNull())

            val failureResult = repository.getRepoReadme("xihale", "lithub", ref = "server-error")
            assertTrue(failureResult.isFailure)

            assertEquals(listOf("feature/readme-v2", "no-readme", "server-error"), capturedRefs)
        }

    @Test
    fun `getRepoOverview with includeReadme false skips getRepoReadme and preserves cached default README`() =
        runBlocking {
            val repoDao = InMemoryRepoDao()
            repoDao.upsertAll(
                listOf(
                    RepoEntity(
                        id = "200",
                        owner = "square",
                        name = "okhttp",
                        description = "HTTP client",
                        primaryLanguage = "Kotlin",
                        languageColorHex = 0xFFA97BFF,
                        starsCount = 42,
                        forksCount = 10,
                        openIssuesCount = 3,
                        openPrsCount = 0,
                        defaultBranch = "main",
                        isStarred = false,
                        isPinned = false,
                        isPrivate = false,
                        updatedAtRelative = "1d ago",
                        readmePreview = "# Cached Default README",
                    ),
                ),
            )
            val readmeCalls = AtomicInteger(0)
            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "getRepo" -> sampleRepoDto(id = 200L, owner = "square", name = "okhttp", stars = 99)
                        "getRepoReadme" -> {
                            readmeCalls.incrementAndGet()
                            GitHubReadmeDto(content = "", encoding = "base64")
                        }
                        "getRepoSubscription" -> Response.success(GitHubRepoSubscriptionDto(subscribed = false))
                        "isRepoStarred" -> Response.success(204, Unit)
                        else -> error("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = repoDao,
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val summary =
                repository.withForceRefresh {
                    repository.getRepoOverview("square", "okhttp", includeReadme = false)
                }
            assertNotNull(summary)
            assertEquals(0, readmeCalls.get())
            assertEquals(99, summary!!.starsCount)
            assertEquals("# Cached Default README", summary.readmePreview)
            assertNull(summary.readmeError)

            val persisted = repoDao.getByFullName("square", "okhttp")
            assertNotNull(persisted)
            assertEquals("# Cached Default README", persisted!!.readmePreview)
        }

    @Test
    fun `notification sync callers query only incoming flag projections and never invoke getAllOnce`() =
        runBlocking {
            val state =
                MutableStateFlow(
                    listOf(
                        NotificationEntity(
                            id = "n-1",
                            repoFullName = "octocat/hello-world",
                            title = "Old title 1",
                            subjectType = "Issue",
                            subjectNumber = 1,
                            reason = "MENTION",
                            authorLogin = "octocat",
                            updatedAtRelative = "2026-01-01T00:00:00Z",
                            isUnread = false,
                            isSaved = true,
                            isDone = false,
                            groupSection = "Earlier",
                        ),
                        NotificationEntity(
                            id = "n-2",
                            repoFullName = "octocat/hello-world",
                            title = "Old title 2",
                            subjectType = "PullRequest",
                            subjectNumber = 2,
                            reason = "REVIEW_REQUESTED",
                            authorLogin = "octocat",
                            updatedAtRelative = "2026-01-01T00:00:00Z",
                            isUnread = false,
                            isSaved = false,
                            isDone = true,
                            groupSection = "Earlier",
                        ),
                        NotificationEntity(
                            id = "n-untouched",
                            repoFullName = "octocat/hello-world",
                            title = "Untouched",
                            subjectType = "Issue",
                            subjectNumber = 99,
                            reason = "SUBSCRIBED",
                            authorLogin = "octocat",
                            updatedAtRelative = "2026-01-01T00:00:00Z",
                            isUnread = true,
                            isSaved = true,
                            isDone = true,
                            groupSection = "Earlier",
                        ),
                    ),
                )
            val queriedBatches = mutableListOf<List<String>>()
            val strictNotificationDao =
                object : NotificationDao {
                    override fun observeAll(): Flow<List<NotificationEntity>> = state

                    override fun observeUnreadCount(): Flow<Int> =
                        state.map { list -> list.count { it.isUnread && !it.isDone } }

                    override suspend fun getAllOnce(): List<NotificationEntity> =
                        throw AssertionError("Notification sync must not call NotificationDao.getAllOnce()")

                    override suspend fun getFlagsByIds(ids: List<String>): List<NotificationFlagProjection> {
                        queriedBatches += ids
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

                    override suspend fun unmarkDone(id: String) = Unit

                    override suspend fun toggleSaved(id: String) = Unit

                    override suspend fun markRead(id: String) = Unit

                    override suspend fun markUnread(id: String) = Unit

                    override suspend fun markDoneIds(ids: List<String>) = Unit

                    override suspend fun markReadIds(ids: List<String>) = Unit

                    override suspend fun markUnreadIds(ids: List<String>) = Unit

                    override suspend fun toggleSavedIds(ids: List<String>) = Unit

                    override suspend fun markAllRead() = Unit

                    override suspend fun count(): Int = state.value.size

                    override suspend fun deleteAll() {
                        state.value = emptyList()
                    }
                }

            val repoDto = sampleRepoDto(id = 1L, owner = "octocat", name = "hello-world")
            var currentNotifications: List<GitHubNotificationDto> =
                listOf(
                    GitHubNotificationDto(
                        id = "n-1",
                        unread = true,
                        reason = "mention",
                        updatedAt = "2026-01-02T00:00:00Z",
                        subject =
                            GitHubNotificationSubjectDto(
                                title = "Updated title 1",
                                type = "Issue",
                                url = "https://api.github.com/repos/octocat/hello-world/issues/1",
                            ),
                        repository = repoDto,
                    ),
                    GitHubNotificationDto(
                        id = "n-1",
                        unread = true,
                        reason = "mention",
                        updatedAt = "2026-01-02T00:00:00Z",
                        subject =
                            GitHubNotificationSubjectDto(
                                title = "Updated title 1",
                                type = "Issue",
                                url = "https://api.github.com/repos/octocat/hello-world/issues/1",
                            ),
                        repository = repoDto,
                    ),
                    GitHubNotificationDto(
                        id = "n-3",
                        unread = true,
                        reason = "assign",
                        updatedAt = "2026-01-02T00:00:00Z",
                        subject =
                            GitHubNotificationSubjectDto(
                                title = "New notification 3",
                                type = "Issue",
                                url = "https://api.github.com/repos/octocat/hello-world/issues/3",
                            ),
                        repository = repoDto,
                    ),
                )

            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "getAuthenticatedUser" ->
                            GitHubUserDto(
                                login = "octocat",
                                name = "Octocat",
                                avatarUrl = "https://example.com/octocat.png",
                            )
                        "getUserRepos" -> listOf(repoDto)
                        "getNotifications" -> currentNotifications
                        "searchIssues" -> GitHubSearchIssuesResponseDto(items = emptyList())
                        "getUserEvents" -> emptyList<GitHubEventDto>()
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = strictNotificationDao,
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            // 1. refreshAll deduplicates incoming IDs and preserves isSaved/isDone.
            repository.refreshAll()
            assertEquals(listOf(listOf("n-1", "n-3")), queriedBatches)
            val afterRefresh = state.value.associateBy { it.id }
            assertTrue(afterRefresh.getValue("n-1").isSaved)
            assertFalse(afterRefresh.getValue("n-1").isDone)
            assertFalse(afterRefresh.getValue("n-3").isSaved)
            assertFalse(afterRefresh.getValue("n-3").isDone)
            assertTrue(afterRefresh.getValue("n-untouched").isSaved)

            // 2. syncNotificationsForBackground queries only incoming IDs and preserves isDone.
            queriedBatches.clear()
            currentNotifications =
                listOf(
                    GitHubNotificationDto(
                        id = "n-2",
                        unread = true,
                        reason = "review_requested",
                        updatedAt = "2026-01-03T00:00:00Z",
                        subject =
                            GitHubNotificationSubjectDto(
                                title = "Updated title 2",
                                type = "PullRequest",
                                url = "https://api.github.com/repos/octocat/hello-world/pulls/2",
                            ),
                        repository = repoDto,
                    ),
                )
            val bgItems = repository.syncNotificationsForBackground().getOrThrow()
            assertEquals(listOf(listOf("n-2")), queriedBatches)
            assertEquals(1, bgItems.size)
            assertTrue(bgItems.first().isDone)
            assertFalse(bgItems.first().isSaved)

            // 3. loadMoreNotifications queries only incoming IDs and preserves isSaved.
            queriedBatches.clear()
            currentNotifications =
                listOf(
                    GitHubNotificationDto(
                        id = "n-1",
                        unread = false,
                        reason = "mention",
                        updatedAt = "2026-01-04T00:00:00Z",
                        subject =
                            GitHubNotificationSubjectDto(
                                title = "Paged title 1",
                                type = "Issue",
                                url = "https://api.github.com/repos/octocat/hello-world/issues/1",
                            ),
                        repository = repoDto,
                    ),
                )
            val paged = repository.loadMoreNotifications(page = 2, perPage = 30).getOrThrow()
            assertEquals(listOf(listOf("n-1")), queriedBatches)
            assertEquals(1, paged.items.size)
            assertTrue(paged.items.first().isSaved)
            assertFalse(paged.items.first().isDone)

            // 4. Empty incoming lists skip DB lookups completely across all three callers.
            queriedBatches.clear()
            currentNotifications = emptyList()
            repository.refreshAll()
            assertTrue(repository.syncNotificationsForBackground().getOrThrow().isEmpty())
            val emptyPage = repository.loadMoreNotifications(page = 3, perPage = 30).getOrThrow()
            assertTrue(emptyPage.items.isEmpty())
            assertFalse(emptyPage.hasNextPage)
            assertTrue("Expected no getFlagsByIds calls for empty incoming notifications", queriedBatches.isEmpty())
        }

    @Test
    fun `setPinnedRepoIds and toggleRepoPinned update pins in place without calling RepoDao getAllOnce`() =
        runBlocking {
            val repoReadme = "# Keep intact\n" + "R".repeat(4096)
            val repoState =
                MutableStateFlow(
                    listOf(
                        RepoEntity(
                            id = "r-1",
                            owner = "xihale",
                            name = "lithub",
                            description = "Repo 1",
                            primaryLanguage = "Kotlin",
                            languageColorHex = 0xFFA97BFFL,
                            starsCount = 100,
                            forksCount = 10,
                            openIssuesCount = 2,
                            openPrsCount = 1,
                            defaultBranch = "main",
                            isStarred = true,
                            isPinned = true,
                            isPrivate = false,
                            updatedAtRelative = "1h ago",
                            readmePreview = repoReadme,
                        ),
                        RepoEntity(
                            id = "r-2",
                            owner = "xihale",
                            name = "core",
                            description = "Repo 2",
                            primaryLanguage = "Kotlin",
                            languageColorHex = 0xFFA97BFFL,
                            starsCount = 50,
                            forksCount = 5,
                            openIssuesCount = 1,
                            openPrsCount = 0,
                            defaultBranch = "main",
                            isStarred = false,
                            isPinned = false,
                            isPrivate = false,
                            updatedAtRelative = "2h ago",
                            readmePreview = repoReadme,
                        ),
                    ),
                )
            var clearCalls = 0
            val unpinCalls = mutableListOf<List<String>>()
            val pinCalls = mutableListOf<List<String>>()
            val strictRepoDao =
                object : RepoDao {
                    override fun observeAll(): Flow<List<RepoEntity>> = repoState

                    override fun observeAllSummaries(): Flow<List<RepoSummaryProjection>> =
                        repoState.map { list -> list.map { it.toSummaryProjection() } }

                    override fun observeCount(): Flow<Int> = repoState.map { it.size }

                    override fun observeTopSummaries(limit: Int): Flow<List<RepoSummaryProjection>> =
                        repoState.map { list -> list.take(limit).map { it.toSummaryProjection() } }

                    override fun observeByFullName(
                        owner: String,
                        name: String,
                    ): Flow<RepoEntity?> =
                        repoState.map { list -> list.firstOrNull { it.owner == owner && it.name == name } }

                    override suspend fun getAllOnce(): List<RepoEntity> =
                        throw AssertionError("Pin updates must not call RepoDao.getAllOnce()")

                    override suspend fun getByFullName(
                        owner: String,
                        name: String,
                    ): RepoEntity? = repoState.value.firstOrNull { it.owner == owner && it.name == name }

                    override suspend fun upsertAll(repos: List<RepoEntity>) =
                        throw AssertionError("Pin updates must not call RepoDao.upsertAll()")

                    override suspend fun toggleStar(repoId: String) = Unit

                    override suspend fun clearAllPinned() {
                        clearCalls += 1
                        repoState.value = repoState.value.map { if (it.isPinned) it.copy(isPinned = false) else it }
                    }

                    override suspend fun unpinNotIn(pinnedIds: List<String>) {
                        unpinCalls += pinnedIds
                        val pinnedSet = pinnedIds.toSet()
                        repoState.value =
                            repoState.value.map {
                                if (it.isPinned && it.id !in pinnedSet) it.copy(isPinned = false) else it
                            }
                    }

                    override suspend fun pinIds(pinnedIds: List<String>) {
                        pinCalls += pinnedIds
                        val pinnedSet = pinnedIds.toSet()
                        repoState.value =
                            repoState.value.map {
                                if (!it.isPinned && it.id in pinnedSet) it.copy(isPinned = true) else it
                            }
                    }

                    override suspend fun count(): Int = repoState.value.size

                    override suspend fun deleteAll() {
                        repoState.value = emptyList()
                    }
                }

            val prefs = FakeUserPreferencesStore()
            prefs.setPinnedRepoIds(listOf("r-1"))
            val repository =
                DefaultLitHubRepository(
                    repoDao = strictRepoDao,
                    notificationDao = InMemoryNotificationDao(),
                    preferences = prefs,
                    apiService =
                        fakeApi { methodName, _ ->
                            throw UnsupportedOperationException("Unexpected API call: $methodName")
                        },
                )

            // Update pins to ["r-2"] with whitespace/duplicates normalized.
            repository.setPinnedRepoIds(listOf(" r-2 ", "r-2", ""))
            assertEquals(0, clearCalls)
            assertEquals(listOf(listOf("r-2")), unpinCalls)
            assertEquals(listOf(listOf("r-2")), pinCalls)
            assertEquals(mapOf("r-1" to false, "r-2" to true), repoState.value.associate { it.id to it.isPinned })
            assertTrue(repoState.value.all { it.readmePreview == repoReadme })

            // Toggle r-1 on via toggleRepoPinned.
            assertTrue(repository.toggleRepoPinned("xihale", "lithub"))
            assertEquals(mapOf("r-1" to true, "r-2" to true), repoState.value.associate { it.id to it.isPinned })

            // Empty list clears all pinned rows via clearAllPinned without calling unpinNotIn/pinIds.
            unpinCalls.clear()
            pinCalls.clear()
            repository.setPinnedRepoIds(emptyList())
            assertEquals(1, clearCalls)
            assertTrue(unpinCalls.isEmpty())
            assertTrue(pinCalls.isEmpty())
            assertEquals(mapOf("r-1" to false, "r-2" to false), repoState.value.associate { it.id to it.isPinned })

            // Large list (>500 IDs) uses clearAllPinned + 500-item chunked pinIds.
            val largePinList = (1..650).map { "bulk-$it" } + "r-1"
            repository.setPinnedRepoIds(largePinList)
            assertEquals(2, clearCalls)
            assertTrue(unpinCalls.isEmpty())
            assertEquals(listOf(500, 151), pinCalls.map { it.size })
            assertEquals(mapOf("r-1" to true, "r-2" to false), repoState.value.associate { it.id to it.isPinned })
        }

    @Test
    fun `getRepoMetadataSummary calls only getRepo and preserves cached Room readmePreview`() =
        runBlocking {
            val repoDao = InMemoryRepoDao()
            repoDao.upsertAll(
                listOf(
                    RepoEntity(
                        id = "200",
                        owner = "square",
                        name = "okhttp",
                        description = "HTTP client",
                        primaryLanguage = "Kotlin",
                        languageColorHex = 0xFFA97BFF,
                        starsCount = 42,
                        forksCount = 10,
                        openIssuesCount = 3,
                        openPrsCount = 0,
                        defaultBranch = "main",
                        isStarred = true,
                        isPinned = true,
                        isPrivate = false,
                        updatedAtRelative = "1d ago",
                        readmePreview = "# Cached Default README",
                    ),
                ),
            )
            val callCounts = mutableMapOf<String, Int>()
            val api =
                fakeApi { methodName, _ ->
                    callCounts[methodName] = (callCounts[methodName] ?: 0) + 1
                    when (methodName) {
                        "getRepo" -> sampleRepoDto(id = 200L, owner = "square", name = "okhttp", stars = 123)
                        else -> error("Unexpected API call: $methodName")
                    }
                }
            val repository =
                DefaultLitHubRepository(
                    repoDao = repoDao,
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(token = "token-123"),
                    apiService = api,
                )

            val summary = repository.getRepoMetadataSummary("square", "okhttp")
            assertNotNull(summary)
            assertEquals(1, callCounts["getRepo"])
            assertEquals(0, callCounts["getRepoReadme"] ?: 0)
            assertEquals(0, callCounts["getRepoSubscription"] ?: 0)
            assertEquals(0, callCounts["isRepoStarred"] ?: 0)
            assertEquals(123, summary!!.starsCount)
            assertTrue(summary.isPinned)
            assertTrue(summary.isStarred)
            assertEquals("# Cached Default README", summary.readmePreview)

            val persisted = repoDao.getByFullName("square", "okhttp")
            assertNotNull(persisted)
            assertEquals(123, persisted!!.starsCount)
            assertTrue(persisted.isPinned)
            assertTrue(persisted.isStarred)
            assertEquals("# Cached Default README", persisted.readmePreview)
        }

    @Test
    fun `getRepoOverview includeReadme true upgrades non-hydrated cache with README call only`() =
        runBlocking {
            val repoDao = InMemoryRepoDao()
            val callCounts = mutableMapOf<String, Int>()
            val encodedReadme =
                java.util.Base64
                    .getEncoder()
                    .encodeToString("# Hydrated README".toByteArray())
            val api =
                fakeApi { methodName, _ ->
                    callCounts[methodName] = (callCounts[methodName] ?: 0) + 1
                    when (methodName) {
                        "getRepo" -> sampleRepoDto(id = 201L, owner = "square", name = "retrofit", stars = 500)
                        "getRepoReadme" -> GitHubReadmeDto(content = encodedReadme, encoding = "base64")
                        "getRepoSubscription" -> Response.success(GitHubRepoSubscriptionDto(subscribed = true))
                        "isRepoStarred" -> Response.success(204, Unit)
                        else -> error("Unexpected API call: $methodName")
                    }
                }
            val repository =
                DefaultLitHubRepository(
                    repoDao = repoDao,
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(token = "token-123"),
                    apiService = api,
                )

            val nonHydrated = repository.getRepoOverview("square", "retrofit", includeReadme = false)
            assertNotNull(nonHydrated)
            assertEquals("", nonHydrated!!.readmePreview)
            assertEquals(1, callCounts["getRepo"])
            assertEquals(0, callCounts["getRepoReadme"] ?: 0)
            assertEquals(1, callCounts["getRepoSubscription"])
            assertEquals(1, callCounts["isRepoStarred"])

            val hydrated = repository.getRepoOverview("square", "retrofit", includeReadme = true)
            assertNotNull(hydrated)
            assertEquals("# Hydrated README", hydrated!!.readmePreview)
            assertTrue(hydrated.isStarred)
            assertEquals(RepoWatchState.WATCHING, hydrated.watchState)
            assertEquals(1, callCounts["getRepo"])
            assertEquals(1, callCounts["getRepoReadme"])
            assertEquals(1, callCounts["getRepoSubscription"])
            assertEquals(1, callCounts["isRepoStarred"])
            assertEquals("# Hydrated README", repoDao.getByFullName("square", "retrofit")?.readmePreview)

            val cachedAgain = repository.getRepoOverview("square", "retrofit", includeReadme = true)
            assertEquals("# Hydrated README", cachedAgain?.readmePreview)
            assertEquals(1, callCounts["getRepoReadme"])
        }

    @Test
    fun `call counts drop from 4 to 1 for widget metadata fetch and 0 README calls for subpage fetch`() =
        runBlocking {
            val encodedReadme =
                java.util.Base64
                    .getEncoder()
                    .encodeToString("# Full README".toByteArray())
            val calls = mutableListOf<String>()
            val api =
                fakeApi { methodName, _ ->
                    calls += methodName
                    when (methodName) {
                        "getRepo" -> sampleRepoDto(id = 202L, owner = "xihale", name = "lithub", stars = 88)
                        "getRepoReadme" -> GitHubReadmeDto(content = encodedReadme, encoding = "base64")
                        "getRepoSubscription" -> Response.success(GitHubRepoSubscriptionDto(subscribed = false))
                        "isRepoStarred" -> Response.success(204, Unit)
                        else -> error("Unexpected API call: $methodName")
                    }
                }
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(token = "token-123"),
                    apiService = api,
                )

            repository.getRepoOverview("xihale", "lithub")
            assertEquals(4, calls.size)
            assertEquals(1, calls.count { it == "getRepoReadme" })

            calls.clear()
            repository.withForceRefresh {
                repository.getRepoMetadataSummary("xihale", "lithub")
            }
            assertEquals(listOf("getRepo"), calls)

            calls.clear()
            repository.withForceRefresh {
                repository.getRepoOverview("xihale", "lithub", includeReadme = false)
            }
            assertEquals(3, calls.size)
            assertEquals(0, calls.count { it == "getRepoReadme" })
        }

    private fun sampleNotificationDto(
        id: String,
        title: String,
        reason: String = "mention",
    ): GitHubNotificationDto =
        GitHubNotificationDto(
            id = id,
            unread = true,
            reason = reason,
            updatedAt = "2026-01-02T00:00:00Z",
            subject =
                GitHubNotificationSubjectDto(
                    title = title,
                    type = "Issue",
                    url = "https://api.github.com/repos/octocat/hello-world/issues/1",
                ),
            repository = sampleRepoDto(id = 1L, owner = "octocat", name = "hello-world"),
        )

    private fun failingHomeCacheDao(): HomeCacheDao =
        Proxy.newProxyInstance(
            HomeCacheDao::class.java.classLoader,
            arrayOf(HomeCacheDao::class.java),
        ) { _, method, _ ->
            throw AssertionError("Unexpected HomeCacheDao.${method.name} call")
        } as HomeCacheDao

    private fun sampleCachedNotificationEntity(
        id: String = "notif-1",
        isSaved: Boolean = true,
        isDone: Boolean = true,
    ): NotificationEntity =
        NotificationEntity(
            id = id,
            repoFullName = "octocat/hello-world",
            title = "Old title",
            subjectType = "Issue",
            subjectNumber = 1,
            reason = "MENTION",
            authorLogin = "octocat",
            updatedAtRelative = "1h ago",
            isUnread = false,
            isSaved = isSaved,
            isDone = isDone,
            groupSection = "Today",
        )

    @Test
    fun `refreshNotifications fetches only notifications, skips repo and home writes, and preserves local flags`() =
        runBlocking {
            val repoDao = InMemoryRepoDao()
            val notificationDao = InMemoryNotificationDao()
            val cacheController = HttpCacheController()
            notificationDao.upsertAll(listOf(sampleCachedNotificationEntity()))

            val apiCalls = Collections.synchronizedList(mutableListOf<String>())
            var capturedArgs: Triple<Boolean, Int, Int>? = null
            var forceRefreshObserved = false
            val api =
                fakeApi { methodName, args ->
                    apiCalls += methodName
                    when (methodName) {
                        "getUserRepos" -> listOf(sampleRepoDto(id = 1L, owner = "octocat", name = "hello-world"))
                        "getNotifications" -> {
                            capturedArgs = Triple(args?.get(0) as Boolean, args[1] as Int, args[2] as Int)
                            forceRefreshObserved = cacheController.isForceRefreshActive
                            listOf(
                                sampleNotificationDto(id = "notif-1", title = "Updated title"),
                                sampleNotificationDto(
                                    id = "notif-2",
                                    title = "Fresh item",
                                    reason = "review_requested",
                                ),
                            )
                        }
                        "searchIssues" -> GitHubSearchIssuesResponseDto(items = emptyList())
                        "getUserEvents" -> emptyList<GitHubEventDto>()
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val baselineRepo =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                    httpCacheController = cacheController,
                )
            assertTrue(baselineRepo.refreshAll().isSuccess)
            assertEquals(setOf("getUserRepos", "getNotifications", "searchIssues", "getUserEvents"), apiCalls.toSet())
            assertEquals(4, apiCalls.size)

            apiCalls.clear()
            capturedArgs = null
            forceRefreshObserved = false
            val repository =
                DefaultLitHubRepository(
                    repoDao = repoDao,
                    notificationDao = notificationDao,
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                    homeCacheDao = failingHomeCacheDao(),
                    httpCacheController = cacheController,
                )
            assertTrue(repository.refreshNotifications(force = true).isSuccess)
            assertEquals(listOf("getNotifications"), apiCalls)
            assertEquals(Triple(true, 50, 1), capturedArgs)
            assertTrue(forceRefreshObserved)
            assertEquals(0, repoDao.writeCount)

            val stored = notificationDao.observeAll().first().associateBy { it.id }
            assertEquals("Updated title", stored["notif-1"]?.title)
            assertTrue(stored["notif-1"]?.isSaved == true && stored["notif-1"]?.isDone == true)
            assertFalse(stored["notif-2"]?.isSaved ?: true)
            assertFalse(stored["notif-2"]?.isDone ?: true)
        }

    @Test
    fun `refreshNotifications coalesces concurrent calls and clears local data when signed out`() =
        runBlocking {
            val repoDao = InMemoryRepoDao()
            val notificationDao = InMemoryNotificationDao()
            val gate = CompletableDeferred<Unit>()
            val started = CompletableDeferred<Unit>()
            val notifCallCount = AtomicInteger(0)

            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "getNotifications" -> {
                            notifCallCount.incrementAndGet()
                            started.complete(Unit)
                            runBlocking { gate.await() }
                            listOf(sampleNotificationDto(id = "notif-1", title = "Coalesced"))
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val prefs = FakeUserPreferencesStore()
            val repository =
                DefaultLitHubRepository(
                    repoDao = repoDao,
                    notificationDao = notificationDao,
                    preferences = prefs,
                    apiService = api,
                )

            val first = async(Dispatchers.Default) { repository.refreshNotifications(force = true) }
            started.await()
            val second = async(Dispatchers.Default) { repository.refreshNotifications(force = true) }
            delay(50)
            gate.complete(Unit)

            assertTrue(first.await().isSuccess)
            assertTrue(second.await().isSuccess)
            assertEquals(1, notifCallCount.get())
            assertEquals(1, notificationDao.observeAll().first().size)

            prefs.token = null
            assertTrue(repository.refreshNotifications(force = true).isSuccess)
            assertEquals(1, notifCallCount.get())
            assertTrue(notificationDao.observeAll().first().isEmpty())
        }

    @Test
    fun `getRepoReleaseByTag encodes segments while preserving slashes and maps release`() =
        runBlocking {
            val requestedTags = Collections.synchronizedList(mutableListOf<String>())
            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "getReleaseByTag" -> {
                            val tagArg = args?.get(2) as String
                            requestedTags.add(tagArg)
                            GitHubReleaseDto(
                                id = 42L,
                                tagName = "releases/v1.2.3+build 1#rc",
                                name = "Release 1.2.3",
                                body = "Notes",
                                author = GitHubOwnerDto(login = "xihale"),
                                publishedAt = "2026-01-15T10:00:00Z",
                                htmlUrl = "https://github.com/xihale/lithub/releases/tag/releases/v1.2.3",
                            )
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val plainResult = repository.getRepoReleaseByTag("xihale", "lithub", "v1.2.3")
            val slashResult = repository.getRepoReleaseByTag("xihale", "lithub", "releases/v1.2.3")
            val specialResult =
                repository.getRepoReleaseByTag("xihale", "lithub", "releases/v1.2.3+build 1#rc")
            val blankResult = repository.getRepoReleaseByTag("xihale", "lithub", "   ")

            assertTrue(plainResult.isSuccess)
            assertTrue(slashResult.isSuccess)
            assertTrue(specialResult.isSuccess)
            assertEquals("42", specialResult.getOrThrow().id)
            assertEquals("Release 1.2.3", specialResult.getOrThrow().name)
            assertEquals(
                listOf("v1.2.3", "releases/v1.2.3", "releases/v1.2.3%2Bbuild%201%23rc"),
                requestedTags,
            )
            assertTrue(blankResult.isFailure)
        }

    @Test
    fun `getRepoReleaseByTag returns failure on 404`() =
        runBlocking {
            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "getReleaseByTag" -> {
                            throw HttpException(
                                Response.error<GitHubReleaseDto>(
                                    404,
                                    """{"message":"Not Found"}""".toResponseBody("application/json".toMediaType()),
                                ),
                            )
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }

            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = FakeUserPreferencesStore(),
                    apiService = api,
                )

            val result = repository.getRepoReleaseByTag("xihale", "lithub", "missing-tag")
            assertTrue(result.isFailure)
            val error = result.exceptionOrNull()
            assertTrue(error is HttpException && error.code() == 404)
        }

    @Test
    fun getUserProfile_parsesGraphQlUserStatusWithShortcodeFallback() =
        runBlocking {
            val api =
                fakeApi { methodName, args ->
                    when (methodName) {
                        "getUser" ->
                            GitHubUserDto(
                                login = "teammate",
                                name = "Alex Rivera",
                                avatarUrl = "https://example.com/alex.png",
                                bio = "Building LitHub",
                            )
                        "checkFollowingUser" -> Response.success<Unit>(204, Unit)
                        "executeGraphQl" -> {
                            val req = args!![0] as GraphQlRequestDto
                            assertTrue(req.query.contains("status"))
                            buildJsonObject {
                                putJsonObject("data") {
                                    putJsonObject("user") {
                                        putJsonObject("status") {
                                            put("emoji", ":computer:")
                                            put("emojiHTML", "<g-emoji alias=\"computer\">💻</g-emoji>")
                                            put("message", "Deep focus on v2.4")
                                            put("indicatesLimitedAvailability", true)
                                            put("expiresAt", "2026-12-29T18:00:00Z")
                                            putJsonObject("organization") {
                                                put("login", "lithub-labs")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }
            val prefs =
                FakeUserPreferencesStore(
                    token = "gho_test",
                    initialUser = GitHubUser(login = "me", name = "Me", avatarUrl = ""),
                )
            val repository =
                DefaultLitHubRepository(InMemoryRepoDao(), InMemoryNotificationDao(), prefs, api)

            val detail = repository.getUserProfile("teammate").getOrThrow()
            assertEquals("Alex Rivera", detail.name)
            assertTrue(detail.isFollowing)
            val status = requireNotNull(detail.status)
            assertEquals("💻", status.emoji)
            assertEquals("Deep focus on v2.4", status.message)
            assertTrue(status.indicatesLimitedAvailability)
            assertEquals("2026-12-29T18:00:00Z", status.expiresAt)
            assertEquals("lithub-labs", status.organizationLogin)
        }

    @Test
    fun getUserProfile_degradesSilentlyWhenSignedOutOrGraphQlFails() =
        runBlocking {
            val graphQlCalls = AtomicInteger(0)
            val api =
                fakeApi { methodName, _ ->
                    when (methodName) {
                        "getUser" ->
                            GitHubUserDto(
                                login = "octocat",
                                name = "Octocat",
                                avatarUrl = "https://example.com/octo.png",
                            )
                        "checkFollowingUser" -> Response.error<Unit>(404, "".toResponseBody(null))
                        "executeGraphQl" -> {
                            graphQlCalls.incrementAndGet()
                            throw IOException("GraphQL offline")
                        }
                        else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
                    }
                }
            val prefs = FakeUserPreferencesStore(token = null, initialUser = null)
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = prefs,
                    apiService = api,
                )

            // Signed out: GraphQL should not even be called
            val signedOutResult = repository.getUserProfile("octocat")
            assertTrue(signedOutResult.isSuccess)
            assertNull(signedOutResult.getOrThrow().status)
            assertEquals(0, graphQlCalls.get())

            // Signed in, GraphQL throws: REST profile still succeeds with status = null
            prefs.token = "gho_test"
            val signedInRepo =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = prefs,
                    apiService = api,
                )
            val fallbackResult = signedInRepo.getUserProfile("octocat")
            assertTrue(fallbackResult.isSuccess)
            assertNull(fallbackResult.getOrThrow().status)
            assertEquals(1, graphQlCalls.get())
        }

    @Test
    fun changeUserStatus_setsAndClearsStatusAndRefreshesCachedProfile() =
        runBlocking {
            val capturedInputs = mutableListOf<JsonObject>()
            val api = createStatusMutationFakeApi(capturedInputs)
            val prefs =
                FakeUserPreferencesStore(
                    token = "gho_test",
                    initialUser = GitHubUser(login = "arivera", name = "Alex Rivera", avatarUrl = ""),
                )
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = prefs,
                    apiService = api,
                )

            assertNull(repository.getUserProfile("arivera").getOrThrow().status)

            val setRes =
                repository.changeUserStatus(
                    emoji = "🎯",
                    message = "Shipping v2.4",
                    limitedAvailability = true,
                    expiresAt = "2026-12-29T20:00:00Z",
                )
            assertTrue(setRes.isSuccess)
            assertEquals(
                UserStatus(emoji = "🎯", message = "Shipping v2.4", indicatesLimitedAvailability = true),
                setRes.getOrThrow(),
            )
            assertEquals(
                "Shipping v2.4",
                repository
                    .getUserProfile("arivera")
                    .getOrThrow()
                    .status
                    ?.message,
            )

            val clearRes = repository.changeUserStatus(emoji = "", message = "", limitedAvailability = false)
            assertTrue(clearRes.isSuccess)
            assertNull(clearRes.getOrThrow())
            assertNull(repository.getUserProfile("arivera").getOrThrow().status)
            assertEquals(2, capturedInputs.size)
        }

    private fun createStatusMutationFakeApi(capturedInputs: MutableList<JsonObject>): GitHubApiService =
        fakeApi { methodName, args ->
            when (methodName) {
                "getAuthenticatedUser" ->
                    GitHubUserDto(login = "arivera", name = "Alex Rivera", avatarUrl = "")
                "executeGraphQl" -> {
                    val req = args!![0] as GraphQlRequestDto
                    if (req.query.contains("changeUserStatus")) {
                        val input = req.variables!!["input"] as JsonObject
                        capturedInputs += input
                        buildChangeUserStatusResponse(input)
                    } else {
                        buildJsonObject {
                            putJsonObject("data") {
                                putJsonObject("user") { put("status", JsonNull) }
                            }
                        }
                    }
                }
                else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
            }
        }

    private fun buildChangeUserStatusResponse(input: JsonObject): JsonObject {
        val msg = input["message"]?.jsonPrimitive?.content.orEmpty()
        val emoji = input["emoji"]?.jsonPrimitive?.content.orEmpty()
        val busy = input["limitedAvailability"]?.jsonPrimitive?.content == "true"
        return buildJsonObject {
            putJsonObject("data") {
                putJsonObject("changeUserStatus") {
                    if (msg.isEmpty() && emoji.isEmpty() && !busy) {
                        put("status", JsonNull)
                    } else {
                        putJsonObject("status") {
                            put("emoji", emoji)
                            put("message", msg)
                            put("indicatesLimitedAvailability", busy)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun updateAuthenticatedUserProfile_serializesOnlyModifiedFieldsAndRefreshesCaches() =
        runBlocking {
            val capturedRequests = mutableListOf<UpdateAuthenticatedUserRequest>()
            val prefs =
                FakeUserPreferencesStore(
                    token = "gho_test",
                    initialUser = GitHubUser(login = "arivera", name = "Alex Rivera", avatarUrl = ""),
                )
            val repository =
                DefaultLitHubRepository(
                    repoDao = InMemoryRepoDao(),
                    notificationDao = InMemoryNotificationDao(),
                    preferences = prefs,
                    apiService = createProfilePatchFakeApi(capturedRequests),
                )

            assertEquals(
                "Deep focus",
                repository
                    .getUserProfile("arivera")
                    .getOrThrow()
                    .status
                    ?.message,
            )

            val tooLongResult =
                repository.updateAuthenticatedUserProfile(UpdateUserProfileRequest(bio = "a".repeat(161)))
            assertTrue(tooLongResult.isFailure)
            assertTrue(capturedRequests.isEmpty())

            val patchResult =
                repository.updateAuthenticatedUserProfile(
                    UpdateUserProfileRequest(
                        bio = "Building calm mobile tools",
                        company = "",
                        twitterUsername = "arivera_dev",
                    ),
                )
            assertTrue(patchResult.isSuccess)
            val updated = patchResult.getOrThrow()
            assertEquals("Building calm mobile tools", updated.bio)
            assertEquals("", updated.company)
            assertEquals("arivera_dev", updated.twitterUsername)
            assertEquals("Deep focus", updated.status?.message)
            assertEquals("Building calm mobile tools", prefs.cachedUserFlow.first()?.bio)

            val json =
                Json {
                    ignoreUnknownKeys = true
                    coerceInputValues = true
                    isLenient = true
                }
            val serialized = json.encodeToString(UpdateAuthenticatedUserRequest.serializer(), capturedRequests.single())
            assertTrue(serialized.contains("\"bio\":\"Building calm mobile tools\""))
            assertTrue(serialized.contains("\"company\":\"\""))
            assertTrue(serialized.contains("\"twitter_username\":\"arivera_dev\""))
            assertFalse(serialized.contains("\"name\""))
            assertFalse(serialized.contains("\"location\""))
            assertFalse(serialized.contains("\"blog\""))
        }

    private fun createProfilePatchFakeApi(
        capturedRequests: MutableList<UpdateAuthenticatedUserRequest>,
    ): GitHubApiService =
        fakeApi { methodName, args ->
            when (methodName) {
                "getAuthenticatedUser" ->
                    GitHubUserDto(login = "arivera", name = "Alex Rivera", bio = "Old bio", company = "Old Co")
                "executeGraphQl" ->
                    buildJsonObject {
                        putJsonObject("data") {
                            putJsonObject("user") {
                                putJsonObject("status") {
                                    put("emoji", "💻")
                                    put("message", "Deep focus")
                                    put("indicatesLimitedAvailability", true)
                                }
                            }
                        }
                    }
                "updateAuthenticatedUser" -> {
                    val req = args!![0] as UpdateAuthenticatedUserRequest
                    capturedRequests += req
                    GitHubUserDto(
                        login = "arivera",
                        name = "Alex Rivera",
                        bio = req.bio ?: "Old bio",
                        company = req.company ?: "Old Co",
                        location = req.location ?: "",
                        blog = req.blog ?: "",
                        twitterUsername = req.twitterUsername ?: "",
                    )
                }
                else -> throw UnsupportedOperationException("Unexpected API call: $methodName")
            }
        }
}

internal fun RepoEntity.toSummaryProjection(): RepoSummaryProjection =
    RepoSummaryProjection(
        id = id,
        owner = owner,
        name = name,
        description = description,
        primaryLanguage = primaryLanguage,
        languageColorHex = languageColorHex,
        starsCount = starsCount,
        forksCount = forksCount,
        openIssuesCount = openIssuesCount,
        openPrsCount = openPrsCount,
        defaultBranch = defaultBranch,
        isStarred = isStarred,
        isPinned = isPinned,
        isPrivate = isPrivate,
        updatedAtRelative = updatedAtRelative,
    )

private fun ActivePrEntity.toSummaryProjection(): ActivePrSummaryProjection =
    ActivePrSummaryProjection(
        id = id,
        repoFullName = repoFullName,
        number = number,
        title = title,
        authorLogin = authorLogin,
        authorAvatarUrl = authorAvatarUrl,
        state = state,
        sourceBranch = sourceBranch,
        targetBranch = targetBranch,
        createdAtRelative = createdAtRelative,
        additions = additions,
        deletions = deletions,
        changedFilesCount = changedFilesCount,
        checksPassed = checksPassed,
        checksTotal = checksTotal,
        checksStatus = checksStatus,
        labelsJoined = labelsJoined,
        isDraft = isDraft,
        orderIndex = orderIndex,
    )
