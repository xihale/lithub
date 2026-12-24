package com.lithub.android.profile

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.ProfilePrefsSnapshot
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.model.AuthSession
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.ContributionDay
import com.lithub.android.core.model.DnsOptimizationSnapshot
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.LoadState
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.OfflinePendingAction
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.UserProfileDetail
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger

class ProfileViewModelTest {

    private class FakePreferencesAdapter(
        initialUser: GitHubUser? = null,
        initialAccounts: List<StoredAccount> = emptyList(),
        initialActiveLogin: String? = initialUser?.login,
        initialActiveKey: String? = initialAccounts.firstOrNull()?.accountKey,
    ) : ProfilePreferencesAdapter {
        override val cachedUserFlow = MutableStateFlow(initialUser)
        override val accounts = MutableStateFlow(initialAccounts)
        override val activeAccountLogin = MutableStateFlow(initialActiveLogin)
        override val activeAccountKey = MutableStateFlow(initialActiveKey)
        override val host: String = StoredAccount.DEFAULT_HOST
        override val apiBaseUrl: String = StoredAccount.DEFAULT_API_BASE_URL
        override val profilePrefsSnapshot: Flow<ProfilePrefsSnapshot> = MutableStateFlow(ProfilePrefsSnapshot())

        override suspend fun getAccessToken(): String? = "ghp_test"
        override suspend fun saveCachedContributionCalendar(login: String, calendar: ContributionCalendar) = Unit
    }

    private class FakeAuthRepository(
        initialState: AuthState,
        var switchResult: Boolean = true,
        var removeResult: Boolean = true,
    ) : AuthRepository {
        val stateFlow = MutableStateFlow(initialState)
        override val authState: StateFlow<AuthState> = stateFlow
        override val configuredClientId: Flow<String> = MutableStateFlow("")

        override suspend fun startDeviceFlow(clientIdOverride: String?): Result<Unit> = Result.success(Unit)
        override fun cancelDeviceFlow() = Unit
        override suspend fun buildPkceAuthUri(clientIdOverride: String?): String? = null
        override suspend fun completePkceCallback(code: String, state: String): Result<AuthSession> =
            Result.failure(UnsupportedOperationException())
        override suspend fun signInWithPersonalAccessToken(token: String): Result<AuthSession> =
            Result.failure(UnsupportedOperationException())
        override suspend fun saveCustomClientId(clientId: String) = Unit
        override suspend fun switchAccount(login: String, host: String?): Boolean = switchResult
        override suspend fun removeAccount(login: String, host: String?): Boolean = removeResult
        override suspend fun signOut() {
            stateFlow.value = AuthState.SignedOut
        }
    }

    private class FakeProfileRepository(
        initialSavedReplies: List<SavedReply> = emptyList(),
        var userProfileProvider: () -> Result<UserProfileDetail> = {
            Result.success(UserProfileDetail(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png"))
        },
        var calendarProvider: () -> Result<ContributionCalendar> = {
            Result.success(ContributionCalendar())
        },
        var pinnedReposProvider: () -> Result<List<RepoSummary>> = {
            Result.success(emptyList())
        },
        var eventsProvider: () -> Result<List<GitHubEventItem>> = {
            Result.success(emptyList())
        },
    ) : LitHubRepository by unimplementedRepo {
        val savedRepliesFlow = MutableStateFlow(initialSavedReplies)
        val repoCountFlow = MutableStateFlow(0)
        val activePrCountFlow = MutableStateFlow(0)
        val topActivePrsFlow = MutableStateFlow<List<PullRequestDetail>>(emptyList())
        val unreadNotificationCountFlow = MutableStateFlow(0)
        val topReposFlow = MutableStateFlow<List<RepoSummary>>(emptyList())
        val pendingActionCountFlow = MutableStateFlow(0)
        val requestedTopRepoLimits = mutableListOf<Int>()
        val requestedTopPrLimits = mutableListOf<Int>()
        val savedCalls = mutableListOf<Pair<String, String>>()
        val deletedIds = mutableListOf<Long>()
        val fetchCount = AtomicInteger(0)

        override fun observeRepoCount(): Flow<Int> = repoCountFlow
        override fun observeTopRepos(limit: Int): Flow<List<RepoSummary>> {
            requestedTopRepoLimits += limit
            return topReposFlow
        }
        override fun observeActivePullRequestCount(): Flow<Int> = activePrCountFlow
        override fun observeTopActivePullRequests(limit: Int): Flow<List<PullRequestDetail>> {
            requestedTopPrLimits += limit
            return topActivePrsFlow
        }
        override fun observeUnreadNotificationCount(): Flow<Int> = unreadNotificationCountFlow
        override fun observeSavedReplies(): Flow<List<SavedReply>> = savedRepliesFlow
        override fun observePendingActionCount(): Flow<Int> = pendingActionCountFlow

        override suspend fun getUserProfile(username: String): Result<UserProfileDetail> {
            fetchCount.incrementAndGet()
            return userProfileProvider()
        }

        override suspend fun getUserContributionCalendar(username: String): Result<ContributionCalendar> =
            calendarProvider()

        override suspend fun getUserPinnedRepos(username: String): Result<List<RepoSummary>> =
            pinnedReposProvider()

        override suspend fun getUserPublicEvents(
            username: String,
            isOrganization: Boolean,
        ): Result<List<GitHubEventItem>> = eventsProvider()

        override suspend fun deleteSavedReply(id: Long): Result<Unit> {
            deletedIds += id
            savedRepliesFlow.value = savedRepliesFlow.value.filterNot { it.id == id }
            return Result.success(Unit)
        }

        override suspend fun saveSavedReply(
            title: String,
            body: String,
            id: Long,
        ): Result<Long> {
            savedCalls += title to body
            val nextId = (savedRepliesFlow.value.maxOfOrNull { it.id } ?: 0L) + 1L
            savedRepliesFlow.value = savedRepliesFlow.value + SavedReply(
                id = nextId,
                title = title,
                body = body,
                updatedAtMs = 1L,
            )
            return Result.success(nextId)
        }

        private companion object {
            val unimplementedRepo: LitHubRepository = Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                throw UnsupportedOperationException("Unexpected repository call: ${method.name}")
            } as LitHubRepository
        }
    }

    private fun createViewModel(
        scope: CoroutineScope,
        authRepository: AuthRepository,
        fakeRepo: FakeProfileRepository,
        prefsAdapter: FakePreferencesAdapter,
    ): ProfileViewModel = ProfileViewModel(
        appContext = null,
        repository = fakeRepo,
        authRepository = authRepository,
        userPreferences = null,
        prefsAdapter = prefsAdapter,
        liveUpdateManager = null,
        syncScheduler = null,
        dnsOptimizationScheduler = null,
        dohGitHubDns = null,
        gitHubIpOptimizer = null,
        networkAccelerationController = null,
        dnsSnapshotFlow = MutableStateFlow(DnsOptimizationSnapshot()),
        customScope = scope,
        computeDispatcher = Dispatchers.Unconfined,
    )

    @Test
    fun `switchAccount and removeAccount set plain-language statusMessage when repository returns false`() {
        val user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val authRepo = FakeAuthRepository(
            initialState = AuthState.SignedIn(user),
            switchResult = false,
            removeResult = false,
        )
        val prefs = FakePreferencesAdapter(
            initialUser = user,
            initialActiveLogin = "octocat",
            initialActiveKey = "github.com/octocat",
        )
        val fakeRepo = FakeProfileRepository()
        try {
            val vm = createViewModel(scope, authRepo, fakeRepo, prefs)
            val collector = scope.launch { vm.uiState.collect {} }

            vm.switchAccount(login = "hubot", host = StoredAccount.DEFAULT_HOST)
            assertEquals("Could not switch to @hubot. Please try again.", vm.uiState.value.statusMessage)

            vm.clearStatusMessage()
            vm.removeAccount(login = "octocat", host = StoredAccount.DEFAULT_HOST)
            assertEquals("Could not remove @octocat. Please try again.", vm.uiState.value.statusMessage)

            collector.cancel()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `deleteSavedReply exposes pendingUndoSavedReply and undoDeleteSavedReply restores via saveSavedReply`() {
        val user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val original = SavedReply(id = 42L, title = "LGTM", body = "Looks good to me!", updatedAtMs = 100L)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val authRepo = FakeAuthRepository(initialState = AuthState.SignedIn(user))
        val prefs = FakePreferencesAdapter(initialUser = user)
        val fakeRepo = FakeProfileRepository(initialSavedReplies = listOf(original))
        try {
            val vm = createViewModel(scope, authRepo, fakeRepo, prefs)
            val collector = scope.launch { vm.uiState.collect {} }

            vm.deleteSavedReply(original.id)

            assertEquals(listOf(42L), fakeRepo.deletedIds)
            assertEquals(original, vm.uiState.value.pendingUndoSavedReply)
            assertNull("Should not emit duplicate statusMessage when undo snackbar is shown", vm.uiState.value.statusMessage)
            assertTrue(vm.uiState.value.savedReplies.isEmpty())

            vm.undoDeleteSavedReply()

            assertNull(vm.uiState.value.pendingUndoSavedReply)
            assertEquals(listOf("LGTM" to "Looks good to me!"), fakeRepo.savedCalls)
            assertEquals(1, vm.uiState.value.savedReplies.size)
            assertEquals("LGTM", vm.uiState.value.savedReplies.first().title)
            assertEquals("Looks good to me!", vm.uiState.value.savedReplies.first().body)

            collector.cancel()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `fetchRemoteProfileData sets formatted LoadState Error on failures and retryProfile recovers`() {
        val user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val authRepo = FakeAuthRepository(initialState = AuthState.SignedIn(user))
        val prefs = FakePreferencesAdapter(initialUser = user)
        var shouldFail = true
        val fakeRepo = FakeProfileRepository(
            userProfileProvider = {
                if (shouldFail) Result.failure(IOException("HTTP 503 Service Unavailable"))
                else Result.success(UserProfileDetail(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png"))
            },
            calendarProvider = {
                if (shouldFail) Result.failure(IOException("HTTP 503 Service Unavailable"))
                else Result.success(
                    ContributionCalendar(
                        totalContributions = 12,
                        weeks = listOf(listOf(ContributionDay(date = "2026-12-22", count = 3, level = 2))),
                    ),
                )
            },
            pinnedReposProvider = {
                if (shouldFail) Result.failure(IOException("HTTP 503 Service Unavailable"))
                else Result.success(emptyList())
            },
            eventsProvider = {
                if (shouldFail) Result.failure(IOException("HTTP 503 Service Unavailable"))
                else Result.success(emptyList())
            },
        )
        try {
            val vm = createViewModel(scope, authRepo, fakeRepo, prefs)
            val collector = scope.launch { vm.uiState.collect {} }

            assertFalse(vm.uiState.value.isLoadingActivity)
            val calendarError = vm.uiState.value.contributionCalendarLoadState as? LoadState.Error
            assertNotNull("Expected contributionCalendarLoadState to be LoadState.Error", calendarError)
            assertFalse("Error message should not expose raw HTTP code", calendarError!!.message.contains("503"))
            assertTrue(vm.uiState.value.recentEventsLoadState is LoadState.Error)
            assertTrue(vm.uiState.value.profileDetailLoadState is LoadState.Error)
            assertNull("Should not duplicate section LoadState.Error into statusMessage", vm.uiState.value.statusMessage)
            assertEquals(1, fakeRepo.fetchCount.get())

            shouldFail = false
            vm.retryProfile()

            assertEquals(2, fakeRepo.fetchCount.get())
            assertTrue(vm.uiState.value.contributionCalendarLoadState is LoadState.Content)
            assertEquals(12, vm.uiState.value.contributionCalendar.totalContributions)

            collector.cancel()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `partial profile fetch failure isolates section error without clearing loaded activity`() {
        val user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val authRepo = FakeAuthRepository(initialState = AuthState.SignedIn(user))
        val prefs = FakePreferencesAdapter(initialUser = user)
        val fakeRepo = FakeProfileRepository(
            userProfileProvider = { Result.failure(IOException("Network down")) },
            calendarProvider = {
                Result.success(
                    ContributionCalendar(
                        totalContributions = 5,
                        weeks = listOf(listOf(ContributionDay(date = "2026-12-22", count = 5, level = 3))),
                    ),
                )
            },
        )
        try {
            val vm = createViewModel(scope, authRepo, fakeRepo, prefs)
            val collector = scope.launch { vm.uiState.collect {} }

            assertTrue(vm.uiState.value.profileDetailLoadState is LoadState.Error)
            assertTrue(vm.uiState.value.contributionCalendarLoadState is LoadState.Content)
            assertEquals(5, vm.uiState.value.contributionCalendar.totalContributions)

            collector.cancel()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `profile metadata and pending counts consume dedicated count and bounded flows without full-table observers`() {
        val user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val authRepo = FakeAuthRepository(initialState = AuthState.SignedIn(user))
        val prefs = FakePreferencesAdapter(initialUser = user)
        val fakeRepo = FakeProfileRepository().apply {
            repoCountFlow.value = 42
            activePrCountFlow.value = 11
            unreadNotificationCountFlow.value = 7
            pendingActionCountFlow.value = 4
            topReposFlow.value = List(5) { idx ->
                RepoSummary(
                    id = "repo-$idx",
                    owner = "octocat",
                    name = "repo-$idx",
                    description = "desc",
                    primaryLanguage = "Kotlin",
                    languageColorHex = 0xFFA97BFFL,
                    starsCount = 100 - idx,
                    forksCount = 10,
                    openIssuesCount = 1,
                    openPrsCount = 0,
                    defaultBranch = "main",
                    isStarred = true,
                    isPinned = idx == 0,
                    isPrivate = false,
                    updatedAtRelative = "1h ago",
                    readmePreview = "",
                )
            }
            topActivePrsFlow.value = List(3) { idx ->
                PullRequestDetail(
                    id = "pr-$idx",
                    repoFullName = "octocat/repo-$idx",
                    number = 10 + idx,
                    title = "PR #$idx",
                    body = "",
                    authorLogin = "octocat",
                    state = PrState.OPEN,
                    sourceBranch = "feat/$idx",
                    targetBranch = "main",
                    createdAtRelative = "2h ago",
                    additions = 10,
                    deletions = 2,
                    changedFilesCount = 1,
                    checks = PrCheckSummary(passed = 1, total = 1, status = CheckStatus.PASSING),
                    labels = emptyList(),
                    authorAvatarUrl = "https://example/a.png",
                )
            }
        }
        try {
            val vm = createViewModel(scope, authRepo, fakeRepo, prefs)
            val collector = scope.launch { vm.uiState.collect {} }

            assertEquals(listOf(5), fakeRepo.requestedTopRepoLimits)
            assertEquals(listOf(3), fakeRepo.requestedTopPrLimits)
            assertEquals(42, vm.uiState.value.cachedRepoCount)
            assertEquals(11, vm.uiState.value.cachedPrCount)
            assertEquals(7, vm.uiState.value.unreadNotificationCount)
            assertEquals(4, vm.uiState.value.pendingActionsCount)
            assertEquals(5, vm.uiState.value.recentRepos.size)
            assertEquals(3, vm.uiState.value.activePullRequests.size)

            collector.cancel()
        } finally {
            scope.cancel()
        }
    }
}
