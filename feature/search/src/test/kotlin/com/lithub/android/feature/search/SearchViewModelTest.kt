package com.lithub.android.feature.search

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.CommentReaction
import com.lithub.android.core.model.CommitDetail
import com.lithub.android.core.model.CommitSearchResult
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.CreateRepoRequest
import com.lithub.android.core.model.CreatedIssue
import com.lithub.android.core.model.CreatedRepo
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.IssuePrSortOption
import com.lithub.android.core.model.IssuePrStateFilter
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.PullRequestReviewThread
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoContentItem
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.RepoWatchState
import com.lithub.android.core.model.SearchHistoryEntry
import com.lithub.android.core.model.SearchScope
import com.lithub.android.core.model.SimpleUser
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.TimelineComment
import com.lithub.android.core.model.TopicSearchItem
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.core.model.UserSummary
import com.lithub.android.core.model.WorkflowJobItem
import com.lithub.android.core.model.WorkflowSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchViewModelTest {
    @Test
    fun buildQualifiedIssuePrQuery_appendsQualifierWithoutDuplicating() {
        assertEquals("compose", buildQualifiedIssuePrQuery("compose", IssuePrStateFilter.ALL))
        assertEquals("compose is:open", buildQualifiedIssuePrQuery("compose", IssuePrStateFilter.OPEN))
        assertEquals("compose is:closed", buildQualifiedIssuePrQuery("compose", IssuePrStateFilter.CLOSED))
        assertEquals("compose is:open", buildQualifiedIssuePrQuery("compose is:open", IssuePrStateFilter.OPEN))
        assertEquals("compose is:closed", buildQualifiedIssuePrQuery("compose is:closed", IssuePrStateFilter.OPEN))
        assertEquals("compose state:open", buildQualifiedIssuePrQuery("compose state:open", IssuePrStateFilter.CLOSED))
        assertEquals("compose -is:closed", buildQualifiedIssuePrQuery("compose -is:closed", IssuePrStateFilter.OPEN))
        assertEquals("", buildQualifiedIssuePrQuery("   ", IssuePrStateFilter.OPEN))
    }

    @Test
    fun buildQualifiedUserQuery_appendsTypeOrgWithoutDuplicating() {
        assertEquals("google", buildQualifiedUserQuery("google", organizationsOnly = false))
        assertEquals("google type:org", buildQualifiedUserQuery("google", organizationsOnly = true))
        assertEquals("google type:org", buildQualifiedUserQuery("google type:org", organizationsOnly = true))
        assertEquals("google type:user", buildQualifiedUserQuery("google type:user", organizationsOnly = true))
        assertEquals("", buildQualifiedUserQuery("  ", organizationsOnly = true))
    }

    @Test
    fun commitSearchAndPagination_loadsPagesAndDeduplicates() =
        runBlocking {
            val repo = FakeSearchRepository()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm = SearchViewModel.createForTest(repo, testScope, searchDebounceMs = 0L)
                vm.selectScope(SearchScope.COMMITS)
                vm.submitQuery("fix crash")
                awaitIdle { !vm.uiState.value.isLoading && vm.uiState.value.hasSearched }

                val page1State = vm.uiState.value
                assertEquals(SearchScope.COMMITS, page1State.activeScope)
                assertEquals(1, page1State.commits.size)
                assertEquals("abcdef1", page1State.commits[0].shortSha)
                assertEquals(1, page1State.currentPage)
                assertTrue(page1State.hasNextPage)

                vm.loadNextPage()
                awaitIdle { !vm.uiState.value.isLoadingMore && vm.uiState.value.currentPage == 2 }

                val page2State = vm.uiState.value
                assertEquals(2, page2State.commits.size)
                assertEquals(2, page2State.currentPage)
                assertFalse(page2State.hasNextPage)
                assertNull(page2State.loadMoreError)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun issueFiltersAndSort_passQualifiedQueryAndSortToRepository() =
        runBlocking {
            val repo = FakeSearchRepository()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm = SearchViewModel.createForTest(repo, testScope, searchDebounceMs = 0L)
                vm.selectScope(SearchScope.ISSUES)
                vm.submitQuery("navigation")
                awaitIdle { !vm.uiState.value.isLoading && vm.uiState.value.hasSearched }
                assertEquals("navigation", repo.lastIssueQuery)
                assertNull(repo.lastIssueSort)

                vm.selectIssuePrStateFilter(IssuePrStateFilter.OPEN)
                awaitIdle { !vm.uiState.value.isLoading && repo.lastIssueQuery == "navigation is:open" }
                assertEquals("navigation is:open", repo.lastIssueQuery)

                vm.selectIssuePrSort(IssuePrSortOption.MOST_COMMENTED)
                awaitIdle { !vm.uiState.value.isLoading && repo.lastIssueSort == "comments" }
                assertEquals("comments", repo.lastIssueSort)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun usersOrganizationsOnlyFilter_appendsTypeOrgQualifier() =
        runBlocking {
            val repo = FakeSearchRepository()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm = SearchViewModel.createForTest(repo, testScope, searchDebounceMs = 0L)
                vm.selectScope(SearchScope.USERS)
                vm.submitQuery("android")
                awaitIdle { !vm.uiState.value.isLoading && vm.uiState.value.hasSearched }
                assertEquals("android", repo.lastUserQuery)

                vm.toggleOrganizationsOnly()
                awaitIdle { !vm.uiState.value.isLoading && repo.lastUserQuery == "android type:org" }
                assertTrue(vm.uiState.value.organizationsOnly)
                assertEquals("android type:org", repo.lastUserQuery)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun searchHistory_observesRecordsDeletesClearsAndRestoresScope() =
        runBlocking {
            val repo = FakeSearchRepository()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm = SearchViewModel.createForTest(repo, testScope, searchDebounceMs = 0L)
                vm.selectScope(SearchScope.PULL_REQUESTS)
                vm.submitQuery("compose")
                awaitIdle {
                    vm.uiState.value.searchHistory
                        .isNotEmpty()
                }

                val entry =
                    vm.uiState.value.searchHistory
                        .first()
                assertEquals("compose", entry.query)
                assertEquals(SearchScope.PULL_REQUESTS.name, entry.scope)

                vm.clearQuery()
                vm.selectScope(SearchScope.REPOSITORIES)
                vm.selectHistoryEntry(entry)
                awaitIdle {
                    vm.query.value == "compose" && vm.uiState.value.activeScope == SearchScope.PULL_REQUESTS
                }
                assertEquals(SearchScope.PULL_REQUESTS, vm.uiState.value.activeScope)

                val refreshedId =
                    vm.uiState.value.searchHistory
                        .first()
                        .id
                vm.deleteSearchHistory(refreshedId)
                awaitIdle {
                    vm.uiState.value.searchHistory
                        .isEmpty()
                }
                assertTrue(
                    vm.uiState.value.searchHistory
                        .isEmpty(),
                )

                vm.submitQuery("kotlin")
                awaitIdle { vm.uiState.value.searchHistory.size == 1 }
                vm.clearSearchHistory()
                awaitIdle {
                    vm.uiState.value.searchHistory
                        .isEmpty()
                }
                assertTrue(
                    vm.uiState.value.searchHistory
                        .isEmpty(),
                )
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun allScopesPaginationAndLoadMoreErrorRecovery() =
        runBlocking {
            val repo = FakeSearchRepository()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm = SearchViewModel.createForTest(repo, testScope, searchDebounceMs = 0L)

                // Repositories page 1 -> page 2
                vm.submitQuery("lithub")
                awaitIdle { !vm.uiState.value.isLoading && vm.uiState.value.repos.size == 1 }
                assertEquals(1, vm.uiState.value.currentPage)
                assertTrue(vm.uiState.value.hasNextPage)

                repo.failNextRepoPage = true
                vm.loadNextPage()
                awaitIdle { !vm.uiState.value.isLoadingMore && vm.uiState.value.loadMoreError != null }
                assertEquals(1, vm.uiState.value.repos.size)
                assertTrue(vm.uiState.value.loadMoreError != null)

                // Retry loadNextPage succeeds and appends page 2
                vm.loadNextPage()
                awaitIdle { !vm.uiState.value.isLoadingMore && vm.uiState.value.repos.size == 2 }
                assertEquals(2, vm.uiState.value.currentPage)
                assertFalse(vm.uiState.value.hasNextPage)
                assertNull(vm.uiState.value.loadMoreError)

                // Code scope pagination
                vm.selectScope(SearchScope.CODE)
                awaitIdle { !vm.uiState.value.isLoading && vm.uiState.value.codeMatches.size == 1 }
                vm.loadNextPage()
                awaitIdle { !vm.uiState.value.isLoadingMore && vm.uiState.value.codeMatches.size == 2 }
                assertEquals(2, vm.uiState.value.currentPage)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun usersPagination_appendsAndDeduplicatesByLogin() =
        runBlocking {
            val repo = FakeSearchRepository()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm = SearchViewModel.createForTest(repo, testScope, searchDebounceMs = 0L)
                vm.selectScope(SearchScope.USERS)
                vm.submitQuery("android")
                awaitIdle { !vm.uiState.value.isLoading && vm.uiState.value.hasSearched }

                val page1State = vm.uiState.value
                assertEquals(listOf("org-1"), page1State.users.map { it.login })
                assertEquals(1, page1State.currentPage)
                assertTrue(page1State.hasNextPage)

                vm.loadNextPage()
                awaitIdle { !vm.uiState.value.isLoadingMore && vm.uiState.value.currentPage == 2 }

                val page2State = vm.uiState.value
                assertEquals(listOf("org-1", "org-2"), page2State.users.map { it.login })
                assertEquals(2, page2State.currentPage)
                assertFalse(page2State.hasNextPage)
                assertNull(page2State.error)
                assertNull(page2State.loadMoreError)
                assertTrue(page2State.hasSearched)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun issuesPagination_mapsAppendsAndDeduplicatesById() =
        runBlocking {
            val repo = FakeSearchRepository()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm = SearchViewModel.createForTest(repo, testScope, searchDebounceMs = 0L)
                vm.selectScope(SearchScope.ISSUES)
                vm.submitQuery("navigation")
                awaitIdle { !vm.uiState.value.isLoading && vm.uiState.value.hasSearched }

                val page1State = vm.uiState.value
                assertEquals(listOf("issue-1"), page1State.issues.map { it.id })
                assertEquals(1, page1State.currentPage)
                assertTrue(page1State.hasNextPage)

                vm.loadNextPage()
                awaitIdle { !vm.uiState.value.isLoadingMore && vm.uiState.value.currentPage == 2 }

                val page2State = vm.uiState.value
                assertEquals(listOf("issue-1", "issue-2"), page2State.issues.map { it.id })
                assertEquals(2, page2State.currentPage)
                assertFalse(page2State.hasNextPage)
                assertNull(page2State.error)
                assertNull(page2State.loadMoreError)
                assertTrue(page2State.hasSearched)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun pullRequestsPagination_mapsAppendsDeduplicatesAndPreservesExistingOnEmptyPage() =
        runBlocking {
            val repo = FakeSearchRepository()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm = SearchViewModel.createForTest(repo, testScope, searchDebounceMs = 0L)
                vm.selectScope(SearchScope.PULL_REQUESTS)
                vm.submitQuery("compose")
                awaitIdle { !vm.uiState.value.isLoading && vm.uiState.value.hasSearched }

                val page1State = vm.uiState.value
                assertEquals(listOf("pr-1"), page1State.pullRequests.map { it.id })
                assertEquals(1, page1State.currentPage)
                assertTrue(page1State.hasNextPage)

                vm.loadNextPage()
                awaitIdle { !vm.uiState.value.isLoadingMore && vm.uiState.value.currentPage == 2 }

                val page2State = vm.uiState.value
                assertEquals(listOf("pr-1", "pr-2"), page2State.pullRequests.map { it.id })
                assertEquals(2, page2State.currentPage)
                assertFalse(page2State.hasNextPage)
                assertNull(page2State.error)
                assertNull(page2State.loadMoreError)
                assertTrue(page2State.hasSearched)

                // Verify empty incoming page on append keeps existing items unchanged
                repo.returnEmptyNextPrPage = true
                vm.submitQuery("compose-empty")
                awaitIdle { !vm.uiState.value.isLoading && vm.uiState.value.currentPage == 1 }
                assertEquals(
                    listOf("pr-1"),
                    vm.uiState.value.pullRequests
                        .map { it.id },
                )

                vm.loadNextPage()
                awaitIdle { !vm.uiState.value.isLoadingMore && vm.uiState.value.currentPage == 2 }
                assertEquals(
                    listOf("pr-1"),
                    vm.uiState.value.pullRequests
                        .map { it.id },
                )
                assertFalse(vm.uiState.value.hasNextPage)
                assertNull(vm.uiState.value.loadMoreError)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun buildTrendingQuery_formatsDefaultAndTopicQueries() {
        assertEquals(SearchViewModel.TRENDING_QUERY, buildTrendingQuery(null))
        val kotlinTopic = ExploreTopicsCatalog.all.first { it.id == "kotlin" }
        assertEquals("language:kotlin stars:>300", buildTrendingQuery(kotlinTopic))
        val androidTopic = ExploreTopicsCatalog.all.first { it.id == "android" }
        assertEquals("topic:android stars:>300", buildTrendingQuery(androidTopic))
    }

    @Test
    fun selectExploreTopic_filtersTrendingAndTogglesBackToAll() =
        runBlocking {
            val repo = FakeSearchRepository()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm = SearchViewModel.createForTest(repo, testScope, searchDebounceMs = 0L)
                awaitIdle { !vm.uiState.value.isTrendingLoading }
                assertNull(vm.uiState.value.selectedExploreTopic)
                assertEquals(SearchViewModel.TRENDING_QUERY, repo.lastTrendingQuery)

                val rustTopic = ExploreTopicsCatalog.all.first { it.id == "rust" }
                vm.selectExploreTopic(rustTopic)
                awaitIdle {
                    !vm.uiState.value.isTrendingLoading &&
                        vm.uiState.value.selectedExploreTopic
                            ?.id == "rust"
                }
                assertEquals(rustTopic, vm.uiState.value.selectedExploreTopic)
                assertEquals("language:rust stars:>300", repo.lastTrendingQuery)

                // Tapping the same topic toggles back to All and hits fresh cache with 0 extra calls
                val callsBeforeToggleBack = repo.repoPagedCallCount
                vm.selectExploreTopic(rustTopic)
                awaitIdle { !vm.uiState.value.isTrendingLoading && vm.uiState.value.selectedExploreTopic == null }
                assertNull(vm.uiState.value.selectedExploreTopic)
                assertEquals(callsBeforeToggleBack, repo.repoPagedCallCount)

                // Switching trending sort passes stars sort
                vm.selectTrendingSort(TrendingSortOption.TOP_STARRED)
                awaitIdle { !vm.uiState.value.isTrendingLoading && repo.lastTrendingSort == "stars" }
                assertEquals(TrendingSortOption.TOP_STARRED, vm.uiState.value.trendingSort)
                assertEquals("stars", repo.lastTrendingSort)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun trendingCache_reusesFreshStaleAndRefreshesExplicitly() =
        runBlocking {
            val repo = FakeSearchRepository()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            var clockMs = 1_000L
            try {
                val vm =
                    SearchViewModel.createForTest(
                        repository = repo,
                        scope = testScope,
                        searchDebounceMs = 0L,
                        nowMs = { clockMs },
                    )
                awaitIdle { !vm.uiState.value.isTrendingLoading }
                assertEquals(1, repo.repoPagedCallCount)

                // Cold miss for Rust topic triggers a fetch
                val rustTopic = ExploreTopicsCatalog.all.first { it.id == "rust" }
                vm.selectExploreTopic(rustTopic)
                awaitIdle {
                    !vm.uiState.value.isTrendingLoading &&
                        vm.uiState.value.selectedExploreTopic
                            ?.id == "rust"
                }
                assertEquals(2, repo.repoPagedCallCount)

                // Fresh hit for All (within 3 min TTL) -> 0 extra network calls
                clockMs += 60_000L
                vm.selectExploreTopic(null)
                assertNull(vm.uiState.value.selectedExploreTopic)
                assertFalse(vm.uiState.value.isTrendingLoading)
                assertEquals(2, repo.repoPagedCallCount)
                assertEquals(1, vm.uiState.value.trendingRepos.size)

                // Stale hit for Rust (past 3 min TTL) -> keeps cached items visible & refreshes silently
                clockMs += SearchViewModel.TRENDING_CACHE_TTL_MS
                vm.selectExploreTopic(rustTopic)
                awaitIdle { repo.repoPagedCallCount == 3 }
                assertEquals(rustTopic, vm.uiState.value.selectedExploreTopic)
                assertFalse(vm.uiState.value.isTrendingLoading)
                assertEquals(1, vm.uiState.value.trendingRepos.size)

                // Explicit retry bypasses TTL while keeping items visible
                vm.retryTrending()
                awaitIdle { repo.repoPagedCallCount == 4 }
                assertFalse(vm.uiState.value.isTrendingLoading)
                assertEquals(1, vm.uiState.value.trendingRepos.size)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun trendingPagination_loadsNextPageHandlesErrorAndResetsOnTopicChange() =
        runBlocking {
            val repo = FakeSearchRepository()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm = SearchViewModel.createForTest(repo, testScope, searchDebounceMs = 0L)
                awaitIdle { !vm.uiState.value.isTrendingLoading }
                assertEquals(1, vm.uiState.value.trendingRepos.size)
                assertEquals(1, vm.uiState.value.trendingPagination.currentPage)
                assertTrue(vm.uiState.value.trendingPagination.hasNextPage)

                // Fail page 2 first and verify error state preserves page 1 results
                repo.failNextRepoPage = true
                vm.loadMoreTrendingRepos()
                awaitIdle {
                    !vm.uiState.value.trendingPagination.isLoadingMore &&
                        vm.uiState.value.trendingPagination.loadMoreError != null
                }
                assertEquals(1, vm.uiState.value.trendingRepos.size)
                assertTrue(vm.uiState.value.trendingPagination.hasNextPage)

                // Retry page 2 succeeds and appends distinct repo
                vm.loadMoreTrendingRepos()
                awaitIdle {
                    !vm.uiState.value.trendingPagination.isLoadingMore &&
                        vm.uiState.value.trendingRepos.size == 2
                }
                assertEquals(
                    listOf("repo-1", "repo-2"),
                    vm.uiState.value.trendingRepos
                        .map { it.id },
                )
                assertEquals(2, vm.uiState.value.trendingPagination.currentPage)
                assertFalse(vm.uiState.value.trendingPagination.hasNextPage)
                assertNull(vm.uiState.value.trendingPagination.loadMoreError)

                // Switching topic resets trending pagination back to page 1
                val kotlinTopic = ExploreTopicsCatalog.all.first { it.id == "kotlin" }
                vm.selectExploreTopic(kotlinTopic)
                awaitIdle {
                    !vm.uiState.value.isTrendingLoading &&
                        vm.uiState.value.selectedExploreTopic
                            ?.id == "kotlin"
                }
                assertEquals(1, vm.uiState.value.trendingRepos.size)
                assertEquals(1, vm.uiState.value.trendingPagination.currentPage)
                assertTrue(vm.uiState.value.trendingPagination.hasNextPage)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun searchQueryParser_normalizesColonFreeQualifiersSafely() {
        val parsed = SearchQueryParser.parse("repo square/okhttp lang kt is open stars 1000 cache")
        assertEquals(
            "repo:square/okhttp language:kotlin is:open stars:>=1000 cache",
            parsed.normalizedQuery,
        )
        assertEquals(4, parsed.qualifiers.size)
        assertEquals("square" to "okhttp", parsed.directRepoTarget)
        assertEquals("cache", parsed.freeText)

        // Negation without colon
        val negated = SearchQueryParser.parse("-is closed -lang java compose")
        assertEquals("-is:closed -language:java compose", negated.normalizedQuery)

        // Safety guard: natural language phrases must NOT be falsely rewritten
        val natural = SearchQueryParser.parse("repo manager is great for android")
        assertEquals("repo manager is great for android", natural.normalizedQuery)
        assertTrue(natural.qualifiers.isEmpty())

        // Direct user target via @handle
        val userJump = SearchQueryParser.parse("@torvalds")
        assertEquals("torvalds", userJump.directUserTarget)
    }

    @Test
    fun searchQueryParser_suggestsWithoutColonAndRemovesQualifier() {
        val prefixSuggestions = SearchQueryParser.suggest("rep", SearchScope.REPOSITORIES)
        assertTrue(prefixSuggestions.any { it.insertText == "repo:" })

        val colonFreeValueSuggestions = SearchQueryParser.suggest("lang ko", SearchScope.REPOSITORIES)
        assertTrue(colonFreeValueSuggestions.any { it.insertText == "language:kotlin" })

        val repoValueSuggestions =
            SearchQueryParser.suggest(
                rawQuery = "repo ",
                activeScope = SearchScope.REPOSITORIES,
                recentRepoSlugs = listOf("square/okhttp", "JetBrains/kotlin"),
            )
        assertTrue(repoValueSuggestions.any { it.insertText == "repo:square/okhttp" })

        val parsed = SearchQueryParser.parse("org google lang kotlin compose")
        val afterRemove = SearchQueryParser.removeQualifier(parsed.rawQuery, parsed.qualifiers.first())
        assertEquals("lang kotlin compose", afterRemove)
    }

    @Test
    fun submitColonFreeQuery_sendsNormalizedQueryToRepository() =
        runBlocking {
            val repo = FakeSearchRepository()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm = SearchViewModel.createForTest(repo, testScope, searchDebounceMs = 0L)
                vm.submitQuery("repo square/okhttp lang kt cache")
                awaitIdle { !vm.uiState.value.isLoading && vm.uiState.value.hasSearched }
                assertEquals("repo:square/okhttp language:kotlin cache", repo.lastRepoPagedQuery)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun liveGitHubTopics_loadsFeaturedSearchesAnyTopicAndSupportsCustomSlug() =
        runBlocking {
            val repo = FakeSearchRepository()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm = SearchViewModel.createForTest(repo, testScope, searchDebounceMs = 0L)
                awaitIdle {
                    !vm.uiState.value.isTopicsLoading &&
                        vm.uiState.value.featuredTopics
                            .any { it.id == "docker" }
                }
                assertEquals(SearchViewModel.FEATURED_TOPICS_QUERY, repo.lastTopicsQuery)
                assertTrue(
                    vm.uiState.value.featuredTopics
                        .any { it.id == "docker" },
                )
                assertTrue(vm.uiState.value.hasMoreTopics)

                // Search live GitHub topics
                vm.onTopicSearchQueryChange("wayland")
                awaitIdle {
                    !vm.uiState.value.isTopicsLoading &&
                        vm.uiState.value.topicCatalogItems
                            .any { it.id == "wayland" }
                }
                assertEquals("wayland", repo.lastTopicsQuery)
                assertEquals(
                    UiText.DynamicString("Wayland"),
                    vm.uiState.value.topicCatalogItems
                        .first()
                        .label,
                )

                // Select custom slug directly
                vm.selectCustomTopicSlug("Jetpack Compose")
                awaitIdle {
                    vm.uiState.value.selectedExploreTopic
                        ?.id == "jetpack-compose"
                }
                assertEquals(
                    "topic:jetpack-compose",
                    vm.uiState.value.selectedExploreTopic
                        ?.query,
                )
                assertEquals("topic:jetpack-compose stars:>300", repo.lastTrendingQuery)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun searchQueryParser_normalizesUserQualifierVariantsAndFullWidthColon() {
        assertEquals("aaa user:bbb", SearchQueryParser.parse("aaa user:bbb").normalizedQuery)
        assertEquals("user:bbb aaa", SearchQueryParser.parse("user:bbb aaa").normalizedQuery)
        assertEquals("aaa user:bbb", SearchQueryParser.parse("aaa user bbb").normalizedQuery)
        assertEquals("aaa user:bbb", SearchQueryParser.parse("aaa user:@bbb").normalizedQuery)
        assertEquals("aaa user:bbb", SearchQueryParser.parse("aaa user：bbb").normalizedQuery)
        assertEquals("aaa user:bbb", SearchQueryParser.parse("aaa owner:bbb").normalizedQuery)
        assertEquals("aaa user:bbb", SearchQueryParser.parse("aaa owner:@bbb").normalizedQuery)
        assertEquals("aaa user:bbb", SearchQueryParser.parse("aaa user:\"bbb\"").normalizedQuery)
        assertEquals("博客 user:xihale", SearchQueryParser.parse("博客 user：xihale").normalizedQuery)
        assertEquals("aaa user:bbb", SearchQueryParser.parse("aaa user:bbb user:bbb").normalizedQuery)
        assertEquals(
            "repo:square/okhttp cache",
            SearchQueryParser.parse("repo:https://github.com/square/okhttp/ cache").normalizedQuery,
        )

        val scoped = SearchQueryParser.parse("aaa user:bbb")
        assertEquals("aaa", scoped.freeText)
        assertEquals(1, scoped.qualifiers.size)
        assertEquals("user", scoped.qualifiers.first().key)
        assertEquals("bbb", scoped.qualifiers.first().value)
        assertNull(scoped.directUserTarget)
    }

    @Test
    fun searchQueryParser_detectsIncompleteTrailingQualifierAndSuggestsRecentOwners() {
        assertTrue(SearchQueryParser.hasIncompleteTrailingQualifier("user:"))
        assertTrue(SearchQueryParser.hasIncompleteTrailingQualifier("aaa user:"))
        assertTrue(SearchQueryParser.hasIncompleteTrailingQualifier("aaa user："))
        assertTrue(SearchQueryParser.hasIncompleteTrailingQualifier("aaa repo:"))
        assertFalse(SearchQueryParser.hasIncompleteTrailingQualifier("aaa user:bbb"))
        assertFalse(SearchQueryParser.hasIncompleteTrailingQualifier("aaa"))
        assertFalse(SearchQueryParser.hasIncompleteTrailingQualifier("aaa foo:"))

        val ownerSuggestions =
            SearchQueryParser.suggest(
                rawQuery = "aaa user:b",
                activeScope = SearchScope.REPOSITORIES,
                recentOwners = listOf("bbb", "android", "square"),
            )
        assertTrue(ownerSuggestions.any { it.insertText == "user:bbb" })
        assertFalse(ownerSuggestions.any { it.insertText == "user:square" })

        val fullWidthSuggestions =
            SearchQueryParser.suggest(
                rawQuery = "aaa user：",
                activeScope = SearchScope.REPOSITORIES,
                recentOwners = listOf("xihale", "google"),
            )
        assertTrue(fullWidthSuggestions.any { it.insertText == "user:xihale" })
    }

    @Test
    fun searchViewModel_skipsIncompleteTrailingQualifierAndSupportsLazyDiscovery() =
        runBlocking {
            val repo = FakeSearchRepository()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm =
                    SearchViewModel.createForTest(
                        repository = repo,
                        scope = testScope,
                        searchDebounceMs = 0L,
                        autoLoadDiscovery = false,
                    )
                assertNull(repo.lastTrendingQuery)
                assertNull(repo.lastTopicsQuery)

                vm.onQueryChange("aaa user:")
                delay(30)
                assertNull(repo.lastRepoPagedQuery)
                assertTrue(
                    vm.uiState.value.searchHistory
                        .isEmpty(),
                )

                vm.onQueryChange("aaa user:@bbb")
                awaitIdle { !vm.uiState.value.isLoading && repo.lastRepoPagedQuery == "aaa user:bbb" }
                assertEquals("aaa user:bbb", repo.lastRepoPagedQuery)
                // Typing/debouncing alone must NOT pollute search history
                assertTrue(
                    vm.uiState.value.searchHistory
                        .isEmpty(),
                )

                // Clicking a result records the current normalized search
                vm.recordCurrentSearchHistory()
                awaitIdle {
                    vm.uiState.value.searchHistory
                        .isNotEmpty()
                }
                assertEquals(
                    "aaa user:bbb",
                    vm.uiState.value.searchHistory
                        .firstOrNull()
                        ?.query,
                )

                vm.ensureDiscoveryLoaded()
                awaitIdle { repo.lastTrendingQuery != null && repo.lastTopicsQuery != null }
                assertEquals(SearchViewModel.TRENDING_QUERY, repo.lastTrendingQuery)
                assertEquals(SearchViewModel.FEATURED_TOPICS_QUERY, repo.lastTopicsQuery)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun searchQueryParser_supportsShortOperatorsAndSymbolSuggestions() {
        // Symbol shorthands: @owner, #topic, >count(k/m), *.ext
        assertEquals("aaa user:bbb", SearchQueryParser.parse("aaa @bbb").normalizedQuery)
        assertEquals("aaa -user:bbb", SearchQueryParser.parse("aaa -@bbb").normalizedQuery)
        assertEquals("user:torvalds", SearchQueryParser.parse("@torvalds").normalizedQuery)
        assertEquals("torvalds", SearchQueryParser.parse("@torvalds").directUserTarget)
        assertEquals("topic:android", SearchQueryParser.parse("#android").normalizedQuery)
        assertEquals("fix #123", SearchQueryParser.parse("fix #123").normalizedQuery)
        assertEquals("kotlin stars:>1000", SearchQueryParser.parse("kotlin >1k").normalizedQuery)
        assertEquals("kotlin stars:>=1500", SearchQueryParser.parse("kotlin >=1.5k").normalizedQuery)
        assertEquals("compose stars:>2000000", SearchQueryParser.parse("compose >2m").normalizedQuery)
        assertEquals("extension:kt flow", SearchQueryParser.parse("*.kt flow").normalizedQuery)
        assertEquals("email a@b.com", SearchQueryParser.parse("email a@b.com").normalizedQuery)
        assertEquals("\"@literal\"", SearchQueryParser.parse("\"@literal\"").normalizedQuery)

        // Short colon aliases work with ':' and '：'
        assertEquals(
            "repo:square/okhttp language:kotlin stars:>5000",
            SearchQueryParser.parse("r:square/okhttp l:kt s:>5k").normalizedQuery,
        )
        assertEquals(
            "user:xihale topic:compose author:octocat label:bug path:src/main extension:rs",
            SearchQueryParser.parse("u:xihale t:compose by:octocat lbl:bug p:src/main e:rs").normalizedQuery,
        )
        assertEquals("user:xihale", SearchQueryParser.parse("u：xihale").normalizedQuery)

        // Safety guard: single-letter words without ':' must NOT be rewritten
        assertEquals("l kotlin u bob s 100", SearchQueryParser.parse("l kotlin u bob s 100").normalizedQuery)
        assertTrue(SearchQueryParser.parse("l kotlin u bob s 100").qualifiers.isEmpty())

        // Incomplete symbol prefixes are blocked from auto-search
        assertTrue(SearchQueryParser.hasIncompleteTrailingQualifier("@"))
        assertTrue(SearchQueryParser.hasIncompleteTrailingQualifier("aaa @"))
        assertTrue(SearchQueryParser.hasIncompleteTrailingQualifier("#"))
        assertTrue(SearchQueryParser.hasIncompleteTrailingQualifier("*."))

        // Live suggestions for @, #, *.
        val atSuggestions =
            SearchQueryParser.suggest(
                rawQuery = "aaa @x",
                activeScope = SearchScope.REPOSITORIES,
                recentOwners = listOf("xihale", "google"),
            )
        assertTrue(atSuggestions.any { it.insertText == "@xihale" })

        val hashSuggestions = SearchQueryParser.suggest("#an", SearchScope.REPOSITORIES)
        assertTrue(hashSuggestions.any { it.insertText == "#android" })

        val extSuggestions = SearchQueryParser.suggest("*.k", SearchScope.CODE)
        assertTrue(extSuggestions.any { it.insertText == "*.kt" })
    }

    @Test
    fun explorePullToRefreshFailure_preservesCachedReposAndExposesTrendingError() =
        runBlocking {
            val repo = FakeSearchRepository()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm = SearchViewModel.createForTest(repo, testScope, searchDebounceMs = 0L)
                vm.ensureDiscoveryLoaded()
                awaitIdle {
                    !vm.uiState.value.isTrendingLoading &&
                        vm.uiState.value.trendingRepos
                            .isNotEmpty()
                }
                assertEquals(1, vm.uiState.value.trendingRepos.size)
                assertNull(vm.uiState.value.trendingError)

                repo.failNextRepoCall = true
                vm.retryTrending()
                awaitIdle { vm.uiState.value.trendingError != null }

                val failedState = vm.uiState.value
                assertEquals(1, failedState.trendingRepos.size)
                assertEquals(GitHubError.Unknown, failedState.trendingError)
                assertFalse(failedState.isTrendingLoading)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun featuredTopicsPaginationFailure_exposesTopicsErrorAndRetriesPagination() =
        runBlocking {
            val repo = FakeSearchRepository()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm = SearchViewModel.createForTest(repo, testScope, searchDebounceMs = 0L)
                vm.ensureDiscoveryLoaded()
                awaitIdle { !vm.uiState.value.isTopicsLoading && vm.uiState.value.hasMoreTopics }
                assertTrue(
                    vm.uiState.value.topicCatalogItems
                        .isNotEmpty(),
                )
                assertNull(vm.uiState.value.topicsError)

                repo.failNextTopicsPage = 2
                vm.loadMoreTopics()
                awaitIdle { !vm.uiState.value.isLoadingMoreTopics && vm.uiState.value.topicsError != null }

                val failedState = vm.uiState.value
                assertEquals(GitHubError.Unknown, failedState.topicsError)
                assertTrue(failedState.topicCatalogItems.isNotEmpty())
                assertTrue(failedState.hasMoreTopics)

                vm.retryTopics()
                awaitIdle {
                    !vm.uiState.value.isLoadingMoreTopics &&
                        vm.uiState.value.topicsError == null &&
                        !vm.uiState.value.hasMoreTopics
                }

                val recoveredState = vm.uiState.value
                assertNull(recoveredState.topicsError)
                assertFalse(recoveredState.hasMoreTopics)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun onQueryChange_repeatedNonBlankTypingDoesNotEmitUiStateBeforeDebounce_whileBlankTransitionsFlipHasQuery() =
        runBlocking {
            val repo = FakeSearchRepository()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm =
                    SearchViewModel.createForTest(
                        repository = repo,
                        scope = testScope,
                        searchDebounceMs = SearchViewModel.SEARCH_DEBOUNCE_MS,
                        autoLoadDiscovery = false,
                    )
                val uiEmissions = mutableListOf<SearchUiState>()
                val collectorJob = testScope.launch { vm.uiState.collect { uiEmissions += it } }

                assertEquals(1, uiEmissions.size)
                assertFalse(vm.uiState.value.hasQuery)
                assertEquals("", vm.query.value)

                // Blank -> non-blank flips hasQuery once
                vm.onQueryChange("k")
                assertEquals("k", vm.query.value)
                assertTrue(vm.uiState.value.hasQuery)
                assertEquals(2, uiEmissions.size)

                // Repeated non-blank keystrokes during debounce must not emit new uiState copies
                vm.onQueryChange("ko")
                vm.onQueryChange("kot")
                vm.onQueryChange("kotl")
                vm.onQueryChange("kotlin")
                assertEquals("kotlin", vm.query.value)
                assertEquals(2, uiEmissions.size)
                assertNull(repo.lastRepoPagedQuery)

                // Clearing to whitespace flips hasQuery back to false and cancels the pending search
                vm.onQueryChange("   ")
                assertEquals("   ", vm.query.value)
                assertFalse(vm.uiState.value.hasQuery)
                assertFalse(vm.uiState.value.isLoading)
                assertFalse(vm.uiState.value.hasSearched)
                assertEquals("", vm.uiState.value.lastExecutedQuery)
                assertEquals(3, uiEmissions.size)

                // Repeated whitespace keystrokes also do not emit additional uiState values
                vm.onQueryChange("")
                assertEquals("", vm.query.value)
                assertEquals(3, uiEmissions.size)

                delay(SearchViewModel.SEARCH_DEBOUNCE_MS + 80L)
                assertNull(repo.lastRepoPagedQuery)

                // Typing and waiting past debounce executes search and updates lastExecutedQuery
                vm.onQueryChange("compose")
                assertEquals(4, uiEmissions.size)
                awaitIdle { !vm.uiState.value.isLoading && vm.uiState.value.hasSearched }
                assertEquals("compose", vm.uiState.value.lastExecutedQuery)
                assertEquals("compose", repo.lastRepoPagedQuery)

                collectorJob.cancel()
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun onTopicSearchQueryChange_repeatedNonBlankTypingDoesNotEmitUiStateBeforeDebounce() =
        runBlocking {
            val repo = FakeSearchRepository()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm =
                    SearchViewModel.createForTest(
                        repository = repo,
                        scope = testScope,
                        searchDebounceMs = SearchViewModel.SEARCH_DEBOUNCE_MS,
                        autoLoadDiscovery = false,
                    )
                val uiEmissions = mutableListOf<SearchUiState>()
                val collectorJob = testScope.launch { vm.uiState.collect { uiEmissions += it } }

                assertEquals(1, uiEmissions.size)
                assertEquals("", vm.topicSearchQuery.value)

                vm.onTopicSearchQueryChange("w")
                vm.onTopicSearchQueryChange("wa")
                vm.onTopicSearchQueryChange("way")
                vm.onTopicSearchQueryChange("wayland")

                assertEquals("wayland", vm.topicSearchQuery.value)
                assertEquals(1, uiEmissions.size)
                assertNull(repo.lastTopicsQuery)

                awaitIdle {
                    !vm.uiState.value.isTopicsLoading &&
                        vm.uiState.value.topicCatalogItems
                            .any { it.id == "wayland" }
                }
                assertEquals("wayland", repo.lastTopicsQuery)

                collectorJob.cancel()
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun resolveIncompleteTrailingQualifier_resolvesQuickOperatorsAndSyntaxBuilders() {
        val cases =
            listOf(
                "@" to ("user" to "@torvalds"),
                "#" to ("topic" to "#android"),
                "*." to ("extension" to "*.kt"),
                "r:" to ("repo" to "r:owner/name"),
                "u:" to ("user" to "u:torvalds"),
                "l:" to ("language" to "l:kotlin"),
                "s:" to ("stars" to "s:>1k"),
                "by:" to ("author" to "by:octocat"),
                "repo:" to ("repo" to "repo:owner/name"),
                "aaa user：" to ("user" to "user:torvalds"),
            )
        for ((query, expected) in cases) {
            val prompt = SearchQueryParser.resolveIncompleteTrailingQualifier(query)
            assertEquals("Expected canonicalKey for $query", expected.first, prompt?.canonicalKey)
            assertEquals("Expected fullExample for $query", expected.second, prompt?.fullExample)
        }
        assertNull(SearchQueryParser.resolveIncompleteTrailingQualifier(""))
        assertNull(SearchQueryParser.resolveIncompleteTrailingQualifier("kotlin"))
        assertNull(SearchQueryParser.resolveIncompleteTrailingQualifier("repo:xihale/lithub"))
        assertNull(SearchQueryParser.resolveIncompleteTrailingQualifier("foo:"))
    }

    @Test
    fun onQueryChange_incompleteQualifierKeepsFocusGateOpenAndSkipsSearchUntilCompleted() =
        runBlocking {
            val repo = FakeSearchRepository()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm =
                    SearchViewModel.createForTest(
                        repository = repo,
                        scope = testScope,
                        searchDebounceMs = 0L,
                        autoLoadDiscovery = false,
                    )

                vm.onQueryChange("r:")
                delay(20)
                assertTrue(vm.uiState.value.hasQuery)
                assertFalse(vm.uiState.value.isSearchableQuery)
                assertEquals(
                    "r:",
                    vm.uiState.value.incompleteQualifierPrompt
                        ?.token,
                )
                assertEquals(
                    "r:owner/name",
                    vm.uiState.value.incompleteQualifierPrompt
                        ?.fullExample,
                )
                assertNull(repo.lastRepoPagedQuery)

                vm.onQueryChange("r:xihale/lithub")
                awaitIdle { !vm.uiState.value.isLoading && vm.uiState.value.hasSearched }
                assertTrue(vm.uiState.value.isSearchableQuery)
                assertNull(vm.uiState.value.incompleteQualifierPrompt)
                assertEquals("repo:xihale/lithub", repo.lastRepoPagedQuery)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun issuePrStateFilter_twoWaySyncsWithInlineQualifiersAndRewritesConflicts() =
        runBlocking {
            val repo = FakeSearchRepository()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm =
                    SearchViewModel.createForTest(
                        repository = repo,
                        scope = testScope,
                        searchDebounceMs = 0L,
                        autoLoadDiscovery = false,
                    )
                vm.selectScope(SearchScope.ISSUES)

                // Typing inline qualifier updates chip state in the same update
                vm.onQueryChange("crash is:closed")
                assertEquals(IssuePrStateFilter.CLOSED, vm.uiState.value.issuePrStateFilter)
                assertNull(vm.uiState.value.issuePrStateInlineOverride)
                awaitIdle { !vm.uiState.value.isLoading && repo.lastIssueQuery == "crash is:closed" }
                assertEquals("crash is:closed", repo.lastIssueQuery)

                // Typing state:open updates chip state to OPEN
                vm.onQueryChange("crash state:open")
                assertEquals(IssuePrStateFilter.OPEN, vm.uiState.value.issuePrStateFilter)
                awaitIdle { !vm.uiState.value.isLoading && repo.lastIssueQuery == "crash is:open" }

                // Tapping Closed chip rewrites conflicting inline qualifier and executes updated query
                vm.selectIssuePrStateFilter(IssuePrStateFilter.CLOSED)
                assertEquals("crash is:closed", vm.query.value)
                assertEquals(IssuePrStateFilter.CLOSED, vm.uiState.value.issuePrStateFilter)
                awaitIdle { !vm.uiState.value.isLoading && repo.lastIssueQuery == "crash is:closed" }
                assertEquals("crash is:closed", repo.lastIssueQuery)

                // Tapping All chip removes conflicting inline qualifier
                vm.selectIssuePrStateFilter(IssuePrStateFilter.ALL)
                assertEquals("crash", vm.query.value)
                assertEquals(IssuePrStateFilter.ALL, vm.uiState.value.issuePrStateFilter)
                awaitIdle { !vm.uiState.value.isLoading && repo.lastIssueQuery == "crash" }
                assertEquals("crash", repo.lastIssueQuery)

                // Manually deleting inline qualifier resets synced chip to ALL
                vm.onQueryChange("crash is:open")
                assertEquals(IssuePrStateFilter.OPEN, vm.uiState.value.issuePrStateFilter)
                vm.onQueryChange("crash")
                assertEquals(IssuePrStateFilter.ALL, vm.uiState.value.issuePrStateFilter)
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun userTypeFilter_twoWaySyncsWithInlineQualifiersAndRewritesConflicts() =
        runBlocking {
            val repo = FakeSearchRepository()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm =
                    SearchViewModel.createForTest(
                        repository = repo,
                        scope = testScope,
                        searchDebounceMs = 0L,
                        autoLoadDiscovery = false,
                    )
                vm.selectScope(SearchScope.USERS)

                vm.onQueryChange("google type:org")
                assertTrue(vm.uiState.value.organizationsOnly)
                assertNull(vm.uiState.value.userTypeInlineOverride)
                awaitIdle { !vm.uiState.value.isLoading && repo.lastUserQuery == "google type:org" }

                // Toggling off removes type:org from the query
                vm.toggleOrganizationsOnly()
                assertEquals("google", vm.query.value)
                assertFalse(vm.uiState.value.organizationsOnly)
                awaitIdle { !vm.uiState.value.isLoading && repo.lastUserQuery == "google" }

                // Inline type:user syncs chip off, toggling on rewrites to type:org
                vm.onQueryChange("torvalds type:user")
                assertFalse(vm.uiState.value.organizationsOnly)
                assertNull(vm.uiState.value.userTypeInlineOverride)
                vm.toggleOrganizationsOnly()
                assertEquals("torvalds type:org", vm.query.value)
                assertTrue(vm.uiState.value.organizationsOnly)
                awaitIdle { !vm.uiState.value.isLoading && repo.lastUserQuery == "torvalds type:org" }
            } finally {
                testScope.cancel()
            }
        }

    @Test
    fun unmappableInlineQualifiers_clearChipHighlightsShowOverrideAndReplaceOnChipTap() =
        runBlocking {
            val repo = FakeSearchRepository()
            val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            try {
                val vm =
                    SearchViewModel.createForTest(
                        repository = repo,
                        scope = testScope,
                        searchDebounceMs = 0L,
                        autoLoadDiscovery = false,
                    )

                // Issue/PR unmappable inline qualifiers: is:merged and -is:open
                vm.selectScope(SearchScope.ISSUES)
                vm.selectIssuePrStateFilter(IssuePrStateFilter.OPEN)
                vm.onQueryChange("compose is:merged")
                assertEquals(IssuePrStateFilter.ALL, vm.uiState.value.issuePrStateFilter)
                assertEquals("is:merged", vm.uiState.value.issuePrStateInlineOverride)

                // Tapping All chip clears override and strips is:merged
                vm.selectIssuePrStateFilter(IssuePrStateFilter.ALL)
                assertEquals("compose", vm.query.value)
                assertNull(vm.uiState.value.issuePrStateInlineOverride)
                awaitIdle { !vm.uiState.value.isLoading && repo.lastIssueQuery == "compose" }

                vm.onQueryChange("compose -is:open")
                assertEquals("-is:open", vm.uiState.value.issuePrStateInlineOverride)
                vm.selectIssuePrStateFilter(IssuePrStateFilter.CLOSED)
                assertEquals("compose is:closed", vm.query.value)
                assertNull(vm.uiState.value.issuePrStateInlineOverride)
                assertEquals(IssuePrStateFilter.CLOSED, vm.uiState.value.issuePrStateFilter)
                awaitIdle { !vm.uiState.value.isLoading && repo.lastIssueQuery == "compose is:closed" }

                // Users unmappable inline qualifier: -type:org
                vm.selectScope(SearchScope.USERS)
                vm.toggleOrganizationsOnly()
                assertTrue(vm.uiState.value.organizationsOnly)
                vm.onQueryChange("kotlin -type:org")
                assertFalse(vm.uiState.value.organizationsOnly)
                assertEquals("-type:org", vm.uiState.value.userTypeInlineOverride)

                // Tapping Organizations only replaces -type:org with type:org
                vm.toggleOrganizationsOnly()
                assertEquals("kotlin type:org", vm.query.value)
                assertTrue(vm.uiState.value.organizationsOnly)
                assertNull(vm.uiState.value.userTypeInlineOverride)
                awaitIdle { !vm.uiState.value.isLoading && repo.lastUserQuery == "kotlin type:org" }
            } finally {
                testScope.cancel()
            }
        }

    private suspend fun awaitIdle(predicate: () -> Boolean) {
        repeat(50) {
            if (predicate()) return
            delay(10)
        }
    }
}

private class FakeSearchRepository : LitHubRepository {
    private val historyFlow = MutableStateFlow<List<SearchHistoryEntry>>(emptyList())
    private var nextHistoryId = 1L

    var lastTrendingQuery: String? = null
    var lastTrendingSort: String? = null
    var lastTopicsQuery: String? = null
    var lastRepoPagedQuery: String? = null
    var lastUserQuery: String? = null
    var lastIssueQuery: String? = null
    var lastIssueSort: String? = null
    var failNextRepoPage: Boolean = false
    var failNextRepoCall: Boolean = false
    var failNextTopicsPage: Int? = null
    var returnEmptyNextPrPage: Boolean = false
    var repoPagedCallCount: Int = 0

    override suspend fun getRepoForksPaged(
        owner: String,
        repo: String,
        sort: String,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<RepoSummary>> =
        Result.success(PagedResult(items = emptyList(), page = page, hasNextPage = false))

    override suspend fun searchTopicsPaged(
        query: String,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<TopicSearchItem>> {
        lastTopicsQuery = query
        if (failNextTopicsPage == page) {
            failNextTopicsPage = null
            return Result.failure(IllegalStateException("Network timeout"))
        }
        val items =
            if (query == SearchViewModel.FEATURED_TOPICS_QUERY) {
                listOf(
                    TopicSearchItem(
                        name = "docker",
                        displayName = "Docker",
                        shortDescription = "Containers for building and shipping apps",
                        featured = true,
                        curated = true,
                    ),
                    TopicSearchItem(
                        name = "kotlin",
                        displayName = "Kotlin",
                        shortDescription = "Concise multiplatform language",
                        featured = true,
                        curated = true,
                    ),
                )
            } else {
                listOf(
                    TopicSearchItem(
                        name = query.lowercase(),
                        displayName = query.replaceFirstChar { it.uppercase() },
                        shortDescription = "Live GitHub topic for $query",
                        featured = false,
                        curated = true,
                    ),
                )
            }
        return Result.success(PagedResult(items = items, page = page, hasNextPage = page < 2))
    }

    override suspend fun searchReposPaged(
        query: String,
        sort: String?,
        order: String?,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<RepoSummary>> {
        repoPagedCallCount += 1
        lastRepoPagedQuery = query
        lastTrendingQuery = query
        lastTrendingSort = sort
        if (failNextRepoCall) {
            failNextRepoCall = false
            return Result.failure(IllegalStateException("Network timeout"))
        }
        if (failNextRepoPage && page > 1) {
            failNextRepoPage = false
            return Result.failure(IllegalStateException("Network timeout"))
        }
        return Result.success(
            PagedResult(
                items =
                    listOf(
                        RepoSummary(
                            id = "repo-$page",
                            owner = "octocat",
                            name = "repo-$page",
                            description = "desc",
                            primaryLanguage = "Kotlin",
                            languageColorHex = 0xFFA97BFFL,
                            starsCount = 100,
                            forksCount = 10,
                            openIssuesCount = 2,
                            openPrsCount = 1,
                            updatedAtRelative = "1h ago",
                        ),
                    ),
                page = page,
                hasNextPage = page < 2,
            ),
        )
    }

    override suspend fun searchUsersPaged(
        query: String,
        sort: String?,
        order: String?,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<UserSummary>> {
        lastUserQuery = query
        val type = if (query.contains("type:org")) "Organization" else "User"
        val items =
            if (page == 1) {
                listOf(
                    UserSummary(
                        login = "org-1",
                        avatarUrl = "",
                        type = type,
                    ),
                )
            } else {
                listOf(
                    // Overlap page-1 login to verify deduplication
                    UserSummary(
                        login = "org-1",
                        avatarUrl = "",
                        type = type,
                    ),
                    UserSummary(
                        login = "org-$page",
                        avatarUrl = "",
                        type = type,
                    ),
                )
            }
        return Result.success(
            PagedResult(
                items = items,
                page = page,
                hasNextPage = page < 2,
            ),
        )
    }

    override suspend fun searchIssuesPaged(
        query: String,
        sort: String?,
        order: String?,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<IssueSummary>> {
        lastIssueQuery = query
        lastIssueSort = sort
        val items =
            if (page == 1) {
                listOf(
                    IssueSummary(
                        id = "issue-1",
                        owner = "lithub",
                        repo = "android",
                        number = 1,
                        title = "Issue 1",
                        state = "OPEN",
                        author = "alice",
                    ),
                )
            } else {
                listOf(
                    // Overlap page-1 issue to verify deduplication after mapping
                    IssueSummary(
                        id = "issue-1",
                        owner = "lithub",
                        repo = "android",
                        number = 1,
                        title = "Issue 1",
                        state = "OPEN",
                        author = "alice",
                    ),
                    IssueSummary(
                        id = "issue-$page",
                        owner = "lithub",
                        repo = "android",
                        number = page,
                        title = "Issue $page",
                        state = "OPEN",
                        author = "alice",
                    ),
                )
            }
        return Result.success(
            PagedResult(
                items = items,
                page = page,
                hasNextPage = page < 2,
            ),
        )
    }

    override suspend fun searchPullRequestsPaged(
        query: String,
        sort: String?,
        order: String?,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<IssueSummary>> {
        val items =
            when {
                page == 1 ->
                    listOf(
                        IssueSummary(
                            id = "pr-1",
                            owner = "lithub",
                            repo = "android",
                            number = 101,
                            title = "PR 1",
                            state = "OPEN",
                            author = "bob",
                            isPullRequest = true,
                        ),
                    )
                returnEmptyNextPrPage -> {
                    returnEmptyNextPrPage = false
                    emptyList()
                }
                else ->
                    listOf(
                        // Overlap page-1 PR to verify deduplication after mapping
                        IssueSummary(
                            id = "pr-1",
                            owner = "lithub",
                            repo = "android",
                            number = 101,
                            title = "PR 1",
                            state = "OPEN",
                            author = "bob",
                            isPullRequest = true,
                        ),
                        IssueSummary(
                            id = "pr-$page",
                            owner = "lithub",
                            repo = "android",
                            number = 100 + page,
                            title = "PR $page",
                            state = "OPEN",
                            author = "bob",
                            isPullRequest = true,
                        ),
                    )
            }
        return Result.success(
            PagedResult(
                items = items,
                page = page,
                hasNextPage = page < 2,
            ),
        )
    }

    override suspend fun searchCodePaged(
        query: String,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<CodeSearchMatch>> =
        Result.success(
            PagedResult(
                items =
                    listOf(
                        CodeSearchMatch(
                            id = "code-$page",
                            repoFullName = "lithub/android",
                            filePath = "src/File$page.kt",
                            lineNumber = page,
                            matchedLine = "fun search()",
                            matchToken = "search",
                            language = "Kotlin",
                        ),
                    ),
                page = page,
                hasNextPage = page < 2,
            ),
        )

    override suspend fun searchCommitsPaged(
        query: String,
        sort: String?,
        order: String?,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<CommitSearchResult>> =
        Result.success(
            PagedResult(
                items =
                    if (page == 1) {
                        listOf(
                            CommitSearchResult(
                                sha = "abcdef1234567890",
                                message = "Fix crash on pagination\n\nDetails",
                                repoFullName = "lithub/android",
                                authorName = "Alice",
                                authorLogin = "alice",
                                committedAt = "2026-12-18T00:00:00Z",
                            ),
                        )
                    } else {
                        listOf(
                            // Overlap first commit to verify deduplication
                            CommitSearchResult(
                                sha = "abcdef1234567890",
                                message = "Fix crash on pagination",
                                repoFullName = "lithub/android",
                                authorName = "Alice",
                                authorLogin = "alice",
                            ),
                            CommitSearchResult(
                                sha = "1234567abcdef890",
                                message = "Add commit search",
                                repoFullName = "lithub/android",
                                authorName = "Bob",
                                authorLogin = "bob",
                            ),
                        )
                    },
                page = page,
                hasNextPage = page < 2,
            ),
        )

    override fun observeSearchHistory(limit: Int): Flow<List<SearchHistoryEntry>> = historyFlow

    override suspend fun recordSearchHistory(
        query: String,
        scope: String,
    ) {
        val current =
            historyFlow.value.filterNot {
                it.query.equals(query, ignoreCase = true) && it.scope.equals(scope, ignoreCase = true)
            }
        val entry =
            SearchHistoryEntry(
                id = nextHistoryId++,
                query = query,
                scope = scope,
                updatedAtMs = System.currentTimeMillis(),
            )
        historyFlow.value = listOf(entry) + current
    }

    override suspend fun deleteSearchHistory(id: Long) {
        historyFlow.value = historyFlow.value.filterNot { it.id == id }
    }

    override suspend fun clearSearchHistory() {
        historyFlow.value = emptyList()
    }

    // --- Unused LitHubRepository members ---
    override fun observeAllRepos(): Flow<List<RepoSummary>> = flowOf(emptyList())

    override fun observeRepo(
        owner: String,
        name: String,
    ): Flow<RepoSummary?> = flowOf(null)

    override fun observeActivePullRequests(): Flow<List<PullRequestDetail>> = flowOf(emptyList())

    override fun observePullRequest(
        repoFullName: String,
        number: Int,
    ): Flow<PullRequestDetail?> = flowOf(null)

    override fun observeNotifications(): Flow<List<NotificationItem>> = flowOf(emptyList())

    override fun observeDiffFiles(
        repoFullName: String,
        prNumber: Int,
    ): Flow<List<DiffFile>> = flowOf(emptyList())

    override fun observeActivityEvents(): Flow<List<ActivityEvent>> = flowOf(emptyList())

    override suspend fun getRepoOverview(
        owner: String,
        name: String,
    ): RepoSummary? = null

    override suspend fun getPullRequestDetail(
        repoFullName: String,
        number: Int,
    ): PullRequestDetail? = null

    override suspend fun getDiffFiles(
        repoFullName: String,
        number: Int,
    ): List<DiffFile> = emptyList()

    override suspend fun setThemeMode(mode: ThemeMode) {}

    override suspend fun setCodeTheme(theme: CodeTheme) {}

    override suspend fun toggleStar(
        owner: String,
        name: String,
    ) {}

    override suspend fun toggleNotificationSaved(notificationId: String) {}

    override suspend fun markNotificationReadResult(notificationId: String): Result<Unit> = Result.success(Unit)

    override suspend fun markAllNotificationsRead(): Result<Unit> = Result.success(Unit)

    override suspend fun toggleDiffFileViewed(
        repoFullName: String,
        prNumber: Int,
        filePath: String,
    ) {}

    override suspend fun postPullRequestComment(
        repoFullName: String,
        prNumber: Int,
        body: String,
    ): Result<TimelineComment> = TODO()

    override suspend fun submitPullRequestReview(
        repoFullName: String,
        prNumber: Int,
        event: String,
        body: String,
    ): Result<Unit> = TODO()

    override suspend fun mergePullRequest(
        repoFullName: String,
        prNumber: Int,
        mergeMethod: String,
        commitTitle: String?,
        commitMessage: String?,
    ): Result<Unit> = TODO()

    override suspend fun createIssue(
        owner: String,
        repo: String,
        title: String,
        body: String,
        labels: List<String>,
        assignees: List<String>,
        milestone: Int?,
    ): Result<CreatedIssue> = TODO()

    override suspend fun getRepoDirectoryContents(
        owner: String,
        repo: String,
        path: String,
        ref: String?,
    ): Result<List<RepoContentItem>> = TODO()

    override suspend fun getRepoFileContent(
        owner: String,
        repo: String,
        path: String,
        ref: String?,
    ): Result<CodeFile> = TODO()

    override suspend fun refreshAll(): Result<Unit> = Result.success(Unit)

    override suspend fun clearLocalData() {}

    override suspend fun getUserProfile(username: String): Result<UserProfileDetail> = TODO()

    override suspend fun getUserPublicEvents(
        username: String,
        isOrganization: Boolean,
    ): Result<List<GitHubEventItem>> = TODO()

    override suspend fun getUserContributionCalendar(username: String): Result<ContributionCalendar> = TODO()

    override suspend fun getReceivedEvents(username: String?): Result<List<GitHubEventItem>> = TODO()

    override suspend fun getUserGists(
        username: String,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<GistSummary>> = TODO()

    override suspend fun getGistDetail(gistId: String): Result<GistSummary> = TODO()

    override suspend fun followUser(username: String): Result<Unit> = TODO()

    override suspend fun unfollowUser(username: String): Result<Unit> = TODO()

    override suspend fun createRepository(request: CreateRepoRequest): Result<CreatedRepo> = TODO()

    override suspend fun getRepoBranches(
        owner: String,
        repo: String,
    ): Result<List<RepoBranchItem>> = TODO()

    override suspend fun getRepoTags(
        owner: String,
        repo: String,
    ): Result<List<RepoBranchItem>> = TODO()

    override suspend fun getCommitDetail(
        owner: String,
        repo: String,
        sha: String,
    ): Result<CommitDetail> = TODO()

    override suspend fun getWorkflowRunJobs(
        owner: String,
        name: String,
        runId: Long,
    ): Result<List<WorkflowJobItem>> = TODO()

    override suspend fun getWorkflowJobLogs(
        owner: String,
        name: String,
        jobId: Long,
    ): Result<String> = TODO()

    override suspend fun getRepoContributors(
        owner: String,
        repo: String,
    ): Result<List<UserSummary>> = TODO()

    override suspend fun getRepoStargazers(
        owner: String,
        repo: String,
    ): Result<List<UserSummary>> = TODO()

    override suspend fun setRepoWatchState(
        owner: String,
        repo: String,
        state: RepoWatchState,
    ): Result<RepoWatchState> = TODO()

    override suspend fun forkRepository(
        owner: String,
        repo: String,
    ): Result<RepoSummary> = TODO()

    override suspend fun getRepoIssues(
        owner: String,
        repo: String,
        state: String,
        includePullRequests: Boolean,
    ): Result<List<IssueSummary>> = TODO()

    override suspend fun getIssueDetail(
        owner: String,
        repo: String,
        number: Int,
    ): Result<IssueDetail> = TODO()

    override suspend fun updateIssue(
        owner: String,
        repo: String,
        number: Int,
        title: String?,
        body: String?,
        state: String?,
        stateReason: String?,
        assignees: List<String>?,
        milestone: Int?,
    ): Result<IssueDetail> = TODO()

    override suspend fun postIssueComment(
        owner: String,
        repo: String,
        number: Int,
        body: String,
    ): Result<TimelineComment> = TODO()

    override suspend fun getIssueReactions(
        owner: String,
        repo: String,
        number: Int,
    ): Result<List<CommentReaction>> = TODO()

    override suspend fun toggleIssueReaction(
        owner: String,
        repo: String,
        number: Int,
        content: String,
    ): Result<Boolean> = TODO()

    override suspend fun updatePullRequest(
        repoFullName: String,
        prNumber: Int,
        title: String?,
        body: String?,
        state: String?,
    ): Result<PullRequestDetail> = TODO()

    override suspend fun getPullRequestCommits(
        repoFullName: String,
        prNumber: Int,
    ): Result<List<CommitSummary>> = TODO()

    override suspend fun getRepoLabels(
        owner: String,
        repo: String,
    ): Result<List<RepoLabel>> = TODO()

    override suspend fun getRepoAssignees(
        owner: String,
        repo: String,
    ): Result<List<SimpleUser>> = TODO()

    override suspend fun getRepoMilestones(
        owner: String,
        repo: String,
        state: String,
    ): Result<List<RepoMilestone>> = TODO()

    override suspend fun setIssueLabels(
        owner: String,
        repo: String,
        number: Int,
        labels: List<String>,
    ): Result<List<RepoLabel>> = TODO()

    override suspend fun setIssueAssignees(
        owner: String,
        repo: String,
        number: Int,
        assignees: List<String>,
    ): Result<IssueDetail> = TODO()

    override suspend fun setIssueMilestone(
        owner: String,
        repo: String,
        number: Int,
        milestoneNumber: Int?,
    ): Result<IssueDetail> = TODO()

    override suspend fun requestPullRequestReviewers(
        owner: String,
        repo: String,
        pullNumber: Int,
        reviewers: List<String>,
        teamReviewers: List<String>,
    ): Result<Unit> = TODO()

    override suspend fun removePullRequestReviewers(
        owner: String,
        repo: String,
        pullNumber: Int,
        reviewers: List<String>,
        teamReviewers: List<String>,
    ): Result<Unit> = TODO()

    override suspend fun markPullRequestReadyForReview(pullRequestNodeId: String): Result<Unit> = TODO()

    override suspend fun convertPullRequestToDraft(pullRequestNodeId: String): Result<Unit> = TODO()

    override suspend fun getPullRequestReviewThreads(
        owner: String,
        repo: String,
        number: Int,
    ): Result<List<PullRequestReviewThread>> = TODO()

    override suspend fun resolveReviewThread(threadId: String): Result<Unit> = TODO()

    override suspend fun unresolveReviewThread(threadId: String): Result<Unit> = TODO()

    override suspend fun updateIssueComment(
        owner: String,
        repo: String,
        commentId: Long,
        body: String,
    ): Result<TimelineComment> = TODO()

    override suspend fun deleteIssueComment(
        owner: String,
        repo: String,
        commentId: Long,
    ): Result<Unit> = TODO()

    override suspend fun toggleIssueCommentReaction(
        owner: String,
        repo: String,
        commentId: Long,
        content: String,
    ): Result<Boolean> = TODO()

    override suspend fun createPullRequest(
        owner: String,
        repo: String,
        title: String,
        body: String?,
        head: String,
        base: String,
        draft: Boolean,
    ): Result<PullRequestDetail> = TODO()

    override suspend fun rerunWorkflowRun(
        owner: String,
        repo: String,
        runId: Long,
    ): Result<Unit> = TODO()

    override suspend fun rerunWorkflowFailedJobs(
        owner: String,
        repo: String,
        runId: Long,
    ): Result<Unit> = TODO()

    override suspend fun cancelWorkflowRun(
        owner: String,
        repo: String,
        runId: Long,
    ): Result<Unit> = TODO()

    override suspend fun getRepoWorkflows(
        owner: String,
        repo: String,
    ): Result<List<WorkflowSummary>> = TODO()

    override suspend fun dispatchWorkflow(
        owner: String,
        repo: String,
        workflowId: Long,
        ref: String,
        inputs: Map<String, String>,
    ): Result<Unit> = TODO()
}
