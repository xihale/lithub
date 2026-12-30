package com.lithub.android.core.data

import com.lithub.android.core.data.cache.CachedPendingPullRequestReview
import com.lithub.android.core.data.cache.CachedRepoOverview
import com.lithub.android.core.data.cache.CachedUserStarList
import com.lithub.android.core.data.cache.ConditionalFetchResult
import com.lithub.android.core.data.cache.ImageCacheCleaner
import com.lithub.android.core.data.cache.RepositoryMemoryCache
import com.lithub.android.core.data.cache.SingleFlight
import com.lithub.android.core.database.CacheKeyBuilders
import com.lithub.android.core.database.CacheMetadataEntity
import com.lithub.android.core.database.DatabaseCleaner
import com.lithub.android.core.database.HomeCacheDao
import com.lithub.android.core.database.MaintainedReposCacheEntry
import com.lithub.android.core.database.NotificationDao
import com.lithub.android.core.database.NotificationEntity
import com.lithub.android.core.database.NotificationFlagProjection
import com.lithub.android.core.database.OfflinePendingActionDao
import com.lithub.android.core.database.OfflinePendingActionEntity
import com.lithub.android.core.database.OfflinePendingActionStatusUpdate
import com.lithub.android.core.database.RepoDao
import com.lithub.android.core.database.SavedInboxFilterDao
import com.lithub.android.core.database.SavedInboxFilterEntity
import com.lithub.android.core.database.SavedReplyDao
import com.lithub.android.core.database.SavedReplyEntity
import com.lithub.android.core.database.SavedSearchDao
import com.lithub.android.core.database.SavedSearchEntity
import com.lithub.android.core.database.SearchHistoryDao
import com.lithub.android.core.database.SearchHistoryEntity
import com.lithub.android.core.database.TrackedItemsCacheEntry
import com.lithub.android.core.database.UserPreferencesDataStore
import com.lithub.android.core.database.UserPreferencesStore
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.BlameRange
import com.lithub.android.core.model.CacheStorageStats
import com.lithub.android.core.model.CheckRunAnnotation
import com.lithub.android.core.model.CheckStatus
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
import com.lithub.android.core.model.ContributionDay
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
import com.lithub.android.core.model.GitHubEndpointProvider
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorException
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.InboxFilterSelection
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.IssuePrSortOption
import com.lithub.android.core.model.IssuePrStateFilter
import com.lithub.android.core.model.IssueRelationships
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.IssueTemplate
import com.lithub.android.core.model.IssueTemplateConfig
import com.lithub.android.core.model.IssueTemplateDiscoveryResult
import com.lithub.android.core.model.IssueTemplateParser
import com.lithub.android.core.model.LinkedIssueSummary
import com.lithub.android.core.model.LinkedPullRequestSummary
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.OfflineActionQueuedEvent
import com.lithub.android.core.model.OfflineActionQueuedException
import com.lithub.android.core.model.OfflinePendingAction
import com.lithub.android.core.model.OrgTeamSummary
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PendingPullRequestReview
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrReviewThreadComment
import com.lithub.android.core.model.PrState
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
import com.lithub.android.core.model.SubIssuesSummary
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
import com.lithub.android.core.model.WorkflowDispatchParser
import com.lithub.android.core.model.WorkflowJobItem
import com.lithub.android.core.model.WorkflowRunItem
import com.lithub.android.core.model.WorkflowSummary
import com.lithub.android.core.model.buildTrackedRepoSearchQueries
import com.lithub.android.core.model.buildTrackedSearchQuery
import com.lithub.android.core.model.toTrackedItemSummary
import com.lithub.android.core.network.GitHubApiService
import com.lithub.android.core.network.GitHubCreateCommentRequestDto
import com.lithub.android.core.network.GitHubCreateCommitCommentRequestDto
import com.lithub.android.core.network.GitHubCreateGistRequestDto
import com.lithub.android.core.network.GitHubCreateGitRefRequestDto
import com.lithub.android.core.network.GitHubCreateIssueRequestDto
import com.lithub.android.core.network.GitHubCreatePullRequestRequestDto
import com.lithub.android.core.network.GitHubCreateReactionRequestDto
import com.lithub.android.core.network.GitHubCreateReleaseRequestDto
import com.lithub.android.core.network.GitHubCreateRepoRequestDto
import com.lithub.android.core.network.GitHubCreateReviewRequestDto
import com.lithub.android.core.network.GitHubDeleteFileRequestDto
import com.lithub.android.core.network.GitHubEventDto
import com.lithub.android.core.network.GitHubGenerateReleaseNotesRequestDto
import com.lithub.android.core.network.GitHubGistFileContentDto
import com.lithub.android.core.network.GitHubLinkHeaderParser
import com.lithub.android.core.network.GitHubMarkNotificationsReadRequestDto
import com.lithub.android.core.network.GitHubMergePullRequestRequestDto
import com.lithub.android.core.network.GitHubNotificationDto
import com.lithub.android.core.network.GitHubReactionItemDto
import com.lithub.android.core.network.GitHubReplaceTopicsRequestDto
import com.lithub.android.core.network.GitHubRepoDto
import com.lithub.android.core.network.GitHubRepoSubscriptionRequestDto
import com.lithub.android.core.network.GitHubRequestedReviewersRequestDto
import com.lithub.android.core.network.GitHubSetLabelsRequestDto
import com.lithub.android.core.network.GitHubThreadSubscriptionRequestDto
import com.lithub.android.core.network.GitHubUpdateBranchRequestDto
import com.lithub.android.core.network.GitHubUpdateCommentRequestDto
import com.lithub.android.core.network.GitHubUpdateGistRequestDto
import com.lithub.android.core.network.GitHubUpdateIssueAssigneesRequestDto
import com.lithub.android.core.network.GitHubUpdateIssueMilestoneRequestDto
import com.lithub.android.core.network.GitHubUpdateIssueRequestDto
import com.lithub.android.core.network.GitHubUpdatePullRequestRequestDto
import com.lithub.android.core.network.GitHubUpdateReleaseRequestDto
import com.lithub.android.core.network.GitHubUpdateRepoRequestDto
import com.lithub.android.core.network.GitHubUpsertFileRequestDto
import com.lithub.android.core.network.GitHubWorkflowDispatchRequestDto
import com.lithub.android.core.network.GraphQlRequestDto
import com.lithub.android.core.network.HttpCacheController
import com.lithub.android.core.network.LockIssueRequestDto
import com.lithub.android.core.network.RepoPermissionsDto
import com.lithub.android.core.network.UpdateAuthenticatedUserRequest
import dagger.Lazy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.HttpException
import retrofit2.Response
import timber.log.Timber
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.Collections
import java.util.Locale
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultLitHubRepository private constructor(
    private val repoDaoProvider: () -> RepoDao,
    private val notificationDaoProvider: () -> NotificationDao,
    private val preferences: UserPreferencesStore,
    private val apiServiceProvider: () -> GitHubApiService,
    private val clearDatabaseTables: (suspend () -> Unit)? = null,
    private val homeCacheDaoProvider: (() -> HomeCacheDao)? = null,
    private val memoryCache: RepositoryMemoryCache = RepositoryMemoryCache(),
    private val httpCacheControllerProvider: () -> HttpCacheController = { HttpCacheController() },
    private val imageCacheCleaner: ImageCacheCleaner? = null,
    private val clock: () -> Long = System::currentTimeMillis,
    private val searchHistoryDaoProvider: (() -> SearchHistoryDao)? = null,
    private val okHttpClientProvider: (() -> OkHttpClient)? = null,
    private val savedReplyDaoProvider: (() -> SavedReplyDao)? = null,
    private val savedInboxFilterDaoProvider: (() -> SavedInboxFilterDao)? = null,
    private val savedSearchDaoProvider: (() -> SavedSearchDao)? = null,
    private val offlinePendingActionDaoProvider: (() -> OfflinePendingActionDao)? = null,
    private val offlineSyncTrigger: OfflineSyncTrigger? = null,
) : LitHubRepository {
    internal constructor(
        repoDao: RepoDao,
        notificationDao: NotificationDao,
        preferences: UserPreferencesStore,
        apiService: GitHubApiService,
        clearDatabaseTables: (suspend () -> Unit)? = null,
        homeCacheDao: HomeCacheDao? = null,
        memoryCache: RepositoryMemoryCache = RepositoryMemoryCache(),
        httpCacheController: HttpCacheController = HttpCacheController(),
        imageCacheCleaner: ImageCacheCleaner? = null,
        clock: () -> Long = System::currentTimeMillis,
        searchHistoryDao: SearchHistoryDao? = null,
        okHttpClient: OkHttpClient? = null,
        savedReplyDao: SavedReplyDao? = null,
        savedInboxFilterDao: SavedInboxFilterDao? = null,
        savedSearchDao: SavedSearchDao? = null,
        offlinePendingActionDao: OfflinePendingActionDao? = null,
        offlineSyncTrigger: OfflineSyncTrigger? = null,
    ) : this(
        repoDaoProvider = { repoDao },
        notificationDaoProvider = { notificationDao },
        preferences = preferences,
        apiServiceProvider = { apiService },
        clearDatabaseTables = clearDatabaseTables,
        homeCacheDaoProvider = homeCacheDao?.let { dao -> { dao } },
        memoryCache = memoryCache,
        httpCacheControllerProvider = { httpCacheController },
        imageCacheCleaner = imageCacheCleaner,
        clock = clock,
        searchHistoryDaoProvider = searchHistoryDao?.let { dao -> { dao } },
        okHttpClientProvider = okHttpClient?.let { client -> { client } },
        savedReplyDaoProvider = savedReplyDao?.let { dao -> { dao } },
        savedInboxFilterDaoProvider = savedInboxFilterDao?.let { dao -> { dao } },
        savedSearchDaoProvider = savedSearchDao?.let { dao -> { dao } },
        offlinePendingActionDaoProvider = offlinePendingActionDao?.let { dao -> { dao } },
        offlineSyncTrigger = offlineSyncTrigger,
    )

    @Inject
    constructor(
        databaseCleaner: Lazy<DatabaseCleaner>,
        repoDao: Lazy<RepoDao>,
        notificationDao: Lazy<NotificationDao>,
        homeCacheDao: Lazy<HomeCacheDao>,
        searchHistoryDao: Lazy<SearchHistoryDao>,
        savedReplyDao: Lazy<SavedReplyDao>,
        savedInboxFilterDao: Lazy<SavedInboxFilterDao>,
        savedSearchDao: Lazy<SavedSearchDao>,
        offlinePendingActionDao: Lazy<OfflinePendingActionDao>,
        preferences: UserPreferencesDataStore,
        apiService: Lazy<GitHubApiService>,
        memoryCache: RepositoryMemoryCache,
        httpCacheController: Lazy<HttpCacheController>,
        imageCacheCleaner: Optional<ImageCacheCleaner>,
        okHttpClient: Lazy<OkHttpClient>,
        offlineSyncTrigger: Optional<OfflineSyncTrigger>,
    ) : this(
        repoDaoProvider = { repoDao.get() },
        notificationDaoProvider = { notificationDao.get() },
        preferences = preferences as UserPreferencesStore,
        apiServiceProvider = { apiService.get() },
        clearDatabaseTables = { withContext(Dispatchers.IO) { databaseCleaner.get().clearAccountScopedTables() } },
        homeCacheDaoProvider = { homeCacheDao.get() },
        memoryCache = memoryCache,
        httpCacheControllerProvider = { httpCacheController.get() },
        imageCacheCleaner = imageCacheCleaner.orElse(null),
        searchHistoryDaoProvider = { searchHistoryDao.get() },
        okHttpClientProvider = { okHttpClient.get() },
        savedReplyDaoProvider = { savedReplyDao.get() },
        savedInboxFilterDaoProvider = { savedInboxFilterDao.get() },
        savedSearchDaoProvider = { savedSearchDao.get() },
        offlinePendingActionDaoProvider = { offlinePendingActionDao.get() },
        offlineSyncTrigger = offlineSyncTrigger.orElse(null),
    )

    private val repoDao: RepoDao get() = repoDaoProvider()
    private val notificationDao: NotificationDao get() = notificationDaoProvider()
    private val apiService: GitHubApiService get() = apiServiceProvider()
    private val homeCacheDao: HomeCacheDao? get() = homeCacheDaoProvider?.invoke()
    private val httpCacheController: HttpCacheController get() = httpCacheControllerProvider()
    private val searchHistoryDao: SearchHistoryDao? get() = searchHistoryDaoProvider?.invoke()
    private val okHttpClient: OkHttpClient? get() = okHttpClientProvider?.invoke()
    private val savedReplyDao: SavedReplyDao? get() = savedReplyDaoProvider?.invoke()
    private val savedInboxFilterDao: SavedInboxFilterDao? get() = savedInboxFilterDaoProvider?.invoke()
    private val savedSearchDao: SavedSearchDao? get() = savedSearchDaoProvider?.invoke()
    private val offlinePendingActionDao: OfflinePendingActionDao? get() = offlinePendingActionDaoProvider?.invoke()

    private val pullRequestsFlow = MutableStateFlow<List<PullRequestDetail>>(emptyList())
    private val pendingReviewsFlow = MutableStateFlow<Map<String, PendingPullRequestReview?>>(emptyMap())
    private val prDetailsCacheLock = Any()
    private val prDetailsCache = MutableStateFlow<Map<String, PullRequestDetail>>(emptyMap())
    private val prDetailsStoredAtMs = ConcurrentHashMap<String, Long>()
    private val checkRunsScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val checkRunsJobs = ConcurrentHashMap<String, Job>()
    private val prDetailLoadGeneration = AtomicLong(0L)
    private val prDetailLatestGeneration = ConcurrentHashMap<String, Long>()
    private val diffFilesCacheLock = Any()
    private val diffFilesCache = MutableStateFlow<Map<String, List<DiffFile>>>(emptyMap())
    private val diffFilesStoredAtMs = ConcurrentHashMap<String, Long>()
    private val repoPermissionsCache = ConcurrentHashMap<String, RepoPermissionsDto>()
    private val activityEventsFlow = MutableStateFlow<List<ActivityEvent>>(emptyList())
    private val followingEventsFlow = MutableStateFlow<List<GitHubEventItem>>(emptyList())
    private val offlineActionQueuedEvents = MutableSharedFlow<OfflineActionQueuedEvent>(extraBufferCapacity = 16)
    private val refreshSingleFlight = SingleFlight<String>()
    private val offlineActionReplayMutex = Mutex()

    @Volatile
    private var lastRefreshAllAtMs: Long = 0L

    override fun observePinnedRepoIds(): Flow<List<String>> = preferences.observePinnedRepoIds()

    override fun observeTrackedFilter(): Flow<TrackedFilter> = preferences.observeTrackedFilter()

    override suspend fun setTrackedFilter(filter: TrackedFilter) {
        preferences.setTrackedFilter(filter)
    }

    override fun observeInboxNotificationPromptDismissed(): Flow<Boolean> = preferences.inboxNotificationPromptDismissed

    override suspend fun setInboxNotificationPromptDismissed(dismissed: Boolean) {
        preferences.setInboxNotificationPromptDismissed(dismissed)
    }

    override fun observeTrackedKind(): Flow<TrackedItemKind> = preferences.observeTrackedKind()

    override suspend fun setTrackedKind(kind: TrackedItemKind) {
        preferences.setTrackedKind(kind)
    }

    override fun observeManualTrackedItems(): Flow<List<TrackedItemKey>> = preferences.observeManualTrackedItems()

    override suspend fun toggleManualTrackedItem(item: TrackedItemKey): Boolean {
        val current = preferences.observeManualTrackedItems().first()
        val alreadyTracked = current.any { it.stableKey == item.stableKey }
        val next =
            if (alreadyTracked) {
                current.filterNot { it.stableKey == item.stableKey }
            } else {
                listOf(item) + current
            }
        preferences.setManualTrackedItems(next)
        memoryCache.trackedItems.clear()
        return !alreadyTracked
    }

    override suspend fun getCachedTrackedItemsSnapshot(
        filter: TrackedFilter,
        kind: TrackedItemKind,
        watchedReposOverride: List<String>?,
        perPage: Int,
    ): TrackedItemsCacheSnapshot? {
        val accountKey = currentStarListsAccountKey()
        val effectiveWatchedRepos =
            if (filter == TrackedFilter.MAINTAINED) {
                watchedReposOverride?.takeIf { it.isNotEmpty() }
                    ?: preferences.getTrackedWatchedRepos()
            } else {
                emptyList()
            }
        val coercedPerPage = perPage.coerceIn(1, 50)
        val cacheKey =
            CacheKeyBuilders.trackedItemsKey(
                accountKey = accountKey,
                filter = filter,
                kind = kind,
                watchedRepos = effectiveWatchedRepos,
                perPage = coercedPerPage,
            )
        val memorySnapshot = memoryCache.trackedItems.getSnapshot(cacheKey)
        if (memorySnapshot != null && memorySnapshot.isFresh) {
            return TrackedItemsCacheSnapshot(
                items = memorySnapshot.value,
                updatedAtEpochMs = memorySnapshot.storedAtMs,
                isFresh = true,
            )
        }
        val persisted =
            preferences.getCachedTrackedItems(
                filter = filter,
                kind = kind,
                watchedRepos = effectiveWatchedRepos,
                perPage = coercedPerPage,
                accountKey = accountKey,
            )
        if (persisted != null) {
            val isFresh = persisted.isFresh(TrackedItemsCacheEntry.DEFAULT_TTL_MS)
            if (isFresh && memorySnapshot == null) {
                memoryCache.trackedItems.put(cacheKey, persisted.items)
            }
            return TrackedItemsCacheSnapshot(
                items = persisted.items,
                updatedAtEpochMs = persisted.updatedAtEpochMs,
                isFresh = isFresh,
            )
        }
        return memorySnapshot?.let {
            TrackedItemsCacheSnapshot(
                items = it.value,
                updatedAtEpochMs = it.storedAtMs,
                isFresh = it.isFresh,
            )
        }
    }

    override fun observeCachedTrackedItemsSnapshot(
        filter: TrackedFilter,
        kind: TrackedItemKind,
        watchedReposOverride: List<String>?,
        perPage: Int,
    ): Flow<TrackedItemsCacheSnapshot?> {
        val coercedPerPage = perPage.coerceIn(1, 50)
        val effectiveWatchedRepos =
            if (filter == TrackedFilter.MAINTAINED) {
                watchedReposOverride.orEmpty()
            } else {
                emptyList()
            }
        return preferences
            .observeCachedTrackedItemsEntry(
                filter = filter,
                kind = kind,
                watchedRepos = effectiveWatchedRepos,
                perPage = coercedPerPage,
            ).map { entry ->
                if (entry != null) {
                    TrackedItemsCacheSnapshot(
                        items = entry.items,
                        updatedAtEpochMs = entry.updatedAtEpochMs,
                        isFresh = entry.isFresh(TrackedItemsCacheEntry.DEFAULT_TTL_MS),
                    )
                } else {
                    val accountKey = currentStarListsAccountKey()
                    val cacheKey =
                        CacheKeyBuilders.trackedItemsKey(
                            accountKey = accountKey,
                            filter = filter,
                            kind = kind,
                            watchedRepos = effectiveWatchedRepos,
                            perPage = coercedPerPage,
                        )
                    memoryCache.trackedItems.getSnapshot(cacheKey)?.let { mem ->
                        TrackedItemsCacheSnapshot(
                            items = mem.value,
                            updatedAtEpochMs = mem.storedAtMs,
                            isFresh = mem.isFresh,
                        )
                    }
                }
            }.distinctUntilChanged()
    }

    override fun observeTrackedWatchedRepos(): Flow<List<String>> = preferences.trackedWatchedReposFlow

    override suspend fun saveTrackedWatchedRepos(repos: List<String>) {
        preferences.saveTrackedWatchedRepos(repos)
        val maintainedToken = "|${TrackedFilter.MAINTAINED.storageKey}|"
        memoryCache.trackedItems.invalidateIf { it.contains(maintainedToken) }
    }

    override suspend fun fetchMaintainedRepos(forceRefresh: Boolean): Result<List<RepoSummary>> {
        val accountKey = currentStarListsAccountKey()
        val effectiveForceRefresh = forceRefresh || httpCacheController.isForceRefreshActive
        if (!effectiveForceRefresh) {
            memoryCache.maintainedRepos.getFresh(accountKey)?.let { return Result.success(it) }
            val persisted = preferences.getMaintainedReposCache(accountKey)
            if (persisted != null && persisted.isFresh(MaintainedReposCacheEntry.DEFAULT_TTL_MS)) {
                memoryCache.maintainedRepos.put(accountKey, persisted.repos)
                return Result.success(persisted.repos)
            }
        }
        val result =
            memoryCache.getOrFetchResult(
                namespace = "maintainedRepos",
                cache = memoryCache.maintainedRepos,
                key = accountKey,
                forceRefresh = effectiveForceRefresh,
            ) {
                val viewerLogin =
                    preferences.cachedUserFlow.first()?.login
                        ?: runCatchingCancellable { apiService.getAuthenticatedUser().login }
                            .getOrNull()
                val pinnedIds = preferences.observePinnedRepoIds().first().toSet()
                val repos =
                    apiService
                        .getUserRepos(
                            affiliation = "owner,collaborator,organization_member",
                            sort = "updated",
                            perPage = 100,
                        ).filter { dto ->
                            !dto.archived &&
                                (
                                    dto.permissions?.admin == true ||
                                        dto.permissions?.maintain == true ||
                                        dto.permissions?.push == true ||
                                        (
                                            !viewerLogin.isNullOrBlank() &&
                                                dto.owner.login.equals(viewerLogin, ignoreCase = true)
                                        )
                                )
                        }.sortedByDescending { it.updatedAt }
                        .map { dto -> dto.toSummary(isPinned = dto.id.toString() in pinnedIds) }
                preferences.saveMaintainedReposCache(accountKey, repos)
                repos
            }
        if (result.isFailure && !effectiveForceRefresh) {
            val stalePersisted = preferences.getMaintainedReposCache(accountKey)
            if (stalePersisted != null) {
                return Result.success(stalePersisted.repos)
            }
        }
        return result.onFailureLogged("Failed to fetch maintained repositories")
    }

    override suspend fun fetchTrackedItems(
        filter: TrackedFilter,
        kind: TrackedItemKind,
        perPage: Int,
        persistCache: Boolean,
        watchedReposOverride: List<String>?,
        forceRefresh: Boolean,
    ): Result<List<TrackedItemSummary>> {
        val accountKey = currentStarListsAccountKey()
        val effectiveWatchedRepos =
            if (filter == TrackedFilter.MAINTAINED) {
                watchedReposOverride?.takeIf { it.isNotEmpty() }
                    ?: preferences.getTrackedWatchedRepos()
            } else {
                emptyList()
            }
        val coercedPerPage = perPage.coerceIn(1, 50)
        val cacheKey =
            CacheKeyBuilders.trackedItemsKey(
                accountKey = accountKey,
                filter = filter,
                kind = kind,
                watchedRepos = effectiveWatchedRepos,
                perPage = coercedPerPage,
            )
        val effectiveForceRefresh = forceRefresh || httpCacheController.isForceRefreshActive
        if (!effectiveForceRefresh) {
            memoryCache.trackedItems.getFresh(cacheKey)?.let { return Result.success(it) }
            val persisted =
                preferences.getCachedTrackedItems(
                    filter = filter,
                    kind = kind,
                    watchedRepos = effectiveWatchedRepos,
                    perPage = coercedPerPage,
                    accountKey = accountKey,
                )
            if (persisted != null && persisted.isFresh(TrackedItemsCacheEntry.DEFAULT_TTL_MS)) {
                memoryCache.trackedItems.put(cacheKey, persisted.items)
                return Result.success(persisted.items)
            }
        }
        val result =
            memoryCache.getOrFetchResult(
                namespace = "trackedItems",
                cache = memoryCache.trackedItems,
                key = cacheKey,
                forceRefresh = effectiveForceRefresh,
            ) {
                val manualKeys = preferences.observeManualTrackedItems().first()
                val manualKeySet = manualKeys.mapTo(HashSet(manualKeys.size)) { it.stableKey }
                val items =
                    when (filter) {
                        TrackedFilter.PINNED -> fetchManualTrackedItemsInternal(manualKeys, kind)
                        TrackedFilter.MAINTAINED ->
                            fetchMaintainedTrackedItemsInternal(
                                kind = kind,
                                manualKeySet = manualKeySet,
                                watchedReposOverride = effectiveWatchedRepos.takeIf { it.isNotEmpty() },
                            )
                        else -> {
                            val query =
                                buildTrackedSearchQuery(filter = filter, kind = kind, includeClosed = false)
                                    ?: return@getOrFetchResult emptyList()
                            val response =
                                apiService.searchIssuesPaged(
                                    query = query,
                                    sort = "updated",
                                    order = "desc",
                                    perPage = coercedPerPage,
                                    page = 1,
                                )
                            response.requireBody().items.map { dto ->
                                val summary = dto.toIssueSummary()
                                val key =
                                    "${summary.owner.lowercase()}/${summary.repo.lowercase()}#${summary.number}"
                                summary.toTrackedItemSummary(isPinnedManual = key in manualKeySet)
                            }
                        }
                    }
                if (persistCache) {
                    preferences.saveCachedTrackedItems(
                        filter = filter,
                        kind = kind,
                        watchedRepos = effectiveWatchedRepos,
                        perPage = coercedPerPage,
                        items = items,
                        accountKey = accountKey,
                    )
                }
                items
            }
        if (result.isFailure && !effectiveForceRefresh) {
            val stalePersisted =
                preferences.getCachedTrackedItems(
                    filter = filter,
                    kind = kind,
                    watchedRepos = effectiveWatchedRepos,
                    perPage = coercedPerPage,
                    accountKey = accountKey,
                )
            if (stalePersisted != null) {
                return Result.success(stalePersisted.items)
            }
        }
        return result.onFailureLogged("Failed to fetch tracked items (filter=%s, kind=%s)", filter, kind)
    }

    private suspend fun fetchMaintainedTrackedItemsInternal(
        kind: TrackedItemKind,
        manualKeySet: Set<String>,
        watchedReposOverride: List<String>?,
    ): List<TrackedItemSummary> {
        val targetRepos =
            watchedReposOverride?.takeIf { it.isNotEmpty() }
                ?: preferences.getTrackedWatchedRepos().takeIf { it.isNotEmpty() }
                ?: fetchMaintainedRepos()
                    .getOrThrow()
                    .take(8)
                    .map { "${it.owner}/${it.name}" }
        val queries = buildTrackedRepoSearchQueries(repos = targetRepos, kind = kind)
        if (queries.isEmpty()) return emptyList()

        val chunkResults =
            coroutineScope {
                queries
                    .map { query ->
                        async {
                            runCatchingLogged("Failed to search maintained tracked items (query=%s)", query) {
                                apiService
                                    .searchIssuesPaged(
                                        query = query,
                                        sort = "updated",
                                        order = "desc",
                                        perPage = 30,
                                        page = 1,
                                    ).requireBody()
                                    .items
                                    .map { dto ->
                                        val rawUpdatedAt = dto.updatedAt.ifBlank { dto.createdAt }
                                        val summary = dto.toIssueSummary()
                                        val key =
                                            "${summary.owner.lowercase()}/${summary.repo.lowercase()}#${summary.number}"
                                        rawUpdatedAt to
                                            summary.toTrackedItemSummary(
                                                isPinnedManual = key in manualKeySet,
                                            )
                                    }
                            }
                        }
                    }.map { it.await() }
            }

        val successes = chunkResults.filter { it.isSuccess }
        if (successes.isEmpty()) {
            chunkResults.firstOrNull()?.exceptionOrNull()?.let { throw it }
            return emptyList()
        }

        return successes
            .flatMap { it.getOrThrow() }
            .distinctBy { it.second.stableKey }
            .sortedByDescending { it.first }
            .map { it.second }
            .take(30)
    }

    private suspend fun fetchManualTrackedItemsInternal(
        keys: List<TrackedItemKey>,
        kind: TrackedItemKind,
    ): List<TrackedItemSummary> {
        val filteredKeys =
            keys
                .filter { key ->
                    when (kind) {
                        TrackedItemKind.ALL -> true
                        TrackedItemKind.PR -> key.isPullRequest
                        TrackedItemKind.ISSUE -> !key.isPullRequest
                    }
                }.take(20)
        if (filteredKeys.isEmpty()) return emptyList()

        val request = buildPinnedTrackedItemsGraphQlRequest(filteredKeys)
        val response =
            try {
                apiService.executeGraphQl(request)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Timber.w(
                    error,
                    "Failed to batch-fetch %d pinned items via GraphQL; falling back to REST",
                    filteredKeys.size,
                )
                return fetchManualTrackedItemsViaRest(filteredKeys)
            }

        val data = response["data"] as? JsonObject
        if (data == null) {
            Timber.w(
                "GraphQL batch fetch for %d pinned items returned no data (%s); " +
                    "falling back to REST",
                filteredKeys.size,
                response.extractGraphQlErrorMessage() ?: "missing data",
            )
            return fetchManualTrackedItemsViaRest(filteredKeys)
        }

        val errors = response["errors"] as? JsonArray
        if (!errors.isNullOrEmpty()) {
            Timber.w(
                "GraphQL batch fetch for %d pinned items returned %d partial error(s): %s",
                filteredKeys.size,
                errors.size,
                response.extractGraphQlErrorMessage(),
            )
        }

        return parsePinnedTrackedItemsGraphQlData(data, filteredKeys)
    }

    private suspend fun fetchManualTrackedItemsViaRest(filteredKeys: List<TrackedItemKey>): List<TrackedItemSummary> =
        coroutineScope {
            filteredKeys
                .map { key ->
                    async {
                        runCatchingLogged("Failed to fetch manually tracked item %s", key.stableKey) {
                            if (key.isPullRequest) {
                                val pr = apiService.getPullRequest(key.owner, key.repo, key.number)
                                val state =
                                    when {
                                        pr.merged -> "MERGED"
                                        pr.state.equals("closed", ignoreCase = true) -> "CLOSED"
                                        else -> "OPEN"
                                    }
                                TrackedItemSummary(
                                    owner = key.owner,
                                    repo = key.repo,
                                    number = pr.number,
                                    title = pr.title,
                                    state = state,
                                    isPullRequest = true,
                                    author = pr.user.login,
                                    updatedAt = pr.updatedAt.ifBlank { pr.createdAt }.trim(),
                                    labels = pr.labels.map { it.name },
                                    isPinnedManual = true,
                                )
                            } else {
                                val issue = apiService.getIssue(key.owner, key.repo, key.number)
                                TrackedItemSummary(
                                    owner = key.owner,
                                    repo = key.repo,
                                    number = issue.number,
                                    title = issue.title,
                                    state = issue.state.uppercase(),
                                    isPullRequest = issue.pullRequest != null,
                                    author = issue.user.login,
                                    updatedAt = issue.updatedAt.ifBlank { issue.createdAt }.trim(),
                                    labels = issue.labels.map { it.name },
                                    commentsCount = issue.comments,
                                    isPinnedManual = true,
                                )
                            }
                        }.getOrNull()
                    }
                }.mapNotNull { it.await() }
        }

    override suspend fun setPinnedRepoIds(ids: List<String>) {
        val normalized =
            ids
                .asSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .toList()
        preferences.setPinnedRepoIds(normalized)
        withContext(Dispatchers.IO) {
            repoDao.syncPinnedIds(normalized)
        }
    }

    override suspend fun toggleRepoPinned(
        owner: String,
        name: String,
    ): Boolean {
        val target =
            withContext(Dispatchers.IO) {
                repoDao.getByFullName(owner, name)
            } ?: return false
        val current = preferences.observePinnedRepoIds().first()
        val isCurrentlyPinned = target.id in current
        val next =
            if (isCurrentlyPinned) {
                current.filterNot { it == target.id }
            } else {
                current + target.id
            }
        setPinnedRepoIds(next)
        return !isCurrentlyPinned
    }

    override fun observeAllRepos(): Flow<List<RepoSummary>> =
        combine(
            repoDao.observeAllSummaries(),
            preferences.observePinnedRepoIds(),
        ) { list, pinnedIds ->
            val pinnedSet = pinnedIds.toSet()
            list.map { it.toModel().copy(isPinned = it.id in pinnedSet) }
        }.distinctUntilChanged()

    override fun observeRepoCount(): Flow<Int> = repoDao.observeCount().distinctUntilChanged()

    override fun observeTopRepos(limit: Int): Flow<List<RepoSummary>> {
        val safeLimit = limit.coerceAtLeast(0)
        if (safeLimit == 0) return flowOf(emptyList())
        return combine(
            repoDao.observeTopSummaries(safeLimit),
            preferences.observePinnedRepoIds(),
        ) { list, pinnedIds ->
            val pinnedSet = pinnedIds.toSet()
            list.map { it.toModel().copy(isPinned = it.id in pinnedSet) }
        }.distinctUntilChanged()
    }

    override fun observeRepo(
        owner: String,
        name: String,
    ): Flow<RepoSummary?> =
        combine(
            repoDao.observeByFullName(owner, name),
            preferences.observePinnedRepoIds(),
        ) { entity, pinnedIds ->
            entity?.toModel()?.copy(isPinned = entity.id in pinnedIds)
        }.distinctUntilChanged()

    override fun observeActivePullRequests(): Flow<List<PullRequestDetail>> =
        homeCacheDao
            ?.observeActivePrSummaries()
            ?.map { list -> list.map { it.toModel() } }
            ?.distinctUntilChanged()
            ?: pullRequestsFlow

    override fun observeActivePullRequestCount(): Flow<Int> =
        (
            homeCacheDao?.observeActivePrCount()
                ?: pullRequestsFlow.map { it.size }
        ).distinctUntilChanged()

    override fun observeTopActivePullRequests(limit: Int): Flow<List<PullRequestDetail>> {
        val safeLimit = limit.coerceAtLeast(0)
        if (safeLimit == 0) return flowOf(emptyList())
        return (
            homeCacheDao
                ?.observeTopActivePrSummaries(safeLimit)
                ?.map { list -> list.map { it.toModel() } }
                ?: pullRequestsFlow.map { it.take(safeLimit) }
        ).distinctUntilChanged()
    }

    override fun observePullRequest(
        repoFullName: String,
        number: Int,
    ): Flow<PullRequestDetail?> {
        val key = prCacheKey(repoFullName, number)
        val fallbackFlow =
            homeCacheDao
                ?.observeActivePrByKey(repoFullName, number)
                ?.map { it?.toModel() }
                ?: pullRequestsFlow.map { active ->
                    active.firstOrNull {
                        it.repoFullName.equals(repoFullName, ignoreCase = true) && it.number == number
                    }
                }
        return combine(prDetailsCache, fallbackFlow) { cache, fallback ->
            cache[key] ?: fallback
        }.distinctUntilChanged()
    }

    override fun observeNotifications(): Flow<List<NotificationItem>> =
        notificationDao.observeAll().map { list -> list.map { it.toModel() } }.distinctUntilChanged()

    override fun observeUnreadNotificationCount(): Flow<Int> =
        notificationDao.observeUnreadCount().distinctUntilChanged()

    override fun observeDiffFiles(
        repoFullName: String,
        prNumber: Int,
    ): Flow<List<DiffFile>> {
        val key = prCacheKey(repoFullName, prNumber)
        return diffFilesCache.map { it[key].orEmpty() }.distinctUntilChanged()
    }

    override fun observeActivityEvents(): Flow<List<ActivityEvent>> =
        homeCacheDao
            ?.observeActivityEvents()
            ?.map { list -> list.map { it.toModel() } }
            ?.distinctUntilChanged()
            ?: activityEventsFlow

    override fun observeFollowingEvents(): Flow<List<GitHubEventItem>> =
        homeCacheDao
            ?.observeFollowingEvents()
            ?.map { list -> list.map { it.toModel() } }
            ?.distinctUntilChanged()
            ?: followingEventsFlow

    override suspend fun <T> withForceRefresh(block: suspend () -> T): T = httpCacheController.withForceRefresh(block)

    override suspend fun getRepoOverview(
        owner: String,
        name: String,
    ): RepoSummary? = getRepoOverview(owner = owner, name = name, includeReadme = true)

    override suspend fun getRepoOverview(
        owner: String,
        name: String,
        includeReadme: Boolean,
    ): RepoSummary? {
        if (owner.isBlank() || name.isBlank()) return null
        val cacheKey = "${owner.lowercase()}/${name.lowercase()}"
        var fetchedWithReadme = false
        val cached =
            memoryCache.getOrFetchNullable(
                namespace = "repo_overview",
                cache = memoryCache.repoOverviews,
                key = cacheKey,
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                if (includeReadme) fetchedWithReadme = true
                fetchRepoOverviewFromNetwork(owner, name, includeReadme = includeReadme)?.let { summary ->
                    CachedRepoOverview(
                        summary = summary,
                        readmeHydrated = includeReadme && summary.readmeError == null,
                    )
                }
            }
        val needsReadmeUpgrade = cached != null && includeReadme && !cached.readmeHydrated
        return if (needsReadmeUpgrade && !fetchedWithReadme) {
            upgradeCachedOverviewReadme(owner, name, cacheKey, cached)
        } else {
            cached?.summary
        }
    }

    private suspend fun upgradeCachedOverviewReadme(
        owner: String,
        name: String,
        cacheKey: String,
        cached: CachedRepoOverview,
    ): RepoSummary {
        val (fetchedReadme, fetchedReadmeError) =
            fetchReadmeContent(owner, name).fold(
                onSuccess = { decoded -> decoded to (null as GitHubError?) },
                onFailure = { error -> null to GitHubErrorFormatter.classify(error) },
            )
        val existing = withContext(Dispatchers.IO) { repoDao.getByFullName(owner, name) }
        val readmeText = fetchedReadme ?: cached.summary.readmePreview.ifBlank { existing?.readmePreview.orEmpty() }
        val readmeError = if (readmeText.isBlank()) fetchedReadmeError else null
        val hydratedSummary =
            cached.summary.copy(
                readmePreview = readmeText,
                readmeError = readmeError,
            )
        memoryCache.repoOverviews.put(
            cacheKey,
            CachedRepoOverview(
                summary = hydratedSummary,
                readmeHydrated = fetchedReadmeError == null,
            ),
        )
        repoDao.upsertAll(listOf(hydratedSummary.toEntity()))
        return hydratedSummary
    }

    override suspend fun getRepoMetadataSummary(
        owner: String,
        name: String,
    ): RepoSummary? =
        if (owner.isBlank() || name.isBlank()) {
            null
        } else {
            coroutineScope {
                val existingDeferred = async(Dispatchers.IO) { repoDao.getByFullName(owner, name) }
                val remoteRepo =
                    getRepoMetadata(owner, name)
                        .onFailureCancellable { error ->
                            Timber.w(error, "Failed to fetch repo metadata summary")
                        }.getOrNull()
                val existing = existingDeferred.await()
                if (remoteRepo == null) {
                    existing?.toModel()
                } else {
                    val summary =
                        remoteRepo.toSummary(
                            isPinned = existing?.isPinned ?: false,
                            isStarred = existing?.isStarred ?: false,
                            readmePreview = existing?.readmePreview.orEmpty(),
                            watchState = RepoWatchState.NOT_WATCHING,
                            readmeError = null,
                        )
                    repoDao.upsertAll(listOf(summary.toEntity()))
                    summary
                }
            }
        }

    override suspend fun getRepoReadme(
        owner: String,
        name: String,
        ref: String?,
    ): Result<String?> = fetchReadmeContent(owner = owner, name = name, ref = ref)

    private suspend fun fetchReadmeContent(
        owner: String,
        name: String,
        ref: String? = null,
    ): Result<String?> {
        val cleanOwner = owner.trim()
        val cleanName = name.trim()
        val cleanRef = ref?.trim()?.ifBlank { null }
        if (cleanOwner.isBlank() || cleanName.isBlank()) {
            return Result.success(null)
        }
        return runCatching {
            val dto = apiService.getRepoReadme(cleanOwner, cleanName, ref = cleanRef)
            withContext(Dispatchers.Default) {
                decodeGitHubBase64(dto.content, dto.encoding)
            }
        }.recoverCatching { error ->
            if (error is CancellationException) throw error
            if (error is HttpException && error.code() == 404) {
                Timber.d(error, "No README available")
                null
            } else {
                Timber.w(error, "Failed to fetch README")
                throw error
            }
        }
    }

    private suspend fun fetchRepoOverviewFromNetwork(
        owner: String,
        name: String,
        includeReadme: Boolean = true,
    ): RepoSummary? {
        val cacheKey = "${owner.lowercase()}/${name.lowercase()}"
        return coroutineScope {
            val hasTokenDeferred = async { !preferences.getAccessToken().isNullOrBlank() }
            val existingDeferred = async(Dispatchers.IO) { repoDao.getByFullName(owner, name) }
            val repoDeferred =
                async {
                    runCatchingLogged("Failed to fetch repo overview") { apiService.getRepo(owner, name) }
                        .getOrNull()
                }
            val readmeDeferred =
                if (includeReadme) {
                    async {
                        fetchReadmeContent(owner, name).fold(
                            onSuccess = { decoded -> decoded to (null as GitHubError?) },
                            onFailure = { error -> null to GitHubErrorFormatter.classify(error) },
                        )
                    }
                } else {
                    null
                }
            val subscriptionDeferred =
                async {
                    if (hasTokenDeferred.await()) {
                        fetchRepoSubscriptionState(owner, name)
                    } else {
                        RepoWatchState.NOT_WATCHING
                    }
                }
            val starredDeferred =
                async {
                    if (hasTokenDeferred.await()) fetchRepoStarredState(owner, name) else null
                }

            val remoteRepo = repoDeferred.await()
            val existing = existingDeferred.await()
            if (remoteRepo == null) {
                hasTokenDeferred.cancel()
                readmeDeferred?.cancel()
                subscriptionDeferred.cancel()
                starredDeferred.cancel()
                return@coroutineScope existing?.toModel()
            }
            remoteRepo.permissions?.let { repoPermissionsCache[cacheKey] = it }
                ?: repoPermissionsCache.remove(cacheKey)
            val (fetchedReadme, fetchedReadmeError) = readmeDeferred?.await() ?: (null to null)
            val readmeText = fetchedReadme ?: existing?.readmePreview.orEmpty()
            val readmeError = if (readmeText.isBlank()) fetchedReadmeError else null
            val watchState = subscriptionDeferred.await()
            val isStarred = starredDeferred.await() ?: (existing?.isStarred ?: false)

            val summary =
                remoteRepo.toSummary(
                    isPinned = existing?.isPinned ?: false,
                    isStarred = isStarred,
                    readmePreview = readmeText,
                    watchState = watchState,
                    readmeError = readmeError,
                )
            repoDao.upsertAll(listOf(summary.toEntity()))
            summary
        }
    }

    private suspend fun fetchRepoSubscriptionState(
        owner: String,
        name: String,
    ): RepoWatchState =
        runCatchingCancellable {
            val response = apiService.getRepoSubscription(owner, name)
            when {
                response.code() == 404 -> RepoWatchState.NOT_WATCHING
                response.isSuccessful -> response.body()?.toWatchState() ?: RepoWatchState.NOT_WATCHING
                else -> RepoWatchState.NOT_WATCHING
            }
        }.onFailureCancellable { error ->
            Timber.d(error, "No subscription info")
        }.getOrDefault(RepoWatchState.NOT_WATCHING)

    private suspend fun fetchRepoStarredState(
        owner: String,
        name: String,
    ): Boolean? =
        runCatchingCancellable {
            when (apiService.isRepoStarred(owner, name).code()) {
                204 -> true
                404 -> false
                else -> null
            }
        }.onFailureCancellable { error ->
            Timber.d(error, "Unable to query star status")
        }.getOrNull()

    override suspend fun getPullRequestDetail(
        repoFullName: String,
        number: Int,
    ): PullRequestDetail? =
        getPullRequestDetailResult(repoFullName, number).getOrElse {
            prDetailsCache.value[prCacheKey(repoFullName, number)]
        }

    override suspend fun getPullRequestDetailResult(
        repoFullName: String,
        number: Int,
    ): Result<PullRequestDetail> {
        val (owner, repo) =
            splitRepoFullName(repoFullName)
                ?: return validationFailure("Invalid repository name: $repoFullName")
        val repoKey = "${owner.lowercase()}/${repo.lowercase()}"
        val cacheKey = prCacheKey("$owner/$repo", number)
        val forceRefresh = httpCacheController.isForceRefreshActive
        val freshCached =
            if (!forceRefresh) {
                val storedAt = prDetailsStoredAtMs[cacheKey]
                val cached = prDetailsCache.value[cacheKey]
                if (cached != null && storedAt != null && clock() - storedAt <= PR_DETAIL_TTL_MS) cached else null
            } else {
                null
            }
        return freshCached?.let { Result.success(it) } ?: coroutineScope {
            val prDeferred =
                async {
                    runCatchingLogged("Failed to fetch PR") { apiService.getPullRequest(owner, repo, number) }
                }
            val permissionsDeferred =
                async {
                    resolveRepoPermissions(owner, repo, forceRefresh = forceRefresh)
                }
            val inMemoryViewerLogin =
                preferences.activeAccountLogin.value?.takeIf { it.isNotBlank() }
                    ?: preferences
                        .getCachedFastSessionSnapshot()
                        ?.cachedUser
                        ?.login
                        ?.takeIf { it.isNotBlank() }
            val viewerLoginDeferred =
                if (inMemoryViewerLogin != null) {
                    null
                } else {
                    async {
                        runCatchingCancellable { preferences.cachedUserFlow.first()?.login }
                            .getOrNull()
                    }
                }

            val prResult = prDeferred.await()
            val prDto = prResult.getOrNull()
            if (prDto == null) {
                permissionsDeferred.cancel()
                viewerLoginDeferred?.cancel()
                return@coroutineScope Result.failure(
                    prResult.exceptionOrNull()
                        ?: GitHubErrorException(
                            GitHubError.Unknown,
                            "Unable to load pull request $owner/$repo#$number",
                        ).also { Timber.w("Unable to load pull request %s/%s#%d", owner, repo, number) },
                )
            }

            val repoPermissions = permissionsDeferred.await()
            val viewerLogin = inMemoryViewerLogin ?: viewerLoginDeferred?.await()

            val key = prCacheKey("$owner/$repo", number)
            val initialChecks =
                prDetailsCache.value[key]?.checks
                    ?: PrCheckSummary(passed = 0, total = 0, status = CheckStatus.PENDING)

            val detail =
                prDto.toPullRequestDetail(
                    repoFullName = "$owner/$repo",
                    comments = emptyList(),
                    checks = initialChecks,
                    repoPermissions = repoPermissions,
                    viewerLogin = viewerLogin,
                )
            val loadGeneration = prDetailLoadGeneration.incrementAndGet()
            synchronized(prDetailsCacheLock) {
                prDetailLatestGeneration[key] = loadGeneration
                prDetailsCache.update { it.putLru(key, detail) }
                prDetailsStoredAtMs[key] = clock()
                pruneStoredAtKeys(prDetailsStoredAtMs, prDetailsCache.value.keys)
            }
            pullRequestsFlow.update { list ->
                val exists =
                    list.any {
                        it.repoFullName.equals("$owner/$repo", ignoreCase = true) && it.number == number
                    }
                if (exists) {
                    list.map {
                        if (it.repoFullName.equals("$owner/$repo", ignoreCase = true) &&
                            it.number == number
                        ) {
                            detail
                        } else {
                            it
                        }
                    }
                } else {
                    list
                }
            }
            checkRunsJobs.remove(key)?.cancel()
            if (prDto.head.sha.isNotBlank()) {
                launchCheckRunsRefresh(
                    key = key,
                    owner = owner,
                    repo = repo,
                    number = number,
                    headSha = prDto.head.sha,
                    loadGeneration = loadGeneration,
                )
            }
            Result.success(detail)
        }
    }

    private fun launchCheckRunsRefresh(
        key: String,
        owner: String,
        repo: String,
        number: Int,
        headSha: String,
        loadGeneration: Long,
    ) {
        val job =
            checkRunsScope.launch {
                val checkSummary =
                    runCatchingLogged("Failed to fetch check runs") {
                        val runsDto = apiService.getCheckRuns(owner, repo, headSha, perPage = 50)
                        runsDto.checkRuns.toCheckSummary()
                    }.getOrNull() ?: return@launch

                val updated =
                    synchronized(prDetailsCacheLock) {
                        if (prDetailLatestGeneration[key] != loadGeneration) {
                            false
                        } else {
                            var didUpdate = false
                            prDetailsCache.update { cache ->
                                val existing = cache[key] ?: return@update cache
                                didUpdate = true
                                cache.putLru(key, existing.copy(checks = checkSummary))
                            }
                            pruneStoredAtKeys(prDetailsStoredAtMs, prDetailsCache.value.keys)
                            didUpdate
                        }
                    }
                if (updated) {
                    pullRequestsFlow.update { list ->
                        val exists =
                            list.any {
                                it.repoFullName.equals("$owner/$repo", ignoreCase = true) && it.number == number
                            }
                        if (exists) {
                            list.map {
                                if (it.repoFullName.equals("$owner/$repo", ignoreCase = true) && it.number == number) {
                                    it.copy(checks = checkSummary)
                                } else {
                                    it
                                }
                            }
                        } else {
                            list
                        }
                    }
                }
            }
        checkRunsJobs[key] = job
        job.invokeOnCompletion {
            checkRunsJobs.remove(key, job)
        }
    }

    private fun cancelAllCheckRunsJobs() {
        val jobs = checkRunsJobs.values.toList()
        checkRunsJobs.clear()
        prDetailLatestGeneration.clear()
        jobs.forEach { it.cancel() }
    }

    private suspend fun resolveRepoPermissions(
        owner: String,
        repo: String,
        forceRefresh: Boolean = httpCacheController.isForceRefreshActive,
    ): RepoPermissionsDto? {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        val repoKey = "${cleanOwner.lowercase()}/${cleanRepo.lowercase()}"
        val freshMetadata = if (!forceRefresh) memoryCache.repoMetadata.getFresh(repoKey) else null
        return if (freshMetadata != null) {
            freshMetadata.permissions ?: repoPermissionsCache[repoKey]
        } else {
            val cachedOverviewPermissions =
                if (!forceRefresh) {
                    memoryCache.repoOverviews.getFresh(repoKey)?.let { overview ->
                        repoPermissionsCache[repoKey] ?: overview.summary.toCachedPermissions()
                    }
                } else {
                    null
                }
            cachedOverviewPermissions ?: getRepoMetadata(cleanOwner, cleanRepo, forceRefresh = forceRefresh)
                .onFailureCancellable { error ->
                    Timber.w(error, "Failed to fetch repo permissions")
                }.getOrNull()
                ?.permissions
        }
    }

    private suspend fun getRepoMetadata(
        owner: String,
        repo: String,
        forceRefresh: Boolean = httpCacheController.isForceRefreshActive,
    ): Result<GitHubRepoDto> {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        val repoKey = "${cleanOwner.lowercase()}/${cleanRepo.lowercase()}"
        return memoryCache.getOrFetchResult(
            namespace = "repo_metadata",
            cache = memoryCache.repoMetadata,
            key = repoKey,
            forceRefresh = forceRefresh,
        ) {
            apiService.getRepo(cleanOwner, cleanRepo).also { dto ->
                dto.permissions?.let { repoPermissionsCache[repoKey] = it }
                    ?: repoPermissionsCache.remove(repoKey)
            }
        }
    }

    override suspend fun getDiffFiles(
        repoFullName: String,
        number: Int,
    ): List<DiffFile> {
        val (owner, repo) = splitRepoFullName(repoFullName) ?: return emptyList()
        val key = prCacheKey("$owner/$repo", number)
        if (!httpCacheController.isForceRefreshActive) {
            val storedAt = diffFilesStoredAtMs[key]
            val cached = diffFilesCache.value[key]
            if (cached != null && storedAt != null && clock() - storedAt <= DIFF_FILES_TTL_MS) {
                return cached
            }
        }
        val existingViewed =
            diffFilesCache.value[key]
                ?.filter { it.isViewed }
                ?.map { it.path }
                ?.toSet()
                .orEmpty()

        val files =
            runCatching {
                val dtos = apiService.getPullRequestFiles(owner, repo, number, perPage = 50)
                withContext(Dispatchers.Default) {
                    dtos.map { dto ->
                        dto.toDiffFile(isViewed = dto.filename in existingViewed)
                    }
                }
            }.getOrElse { error ->
                if (error is CancellationException) throw error
                Timber.w(error, "Failed to fetch diff files")
                return diffFilesCache.value[key].orEmpty()
            }

        putDiffFilesCached(key, files)
        return files
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        preferences.setThemeMode(mode)
    }

    override suspend fun setCodeTheme(theme: CodeTheme) {
        preferences.setCodeTheme(theme)
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        preferences.setDynamicColor(enabled)
    }

    override fun observeFollowingFeedPreferences(): Flow<com.lithub.android.core.model.FollowingFeedPreferences> =
        preferences.observeFollowingFeedPreferences()

    override suspend fun setFollowingFeedPreferences(prefs: com.lithub.android.core.model.FollowingFeedPreferences) {
        preferences.setFollowingFeedPreferences(prefs)
    }

    override suspend fun getCacheStorageStats(): CacheStorageStats =
        CacheStorageStats(
            httpCacheBytes = httpCacheController.currentSizeBytes(),
            imageCacheBytes = imageCacheCleaner?.currentSizeBytes() ?: 0L,
            memoryEntryCount = memoryCache.totalEntryCount() + prDetailsCache.value.size + diffFilesCache.value.size,
        )

    override suspend fun toggleStar(
        owner: String,
        name: String,
    ) {
        val target = repoDao.getByFullName(owner, name)
        val currentlyStarred = target?.isStarred ?: false
        val desiredStarred = !currentlyStarred
        if (target != null) {
            repoDao.toggleStar(target.id)
        }
        if (!preferences.getAccessToken().isNullOrBlank()) {
            try {
                executeStarRepoRemote(owner = owner, name = name, starred = desiredStarred)
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                Timber.w(error, "Failed to sync star state")
                if (offlinePendingActionDao != null && GitHubErrorFormatter.isTransientNetworkFailure(error)) {
                    enqueueStarRepoAction(owner = owner, name = name, starred = desiredStarred)
                    val isTimeout = GitHubErrorFormatter.isTimeoutFailure(error)
                    offlineActionQueuedEvents.tryEmit(
                        OfflineActionQueuedEvent(
                            actionType = OfflinePendingAction.ACTION_STAR_REPO,
                            targetKey = "$owner/$name",
                            isTimeout = isTimeout,
                        ),
                    )
                    throw OfflineActionQueuedException(
                        actionType = OfflinePendingAction.ACTION_STAR_REPO,
                        isTimeout = isTimeout,
                    )
                } else if (target != null) {
                    repoDao.toggleStar(target.id)
                }
            }
        }
    }

    override suspend fun setRepoStarred(
        owner: String,
        name: String,
        starred: Boolean,
    ): Result<Boolean> =
        runCatchingLogged("Failed to set star state=%s for %s/%s", starred, owner, name) {
            val target = repoDao.getByFullName(owner, name)
            val currentlyStarred = target?.isStarred ?: false
            val toggledLocal = target != null && currentlyStarred != starred
            if (toggledLocal) {
                repoDao.toggleStar(target.id)
            }
            if (!preferences.getAccessToken().isNullOrBlank()) {
                try {
                    executeStarRepoRemote(owner = owner, name = name, starred = starred)
                } catch (error: Throwable) {
                    if (error is CancellationException) throw error
                    if (offlinePendingActionDao != null && GitHubErrorFormatter.isTransientNetworkFailure(error)) {
                        enqueueStarRepoAction(owner = owner, name = name, starred = starred)
                        offlineActionQueuedEvents.tryEmit(
                            OfflineActionQueuedEvent(
                                actionType = OfflinePendingAction.ACTION_STAR_REPO,
                                targetKey = "$owner/$name",
                                isTimeout = GitHubErrorFormatter.isTimeoutFailure(error),
                            ),
                        )
                    } else {
                        if (toggledLocal) {
                            repoDao.toggleStar(target.id)
                        }
                        throw error
                    }
                }
            }
            starred
        }

    override suspend fun getRepoStarLists(
        owner: String,
        name: String,
        forceRefresh: Boolean,
    ): Result<RepoStarListsState> =
        runCatchingLogged("Failed to fetch star lists for %s/%s", owner, name) {
            requireSignedIn("manage star lists")
            val normalizedOwner = owner.trim()
            val normalizedRepo = name.trim()
            val repoCacheKey = "${normalizedOwner.lowercase()}/${normalizedRepo.lowercase()}"

            if (!forceRefresh) {
                val l1Lists = memoryCache.viewerStarLists.getFresh(VIEWER_STAR_LISTS_CACHE_KEY)
                if (l1Lists != null) {
                    val repoNodeId = resolveRepositoryNodeId(normalizedOwner, normalizedRepo)
                    val viewerHasStarred = repoDao.getByFullName(normalizedOwner, normalizedRepo)?.isStarred ?: false
                    return@runCatchingLogged RepoStarListsState(
                        repoNodeId = repoNodeId,
                        viewerHasStarred = viewerHasStarred,
                        lists = l1Lists.map { it.toUserStarList(repoNodeId) },
                    )
                }

                val l2Entry = loadPersistedViewerStarLists()
                if (l2Entry != null && !l2Entry.isExpired(System.currentTimeMillis(), STAR_LISTS_DISK_TTL_MS)) {
                    memoryCache.viewerStarLists.put(VIEWER_STAR_LISTS_CACHE_KEY, l2Entry.lists)
                    val repoNodeId = resolveRepositoryNodeId(normalizedOwner, normalizedRepo)
                    val viewerHasStarred = repoDao.getByFullName(normalizedOwner, normalizedRepo)?.isStarred ?: false
                    return@runCatchingLogged RepoStarListsState(
                        repoNodeId = repoNodeId,
                        viewerHasStarred = viewerHasStarred,
                        lists = l2Entry.lists.map { it.toUserStarList(repoNodeId) },
                    )
                }
            }

            val fetched =
                runCatching {
                    memoryCache
                        .getOrFetchResult(
                            namespace = "viewer_star_lists",
                            cache = memoryCache.viewerStarLists,
                            key = VIEWER_STAR_LISTS_CACHE_KEY,
                            forceRefresh = forceRefresh,
                        ) {
                            val response =
                                executeGraphQlChecked(
                                    query = GRAPHQL_FETCH_REPO_STAR_LISTS,
                                    variables =
                                        buildJsonObject {
                                            put("owner", normalizedOwner)
                                            put("repo", normalizedRepo)
                                        },
                                )
                            val snapshot = response.parseRepoStarListsSnapshot()
                            if (snapshot.repoNodeId.isNotBlank()) {
                                memoryCache.repoNodeIds.put(repoCacheKey, snapshot.repoNodeId)
                                persistRepoNodeId(repoCacheKey, snapshot.repoNodeId)
                            }
                            persistViewerStarLists(snapshot.lists)
                            snapshot.lists
                        }.getOrThrow()
                }.getOrElse { error ->
                    if (error is CancellationException) throw error
                    val staleDisk = if (!forceRefresh) loadPersistedViewerStarLists() else null
                    if (staleDisk != null) {
                        memoryCache.viewerStarLists.put(VIEWER_STAR_LISTS_CACHE_KEY, staleDisk.lists)
                        staleDisk.lists
                    } else {
                        throw error
                    }
                }

            coroutineScope {
                val repoNodeIdDeferred = async { resolveRepositoryNodeId(normalizedOwner, normalizedRepo) }
                val viewerHasStarredDeferred =
                    async {
                        repoDao.getByFullName(normalizedOwner, normalizedRepo)?.isStarred ?: false
                    }
                val repoNodeId = repoNodeIdDeferred.await()
                RepoStarListsState(
                    repoNodeId = repoNodeId,
                    viewerHasStarred = viewerHasStarredDeferred.await(),
                    lists = fetched.map { it.toUserStarList(repoNodeId) },
                )
            }
        }

    override suspend fun updateRepoStarLists(
        owner: String,
        name: String,
        repoNodeId: String,
        listIds: List<String>,
    ): Result<List<String>> =
        runCatchingLogged("Failed to update star lists for %s/%s", owner, name) {
            requireSignedIn("update star lists")
            require(repoNodeId.isNotBlank()) { "Repository node ID is required to update star lists" }
            val response =
                executeGraphQlChecked(
                    query = GRAPHQL_UPDATE_USER_LISTS_FOR_ITEM,
                    variables =
                        buildJsonObject {
                            put("itemId", repoNodeId)
                            put(
                                "listIds",
                                JsonArray(listIds.distinct().map { JsonPrimitive(it) }),
                            )
                        },
                )
            val confirmedIds = response.parseUpdatedUserStarListIds()
            updateCachedStarListMembership(repoNodeId, confirmedIds.toSet())
            if (confirmedIds.isNotEmpty()) {
                val target = repoDao.getByFullName(owner, name)
                if (target != null && !target.isStarred) {
                    repoDao.toggleStar(target.id)
                }
            }
            invalidateRepoCaches(owner, name)
            confirmedIds
        }

    override suspend fun createUserStarList(
        name: String,
        description: String,
        isPrivate: Boolean,
    ): Result<UserStarList> =
        runCatchingLogged("Failed to create star list %s", name) {
            requireSignedIn("create a star list")
            val trimmedName = name.trim()
            require(trimmedName.isNotBlank()) { "List name cannot be empty" }
            val trimmedDescription = description.trim()
            val response =
                executeGraphQlChecked(
                    query = GRAPHQL_CREATE_USER_LIST,
                    variables =
                        buildJsonObject {
                            put("name", trimmedName)
                            if (trimmedDescription.isNotBlank()) {
                                put("description", trimmedDescription)
                            }
                            put("isPrivate", isPrivate)
                        },
                )
            val created = response.parseCreatedUserStarList()
            val cached =
                memoryCache.viewerStarLists.getFresh(VIEWER_STAR_LISTS_CACHE_KEY)
                    ?: memoryCache.viewerStarLists.getStale(VIEWER_STAR_LISTS_CACHE_KEY)
                    ?: loadPersistedViewerStarLists()?.lists
            if (cached != null) {
                val newEntry =
                    CachedUserStarList(
                        id = created.id,
                        name = created.name,
                        description = created.description,
                        isPrivate = created.isPrivate,
                        itemsCount = 0,
                        repoNodeIds = emptySet(),
                    )
                val updated = listOf(newEntry) + cached
                memoryCache.viewerStarLists.put(VIEWER_STAR_LISTS_CACHE_KEY, updated)
                persistViewerStarLists(updated)
            }
            created
        }

    override suspend fun toggleNotificationSaved(notificationId: String) {
        notificationDao.toggleSaved(notificationId)
    }

    override suspend fun toggleNotificationsSaved(notificationIds: List<String>) {
        val uniqueIds = notificationIds.distinct()
        if (uniqueIds.isEmpty()) return
        notificationDao.toggleSavedBatch(uniqueIds)
    }

    override suspend fun markNotificationReadResult(notificationId: String): Result<Unit> =
        runCatchingLogged("Failed to mark notification %s read", notificationId) {
            val hasToken = !preferences.getAccessToken().isNullOrBlank()
            if (hasToken) {
                try {
                    apiService.markNotificationThreadRead(notificationId)
                } catch (error: Throwable) {
                    if (error is CancellationException) throw error
                    if (offlinePendingActionDao != null && GitHubErrorFormatter.isTransientNetworkFailure(error)) {
                        enqueueMarkNotificationReadActions(listOf(notificationId))
                        notificationDao.markRead(notificationId)
                        throw OfflineActionQueuedException(
                            actionType = OfflinePendingAction.ACTION_MARK_NOTIFICATION_READ,
                            isTimeout = GitHubErrorFormatter.isTimeoutFailure(error),
                        )
                    }
                    throw error
                }
            }
            notificationDao.markRead(notificationId)
        }

    override suspend fun markNotificationsReadResult(notificationIds: List<String>): NotificationBatchResult =
        executeRemoteNotificationBatch(
            ids = notificationIds,
            remoteAction = { id -> apiService.markNotificationThreadRead(id) },
            localBatchPersist = { succeededIds -> notificationDao.markReadBatch(succeededIds) },
            errorLogLabel = "mark read",
            onTransientFailureEnqueue =
                if (offlinePendingActionDao != null) {
                    { queuedIds -> enqueueMarkNotificationReadActions(queuedIds) }
                } else {
                    null
                },
        )

    override suspend fun markNotificationUnreadResult(notificationId: String): Result<Unit> =
        runCatchingLogged("Failed to mark notification %s unread", notificationId) {
            // GitHub's REST API does not expose an endpoint to mark a single thread as unread,
            // so update local state only.
            notificationDao.markUnread(notificationId)
        }

    override suspend fun markNotificationsUnreadResult(notificationIds: List<String>): NotificationBatchResult {
        val uniqueIds = notificationIds.distinct()
        if (uniqueIds.isEmpty()) return NotificationBatchResult()
        return try {
            // GitHub's REST API does not expose an endpoint to mark threads as unread,
            // so update local state only in one batch query.
            notificationDao.markUnreadBatch(uniqueIds)
            NotificationBatchResult(succeededIds = uniqueIds)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "Failed to mark %d notifications unread", uniqueIds.size)
            NotificationBatchResult(
                succeededIds = emptyList(),
                failedCount = uniqueIds.size,
                lastError = error,
            )
        }
    }

    override suspend fun markAllNotificationsRead(): Result<Unit> =
        runCatchingLogged("Failed to mark all notifications read") {
            val hasToken = !preferences.getAccessToken().isNullOrBlank()
            if (hasToken) {
                apiService.markAllNotificationsRead(GitHubMarkNotificationsReadRequestDto(read = true))
            }
            notificationDao.markAllRead()
        }

    override suspend fun toggleDiffFileViewed(
        repoFullName: String,
        prNumber: Int,
        filePath: String,
    ) {
        val key = prCacheKey(repoFullName, prNumber)
        updateDiffFilesCached(key) { current ->
            current.map { file ->
                if (file.path == filePath) file.copy(isViewed = !file.isViewed) else file
            }
        }
    }

    override suspend fun postPullRequestComment(
        repoFullName: String,
        prNumber: Int,
        body: String,
    ): Result<TimelineComment> =
        runCatchingLogged("Failed to post comment") {
            val trimmed = body.trim()
            require(trimmed.isNotEmpty()) { "Comment cannot be empty" }
            val (owner, repo) =
                splitRepoFullName(repoFullName)
                    ?: error("Invalid repository name: $repoFullName")
            val token = preferences.getAccessToken()
            require(!token.isNullOrBlank()) { "Sign in to GitHub to post comments" }

            val newComment =
                try {
                    executePostIssueCommentRemote(
                        owner = owner,
                        repo = repo,
                        number = prNumber,
                        trimmedBody = trimmed,
                    )
                } catch (error: Throwable) {
                    if (error is CancellationException) throw error
                    if (offlinePendingActionDao != null && GitHubErrorFormatter.isTransientNetworkFailure(error)) {
                        enqueueIssueCommentAction(
                            owner = owner,
                            repo = repo,
                            number = prNumber,
                            body = trimmed,
                        )
                        throw OfflineActionQueuedException(
                            actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                            isTimeout = GitHubErrorFormatter.isTimeoutFailure(error),
                        )
                    }
                    throw error
                }

            val key = prCacheKey(repoFullName, prNumber)
            updatePrDetailCached(key) { it.copy(comments = it.comments + newComment) }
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
        }

    override suspend fun submitPullRequestReview(
        repoFullName: String,
        prNumber: Int,
        event: String,
        body: String,
    ): Result<Unit> =
        runCatchingLogged("Failed to submit %s review", event) {
            val (owner, repo) =
                splitRepoFullName(repoFullName)
                    ?: error("Invalid repository name: $repoFullName")
            val token = preferences.getAccessToken()
            require(!token.isNullOrBlank()) { "Sign in to GitHub to submit reviews" }

            apiService.createPullRequestReview(
                owner = owner,
                repo = repo,
                pullNumber = prNumber,
                request =
                    GitHubCreateReviewRequestDto(
                        event = event,
                        body = body.trim(),
                    ),
            )

            if (body.isNotBlank()) {
                val cachedUser = preferences.cachedUserFlow.first()
                val cachedLogin = cachedUser?.login ?: "you"
                val reviewComment =
                    TimelineComment(
                        id = "review-${System.currentTimeMillis()}",
                        authorLogin = cachedLogin,
                        authorRole =
                            when (event) {
                                "APPROVE" -> "Approved"
                                "REQUEST_CHANGES" -> "Changes requested"
                                else -> "Reviewed"
                            },
                        body = body.trim(),
                        createdAtRelative =
                            java.time.Instant
                                .now()
                                .toString(),
                        authorAvatarUrl = cachedUser?.avatarUrl.orEmpty(),
                    )
                val key = prCacheKey(repoFullName, prNumber)
                updatePrDetailCached(key) { it.copy(comments = it.comments + reviewComment) }
            }
        }

    override suspend fun mergePullRequest(
        repoFullName: String,
        prNumber: Int,
        mergeMethod: String,
        commitTitle: String?,
        commitMessage: String?,
    ): Result<Unit> =
        runCatchingLogged("Failed to merge") {
            val (owner, repo) =
                splitRepoFullName(repoFullName)
                    ?: error("Invalid repository name: $repoFullName")
            val token = preferences.getAccessToken()
            require(!token.isNullOrBlank()) { "Sign in to GitHub to merge pull requests" }

            val isRebase = mergeMethod.equals("rebase", ignoreCase = true)
            val normalizedCommitTitle = if (isRebase) null else commitTitle?.trim()?.takeIf { it.isNotEmpty() }
            val normalizedCommitMessage = if (isRebase) null else commitMessage?.trim()?.takeIf { it.isNotEmpty() }

            val response =
                apiService.mergePullRequest(
                    owner = owner,
                    repo = repo,
                    pullNumber = prNumber,
                    request =
                        GitHubMergePullRequestRequestDto(
                            mergeMethod = mergeMethod,
                            commitTitle = normalizedCommitTitle,
                            commitMessage = normalizedCommitMessage,
                        ),
                )
            if (!response.merged) {
                error(response.message.ifBlank { "Pull request could not be merged" })
            }

            val key = prCacheKey(repoFullName, prNumber)
            updatePrDetailCached(key) { it.copy(state = PrState.MERGED) }
            pullRequestsFlow.update { list ->
                list.map { pr ->
                    if (pr.repoFullName.equals(repoFullName, ignoreCase = true) && pr.number == prNumber) {
                        pr.copy(state = PrState.MERGED)
                    } else {
                        pr
                    }
                }
            }
        }

    override suspend fun createIssue(
        owner: String,
        repo: String,
        title: String,
        body: String,
        labels: List<String>,
        assignees: List<String>,
        milestone: Int?,
    ): Result<CreatedIssue> =
        runCatchingLogged("Failed to create issue") {
            val trimmedTitle = title.trim()
            require(trimmedTitle.isNotEmpty()) { "Issue title is required" }
            val token = preferences.getAccessToken()
            require(!token.isNullOrBlank()) { "Sign in to GitHub to create issues" }

            val normalizedLabels =
                labels
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .takeIf { it.isNotEmpty() }
            val normalizedAssignees =
                assignees
                    .map { it.removePrefix("@").trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .takeIf { it.isNotEmpty() }
            val normalizedMilestone = milestone?.takeIf { it > 0 }

            val dto =
                apiService.createIssue(
                    owner = owner.trim(),
                    repo = repo.trim(),
                    request =
                        GitHubCreateIssueRequestDto(
                            title = trimmedTitle,
                            body = body.trim(),
                            labels = normalizedLabels,
                            assignees = normalizedAssignees,
                            milestone = normalizedMilestone,
                        ),
                )
            CreatedIssue(
                number = dto.number,
                title = dto.title.ifBlank { trimmedTitle },
                htmlUrl = dto.htmlUrl,
            ).also {
                invalidateRepoCaches(owner.trim(), repo.trim())
            }
        }

    override suspend fun getIssueTemplates(
        owner: String,
        repo: String,
        ref: String?,
    ): Result<IssueTemplateDiscoveryResult> =
        runCatchingLogged("Failed to load issue templates") {
            val cleanOwner = owner.trim()
            val cleanRepo = repo.trim()
            val cleanRef = ref?.trim()?.ifBlank { null }
            val cacheKey = templateCacheKey(cleanOwner, cleanRepo, cleanRef)

            memoryCache.getOrFetchConditional(
                namespace = "repo_issue_templates",
                cache = memoryCache.repoIssueTemplates,
                key = cacheKey,
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                discoverIssueTemplates(cleanOwner, cleanRepo, cleanRef)
            }
        }

    private suspend fun discoverIssueTemplates(
        owner: String,
        repo: String,
        ref: String?,
    ): ConditionalFetchResult<IssueTemplateDiscoveryResult> {
        if (!preferences.getAccessToken().isNullOrBlank()) {
            val graphQlResult =
                executeTemplateDiscoveryGraphQl(
                    owner = owner,
                    repo = repo,
                    kindLabel = "issue templates",
                    request = buildIssueTemplatesGraphQlRequest(owner, repo, ref),
                )
            if (graphQlResult != null) {
                val (repository, hasPartialErrors) = graphQlResult
                return ConditionalFetchResult(
                    value = parseIssueTemplatesGraphQlData(repository),
                    cacheable = !hasPartialErrors,
                )
            }
        }
        return discoverIssueTemplatesViaRest(owner, repo, ref)
    }

    private suspend fun discoverIssueTemplatesViaRest(
        owner: String,
        repo: String,
        ref: String?,
    ): ConditionalFetchResult<IssueTemplateDiscoveryResult> {
        val dirResult =
            getRepoDirectoryContents(
                owner = owner,
                repo = repo,
                path = ISSUE_TEMPLATE_DIRECTORY_PATH,
                ref = ref,
            )
        val dirError = dirResult.exceptionOrNull()
        if (dirError != null && !GitHubErrorFormatter.isNotFoundError(dirError)) {
            throw dirError
        }
        val dirItems = dirResult.getOrNull().orEmpty().filter { !it.isDirectory }

        val dirLoad =
            loadIssueTemplateDirectory(
                owner = owner,
                repo = repo,
                ref = ref,
                dirItems = dirItems,
            )
        val fallbackLoad =
            if (dirLoad.templates.isEmpty()) {
                loadFallbackIssueTemplate(owner, repo, ref)
            } else {
                FallbackProbeResult(templates = emptyList(), allFailuresConfirmedNotFound = true)
            }
        val templates = dirLoad.templates.ifEmpty { fallbackLoad.templates }
        val result = IssueTemplateDiscoveryResult(templates = templates, config = dirLoad.config)
        val cacheable =
            templates.isNotEmpty() ||
                (dirLoad.allFetchesConfirmed && fallbackLoad.allFailuresConfirmedNotFound)
        return ConditionalFetchResult(value = result, cacheable = cacheable)
    }

    private suspend fun loadIssueTemplateDirectory(
        owner: String,
        repo: String,
        ref: String?,
        dirItems: List<RepoContentItem>,
    ): IssueTemplateDirectoryLoadResult {
        if (dirItems.isEmpty()) return IssueTemplateDirectoryLoadResult()

        val configItem = dirItems.firstOrNull { isIssueTemplateConfigFile(it.name) }
        val templateItems = dirItems.filter { isSupportedIssueTemplateFile(it.name) }

        return coroutineScope {
            val configDeferred =
                configItem?.let { item ->
                    async { getRepoFileContent(owner, repo, item.path, ref) }
                }
            val templateDeferreds =
                templateItems.map { item ->
                    item to async { getRepoFileContent(owner, repo, item.path, ref) }
                }
            val configResult = configDeferred?.await()
            val templateResults = templateDeferreds.map { (item, deferred) -> item to deferred.await() }
            val config =
                configResult
                    ?.getOrNull()
                    ?.lines
                    ?.joinToString("\n")
                    ?.let(IssueTemplateParser::parseConfigYml)
                    ?: IssueTemplateConfig()
            val templates =
                templateResults.mapNotNull { (item, fileResult) ->
                    fileResult
                        .getOrNull()
                        ?.lines
                        ?.joinToString("\n")
                        ?.let { content -> parseIssueTemplateByExtension(item.name, item.path, content) }
                }
            val configError = configResult?.exceptionOrNull()
            val templateError =
                templateResults
                    .mapNotNull { (_, res) -> res.exceptionOrNull() }
                    .firstOrNull { !GitHubErrorFormatter.isNotFoundError(it) }
            if (templates.isEmpty()) {
                val nonNotFoundError =
                    templateError ?: configError?.takeIf { !GitHubErrorFormatter.isNotFoundError(it) }
                if (nonNotFoundError != null) {
                    throw nonNotFoundError
                }
            }
            val configConfirmed = configError == null || GitHubErrorFormatter.isNotFoundError(configError)
            val templatesConfirmed = templateError == null
            IssueTemplateDirectoryLoadResult(
                config = config,
                templates = templates,
                allFetchesConfirmed = configConfirmed && templatesConfirmed,
            )
        }
    }

    private suspend fun loadFallbackIssueTemplate(
        owner: String,
        repo: String,
        ref: String?,
    ): FallbackProbeResult<IssueTemplate> =
        coroutineScope {
            val probes =
                ISSUE_TEMPLATE_FALLBACK_PATHS.map { path ->
                    path to async { getRepoFileContent(owner, repo, path, ref) }
                }
            val results = probes.map { (path, deferred) -> path to deferred.await() }
            val match = results.firstOrNull { (_, result) -> result.isSuccess }
            if (match != null) {
                val (path, result) = match
                val file = result.getOrThrow()
                FallbackProbeResult(
                    templates =
                        listOf(
                            IssueTemplateParser.parseMarkdownTemplate(
                                fileName = path.substringAfterLast('/'),
                                path = path,
                                raw = file.lines.joinToString("\n"),
                            ),
                        ),
                    allFailuresConfirmedNotFound = true,
                )
            } else {
                val nonNotFoundError =
                    results
                        .mapNotNull { (_, res) -> res.exceptionOrNull() }
                        .firstOrNull { !GitHubErrorFormatter.isNotFoundError(it) }
                if (nonNotFoundError != null) {
                    throw nonNotFoundError
                }
                FallbackProbeResult(
                    templates = emptyList(),
                    allFailuresConfirmedNotFound = true,
                )
            }
        }

    override suspend fun getPullRequestTemplates(
        owner: String,
        repo: String,
        ref: String?,
    ): Result<List<PullRequestTemplate>> =
        runCatchingLogged("Failed to load pull request templates") {
            val cleanOwner = owner.trim()
            val cleanRepo = repo.trim()
            val cleanRef = ref?.trim()?.ifBlank { null }
            val cacheKey = templateCacheKey(cleanOwner, cleanRepo, cleanRef)

            memoryCache.getOrFetchConditional(
                namespace = "repo_pr_templates",
                cache = memoryCache.repoPullRequestTemplates,
                key = cacheKey,
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                discoverPullRequestTemplates(cleanOwner, cleanRepo, cleanRef)
            }
        }

    private suspend fun discoverPullRequestTemplates(
        owner: String,
        repo: String,
        ref: String?,
    ): ConditionalFetchResult<List<PullRequestTemplate>> {
        if (!preferences.getAccessToken().isNullOrBlank()) {
            val graphQlResult =
                executeTemplateDiscoveryGraphQl(
                    owner = owner,
                    repo = repo,
                    kindLabel = "pull request templates",
                    request = buildPullRequestTemplatesGraphQlRequest(owner, repo, ref),
                )
            if (graphQlResult != null) {
                val (repository, hasPartialErrors) = graphQlResult
                return ConditionalFetchResult(
                    value = parsePullRequestTemplatesGraphQlData(repository),
                    cacheable = !hasPartialErrors,
                )
            }
        }
        return discoverPullRequestTemplatesViaRest(owner, repo, ref)
    }

    private suspend fun executeTemplateDiscoveryGraphQl(
        owner: String,
        repo: String,
        kindLabel: String,
        request: GraphQlRequestDto,
    ): Pair<JsonObject, Boolean>? {
        val response =
            try {
                apiService.executeGraphQl(request)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Timber.w(
                    error,
                    "Failed to discover %s for %s/%s via GraphQL; falling back to REST",
                    kindLabel,
                    owner,
                    repo,
                )
                return null
            }

        val repository = (response["data"] as? JsonObject)?.get("repository") as? JsonObject
        return if (repository == null) {
            Timber.w(
                "GraphQL %s discovery for %s/%s returned no repository data (%s); falling back to REST",
                kindLabel,
                owner,
                repo,
                response.extractGraphQlErrorMessage() ?: "missing data",
            )
            null
        } else {
            val errors = response["errors"] as? JsonArray
            val hasPartialErrors = !errors.isNullOrEmpty()
            if (hasPartialErrors) {
                Timber.w(
                    "GraphQL %s discovery for %s/%s returned %d partial error(s): %s",
                    kindLabel,
                    owner,
                    repo,
                    errors.size,
                    response.extractGraphQlErrorMessage(),
                )
            }
            repository to hasPartialErrors
        }
    }

    private suspend fun discoverPullRequestTemplatesViaRest(
        owner: String,
        repo: String,
        ref: String?,
    ): ConditionalFetchResult<List<PullRequestTemplate>> {
        val dirResult =
            getRepoDirectoryContents(
                owner = owner,
                repo = repo,
                path = PR_TEMPLATE_DIRECTORY_PATH,
                ref = ref,
            )
        val dirConfirmed = dirResult.isConfirmedProbe()
        val dirItems =
            dirResult.getOrNull().orEmpty().filter { item ->
                !item.isDirectory && isMarkdownTemplateFile(item.name)
            }
        val dirLoad = loadPullRequestTemplateDirectory(owner, repo, ref, dirItems)
        val fallbackLoad =
            if (dirLoad.templates.isEmpty()) {
                loadFallbackPullRequestTemplate(owner, repo, ref)
            } else {
                FallbackProbeResult(templates = emptyList(), allFailuresConfirmedNotFound = true)
            }
        val templates = dirLoad.templates.ifEmpty { fallbackLoad.templates }
        val cacheable =
            templates.isNotEmpty() ||
                (dirConfirmed && dirLoad.allFailuresConfirmedNotFound && fallbackLoad.allFailuresConfirmedNotFound)
        return ConditionalFetchResult(value = templates, cacheable = cacheable)
    }

    private suspend fun loadPullRequestTemplateDirectory(
        owner: String,
        repo: String,
        ref: String?,
        dirItems: List<RepoContentItem>,
    ): FallbackProbeResult<PullRequestTemplate> {
        if (dirItems.isEmpty()) {
            return FallbackProbeResult(templates = emptyList(), allFailuresConfirmedNotFound = true)
        }
        return coroutineScope {
            val deferreds =
                dirItems.map { item ->
                    item to async { getRepoFileContent(owner, repo, item.path, ref) }
                }
            val results = deferreds.map { (item, deferred) -> item to deferred.await() }
            val templates =
                results.mapNotNull { (item, fileResult) ->
                    fileResult.getOrNull()?.lines?.joinToString("\n")?.let { content ->
                        PullRequestTemplate(
                            name = IssueTemplateParser.beautifyTemplateFileName(item.name),
                            path = item.path,
                            body = content.trimStart('\n'),
                        )
                    }
                }
            FallbackProbeResult(
                templates = templates,
                allFailuresConfirmedNotFound = results.all { (_, res) -> res.isConfirmedProbe() },
            )
        }
    }

    private suspend fun loadFallbackPullRequestTemplate(
        owner: String,
        repo: String,
        ref: String?,
    ): FallbackProbeResult<PullRequestTemplate> =
        coroutineScope {
            val probes =
                PR_TEMPLATE_FALLBACK_PATHS.map { path ->
                    path to async { getRepoFileContent(owner, repo, path, ref) }
                }
            val results = probes.map { (path, deferred) -> path to deferred.await() }
            val match = results.firstOrNull { (_, result) -> result.isSuccess }
            if (match != null) {
                val (path, result) = match
                val file = result.getOrThrow()
                val fileName = path.substringAfterLast('/')
                FallbackProbeResult(
                    templates =
                        listOf(
                            PullRequestTemplate(
                                name = IssueTemplateParser.beautifyTemplateFileName(fileName),
                                path = path,
                                body = file.lines.joinToString("\n").trimStart('\n'),
                            ),
                        ),
                    allFailuresConfirmedNotFound = true,
                )
            } else {
                FallbackProbeResult(
                    templates = emptyList(),
                    allFailuresConfirmedNotFound = results.all { (_, res) -> res.exceptionOrNull().isHttpNotFound() },
                )
            }
        }

    override suspend fun getRepoDirectoryContents(
        owner: String,
        repo: String,
        path: String,
        ref: String?,
    ): Result<List<RepoContentItem>> {
        val cleanPath = path.trim().trim('/')
        val cacheKey = "${owner.lowercase()}/${repo.lowercase()}:${ref.orEmpty()}:$cleanPath"
        return memoryCache
            .getOrFetchResult(
                namespace = "repo_dir",
                cache = memoryCache.repoDirectories,
                key = cacheKey,
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                val dtos =
                    if (cleanPath.isEmpty()) {
                        apiService.getRepoRootContents(owner = owner, repo = repo, ref = ref)
                    } else {
                        apiService.getRepoDirectoryContents(owner = owner, repo = repo, path = cleanPath, ref = ref)
                    }
                dtos
                    .map { it.toRepoContentItem() }
                    .sortedWith(compareByDescending<RepoContentItem> { it.isDirectory }.thenBy { it.name.lowercase() })
            }.onFailureLogged("Failed to load directory contents")
    }

    override suspend fun getRepoFileContent(
        owner: String,
        repo: String,
        path: String,
        ref: String?,
    ): Result<CodeFile> {
        val cleanPath = path.trim().trim('/')
        val cacheKey = "${owner.lowercase()}/${repo.lowercase()}:${ref.orEmpty()}:$cleanPath"
        return memoryCache
            .getOrFetchResult(
                namespace = "repo_file",
                cache = memoryCache.repoFiles,
                key = cacheKey,
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                val dto = apiService.getRepoFileContent(owner = owner, repo = repo, path = cleanPath, ref = ref)
                withContext(Dispatchers.Default) {
                    val resolvedPath = dto.path.ifBlank { cleanPath }
                    val resolvedBranch = ref ?: "main"
                    val ext = resolvedPath.substringAfterLast('.', missingDelimiterValue = "").lowercase()
                    val isBinaryImage =
                        ext in setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "ico", "avif", "heic", "heif")
                    val webBaseUrl =
                        (preferences as? GitHubEndpointProvider)?.webBaseUrl
                            ?: GitHubEndpointProvider.DEFAULT_WEB_BASE_URL
                    val rawUrl =
                        dto.downloadUrl?.takeIf { it.isNotBlank() }
                            ?: (
                                GitHubUrlBuilder.rawBaseUrl(
                                    owner = owner,
                                    repo = repo,
                                    ref = resolvedBranch,
                                    webBaseUrl = webBaseUrl,
                                ) + resolvedPath.trimStart('/')
                            )
                    val lines =
                        if (isBinaryImage) {
                            emptyList()
                        } else {
                            val decoded = decodeGitHubBase64(dto.content, dto.encoding)
                            if (decoded.isEmpty()) emptyList() else decoded.lines()
                        }
                    CodeFile(
                        repoFullName = "$owner/$repo",
                        path = resolvedPath,
                        branch = resolvedBranch,
                        language = ext.ifBlank { "text" },
                        lines = lines,
                        rawUrl = rawUrl,
                    )
                }
            }.onFailureLogged("Failed to load file content")
    }

    override suspend fun refreshAll(): Result<Unit> = refreshAll(force = true)

    override suspend fun refreshAll(force: Boolean): Result<Unit> {
        val token = preferences.getAccessToken()
        if (token.isNullOrBlank()) {
            clearLocalData()
            return Result.success(Unit)
        }
        if (!force && isRefreshAllFresh()) {
            return Result.success(Unit)
        }
        return refreshSingleFlight.run("refresh_all") {
            if (!force && isRefreshAllFresh()) {
                return@run Result.success(Unit)
            }
            if (force) {
                httpCacheController.withForceRefresh {
                    performRefreshAll()
                }
            } else {
                performRefreshAll()
            }
        }
    }

    override suspend fun refreshNotifications(force: Boolean): Result<Unit> {
        val token = preferences.getAccessToken()
        if (token.isNullOrBlank()) {
            clearLocalData()
            return Result.success(Unit)
        }
        return refreshSingleFlight.run("refresh_notifications") {
            if (force) {
                httpCacheController.withForceRefresh {
                    performRefreshNotifications()
                }
            } else {
                performRefreshNotifications()
            }
        }
    }

    private suspend fun performRefreshNotifications(): Result<Unit> =
        runCatchingLogged("Failed to refresh GitHub notifications") {
            val remoteNotifs =
                apiService.getNotifications(
                    all = true,
                    perPage = NOTIFICATIONS_PAGE_SIZE,
                    page = 1,
                )
            if (remoteNotifs.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    val existingById = loadNotificationFlagsById(remoteNotifs)
                    val entities = mapNotificationsToEntities(remoteNotifs, existingById)
                    if (entities.isNotEmpty()) {
                        notificationDao.upsertAll(entities)
                    }
                }
            }
        }

    private suspend fun isRefreshAllFresh(): Boolean {
        val now = clock()
        if (lastRefreshAllAtMs > 0L && now - lastRefreshAllAtMs < REFRESH_ALL_COOLDOWN_MS) {
            return true
        }
        val persistedAt = homeCacheDao?.getMetadata(META_REFRESH_ALL)?.updatedAtMs ?: return false
        if (now - persistedAt < REFRESH_ALL_COOLDOWN_MS) {
            lastRefreshAllAtMs = persistedAt
            return true
        }
        return false
    }

    private suspend fun performRefreshAll(): Result<Unit> =
        runCatchingLogged("GitHub sync failed; serving cached data") {
            coroutineScope {
                val reposDeferred =
                    async {
                        runCatchingLogged("Failed to fetch GitHub user repositories") {
                            apiService.getUserRepos(sort = "updated", perPage = 20)
                        }
                    }

                val notifsDeferred =
                    async {
                        runCatchingLogged("Failed to fetch GitHub notifications") {
                            apiService.getNotifications(
                                all = true,
                                perPage = NOTIFICATIONS_PAGE_SIZE,
                                page = 1,
                            )
                        }
                    }

                val prsDeferred =
                    async {
                        runCatchingLogged("Failed to fetch active GitHub pull requests") {
                            apiService
                                .searchIssues(
                                    query = "is:pr is:open involves:@me",
                                    perPage = 10,
                                ).items
                                .map { it.toPullRequestSummary() }
                        }
                    }

                val eventsDeferred =
                    async {
                        val login =
                            preferences.cachedUserFlow.first()?.login
                                ?: runCatchingCancellable { apiService.getAuthenticatedUser().login }
                                    .getOrNull()
                        if (!login.isNullOrBlank()) {
                            runCatchingLogged("Failed to fetch recent GitHub activity for %s", login) {
                                apiService
                                    .getUserEvents(username = login, perPage = 15)
                                    .map { it.toActivityEvent() }
                            }.getOrNull()
                        } else {
                            null
                        }
                    }

                val reposResult = reposDeferred.await()
                val notifsResult = notifsDeferred.await()
                val prsResult = prsDeferred.await()

                val remoteRepos = reposResult.getOrNull()
                val remoteNotifs = notifsResult.getOrNull()

                val reposSyncDeferred =
                    if (remoteRepos != null) {
                        async(Dispatchers.IO) {
                            val pinnedIds = preferences.observePinnedRepoIds().first().toSet()
                            val existingRepos = repoDao.getAllOnce()
                            val existingById = existingRepos.associateBy { it.id }
                            val remoteEntities =
                                remoteRepos.map { dto ->
                                    val id = dto.id.toString()
                                    val prev = existingById[id]
                                    dto
                                        .toSummary(
                                            isPinned = id in pinnedIds,
                                            isStarred = prev?.isStarred ?: false,
                                            readmePreview = prev?.readmePreview.orEmpty(),
                                        ).toEntity()
                                }
                            val remoteIds = remoteEntities.mapTo(HashSet(remoteEntities.size)) { it.id }
                            val preservedPinned =
                                existingRepos
                                    .filter { it.id in pinnedIds && it.id !in remoteIds }
                                    .map { if (it.isPinned) it else it.copy(isPinned = true) }
                            val entities = remoteEntities + preservedPinned
                            if (entities != existingRepos) {
                                repoDao.replaceAll(entities)
                            }
                        }
                    } else {
                        null
                    }

                val notifsSyncDeferred =
                    if (remoteNotifs != null) {
                        async(Dispatchers.IO) {
                            if (remoteNotifs.isEmpty()) return@async
                            val existingById = loadNotificationFlagsById(remoteNotifs)
                            val entities = mapNotificationsToEntities(remoteNotifs, existingById)
                            if (entities.isNotEmpty()) {
                                notificationDao.upsertAll(entities)
                            }
                        }
                    } else {
                        null
                    }

                reposSyncDeferred?.await()
                notifsSyncDeferred?.await()

                val remotePrs = prsResult.getOrNull()
                if (remotePrs != null) {
                    pullRequestsFlow.value = remotePrs
                    homeCacheDao?.let { dao ->
                        withContext(Dispatchers.IO) {
                            val entities = remotePrs.mapIndexed { index, pr -> pr.toActivePrEntity(index) }
                            if (entities != dao.getActivePrsOnce()) {
                                dao.replaceActivePrs(entities)
                            }
                        }
                    }
                }

                val remoteEvents = eventsDeferred.await()
                if (remoteEvents != null) {
                    activityEventsFlow.value = remoteEvents
                    homeCacheDao?.let { dao ->
                        withContext(Dispatchers.IO) {
                            val entities = remoteEvents.mapIndexed { index, event -> event.toEntity(index) }
                            if (entities != dao.getActivityEventsOnce()) {
                                dao.replaceActivityEvents(entities)
                            }
                        }
                    }
                }

                if (remoteRepos == null && remoteNotifs == null && remotePrs == null) {
                    val firstFailure =
                        reposResult.exceptionOrNull()
                            ?: notifsResult.exceptionOrNull()
                            ?: prsResult.exceptionOrNull()
                    throw (
                        firstFailure
                            ?: GitHubErrorException(GitHubError.ServerUnavailable, "Unable to sync with GitHub")
                                .also { Timber.w("Unable to sync with GitHub: empty failure cause") }
                    )
                }

                val syncedAt = clock()
                lastRefreshAllAtMs = syncedAt
                homeCacheDao?.let { dao ->
                    withContext(Dispatchers.IO) {
                        dao.upsertMetadata(CacheMetadataEntity(key = META_REFRESH_ALL, updatedAtMs = syncedAt))
                    }
                }
            }
        }

    override suspend fun clearLocalData() {
        val clearTables = clearDatabaseTables
        if (clearTables != null) {
            clearTables()
        } else {
            repoDao.deleteAll()
            notificationDao.deleteAll()
            homeCacheDao?.let { dao ->
                withContext(Dispatchers.IO) {
                    dao.deleteAllActivePrs()
                    dao.deleteAllActivityEvents()
                    dao.deleteAllFollowingEvents()
                    dao.deleteAllMetadata()
                }
            }
            savedInboxFilterDao?.let { dao ->
                withContext(Dispatchers.IO) {
                    dao.deleteAll()
                }
            }
        }
        pullRequestsFlow.value = emptyList()
        pendingReviewsFlow.value = emptyMap()
        cancelAllCheckRunsJobs()
        synchronized(prDetailsCacheLock) {
            prDetailsCache.value = emptyMap()
            prDetailsStoredAtMs.clear()
        }
        synchronized(diffFilesCacheLock) {
            diffFilesCache.value = emptyMap()
            diffFilesStoredAtMs.clear()
        }
        activityEventsFlow.value = emptyList()
        followingEventsFlow.value = emptyList()
        lastRefreshAllAtMs = 0L
        refreshSingleFlight.clear()
        repoPermissionsCache.clear()
        memoryCache.clearAll()
        preferences.clearTransientDataStoreCaches()
        httpCacheController.evictAll()
        imageCacheCleaner?.clear()
    }

    override fun trimMemory(level: Int) {
        memoryCache.trimMemory(level)
        when {
            level >= RepositoryMemoryCache.TRIM_MEMORY_COMPLETE -> {
                cancelAllCheckRunsJobs()
                repoPermissionsCache.clear()
                pullRequestsFlow.value = emptyList()
                synchronized(prDetailsCacheLock) {
                    prDetailsCache.value = emptyMap()
                    prDetailsStoredAtMs.clear()
                }
                synchronized(diffFilesCacheLock) {
                    diffFilesCache.value = emptyMap()
                    diffFilesStoredAtMs.clear()
                }
                activityEventsFlow.value = emptyList()
                followingEventsFlow.value = emptyList()
            }
            level >= RepositoryMemoryCache.TRIM_MEMORY_MODERATE ||
                level == RepositoryMemoryCache.TRIM_MEMORY_RUNNING_CRITICAL -> {
                trimRepoStateFlowCaches(mapRatio = 0.25, listRatio = 0.25)
            }
            level >= RepositoryMemoryCache.TRIM_MEMORY_UI_HIDDEN ||
                level >= RepositoryMemoryCache.TRIM_MEMORY_RUNNING_LOW -> {
                trimRepoStateFlowCaches(mapRatio = 0.5, listRatio = 0.5)
            }
        }
    }

    private fun trimRepoStateFlowCaches(
        mapRatio: Double,
        listRatio: Double,
    ) {
        synchronized(prDetailsCacheLock) {
            prDetailsCache.update { it.trimToTailRatio(mapRatio) }
            pruneStoredAtKeys(prDetailsStoredAtMs, prDetailsCache.value.keys)
        }
        synchronized(diffFilesCacheLock) {
            diffFilesCache.update { it.trimToTailRatio(mapRatio) }
            pruneStoredAtKeys(diffFilesStoredAtMs, diffFilesCache.value.keys)
        }
        pullRequestsFlow.update { it.trimToTailRatio(listRatio) }
        activityEventsFlow.update { it.trimToTailRatio(listRatio) }
        followingEventsFlow.update { it.trimToTailRatio(listRatio) }
    }

    private fun putPrDetailCached(
        key: String,
        detail: PullRequestDetail,
    ) {
        synchronized(prDetailsCacheLock) {
            prDetailsCache.update { it.putLru(key, detail) }
            prDetailsStoredAtMs[key] = clock()
            pruneStoredAtKeys(prDetailsStoredAtMs, prDetailsCache.value.keys)
        }
    }

    private fun updatePrDetailCached(
        key: String,
        transform: (PullRequestDetail) -> PullRequestDetail,
    ) {
        synchronized(prDetailsCacheLock) {
            prDetailsCache.update { cache ->
                val existing = cache[key] ?: return@update cache
                cache.putLru(key, transform(existing))
            }
            pruneStoredAtKeys(prDetailsStoredAtMs, prDetailsCache.value.keys)
        }
    }

    private fun putDiffFilesCached(
        key: String,
        files: List<DiffFile>,
    ) {
        synchronized(diffFilesCacheLock) {
            diffFilesCache.update { it.putLru(key, files) }
            diffFilesStoredAtMs[key] = clock()
            pruneStoredAtKeys(diffFilesStoredAtMs, diffFilesCache.value.keys)
        }
    }

    private fun updateDiffFilesCached(
        key: String,
        transform: (List<DiffFile>) -> List<DiffFile>,
    ) {
        synchronized(diffFilesCacheLock) {
            diffFilesCache.update { cache ->
                val current = cache[key] ?: return@update cache
                cache.putLru(key, transform(current))
            }
            pruneStoredAtKeys(diffFilesStoredAtMs, diffFilesCache.value.keys)
        }
    }

    private fun pruneStoredAtKeys(
        storedAt: MutableMap<String, Long>,
        activeKeys: Set<String>,
    ) {
        storedAt.keys.retainAll(activeKeys)
    }

    private suspend fun invalidateRepoCaches(
        owner: String,
        repo: String,
    ) {
        memoryCache.invalidateRepo(owner, repo)
        repoPermissionsCache.remove("${owner.lowercase()}/${repo.lowercase()}")
        val repoPath = "/repos/${owner.lowercase()}/${repo.lowercase()}"
        httpCacheController.evictUrlsMatching { url -> url.lowercase().contains(repoPath) }
    }

    private suspend fun invalidateUserCaches(username: String) {
        memoryCache.invalidateUser(username)
        val userPath = "/users/${username.lowercase()}"
        httpCacheController.evictUrlsMatching { url -> url.lowercase().contains(userPath) }
    }

    private suspend fun invalidateCurrentUserCaches(username: String?) {
        if (!username.isNullOrBlank()) {
            invalidateUserCaches(username)
        }
        httpCacheController.evictUrlsMatching { url ->
            val path = url.lowercase().substringBefore('?')
            path.endsWith("/user") || path.endsWith("/graphql")
        }
    }

    // --- Users & Social ---

    override suspend fun getUserProfile(username: String): Result<UserProfileDetail> {
        val cleanUsername = username.trim()
        if (cleanUsername.isEmpty()) return validationFailure("Username is required")
        return memoryCache
            .getOrFetchResult(
                namespace = "user_profile",
                cache = memoryCache.userProfiles,
                key = cleanUsername.lowercase(),
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                fetchUserProfileRemote(cleanUsername)
            }.onFailureLogged("Failed to fetch user profile for %s", username)
    }

    private suspend fun fetchUserProfileRemote(cleanUsername: String): UserProfileDetail {
        val hasToken = !preferences.getAccessToken().isNullOrBlank()
        val currentLogin = preferences.cachedUserFlow.first()?.login
        val isRequestedCurrentUser =
            hasToken &&
                !currentLogin.isNullOrBlank() &&
                cleanUsername.equals(currentLogin, ignoreCase = true)
        return coroutineScope {
            val userDeferred =
                async {
                    if (isRequestedCurrentUser) {
                        apiService.getAuthenticatedUser()
                    } else {
                        apiService.getUser(cleanUsername)
                    }
                }
            val followingDeferred =
                async {
                    if (!hasToken || isRequestedCurrentUser) {
                        false
                    } else {
                        runCatchingCancellable {
                            apiService.checkFollowingUser(cleanUsername).code() == 204
                        }.onFailureCancellable { error ->
                            Timber.d(error, "Failed to check follow status for %s", cleanUsername)
                        }.getOrDefault(false)
                    }
                }
            val statusDeferred =
                async {
                    if (hasToken) fetchUserStatusOrNull(cleanUsername) else null
                }

            val userDto = userDeferred.await()
            val isCurrentUser =
                !currentLogin.isNullOrBlank() &&
                    userDto.login.equals(currentLogin, ignoreCase = true)
            val isFollowing =
                if (isCurrentUser) {
                    followingDeferred.cancel()
                    false
                } else {
                    followingDeferred.await()
                }
            val status =
                if (userDto.type.equals("Organization", ignoreCase = true)) {
                    statusDeferred.cancel()
                    null
                } else {
                    statusDeferred.await()
                }

            userDto.toUserProfileDetail(
                isFollowing = isFollowing,
                isCurrentUser = isCurrentUser,
                status = status,
            )
        }
    }

    override suspend fun changeUserStatus(
        emoji: String?,
        message: String?,
        limitedAvailability: Boolean,
        expiresAt: String?,
    ): Result<UserStatus?> =
        runCatchingCancellable {
            requireSignedIn("update your status")
            val trimmedEmoji = emoji?.trim().orEmpty()
            val trimmedMessage = message?.trim().orEmpty()
            val trimmedExpiresAt = expiresAt?.trim().orEmpty()
            val isClearing = trimmedEmoji.isEmpty() && trimmedMessage.isEmpty() && !limitedAvailability
            val input =
                buildJsonObject {
                    put("emoji", if (isClearing) "" else trimmedEmoji)
                    put("message", if (isClearing) "" else trimmedMessage)
                    put("limitedAvailability", if (isClearing) false else limitedAvailability)
                    if (!isClearing && trimmedExpiresAt.isNotEmpty()) {
                        put("expiresAt", trimmedExpiresAt)
                    }
                }
            val variables = buildJsonObject { put("input", input) }
            val response = executeGraphQlChecked(CHANGE_USER_STATUS_MUTATION, variables)
            val updatedStatus = response.parseChangeUserStatusResponse()
            val currentLogin = preferences.cachedUserFlow.first()?.login
            val cachedProfile =
                currentLogin
                    ?.takeIf { it.isNotBlank() }
                    ?.let { memoryCache.userProfiles.getStale(it.lowercase()) }
            invalidateCurrentUserCaches(currentLogin)
            if (cachedProfile != null && !currentLogin.isNullOrBlank()) {
                memoryCache.userProfiles.put(
                    currentLogin.lowercase(),
                    cachedProfile.copy(status = updatedStatus),
                )
            }
            updatedStatus
        }.onFailureLogged("Failed to change user status")

    override suspend fun updateAuthenticatedUserProfile(request: UpdateUserProfileRequest): Result<UserProfileDetail> =
        runCatchingCancellable {
            requireSignedIn("update your profile")
            val bio = request.bio
            require(bio == null || bio.length <= UserProfileDetail.MAX_BIO_LENGTH) {
                "Bio must be ${UserProfileDetail.MAX_BIO_LENGTH} characters or fewer"
            }
            val currentLogin = preferences.cachedUserFlow.first()?.login
            val existingStatus =
                currentLogin
                    ?.takeIf { it.isNotBlank() }
                    ?.let { memoryCache.userProfiles.getStale(it.lowercase())?.status }
            val dto =
                UpdateAuthenticatedUserRequest(
                    name = request.name,
                    bio = request.bio,
                    company = request.company,
                    location = request.location,
                    blog = request.blog,
                    twitterUsername = request.twitterUsername,
                )
            val updatedUserDto = apiService.updateAuthenticatedUser(dto)
            val effectiveLogin = updatedUserDto.login.ifBlank { currentLogin.orEmpty() }
            val updatedProfile =
                updatedUserDto.toUserProfileDetail(
                    isFollowing = false,
                    isCurrentUser = true,
                    status = existingStatus,
                )
            preferences.setCachedUser(updatedUserDto.toGitHubUser())
            invalidateCurrentUserCaches(effectiveLogin)
            if (effectiveLogin.isNotBlank()) {
                memoryCache.userProfiles.put(effectiveLogin.lowercase(), updatedProfile)
            }
            updatedProfile
        }.onFailureLogged("Failed to update authenticated user profile")

    private suspend fun fetchUserStatusOrNull(username: String): UserStatus? =
        runCatchingCancellable {
            val response =
                apiService.executeGraphQl(
                    GraphQlRequestDto(
                        query = USER_STATUS_QUERY,
                        variables = buildJsonObject { put("login", username) },
                    ),
                )
            if (response.extractGraphQlError() != null) {
                return@runCatchingCancellable null
            }
            response.parseUserStatusQueryResponse()
        }.onFailureCancellable { error ->
            Timber.d(error, "Failed to fetch GraphQL user status for %s", username)
        }.getOrNull()

    override suspend fun getUserPublicEvents(
        username: String,
        isOrganization: Boolean,
    ): Result<List<GitHubEventItem>> {
        val cleanLogin = username.trim()
        if (cleanLogin.isEmpty()) return validationFailure("Username is required")
        return memoryCache
            .getOrFetchResult(
                namespace = "user_events",
                cache = memoryCache.userEvents,
                key = "${cleanLogin.lowercase()}:$isOrganization",
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                val events =
                    if (isOrganization) {
                        fetchOrgPublicEventsOrEmpty(cleanLogin)
                    } else {
                        try {
                            apiService.getUserPublicEvents(username = cleanLogin, perPage = 30)
                        } catch (error: HttpException) {
                            if (error.code() == 403 && !isRateLimitError(error)) {
                                // Organizations can return 403 on /users/{login}/events/public when fetched before
                                // profile type is known; fall back to /orgs/{org}/events.
                                fetchOrgPublicEventsOrEmpty(cleanLogin)
                            } else {
                                throw error
                            }
                        }
                    }
                events.map { it.toGitHubEventItem() }
            }.onFailureLogged("Failed to fetch public events for %s (org=%s)", username, isOrganization)
    }

    private suspend fun fetchOrgPublicEventsOrEmpty(org: String): List<GitHubEventDto> =
        try {
            apiService.getOrgPublicEvents(org = org, perPage = 30)
        } catch (error: HttpException) {
            if ((error.code() == 403 && !isRateLimitError(error)) || error.code() == 404) {
                Timber.d(error, "Org %s has no accessible public events (HTTP %d)", org, error.code())
                emptyList()
            } else {
                throw error
            }
        }

    private fun isRateLimitError(error: HttpException): Boolean {
        val headers = error.response()?.headers()
        if (headers?.get("X-RateLimit-Remaining") == "0") return true
        if (!headers?.get("Retry-After").isNullOrBlank()) return true
        val message = error.message.orEmpty()
        return message.contains("rate limit", ignoreCase = true) ||
            message.contains("abuse", ignoreCase = true)
    }

    override suspend fun getReceivedEvents(username: String?): Result<List<GitHubEventItem>> {
        val isCurrentUserFeed = username.isNullOrBlank()
        val resolvedLogin =
            runCatching {
                username?.trim()?.takeIf { it.isNotEmpty() }
                    ?: preferences.cachedUserFlow.first()?.login
                    ?: apiService.getAuthenticatedUser().login
            }.getOrElse { error ->
                if (error is CancellationException) throw error
                return Result.failure(error)
            }
        if (resolvedLogin.isBlank()) {
            return validationFailure("Unable to resolve GitHub username")
        }
        return memoryCache
            .getOrFetchResult(
                namespace = "received_events",
                cache = memoryCache.receivedEvents,
                key = resolvedLogin.lowercase(),
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                val items =
                    apiService
                        .getUserReceivedEvents(username = resolvedLogin, perPage = 30)
                        .map { it.toGitHubEventItem() }
                if (isCurrentUserFeed) {
                    followingEventsFlow.value = items
                    homeCacheDao?.let { dao ->
                        withContext(Dispatchers.IO) {
                            val entities = items.mapIndexed { index, item -> item.toFollowingEventEntity(index) }
                            if (entities != dao.getFollowingEventsOnce()) {
                                dao.replaceFollowingEvents(entities)
                            }
                        }
                    }
                }
                items
            }.onFailureLogged("Failed to fetch received events for %s", username)
    }

    override suspend fun getReceivedEventsPaged(
        username: String?,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<GitHubEventItem>> =
        runCatchingLogged(
            "Failed to fetch paged received events for %s (page=%d)",
            username,
            page,
        ) {
            val isCurrentUserFeed = username.isNullOrBlank()
            val resolvedLogin =
                username?.trim()?.takeIf { it.isNotEmpty() }
                    ?: preferences.cachedUserFlow.first()?.login
                    ?: apiService.getAuthenticatedUser().login
            if (resolvedLogin.isBlank()) {
                Timber.w("Validation failed: Unable to resolve GitHub username")
                throw GitHubErrorException(GitHubError.ValidationFailed, "Unable to resolve GitHub username")
            }
            val safePage = page.coerceAtLeast(1)
            val paged =
                apiService
                    .getUserReceivedEventsPaged(
                        username = resolvedLogin,
                        perPage = perPage,
                        page = safePage,
                    ).toPagedResult(
                        page = safePage,
                        perPage = perPage,
                        extractItems = { it },
                        mapItems = { dtos -> dtos.map { it.toGitHubEventItem() } },
                    )
            if (isCurrentUserFeed && safePage == 1) {
                followingEventsFlow.value = paged.items
                homeCacheDao?.let { dao ->
                    withContext(Dispatchers.IO) {
                        val entities = paged.items.mapIndexed { index, item -> item.toFollowingEventEntity(index) }
                        if (entities != dao.getFollowingEventsOnce()) {
                            dao.replaceFollowingEvents(entities)
                        }
                    }
                }
            }
            // GitHub REST API caps received_events at 300 events (10 pages x 30).
            paged.copy(hasNextPage = paged.hasNextPage && (safePage * perPage) < 300)
        }

    override suspend fun getUserGists(
        username: String,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<GistSummary>> {
        val clean = username.trim()
        val safePage = page.coerceAtLeast(1)
        val safePerPage = perPage.coerceIn(1, 100)
        val hasToken = !preferences.getAccessToken().isNullOrBlank()
        val currentLogin = preferences.cachedUserFlow.first()?.login
        val isOwnGists =
            hasToken &&
                !currentLogin.isNullOrBlank() &&
                clean.equals(currentLogin, ignoreCase = true)
        val fetchPage: suspend () -> PagedResult<GistSummary> = {
            val response =
                if (isOwnGists) {
                    apiService.getAuthenticatedUserGists(perPage = safePerPage, page = safePage)
                } else {
                    apiService.getUserGists(username = clean, perPage = safePerPage, page = safePage)
                }
            response.toPagedResult(
                page = safePage,
                perPage = safePerPage,
                extractItems = { it },
                mapItems = { dtos -> dtos.map { it.toGistSummary() } },
            )
        }
        return if (safePage == 1) {
            memoryCache
                .getOrFetchResult(
                    namespace = "user_gists",
                    cache = memoryCache.userGists,
                    key = "${clean.lowercase()}:${if (isOwnGists) "auth" else "public"}:$safePerPage",
                    forceRefresh = httpCacheController.isForceRefreshActive,
                ) {
                    fetchPage()
                }.onFailureLogged("Failed to fetch gists for %s", username)
        } else {
            runCatchingLogged("Failed to fetch gists for %s", username) {
                fetchPage()
            }
        }
    }

    override suspend fun getGistDetail(gistId: String): Result<GistSummary> {
        val clean = gistId.trim()
        return memoryCache
            .getOrFetchResult(
                namespace = "gist_detail",
                cache = memoryCache.gistDetails,
                key = clean,
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                apiService.getGist(clean).toGistSummary()
            }.onFailureLogged("Failed to fetch gist %s", gistId)
    }

    override suspend fun followUser(username: String): Result<Unit> =
        runCatchingLogged("Failed to follow user %s", username) {
            val token = preferences.getAccessToken()
            require(!token.isNullOrBlank()) { "Sign in to GitHub to follow users" }
            val response = apiService.followUser(username.trim())
            if (!response.isSuccessful) {
                error("Failed to follow user (HTTP ${response.code()})")
            }
            invalidateUserCaches(username.trim())
        }

    override suspend fun unfollowUser(username: String): Result<Unit> =
        runCatchingLogged("Failed to unfollow user %s", username) {
            val token = preferences.getAccessToken()
            require(!token.isNullOrBlank()) { "Sign in to GitHub to unfollow users" }
            val response = apiService.unfollowUser(username.trim())
            if (!response.isSuccessful) {
                error("Failed to unfollow user (HTTP ${response.code()})")
            }
            invalidateUserCaches(username.trim())
        }

    override suspend fun createRepository(request: CreateRepoRequest): Result<CreatedRepo> =
        runCatchingLogged("Failed to create repository") {
            val trimmedName = request.name.trim()
            require(trimmedName.isNotEmpty()) { "Repository name is required" }
            val token = preferences.getAccessToken()
            require(!token.isNullOrBlank()) { "Sign in to GitHub to create repositories" }
            val dto =
                apiService.createRepository(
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
        }

    // --- Repository Deep Dive ---

    override suspend fun getRepoBranches(
        owner: String,
        repo: String,
    ): Result<List<RepoBranchItem>> =
        memoryCache
            .getOrFetchResult(
                namespace = "repo_branches",
                cache = memoryCache.repoBranches,
                key = "${owner.lowercase()}/${repo.lowercase()}",
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                apiService
                    .getRepoBranches(owner = owner, repo = repo, perPage = 50)
                    .map { it.toRepoBranchItem() }
            }.onFailureLogged("Failed to fetch branches")

    override suspend fun getRepoTags(
        owner: String,
        repo: String,
    ): Result<List<RepoBranchItem>> =
        memoryCache
            .getOrFetchResult(
                namespace = "repo_tags",
                cache = memoryCache.repoTags,
                key = "${owner.lowercase()}/${repo.lowercase()}",
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                apiService
                    .getRepoTags(owner = owner, repo = repo, perPage = 50)
                    .map { it.toRepoBranchItem() }
            }.onFailureLogged("Failed to fetch tags")

    override suspend fun getCommitDetail(
        owner: String,
        repo: String,
        sha: String,
    ): Result<CommitDetail> =
        memoryCache
            .getOrFetchResult(
                namespace = "commit_detail",
                cache = memoryCache.commitDetails,
                key = "${owner.lowercase()}/${repo.lowercase()}:$sha",
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                val dto = apiService.getRepoCommit(owner = owner, repo = repo, ref = sha)
                withContext(Dispatchers.Default) {
                    CommitDetail(
                        summary = dto.toCommitSummary(),
                        additions = dto.stats?.additions ?: dto.files.sumOf { it.additions },
                        deletions = dto.stats?.deletions ?: dto.files.sumOf { it.deletions },
                        files = dto.files.map { it.toDiffFile(isViewed = false) },
                    )
                }
            }.onFailureLogged("Failed to fetch commit")

    override suspend fun getWorkflowRunJobs(
        owner: String,
        name: String,
        runId: Long,
    ): Result<List<WorkflowJobItem>> =
        runCatchingLogged("Failed to fetch workflow run jobs for run %d", runId) {
            apiService
                .getWorkflowRunJobs(owner = owner, repo = name, runId = runId, perPage = 50)
                .jobs
                .map { it.toWorkflowJobItem() }
        }

    override suspend fun getWorkflowRunAttemptJobs(
        owner: String,
        name: String,
        runId: Long,
        attemptNumber: Int,
    ): Result<List<WorkflowJobItem>> =
        runCatchingLogged(
            "Failed to fetch workflow run jobs for run %d attempt %d",
            runId,
            attemptNumber,
        ) {
            apiService
                .getWorkflowRunAttemptJobs(
                    owner = owner,
                    repo = name,
                    runId = runId,
                    attemptNumber = attemptNumber,
                    perPage = 50,
                ).jobs
                .map { it.toWorkflowJobItem() }
        }

    override suspend fun getWorkflowJobLogs(
        owner: String,
        name: String,
        jobId: Long,
    ): Result<String> =
        runCatchingLogged("Failed to fetch workflow job logs for job %d", jobId) {
            withContext(Dispatchers.IO) {
                apiService.getWorkflowJobLogs(owner = owner, repo = name, jobId = jobId).use { body ->
                    readWorkflowJobLogs(body.byteStream())
                }
            }
        }

    override suspend fun getRepoContributors(
        owner: String,
        repo: String,
    ): Result<List<UserSummary>> =
        memoryCache
            .getOrFetchResult(
                namespace = "repo_contributors",
                cache = memoryCache.repoContributors,
                key = "${owner.lowercase()}/${repo.lowercase()}",
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                apiService
                    .getRepoContributors(owner = owner, repo = repo, perPage = 30)
                    .map { it.toUserSummary() }
            }.onFailureLogged("Failed to fetch contributors")

    override suspend fun getRepoStargazers(
        owner: String,
        repo: String,
    ): Result<List<UserSummary>> =
        memoryCache
            .getOrFetchResult(
                namespace = "repo_stargazers",
                cache = memoryCache.repoStargazers,
                key = "${owner.lowercase()}/${repo.lowercase()}",
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                apiService
                    .getRepoStargazers(owner = owner, repo = repo, perPage = 30)
                    .map { it.toUserSummary() }
            }.onFailureLogged("Failed to fetch stargazers")

    override suspend fun setRepoWatchState(
        owner: String,
        repo: String,
        state: RepoWatchState,
    ): Result<RepoWatchState> =
        runCatchingLogged("Failed to update watch state") {
            val token = preferences.getAccessToken()
            require(!token.isNullOrBlank()) { "Sign in to GitHub to watch repositories" }
            val result =
                when (state) {
                    RepoWatchState.WATCHING -> {
                        apiService
                            .setRepoSubscription(
                                owner = owner,
                                repo = repo,
                                request = GitHubRepoSubscriptionRequestDto(subscribed = true, ignored = false),
                            ).toWatchState()
                    }
                    RepoWatchState.IGNORING -> {
                        apiService
                            .setRepoSubscription(
                                owner = owner,
                                repo = repo,
                                request = GitHubRepoSubscriptionRequestDto(subscribed = false, ignored = true),
                            ).toWatchState()
                    }
                    RepoWatchState.NOT_WATCHING -> {
                        val response = apiService.deleteRepoSubscription(owner = owner, repo = repo)
                        if (!response.isSuccessful && response.code() != 404) {
                            error("Failed to unwatch repository (HTTP ${response.code()})")
                        }
                        RepoWatchState.NOT_WATCHING
                    }
                }
            invalidateRepoCaches(owner, repo)
            result
        }

    override suspend fun forkRepository(
        owner: String,
        repo: String,
    ): Result<RepoSummary> =
        runCatchingLogged("Failed to fork repository") {
            val token = preferences.getAccessToken()
            require(!token.isNullOrBlank()) { "Sign in to GitHub to fork repositories" }
            apiService
                .forkRepository(owner = owner, repo = repo)
                .toSummary(isPinned = false)
                .also { invalidateRepoCaches(owner, repo) }
        }

    override suspend fun getRepoForksPaged(
        owner: String,
        repo: String,
        sort: String,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<RepoSummary>> =
        fetchPagedList(
            page = page,
            perPage = perPage,
            failureMessage = "Failed to fetch forks for %s/%s",
            owner,
            repo,
            request = { safePage ->
                val safeSort =
                    sort.trim().lowercase().takeIf {
                        it == "newest" || it == "oldest" || it == "stargazers" || it == "watchers"
                    } ?: "newest"
                apiService.getRepoForks(
                    owner = owner,
                    repo = repo,
                    sort = safeSort,
                    perPage = perPage,
                    page = safePage,
                )
            },
            mapItems = { dtos -> dtos.map { it.toSummary(isPinned = false) } },
        )

    override suspend fun getRepoIssues(
        owner: String,
        repo: String,
        state: String,
        includePullRequests: Boolean,
    ): Result<List<IssueSummary>> =
        memoryCache
            .getOrFetchResult(
                namespace = "repo_issues",
                cache = memoryCache.repoIssues,
                key = "${owner.lowercase()}/${repo.lowercase()}:${state.lowercase()}:$includePullRequests",
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                apiService
                    .getRepoIssues(owner = owner, repo = repo, state = state, perPage = 30)
                    .filter { includePullRequests || it.pullRequest == null }
                    .map { it.toIssueSummary(owner = owner, repo = repo) }
            }.onFailureLogged("Failed to fetch issues")

    // --- Issues & PR Write Actions ---

    override suspend fun getIssueDetail(
        owner: String,
        repo: String,
        number: Int,
    ): Result<IssueDetail> {
        val forceRefresh = httpCacheController.isForceRefreshActive
        return memoryCache
            .getOrFetchResult(
                namespace = "issue_detail",
                cache = memoryCache.issueDetails,
                key = "${owner.lowercase()}/${repo.lowercase()}#$number",
                forceRefresh = forceRefresh,
            ) {
                coroutineScope {
                    val issueDeferred = async { apiService.getIssue(owner = owner, repo = repo, issueNumber = number) }
                    val permissionsDeferred =
                        async {
                            resolveRepoPermissions(owner = owner, repo = repo, forceRefresh = forceRefresh)
                        }
                    val viewerLoginDeferred =
                        async {
                            runCatchingCancellable { preferences.cachedUserFlow.first()?.login }
                                .getOrNull()
                        }
                    val isPinnedDeferred =
                        async {
                            fetchIssueIsPinned(owner = owner, repo = repo, number = number)
                        }
                    val issueDto = issueDeferred.await()
                    val repoPermissions = permissionsDeferred.await()
                    val viewerLogin = viewerLoginDeferred.await()
                    val isPinned = if (issueDto.pullRequest != null) false else isPinnedDeferred.await()
                    issueDto
                        .toIssueDetail(
                            owner = owner,
                            repo = repo,
                            comments = emptyList(),
                            repoPermissions = repoPermissions,
                            viewerLogin = viewerLogin,
                        ).copy(isPinned = isPinned)
                }
            }.onFailureLogged("Failed to fetch issue detail #%d", number)
    }

    override suspend fun getRepoPinnedIssues(
        owner: String,
        repo: String,
    ): Result<List<IssueSummary>> =
        runCatchingLogged("Failed to fetch pinned issues for %s/%s", owner, repo) {
            val token = preferences.getAccessToken()
            if (token.isNullOrBlank()) {
                emptyList()
            } else {
                val response =
                    executeGraphQlChecked(
                        query = GRAPHQL_FETCH_REPO_PINNED_ISSUES,
                        variables =
                            buildJsonObject {
                                put("owner", owner.trim())
                                put("repo", repo.trim())
                            },
                    )
                response.parseRepoPinnedIssues(owner = owner.trim(), repo = repo.trim())
            }
        }

    override suspend fun pinIssue(
        owner: String,
        repo: String,
        number: Int,
        issueNodeId: String?,
    ): Result<Unit> =
        runCatchingLogged("Failed to pin %s/%s#%d", owner, repo, number) {
            requireSignedIn("pin issues")
            val resolvedNodeId =
                resolveIssueNodeId(owner = owner, repo = repo, number = number, knownNodeId = issueNodeId)
            executeGraphQlChecked(
                query = GRAPHQL_PIN_ISSUE,
                variables =
                    buildJsonObject {
                        put("issueId", resolvedNodeId)
                    },
            )
            invalidateIssueAndPrCache(owner, repo, number)
        }

    override suspend fun unpinIssue(
        owner: String,
        repo: String,
        number: Int,
        issueNodeId: String?,
    ): Result<Unit> =
        runCatchingLogged("Failed to unpin %s/%s#%d", owner, repo, number) {
            requireSignedIn("unpin issues")
            val resolvedNodeId =
                resolveIssueNodeId(owner = owner, repo = repo, number = number, knownNodeId = issueNodeId)
            executeGraphQlChecked(
                query = GRAPHQL_UNPIN_ISSUE,
                variables =
                    buildJsonObject {
                        put("issueId", resolvedNodeId)
                    },
            )
            invalidateIssueAndPrCache(owner, repo, number)
        }

    override suspend fun getTransferableRepos(
        owner: String,
        currentRepo: String,
    ): Result<List<TransferableRepo>> =
        runCatchingLogged("Failed to load transferable repositories for %s", owner) {
            requireSignedIn("transfer issues")
            val cleanOwner = owner.trim()
            val cleanCurrentRepo = currentRepo.trim()
            val response =
                executeGraphQlChecked(
                    query = GRAPHQL_FETCH_TRANSFERABLE_REPOS,
                    variables =
                        buildJsonObject {
                            put("owner", cleanOwner)
                        },
                )
            response.parseTransferableRepos(owner = cleanOwner, currentRepo = cleanCurrentRepo)
        }

    override suspend fun transferIssue(
        owner: String,
        repo: String,
        number: Int,
        issueNodeId: String?,
        targetRepositoryId: String,
        createLabelsIfMissing: Boolean,
    ): Result<TransferredIssue> =
        runCatchingLogged("Failed to transfer %s/%s#%d", owner, repo, number) {
            requireSignedIn("transfer issues")
            val cleanTargetId = targetRepositoryId.trim()
            require(cleanTargetId.isNotEmpty()) { "Target repository ID cannot be empty" }
            val resolvedNodeId =
                resolveIssueNodeId(owner = owner, repo = repo, number = number, knownNodeId = issueNodeId)
            val response =
                executeGraphQlChecked(
                    query = GRAPHQL_TRANSFER_ISSUE,
                    variables =
                        buildJsonObject {
                            put("issueId", resolvedNodeId)
                            put("repositoryId", cleanTargetId)
                            put("createLabelsIfMissing", createLabelsIfMissing)
                        },
                )
            val transferred =
                response.parseTransferredIssue()
                    ?: throw GitHubErrorException(
                        GitHubError.ServerUnavailable,
                        "Unable to parse transferred issue response",
                    )
            invalidateIssueAndPrCache(owner, repo, number)
            transferred
        }

    private suspend fun fetchIssueIsPinned(
        owner: String,
        repo: String,
        number: Int,
    ): Boolean =
        runCatchingCancellable {
            val token = preferences.getAccessToken()
            if (token.isNullOrBlank()) {
                false
            } else {
                executeGraphQlChecked(
                    query = GRAPHQL_FETCH_ISSUE_PIN_STATE,
                    variables =
                        buildJsonObject {
                            put("owner", owner.trim())
                            put("repo", repo.trim())
                            put("number", number)
                        },
                ).parseIssueIsPinned()
            }
        }.getOrDefault(false)

    private suspend fun resolveIssueNodeId(
        owner: String,
        repo: String,
        number: Int,
        knownNodeId: String?,
    ): String {
        val trimmed = knownNodeId?.trim()?.takeIf { it.isNotEmpty() }
        if (trimmed != null) return trimmed
        val response =
            executeGraphQlChecked(
                query = GRAPHQL_FETCH_ISSUE_NODE_ID,
                variables =
                    buildJsonObject {
                        put("owner", owner.trim())
                        put("repo", repo.trim())
                        put("number", number)
                    },
            )
        return response.parseIssueNodeId()
            ?: throw GitHubErrorException(
                GitHubError.NotFound,
                "Issue #$number is missing node ID",
            )
    }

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
    ): Result<IssueDetail> =
        runCatchingLogged("Failed to update issue #%d", number) {
            val token = preferences.getAccessToken()
            require(!token.isNullOrBlank()) { "Sign in to GitHub to update issues" }
            val updatedDto =
                apiService.updateIssue(
                    owner = owner,
                    repo = repo,
                    issueNumber = number,
                    request =
                        GitHubUpdateIssueRequestDto(
                            title = title?.trim(),
                            body = body,
                            state = state?.lowercase(),
                            stateReason = stateReason?.lowercase(),
                            assignees = assignees,
                            milestone = milestone,
                        ),
                )
            val cacheKey = "${owner.lowercase()}/${repo.lowercase()}#$number"
            val staleCached = memoryCache.issueDetails.getStale(cacheKey)
            val cachedComments = staleCached?.comments.orEmpty()
            val updatedDetail =
                updatedDto
                    .toIssueDetail(
                        owner = owner,
                        repo = repo,
                        comments = cachedComments,
                        viewerCanEditOverride = true,
                    ).copy(isPinned = staleCached?.isPinned == true)
            memoryCache.issueDetails.put(cacheKey, updatedDetail)
            updatedDetail
        }

    override suspend fun postIssueComment(
        owner: String,
        repo: String,
        number: Int,
        body: String,
    ): Result<TimelineComment> =
        runCatchingLogged("Failed to post comment on issue #%d", number) {
            val trimmed = body.trim()
            require(trimmed.isNotEmpty()) { "Comment cannot be empty" }
            val token = preferences.getAccessToken()
            require(!token.isNullOrBlank()) { "Sign in to GitHub to post comments" }
            try {
                executePostIssueCommentRemote(
                    owner = owner,
                    repo = repo,
                    number = number,
                    trimmedBody = trimmed,
                )
            } catch (error: Throwable) {
                if (error is CancellationException) throw error
                if (offlinePendingActionDao != null && GitHubErrorFormatter.isTransientNetworkFailure(error)) {
                    enqueueIssueCommentAction(
                        owner = owner,
                        repo = repo,
                        number = number,
                        body = trimmed,
                    )
                    throw OfflineActionQueuedException(
                        actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                        isTimeout = GitHubErrorFormatter.isTimeoutFailure(error),
                    )
                }
                throw error
            }
        }

    override suspend fun getIssueReactions(
        owner: String,
        repo: String,
        number: Int,
    ): Result<List<CommentReaction>> =
        runCatchingLogged("Failed to fetch reactions for #%d", number) {
            apiService
                .getIssueReactions(
                    owner = owner,
                    repo = repo,
                    issueNumber = number,
                    perPage = 100,
                ).map { it.toCommentReaction() }
        }

    override suspend fun toggleIssueReaction(
        owner: String,
        repo: String,
        number: Int,
        content: String,
    ): Result<Boolean> =
        runCatching {
            val trimmed = content.trim()
            require(trimmed.isNotEmpty()) { "Reaction content cannot be empty" }
            requireSignedIn("react to issues")
            toggleReactionCreateFirst(
                createReaction = {
                    apiService.createIssueReaction(
                        owner = owner,
                        repo = repo,
                        issueNumber = number,
                        request = GitHubCreateReactionRequestDto(content = trimmed),
                    )
                },
                deleteReaction = { reactionId ->
                    apiService.deleteIssueReaction(
                        owner = owner,
                        repo = repo,
                        issueNumber = number,
                        reactionId = reactionId,
                    )
                },
            )
        }.onFailure { error ->
            if (error is CancellationException) throw error
            Timber.w(error, "Failed to toggle reaction on #%d", number)
        }

    override suspend fun updatePullRequest(
        repoFullName: String,
        prNumber: Int,
        title: String?,
        body: String?,
        state: String?,
    ): Result<PullRequestDetail> =
        runCatchingLogged("Failed to update PR") {
            val (owner, repo) =
                splitRepoFullName(repoFullName)
                    ?: error("Invalid repository name: $repoFullName")
            val token = preferences.getAccessToken()
            require(!token.isNullOrBlank()) { "Sign in to GitHub to update pull requests" }
            val updatedDto =
                apiService.updatePullRequest(
                    owner = owner,
                    repo = repo,
                    pullNumber = prNumber,
                    request =
                        GitHubUpdatePullRequestRequestDto(
                            title = title?.trim(),
                            body = body,
                            state = state?.lowercase(),
                        ),
                )
            val key = prCacheKey("$owner/$repo", prNumber)
            val cached = prDetailsCache.value[key]
            val (repoPermissions, viewerLogin) =
                coroutineScope {
                    val permissionsDeferred =
                        async {
                            resolveRepoPermissions(owner = owner, repo = repo, forceRefresh = false)
                        }
                    val viewerDeferred =
                        async {
                            runCatchingCancellable { preferences.cachedUserFlow.first()?.login }
                                .getOrNull()
                        }
                    permissionsDeferred.await() to viewerDeferred.await()
                }
            val detail =
                updatedDto.toPullRequestDetail(
                    repoFullName = "$owner/$repo",
                    comments = cached?.comments.orEmpty(),
                    checks = cached?.checks ?: PrCheckSummary(passed = 0, total = 0, status = CheckStatus.PENDING),
                    repoPermissions = repoPermissions,
                    viewerLogin = viewerLogin,
                )
            putPrDetailCached(key, detail)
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
        }

    override suspend fun getPullRequestCommits(
        repoFullName: String,
        prNumber: Int,
    ): Result<List<CommitSummary>> =
        runCatchingLogged("Failed to fetch commits for PR") {
            val (owner, repo) =
                splitRepoFullName(repoFullName)
                    ?: error("Invalid repository name: $repoFullName")
            apiService
                .getPullRequestCommits(owner = owner, repo = repo, pullNumber = prNumber, perPage = 50)
                .map { it.toCommitSummary() }
        }

    override suspend fun muteNotificationThreads(threadIds: List<String>): NotificationBatchResult =
        executeRemoteNotificationBatch(
            ids = threadIds,
            remoteAction = { id ->
                val response =
                    apiService.setNotificationThreadSubscription(
                        threadId = id,
                        request = GitHubThreadSubscriptionRequestDto(ignored = true),
                    )
                if (!response.isSuccessful) {
                    error("Failed to mute notification thread (HTTP ${response.code()})")
                }
            },
            localBatchPersist = { succeededIds -> notificationDao.markDoneBatch(succeededIds) },
            errorLogLabel = "mute",
        )

    // --- Triage Metadata & PR Draft / Review Threads ---

    override suspend fun getRepoLabels(
        owner: String,
        repo: String,
    ): Result<List<RepoLabel>> {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        return memoryCache
            .getOrFetchResult(
                namespace = "repo_labels",
                cache = memoryCache.repoLabels,
                key = "${cleanOwner.lowercase()}/${cleanRepo.lowercase()}",
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                apiService
                    .getRepoLabels(owner = cleanOwner, repo = cleanRepo, perPage = 100)
                    .map { it.toRepoLabel() }
            }.onFailureLogged("Failed to fetch labels")
    }

    override suspend fun getRepoAssignees(
        owner: String,
        repo: String,
    ): Result<List<SimpleUser>> {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        return memoryCache
            .getOrFetchResult(
                namespace = "repo_assignees",
                cache = memoryCache.repoAssignees,
                key = "${cleanOwner.lowercase()}/${cleanRepo.lowercase()}",
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                apiService
                    .getRepoAssignees(owner = cleanOwner, repo = cleanRepo, perPage = 100)
                    .map { it.toSimpleUser() }
            }.onFailureLogged("Failed to fetch assignees")
    }

    override suspend fun getRepoMilestones(
        owner: String,
        repo: String,
        state: String,
    ): Result<List<RepoMilestone>> {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        val cleanState = state.trim().lowercase()
        return memoryCache
            .getOrFetchResult(
                namespace = "repo_milestones",
                cache = memoryCache.repoMilestones,
                key = "${cleanOwner.lowercase()}/${cleanRepo.lowercase()}:$cleanState",
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                apiService
                    .getRepoMilestones(owner = cleanOwner, repo = cleanRepo, state = state, perPage = 100)
                    .map { it.toRepoMilestone() }
            }.onFailureLogged("Failed to fetch milestones")
    }

    override suspend fun setIssueLabels(
        owner: String,
        repo: String,
        number: Int,
        labels: List<String>,
    ): Result<List<RepoLabel>> =
        runCatchingLogged("Failed to set labels on #%d", number) {
            requireSignedIn("update labels")
            apiService
                .setIssueLabels(
                    owner = owner,
                    repo = repo,
                    issueNumber = number,
                    request = GitHubSetLabelsRequestDto(labels = labels),
                ).map { it.toRepoLabel() }
        }

    override suspend fun setIssueAssignees(
        owner: String,
        repo: String,
        number: Int,
        assignees: List<String>,
    ): Result<IssueDetail> =
        runCatchingLogged("Failed to set assignees on #%d", number) {
            requireSignedIn("update assignees")
            val updatedDto =
                apiService.updateIssueAssignees(
                    owner = owner,
                    repo = repo,
                    issueNumber = number,
                    request = GitHubUpdateIssueAssigneesRequestDto(assignees = assignees),
                )
            updatedDto.toIssueDetail(owner = owner, repo = repo, viewerCanEditOverride = true)
        }

    override suspend fun setIssueMilestone(
        owner: String,
        repo: String,
        number: Int,
        milestoneNumber: Int?,
    ): Result<IssueDetail> =
        runCatchingLogged("Failed to set milestone on #%d", number) {
            requireSignedIn("update milestone")
            val updatedDto =
                apiService.updateIssueMilestone(
                    owner = owner,
                    repo = repo,
                    issueNumber = number,
                    request = GitHubUpdateIssueMilestoneRequestDto(milestone = milestoneNumber),
                )
            updatedDto.toIssueDetail(owner = owner, repo = repo, viewerCanEditOverride = true)
        }

    override suspend fun requestPullRequestReviewers(
        owner: String,
        repo: String,
        pullNumber: Int,
        reviewers: List<String>,
        teamReviewers: List<String>,
    ): Result<Unit> =
        runCatchingLogged("Failed to request reviewers on #%d", pullNumber) {
            requireSignedIn("request reviewers")
            val cleanedReviewers = reviewers.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val cleanedTeams = teamReviewers.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (cleanedReviewers.isEmpty() && cleanedTeams.isEmpty()) return@runCatchingLogged
            apiService.requestPullRequestReviewers(
                owner = owner,
                repo = repo,
                pullNumber = pullNumber,
                request =
                    GitHubRequestedReviewersRequestDto(
                        reviewers = cleanedReviewers,
                        teamReviewers = cleanedTeams,
                    ),
            )
        }

    override suspend fun removePullRequestReviewers(
        owner: String,
        repo: String,
        pullNumber: Int,
        reviewers: List<String>,
        teamReviewers: List<String>,
    ): Result<Unit> =
        runCatchingLogged("Failed to remove reviewers on #%d", pullNumber) {
            requireSignedIn("remove reviewers")
            val cleanedReviewers = reviewers.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val cleanedTeams = teamReviewers.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (cleanedReviewers.isEmpty() && cleanedTeams.isEmpty()) return@runCatchingLogged
            apiService.removePullRequestReviewers(
                owner = owner,
                repo = repo,
                pullNumber = pullNumber,
                request =
                    GitHubRequestedReviewersRequestDto(
                        reviewers = cleanedReviewers,
                        teamReviewers = cleanedTeams,
                    ),
            )
        }

    override suspend fun updatePullRequestBranch(
        owner: String,
        repo: String,
        pullNumber: Int,
        expectedHeadSha: String?,
    ): Result<Unit> =
        runCatchingLogged("Failed to update branch on #%d", pullNumber) {
            requireSignedIn("update pull request branch")
            val cleanSha = expectedHeadSha?.trim()?.takeIf { it.isNotEmpty() }
            apiService.updatePullRequestBranch(
                owner = owner,
                repo = repo,
                pullNumber = pullNumber,
                request = GitHubUpdateBranchRequestDto(expectedHeadSha = cleanSha),
            )
        }

    override suspend fun markPullRequestReadyForReview(pullRequestNodeId: String): Result<Unit> =
        runCatchingLogged("Failed to mark PR %s ready for review", pullRequestNodeId) {
            requireSignedIn("mark pull request ready for review")
            require(pullRequestNodeId.isNotBlank()) { "Pull request node ID is required" }
            executeGraphQlChecked(
                query = GRAPHQL_MARK_PR_READY_FOR_REVIEW,
                variables = buildJsonObject { put("pullRequestId", pullRequestNodeId) },
            )
        }

    override suspend fun convertPullRequestToDraft(pullRequestNodeId: String): Result<Unit> =
        runCatchingLogged("Failed to convert PR %s to draft", pullRequestNodeId) {
            requireSignedIn("convert pull request to draft")
            require(pullRequestNodeId.isNotBlank()) { "Pull request node ID is required" }
            executeGraphQlChecked(
                query = GRAPHQL_CONVERT_PR_TO_DRAFT,
                variables = buildJsonObject { put("pullRequestId", pullRequestNodeId) },
            )
        }

    override suspend fun getPullRequestReviewThreads(
        owner: String,
        repo: String,
        number: Int,
    ): Result<List<PullRequestReviewThread>> {
        val key = prCacheKey("$owner/$repo", number)
        return memoryCache
            .getOrFetchResult(
                namespace = "pr_review_threads",
                cache = memoryCache.prReviewThreads,
                key = key,
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                val response =
                    executeGraphQlChecked(
                        query = GRAPHQL_FETCH_PR_REVIEW_THREADS,
                        variables = prGraphQlVariables(owner, repo, number),
                    )
                response.parsePullRequestReviewThreads()
            }.onFailureLogged("Failed to fetch review threads for #%d", number)
    }

    override suspend fun getUserContributionCalendar(username: String): Result<ContributionCalendar> {
        val clean = username.trim()
        if (clean.isEmpty()) return validationFailure("Username is required")
        return memoryCache
            .getOrFetchResult(
                namespace = "contrib_calendar",
                cache = memoryCache.contributionCalendars,
                key = clean.lowercase(),
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                val response =
                    executeGraphQlChecked(
                        query = GRAPHQL_FETCH_CONTRIBUTION_CALENDAR,
                        variables = buildJsonObject { put("login", clean) },
                    )
                response.parseContributionCalendar()
            }.onFailureLogged("Failed to fetch contribution calendar for %s", username)
    }

    override suspend fun getUserPinnedRepos(username: String): Result<List<RepoSummary>> {
        val clean = username.trim()
        if (clean.isEmpty()) return validationFailure("Username is required")
        return memoryCache
            .getOrFetchResult(
                namespace = "user_pinned_repos",
                cache = memoryCache.userPinnedRepos,
                key = clean.lowercase(),
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                val response =
                    executeGraphQlChecked(
                        query = GRAPHQL_FETCH_PINNED_REPOS,
                        variables = buildJsonObject { put("login", clean) },
                    )
                response.parsePinnedRepos()
            }.onFailureLogged("Failed to fetch pinned repositories for %s", username)
    }

    override suspend fun resolveReviewThread(threadId: String): Result<Unit> =
        runCatchingLogged("Failed to resolve review thread %s", threadId) {
            requireSignedIn("resolve review thread")
            require(threadId.isNotBlank()) { "Review thread ID is required" }
            executeGraphQlChecked(
                query = GRAPHQL_RESOLVE_REVIEW_THREAD,
                variables = buildJsonObject { put("threadId", threadId) },
            )
            memoryCache.prReviewThreads.invalidateWhere { _, threads ->
                threads.any { it.threadId == threadId }
            }
        }

    override suspend fun unresolveReviewThread(threadId: String): Result<Unit> =
        runCatchingLogged("Failed to unresolve review thread %s", threadId) {
            requireSignedIn("unresolve review thread")
            require(threadId.isNotBlank()) { "Review thread ID is required" }
            executeGraphQlChecked(
                query = GRAPHQL_UNRESOLVE_REVIEW_THREAD,
                variables = buildJsonObject { put("threadId", threadId) },
            )
            memoryCache.prReviewThreads.invalidateWhere { _, threads ->
                threads.any { it.threadId == threadId }
            }
        }

    override suspend fun getThreadSubscription(
        owner: String,
        repo: String,
        number: Int,
        isPullRequest: Boolean,
    ): Result<ThreadSubscriptionStatus> {
        val guardResult =
            runCatching {
                requireSignedIn("load thread subscription")
                require(owner.isNotBlank() && repo.isNotBlank() && number > 0) {
                    "Valid repository and thread number are required"
                }
            }
        guardResult.exceptionOrNull()?.let { error ->
            return Result
                .failure<ThreadSubscriptionStatus>(error)
                .onFailureLogged("Failed to fetch thread subscription for %s/%s#%d", owner, repo, number)
        }
        val key = threadSubscriptionCacheKey(owner, repo, number, isPullRequest)
        return memoryCache
            .getOrFetchResult(
                namespace = "thread_subscription",
                cache = memoryCache.prThreadSubscriptions,
                key = key,
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                val response =
                    executeGraphQlChecked(
                        query = if (isPullRequest) GRAPHQL_FETCH_PR_SUBSCRIPTION else GRAPHQL_FETCH_ISSUE_SUBSCRIPTION,
                        variables = prGraphQlVariables(owner, repo, number),
                    )
                response.parseThreadSubscriptionStatus(isPullRequest = isPullRequest)
            }.onFailureLogged("Failed to fetch thread subscription for %s/%s#%d", owner, repo, number)
    }

    override suspend fun updateThreadSubscription(
        subscribableId: String,
        state: ThreadSubscriptionState,
    ): Result<ThreadSubscriptionState> =
        runCatchingLogged("Failed to update thread subscription %s to %s", subscribableId, state.name) {
            requireSignedIn("update thread subscription")
            require(subscribableId.isNotBlank()) { "Subscribable node ID is required" }
            val response =
                executeGraphQlChecked(
                    query = GRAPHQL_UPDATE_THREAD_SUBSCRIPTION,
                    variables =
                        buildJsonObject {
                            put("subscribableId", subscribableId)
                            put("state", state.name)
                        },
                )
            val updatedState = response.parseUpdatedThreadSubscriptionState() ?: state
            val matchedPrKey =
                prDetailsCache.value.entries
                    .firstOrNull { it.value.nodeId == subscribableId }
                    ?.key
            if (matchedPrKey != null) {
                memoryCache.prThreadSubscriptions.invalidate(matchedPrKey)
            } else {
                memoryCache.prThreadSubscriptions.clear()
            }
            updatedState
        }

    override suspend fun getPullRequestDetailExtras(
        owner: String,
        repo: String,
        number: Int,
    ): Result<PullRequestDetailExtras> {
        val key = prCacheKey("$owner/$repo", number)
        val forceRefresh = httpCacheController.isForceRefreshActive
        return when {
            preferences.getAccessToken().isNullOrBlank() -> {
                pendingReviewsFlow.update { it + (key to null) }
                Result.success(PullRequestDetailExtras(subscription = null, pendingReview = null))
            }
            owner.isBlank() || repo.isBlank() || number <= 0 ->
                validationFailure("Valid repository and pull request number are required")
            else ->
                readFreshPrDetailExtrasOrReusePending(owner, repo, number, key, forceRefresh)
                    ?: fetchPrDetailExtrasNetwork(owner, repo, number, key, forceRefresh)
        }
    }

    override suspend fun getPullRequestDiffReviewMetadata(
        owner: String,
        repo: String,
        number: Int,
    ): Result<PullRequestDiffReviewMetadata> {
        val key = prCacheKey("$owner/$repo", number)
        val forceRefresh = httpCacheController.isForceRefreshActive
        return if (preferences.getAccessToken().isNullOrBlank()) {
            pendingReviewsFlow.update { it + (key to null) }
            getPullRequestReviewThreads(owner, repo, number).map { threads ->
                PullRequestDiffReviewMetadata(reviewThreads = threads, pendingReview = null)
            }
        } else {
            readFreshPrDiffMetadataOrReusePending(owner, repo, number, key, forceRefresh)
                ?: fetchPrDiffReviewMetadataNetwork(owner, repo, number, key, forceRefresh)
        }
    }

    override suspend fun getIssueRelationships(
        owner: String,
        repo: String,
        number: Int,
        first: Int,
    ): Result<IssueRelationships> {
        val hasInvalidTarget = owner.isBlank() || repo.isBlank() || number <= 0
        return when {
            preferences.getAccessToken().isNullOrBlank() -> Result.success(IssueRelationships())
            hasInvalidTarget ->
                validationFailure("Valid repository and issue number are required")
            else -> {
                val key = prCacheKey("$owner/$repo", number)
                val forceRefresh = httpCacheController.isForceRefreshActive
                val pageSize = first.coerceIn(1, MAX_SUB_ISSUES_PAGE_SIZE)
                memoryCache.getOrFetchResult(
                    namespace = "issue_relationships",
                    cache = memoryCache.issueRelationships,
                    key = key,
                    forceRefresh = forceRefresh,
                ) {
                    val response =
                        executeGraphQlChecked(
                            query = GRAPHQL_FETCH_ISSUE_RELATIONSHIPS,
                            variables =
                                buildJsonObject {
                                    put("owner", owner)
                                    put("repo", repo)
                                    put("number", number)
                                    put("subIssuesFirst", pageSize)
                                },
                        )
                    response.parseIssueRelationships(defaultRepoFullName = "$owner/$repo")
                }
            }
        }
    }

    override suspend fun getMoreIssueSubIssues(
        owner: String,
        repo: String,
        number: Int,
        after: String,
        first: Int,
    ): Result<CursorPagedResult<LinkedIssueSummary>> {
        val hasInvalidTarget = owner.isBlank() || repo.isBlank() || number <= 0
        return when {
            preferences.getAccessToken().isNullOrBlank() ->
                Result.success(CursorPagedResult(items = emptyList(), hasNextPage = false))
            hasInvalidTarget || after.isBlank() ->
                validationFailure("Valid repository, issue number, and cursor are required")
            else -> {
                val key = prCacheKey("$owner/$repo", number)
                val pageSize = first.coerceIn(1, MAX_SUB_ISSUES_PAGE_SIZE)
                val startGen = memoryCache.currentGeneration
                runCatching {
                    val response =
                        executeGraphQlChecked(
                            query = GRAPHQL_FETCH_ISSUE_SUB_ISSUES_PAGE,
                            variables =
                                buildJsonObject {
                                    put("owner", owner)
                                    put("repo", repo)
                                    put("number", number)
                                    put("first", pageSize)
                                    put("after", after)
                                },
                        )
                    val page = response.parseIssueSubIssuesPage(defaultRepoFullName = "$owner/$repo")
                    if (memoryCache.currentGeneration == startGen) {
                        val cached = memoryCache.issueRelationships.getStale(key)
                        if (cached != null) {
                            val mergedSubIssues = mergeLinkedIssues(cached.subIssues, page.items)
                            memoryCache.issueRelationships.put(
                                key,
                                cached.copy(
                                    subIssues = mergedSubIssues,
                                    subIssuesHasNextPage = page.hasNextPage,
                                    subIssuesEndCursor = page.endCursor,
                                ),
                            )
                        }
                    }
                    page
                }.onFailure { error ->
                    if (error is CancellationException) throw error
                    Timber.w(error, "Failed to load more sub-issues for %s/%s#%d", owner, repo, number)
                }
            }
        }
    }

    override suspend fun getPullRequestRelationships(
        owner: String,
        repo: String,
        number: Int,
    ): Result<PullRequestRelationships> {
        val hasInvalidTarget = owner.isBlank() || repo.isBlank() || number <= 0
        return when {
            preferences.getAccessToken().isNullOrBlank() -> Result.success(PullRequestRelationships())
            hasInvalidTarget ->
                validationFailure("Valid repository and pull request number are required")
            else -> {
                val key = prCacheKey("$owner/$repo", number)
                val forceRefresh = httpCacheController.isForceRefreshActive
                memoryCache.getOrFetchResult(
                    namespace = "pr_relationships",
                    cache = memoryCache.prRelationships,
                    key = key,
                    forceRefresh = forceRefresh,
                ) {
                    val response =
                        executeGraphQlChecked(
                            query = GRAPHQL_FETCH_PR_RELATIONSHIPS,
                            variables = prGraphQlVariables(owner, repo, number),
                        )
                    response.parsePullRequestRelationships(defaultRepoFullName = "$owner/$repo")
                }
            }
        }
    }

    private suspend fun readFreshPrDetailExtrasOrReusePending(
        owner: String,
        repo: String,
        number: Int,
        key: String,
        forceRefresh: Boolean,
    ): Result<PullRequestDetailExtras>? {
        if (forceRefresh) return null
        val fresh = readFreshPrDetailExtras(key)
        val cachedPending = if (fresh == null) memoryCache.prPendingReviews.getFresh(key) else null
        return when {
            fresh != null -> Result.success(fresh)
            cachedPending != null ->
                getThreadSubscription(owner, repo, number, isPullRequest = true).map { subscription ->
                    pendingReviewsFlow.update { it + (key to cachedPending.review) }
                    PullRequestDetailExtras(subscription = subscription, pendingReview = cachedPending.review)
                }
            else -> null
        }
    }

    private suspend fun readFreshPrDiffMetadataOrReusePending(
        owner: String,
        repo: String,
        number: Int,
        key: String,
        forceRefresh: Boolean,
    ): Result<PullRequestDiffReviewMetadata>? {
        if (forceRefresh) return null
        val fresh = readFreshPrDiffReviewMetadata(key)
        val cachedPending = if (fresh == null) memoryCache.prPendingReviews.getFresh(key) else null
        return when {
            fresh != null -> Result.success(fresh)
            cachedPending != null ->
                getPullRequestReviewThreads(owner, repo, number).map { threads ->
                    pendingReviewsFlow.update { it + (key to cachedPending.review) }
                    PullRequestDiffReviewMetadata(reviewThreads = threads, pendingReview = cachedPending.review)
                }
            else -> null
        }
    }

    private fun readFreshPrDetailExtras(key: String): PullRequestDetailExtras? {
        val cachedSub = memoryCache.prThreadSubscriptions.getFresh(key)
        val cachedPending = memoryCache.prPendingReviews.getFresh(key)
        return if (cachedSub != null && cachedPending != null) {
            pendingReviewsFlow.update { it + (key to cachedPending.review) }
            PullRequestDetailExtras(subscription = cachedSub, pendingReview = cachedPending.review)
        } else {
            null
        }
    }

    private suspend fun fetchPrDetailExtrasNetwork(
        owner: String,
        repo: String,
        number: Int,
        key: String,
        forceRefresh: Boolean,
    ): Result<PullRequestDetailExtras> {
        val staleSub = if (!forceRefresh) memoryCache.prThreadSubscriptions.getStale(key) else null
        val stalePending = if (!forceRefresh) memoryCache.prPendingReviews.getStale(key) else null
        val startGen = memoryCache.currentGeneration
        return runCatching {
            memoryCache.runSingleFlight("pr_detail_extras", key) {
                if (!forceRefresh && memoryCache.currentGeneration == startGen) {
                    readFreshPrDetailExtras(key)?.let { return@runSingleFlight it }
                }
                val cachedLogin = preferences.cachedUserFlow.first()?.login
                val response =
                    executeGraphQlChecked(
                        query = GRAPHQL_FETCH_PR_DETAIL_EXTRAS,
                        variables = prGraphQlVariables(owner, repo, number),
                    )
                val subscription = response.parseThreadSubscriptionStatus(isPullRequest = true)
                val pending = response.parsePendingPullRequestReview(viewerLogin = cachedLogin)
                if (memoryCache.currentGeneration == startGen) {
                    memoryCache.prThreadSubscriptions.put(key, subscription)
                    memoryCache.prPendingReviews.put(key, CachedPendingPullRequestReview(pending))
                    pendingReviewsFlow.update { it + (key to pending) }
                }
                PullRequestDetailExtras(subscription = subscription, pendingReview = pending)
            }
        }.recoverCatching { error ->
            if (error is CancellationException) throw error
            Timber.w(error, "Failed to fetch PR detail extras for %s/%s#%d", owner, repo, number)
            val canUseStale = !forceRefresh && memoryCache.currentGeneration == startGen
            if (canUseStale && staleSub != null && stalePending != null) {
                PullRequestDetailExtras(subscription = staleSub, pendingReview = stalePending.review)
            } else {
                throw error
            }
        }
    }

    private fun readFreshPrDiffReviewMetadata(key: String): PullRequestDiffReviewMetadata? {
        val cachedThreads = memoryCache.prReviewThreads.getFresh(key)
        val cachedPending = memoryCache.prPendingReviews.getFresh(key)
        return if (cachedThreads != null && cachedPending != null) {
            pendingReviewsFlow.update { it + (key to cachedPending.review) }
            PullRequestDiffReviewMetadata(reviewThreads = cachedThreads, pendingReview = cachedPending.review)
        } else {
            null
        }
    }

    private suspend fun fetchPrDiffReviewMetadataNetwork(
        owner: String,
        repo: String,
        number: Int,
        key: String,
        forceRefresh: Boolean,
    ): Result<PullRequestDiffReviewMetadata> {
        val staleThreads = if (!forceRefresh) memoryCache.prReviewThreads.getStale(key) else null
        val stalePending = if (!forceRefresh) memoryCache.prPendingReviews.getStale(key) else null
        val startGen = memoryCache.currentGeneration
        return runCatching {
            memoryCache.runSingleFlight("pr_diff_review_metadata", key) {
                if (!forceRefresh && memoryCache.currentGeneration == startGen) {
                    readFreshPrDiffReviewMetadata(key)?.let { return@runSingleFlight it }
                }
                val cachedLogin = preferences.cachedUserFlow.first()?.login
                val response =
                    executeGraphQlChecked(
                        query = GRAPHQL_FETCH_PR_DIFF_REVIEW_METADATA,
                        variables = prGraphQlVariables(owner, repo, number),
                    )
                val threads = response.parsePullRequestReviewThreads()
                val pending = response.parsePendingPullRequestReview(viewerLogin = cachedLogin)
                if (memoryCache.currentGeneration == startGen) {
                    memoryCache.prReviewThreads.put(key, threads)
                    memoryCache.prPendingReviews.put(key, CachedPendingPullRequestReview(pending))
                    pendingReviewsFlow.update { it + (key to pending) }
                }
                PullRequestDiffReviewMetadata(reviewThreads = threads, pendingReview = pending)
            }
        }.recoverCatching { error ->
            if (error is CancellationException) throw error
            Timber.w(error, "Failed to fetch diff review metadata for %s/%s#%d", owner, repo, number)
            if (!forceRefresh && memoryCache.currentGeneration == startGen && staleThreads != null) {
                PullRequestDiffReviewMetadata(reviewThreads = staleThreads, pendingReview = stalePending?.review)
            } else {
                throw error
            }
        }
    }

    // --- Comment Edit, Delete & Per-Comment Reactions ---

    override suspend fun updateIssueComment(
        owner: String,
        repo: String,
        commentId: Long,
        body: String,
    ): Result<TimelineComment> =
        runCatchingLogged("Failed to update comment %d", commentId) {
            val trimmed = body.trim()
            require(trimmed.isNotEmpty()) { "Comment cannot be empty" }
            requireSignedIn("edit comments")
            apiService
                .updateIssueComment(
                    owner = owner,
                    repo = repo,
                    commentId = commentId,
                    request = GitHubUpdateCommentRequestDto(body = trimmed),
                ).toTimelineComment()
        }

    override suspend fun deleteIssueComment(
        owner: String,
        repo: String,
        commentId: Long,
    ): Result<Unit> =
        runCatchingLogged("Failed to delete comment %d", commentId) {
            requireSignedIn("delete comments")
            val response =
                apiService.deleteIssueComment(
                    owner = owner,
                    repo = repo,
                    commentId = commentId,
                )
            if (!response.isSuccessful) {
                error("Failed to delete comment (HTTP ${response.code()})")
            }
        }

    override suspend fun toggleIssueCommentReaction(
        owner: String,
        repo: String,
        commentId: Long,
        content: String,
    ): Result<Boolean> =
        runCatchingLogged("Failed to toggle reaction on comment %d", commentId) {
            val trimmed = content.trim()
            require(trimmed.isNotEmpty()) { "Reaction content cannot be empty" }
            requireSignedIn("react to comments")
            toggleReactionCreateFirst(
                createReaction = {
                    apiService.createIssueCommentReaction(
                        owner = owner,
                        repo = repo,
                        commentId = commentId,
                        request = GitHubCreateReactionRequestDto(content = trimmed),
                    )
                },
                deleteReaction = { reactionId ->
                    apiService.deleteIssueCommentReaction(
                        owner = owner,
                        repo = repo,
                        commentId = commentId,
                        reactionId = reactionId,
                    )
                },
            )
        }

    private suspend fun toggleReactionCreateFirst(
        createReaction: suspend () -> Response<GitHubReactionItemDto>,
        deleteReaction: suspend (Long) -> Response<Unit>,
    ): Boolean {
        val createResponse = createReaction()
        if (!createResponse.isSuccessful) {
            error("Failed to add reaction (HTTP ${createResponse.code()})")
        }
        return when (createResponse.code()) {
            HttpURLConnection.HTTP_CREATED -> true
            HttpURLConnection.HTTP_OK -> {
                val reactionId =
                    createResponse.body()?.id?.takeIf { it > 0L }
                        ?: error("Missing reaction ID when removing reaction (HTTP ${createResponse.code()})")
                val deleteResponse = deleteReaction(reactionId)
                if (!deleteResponse.isSuccessful) {
                    error("Failed to remove reaction (HTTP ${deleteResponse.code()})")
                }
                false
            }
            else -> error("Unexpected response while toggling reaction (HTTP ${createResponse.code()})")
        }
    }

    // --- Create Pull Request ---

    override suspend fun createPullRequest(
        owner: String,
        repo: String,
        title: String,
        body: String?,
        head: String,
        base: String,
        draft: Boolean,
    ): Result<PullRequestDetail> =
        runCatchingLogged("Failed to create pull request") {
            val trimmedTitle = title.trim()
            val trimmedHead = head.trim()
            val trimmedBase = base.trim()
            require(trimmedTitle.isNotEmpty()) { "Pull request title cannot be empty" }
            require(trimmedHead.isNotEmpty()) { "Head branch cannot be empty" }
            require(trimmedBase.isNotEmpty()) { "Base branch cannot be empty" }
            requireSignedIn("create pull requests")
            coroutineScope {
                val viewerLoginDeferred =
                    async {
                        runCatchingCancellable { preferences.cachedUserFlow.first()?.login }
                            .getOrNull()
                    }
                try {
                    val createdDto =
                        apiService.createPullRequest(
                            owner = owner,
                            repo = repo,
                            request =
                                GitHubCreatePullRequestRequestDto(
                                    title = trimmedTitle,
                                    body = body,
                                    head = trimmedHead,
                                    base = trimmedBase,
                                    draft = draft,
                                ),
                        )
                    val detail =
                        createdDto.toPullRequestDetail(
                            repoFullName = "$owner/$repo",
                            comments = emptyList(),
                            checks = PrCheckSummary(passed = 0, total = 0, status = CheckStatus.PENDING),
                            viewerLogin = viewerLoginDeferred.await(),
                        )
                    putPrDetailCached(prCacheKey("$owner/$repo", detail.number), detail)
                    detail
                } catch (error: Throwable) {
                    viewerLoginDeferred.cancel()
                    throw error
                }
            }
        }

    // --- GitHub Actions Write Controls ---

    override suspend fun rerunWorkflowRun(
        owner: String,
        repo: String,
        runId: Long,
    ): Result<Unit> =
        runCatchingLogged("Failed to re-run workflow %d", runId) {
            requireSignedIn("re-run workflow")
            val response = apiService.rerunWorkflowRun(owner = owner, repo = repo, runId = runId)
            if (!response.isSuccessful) {
                error("Failed to re-run workflow (HTTP ${response.code()})")
            }
        }

    override suspend fun rerunWorkflowFailedJobs(
        owner: String,
        repo: String,
        runId: Long,
    ): Result<Unit> =
        runCatchingLogged("Failed to re-run failed jobs for workflow %d", runId) {
            requireSignedIn("re-run failed jobs")
            val response = apiService.rerunWorkflowFailedJobs(owner = owner, repo = repo, runId = runId)
            if (!response.isSuccessful) {
                error("Failed to re-run failed jobs (HTTP ${response.code()})")
            }
        }

    override suspend fun cancelWorkflowRun(
        owner: String,
        repo: String,
        runId: Long,
    ): Result<Unit> =
        runCatchingLogged("Failed to cancel workflow %d", runId) {
            requireSignedIn("cancel workflow run")
            val response = apiService.cancelWorkflowRun(owner = owner, repo = repo, runId = runId)
            if (!response.isSuccessful) {
                error("Failed to cancel workflow run (HTTP ${response.code()})")
            }
        }

    override suspend fun getRepoWorkflows(
        owner: String,
        repo: String,
    ): Result<List<WorkflowSummary>> =
        memoryCache
            .getOrFetchResult(
                namespace = "repo_workflows",
                cache = memoryCache.repoWorkflows,
                key = "${owner.lowercase()}/${repo.lowercase()}",
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                apiService
                    .getRepoWorkflows(owner = owner, repo = repo, perPage = 50)
                    .workflows
                    .map { it.toWorkflowSummary() }
            }.onFailureLogged("Failed to fetch workflows")

    override suspend fun getRepoEnvironments(
        owner: String,
        repo: String,
    ): Result<List<String>> =
        memoryCache
            .getOrFetchResult(
                namespace = "repo_environments",
                cache = memoryCache.repoEnvironments,
                key = "${owner.lowercase()}/${repo.lowercase()}",
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                val response = apiService.getRepoEnvironments(owner = owner, repo = repo, perPage = 100)
                when {
                    response.isSuccessful ->
                        response
                            .body()
                            ?.environments
                            .orEmpty()
                            .map { it.name.trim() }
                            .filter { it.isNotEmpty() }
                            .distinct()
                    response.code() == 403 || response.code() == 404 -> emptyList()
                    else -> error("Failed to fetch environments (HTTP ${response.code()})")
                }
            }.onFailureLogged("Failed to fetch repository environments")

    override suspend fun dispatchWorkflow(
        owner: String,
        repo: String,
        workflowId: Long,
        ref: String,
        inputs: Map<String, String>,
    ): Result<Unit> =
        runCatchingLogged("Failed to dispatch workflow %d", workflowId) {
            val trimmedRef = ref.trim()
            require(trimmedRef.isNotEmpty()) { "Branch or tag ref cannot be empty" }
            requireSignedIn("dispatch workflow")
            val normalizedInputs =
                inputs.entries
                    .take(WorkflowDispatchParser.MAX_DISPATCH_INPUTS)
                    .associate { (key, value) -> key to value }
                    .takeIf { it.isNotEmpty() }
            val response =
                apiService.dispatchWorkflow(
                    owner = owner,
                    repo = repo,
                    workflowId = workflowId,
                    request =
                        GitHubWorkflowDispatchRequestDto(
                            ref = trimmedRef,
                            inputs = normalizedInputs,
                        ),
                )
            if (!response.isSuccessful) {
                error("Failed to dispatch workflow (HTTP ${response.code()})")
            }
        }

    // --- Paged Search ---

    private fun qualifyIssueOrPrQuery(
        trimmed: String,
        defaultQualifier: String,
    ): String =
        if (
            trimmed.contains("is:issue", ignoreCase = true) ||
            trimmed.contains("is:pr", ignoreCase = true) ||
            trimmed.contains("type:", ignoreCase = true)
        ) {
            trimmed
        } else {
            "$trimmed $defaultQualifier"
        }

    override suspend fun searchReposPaged(
        query: String,
        sort: String?,
        order: String?,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<RepoSummary>> =
        fetchPagedSearch(
            query = query,
            page = page,
            perPage = perPage,
            failureMessage = "Paged repo search failed",
            request = { resolvedQuery, resolvedPage ->
                apiService.searchRepositoriesPaged(
                    query = resolvedQuery,
                    sort = sort,
                    order = order,
                    perPage = perPage,
                    page = resolvedPage,
                )
            },
            extractItems = { it.items },
            mapItems = { dtos, _ -> dtos.map { it.toSummary(isPinned = false) } },
        )

    override suspend fun searchUsersPaged(
        query: String,
        sort: String?,
        order: String?,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<UserSummary>> =
        fetchPagedSearch(
            query = query,
            page = page,
            perPage = perPage,
            failureMessage = "Paged user search failed",
            request = { resolvedQuery, resolvedPage ->
                apiService.searchUsersPaged(
                    query = resolvedQuery,
                    sort = sort,
                    order = order,
                    perPage = perPage,
                    page = resolvedPage,
                )
            },
            extractItems = { it.items },
            mapItems = { dtos, _ -> dtos.map { it.toUserSummary() } },
        )

    override suspend fun searchIssuesPaged(
        query: String,
        sort: String?,
        order: String?,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<IssueSummary>> =
        fetchPagedSearch(
            query = query,
            page = page,
            perPage = perPage,
            failureMessage = "Paged issue search failed",
            transformQuery = { qualifyIssueOrPrQuery(it, "is:issue") },
            request = { resolvedQuery, resolvedPage ->
                apiService.searchIssuesPaged(
                    query = resolvedQuery,
                    sort = sort,
                    order = order,
                    perPage = perPage,
                    page = resolvedPage,
                )
            },
            extractItems = { it.items },
            mapItems = { dtos, _ -> dtos.map { it.toIssueSummary() } },
        )

    override suspend fun searchPullRequestsPaged(
        query: String,
        sort: String?,
        order: String?,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<IssueSummary>> =
        fetchPagedSearch(
            query = query,
            page = page,
            perPage = perPage,
            failureMessage = "Paged PR search failed",
            transformQuery = { qualifyIssueOrPrQuery(it, "is:pr") },
            request = { resolvedQuery, resolvedPage ->
                apiService.searchIssuesPaged(
                    query = resolvedQuery,
                    sort = sort,
                    order = order,
                    perPage = perPage,
                    page = resolvedPage,
                )
            },
            extractItems = { it.items },
            mapItems = { dtos, _ -> dtos.map { it.toIssueSummary() } },
        )

    override suspend fun searchCodePaged(
        query: String,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<CodeSearchMatch>> =
        fetchPagedSearch(
            query = query,
            page = page,
            perPage = perPage,
            failureMessage = "Paged code search failed",
            request = { resolvedQuery, resolvedPage ->
                apiService.searchCodePaged(
                    query = resolvedQuery,
                    perPage = perPage,
                    page = resolvedPage,
                )
            },
            extractItems = { it.items },
            mapItems = { dtos, resolvedQuery ->
                dtos.mapIndexed { idx, item -> item.toCodeSearchMatch(idx, resolvedQuery) }
            },
        )

    override suspend fun searchCommitsPaged(
        query: String,
        sort: String?,
        order: String?,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<CommitSearchResult>> =
        fetchPagedSearch(
            query = query,
            page = page,
            perPage = perPage,
            failureMessage = "Paged commit search failed",
            request = { resolvedQuery, resolvedPage ->
                apiService.searchCommitsPaged(
                    query = resolvedQuery,
                    sort = sort,
                    order = order,
                    perPage = perPage,
                    page = resolvedPage,
                )
            },
            extractItems = { it.items },
            mapItems = { dtos, _ -> dtos.map { it.toCommitSearchResult() } },
        )

    override suspend fun searchTopicsPaged(
        query: String,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<TopicSearchItem>> =
        fetchPagedSearch(
            query = query,
            page = page,
            perPage = perPage,
            failureMessage = "Paged topic search failed",
            request = { resolvedQuery, resolvedPage ->
                apiService.searchTopicsPaged(
                    query = resolvedQuery,
                    perPage = perPage,
                    page = resolvedPage,
                )
            },
            extractItems = { it.items },
            mapItems = { dtos, _ ->
                dtos.filter { it.name.isNotBlank() }.map { dto ->
                    TopicSearchItem(
                        name = dto.name,
                        displayName = dto.displayName.orEmpty(),
                        shortDescription = dto.shortDescription.orEmpty(),
                        description = dto.description.orEmpty(),
                        createdBy = dto.createdBy.orEmpty(),
                        featured = dto.featured,
                        curated = dto.curated,
                    )
                }
            },
        )

    // --- Search History ---

    override fun observeSearchHistory(limit: Int): Flow<List<SearchHistoryEntry>> =
        searchHistoryDao
            ?.observeRecent(limit.coerceAtLeast(1))
            ?.map { entities -> entities.map { it.toModel() } }
            ?.distinctUntilChanged()
            ?: flowOf(emptyList())

    override suspend fun recordSearchHistory(
        query: String,
        scope: String,
    ) {
        val trimmedQuery = query.trim()
        val trimmedScope = scope.trim()
        if (trimmedQuery.isEmpty() || trimmedScope.isEmpty()) return
        searchHistoryDao?.upsert(
            SearchHistoryEntity(
                query = trimmedQuery,
                scope = trimmedScope,
                updatedAtMs = clock(),
            ),
        )
    }

    override suspend fun deleteSearchHistory(id: Long) {
        searchHistoryDao?.deleteById(id)
    }

    override suspend fun clearSearchHistory() {
        searchHistoryDao?.clearAll()
    }

    // --- Paged Repository & PR Lists ---

    override suspend fun getRepoIssuesPaged(
        owner: String,
        repo: String,
        state: String,
        includePullRequests: Boolean,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<IssueSummary>> =
        fetchPagedList(
            page = page,
            perPage = perPage,
            failureMessage = "Failed to fetch paged issues for %s/%s",
            owner,
            repo,
            request = { safePage ->
                apiService.getRepoIssuesPaged(
                    owner = owner,
                    repo = repo,
                    state = state,
                    perPage = perPage,
                    page = safePage,
                )
            },
            mapItems = { dtos ->
                dtos
                    .filter { includePullRequests || it.pullRequest == null }
                    .map { it.toIssueSummary(owner = owner, repo = repo) }
            },
        )

    override suspend fun getRepoPullRequestsPaged(
        owner: String,
        repo: String,
        state: String,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<PullRequestDetail>> =
        fetchPagedList(
            page = page,
            perPage = perPage,
            failureMessage = "Failed to fetch paged PRs for %s/%s",
            owner,
            repo,
            request = { safePage ->
                apiService.getPullRequestsPaged(
                    owner = owner,
                    repo = repo,
                    state = state,
                    perPage = perPage,
                    page = safePage,
                )
            },
            mapItems = { dtos ->
                dtos.map { dto ->
                    dto.toPullRequestDetail(
                        repoFullName = "$owner/$repo",
                        comments = emptyList(),
                        checks = PrCheckSummary(passed = 0, total = 0, status = CheckStatus.PENDING),
                    )
                }
            },
        )

    override suspend fun getRepoCommitsPaged(
        owner: String,
        repo: String,
        branch: String?,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<CommitSummary>> =
        fetchPagedList(
            page = page,
            perPage = perPage,
            failureMessage = "Failed to fetch paged commits for %s/%s",
            owner,
            repo,
            request = { safePage ->
                apiService.getRepoCommitsPaged(
                    owner = owner,
                    repo = repo,
                    sha = branch,
                    perPage = perPage,
                    page = safePage,
                )
            },
            mapItems = { dtos -> dtos.map { it.toCommitSummary() } },
        )

    override suspend fun getRepoReleasesPaged(
        owner: String,
        repo: String,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<ReleaseItem>> =
        fetchPagedList(
            page = page,
            perPage = perPage,
            failureMessage = "Failed to fetch paged releases for %s/%s",
            owner,
            repo,
            request = { safePage ->
                apiService.getRepoReleasesPaged(
                    owner = owner,
                    repo = repo,
                    perPage = perPage,
                    page = safePage,
                )
            },
            mapItems = { dtos -> dtos.map { it.toReleaseItem() } },
        )

    override suspend fun getRepoReleaseById(
        owner: String,
        repo: String,
        releaseId: Long,
    ): Result<ReleaseItem> =
        runCatchingLogged("Failed to fetch release %d for %s/%s", releaseId, owner, repo) {
            apiService.getReleaseById(owner = owner, repo = repo, releaseId = releaseId).toReleaseItem()
        }

    override suspend fun getRepoReleaseByTag(
        owner: String,
        repo: String,
        tag: String,
    ): Result<ReleaseItem> {
        val encodedTag = GitHubUrlBuilder.encodePathSegments(tag.trim())
        if (encodedTag.isEmpty()) {
            return validationFailure("Release tag must not be blank")
        }
        return runCatchingLogged("Failed to fetch release tag %s for %s/%s", tag, owner, repo) {
            apiService.getReleaseByTag(owner = owner, repo = repo, tag = encodedTag).toReleaseItem()
        }
    }

    override suspend fun getRepoWorkflowRunsPaged(
        owner: String,
        repo: String,
        page: Int,
        perPage: Int,
        workflowId: Long?,
        branch: String?,
        status: String?,
        event: String?,
        actor: String?,
    ): Result<PagedResult<WorkflowRunItem>> {
        val cleanActor = actor?.trim()?.takeIf { it.isNotEmpty() }
        val cleanBranch = branch?.trim()?.takeIf { it.isNotEmpty() }
        val cleanEvent = event?.trim()?.takeIf { it.isNotEmpty() }
        val cleanStatus = status?.trim()?.takeIf { it.isNotEmpty() }
        return fetchPagedBody(
            page = page,
            perPage = perPage,
            failureMessage = "Failed to fetch paged workflow runs for %s/%s",
            owner,
            repo,
            request = { safePage ->
                if (workflowId != null) {
                    apiService.getWorkflowRunsByWorkflowPaged(
                        owner = owner,
                        repo = repo,
                        workflowId = workflowId,
                        perPage = perPage,
                        page = safePage,
                        actor = cleanActor,
                        branch = cleanBranch,
                        event = cleanEvent,
                        status = cleanStatus,
                    )
                } else {
                    apiService.getRepoWorkflowRunsPaged(
                        owner = owner,
                        repo = repo,
                        perPage = perPage,
                        page = safePage,
                        actor = cleanActor,
                        branch = cleanBranch,
                        event = cleanEvent,
                        status = cleanStatus,
                    )
                }
            },
            extractItems = { it.workflowRuns },
            mapItems = { dtos -> dtos.map { it.toWorkflowRunItem() } },
        )
    }

    override suspend fun getWorkflowRunById(
        owner: String,
        repo: String,
        runId: Long,
    ): Result<WorkflowRunItem> =
        runCatchingLogged("Failed to fetch workflow run %d for %s/%s", runId, owner, repo) {
            apiService.getWorkflowRunById(owner = owner, repo = repo, runId = runId).toWorkflowRunItem()
        }

    override suspend fun getCommitRangeDiffFiles(
        repoFullName: String,
        baseSha: String,
        headSha: String,
    ): Result<List<DiffFile>> {
        val (owner, repo) =
            splitRepoFullName(repoFullName)
                ?: return validationFailure("Invalid repository name: $repoFullName")
        val safeBase = baseSha.trim()
        val safeHead = headSha.trim()
        if (safeBase.isEmpty() || safeHead.isEmpty()) {
            return validationFailure("Commit range SHAs must not be blank")
        }
        return runCatchingLogged(
            "Failed to fetch commit range diff for %s (%s..%s)",
            repoFullName,
            safeBase,
            safeHead,
        ) {
            val response =
                apiService.compareCommits(
                    owner = owner,
                    repo = repo,
                    basehead = "$safeBase...$safeHead",
                )
            val dto = response.requireBody()
            withContext(Dispatchers.Default) {
                dto.files.map { fileDto -> fileDto.toDiffFile(isViewed = false) }
            }
        }
    }

    override suspend fun compareRefs(
        repoFullName: String,
        base: String,
        head: String,
    ): Result<RepoComparison> {
        val (owner, repo) =
            splitRepoFullName(repoFullName)
                ?: return validationFailure("Invalid repository name: $repoFullName")
        val safeBase = base.trim()
        val safeHead = head.trim()
        if (safeBase.isEmpty() || safeHead.isEmpty()) {
            return validationFailure("Comparison refs must not be blank")
        }
        return runCatchingLogged(
            "Failed to compare refs for %s (%s...%s)",
            repoFullName,
            safeBase,
            safeHead,
        ) {
            val encodedBase = encodeCompareRef(safeBase)
            val encodedHead = encodeCompareRef(safeHead)
            val response =
                apiService.compareCommits(
                    owner = owner,
                    repo = repo,
                    basehead = "$encodedBase...$encodedHead",
                )
            val dto = response.requireBody()
            withContext(Dispatchers.Default) {
                RepoComparison(
                    baseRef = safeBase,
                    headRef = safeHead,
                    status = dto.status,
                    aheadBy = dto.aheadBy,
                    behindBy = dto.behindBy,
                    totalCommits = dto.totalCommits,
                    commits = dto.commits.map { commitDto -> commitDto.toCommitSummary() },
                    files = dto.files.map { fileDto -> fileDto.toDiffFile(isViewed = false) },
                )
            }
        }
    }

    private fun encodeCompareRef(ref: String): String =
        URLEncoder.encode(ref, StandardCharsets.UTF_8.name()).replace("+", "%20")

    override suspend fun getPullRequestFilesPaged(
        repoFullName: String,
        prNumber: Int,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<DiffFile>> {
        val (owner, repo) =
            splitRepoFullName(repoFullName)
                ?: return validationFailure("Invalid repository name: $repoFullName")
        val safePage = page.coerceAtLeast(1)
        val key = prCacheKey("$owner/$repo", prNumber)
        val forceRefresh = httpCacheController.isForceRefreshActive
        if (safePage == 1 && !forceRefresh) {
            val storedAt = diffFilesStoredAtMs[key]
            val cached = diffFilesCache.value[key]
            if (cached != null && storedAt != null && clock() - storedAt <= DIFF_FILES_TTL_MS) {
                return Result.success(
                    PagedResult(
                        items = cached,
                        page = 1,
                        hasNextPage = perPage > 0 && cached.size >= perPage,
                    ),
                )
            }
        }
        val existingViewed =
            diffFilesCache.value[key]
                ?.filter { it.isViewed }
                ?.map { it.path }
                ?.toSet()
                .orEmpty()
        val result =
            runCatchingLogged(
                "Failed to fetch paged PR files for %s#%d",
                repoFullName,
                prNumber,
            ) {
                val paged =
                    apiService
                        .getPullRequestFilesPaged(
                            owner = owner,
                            repo = repo,
                            pullNumber = prNumber,
                            perPage = perPage,
                            page = safePage,
                        ).toPagedResult(
                            page = safePage,
                            perPage = perPage,
                            extractItems = { it },
                            mapItems = { dtos ->
                                withContext(Dispatchers.Default) {
                                    dtos.map { dto -> dto.toDiffFile(isViewed = dto.filename in existingViewed) }
                                }
                            },
                        )
                val files = paged.items
                if (safePage == 1) {
                    putDiffFilesCached(key, files)
                } else if (files.isNotEmpty()) {
                    synchronized(diffFilesCacheLock) {
                        diffFilesCache.update { cache ->
                            val current = cache[key].orEmpty()
                            val existingPaths = current.mapTo(HashSet()) { it.path }
                            val merged = current + files.filterNot { it.path in existingPaths }
                            cache.putLru(key, merged)
                        }
                        diffFilesStoredAtMs[key] = clock()
                        pruneStoredAtKeys(diffFilesStoredAtMs, diffFilesCache.value.keys)
                    }
                }
                paged
            }
        if (result.isFailure && safePage == 1) {
            val stale = diffFilesCache.value[key]
            if (stale != null) {
                return Result.success(
                    PagedResult(
                        items = stale,
                        page = 1,
                        hasNextPage = perPage > 0 && stale.size >= perPage,
                    ),
                )
            }
        }
        return result
    }

    // --- Paged User Lists ---

    override suspend fun getUserReposPaged(
        username: String,
        sort: String,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<RepoSummary>> =
        fetchPagedList(
            page = page,
            perPage = perPage,
            failureMessage = "Failed to fetch paged repos for user %s",
            username,
            request = { safePage ->
                apiService.getPublicUserReposPaged(
                    username = username.trim(),
                    sort = sort,
                    perPage = perPage,
                    page = safePage,
                )
            },
            mapItems = { dtos -> dtos.map { it.toSummary(isPinned = false) } },
        )

    override suspend fun getUserStarredReposPaged(
        username: String,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<RepoSummary>> =
        fetchPagedList(
            page = page,
            perPage = perPage,
            failureMessage = "Failed to fetch paged starred repos for user %s",
            username,
            request = { safePage ->
                apiService.getUserStarredReposPaged(
                    username = username.trim(),
                    perPage = perPage,
                    page = safePage,
                )
            },
            mapItems = { dtos -> dtos.map { it.toSummary(isPinned = false, isStarred = true) } },
        )

    override suspend fun getAuthenticatedUserStarredReposPaged(
        page: Int,
        perPage: Int,
    ): Result<PagedResult<RepoSummary>> =
        fetchPagedList(
            page = page,
            perPage = perPage,
            failureMessage = "Failed to fetch paged authenticated starred repos",
            request = { safePage ->
                requireSignedIn("view your starred repositories")
                apiService.getAuthenticatedUserStarredReposPaged(
                    perPage = perPage,
                    page = safePage,
                )
            },
            mapItems = { dtos -> dtos.map { it.toSummary(isPinned = false, isStarred = true) } },
        )

    override suspend fun getUserFollowersPaged(
        username: String,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<UserSummary>> =
        fetchPagedList(
            page = page,
            perPage = perPage,
            failureMessage = "Failed to fetch paged followers for user %s",
            username,
            request = { safePage ->
                apiService.getUserFollowersPaged(
                    username = username.trim(),
                    perPage = perPage,
                    page = safePage,
                )
            },
            mapItems = { dtos -> dtos.map { it.toUserSummary() } },
        )

    override suspend fun getUserFollowingPaged(
        username: String,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<UserSummary>> =
        fetchPagedList(
            page = page,
            perPage = perPage,
            failureMessage = "Failed to fetch paged following for user %s",
            username,
            request = { safePage ->
                apiService.getUserFollowingPaged(
                    username = username.trim(),
                    perPage = perPage,
                    page = safePage,
                )
            },
            mapItems = { dtos -> dtos.map { it.toUserSummary() } },
        )

    // --- Inbox Remote Done / Unsubscribe / Background Sync ---

    override suspend fun markNotificationsDoneRemote(threadIds: List<String>): NotificationBatchResult =
        executeRemoteNotificationBatch(
            ids = threadIds,
            remoteAction = { id ->
                val response = apiService.markNotificationThreadDone(id)
                when {
                    response.isSuccessful -> Unit
                    response.code() == 404 || response.code() == 405 -> {
                        apiService.markNotificationThreadRead(id)
                    }
                    else -> throw HttpException(response)
                }
            },
            localBatchPersist = { succeededIds -> notificationDao.markDoneBatch(succeededIds) },
            errorLogLabel = "mark done remotely",
        )

    override suspend fun unmarkNotificationDone(notificationId: String): Result<Unit> =
        runCatching {
            // GitHub's REST API does not expose an endpoint to restore a done notification thread,
            // so update local state only.
            notificationDao.unmarkDone(notificationId)
        }.onFailure { error ->
            if (error is CancellationException) throw error
            Timber.w(error, "Failed to unmark notification %s done", notificationId)
        }

    override suspend fun unsubscribeNotificationThreads(threadIds: List<String>): NotificationBatchResult =
        executeRemoteNotificationBatch(
            ids = threadIds,
            remoteAction = { id ->
                val response = apiService.unsubscribeNotificationThread(id)
                if (!response.isSuccessful && response.code() != 404) {
                    throw HttpException(response)
                }
            },
            localBatchPersist = { succeededIds -> notificationDao.markDoneBatch(succeededIds) },
            errorLogLabel = "unsubscribe",
        )

    private suspend fun executeRemoteNotificationBatch(
        ids: List<String>,
        remoteAction: suspend (String) -> Unit,
        localBatchPersist: suspend (List<String>) -> Unit,
        errorLogLabel: String,
        onTransientFailureEnqueue: (suspend (List<String>) -> Unit)? = null,
    ): NotificationBatchResult {
        val uniqueIds = ids.distinct()
        if (uniqueIds.isEmpty()) return NotificationBatchResult()

        val hasToken = !preferences.getAccessToken().isNullOrBlank()
        if (!hasToken) {
            localBatchPersist(uniqueIds)
            return NotificationBatchResult(succeededIds = uniqueIds)
        }

        val semaphore = Semaphore(MAX_CONCURRENT_NOTIFICATION_BATCH_REQUESTS)
        val outcomes =
            coroutineScope {
                uniqueIds
                    .map { id ->
                        async {
                            semaphore.withPermit {
                                try {
                                    remoteAction(id)
                                    id to null
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (error: Throwable) {
                                    Timber.w(error, "Failed to %s notification %s", errorLogLabel, id)
                                    id to error
                                }
                            }
                        }
                    }.awaitAll()
            }

        val succeededIds = ArrayList<String>(outcomes.size)
        val queuedIds = ArrayList<String>()
        var failedCount = 0
        var lastError: Throwable? = null
        for ((id, error) in outcomes) {
            if (error == null) {
                succeededIds += id
            } else if (onTransientFailureEnqueue != null && GitHubErrorFormatter.isTransientNetworkFailure(error)) {
                queuedIds += id
            } else {
                failedCount++
                lastError = error
            }
        }

        if (queuedIds.isNotEmpty() && onTransientFailureEnqueue != null) {
            onTransientFailureEnqueue(queuedIds)
        }

        val locallyPersistedIds = if (queuedIds.isEmpty()) succeededIds else succeededIds + queuedIds
        if (locallyPersistedIds.isNotEmpty()) {
            localBatchPersist(locallyPersistedIds)
        }

        return NotificationBatchResult(
            succeededIds = succeededIds,
            queuedIds = queuedIds,
            failedCount = failedCount,
            lastError = lastError,
        )
    }

    override suspend fun syncNotificationsForBackground(): Result<List<NotificationItem>> =
        runCatchingLogged("Background notification sync failed") {
            val hasToken = !preferences.getAccessToken().isNullOrBlank()
            if (!hasToken) {
                return@runCatchingLogged emptyList()
            }
            val remoteUnread = apiService.getNotifications(all = false, perPage = 30)
            if (remoteUnread.isEmpty()) {
                return@runCatchingLogged emptyList()
            }
            val existingById =
                withContext(Dispatchers.IO) {
                    loadNotificationFlagsById(remoteUnread)
                }
            val entities = mapNotificationsToEntities(remoteUnread, existingById)
            if (entities.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    notificationDao.upsertAll(entities)
                }
            }
            remoteUnread.zip(entities) { dto, entity ->
                entity.toModel(updatedAtEpochMs = parseIsoToEpochMs(dto.updatedAt))
            }
        }

    override suspend fun loadMoreNotifications(
        page: Int,
        perPage: Int,
    ): Result<PagedResult<NotificationItem>> =
        runCatching {
            val safePage = page.coerceAtLeast(1)
            val safePerPage = perPage.coerceIn(1, NOTIFICATIONS_PAGE_SIZE)
            val hasToken = !preferences.getAccessToken().isNullOrBlank()
            if (!hasToken) {
                return@runCatching PagedResult(
                    items = emptyList(),
                    page = safePage,
                    hasNextPage = false,
                )
            }
            val remoteNotifs =
                apiService.getNotifications(
                    all = true,
                    perPage = safePerPage,
                    page = safePage,
                )
            if (remoteNotifs.isEmpty()) {
                return@runCatching PagedResult(
                    items = emptyList(),
                    page = safePage,
                    hasNextPage = false,
                )
            }
            val existingById =
                withContext(Dispatchers.IO) {
                    loadNotificationFlagsById(remoteNotifs)
                }
            val entities = mapNotificationsToEntities(remoteNotifs, existingById)
            if (entities.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    notificationDao.upsertAll(entities)
                }
            }
            val items =
                remoteNotifs.zip(entities) { dto, entity ->
                    entity.toModel(updatedAtEpochMs = parseIsoToEpochMs(dto.updatedAt))
                }
            PagedResult(
                items = items,
                page = safePage,
                hasNextPage = remoteNotifs.size >= safePerPage,
            )
        }.onFailure { error ->
            if (error is CancellationException) throw error
            Timber.w(error, "Failed to load notifications page %d", page)
        }

    private suspend fun loadNotificationFlagsById(
        remoteNotifs: List<GitHubNotificationDto>,
    ): Map<String, NotificationFlagProjection> {
        if (remoteNotifs.isEmpty()) return emptyMap()
        val incomingIds = remoteNotifs.map { it.id }.distinct()
        return notificationDao.getFlagsByIdsBatch(incomingIds).associateBy { it.id }
    }

    private fun mapNotificationsToEntities(
        remoteNotifs: List<GitHubNotificationDto>,
        existingById: Map<String, NotificationFlagProjection>,
    ): List<NotificationEntity> =
        remoteNotifs.map { dto ->
            val prev = existingById[dto.id]
            NotificationEntity(
                id = dto.id,
                repoFullName = dto.repository.fullName,
                title = dto.subject.title,
                subjectType = dto.subject.type,
                subjectNumber =
                    dto.subject.url
                        ?.substringAfterLast("/")
                        ?.toIntOrNull(),
                reason = mapNotificationReason(dto.reason).name,
                authorLogin = dto.repository.owner.login,
                updatedAtRelative = dto.updatedAt.trim(),
                isUnread = dto.unread,
                isSaved = prev?.isSaved ?: false,
                isDone = prev?.isDone ?: false,
                groupSection = notificationGroupSection(dto.updatedAt),
                subjectUrl = dto.subject.url,
                latestCommentUrl = dto.subject.latestCommentUrl,
            )
        }

    // --- Phase 2: PR Timeline, Reviews, Full Review Threads, Check Annotations, Issue Lock & Repo Search ---

    override suspend fun getIssueTimelinePaged(
        owner: String,
        repo: String,
        number: Int,
        page: Int,
    ): Result<PagedResult<PrTimelineEvent>> =
        runCatching {
            val safePage = page.coerceAtLeast(1)
            val perPage = 100
            val response =
                apiService.getIssueTimeline(
                    owner = owner,
                    repo = repo,
                    issueNumber = number,
                    perPage = perPage,
                    page = safePage,
                )
            val rawPage = response.requireBody()
            val offset = (safePage - 1) * perPage
            val events = rawPage.mapIndexedNotNull { index, obj -> obj.toPrTimelineEvent(offset + index) }
            val linkHeader = response.headers()["Link"]
            val hasNext =
                GitHubLinkHeaderParser.hasNextPage(
                    linkHeader = linkHeader,
                    itemCount = rawPage.size,
                    perPage = perPage,
                )
            val parsedLastPage = GitHubLinkHeaderParser.parseLastPageNumber(linkHeader)
            val lastPage =
                when {
                    parsedLastPage != null -> parsedLastPage.coerceAtLeast(safePage)
                    !hasNext -> safePage
                    else -> null
                }
            PagedResult(
                items = events,
                page = safePage,
                hasNextPage = hasNext,
                lastPage = lastPage,
            )
        }.onFailure { error ->
            if (error is CancellationException) throw error
            Timber.w(error, "Failed to fetch timeline for %s/%s#%d (page %d)", owner, repo, number, page)
        }

    override suspend fun getPullRequestReviews(
        owner: String,
        repo: String,
        number: Int,
    ): Result<List<PrReviewSummary>> =
        runCatchingLogged("Failed to fetch reviews for %s/%s#%d", owner, repo, number) {
            apiService
                .getPullRequestReviews(
                    owner = owner,
                    repo = repo,
                    pullNumber = number,
                    perPage = 100,
                    page = 1,
                ).map { it.toPrReviewSummary() }
        }

    override suspend fun getCommentModerationStates(
        nodeIds: List<String>,
    ): Result<Map<String, CommentModerationState>> =
        runCatchingLogged("Failed to fetch comment moderation states (%d ids)", nodeIds.size) {
            val cleanIds =
                nodeIds
                    .asSequence()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .toList()
            if (cleanIds.isEmpty()) return@runCatchingLogged emptyMap()
            if (preferences.getAccessToken().isNullOrBlank()) return@runCatchingLogged emptyMap()
            val merged = LinkedHashMap<String, CommentModerationState>(cleanIds.size)
            for (chunk in cleanIds.chunked(GRAPHQL_MODERATION_BATCH_SIZE)) {
                val response =
                    executeGraphQlChecked(
                        query = GRAPHQL_FETCH_COMMENT_MODERATION_STATES,
                        variables =
                            buildJsonObject {
                                put("ids", JsonArray(chunk.map(::JsonPrimitive)))
                            },
                    )
                merged.putAll(response.parseCommentModerationStates())
            }
            merged
        }

    override suspend fun minimizeComment(
        subjectId: String,
        classifier: String,
    ): Result<CommentModerationState> =
        runCatchingLogged("Failed to minimize comment %s", subjectId) {
            requireSignedIn("minimize comment")
            val cleanSubjectId = subjectId.trim()
            val normalizedClassifier = classifier.trim().uppercase(Locale.US)
            require(cleanSubjectId.isNotEmpty()) { "Comment node ID is required" }
            require(normalizedClassifier.isNotEmpty()) { "Moderation classifier is required" }
            val response =
                executeGraphQlChecked(
                    query = GRAPHQL_MINIMIZE_COMMENT,
                    variables =
                        buildJsonObject {
                            put("subjectId", cleanSubjectId)
                            put("classifier", normalizedClassifier)
                        },
                )
            val state =
                response.parseCommentModerationMutationState(
                    mutationKey = "minimizeComment",
                    payloadKey = "minimizedComment",
                    subjectId = cleanSubjectId,
                    defaultMinimized = true,
                    fallbackReason = normalizedClassifier,
                )
            invalidatePrReviewThreadsCacheForComment(cleanSubjectId)
            state
        }

    override suspend fun unminimizeComment(subjectId: String): Result<CommentModerationState> =
        runCatchingLogged("Failed to unminimize comment %s", subjectId) {
            requireSignedIn("unminimize comment")
            val cleanSubjectId = subjectId.trim()
            require(cleanSubjectId.isNotEmpty()) { "Comment node ID is required" }
            val response =
                executeGraphQlChecked(
                    query = GRAPHQL_UNMINIMIZE_COMMENT,
                    variables = buildJsonObject { put("subjectId", cleanSubjectId) },
                )
            val state =
                response.parseCommentModerationMutationState(
                    mutationKey = "unminimizeComment",
                    payloadKey = "unminimizedComment",
                    subjectId = cleanSubjectId,
                    defaultMinimized = false,
                )
            invalidatePrReviewThreadsCacheForComment(cleanSubjectId)
            state
        }

    override suspend fun dismissPullRequestReview(
        pullRequestReviewId: String,
        message: String,
    ): Result<Unit> =
        runCatchingLogged("Failed to dismiss pull request review %s", pullRequestReviewId) {
            requireSignedIn("dismiss pull request review")
            val cleanReviewId = pullRequestReviewId.trim()
            val cleanMessage = message.trim()
            require(cleanReviewId.isNotEmpty()) { "Pull request review node ID is required" }
            require(cleanMessage.isNotEmpty()) { "Dismissal message is required" }
            val response =
                executeGraphQlChecked(
                    query = GRAPHQL_DISMISS_PR_REVIEW,
                    variables =
                        buildJsonObject {
                            put("pullRequestReviewId", cleanReviewId)
                            put("message", cleanMessage)
                        },
                )
            check((response["data"] as? JsonObject)?.get("dismissPullRequestReview") != null) {
                "Failed to dismiss pull request review"
            }
        }

    private fun invalidatePrReviewThreadsCacheForComment(commentNodeId: String) {
        memoryCache.prReviewThreads.invalidateWhere { _, threads ->
            threads.any { thread ->
                thread.comments.any { comment ->
                    comment.nodeId == commentNodeId || comment.id == commentNodeId
                }
            }
        }
    }

    override suspend fun replyToReviewThread(
        threadId: String,
        body: String,
    ): Result<PrReviewThreadComment> =
        runCatchingLogged("Failed to reply to review thread %s", threadId) {
            requireSignedIn("reply to review thread")
            val cleanThreadId = threadId.trim()
            val cleanBody = body.trim()
            require(cleanThreadId.isNotEmpty()) { "Review thread ID is required" }
            require(cleanBody.isNotEmpty()) { "Reply body cannot be empty" }
            val response =
                executeGraphQlChecked(
                    query = GRAPHQL_ADD_PR_REVIEW_THREAD_REPLY,
                    variables =
                        buildJsonObject {
                            put("threadId", cleanThreadId)
                            put("body", cleanBody)
                        },
                )
            val commentObj =
                response["data"]
                    ?.jsonObject
                    ?.get("addPullRequestReviewThreadReply")
                    ?.jsonObject
                    ?.get("comment")
                    ?.jsonObject
                    ?: error("Missing comment in addPullRequestReviewThreadReply response")
            val comment =
                commentObj.parseReviewThreadCommentNode()
                    ?: error("Invalid comment payload in addPullRequestReviewThreadReply response")
            val invalidatedKeys =
                memoryCache.prReviewThreads.invalidateWhere { _, threads ->
                    threads.any { it.threadId == cleanThreadId }
                }
            if (comment.isPending) {
                if (invalidatedKeys.isNotEmpty()) {
                    invalidatedKeys.forEach { memoryCache.prPendingReviews.invalidate(it) }
                } else {
                    memoryCache.prPendingReviews.clear()
                }
            }
            comment
        }

    override fun observePendingPullRequestReview(
        repoFullName: String,
        prNumber: Int,
    ): Flow<PendingPullRequestReview?> {
        val key = prCacheKey(repoFullName, prNumber)
        return pendingReviewsFlow.map { it[key] }.distinctUntilChanged()
    }

    override suspend fun getPendingPullRequestReview(
        owner: String,
        repo: String,
        number: Int,
    ): Result<PendingPullRequestReview?> {
        val key = prCacheKey("$owner/$repo", number)
        val token = preferences.getAccessToken()
        if (token.isNullOrBlank()) {
            pendingReviewsFlow.update { it + (key to null) }
            return Result.success(null)
        }
        return memoryCache
            .getOrFetchResult(
                namespace = "pr_pending_review",
                cache = memoryCache.prPendingReviews,
                key = key,
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                val cachedLogin = preferences.cachedUserFlow.first()?.login
                val response =
                    executeGraphQlChecked(
                        query = GRAPHQL_FETCH_PENDING_PR_REVIEW,
                        variables = prGraphQlVariables(owner, repo, number),
                    )
                CachedPendingPullRequestReview(
                    review = response.parsePendingPullRequestReview(viewerLogin = cachedLogin),
                )
            }.map { entry ->
                pendingReviewsFlow.update { it + (key to entry.review) }
                entry.review
            }.onFailure { error ->
                if (error is CancellationException) throw error
                Timber.w(error, "Failed to fetch pending review for %s/%s#%d", owner, repo, number)
            }
    }

    override suspend fun startPendingPullRequestReview(
        owner: String,
        repo: String,
        number: Int,
        commitOid: String?,
    ): Result<PendingPullRequestReview> =
        runCatching {
            requireSignedIn("start a pull request review")
            val existing = getPendingPullRequestReview(owner, repo, number).getOrNull()
            if (existing != null) {
                return@runCatching existing
            }
            val pullRequestId = resolvePullRequestNodeId(owner, repo, number)
            val cleanCommitOid = commitOid?.trim()?.takeIf { it.isNotEmpty() }
            val response =
                executeGraphQlChecked(
                    query = GRAPHQL_ADD_PR_REVIEW,
                    variables =
                        buildJsonObject {
                            put("pullRequestId", pullRequestId)
                            if (cleanCommitOid != null) {
                                put("commitOID", cleanCommitOid)
                            }
                        },
                )
            val reviewObj =
                response["data"]
                    ?.jsonObject
                    ?.get("addPullRequestReview")
                    ?.jsonObject
                    ?.get("pullRequestReview")
                    ?.jsonObject
                    ?: error("Missing pullRequestReview in addPullRequestReview response")
            val created =
                reviewObj.parsePendingReviewNode()
                    ?: error("Invalid pullRequestReview payload in addPullRequestReview response")
            val key = prCacheKey("$owner/$repo", number)
            memoryCache.prPendingReviews.put(key, CachedPendingPullRequestReview(created))
            pendingReviewsFlow.update { it + (key to created) }
            created
        }.onFailure { error ->
            if (error is CancellationException) throw error
            Timber.w(error, "Failed to start pending review for %s/%s#%d", owner, repo, number)
        }

    override suspend fun submitPendingPullRequestReview(
        repoFullName: String,
        prNumber: Int,
        pullRequestReviewId: String,
        event: String,
        body: String,
    ): Result<Unit> =
        runCatching {
            requireSignedIn("submit pull request review")
            val cleanReviewId = pullRequestReviewId.trim()
            require(cleanReviewId.isNotEmpty()) { "Pending review ID is required" }
            val cleanEvent = event.trim().uppercase()
            require(cleanEvent in setOf("APPROVE", "COMMENT", "REQUEST_CHANGES")) {
                "Unsupported review event: $event"
            }
            val cleanBody = body.trim()
            executeGraphQlChecked(
                query = GRAPHQL_SUBMIT_PR_REVIEW,
                variables =
                    buildJsonObject {
                        put("pullRequestReviewId", cleanReviewId)
                        put("event", cleanEvent)
                        if (cleanBody.isNotEmpty()) {
                            put("body", cleanBody)
                        }
                    },
            )
            val key = prCacheKey(repoFullName, prNumber)
            memoryCache.prPendingReviews.put(key, CachedPendingPullRequestReview(null))
            memoryCache.prReviewThreads.invalidate(key)
            pendingReviewsFlow.update { it + (key to null) }

            if (cleanBody.isNotEmpty()) {
                val cachedUser = preferences.cachedUserFlow.first()
                val cachedLogin = cachedUser?.login ?: "you"
                val reviewComment =
                    TimelineComment(
                        id = "review-${System.currentTimeMillis()}",
                        authorLogin = cachedLogin,
                        authorRole =
                            when (cleanEvent) {
                                "APPROVE" -> "Approved"
                                "REQUEST_CHANGES" -> "Changes requested"
                                else -> "Reviewed"
                            },
                        body = cleanBody,
                        createdAtRelative =
                            java.time.Instant
                                .now()
                                .toString(),
                        authorAvatarUrl = cachedUser?.avatarUrl.orEmpty(),
                    )
                updatePrDetailCached(key) { it.copy(comments = it.comments + reviewComment) }
            }
            Unit
        }.onFailure { error ->
            if (error is CancellationException) throw error
            Timber.w(error, "Failed to submit pending review %s", pullRequestReviewId)
        }

    override suspend fun deletePendingPullRequestReview(
        repoFullName: String,
        prNumber: Int,
        pullRequestReviewId: String,
    ): Result<Unit> =
        runCatching {
            requireSignedIn("discard pull request review")
            val cleanReviewId = pullRequestReviewId.trim()
            require(cleanReviewId.isNotEmpty()) { "Pending review ID is required" }
            executeGraphQlChecked(
                query = GRAPHQL_DELETE_PR_REVIEW,
                variables =
                    buildJsonObject {
                        put("pullRequestReviewId", cleanReviewId)
                    },
            )
            val key = prCacheKey(repoFullName, prNumber)
            memoryCache.prPendingReviews.put(key, CachedPendingPullRequestReview(null))
            memoryCache.prReviewThreads.invalidate(key)
            pendingReviewsFlow.update { it + (key to null) }
            Unit
        }.onFailure { error ->
            if (error is CancellationException) throw error
            Timber.w(error, "Failed to delete pending review %s", pullRequestReviewId)
        }

    override suspend fun createPullRequestReviewThread(
        owner: String,
        repo: String,
        number: Int,
        path: String,
        startLine: Int?,
        line: Int,
        side: String,
        body: String,
        pullRequestReviewId: String?,
    ): Result<PullRequestReviewThread> =
        runCatchingLogged("Failed to create review thread on %s/%s#%d", owner, repo, number) {
            requireSignedIn("create review thread")
            val cleanPath = path.trim()
            val cleanBody = body.trim()
            val cleanSide = side.trim().uppercase().takeIf { it == "LEFT" || it == "RIGHT" } ?: "RIGHT"
            val cleanReviewId = pullRequestReviewId?.trim()?.takeIf { it.isNotEmpty() }
            require(cleanPath.isNotEmpty()) { "File path is required" }
            require(line > 0) { "Line number must be positive" }
            require(cleanBody.isNotEmpty()) { "Comment body cannot be empty" }

            val pullRequestId =
                if (cleanReviewId == null) {
                    resolvePullRequestNodeId(owner, repo, number)
                } else {
                    null
                }
            val effectiveStartLine = startLine?.takeIf { it in 1 until line }
            val response =
                executeGraphQlChecked(
                    query = GRAPHQL_ADD_PR_REVIEW_THREAD,
                    variables =
                        buildJsonObject {
                            if (pullRequestId != null) {
                                put("pullRequestId", pullRequestId)
                            }
                            if (cleanReviewId != null) {
                                put("pullRequestReviewId", cleanReviewId)
                            }
                            put("path", cleanPath)
                            put("line", line)
                            put("side", cleanSide)
                            put("body", cleanBody)
                            if (effectiveStartLine != null) {
                                put("startLine", effectiveStartLine)
                                put("startSide", cleanSide)
                            }
                        },
                )
            val threadObj =
                response["data"]
                    ?.jsonObject
                    ?.get("addPullRequestReviewThread")
                    ?.jsonObject
                    ?.get("thread")
                    ?.jsonObject
                    ?: error("Missing thread in addPullRequestReviewThread response")
            val parsed =
                threadObj.parseReviewThreadNode()
                    ?: error("Invalid thread payload in addPullRequestReviewThread response")
            val key = prCacheKey("$owner/$repo", number)
            memoryCache.prReviewThreads.invalidate(key)
            if (cleanReviewId != null) {
                var updatedPending: PendingPullRequestReview? = null
                pendingReviewsFlow.update { currentMap ->
                    val existing = currentMap[key]
                    val updated =
                        if (existing != null && existing.reviewId == cleanReviewId) {
                            existing.copy(commentCount = existing.commentCount + 1)
                        } else {
                            PendingPullRequestReview(
                                reviewId = cleanReviewId,
                                commentCount = 1,
                            )
                        }
                    updatedPending = updated
                    currentMap + (key to updated)
                }
                memoryCache.prPendingReviews.put(key, CachedPendingPullRequestReview(updatedPending))
                if (!parsed.isPending) {
                    parsed.copy(
                        isPending = true,
                        comments = parsed.comments.map { it.copy(isPending = true) },
                    )
                } else {
                    parsed
                }
            } else {
                parsed
            }
        }

    override suspend fun setPullRequestFileViewed(
        owner: String,
        repo: String,
        number: Int,
        path: String,
        viewed: Boolean,
    ): Result<Unit> =
        runCatchingLogged("Failed to set file viewed=%s for %s/%s#%d %s", viewed, owner, repo, number, path) {
            requireSignedIn("update file viewed state")
            val cleanPath = path.trim()
            require(cleanPath.isNotEmpty()) { "File path is required" }
            val pullRequestId = resolvePullRequestNodeId(owner, repo, number)
            executeGraphQlChecked(
                query = if (viewed) GRAPHQL_MARK_FILE_AS_VIEWED else GRAPHQL_UNMARK_FILE_AS_VIEWED,
                variables =
                    buildJsonObject {
                        put("pullRequestId", pullRequestId)
                        put("path", cleanPath)
                    },
            )
            val key = prCacheKey("$owner/$repo", number)
            updateDiffFilesCached(key) { current ->
                current.map { file ->
                    if (file.path == cleanPath) file.copy(isViewed = viewed) else file
                }
            }
        }

    override suspend fun getCheckRunAnnotations(
        owner: String,
        repo: String,
        checkRunId: Long,
    ): Result<List<CheckRunAnnotation>> =
        runCatchingLogged("Failed to fetch check run annotations for %s/%s check %d", owner, repo, checkRunId) {
            apiService
                .getCheckRunAnnotations(
                    owner = owner,
                    repo = repo,
                    checkRunId = checkRunId,
                    perPage = 50,
                ).map { it.toCheckRunAnnotation() }
        }

    override suspend fun lockIssue(
        owner: String,
        repo: String,
        number: Int,
        lockReason: String?,
    ): Result<Unit> =
        runCatchingLogged("Failed to lock %s/%s#%d", owner, repo, number) {
            requireSignedIn("lock conversation")
            val request = lockReason?.trim()?.takeIf { it.isNotEmpty() }?.let { LockIssueRequestDto(lockReason = it) }
            val response =
                apiService.lockIssue(
                    owner = owner,
                    repo = repo,
                    issueNumber = number,
                    request = request,
                )
            if (!response.isSuccessful) {
                throw HttpException(response)
            }
            invalidateIssueAndPrCache(owner, repo, number)
        }

    override suspend fun unlockIssue(
        owner: String,
        repo: String,
        number: Int,
    ): Result<Unit> =
        runCatchingLogged("Failed to unlock %s/%s#%d", owner, repo, number) {
            requireSignedIn("unlock conversation")
            val response =
                apiService.unlockIssue(
                    owner = owner,
                    repo = repo,
                    issueNumber = number,
                )
            if (!response.isSuccessful) {
                throw HttpException(response)
            }
            invalidateIssueAndPrCache(owner, repo, number)
        }

    override suspend fun searchRepoIssuesPaged(
        owner: String,
        repo: String,
        isPullRequest: Boolean?,
        state: String?,
        query: String,
        label: String?,
        author: String?,
        sort: String?,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<IssueSummary>> {
        val safePerPage = perPage.coerceIn(1, 100)
        return fetchPagedBody(
            page = page,
            perPage = safePerPage,
            failureMessage = "Repo issue/PR search failed for %s/%s",
            owner,
            repo,
            request = { safePage ->
                val builtQuery =
                    buildRepoIssuesSearchQuery(
                        owner = owner,
                        repo = repo,
                        isPullRequest = isPullRequest,
                        state = state,
                        query = query,
                        label = label,
                        author = author,
                    )
                apiService.searchIssuesPaged(
                    query = builtQuery,
                    sort = sort?.trim()?.takeIf { it.isNotEmpty() },
                    order = null,
                    perPage = safePerPage,
                    page = safePage,
                )
            },
            extractItems = { it.items },
            mapItems = { dtos -> dtos.map { it.toIssueSummary() } },
        )
    }

    // --- Phase 3: Discussions (B1) ---

    override suspend fun getRepoDiscussionCategories(
        owner: String,
        repo: String,
    ): Result<List<DiscussionCategory>> {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        return memoryCache
            .getOrFetchResult(
                namespace = "discussion_categories",
                cache = memoryCache.repoDiscussionCategories,
                key = "${cleanOwner.lowercase()}/${cleanRepo.lowercase()}",
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                val response =
                    executeGraphQlChecked(
                        query = GRAPHQL_FETCH_DISCUSSION_CATEGORIES,
                        variables =
                            buildJsonObject {
                                put("owner", cleanOwner)
                                put("repo", cleanRepo)
                            },
                    )
                val data =
                    response["data"] as? JsonObject
                        ?: throw GitHubErrorException(GitHubError.ServerUnavailable, "Missing GraphQL data")
                val repoObj =
                    data["repository"] as? JsonObject
                        ?: throw GitHubErrorException(GitHubError.NotFound, "Repository not found")
                val nodes = (repoObj["discussionCategories"] as? JsonObject)?.get("nodes") as? JsonArray
                nodes.orEmpty().mapNotNull { el ->
                    (el as? JsonObject)?.parseDiscussionCategoryNode()
                }
            }.onFailureLogged("Failed to fetch discussion categories for %s/%s", owner, repo)
    }

    override suspend fun getRepoDiscussions(
        owner: String,
        repo: String,
        categoryId: String?,
        pageSize: Int,
        after: String?,
    ): Result<CursorPagedResult<DiscussionSummary>> {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        val cleanCategoryId = categoryId?.trim()?.takeIf { it.isNotEmpty() }
        val cleanAfter = after?.trim()?.takeIf { it.isNotEmpty() }
        val safePageSize = pageSize.coerceIn(1, 100)
        val fetchPage: suspend () -> CursorPagedResult<DiscussionSummary> = {
            fetchRepoDiscussionsPage(
                owner = cleanOwner,
                repo = cleanRepo,
                categoryId = cleanCategoryId,
                pageSize = safePageSize,
                after = cleanAfter,
            )
        }
        return if (cleanAfter == null) {
            memoryCache
                .getOrFetchResult(
                    namespace = "discussions",
                    cache = memoryCache.repoDiscussions,
                    key =
                        "${cleanOwner.lowercase()}/${cleanRepo.lowercase()}:" +
                            "${cleanCategoryId.orEmpty()}:$safePageSize",
                    forceRefresh = httpCacheController.isForceRefreshActive,
                ) {
                    fetchPage()
                }.onFailureLogged("Failed to fetch discussions for %s/%s", owner, repo)
        } else {
            runCatchingLogged("Failed to fetch discussions for %s/%s", owner, repo) {
                fetchPage()
            }
        }
    }

    private suspend fun fetchRepoDiscussionsPage(
        owner: String,
        repo: String,
        categoryId: String?,
        pageSize: Int,
        after: String?,
    ): CursorPagedResult<DiscussionSummary> {
        val response =
            executeGraphQlChecked(
                query = GRAPHQL_FETCH_DISCUSSIONS,
                variables =
                    buildJsonObject {
                        put("owner", owner)
                        put("repo", repo)
                        put("first", pageSize)
                        if (categoryId != null) {
                            put("categoryId", categoryId)
                        }
                        if (after != null) {
                            put("after", after)
                        }
                    },
            )
        val data =
            response["data"] as? JsonObject
                ?: throw GitHubErrorException(GitHubError.ServerUnavailable, "Missing GraphQL data")
        val repoObj =
            data["repository"] as? JsonObject
                ?: throw GitHubErrorException(GitHubError.NotFound, "Repository not found")
        val discussionsObj = repoObj["discussions"] as? JsonObject
        val nodes = discussionsObj?.get("nodes") as? JsonArray
        val items =
            nodes.orEmpty().mapNotNull { el ->
                (el as? JsonObject)?.parseDiscussionSummaryNode()
            }
        val pageInfo = discussionsObj?.get("pageInfo") as? JsonObject
        val endCursor =
            pageInfo
                ?.get("endCursor")
                ?.jsonPrimitive
                ?.contentOrNull
                ?.takeIf { it.isNotBlank() }
        val hasNextPage = (pageInfo?.get("hasNextPage")?.jsonPrimitive?.booleanOrNull == true) && endCursor != null
        return CursorPagedResult(
            items = items,
            hasNextPage = hasNextPage,
            endCursor = endCursor,
        )
    }

    override suspend fun getDiscussionDetail(
        owner: String,
        repo: String,
        number: Int,
    ): Result<DiscussionDetail> {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        return memoryCache
            .getOrFetchResult(
                namespace = "discussion_detail",
                cache = memoryCache.discussionDetails,
                key = "${cleanOwner.lowercase()}/${cleanRepo.lowercase()}#$number",
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                val response =
                    executeGraphQlChecked(
                        query = GRAPHQL_FETCH_DISCUSSION_DETAIL,
                        variables =
                            buildJsonObject {
                                put("owner", cleanOwner)
                                put("repo", cleanRepo)
                                put("number", number)
                            },
                    )
                val data =
                    response["data"] as? JsonObject
                        ?: throw GitHubErrorException(GitHubError.ServerUnavailable, "Missing GraphQL data")
                val repoObj =
                    data["repository"] as? JsonObject
                        ?: throw GitHubErrorException(GitHubError.NotFound, "Repository not found")
                val discussionObj =
                    repoObj["discussion"] as? JsonObject
                        ?: throw GitHubErrorException(GitHubError.NotFound, "Discussion #$number not found")
                discussionObj.parseDiscussionDetailNode()
                    ?: throw GitHubErrorException(GitHubError.ServerUnavailable, "Unable to parse discussion #$number")
            }.onFailureLogged("Failed to fetch discussion %s/%s#%d", owner, repo, number)
    }

    override suspend fun createDiscussion(
        owner: String,
        repo: String,
        categoryId: String,
        title: String,
        body: String,
    ): Result<DiscussionSummary> =
        runCatchingLogged("Failed to create discussion in %s/%s", owner, repo) {
            requireSignedIn("create a discussion")
            val trimmedTitle = title.trim()
            require(trimmedTitle.isNotBlank()) { "Discussion title cannot be empty" }
            val repoNodeId = resolveRepositoryNodeId(owner.trim(), repo.trim())
            val response =
                executeGraphQlChecked(
                    query = GRAPHQL_CREATE_DISCUSSION,
                    variables =
                        buildJsonObject {
                            put("repositoryId", repoNodeId)
                            put("categoryId", categoryId.trim())
                            put("title", trimmedTitle)
                            put("body", body.trim())
                        },
                )
            val data =
                response["data"] as? JsonObject
                    ?: throw GitHubErrorException(GitHubError.ServerUnavailable, "Missing GraphQL data")
            val payload =
                data["createDiscussion"] as? JsonObject
                    ?: throw GitHubErrorException(GitHubError.ServerUnavailable, "Missing createDiscussion payload")
            val discussionObj =
                payload["discussion"] as? JsonObject
                    ?: throw GitHubErrorException(GitHubError.ServerUnavailable, "Missing created discussion")
            val created =
                discussionObj.parseDiscussionSummaryNode()
                    ?: throw GitHubErrorException(GitHubError.ServerUnavailable, "Unable to parse created discussion")
            val repoPrefix = "${owner.trim().lowercase()}/${repo.trim().lowercase()}"
            memoryCache.repoDiscussions.invalidateIf { it == repoPrefix || it.startsWith("$repoPrefix:") }
            created
        }

    override suspend fun addDiscussionComment(
        discussionId: String,
        body: String,
        replyToId: String?,
    ): Result<DiscussionComment> =
        runCatchingLogged("Failed to add discussion comment on %s", discussionId) {
            requireSignedIn("comment on a discussion")
            val trimmedBody = body.trim()
            require(trimmedBody.isNotBlank()) { "Comment body cannot be empty" }
            val response =
                executeGraphQlChecked(
                    query = GRAPHQL_ADD_DISCUSSION_COMMENT,
                    variables =
                        buildJsonObject {
                            put("discussionId", discussionId.trim())
                            put("body", trimmedBody)
                            val cleanReplyId = replyToId?.trim()?.takeIf { it.isNotEmpty() }
                            if (cleanReplyId != null) {
                                put("replyToId", cleanReplyId)
                            }
                        },
                )
            val data =
                response["data"] as? JsonObject
                    ?: throw GitHubErrorException(GitHubError.ServerUnavailable, "Missing GraphQL data")
            val payload =
                data["addDiscussionComment"] as? JsonObject
                    ?: throw GitHubErrorException(GitHubError.ServerUnavailable, "Missing addDiscussionComment payload")
            val commentObj =
                payload["comment"] as? JsonObject
                    ?: throw GitHubErrorException(GitHubError.ServerUnavailable, "Missing created discussion comment")
            commentObj.parseDiscussionCommentNode()
                ?: throw GitHubErrorException(GitHubError.ServerUnavailable, "Unable to parse discussion comment")
        }

    override suspend fun markDiscussionCommentAsAnswer(
        commentId: String,
        isAnswer: Boolean,
    ): Result<Unit> =
        runCatchingLogged("Failed to mark discussion comment %s answer=%s", commentId, isAnswer) {
            requireSignedIn("update discussion answer")
            executeGraphQlChecked(
                query = if (isAnswer) GRAPHQL_MARK_DISCUSSION_ANSWER else GRAPHQL_UNMARK_DISCUSSION_ANSWER,
                variables =
                    buildJsonObject {
                        put("id", commentId.trim())
                    },
            )
        }

    // --- Phase 3: File Tree, File CRUD & Branch Management (B2 & B3) ---

    override suspend fun getRepoFileTree(
        owner: String,
        repo: String,
        ref: String,
    ): Result<List<String>> {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        val cleanRef = ref.trim()
        return memoryCache
            .getOrFetchResult(
                namespace = "repo_file_tree",
                cache = memoryCache.repoFileTrees,
                key = "${cleanOwner.lowercase()}/${cleanRepo.lowercase()}:$cleanRef",
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                val response =
                    apiService.getRepoGitTree(
                        owner = cleanOwner,
                        repo = cleanRepo,
                        treeSha = cleanRef,
                        recursive = 1,
                    )
                response.tree
                    .asSequence()
                    .filter { it.type == "blob" && it.path.isNotBlank() }
                    .map { it.path }
                    .sorted()
                    .toList()
            }.onFailureLogged("Failed to fetch file tree for %s/%s@%s", owner, repo, ref)
    }

    override suspend fun upsertRepoFile(
        owner: String,
        repo: String,
        path: String,
        contentUtf8: String,
        commitMessage: String,
        branch: String,
        sha: String?,
    ): Result<String> =
        runCatchingLogged("Failed to upsert file %s in %s/%s", path, owner, repo) {
            requireSignedIn("commit file changes")
            val cleanPath = path.trim().trimStart('/')
            require(cleanPath.isNotBlank()) { "File path cannot be empty" }
            val cleanMessage = commitMessage.trim()
            require(cleanMessage.isNotBlank()) { "Commit message cannot be empty" }
            val encodedContent =
                Base64.getEncoder().encodeToString(
                    contentUtf8.toByteArray(StandardCharsets.UTF_8),
                )
            val result =
                apiService.upsertRepoFile(
                    owner = owner.trim(),
                    repo = repo.trim(),
                    path = cleanPath,
                    request =
                        GitHubUpsertFileRequestDto(
                            message = cleanMessage,
                            content = encodedContent,
                            branch = branch.trim(),
                            sha = sha?.trim()?.takeIf { it.isNotEmpty() },
                        ),
                )
            invalidateRepoCaches(owner.trim(), repo.trim())
            result.commit?.sha?.takeIf { it.isNotBlank() }
                ?: result.content?.sha.orEmpty()
        }

    override suspend fun deleteRepoFile(
        owner: String,
        repo: String,
        path: String,
        commitMessage: String,
        branch: String,
        sha: String,
    ): Result<Unit> =
        runCatchingLogged("Failed to delete file %s in %s/%s", path, owner, repo) {
            requireSignedIn("delete repository files")
            val cleanPath = path.trim().trimStart('/')
            require(cleanPath.isNotBlank()) { "File path cannot be empty" }
            require(sha.isNotBlank()) { "File SHA is required to delete a file" }
            val response =
                apiService.deleteRepoFile(
                    owner = owner.trim(),
                    repo = repo.trim(),
                    path = cleanPath,
                    request =
                        GitHubDeleteFileRequestDto(
                            message = commitMessage.trim().ifBlank { "Delete $cleanPath" },
                            sha = sha.trim(),
                            branch = branch.trim(),
                        ),
                )
            if (!response.isSuccessful) {
                throw HttpException(response)
            }
            invalidateRepoCaches(owner.trim(), repo.trim())
        }

    override suspend fun createBranch(
        owner: String,
        repo: String,
        newBranchName: String,
        fromBranch: String,
    ): Result<Unit> =
        runCatchingLogged(
            "Failed to create branch %s from %s in %s/%s",
            newBranchName,
            fromBranch,
            owner,
            repo,
        ) {
            requireSignedIn("create a branch")
            val cleanNewBranch = newBranchName.trim().removePrefix("refs/heads/")
            val cleanFromBranch = fromBranch.trim().removePrefix("refs/heads/")
            require(cleanNewBranch.isNotBlank()) { "Branch name cannot be empty" }
            require(cleanFromBranch.isNotBlank()) { "Base branch cannot be empty" }
            val baseRef =
                apiService.getGitBranchRef(
                    owner = owner.trim(),
                    repo = repo.trim(),
                    branch = cleanFromBranch,
                )
            val baseSha =
                baseRef.obj.sha.takeIf { it.isNotBlank() }
                    ?: error("Unable to resolve base commit SHA for branch $cleanFromBranch")
            apiService.createGitRef(
                owner = owner.trim(),
                repo = repo.trim(),
                request =
                    GitHubCreateGitRefRequestDto(
                        ref = "refs/heads/$cleanNewBranch",
                        sha = baseSha,
                    ),
            )
            invalidateRepoCaches(owner.trim(), repo.trim())
        }

    override suspend fun deleteBranch(
        owner: String,
        repo: String,
        branchName: String,
    ): Result<Unit> =
        runCatchingLogged("Failed to delete branch %s in %s/%s", branchName, owner, repo) {
            requireSignedIn("delete a branch")
            val cleanBranch = branchName.trim().removePrefix("refs/heads/")
            require(cleanBranch.isNotBlank()) { "Branch name cannot be empty" }
            val response =
                apiService.deleteGitBranchRef(
                    owner = owner.trim(),
                    repo = repo.trim(),
                    branch = cleanBranch,
                )
            if (!response.isSuccessful) {
                throw HttpException(response)
            }
            invalidateRepoCaches(owner.trim(), repo.trim())
        }

    // --- Phase 3: File Commit History & Commit Comments (B4) ---

    override suspend fun getRepoFileCommitsPaged(
        owner: String,
        repo: String,
        path: String,
        ref: String?,
        page: Int,
    ): Result<PagedResult<CommitSummary>> =
        fetchPagedList(
            page = page,
            perPage = 30,
            failureMessage = "Failed to fetch file commits for %s/%s:%s",
            owner,
            repo,
            path,
            request = { safePage ->
                apiService.getRepoCommitsPaged(
                    owner = owner.trim(),
                    repo = repo.trim(),
                    sha = ref?.trim()?.takeIf { it.isNotEmpty() },
                    perPage = 30,
                    page = safePage,
                    path = path.trim().trimStart('/').takeIf { it.isNotEmpty() },
                )
            },
            mapItems = { dtos -> dtos.map { it.toCommitSummary() } },
        )

    override suspend fun getRepoFileBlame(
        owner: String,
        repo: String,
        path: String,
        ref: String,
    ): Result<List<BlameRange>> =
        runCatchingLogged("Failed to fetch file blame for %s/%s@%s:%s", owner, repo, ref, path) {
            val cleanOwner = owner.trim()
            val cleanRepo = repo.trim()
            val cleanPath = path.trim().trimStart('/')
            val cleanRef = ref.trim().ifEmpty { "HEAD" }
            require(cleanOwner.isNotEmpty() && cleanRepo.isNotEmpty() && cleanPath.isNotEmpty()) {
                "Owner, repo, and file path are required for blame"
            }
            val response =
                executeGraphQlChecked(
                    query = REPO_FILE_BLAME_QUERY,
                    variables =
                        buildJsonObject {
                            put("owner", cleanOwner)
                            put("repo", cleanRepo)
                            put("expression", cleanRef)
                            put("path", cleanPath)
                        },
                )
            response.parseRepoFileBlameRanges()
        }

    override suspend fun getCommitComments(
        owner: String,
        repo: String,
        sha: String,
    ): Result<List<CommitCommentItem>> =
        runCatchingLogged("Failed to fetch commit comments for %s/%s@%s", owner, repo, sha) {
            apiService
                .getCommitComments(
                    owner = owner.trim(),
                    repo = repo.trim(),
                    commitSha = sha.trim(),
                    perPage = 100,
                ).map { it.toCommitCommentItem() }
        }

    override suspend fun addCommitComment(
        owner: String,
        repo: String,
        sha: String,
        body: String,
        path: String?,
        line: Int?,
    ): Result<CommitCommentItem> =
        runCatchingLogged("Failed to add commit comment for %s/%s@%s", owner, repo, sha) {
            requireSignedIn("comment on a commit")
            val trimmedBody = body.trim()
            require(trimmedBody.isNotBlank()) { "Comment body cannot be empty" }
            apiService
                .createCommitComment(
                    owner = owner.trim(),
                    repo = repo.trim(),
                    commitSha = sha.trim(),
                    request =
                        GitHubCreateCommitCommentRequestDto(
                            body = trimmedBody,
                            path = path?.trim()?.takeIf { it.isNotEmpty() },
                            line = line,
                        ),
                ).toCommitCommentItem()
        }

    // --- Phase 3: Gist CRUD & Comments (B5) ---

    override suspend fun createGist(
        description: String,
        files: Map<String, String>,
        isPublic: Boolean,
    ): Result<GistSummary> =
        runCatchingLogged("Failed to create gist") {
            requireSignedIn("create a gist")
            require(files.isNotEmpty()) { "A gist must contain at least one file" }
            apiService
                .createGist(
                    request =
                        GitHubCreateGistRequestDto(
                            description = description.trim(),
                            public = isPublic,
                            files = files.mapValues { (_, content) -> GitHubGistFileContentDto(content = content) },
                        ),
                ).toGistSummary()
                .also { created ->
                    memoryCache.invalidateGist(created.id)
                }
        }

    override suspend fun updateGist(
        gistId: String,
        description: String,
        files: Map<String, String?>,
    ): Result<GistSummary> =
        runCatchingLogged("Failed to update gist %s", gistId) {
            requireSignedIn("update a gist")
            val cleanId = gistId.trim()
            apiService
                .updateGist(
                    gistId = cleanId,
                    request =
                        GitHubUpdateGistRequestDto(
                            description = description.trim(),
                            files =
                                files.mapValues { (_, content) ->
                                    content?.let { GitHubGistFileContentDto(content = it) }
                                },
                        ),
                ).toGistSummary()
                .also {
                    memoryCache.invalidateGist(cleanId)
                }
        }

    override suspend fun deleteGist(gistId: String): Result<Unit> =
        runCatchingLogged("Failed to delete gist %s", gistId) {
            requireSignedIn("delete a gist")
            val cleanId = gistId.trim()
            val response = apiService.deleteGist(gistId = cleanId)
            if (!response.isSuccessful) {
                throw HttpException(response)
            }
            memoryCache.invalidateGist(cleanId)
        }

    override suspend fun getGistComments(
        gistId: String,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<GistCommentItem>> {
        val safePerPage = perPage.coerceIn(1, 100)
        return fetchPagedList(
            page = page,
            perPage = safePerPage,
            failureMessage = "Failed to fetch comments for gist %s",
            gistId,
            request = { safePage ->
                apiService.getGistComments(
                    gistId = gistId.trim(),
                    perPage = safePerPage,
                    page = safePage,
                )
            },
            mapItems = { dtos -> dtos.map { it.toGistCommentItem() } },
        )
    }

    override suspend fun addGistComment(
        gistId: String,
        body: String,
    ): Result<GistCommentItem> =
        runCatchingLogged("Failed to add comment to gist %s", gistId) {
            requireSignedIn("comment on a gist")
            val trimmedBody = body.trim()
            require(trimmedBody.isNotBlank()) { "Comment body cannot be empty" }
            apiService
                .createGistComment(
                    gistId = gistId.trim(),
                    request = GitHubCreateCommentRequestDto(body = trimmedBody),
                ).toGistCommentItem()
        }

    // --- Phase 3: Star Lists Write, Org Members & Teams (B7, B8) ---

    override suspend fun createStarList(
        name: String,
        description: String?,
    ): Result<UserStarList> =
        createUserStarList(
            name = name,
            description = description.orEmpty(),
            isPrivate = false,
        )

    override suspend fun deleteStarList(listId: String): Result<Unit> =
        runCatchingLogged("Failed to delete star list %s", listId) {
            requireSignedIn("delete a star list")
            require(listId.isNotBlank()) { "Star list ID cannot be empty" }
            executeGraphQlChecked(
                query = GRAPHQL_DELETE_USER_LIST,
                variables =
                    buildJsonObject {
                        put("listId", listId.trim())
                    },
            )
            val trimmedId = listId.trim()
            val cached =
                memoryCache.viewerStarLists.getFresh(VIEWER_STAR_LISTS_CACHE_KEY)
                    ?: memoryCache.viewerStarLists.getStale(VIEWER_STAR_LISTS_CACHE_KEY)
                    ?: loadPersistedViewerStarLists()?.lists
            if (cached != null) {
                val updated = cached.filterNot { it.id == trimmedId }
                memoryCache.viewerStarLists.put(VIEWER_STAR_LISTS_CACHE_KEY, updated)
                persistViewerStarLists(updated)
            }
        }

    override suspend fun updateRepoStarLists(
        owner: String,
        repo: String,
        listIds: List<String>,
    ): Result<List<String>> =
        runCatchingLogged("Failed to update star lists for %s/%s", owner, repo) {
            requireSignedIn("update star lists")
            val repoNodeId = resolveRepositoryNodeId(owner.trim(), repo.trim())
            updateRepoStarLists(
                owner = owner.trim(),
                name = repo.trim(),
                repoNodeId = repoNodeId,
                listIds = listIds,
            ).getOrThrow()
        }

    override suspend fun getOrgMembersPaged(
        org: String,
        page: Int,
    ): Result<PagedResult<UserSummary>> =
        fetchPagedList(
            page = page,
            perPage = 30,
            failureMessage = "Failed to fetch members for org %s",
            org,
            request = { safePage ->
                apiService.getOrgMembersPaged(
                    org = org.trim(),
                    perPage = 30,
                    page = safePage,
                )
            },
            mapItems = { dtos -> dtos.map { it.toUserSummary() } },
        )

    override suspend fun getOrgTeams(org: String): Result<List<OrgTeamSummary>> {
        val cleanOrg = org.trim()
        return memoryCache
            .getOrFetchResult(
                namespace = "org_teams",
                cache = memoryCache.orgTeams,
                key = cleanOrg.lowercase(),
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                apiService
                    .getOrgTeams(org = cleanOrg, perPage = 100)
                    .map { it.toOrgTeamSummary() }
            }.onFailureLogged("Failed to fetch teams for org %s", org)
    }

    // --- Phase 3: Repo Governance, Actions Artifacts & Security Alerts (B9, B10, B12) ---

    override suspend fun getRepoContributorStats(
        owner: String,
        repo: String,
    ): Result<List<RepoContributor>> {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        return memoryCache
            .getOrFetchResult(
                namespace = "repo_contributor_stats",
                cache = memoryCache.repoContributorStats,
                key = "${cleanOwner.lowercase()}/${cleanRepo.lowercase()}",
                forceRefresh = httpCacheController.isForceRefreshActive,
            ) {
                apiService
                    .getRepoContributorStats(
                        owner = cleanOwner,
                        repo = cleanRepo,
                        perPage = 50,
                    ).map { it.toRepoContributor() }
            }.onFailureLogged("Failed to fetch contributors for %s/%s", owner, repo)
    }

    override suspend fun updateRepoTopics(
        owner: String,
        repo: String,
        topics: List<String>,
    ): Result<List<String>> =
        runCatchingLogged("Failed to update topics for %s/%s", owner, repo) {
            requireSignedIn("update repository topics")
            val normalized =
                topics
                    .map { it.trim().lowercase() }
                    .filter { it.isNotEmpty() }
                    .distinct()
            val response =
                apiService.replaceRepoTopics(
                    owner = owner.trim(),
                    repo = repo.trim(),
                    request = GitHubReplaceTopicsRequestDto(names = normalized),
                )
            invalidateRepoCaches(owner.trim(), repo.trim())
            response.names
        }

    override suspend fun getRepoSettings(
        owner: String,
        repo: String,
    ): Result<RepoSettings> {
        val cleanOwner = owner.trim()
        val cleanRepo = repo.trim()
        return getRepoMetadata(cleanOwner, cleanRepo)
            .map { it.toRepoSettings() }
            .onFailureCancellable { error ->
                Timber.w(error, "Failed to fetch settings for %s/%s", cleanOwner, cleanRepo)
            }
    }

    override suspend fun updateRepoSettings(
        owner: String,
        repo: String,
        request: UpdateRepoSettingsRequest,
    ): Result<RepoSettings> =
        runCatchingLogged("Failed to update settings for %s/%s", owner, repo) {
            requireSignedIn("update repository settings")
            val cleanOwner = owner.trim()
            val cleanRepo = repo.trim()
            val updatedDto =
                apiService.updateRepo(
                    owner = cleanOwner,
                    repo = cleanRepo,
                    request =
                        GitHubUpdateRepoRequestDto(
                            description = request.description,
                            homepage = request.homepage,
                            private = request.isPrivate,
                            defaultBranch = request.defaultBranch,
                            hasIssues = request.hasIssues,
                            hasProjects = request.hasProjects,
                            hasWiki = request.hasWiki,
                            hasDiscussions = request.hasDiscussions,
                            isTemplate = request.isTemplate,
                            allowSquashMerge = request.allowSquashMerge,
                            allowMergeCommit = request.allowMergeCommit,
                            allowRebaseMerge = request.allowRebaseMerge,
                            deleteBranchOnMerge = request.deleteBranchOnMerge,
                            archived = request.isArchived,
                        ),
                )
            invalidateRepoCaches(cleanOwner, cleanRepo)
            val existing =
                withContext(Dispatchers.IO) {
                    repoDao.getByFullName(cleanOwner, cleanRepo)
                }
            val refreshedSummary =
                updatedDto.toSummary(
                    isPinned = existing?.isPinned ?: false,
                    isStarred = existing?.isStarred ?: false,
                    readmePreview = existing?.readmePreview.orEmpty(),
                )
            withContext(Dispatchers.IO) {
                repoDao.upsertAll(listOf(refreshedSummary.toEntity()))
            }
            updatedDto.toRepoSettings()
        }

    override suspend fun createRelease(
        owner: String,
        repo: String,
        tagName: String,
        name: String,
        body: String,
        draft: Boolean,
        prerelease: Boolean,
    ): Result<ReleaseItem> =
        runCatchingLogged("Failed to create release %s for %s/%s", tagName, owner, repo) {
            requireSignedIn("create a release")
            val cleanTag = tagName.trim()
            require(cleanTag.isNotBlank()) { "Tag name cannot be empty" }
            val result =
                apiService
                    .createRelease(
                        owner = owner.trim(),
                        repo = repo.trim(),
                        request =
                            GitHubCreateReleaseRequestDto(
                                tagName = cleanTag,
                                name = name.trim().ifBlank { cleanTag },
                                body = body,
                                draft = draft,
                                prerelease = prerelease,
                            ),
                    ).toReleaseItem()
            invalidateRepoCaches(owner.trim(), repo.trim())
            result
        }

    override suspend fun updateRelease(
        owner: String,
        repo: String,
        releaseId: Long,
        tagName: String,
        name: String,
        body: String,
        draft: Boolean,
        prerelease: Boolean,
    ): Result<ReleaseItem> =
        runCatchingLogged("Failed to update release %d for %s/%s", releaseId, owner, repo) {
            requireSignedIn("update a release")
            val result =
                apiService
                    .updateRelease(
                        owner = owner.trim(),
                        repo = repo.trim(),
                        releaseId = releaseId,
                        request =
                            GitHubUpdateReleaseRequestDto(
                                tagName = tagName.trim().takeIf { it.isNotEmpty() },
                                name = name.trim(),
                                body = body,
                                draft = draft,
                                prerelease = prerelease,
                            ),
                    ).toReleaseItem()
            invalidateRepoCaches(owner.trim(), repo.trim())
            result
        }

    override suspend fun deleteRelease(
        owner: String,
        repo: String,
        releaseId: Long,
    ): Result<Unit> =
        runCatchingLogged("Failed to delete release %d for %s/%s", releaseId, owner, repo) {
            requireSignedIn("delete a release")
            val response =
                apiService.deleteRelease(
                    owner = owner.trim(),
                    repo = repo.trim(),
                    releaseId = releaseId,
                )
            if (!response.isSuccessful) {
                throw HttpException(response)
            }
            invalidateRepoCaches(owner.trim(), repo.trim())
        }

    override suspend fun generateReleaseNotes(
        owner: String,
        repo: String,
        tagName: String,
    ): Result<String> =
        runCatchingLogged("Failed to generate release notes for %s/%s@%s", owner, repo, tagName) {
            requireSignedIn("generate release notes")
            val cleanTag = tagName.trim()
            require(cleanTag.isNotBlank()) { "Tag name cannot be empty" }
            val response =
                apiService.generateReleaseNotes(
                    owner = owner.trim(),
                    repo = repo.trim(),
                    request = GitHubGenerateReleaseNotesRequestDto(tagName = cleanTag),
                )
            response.body.ifBlank { response.name }
        }

    override suspend fun getWorkflowRunArtifacts(
        owner: String,
        repo: String,
        runId: Long,
    ): Result<List<WorkflowArtifact>> =
        runCatchingLogged("Failed to fetch artifacts for %s/%s run %d", owner, repo, runId) {
            apiService
                .getWorkflowRunArtifacts(
                    owner = owner.trim(),
                    repo = repo.trim(),
                    runId = runId,
                    perPage = 50,
                ).artifacts
                .map { it.toWorkflowArtifact() }
        }

    override suspend fun resolveArtifactDownloadUrl(
        owner: String,
        repo: String,
        artifactId: Long,
    ): Result<String> =
        runCatchingLogged("Failed to resolve artifact %d download URL for %s/%s", artifactId, owner, repo) {
            requireSignedIn("download workflow artifacts")
            val baseClient = okHttpClient ?: OkHttpClient()
            val noRedirectClient =
                baseClient
                    .newBuilder()
                    .followRedirects(false)
                    .followSslRedirects(false)
                    .build()
            val url =
                "https://api.github.com/repos/${owner.trim()}/${repo.trim()}/" +
                    "actions/artifacts/$artifactId/zip"
            val request =
                Request
                    .Builder()
                    .url(url)
                    .get()
                    .header("Accept", "application/vnd.github+json")
                    .build()
            withContext(Dispatchers.IO) {
                noRedirectClient.newCall(request).execute().use { response ->
                    if (response.code in 300..399) {
                        val location =
                            response.header("Location")?.takeIf { it.isNotBlank() }
                                ?: error("Artifact download redirect missing Location header")
                        val resolvedUrl =
                            response.request.url.resolve(location)
                                ?: error("Artifact download redirect has invalid Location URL")
                        if (!resolvedUrl.isHttps) {
                            error("Artifact download redirect must use HTTPS")
                        }
                        resolvedUrl.toString()
                    } else if (response.isSuccessful) {
                        if (!response.request.url.isHttps) {
                            error("Artifact download URL must use HTTPS")
                        }
                        response.request.url.toString()
                    } else {
                        error("Failed to resolve artifact download URL (HTTP ${response.code})")
                    }
                }
            }
        }

    override suspend fun getDependabotAlerts(
        owner: String,
        repo: String,
        after: String?,
        perPage: Int,
    ): Result<CursorPagedResult<SecurityAlertItem>> =
        runCatchingLogged("Failed to fetch Dependabot alerts for %s/%s", owner, repo) {
            val safePerPage = perPage.coerceIn(1, 100)
            val cleanAfter = after?.trim()?.takeIf { it.isNotEmpty() }
            val response =
                apiService.getDependabotAlerts(
                    owner = owner.trim(),
                    repo = repo.trim(),
                    state = null,
                    perPage = safePerPage,
                    after = cleanAfter,
                )
            val items = response.requireBody().map { it.toSecurityAlertItem() }
            val nextCursor = GitHubLinkHeaderParser.parseCursorParam(response.headers()["Link"])
            CursorPagedResult(
                items = items,
                hasNextPage = nextCursor != null,
                endCursor = nextCursor,
            )
        }

    // --- Phase 4: Local Saved Replies (B11) & Offline Pending Actions ---

    override fun observeSavedReplies(): Flow<List<SavedReply>> =
        savedReplyDao
            ?.observeAll()
            ?.map { entities ->
                entities.map { entity ->
                    SavedReply(
                        id = entity.id,
                        title = entity.title,
                        body = entity.body,
                        updatedAtMs = entity.updatedAtMs,
                    )
                }
            }?.distinctUntilChanged()
            ?: flowOf(emptyList())

    override fun observeSavedReplyCount(): Flow<Int> =
        savedReplyDao?.observeCount()?.distinctUntilChanged()
            ?: flowOf(0)

    override suspend fun saveSavedReply(
        title: String,
        body: String,
        id: Long,
    ): Result<Long> =
        runCatchingLogged("Failed to save saved reply") {
            val dao = savedReplyDao ?: error("Saved replies storage is unavailable")
            val cleanTitle = title.trim()
            val cleanBody = body.trim()
            require(cleanTitle.isNotEmpty()) { "Saved reply title cannot be empty" }
            require(cleanBody.isNotEmpty()) { "Saved reply body cannot be empty" }
            dao.upsert(
                SavedReplyEntity(
                    id = id.coerceAtLeast(0L),
                    title = cleanTitle,
                    body = cleanBody,
                    updatedAtMs = clock(),
                ),
            )
        }

    override suspend fun deleteSavedReply(id: Long): Result<Unit> =
        runCatchingLogged("Failed to delete saved reply id=%d", id) {
            val dao = savedReplyDao ?: error("Saved replies storage is unavailable")
            dao.deleteById(id)
        }

    override fun observeSavedInboxFilters(): Flow<List<SavedInboxFilter>> =
        savedInboxFilterDao
            ?.observeAll()
            ?.map { entities ->
                entities.map { entity -> entity.toDomainModel() }
            }?.distinctUntilChanged()
            ?: flowOf(emptyList())

    override suspend fun saveInboxFilter(
        name: String,
        baseFilterKey: String,
        repoFullName: String?,
        reason: NotificationReason?,
        searchQuery: String,
        id: Long,
    ): Result<SavedInboxFilter> =
        runCatchingLogged("Failed to save inbox filter") {
            val dao = savedInboxFilterDao ?: error("Saved inbox filters storage is unavailable")
            val cleanName = SavedInboxFilter.normalizeName(name)
            require(cleanName.isNotEmpty()) { "Filter name cannot be empty" }
            require(cleanName.length <= SavedInboxFilter.MAX_NAME_LENGTH) {
                "Filter name cannot exceed ${SavedInboxFilter.MAX_NAME_LENGTH} characters"
            }
            val cleanBaseFilter = SavedInboxFilter.normalizeBaseFilterKey(baseFilterKey)
            val cleanRepo = SavedInboxFilter.normalizeRepoFullName(repoFullName)
            val cleanQuery = SavedInboxFilter.normalizeSearchQuery(searchQuery)
            require(
                SavedInboxFilter.hasActiveCriteria(
                    baseFilterKey = cleanBaseFilter,
                    repoFullName = cleanRepo,
                    reason = reason,
                    searchQuery = cleanQuery,
                ),
            ) { "Select at least one filter criterion beyond All" }

            val now = clock()
            val existing = if (id > 0L) withContext(Dispatchers.IO) { dao.getById(id) } else null
            val sortOrder =
                existing?.sortOrder ?: (withContext(Dispatchers.IO) { dao.getMaxSortOrder() } + 1)
            val createdAtMs = existing?.createdAtMs ?: now
            val entity =
                SavedInboxFilterEntity(
                    id = existing?.id ?: 0L,
                    name = cleanName,
                    baseFilter = cleanBaseFilter,
                    repoFullName = cleanRepo,
                    reason = reason?.name,
                    searchQuery = cleanQuery,
                    sortOrder = sortOrder,
                    createdAtMs = createdAtMs,
                    updatedAtMs = now,
                )
            val savedId = withContext(Dispatchers.IO) { dao.upsert(entity) }
            entity.copy(id = if (existing != null) existing.id else savedId).toDomainModel()
        }

    override suspend fun reorderSavedInboxFilters(orderedIds: List<Long>): Result<Unit> =
        runCatchingLogged("Failed to reorder saved inbox filters") {
            val dao = savedInboxFilterDao ?: error("Saved inbox filters storage is unavailable")
            if (orderedIds.isEmpty()) return@runCatchingLogged
            withContext(Dispatchers.IO) {
                dao.reorder(orderedIds = orderedIds, updatedAtMs = clock())
            }
        }

    override suspend fun deleteSavedInboxFilter(id: Long): Result<Unit> =
        runCatchingLogged("Failed to delete saved inbox filter id=%d", id) {
            val dao = savedInboxFilterDao ?: error("Saved inbox filters storage is unavailable")
            withContext(Dispatchers.IO) {
                dao.deleteById(id)
            }
        }

    override fun observeLastSelectedInboxFilter(): Flow<InboxFilterSelection?> =
        preferences.inboxLastSelectedFilter
            .map { raw -> InboxFilterSelection.fromStorageValue(raw) }
            .distinctUntilChanged()

    override suspend fun setLastSelectedInboxFilter(selection: InboxFilterSelection?) {
        preferences.setInboxLastSelectedFilter(selection?.toStorageValue())
    }

    private fun SavedInboxFilterEntity.toDomainModel(): SavedInboxFilter =
        SavedInboxFilter(
            id = id,
            name = name,
            baseFilterKey = SavedInboxFilter.normalizeBaseFilterKey(baseFilter),
            repoFullName = SavedInboxFilter.normalizeRepoFullName(repoFullName),
            reason =
                reason?.let { raw ->
                    NotificationReason.entries.firstOrNull { it.name == raw }
                },
            searchQuery = searchQuery,
            sortOrder = sortOrder,
            createdAtMs = createdAtMs,
            updatedAtMs = updatedAtMs,
        )

    override fun observeSavedSearches(): Flow<List<SavedSearch>> =
        savedSearchDao
            ?.observeAll()
            ?.map { entities -> entities.map { entity -> entity.toDomainModel() } }
            ?.distinctUntilChanged()
            ?: flowOf(emptyList())

    override fun observePinnedSavedSearches(): Flow<List<SavedSearch>> =
        savedSearchDao
            ?.observePinnedToHome()
            ?.map { entities -> entities.map { entity -> entity.toDomainModel() } }
            ?.distinctUntilChanged()
            ?: flowOf(emptyList())

    override suspend fun saveSearch(
        name: String,
        query: String,
        scope: SearchScope,
        issuePrStateFilter: IssuePrStateFilter?,
        issuePrSort: IssuePrSortOption?,
        pinnedToHome: Boolean,
        id: Long,
    ): Result<SavedSearch> =
        runCatchingLogged("Failed to save search") {
            val dao = savedSearchDao ?: error("Saved searches storage is unavailable")
            val cleanName = SavedSearch.normalizeName(name)
            require(cleanName.isNotEmpty()) { "Saved search name cannot be empty" }
            require(cleanName.length <= SavedSearch.MAX_NAME_LENGTH) {
                "Saved search name cannot exceed ${SavedSearch.MAX_NAME_LENGTH} characters"
            }
            val cleanQuery = SavedSearch.normalizeQuery(query)
            require(cleanQuery.isNotEmpty()) { "Search query cannot be empty" }

            val effectiveStateFilter =
                if (SavedSearch.supportsIssuePrFilters(scope)) issuePrStateFilter else null
            val effectiveSort = if (SavedSearch.supportsIssuePrFilters(scope)) issuePrSort else null
            val now = clock()
            val existing = if (id > 0L) withContext(Dispatchers.IO) { dao.getById(id) } else null
            val sortOrder =
                existing?.sortOrder ?: (withContext(Dispatchers.IO) { dao.getMaxSortOrder() } + 1)
            val createdAtMs = existing?.createdAtMs ?: now
            val criteriaUnchanged =
                existing != null &&
                    existing.query == cleanQuery &&
                    existing.scope == scope.name &&
                    existing.issuePrStateFilter == effectiveStateFilter?.name
            val entity =
                SavedSearchEntity(
                    id = existing?.id ?: 0L,
                    name = cleanName,
                    query = cleanQuery,
                    scope = scope.name,
                    issuePrStateFilter = effectiveStateFilter?.name,
                    issuePrSort = effectiveSort?.name,
                    pinnedToHome = pinnedToHome,
                    sortOrder = sortOrder,
                    lastMatchCount = if (criteriaUnchanged) existing.lastMatchCount else null,
                    lastCountUpdatedAtMs =
                        if (criteriaUnchanged) existing.lastCountUpdatedAtMs else null,
                    createdAtMs = createdAtMs,
                    updatedAtMs = now,
                )
            val savedId = withContext(Dispatchers.IO) { dao.upsert(entity) }
            entity.copy(id = existing?.id ?: savedId).toDomainModel()
        }

    override suspend fun setSavedSearchPinnedToHome(
        id: Long,
        pinnedToHome: Boolean,
    ): Result<Unit> =
        runCatchingLogged(
            "Failed to update pinned state for saved search id=%d",
            id,
        ) {
            val dao = savedSearchDao ?: error("Saved searches storage is unavailable")
            withContext(Dispatchers.IO) {
                dao.setPinnedToHome(
                    id = id,
                    pinnedToHome = pinnedToHome,
                    updatedAtMs = clock(),
                )
            }
        }

    override suspend fun reorderSavedSearches(orderedIds: List<Long>): Result<Unit> =
        runCatchingLogged("Failed to reorder saved searches") {
            val dao = savedSearchDao ?: error("Saved searches storage is unavailable")
            if (orderedIds.isEmpty()) return@runCatchingLogged
            withContext(Dispatchers.IO) {
                dao.reorder(orderedIds = orderedIds, updatedAtMs = clock())
            }
        }

    override suspend fun deleteSavedSearch(id: Long): Result<Unit> =
        runCatchingLogged("Failed to delete saved search id=%d", id) {
            val dao = savedSearchDao ?: error("Saved searches storage is unavailable")
            withContext(Dispatchers.IO) {
                dao.deleteById(id)
            }
        }

    override suspend fun refreshPinnedSavedSearchCounts(
        forceRefresh: Boolean,
        ttlMs: Long,
    ): Result<Map<Long, Int>> =
        runCatchingLogged("Failed to refresh pinned saved search counts") {
            val dao = savedSearchDao ?: return@runCatchingLogged emptyMap()
            val pinned =
                withContext(Dispatchers.IO) { dao.getPinnedToHomeOnce() }
                    .map { it.toDomainModel() }
            if (pinned.isEmpty()) return@runCatchingLogged emptyMap()

            val now = clock()
            val stale =
                pinned.filter { entry ->
                    forceRefresh || !entry.isCountFresh(nowMs = now, ttlMs = ttlMs)
                }
            if (stale.isEmpty()) {
                return@runCatchingLogged pinned
                    .mapNotNull { entry ->
                        entry.lastMatchCount?.let { count -> entry.id to count }
                    }.toMap()
            }

            val refreshed = ConcurrentHashMap<Long, Int>()
            pinned.forEach { entry ->
                entry.lastMatchCount?.let { refreshed[entry.id] = it }
            }

            val nonBlankStale = stale.filter { it.query.isNotBlank() }
            if (nonBlankStale.isEmpty()) {
                return@runCatchingLogged refreshed.toMap()
            }

            val (graphQlEntries, restOnlyEntries) = nonBlankStale.partition { isGraphQlCountEligible(it.scope) }
            val pendingCounts = ConcurrentHashMap<Long, Int>()
            val restFallbackEntries =
                fetchSavedSearchCountsViaGraphQl(
                    entries = graphQlEntries,
                    pendingCounts = pendingCounts,
                    refreshed = refreshed,
                )

            val restTargets = restOnlyEntries + restFallbackEntries
            if (restTargets.isNotEmpty()) {
                fetchSavedSearchCountsViaRest(
                    entries = restTargets,
                    pendingCounts = pendingCounts,
                    refreshed = refreshed,
                )
            }

            if (pendingCounts.isNotEmpty()) {
                val updatedAt = clock()
                withContext(Dispatchers.IO) {
                    dao.updateMatchCounts(
                        countsById = pendingCounts.toMap(),
                        lastCountUpdatedAtMs = updatedAt,
                    )
                }
            }
            refreshed.toMap()
        }

    private suspend fun fetchSavedSearchCountsViaGraphQl(
        entries: List<SavedSearch>,
        pendingCounts: ConcurrentHashMap<Long, Int>,
        refreshed: ConcurrentHashMap<Long, Int>,
    ): List<SavedSearch> {
        if (entries.isEmpty()) return emptyList()
        val fallbackEntries = mutableListOf<SavedSearch>()
        entries.chunked(SAVED_SEARCH_GRAPHQL_BATCH_SIZE).forEach { chunk ->
            val request = buildSavedSearchCountsGraphQlRequest(chunk)
            val response =
                try {
                    apiService.executeGraphQl(request)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Timber.w(
                        error,
                        "Failed to batch-fetch %d saved search counts via GraphQL; falling back to REST",
                        chunk.size,
                    )
                    fallbackEntries.addAll(chunk)
                    return@forEach
                }

            val data = response["data"] as? JsonObject
            if (data == null) {
                Timber.w(
                    "GraphQL batch fetch for %d saved search counts returned no data (%s); falling back to REST",
                    chunk.size,
                    response.extractGraphQlErrorMessage() ?: "missing data",
                )
                fallbackEntries.addAll(chunk)
                return@forEach
            }

            val errors = response["errors"] as? JsonArray
            if (!errors.isNullOrEmpty()) {
                Timber.w(
                    "GraphQL batch fetch for %d saved search counts returned %d partial error(s): %s",
                    chunk.size,
                    errors.size,
                    response.extractGraphQlErrorMessage(),
                )
            }

            val parsedCounts = parseSavedSearchCountsGraphQlData(data, chunk)
            chunk.forEach { entry ->
                val count = parsedCounts[entry.id]
                if (count != null) {
                    pendingCounts[entry.id] = count
                    refreshed[entry.id] = count
                } else {
                    fallbackEntries.add(entry)
                }
            }
        }
        return fallbackEntries
    }

    private suspend fun fetchSavedSearchCountsViaRest(
        entries: List<SavedSearch>,
        pendingCounts: ConcurrentHashMap<Long, Int>,
        refreshed: ConcurrentHashMap<Long, Int>,
    ) {
        val semaphore = Semaphore(SAVED_SEARCH_COUNT_MAX_CONCURRENCY)
        val rateLimited = AtomicBoolean(false)
        coroutineScope {
            entries
                .map { entry ->
                    async {
                        if (rateLimited.get()) return@async
                        semaphore.withPermit {
                            if (rateLimited.get()) return@withPermit
                            try {
                                val totalCount = fetchSavedSearchMatchCount(entry)
                                if (totalCount != null) {
                                    pendingCounts[entry.id] = totalCount
                                    refreshed[entry.id] = totalCount
                                }
                            } catch (error: CancellationException) {
                                throw error
                            } catch (error: HttpException) {
                                val code = error.code()
                                if (code == HTTP_TOO_MANY_REQUESTS ||
                                    (code == HTTP_FORBIDDEN && isRateLimitError(error))
                                ) {
                                    rateLimited.set(true)
                                }
                                Timber.w(
                                    error,
                                    "Saved search count refresh HTTP %d for id=%d",
                                    code,
                                    entry.id,
                                )
                            } catch (error: Exception) {
                                Timber.w(
                                    error,
                                    "Saved search count refresh failed for id=%d",
                                    entry.id,
                                )
                            }
                        }
                    }
                }.awaitAll()
        }
    }

    private suspend fun fetchSavedSearchMatchCount(savedSearch: SavedSearch): Int? {
        val trimmed = savedSearch.query.trim()
        if (trimmed.isEmpty()) return null
        return when (savedSearch.scope) {
            SearchScope.REPOSITORIES -> {
                val response =
                    apiService.searchRepositoriesPaged(query = trimmed, perPage = 1, page = 1)
                extractSearchTotalCount(response) { it.totalCount }
            }
            SearchScope.USERS -> {
                val response = apiService.searchUsersPaged(query = trimmed, perPage = 1, page = 1)
                extractSearchTotalCount(response) { it.totalCount }
            }
            SearchScope.ISSUES -> {
                val qualified =
                    buildQualifiedSavedIssuePrQuery(
                        baseQuery = trimmed,
                        scope = SearchScope.ISSUES,
                        stateFilter = savedSearch.issuePrStateFilter,
                    )
                val response = apiService.searchIssuesPaged(query = qualified, perPage = 1, page = 1)
                extractSearchTotalCount(response) { it.totalCount }
            }
            SearchScope.PULL_REQUESTS -> {
                val qualified =
                    buildQualifiedSavedIssuePrQuery(
                        baseQuery = trimmed,
                        scope = SearchScope.PULL_REQUESTS,
                        stateFilter = savedSearch.issuePrStateFilter,
                    )
                val response = apiService.searchIssuesPaged(query = qualified, perPage = 1, page = 1)
                extractSearchTotalCount(response) { it.totalCount }
            }
            SearchScope.CODE -> {
                val response = apiService.searchCodePaged(query = trimmed, perPage = 1, page = 1)
                extractSearchTotalCount(response) { it.totalCount }
            }
            SearchScope.COMMITS -> {
                val response = apiService.searchCommitsPaged(query = trimmed, perPage = 1, page = 1)
                extractSearchTotalCount(response) { it.totalCount }
            }
        }
    }

    private fun <T> extractSearchTotalCount(
        response: Response<T>,
        extract: (T) -> Int,
    ): Int {
        if (!response.isSuccessful) {
            throw HttpException(response)
        }
        val body = response.body() ?: return 0
        return extract(body).coerceAtLeast(0)
    }

    private fun buildQualifiedSavedIssuePrQuery(
        baseQuery: String,
        scope: SearchScope,
        stateFilter: IssuePrStateFilter?,
    ): String =
        qualifySavedIssuePrQuery(
            baseQuery = baseQuery,
            scope = scope,
            stateFilter = stateFilter,
        )

    private fun SavedSearchEntity.toDomainModel(): SavedSearch =
        SavedSearch(
            id = id,
            name = name,
            query = query,
            scope =
                SearchScope.entries.firstOrNull { it.name.equals(scope, ignoreCase = true) }
                    ?: SearchScope.REPOSITORIES,
            issuePrStateFilter =
                issuePrStateFilter?.let { raw ->
                    IssuePrStateFilter.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
                },
            issuePrSort =
                issuePrSort?.let { raw ->
                    IssuePrSortOption.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
                },
            pinnedToHome = pinnedToHome,
            sortOrder = sortOrder,
            lastMatchCount = lastMatchCount,
            lastCountUpdatedAtMs = lastCountUpdatedAtMs,
            createdAtMs = createdAtMs,
            updatedAtMs = updatedAtMs,
        )

    override fun observeOfflineActionQueuedEvents(): Flow<OfflineActionQueuedEvent> =
        offlineActionQueuedEvents.asSharedFlow()

    override fun observePendingActions(): Flow<List<OfflinePendingAction>> {
        val dao = offlinePendingActionDao ?: return flowOf(emptyList())
        return combine(
            dao.observeAll(),
            preferences.activeAccountLogin,
            preferences.cachedUserFlow,
        ) { entities, activeLoginPref, cachedUser ->
            val activeLogin =
                activeLoginPref?.takeIf { it.isNotBlank() }
                    ?: cachedUser?.login?.takeIf { it.isNotBlank() }
            entities
                .filter { entity -> matchesOfflineAccountScope(entity.accountLogin, activeLogin) }
                .map { entity ->
                    OfflinePendingAction(
                        id = entity.id,
                        accountLogin = entity.accountLogin,
                        actionType = entity.actionType,
                        targetKey = entity.targetKey,
                        payloadJson = entity.payloadJson,
                        status = entity.status,
                        retryCount = entity.retryCount,
                        createdAtMs = entity.createdAtMs,
                    )
                }
        }.distinctUntilChanged()
    }

    override suspend fun retryFailedAction(actionId: Long): Result<Int> {
        val dao = offlinePendingActionDao ?: return Result.success(0)
        return try {
            dao.updateStatus(
                id = actionId,
                status = OfflinePendingAction.STATUS_PENDING,
                retryCount = 0,
            )
            replayPendingActionsWithSyncFallback(dao)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Result.failure(error)
        }
    }

    override suspend fun retryAllFailedActions(): Result<Int> {
        val dao = offlinePendingActionDao ?: return Result.success(0)
        return try {
            val activeLogin = resolveActiveOfflineAccountLoginOrNull()
            val failedRows =
                queryOfflineActionsForAccount(
                    dao = dao,
                    activeLogin = activeLogin,
                    status = OfflinePendingAction.STATUS_FAILED,
                )
            if (failedRows.isEmpty()) return Result.success(0)
            failedRows
                .map { it.id }
                .chunked(OFFLINE_ACTION_BATCH_CHUNK_SIZE)
                .forEach { chunk ->
                    dao.updateStatusByIds(
                        ids = chunk,
                        status = OfflinePendingAction.STATUS_PENDING,
                        retryCount = 0,
                    )
                }
            replayPendingActionsWithSyncFallback(dao)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Result.failure(error)
        }
    }

    private suspend fun replayPendingActionsWithSyncFallback(dao: OfflinePendingActionDao): Result<Int> {
        var shouldTriggerFallback = true
        return try {
            val result = replayPendingActions()
            if (result.isSuccess) {
                shouldTriggerFallback = hasPendingActionsForActiveAccount(dao)
            }
            result
        } finally {
            if (shouldTriggerFallback) {
                offlineSyncTrigger?.triggerImmediateSync()
            }
        }
    }

    private suspend fun hasPendingActionsForActiveAccount(dao: OfflinePendingActionDao): Boolean =
        runCatching {
            val activeLogin = resolveActiveOfflineAccountLoginOrNull()
            queryOfflineActionsForAccount(
                dao = dao,
                activeLogin = activeLogin,
                status = OfflinePendingAction.STATUS_PENDING,
            ).isNotEmpty()
        }.getOrElse { error ->
            if (error is CancellationException) throw error
            true
        }

    override suspend fun discardPendingAction(actionId: Long): Result<Unit> =
        runCatchingLogged("Failed to discard offline action id=%d", actionId) {
            offlinePendingActionDao?.deleteById(actionId)
        }

    override suspend fun discardAllFailedActions(): Result<Int> =
        runCatchingLogged("Failed to discard failed offline actions") {
            val dao = offlinePendingActionDao ?: return@runCatchingLogged 0
            val activeLogin = resolveActiveOfflineAccountLoginOrNull()
            val failedRows =
                queryOfflineActionsForAccount(
                    dao = dao,
                    activeLogin = activeLogin,
                    status = OfflinePendingAction.STATUS_FAILED,
                )
            if (failedRows.isEmpty()) return@runCatchingLogged 0
            failedRows
                .map { it.id }
                .chunked(OFFLINE_ACTION_BATCH_CHUNK_SIZE)
                .forEach { chunk -> dao.deleteByIds(chunk) }
            failedRows.size
        }

    override suspend fun replayPendingActions(): Result<Int> {
        val dao = offlinePendingActionDao ?: return Result.success(0)
        return try {
            offlineActionReplayMutex.withLock {
                val activeLogin = resolveActiveOfflineAccountLoginOrNull()
                val pending =
                    queryOfflineActionsForAccount(
                        dao = dao,
                        activeLogin = activeLogin,
                        status = OfflinePendingAction.STATUS_PENDING,
                    )

                if (pending.isEmpty()) return Result.success(0)

                val groupedActions =
                    pending
                        .sortedWith(compareBy<OfflinePendingActionEntity>({ it.createdAtMs }, { it.id }))
                        .groupBy { normalizeOfflineActionTargetKey(it.targetKey) }

                val succeededIds = Collections.synchronizedList(mutableListOf<Long>())
                val statusUpdates = Collections.synchronizedList(mutableListOf<OfflinePendingActionStatusUpdate>())
                val semaphore = Semaphore(MAX_CONCURRENT_OFFLINE_ACTION_REPLAYS)

                try {
                    coroutineScope {
                        groupedActions.values
                            .map { group ->
                                async {
                                    for (action in group) {
                                        semaphore.withPermit {
                                            try {
                                                replaySinglePendingAction(action)
                                                succeededIds.add(action.id)
                                            } catch (error: CancellationException) {
                                                throw error
                                            } catch (error: Throwable) {
                                                Timber.w(
                                                    error,
                                                    "Failed to replay offline action id=%d type=%s",
                                                    action.id,
                                                    action.actionType,
                                                )
                                                val nextRetry = action.retryCount + 1
                                                val nextStatus =
                                                    if (nextRetry >= MAX_OFFLINE_ACTION_RETRIES) {
                                                        OfflinePendingAction.STATUS_FAILED
                                                    } else {
                                                        OfflinePendingAction.STATUS_PENDING
                                                    }
                                                statusUpdates.add(
                                                    OfflinePendingActionStatusUpdate(
                                                        id = action.id,
                                                        status = nextStatus,
                                                        retryCount = nextRetry,
                                                    ),
                                                )
                                            }
                                        }
                                    }
                                }
                            }.awaitAll()
                    }
                } finally {
                    val idsToDelete = synchronized(succeededIds) { succeededIds.toList() }
                    val updatesToPersist = synchronized(statusUpdates) { statusUpdates.toList() }
                    if (idsToDelete.isNotEmpty() || updatesToPersist.isNotEmpty()) {
                        withContext(NonCancellable) {
                            dao.reconcileReplayResults(
                                deleteIds = idsToDelete,
                                statusUpdates = updatesToPersist,
                            )
                        }
                    }
                }

                Result.success(synchronized(succeededIds) { succeededIds.size })
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Result.failure(error)
        }
    }

    private suspend fun replaySinglePendingAction(action: OfflinePendingActionEntity) {
        val payload =
            action.payloadJson
                .trim()
                .takeIf { it.isNotEmpty() }
                ?.let { runCatching { Json.parseToJsonElement(it).jsonObject }.getOrNull() }
                ?: JsonObject(emptyMap())

        val normalizedTargetKey = action.targetKey.trim()
        when (action.actionType) {
            OfflinePendingAction.ACTION_ISSUE_COMMENT -> {
                val targetParts = normalizedTargetKey.split("#")
                val repoPair = splitRepoFullName(targetParts.firstOrNull().orEmpty())
                val owner =
                    payload["owner"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                        ?: repoPair?.first
                        ?: error("Missing owner for ISSUE_COMMENT")
                val repo =
                    payload["repo"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                        ?: repoPair?.second
                        ?: error("Missing repo for ISSUE_COMMENT")
                val number =
                    payload["number"]?.jsonPrimitive?.intOrNull
                        ?: targetParts.getOrNull(1)?.toIntOrNull()
                        ?: error("Missing issue number for ISSUE_COMMENT")
                val body =
                    payload["body"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                        ?: error("Missing comment body for ISSUE_COMMENT")
                val token = preferences.getAccessToken()
                require(!token.isNullOrBlank()) { "Sign in to GitHub to post comments" }
                executePostIssueCommentRemote(
                    owner = owner,
                    repo = repo,
                    number = number,
                    trimmedBody = body.trim(),
                )
            }

            OfflinePendingAction.ACTION_STAR_REPO -> {
                val repoPair = splitRepoFullName(normalizedTargetKey)
                val owner =
                    payload["owner"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                        ?: repoPair?.first
                        ?: error("Missing owner for STAR_REPO")
                val repo =
                    payload["repo"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                        ?: repoPair?.second
                        ?: error("Missing repo for STAR_REPO")
                val starred = payload["starred"]?.jsonPrimitive?.booleanOrNull ?: true
                executeStarRepoRemote(owner = owner, name = repo, starred = starred)
                val cachedRepo = repoDao.getByFullName(owner, repo)
                if (cachedRepo != null && cachedRepo.isStarred != starred) {
                    repoDao.toggleStar(cachedRepo.id)
                }
            }

            OfflinePendingAction.ACTION_MARK_NOTIFICATION_READ -> {
                val notificationId =
                    payload["notificationId"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                        ?: payload["threadId"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                        ?: payload["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                        ?: normalizedTargetKey.takeIf { it.isNotBlank() }
                        ?: error("Missing notificationId for MARK_NOTIFICATION_READ")
                executeMarkNotificationReadRemote(notificationId)
            }

            else -> error("Unsupported offline action type: ${action.actionType}")
        }
    }

    private suspend fun executeStarRepoRemote(
        owner: String,
        name: String,
        starred: Boolean,
    ) {
        if (starred) {
            apiService.starRepository(owner, name)
        } else {
            apiService.unstarRepository(owner, name)
            removeRepoFromCachedStarLists(owner, name)
        }
        invalidateRepoCaches(owner, name)
    }

    private suspend fun executeMarkNotificationReadRemote(notificationId: String) {
        val hasToken = !preferences.getAccessToken().isNullOrBlank()
        if (hasToken) {
            apiService.markNotificationThreadRead(notificationId)
        }
        notificationDao.markRead(notificationId)
    }

    private suspend fun executePostIssueCommentRemote(
        owner: String,
        repo: String,
        number: Int,
        trimmedBody: String,
    ): TimelineComment =
        apiService
            .createIssueComment(
                owner = owner,
                repo = repo,
                issueNumber = number,
                request = GitHubCreateCommentRequestDto(body = trimmedBody),
            ).toTimelineComment()

    private suspend fun resolveActiveOfflineAccountLoginOrNull(): String? =
        (
            preferences.activeAccountLogin.value?.takeIf { it.isNotBlank() }
                ?: preferences.cachedUserFlow
                    .first()
                    ?.login
                    ?.takeIf { it.isNotBlank() }
        )?.trim()

    private fun matchesOfflineAccountScope(
        actionAccountLogin: String,
        activeLogin: String?,
    ): Boolean =
        activeLogin == null ||
            actionAccountLogin.isBlank() ||
            actionAccountLogin.equals(activeLogin, ignoreCase = true)

    private suspend fun queryOfflineActionsForAccount(
        dao: OfflinePendingActionDao,
        activeLogin: String?,
        status: String,
    ): List<OfflinePendingActionEntity> =
        if (activeLogin != null) {
            val candidateLogins =
                listOf(
                    activeLogin,
                    activeLogin.lowercase(Locale.ROOT),
                    activeLogin.uppercase(Locale.ROOT),
                    "",
                ).distinct()
            dao.getByAccountLoginsAndStatus(
                accountLogins = candidateLogins,
                status = status,
            )
        } else {
            dao.getByStatus(status)
        }.filter { action -> matchesOfflineAccountScope(action.accountLogin, activeLogin) }

    private suspend fun enqueueStarRepoAction(
        owner: String,
        name: String,
        starred: Boolean,
    ) {
        val dao = offlinePendingActionDao ?: return
        val activeLogin = resolveActiveOfflineAccountLoginOrNull()
        val accountLogin = activeLogin.orEmpty()
        val targetKey = "$owner/$name"
        val normalizedTarget = normalizeOfflineActionTargetKey(targetKey)
        val existingPending =
            queryOfflineActionsForAccount(
                dao = dao,
                activeLogin = activeLogin,
                status = OfflinePendingAction.STATUS_PENDING,
            )
        val duplicateIds =
            existingPending
                .filter {
                    it.actionType == OfflinePendingAction.ACTION_STAR_REPO &&
                        normalizeOfflineActionTargetKey(it.targetKey) == normalizedTarget
                }.map { it.id }
        if (duplicateIds.isNotEmpty()) {
            dao.deleteByIds(duplicateIds)
        }
        val payloadJson =
            buildJsonObject {
                put("owner", owner)
                put("repo", name)
                put("starred", starred)
            }.toString()
        dao.insert(
            OfflinePendingActionEntity(
                accountLogin = accountLogin,
                actionType = OfflinePendingAction.ACTION_STAR_REPO,
                targetKey = targetKey,
                payloadJson = payloadJson,
                status = OfflinePendingAction.STATUS_PENDING,
                retryCount = 0,
                createdAtMs = clock(),
            ),
        )
        offlineSyncTrigger?.triggerImmediateSync()
    }

    private suspend fun enqueueMarkNotificationReadActions(notificationIds: List<String>) {
        val dao = offlinePendingActionDao ?: return
        val uniqueIds = notificationIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (uniqueIds.isEmpty()) return
        val activeLogin = resolveActiveOfflineAccountLoginOrNull()
        val accountLogin = activeLogin.orEmpty()
        val existingTargets =
            queryOfflineActionsForAccount(
                dao = dao,
                activeLogin = activeLogin,
                status = OfflinePendingAction.STATUS_PENDING,
            ).filter { it.actionType == OfflinePendingAction.ACTION_MARK_NOTIFICATION_READ }
                .map { normalizeOfflineActionTargetKey(it.targetKey) }
                .toHashSet()
        val nowMs = clock()
        val pendingEntities =
            buildList {
                uniqueIds.forEach { notificationId ->
                    val normalizedTarget = normalizeOfflineActionTargetKey(notificationId)
                    if (existingTargets.add(normalizedTarget)) {
                        val payloadJson =
                            buildJsonObject {
                                put("notificationId", notificationId)
                            }.toString()
                        add(
                            OfflinePendingActionEntity(
                                accountLogin = accountLogin,
                                actionType = OfflinePendingAction.ACTION_MARK_NOTIFICATION_READ,
                                targetKey = notificationId,
                                payloadJson = payloadJson,
                                status = OfflinePendingAction.STATUS_PENDING,
                                retryCount = 0,
                                createdAtMs = nowMs,
                            ),
                        )
                    }
                }
            }
        if (pendingEntities.isNotEmpty()) {
            dao.insertAll(pendingEntities)
            offlineSyncTrigger?.triggerImmediateSync()
        }
    }

    private suspend fun enqueueIssueCommentAction(
        owner: String,
        repo: String,
        number: Int,
        body: String,
    ) {
        val dao = offlinePendingActionDao ?: return
        val accountLogin = resolveActiveOfflineAccountLoginOrNull().orEmpty()
        val targetKey = "$owner/$repo#$number"
        val payloadJson =
            buildJsonObject {
                put("owner", owner)
                put("repo", repo)
                put("number", number)
                put("body", body)
            }.toString()
        dao.insert(
            OfflinePendingActionEntity(
                accountLogin = accountLogin,
                actionType = OfflinePendingAction.ACTION_ISSUE_COMMENT,
                targetKey = targetKey,
                payloadJson = payloadJson,
                status = OfflinePendingAction.STATUS_PENDING,
                retryCount = 0,
                createdAtMs = clock(),
            ),
        )
        offlineSyncTrigger?.triggerImmediateSync()
    }

    private fun currentStarListsAccountKey(): String =
        preferences.activeAccountKey.value?.takeIf { it.isNotBlank() } ?: "default"

    private suspend fun loadPersistedViewerStarLists(): PersistedViewerStarLists? {
        val raw = preferences.getViewerStarListsCacheJson() ?: return null
        val decoded = decodeViewerStarLists(raw) ?: return null
        return if (decoded.accountKey == currentStarListsAccountKey()) decoded else null
    }

    private suspend fun persistViewerStarLists(lists: List<CachedUserStarList>) {
        val encoded =
            encodeViewerStarLists(
                accountKey = currentStarListsAccountKey(),
                updatedAtMs = System.currentTimeMillis(),
                lists = lists,
            )
        preferences.setViewerStarListsCacheJson(encoded)
    }

    private suspend fun loadPersistedRepoNodeId(repoCacheKey: String): String? {
        val raw = preferences.getRepoNodeIdsCacheJson() ?: return null
        val decoded = decodeRepoNodeIds(raw) ?: return null
        if (decoded.accountKey != currentStarListsAccountKey()) return null
        val entry = decoded.entries[repoCacheKey] ?: return null
        memoryCache.repoNodeIds.put(repoCacheKey, entry)
        return entry
    }

    private suspend fun persistRepoNodeId(
        repoCacheKey: String,
        nodeId: String,
    ) {
        if (nodeId.isBlank()) return
        val accountKey = currentStarListsAccountKey()
        val existing =
            preferences
                .getRepoNodeIdsCacheJson()
                ?.let(::decodeRepoNodeIds)
                ?.takeIf { it.accountKey == accountKey }
                ?.entries
                .orEmpty()
        val next = LinkedHashMap<String, String>(existing.size + 1)
        next.putAll(existing)
        next.remove(repoCacheKey)
        next[repoCacheKey] = nodeId
        while (next.size > MAX_PERSISTED_REPO_NODE_IDS) {
            val firstKey = next.keys.firstOrNull() ?: break
            next.remove(firstKey)
        }
        preferences.setRepoNodeIdsCacheJson(encodeRepoNodeIds(accountKey, next))
    }

    private suspend fun updateCachedStarListMembership(
        repoNodeId: String,
        confirmedListIds: Set<String>,
    ) {
        if (repoNodeId.isBlank()) return
        val cached =
            memoryCache.viewerStarLists.getFresh(VIEWER_STAR_LISTS_CACHE_KEY)
                ?: memoryCache.viewerStarLists.getStale(VIEWER_STAR_LISTS_CACHE_KEY)
                ?: loadPersistedViewerStarLists()?.lists
                ?: return
        val updated =
            cached.map { list ->
                val wasIn = repoNodeId in list.repoNodeIds
                val isIn = list.id in confirmedListIds
                when {
                    !wasIn && isIn ->
                        list.copy(
                            itemsCount = list.itemsCount + 1,
                            repoNodeIds = list.repoNodeIds + repoNodeId,
                        )
                    wasIn && !isIn ->
                        list.copy(
                            itemsCount = (list.itemsCount - 1).coerceAtLeast(0),
                            repoNodeIds = list.repoNodeIds - repoNodeId,
                        )
                    else -> list
                }
            }
        memoryCache.viewerStarLists.put(VIEWER_STAR_LISTS_CACHE_KEY, updated)
        persistViewerStarLists(updated)
    }

    private suspend fun removeRepoFromCachedStarLists(
        owner: String,
        name: String,
    ) {
        val repoCacheKey = "${owner.trim().lowercase()}/${name.trim().lowercase()}"
        val repoNodeId =
            memoryCache.repoNodeIds.getFresh(repoCacheKey)
                ?: memoryCache.repoNodeIds.getStale(repoCacheKey)
                ?: loadPersistedRepoNodeId(repoCacheKey)
                ?: return
        updateCachedStarListMembership(repoNodeId, emptySet())
    }

    private suspend fun resolveRepositoryNodeId(
        owner: String,
        repo: String,
    ): String {
        val cacheKey = "${owner.trim().lowercase()}/${repo.trim().lowercase()}"
        memoryCache.repoNodeIds.getFresh(cacheKey)?.let { return it }
        loadPersistedRepoNodeId(cacheKey)?.let { return it }
        return memoryCache
            .getOrFetchResult(
                namespace = "repo_node_id",
                cache = memoryCache.repoNodeIds,
                key = cacheKey,
            ) {
                val response =
                    executeGraphQlChecked(
                        query = GRAPHQL_FETCH_REPO_NODE_ID,
                        variables =
                            buildJsonObject {
                                put("owner", owner)
                                put("repo", repo)
                            },
                    )
                val data =
                    response["data"] as? JsonObject
                        ?: failGraphQl(GitHubError.ServerUnavailable, "Missing GraphQL data")
                val repoObj =
                    data["repository"] as? JsonObject
                        ?: failGraphQl(GitHubError.NotFound, "Repository $owner/$repo not found")
                val id =
                    repoObj["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                        ?: failGraphQl(
                            GitHubError.ServerUnavailable,
                            "Repository $owner/$repo is missing GraphQL node ID",
                        )
                persistRepoNodeId(cacheKey, id)
                id
            }.getOrThrow()
    }

    private suspend fun resolvePullRequestNodeId(
        owner: String,
        repo: String,
        number: Int,
    ): String {
        val key = prCacheKey("$owner/$repo", number)
        val cachedNodeId = prDetailsCache.value[key]?.nodeId?.takeIf { it.isNotBlank() }
        if (cachedNodeId != null) return cachedNodeId
        val prDto = apiService.getPullRequest(owner, repo, number)
        return prDto.nodeId.takeIf { it.isNotBlank() }
            ?: throw GitHubErrorException(
                GitHubError.ServerUnavailable,
                "Pull request #$number is missing node_id",
            )
    }

    private fun invalidateIssueAndPrCache(
        owner: String,
        repo: String,
        number: Int,
    ) {
        memoryCache.issueDetails.invalidate("${owner.lowercase()}/${repo.lowercase()}#$number")
        val prKey = prCacheKey("$owner/$repo", number)
        prDetailsStoredAtMs.remove(prKey)
    }

    private fun <T> validationFailure(diagnosticMessage: String): Result<T> {
        Timber.w("Validation failed: %s", diagnosticMessage)
        return Result.failure(GitHubErrorException(GitHubError.ValidationFailed, diagnosticMessage))
    }

    private fun <T> Response<T>.requireBody(): T {
        if (!isSuccessful) {
            throw HttpException(this)
        }
        return body()
            ?: throw GitHubErrorException(GitHubError.ServerUnavailable, "Empty response body (HTTP ${code()})")
                .also { Timber.w("Empty response body (HTTP %d)", code()) }
    }

    private inline fun <T> runCatchingCancellable(block: () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Result.failure(error)
        }

    private inline fun <T> Result<T>.onFailureCancellable(action: (Throwable) -> Unit): Result<T> =
        onFailure { error ->
            if (error is CancellationException) throw error
            action(error)
        }

    private fun <T> Result<T>.onFailureLogged(
        failureMessage: String,
        vararg args: Any?,
    ): Result<T> =
        onFailureCancellable { error ->
            Timber.w(error, failureMessage, *args)
        }

    private inline fun <T> runCatchingLogged(
        failureMessage: String,
        vararg args: Any?,
        block: () -> T,
    ): Result<T> = runCatchingCancellable(block).onFailureLogged(failureMessage, *args)

    private inline fun <Body, Dto, T> Response<Body>.toPagedResult(
        page: Int,
        perPage: Int,
        extractItems: (Body) -> List<Dto>,
        mapItems: (List<Dto>) -> List<T>,
    ): PagedResult<T> {
        val dtos = extractItems(requireBody())
        val items = mapItems(dtos)
        val hasNext =
            GitHubLinkHeaderParser.hasNextPage(
                linkHeader = headers()["Link"],
                itemCount = dtos.size,
                perPage = perPage,
            )
        return PagedResult(items = items, page = page, hasNextPage = hasNext)
    }

    private inline fun <Body, Dto, T> fetchPagedBody(
        page: Int,
        perPage: Int,
        failureMessage: String,
        vararg failureArgs: Any?,
        request: (safePage: Int) -> Response<Body>,
        extractItems: (Body) -> List<Dto>,
        mapItems: (List<Dto>) -> List<T>,
    ): Result<PagedResult<T>> =
        runCatchingLogged(failureMessage, *failureArgs) {
            val safePage = page.coerceAtLeast(1)
            request(safePage).toPagedResult(
                page = safePage,
                perPage = perPage,
                extractItems = extractItems,
                mapItems = mapItems,
            )
        }

    @Suppress("LongParameterList")
    private inline fun <Body, Dto, T> fetchPagedSearch(
        query: String,
        page: Int,
        perPage: Int,
        failureMessage: String,
        transformQuery: (String) -> String = { it },
        request: (resolvedQuery: String, safePage: Int) -> Response<Body>,
        extractItems: (Body) -> List<Dto>,
        mapItems: (List<Dto>, resolvedQuery: String) -> List<T>,
    ): Result<PagedResult<T>> {
        val trimmed = query.trim()
        val safePage = page.coerceAtLeast(1)
        if (trimmed.isEmpty()) {
            return Result.success(PagedResult(emptyList(), safePage, hasNextPage = false))
        }
        val resolvedQuery = transformQuery(trimmed)
        return fetchPagedBody(
            page = safePage,
            perPage = perPage,
            failureMessage = failureMessage,
            request = { resolvedPage -> request(resolvedQuery, resolvedPage) },
            extractItems = extractItems,
            mapItems = { dtos -> mapItems(dtos, resolvedQuery) },
        )
    }

    private inline fun <Dto, T> fetchPagedList(
        page: Int,
        perPage: Int,
        failureMessage: String,
        vararg failureArgs: Any?,
        request: (safePage: Int) -> Response<List<Dto>>,
        mapItems: (List<Dto>) -> List<T>,
    ): Result<PagedResult<T>> =
        fetchPagedBody(
            page = page,
            perPage = perPage,
            failureMessage = failureMessage,
            failureArgs = failureArgs,
            request = request,
            extractItems = { it },
            mapItems = mapItems,
        )

    private suspend fun requireSignedIn(action: String) {
        val token = preferences.getAccessToken()
        require(!token.isNullOrBlank()) { "Sign in to GitHub to $action" }
    }

    private suspend fun executeGraphQlChecked(
        query: String,
        variables: JsonObject,
    ): JsonObject {
        val response =
            apiService.executeGraphQl(
                GraphQlRequestDto(query = query, variables = variables),
            )
        val graphQlError = response.extractGraphQlError()
        if (graphQlError != null) {
            val (typedError, diagnosticMessage) = graphQlError
            throw GitHubErrorException(typedError, diagnosticMessage)
        }
        return response
    }

    init {
        initializedInstance = java.lang.ref.WeakReference(this)
    }

    companion object {
        @Volatile
        private var initializedInstance: java.lang.ref.WeakReference<DefaultLitHubRepository>? = null

        /** Trims memory caches only if the repository singleton was already constructed. */
        fun trimMemoryIfInitialized(level: Int) {
            initializedInstance?.get()?.trimMemory(level)
        }
    }
}

internal fun buildPinnedTrackedItemsGraphQlRequest(filteredKeys: List<TrackedItemKey>): GraphQlRequestDto {
    val variableDecls =
        filteredKeys.indices.joinToString(", ") { index ->
            "\$owner$index: String!, \$repo$index: String!, \$number$index: Int!"
        }
    val selectionSet =
        filteredKeys.indices.joinToString("\n") { index ->
            """
        |  item$index: repository(owner: ${'$'}owner$index, name: ${'$'}repo$index) {
        |    issueOrPullRequest(number: ${'$'}number$index) {
        |      __typename
        |      ... on PullRequest {
        |        number
        |        title
        |        state
        |        author { login }
        |        updatedAt
        |        createdAt
        |        labels(first: 20) { nodes { name } }
        |      }
        |      ... on Issue {
        |        number
        |        title
        |        state
        |        author { login }
        |        updatedAt
        |        createdAt
        |        labels(first: 20) { nodes { name } }
        |        comments { totalCount }
        |      }
        |    }
        |  }
            """.trimMargin()
        }
    val query = "query($variableDecls) {\n$selectionSet\n}"
    val variables =
        buildJsonObject {
            filteredKeys.forEachIndexed { index, key ->
                put("owner$index", key.owner)
                put("repo$index", key.repo)
                put("number$index", key.number)
            }
        }
    return GraphQlRequestDto(query = query, variables = variables)
}

internal fun parsePinnedTrackedItemsGraphQlData(
    data: JsonObject,
    filteredKeys: List<TrackedItemKey>,
): List<TrackedItemSummary> =
    filteredKeys.mapIndexedNotNull { index, key ->
        val repoObj = data["item$index"] as? JsonObject ?: return@mapIndexedNotNull null
        val itemObj = repoObj["issueOrPullRequest"] as? JsonObject ?: return@mapIndexedNotNull null
        val typeName = itemObj["__typename"]?.jsonPrimitive?.contentOrNull
        val isPullRequest =
            when (typeName) {
                "PullRequest" -> true
                "Issue" -> false
                else -> key.isPullRequest
            }
        val rawState = itemObj["state"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val state =
            if (isPullRequest) {
                when {
                    rawState.equals("MERGED", ignoreCase = true) -> "MERGED"
                    rawState.equals("CLOSED", ignoreCase = true) -> "CLOSED"
                    else -> "OPEN"
                }
            } else {
                when {
                    rawState.equals("CLOSED", ignoreCase = true) -> "CLOSED"
                    else -> "OPEN"
                }
            }
        val author =
            (itemObj["author"] as? JsonObject)
                ?.get("login")
                ?.jsonPrimitive
                ?.contentOrNull
                .orEmpty()
        val updatedAtRaw = itemObj["updatedAt"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val createdAtRaw = itemObj["createdAt"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val labels =
            ((itemObj["labels"] as? JsonObject)?.get("nodes") as? JsonArray)
                .orEmpty()
                .mapNotNull { (it as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull }
        val commentsCount =
            if (isPullRequest) {
                0
            } else {
                ((itemObj["comments"] as? JsonObject)?.get("totalCount") as? JsonPrimitive)?.intOrNull ?: 0
            }
        TrackedItemSummary(
            owner = key.owner,
            repo = key.repo,
            number = itemObj["number"]?.jsonPrimitive?.intOrNull ?: key.number,
            title = itemObj["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            state = state,
            isPullRequest = isPullRequest,
            author = author,
            updatedAt = updatedAtRaw.ifBlank { createdAtRaw }.trim(),
            labels = labels,
            commentsCount = commentsCount,
            isPinnedManual = true,
        )
    }

private const val GRAPHQL_MARK_PR_READY_FOR_REVIEW = """
mutation(${'$'}pullRequestId: ID!) {
  markPullRequestReadyForReview(input: { pullRequestId: ${'$'}pullRequestId }) {
    pullRequest {
      id
      isDraft
    }
  }
}
"""

private const val GRAPHQL_CONVERT_PR_TO_DRAFT = """
mutation(${'$'}pullRequestId: ID!) {
  convertPullRequestToDraft(input: { pullRequestId: ${'$'}pullRequestId }) {
    pullRequest {
      id
      isDraft
    }
  }
}
"""

private const val GRAPHQL_FETCH_ISSUE_SUBSCRIPTION = """
query(${'$'}owner: String!, ${'$'}repo: String!, ${'$'}number: Int!) {
  repository(owner: ${'$'}owner, name: ${'$'}repo) {
    issue(number: ${'$'}number) {
      viewerSubscription
      viewerCanSubscribe
    }
  }
}
"""

private const val GRAPHQL_FETCH_PR_SUBSCRIPTION = """
query(${'$'}owner: String!, ${'$'}repo: String!, ${'$'}number: Int!) {
  repository(owner: ${'$'}owner, name: ${'$'}repo) {
    pullRequest(number: ${'$'}number) {
      viewerSubscription
      viewerCanSubscribe
    }
  }
}
"""

private const val GRAPHQL_FETCH_PR_DETAIL_EXTRAS = """
query(${'$'}owner: String!, ${'$'}repo: String!, ${'$'}number: Int!) {
  repository(owner: ${'$'}owner, name: ${'$'}repo) {
    pullRequest(number: ${'$'}number) {
      viewerSubscription
      viewerCanSubscribe
      reviews(first: 20, states: [PENDING]) {
        nodes {
          id
          databaseId
          body
          state
          viewerDidAuthor
          author {
            login
          }
          comments {
            totalCount
          }
        }
      }
    }
  }
}
"""

private const val GRAPHQL_UPDATE_THREAD_SUBSCRIPTION = """
mutation(${'$'}subscribableId: ID!, ${'$'}state: SubscriptionState!) {
  updateSubscription(input: { subscribableId: ${'$'}subscribableId, state: ${'$'}state }) {
    subscribable {
      viewerSubscription
    }
  }
}
"""

private const val MAX_SUB_ISSUES_PAGE_SIZE = 50
private const val PERCENT_SCALE = 100

private const val GRAPHQL_FETCH_ISSUE_RELATIONSHIPS = """
query(${'$'}owner: String!, ${'$'}repo: String!, ${'$'}number: Int!, ${'$'}subIssuesFirst: Int!) {
  repository(owner: ${'$'}owner, name: ${'$'}repo) {
    issue(number: ${'$'}number) {
      parent {
        number
        title
        state
        stateReason
        repository {
          nameWithOwner
        }
      }
      subIssuesSummary {
        total
        completed
        percentCompleted
      }
      subIssues(first: ${'$'}subIssuesFirst) {
        pageInfo {
          hasNextPage
          endCursor
        }
        nodes {
          number
          title
          state
          stateReason
          repository {
            nameWithOwner
          }
        }
      }
      closedByPullRequestsReferences(first: 10, includeClosedPrs: true) {
        nodes {
          number
          title
          state
          isDraft
          repository {
            nameWithOwner
          }
        }
      }
    }
  }
}
"""

private const val GRAPHQL_FETCH_ISSUE_SUB_ISSUES_PAGE = """
query(${'$'}owner: String!, ${'$'}repo: String!, ${'$'}number: Int!, ${'$'}first: Int!, ${'$'}after: String!) {
  repository(owner: ${'$'}owner, name: ${'$'}repo) {
    issue(number: ${'$'}number) {
      subIssues(first: ${'$'}first, after: ${'$'}after) {
        pageInfo {
          hasNextPage
          endCursor
        }
        nodes {
          number
          title
          state
          stateReason
          repository {
            nameWithOwner
          }
        }
      }
    }
  }
}
"""

private const val GRAPHQL_FETCH_PR_RELATIONSHIPS = """
query(${'$'}owner: String!, ${'$'}repo: String!, ${'$'}number: Int!) {
  repository(owner: ${'$'}owner, name: ${'$'}repo) {
    pullRequest(number: ${'$'}number) {
      closingIssuesReferences(first: 10) {
        nodes {
          number
          title
          state
          stateReason
          repository {
            nameWithOwner
          }
        }
      }
    }
  }
}
"""

private fun JsonObject.parseLinkedIssueSummary(defaultRepoFullName: String): LinkedIssueSummary? {
    val number = this["number"]?.jsonPrimitive?.intOrNull ?: return null
    val title =
        this["title"]
            ?.jsonPrimitive
            ?.contentOrNull
            ?.trim()
            .orEmpty()
    val state =
        this["state"]
            ?.jsonPrimitive
            ?.contentOrNull
            ?.trim()
            ?.uppercase(Locale.ROOT) ?: "OPEN"
    val stateReason =
        this["stateReason"]
            ?.jsonPrimitive
            ?.contentOrNull
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    val repoObj = this["repository"] as? JsonObject
    val repoFullName =
        repoObj
            ?.get("nameWithOwner")
            ?.jsonPrimitive
            ?.contentOrNull
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: defaultRepoFullName
    return LinkedIssueSummary(
        repoFullName = repoFullName,
        number = number,
        title = title,
        state = state,
        stateReason = stateReason,
    )
}

private fun JsonObject.parseLinkedPullRequestSummary(defaultRepoFullName: String): LinkedPullRequestSummary? {
    val number = this["number"]?.jsonPrimitive?.intOrNull ?: return null
    val title =
        this["title"]
            ?.jsonPrimitive
            ?.contentOrNull
            ?.trim()
            .orEmpty()
    val isDraft = this["isDraft"]?.jsonPrimitive?.booleanOrNull ?: false
    val rawState =
        this["state"]
            ?.jsonPrimitive
            ?.contentOrNull
            ?.trim()
            ?.uppercase(Locale.ROOT)
    val state =
        when {
            rawState == "MERGED" -> PrState.MERGED
            rawState == "CLOSED" -> PrState.CLOSED
            isDraft -> PrState.DRAFT
            else -> PrState.OPEN
        }
    val repoObj = this["repository"] as? JsonObject
    val repoFullName =
        repoObj
            ?.get("nameWithOwner")
            ?.jsonPrimitive
            ?.contentOrNull
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: defaultRepoFullName
    return LinkedPullRequestSummary(
        repoFullName = repoFullName,
        number = number,
        title = title,
        state = state,
        isDraft = isDraft,
    )
}

internal fun mergeLinkedIssues(
    existing: List<LinkedIssueSummary>,
    incoming: List<LinkedIssueSummary>,
): List<LinkedIssueSummary> {
    if (incoming.isEmpty()) return existing
    val seen = HashSet<String>(existing.size + incoming.size)
    val merged = ArrayList<LinkedIssueSummary>(existing.size + incoming.size)
    (existing + incoming).forEach { item ->
        val key = "${item.repoFullName.lowercase(Locale.ROOT)}#${item.number}"
        if (seen.add(key)) {
            merged += item
        }
    }
    return merged
}

internal fun JsonObject.parseIssueRelationships(defaultRepoFullName: String): IssueRelationships {
    val data = this["data"] as? JsonObject
    val repoObj = data?.get("repository") as? JsonObject
    val issueObj =
        repoObj?.get("issue") as? JsonObject
            ?: error("Missing issue relationships payload")

    val parent = (issueObj["parent"] as? JsonObject)?.parseLinkedIssueSummary(defaultRepoFullName)

    val summaryObj = issueObj["subIssuesSummary"] as? JsonObject
    val subIssuesObj = issueObj["subIssues"] as? JsonObject
    val subIssuesPageInfo = subIssuesObj?.get("pageInfo") as? JsonObject
    val subIssuesNodes =
        (subIssuesObj?.get("nodes") as? JsonArray)
            .orEmpty()
            .mapNotNull { (it as? JsonObject)?.parseLinkedIssueSummary(defaultRepoFullName) }
    val totalCount = summaryObj?.get("total")?.jsonPrimitive?.intOrNull ?: subIssuesNodes.size
    val completedCount =
        summaryObj?.get("completed")?.jsonPrimitive?.intOrNull
            ?: subIssuesNodes.count { it.isClosed }
    val percentCompleted =
        summaryObj?.get("percentCompleted")?.jsonPrimitive?.intOrNull
            ?: if (totalCount > 0) (completedCount * PERCENT_SCALE) / totalCount else 0

    val linkedPrsObj = issueObj["closedByPullRequestsReferences"] as? JsonObject
    val linkedPrs =
        (linkedPrsObj?.get("nodes") as? JsonArray)
            .orEmpty()
            .mapNotNull { (it as? JsonObject)?.parseLinkedPullRequestSummary(defaultRepoFullName) }
            .distinctBy { "${it.repoFullName.lowercase(Locale.ROOT)}#${it.number}" }

    return IssueRelationships(
        parent = parent,
        subIssuesSummary =
            SubIssuesSummary(
                total = totalCount,
                completed = completedCount,
                percentCompleted = percentCompleted,
            ),
        subIssues = subIssuesNodes,
        subIssuesHasNextPage = subIssuesPageInfo?.get("hasNextPage")?.jsonPrimitive?.booleanOrNull ?: false,
        subIssuesEndCursor = subIssuesPageInfo?.get("endCursor")?.jsonPrimitive?.contentOrNull,
        linkedPullRequests = linkedPrs,
    )
}

internal fun JsonObject.parseIssueSubIssuesPage(defaultRepoFullName: String): CursorPagedResult<LinkedIssueSummary> {
    val data = this["data"] as? JsonObject
    val repoObj = data?.get("repository") as? JsonObject
    val issueObj =
        repoObj?.get("issue") as? JsonObject
            ?: error("Missing issue sub-issues page payload")
    val subIssuesObj = issueObj["subIssues"] as? JsonObject
    val pageInfo = subIssuesObj?.get("pageInfo") as? JsonObject
    val items =
        (subIssuesObj?.get("nodes") as? JsonArray)
            .orEmpty()
            .mapNotNull { (it as? JsonObject)?.parseLinkedIssueSummary(defaultRepoFullName) }
    return CursorPagedResult(
        items = items,
        hasNextPage = pageInfo?.get("hasNextPage")?.jsonPrimitive?.booleanOrNull ?: false,
        endCursor = pageInfo?.get("endCursor")?.jsonPrimitive?.contentOrNull,
    )
}

internal fun JsonObject.parsePullRequestRelationships(defaultRepoFullName: String): PullRequestRelationships {
    val data = this["data"] as? JsonObject
    val repoObj = data?.get("repository") as? JsonObject
    val prObj =
        repoObj?.get("pullRequest") as? JsonObject
            ?: error("Missing pullRequest relationships payload")
    val closingObj = prObj["closingIssuesReferences"] as? JsonObject
    val closingIssues =
        (closingObj?.get("nodes") as? JsonArray)
            .orEmpty()
            .mapNotNull { (it as? JsonObject)?.parseLinkedIssueSummary(defaultRepoFullName) }
            .distinctBy { "${it.repoFullName.lowercase(Locale.ROOT)}#${it.number}" }
    return PullRequestRelationships(closingIssues = closingIssues)
}

internal fun parseThreadSubscriptionState(raw: String?): ThreadSubscriptionState? =
    when (raw?.trim()?.uppercase(Locale.ROOT)) {
        "SUBSCRIBED" -> ThreadSubscriptionState.SUBSCRIBED
        "UNSUBSCRIBED" -> ThreadSubscriptionState.UNSUBSCRIBED
        "IGNORED" -> ThreadSubscriptionState.IGNORED
        else -> null
    }

internal fun JsonObject.parseThreadSubscriptionStatus(isPullRequest: Boolean): ThreadSubscriptionStatus {
    val data = this["data"] as? JsonObject
    val repoObj = data?.get("repository") as? JsonObject
    val fieldName = if (isPullRequest) "pullRequest" else "issue"
    val threadObj =
        repoObj?.get(fieldName) as? JsonObject
            ?: error("Missing $fieldName subscription payload")
    val state =
        parseThreadSubscriptionState(threadObj["viewerSubscription"]?.jsonPrimitive?.contentOrNull)
            ?: ThreadSubscriptionState.UNSUBSCRIBED
    val viewerCanSubscribe = threadObj["viewerCanSubscribe"]?.jsonPrimitive?.booleanOrNull ?: false
    return ThreadSubscriptionStatus(
        state = state,
        viewerCanSubscribe = viewerCanSubscribe,
    )
}

internal fun JsonObject.parseUpdatedThreadSubscriptionState(): ThreadSubscriptionState? {
    val data = this["data"] as? JsonObject
    val payload = data?.get("updateSubscription") as? JsonObject
    val subscribable = payload?.get("subscribable") as? JsonObject
    return parseThreadSubscriptionState(subscribable?.get("viewerSubscription")?.jsonPrimitive?.contentOrNull)
}

private const val GRAPHQL_FETCH_PENDING_PR_REVIEW = """
query(${'$'}owner: String!, ${'$'}repo: String!, ${'$'}number: Int!) {
  repository(owner: ${'$'}owner, name: ${'$'}repo) {
    pullRequest(number: ${'$'}number) {
      reviews(first: 20, states: [PENDING]) {
        nodes {
          id
          databaseId
          body
          state
          viewerDidAuthor
          author {
            login
          }
          comments {
            totalCount
          }
        }
      }
    }
  }
}
"""

private const val GRAPHQL_ADD_PR_REVIEW = """
mutation(${'$'}pullRequestId: ID!, ${'$'}commitOID: GitObjectID) {
  addPullRequestReview(input: { pullRequestId: ${'$'}pullRequestId, commitOID: ${'$'}commitOID }) {
    pullRequestReview {
      id
      databaseId
      body
      state
      author {
        login
      }
      comments {
        totalCount
      }
    }
  }
}
"""

private const val GRAPHQL_SUBMIT_PR_REVIEW = """
mutation(${'$'}pullRequestReviewId: ID!, ${'$'}event: PullRequestReviewEvent!, ${'$'}body: String) {
  submitPullRequestReview(input: { pullRequestReviewId: ${'$'}pullRequestReviewId, event: ${'$'}event, body: ${'$'}body }) {
    pullRequestReview {
      id
      state
      body
    }
  }
}
"""

private const val GRAPHQL_DELETE_PR_REVIEW = """
mutation(${'$'}pullRequestReviewId: ID!) {
  deletePullRequestReview(input: { pullRequestReviewId: ${'$'}pullRequestReviewId }) {
    pullRequestReview {
      id
    }
  }
}
"""

private const val GRAPHQL_MODERATION_BATCH_SIZE = 100

private const val GRAPHQL_FETCH_COMMENT_MODERATION_STATES = """
query(${'$'}ids: [ID!]!) {
  nodes(ids: ${'$'}ids) {
    ... on Node {
      id
    }
    ... on Minimizable {
      isMinimized
      minimizedReason
      viewerCanMinimize
      viewerCanUnminimize
    }
  }
}
"""

private const val GRAPHQL_MINIMIZE_COMMENT = """
mutation(${'$'}subjectId: ID!, ${'$'}classifier: ReportedContentClassifiers!) {
  minimizeComment(input: { subjectId: ${'$'}subjectId, classifier: ${'$'}classifier }) {
    minimizedComment {
      isMinimized
      minimizedReason
      viewerCanMinimize
      viewerCanUnminimize
    }
  }
}
"""

private const val GRAPHQL_UNMINIMIZE_COMMENT = """
mutation(${'$'}subjectId: ID!) {
  unminimizeComment(input: { subjectId: ${'$'}subjectId }) {
    unminimizedComment {
      isMinimized
      minimizedReason
      viewerCanMinimize
      viewerCanUnminimize
    }
  }
}
"""

private const val GRAPHQL_DISMISS_PR_REVIEW = """
mutation(${'$'}pullRequestReviewId: ID!, ${'$'}message: String!) {
  dismissPullRequestReview(input: { pullRequestReviewId: ${'$'}pullRequestReviewId, message: ${'$'}message }) {
    pullRequestReview {
      id
      state
    }
  }
}
"""

private const val GRAPHQL_FETCH_PR_REVIEW_THREADS = """
query(${'$'}owner: String!, ${'$'}repo: String!, ${'$'}number: Int!) {
  repository(owner: ${'$'}owner, name: ${'$'}repo) {
    pullRequest(number: ${'$'}number) {
      reviewThreads(first: 100) {
        nodes {
          id
          isResolved
          isOutdated
          path
          line
          originalLine
          startLine
          originalStartLine
          diffSide
          comments(first: 50) {
            nodes {
              id
              databaseId
              body
              createdAt
              state
              isMinimized
              minimizedReason
              viewerCanMinimize
              viewerCanUnminimize
              pullRequestReview {
                id
                state
              }
              author {
                login
                avatarUrl
              }
            }
          }
        }
      }
    }
  }
}
"""

private const val GRAPHQL_FETCH_PR_DIFF_REVIEW_METADATA = """
query(${'$'}owner: String!, ${'$'}repo: String!, ${'$'}number: Int!) {
  repository(owner: ${'$'}owner, name: ${'$'}repo) {
    pullRequest(number: ${'$'}number) {
      reviewThreads(first: 100) {
        nodes {
          id
          isResolved
          isOutdated
          path
          line
          originalLine
          startLine
          originalStartLine
          diffSide
          comments(first: 50) {
            nodes {
              id
              databaseId
              body
              createdAt
              state
              isMinimized
              minimizedReason
              viewerCanMinimize
              viewerCanUnminimize
              pullRequestReview {
                id
                state
              }
              author {
                login
                avatarUrl
              }
            }
          }
        }
      }
      reviews(first: 20, states: [PENDING]) {
        nodes {
          id
          databaseId
          body
          state
          viewerDidAuthor
          author {
            login
          }
          comments {
            totalCount
          }
        }
      }
    }
  }
}
"""

private const val GRAPHQL_ADD_PR_REVIEW_THREAD_REPLY = """
mutation(${'$'}threadId: ID!, ${'$'}body: String!) {
  addPullRequestReviewThreadReply(input: { pullRequestReviewThreadId: ${'$'}threadId, body: ${'$'}body }) {
    comment {
      id
      databaseId
      body
      createdAt
      state
      isMinimized
      minimizedReason
      viewerCanMinimize
      viewerCanUnminimize
      pullRequestReview {
        id
        state
      }
      author {
        login
        avatarUrl
      }
    }
  }
}
"""

private const val GRAPHQL_ADD_PR_REVIEW_THREAD = """
mutation(${'$'}pullRequestId: ID, ${'$'}pullRequestReviewId: ID, ${'$'}path: String!, ${'$'}line: Int!, ${'$'}side: DiffSide!, ${'$'}startLine: Int, ${'$'}startSide: DiffSide, ${'$'}body: String!) {
  addPullRequestReviewThread(input: { pullRequestId: ${'$'}pullRequestId, pullRequestReviewId: ${'$'}pullRequestReviewId, path: ${'$'}path, line: ${'$'}line, side: ${'$'}side, startLine: ${'$'}startLine, startSide: ${'$'}startSide, body: ${'$'}body }) {
    thread {
      id
      isResolved
      isOutdated
      path
      line
      originalLine
      startLine
      originalStartLine
      diffSide
      comments(first: 50) {
        nodes {
          id
          databaseId
          body
          createdAt
          state
          isMinimized
          minimizedReason
          viewerCanMinimize
          viewerCanUnminimize
          pullRequestReview {
            id
            state
          }
          author {
            login
            avatarUrl
          }
        }
      }
    }
  }
}
"""

private const val GRAPHQL_MARK_FILE_AS_VIEWED = """
mutation(${'$'}pullRequestId: ID!, ${'$'}path: String!) {
  markFileAsViewed(input: { pullRequestId: ${'$'}pullRequestId, path: ${'$'}path }) {
    pullRequest {
      id
    }
  }
}
"""

private const val GRAPHQL_UNMARK_FILE_AS_VIEWED = """
mutation(${'$'}pullRequestId: ID!, ${'$'}path: String!) {
  unmarkFileAsViewed(input: { pullRequestId: ${'$'}pullRequestId, path: ${'$'}path }) {
    pullRequest {
      id
    }
  }
}
"""

private const val GRAPHQL_RESOLVE_REVIEW_THREAD = """
mutation(${'$'}threadId: ID!) {
  resolveReviewThread(input: { threadId: ${'$'}threadId }) {
    thread {
      id
      isResolved
    }
  }
}
"""

private const val GRAPHQL_UNRESOLVE_REVIEW_THREAD = """
mutation(${'$'}threadId: ID!) {
  unresolveReviewThread(input: { threadId: ${'$'}threadId }) {
    thread {
      id
      isResolved
    }
  }
}
"""

private const val USER_STATUS_QUERY = """
query(${'$'}login: String!) {
  user(login: ${'$'}login) {
    status {
      emoji
      emojiHTML
      message
      indicatesLimitedAvailability
      expiresAt
      organization {
        login
      }
    }
  }
}
"""

private const val CHANGE_USER_STATUS_MUTATION = """
mutation(${'$'}input: ChangeUserStatusInput!) {
  changeUserStatus(input: ${'$'}input) {
    status {
      emoji
      emojiHTML
      message
      indicatesLimitedAvailability
      expiresAt
      organization {
        login
      }
    }
  }
}
"""

private const val GRAPHQL_FETCH_PINNED_REPOS = """
query(${'$'}login: String!) {
  repositoryOwner(login: ${'$'}login) {
    ... on ProfileOwner {
      pinnedItems(first: 6, types: [REPOSITORY]) {
        nodes {
          ... on Repository {
            databaseId
            name
            owner {
              login
              avatarUrl
            }
            description
            primaryLanguage {
              name
              color
            }
            stargazerCount
            forkCount
            issues(states: OPEN) {
              totalCount
            }
            pullRequests(states: OPEN) {
              totalCount
            }
            defaultBranchRef {
              name
            }
            viewerHasStarred
            isPrivate
            updatedAt
          }
        }
      }
    }
  }
}
"""

private fun JsonObject.parsePinnedRepos(): List<RepoSummary> {
    val data = this["data"] as? JsonObject ?: return emptyList()
    val ownerObj = data["repositoryOwner"] as? JsonObject ?: return emptyList()
    val pinnedItems = ownerObj["pinnedItems"] as? JsonObject ?: return emptyList()
    val nodes = pinnedItems["nodes"] as? JsonArray ?: return emptyList()

    return nodes.mapNotNull { nodeEl ->
        val node = nodeEl as? JsonObject ?: return@mapNotNull null
        val name = node["name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val repoOwner = node["owner"] as? JsonObject
        val ownerLogin =
            repoOwner
                ?.get("login")
                ?.jsonPrimitive
                ?.contentOrNull
                ?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val ownerAvatar = repoOwner["avatarUrl"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val databaseId =
            node["databaseId"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                ?: "$ownerLogin/$name"
        val primaryLang = node["primaryLanguage"] as? JsonObject
        val langName =
            primaryLang
                ?.get("name")
                ?.jsonPrimitive
                ?.contentOrNull
                .orEmpty()
                .ifBlank { "Unknown" }
        val langHex =
            primaryLang
                ?.get("color")
                ?.jsonPrimitive
                ?.contentOrNull
                ?.removePrefix("#")
                ?.toLongOrNull(16)
                ?.let { 0xFF000000L or it }
                ?: languageColorHex(langName)
        val defaultBranch =
            (node["defaultBranchRef"] as? JsonObject)
                ?.get("name")
                ?.jsonPrimitive
                ?.contentOrNull
                ?.takeIf { it.isNotBlank() }
                ?: "main"
        val openIssues = (node["issues"] as? JsonObject)?.get("totalCount")?.jsonPrimitive?.intOrNull ?: 0
        val openPrs = (node["pullRequests"] as? JsonObject)?.get("totalCount")?.jsonPrimitive?.intOrNull ?: 0
        val updatedAtRaw = node["updatedAt"]?.jsonPrimitive?.contentOrNull.orEmpty()
        RepoSummary(
            id = databaseId,
            owner = ownerLogin,
            name = name,
            description = node["description"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            primaryLanguage = langName,
            languageColorHex = langHex,
            starsCount = node["stargazerCount"]?.jsonPrimitive?.intOrNull ?: 0,
            forksCount = node["forkCount"]?.jsonPrimitive?.intOrNull ?: 0,
            openIssuesCount = openIssues,
            openPrsCount = openPrs,
            defaultBranch = defaultBranch,
            isStarred = node["viewerHasStarred"]?.jsonPrimitive?.booleanOrNull ?: false,
            isPinned = true,
            isPrivate = node["isPrivate"]?.jsonPrimitive?.booleanOrNull ?: false,
            updatedAtRelative = updatedAtRaw.trim(),
            readmePreview = "",
            ownerAvatarUrl = ownerAvatar,
        )
    }
}

private const val GRAPHQL_FETCH_CONTRIBUTION_CALENDAR = """
query(${'$'}login: String!) {
  user(login: ${'$'}login) {
    contributionsCollection {
      contributionCalendar {
        totalContributions
        weeks {
          contributionDays {
            date
            contributionCount
            contributionLevel
          }
        }
      }
    }
  }
}
"""

private fun JsonObject.parseContributionCalendar(): ContributionCalendar {
    val data = this["data"] as? JsonObject ?: return ContributionCalendar()
    val user = data["user"] as? JsonObject ?: return ContributionCalendar()
    val collection = user["contributionsCollection"] as? JsonObject ?: return ContributionCalendar()
    val calendar = collection["contributionCalendar"] as? JsonObject ?: return ContributionCalendar()
    val total = calendar["totalContributions"]?.jsonPrimitive?.intOrNull ?: 0
    val weeksJson = calendar["weeks"] as? JsonArray ?: return ContributionCalendar(totalContributions = total)

    val weeks =
        weeksJson.mapNotNull { weekEl ->
            val weekObj = weekEl as? JsonObject ?: return@mapNotNull null
            val daysJson = weekObj["contributionDays"] as? JsonArray ?: return@mapNotNull null
            daysJson.mapNotNull { dayEl ->
                val dayObj = dayEl as? JsonObject ?: return@mapNotNull null
                val date = dayObj["date"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val count = dayObj["contributionCount"]?.jsonPrimitive?.intOrNull ?: 0
                val level =
                    when (dayObj["contributionLevel"]?.jsonPrimitive?.contentOrNull) {
                        "FIRST_QUARTILE" -> 1
                        "SECOND_QUARTILE" -> 2
                        "THIRD_QUARTILE" -> 3
                        "FOURTH_QUARTILE" -> 4
                        else -> 0
                    }
                ContributionDay(date = date, count = count, level = level)
            }
        }
    return ContributionCalendar(
        totalContributions = total,
        weeks = weeks,
    )
}

private const val GRAPHQL_FETCH_REPO_STAR_LISTS = """
query(${'$'}owner: String!, ${'$'}repo: String!) {
  repository(owner: ${'$'}owner, name: ${'$'}repo) {
    id
    viewerHasStarred
  }
  viewer {
    lists(first: 100) {
      nodes {
        id
        name
        description
        isPrivate
        items(first: 100) {
          totalCount
          nodes {
            ... on Repository {
              id
            }
          }
        }
      }
    }
  }
}
"""

private const val GRAPHQL_UPDATE_USER_LISTS_FOR_ITEM = """
mutation(${'$'}itemId: ID!, ${'$'}listIds: [ID!]!) {
  updateUserListsForItem(input: { itemId: ${'$'}itemId, listIds: ${'$'}listIds }) {
    lists {
      id
    }
  }
}
"""

private const val GRAPHQL_CREATE_USER_LIST = """
mutation(${'$'}name: String!, ${'$'}description: String, ${'$'}isPrivate: Boolean!) {
  createUserList(input: { name: ${'$'}name, description: ${'$'}description, isPrivate: ${'$'}isPrivate }) {
    list {
      id
      name
      description
      isPrivate
    }
  }
}
"""

private const val GRAPHQL_DELETE_USER_LIST = """
mutation(${'$'}listId: ID!) {
  deleteUserList(input: { listId: ${'$'}listId }) {
    user {
      id
    }
  }
}
"""

private const val GRAPHQL_FETCH_REPO_NODE_ID = """
query(${'$'}owner: String!, ${'$'}repo: String!) {
  repository(owner: ${'$'}owner, name: ${'$'}repo) {
    id
  }
}
"""

private const val GRAPHQL_FETCH_DISCUSSION_CATEGORIES = """
query(${'$'}owner: String!, ${'$'}repo: String!) {
  repository(owner: ${'$'}owner, name: ${'$'}repo) {
    discussionCategories(first: 50) {
      nodes {
        id
        name
        slug
        emoji
        description
        isAnswerable
      }
    }
  }
}
"""

private const val GRAPHQL_FETCH_DISCUSSIONS = """
query(${'$'}owner: String!, ${'$'}repo: String!, ${'$'}categoryId: ID, ${'$'}first: Int!, ${'$'}after: String) {
  repository(owner: ${'$'}owner, name: ${'$'}repo) {
    discussions(first: ${'$'}first, after: ${'$'}after, categoryId: ${'$'}categoryId, orderBy: { field: UPDATED_AT, direction: DESC }) {
      pageInfo {
        hasNextPage
        endCursor
      }
      nodes {
        id
        number
        title
        createdAt
        updatedAt
        upvoteCount
        isAnswered
        author {
          login
          avatarUrl
        }
        category {
          name
          emoji
        }
        comments {
          totalCount
        }
      }
    }
  }
}
"""

private const val GRAPHQL_FETCH_DISCUSSION_DETAIL = """
query(${'$'}owner: String!, ${'$'}repo: String!, ${'$'}number: Int!) {
  repository(owner: ${'$'}owner, name: ${'$'}repo) {
    discussion(number: ${'$'}number) {
      id
      number
      title
      body
      url
      createdAt
      updatedAt
      upvoteCount
      isAnswered
      author {
        login
        avatarUrl
      }
      category {
        name
        emoji
      }
      comments(first: 50) {
        totalCount
        nodes {
          id
          databaseId
          body
          createdAt
          isAnswer
          upvoteCount
          author {
            login
            avatarUrl
          }
          replies(first: 25) {
            nodes {
              id
              databaseId
              body
              createdAt
              isAnswer
              upvoteCount
              author {
                login
                avatarUrl
              }
            }
          }
        }
      }
    }
  }
}
"""

private const val GRAPHQL_CREATE_DISCUSSION = """
mutation(${'$'}repositoryId: ID!, ${'$'}categoryId: ID!, ${'$'}title: String!, ${'$'}body: String!) {
  createDiscussion(input: { repositoryId: ${'$'}repositoryId, categoryId: ${'$'}categoryId, title: ${'$'}title, body: ${'$'}body }) {
    discussion {
      id
      number
      title
      createdAt
      updatedAt
      upvoteCount
      isAnswered
      author {
        login
        avatarUrl
      }
      category {
        name
        emoji
      }
      comments {
        totalCount
      }
    }
  }
}
"""

private const val GRAPHQL_ADD_DISCUSSION_COMMENT = """
mutation(${'$'}discussionId: ID!, ${'$'}body: String!, ${'$'}replyToId: ID) {
  addDiscussionComment(input: { discussionId: ${'$'}discussionId, body: ${'$'}body, replyToId: ${'$'}replyToId }) {
    comment {
      id
      body
      createdAt
      isAnswer
      upvoteCount
      author {
        login
        avatarUrl
      }
    }
  }
}
"""

private const val GRAPHQL_MARK_DISCUSSION_ANSWER = """
mutation(${'$'}id: ID!) {
  markDiscussionCommentAsAnswer(input: { id: ${'$'}id }) {
    discussion {
      id
    }
  }
}
"""

private const val GRAPHQL_UNMARK_DISCUSSION_ANSWER = """
mutation(${'$'}id: ID!) {
  unmarkDiscussionCommentAsAnswer(input: { id: ${'$'}id }) {
    discussion {
      id
    }
  }
}
"""

private data class RepoStarListsSnapshot(
    val repoNodeId: String,
    val viewerHasStarred: Boolean,
    val lists: List<CachedUserStarList>,
)

private fun JsonObject.parseRepoStarListsSnapshot(): RepoStarListsSnapshot {
    val data =
        this["data"] as? JsonObject
            ?: throw GitHubErrorException(GitHubError.ServerUnavailable, "Missing GraphQL data")
    val repoObj =
        data["repository"] as? JsonObject
            ?: throw GitHubErrorException(GitHubError.NotFound, "Repository not found")
    val repoNodeId = repoObj["id"]?.jsonPrimitive?.contentOrNull.orEmpty()
    val viewerHasStarred = repoObj["viewerHasStarred"]?.jsonPrimitive?.booleanOrNull ?: false
    val viewerObj = data["viewer"] as? JsonObject
    val listsObj = viewerObj?.get("lists") as? JsonObject
    val nodes = listsObj?.get("nodes") as? JsonArray
    val lists =
        nodes.orEmpty().mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val description = obj["description"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val isPrivate = obj["isPrivate"]?.jsonPrimitive?.booleanOrNull ?: false
            val itemsObj = obj["items"] as? JsonObject
            val totalCount = itemsObj?.get("totalCount")?.jsonPrimitive?.intOrNull ?: 0
            val itemNodes = itemsObj?.get("nodes") as? JsonArray
            val repoNodeIds =
                itemNodes
                    .orEmpty()
                    .mapNotNull { itemEl ->
                        (itemEl as? JsonObject)
                            ?.get("id")
                            ?.jsonPrimitive
                            ?.contentOrNull
                            ?.takeIf { it.isNotBlank() }
                    }.toSet()
            CachedUserStarList(
                id = id,
                name = name,
                description = description,
                isPrivate = isPrivate,
                itemsCount = totalCount,
                repoNodeIds = repoNodeIds,
            )
        }
    return RepoStarListsSnapshot(
        repoNodeId = repoNodeId,
        viewerHasStarred = viewerHasStarred,
        lists = lists,
    )
}

private fun JsonObject.parseUpdatedUserStarListIds(): List<String> {
    val data = this["data"] as? JsonObject ?: return emptyList()
    val payload = data["updateUserListsForItem"] as? JsonObject ?: return emptyList()
    val lists = payload["lists"] as? JsonArray ?: return emptyList()
    return lists.mapNotNull { el ->
        (el as? JsonObject)?.get("id")?.jsonPrimitive?.contentOrNull
    }
}

private fun failGraphQl(
    error: GitHubError,
    message: String,
): Nothing = throw GitHubErrorException(error, message)

private fun JsonObject.parseCreatedUserStarList(): UserStarList {
    val data =
        this["data"] as? JsonObject
            ?: failGraphQl(GitHubError.ServerUnavailable, "Missing GraphQL data")
    val payload =
        data["createUserList"] as? JsonObject
            ?: failGraphQl(GitHubError.ServerUnavailable, "Missing createUserList payload")
    val obj =
        payload["list"] as? JsonObject
            ?: failGraphQl(GitHubError.ServerUnavailable, "Missing created list")
    val id =
        obj["id"]?.jsonPrimitive?.contentOrNull
            ?: failGraphQl(GitHubError.ServerUnavailable, "Missing list ID")
    val name =
        obj["name"]?.jsonPrimitive?.contentOrNull
            ?: failGraphQl(GitHubError.ServerUnavailable, "Missing list name")
    return UserStarList(
        id = id,
        name = name,
        description = obj["description"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        isPrivate = obj["isPrivate"]?.jsonPrimitive?.booleanOrNull ?: false,
        itemsCount = 0,
        containsRepo = false,
    )
}

private data class PersistedViewerStarLists(
    val accountKey: String,
    val updatedAtMs: Long,
    val lists: List<CachedUserStarList>,
) {
    fun isExpired(
        nowMs: Long,
        ttlMs: Long,
    ): Boolean = nowMs - updatedAtMs >= ttlMs
}

private data class PersistedRepoNodeIds(
    val accountKey: String,
    val entries: Map<String, String>,
)

private fun encodeViewerStarLists(
    accountKey: String,
    updatedAtMs: Long,
    lists: List<CachedUserStarList>,
): String =
    buildJsonObject {
        put("accountKey", accountKey)
        put("updatedAtMs", updatedAtMs)
        put(
            "lists",
            JsonArray(
                lists.map { list ->
                    buildJsonObject {
                        put("id", list.id)
                        put("name", list.name)
                        put("description", list.description)
                        put("isPrivate", list.isPrivate)
                        put("itemsCount", list.itemsCount)
                        put("repoNodeIds", JsonArray(list.repoNodeIds.map(::JsonPrimitive)))
                    }
                },
            ),
        )
    }.toString()

private fun decodeViewerStarLists(raw: String): PersistedViewerStarLists? =
    runCatching {
        val root = Json.parseToJsonElement(raw).jsonObject
        val accountKey = root["accountKey"]?.jsonPrimitive?.contentOrNull ?: return null
        val updatedAtMs = root["updatedAtMs"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: return null
        val listsArray = root["lists"] as? JsonArray ?: return null
        val lists =
            listsArray.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val repoIds =
                    (obj["repoNodeIds"] as? JsonArray)
                        .orEmpty()
                        .mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank) }
                        .toSet()
                CachedUserStarList(
                    id = id,
                    name = name,
                    description = obj["description"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    isPrivate = obj["isPrivate"]?.jsonPrimitive?.booleanOrNull ?: false,
                    itemsCount = obj["itemsCount"]?.jsonPrimitive?.intOrNull ?: 0,
                    repoNodeIds = repoIds,
                )
            }
        PersistedViewerStarLists(accountKey = accountKey, updatedAtMs = updatedAtMs, lists = lists)
    }.getOrNull()

private fun encodeRepoNodeIds(
    accountKey: String,
    entries: Map<String, String>,
): String =
    buildJsonObject {
        put("accountKey", accountKey)
        put(
            "entries",
            buildJsonObject {
                entries.forEach { (k, v) -> put(k, v) }
            },
        )
    }.toString()

private fun decodeRepoNodeIds(raw: String): PersistedRepoNodeIds? =
    runCatching {
        val root = Json.parseToJsonElement(raw).jsonObject
        val accountKey = root["accountKey"]?.jsonPrimitive?.contentOrNull ?: return null
        val entriesObj = root["entries"] as? JsonObject ?: return null
        val entries = LinkedHashMap<String, String>(entriesObj.size)
        entriesObj.forEach { (k, v) ->
            val id = (v as? JsonPrimitive)?.contentOrNull
            if (!id.isNullOrBlank()) {
                entries[k] = id
            }
        }
        PersistedRepoNodeIds(accountKey = accountKey, entries = entries)
    }.getOrNull()

private fun RepoSummary.toCachedPermissions(): RepoPermissionsDto? {
    val canPush = viewerCanPush
    val isAdmin = viewerIsAdmin
    if (canPush == null && isAdmin == null) return null
    val push = isAdmin == true || canPush == true
    return RepoPermissionsDto(
        admin = isAdmin == true,
        maintain = push,
        push = push,
        triage = push,
        pull = true,
    )
}

private const val MAX_PR_CACHE_ENTRIES = 20
private const val NOTIFICATIONS_PAGE_SIZE = 50
private const val VIEWER_STAR_LISTS_CACHE_KEY = "viewer"
private const val STAR_LISTS_DISK_TTL_MS = 24L * 60L * 60L * 1_000L
private const val MAX_PERSISTED_REPO_NODE_IDS = 200
private const val PR_DETAIL_TTL_MS = 60_000L
private const val DIFF_FILES_TTL_MS = 3L * 60_000L
private const val REFRESH_ALL_COOLDOWN_MS = 45_000L
private const val META_REFRESH_ALL = "refresh_all"
private const val MAX_OFFLINE_ACTION_RETRIES = 5
private const val OFFLINE_ACTION_BATCH_CHUNK_SIZE = 500
internal const val MAX_CONCURRENT_OFFLINE_ACTION_REPLAYS = 4
internal const val MAX_CONCURRENT_NOTIFICATION_BATCH_REQUESTS = 6
private const val SAVED_SEARCH_COUNT_MAX_CONCURRENCY = 2
internal const val SAVED_SEARCH_GRAPHQL_BATCH_SIZE = 20

internal fun isGraphQlCountEligible(scope: SearchScope): Boolean =
    when (scope) {
        SearchScope.REPOSITORIES,
        SearchScope.USERS,
        SearchScope.ISSUES,
        SearchScope.PULL_REQUESTS,
        -> true
        SearchScope.CODE,
        SearchScope.COMMITS,
        -> false
    }

private fun SearchScope.toGraphQlSearchSpec(): Pair<String, String> =
    when (this) {
        SearchScope.REPOSITORIES -> "REPOSITORY" to "repositoryCount"
        SearchScope.USERS -> "USER" to "userCount"
        SearchScope.ISSUES, SearchScope.PULL_REQUESTS -> "ISSUE" to "issueCount"
        SearchScope.CODE, SearchScope.COMMITS -> error("Scope $this is not supported by GitHub GraphQL search")
    }

internal fun qualifySavedIssuePrQuery(
    baseQuery: String,
    scope: SearchScope,
    stateFilter: IssuePrStateFilter?,
): String {
    val hasExplicitState =
        baseQuery.contains("is:open", ignoreCase = true) ||
            baseQuery.contains("is:closed", ignoreCase = true) ||
            baseQuery.contains("state:", ignoreCase = true)
    val withState =
        buildString {
            append(baseQuery)
            val stateQualifier = stateFilter?.qualifier
            if (stateQualifier != null && !hasExplicitState) {
                append(' ')
                append(stateQualifier)
            }
        }
    return when (scope) {
        SearchScope.ISSUES ->
            if (
                withState.contains("is:issue", ignoreCase = true) ||
                withState.contains("is:pr", ignoreCase = true) ||
                withState.contains("type:", ignoreCase = true)
            ) {
                withState
            } else {
                "$withState is:issue"
            }
        SearchScope.PULL_REQUESTS ->
            if (
                withState.contains("is:pr", ignoreCase = true) ||
                withState.contains("type:pr", ignoreCase = true)
            ) {
                withState
            } else {
                "$withState is:pr"
            }
        else -> withState
    }
}

internal fun buildSavedSearchCountsGraphQlRequest(entries: List<SavedSearch>): GraphQlRequestDto {
    val variableDecls = entries.indices.joinToString(", ") { index -> "\$q$index: String!" }
    val selectionSet =
        entries.indices.joinToString("\n") { index ->
            val (searchType, countField) = entries[index].scope.toGraphQlSearchSpec()
            "  s$index: search(query: \$q$index, type: $searchType, first: 1) { $countField }"
        }
    val query = "query($variableDecls) {\n$selectionSet\n}"
    val variables =
        buildJsonObject {
            entries.forEachIndexed { index, entry ->
                val trimmed = entry.query.trim()
                val queryValue =
                    when (entry.scope) {
                        SearchScope.ISSUES, SearchScope.PULL_REQUESTS ->
                            qualifySavedIssuePrQuery(
                                baseQuery = trimmed,
                                scope = entry.scope,
                                stateFilter = entry.issuePrStateFilter,
                            )
                        else -> trimmed
                    }
                put("q$index", queryValue)
            }
        }
    return GraphQlRequestDto(query = query, variables = variables)
}

internal fun parseSavedSearchCountsGraphQlData(
    data: JsonObject,
    entries: List<SavedSearch>,
): Map<Long, Int> =
    buildMap {
        entries.forEachIndexed { index, entry ->
            val (_, countField) = entry.scope.toGraphQlSearchSpec()
            val searchObj = data["s$index"] as? JsonObject ?: return@forEachIndexed
            val count = searchObj[countField]?.jsonPrimitive?.intOrNull ?: return@forEachIndexed
            put(entry.id, count.coerceAtLeast(0))
        }
    }

private fun normalizeOfflineActionTargetKey(targetKey: String): String = targetKey.trim().lowercase(Locale.ROOT)

private fun <K, V> Map<K, V>.trimToTailRatio(ratio: Double): Map<K, V> {
    val safeRatio = ratio.coerceIn(0.0, 1.0)
    if (safeRatio >= 1.0) return this
    if (safeRatio <= 0.0 || isEmpty()) return emptyMap()
    val keep = (size * safeRatio).toInt().coerceAtLeast(1).coerceAtMost(size)
    if (keep >= size) return this
    return entries.toList().takeLast(keep).associateTo(LinkedHashMap(keep)) { it.key to it.value }
}

private fun <T> List<T>.trimToTailRatio(ratio: Double): List<T> {
    val safeRatio = ratio.coerceIn(0.0, 1.0)
    if (safeRatio >= 1.0) return this
    if (safeRatio <= 0.0 || isEmpty()) return emptyList()
    val keep = (size * safeRatio).toInt().coerceAtLeast(1).coerceAtMost(size)
    if (keep >= size) return this
    return takeLast(keep)
}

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

private const val HTTP_TOO_MANY_REQUESTS = 429
private const val HTTP_FORBIDDEN = 403
private const val HTTP_NOT_FOUND = 404

private const val ISSUE_TEMPLATE_DIRECTORY_PATH = ".github/ISSUE_TEMPLATE"
private const val PR_TEMPLATE_DIRECTORY_PATH = ".github/PULL_REQUEST_TEMPLATE"

internal val ISSUE_TEMPLATE_FALLBACK_PATHS =
    listOf(
        ".github/ISSUE_TEMPLATE.md",
        "ISSUE_TEMPLATE.md",
        "docs/ISSUE_TEMPLATE.md",
    )

internal val PR_TEMPLATE_FALLBACK_PATHS =
    listOf(
        ".github/pull_request_template.md",
        ".github/PULL_REQUEST_TEMPLATE.md",
        "pull_request_template.md",
        "PULL_REQUEST_TEMPLATE.md",
        "docs/pull_request_template.md",
        "docs/PULL_REQUEST_TEMPLATE.md",
    )

internal fun buildIssueTemplatesGraphQlRequest(
    owner: String,
    repo: String,
    ref: String? = null,
): GraphQlRequestDto =
    buildTemplateDiscoveryGraphQlRequest(
        owner = owner,
        repo = repo,
        ref = ref,
        directoryPath = ISSUE_TEMPLATE_DIRECTORY_PATH,
        fallbackPaths = ISSUE_TEMPLATE_FALLBACK_PATHS,
    )

internal fun buildPullRequestTemplatesGraphQlRequest(
    owner: String,
    repo: String,
    ref: String? = null,
): GraphQlRequestDto =
    buildTemplateDiscoveryGraphQlRequest(
        owner = owner,
        repo = repo,
        ref = ref,
        directoryPath = PR_TEMPLATE_DIRECTORY_PATH,
        fallbackPaths = PR_TEMPLATE_FALLBACK_PATHS,
    )

private fun buildTemplateDiscoveryGraphQlRequest(
    owner: String,
    repo: String,
    ref: String?,
    directoryPath: String,
    fallbackPaths: List<String>,
): GraphQlRequestDto {
    val targetRef = ref?.trim()?.ifBlank { null } ?: "HEAD"
    val fallbackVarDecls = fallbackPaths.indices.joinToString(", ") { index -> "\$fallback$index: String!" }
    val fallbackSelections =
        fallbackPaths.indices.joinToString("\n") { index ->
            """
            |    fallback$index: object(expression: ${'$'}fallback$index) {
            |      ... on Blob {
            |        text
            |      }
            |    }
            """.trimMargin()
        }
    val query =
        """
        |query(${'$'}owner: String!, ${'$'}repo: String!, ${'$'}dirExpr: String!, $fallbackVarDecls) {
        |  repository(owner: ${'$'}owner, name: ${'$'}repo) {
        |    dir: object(expression: ${'$'}dirExpr) {
        |      ... on Tree {
        |        entries {
        |          name
        |          path
        |          type
        |          object {
        |            ... on Blob {
        |              text
        |            }
        |          }
        |        }
        |      }
        |    }
        |$fallbackSelections
        |  }
        |}
        """.trimMargin()
    val variables =
        buildJsonObject {
            put("owner", owner)
            put("repo", repo)
            put("dirExpr", "$targetRef:$directoryPath")
            fallbackPaths.forEachIndexed { index, path ->
                put("fallback$index", "$targetRef:$path")
            }
        }
    return GraphQlRequestDto(query = query, variables = variables)
}

internal fun parseIssueTemplatesGraphQlData(repository: JsonObject): IssueTemplateDiscoveryResult {
    val dirEntries = extractTemplateTreeBlobEntries(repository, ISSUE_TEMPLATE_DIRECTORY_PATH)
    val config =
        dirEntries
            .firstOrNull { isIssueTemplateConfigFile(it.name) }
            ?.text
            ?.let(IssueTemplateParser::parseConfigYml)
            ?: IssueTemplateConfig()
    val dirTemplates =
        dirEntries
            .filter { isSupportedIssueTemplateFile(it.name) }
            .map { entry -> parseIssueTemplateByExtension(entry.name, entry.path, entry.text) }
    val templates =
        dirTemplates.ifEmpty {
            ISSUE_TEMPLATE_FALLBACK_PATHS
                .mapIndexedNotNull { index, path ->
                    extractGraphQlBlobText(repository["fallback$index"])?.let { text ->
                        IssueTemplateParser.parseMarkdownTemplate(
                            fileName = path.substringAfterLast('/'),
                            path = path,
                            raw = text,
                        )
                    }
                }.take(1)
        }
    return IssueTemplateDiscoveryResult(templates = templates, config = config)
}

internal fun parsePullRequestTemplatesGraphQlData(repository: JsonObject): List<PullRequestTemplate> {
    val dirTemplates =
        extractTemplateTreeBlobEntries(repository, PR_TEMPLATE_DIRECTORY_PATH)
            .filter { isMarkdownTemplateFile(it.name) }
            .map { entry ->
                PullRequestTemplate(
                    name = IssueTemplateParser.beautifyTemplateFileName(entry.name),
                    path = entry.path,
                    body = normalizeTemplateLineEndings(entry.text).trimStart('\n'),
                )
            }
    return dirTemplates.ifEmpty {
        PR_TEMPLATE_FALLBACK_PATHS
            .mapIndexedNotNull { index, path ->
                extractGraphQlBlobText(repository["fallback$index"])?.let { text ->
                    PullRequestTemplate(
                        name = IssueTemplateParser.beautifyTemplateFileName(path.substringAfterLast('/')),
                        path = path,
                        body = normalizeTemplateLineEndings(text).trimStart('\n'),
                    )
                }
            }.take(1)
    }
}

private data class GraphQlTemplateTreeEntry(
    val name: String,
    val path: String,
    val text: String,
)

private fun extractTemplateTreeBlobEntries(
    repository: JsonObject,
    directoryPath: String,
): List<GraphQlTemplateTreeEntry> {
    val dirObj = repository["dir"] as? JsonObject ?: return emptyList()
    val entries = dirObj["entries"] as? JsonArray ?: return emptyList()
    return entries
        .mapNotNull { element ->
            val entryObj = element as? JsonObject ?: return@mapNotNull null
            val type = entryObj["type"]?.jsonPrimitive?.contentOrNull
            if (type != null && !type.equals("blob", ignoreCase = true)) return@mapNotNull null
            val name =
                entryObj["name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
            val text = extractGraphQlBlobText(entryObj["object"]) ?: return@mapNotNull null
            val path =
                entryObj["path"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                    ?: "$directoryPath/$name"
            GraphQlTemplateTreeEntry(name = name, path = path, text = text)
        }.sortedBy { it.name.lowercase() }
}

private fun extractGraphQlBlobText(element: JsonElement?): String? =
    (element as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull

private fun normalizeTemplateLineEndings(raw: String): String = raw.replace("\r\n", "\n").replace("\r", "\n")

private fun isIssueTemplateConfigFile(name: String): Boolean {
    val lower = name.lowercase()
    return lower == "config.yml" || lower == "config.yaml"
}

private fun isSupportedIssueTemplateFile(name: String): Boolean {
    val lower = name.lowercase()
    return !isIssueTemplateConfigFile(name) &&
        (
            lower.endsWith(".md") ||
                lower.endsWith(".markdown") ||
                lower.endsWith(".yml") ||
                lower.endsWith(".yaml")
        )
}

private fun parseIssueTemplateByExtension(
    fileName: String,
    path: String,
    content: String,
): IssueTemplate {
    val lower = fileName.lowercase()
    return if (lower.endsWith(".yml") || lower.endsWith(".yaml")) {
        IssueTemplateParser.parseYamlFormTemplate(fileName = fileName, path = path, raw = content)
    } else {
        IssueTemplateParser.parseMarkdownTemplate(fileName = fileName, path = path, raw = content)
    }
}

private fun isMarkdownTemplateFile(name: String): Boolean {
    val lower = name.lowercase()
    return lower.endsWith(".md") || lower.endsWith(".markdown")
}

private data class IssueTemplateDirectoryLoadResult(
    val config: IssueTemplateConfig = IssueTemplateConfig(),
    val templates: List<IssueTemplate> = emptyList(),
    val allFetchesConfirmed: Boolean = true,
)

private data class FallbackProbeResult<T>(
    val templates: List<T>,
    val allFailuresConfirmedNotFound: Boolean,
)

private fun templateCacheKey(
    owner: String,
    repo: String,
    ref: String?,
): String = "${owner.lowercase()}/${repo.lowercase()}:${ref.orEmpty()}"

private fun Throwable?.isHttpNotFound(): Boolean = this is HttpException && code() == HTTP_NOT_FOUND

private fun Result<*>.isConfirmedProbe(): Boolean = isSuccess || exceptionOrNull().isHttpNotFound()

private fun prCacheKey(
    repoFullName: String,
    number: Int,
): String = "${repoFullName.lowercase()}#$number"

private fun threadSubscriptionCacheKey(
    owner: String,
    repo: String,
    number: Int,
    isPullRequest: Boolean,
): String =
    if (isPullRequest) {
        prCacheKey("$owner/$repo", number)
    } else {
        "${owner.lowercase()}/${repo.lowercase()}#issue-$number"
    }

private fun prGraphQlVariables(
    owner: String,
    repo: String,
    number: Int,
): JsonObject =
    buildJsonObject {
        put("owner", owner)
        put("repo", repo)
        put("number", number)
    }

private fun splitRepoFullName(repoFullName: String): Pair<String, String>? {
    val parts = repoFullName.split("/")
    if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) return null
    return parts[0] to parts[1]
}

private fun decodeGitHubBase64(
    content: String?,
    encoding: String?,
): String {
    if (content.isNullOrBlank()) return ""
    if (encoding != null && !encoding.equals("base64", ignoreCase = true)) {
        return content
    }
    return runCatching {
        val bytes = Base64.getMimeDecoder().decode(content)
        String(bytes, StandardCharsets.UTF_8)
    }.getOrDefault("")
}

private val REPO_FILE_BLAME_QUERY =
    """
    query RepoFileBlame(
      ${'$'}owner: String!,
      ${'$'}repo: String!,
      ${'$'}expression: String!,
      ${'$'}path: String!
    ) {
      repository(owner: ${'$'}owner, name: ${'$'}repo) {
        object(expression: ${'$'}expression) {
          ... on Commit {
            blame(path: ${'$'}path) {
              ranges {
                startingLine
                endingLine
                age
                commit {
                  oid
                  abbreviatedOid
                  messageHeadline
                  committedDate
                  author {
                    name
                    avatarUrl
                    user {
                      login
                      avatarUrl
                    }
                  }
                  parents(first: 1) {
                    nodes {
                      oid
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
    """.trimIndent()
