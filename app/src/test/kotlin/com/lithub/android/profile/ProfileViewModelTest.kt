package com.lithub.android.profile

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.model.AuthSession
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.ContributionDay
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.LoadState
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.core.model.UserProfileOverviewExtras
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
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

        override suspend fun getAccessToken(): String? = "ghp_test"

        override suspend fun saveCachedContributionCalendar(
            login: String,
            calendar: ContributionCalendar,
        ) = Unit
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

        override suspend fun completePkceCallback(
            code: String,
            state: String,
        ): Result<AuthSession> = Result.failure(UnsupportedOperationException())

        override suspend fun signInWithPersonalAccessToken(token: String): Result<AuthSession> =
            Result.failure(UnsupportedOperationException())

        override suspend fun saveCustomClientId(clientId: String) = Unit

        override suspend fun switchAccount(
            login: String,
            host: String?,
        ): Boolean = switchResult

        override suspend fun removeAccount(
            login: String,
            host: String?,
        ): Boolean = removeResult

        override suspend fun signOut() {
            stateFlow.value = AuthState.SignedOut
        }
    }

    private class FakeProfileRepository(
        var refreshAllProvider: suspend () -> Result<Unit> = { Result.success(Unit) },
        var userProfileProvider: suspend () -> Result<UserProfileDetail> = {
            Result.success(UserProfileDetail(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png"))
        },
        var calendarProvider: suspend () -> Result<ContributionCalendar> = {
            Result.success(ContributionCalendar())
        },
        var pinnedReposProvider: suspend () -> Result<List<RepoSummary>> = {
            Result.success(emptyList())
        },
        var eventsProvider: suspend () -> Result<List<GitHubEventItem>> = {
            Result.success(emptyList())
        },
        var overviewExtrasProvider: (suspend () -> Result<UserProfileOverviewExtras>)? = null,
    ) : LitHubRepository by unimplementedRepo {
        val fetchCount = AtomicInteger(0)
        val overviewExtrasCallCount = AtomicInteger(0)
        val calendarCallCount = AtomicInteger(0)
        val pinnedReposCallCount = AtomicInteger(0)
        val repoCountFlow = MutableStateFlow(0)
        val activePrCountFlow = MutableStateFlow(0)
        val topActivePrsFlow = MutableStateFlow<List<PullRequestDetail>>(emptyList())
        val unreadNotificationCountFlow = MutableStateFlow(0)
        val topReposFlow = MutableStateFlow<List<RepoSummary>>(emptyList())
        val requestedTopRepoLimits = mutableListOf<Int>()
        val requestedTopPrLimits = mutableListOf<Int>()

        override fun observeAllRepos(): Flow<List<RepoSummary>> = MutableStateFlow(emptyList())

        override fun observeActivePullRequests(): Flow<List<PullRequestDetail>> = MutableStateFlow(emptyList())

        override fun observeNotifications(): Flow<List<NotificationItem>> = MutableStateFlow(emptyList())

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

        override suspend fun refreshAll(): Result<Unit> = refreshAllProvider()

        override suspend fun refreshAll(force: Boolean): Result<Unit> = refreshAllProvider()

        override suspend fun getUserProfile(username: String): Result<UserProfileDetail> {
            fetchCount.incrementAndGet()
            return userProfileProvider()
        }

        override suspend fun getUserContributionCalendar(username: String): Result<ContributionCalendar> {
            calendarCallCount.incrementAndGet()
            return calendarProvider()
        }

        override suspend fun getUserPinnedRepos(username: String): Result<List<RepoSummary>> {
            pinnedReposCallCount.incrementAndGet()
            return pinnedReposProvider()
        }

        override suspend fun getUserProfileOverviewExtras(username: String): Result<UserProfileOverviewExtras> {
            overviewExtrasCallCount.incrementAndGet()
            overviewExtrasProvider?.let { return it() }
            return coroutineScope {
                val pinnedDeferred = async { pinnedReposProvider() }
                val calendarDeferred = async { calendarProvider() }
                val pinnedResult = pinnedDeferred.await()
                val calendarResult = calendarDeferred.await()
                if (pinnedResult.isFailure && calendarResult.isFailure) {
                    Result.failure(
                        pinnedResult.exceptionOrNull()
                            ?: calendarResult.exceptionOrNull()
                            ?: IllegalStateException("Failed to fetch overview extras"),
                    )
                } else {
                    Result.success(
                        UserProfileOverviewExtras(
                            pinnedRepos = pinnedResult.getOrDefault(emptyList()),
                            contributionCalendar = calendarResult.getOrNull(),
                        ),
                    )
                }
            }
        }

        override suspend fun getUserPublicEvents(
            username: String,
            isOrganization: Boolean,
        ): Result<List<GitHubEventItem>> = eventsProvider()

        private companion object {
            val unimplementedRepo: LitHubRepository =
                Proxy.newProxyInstance(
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
        computeDispatcher: CoroutineDispatcher = Dispatchers.Unconfined,
        widgetUpdater: suspend () -> Unit = {},
    ): ProfileViewModel =
        ProfileViewModel(
            appContext = null,
            repository = fakeRepo,
            authRepository = authRepository,
            prefsAdapter = prefsAdapter,
            liveUpdateManager = null,
            customScope = scope,
            computeDispatcher = computeDispatcher,
            widgetUpdater = widgetUpdater,
        )

    @Test
    fun `switchAccount and removeAccount set plain-language statusMessage when repository returns false`() {
        val user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val authRepo =
            FakeAuthRepository(
                initialState = AuthState.SignedIn(user),
                switchResult = false,
                removeResult = false,
            )
        val prefs =
            FakePreferencesAdapter(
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
    fun `fetchRemoteProfileData sets formatted LoadState Error on failures and retryProfile recovers`() {
        val user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val authRepo = FakeAuthRepository(initialState = AuthState.SignedIn(user))
        val prefs = FakePreferencesAdapter(initialUser = user)
        var shouldFail = true
        val fakeRepo =
            FakeProfileRepository(
                userProfileProvider = {
                    if (shouldFail) {
                        Result.failure(IOException("HTTP 503 Service Unavailable"))
                    } else {
                        Result.success(
                            UserProfileDetail(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png"),
                        )
                    }
                },
                calendarProvider = {
                    if (shouldFail) {
                        Result.failure(IOException("HTTP 503 Service Unavailable"))
                    } else {
                        Result.success(
                            ContributionCalendar(
                                totalContributions = 12,
                                weeks = listOf(listOf(ContributionDay(date = "2026-12-22", count = 3, level = 2))),
                            ),
                        )
                    }
                },
                pinnedReposProvider = {
                    if (shouldFail) {
                        Result.failure(IOException("HTTP 503 Service Unavailable"))
                    } else {
                        Result.success(emptyList())
                    }
                },
                eventsProvider = {
                    if (shouldFail) {
                        Result.failure(IOException("HTTP 503 Service Unavailable"))
                    } else {
                        Result.success(emptyList())
                    }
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
            assertNull(
                "Should not duplicate section LoadState.Error into statusMessage",
                vm.uiState.value.statusMessage,
            )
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
        val fakeRepo =
            FakeProfileRepository(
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
    fun `profile metadata consumes dedicated count and bounded flows without full-table observers`() {
        val user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val authRepo = FakeAuthRepository(initialState = AuthState.SignedIn(user))
        val prefs = FakePreferencesAdapter(initialUser = user)
        val fakeRepo =
            FakeProfileRepository().apply {
                repoCountFlow.value = 42
                activePrCountFlow.value = 11
                unreadNotificationCountFlow.value = 7
                topReposFlow.value =
                    List(5) { idx ->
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
                topActivePrsFlow.value =
                    List(3) { idx ->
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
            assertEquals(7, vm.uiState.value.unreadNotificationCount)
            assertEquals(5, vm.uiState.value.recentRepos.size)
            assertEquals(3, vm.uiState.value.activePullRequests.size)

            collector.cancel()
        } finally {
            scope.cancel()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `syncNow overlaps refreshAll and fetchRemoteProfileData in virtual time and updates widgets after`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val vmScope = CoroutineScope(SupervisorJob() + dispatcher)
            val user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val authRepo = FakeAuthRepository(initialState = AuthState.SignedIn(user))
            val prefs = FakePreferencesAdapter(initialUser = user)
            val order = mutableListOf<String>()
            var initialLoadComplete = false
            val fakeRepo =
                FakeProfileRepository(
                    refreshAllProvider = {
                        delay(300L)
                        order += "refreshAll"
                        Result.success(Unit)
                    },
                    userProfileProvider = {
                        if (initialLoadComplete) {
                            delay(250L)
                            order += "profile"
                        }
                        Result.success(
                            UserProfileDetail(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png"),
                        )
                    },
                    calendarProvider = {
                        if (initialLoadComplete) delay(200L)
                        Result.success(ContributionCalendar())
                    },
                    pinnedReposProvider = {
                        if (initialLoadComplete) delay(150L)
                        Result.success(emptyList())
                    },
                    eventsProvider = {
                        if (initialLoadComplete) delay(100L)
                        Result.success(emptyList())
                    },
                )
            val vm =
                createViewModel(
                    scope = vmScope,
                    authRepository = authRepo,
                    fakeRepo = fakeRepo,
                    prefsAdapter = prefs,
                    computeDispatcher = dispatcher,
                    widgetUpdater = {
                        order += "widgets"
                    },
                )
            val collector = vmScope.launch { vm.uiState.collect {} }
            try {
                advanceUntilIdle()
                initialLoadComplete = true
                order.clear()
                val startTime = currentTime

                vm.syncNow()
                runCurrent()
                assertTrue("Expected isSyncing to be true while sync is running", vm.uiState.value.isSyncing)

                advanceUntilIdle()
                val elapsed = currentTime - startTime
                assertFalse(vm.uiState.value.isSyncing)
                assertEquals("Synced", vm.uiState.value.statusMessage)
                assertEquals(listOf("profile", "refreshAll", "widgets"), order)
                assertTrue(
                    "Expected parallel sync elapsed ($elapsed ms) to be less than sequential sum (550 ms)",
                    elapsed < 550L,
                )
                assertEquals(300L, elapsed)
            } finally {
                collector.cancel()
                vmScope.cancel()
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `syncNow fetches remote profile data after refreshAll when initial login was blank`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val vmScope = CoroutineScope(SupervisorJob() + dispatcher)
            val user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val authRepo = FakeAuthRepository(initialState = AuthState.SignedOut)
            val prefs = FakePreferencesAdapter(initialUser = null, initialActiveLogin = null, initialActiveKey = null)
            val order = mutableListOf<String>()
            val fakeRepo =
                FakeProfileRepository(
                    refreshAllProvider = {
                        delay(100L)
                        authRepo.stateFlow.value = AuthState.SignedIn(user)
                        prefs.cachedUserFlow.value = user
                        order += "refreshAll"
                        Result.success(Unit)
                    },
                    userProfileProvider = {
                        delay(100L)
                        order += "profile"
                        Result.success(
                            UserProfileDetail(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png"),
                        )
                    },
                )
            val vm =
                createViewModel(
                    scope = vmScope,
                    authRepository = authRepo,
                    fakeRepo = fakeRepo,
                    prefsAdapter = prefs,
                    computeDispatcher = dispatcher,
                    widgetUpdater = {
                        order += "widgets"
                    },
                )
            val collector = vmScope.launch { vm.uiState.collect {} }
            try {
                advanceUntilIdle()
                order.clear()

                vm.syncNow()
                advanceUntilIdle()

                assertFalse(vm.uiState.value.isSyncing)
                assertEquals("Synced", vm.uiState.value.statusMessage)
                assertTrue(
                    "Expected profile fetch to run after refreshAll",
                    order.indexOf("refreshAll") < order.indexOf("profile"),
                )
                assertTrue(
                    "Expected widgets to update after profile fetch",
                    order.lastIndexOf("profile") < order.indexOf("widgets"),
                )
            } finally {
                collector.cancel()
                vmScope.cancel()
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `syncNow sets Sync failed and resets isSyncing when refreshAll fails`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val vmScope = CoroutineScope(SupervisorJob() + dispatcher)
            val user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
            val authRepo = FakeAuthRepository(initialState = AuthState.SignedIn(user))
            val prefs = FakePreferencesAdapter(initialUser = user)
            val fakeRepo =
                FakeProfileRepository(
                    refreshAllProvider = {
                        delay(100L)
                        Result.failure(IOException("sync failed"))
                    },
                )
            val vm =
                createViewModel(
                    scope = vmScope,
                    authRepository = authRepo,
                    fakeRepo = fakeRepo,
                    prefsAdapter = prefs,
                    computeDispatcher = dispatcher,
                )
            val collector = vmScope.launch { vm.uiState.collect {} }
            try {
                advanceUntilIdle()
                vm.syncNow()
                advanceUntilIdle()

                assertFalse(vm.uiState.value.isSyncing)
                assertEquals("Sync failed", vm.uiState.value.statusMessage)
            } finally {
                collector.cancel()
                vmScope.cancel()
            }
        }

    @Test
    fun `fetchAll calls combined overview extras once instead of two GraphQL calls while retries stay independent`() {
        val user = GitHubUser(login = "octocat", name = "Octocat", avatarUrl = "https://example/a.png")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val authRepo = FakeAuthRepository(initialState = AuthState.SignedIn(user))
        val prefs = FakePreferencesAdapter(initialUser = user)
        val pinnedRepo =
            RepoSummary(
                id = "pin-1",
                owner = "octocat",
                name = "lithub",
                description = "Fast client",
                primaryLanguage = "Kotlin",
                languageColorHex = 0xFFA97BFFL,
                starsCount = 42,
                forksCount = 5,
                openIssuesCount = 1,
                openPrsCount = 0,
                defaultBranch = "main",
                isStarred = true,
                isPinned = true,
                isPrivate = false,
                updatedAtRelative = "1h ago",
                readmePreview = "",
            )
        val calendar =
            ContributionCalendar(
                totalContributions = 14,
                weeks = listOf(listOf(ContributionDay(date = "2026-12-22", count = 14, level = 3))),
            )
        val fakeRepo =
            FakeProfileRepository(
                overviewExtrasProvider = {
                    Result.success(
                        UserProfileOverviewExtras(
                            pinnedRepos = listOf(pinnedRepo),
                            contributionCalendar = calendar,
                        ),
                    )
                },
                calendarProvider = { Result.success(calendar) },
                pinnedReposProvider = { Result.success(listOf(pinnedRepo)) },
            )
        try {
            val vm = createViewModel(scope, authRepo, fakeRepo, prefs)
            val collector = scope.launch { vm.uiState.collect {} }

            assertEquals(1, fakeRepo.overviewExtrasCallCount.get())
            assertEquals(0, fakeRepo.calendarCallCount.get())
            assertEquals(0, fakeRepo.pinnedReposCallCount.get())
            assertEquals(LoadState.Content(calendar), vm.uiState.value.contributionCalendarLoadState)
            assertEquals(LoadState.Content(listOf(pinnedRepo)), vm.uiState.value.pinnedReposLoadState)

            vm.retryContributionCalendar()
            assertEquals(1, fakeRepo.overviewExtrasCallCount.get())
            assertEquals(1, fakeRepo.calendarCallCount.get())
            assertEquals(0, fakeRepo.pinnedReposCallCount.get())

            vm.retryPinnedRepos()
            assertEquals(1, fakeRepo.overviewExtrasCallCount.get())
            assertEquals(1, fakeRepo.calendarCallCount.get())
            assertEquals(1, fakeRepo.pinnedReposCallCount.get())

            collector.cancel()
        } finally {
            scope.cancel()
        }
    }
}
