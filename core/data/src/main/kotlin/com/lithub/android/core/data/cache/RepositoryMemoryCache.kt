package com.lithub.android.core.data.cache

import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.CommitDetail
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.CursorPagedResult
import com.lithub.android.core.model.DiscussionCategory
import com.lithub.android.core.model.DiscussionDetail
import com.lithub.android.core.model.DiscussionSummary
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.IssueRelationships
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.IssueTemplateDiscoveryResult
import com.lithub.android.core.model.OrgTeamSummary
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PendingPullRequestReview
import com.lithub.android.core.model.PullRequestRelationships
import com.lithub.android.core.model.PullRequestReviewThread
import com.lithub.android.core.model.PullRequestTemplate
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoContentItem
import com.lithub.android.core.model.RepoContributor
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.SimpleUser
import com.lithub.android.core.model.ThreadSubscriptionStatus
import com.lithub.android.core.model.TrackedItemSummary
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.core.model.UserStarList
import com.lithub.android.core.model.UserSummary
import com.lithub.android.core.model.WorkflowSummary
import com.lithub.android.core.network.GitHubRepoDto
import kotlinx.coroutines.CancellationException
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Cached snapshot of a viewer's custom star list with its known repository node IDs.
 * Allows opening the star-lists picker for any repository without re-fetching all lists
 * and items from GitHub GraphQL on every tap.
 */
data class CachedUserStarList(
    val id: String,
    val name: String,
    val description: String,
    val isPrivate: Boolean,
    val itemsCount: Int,
    val repoNodeIds: Set<String>,
) {
    fun toUserStarList(repoNodeId: String): UserStarList =
        UserStarList(
            id = id,
            name = name,
            description = description,
            isPrivate = isPrivate,
            itemsCount = itemsCount,
            containsRepo = repoNodeId.isNotBlank() && repoNodeId in repoNodeIds,
        )
}

/**
 * Cached repository overview snapshot that records whether the default-branch README
 * has been fetched and hydrated into [summary].
 */
data class CachedRepoOverview(
    val summary: RepoSummary,
    val readmeHydrated: Boolean,
)

/**
 * Result wrapper for [RepositoryMemoryCache.getOrFetchConditional] indicating whether the
 * fetched [value] should be stored in the cache (e.g. confirmed hits or confirmed 404 misses)
 * or skipped (e.g. transient network/rate-limit/5xx failures).
 */
data class ConditionalFetchResult<V : Any>(
    val value: V,
    val cacheable: Boolean,
)

/**
 * Non-null cache wrapper for a nullable [PendingPullRequestReview] because [TtlLruCache] requires `V : Any`.
 */
data class CachedPendingPullRequestReview(
    val review: PendingPullRequestReview?,
)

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
    private val generation = AtomicLong(0L)

    val repoOverviews = TtlLruCache<String, CachedRepoOverview>(maxSize = 40, ttlMs = 2 * MINUTE_MS, clock = clock)
    val repoMetadata = TtlLruCache<String, GitHubRepoDto>(maxSize = 40, ttlMs = 2 * MINUTE_MS, clock = clock)
    val repoDirectories =
        TtlLruCache<String, List<RepoContentItem>>(maxSize = 120, ttlMs = 3 * MINUTE_MS, clock = clock)
    val repoFiles =
        TtlLruCache<String, CodeFile>(
            maxSize = 80,
            ttlMs = 5 * MINUTE_MS,
            clock = clock,
            maxWeightBytes = MAX_CODE_FILES_BYTES,
            weightOf = ::estimateCodeFileBytes,
        )
    val repoBranches = TtlLruCache<String, List<RepoBranchItem>>(maxSize = 40, ttlMs = 3 * MINUTE_MS, clock = clock)
    val repoTags = TtlLruCache<String, List<RepoBranchItem>>(maxSize = 40, ttlMs = 5 * MINUTE_MS, clock = clock)
    val repoWorkflows = TtlLruCache<String, List<WorkflowSummary>>(maxSize = 40, ttlMs = 5 * MINUTE_MS, clock = clock)
    val repoEnvironments = TtlLruCache<String, List<String>>(maxSize = 40, ttlMs = 5 * MINUTE_MS, clock = clock)
    val commitDetails =
        TtlLruCache<String, CommitDetail>(
            maxSize = 40,
            ttlMs = 10 * MINUTE_MS,
            clock = clock,
            maxWeightBytes = MAX_COMMIT_DETAILS_BYTES,
            weightOf = ::estimateCommitDetailBytes,
        )
    val repoContributors = TtlLruCache<String, List<UserSummary>>(maxSize = 30, ttlMs = 10 * MINUTE_MS, clock = clock)
    val repoStargazers = TtlLruCache<String, List<UserSummary>>(maxSize = 30, ttlMs = 3 * MINUTE_MS, clock = clock)
    val repoIssues = TtlLruCache<String, List<IssueSummary>>(maxSize = 40, ttlMs = MINUTE_MS, clock = clock)
    val issueDetails = TtlLruCache<String, IssueDetail>(maxSize = 40, ttlMs = MINUTE_MS, clock = clock)
    val repoIssueTemplates =
        TtlLruCache<String, IssueTemplateDiscoveryResult>(maxSize = 40, ttlMs = 5 * MINUTE_MS, clock = clock)
    val repoPullRequestTemplates =
        TtlLruCache<String, List<PullRequestTemplate>>(maxSize = 40, ttlMs = 5 * MINUTE_MS, clock = clock)

    val userProfiles = TtlLruCache<String, UserProfileDetail>(maxSize = 50, ttlMs = 3 * MINUTE_MS, clock = clock)
    val userEvents = TtlLruCache<String, List<GitHubEventItem>>(maxSize = 30, ttlMs = MINUTE_MS, clock = clock)
    val receivedEvents = TtlLruCache<String, List<GitHubEventItem>>(maxSize = 10, ttlMs = MINUTE_MS, clock = clock)
    val userGists =
        TtlLruCache<String, PagedResult<GistSummary>>(maxSize = 30, ttlMs = 3 * MINUTE_MS, clock = clock)
    val gistDetails = TtlLruCache<String, GistSummary>(maxSize = 30, ttlMs = 5 * MINUTE_MS, clock = clock)
    val contributionCalendars =
        TtlLruCache<String, ContributionCalendar>(maxSize = 30, ttlMs = 10 * MINUTE_MS, clock = clock)
    val userPinnedRepos = TtlLruCache<String, List<RepoSummary>>(maxSize = 30, ttlMs = 10 * MINUTE_MS, clock = clock)

    val viewerStarLists = TtlLruCache<String, List<CachedUserStarList>>(maxSize = 2, ttlMs = 6 * HOUR_MS, clock = clock)
    val repoNodeIds = TtlLruCache<String, String>(maxSize = 200, ttlMs = 7 * DAY_MS, clock = clock)
    val repoFileTrees = TtlLruCache<String, List<String>>(maxSize = 30, ttlMs = 15 * MINUTE_MS, clock = clock)
    val repoDiscussionCategories =
        TtlLruCache<String, List<DiscussionCategory>>(maxSize = 40, ttlMs = 6 * HOUR_MS, clock = clock)
    val repoDiscussions =
        TtlLruCache<String, CursorPagedResult<DiscussionSummary>>(maxSize = 40, ttlMs = 2 * MINUTE_MS, clock = clock)
    val discussionDetails = TtlLruCache<String, DiscussionDetail>(maxSize = 40, ttlMs = 2 * MINUTE_MS, clock = clock)
    val repoLabels = TtlLruCache<String, List<RepoLabel>>(maxSize = 40, ttlMs = 30 * MINUTE_MS, clock = clock)
    val repoAssignees = TtlLruCache<String, List<SimpleUser>>(maxSize = 40, ttlMs = 30 * MINUTE_MS, clock = clock)
    val repoMilestones = TtlLruCache<String, List<RepoMilestone>>(maxSize = 40, ttlMs = 15 * MINUTE_MS, clock = clock)
    val orgTeams = TtlLruCache<String, List<OrgTeamSummary>>(maxSize = 30, ttlMs = 6 * HOUR_MS, clock = clock)
    val repoContributorStats =
        TtlLruCache<String, List<RepoContributor>>(maxSize = 30, ttlMs = 30 * MINUTE_MS, clock = clock)
    val maintainedRepos = TtlLruCache<String, List<RepoSummary>>(maxSize = 4, ttlMs = 10 * MINUTE_MS, clock = clock)
    val trackedItems = TtlLruCache<String, List<TrackedItemSummary>>(maxSize = 24, ttlMs = 2 * MINUTE_MS, clock = clock)
    val prThreadSubscriptions =
        TtlLruCache<String, ThreadSubscriptionStatus>(maxSize = 60, ttlMs = 2 * MINUTE_MS, clock = clock)
    val prPendingReviews =
        TtlLruCache<String, CachedPendingPullRequestReview>(maxSize = 40, ttlMs = MINUTE_MS, clock = clock)
    val prReviewThreads =
        TtlLruCache<String, List<PullRequestReviewThread>>(maxSize = 40, ttlMs = MINUTE_MS, clock = clock)
    val issueRelationships =
        TtlLruCache<String, IssueRelationships>(maxSize = 40, ttlMs = 2 * MINUTE_MS, clock = clock)
    val prRelationships =
        TtlLruCache<String, PullRequestRelationships>(maxSize = 40, ttlMs = 2 * MINUTE_MS, clock = clock)

    private val allCaches: List<TtlLruCache<*, *>> =
        listOf(
            repoOverviews,
            repoMetadata,
            repoDirectories,
            repoFiles,
            repoBranches,
            repoTags,
            repoWorkflows,
            repoEnvironments,
            commitDetails,
            repoContributors,
            repoStargazers,
            repoIssues,
            issueDetails,
            repoIssueTemplates,
            repoPullRequestTemplates,
            userProfiles,
            userEvents,
            receivedEvents,
            userGists,
            gistDetails,
            contributionCalendars,
            userPinnedRepos,
            viewerStarLists,
            repoNodeIds,
            repoFileTrees,
            repoDiscussionCategories,
            repoDiscussions,
            discussionDetails,
            repoLabels,
            repoAssignees,
            repoMilestones,
            orgTeams,
            repoContributorStats,
            maintainedRepos,
            trackedItems,
            prThreadSubscriptions,
            prPendingReviews,
            prReviewThreads,
            issueRelationships,
            prRelationships,
        )

    internal val currentGeneration: Long
        get() = generation.get()

    internal suspend fun <V : Any> runSingleFlight(
        namespace: String,
        key: String,
        block: suspend () -> V,
    ): V = singleFlight.run("${generation.get()}:$namespace:$key", block)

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
        val staleFallback = if (!forceRefresh) cache.getStale(key) else null
        if (!forceRefresh) {
            cache.getFresh(key)?.let { return Result.success(it) }
        }
        val startGen = generation.get()
        return try {
            val value =
                singleFlight.run("$startGen:$namespace:$key") {
                    if (!forceRefresh && generation.get() == startGen) {
                        cache.getFresh(key)?.let { return@run it }
                    }
                    fetcher().also { fetched ->
                        if (generation.get() == startGen) {
                            cache.put(key, fetched)
                        }
                    }
                }
            Result.success(value)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val stale =
                if (!forceRefresh && generation.get() == startGen) {
                    cache.getStale(key) ?: staleFallback
                } else {
                    null
                }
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
        val staleFallback = if (!forceRefresh) cache.getStale(key) else null
        if (!forceRefresh) {
            cache.getFresh(key)?.let { return it }
        }
        val startGen = generation.get()
        return try {
            val value =
                singleFlight.run("$startGen:$namespace:$key") {
                    if (!forceRefresh && generation.get() == startGen) {
                        cache.getFresh(key)?.let { return@run it }
                    }
                    fetcher()?.also { fetched ->
                        if (generation.get() == startGen) {
                            cache.put(key, fetched)
                        }
                    }
                }
            value ?: if (!forceRefresh && generation.get() == startGen) {
                cache.getStale(key) ?: staleFallback
            } else {
                null
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            if (!forceRefresh && generation.get() == startGen) cache.getStale(key) ?: staleFallback else null
        }
    }

    /**
     * Fetches a resource with TTL memory cache and SingleFlight deduplication, writing to [cache]
     * only when [ConditionalFetchResult.cacheable] is true.
     */
    suspend fun <V : Any> getOrFetchConditional(
        namespace: String,
        cache: TtlLruCache<String, V>,
        key: String,
        forceRefresh: Boolean = false,
        fetcher: suspend () -> ConditionalFetchResult<V>,
    ): V {
        val fresh = if (!forceRefresh) cache.getFresh(key) else null
        if (fresh != null) return fresh
        val startGen = generation.get()
        return singleFlight.run("$startGen:$namespace:$key") {
            val rechecked = if (!forceRefresh && generation.get() == startGen) cache.getFresh(key) else null
            if (rechecked != null) {
                rechecked
            } else {
                val fetched = fetcher()
                if (fetched.cacheable && generation.get() == startGen) {
                    cache.put(key, fetched.value)
                }
                fetched.value
            }
        }
    }

    fun invalidateRepo(
        owner: String,
        name: String,
    ) {
        val prefix = "${owner.lowercase()}/${name.lowercase()}"
        val matcher: (String) -> Boolean = { it == prefix || it.startsWith("$prefix:") || it.startsWith("$prefix#") }
        repoOverviews.invalidateIf(matcher)
        repoMetadata.invalidateIf(matcher)
        repoIssues.invalidateIf(matcher)
        repoIssueTemplates.invalidateIf(matcher)
        repoPullRequestTemplates.invalidateIf(matcher)
        repoStargazers.invalidateIf(matcher)
        repoDiscussions.invalidateIf(matcher)
        repoWorkflows.invalidateIf(matcher)
        repoEnvironments.invalidateIf(matcher)
        prThreadSubscriptions.invalidateIf(matcher)
        prPendingReviews.invalidateIf(matcher)
        prReviewThreads.invalidateIf(matcher)
    }

    fun invalidateUser(username: String) {
        val prefix = username.lowercase()
        val matcher: (String) -> Boolean = { it == prefix || it.startsWith("$prefix:") }
        userProfiles.invalidateIf(matcher)
        userEvents.invalidateIf(matcher)
    }

    fun invalidateGist(gistId: String? = null) {
        userGists.clear()
        val cleanId = gistId?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanId != null) {
            gistDetails.invalidateIf { it == cleanId }
        }
    }

    fun totalEntryCount(): Int = allCaches.sumOf { it.size() }

    /**
     * Trims or clears in-memory caches in response to Android `ComponentCallbacks2.onTrimMemory(level)`.
     */
    fun trimMemory(level: Int) {
        when {
            level >= TRIM_MEMORY_COMPLETE -> clearAll()
            level >= TRIM_MEMORY_MODERATE || level == TRIM_MEMORY_RUNNING_CRITICAL -> {
                repoFiles.clear()
                commitDetails.clear()
                repoDirectories.clear()
                issueDetails.clear()
                allCaches.forEach { it.trimToRatio(0.25) }
            }
            level >= TRIM_MEMORY_UI_HIDDEN || level >= TRIM_MEMORY_RUNNING_LOW -> {
                repoFiles.trimToRatio(0.25)
                commitDetails.trimToRatio(0.25)
                allCaches.forEach { cache ->
                    if (cache !== repoFiles && cache !== commitDetails) {
                        cache.trimToRatio(0.5)
                    }
                }
            }
            level >= TRIM_MEMORY_RUNNING_MODERATE -> {
                repoFiles.trimToRatio(0.5)
                commitDetails.trimToRatio(0.5)
            }
        }
    }

    fun clearAll() {
        generation.incrementAndGet()
        allCaches.forEach { it.clear() }
        singleFlight.clear()
    }

    companion object {
        private const val MINUTE_MS = 60_000L
        private const val HOUR_MS = 60L * MINUTE_MS
        private const val DAY_MS = 24L * HOUR_MS
        internal const val MAX_CODE_FILES_BYTES = 8L * 1024L * 1024L
        internal const val MAX_COMMIT_DETAILS_BYTES = 6L * 1024L * 1024L

        // Standard Android ComponentCallbacks2 trim levels (pure JVM constants).
        const val TRIM_MEMORY_RUNNING_MODERATE = 5
        const val TRIM_MEMORY_RUNNING_LOW = 10
        const val TRIM_MEMORY_RUNNING_CRITICAL = 15
        const val TRIM_MEMORY_UI_HIDDEN = 20
        const val TRIM_MEMORY_BACKGROUND = 40
        const val TRIM_MEMORY_MODERATE = 60
        const val TRIM_MEMORY_COMPLETE = 80

        internal fun estimateCodeFileBytes(file: CodeFile): Long {
            var bytes = 256L + (file.repoFullName.length + file.path.length + file.branch.length).toLong() * 2L
            for (line in file.lines) {
                bytes += line.length.toLong() * 2L + 48L
            }
            return bytes
        }

        internal fun estimateCommitDetailBytes(detail: CommitDetail): Long {
            var bytes =
                512L +
                    (detail.summary.messageHeadline.length + detail.summary.messageBody.length).toLong() * 2L
            for (file in detail.files) {
                bytes += file.path.length.toLong() * 2L + 96L
                for (hunk in file.hunks) {
                    bytes += hunk.header.length.toLong() * 2L + 48L
                    for (line in hunk.lines) {
                        bytes += line.content.length.toLong() * 2L + 48L
                    }
                }
            }
            return bytes
        }
    }
}
