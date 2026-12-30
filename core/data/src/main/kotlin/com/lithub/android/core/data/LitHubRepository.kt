package com.lithub.android.core.data

import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.BlameRange
import com.lithub.android.core.model.CacheStorageStats
import com.lithub.android.core.model.CheckRunAnnotation
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.CommentModerationState
import com.lithub.android.core.model.CommentReaction
import com.lithub.android.core.model.CommitCommentItem
import com.lithub.android.core.model.CommitDetail
import com.lithub.android.core.model.CommitSearchResult
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.CreateRepoRequest
import com.lithub.android.core.model.CreatedIssue
import com.lithub.android.core.model.CreatedRepo
import com.lithub.android.core.model.CursorPagedResult
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.DiscussionCategory
import com.lithub.android.core.model.DiscussionComment
import com.lithub.android.core.model.DiscussionDetail
import com.lithub.android.core.model.DiscussionSummary
import com.lithub.android.core.model.GistCommentItem
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.InboxFilterSelection
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.IssuePrSortOption
import com.lithub.android.core.model.IssuePrStateFilter
import com.lithub.android.core.model.IssueRelationships
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.IssueTemplateDiscoveryResult
import com.lithub.android.core.model.LinkedIssueSummary
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.OfflineActionQueuedEvent
import com.lithub.android.core.model.OfflineActionQueuedException
import com.lithub.android.core.model.OfflinePendingAction
import com.lithub.android.core.model.OrgTeamSummary
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PendingPullRequestReview
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrReviewThreadComment
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.PullRequestRelationships
import com.lithub.android.core.model.PullRequestReviewThread
import com.lithub.android.core.model.PullRequestTemplate
import com.lithub.android.core.model.ReleaseItem
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoComparison
import com.lithub.android.core.model.RepoContentItem
import com.lithub.android.core.model.RepoContributor
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.RepoSettings
import com.lithub.android.core.model.RepoStarListsState
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.RepoWatchState
import com.lithub.android.core.model.SavedInboxFilter
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.SavedSearch
import com.lithub.android.core.model.SearchHistoryEntry
import com.lithub.android.core.model.SearchScope
import com.lithub.android.core.model.SecurityAlertItem
import com.lithub.android.core.model.SimpleUser
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.ThreadSubscriptionState
import com.lithub.android.core.model.ThreadSubscriptionStatus
import com.lithub.android.core.model.TimelineComment
import com.lithub.android.core.model.TopicSearchItem
import com.lithub.android.core.model.TrackedFilter
import com.lithub.android.core.model.TrackedItemKey
import com.lithub.android.core.model.TrackedItemKind
import com.lithub.android.core.model.TrackedItemSummary
import com.lithub.android.core.model.TransferableRepo
import com.lithub.android.core.model.TransferredIssue
import com.lithub.android.core.model.UpdateRepoSettingsRequest
import com.lithub.android.core.model.UpdateUserProfileRequest
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.core.model.UserStarList
import com.lithub.android.core.model.UserStatus
import com.lithub.android.core.model.UserSummary
import com.lithub.android.core.model.WorkflowArtifact
import com.lithub.android.core.model.WorkflowJobItem
import com.lithub.android.core.model.WorkflowRunItem
import com.lithub.android.core.model.WorkflowSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

data class TrackedItemsCacheSnapshot(
    val items: List<TrackedItemSummary>,
    val updatedAtEpochMs: Long,
    val isFresh: Boolean,
)

data class NotificationBatchResult(
    val succeededIds: List<String> = emptyList(),
    val queuedIds: List<String> = emptyList(),
    val failedCount: Int = 0,
    val lastError: Throwable? = null,
) {
    val succeededCount: Int get() = succeededIds.size
    val queuedCount: Int get() = queuedIds.size
}

interface LitHubRepository {
    fun observePinnedRepoIds(): Flow<List<String>> = flowOf(emptyList())

    suspend fun setPinnedRepoIds(ids: List<String>) {}

    suspend fun toggleRepoPinned(
        owner: String,
        name: String,
    ): Boolean = false

    fun observeTrackedFilter(): Flow<TrackedFilter> = flowOf(TrackedFilter.ASSIGNED)

    suspend fun setTrackedFilter(filter: TrackedFilter) {}

    fun observeInboxNotificationPromptDismissed(): Flow<Boolean> = flowOf(false)

    suspend fun setInboxNotificationPromptDismissed(dismissed: Boolean) {}

    fun observeSavedInboxFilters(): Flow<List<SavedInboxFilter>> = flowOf(emptyList())

    suspend fun saveInboxFilter(
        name: String,
        baseFilterKey: String,
        repoFullName: String? = null,
        reason: NotificationReason? = null,
        searchQuery: String = "",
        id: Long = 0L,
    ): Result<SavedInboxFilter> = Result.failure(UnsupportedOperationException("Saved inbox filters not supported"))

    suspend fun reorderSavedInboxFilters(orderedIds: List<Long>): Result<Unit> =
        Result.failure(UnsupportedOperationException("Saved inbox filters not supported"))

    suspend fun deleteSavedInboxFilter(id: Long): Result<Unit> =
        Result.failure(UnsupportedOperationException("Saved inbox filters not supported"))

    fun observeLastSelectedInboxFilter(): Flow<InboxFilterSelection?> = flowOf(null)

    suspend fun setLastSelectedInboxFilter(selection: InboxFilterSelection?) {}

    fun observeSavedSearches(): Flow<List<SavedSearch>> = flowOf(emptyList())

    fun observePinnedSavedSearches(): Flow<List<SavedSearch>> = flowOf(emptyList())

    suspend fun saveSearch(
        name: String,
        query: String,
        scope: SearchScope,
        issuePrStateFilter: IssuePrStateFilter? = null,
        issuePrSort: IssuePrSortOption? = null,
        pinnedToHome: Boolean = false,
        id: Long = 0L,
    ): Result<SavedSearch> = Result.failure(UnsupportedOperationException("Saved searches not supported"))

    suspend fun setSavedSearchPinnedToHome(
        id: Long,
        pinnedToHome: Boolean,
    ): Result<Unit> = Result.failure(UnsupportedOperationException("Saved searches not supported"))

    suspend fun reorderSavedSearches(orderedIds: List<Long>): Result<Unit> =
        Result.failure(UnsupportedOperationException("Saved searches not supported"))

    suspend fun deleteSavedSearch(id: Long): Result<Unit> =
        Result.failure(UnsupportedOperationException("Saved searches not supported"))

    suspend fun refreshPinnedSavedSearchCounts(
        forceRefresh: Boolean = false,
        ttlMs: Long = SavedSearch.COUNT_REFRESH_TTL_MS,
    ): Result<Map<Long, Int>> = Result.success(emptyMap())

    fun observeTrackedKind(): Flow<TrackedItemKind> = flowOf(TrackedItemKind.ALL)

    suspend fun setTrackedKind(kind: TrackedItemKind) {}

    fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = flowOf(emptyList())

    suspend fun toggleManualTrackedItem(item: TrackedItemKey): Boolean = false

    suspend fun getCachedTrackedItemsSnapshot(
        filter: TrackedFilter,
        kind: TrackedItemKind = TrackedItemKind.ALL,
        watchedReposOverride: List<String>? = null,
        perPage: Int = 20,
    ): TrackedItemsCacheSnapshot? = null

    fun observeCachedTrackedItemsSnapshot(
        filter: TrackedFilter,
        kind: TrackedItemKind = TrackedItemKind.ALL,
        watchedReposOverride: List<String>? = null,
        perPage: Int = 20,
    ): Flow<TrackedItemsCacheSnapshot?> = flowOf(null)

    fun observeTrackedWatchedRepos(): Flow<List<String>> = flowOf(emptyList())

    suspend fun saveTrackedWatchedRepos(repos: List<String>) {}

    suspend fun fetchMaintainedRepos(forceRefresh: Boolean = false): Result<List<RepoSummary>> =
        Result.success(emptyList())

    suspend fun fetchTrackedItems(
        filter: TrackedFilter,
        kind: TrackedItemKind = TrackedItemKind.ALL,
        perPage: Int = 20,
        persistCache: Boolean = false,
        watchedReposOverride: List<String>? = null,
        forceRefresh: Boolean = false,
    ): Result<List<TrackedItemSummary>> = Result.success(emptyList())

    fun observeAllRepos(): Flow<List<RepoSummary>>

    fun observeRepoCount(): Flow<Int> = observeAllRepos().map { it.size }.distinctUntilChanged()

    fun observeTopRepos(limit: Int): Flow<List<RepoSummary>> =
        observeAllRepos().map { it.take(limit.coerceAtLeast(0)) }.distinctUntilChanged()

    fun observeRepo(
        owner: String,
        name: String,
    ): Flow<RepoSummary?>

    fun observeActivePullRequests(): Flow<List<PullRequestDetail>>

    fun observeActivePullRequestCount(): Flow<Int> = observeActivePullRequests().map { it.size }.distinctUntilChanged()

    fun observeTopActivePullRequests(limit: Int): Flow<List<PullRequestDetail>> =
        observeActivePullRequests().map { it.take(limit.coerceAtLeast(0)) }.distinctUntilChanged()

    fun observePullRequest(
        repoFullName: String,
        number: Int,
    ): Flow<PullRequestDetail?>

    fun observeNotifications(): Flow<List<NotificationItem>>

    fun observeUnreadNotificationCount(): Flow<Int> =
        observeNotifications().map { list -> list.count { it.isUnread && !it.isDone } }.distinctUntilChanged()

    fun observeDiffFiles(
        repoFullName: String,
        prNumber: Int,
    ): Flow<List<DiffFile>>

    fun observeActivityEvents(): Flow<List<ActivityEvent>>

    fun observeFollowingEvents(): Flow<List<GitHubEventItem>> = flowOf(emptyList())

    fun observeFollowingFeedPreferences(): Flow<com.lithub.android.core.model.FollowingFeedPreferences> =
        flowOf(
            com.lithub.android.core.model
                .FollowingFeedPreferences(),
        )

    suspend fun setFollowingFeedPreferences(prefs: com.lithub.android.core.model.FollowingFeedPreferences) {}

    suspend fun getRepoOverview(
        owner: String,
        name: String,
    ): RepoSummary?

    suspend fun getRepoOverview(
        owner: String,
        name: String,
        includeReadme: Boolean,
    ): RepoSummary? = getRepoOverview(owner, name)

    suspend fun getRepoMetadataSummary(
        owner: String,
        name: String,
    ): RepoSummary? = getRepoOverview(owner, name, includeReadme = false)

    suspend fun getRepoReadme(
        owner: String,
        name: String,
        ref: String? = null,
    ): Result<String?> = Result.success(null)

    suspend fun getPullRequestDetail(
        repoFullName: String,
        number: Int,
    ): PullRequestDetail?

    suspend fun getPullRequestDetailResult(
        repoFullName: String,
        number: Int,
    ): Result<PullRequestDetail> =
        runCatching {
            getPullRequestDetail(repoFullName, number)
                ?: error("Unable to load pull request $repoFullName#$number")
        }

    suspend fun getDiffFiles(
        repoFullName: String,
        number: Int,
    ): List<DiffFile>

    suspend fun setThemeMode(mode: ThemeMode)

    suspend fun setCodeTheme(theme: CodeTheme)

    suspend fun setDynamicColor(enabled: Boolean) {}

    suspend fun getCacheStorageStats(): CacheStorageStats = CacheStorageStats()

    suspend fun toggleStar(
        owner: String,
        name: String,
    )

    suspend fun setRepoStarred(
        owner: String,
        name: String,
        starred: Boolean,
    ): Result<Boolean> = Result.failure(UnsupportedOperationException("Star update not supported"))

    suspend fun getRepoStarLists(
        owner: String,
        name: String,
        forceRefresh: Boolean = false,
    ): Result<RepoStarListsState> = Result.failure(UnsupportedOperationException("Star lists not supported"))

    suspend fun updateRepoStarLists(
        owner: String,
        name: String,
        repoNodeId: String,
        listIds: List<String>,
    ): Result<List<String>> = Result.failure(UnsupportedOperationException("Star lists update not supported"))

    suspend fun createUserStarList(
        name: String,
        description: String = "",
        isPrivate: Boolean = false,
    ): Result<UserStarList> = Result.failure(UnsupportedOperationException("Creating star lists not supported"))

    suspend fun toggleNotificationSaved(notificationId: String)

    suspend fun toggleNotificationsSaved(notificationIds: List<String>) {
        notificationIds.distinct().forEach { toggleNotificationSaved(it) }
    }

    suspend fun markNotificationReadResult(notificationId: String): Result<Unit>

    suspend fun markNotificationsReadResult(notificationIds: List<String>): NotificationBatchResult =
        runFallbackNotificationBatch(notificationIds) { markNotificationReadResult(it) }

    suspend fun markNotificationUnreadResult(notificationId: String): Result<Unit> = Result.success(Unit)

    suspend fun markNotificationsUnreadResult(notificationIds: List<String>): NotificationBatchResult =
        runFallbackNotificationBatch(notificationIds) { markNotificationUnreadResult(it) }

    suspend fun markAllNotificationsRead(): Result<Unit>

    suspend fun toggleDiffFileViewed(
        repoFullName: String,
        prNumber: Int,
        filePath: String,
    )

    suspend fun postPullRequestComment(
        repoFullName: String,
        prNumber: Int,
        body: String,
    ): Result<TimelineComment>

    suspend fun submitPullRequestReview(
        repoFullName: String,
        prNumber: Int,
        event: String,
        body: String = "",
    ): Result<Unit>

    suspend fun mergePullRequest(
        repoFullName: String,
        prNumber: Int,
        mergeMethod: String = "squash",
        commitTitle: String? = null,
        commitMessage: String? = null,
    ): Result<Unit>

    suspend fun createIssue(
        owner: String,
        repo: String,
        title: String,
        body: String = "",
        labels: List<String> = emptyList(),
        assignees: List<String> = emptyList(),
        milestone: Int? = null,
    ): Result<CreatedIssue>

    suspend fun getIssueTemplates(
        owner: String,
        repo: String,
        ref: String? = null,
    ): Result<IssueTemplateDiscoveryResult> = Result.success(IssueTemplateDiscoveryResult())

    suspend fun getPullRequestTemplates(
        owner: String,
        repo: String,
        ref: String? = null,
    ): Result<List<PullRequestTemplate>> = Result.success(emptyList())

    suspend fun getRepoDirectoryContents(
        owner: String,
        repo: String,
        path: String = "",
        ref: String? = null,
    ): Result<List<RepoContentItem>>

    suspend fun getRepoFileContent(
        owner: String,
        repo: String,
        path: String,
        ref: String? = null,
    ): Result<CodeFile>

    suspend fun refreshAll(): Result<Unit>

    suspend fun refreshAll(force: Boolean): Result<Unit> = refreshAll()

    suspend fun refreshNotifications(force: Boolean = true): Result<Unit> = refreshAll(force)

    suspend fun <T> withForceRefresh(block: suspend () -> T): T = block()

    suspend fun clearLocalData()

    fun trimMemory(level: Int) {}

    // --- Users & Social ---
    suspend fun getUserProfile(username: String): Result<UserProfileDetail>

    suspend fun changeUserStatus(
        emoji: String? = null,
        message: String? = null,
        limitedAvailability: Boolean = false,
        expiresAt: String? = null,
    ): Result<UserStatus?> = Result.failure(UnsupportedOperationException("Changing user status is not supported"))

    suspend fun updateAuthenticatedUserProfile(request: UpdateUserProfileRequest): Result<UserProfileDetail> =
        Result.failure(UnsupportedOperationException("Updating user profile is not supported"))

    suspend fun getUserPinnedRepos(username: String): Result<List<RepoSummary>> = Result.success(emptyList())

    suspend fun getUserPublicEvents(
        username: String,
        isOrganization: Boolean = false,
    ): Result<List<GitHubEventItem>>

    suspend fun getUserContributionCalendar(username: String): Result<ContributionCalendar>

    suspend fun getReceivedEvents(username: String? = null): Result<List<GitHubEventItem>>

    suspend fun getReceivedEventsPaged(
        username: String? = null,
        page: Int = 1,
        perPage: Int = 30,
    ): Result<PagedResult<GitHubEventItem>> =
        getReceivedEvents(username).map { PagedResult(items = it, page = 1, hasNextPage = false) }

    suspend fun getUserGists(
        username: String,
        page: Int = 1,
        perPage: Int = 30,
    ): Result<PagedResult<GistSummary>>

    suspend fun getGistDetail(gistId: String): Result<GistSummary>

    suspend fun followUser(username: String): Result<Unit>

    suspend fun unfollowUser(username: String): Result<Unit>

    suspend fun createRepository(request: CreateRepoRequest): Result<CreatedRepo>

    // --- Repository Deep Dive ---
    suspend fun getRepoBranches(
        owner: String,
        repo: String,
    ): Result<List<RepoBranchItem>>

    suspend fun getRepoTags(
        owner: String,
        repo: String,
    ): Result<List<RepoBranchItem>>

    suspend fun getCommitDetail(
        owner: String,
        repo: String,
        sha: String,
    ): Result<CommitDetail>

    suspend fun getWorkflowRunJobs(
        owner: String,
        name: String,
        runId: Long,
    ): Result<List<WorkflowJobItem>>

    suspend fun getWorkflowRunAttemptJobs(
        owner: String,
        name: String,
        runId: Long,
        attemptNumber: Int,
    ): Result<List<WorkflowJobItem>> = getWorkflowRunJobs(owner, name, runId)

    suspend fun getWorkflowJobLogs(
        owner: String,
        name: String,
        jobId: Long,
    ): Result<String>

    suspend fun getRepoContributors(
        owner: String,
        repo: String,
    ): Result<List<UserSummary>>

    suspend fun getRepoStargazers(
        owner: String,
        repo: String,
    ): Result<List<UserSummary>>

    suspend fun setRepoWatchState(
        owner: String,
        repo: String,
        state: RepoWatchState,
    ): Result<RepoWatchState>

    suspend fun forkRepository(
        owner: String,
        repo: String,
    ): Result<RepoSummary>

    suspend fun getRepoForksPaged(
        owner: String,
        repo: String,
        sort: String = "newest",
        page: Int = 1,
        perPage: Int = 30,
    ): Result<PagedResult<RepoSummary>>

    suspend fun getRepoIssues(
        owner: String,
        repo: String,
        state: String = "open",
        includePullRequests: Boolean = false,
    ): Result<List<IssueSummary>>

    suspend fun getRepoPinnedIssues(
        owner: String,
        repo: String,
    ): Result<List<IssueSummary>> = Result.success(emptyList())

    // --- Issues & PR Write Actions ---
    suspend fun getIssueDetail(
        owner: String,
        repo: String,
        number: Int,
    ): Result<IssueDetail>

    suspend fun pinIssue(
        owner: String,
        repo: String,
        number: Int,
        issueNodeId: String? = null,
    ): Result<Unit> = Result.failure(UnsupportedOperationException("Pin issue not supported"))

    suspend fun unpinIssue(
        owner: String,
        repo: String,
        number: Int,
        issueNodeId: String? = null,
    ): Result<Unit> = Result.failure(UnsupportedOperationException("Unpin issue not supported"))

    suspend fun getTransferableRepos(
        owner: String,
        currentRepo: String,
    ): Result<List<TransferableRepo>> = Result.success(emptyList())

    suspend fun transferIssue(
        owner: String,
        repo: String,
        number: Int,
        issueNodeId: String? = null,
        targetRepositoryId: String,
        createLabelsIfMissing: Boolean = true,
    ): Result<TransferredIssue> = Result.failure(UnsupportedOperationException("Transfer issue not supported"))

    suspend fun updateIssue(
        owner: String,
        repo: String,
        number: Int,
        title: String? = null,
        body: String? = null,
        state: String? = null,
        stateReason: String? = null,
        assignees: List<String>? = null,
        milestone: Int? = null,
    ): Result<IssueDetail>

    suspend fun postIssueComment(
        owner: String,
        repo: String,
        number: Int,
        body: String,
    ): Result<TimelineComment>

    suspend fun getIssueReactions(
        owner: String,
        repo: String,
        number: Int,
    ): Result<List<CommentReaction>>

    suspend fun toggleIssueReaction(
        owner: String,
        repo: String,
        number: Int,
        content: String,
    ): Result<Boolean>

    suspend fun updatePullRequest(
        repoFullName: String,
        prNumber: Int,
        title: String? = null,
        body: String? = null,
        state: String? = null,
    ): Result<PullRequestDetail>

    suspend fun getPullRequestCommits(
        repoFullName: String,
        prNumber: Int,
    ): Result<List<CommitSummary>>

    suspend fun muteNotificationThreads(threadIds: List<String>): NotificationBatchResult =
        unsupportedNotificationBatch(threadIds, "Mute notification threads not supported")

    // --- Triage Metadata & PR Draft / Review Threads ---
    suspend fun getRepoLabels(
        owner: String,
        repo: String,
    ): Result<List<RepoLabel>>

    suspend fun getRepoAssignees(
        owner: String,
        repo: String,
    ): Result<List<SimpleUser>>

    suspend fun getRepoMilestones(
        owner: String,
        repo: String,
        state: String = "open",
    ): Result<List<RepoMilestone>>

    suspend fun setIssueLabels(
        owner: String,
        repo: String,
        number: Int,
        labels: List<String>,
    ): Result<List<RepoLabel>>

    suspend fun setIssueAssignees(
        owner: String,
        repo: String,
        number: Int,
        assignees: List<String>,
    ): Result<IssueDetail>

    suspend fun setIssueMilestone(
        owner: String,
        repo: String,
        number: Int,
        milestoneNumber: Int?,
    ): Result<IssueDetail>

    suspend fun requestPullRequestReviewers(
        owner: String,
        repo: String,
        pullNumber: Int,
        reviewers: List<String>,
        teamReviewers: List<String> = emptyList(),
    ): Result<Unit>

    suspend fun removePullRequestReviewers(
        owner: String,
        repo: String,
        pullNumber: Int,
        reviewers: List<String>,
        teamReviewers: List<String> = emptyList(),
    ): Result<Unit>

    suspend fun updatePullRequestBranch(
        owner: String,
        repo: String,
        pullNumber: Int,
        expectedHeadSha: String? = null,
    ): Result<Unit> = Result.failure(UnsupportedOperationException("Update pull request branch not supported"))

    suspend fun markPullRequestReadyForReview(pullRequestNodeId: String): Result<Unit>

    suspend fun convertPullRequestToDraft(pullRequestNodeId: String): Result<Unit>

    suspend fun getPullRequestReviewThreads(
        owner: String,
        repo: String,
        number: Int,
    ): Result<List<PullRequestReviewThread>>

    suspend fun resolveReviewThread(threadId: String): Result<Unit>

    suspend fun unresolveReviewThread(threadId: String): Result<Unit>

    // --- Comment Edit, Delete & Per-Comment Reactions ---
    suspend fun updateIssueComment(
        owner: String,
        repo: String,
        commentId: Long,
        body: String,
    ): Result<TimelineComment>

    suspend fun deleteIssueComment(
        owner: String,
        repo: String,
        commentId: Long,
    ): Result<Unit>

    suspend fun toggleIssueCommentReaction(
        owner: String,
        repo: String,
        commentId: Long,
        content: String,
    ): Result<Boolean>

    // --- Create Pull Request ---
    suspend fun createPullRequest(
        owner: String,
        repo: String,
        title: String,
        body: String? = null,
        head: String,
        base: String,
        draft: Boolean = false,
    ): Result<PullRequestDetail>

    // --- GitHub Actions Write Controls ---
    suspend fun rerunWorkflowRun(
        owner: String,
        repo: String,
        runId: Long,
    ): Result<Unit>

    suspend fun rerunWorkflowFailedJobs(
        owner: String,
        repo: String,
        runId: Long,
    ): Result<Unit>

    suspend fun cancelWorkflowRun(
        owner: String,
        repo: String,
        runId: Long,
    ): Result<Unit>

    suspend fun getRepoWorkflows(
        owner: String,
        repo: String,
    ): Result<List<WorkflowSummary>>

    suspend fun getRepoEnvironments(
        owner: String,
        repo: String,
    ): Result<List<String>> = Result.success(emptyList())

    suspend fun dispatchWorkflow(
        owner: String,
        repo: String,
        workflowId: Long,
        ref: String,
        inputs: Map<String, String> = emptyMap(),
    ): Result<Unit>

    // --- Paged Search ---
    suspend fun searchReposPaged(
        query: String,
        sort: String? = null,
        order: String? = null,
        page: Int = 1,
        perPage: Int = 20,
    ): Result<PagedResult<RepoSummary>> =
        Result.failure(UnsupportedOperationException("Paged repo search not supported"))

    suspend fun searchUsersPaged(
        query: String,
        sort: String? = null,
        order: String? = null,
        page: Int = 1,
        perPage: Int = 20,
    ): Result<PagedResult<UserSummary>> =
        Result.failure(UnsupportedOperationException("Paged user search not supported"))

    suspend fun searchIssuesPaged(
        query: String,
        sort: String? = null,
        order: String? = null,
        page: Int = 1,
        perPage: Int = 20,
    ): Result<PagedResult<IssueSummary>> =
        Result.failure(UnsupportedOperationException("Paged issue search not supported"))

    suspend fun searchPullRequestsPaged(
        query: String,
        sort: String? = null,
        order: String? = null,
        page: Int = 1,
        perPage: Int = 20,
    ): Result<PagedResult<IssueSummary>> =
        Result.failure(UnsupportedOperationException("Paged PR search not supported"))

    suspend fun searchCodePaged(
        query: String,
        page: Int = 1,
        perPage: Int = 20,
    ): Result<PagedResult<CodeSearchMatch>> =
        Result.failure(UnsupportedOperationException("Paged code search not supported"))

    suspend fun searchCommitsPaged(
        query: String,
        sort: String? = null,
        order: String? = null,
        page: Int = 1,
        perPage: Int = 20,
    ): Result<PagedResult<CommitSearchResult>> =
        Result.failure(UnsupportedOperationException("Paged commit search not supported"))

    suspend fun searchTopicsPaged(
        query: String,
        page: Int = 1,
        perPage: Int = 30,
    ): Result<PagedResult<TopicSearchItem>> =
        Result.failure(UnsupportedOperationException("Paged topic search not supported"))

    // --- Search History ---
    fun observeSearchHistory(limit: Int = 20): Flow<List<SearchHistoryEntry>> = flowOf(emptyList())

    suspend fun recordSearchHistory(
        query: String,
        scope: String,
    ) {}

    suspend fun deleteSearchHistory(id: Long) {}

    suspend fun clearSearchHistory() {}

    // --- Paged Repository & PR Lists ---
    suspend fun getRepoIssuesPaged(
        owner: String,
        repo: String,
        state: String = "open",
        includePullRequests: Boolean = false,
        page: Int = 1,
        perPage: Int = 30,
    ): Result<PagedResult<IssueSummary>> =
        Result.failure(UnsupportedOperationException("Paged repo issues not supported"))

    suspend fun getRepoPullRequestsPaged(
        owner: String,
        repo: String,
        state: String = "open",
        page: Int = 1,
        perPage: Int = 30,
    ): Result<PagedResult<PullRequestDetail>> =
        Result.failure(UnsupportedOperationException("Paged repo PRs not supported"))

    suspend fun getRepoCommitsPaged(
        owner: String,
        repo: String,
        branch: String? = null,
        page: Int = 1,
        perPage: Int = 30,
    ): Result<PagedResult<CommitSummary>> =
        Result.failure(UnsupportedOperationException("Paged repo commits not supported"))

    suspend fun getRepoReleasesPaged(
        owner: String,
        repo: String,
        page: Int = 1,
        perPage: Int = 20,
    ): Result<PagedResult<ReleaseItem>> =
        Result.failure(UnsupportedOperationException("Paged repo releases not supported"))

    suspend fun getRepoReleaseById(
        owner: String,
        repo: String,
        releaseId: Long,
    ): Result<ReleaseItem> = Result.failure(UnsupportedOperationException("Release lookup by ID not supported"))

    suspend fun getRepoReleaseByTag(
        owner: String,
        repo: String,
        tag: String,
    ): Result<ReleaseItem> = Result.failure(UnsupportedOperationException("Release lookup by tag not supported"))

    suspend fun getRepoWorkflowRunsPaged(
        owner: String,
        repo: String,
        page: Int = 1,
        perPage: Int = 25,
        workflowId: Long? = null,
        branch: String? = null,
        status: String? = null,
        event: String? = null,
        actor: String? = null,
    ): Result<PagedResult<WorkflowRunItem>> =
        Result.failure(UnsupportedOperationException("Paged repo workflow runs not supported"))

    suspend fun getWorkflowRunById(
        owner: String,
        repo: String,
        runId: Long,
    ): Result<WorkflowRunItem> =
        Result.failure(UnsupportedOperationException("Workflow run lookup by ID not supported"))

    suspend fun getPullRequestFilesPaged(
        repoFullName: String,
        prNumber: Int,
        page: Int = 1,
        perPage: Int = 50,
    ): Result<PagedResult<DiffFile>> = Result.failure(UnsupportedOperationException("Paged PR files not supported"))

    suspend fun getCommitRangeDiffFiles(
        repoFullName: String,
        baseSha: String,
        headSha: String,
    ): Result<List<DiffFile>> = Result.failure(UnsupportedOperationException("Commit range diff not supported"))

    suspend fun compareRefs(
        repoFullName: String,
        base: String,
        head: String,
    ): Result<RepoComparison> = Result.failure(UnsupportedOperationException("Ref comparison not supported"))

    // --- Paged User Lists ---
    suspend fun getUserReposPaged(
        username: String,
        sort: String = "updated",
        page: Int = 1,
        perPage: Int = 30,
    ): Result<PagedResult<RepoSummary>> =
        Result.failure(UnsupportedOperationException("Paged user repos not supported"))

    suspend fun getUserStarredReposPaged(
        username: String,
        page: Int = 1,
        perPage: Int = 30,
    ): Result<PagedResult<RepoSummary>> =
        Result.failure(UnsupportedOperationException("Paged user starred repos not supported"))

    suspend fun getAuthenticatedUserStarredReposPaged(
        page: Int = 1,
        perPage: Int = 30,
    ): Result<PagedResult<RepoSummary>> =
        Result.failure(UnsupportedOperationException("Paged authenticated starred repos not supported"))

    suspend fun getUserFollowersPaged(
        username: String,
        page: Int = 1,
        perPage: Int = 30,
    ): Result<PagedResult<UserSummary>> =
        Result.failure(UnsupportedOperationException("Paged user followers not supported"))

    suspend fun getUserFollowingPaged(
        username: String,
        page: Int = 1,
        perPage: Int = 30,
    ): Result<PagedResult<UserSummary>> =
        Result.failure(UnsupportedOperationException("Paged user following not supported"))

    // --- Inbox Remote Done / Unsubscribe / Background Sync ---
    suspend fun markNotificationsDoneRemote(threadIds: List<String>): NotificationBatchResult =
        unsupportedNotificationBatch(threadIds, "Mark notifications done remotely not supported")

    suspend fun unmarkNotificationDone(notificationId: String): Result<Unit> =
        Result.failure(UnsupportedOperationException("Unmark notification done not supported"))

    suspend fun unsubscribeNotificationThreads(threadIds: List<String>): NotificationBatchResult =
        unsupportedNotificationBatch(threadIds, "Unsubscribe notification threads not supported")

    suspend fun syncNotificationsForBackground(): Result<List<NotificationItem>> =
        Result.failure(UnsupportedOperationException("Background notification sync not supported"))

    suspend fun loadMoreNotifications(
        page: Int,
        perPage: Int = 50,
    ): Result<PagedResult<NotificationItem>> =
        Result.success(PagedResult(items = emptyList(), page = page.coerceAtLeast(1), hasNextPage = false))

    // --- Phase 2: PR Timeline, Reviews, Full Review Threads, Check Annotations, Issue Lock & Repo Search ---

    suspend fun getIssueTimelinePaged(
        owner: String,
        repo: String,
        number: Int,
        page: Int = 1,
    ): Result<PagedResult<PrTimelineEvent>> =
        Result.failure(UnsupportedOperationException("Issue timeline not supported"))

    suspend fun getPullRequestReviews(
        owner: String,
        repo: String,
        number: Int,
    ): Result<List<PrReviewSummary>> = Result.failure(UnsupportedOperationException("PR reviews not supported"))

    suspend fun getCommentModerationStates(nodeIds: List<String>): Result<Map<String, CommentModerationState>> =
        Result.success(emptyMap())

    suspend fun minimizeComment(
        subjectId: String,
        classifier: String,
    ): Result<CommentModerationState> = Result.failure(UnsupportedOperationException("Minimize comment not supported"))

    suspend fun unminimizeComment(subjectId: String): Result<CommentModerationState> =
        Result.failure(UnsupportedOperationException("Unminimize comment not supported"))

    suspend fun dismissPullRequestReview(
        pullRequestReviewId: String,
        message: String,
    ): Result<Unit> = Result.failure(UnsupportedOperationException("Dismiss pull request review not supported"))

    suspend fun replyToReviewThread(
        threadId: String,
        body: String,
    ): Result<PrReviewThreadComment> =
        Result.failure(UnsupportedOperationException("Reply to review thread not supported"))

    fun observePendingPullRequestReview(
        repoFullName: String,
        prNumber: Int,
    ): Flow<PendingPullRequestReview?> = kotlinx.coroutines.flow.flowOf(null)

    suspend fun getPendingPullRequestReview(
        owner: String,
        repo: String,
        number: Int,
    ): Result<PendingPullRequestReview?> = Result.success(null)

    suspend fun startPendingPullRequestReview(
        owner: String,
        repo: String,
        number: Int,
        commitOid: String? = null,
    ): Result<PendingPullRequestReview> =
        Result.failure(UnsupportedOperationException("Pending pull request review not supported"))

    suspend fun submitPendingPullRequestReview(
        repoFullName: String,
        prNumber: Int,
        pullRequestReviewId: String,
        event: String,
        body: String,
    ): Result<Unit> = Result.failure(UnsupportedOperationException("Submit pending review not supported"))

    suspend fun deletePendingPullRequestReview(
        repoFullName: String,
        prNumber: Int,
        pullRequestReviewId: String,
    ): Result<Unit> = Result.failure(UnsupportedOperationException("Delete pending review not supported"))

    suspend fun createPullRequestReviewThread(
        owner: String,
        repo: String,
        number: Int,
        path: String,
        startLine: Int?,
        line: Int,
        side: String = "RIGHT",
        body: String,
        pullRequestReviewId: String? = null,
    ): Result<PullRequestReviewThread> =
        Result.failure(UnsupportedOperationException("Create review thread not supported"))

    suspend fun setPullRequestFileViewed(
        owner: String,
        repo: String,
        number: Int,
        path: String,
        viewed: Boolean,
    ): Result<Unit> = Result.failure(UnsupportedOperationException("Set PR file viewed not supported"))

    suspend fun getCheckRunAnnotations(
        owner: String,
        repo: String,
        checkRunId: Long,
    ): Result<List<CheckRunAnnotation>> =
        Result.failure(UnsupportedOperationException("Check run annotations not supported"))

    suspend fun lockIssue(
        owner: String,
        repo: String,
        number: Int,
        lockReason: String? = null,
    ): Result<Unit> = Result.failure(UnsupportedOperationException("Lock issue not supported"))

    suspend fun unlockIssue(
        owner: String,
        repo: String,
        number: Int,
    ): Result<Unit> = Result.failure(UnsupportedOperationException("Unlock issue not supported"))

    suspend fun searchRepoIssuesPaged(
        owner: String,
        repo: String,
        isPullRequest: Boolean? = null,
        state: String? = null,
        query: String = "",
        label: String? = null,
        author: String? = null,
        sort: String? = null,
        page: Int = 1,
        perPage: Int = 30,
    ): Result<PagedResult<IssueSummary>> =
        Result.failure(UnsupportedOperationException("Repo issue search not supported"))

    // --- Phase 3: Discussions (B1) ---

    suspend fun getRepoDiscussionCategories(
        owner: String,
        repo: String,
    ): Result<List<DiscussionCategory>> =
        Result.failure(UnsupportedOperationException("Discussion categories not supported"))

    suspend fun getRepoDiscussions(
        owner: String,
        repo: String,
        categoryId: String? = null,
        pageSize: Int = 25,
        after: String? = null,
    ): Result<CursorPagedResult<DiscussionSummary>> =
        Result.failure(UnsupportedOperationException("Discussions not supported"))

    suspend fun getDiscussionDetail(
        owner: String,
        repo: String,
        number: Int,
    ): Result<DiscussionDetail> = Result.failure(UnsupportedOperationException("Discussion detail not supported"))

    suspend fun createDiscussion(
        owner: String,
        repo: String,
        categoryId: String,
        title: String,
        body: String,
    ): Result<DiscussionSummary> = Result.failure(UnsupportedOperationException("Create discussion not supported"))

    suspend fun addDiscussionComment(
        discussionId: String,
        body: String,
        replyToId: String? = null,
    ): Result<DiscussionComment> = Result.failure(UnsupportedOperationException("Add discussion comment not supported"))

    suspend fun markDiscussionCommentAsAnswer(
        commentId: String,
        isAnswer: Boolean,
    ): Result<Unit> = Result.failure(UnsupportedOperationException("Mark discussion answer not supported"))

    // --- Phase 3: File Tree, File CRUD & Branch Management (B2 & B3) ---

    suspend fun getRepoFileTree(
        owner: String,
        repo: String,
        ref: String,
    ): Result<List<String>> = Result.failure(UnsupportedOperationException("Repo file tree not supported"))

    suspend fun upsertRepoFile(
        owner: String,
        repo: String,
        path: String,
        contentUtf8: String,
        commitMessage: String,
        branch: String,
        sha: String? = null,
    ): Result<String> = Result.failure(UnsupportedOperationException("Upsert repo file not supported"))

    suspend fun deleteRepoFile(
        owner: String,
        repo: String,
        path: String,
        commitMessage: String,
        branch: String,
        sha: String,
    ): Result<Unit> = Result.failure(UnsupportedOperationException("Delete repo file not supported"))

    suspend fun createBranch(
        owner: String,
        repo: String,
        newBranchName: String,
        fromBranch: String,
    ): Result<Unit> = Result.failure(UnsupportedOperationException("Create branch not supported"))

    suspend fun deleteBranch(
        owner: String,
        repo: String,
        branchName: String,
    ): Result<Unit> = Result.failure(UnsupportedOperationException("Delete branch not supported"))

    // --- Phase 3: File Commit History & Commit Comments (B4) ---

    suspend fun getRepoFileCommitsPaged(
        owner: String,
        repo: String,
        path: String,
        ref: String? = null,
        page: Int = 1,
    ): Result<PagedResult<CommitSummary>> = Result.failure(UnsupportedOperationException("File commits not supported"))

    suspend fun getRepoFileBlame(
        owner: String,
        repo: String,
        path: String,
        ref: String,
    ): Result<List<BlameRange>> = Result.failure(UnsupportedOperationException("File blame not supported"))

    suspend fun getCommitComments(
        owner: String,
        repo: String,
        sha: String,
    ): Result<List<CommitCommentItem>> = Result.failure(UnsupportedOperationException("Commit comments not supported"))

    suspend fun addCommitComment(
        owner: String,
        repo: String,
        sha: String,
        body: String,
        path: String? = null,
        line: Int? = null,
    ): Result<CommitCommentItem> = Result.failure(UnsupportedOperationException("Add commit comment not supported"))

    // --- Phase 3: Gist CRUD & Comments (B5) ---

    suspend fun createGist(
        description: String,
        files: Map<String, String>,
        isPublic: Boolean,
    ): Result<GistSummary> = Result.failure(UnsupportedOperationException("Create gist not supported"))

    suspend fun updateGist(
        gistId: String,
        description: String,
        files: Map<String, String?>,
    ): Result<GistSummary> = Result.failure(UnsupportedOperationException("Update gist not supported"))

    suspend fun deleteGist(gistId: String): Result<Unit> =
        Result.failure(UnsupportedOperationException("Delete gist not supported"))

    suspend fun getGistComments(
        gistId: String,
        page: Int = 1,
        perPage: Int = 100,
    ): Result<PagedResult<GistCommentItem>> =
        Result.failure(UnsupportedOperationException("Gist comments not supported"))

    suspend fun addGistComment(
        gistId: String,
        body: String,
    ): Result<GistCommentItem> = Result.failure(UnsupportedOperationException("Add gist comment not supported"))

    // --- Phase 3: Star Lists Write, Org Members & Teams (B7, B8) ---

    suspend fun createStarList(
        name: String,
        description: String? = null,
    ): Result<UserStarList> =
        createUserStarList(
            name = name,
            description = description.orEmpty(),
            isPrivate = false,
        )

    suspend fun deleteStarList(listId: String): Result<Unit> =
        Result.failure(UnsupportedOperationException("Delete star list not supported"))

    suspend fun updateRepoStarLists(
        owner: String,
        repo: String,
        listIds: List<String>,
    ): Result<List<String>> = Result.failure(UnsupportedOperationException("Update repo star lists not supported"))

    suspend fun getOrgMembersPaged(
        org: String,
        page: Int = 1,
    ): Result<PagedResult<UserSummary>> = Result.failure(UnsupportedOperationException("Org members not supported"))

    suspend fun getOrgTeams(org: String): Result<List<OrgTeamSummary>> =
        Result.failure(UnsupportedOperationException("Org teams not supported"))

    // --- Phase 3: Repo Governance, Actions Artifacts & Security Alerts (B9, B10, B12) ---

    suspend fun getRepoContributorStats(
        owner: String,
        repo: String,
    ): Result<List<RepoContributor>> =
        Result.failure(UnsupportedOperationException("Repo contributor stats not supported"))

    suspend fun updateRepoTopics(
        owner: String,
        repo: String,
        topics: List<String>,
    ): Result<List<String>> = Result.failure(UnsupportedOperationException("Update repo topics not supported"))

    suspend fun getRepoSettings(
        owner: String,
        repo: String,
    ): Result<RepoSettings> = Result.failure(UnsupportedOperationException("Repo settings not supported"))

    suspend fun updateRepoSettings(
        owner: String,
        repo: String,
        request: UpdateRepoSettingsRequest,
    ): Result<RepoSettings> = Result.failure(UnsupportedOperationException("Update repo settings not supported"))

    suspend fun createRelease(
        owner: String,
        repo: String,
        tagName: String,
        name: String,
        body: String,
        draft: Boolean = false,
        prerelease: Boolean = false,
    ): Result<ReleaseItem> = Result.failure(UnsupportedOperationException("Create release not supported"))

    suspend fun updateRelease(
        owner: String,
        repo: String,
        releaseId: Long,
        tagName: String,
        name: String,
        body: String,
        draft: Boolean,
        prerelease: Boolean,
    ): Result<ReleaseItem> = Result.failure(UnsupportedOperationException("Update release not supported"))

    suspend fun deleteRelease(
        owner: String,
        repo: String,
        releaseId: Long,
    ): Result<Unit> = Result.failure(UnsupportedOperationException("Delete release not supported"))

    suspend fun generateReleaseNotes(
        owner: String,
        repo: String,
        tagName: String,
    ): Result<String> = Result.failure(UnsupportedOperationException("Generate release notes not supported"))

    suspend fun getWorkflowRunArtifacts(
        owner: String,
        repo: String,
        runId: Long,
    ): Result<List<WorkflowArtifact>> =
        Result.failure(UnsupportedOperationException("Workflow run artifacts not supported"))

    suspend fun resolveArtifactDownloadUrl(
        owner: String,
        repo: String,
        artifactId: Long,
    ): Result<String> = Result.failure(UnsupportedOperationException("Resolve artifact download URL not supported"))

    suspend fun getDependabotAlerts(
        owner: String,
        repo: String,
        after: String? = null,
        perPage: Int = 50,
    ): Result<CursorPagedResult<SecurityAlertItem>> =
        Result.failure(UnsupportedOperationException("Dependabot alerts not supported"))

    // --- Phase 4: Local Saved Replies (B11) & Offline Pending Actions ---

    fun observeSavedReplies(): Flow<List<SavedReply>> = flowOf(emptyList())

    fun observeSavedReplyCount(): Flow<Int> = observeSavedReplies().map { it.size }.distinctUntilChanged()

    suspend fun saveSavedReply(
        title: String,
        body: String,
        id: Long = 0L,
    ): Result<Long> = Result.failure(UnsupportedOperationException("Saved replies not supported"))

    suspend fun deleteSavedReply(id: Long): Result<Unit> =
        Result.failure(UnsupportedOperationException("Delete saved reply not supported"))

    fun observePendingActions(): Flow<List<OfflinePendingAction>> = flowOf(emptyList())

    fun observeOfflineActionQueuedEvents(): Flow<OfflineActionQueuedEvent> = emptyFlow()

    suspend fun replayPendingActions(): Result<Int> = Result.success(0)

    suspend fun retryFailedAction(actionId: Long): Result<Int> = Result.success(0)

    suspend fun retryAllFailedActions(): Result<Int> = Result.success(0)

    suspend fun discardPendingAction(actionId: Long): Result<Unit> = Result.success(Unit)

    suspend fun discardAllFailedActions(): Result<Int> = Result.success(0)

    suspend fun getThreadSubscription(
        owner: String,
        repo: String,
        number: Int,
        isPullRequest: Boolean,
    ): Result<ThreadSubscriptionStatus> =
        Result.failure(UnsupportedOperationException("Thread subscription not supported"))

    suspend fun updateThreadSubscription(
        subscribableId: String,
        state: ThreadSubscriptionState,
    ): Result<ThreadSubscriptionState> =
        Result.failure(UnsupportedOperationException("Thread subscription update not supported"))

    suspend fun getPullRequestDetailExtras(
        owner: String,
        repo: String,
        number: Int,
    ): Result<PullRequestDetailExtras> {
        val subscriptionResult =
            getThreadSubscription(
                owner = owner,
                repo = repo,
                number = number,
                isPullRequest = true,
            )
        val pendingResult = getPendingPullRequestReview(owner, repo, number)
        if (subscriptionResult.isFailure && pendingResult.isFailure) {
            return Result.failure(
                subscriptionResult.exceptionOrNull()
                    ?: pendingResult.exceptionOrNull()
                    ?: IllegalStateException("Failed to fetch pull request extras"),
            )
        }
        return Result.success(
            PullRequestDetailExtras(
                subscription = subscriptionResult.getOrNull(),
                pendingReview = pendingResult.getOrNull(),
            ),
        )
    }

    suspend fun getPullRequestDiffReviewMetadata(
        owner: String,
        repo: String,
        number: Int,
    ): Result<PullRequestDiffReviewMetadata> {
        val threadsResult = getPullRequestReviewThreads(owner, repo, number)
        val pendingResult = getPendingPullRequestReview(owner, repo, number)
        val threads = threadsResult.getOrElse { return Result.failure(it) }
        return Result.success(
            PullRequestDiffReviewMetadata(
                reviewThreads = threads,
                pendingReview = pendingResult.getOrNull(),
            ),
        )
    }

    suspend fun getIssueRelationships(
        owner: String,
        repo: String,
        number: Int,
        first: Int = 10,
    ): Result<IssueRelationships> = Result.success(IssueRelationships())

    suspend fun getMoreIssueSubIssues(
        owner: String,
        repo: String,
        number: Int,
        after: String,
        first: Int = 10,
    ): Result<CursorPagedResult<LinkedIssueSummary>> =
        Result.success(CursorPagedResult(items = emptyList(), hasNextPage = false))

    suspend fun getPullRequestRelationships(
        owner: String,
        repo: String,
        number: Int,
    ): Result<PullRequestRelationships> = Result.success(PullRequestRelationships())
}

data class PullRequestDetailExtras(
    val subscription: ThreadSubscriptionStatus?,
    val pendingReview: PendingPullRequestReview?,
)

data class PullRequestDiffReviewMetadata(
    val reviewThreads: List<PullRequestReviewThread>,
    val pendingReview: PendingPullRequestReview?,
)

private fun unsupportedNotificationBatch(
    ids: List<String>,
    message: String,
): NotificationBatchResult {
    val uniqueCount = ids.distinct().size
    if (uniqueCount == 0) return NotificationBatchResult()
    return NotificationBatchResult(
        failedCount = uniqueCount,
        lastError = UnsupportedOperationException(message),
    )
}

private suspend fun runFallbackNotificationBatch(
    ids: List<String>,
    action: suspend (String) -> Result<Unit>,
): NotificationBatchResult {
    val uniqueIds = ids.distinct()
    if (uniqueIds.isEmpty()) return NotificationBatchResult()
    val succeeded = ArrayList<String>(uniqueIds.size)
    val queued = ArrayList<String>()
    var failedCount = 0
    var lastError: Throwable? = null
    uniqueIds.forEach { id ->
        action(id)
            .onSuccess { succeeded += id }
            .onFailure { error ->
                if (error is OfflineActionQueuedException) {
                    queued += id
                } else {
                    failedCount++
                    lastError = error
                }
            }
    }
    return NotificationBatchResult(
        succeededIds = succeeded,
        queuedIds = queued,
        failedCount = failedCount,
        lastError = lastError,
    )
}
