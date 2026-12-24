package com.lithub.android.core.data

import com.lithub.android.core.database.NotificationDao
import com.lithub.android.core.database.NotificationEntity
import com.lithub.android.core.database.OfflinePendingActionDao
import com.lithub.android.core.database.OfflinePendingActionEntity
import com.lithub.android.core.database.OfflinePendingActionStatusUpdate
import com.lithub.android.core.database.PendingPkceSession
import com.lithub.android.core.database.RepoDao
import com.lithub.android.core.database.RepoEntity
import com.lithub.android.core.database.RepoSummaryProjection
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.OfflinePendingAction
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubCreateCommentRequestDto
import com.lithub.android.core.network.GitHubIssueCommentDto
import com.lithub.android.core.network.GitHubOwnerDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger
import kotlin.system.measureTimeMillis

class OfflinePendingActionReplayTest {

    private class RecordingOfflinePendingActionDao : OfflinePendingActionDao {
        private var nextId = 1L
        val items = MutableStateFlow<List<OfflinePendingActionEntity>>(emptyList())

        var getByStatusCalls = 0
        var getByAccountLoginsCalls = 0
        var lastQueriedAccountLogins: List<String> = emptyList()
        var singleRowDeleteCalls = 0
        var singleRowUpdateCalls = 0
        var reconcileCalls = 0
        var batchDeleteCalls = 0
        var batchUpdateCalls = 0

        override fun observeAll(): Flow<List<OfflinePendingActionEntity>> = items

        override fun observeCount(): Flow<Int> = items.map { it.size }

        override suspend fun getByStatus(status: String): List<OfflinePendingActionEntity> {
            getByStatusCalls++
            return items.value
                .filter { it.status == status }
                .sortedWith(compareBy<OfflinePendingActionEntity>({ it.createdAtMs }, { it.id }))
        }

        override suspend fun getByAccountLoginsAndStatus(
            accountLogins: List<String>,
            status: String,
        ): List<OfflinePendingActionEntity> {
            getByAccountLoginsCalls++
            lastQueriedAccountLogins = accountLogins
            val allowed = accountLogins.toSet()
            return items.value
                .filter { it.status == status && it.accountLogin in allowed }
                .sortedWith(compareBy<OfflinePendingActionEntity>({ it.createdAtMs }, { it.id }))
        }

        override suspend fun insert(entity: OfflinePendingActionEntity): Long {
            val id = if (entity.id == 0L) nextId++ else entity.id
            items.value = items.value + entity.copy(id = id)
            return id
        }

        override suspend fun updateStatus(id: Long, status: String, retryCount: Int) {
            singleRowUpdateCalls++
            items.value = items.value.map {
                if (it.id == id) it.copy(status = status, retryCount = retryCount) else it
            }
        }

        override suspend fun updateStatusByIds(ids: List<Long>, status: String, retryCount: Int) {
            batchUpdateCalls++
            val idSet = ids.toSet()
            items.value = items.value.map {
                if (it.id in idSet) it.copy(status = status, retryCount = retryCount) else it
            }
        }

        override suspend fun deleteById(id: Long) {
            singleRowDeleteCalls++
            items.value = items.value.filterNot { it.id == id }
        }

        override suspend fun deleteByIds(ids: List<Long>) {
            batchDeleteCalls++
            val idSet = ids.toSet()
            items.value = items.value.filterNot { it.id in idSet }
        }

        override suspend fun reconcileReplayResults(
            deleteIds: List<Long>,
            statusUpdates: List<OfflinePendingActionStatusUpdate>,
        ) {
            reconcileCalls++
            super.reconcileReplayResults(deleteIds, statusUpdates)
        }

        override suspend fun deleteAll() {
            items.value = emptyList()
        }
    }

    private class StubRepoDao : RepoDao {
        private val state = MutableStateFlow<List<RepoEntity>>(emptyList())
        override fun observeAll(): Flow<List<RepoEntity>> = state
        override fun observeAllSummaries(): Flow<List<RepoSummaryProjection>> =
            state.map { list -> list.map { it.toSummaryProjection() } }
        override fun observeCount(): Flow<Int> = state.map { it.size }
        override fun observeTopSummaries(limit: Int): Flow<List<RepoSummaryProjection>> =
            state.map { list ->
                list.sortedWith(compareByDescending<RepoEntity> { it.isPinned }.thenByDescending { it.starsCount })
                    .take(limit)
                    .map { it.toSummaryProjection() }
            }
        override fun observePinned(): Flow<List<RepoEntity>> = state
        override fun observeByFullName(owner: String, name: String): Flow<RepoEntity?> = MutableStateFlow(null)
        override suspend fun getAllOnce(): List<RepoEntity> = state.value
        override suspend fun getByFullName(owner: String, name: String): RepoEntity? = null
        override suspend fun upsertAll(repos: List<RepoEntity>) { state.value = repos }
        override suspend fun toggleStar(repoId: String) = Unit
        override suspend fun count(): Int = state.value.size
        override suspend fun deleteAll() { state.value = emptyList() }
    }

    private class StubNotificationDao : NotificationDao {
        private val state = MutableStateFlow<List<NotificationEntity>>(emptyList())
        override fun observeAll(): Flow<List<NotificationEntity>> = state
        override fun observeUnreadCount(): Flow<Int> = state.map { list -> list.count { !it.isDone && it.isUnread } }
        override suspend fun getAllOnce(): List<NotificationEntity> = state.value
        override suspend fun upsertAll(notifications: List<NotificationEntity>) { state.value = notifications }
        override suspend fun markDone(id: String) = Unit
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
        override suspend fun deleteAll() { state.value = emptyList() }
    }

    private class FakePreferences(
        activeLogin: String? = "octocat",
    ) : UserPreferencesStore {
        override val oauthClientIdFlow: Flow<String?> = MutableStateFlow(null)
        override val cachedUserFlow = MutableStateFlow<GitHubUser?>(
            activeLogin?.let { GitHubUser(login = it, name = it, avatarUrl = "") },
        )
        override val accounts = MutableStateFlow<List<StoredAccount>>(emptyList())
        override val activeAccountLogin: StateFlow<String?> = MutableStateFlow(activeLogin)
        override val themeMode: Flow<ThemeMode> = MutableStateFlow(ThemeMode.LIGHT)
        override fun observeCodeTheme(): Flow<CodeTheme> = MutableStateFlow(CodeTheme.VITESSE)
        override suspend fun setThemeMode(mode: ThemeMode) = Unit
        override suspend fun setCodeTheme(theme: CodeTheme) = Unit
        override suspend fun getAccessToken(): String? = "ghp_test"
        override suspend fun setAccessToken(token: String?) = Unit
        override suspend fun setOAuthClientId(clientId: String?) = Unit
        override suspend fun setCachedUser(user: GitHubUser?) { cachedUserFlow.value = user }
        override suspend fun getPendingPkceSession(): PendingPkceSession? = null
        override suspend fun setPendingPkceSession(session: PendingPkceSession?) = Unit
        override suspend fun clearAuthSession() = Unit
    }

    private fun suspendingApi(
        onStarRepo: suspend (owner: String, repo: String) -> Unit = { _, _ -> },
        onUnstarRepo: suspend (owner: String, repo: String) -> Unit = { _, _ -> },
        onCreateIssueComment: suspend (owner: String, repo: String, number: Int, body: String) -> GitHubIssueCommentDto = { _, _, _, body ->
            GitHubIssueCommentDto(
                id = 1L,
                body = body,
                user = GitHubOwnerDto(login = "octocat", avatarUrl = ""),
                createdAt = "2026-01-01T00:00:00Z",
            )
        },
        onMarkNotificationRead: suspend (threadId: String) -> Unit = { },
    ): GitHubApiService {
        val base = Proxy.newProxyInstance(
            GitHubApiService::class.java.classLoader,
            arrayOf(GitHubApiService::class.java),
        ) { _, method, _ ->
            throw UnsupportedOperationException("Unexpected API call: ${method.name}")
        } as GitHubApiService

        return object : GitHubApiService by base {
            override suspend fun starRepository(owner: String, repo: String) {
                onStarRepo(owner, repo)
            }

            override suspend fun unstarRepository(owner: String, repo: String) {
                onUnstarRepo(owner, repo)
            }

            override suspend fun createIssueComment(
                owner: String,
                repo: String,
                issueNumber: Int,
                request: GitHubCreateCommentRequestDto,
            ): GitHubIssueCommentDto = onCreateIssueComment(owner, repo, issueNumber, request.body)

            override suspend fun markNotificationThreadRead(threadId: String) {
                onMarkNotificationRead(threadId)
            }
        }
    }

    @Test
    fun `distinct targetKeys replay in bounded parallel with one batched Room write and lower latency`() = runBlocking(Dispatchers.Default) {
        val dao = RecordingOfflinePendingActionDao()
        val inFlight = AtomicInteger(0)
        val maxInFlight = AtomicInteger(0)
        val perRequestDelayMs = 60L

        val api = suspendingApi(
            onStarRepo = { _, _ ->
                val current = inFlight.incrementAndGet()
                maxInFlight.accumulateAndGet(current, ::maxOf)
                try {
                    delay(perRequestDelayMs)
                } finally {
                    inFlight.decrementAndGet()
                }
            },
        )
        val repo = DefaultLitHubRepository(
            repoDao = StubRepoDao(),
            notificationDao = StubNotificationDao(),
            preferences = FakePreferences(activeLogin = "octocat"),
            apiService = api,
            offlinePendingActionDao = dao,
            clock = { 1_700_000_000_000L },
        )

        repeat(8) { index ->
            dao.insert(
                OfflinePendingActionEntity(
                    accountLogin = "octocat",
                    actionType = OfflinePendingAction.ACTION_STAR_REPO,
                    targetKey = "acme/repo-$index",
                    payloadJson = """{"starred":true}""",
                    status = OfflinePendingAction.STATUS_PENDING,
                    retryCount = 0,
                    createdAtMs = 100L + index,
                ),
            )
        }

        var replayed = 0
        val elapsedMs = measureTimeMillis {
            replayed = repo.replayPendingActions().getOrThrow()
        }

        assertEquals(8, replayed)
        assertTrue(dao.observeAll().first().isEmpty())
        assertTrue(
            "Expected concurrent execution (> 1) but maxInFlight was ${maxInFlight.get()}",
            maxInFlight.get() > 1,
        )
        assertTrue(
            "Expected maxInFlight <= $MAX_CONCURRENT_OFFLINE_ACTION_REPLAYS but was ${maxInFlight.get()}",
            maxInFlight.get() <= MAX_CONCURRENT_OFFLINE_ACTION_REPLAYS,
        )
        // 8 serial requests at 60ms each would take >= 480ms; with 4-way parallelism it takes ~120ms.
        assertTrue(
            "Expected parallel wall-clock latency < 400ms (8 * 60ms serial = 480ms), got ${elapsedMs}ms",
            elapsedMs < 400L,
        )
        assertEquals("Must use indexed account-scoped query", 1, dao.getByAccountLoginsCalls)
        assertEquals("Must not fall back to unscoped getByStatus", 0, dao.getByStatusCalls)
        assertEquals("Must not perform single-row deletes", 0, dao.singleRowDeleteCalls)
        assertEquals("Must not perform single-row updates", 0, dao.singleRowUpdateCalls)
        assertEquals("Must persist all outcomes in one batched reconciliation", 1, dao.reconcileCalls)
    }

    @Test
    fun `same normalized targetKey executes strictly in FIFO order while unrelated targets run concurrently`() = runBlocking(Dispatchers.Default) {
        val dao = RecordingOfflinePendingActionDao()
        val sameTargetOrder = Collections.synchronizedList(mutableListOf<String>())
        val sameTargetInFlight = AtomicInteger(0)
        val sameTargetMaxOverlap = AtomicInteger(0)
        val unrelatedStarted = CompletableDeferred<Unit>()
        val firstSameTargetStarted = CompletableDeferred<Unit>()

        val api = suspendingApi(
            onCreateIssueComment = { _, repoName, _, body ->
                if (repoName.equals("shared", ignoreCase = true)) {
                    val active = sameTargetInFlight.incrementAndGet()
                    sameTargetMaxOverlap.accumulateAndGet(active, ::maxOf)
                    if (body == "first") {
                        firstSameTargetStarted.complete(Unit)
                        delay(40L)
                    } else {
                        delay(10L)
                    }
                    sameTargetOrder.add(body)
                    sameTargetInFlight.decrementAndGet()
                } else {
                    unrelatedStarted.complete(Unit)
                    firstSameTargetStarted.await()
                }
                GitHubIssueCommentDto(
                    id = 1L,
                    body = body,
                    user = GitHubOwnerDto(login = "octocat", avatarUrl = ""),
                    createdAt = "2026-01-01T00:00:00Z",
                )
            },
        )
        val repo = DefaultLitHubRepository(
            repoDao = StubRepoDao(),
            notificationDao = StubNotificationDao(),
            preferences = FakePreferences(activeLogin = "octocat"),
            apiService = api,
            offlinePendingActionDao = dao,
        )

        // Three actions on the same normalized targetKey with mixed case/whitespace and tie on createdAtMs.
        dao.insert(
            OfflinePendingActionEntity(
                accountLogin = "octocat",
                actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                targetKey = "Acme/Shared#42",
                payloadJson = """{"body":"first"}""",
                status = OfflinePendingAction.STATUS_PENDING,
                retryCount = 0,
                createdAtMs = 100L,
            ),
        )
        dao.insert(
            OfflinePendingActionEntity(
                accountLogin = "octocat",
                actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                targetKey = " acme/shared#42 ",
                payloadJson = """{"body":"second"}""",
                status = OfflinePendingAction.STATUS_PENDING,
                retryCount = 0,
                createdAtMs = 100L,
            ),
        )
        dao.insert(
            OfflinePendingActionEntity(
                accountLogin = "octocat",
                actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                targetKey = "acme/shared#42",
                payloadJson = """{"body":"third"}""",
                status = OfflinePendingAction.STATUS_PENDING,
                retryCount = 0,
                createdAtMs = 200L,
            ),
        )
        // Unrelated target that should start concurrently with "first".
        dao.insert(
            OfflinePendingActionEntity(
                accountLogin = "octocat",
                actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                targetKey = "acme/other#7",
                payloadJson = """{"body":"other"}""",
                status = OfflinePendingAction.STATUS_PENDING,
                retryCount = 0,
                createdAtMs = 150L,
            ),
        )

        val replayed = repo.replayPendingActions().getOrThrow()

        assertEquals(4, replayed)
        assertTrue(unrelatedStarted.isCompleted)
        assertEquals(listOf("first", "second", "third"), sameTargetOrder)
        assertEquals("Actions on same targetKey must never overlap", 1, sameTargetMaxOverlap.get())
        assertEquals(1, dao.reconcileCalls)
    }

    @Test
    fun `account scoping includes unscoped rows, excludes other accounts, and falls back to getByStatus when signed out`() = runBlocking(Dispatchers.Default) {
        val dao = RecordingOfflinePendingActionDao()
        val replayedRepos = Collections.synchronizedList(mutableListOf<String>())
        val api = suspendingApi(
            onStarRepo = { _, repoName ->
                replayedRepos.add(repoName)
            },
        )

        dao.insert(
            OfflinePendingActionEntity(
                accountLogin = "OctoCat",
                actionType = OfflinePendingAction.ACTION_STAR_REPO,
                targetKey = "acme/mixed-case",
                payloadJson = """{"starred":true}""",
                status = OfflinePendingAction.STATUS_PENDING,
                retryCount = 0,
                createdAtMs = 1L,
            ),
        )
        dao.insert(
            OfflinePendingActionEntity(
                accountLogin = "",
                actionType = OfflinePendingAction.ACTION_STAR_REPO,
                targetKey = "acme/unscoped",
                payloadJson = """{"starred":true}""",
                status = OfflinePendingAction.STATUS_PENDING,
                retryCount = 0,
                createdAtMs = 2L,
            ),
        )
        val otherAccountId = dao.insert(
            OfflinePendingActionEntity(
                accountLogin = "someone-else",
                actionType = OfflinePendingAction.ACTION_STAR_REPO,
                targetKey = "acme/other-account",
                payloadJson = """{"starred":true}""",
                status = OfflinePendingAction.STATUS_PENDING,
                retryCount = 0,
                createdAtMs = 3L,
            ),
        )

        val signedInRepo = DefaultLitHubRepository(
            repoDao = StubRepoDao(),
            notificationDao = StubNotificationDao(),
            preferences = FakePreferences(activeLogin = "OctoCat"),
            apiService = api,
            offlinePendingActionDao = dao,
        )

        val replayedSignedIn = signedInRepo.replayPendingActions().getOrThrow()
        assertEquals(2, replayedSignedIn)
        assertEquals(setOf("mixed-case", "unscoped"), replayedRepos.toSet())
        assertEquals(1, dao.getByAccountLoginsCalls)
        assertEquals(0, dao.getByStatusCalls)
        assertTrue(dao.lastQueriedAccountLogins.contains(""))
        assertEquals(listOf(otherAccountId), dao.items.value.map { it.id })

        // Now replay with no active account -> falls back to getByStatus() and replays remaining row.
        val signedOutRepo = DefaultLitHubRepository(
            repoDao = StubRepoDao(),
            notificationDao = StubNotificationDao(),
            preferences = FakePreferences(activeLogin = null),
            apiService = api,
            offlinePendingActionDao = dao,
        )
        val replayedSignedOut = signedOutRepo.replayPendingActions().getOrThrow()
        assertEquals(1, replayedSignedOut)
        assertEquals(1, dao.getByStatusCalls)
        assertTrue(dao.items.value.isEmpty())
    }

    @Test
    fun `retry thresholds and STATUS_FAILED transitions persist in bulk without skipping subsequent same-target actions`() = runBlocking(Dispatchers.Default) {
        val dao = RecordingOfflinePendingActionDao()
        val api = suspendingApi(
            onCreateIssueComment = { _, _, _, body ->
                when (body) {
                    "fail-retryable", "fail-terminal" -> error("Simulated network failure")
                    else -> GitHubIssueCommentDto(
                        id = 10L,
                        body = body,
                        user = GitHubOwnerDto(login = "octocat", avatarUrl = ""),
                        createdAt = "2026-01-01T00:00:00Z",
                    )
                }
            },
        )
        val repo = DefaultLitHubRepository(
            repoDao = StubRepoDao(),
            notificationDao = StubNotificationDao(),
            preferences = FakePreferences(activeLogin = "octocat"),
            apiService = api,
            offlinePendingActionDao = dao,
        )

        val retryableId = dao.insert(
            OfflinePendingActionEntity(
                accountLogin = "octocat",
                actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                targetKey = "acme/app#9",
                payloadJson = """{"body":"fail-retryable"}""",
                status = OfflinePendingAction.STATUS_PENDING,
                retryCount = 1,
                createdAtMs = 10L,
            ),
        )
        // Subsequent action on the SAME targetKey should still execute and succeed.
        dao.insert(
            OfflinePendingActionEntity(
                accountLogin = "octocat",
                actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                targetKey = "acme/app#9",
                payloadJson = """{"body":"succeed-after-failure"}""",
                status = OfflinePendingAction.STATUS_PENDING,
                retryCount = 0,
                createdAtMs = 20L,
            ),
        )
        val terminalId = dao.insert(
            OfflinePendingActionEntity(
                accountLogin = "octocat",
                actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                targetKey = "acme/app#10",
                payloadJson = """{"body":"fail-terminal"}""",
                status = OfflinePendingAction.STATUS_PENDING,
                retryCount = 4,
                createdAtMs = 30L,
            ),
        )

        val replayed = repo.replayPendingActions().getOrThrow()
        assertEquals(1, replayed)
        assertEquals(0, dao.singleRowDeleteCalls)
        assertEquals(0, dao.singleRowUpdateCalls)
        assertEquals(1, dao.reconcileCalls)

        val remaining = dao.items.value.associateBy { it.id }
        assertEquals(setOf(retryableId, terminalId), remaining.keys)
        assertEquals(OfflinePendingAction.STATUS_PENDING, remaining[retryableId]?.status)
        assertEquals(2, remaining[retryableId]?.retryCount)
        assertEquals(OfflinePendingAction.STATUS_FAILED, remaining[terminalId]?.status)
        assertEquals(5, remaining[terminalId]?.retryCount)
    }

    @Test
    fun `cancellation mid-replay flushes already-succeeded actions before rethrowing CancellationException`() = runBlocking(Dispatchers.Default) {
        val dao = RecordingOfflinePendingActionDao()
        val fastDone = CompletableDeferred<Unit>()
        val slowStarted = CompletableDeferred<Unit>()

        val api = suspendingApi(
            onStarRepo = { _, repoName ->
                if (repoName == "fast") {
                    fastDone.complete(Unit)
                } else {
                    slowStarted.complete(Unit)
                    delay(10_000L)
                }
            },
        )
        val repo = DefaultLitHubRepository(
            repoDao = StubRepoDao(),
            notificationDao = StubNotificationDao(),
            preferences = FakePreferences(activeLogin = "octocat"),
            apiService = api,
            offlinePendingActionDao = dao,
        )

        val fastId = dao.insert(
            OfflinePendingActionEntity(
                accountLogin = "octocat",
                actionType = OfflinePendingAction.ACTION_STAR_REPO,
                targetKey = "acme/fast",
                payloadJson = """{"starred":true}""",
                status = OfflinePendingAction.STATUS_PENDING,
                retryCount = 0,
                createdAtMs = 1L,
            ),
        )
        val slowId = dao.insert(
            OfflinePendingActionEntity(
                accountLogin = "octocat",
                actionType = OfflinePendingAction.ACTION_STAR_REPO,
                targetKey = "acme/slow",
                payloadJson = """{"starred":true}""",
                status = OfflinePendingAction.STATUS_PENDING,
                retryCount = 0,
                createdAtMs = 2L,
            ),
        )

        var caughtCancellation: CancellationException? = null
        val job = launch {
            try {
                repo.replayPendingActions()
            } catch (e: CancellationException) {
                caughtCancellation = e
                throw e
            }
        }

        fastDone.await()
        slowStarted.await()
        // Give the fast coroutine a brief moment to record its completed ID before cancellation.
        delay(20L)
        job.cancel()
        job.join()

        assertTrue("Expected CancellationException to propagate", caughtCancellation != null)
        assertEquals(1, dao.reconcileCalls)
        assertEquals(0, dao.singleRowDeleteCalls)
        // Fast action must be deleted so it won't replay twice; slow action remains PENDING.
        assertEquals(listOf(slowId), dao.items.value.map { it.id })
        assertTrue(dao.items.value.none { it.id == fastId })
    }
}
