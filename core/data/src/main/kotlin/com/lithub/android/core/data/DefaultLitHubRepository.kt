package com.lithub.android.core.data

import com.lithub.android.core.database.NotificationDao
import com.lithub.android.core.database.NotificationEntity
import com.lithub.android.core.database.RepoDao
import com.lithub.android.core.database.RepoEntity
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.TimelineComment
import com.lithub.android.core.network.GitHubApiService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultLitHubRepository @Inject constructor(
    private val repoDao: RepoDao,
    private val notificationDao: NotificationDao,
    private val preferences: UserPreferencesDataStore,
    private val apiService: GitHubApiService,
) : LitHubRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val pullRequestsFlow = MutableStateFlow(LitHubSeedData.pullRequests)
    private val diffFilesFlow = MutableStateFlow(LitHubSeedData.diffFiles)
    private val activityEventsFlow = MutableStateFlow(LitHubSeedData.activityEvents)

    init {
        scope.launch {
            seedIfEmpty()
        }
    }

    private suspend fun seedIfEmpty() {
        if (repoDao.count() == 0) {
            repoDao.upsertAll(LitHubSeedData.repos.map { it.toEntity() })
        }
        if (notificationDao.count() == 0) {
            notificationDao.upsertAll(LitHubSeedData.notifications.map { it.toEntity() })
        }
    }

    override fun observePinnedRepos(): Flow<List<RepoSummary>> =
        repoDao.observePinned().map { list -> list.map { it.toModel() } }

    override fun observeAllRepos(): Flow<List<RepoSummary>> =
        repoDao.observeAll().map { list -> list.map { it.toModel() } }

    override fun observeRepo(owner: String, name: String): Flow<RepoSummary?> =
        repoDao.observeByFullName(owner, name).map { it?.toModel() }

    override fun observeActivePullRequests(): Flow<List<PullRequestDetail>> = pullRequestsFlow

    override fun observePullRequest(repoFullName: String, number: Int): Flow<PullRequestDetail?> =
        pullRequestsFlow.map { list ->
            list.firstOrNull { it.repoFullName == repoFullName && it.number == number }
                ?: list.firstOrNull()
        }

    override fun observeNotifications(): Flow<List<NotificationItem>> =
        notificationDao.observeAll().map { list -> list.map { it.toModel() } }

    override fun observeDiffFiles(repoFullName: String, prNumber: Int): Flow<List<DiffFile>> =
        diffFilesFlow

    override fun observeCodeFile(repoFullName: String, path: String): Flow<CodeFile> =
        MutableStateFlow(
            LitHubSeedData.sampleCodeFile.copy(
                repoFullName = repoFullName.ifBlank { LitHubSeedData.sampleCodeFile.repoFullName },
                path = path.ifBlank { LitHubSeedData.sampleCodeFile.path },
            ),
        )

    override fun observeActivityEvents(): Flow<List<ActivityEvent>> = activityEventsFlow

    override fun searchCode(query: String): Flow<List<CodeSearchMatch>> =
        MutableStateFlow(LitHubSeedData.codeSearchMatches).map { matches ->
            if (query.isBlank()) {
                matches
            } else {
                matches.filter {
                    it.filePath.contains(query, ignoreCase = true) ||
                        it.matchedLine.contains(query, ignoreCase = true) ||
                        it.repoFullName.contains(query, ignoreCase = true)
                }
            }
        }

    override fun searchRepos(query: String): Flow<List<RepoSummary>> =
        observeAllRepos().map { repos ->
            if (query.isBlank()) {
                repos
            } else {
                repos.filter {
                    it.fullName.contains(query, ignoreCase = true) ||
                        it.description.contains(query, ignoreCase = true) ||
                        it.primaryLanguage.contains(query, ignoreCase = true)
                }
            }
        }

    override fun observeThemeMode(): Flow<ThemeMode> = preferences.themeMode

    override suspend fun setThemeMode(mode: ThemeMode) {
        preferences.setThemeMode(mode)
    }

    override suspend fun toggleRepoStar(repoId: String) {
        repoDao.toggleStar(repoId)
    }

    override suspend fun markNotificationDone(notificationId: String) {
        notificationDao.markDone(notificationId)
    }

    override suspend fun toggleNotificationSaved(notificationId: String) {
        notificationDao.toggleSaved(notificationId)
    }

    override suspend fun markNotificationRead(notificationId: String) {
        notificationDao.markRead(notificationId)
    }

    override suspend fun toggleDiffFileViewed(
        repoFullName: String,
        prNumber: Int,
        filePath: String,
    ) {
        diffFilesFlow.update { files ->
            files.map { file ->
                if (file.path == filePath) file.copy(isViewed = !file.isViewed) else file
            }
        }
    }

    override suspend fun addPullRequestComment(
        repoFullName: String,
        prNumber: Int,
        body: String,
    ) {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return
        val newComment = TimelineComment(
            id = "local-${System.currentTimeMillis()}",
            authorLogin = "you",
            authorRole = "Reviewer",
            body = trimmed,
            createdAtRelative = "Just now",
            isPendingSync = preferences.getAccessToken().isNullOrBlank(),
        )
        pullRequestsFlow.update { list ->
            list.map { pr ->
                if (pr.repoFullName == repoFullName && pr.number == prNumber) {
                    pr.copy(comments = pr.comments + newComment)
                } else {
                    pr
                }
            }
        }
    }

    override suspend fun approvePullRequest(repoFullName: String, prNumber: Int) {
        addPullRequestComment(
            repoFullName = repoFullName,
            prNumber = prNumber,
            body = "Approved changes — LGTM!",
        )
    }

    override suspend fun syncWithGitHub(): Result<Unit> = runCatching {
        val token = preferences.getAccessToken()
        if (token.isNullOrBlank()) {
            seedIfEmpty()
            return@runCatching
        }
        val remoteRepos = apiService.getUserRepos()
        if (remoteRepos.isNotEmpty()) {
            repoDao.upsertAll(
                remoteRepos.map { dto ->
                    RepoEntity(
                        id = dto.id.toString(),
                        owner = dto.owner.login,
                        name = dto.name,
                        description = dto.description.orEmpty(),
                        primaryLanguage = dto.language ?: "Kotlin",
                        languageColorHex = 0xFF7F52FF,
                        starsCount = dto.stargazersCount,
                        forksCount = dto.forksCount,
                        openIssuesCount = dto.openIssuesCount,
                        openPrsCount = 0,
                        defaultBranch = dto.defaultBranch,
                        isStarred = false,
                        isPinned = true,
                        isPrivate = dto.private,
                        updatedAtRelative = "Synced",
                        readmePreview = "",
                    )
                },
            )
        }
        val remoteNotifs = apiService.getNotifications()
        if (remoteNotifs.isNotEmpty()) {
            notificationDao.upsertAll(
                remoteNotifs.map { dto ->
                    NotificationEntity(
                        id = dto.id,
                        repoFullName = dto.repository.fullName,
                        title = dto.subject.title,
                        subjectType = dto.subject.type,
                        subjectNumber = dto.subject.url?.substringAfterLast("/")?.toIntOrNull(),
                        reason = dto.reason.uppercase(),
                        authorLogin = dto.repository.owner.login,
                        updatedAtRelative = "Synced",
                        isUnread = dto.unread,
                        isSaved = false,
                        isDone = false,
                        groupSection = "TODAY",
                    )
                },
            )
        }
    }.onFailure { error ->
        Timber.w(error, "GitHub sync skipped or failed; serving offline cache")
    }
}

private fun RepoSummary.toEntity() = RepoEntity(
    id = id,
    owner = owner,
    name = name,
    description = description,
    primaryLanguage = primaryLanguage,
    languageColorHex = languageColorHex,
    starsCount = starsCount,
    forksCount = forksCount,
    openIssuesCount = openIssuesCount,
    openPrsCount = openPrsCount,
    defaultBranch = defaultBranch,
    isStarred = isStarred,
    isPinned = isPinned,
    isPrivate = isPrivate,
    updatedAtRelative = updatedAtRelative,
    readmePreview = readmePreview,
)

private fun RepoEntity.toModel() = RepoSummary(
    id = id,
    owner = owner,
    name = name,
    description = description,
    primaryLanguage = primaryLanguage,
    languageColorHex = languageColorHex,
    starsCount = starsCount,
    forksCount = forksCount,
    openIssuesCount = openIssuesCount,
    openPrsCount = openPrsCount,
    defaultBranch = defaultBranch,
    isStarred = isStarred,
    isPinned = isPinned,
    isPrivate = isPrivate,
    updatedAtRelative = updatedAtRelative,
    readmePreview = readmePreview,
)

private fun NotificationItem.toEntity() = NotificationEntity(
    id = id,
    repoFullName = repoFullName,
    title = title,
    subjectType = subjectType,
    subjectNumber = subjectNumber,
    reason = reason.name,
    authorLogin = authorLogin,
    updatedAtRelative = updatedAtRelative,
    isUnread = isUnread,
    isSaved = isSaved,
    isDone = isDone,
    groupSection = groupSection,
)

private fun NotificationEntity.toModel() = NotificationItem(
    id = id,
    repoFullName = repoFullName,
    title = title,
    subjectType = subjectType,
    subjectNumber = subjectNumber,
    reason = runCatching { NotificationReason.valueOf(reason) }.getOrDefault(NotificationReason.MENTION),
    authorLogin = authorLogin,
    updatedAtRelative = updatedAtRelative,
    isUnread = isUnread,
    isSaved = isSaved,
    isDone = isDone,
    groupSection = groupSection,
)
