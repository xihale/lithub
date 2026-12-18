package com.lithub.android.core.data.cache

import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.CommitDetail
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.ReleaseItem
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoContentItem
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.core.model.UserSummary
import com.lithub.android.core.model.WorkflowRunItem
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Unified, partitioned in-memory cache for LitHubRepository.
 *
 * Each domain partition has its own bounded LRU capacity and TTL so heavy browsing
 * (e.g. code files) never evicts user profiles or repo overviews. Concurrent identical
 * requests are deduplicated via [SingleFlight], and failed network calls gracefully fall
 * back to stale cached entries when available.
 */
@Singleton
class RepositoryMemoryCache internal constructor(
    private val clock: () -> Long,
) {
    @Inject
    constructor() : this(System::currentTimeMillis)

    private val singleFlight = SingleFlight<String>()

    val repoOverviews = TtlLruCache<String, RepoSummary>(maxSize = 40, ttlMs = 2 * MINUTE_MS, clock = clock)
    val repoDirectories = TtlLruCache<String, List<RepoContentItem>>(maxSize = 120, ttlMs = 3 * MINUTE_MS, clock = clock)
    val repoFiles = TtlLruCache<String, CodeFile>(maxSize = 80, ttlMs = 5 * MINUTE_MS, clock = clock)
    val repoBranches = TtlLruCache<String, List<RepoBranchItem>>(maxSize = 40, ttlMs = 3 * MINUTE_MS, clock = clock)
    val repoTags = TtlLruCache<String, List<RepoBranchItem>>(maxSize = 40, ttlMs = 5 * MINUTE_MS, clock = clock)
    val repoCommits = TtlLruCache<String, List<CommitSummary>>(maxSize = 40, ttlMs = 2 * MINUTE_MS, clock = clock)
    val commitDetails = TtlLruCache<String, CommitDetail>(maxSize = 40, ttlMs = 10 * MINUTE_MS, clock = clock)
    val repoReleases = TtlLruCache<String, List<ReleaseItem>>(maxSize = 30, ttlMs = 5 * MINUTE_MS, clock = clock)
    val repoWorkflowRuns = TtlLruCache<String, List<WorkflowRunItem>>(maxSize = 30, ttlMs = 45 * SECOND_MS, clock = clock)
    val repoContributors = TtlLruCache<String, List<UserSummary>>(maxSize = 30, ttlMs = 10 * MINUTE_MS, clock = clock)
    val repoStargazers = TtlLruCache<String, List<UserSummary>>(maxSize = 30, ttlMs = 3 * MINUTE_MS, clock = clock)
    val repoWatchers = TtlLruCache<String, List<UserSummary>>(maxSize = 30, ttlMs = 3 * MINUTE_MS, clock = clock)
    val repoForks = TtlLruCache<String, List<RepoSummary>>(maxSize = 30, ttlMs = 3 * MINUTE_MS, clock = clock)
    val repoIssues = TtlLruCache<String, List<IssueSummary>>(maxSize = 40, ttlMs = MINUTE_MS, clock = clock)
    val repoPullRequests = TtlLruCache<String, List<PullRequestDetail>>(maxSize = 40, ttlMs = MINUTE_MS, clock = clock)
    val issueDetails = TtlLruCache<String, IssueDetail>(maxSize = 40, ttlMs = MINUTE_MS, clock = clock)

    val userProfiles = TtlLruCache<String, UserProfileDetail>(maxSize = 50, ttlMs = 3 * MINUTE_MS, clock = clock)
    val userRepos = TtlLruCache<String, List<RepoSummary>>(maxSize = 40, ttlMs = 2 * MINUTE_MS, clock = clock)
    val userStarred = TtlLruCache<String, List<RepoSummary>>(maxSize = 30, ttlMs = 2 * MINUTE_MS, clock = clock)
    val userSocial = TtlLruCache<String, List<UserSummary>>(maxSize = 40, ttlMs = 3 * MINUTE_MS, clock = clock)
    val userEvents = TtlLruCache<String, List<GitHubEventItem>>(maxSize = 30, ttlMs = MINUTE_MS, clock = clock)
    val receivedEvents = TtlLruCache<String, List<GitHubEventItem>>(maxSize = 10, ttlMs = MINUTE_MS, clock = clock)
    val userGists = TtlLruCache<String, List<GistSummary>>(maxSize = 30, ttlMs = 3 * MINUTE_MS, clock = clock)
    val gistDetails = TtlLruCache<String, GistSummary>(maxSize = 30, ttlMs = 5 * MINUTE_MS, clock = clock)
    val contributionCalendars = TtlLruCache<String, ContributionCalendar>(maxSize = 30, ttlMs = 10 * MINUTE_MS, clock = clock)

    val searchCode = TtlLruCache<String, List<CodeSearchMatch>>(maxSize = 30, ttlMs = 2 * MINUTE_MS, clock = clock)
    val searchRepos = TtlLruCache<String, List<RepoSummary>>(maxSize = 30, ttlMs = 2 * MINUTE_MS, clock = clock)
    val searchUsers = TtlLruCache<String, List<UserSummary>>(maxSize = 30, ttlMs = 2 * MINUTE_MS, clock = clock)

    private val allCaches: List<TtlLruCache<*, *>> = listOf(
        repoOverviews,
        repoDirectories,
        repoFiles,
        repoBranches,
        repoTags,
        repoCommits,
        commitDetails,
        repoReleases,
        repoWorkflowRuns,
        repoContributors,
        repoStargazers,
        repoWatchers,
        repoForks,
        repoIssues,
        repoPullRequests,
        issueDetails,
        userProfiles,
        userRepos,
        userStarred,
        userSocial,
        userEvents,
        receivedEvents,
        userGists,
        gistDetails,
        contributionCalendars,
        searchCode,
        searchRepos,
        searchUsers,
    )

    /**
     * Fetches a [Result]-wrapped resource with TTL memory cache, SingleFlight deduplication,
     * and automatic fallback to stale cached data if the network call fails.
     */
    suspend fun <V : Any> getOrFetchResult(
        namespace: String,
        cache: TtlLruCache<String, V>,
        key: String,
        forceRefresh: Boolean = false,
        fetcher: suspend () -> V,
    ): Result<V> {
        if (!forceRefresh) {
            cache.getFresh(key)?.let { return Result.success(it) }
        }
        return try {
            val value = singleFlight.run("$namespace:$key") {
                if (!forceRefresh) {
                    cache.getFresh(key)?.let { return@run it }
                }
                fetcher().also { cache.put(key, it) }
            }
            Result.success(value)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val stale = if (!forceRefresh) cache.getStale(key) else null
            if (stale != null) {
                Result.success(stale)
            } else {
                Result.failure(t)
            }
        }
    }

    /**
     * Fetches a nullable resource with TTL memory cache, SingleFlight deduplication,
     * and stale fallback if [fetcher] returns null or throws.
     */
    suspend fun <V : Any> getOrFetchNullable(
        namespace: String,
        cache: TtlLruCache<String, V>,
        key: String,
        forceRefresh: Boolean = false,
        fetcher: suspend () -> V?,
    ): V? {
        if (!forceRefresh) {
            cache.getFresh(key)?.let { return it }
        }
        return try {
            val value = singleFlight.run("$namespace:$key") {
                if (!forceRefresh) {
                    cache.getFresh(key)?.let { return@run it }
                }
                fetcher()?.also { cache.put(key, it) }
            }
            value ?: if (!forceRefresh) cache.getStale(key) else null
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            if (!forceRefresh) cache.getStale(key) else null
        }
    }

    fun invalidateRepo(owner: String, name: String) {
        val prefix = "${owner.lowercase()}/${name.lowercase()}"
        val matcher: (String) -> Boolean = { it == prefix || it.startsWith("$prefix:") || it.startsWith("$prefix#") }
        repoOverviews.invalidateIf(matcher)
        repoIssues.invalidateIf(matcher)
        repoPullRequests.invalidateIf(matcher)
        repoWorkflowRuns.invalidateIf(matcher)
        repoStargazers.invalidateIf(matcher)
        repoWatchers.invalidateIf(matcher)
        repoForks.invalidateIf(matcher)
    }

    fun invalidateIssue(owner: String, name: String, number: Int) {
        val repoPrefix = "${owner.lowercase()}/${name.lowercase()}"
        issueDetails.invalidate("$repoPrefix#$number")
        repoIssues.invalidateIf { it == repoPrefix || it.startsWith("$repoPrefix:") }
        repoPullRequests.invalidateIf { it == repoPrefix || it.startsWith("$repoPrefix:") }
    }

    fun invalidateUser(username: String) {
        val prefix = username.lowercase()
        val matcher: (String) -> Boolean = { it == prefix || it.startsWith("$prefix:") }
        userProfiles.invalidateIf(matcher)
        userRepos.invalidateIf(matcher)
        userStarred.invalidateIf(matcher)
        userSocial.invalidateIf(matcher)
        userEvents.invalidateIf(matcher)
    }

    fun totalEntryCount(): Int = allCaches.sumOf { it.size() }

    fun clearAll() {
        allCaches.forEach { it.clear() }
        singleFlight.clear()
    }

    companion object {
        private const val SECOND_MS = 1_000L
        private const val MINUTE_MS = 60_000L
    }
}
