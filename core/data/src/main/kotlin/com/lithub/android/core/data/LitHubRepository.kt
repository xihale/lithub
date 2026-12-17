package com.lithub.android.core.data

import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.CreatedIssue
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoContentItem
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.TimelineComment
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
    fun searchRepositories(query: String): Flow<List<RepoSummary>> = searchRepos(query)
    suspend fun getRepoOverview(owner: String, name: String): RepoSummary?
    suspend fun getPullRequestDetail(repoFullName: String, number: Int): PullRequestDetail?
    suspend fun getDiffFiles(repoFullName: String, number: Int): List<DiffFile>
    fun observeThemeMode(): Flow<ThemeMode>
    suspend fun setThemeMode(mode: ThemeMode)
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
}
