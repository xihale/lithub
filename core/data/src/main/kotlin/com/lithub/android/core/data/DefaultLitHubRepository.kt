package com.lithub.android.core.data

import com.lithub.android.core.database.NotificationDao
import com.lithub.android.core.database.NotificationEntity
import com.lithub.android.core.database.RepoDao
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.CommitDetail
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.CreateRepoRequest
import com.lithub.android.core.model.CreatedIssue
import com.lithub.android.core.model.CreatedRepo
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.InlineReviewComment
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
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
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubCreateCommentRequestDto
import com.lithub.android.core.network.GitHubCreateIssueRequestDto
import com.lithub.android.core.network.GitHubCreatePullRequestCommentRequestDto
import com.lithub.android.core.network.GitHubCreateReactionRequestDto
import com.lithub.android.core.network.GitHubCreateRepoRequestDto
import com.lithub.android.core.network.GitHubCreateReviewRequestDto
import com.lithub.android.core.network.GitHubMarkNotificationsReadRequestDto
import com.lithub.android.core.network.GitHubMergePullRequestRequestDto
import com.lithub.android.core.network.GitHubRepoSubscriptionRequestDto
import com.lithub.android.core.network.GitHubThreadSubscriptionRequestDto
import com.lithub.android.core.network.GitHubUpdateIssueRequestDto
import com.lithub.android.core.network.GitHubUpdatePullRequestRequestDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import retrofit2.HttpException
import timber.log.Timber
import java.nio.charset.StandardCharsets
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultLitHubRepository internal constructor(
    private val repoDao: RepoDao,
    private val notificationDao: NotificationDao,
    private val preferences: UserPreferencesStore,
    private val apiService: GitHubApiService,
) : LitHubRepository {

    @Inject
    constructor(
        repoDao: RepoDao,
        notificationDao: NotificationDao,
        preferences: UserPreferencesDataStore,
        apiService: GitHubApiService,
    ) : this(
        repoDao = repoDao,
        notificationDao = notificationDao,
        preferences = preferences as UserPreferencesStore,
        apiService = apiService,
    )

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

    override fun searchRepos(query: String): Flow<List<RepoSummary>> =
        searchRepos(query = query, sort = null)

    override fun searchRepos(query: String, sort: String?): Flow<List<RepoSummary>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return flowOf(emptyList())
        return flow {
            val results = runCatching {
                apiService.searchRepositories(query = trimmed, perPage = 20, sort = sort).items.map { dto ->
                    dto.toSummary(isPinned = false)
                }
            }.getOrElse { error ->
                if (error is CancellationException) throw error
                Timber.w(error, "GitHub repository search failed for query=%s", trimmed)
                emptyList()
            }
            emit(results)
        }
    }

    override fun searchUsers(query: String, sort: String?): Flow<List<UserSummary>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return flowOf(emptyList())
        return flow {
            val results = runCatching {
                apiService.searchUsers(query = trimmed, sort = sort, perPage = 20).items.map { it.toUserSummary() }
            }.getOrElse { error ->
                if (error is CancellationException) throw error
                Timber.w(error, "GitHub user search failed for query=%s", trimmed)
                emptyList()
            }
            emit(results)
        }
    }

    override suspend fun getRepoOverview(owner: String, name: String): RepoSummary? {
        if (owner.isBlank() || name.isBlank()) return null
        val existing = repoDao.observeByFullName(owner, name).first()
        val hasToken = !preferences.getAccessToken().isNullOrBlank()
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
                    decodeGitHubBase64(dto.content, dto.encoding) to (null as String?)
                }.getOrElse { error ->
                    if (error is CancellationException) throw error
                    if (error is HttpException && error.code() == 404) {
                        Timber.d(error, "No README available for %s/%s", owner, name)
                        null to null
                    } else {
                        Timber.w(error, "Failed to fetch README for %s/%s", owner, name)
                        null to GitHubErrorFormatter.format(error)
                    }
                }
            }
            val subscriptionDeferred = async {
                if (!hasToken) {
                    false
                } else {
                    runCatching {
                        val response = apiService.getRepoSubscription(owner, name)
                        response.isSuccessful && response.body()?.subscribed == true
                    }.onFailure { error ->
                        if (error is CancellationException) throw error
                        Timber.d(error, "No subscription info for %s/%s", owner, name)
                    }.getOrDefault(false)
                }
            }
            val starredDeferred = async {
                val fallback = existing?.isStarred ?: false
                if (!hasToken) {
                    fallback
                } else {
                    runCatching {
                        when (apiService.isRepoStarred(owner, name).code()) {
                            204 -> true
                            404 -> false
                            else -> fallback
                        }
                    }.onFailure { error ->
                        if (error is CancellationException) throw error
                        Timber.d(error, "Unable to query star status for %s/%s", owner, name)
                    }.getOrDefault(fallback)
                }
            }

            val remoteRepo = repoDeferred.await()
            if (remoteRepo == null) {
                readmeDeferred.cancel()
                subscriptionDeferred.cancel()
                starredDeferred.cancel()
                return@coroutineScope existing?.toModel()
            }
            val (fetchedReadme, fetchedReadmeError) = readmeDeferred.await()
            val readmeText = fetchedReadme ?: existing?.readmePreview.orEmpty()
            val readmeError = if (readmeText.isBlank()) fetchedReadmeError else null
            val isWatching = subscriptionDeferred.await()
            val isStarred = starredDeferred.await()

            val summary = remoteRepo.toSummary(
                isPinned = existing?.isPinned ?: false,
                isStarred = isStarred,
                readmePreview = readmeText,
                isWatching = isWatching,
                readmeError = readmeError,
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
            val repoDeferred = async {
                runCatching { apiService.getRepo(owner, repo) }
                    .onFailure { error ->
                        if (error is CancellationException) throw error
                        Timber.w(error, "Failed to fetch repo permissions for %s/%s", owner, repo)
                    }
                    .getOrNull()
            }
            val viewerLoginDeferred = async {
                runCatching { preferences.cachedUserFlow.first()?.login }
                    .onFailure { error ->
                        if (error is CancellationException) throw error
                    }
                    .getOrNull()
            }

            val prDto = prDeferred.await()
            if (prDto == null) {
                commentsDeferred.cancel()
                repoDeferred.cancel()
                viewerLoginDeferred.cancel()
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
            val repoPermissions = repoDeferred.await()?.permissions
            val viewerLogin = viewerLoginDeferred.await()

            val detail = prDto.toPullRequestDetail(
                repoFullName = "$owner/$repo",
                comments = comments,
                checks = checkSummary,
                repoPermissions = repoPermissions,
                viewerLogin = viewerLogin,
            )
            val key = prCacheKey("$owner/$repo", number)
            prDetailsCache.update { it.putLru(key, detail) }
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

        diffFilesCache.update { it.putLru(key, files) }
        return files
    }

    override fun observeThemeMode(): Flow<ThemeMode> = preferences.themeMode

    override suspend fun setThemeMode(mode: ThemeMode) {
        preferences.setThemeMode(mode)
    }

    override fun observeCodeTheme(): Flow<CodeTheme> = preferences.observeCodeTheme()

    override suspend fun setCodeTheme(theme: CodeTheme) {
        preferences.setCodeTheme(theme)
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
            cache.putLru(key, updated)
        }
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
            cache.putLru(key, existing.copy(comments = existing.comments + newComment))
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
            val cachedUser = preferences.cachedUserFlow.first()
            val cachedLogin = cachedUser?.login ?: "you"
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
                authorAvatarUrl = cachedUser?.avatarUrl.orEmpty(),
            )
            val key = prCacheKey(repoFullName, prNumber)
            prDetailsCache.update { cache ->
                val existing = cache[key] ?: return@update cache
                cache.putLru(key, existing.copy(comments = existing.comments + reviewComment))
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
            cache.putLru(key, existing.copy(state = PrState.MERGED))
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
                val existingById = notificationDao.observeAll().first().associateBy { it.id }
                val entities = remoteNotifs.map { dto ->
                    val prev = existingById[dto.id]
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
                        isSaved = prev?.isSaved ?: false,
                        isDone = prev?.isDone ?: false,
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

    // --- Users & Social ---

    override suspend fun getUserProfile(username: String): Result<UserProfileDetail> = runCatching {
        val cleanUsername = username.trim()
        require(cleanUsername.isNotEmpty()) { "Username is required" }
        val hasToken = !preferences.getAccessToken().isNullOrBlank()
        coroutineScope {
            val userDeferred = async { apiService.getUser(cleanUsername) }
            val cachedUserDeferred = async { preferences.cachedUserFlow.first() }
            val followingDeferred = async {
                if (!hasToken) {
                    false
                } else {
                    runCatching {
                        apiService.checkFollowingUser(cleanUsername).code() == 204
                    }.onFailure { error ->
                        if (error is CancellationException) throw error
                        Timber.d(error, "Failed to check follow status for %s", cleanUsername)
                    }.getOrDefault(false)
                }
            }

            val userDto = userDeferred.await()
            val currentLogin = cachedUserDeferred.await()?.login
            val isCurrentUser = !currentLogin.isNullOrBlank() &&
                userDto.login.equals(currentLogin, ignoreCase = true)
            val isFollowing = if (isCurrentUser) false else followingDeferred.await()

            userDto.toUserProfileDetail(
                isFollowing = isFollowing,
                isCurrentUser = isCurrentUser,
            )
        }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch user profile for %s", username)
    }

    override suspend fun getUserRepos(
        username: String,
        sort: String,
    ): Result<List<RepoSummary>> = runCatching {
        apiService.getPublicUserRepos(username = username.trim(), sort = sort, perPage = 30)
            .map { it.toSummary(isPinned = false) }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch repos for user %s", username)
    }

    override suspend fun getUserStarredRepos(username: String): Result<List<RepoSummary>> = runCatching {
        apiService.getUserStarredRepos(username = username.trim(), perPage = 30)
            .map { it.toSummary(isPinned = false, isStarred = true) }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch starred repos for user %s", username)
    }

    override suspend fun getAuthenticatedUserStarredRepos(): Result<List<RepoSummary>> = runCatching {
        val token = preferences.getAccessToken()
        require(!token.isNullOrBlank()) { "Sign in to GitHub to view your starred repositories" }
        apiService.getAuthenticatedUserStarredRepos(perPage = 30)
            .map { it.toSummary(isPinned = false, isStarred = true) }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch authenticated user's starred repos")
    }

    override suspend fun getUserFollowers(username: String): Result<List<UserSummary>> = runCatching {
        apiService.getUserFollowers(username = username.trim(), perPage = 30)
            .map { it.toUserSummary() }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch followers for %s", username)
    }

    override suspend fun getUserFollowing(username: String): Result<List<UserSummary>> = runCatching {
        apiService.getUserFollowing(username = username.trim(), perPage = 30)
            .map { it.toUserSummary() }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch following for %s", username)
    }

    override suspend fun getUserPublicEvents(username: String): Result<List<GitHubEventItem>> = runCatching {
        apiService.getUserPublicEvents(username = username.trim(), perPage = 30)
            .map { it.toGitHubEventItem() }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch public events for %s", username)
    }

    override suspend fun getReceivedEvents(username: String?): Result<List<GitHubEventItem>> = runCatching {
        val resolvedLogin = username?.trim()?.takeIf { it.isNotEmpty() }
            ?: preferences.cachedUserFlow.first()?.login
            ?: apiService.getAuthenticatedUser().login
        require(resolvedLogin.isNotBlank()) { "Unable to resolve GitHub username" }
        apiService.getUserReceivedEvents(username = resolvedLogin, perPage = 30)
            .map { it.toGitHubEventItem() }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch received events for %s", username)
    }

    override suspend fun getUserGists(username: String): Result<List<GistSummary>> = runCatching {
        apiService.getUserGists(username = username.trim(), perPage = 30)
            .map { it.toGistSummary() }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch gists for %s", username)
    }

    override suspend fun getGistDetail(gistId: String): Result<GistSummary> = runCatching {
        apiService.getGist(gistId.trim()).toGistSummary()
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch gist %s", gistId)
    }

    override suspend fun followUser(username: String): Result<Unit> = runCatching {
        val token = preferences.getAccessToken()
        require(!token.isNullOrBlank()) { "Sign in to GitHub to follow users" }
        val response = apiService.followUser(username.trim())
        if (!response.isSuccessful) {
            error("Failed to follow user (HTTP ${response.code()})")
        }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to follow user %s", username)
    }

    override suspend fun unfollowUser(username: String): Result<Unit> = runCatching {
        val token = preferences.getAccessToken()
        require(!token.isNullOrBlank()) { "Sign in to GitHub to unfollow users" }
        val response = apiService.unfollowUser(username.trim())
        if (!response.isSuccessful) {
            error("Failed to unfollow user (HTTP ${response.code()})")
        }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to unfollow user %s", username)
    }

    override suspend fun createRepository(request: CreateRepoRequest): Result<CreatedRepo> = runCatching {
        val trimmedName = request.name.trim()
        require(trimmedName.isNotEmpty()) { "Repository name is required" }
        val token = preferences.getAccessToken()
        require(!token.isNullOrBlank()) { "Sign in to GitHub to create repositories" }
        val dto = apiService.createRepository(
            GitHubCreateRepoRequestDto(
                name = trimmedName,
                description = request.description.trim(),
                private = request.isPrivate,
                autoInit = request.autoInit,
            ),
        )
        CreatedRepo(
            name = dto.name.ifBlank { trimmedName },
            description = dto.description.orEmpty(),
            isPrivate = dto.private,
            fullName = dto.fullName.ifBlank { "${dto.owner.login}/$trimmedName" },
            owner = dto.owner.login,
            htmlUrl = dto.htmlUrl,
        )
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to create repository %s", request.name)
    }

    // --- Repository Deep Dive ---

    override suspend fun getRepoBranches(owner: String, repo: String): Result<List<RepoBranchItem>> = runCatching {
        apiService.getRepoBranches(owner = owner, repo = repo, perPage = 50)
            .map { it.toRepoBranchItem() }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch branches for %s/%s", owner, repo)
    }

    override suspend fun getRepoTags(owner: String, repo: String): Result<List<RepoBranchItem>> = runCatching {
        apiService.getRepoTags(owner = owner, repo = repo, perPage = 50)
            .map { it.toRepoBranchItem() }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch tags for %s/%s", owner, repo)
    }

    override suspend fun getRepoCommits(
        owner: String,
        repo: String,
        branch: String?,
    ): Result<List<CommitSummary>> = runCatching {
        apiService.getRepoCommits(owner = owner, repo = repo, sha = branch, perPage = 30)
            .map { it.toCommitSummary() }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch commits for %s/%s", owner, repo)
    }

    override suspend fun getCommitDetail(
        owner: String,
        repo: String,
        sha: String,
    ): Result<CommitDetail> = runCatching {
        val dto = apiService.getRepoCommit(owner = owner, repo = repo, ref = sha)
        CommitDetail(
            summary = dto.toCommitSummary(),
            additions = dto.stats?.additions ?: dto.files.sumOf { it.additions },
            deletions = dto.stats?.deletions ?: dto.files.sumOf { it.deletions },
            files = dto.files.map { it.toDiffFile(isViewed = false) },
        )
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch commit %s for %s/%s", sha, owner, repo)
    }

    override suspend fun getRepoReleases(owner: String, repo: String): Result<List<ReleaseItem>> = runCatching {
        apiService.getRepoReleases(owner = owner, repo = repo, perPage = 20)
            .map { it.toReleaseItem() }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch releases for %s/%s", owner, repo)
    }

    override suspend fun getRepoWorkflowRuns(owner: String, repo: String): Result<List<WorkflowRunItem>> = runCatching {
        apiService.getRepoWorkflowRuns(owner = owner, repo = repo, perPage = 25)
            .workflowRuns
            .map { it.toWorkflowRunItem() }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch workflow runs for %s/%s", owner, repo)
    }

    override suspend fun getWorkflowRunJobs(
        owner: String,
        name: String,
        runId: Long,
    ): Result<List<WorkflowJobItem>> = runCatching {
        apiService.getWorkflowRunJobs(owner = owner, repo = name, runId = runId, perPage = 50)
            .jobs
            .map { it.toWorkflowJobItem() }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch workflow run jobs for %s/%s run %d", owner, name, runId)
    }

    override suspend fun getWorkflowJobLogs(
        owner: String,
        name: String,
        jobId: Long,
    ): Result<String> = runCatching {
        withContext(Dispatchers.IO) {
            apiService.getWorkflowJobLogs(owner = owner, repo = name, jobId = jobId).use { body ->
                readWorkflowJobLogs(body.byteStream())
            }
        }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch workflow job logs for %s/%s job %d", owner, name, jobId)
    }

    override suspend fun getRepoContributors(owner: String, repo: String): Result<List<UserSummary>> = runCatching {
        apiService.getRepoContributors(owner = owner, repo = repo, perPage = 30)
            .map { it.toUserSummary() }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch contributors for %s/%s", owner, repo)
    }

    override suspend fun getRepoStargazers(owner: String, repo: String): Result<List<UserSummary>> = runCatching {
        apiService.getRepoStargazers(owner = owner, repo = repo, perPage = 30)
            .map { it.toUserSummary() }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch stargazers for %s/%s", owner, repo)
    }

    override suspend fun setRepoWatching(
        owner: String,
        repo: String,
        watch: Boolean,
    ): Result<Boolean> = runCatching {
        val token = preferences.getAccessToken()
        require(!token.isNullOrBlank()) { "Sign in to GitHub to watch repositories" }
        if (watch) {
            val dto = apiService.setRepoSubscription(
                owner = owner,
                repo = repo,
                request = GitHubRepoSubscriptionRequestDto(subscribed = true),
            )
            dto.subscribed
        } else {
            val response = apiService.deleteRepoSubscription(owner = owner, repo = repo)
            if (!response.isSuccessful && response.code() != 404) {
                error("Failed to unwatch repository (HTTP ${response.code()})")
            }
            false
        }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to update watch state for %s/%s", owner, repo)
    }

    override suspend fun forkRepository(owner: String, repo: String): Result<RepoSummary> = runCatching {
        val token = preferences.getAccessToken()
        require(!token.isNullOrBlank()) { "Sign in to GitHub to fork repositories" }
        apiService.forkRepository(owner = owner, repo = repo).toSummary(isPinned = false)
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fork %s/%s", owner, repo)
    }

    override suspend fun getRepoIssues(
        owner: String,
        repo: String,
        state: String,
        includePullRequests: Boolean,
    ): Result<List<IssueSummary>> = runCatching {
        apiService.getRepoIssues(owner = owner, repo = repo, state = state, perPage = 30)
            .filter { includePullRequests || it.pullRequest == null }
            .map { it.toIssueSummary(owner = owner, repo = repo) }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch issues for %s/%s", owner, repo)
    }

    override suspend fun getRepoPullRequests(
        owner: String,
        repo: String,
        state: String,
    ): Result<List<PullRequestDetail>> = runCatching {
        apiService.getPullRequests(owner = owner, repo = repo, state = state, perPage = 30)
            .map { dto ->
                dto.toPullRequestDetail(
                    repoFullName = "$owner/$repo",
                    comments = emptyList(),
                    checks = PrCheckSummary(passed = 0, total = 0, status = CheckStatus.PENDING),
                )
            }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch pull requests for %s/%s", owner, repo)
    }

    // --- Issues & PR Write Actions ---

    override suspend fun getIssueDetail(
        owner: String,
        repo: String,
        number: Int,
    ): Result<IssueDetail> = runCatching {
        coroutineScope {
            val issueDeferred = async { apiService.getIssue(owner = owner, repo = repo, issueNumber = number) }
            val commentsDeferred = async {
                runCatching {
                    apiService.getIssueComments(owner = owner, repo = repo, issueNumber = number, perPage = 50)
                        .map { it.toTimelineComment() }
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                    Timber.w(error, "Failed to fetch comments for issue %s/%s#%d", owner, repo, number)
                }.getOrDefault(emptyList())
            }
            val repoDeferred = async {
                runCatching { apiService.getRepo(owner = owner, repo = repo) }
                    .onFailure { error ->
                        if (error is CancellationException) throw error
                        Timber.w(error, "Failed to fetch repo permissions for %s/%s", owner, repo)
                    }
                    .getOrNull()
            }
            val viewerLoginDeferred = async {
                runCatching { preferences.cachedUserFlow.first()?.login }
                    .onFailure { error ->
                        if (error is CancellationException) throw error
                    }
                    .getOrNull()
            }
            val issueDto = issueDeferred.await()
            val comments = commentsDeferred.await()
            val repoPermissions = repoDeferred.await()?.permissions
            val viewerLogin = viewerLoginDeferred.await()
            issueDto.toIssueDetail(
                owner = owner,
                repo = repo,
                comments = comments,
                repoPermissions = repoPermissions,
                viewerLogin = viewerLogin,
            )
        }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch issue detail %s/%s#%d", owner, repo, number)
    }

    override suspend fun updateIssue(
        owner: String,
        repo: String,
        number: Int,
        title: String?,
        body: String?,
        state: String?,
    ): Result<IssueDetail> = runCatching {
        val token = preferences.getAccessToken()
        require(!token.isNullOrBlank()) { "Sign in to GitHub to update issues" }
        val updatedDto = apiService.updateIssue(
            owner = owner,
            repo = repo,
            issueNumber = number,
            request = GitHubUpdateIssueRequestDto(
                title = title?.trim(),
                body = body,
                state = state?.lowercase(),
            ),
        )
        val comments = runCatching {
            apiService.getIssueComments(owner = owner, repo = repo, issueNumber = number, perPage = 50)
                .map { it.toTimelineComment() }
        }.onFailure { if (it is CancellationException) throw it }
            .getOrDefault(emptyList())
        updatedDto.toIssueDetail(
            owner = owner,
            repo = repo,
            comments = comments,
            viewerCanEditOverride = true,
        )
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to update issue %s/%s#%d", owner, repo, number)
    }

    override suspend fun postIssueComment(
        owner: String,
        repo: String,
        number: Int,
        body: String,
    ): Result<TimelineComment> = runCatching {
        val trimmed = body.trim()
        require(trimmed.isNotEmpty()) { "Comment cannot be empty" }
        val token = preferences.getAccessToken()
        require(!token.isNullOrBlank()) { "Sign in to GitHub to post comments" }
        apiService.createIssueComment(
            owner = owner,
            repo = repo,
            issueNumber = number,
            request = GitHubCreateCommentRequestDto(body = trimmed),
        ).toTimelineComment()
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to post comment on issue %s/%s#%d", owner, repo, number)
    }

    override suspend fun addIssueReaction(
        owner: String,
        repo: String,
        number: Int,
        content: String,
    ): Result<Unit> = runCatching {
        val token = preferences.getAccessToken()
        require(!token.isNullOrBlank()) { "Sign in to GitHub to add reactions" }
        val response = apiService.createIssueReaction(
            owner = owner,
            repo = repo,
            issueNumber = number,
            request = GitHubCreateReactionRequestDto(content = content.trim()),
        )
        if (!response.isSuccessful) {
            error("Failed to add reaction (HTTP ${response.code()})")
        }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to add reaction on %s/%s#%d", owner, repo, number)
    }

    override suspend fun updatePullRequest(
        repoFullName: String,
        prNumber: Int,
        title: String?,
        body: String?,
        state: String?,
    ): Result<PullRequestDetail> = runCatching {
        val (owner, repo) = splitRepoFullName(repoFullName)
            ?: error("Invalid repository name: $repoFullName")
        val token = preferences.getAccessToken()
        require(!token.isNullOrBlank()) { "Sign in to GitHub to update pull requests" }
        val updatedDto = apiService.updatePullRequest(
            owner = owner,
            repo = repo,
            pullNumber = prNumber,
            request = GitHubUpdatePullRequestRequestDto(
                title = title?.trim(),
                body = body,
                state = state?.lowercase(),
            ),
        )
        val key = prCacheKey("$owner/$repo", prNumber)
        val cached = prDetailsCache.value[key]
        val repoPermissions = runCatching { apiService.getRepo(owner, repo).permissions }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull()
        val viewerLogin = runCatching { preferences.cachedUserFlow.first()?.login }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull()
        val detail = updatedDto.toPullRequestDetail(
            repoFullName = "$owner/$repo",
            comments = cached?.comments.orEmpty(),
            checks = cached?.checks ?: PrCheckSummary(passed = 0, total = 0, status = CheckStatus.PENDING),
            repoPermissions = repoPermissions,
            viewerLogin = viewerLogin,
        )
        prDetailsCache.update { it.putLru(key, detail) }
        pullRequestsFlow.update { list ->
            list.map { pr ->
                if (pr.repoFullName.equals("$owner/$repo", ignoreCase = true) && pr.number == prNumber) {
                    detail
                } else {
                    pr
                }
            }
        }
        detail
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to update PR %s#%d", repoFullName, prNumber)
    }

    override suspend fun getPullRequestCommits(
        repoFullName: String,
        prNumber: Int,
    ): Result<List<CommitSummary>> = runCatching {
        val (owner, repo) = splitRepoFullName(repoFullName)
            ?: error("Invalid repository name: $repoFullName")
        apiService.getPullRequestCommits(owner = owner, repo = repo, pullNumber = prNumber, perPage = 50)
            .map { it.toCommitSummary() }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to fetch commits for PR %s#%d", repoFullName, prNumber)
    }

    override suspend fun createPullRequestInlineComment(
        repoFullName: String,
        prNumber: Int,
        body: String,
        commitId: String,
        path: String,
        line: Int,
        side: String,
    ): Result<InlineReviewComment> = runCatching {
        val trimmedBody = body.trim()
        require(trimmedBody.isNotEmpty()) { "Comment cannot be empty" }
        val (owner, repo) = splitRepoFullName(repoFullName)
            ?: error("Invalid repository name: $repoFullName")
        val token = preferences.getAccessToken()
        require(!token.isNullOrBlank()) { "Sign in to GitHub to post review comments" }
        val dto = apiService.createPullRequestComment(
            owner = owner,
            repo = repo,
            pullNumber = prNumber,
            request = GitHubCreatePullRequestCommentRequestDto(
                body = trimmedBody,
                commitId = commitId,
                path = path,
                line = line,
                side = side,
            ),
        )
        InlineReviewComment(
            id = dto.id.toString(),
            lineNumber = dto.line ?: line,
            authorLogin = dto.user.login,
            body = dto.body.ifBlank { trimmedBody },
            createdAtRelative = formatRelativeIsoTime(dto.createdAt).ifBlank { "Just now" },
        )
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to post inline review comment on %s#%d", repoFullName, prNumber)
    }

    override suspend fun muteNotificationThread(threadId: String): Result<Unit> = runCatching {
        val hasToken = !preferences.getAccessToken().isNullOrBlank()
        if (hasToken) {
            val response = apiService.setNotificationThreadSubscription(
                threadId = threadId,
                request = GitHubThreadSubscriptionRequestDto(ignored = true),
            )
            if (!response.isSuccessful) {
                error("Failed to mute notification thread (HTTP ${response.code()})")
            }
        }
        notificationDao.markDone(threadId)
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Timber.w(error, "Failed to mute notification thread %s", threadId)
    }
}

private const val MAX_PR_CACHE_ENTRIES = 20

private fun <K, V> Map<K, V>.putLru(
    key: K,
    value: V,
    maxSize: Int = MAX_PR_CACHE_ENTRIES,
): Map<K, V> {
    val next = LinkedHashMap<K, V>(size + 1)
    for ((k, v) in this) {
        if (k != key) {
            next[k] = v
        }
    }
    next[key] = value
    while (next.size > maxSize) {
        next.remove(next.keys.first())
    }
    return next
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
