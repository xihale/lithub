package com.lithub.android.core.data

import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.ThemeMode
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
    fun searchCode(query: String): Flow<List<CodeSearchMatch>>
    fun searchRepos(query: String): Flow<List<RepoSummary>>
    fun observeThemeMode(): Flow<ThemeMode>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun toggleRepoStar(repoId: String)
    suspend fun markNotificationDone(notificationId: String)
    suspend fun toggleNotificationSaved(notificationId: String)
    suspend fun markNotificationRead(notificationId: String)
    suspend fun toggleDiffFileViewed(repoFullName: String, prNumber: Int, filePath: String)
    suspend fun addPullRequestComment(repoFullName: String, prNumber: Int, body: String)
    suspend fun approvePullRequest(repoFullName: String, prNumber: Int)
    suspend fun refreshAll(): Result<Unit>
    suspend fun syncWithGitHub(): Result<Unit>
}
