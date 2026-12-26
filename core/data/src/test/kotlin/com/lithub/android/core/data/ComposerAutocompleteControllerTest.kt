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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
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
                val repo =
                    fakeRepository(
                        onSearchRepoIssues = { query ->
                            searchCalls.incrementAndGet()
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
                assertEquals(2, searchCalls.get())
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

    private fun fakeRepository(
        assignees: List<SimpleUser> = emptyList(),
        contributors: List<UserSummary> = emptyList(),
        repoIssues: List<IssueSummary> = emptyList(),
        onSearchUsers: (String) -> PagedResult<UserSummary> = { PagedResult(emptyList(), 1, false) },
        onSearchRepoIssues: (String) -> PagedResult<IssueSummary> = { PagedResult(emptyList(), 1, false) },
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
                isPullRequest: Boolean,
                state: String?,
                query: String,
                label: String?,
                author: String?,
                sort: String?,
                page: Int,
            ): Result<PagedResult<IssueSummary>> = Result.success(onSearchRepoIssues(query))
        }
    }
}
