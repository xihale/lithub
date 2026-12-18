package com.lithub.android.core.data

import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.CommitDetail
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.CreateRepoRequest
import com.lithub.android.core.model.CreatedIssue
import com.lithub.android.core.model.CreatedRepo
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.InlineReviewComment
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.ReleaseItem
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoContentItem
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.TimelineComment
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.core.model.UserSummary
import com.lithub.android.core.model.WorkflowJobItem
import com.lithub.android.core.model.WorkflowRunItem
import kotlinx.coroutines.flow.Flow

interface LitHubRepository {
    fun observePinnedRepos(): Flow<List<RepoSummary>>
    fun observeAllRepos(): Flow<List<RepoSummary>>
    fun observeRepo(owner: String, name: String): Flow<RepoSummary?>
    fun observeActivePullRequests(): Flow<List<PullRequestDetail>>
    fun observePullRequest(repoFullName: String, number: Int): Flow<PullRequestDetail?>
    fun observeNotifications(): Flow<List<NotificationItem>>
    fun observeDiffFiles(repoFullName: String, prNumber: Int): Flow<List<DiffFile>>
    fun observeCodeFile(repoFullName: String, path: String): Flow<CodeFile>
    fun observeActivityEvents(): Flow<List<ActivityEvent>>
    fun observeRecentActivity(): Flow<List<ActivityEvent>> = observeActivityEvents()
    fun searchCode(query: String): Flow<List<CodeSearchMatch>>
    fun searchRepos(query: String): Flow<List<RepoSummary>>
    fun searchRepos(query: String, sort: String?): Flow<List<RepoSummary>>
    fun searchRepositories(query: String): Flow<List<RepoSummary>> = searchRepos(query)
    fun searchUsers(query: String, sort: String? = null): Flow<List<UserSummary>>
    suspend fun getRepoOverview(owner: String, name: String): RepoSummary?
    suspend fun getPullRequestDetail(repoFullName: String, number: Int): PullRequestDetail?
    suspend fun getDiffFiles(repoFullName: String, number: Int): List<DiffFile>
    fun observeThemeMode(): Flow<ThemeMode>
    suspend fun setThemeMode(mode: ThemeMode)
    fun observeCodeTheme(): Flow<CodeTheme>
    suspend fun setCodeTheme(theme: CodeTheme)
    suspend fun toggleRepoStar(repoId: String)
    suspend fun toggleStar(owner: String, name: String)
    suspend fun markNotificationDone(notificationId: String)
    suspend fun markNotificationDoneResult(notificationId: String): Result<Unit>
    suspend fun toggleNotificationSaved(notificationId: String)
    suspend fun markNotificationRead(notificationId: String)
    suspend fun markNotificationReadResult(notificationId: String): Result<Unit>
    suspend fun markAllNotificationsRead(): Result<Unit>
    suspend fun toggleDiffFileViewed(repoFullName: String, prNumber: Int, filePath: String)
    suspend fun addPullRequestComment(repoFullName: String, prNumber: Int, body: String)
    suspend fun postPullRequestComment(repoFullName: String, prNumber: Int, body: String): Result<TimelineComment>
    suspend fun approvePullRequest(repoFullName: String, prNumber: Int)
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
    ): Result<Unit>
    suspend fun createIssue(
        owner: String,
        repo: String,
        title: String,
        body: String = "",
    ): Result<CreatedIssue>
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
    suspend fun syncWithGitHub(): Result<Unit>
    suspend fun clearLocalData()

    // --- Users & Social ---
    suspend fun getUserProfile(username: String): Result<UserProfileDetail>
    suspend fun getUserRepos(username: String, sort: String = "updated"): Result<List<RepoSummary>>
    suspend fun getUserStarredRepos(username: String): Result<List<RepoSummary>>
    suspend fun getAuthenticatedUserStarredRepos(): Result<List<RepoSummary>>
    suspend fun getUserFollowers(username: String): Result<List<UserSummary>>
    suspend fun getUserFollowing(username: String): Result<List<UserSummary>>
    suspend fun getUserPublicEvents(username: String): Result<List<GitHubEventItem>>
    suspend fun getReceivedEvents(username: String? = null): Result<List<GitHubEventItem>>
    suspend fun getUserGists(username: String): Result<List<GistSummary>>
    suspend fun getGistDetail(gistId: String): Result<GistSummary>
    suspend fun followUser(username: String): Result<Unit>
    suspend fun unfollowUser(username: String): Result<Unit>
    suspend fun createRepository(request: CreateRepoRequest): Result<CreatedRepo>

    // --- Repository Deep Dive ---
    suspend fun getRepoBranches(owner: String, repo: String): Result<List<RepoBranchItem>>
    suspend fun getRepoTags(owner: String, repo: String): Result<List<RepoBranchItem>>
    suspend fun getRepoCommits(owner: String, repo: String, branch: String? = null): Result<List<CommitSummary>>
    suspend fun getCommitDetail(owner: String, repo: String, sha: String): Result<CommitDetail>
    suspend fun getRepoReleases(owner: String, repo: String): Result<List<ReleaseItem>>
    suspend fun getRepoWorkflowRuns(owner: String, repo: String): Result<List<WorkflowRunItem>>
    suspend fun getWorkflowRunJobs(owner: String, name: String, runId: Long): Result<List<WorkflowJobItem>>
    suspend fun getWorkflowJobLogs(owner: String, name: String, jobId: Long): Result<String>
    suspend fun getRepoContributors(owner: String, repo: String): Result<List<UserSummary>>
    suspend fun getRepoStargazers(owner: String, repo: String): Result<List<UserSummary>>
    suspend fun setRepoWatching(owner: String, repo: String, watch: Boolean): Result<Boolean>
    suspend fun forkRepository(owner: String, repo: String): Result<RepoSummary>
    suspend fun getRepoIssues(
        owner: String,
        repo: String,
        state: String = "open",
        includePullRequests: Boolean = false,
    ): Result<List<IssueSummary>>
    suspend fun getRepoPullRequests(
        owner: String,
        repo: String,
        state: String = "open",
    ): Result<List<PullRequestDetail>>

    // --- Issues & PR Write Actions ---
    suspend fun getIssueDetail(owner: String, repo: String, number: Int): Result<IssueDetail>
    suspend fun updateIssue(
        owner: String,
        repo: String,
        number: Int,
        title: String? = null,
        body: String? = null,
        state: String? = null,
    ): Result<IssueDetail>
    suspend fun postIssueComment(owner: String, repo: String, number: Int, body: String): Result<TimelineComment>
    suspend fun addIssueReaction(owner: String, repo: String, number: Int, content: String): Result<Unit>
    suspend fun updatePullRequest(
        repoFullName: String,
        prNumber: Int,
        title: String? = null,
        body: String? = null,
        state: String? = null,
    ): Result<PullRequestDetail>
    suspend fun getPullRequestCommits(repoFullName: String, prNumber: Int): Result<List<CommitSummary>>
    suspend fun createPullRequestInlineComment(
        repoFullName: String,
        prNumber: Int,
        body: String,
        commitId: String,
        path: String,
        line: Int,
        side: String = "RIGHT",
    ): Result<InlineReviewComment>
    suspend fun muteNotificationThread(threadId: String): Result<Unit>
}
