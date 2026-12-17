package com.lithub.android.core.data

import com.lithub.android.core.database.NotificationDao
import com.lithub.android.core.database.NotificationEntity
import com.lithub.android.core.database.RepoDao
import com.lithub.android.core.database.RepoEntity
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.CreatedIssue
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.DiffHunk
import com.lithub.android.core.model.DiffLine
import com.lithub.android.core.model.DiffLineType
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.PrCheckRun
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoContentItem
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.TimelineComment
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubCheckRunDto
import com.lithub.android.core.network.GitHubContentItemDto
import com.lithub.android.core.network.GitHubCreateCommentRequestDto
import com.lithub.android.core.network.GitHubCreateIssueRequestDto
import com.lithub.android.core.network.GitHubCreateReviewRequestDto
import com.lithub.android.core.network.GitHubEventDto
import com.lithub.android.core.network.GitHubIssueCommentDto
import com.lithub.android.core.network.GitHubMarkNotificationsReadRequestDto
import com.lithub.android.core.network.GitHubMergePullRequestRequestDto
import com.lithub.android.core.network.GitHubPullRequestDto
import com.lithub.android.core.network.GitHubPullRequestFileDto
import com.lithub.android.core.network.GitHubRepoDto
import com.lithub.android.core.network.GitHubSearchIssueItemDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import timber.log.Timber
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.time.Instant
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultLitHubRepository @Inject constructor(
    private val repoDao: RepoDao,
    private val notificationDao: NotificationDao,
    private val preferences: UserPreferencesDataStore,
    private val apiService: GitHubApiService,
) : LitHubRepository {

    private val pullRequestsFlow = MutableStateFlow<List<PullRequestDetail>>(emptyList())
    private val prDetailsCache = MutableStateFlow<Map<String, PullRequestDetail>>(emptyMap())
    private val diffFilesCache = MutableStateFlow<Map<String, List<DiffFile>>>(emptyMap())
    private val activityEventsFlow = MutableStateFlow<List<ActivityEvent>>(emptyList())

    override fun observePinnedRepos(): Flow<List<RepoSummary>> =
        repoDao.observePinned().map { list -> list.map { it.toModel() } }

    override fun observeAllRepos(): Flow<List<RepoSummary>> =
        repoDao.observeAll().map { list -> list.map { it.toModel() } }

    override fun observeRepo(owner: String, name: String): Flow<RepoSummary?> =
        repoDao.observeByFullName(owner, name).map { it?.toModel() }

    override fun observeActivePullRequests(): Flow<List<PullRequestDetail>> = pullRequestsFlow

    override fun observePullRequest(repoFullName: String, number: Int): Flow<PullRequestDetail?> =
        combine(prDetailsCache, pullRequestsFlow) { cache, active ->
            cache[prCacheKey(repoFullName, number)]
                ?: active.firstOrNull {
                    it.repoFullName.equals(repoFullName, ignoreCase = true) && it.number == number
                }
        }

    override fun observeNotifications(): Flow<List<NotificationItem>> =
        notificationDao.observeAll().map { list -> list.map { it.toModel() } }

    override fun observeDiffFiles(repoFullName: String, prNumber: Int): Flow<List<DiffFile>> =
        diffFilesCache.map { it[prCacheKey(repoFullName, prNumber)].orEmpty() }

    override fun observeCodeFile(repoFullName: String, path: String): Flow<CodeFile> =
        flowOf(
            CodeFile(
                repoFullName = repoFullName,
                path = path,
                branch = "main",
                language = path.substringAfterLast('.', missingDelimiterValue = "").ifBlank { "text" },
                lines = emptyList(),
            ),
        )

    override fun observeActivityEvents(): Flow<List<ActivityEvent>> = activityEventsFlow

    override fun searchCode(query: String): Flow<List<CodeSearchMatch>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return flowOf(emptyList())
        return flow {
            val results = runCatching {
                apiService.searchCode(query = trimmed, perPage = 20).items.mapIndexed { idx, item ->
                    val fragment = item.textMatches.firstOrNull()?.fragment
                        ?.lineSequence()
                        ?.map { it.trim() }
                        ?.firstOrNull { it.isNotEmpty() }
                        ?: item.path
                    CodeSearchMatch(
                        id = "${item.repository.fullName}:${item.path}:${item.sha.ifBlank { idx.toString() }}",
                        repoFullName = item.repository.fullName,
                        filePath = item.path,
                        lineNumber = 1,
                        matchedLine = fragment,
                        matchToken = trimmed,
                        language = item.path.substringAfterLast('.', missingDelimiterValue = "")
                            .ifBlank { item.repository.language.orEmpty() },
                    )
                }
            }.getOrElse { error ->
                Timber.w(error, "GitHub code search failed for query=%s", trimmed)
                emptyList()
            }
            emit(results)
        }
    }

    override fun searchRepos(query: String): Flow<List<RepoSummary>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return flowOf(emptyList())
        return flow {
            val results = runCatching {
                apiService.searchRepositories(query = trimmed, perPage = 20).items.map { dto ->
                    dto.toSummary(isPinned = false)
                }
            }.getOrElse { error ->
                Timber.w(error, "GitHub repository search failed for query=%s", trimmed)
                emptyList()
            }
            emit(results)
        }
    }

    override suspend fun getRepoOverview(owner: String, name: String): RepoSummary? {
        if (owner.isBlank() || name.isBlank()) return null
        val existing = repoDao.observeByFullName(owner, name).first()
        return coroutineScope {
            val repoDeferred = async {
                runCatching { apiService.getRepo(owner, name) }
                    .onFailure { error ->
                        if (error is CancellationException) throw error
                        Timber.w(error, "Failed to fetch repo overview for %s/%s", owner, name)
                    }
                    .getOrNull()
            }
            val readmeDeferred = async {
                runCatching {
                    val dto = apiService.getRepoReadme(owner, name)
                    decodeGitHubBase64(dto.content, dto.encoding)
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                    Timber.d(error, "No README available for %s/%s", owner, name)
                }.getOrNull()
            }

            val remoteRepo = repoDeferred.await()
            if (remoteRepo == null) {
                readmeDeferred.cancel()
                return@coroutineScope existing?.toModel()
            }
            val readmeText = readmeDeferred.await() ?: existing?.readmePreview.orEmpty()

            val summary = remoteRepo.toSummary(
                isPinned = existing?.isPinned ?: false,
                isStarred = existing?.isStarred ?: false,
                readmePreview = readmeText,
            )
            repoDao.upsertAll(listOf(summary.toEntity()))
            summary
        }
    }

    override suspend fun getPullRequestDetail(repoFullName: String, number: Int): PullRequestDetail? {
        val (owner, repo) = splitRepoFullName(repoFullName) ?: return null
        return coroutineScope {
            val prDeferred = async {
                runCatching { apiService.getPullRequest(owner, repo, number) }
                    .onFailure { error ->
                        if (error is CancellationException) throw error
                        Timber.w(error, "Failed to fetch PR %s#%d", repoFullName, number)
                    }
                    .getOrNull()
            }
            val commentsDeferred = async {
                runCatching {
                    apiService.getIssueComments(owner, repo, number, perPage = 50)
                        .map { it.toTimelineComment() }
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                    Timber.w(error, "Failed to fetch comments for %s#%d", repoFullName, number)
                }.getOrDefault(emptyList())
            }

            val prDto = prDeferred.await()
            if (prDto == null) {
                commentsDeferred.cancel()
                return@coroutineScope prDetailsCache.value[prCacheKey(repoFullName, number)]
            }

            val checkSummaryDeferred = async {
                if (prDto.head.sha.isNotBlank()) {
                    runCatching {
                        val runsDto = apiService.getCheckRuns(owner, repo, prDto.head.sha, perPage = 50)
                        runsDto.checkRuns.toCheckSummary()
                    }.onFailure { error ->
                        if (error is CancellationException) throw error
                        Timber.w(error, "Failed to fetch check runs for %s#%d", repoFullName, number)
                    }.getOrDefault(PrCheckSummary(passed = 0, total = 0, status = CheckStatus.PENDING))
                } else {
                    PrCheckSummary(passed = 0, total = 0, status = CheckStatus.PENDING)
                }
            }

            val comments = commentsDeferred.await()
            val checkSummary = checkSummaryDeferred.await()

            val detail = prDto.toPullRequestDetail(
                repoFullName = "$owner/$repo",
                comments = comments,
                checks = checkSummary,
            )
            val key = prCacheKey("$owner/$repo", number)
            prDetailsCache.update { it + (key to detail) }
            pullRequestsFlow.update { list ->
                val exists = list.any { it.repoFullName.equals("$owner/$repo", ignoreCase = true) && it.number == number }
                if (exists) {
                    list.map { if (it.repoFullName.equals("$owner/$repo", ignoreCase = true) && it.number == number) detail else it }
                } else {
                    list
                }
            }
            detail
        }
    }

    override suspend fun getDiffFiles(repoFullName: String, number: Int): List<DiffFile> {
        val (owner, repo) = splitRepoFullName(repoFullName) ?: return emptyList()
        val key = prCacheKey("$owner/$repo", number)
        val existingViewed = diffFilesCache.value[key]
            ?.filter { it.isViewed }
            ?.map { it.path }
            ?.toSet()
            .orEmpty()

        val files = runCatching {
            apiService.getPullRequestFiles(owner, repo, number, perPage = 50).map { dto ->
                dto.toDiffFile(isViewed = dto.filename in existingViewed)
            }
        }.getOrElse { error ->
            Timber.w(error, "Failed to fetch diff files for %s#%d", repoFullName, number)
            return diffFilesCache.value[key].orEmpty()
        }

        diffFilesCache.update { it + (key to files) }
        return files
    }

    override fun observeThemeMode(): Flow<ThemeMode> = preferences.themeMode

    override suspend fun setThemeMode(mode: ThemeMode) {
        preferences.setThemeMode(mode)
    }

    override suspend fun toggleRepoStar(repoId: String) {
        val target = repoDao.observeAll().first().firstOrNull { it.id == repoId } ?: return
        toggleStar(target.owner, target.name)
    }

    override suspend fun toggleStar(owner: String, name: String) {
        val target = repoDao.observeByFullName(owner, name).first()
        val currentlyStarred = target?.isStarred ?: false
        if (target != null) {
            repoDao.toggleStar(target.id)
        }
        if (!preferences.getAccessToken().isNullOrBlank()) {
            runCatching {
                if (currentlyStarred) {
                    apiService.unstarRepository(owner, name)
                } else {
                    apiService.starRepository(owner, name)
                }
            }.onFailure { error ->
                Timber.w(error, "Failed to sync star state for %s/%s", owner, name)
                if (target != null) {
                    repoDao.toggleStar(target.id)
                }
            }
        }
    }

    override suspend fun markNotificationDone(notificationId: String) {
        markNotificationDoneResult(notificationId)
    }

    override suspend fun markNotificationDoneResult(notificationId: String): Result<Unit> = runCatching {
        val hasToken = !preferences.getAccessToken().isNullOrBlank()
        if (hasToken) {
            apiService.markNotificationThreadRead(notificationId)
        }
        notificationDao.markDone(notificationId)
    }.onFailure { error ->
        Timber.w(error, "Failed to mark notification %s done", notificationId)
    }

    override suspend fun toggleNotificationSaved(notificationId: String) {
        notificationDao.toggleSaved(notificationId)
    }

    override suspend fun markNotificationRead(notificationId: String) {
        markNotificationReadResult(notificationId)
    }

    override suspend fun markNotificationReadResult(notificationId: String): Result<Unit> = runCatching {
        val hasToken = !preferences.getAccessToken().isNullOrBlank()
        if (hasToken) {
            apiService.markNotificationThreadRead(notificationId)
        }
        notificationDao.markRead(notificationId)
    }.onFailure { error ->
        Timber.w(error, "Failed to mark notification %s read", notificationId)
    }

    override suspend fun markAllNotificationsRead(): Result<Unit> = runCatching {
        val hasToken = !preferences.getAccessToken().isNullOrBlank()
        if (hasToken) {
            apiService.markAllNotificationsRead(GitHubMarkNotificationsReadRequestDto(read = true))
        }
        notificationDao.markAllRead()
    }.onFailure { error ->
        Timber.w(error, "Failed to mark all notifications read")
    }

    override suspend fun toggleDiffFileViewed(
        repoFullName: String,
        prNumber: Int,
        filePath: String,
    ) {
        val key = prCacheKey(repoFullName, prNumber)
        diffFilesCache.update { cache ->
            val current = cache[key] ?: return@update cache
            val updated = current.map { file ->
                if (file.path == filePath) file.copy(isViewed = !file.isViewed) else file
            }
            cache + (key to updated)
        }
    }

    override suspend fun addPullRequestComment(
        repoFullName: String,
        prNumber: Int,
        body: String,
    ) {
        postPullRequestComment(repoFullName, prNumber, body)
    }

    override suspend fun postPullRequestComment(
        repoFullName: String,
        prNumber: Int,
        body: String,
    ): Result<TimelineComment> = runCatching {
        val trimmed = body.trim()
        require(trimmed.isNotEmpty()) { "Comment cannot be empty" }
        val (owner, repo) = splitRepoFullName(repoFullName)
            ?: error("Invalid repository name: $repoFullName")
        val token = preferences.getAccessToken()
        require(!token.isNullOrBlank()) { "Sign in to GitHub to post comments" }

        val newComment = apiService.createIssueComment(
            owner = owner,
            repo = repo,
            issueNumber = prNumber,
            request = GitHubCreateCommentRequestDto(body = trimmed),
        ).toTimelineComment()

        val key = prCacheKey(repoFullName, prNumber)
        prDetailsCache.update { cache ->
            val existing = cache[key] ?: return@update cache
            cache + (key to existing.copy(comments = existing.comments + newComment))
        }
        pullRequestsFlow.update { list ->
            list.map { pr ->
                if (pr.repoFullName.equals(repoFullName, ignoreCase = true) && pr.number == prNumber) {
                    pr.copy(comments = pr.comments + newComment)
                } else {
                    pr
                }
            }
        }
        newComment
    }.onFailure { error ->
        Timber.w(error, "Failed to post comment on %s#%d", repoFullName, prNumber)
    }

    override suspend fun approvePullRequest(repoFullName: String, prNumber: Int) {
        submitPullRequestReview(
            repoFullName = repoFullName,
            prNumber = prNumber,
            event = "APPROVE",
            body = "Approved changes — LGTM!",
        )
    }

    override suspend fun submitPullRequestReview(
        repoFullName: String,
        prNumber: Int,
        event: String,
        body: String,
    ): Result<Unit> = runCatching {
        val (owner, repo) = splitRepoFullName(repoFullName)
            ?: error("Invalid repository name: $repoFullName")
        val token = preferences.getAccessToken()
        require(!token.isNullOrBlank()) { "Sign in to GitHub to submit reviews" }

        apiService.createPullRequestReview(
            owner = owner,
            repo = repo,
            pullNumber = prNumber,
            request = GitHubCreateReviewRequestDto(
                event = event,
                body = body.trim(),
            ),
        )

        if (body.isNotBlank()) {
            val cachedLogin = preferences.cachedUserFlow.first()?.login ?: "you"
            val reviewComment = TimelineComment(
                id = "review-${System.currentTimeMillis()}",
                authorLogin = cachedLogin,
                authorRole = when (event) {
                    "APPROVE" -> "Approved"
                    "REQUEST_CHANGES" -> "Changes requested"
                    else -> "Reviewed"
                },
                body = body.trim(),
                createdAtRelative = "Just now",
            )
            val key = prCacheKey(repoFullName, prNumber)
            prDetailsCache.update { cache ->
                val existing = cache[key] ?: return@update cache
                cache + (key to existing.copy(comments = existing.comments + reviewComment))
            }
        }
    }.onFailure { error ->
        Timber.w(error, "Failed to submit %s review on %s#%d", event, repoFullName, prNumber)
    }

    override suspend fun mergePullRequest(
        repoFullName: String,
        prNumber: Int,
        mergeMethod: String,
    ): Result<Unit> = runCatching {
        val (owner, repo) = splitRepoFullName(repoFullName)
            ?: error("Invalid repository name: $repoFullName")
        val token = preferences.getAccessToken()
        require(!token.isNullOrBlank()) { "Sign in to GitHub to merge pull requests" }

        val response = apiService.mergePullRequest(
            owner = owner,
            repo = repo,
            pullNumber = prNumber,
            request = GitHubMergePullRequestRequestDto(mergeMethod = mergeMethod),
        )
        if (!response.merged) {
            error(response.message.ifBlank { "Pull request could not be merged" })
        }

        val key = prCacheKey(repoFullName, prNumber)
        prDetailsCache.update { cache ->
            val existing = cache[key] ?: return@update cache
            cache + (key to existing.copy(state = PrState.MERGED))
        }
        pullRequestsFlow.update { list ->
            list.map { pr ->
                if (pr.repoFullName.equals(repoFullName, ignoreCase = true) && pr.number == prNumber) {
                    pr.copy(state = PrState.MERGED)
                } else {
                    pr
                }
            }
        }
    }.onFailure { error ->
        Timber.w(error, "Failed to merge %s#%d", repoFullName, prNumber)
    }

    override suspend fun createIssue(
        owner: String,
        repo: String,
        title: String,
        body: String,
    ): Result<CreatedIssue> = runCatching {
        val trimmedTitle = title.trim()
        require(trimmedTitle.isNotEmpty()) { "Issue title is required" }
        val token = preferences.getAccessToken()
        require(!token.isNullOrBlank()) { "Sign in to GitHub to create issues" }

        val dto = apiService.createIssue(
            owner = owner.trim(),
            repo = repo.trim(),
            request = GitHubCreateIssueRequestDto(
                title = trimmedTitle,
                body = body.trim(),
            ),
        )
        CreatedIssue(
            number = dto.number,
            title = dto.title.ifBlank { trimmedTitle },
            htmlUrl = dto.htmlUrl,
        )
    }.onFailure { error ->
        Timber.w(error, "Failed to create issue in %s/%s", owner, repo)
    }

    override suspend fun getRepoDirectoryContents(
        owner: String,
        repo: String,
        path: String,
        ref: String?,
    ): Result<List<RepoContentItem>> = runCatching {
        val cleanPath = path.trim().trim('/')
        val dtos = if (cleanPath.isEmpty()) {
            apiService.getRepoRootContents(owner = owner, repo = repo, ref = ref)
        } else {
            apiService.getRepoDirectoryContents(owner = owner, repo = repo, path = cleanPath, ref = ref)
        }
        dtos.map { it.toRepoContentItem() }
            .sortedWith(compareByDescending<RepoContentItem> { it.isDirectory }.thenBy { it.name.lowercase() })
    }.onFailure { error ->
        Timber.w(error, "Failed to load directory contents for %s/%s/%s", owner, repo, path)
    }

    override suspend fun getRepoFileContent(
        owner: String,
        repo: String,
        path: String,
        ref: String?,
    ): Result<CodeFile> = runCatching {
        val cleanPath = path.trim().trim('/')
        val dto = apiService.getRepoFileContent(owner = owner, repo = repo, path = cleanPath, ref = ref)
        val decoded = decodeGitHubBase64(dto.content, dto.encoding)
        CodeFile(
            repoFullName = "$owner/$repo",
            path = dto.path.ifBlank { cleanPath },
            branch = ref ?: "main",
            language = cleanPath.substringAfterLast('.', missingDelimiterValue = "").ifBlank { "text" },
            lines = if (decoded.isEmpty()) emptyList() else decoded.lines(),
        )
    }.onFailure { error ->
        Timber.w(error, "Failed to load file content for %s/%s/%s", owner, repo, path)
    }

    override suspend fun refreshAll(): Result<Unit> = runCatching {
        val token = preferences.getAccessToken()
        if (token.isNullOrBlank()) {
            clearLocalData()
            return@runCatching
        }

        coroutineScope {
            val reposDeferred = async {
                runCatching {
                    apiService.getUserRepos(sort = "updated", perPage = 20)
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                    Timber.w(error, "Failed to fetch GitHub user repositories")
                }
            }

            val notifsDeferred = async {
                runCatching {
                    apiService.getNotifications(all = true, perPage = 30)
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                    Timber.w(error, "Failed to fetch GitHub notifications")
                }
            }

            val prsDeferred = async {
                runCatching {
                    apiService.searchIssues(
                        query = "is:pr is:open involves:@me",
                        perPage = 10,
                    ).items.map { it.toPullRequestSummary() }
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                    Timber.w(error, "Failed to fetch active GitHub pull requests")
                }
            }

            val eventsDeferred = async {
                val login = preferences.cachedUserFlow.first()?.login
                    ?: runCatching { apiService.getAuthenticatedUser().login }
                        .onFailure { if (it is CancellationException) throw it }
                        .getOrNull()
                if (!login.isNullOrBlank()) {
                    runCatching {
                        apiService.getUserEvents(username = login, perPage = 15)
                            .map { it.toActivityEvent() }
                    }.onFailure { error ->
                        if (error is CancellationException) throw error
                        Timber.w(error, "Failed to fetch recent GitHub activity for %s", login)
                    }.getOrNull()
                } else {
                    null
                }
            }

            val reposResult = reposDeferred.await()
            val notifsResult = notifsDeferred.await()
            val prsResult = prsDeferred.await()

            val remoteRepos = reposResult.getOrNull()
            if (remoteRepos != null) {
                val existingById = repoDao.observeAll().first().associateBy { it.id }
                val entities = remoteRepos.mapIndexed { index, dto ->
                    val prev = existingById[dto.id.toString()]
                    dto.toSummary(
                        isPinned = index < 6,
                        isStarred = prev?.isStarred ?: false,
                        readmePreview = prev?.readmePreview.orEmpty(),
                    ).toEntity()
                }
                repoDao.replaceAll(entities)
            }

            val remoteNotifs = notifsResult.getOrNull()
            if (remoteNotifs != null) {
                val entities = remoteNotifs.map { dto ->
                    NotificationEntity(
                        id = dto.id,
                        repoFullName = dto.repository.fullName,
                        title = dto.subject.title,
                        subjectType = dto.subject.type,
                        subjectNumber = dto.subject.url?.substringAfterLast("/")?.toIntOrNull(),
                        reason = mapNotificationReason(dto.reason).name,
                        authorLogin = dto.repository.owner.login,
                        updatedAtRelative = formatRelativeIsoTime(dto.updatedAt),
                        isUnread = dto.unread,
                        isSaved = false,
                        isDone = false,
                        groupSection = notificationGroupSection(dto.updatedAt),
                    )
                }
                notificationDao.replaceAll(entities)
            }

            val remotePrs = prsResult.getOrNull()
            if (remotePrs != null) {
                pullRequestsFlow.value = remotePrs
            }

            val remoteEvents = eventsDeferred.await()
            if (remoteEvents != null) {
                activityEventsFlow.value = remoteEvents
            }

            if (remoteRepos == null && remoteNotifs == null && remotePrs == null) {
                val firstFailure = reposResult.exceptionOrNull()
                    ?: notifsResult.exceptionOrNull()
                    ?: prsResult.exceptionOrNull()
                throw (firstFailure ?: IllegalStateException("Unable to sync with GitHub"))
            }
        }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "GitHub sync failed; serving cached data")
    }

    override suspend fun syncWithGitHub(): Result<Unit> = refreshAll()

    override suspend fun clearLocalData() {
        repoDao.deleteAll()
        notificationDao.deleteAll()
        pullRequestsFlow.value = emptyList()
        prDetailsCache.value = emptyMap()
        diffFilesCache.value = emptyMap()
        activityEventsFlow.value = emptyList()
    }
}

private fun prCacheKey(repoFullName: String, number: Int): String =
    "${repoFullName.lowercase()}#$number"

private fun splitRepoFullName(repoFullName: String): Pair<String, String>? {
    val parts = repoFullName.split("/")
    if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) return null
    return parts[0] to parts[1]
}

private fun decodeGitHubBase64(content: String?, encoding: String?): String {
    if (content.isNullOrBlank()) return ""
    if (encoding != null && !encoding.equals("base64", ignoreCase = true)) {
        return content
    }
    return runCatching {
        val bytes = Base64.getMimeDecoder().decode(content)
        String(bytes, StandardCharsets.UTF_8)
    }.getOrDefault("")
}

private val HunkHeaderRegex = Regex("""^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@(.*)$""")

internal fun parseUnifiedDiffPatch(patch: String?): List<DiffHunk> {
    if (patch.isNullOrBlank()) return emptyList()
    val hunks = mutableListOf<DiffHunk>()
    var currentHeader: String? = null
    var currentLines = mutableListOf<DiffLine>()
    var oldLine = 0
    var newLine = 0

    for (rawLine in patch.lines()) {
        val headerMatch = HunkHeaderRegex.matchEntire(rawLine)
        if (headerMatch != null) {
            if (currentHeader != null) {
                hunks.add(DiffHunk(header = currentHeader, lines = currentLines.toList()))
            }
            currentHeader = rawLine
            currentLines = mutableListOf()
            oldLine = headerMatch.groupValues[1].toIntOrNull() ?: 1
            newLine = headerMatch.groupValues[3].toIntOrNull() ?: 1
            continue
        }
        if (currentHeader == null) continue
        if (rawLine.startsWith("\\ No newline at end of file")) continue

        when {
            rawLine.startsWith("+") -> {
                currentLines.add(
                    DiffLine(
                        oldLineNumber = null,
                        newLineNumber = newLine++,
                        content = rawLine.drop(1),
                        type = DiffLineType.ADD,
                    ),
                )
            }
            rawLine.startsWith("-") -> {
                currentLines.add(
                    DiffLine(
                        oldLineNumber = oldLine++,
                        newLineNumber = null,
                        content = rawLine.drop(1),
                        type = DiffLineType.DELETE,
                    ),
                )
            }
            rawLine.startsWith(" ") -> {
                currentLines.add(
                    DiffLine(
                        oldLineNumber = oldLine++,
                        newLineNumber = newLine++,
                        content = rawLine.drop(1),
                        type = DiffLineType.CONTEXT,
                    ),
                )
            }
            else -> {
                currentLines.add(
                    DiffLine(
                        oldLineNumber = oldLine++,
                        newLineNumber = newLine++,
                        content = rawLine,
                        type = DiffLineType.CONTEXT,
                    ),
                )
            }
        }
    }

    if (currentHeader != null) {
        hunks.add(DiffHunk(header = currentHeader, lines = currentLines.toList()))
    }
    return hunks
}

private fun GitHubContentItemDto.toRepoContentItem(): RepoContentItem = RepoContentItem(
    name = name,
    path = path,
    type = type,
    size = size,
    sha = sha,
)

private fun GitHubPullRequestFileDto.toDiffFile(isViewed: Boolean): DiffFile = DiffFile(
    path = filename,
    fileName = filename.substringAfterLast('/'),
    status = status,
    additions = additions,
    deletions = deletions,
    isViewed = isViewed,
    hunks = parseUnifiedDiffPatch(patch),
)

private fun GitHubRepoDto.toSummary(
    isPinned: Boolean,
    isStarred: Boolean = false,
    readmePreview: String = "",
): RepoSummary {
    val lang = language ?: "Unknown"
    return RepoSummary(
        id = id.toString(),
        owner = owner.login,
        name = name,
        description = description.orEmpty(),
        primaryLanguage = lang,
        languageColorHex = languageColorHex(lang),
        starsCount = stargazersCount,
        forksCount = forksCount,
        openIssuesCount = openIssuesCount,
        openPrsCount = 0,
        defaultBranch = defaultBranch,
        isStarred = isStarred,
        isPinned = isPinned,
        isPrivate = private,
        updatedAtRelative = formatRelativeIsoTime(updatedAt),
        readmePreview = readmePreview,
    )
}

private fun GitHubSearchIssueItemDto.toPullRequestSummary(): PullRequestDetail {
    val repoFullName = repositoryUrl.substringAfter("/repos/", missingDelimiterValue = "")
    val prState = when {
        draft -> PrState.DRAFT
        state.equals("closed", ignoreCase = true) -> PrState.CLOSED
        else -> PrState.OPEN
    }
    return PullRequestDetail(
        id = id.toString(),
        repoFullName = repoFullName,
        number = number,
        title = title,
        body = body.orEmpty(),
        authorLogin = user.login,
        state = prState,
        sourceBranch = "",
        targetBranch = "",
        createdAtRelative = formatRelativeIsoTime(createdAt.ifBlank { updatedAt }),
        additions = 0,
        deletions = 0,
        changedFilesCount = 0,
        checks = PrCheckSummary(passed = 0, total = 0, status = CheckStatus.PENDING),
        labels = labels.map { it.name },
        comments = emptyList(),
        isReviewRequested = false,
    )
}

private fun GitHubPullRequestDto.toPullRequestDetail(
    repoFullName: String,
    comments: List<TimelineComment>,
    checks: PrCheckSummary,
): PullRequestDetail {
    val prState = when {
        merged -> PrState.MERGED
        draft -> PrState.DRAFT
        state.equals("closed", ignoreCase = true) -> PrState.CLOSED
        else -> PrState.OPEN
    }
    return PullRequestDetail(
        id = id.toString(),
        repoFullName = repoFullName,
        number = number,
        title = title,
        body = body.orEmpty(),
        authorLogin = user.login,
        state = prState,
        sourceBranch = head.ref,
        targetBranch = base.ref,
        createdAtRelative = formatRelativeIsoTime(createdAt.ifBlank { updatedAt }),
        additions = additions,
        deletions = deletions,
        changedFilesCount = changedFiles,
        checks = checks,
        labels = labels.map { it.name },
        comments = comments,
        isReviewRequested = false,
    )
}

private fun GitHubIssueCommentDto.toTimelineComment(): TimelineComment = TimelineComment(
    id = id.toString(),
    authorLogin = user.login,
    authorRole = authorAssociation
        .takeIf { it.isNotBlank() && !it.equals("NONE", ignoreCase = true) }
        ?.lowercase()
        ?.replaceFirstChar { it.uppercase() }
        .orEmpty(),
    body = body.orEmpty(),
    createdAtRelative = formatRelativeIsoTime(createdAt),
)

private fun List<GitHubCheckRunDto>.toCheckSummary(): PrCheckSummary {
    if (isEmpty()) {
        return PrCheckSummary(passed = 0, total = 0, status = CheckStatus.PENDING)
    }
    val runs = map { dto ->
        val runStatus = when {
            dto.status != "completed" -> if (dto.status == "in_progress") CheckStatus.RUNNING else CheckStatus.PENDING
            dto.conclusion in setOf("success", "neutral", "skipped") -> CheckStatus.PASSING
            else -> CheckStatus.FAILING
        }
        PrCheckRun(
            id = dto.id.toString(),
            name = dto.name,
            status = runStatus,
            duration = formatCheckDuration(dto.startedAt, dto.completedAt, runStatus),
        )
    }
    val passedCount = runs.count { it.status == CheckStatus.PASSING }
    val overallStatus = when {
        runs.any { it.status == CheckStatus.FAILING } -> CheckStatus.FAILING
        runs.any { it.status == CheckStatus.RUNNING } -> CheckStatus.RUNNING
        runs.any { it.status == CheckStatus.PENDING } -> CheckStatus.PENDING
        else -> CheckStatus.PASSING
    }
    val activeWorkflow = runs.firstOrNull { it.status == CheckStatus.RUNNING }?.name
        ?: runs.firstOrNull { it.status == CheckStatus.FAILING }?.name
        ?: runs.firstOrNull()?.name.orEmpty()

    return PrCheckSummary(
        passed = passedCount,
        total = runs.size,
        status = overallStatus,
        activeWorkflowName = activeWorkflow,
        runs = runs,
    )
}

private fun formatCheckDuration(startedAt: String?, completedAt: String?, status: CheckStatus): String {
    if (status == CheckStatus.RUNNING) return "running"
    if (status == CheckStatus.PENDING) return "queued"
    if (startedAt.isNullOrBlank() || completedAt.isNullOrBlank()) return ""
    return runCatching {
        val seconds = Duration.between(Instant.parse(startedAt), Instant.parse(completedAt)).seconds.coerceAtLeast(0)
        when {
            seconds < 60 -> "${seconds}s"
            else -> "${seconds / 60}m ${seconds % 60}s"
        }
    }.getOrDefault("")
}

private fun GitHubEventDto.toActivityEvent(): ActivityEvent {
    val action = payload?.action
    val prNumber = payload?.pullRequest?.number
    val issueNumber = payload?.issue?.number
    val ref = payload?.ref?.removePrefix("refs/heads/")

    val (summary, targetRef) = when (type) {
        "PushEvent" -> "pushed to" to (ref ?: "main")
        "PullRequestEvent" -> "${action ?: "updated"} pull request" to (prNumber?.let { "#$it" } ?: "")
        "IssuesEvent" -> "${action ?: "updated"} issue" to (issueNumber?.let { "#$it" } ?: "")
        "IssueCommentEvent" -> "commented on" to (issueNumber?.let { "#$it" } ?: "")
        "PullRequestReviewEvent" -> "reviewed pull request" to (prNumber?.let { "#$it" } ?: "")
        "PullRequestReviewCommentEvent" -> "commented on PR" to (prNumber?.let { "#$it" } ?: "")
        "WatchEvent" -> "starred" to repo.name
        "ForkEvent" -> "forked" to repo.name
        "CreateEvent" -> "created ${payload?.refType ?: "branch"}" to (ref ?: repo.name)
        "ReleaseEvent" -> "published release in" to repo.name
        else -> type.removeSuffix("Event").lowercase() to repo.name
    }

    return ActivityEvent(
        id = id.ifBlank { "${actor.login}-${repo.name}-$createdAt" },
        actorLogin = actor.login,
        actionSummary = summary,
        repoFullName = repo.name,
        targetRef = targetRef,
        timestampRelative = formatRelativeIsoTime(createdAt),
    )
}

private fun notificationGroupSection(isoTimestamp: String): String {
    if (isoTimestamp.isBlank()) return "TODAY"
    return runCatching {
        val hours = Duration.between(Instant.parse(isoTimestamp), Instant.now()).toHours()
        if (hours < 24) "TODAY" else "EARLIER"
    }.getOrDefault("TODAY")
}

private fun mapNotificationReason(rawReason: String): NotificationReason = when (rawReason.lowercase()) {
    "review_requested" -> NotificationReason.REVIEW_REQUESTED
    "mention", "team_mention", "author" -> NotificationReason.MENTION
    "assign" -> NotificationReason.ASSIGN
    "comment" -> NotificationReason.COMMENT
    "ci_activity" -> NotificationReason.CI_ACTIVITY
    "state_change" -> NotificationReason.STATE_CHANGE
    else -> NotificationReason.MENTION
}

private fun languageColorHex(language: String): Long = when (language.lowercase()) {
    "kotlin" -> 0xFF7F52FF
    "java" -> 0xFFB07219
    "typescript" -> 0xFF3178C6
    "javascript" -> 0xFFF1E05A
    "python" -> 0xFF3572A5
    "rust" -> 0xFFDEA584
    "go" -> 0xFF00ADD8
    "swift" -> 0xFFF05138
    "c++" -> 0xFFF34B7D
    "c" -> 0xFF555555
    "dart" -> 0xFF00B4AB
    "shell" -> 0xFF89E051
    else -> 0xFF6E7681
}

private fun formatRelativeIsoTime(isoTimestamp: String): String {
    if (isoTimestamp.isBlank()) return ""
    return runCatching {
        val instant = Instant.parse(isoTimestamp)
        val duration = Duration.between(instant, Instant.now())
        val minutes = duration.toMinutes().coerceAtLeast(0)
        when {
            minutes < 1 -> "Just now"
            minutes < 60 -> "${minutes}m ago"
            minutes < 60 * 24 -> "${duration.toHours()}h ago"
            minutes < 60 * 24 * 30 -> "${duration.toDays()}d ago"
            else -> "${duration.toDays() / 30}mo ago"
        }
    }.getOrDefault("")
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
