package com.lithub.android.core.data

import com.lithub.android.core.database.NotificationDao
import com.lithub.android.core.database.NotificationEntity
import com.lithub.android.core.database.PendingPkceSession
import com.lithub.android.core.database.RepoDao
import com.lithub.android.core.database.RepoEntity
import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubCheckRunsResponseDto
import com.lithub.android.core.network.GitHubEventDto
import com.lithub.android.core.network.GitHubIssueCommentDto
import com.lithub.android.core.network.GitHubNotificationDto
import com.lithub.android.core.network.GitHubNotificationSubjectDto
import com.lithub.android.core.network.GitHubOwnerDto
import com.lithub.android.core.network.GitHubPullRequestBranchDto
import com.lithub.android.core.network.GitHubPullRequestDto
import com.lithub.android.core.network.GitHubPullRequestFileDto
import com.lithub.android.core.network.GitHubReadmeDto
import com.lithub.android.core.network.GitHubRepoDto
import com.lithub.android.core.network.GitHubRepoSubscriptionDto
import com.lithub.android.core.network.GitHubSearchIssuesResponseDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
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
        private var pendingPkce: PendingPkceSession? = null

        override val oauthClientIdFlow: Flow<String?> = clientIdState
        override val cachedUserFlow: Flow<GitHubUser?> = cachedUserState
        override val themeMode: Flow<ThemeMode> = themeState
        override fun observeCodeTheme(): Flow<CodeTheme> = codeThemeState
        override suspend fun setThemeMode(mode: ThemeMode) { themeState.value = mode }
        override suspend fun setCodeTheme(theme: CodeTheme) { codeThemeState.value = theme }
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
    ): GitHubRepoDto = GitHubRepoDto(
        id = id,
        name = name,
        fullName = "$owner/$name",
        owner = GitHubOwnerDto(login = owner),
        description = "HTTP client",
        language = "Kotlin",
        stargazersCount = stars,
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
        val unstarredSummary = repository.getRepoOverview("square", "okhttp")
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
}
