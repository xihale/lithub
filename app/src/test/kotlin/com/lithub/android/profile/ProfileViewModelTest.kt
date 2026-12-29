package com.lithub.android.profile

import com.lithub.android.R
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.ContributionDay
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorException
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.LoadState
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.UpdateUserProfileRequest
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.core.model.UserStatus
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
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

class ProfileViewModelTest {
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
            assertEquals(
                UiText.StringResource(R.string.profile_account_switch_failed, "hubot"),
                vm.uiState.value.statusMessage,
            )

            vm.clearStatusMessage()
            vm.removeAccount(login = "octocat", host = StoredAccount.DEFAULT_HOST)
            assertEquals(
                UiText.StringResource(R.string.profile_account_remove_failed, "octocat"),
                vm.uiState.value.statusMessage,
            )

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
                assertEquals(
                    UiText.StringResource(R.string.profile_account_synced),
                    vm.uiState.value.statusMessage,
                )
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
                assertEquals(
                    UiText.StringResource(R.string.profile_account_synced),
                    vm.uiState.value.statusMessage,
                )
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
                assertEquals(
                    UiText.StringResource(R.string.profile_account_sync_failed),
                    vm.uiState.value.statusMessage,
                )
            } finally {
                collector.cancel()
                vmScope.cancel()
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `updateProfile validates bio limit and sends only changed fields while preserving status`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val vmScope = CoroutineScope(SupervisorJob() + dispatcher)
            val capturedRequests = mutableListOf<UpdateUserProfileRequest>()
            val vm = createEditableProfileViewModel(vmScope, dispatcher, capturedRequests)
            val collector = vmScope.launch { vm.uiState.collect {} }
            try {
                advanceUntilIdle()
                val baseDraft =
                    EditProfileDraft(
                        name = "Alex Rivera",
                        bio = "Initial bio",
                        company = "LitHub Labs",
                        location = "San Francisco",
                        blog = "https://arivera.dev",
                        twitterUsername = "arivera",
                    )

                vm.updateProfile(baseDraft.copy(bio = "x".repeat(161)))
                advanceUntilIdle()
                assertTrue(capturedRequests.isEmpty())
                assertNotNull(vm.uiState.value.profileEditError)

                var updatedCallback = false
                vm.updateProfile(
                    baseDraft.copy(bio = "Updated bio", location = "Seattle", twitterUsername = "@arivera_dev"),
                ) { updatedCallback = true }
                advanceUntilIdle()

                assertTrue(updatedCallback)
                assertNull(vm.uiState.value.profileEditError)
                val req = capturedRequests.single()
                assertNull(req.name)
                assertEquals("Updated bio", req.bio)
                assertNull(req.company)
                assertEquals("Seattle", req.location)
                assertNull(req.blog)
                assertEquals("arivera_dev", req.twitterUsername)
                assertEquals(
                    "Updated bio",
                    vm.uiState.value.profileDetail
                        ?.bio,
                )
                assertEquals(
                    "Focused",
                    vm.uiState.value.profileDetail
                        ?.status
                        ?.message,
                )
            } finally {
                collector.cancel()
                vmScope.cancel()
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `updateProfile surfaces clear user-scope permission error on forbidden response`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val vmScope = CoroutineScope(SupervisorJob() + dispatcher)
            val vm = createEditableProfileViewModel(vmScope, dispatcher, failWithForbidden = true)
            val collector = vmScope.launch { vm.uiState.collect {} }
            try {
                advanceUntilIdle()
                vm.updateProfile(EditProfileDraft(name = "Alex R.", bio = "Initial bio"))
                advanceUntilIdle()
                assertTrue(
                    vm.uiState.value.profileEditError
                        ?.contains("user", ignoreCase = true) == true,
                )
            } finally {
                collector.cancel()
                vmScope.cancel()
            }
        }

    private fun createEditableProfileViewModel(
        vmScope: CoroutineScope,
        dispatcher: CoroutineDispatcher,
        capturedRequests: MutableList<UpdateUserProfileRequest> = mutableListOf(),
        failWithForbidden: Boolean = false,
    ): ProfileViewModel {
        val user = GitHubUser(login = "arivera", name = "Alex Rivera", avatarUrl = "https://example/a.png")
        val initialDetail =
            UserProfileDetail(
                login = "arivera",
                name = "Alex Rivera",
                avatarUrl = "https://example/a.png",
                bio = "Initial bio",
                company = "LitHub Labs",
                location = "San Francisco",
                blog = "https://arivera.dev",
                twitterUsername = "arivera",
                status = UserStatus(emoji = "💻", message = "Focused", indicatesLimitedAvailability = true),
            )
        val fakeRepo =
            FakeProfileRepository(userProfileProvider = { Result.success(initialDetail) }).apply {
                updateProfileProvider = { req ->
                    capturedRequests += req
                    if (failWithForbidden) {
                        Result.failure(GitHubErrorException(GitHubError.Forbidden))
                    } else {
                        Result.success(
                            initialDetail.copy(
                                name = req.name ?: initialDetail.name,
                                bio = req.bio ?: initialDetail.bio,
                                company = req.company ?: initialDetail.company,
                                location = req.location ?: initialDetail.location,
                                blog = req.blog ?: initialDetail.blog,
                                twitterUsername = req.twitterUsername ?: initialDetail.twitterUsername,
                                status = null,
                            ),
                        )
                    }
                }
            }
        return createViewModel(
            scope = vmScope,
            authRepository = FakeAuthRepository(initialState = AuthState.SignedIn(user)),
            fakeRepo = fakeRepo,
            prefsAdapter = FakePreferencesAdapter(initialUser = user),
            computeDispatcher = dispatcher,
        )
    }
}
