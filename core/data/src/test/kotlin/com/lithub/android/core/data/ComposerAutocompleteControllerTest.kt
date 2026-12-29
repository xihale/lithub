package com.lithub.android.core.data

import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.ComposerSuggestionKind
import com.lithub.android.core.model.ComposerTriggerKind
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.SimpleUser
import com.lithub.android.core.model.UserSummary
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger

class ComposerAutocompleteControllerTest {
    @Test
    fun mentionTrigger_prioritizesParticipantsOverAssigneesAndContributors_andDeduplicates() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val repo =
                    fakeRepository(
                        assignees =
                            listOf(
                                SimpleUser(login = "alice"),
                                SimpleUser(login = "bob"),
                            ),
                        contributors =
                            listOf(
                                UserSummary(login = "charlie", avatarUrl = "", bio = ""),
                                UserSummary(login = "Alice", avatarUrl = "", bio = ""),
                            ),
                    )
                val controller =
                    ComposerAutocompleteController(
                        repository = repo,
                        scope = scope,
                        debounceMs = 300L,
                    )
                controller.bindRepo("xihale", "lithub")
                controller.seedParticipants(listOf(SimpleUser(login = "alice")))

                controller.onTriggerChanged(ComposerTriggerKind.MENTION, "")
                delay(50L)

                val logins =
                    controller.state.value.suggestions
                        .map { it.insertToken }
                assertEquals(listOf("@alice", "@bob", "@charlie"), logins)
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun mentionTrigger_debouncesRemoteFallbackAndCancelsSupersededQueries() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            try {
                val searchCalls = AtomicInteger(0)
                val lastQuery = mutableListOf<String>()
                val repo =
                    fakeRepository(
                        onSearchUsers = { query ->
                            searchCalls.incrementAndGet()
                            synchronized(lastQuery) { lastQuery.add(query) }
                            PagedResult(
                                items = listOf(UserSummary(login = "octocat", avatarUrl = "", bio = "GitHub mascot")),
                                page = 1,
                                hasNextPage = false,
                            )
                        },
                    )
                val controller =
                    ComposerAutocompleteController(
                        repository = repo,
                        scope = scope,
                        debounceMs = 300L,
                    )
                controller.bindRepo("xihale", "lithub")

                controller.onTriggerChanged(ComposerTriggerKind.MENTION, "oc")
                delay(100L)
                assertEquals(0, searchCalls.get())

                controller.onTriggerChanged(ComposerTriggerKind.MENTION, "octo")
                delay(150L)
                assertEquals(0, searchCalls.get())

                delay(250L)
                assertEquals(1, searchCalls.get())
                assertEquals(listOf("octo"), synchronized(lastQuery) { lastQuery.toList() })
                assertTrue(
                    controller.state.value.suggestions
                        .any { it.insertToken == "@octocat" },
                )
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun referenceTrigger_seedsCachedIssuesAndPrs_andFallsBackToRepoSearch() =
        runBlocking {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            try {
                val searchCalls = AtomicInteger(0)
                val capturedFilters = mutableListOf<Pair<Boolean?, Int>>()
                val repo =
                    fakeRepository(
                        onSearchRepoIssues = { query, isPullRequest, perPage ->
                            searchCalls.incrementAndGet()
                            synchronized(capturedFilters) { capturedFilters.add(isPullRequest to perPage) }
                            PagedResult(
                                items =
                                    listOf(
                                        IssueSummary(
                                            id = "issue-99",
                                            owner = "xihale",
                                            repo = "lithub",
                                            number = 99,
                                            title = "Remote search match for $query",
                                            state = "OPEN",
                                            author = "octocat",
                                        ),
                                    ),
                                page = 1,
                                hasNextPage = false,
                            )
                        },
                    )
                val controller =
                    ComposerAutocompleteController(
                        repository = repo,
                        scope = scope,
                        debounceMs = 300L,
                    )
                controller.bindRepo("xihale", "lithub")
                controller.seedReferences(
                    issues =
                        listOf(
                            IssueSummary(
                                id = "issue-12",
                                owner = "xihale",
                                repo = "lithub",
                                number = 12,
                                title = "Composer bug",
                                state = "OPEN",
                                author = "alice",
                            ),
                        ),
                    pullRequests =
                        listOf(
                            PullRequestDetail(
                                id = "pr-34",
                                repoFullName = "xihale/lithub",
                                number = 34,
                                title = "Shared composer PR",
                                body = "",
                                authorLogin = "bob",
                                state = PrState.OPEN,
                                sourceBranch = "feat",
                                targetBranch = "main",
                                createdAtRelative = "1h",
                                additions = 10,
                                deletions = 2,
                                changedFilesCount = 1,
                                checks = PrCheckSummary(0, 0, CheckStatus.entries.first()),
                            ),
                        ),
                )

                controller.onTriggerChanged(ComposerTriggerKind.REFERENCE, "composer")
                val immediate = controller.state.value.suggestions
                assertEquals(listOf("#12", "#34"), immediate.map { it.insertToken })
                assertEquals(ComposerSuggestionKind.ISSUE, immediate[0].kind)
                assertEquals(ComposerSuggestionKind.PULL_REQUEST, immediate[1].kind)

                delay(400L)
                assertEquals(1, searchCalls.get())
                assertEquals(listOf(null to 8), synchronized(capturedFilters) { capturedFilters.toList() })
                assertTrue(
                    controller.state.value.suggestions
                        .any { it.insertToken == "#99" },
                )

                controller.onTriggerChanged(null, "")
                assertTrue(
                    controller.state.value.suggestions
                        .isEmpty(),
                )
            } finally {
                scope.cancel()
            }
        }

    @Test
    fun referenceTrigger_fetchesMixedIssuesAndPrsInSingleRequest_andStablePartitionsIssuesBeforePrs() =
        runBlocking {
            val searchCalls = AtomicInteger(0)
            var capturedIsPr: Boolean? = true
            var capturedPerPage = -1
            val repo =
                fakeAsyncRepository(
                    onSearchRepoIssues = { _, _, isPullRequest, _, perPage ->
                        searchCalls.incrementAndGet()
                        capturedIsPr = isPullRequest
                        capturedPerPage = perPage
                        Result.success(
                            paged(
                                testIssue(20, "Remote PR first", isPullRequest = true),
                                testIssue(10, "Remote issue first", isPullRequest = false),
                                testIssue(12, "Duplicate local issue", isPullRequest = false),
                                testIssue(30, "Remote PR second", isPullRequest = true),
                                testIssue(15, "Remote issue second", isPullRequest = false),
                            ),
                        )
                    },
                )
            withController(repo) { controller ->
                controller.seedReferences(issues = listOf(testIssue(12, "Remote local seed", isPullRequest = false)))
                controller.onTriggerChanged(ComposerTriggerKind.REFERENCE, "remote")

                val state =
                    withTimeout(5_000L) {
                        controller.state.first { !it.isLoading && it.suggestions.size == 5 }
                    }
                assertEquals(1, searchCalls.get())
                assertNull(capturedIsPr)
                assertEquals(8, capturedPerPage)
                assertEquals(listOf("#12", "#10", "#15", "#20", "#30"), state.suggestions.map { it.insertToken })
                assertEquals(
                    listOf(
                        ComposerSuggestionKind.ISSUE,
                        ComposerSuggestionKind.ISSUE,
                        ComposerSuggestionKind.ISSUE,
                        ComposerSuggestionKind.PULL_REQUEST,
                        ComposerSuggestionKind.PULL_REQUEST,
                    ),
                    state.suggestions.map { it.kind },
                )
            }
        }

    @Test
    fun referenceTrigger_toleratesSearchFailure_andClearsLoading() =
        runBlocking {
            val repo =
                fakeAsyncRepository(
                    onSearchRepoIssues = { _, _, _, _, _ ->
                        Result.failure(IOException("search failed"))
                    },
                )
            withController(repo) { controller ->
                controller.seedReferences(issues = listOf(testIssue(7, "Local surviving issue", isPullRequest = false)))
                controller.onTriggerChanged(ComposerTriggerKind.REFERENCE, "surviving")
                val state =
                    withTimeout(5_000L) {
                        controller.state.first { !it.isLoading }
                    }
                assertEquals(listOf("#7"), state.suggestions.map { it.insertToken })
                assertFalse(state.isLoading)
            }
        }

    @Test
    fun referenceTrigger_cancelsInFlightSearchOnQueryChange() =
        runBlocking {
            val firstStarted = CompletableDeferred<Unit>()
            val firstCancelled = CompletableDeferred<Unit>()
            val repo =
                fakeAsyncRepository(
                    onSearchRepoIssues = { _, _, _, query, _ ->
                        if (query == "first") {
                            awaitCancelled(firstStarted, firstCancelled)
                        } else {
                            Result.success(
                                paged(
                                    testIssue(2, "Second $query PR", isPullRequest = true),
                                    testIssue(1, "Second $query issue", isPullRequest = false),
                                ),
                            )
                        }
                    },
                )
            withController(repo) { controller ->
                controller.onTriggerChanged(ComposerTriggerKind.REFERENCE, "first")
                withTimeout(5_000L) { firstStarted.await() }
                controller.onTriggerChanged(ComposerTriggerKind.REFERENCE, "second")
                withTimeout(5_000L) { firstCancelled.await() }
                val state =
                    withTimeout(5_000L) {
                        controller.state.first { !it.isLoading && it.suggestions.size == 2 }
                    }
                assertEquals(listOf("#1", "#2"), state.suggestions.map { it.insertToken })
            }
        }

    @Test
    fun referenceTrigger_cancelsInFlightSearchOnBindRepo() =
        runBlocking {
            val searchStarted = CompletableDeferred<Unit>()
            val searchCancelled = CompletableDeferred<Unit>()
            val repo =
                fakeAsyncRepository(
                    onSearchRepoIssues = { _, _, _, _, _ ->
                        awaitCancelled(searchStarted, searchCancelled)
                    },
                )
            withController(repo) { controller ->
                controller.onTriggerChanged(ComposerTriggerKind.REFERENCE, "stale")
                withTimeout(5_000L) { searchStarted.await() }
                controller.bindRepo("xihale", "other-repo")
                withTimeout(5_000L) { searchCancelled.await() }
                assertTrue(
                    controller.state.value.suggestions
                        .isEmpty(),
                )
                assertFalse(controller.state.value.isLoading)
            }
        }

    @Test
    fun mentionTrigger_loadsAssigneesAndContributorsConcurrently_andPreservesPriorityOrder() =
        runBlocking {
            val assigneesStarted = CompletableDeferred<Unit>()
            val contributorsStarted = CompletableDeferred<Unit>()
            val releaseAssignees = CompletableDeferred<Unit>()
            val repo =
                fakeAsyncRepository(
                    onGetRepoAssignees = { _, _ ->
                        assigneesStarted.complete(Unit)
                        contributorsStarted.await()
                        releaseAssignees.await()
                        Result.success(listOf(SimpleUser(login = "bob")))
                    },
                    onGetRepoContributors = { _, _ ->
                        contributorsStarted.complete(Unit)
                        assigneesStarted.await()
                        Result.success(
                            listOf(
                                UserSummary(login = "charlie", avatarUrl = "", bio = ""),
                                UserSummary(login = "bob", avatarUrl = "", bio = ""),
                            ),
                        )
                    },
                )
            withController(repo) { controller ->
                controller.seedParticipants(listOf(SimpleUser(login = "alice")))
                controller.onTriggerChanged(ComposerTriggerKind.MENTION, "")
                withTimeout(5_000L) {
                    assigneesStarted.await()
                    contributorsStarted.await()
                }
                releaseAssignees.complete(Unit)

                val state =
                    withTimeout(5_000L) {
                        controller.state.first { !it.isLoading && it.suggestions.size == 3 }
                    }
                assertEquals(listOf("@alice", "@bob", "@charlie"), state.suggestions.map { it.insertToken })
            }
        }

    @Test
    fun mentionTrigger_toleratesPartialFailureInRepoPeopleLoad_andClearsLoading() =
        runBlocking {
            val assigneesFailRepo =
                fakeAsyncRepository(
                    onGetRepoAssignees = { _, _ -> Result.failure(IOException("assignees failed")) },
                    onGetRepoContributors = { _, _ ->
                        Result.success(listOf(UserSummary(login = "charlie", avatarUrl = "", bio = "")))
                    },
                )
            withController(assigneesFailRepo) { controller ->
                controller.onTriggerChanged(ComposerTriggerKind.MENTION, "")
                val state =
                    withTimeout(5_000L) {
                        controller.state.first { !it.isLoading && it.suggestions.isNotEmpty() }
                    }
                assertEquals(listOf("@charlie"), state.suggestions.map { it.insertToken })
            }

            val contributorsFailRepo =
                fakeAsyncRepository(
                    onGetRepoAssignees = { _, _ -> Result.success(listOf(SimpleUser(login = "bob"))) },
                    onGetRepoContributors = { _, _ -> Result.failure(IOException("contributors failed")) },
                )
            withController(contributorsFailRepo) { controller ->
                controller.onTriggerChanged(ComposerTriggerKind.MENTION, "")
                val state =
                    withTimeout(5_000L) {
                        controller.state.first { !it.isLoading && it.suggestions.isNotEmpty() }
                    }
                assertEquals(listOf("@bob"), state.suggestions.map { it.insertToken })
            }
        }

    @Test
    fun mentionTrigger_bindRepoCancelsInFlightRepoPeopleFetches() =
        runBlocking {
            val assigneesStarted = CompletableDeferred<Unit>()
            val contributorsStarted = CompletableDeferred<Unit>()
            val assigneesCancelled = CompletableDeferred<Unit>()
            val contributorsCancelled = CompletableDeferred<Unit>()
            val repo =
                fakeAsyncRepository(
                    onGetRepoAssignees = { _, repoName ->
                        if (repoName == "lithub") {
                            awaitCancelled(assigneesStarted, assigneesCancelled)
                        } else {
                            Result.success(listOf(SimpleUser(login = "new-assignee")))
                        }
                    },
                    onGetRepoContributors = { _, repoName ->
                        if (repoName == "lithub") {
                            awaitCancelled(contributorsStarted, contributorsCancelled)
                        } else {
                            Result.success(listOf(UserSummary(login = "new-contributor", avatarUrl = "", bio = "")))
                        }
                    },
                )
            withController(repo) { controller ->
                controller.onTriggerChanged(ComposerTriggerKind.MENTION, "")
                withTimeout(5_000L) {
                    assigneesStarted.await()
                    contributorsStarted.await()
                }
                controller.bindRepo("xihale", "other-repo")
                withTimeout(5_000L) {
                    assigneesCancelled.await()
                    contributorsCancelled.await()
                }
                controller.onTriggerChanged(ComposerTriggerKind.MENTION, "")
                val state =
                    withTimeout(5_000L) {
                        controller.state.first { !it.isLoading && it.suggestions.size == 2 }
                    }
                assertEquals(listOf("@new-assignee", "@new-contributor"), state.suggestions.map { it.insertToken })
            }
        }

    private suspend fun withController(
        repository: LitHubRepository,
        block: suspend (ComposerAutocompleteController) -> Unit,
    ) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val controller = ComposerAutocompleteController(repository = repository, scope = scope, debounceMs = 300L)
            controller.bindRepo("xihale", "lithub")
            block(controller)
        } finally {
            scope.cancel()
        }
    }

    private suspend fun awaitCancelled(
        started: CompletableDeferred<Unit>,
        cancelled: CompletableDeferred<Unit>,
    ): Nothing {
        started.complete(Unit)
        try {
            awaitCancellation()
        } finally {
            cancelled.complete(Unit)
        }
    }

    private fun testIssue(
        number: Int,
        title: String,
        isPullRequest: Boolean,
    ): IssueSummary =
        IssueSummary(
            id = if (isPullRequest) "pr-$number" else "issue-$number",
            owner = "xihale",
            repo = "lithub",
            number = number,
            title = title,
            state = "OPEN",
            author = "alice",
            isPullRequest = isPullRequest,
        )

    private fun paged(vararg items: IssueSummary): PagedResult<IssueSummary> =
        PagedResult(items = items.toList(), page = 1, hasNextPage = false)

    private fun fakeAsyncRepository(
        onGetRepoAssignees: suspend (String, String) -> Result<List<SimpleUser>> = { _, _ ->
            Result.success(emptyList())
        },
        onGetRepoContributors: suspend (String, String) -> Result<List<UserSummary>> = { _, _ ->
            Result.success(emptyList())
        },
        onSearchRepoIssues: suspend (String, String, Boolean?, String, Int) -> Result<PagedResult<IssueSummary>> =
            { _, _, _, _, _ -> Result.success(PagedResult(emptyList(), 1, false)) },
    ): LitHubRepository {
        val delegate = fakeRepository()
        return object : LitHubRepository by delegate {
            override suspend fun getRepoAssignees(
                owner: String,
                repo: String,
            ): Result<List<SimpleUser>> = onGetRepoAssignees(owner, repo)

            override suspend fun getRepoContributors(
                owner: String,
                repo: String,
            ): Result<List<UserSummary>> = onGetRepoContributors(owner, repo)

            override suspend fun searchRepoIssuesPaged(
                owner: String,
                repo: String,
                isPullRequest: Boolean?,
                state: String?,
                query: String,
                label: String?,
                author: String?,
                sort: String?,
                page: Int,
                perPage: Int,
            ): Result<PagedResult<IssueSummary>> = onSearchRepoIssues(owner, repo, isPullRequest, query, perPage)
        }
    }

    private fun fakeRepository(
        assignees: List<SimpleUser> = emptyList(),
        contributors: List<UserSummary> = emptyList(),
        repoIssues: List<IssueSummary> = emptyList(),
        onSearchUsers: (String) -> PagedResult<UserSummary> = { PagedResult(emptyList(), 1, false) },
        onSearchRepoIssues: (String, Boolean?, Int) -> PagedResult<IssueSummary> = { _, _, _ ->
            PagedResult(emptyList(), 1, false)
        },
    ): LitHubRepository {
        val fallback =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                throw UnsupportedOperationException("Unexpected call: ${method.name}")
            } as LitHubRepository

        return object : LitHubRepository by fallback {
            override suspend fun getRepoAssignees(
                owner: String,
                repo: String,
            ): Result<List<SimpleUser>> = Result.success(assignees)

            override suspend fun getRepoContributors(
                owner: String,
                repo: String,
            ): Result<List<UserSummary>> = Result.success(contributors)

            override suspend fun getRepoIssues(
                owner: String,
                repo: String,
                state: String,
                includePullRequests: Boolean,
            ): Result<List<IssueSummary>> = Result.success(repoIssues)

            override suspend fun getRepoIssuesPaged(
                owner: String,
                repo: String,
                state: String,
                includePullRequests: Boolean,
                page: Int,
                perPage: Int,
            ): Result<PagedResult<IssueSummary>> =
                Result.success(
                    PagedResult(items = repoIssues, page = page, hasNextPage = false),
                )

            override suspend fun searchUsersPaged(
                query: String,
                sort: String?,
                order: String?,
                page: Int,
                perPage: Int,
            ): Result<PagedResult<UserSummary>> = Result.success(onSearchUsers(query))

            override suspend fun searchRepoIssuesPaged(
                owner: String,
                repo: String,
                isPullRequest: Boolean?,
                state: String?,
                query: String,
                label: String?,
                author: String?,
                sort: String?,
                page: Int,
                perPage: Int,
            ): Result<PagedResult<IssueSummary>> = Result.success(onSearchRepoIssues(query, isPullRequest, perPage))
        }
    }
}
