package com.lithub.android.feature.repo
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.ComposerAutocompleteController
import com.lithub.android.core.data.ComposerAutocompleteUiState
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.ClipboardCopyRequest
import com.lithub.android.core.designsystem.component.ClipboardFeedbackHost
import com.lithub.android.core.designsystem.component.ClipboardFeedbackMessages
import com.lithub.android.core.designsystem.component.ComposerTriggerToken
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubCommentComposerBar
import com.lithub.android.core.designsystem.component.LitHubCommentEmptyCard
import com.lithub.android.core.designsystem.component.LitHubCommentSectionHeader
import com.lithub.android.core.designsystem.component.LitHubComposerScaffold
import com.lithub.android.core.designsystem.component.LitHubDetailExternalActions
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubFilterChip
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubIconButton
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubLoadableSectionState
import com.lithub.android.core.designsystem.component.LitHubMarkdown
import com.lithub.android.core.designsystem.component.LitHubMarkdownComposer
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubPaginationEffect
import com.lithub.android.core.designsystem.component.LitHubPaginationState
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubStatusPill
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.MarkdownDetailsState
import com.lithub.android.core.designsystem.component.MarkdownSection
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.copyTextWithFeedback
import com.lithub.android.core.designsystem.component.defaultLitHubTopAppBarWindowInsets
import com.lithub.android.core.designsystem.component.formatCompactCount
import com.lithub.android.core.designsystem.component.litHubMarkdownItems
import com.lithub.android.core.designsystem.component.litHubPaginationFooter
import com.lithub.android.core.designsystem.component.rememberFormattedRelativeTime
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.rememberLitHubUnsavedDraftGuard
import com.lithub.android.core.designsystem.component.rememberMarkdownAnchorNavigator
import com.lithub.android.core.designsystem.component.rememberMarkdownDetailsState
import com.lithub.android.core.designsystem.component.rememberParsedMarkdown
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.component.resolveLoadableSectionState
import com.lithub.android.core.designsystem.component.shareTextUrl
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.designsystem.theme.scrollToItemRespectingMotion
import com.lithub.android.core.model.ComposerSuggestion
import com.lithub.android.core.model.ComposerTriggerKind
import com.lithub.android.core.model.DiscussionCategory
import com.lithub.android.core.model.DiscussionComment
import com.lithub.android.core.model.DiscussionDetail
import com.lithub.android.core.model.DiscussionSummary
import com.lithub.android.core.model.GitHubEmoji
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.SimpleUser
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.lithub.android.core.designsystem.R as DesignSystemR

@Immutable
data class RepoDiscussionsUiState(
    val owner: String = "",
    val repo: String = "",
    val categories: ImmutableList<DiscussionCategory> = persistentListOf(),
    val selectedCategoryId: String? = null,
    val discussions: ImmutableList<DiscussionSummary> = persistentListOf(),
    val isLoadingList: Boolean = false,
    val isRefreshing: Boolean = false,
    val hasLoaded: Boolean = false,
    val listError: GitHubError? = null,
    val nextCursor: String? = null,
    val hasMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMoreError: GitHubError? = null,
    val hasLoadedAdditionalPage: Boolean = false,
    val activeDiscussionNumber: Int? = null,
    val activeDetail: DiscussionDetail? = null,
    val isLoadingDetail: Boolean = false,
    val detailError: GitHubError? = null,
    val replyingToComment: DiscussionComment? = null,
    val isSubmittingComment: Boolean = false,
    val markingCommentId: String? = null,
    val isCreatingDiscussion: Boolean = false,
    val actionBannerError: GitHubError? = null,
    val actionBannerIsScopeError: Boolean = false,
)

private const val SAVED_REPLIES_STOP_TIMEOUT_MS = 5_000L
private const val DISCUSSIONS_CACHE_TTL_MS = 2 * 60 * 1000L

private fun observeSavedRepliesState(
    repository: LitHubRepository,
    scope: CoroutineScope,
): StateFlow<List<SavedReply>> =
    repository
        .observeSavedReplies()
        .stateIn(
            scope = scope,
            started = SharingStarted.WhileSubscribed(SAVED_REPLIES_STOP_TIMEOUT_MS),
            initialValue = emptyList(),
        )

private fun canLoadMoreDiscussions(state: RepoDiscussionsUiState): Boolean {
    val hasTarget = state.owner.isNotBlank() && state.repo.isNotBlank() && state.hasMore
    val isBusy = state.isLoadingMore || state.isLoadingList || state.isRefreshing
    return hasTarget && !isBusy
}

private fun matchesDiscussionsContext(
    state: RepoDiscussionsUiState,
    owner: String,
    repo: String,
    categoryId: String?,
): Boolean = state.owner == owner && state.repo == repo && state.selectedCategoryId == categoryId

private fun collectDiscussionParticipants(detail: DiscussionDetail): List<SimpleUser> =
    buildList {
        if (detail.summary.authorLogin.isNotBlank()) {
            add(SimpleUser(login = detail.summary.authorLogin, avatarUrl = detail.summary.authorAvatarUrl))
        }
        detail.comments.forEach { comment ->
            if (comment.authorLogin.isNotBlank()) {
                add(SimpleUser(login = comment.authorLogin, avatarUrl = comment.authorAvatarUrl))
            }
            comment.replies.forEach { reply ->
                if (reply.authorLogin.isNotBlank()) {
                    add(SimpleUser(login = reply.authorLogin, avatarUrl = reply.authorAvatarUrl))
                }
            }
        }
    }

private data class DiscussionsCacheEntry(
    val items: ImmutableList<DiscussionSummary>,
    val nextCursor: String?,
    val hasMore: Boolean,
    val hasLoadedAdditionalPage: Boolean,
    val timestampMs: Long,
)

private fun mergeDiscussionPages(
    existing: ImmutableList<DiscussionSummary>,
    incoming: List<DiscussionSummary>,
): ImmutableList<DiscussionSummary> {
    val existingIds = existing.mapTo(HashSet()) { it.id }
    val appended = incoming.filterNot { it.id in existingIds }
    return (existing + appended).toImmutableList()
}

private fun applyAppendedDiscussionsPage(
    current: RepoDiscussionsUiState,
    page: com.lithub.android.core.model.CursorPagedResult<DiscussionSummary>,
    cache: MutableMap<String?, DiscussionsCacheEntry>,
    categoryId: String?,
): RepoDiscussionsUiState {
    val merged = mergeDiscussionPages(current.discussions, page.items)
    cache[categoryId] =
        DiscussionsCacheEntry(
            items = merged,
            nextCursor = page.endCursor,
            hasMore = page.hasNextPage,
            hasLoadedAdditionalPage = true,
            timestampMs = System.currentTimeMillis(),
        )
    return current.copy(
        discussions = merged,
        nextCursor = page.endCursor,
        hasMore = page.hasNextPage,
        isLoadingMore = false,
        loadMoreError = null,
        hasLoadedAdditionalPage = true,
    )
}

private fun applyInitialDiscussionsPage(
    current: RepoDiscussionsUiState,
    page: com.lithub.android.core.model.CursorPagedResult<DiscussionSummary>,
    cache: MutableMap<String?, DiscussionsCacheEntry>,
    categoryId: String?,
): RepoDiscussionsUiState {
    val immutableItems = page.items.distinctBy { it.id }.toImmutableList()
    cache[categoryId] =
        DiscussionsCacheEntry(
            items = immutableItems,
            nextCursor = page.endCursor,
            hasMore = page.hasNextPage,
            hasLoadedAdditionalPage = false,
            timestampMs = System.currentTimeMillis(),
        )
    return current.copy(
        discussions = immutableItems,
        nextCursor = page.endCursor,
        hasMore = page.hasNextPage,
        isLoadingMore = false,
        loadMoreError = null,
        hasLoadedAdditionalPage = false,
    )
}

private fun replaceDiscussionSummary(
    discussions: ImmutableList<DiscussionSummary>,
    summary: DiscussionSummary,
): ImmutableList<DiscussionSummary> =
    discussions.map { if (it.number == summary.number) summary else it }.toImmutableList()

internal fun resolveDiscussionCategoryBySlugOrName(
    categories: List<DiscussionCategory>,
    slugOrName: String?,
): DiscussionCategory? {
    val target = slugOrName?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return categories.firstOrNull { it.slug.isNotBlank() && it.slug.equals(target, ignoreCase = true) }
        ?: categories.firstOrNull { it.name.equals(target, ignoreCase = true) }
}

private data class DiscussionsInitialLoadRequest(
    val owner: String,
    val repo: String,
    val categoryId: String?,
    val initialCategorySlug: String?,
)

private data class DiscussionsInitialLoadResult(
    val categories: ImmutableList<DiscussionCategory>,
    val effectiveCategoryId: String?,
    val discussionsResult: Result<com.lithub.android.core.model.CursorPagedResult<DiscussionSummary>>,
)

private fun applyDiscussionCategoriesAndPageResult(
    current: RepoDiscussionsUiState,
    request: DiscussionsInitialLoadRequest,
    loadResult: DiscussionsInitialLoadResult,
    cache: MutableMap<String?, DiscussionsCacheEntry>,
): RepoDiscussionsUiState =
    loadResult.discussionsResult.fold(
        onSuccess = { page ->
            val immutableItems = page.items.distinctBy { it.id }.toImmutableList()
            cache[loadResult.effectiveCategoryId] =
                DiscussionsCacheEntry(
                    items = immutableItems,
                    nextCursor = page.endCursor,
                    hasMore = page.hasNextPage,
                    hasLoadedAdditionalPage = false,
                    timestampMs = System.currentTimeMillis(),
                )
            if (!matchesDiscussionsContext(current, request.owner, request.repo, loadResult.effectiveCategoryId)) {
                current
            } else {
                current.copy(
                    categories = loadResult.categories,
                    discussions = immutableItems,
                    nextCursor = page.endCursor,
                    hasMore = page.hasNextPage,
                    isLoadingMore = false,
                    loadMoreError = null,
                    hasLoadedAdditionalPage = false,
                    isLoadingList = false,
                    isRefreshing = false,
                    hasLoaded = true,
                    listError = null,
                )
            }
        },
        onFailure = { error ->
            if (current.owner != request.owner || current.repo != request.repo) {
                current
            } else {
                current.copy(
                    categories = loadResult.categories,
                    isLoadingList = false,
                    isRefreshing = false,
                    isLoadingMore = false,
                    hasLoaded = true,
                    listError = formatDiscussionError(error).first,
                )
            }
        },
    )

private suspend fun fetchCategoriesAndInitialDiscussions(
    repository: LitHubRepository,
    request: DiscussionsInitialLoadRequest,
    fallbackCategories: () -> ImmutableList<DiscussionCategory>,
    onResolvedInitialCategory: (ImmutableList<DiscussionCategory>, String?) -> Unit,
): DiscussionsInitialLoadResult =
    if (request.initialCategorySlug != null && request.categoryId == null) {
        val resolvedCategories =
            repository
                .getRepoDiscussionCategories(request.owner, request.repo)
                .getOrElse { fallbackCategories() }
                .toImmutableList()
        val effectiveCategoryId =
            resolveDiscussionCategoryBySlugOrName(resolvedCategories, request.initialCategorySlug)?.id
        onResolvedInitialCategory(resolvedCategories, effectiveCategoryId)
        val discussionsResult =
            repository.getRepoDiscussions(
                owner = request.owner,
                repo = request.repo,
                categoryId = effectiveCategoryId,
            )
        DiscussionsInitialLoadResult(resolvedCategories, effectiveCategoryId, discussionsResult)
    } else {
        coroutineScope {
            val categoriesDeferred = async { repository.getRepoDiscussionCategories(request.owner, request.repo) }
            val discussionsDeferred =
                async {
                    repository.getRepoDiscussions(
                        owner = request.owner,
                        repo = request.repo,
                        categoryId = request.categoryId,
                    )
                }
            val resolvedCategories =
                categoriesDeferred
                    .await()
                    .getOrElse { fallbackCategories() }
                    .toImmutableList()
            DiscussionsInitialLoadResult(resolvedCategories, request.categoryId, discussionsDeferred.await())
        }
    }

@HiltViewModel
class RepoDiscussionsViewModel : ViewModel {
    private val repository: LitHubRepository
    private val autocompleteController: ComposerAutocompleteController
    val savedReplies: StateFlow<List<SavedReply>>
    val composerAutocomplete: StateFlow<ComposerAutocompleteUiState>

    @Inject
    constructor(repository: LitHubRepository) : super() {
        this.repository = repository
        this.autocompleteController = ComposerAutocompleteController(repository = repository, scope = viewModelScope)
        this.savedReplies = observeSavedRepliesState(repository, viewModelScope)
        this.composerAutocomplete = autocompleteController.state
    }

    internal constructor(
        repository: LitHubRepository,
        viewModelScope: CoroutineScope,
    ) : super(viewModelScope) {
        this.repository = repository
        this.autocompleteController = ComposerAutocompleteController(repository = repository, scope = viewModelScope)
        this.savedReplies = observeSavedRepliesState(repository, viewModelScope)
        this.composerAutocomplete = autocompleteController.state
    }

    private val _uiState = MutableStateFlow(RepoDiscussionsUiState())
    val uiState: StateFlow<RepoDiscussionsUiState> = _uiState.asStateFlow()

    private var listJob: Job? = null
    private var loadMoreJob: Job? = null
    private var detailJob: Job? = null
    private val discussionsByCategoryCache = mutableMapOf<String?, DiscussionsCacheEntry>()

    fun onComposerTriggerChanged(
        kind: ComposerTriggerKind?,
        query: String,
    ) {
        autocompleteController.onTriggerChanged(kind, query)
    }

    private fun seedParticipantsFromDiscussion(detail: DiscussionDetail) {
        autocompleteController.seedParticipants(collectDiscussionParticipants(detail))
    }

    fun bind(
        owner: String,
        repo: String,
        initialDiscussionNumber: Int? = null,
        initialCategorySlug: String? = null,
    ) {
        autocompleteController.bindRepo(owner, repo)
        val current = _uiState.value
        val validInitialNumber = initialDiscussionNumber?.takeIf { it > 0 }
        val normalizedSlug = initialCategorySlug?.trim()?.takeIf { it.isNotEmpty() }
        if (current.owner == owner && current.repo == repo && (current.isLoadingList || current.hasLoaded)) {
            if (normalizedSlug != null) {
                val matched = resolveDiscussionCategoryBySlugOrName(current.categories, normalizedSlug)
                if (matched != null && current.selectedCategoryId != matched.id) {
                    selectCategory(matched.id)
                }
            }
            if (validInitialNumber != null && current.activeDiscussionNumber != validInitialNumber) {
                openDiscussion(validInitialNumber)
            }
            return
        }
        listJob?.cancel()
        loadMoreJob?.cancel()
        detailJob?.cancel()
        discussionsByCategoryCache.clear()
        _uiState.value =
            RepoDiscussionsUiState(
                owner = owner,
                repo = repo,
                isLoadingList = true,
            )
        loadCategoriesAndDiscussions(
            owner = owner,
            repo = repo,
            categoryId = null,
            initialCategorySlug = normalizedSlug,
        )
        if (validInitialNumber != null) {
            openDiscussion(validInitialNumber)
        }
    }

    fun refreshList(isRefresh: Boolean = false) {
        val state = _uiState.value
        if (state.owner.isBlank() || state.repo.isBlank()) return
        discussionsByCategoryCache.remove(state.selectedCategoryId)
        loadCategoriesAndDiscussions(
            owner = state.owner,
            repo = state.repo,
            categoryId = state.selectedCategoryId,
            isRefresh = isRefresh,
        )
    }

    fun selectCategory(categoryId: String?) {
        val state = _uiState.value
        if (state.selectedCategoryId == categoryId && state.listError == null) return
        listJob?.cancel()
        loadMoreJob?.cancel()
        val cached = discussionsByCategoryCache[categoryId]
        if (cached != null) {
            val isFresh = (System.currentTimeMillis() - cached.timestampMs) < DISCUSSIONS_CACHE_TTL_MS
            _uiState.update {
                it.copy(
                    selectedCategoryId = categoryId,
                    discussions = cached.items,
                    nextCursor = cached.nextCursor,
                    hasMore = cached.hasMore,
                    isLoadingMore = false,
                    loadMoreError = null,
                    hasLoadedAdditionalPage = cached.hasLoadedAdditionalPage,
                    isLoadingList = false,
                    hasLoaded = true,
                    listError = null,
                    actionBannerError = null,
                )
            }
            if (!isFresh) {
                fetchCategoryDiscussions(
                    owner = state.owner,
                    repo = state.repo,
                    categoryId = categoryId,
                    keepExistingItems = true,
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                selectedCategoryId = categoryId,
                discussions = persistentListOf(),
                nextCursor = null,
                hasMore = false,
                isLoadingMore = false,
                loadMoreError = null,
                hasLoadedAdditionalPage = false,
                isLoadingList = true,
                listError = null,
                actionBannerError = null,
            )
        }
        fetchCategoryDiscussions(
            owner = state.owner,
            repo = state.repo,
            categoryId = categoryId,
            keepExistingItems = false,
        )
    }

    fun loadMoreDiscussions() {
        val state = _uiState.value
        val cursor = state.nextCursor?.takeIf { it.isNotBlank() } ?: return
        if (!canLoadMoreDiscussions(state)) return
        val owner = state.owner
        val repo = state.repo
        val categoryId = state.selectedCategoryId
        _uiState.update { it.copy(isLoadingMore = true, loadMoreError = null) }
        loadMoreJob?.cancel()
        loadMoreJob =
            viewModelScope.launch {
                repository
                    .getRepoDiscussions(
                        owner = owner,
                        repo = repo,
                        categoryId = categoryId,
                        after = cursor,
                    ).fold(
                        onSuccess = { page ->
                            _uiState.update { current ->
                                if (!matchesDiscussionsContext(current, owner, repo, categoryId)) {
                                    return@update current
                                }
                                applyAppendedDiscussionsPage(current, page, discussionsByCategoryCache, categoryId)
                            }
                        },
                        onFailure = { error ->
                            _uiState.update { current ->
                                if (!matchesDiscussionsContext(current, owner, repo, categoryId)) {
                                    return@update current
                                }
                                current.copy(
                                    isLoadingMore = false,
                                    loadMoreError = formatDiscussionError(error).first,
                                )
                            }
                        },
                    )
            }
    }

    private fun fetchCategoryDiscussions(
        owner: String,
        repo: String,
        categoryId: String?,
        keepExistingItems: Boolean,
    ) {
        loadMoreJob?.cancel()
        listJob =
            viewModelScope.launch {
                repository
                    .getRepoDiscussions(
                        owner = owner,
                        repo = repo,
                        categoryId = categoryId,
                    ).fold(
                        onSuccess = { page ->
                            val immutableItems = page.items.distinctBy { it.id }.toImmutableList()
                            discussionsByCategoryCache[categoryId] =
                                DiscussionsCacheEntry(
                                    items = immutableItems,
                                    nextCursor = page.endCursor,
                                    hasMore = page.hasNextPage,
                                    hasLoadedAdditionalPage = false,
                                    timestampMs = System.currentTimeMillis(),
                                )
                            _uiState.update {
                                if (!matchesDiscussionsContext(it, owner, repo, categoryId)) {
                                    return@update it
                                }
                                it.copy(
                                    discussions = immutableItems,
                                    nextCursor = page.endCursor,
                                    hasMore = page.hasNextPage,
                                    isLoadingMore = false,
                                    loadMoreError = null,
                                    hasLoadedAdditionalPage = false,
                                    isLoadingList = false,
                                    hasLoaded = true,
                                    listError = null,
                                )
                            }
                        },
                        onFailure = { error ->
                            _uiState.update {
                                if (!matchesDiscussionsContext(it, owner, repo, categoryId)) {
                                    return@update it
                                }
                                it.copy(
                                    isLoadingList = false,
                                    isLoadingMore = false,
                                    listError =
                                        if (keepExistingItems) {
                                            it.listError
                                        } else {
                                            formatDiscussionError(error).first
                                        },
                                )
                            }
                        },
                    )
            }
    }

    fun openDiscussion(number: Int) {
        val state = _uiState.value
        if (state.owner.isBlank() || state.repo.isBlank()) return
        _uiState.update {
            it.copy(
                activeDiscussionNumber = number,
                activeDetail = if (it.activeDetail?.summary?.number == number) it.activeDetail else null,
                isLoadingDetail = true,
                detailError = null,
                replyingToComment = null,
                actionBannerError = null,
                actionBannerIsScopeError = false,
            )
        }
        loadDiscussionDetail(state.owner, state.repo, number)
    }

    fun refreshDetail(isRefresh: Boolean = false) {
        val state = _uiState.value
        val number = state.activeDiscussionNumber ?: return
        _uiState.update {
            it.copy(
                isLoadingDetail = !isRefresh,
                isRefreshing = isRefresh,
                detailError = if (isRefresh) it.detailError else null,
                actionBannerError = null,
            )
        }
        loadDiscussionDetail(state.owner, state.repo, number, isRefresh = isRefresh)
    }

    fun pullToRefresh() {
        if (_uiState.value.activeDiscussionNumber != null) {
            refreshDetail(isRefresh = true)
        } else {
            refreshList(isRefresh = true)
        }
    }

    fun closeDetail() {
        detailJob?.cancel()
        _uiState.update {
            it.copy(
                activeDiscussionNumber = null,
                activeDetail = null,
                isLoadingDetail = false,
                detailError = null,
                replyingToComment = null,
                actionBannerError = null,
                actionBannerIsScopeError = false,
            )
        }
    }

    fun setReplyingTo(comment: DiscussionComment?) {
        _uiState.update { it.copy(replyingToComment = comment) }
    }

    fun dismissActionBanner() {
        _uiState.update {
            it.copy(
                actionBannerError = null,
                actionBannerIsScopeError = false,
            )
        }
    }

    fun createDiscussion(
        categoryId: String,
        title: String,
        body: String,
        onSuccess: () -> Unit,
    ) {
        val state = _uiState.value
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        if (state.isCreatingDiscussion || categoryId.isBlank() || cleanTitle.isBlank() || cleanBody.isBlank()) {
            return
        }
        _uiState.update {
            it.copy(
                isCreatingDiscussion = true,
                actionBannerError = null,
                actionBannerIsScopeError = false,
            )
        }
        viewModelScope.launch {
            repository
                .createDiscussion(
                    owner = state.owner,
                    repo = state.repo,
                    categoryId = categoryId,
                    title = cleanTitle,
                    body = cleanBody,
                ).fold(
                    onSuccess = { created ->
                        discussionsByCategoryCache.remove(null)
                        discussionsByCategoryCache.remove(categoryId)
                        _uiState.update { current ->
                            current.copy(
                                isCreatingDiscussion = false,
                                discussions =
                                    (listOf(created) + current.discussions.filterNot { it.id == created.id })
                                        .toImmutableList(),
                            )
                        }
                        onSuccess()
                        openDiscussion(created.number)
                    },
                    onFailure = { error ->
                        val (message, isScope) = formatDiscussionError(error)
                        _uiState.update {
                            it.copy(
                                isCreatingDiscussion = false,
                                actionBannerError = message,
                                actionBannerIsScopeError = isScope,
                            )
                        }
                    },
                )
        }
    }

    fun submitComment(
        body: String,
        onSuccess: () -> Unit,
    ) {
        val state = _uiState.value
        val detail = state.activeDetail ?: return
        val cleanBody = body.trim()
        if (state.isSubmittingComment || cleanBody.isBlank()) return

        val replyTarget = state.replyingToComment
        _uiState.update {
            it.copy(
                isSubmittingComment = true,
                actionBannerError = null,
                actionBannerIsScopeError = false,
            )
        }
        viewModelScope.launch {
            repository
                .addDiscussionComment(
                    discussionId = detail.summary.id,
                    body = cleanBody,
                    replyToId = replyTarget?.id,
                ).fold(
                    onSuccess = {
                        _uiState.update {
                            it.copy(
                                isSubmittingComment = false,
                                replyingToComment = null,
                            )
                        }
                        onSuccess()
                        loadDiscussionDetail(state.owner, state.repo, detail.summary.number)
                    },
                    onFailure = { error ->
                        val (message, isScope) = formatDiscussionError(error)
                        _uiState.update {
                            it.copy(
                                isSubmittingComment = false,
                                actionBannerError = message,
                                actionBannerIsScopeError = isScope,
                            )
                        }
                    },
                )
        }
    }

    fun toggleMarkAsAnswer(comment: DiscussionComment) {
        val state = _uiState.value
        val detail = state.activeDetail ?: return
        if (state.markingCommentId != null) return

        val targetIsAnswer = !comment.isAnswer
        _uiState.update {
            it.copy(
                markingCommentId = comment.id,
                actionBannerError = null,
                actionBannerIsScopeError = false,
            )
        }
        viewModelScope.launch {
            repository
                .markDiscussionCommentAsAnswer(
                    commentId = comment.id,
                    isAnswer = targetIsAnswer,
                ).fold(
                    onSuccess = {
                        _uiState.update { it.copy(markingCommentId = null) }
                        loadDiscussionDetail(state.owner, state.repo, detail.summary.number)
                        loadDiscussionsOnly(state.owner, state.repo, state.selectedCategoryId)
                    },
                    onFailure = { error ->
                        val (message, isScope) =
                            formatDiscussionError(error)
                        _uiState.update {
                            it.copy(
                                markingCommentId = null,
                                actionBannerError = message,
                                actionBannerIsScopeError = isScope,
                            )
                        }
                    },
                )
        }
    }

    private fun loadCategoriesAndDiscussions(
        owner: String,
        repo: String,
        categoryId: String?,
        isRefresh: Boolean = false,
        initialCategorySlug: String? = null,
    ) {
        listJob?.cancel()
        loadMoreJob?.cancel()
        _uiState.update {
            it.copy(
                isLoadingList = !isRefresh,
                isRefreshing = isRefresh,
                isLoadingMore = false,
                loadMoreError = null,
                listError = null,
            )
        }
        val request =
            DiscussionsInitialLoadRequest(
                owner = owner,
                repo = repo,
                categoryId = categoryId,
                initialCategorySlug = initialCategorySlug,
            )
        listJob =
            viewModelScope.launch {
                val loadResult =
                    fetchCategoriesAndInitialDiscussions(
                        repository = repository,
                        request = request,
                        fallbackCategories = { _uiState.value.categories },
                        onResolvedInitialCategory = { categories, resolvedCategoryId ->
                            _uiState.update {
                                if (it.owner != owner || it.repo != repo) return@update it
                                it.copy(categories = categories, selectedCategoryId = resolvedCategoryId)
                            }
                        },
                    )
                _uiState.update {
                    applyDiscussionCategoriesAndPageResult(
                        current = it,
                        request = request,
                        loadResult = loadResult,
                        cache = discussionsByCategoryCache,
                    )
                }
            }
    }

    private fun loadDiscussionsOnly(
        owner: String,
        repo: String,
        categoryId: String?,
    ) {
        loadMoreJob?.cancel()
        viewModelScope.launch {
            repository
                .getRepoDiscussions(
                    owner = owner,
                    repo = repo,
                    categoryId = categoryId,
                ).onSuccess { page ->
                    _uiState.update {
                        if (!matchesDiscussionsContext(it, owner, repo, categoryId)) return@update it
                        applyInitialDiscussionsPage(it, page, discussionsByCategoryCache, categoryId)
                    }
                }
        }
    }

    private fun loadDiscussionDetail(
        owner: String,
        repo: String,
        number: Int,
        isRefresh: Boolean = false,
    ) {
        detailJob?.cancel()
        detailJob =
            viewModelScope.launch {
                repository.getDiscussionDetail(owner, repo, number).fold(
                    onSuccess = { detail ->
                        seedParticipantsFromDiscussion(detail)
                        _uiState.update { current ->
                            if (current.owner != owner || current.repo != repo) return@update current
                            current.copy(
                                activeDetail = detail,
                                isLoadingDetail = false,
                                isRefreshing = false,
                                detailError = null,
                                discussions = replaceDiscussionSummary(current.discussions, detail.summary),
                            )
                        }
                    },
                    onFailure = { error ->
                        _uiState.update {
                            it.copy(
                                isLoadingDetail = false,
                                isRefreshing = false,
                                detailError =
                                    if (isRefresh && it.activeDetail != null) {
                                        it.detailError
                                    } else {
                                        formatDiscussionError(error).first
                                    },
                            )
                        }
                    },
                )
            }
    }
}

private fun formatDiscussionError(error: Throwable): Pair<GitHubError, Boolean> {
    val raw = error.message.orEmpty()
    val lower = raw.lowercase()
    val isScopeOrForbidden =
        lower.contains("403") ||
            lower.contains("forbidden") ||
            lower.contains("write:discussion") ||
            lower.contains("resource not accessible") ||
            lower.contains("insufficient") ||
            lower.contains("permission") ||
            lower.contains("scope") ||
            lower.contains("unauthorized")
    return if (isScopeOrForbidden) {
        GitHubError.Forbidden to true
    } else {
        GitHubErrorFormatter.classify(error) to false
    }
}

@Composable
fun RepoDiscussionsSheet(
    owner: String,
    repo: String,
    onUserClick: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onOpenUrl: ((String) -> Unit)? = null,
    onOpenSavedReplies: (() -> Unit)? = null,
    onNestedLayerOpenChanged: (Boolean) -> Unit = {},
    initialDiscussionNumber: Int? = null,
    initialCategorySlug: String? = null,
    openComposer: Boolean = false,
    initialTitle: String? = null,
    initialBody: String? = null,
    targetCommentId: Long? = null,
    exitOnInitialDiscussionBack: Boolean = false,
    viewModel: RepoDiscussionsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val savedReplies by viewModel.savedReplies.collectAsStateWithLifecycle()
    val composerAutocomplete by viewModel.composerAutocomplete.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val externalUrlOpener = LocalExternalUrlOpener.current
    var showCreateDialog by
        rememberSaveable(owner, repo, openComposer, initialCategorySlug, initialTitle, initialBody) {
            mutableStateOf(openComposer)
        }
    var useInitialComposerPrefill by
        rememberSaveable(owner, repo, openComposer, initialCategorySlug, initialTitle, initialBody) {
            mutableStateOf(openComposer)
        }
    val latestOnNestedLayerOpenChanged by rememberUpdatedState(onNestedLayerOpenChanged)
    val hasNestedLayer = uiState.activeDiscussionNumber != null || showCreateDialog

    LaunchedEffect(owner, repo, initialDiscussionNumber, initialCategorySlug) {
        viewModel.bind(owner, repo, initialDiscussionNumber, initialCategorySlug)
    }

    LaunchedEffect(hasNestedLayer) {
        latestOnNestedLayerOpenChanged(hasNestedLayer)
    }

    DisposableEffect(Unit) {
        onDispose {
            latestOnNestedLayerOpenChanged(false)
        }
    }

    val isAtDirectDetailExit =
        exitOnInitialDiscussionBack &&
            initialDiscussionNumber != null &&
            uiState.activeDiscussionNumber == initialDiscussionNumber

    var hasUnsavedCommentDraft by remember(uiState.activeDiscussionNumber) { mutableStateOf(false) }
    val commentDraftGuard =
        rememberLitHubUnsavedDraftGuard(
            hasUnsavedChanges = uiState.activeDiscussionNumber != null && hasUnsavedCommentDraft,
            isSubmitting = uiState.activeDiscussionNumber != null && uiState.isSubmittingComment,
            onConfirmExit = {
                hasUnsavedCommentDraft = false
                if (uiState.activeDiscussionNumber != null && !isAtDirectDetailExit) {
                    viewModel.closeDetail()
                } else {
                    onDismiss()
                }
            },
            interceptSystemBack =
                uiState.activeDiscussionNumber != null &&
                    !showCreateDialog &&
                    isAtDirectDetailExit,
        )

    val onBack: () -> Unit = {
        if (uiState.activeDiscussionNumber != null) {
            commentDraftGuard.requestExit()
        } else {
            onDismiss()
        }
    }

    val context = LocalContext.current
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    val haptics = rememberLitHubHaptics()
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboardFeedbackHost =
        remember(coroutineScope, snackbarHostState, haptics) {
            ClipboardFeedbackHost(coroutineScope, snackbarHostState, haptics)
        }
    val copyFailedMessage = stringResource(DesignSystemR.string.designsystem_clipboard_copy_failed)
    val copiedValueFormat = stringResource(DesignSystemR.string.designsystem_clipboard_copied_value)
    val copyDiscussionUrlLabel = stringResource(R.string.repo_discussions_copy_url_label)
    val openExternalUrl: (String) -> Unit = { url ->
        externalUrlOpener?.invoke(url)
            ?: onOpenUrl?.invoke(url)
            ?: runCatching { uriHandler.openUri(url) }.getOrElse {}
    }
    val activeCategorySlug =
        resolveDiscussionsListCategorySlug(
            uiState = uiState,
            initialCategorySlug = initialCategorySlug,
        )
    val listExternalUrl =
        if (owner.isNotBlank() && repo.isNotBlank()) {
            GitHubUrlBuilder.discussionsUrl(
                owner = owner,
                repo = repo,
                categorySlug = activeCategorySlug,
                webBaseUrl = webBaseUrl,
            )
        } else {
            ""
        }

    val zenMode = LitHubTheme.zenMode
    val scrollChromeState = rememberZenScrollChromeState(enabled = zenMode.isImmersiveReadingActive)
    val discussionsListState = rememberLazyListState()
    val detailListState = key(uiState.activeDiscussionNumber) { rememberLazyListState() }
    val activeListState =
        if (uiState.activeDiscussionNumber == null) {
            if (uiState.discussions.isNotEmpty()) discussionsListState else null
        } else {
            if (uiState.activeDetail != null) detailListState else null
        }
    if (activeListState != null) {
        SyncZenChromeAtTop(listState = activeListState, chromeState = scrollChromeState)
    } else {
        LaunchedEffect(scrollChromeState) {
            scrollChromeState.canScroll = false
            scrollChromeState.show()
        }
    }
    LaunchedEffect(zenMode.isImmersiveReadingActive, uiState.activeDiscussionNumber) {
        scrollChromeState.show()
    }
    val hideTopChrome = zenMode.isImmersiveReadingActive && !scrollChromeState.isChromeVisible

    Box(modifier = Modifier.fillMaxSize()) {
        RepoSubpageScaffold(
            isRefreshing = uiState.isRefreshing,
            onRefresh = viewModel::pullToRefresh,
            modifier = Modifier.nestedScroll(scrollChromeState.nestedScrollConnection),
            contentModifier =
                Modifier
                    .navigationBarsPadding()
                    .imePadding()
                    .then(
                        if (hideTopChrome) {
                            Modifier.windowInsetsPadding(defaultLitHubTopAppBarWindowInsets())
                        } else {
                            Modifier
                        },
                    ),
            transientBackEnabled =
                uiState.activeDiscussionNumber != null &&
                    !isAtDirectDetailExit &&
                    !showCreateDialog,
            onTransientBack = commentDraftGuard::requestExit,
            topBar = {
                ZenAutoHideHeader(state = scrollChromeState) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        DiscussionsSheetHeader(
                            owner = owner,
                            repo = repo,
                            uiState = uiState,
                            initialCategorySlug = initialCategorySlug,
                            initialDiscussionNumber = initialDiscussionNumber,
                            targetCommentId = targetCommentId,
                            feedbackHost = clipboardFeedbackHost,
                            onBack = onBack,
                            onNewDiscussion = {
                                viewModel.dismissActionBanner()
                                useInitialComposerPrefill = false
                                showCreateDialog = true
                            },
                            onShareUrl = { url, title, subject ->
                                shareTextUrl(
                                    context = context,
                                    url = url,
                                    title = title,
                                    subject = subject,
                                )
                            },
                            onCopyUrl = { url ->
                                copyTextWithFeedback(
                                    context = context,
                                    request = ClipboardCopyRequest(label = copyDiscussionUrlLabel, text = url),
                                    messages =
                                        ClipboardFeedbackMessages(
                                            copied = String.format(copiedValueFormat, url),
                                            failed = copyFailedMessage,
                                        ),
                                    feedbackHost = clipboardFeedbackHost,
                                )
                            },
                            onOpenExternal = openExternalUrl,
                        )
                    }
                }
            },
        ) { _ ->
            Column(modifier = Modifier.fillMaxSize()) {
                val actionBannerError = uiState.actionBannerError
                if (actionBannerError != null && !showCreateDialog) {
                    LitHubInlineStatusPill(
                        message =
                            formatDiscussionBannerMessage(
                                error = actionBannerError,
                                isScopeError = uiState.actionBannerIsScopeError,
                            ),
                        onRetry = {
                            viewModel.dismissActionBanner()
                            if (uiState.activeDiscussionNumber == null) {
                                viewModel.refreshList()
                            } else {
                                viewModel.refreshDetail()
                            }
                        },
                        retryLabel = stringResource(R.string.repo_action_retry),
                    )
                }

                if (uiState.activeDiscussionNumber == null) {
                    DiscussionsListBody(
                        uiState = uiState,
                        onSelectCategory = viewModel::selectCategory,
                        onOpenDiscussion = viewModel::openDiscussion,
                        onUserClick = onUserClick,
                        onRetry = { viewModel.refreshList() },
                        onLoadMore = viewModel::loadMoreDiscussions,
                        onNewDiscussion = {
                            viewModel.dismissActionBanner()
                            useInitialComposerPrefill = false
                            showCreateDialog = true
                        },
                        onOpenInBrowser =
                            listExternalUrl.takeIf { it.isNotBlank() }?.let { url ->
                                { openExternalUrl(url) }
                            },
                        listState = discussionsListState,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .weight(1f),
                    )
                } else {
                    val onLinkClick =
                        remember(onOpenUrl, uriHandler) {
                            onOpenUrl ?: { url: String -> runCatching { uriHandler.openUri(url) }.getOrElse {} }
                        }
                    val onRetryDetail =
                        remember(viewModel) {
                            { viewModel.refreshDetail() }
                        }
                    val onDetailComposerTriggerChanged =
                        remember(viewModel) {
                            { trigger: ComposerTriggerToken? ->
                                viewModel.onComposerTriggerChanged(trigger?.kind, trigger?.query.orEmpty())
                            }
                        }
                    val activeDetailCommentId =
                        targetCommentId.takeIf { uiState.activeDiscussionNumber == initialDiscussionNumber }
                    val detailExternalUrl =
                        if (owner.isNotBlank() && repo.isNotBlank() && (uiState.activeDiscussionNumber ?: 0) > 0) {
                            GitHubUrlBuilder.discussionsUrl(
                                owner = owner,
                                repo = repo,
                                discussionNumber = uiState.activeDiscussionNumber,
                                commentId = activeDetailCommentId,
                                webBaseUrl = webBaseUrl,
                            )
                        } else {
                            ""
                        }
                    DiscussionDetailBody(
                        owner = owner,
                        repo = repo,
                        uiState = uiState,
                        onRetry = onRetryDetail,
                        onReplyTo = viewModel::setReplyingTo,
                        onToggleMarkAsAnswer = viewModel::toggleMarkAsAnswer,
                        onSubmitComment = viewModel::submitComment,
                        onUserClick = onUserClick,
                        onLinkClick = onLinkClick,
                        onOpenInBrowser =
                            detailExternalUrl.takeIf { it.isNotBlank() }?.let { url ->
                                { openExternalUrl(url) }
                            },
                        targetCommentId = activeDetailCommentId,
                        onHasUnsavedDraftChange = { hasUnsavedCommentDraft = it },
                        savedReplies = savedReplies,
                        onOpenSavedRepliesSettings = onOpenSavedReplies,
                        composerSuggestions = composerAutocomplete.suggestions,
                        isLoadingComposerSuggestions = composerAutocomplete.isLoading,
                        onComposerTriggerChanged = onDetailComposerTriggerChanged,
                        listState = detailListState,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .weight(1f),
                    )
                }
            }
        }

        LitHubSnackbarHost(
            hostState = snackbarHostState,
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding(),
        )

        if (showCreateDialog) {
            val onCreateLinkClick =
                remember(onOpenUrl, uriHandler) {
                    onOpenUrl ?: { url: String -> runCatching { uriHandler.openUri(url) }.getOrElse {} }
                }
            CreateDiscussionComposerContent(
                repoFullName = "$owner/$repo",
                categories = uiState.categories,
                initialCategoryId = uiState.selectedCategoryId,
                initialCategorySlug = if (useInitialComposerPrefill) initialCategorySlug else null,
                initialTitle = if (useInitialComposerPrefill) initialTitle else null,
                initialBody = if (useInitialComposerPrefill) initialBody else null,
                isSubmitting = uiState.isCreatingDiscussion,
                errorMessage = uiState.actionBannerError,
                isScopeError = uiState.actionBannerIsScopeError,
                onDismiss = {
                    if (!uiState.isCreatingDiscussion) {
                        viewModel.dismissActionBanner()
                        showCreateDialog = false
                        useInitialComposerPrefill = false
                    }
                },
                onCreate = { categoryId, title, body ->
                    viewModel.createDiscussion(
                        categoryId = categoryId,
                        title = title,
                        body = body,
                        onSuccess = {
                            showCreateDialog = false
                            useInitialComposerPrefill = false
                        },
                    )
                },
                savedReplies = savedReplies,
                onOpenSavedRepliesSettings = onOpenSavedReplies,
                composerSuggestions = composerAutocomplete.suggestions,
                isLoadingComposerSuggestions = composerAutocomplete.isLoading,
                onComposerTriggerChanged = { trigger ->
                    viewModel.onComposerTriggerChanged(trigger?.kind, trigger?.query.orEmpty())
                },
                onLinkClick = onCreateLinkClick,
                onUserClick = onUserClick,
            )
        }
    }
}

internal fun resolveDiscussionsListCategorySlug(
    uiState: RepoDiscussionsUiState,
    initialCategorySlug: String?,
): String? {
    val selectedId = uiState.selectedCategoryId
    return when {
        selectedId != null ->
            uiState.categories
                .firstOrNull { it.id == selectedId }
                ?.slug
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: initialCategorySlug?.trim()?.takeIf { it.isNotEmpty() }
        uiState.categories.isEmpty() ->
            initialCategorySlug?.trim()?.takeIf { it.isNotEmpty() }
        else -> null
    }
}

@Composable
@Suppress("LongParameterList", "LongMethod")
internal fun DiscussionsSheetHeader(
    owner: String,
    repo: String,
    uiState: RepoDiscussionsUiState,
    onBack: () -> Unit,
    onNewDiscussion: () -> Unit,
    onShareUrl: (url: String, title: String, subject: String) -> Unit,
    onCopyUrl: (String) -> Unit,
    onOpenExternal: (String) -> Unit,
    initialCategorySlug: String? = null,
    initialDiscussionNumber: Int? = null,
    targetCommentId: Long? = null,
    feedbackHost: ClipboardFeedbackHost? = null,
) {
    val activeNumber = uiState.activeDiscussionNumber
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    val coroutineScope = rememberCoroutineScope()
    val fallbackSnackbarHostState = remember { SnackbarHostState() }
    val resolvedFeedbackHost =
        feedbackHost
            ?: remember(coroutineScope, fallbackSnackbarHostState) {
                ClipboardFeedbackHost(coroutineScope, fallbackSnackbarHostState, haptics = null)
            }
    val copyDiscussionUrlLabel = stringResource(R.string.repo_discussions_copy_url_label)
    LitHubTopAppBar(
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = LitHubIcons.ArrowBack,
                    contentDescription =
                        if (activeNumber != null) {
                            stringResource(R.string.repo_discussions_back_to_list_cd)
                        } else {
                            stringResource(R.string.repo_back_cd)
                        },
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text =
                        if (activeNumber != null) {
                            stringResource(R.string.repo_discussions_detail_title, activeNumber)
                        } else {
                            stringResource(R.string.repo_discussions_title)
                        },
                    style =
                        MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text =
                        if (activeNumber != null) {
                            uiState.activeDetail
                                ?.summary
                                ?.categoryName
                                ?.takeIf { it.isNotBlank() }
                                ?: "$owner/$repo"
                        } else {
                            "$owner/$repo"
                        },
                    style = LitHubMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        actions = {
            if (activeNumber == null) {
                TextButton(
                    onClick = onNewDiscussion,
                    enabled = !uiState.isCreatingDiscussion,
                ) {
                    Icon(
                        imageVector = LitHubIcons.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.repo_action_new),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                val activeCategorySlug =
                    resolveDiscussionsListCategorySlug(
                        uiState = uiState,
                        initialCategorySlug = initialCategorySlug,
                    )
                val listExternalUrl =
                    if (owner.isNotBlank() && repo.isNotBlank()) {
                        GitHubUrlBuilder.discussionsUrl(
                            owner = owner,
                            repo = repo,
                            categorySlug = activeCategorySlug,
                            webBaseUrl = webBaseUrl,
                        )
                    } else {
                        ""
                    }
                val listSubject =
                    if (activeCategorySlug != null) {
                        "$owner/$repo · $activeCategorySlug"
                    } else {
                        "$owner/$repo"
                    }
                val listShareTitle =
                    stringResource(
                        DesignSystemR.string.designsystem_share_chooser_title,
                        listSubject,
                    )
                LitHubDetailExternalActions(
                    url = listExternalUrl,
                    copyLabel = copyDiscussionUrlLabel,
                    shareSubject = listSubject,
                    shareTitle = listShareTitle,
                    feedbackHost = resolvedFeedbackHost,
                    onOpenInBrowser = onOpenExternal,
                    showShareButton = false,
                    onShare = { url -> onShareUrl(url, listShareTitle, listSubject) },
                    onCopyUrl = onCopyUrl,
                )
            } else {
                val activeCommentId = targetCommentId.takeIf { activeNumber == initialDiscussionNumber }
                val externalUrl =
                    uiState.activeDetail?.htmlUrl?.takeIf { it.isNotBlank() }
                        ?: GitHubUrlBuilder.discussionsUrl(
                            owner = owner,
                            repo = repo,
                            discussionNumber = activeNumber,
                            commentId = activeCommentId,
                            webBaseUrl = webBaseUrl,
                        )
                val discussionSubject = "$owner/$repo#$activeNumber"
                val shareTitle =
                    stringResource(
                        DesignSystemR.string.designsystem_share_chooser_title,
                        discussionSubject,
                    )
                var overflowExpanded by remember(activeNumber) { mutableStateOf(false) }
                IconButton(
                    onClick = { onShareUrl(externalUrl, shareTitle, discussionSubject) },
                ) {
                    Icon(
                        imageVector = LitHubIcons.Share,
                        contentDescription = stringResource(DesignSystemR.string.designsystem_action_share),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Box {
                    IconButton(onClick = { overflowExpanded = true }) {
                        Icon(
                            imageVector = LitHubIcons.MoreVert,
                            contentDescription = stringResource(DesignSystemR.string.designsystem_action_more_options),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    LitHubDropdownMenu(
                        expanded = overflowExpanded,
                        onDismissRequest = { overflowExpanded = false },
                        offset = DpOffset((-12).dp, 4.dp),
                    ) {
                        LitHubDropdownMenuItem(
                            text = stringResource(DesignSystemR.string.designsystem_action_copy_url),
                            leadingIcon = LitHubIcons.ContentCopy,
                            onClick = {
                                overflowExpanded = false
                                onCopyUrl(externalUrl)
                            },
                        )
                        LitHubDropdownMenuItem(
                            text = stringResource(DesignSystemR.string.designsystem_action_open_in_browser),
                            leadingIcon = LitHubIcons.OpenInNew,
                            onClick = {
                                overflowExpanded = false
                                onOpenExternal(externalUrl)
                            },
                        )
                    }
                }
            }
        },
    )
}

@Composable
@Suppress("LongParameterList")
internal fun DiscussionsListBody(
    uiState: RepoDiscussionsUiState,
    onSelectCategory: (String?) -> Unit,
    onOpenDiscussion: (Int) -> Unit,
    onUserClick: (String) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onNewDiscussion: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenInBrowser: (() -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
) {
    Column(modifier = modifier) {
        if (uiState.categories.isNotEmpty()) {
            DiscussionCategoryChipsRow(
                categories = uiState.categories,
                selectedCategoryId = uiState.selectedCategoryId,
                onSelectCategory = onSelectCategory,
            )
        }

        val listErrorText = uiState.listError?.asString()
        val listSectionState =
            resolveLoadableSectionState(
                isLoading = uiState.isLoadingList,
                isEmpty = uiState.discussions.isEmpty(),
                errorMessage = listErrorText,
            )

        if (listSectionState == LitHubLoadableSectionState.CONTENT_WITH_ERROR) {
            LitHubInlineStatusPill(
                message = listErrorText.orEmpty(),
                onRetry = onRetry,
                retryLabel = stringResource(R.string.repo_action_retry),
            )
        }

        when (listSectionState) {
            LitHubLoadableSectionState.LOADING ->
                LitHubListSkeleton(modifier = Modifier.fillMaxWidth().padding(top = 8.dp))

            LitHubLoadableSectionState.ERROR_EMPTY ->
                LitHubErrorState(
                    title = stringResource(R.string.repo_discussions_load_error_title),
                    error = uiState.listError ?: GitHubError.Unknown,
                    onRetry = onRetry,
                    secondaryActionLabel =
                        if (onOpenInBrowser != null) {
                            stringResource(DesignSystemR.string.designsystem_action_open_in_browser)
                        } else {
                            null
                        },
                    onSecondaryAction = onOpenInBrowser,
                )

            LitHubLoadableSectionState.EMPTY ->
                DiscussionsEmptyState(
                    selectedCategoryId = uiState.selectedCategoryId,
                    hasCategories = uiState.categories.isNotEmpty(),
                    onSelectCategory = onSelectCategory,
                    onNewDiscussion = onNewDiscussion,
                )

            LitHubLoadableSectionState.CONTENT,
            LitHubLoadableSectionState.CONTENT_WITH_ERROR,
            -> DiscussionsLazyList(uiState, onOpenDiscussion, onUserClick, onLoadMore, listState)
        }
    }
}

@Composable
private fun DiscussionsEmptyState(
    selectedCategoryId: String?,
    hasCategories: Boolean,
    onSelectCategory: (String?) -> Unit,
    onNewDiscussion: () -> Unit,
) {
    LitHubEmptyState(
        title = stringResource(R.string.repo_discussions_empty_title),
        subtitle =
            if (selectedCategoryId != null) {
                stringResource(R.string.repo_discussions_empty_category_subtitle)
            } else {
                stringResource(R.string.repo_discussions_empty_subtitle)
            },
        icon = LitHubIcons.ChatBubbleOutline,
        actionLabel =
            when {
                selectedCategoryId != null ->
                    stringResource(DesignSystemR.string.designsystem_filter_reset)
                hasCategories ->
                    stringResource(R.string.repo_discussions_new)
                else -> null
            },
        onAction =
            when {
                selectedCategoryId != null -> {
                    { onSelectCategory(null) }
                }
                hasCategories -> onNewDiscussion
                else -> null
            },
    )
}

@Composable
private fun DiscussionCategoryChipsRow(
    categories: ImmutableList<DiscussionCategory>,
    selectedCategoryId: String?,
    onSelectCategory: (String?) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DiscussionCategoryChip(
            label = stringResource(R.string.repo_filter_all),
            selected = selectedCategoryId == null,
            onClick = { onSelectCategory(null) },
        )
        categories.forEach { category ->
            val label =
                buildString {
                    if (category.emoji.isNotBlank()) {
                        append(GitHubEmoji.resolveShortcode(category.emoji))
                        append(' ')
                    }
                    append(category.name)
                }
            DiscussionCategoryChip(
                label = label,
                selected = selectedCategoryId == category.id,
                onClick = { onSelectCategory(category.id) },
            )
        }
    }
}

@Composable
private fun DiscussionsLazyList(
    uiState: RepoDiscussionsUiState,
    onOpenDiscussion: (Int) -> Unit,
    onUserClick: (String) -> Unit,
    onLoadMore: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
) {
    val paginationState =
        LitHubPaginationState(
            hasMore = uiState.hasMore,
            isLoading = uiState.isLoadingList || uiState.isRefreshing,
            isLoadingMore = uiState.isLoadingMore,
            loadMoreError = uiState.loadMoreError,
            hasLoadedAdditionalPage = uiState.hasLoadedAdditionalPage,
        )
    LitHubPaginationEffect(
        listState = listState,
        itemCount = uiState.discussions.size,
        state = paginationState,
        onLoadMore = onLoadMore,
    )
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
    ) {
        items(
            items = uiState.discussions,
            key = { it.id },
            contentType = { "discussion_summary" },
        ) { discussion ->
            DiscussionListRow(
                discussion = discussion,
                onClick = { onOpenDiscussion(discussion.number) },
                onUserClick = onUserClick,
            )
            LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
        }
        litHubPaginationFooter(
            state = paginationState,
            onRetry = onLoadMore,
            key = "discussions_load_more",
            contentType = "load_more",
        )
    }
}

@Composable
private fun DiscussionCategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    LitHubFilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}

private fun clickableDiscussionAuthorLogin(authorLogin: String): String? =
    authorLogin
        .trim()
        .takeIf { it.isNotEmpty() && !it.equals("ghost", ignoreCase = true) }

@Composable
internal fun DiscussionListRow(
    discussion: DiscussionSummary,
    onClick: () -> Unit,
    onUserClick: (String) -> Unit = {},
) {
    val extended = LitHubTheme.extendedColors
    val clickableAuthor = clickableDiscussionAuthorLogin(discussion.authorLogin)
    val relativeTime = rememberFormattedRelativeTime(discussion.updatedAt.ifBlank { discussion.createdAt })

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (discussion.categoryName.isNotBlank()) {
                val categoryText =
                    buildString {
                        if (discussion.categoryEmoji.isNotBlank()) {
                            append(GitHubEmoji.resolveShortcode(discussion.categoryEmoji))
                            append(' ')
                        }
                        append(discussion.categoryName)
                    }
                LitHubStatusPill(
                    label = categoryText,
                    tone = LitHubStatusTone.NEUTRAL,
                )
            }
            if (discussion.isAnswered) {
                LitHubStatusPill(
                    label = stringResource(R.string.repo_discussions_answered),
                    tone = LitHubStatusTone.OPEN,
                    leadingIcon = {
                        Icon(
                            imageVector = LitHubIcons.CheckCircle,
                            contentDescription = null,
                            tint = extended.emerald,
                            modifier = Modifier.size(12.dp),
                        )
                    },
                )
            }
        }

        Text(
            text = discussion.title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (discussion.authorLogin.isNotBlank()) {
                    LitHubAvatar(
                        avatarUrl = discussion.authorAvatarUrl,
                        fallbackName = discussion.authorLogin,
                        size = 18.dp,
                        onClick = clickableAuthor?.let { login -> { onUserClick(login) } },
                    )
                }
                Text(
                    text = "#${discussion.number}",
                    style = LitHubMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                if (discussion.authorLogin.isNotBlank()) {
                    Text(
                        text = "·",
                        style = LitHubMetaTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Text(
                        text = discussion.authorLogin,
                        style = LitHubMetaTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            if (clickableAuthor != null) {
                                Modifier
                                    .clip(LitHubControlShape)
                                    .clickable { onUserClick(clickableAuthor) }
                            } else {
                                Modifier
                            },
                    )
                }
                if (relativeTime.isNotBlank()) {
                    Text(
                        text = "· $relativeTime",
                        style = LitHubMetaTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (discussion.upvoteCount > 0) {
                    Text(
                        text = "▲ ${formatCompactCount(discussion.upvoteCount)}",
                        style = LitHubMetaTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.ChatBubbleOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = formatCompactCount(discussion.commentsCount),
                        style = LitHubMetaTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

internal val LocalDiscussionItemCompositionObserver =
    staticCompositionLocalOf<((String) -> Unit)?> { null }

@Immutable
internal sealed interface DiscussionThreadRow {
    val key: String
    val contentType: String

    @Immutable
    data class Comment(
        val comment: DiscussionComment,
    ) : DiscussionThreadRow {
        override val key: String = "comment_${comment.id}"
        override val contentType: String = "discussion_comment"
    }

    @Immutable
    data class Reply(
        val parentCommentId: String,
        val reply: DiscussionComment,
        val isParentAnswer: Boolean,
        val isLastReply: Boolean,
    ) : DiscussionThreadRow {
        override val key: String = "reply_${parentCommentId}_${reply.id}"
        override val contentType: String = "discussion_reply"
    }

    @Immutable
    data class Divider(
        val afterCommentId: String,
    ) : DiscussionThreadRow {
        override val key: String = "divider_$afterCommentId"
        override val contentType: String = "discussion_divider"
    }
}

internal fun flattenDiscussionThreadRows(comments: List<DiscussionComment>): ImmutableList<DiscussionThreadRow> =
    buildList {
        comments.forEach { comment ->
            add(
                DiscussionThreadRow.Comment(
                    comment = comment,
                ),
            )
            comment.replies.forEachIndexed { index, reply ->
                add(
                    DiscussionThreadRow.Reply(
                        parentCommentId = comment.id,
                        reply = reply,
                        isParentAnswer = comment.isAnswer,
                        isLastReply = index == comment.replies.lastIndex,
                    ),
                )
            }
            add(DiscussionThreadRow.Divider(afterCommentId = comment.id))
        }
    }.toImmutableList()

internal fun findTargetDiscussionThreadRowIndex(
    threadRows: List<DiscussionThreadRow>,
    targetCommentId: Long?,
): Int? {
    val target = targetCommentId?.takeIf { it > 0L } ?: return null
    val index =
        threadRows.indexOfFirst { row ->
            when (row) {
                is DiscussionThreadRow.Comment -> row.comment.databaseId == target
                is DiscussionThreadRow.Reply -> row.reply.databaseId == target
                is DiscussionThreadRow.Divider -> false
            }
        }
    return index.takeIf { it >= 0 }
}

private const val DISCUSSION_COMMENT_HIGHLIGHT_DURATION_MS = 2_400L
private const val DISCUSSION_COMMENT_HIGHLIGHT_ANIM_MS = 360
private const val DISCUSSION_COMMENT_ANCHOR_HIGHLIGHT_ALPHA = 0.35f

@Composable
private fun rememberDiscussionCommentAnchorHighlight(
    owner: String,
    repo: String,
    activeDiscussionNumber: Int?,
    threadRows: List<DiscussionThreadRow>,
    targetCommentId: Long?,
    listState: LazyListState,
): Long? {
    val targetOffsetFromEnd =
        remember(threadRows, targetCommentId) {
            findTargetDiscussionThreadRowIndex(threadRows, targetCommentId)?.let { threadRows.size - it }
        }
    var hasScrolledToTargetComment by
        rememberSaveable(owner, repo, activeDiscussionNumber, targetCommentId) {
            mutableStateOf(false)
        }
    var highlightedCommentId by
        remember(owner, repo, activeDiscussionNumber, targetCommentId) {
            mutableStateOf<Long?>(null)
        }
    val currentReducedMotion by rememberUpdatedState(LitHubTheme.reducedMotion)
    LaunchedEffect(targetCommentId, targetOffsetFromEnd, hasScrolledToTargetComment) {
        val target = targetCommentId?.takeIf { it > 0L } ?: return@LaunchedEffect
        val offsetFromEnd = targetOffsetFromEnd ?: return@LaunchedEffect
        if (hasScrolledToTargetComment) return@LaunchedEffect
        val totalItems = snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it > 0 }
        val targetIndex = (totalItems - offsetFromEnd).coerceIn(0, totalItems - 1)
        hasScrolledToTargetComment = true
        listState.scrollToItemRespectingMotion(targetIndex, currentReducedMotion)
        highlightedCommentId = target
        delay(DISCUSSION_COMMENT_HIGHLIGHT_DURATION_MS)
        if (highlightedCommentId == target) {
            highlightedCommentId = null
        }
    }
    return highlightedCommentId
}

@Composable
internal fun DiscussionDetailBody(
    owner: String,
    repo: String,
    uiState: RepoDiscussionsUiState,
    onRetry: () -> Unit,
    onReplyTo: (DiscussionComment?) -> Unit,
    onToggleMarkAsAnswer: (DiscussionComment) -> Unit,
    onSubmitComment: (String, () -> Unit) -> Unit,
    onUserClick: (String) -> Unit,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenInBrowser: (() -> Unit)? = null,
    targetCommentId: Long? = null,
    onHasUnsavedDraftChange: (Boolean) -> Unit = {},
    savedReplies: List<SavedReply> = emptyList(),
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    composerSuggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingComposerSuggestions: Boolean = false,
    onComposerTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
) {
    val detail = uiState.activeDetail
    val isCategoryAnswerable =
        remember(detail?.summary?.categoryName, uiState.categories) {
            val catName = detail?.summary?.categoryName
            if (catName.isNullOrBlank()) {
                true
            } else {
                uiState.categories.firstOrNull { it.name.equals(catName, ignoreCase = true) }?.isAnswerable
                    ?: true
            }
        }

    when {
        uiState.isLoadingDetail && detail == null -> {
            Box(modifier = modifier) {
                LitHubListSkeleton(modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            }
        }

        uiState.detailError != null && detail == null -> {
            DiscussionDetailErrorState(
                owner = owner,
                repo = repo,
                discussionNumber = uiState.activeDiscussionNumber,
                targetCommentId = targetCommentId,
                error = uiState.detailError,
                onRetry = onRetry,
                onOpenInBrowser = onOpenInBrowser,
                onLinkClick = onLinkClick,
                modifier = modifier,
            )
        }

        detail != null -> {
            DiscussionDetailLoadedContent(
                owner = owner,
                repo = repo,
                detail = detail,
                uiState = uiState,
                isCategoryAnswerable = isCategoryAnswerable,
                onRetry = onRetry,
                onReplyTo = onReplyTo,
                onToggleMarkAsAnswer = onToggleMarkAsAnswer,
                onSubmitComment = onSubmitComment,
                onUserClick = onUserClick,
                onLinkClick = onLinkClick,
                targetCommentId = targetCommentId,
                onHasUnsavedDraftChange = onHasUnsavedDraftChange,
                savedReplies = savedReplies,
                onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
                composerSuggestions = composerSuggestions,
                isLoadingComposerSuggestions = isLoadingComposerSuggestions,
                onComposerTriggerChanged = onComposerTriggerChanged,
                listState = listState,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun DiscussionDetailErrorState(
    owner: String,
    repo: String,
    discussionNumber: Int?,
    targetCommentId: Long?,
    error: GitHubError,
    onRetry: () -> Unit,
    onOpenInBrowser: (() -> Unit)?,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    val externalUrlOpener = LocalExternalUrlOpener.current
    val resolvedOpenInBrowser: (() -> Unit)? =
        onOpenInBrowser
            ?: if (owner.isNotBlank() && repo.isNotBlank() && (discussionNumber ?: 0) > 0) {
                GitHubUrlBuilder
                    .discussionsUrl(
                        owner = owner,
                        repo = repo,
                        discussionNumber = discussionNumber,
                        commentId = targetCommentId,
                        webBaseUrl = webBaseUrl,
                    ).let { discussionUrl ->
                        { externalUrlOpener?.invoke(discussionUrl) ?: onLinkClick(discussionUrl) }
                    }
            } else {
                null
            }
    Box(modifier = modifier) {
        LitHubErrorState(
            title = stringResource(R.string.repo_discussions_detail_load_error_title),
            error = error,
            onRetry = onRetry,
            secondaryActionLabel =
                if (resolvedOpenInBrowser != null) {
                    stringResource(DesignSystemR.string.designsystem_action_open_in_browser)
                } else {
                    null
                },
            onSecondaryAction = resolvedOpenInBrowser,
        )
    }
}

@Composable
private fun DiscussionDetailLoadedContent(
    owner: String,
    repo: String,
    detail: DiscussionDetail,
    uiState: RepoDiscussionsUiState,
    isCategoryAnswerable: Boolean,
    onRetry: () -> Unit,
    onReplyTo: (DiscussionComment?) -> Unit,
    onToggleMarkAsAnswer: (DiscussionComment) -> Unit,
    onSubmitComment: (String, () -> Unit) -> Unit,
    onUserClick: (String) -> Unit,
    onLinkClick: (String) -> Unit,
    targetCommentId: Long?,
    onHasUnsavedDraftChange: (Boolean) -> Unit,
    savedReplies: List<SavedReply>,
    onOpenSavedRepliesSettings: (() -> Unit)?,
    composerSuggestions: List<ComposerSuggestion>,
    isLoadingComposerSuggestions: Boolean,
    onComposerTriggerChanged: ((ComposerTriggerToken?) -> Unit)?,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    val commentFocusRequester = remember(uiState.activeDiscussionNumber) { FocusRequester() }
    val onCancelReply = remember(onReplyTo) { { onReplyTo(null) } }

    Column(modifier = modifier) {
        val detailError = uiState.detailError
        if (detailError != null) {
            LitHubInlineStatusPill(
                message = detailError.asString(),
                onRetry = onRetry,
                retryLabel = stringResource(R.string.repo_action_retry),
            )
        }
        DiscussionDetailList(
            owner = owner,
            repo = repo,
            detail = detail,
            uiState = uiState,
            isCategoryAnswerable = isCategoryAnswerable,
            commentFocusRequester = commentFocusRequester,
            onReplyTo = onReplyTo,
            onToggleMarkAsAnswer = onToggleMarkAsAnswer,
            onUserClick = onUserClick,
            onLinkClick = onLinkClick,
            targetCommentId = targetCommentId,
            listState = listState,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
        )
        val composerBaseWebUrl =
            remember(owner, repo) {
                if (owner.isNotBlank() && repo.isNotBlank()) {
                    GitHubUrlBuilder.blobBaseUrl(owner, repo, "HEAD")
                } else {
                    null
                }
            }
        DiscussionCommentComposer(
            discussionNumber = uiState.activeDiscussionNumber,
            replyingTo = uiState.replyingToComment,
            onCancelReply = onCancelReply,
            isSubmitting = uiState.isSubmittingComment,
            focusRequester = commentFocusRequester,
            onSubmitComment = onSubmitComment,
            onHasUnsavedDraftChange = onHasUnsavedDraftChange,
            savedReplies = savedReplies,
            onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
            composerSuggestions = composerSuggestions,
            isLoadingComposerSuggestions = isLoadingComposerSuggestions,
            onComposerTriggerChanged = onComposerTriggerChanged,
            baseWebUrl = composerBaseWebUrl,
            onLinkClick = onLinkClick,
            onUserClick = onUserClick,
        )
    }
}

private data class DiscussionDetailMarkdownContext(
    val listState: LazyListState,
    val baseWebUrl: String,
    val pageWebUrl: String?,
    val bodyBlocks: List<MarkdownSection>,
    val bodyDetailsState: MarkdownDetailsState,
    val discussionKeyPrefix: String,
    val onAnchorClick: (String) -> Boolean,
)

@Composable
private fun rememberDiscussionDetailMarkdownContext(
    owner: String,
    repo: String,
    activeDiscussionNumber: Int?,
    body: String,
    listState: LazyListState = rememberLazyListState(),
): DiscussionDetailMarkdownContext {
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    val baseWebUrl =
        remember(owner, repo, webBaseUrl) {
            GitHubUrlBuilder.blobBaseUrl(owner, repo, "HEAD", webBaseUrl = webBaseUrl)
        }
    val pageWebUrl =
        remember(owner, repo, activeDiscussionNumber, webBaseUrl) {
            activeDiscussionNumber?.let {
                "${GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)}/$owner/$repo/discussions/$it"
            }
        }
    val bodyBlocks = rememberParsedMarkdown(markdown = body, baseWebUrl = baseWebUrl)
    val bodyDetailsState = rememberMarkdownDetailsState(owner, repo, activeDiscussionNumber)
    val discussionKeyPrefix = "discussion_body_$activeDiscussionNumber"
    val onAnchorClick =
        rememberMarkdownAnchorNavigator(
            listState = listState,
            blocks = bodyBlocks,
            keyPrefix = discussionKeyPrefix,
            headerItemCount = { 1 },
            detailsState = bodyDetailsState,
        )
    return DiscussionDetailMarkdownContext(
        listState = listState,
        baseWebUrl = baseWebUrl,
        pageWebUrl = pageWebUrl,
        bodyBlocks = bodyBlocks,
        bodyDetailsState = bodyDetailsState,
        discussionKeyPrefix = discussionKeyPrefix,
        onAnchorClick = onAnchorClick,
    )
}

@Composable
private fun DiscussionDetailList(
    owner: String,
    repo: String,
    detail: DiscussionDetail,
    uiState: RepoDiscussionsUiState,
    isCategoryAnswerable: Boolean,
    commentFocusRequester: FocusRequester,
    onReplyTo: (DiscussionComment?) -> Unit,
    onToggleMarkAsAnswer: (DiscussionComment) -> Unit,
    onUserClick: (String) -> Unit,
    onLinkClick: (String) -> Unit,
    targetCommentId: Long?,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    val markdownContext =
        rememberDiscussionDetailMarkdownContext(owner, repo, uiState.activeDiscussionNumber, detail.body, listState)
    val threadRows = remember(detail.comments) { flattenDiscussionThreadRows(detail.comments) }
    val highlightedCommentId =
        rememberDiscussionCommentAnchorHighlight(
            owner = owner,
            repo = repo,
            activeDiscussionNumber = uiState.activeDiscussionNumber,
            threadRows = threadRows,
            targetCommentId = targetCommentId,
            listState = markdownContext.listState,
        )
    val onEmptyCommentClick: () -> Unit = remember(commentFocusRequester) { { commentFocusRequester.requestFocus() } }

    LazyColumn(
        state = markdownContext.listState,
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 16.dp),
    ) {
        item(key = "discussion-header") { DiscussionDetailHeader(detail = detail, onUserClick = onUserClick) }
        discussionDetailBodyItems(
            detail = detail,
            markdownContext = markdownContext,
            webBaseUrl = webBaseUrl,
            onLinkClick = onLinkClick,
            onUserClick = onUserClick,
        )
        item(key = "discussion-comments-header") {
            DiscussionCommentsSectionHeader(count = detail.comments.size, isLoading = uiState.isLoadingDetail)
        }
        if (threadRows.isEmpty()) {
            item(key = "discussion-no-comments") { DiscussionCommentsEmptyItem(onEmptyCommentClick) }
        } else {
            items(items = threadRows, key = { it.key }, contentType = { it.contentType }) { row ->
                DiscussionThreadRowContent(
                    owner = owner,
                    repo = repo,
                    row = row,
                    isCategoryAnswerable = isCategoryAnswerable,
                    markingCommentId = uiState.markingCommentId,
                    highlightedCommentId = highlightedCommentId,
                    pageWebUrl = markdownContext.pageWebUrl,
                    commentFocusRequester = commentFocusRequester,
                    onReplyTo = onReplyTo,
                    onToggleMarkAsAnswer = onToggleMarkAsAnswer,
                    onUserClick = onUserClick,
                    onLinkClick = onLinkClick,
                )
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.discussionDetailBodyItems(
    detail: DiscussionDetail,
    markdownContext: DiscussionDetailMarkdownContext,
    webBaseUrl: String,
    onLinkClick: (String) -> Unit,
    onUserClick: (String) -> Unit,
) {
    if (markdownContext.bodyBlocks.isNotEmpty()) {
        litHubMarkdownItems(
            blocks = markdownContext.bodyBlocks,
            keyPrefix = markdownContext.discussionKeyPrefix,
            baseWebUrl = markdownContext.baseWebUrl,
            pageWebUrl = markdownContext.pageWebUrl,
            webBaseUrl = webBaseUrl,
            onLinkClick = onLinkClick,
            onUserClick = onUserClick,
            onAnchorClick = markdownContext.onAnchorClick,
            contentPadding = PaddingValues(horizontal = 16.dp),
            detailsState = markdownContext.bodyDetailsState,
        )
    } else if (detail.body.isBlank()) {
        item(key = "discussion-no-body") { DiscussionNoBodyPlaceholder() }
    }
}

@Composable
private fun DiscussionNoBodyPlaceholder() {
    Text(
        text = stringResource(R.string.repo_discussions_no_description),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
private fun DiscussionThreadRowContent(
    owner: String,
    repo: String,
    row: DiscussionThreadRow,
    isCategoryAnswerable: Boolean,
    markingCommentId: String?,
    highlightedCommentId: Long?,
    pageWebUrl: String?,
    commentFocusRequester: FocusRequester,
    onReplyTo: (DiscussionComment?) -> Unit,
    onToggleMarkAsAnswer: (DiscussionComment) -> Unit,
    onUserClick: (String) -> Unit,
    onLinkClick: (String) -> Unit,
) {
    when (row) {
        is DiscussionThreadRow.Comment -> {
            val isHighlighted = highlightedCommentId != null && row.comment.databaseId == highlightedCommentId
            val onReply: () -> Unit =
                remember(row.comment, onReplyTo, commentFocusRequester) {
                    {
                        onReplyTo(row.comment)
                        commentFocusRequester.requestFocus()
                    }
                }
            val onToggleAnswer =
                remember(row.comment, onToggleMarkAsAnswer) {
                    { onToggleMarkAsAnswer(row.comment) }
                }
            DiscussionCommentItem(
                owner = owner,
                repo = repo,
                comment = row.comment,
                canToggleAnswer = isCategoryAnswerable || row.comment.isAnswer,
                isMarkingAnswer = markingCommentId == row.comment.id,
                isHighlighted = isHighlighted,
                pageWebUrl = pageWebUrl,
                onReply = onReply,
                onToggleAnswer = onToggleAnswer,
                onUserClick = onUserClick,
                onLinkClick = onLinkClick,
            )
        }

        is DiscussionThreadRow.Reply -> {
            val isHighlighted = highlightedCommentId != null && row.reply.databaseId == highlightedCommentId
            DiscussionReplyRowContainer(
                owner = owner,
                repo = repo,
                row = row,
                isHighlighted = isHighlighted,
                pageWebUrl = pageWebUrl,
                onUserClick = onUserClick,
                onLinkClick = onLinkClick,
            )
        }

        is DiscussionThreadRow.Divider -> {
            LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
        }
    }
}

private const val DISCUSSION_COMMENT_COLLAPSE_THRESHOLD = 1_200

@Composable
private fun CollapsibleDiscussionMarkdown(
    itemKey: String,
    markdown: String,
    baseWebUrl: String,
    pageWebUrl: String? = null,
    onLinkClick: (String) -> Unit,
    onUserClick: ((String) -> Unit)? = null,
) {
    val isLong = markdown.length > DISCUSSION_COMMENT_COLLAPSE_THRESHOLD
    var expanded by remember(itemKey) { mutableStateOf(false) }
    val displayMarkdown =
        remember(markdown, isLong, expanded) {
            if (!isLong || expanded) {
                markdown
            } else {
                val cut = markdown.take(DISCUSSION_COMMENT_COLLAPSE_THRESHOLD)
                val safeCut = cut.substringBeforeLast('\n', missingDelimiterValue = cut)
                safeCut.trimEnd() + "\n…"
            }
        }
    LitHubMarkdown(
        markdown = displayMarkdown,
        baseWebUrl = baseWebUrl,
        pageWebUrl = pageWebUrl,
        onLinkClick = onLinkClick,
        onUserClick = onUserClick,
    )
    if (isLong) {
        TextButton(
            onClick = { expanded = !expanded },
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
        ) {
            Text(
                text =
                    if (expanded) {
                        stringResource(DesignSystemR.string.designsystem_markdown_show_less)
                    } else {
                        stringResource(R.string.repo_discussions_show_full_comment)
                    },
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
internal fun DiscussionDetailHeader(
    detail: DiscussionDetail,
    onUserClick: (String) -> Unit = {},
) {
    val extended = LitHubTheme.extendedColors
    val summary = detail.summary
    val clickableAuthor = clickableDiscussionAuthorLogin(summary.authorLogin)
    val createdLabel = rememberFormattedRelativeTime(summary.createdAt)

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (summary.categoryName.isNotBlank()) {
                val categoryText =
                    buildString {
                        if (summary.categoryEmoji.isNotBlank()) {
                            append(GitHubEmoji.resolveShortcode(summary.categoryEmoji))
                            append(' ')
                        }
                        append(summary.categoryName)
                    }
                LitHubStatusPill(
                    label = categoryText,
                    tone = LitHubStatusTone.INFO,
                )
            }
            if (summary.isAnswered) {
                LitHubStatusPill(
                    label = stringResource(R.string.repo_discussions_answered),
                    tone = LitHubStatusTone.OPEN,
                    leadingIcon = {
                        Icon(
                            imageVector = LitHubIcons.CheckCircle,
                            contentDescription = null,
                            tint = extended.emerald,
                            modifier = Modifier.size(12.dp),
                        )
                    },
                )
            }
        }

        Text(
            text = summary.title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier =
                    if (clickableAuthor != null) {
                        Modifier
                            .clip(LitHubControlShape)
                            .clickable { onUserClick(clickableAuthor) }
                    } else {
                        Modifier
                    },
            ) {
                LitHubAvatar(
                    avatarUrl = summary.authorAvatarUrl,
                    fallbackName = summary.authorLogin.ifBlank { "?" },
                    size = 22.dp,
                )
                Text(
                    text = summary.authorLogin.ifBlank { "ghost" },
                    style = LitHubMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (createdLabel.isNotBlank()) {
                Text(
                    text = "· $createdLabel",
                    style = LitHubMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private const val DISCUSSION_ANSWER_HIGHLIGHT_ALPHA = 0.22f
private const val DISCUSSION_REPLY_INSET_ALPHA = 0.35f

@Composable
internal fun DiscussionCommentItem(
    owner: String,
    repo: String,
    comment: DiscussionComment,
    canToggleAnswer: Boolean,
    isMarkingAnswer: Boolean,
    onReply: () -> Unit,
    onToggleAnswer: () -> Unit,
    onUserClick: (String) -> Unit = {},
    onLinkClick: (String) -> Unit,
    isHighlighted: Boolean = false,
    pageWebUrl: String? = null,
) {
    val compositionObserver = LocalDiscussionItemCompositionObserver.current
    if (compositionObserver != null) {
        SideEffect { compositionObserver("comment_${comment.id}") }
    }
    val extended = LitHubTheme.extendedColors
    val clickableAuthor = clickableDiscussionAuthorLogin(comment.authorLogin)
    val createdLabel = rememberFormattedRelativeTime(comment.createdAt)
    val bottomPadding = if (comment.replies.isNotEmpty()) 8.dp else 12.dp
    val baseContainerColor =
        if (comment.isAnswer) {
            extended.emeraldContainer.copy(alpha = DISCUSSION_ANSWER_HIGHLIGHT_ALPHA)
        } else {
            Color.Transparent
        }
    val containerColor by animateColorAsState(
        targetValue =
            if (isHighlighted) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = DISCUSSION_COMMENT_ANCHOR_HIGHLIGHT_ALPHA)
            } else {
                baseContainerColor
            },
        animationSpec = LitHubMotion.specOrSnap(tween(durationMillis = DISCUSSION_COMMENT_HIGHLIGHT_ANIM_MS)),
        label = "discussionCommentHighlight",
    )
    val containerModifier =
        Modifier
            .fillMaxWidth()
            .background(containerColor)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomPadding)

    Column(
        modifier = containerModifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier =
                        if (clickableAuthor != null) {
                            Modifier
                                .clip(LitHubControlShape)
                                .clickable { onUserClick(clickableAuthor) }
                        } else {
                            Modifier
                        },
                ) {
                    LitHubAvatar(
                        avatarUrl = comment.authorAvatarUrl,
                        fallbackName = comment.authorLogin.ifBlank { "?" },
                        size = 24.dp,
                    )
                    Column {
                        Text(
                            text = comment.authorLogin.ifBlank { "ghost" },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (createdLabel.isNotBlank()) {
                            Text(
                                text = createdLabel,
                                style = LitHubMetaTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (comment.isAnswer) {
                LitHubStatusPill(
                    label = stringResource(R.string.repo_discussions_answer),
                    tone = LitHubStatusTone.OPEN,
                    leadingIcon = {
                        Icon(
                            imageVector = LitHubIcons.CheckCircle,
                            contentDescription = null,
                            tint = extended.emerald,
                            modifier = Modifier.size(12.dp),
                        )
                    },
                )
            }
        }

        if (comment.body.isNotBlank()) {
            val webBaseUrl = LocalGitHubWebBaseUrl.current
            CollapsibleDiscussionMarkdown(
                itemKey = comment.id,
                markdown = comment.body,
                baseWebUrl = GitHubUrlBuilder.blobBaseUrl(owner, repo, "HEAD", webBaseUrl = webBaseUrl),
                pageWebUrl = pageWebUrl,
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextButton(
                onClick = onReply,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Icon(
                    imageVector = LitHubIcons.AddComment,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.repo_discussions_reply),
                    style = MaterialTheme.typography.labelMedium,
                )
            }

            if (canToggleAnswer) {
                TextButton(
                    onClick = onToggleAnswer,
                    enabled = !isMarkingAnswer,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    colors =
                        ButtonDefaults.textButtonColors(
                            contentColor =
                                if (comment.isAnswer) extended.emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                ) {
                    if (isMarkingAnswer) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 1.8.dp,
                        )
                    } else {
                        Icon(
                            imageVector =
                                if (comment.isAnswer) LitHubIcons.CheckCircle else LitHubIcons.CheckCircleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text =
                            if (comment.isAnswer) {
                                stringResource(R.string.repo_discussions_unmark_answer)
                            } else {
                                stringResource(R.string.repo_discussions_mark_as_answer)
                            },
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscussionReplyRowContainer(
    owner: String,
    repo: String,
    row: DiscussionThreadRow.Reply,
    isHighlighted: Boolean = false,
    pageWebUrl: String?,
    onUserClick: (String) -> Unit,
    onLinkClick: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val outerModifier =
        if (row.isParentAnswer) {
            Modifier
                .fillMaxWidth()
                .background(extended.emeraldContainer.copy(alpha = DISCUSSION_ANSWER_HIGHLIGHT_ALPHA))
        } else {
            Modifier.fillMaxWidth()
        }
    val replyInsetColor by animateColorAsState(
        targetValue =
            if (isHighlighted) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = DISCUSSION_COMMENT_ANCHOR_HIGHLIGHT_ALPHA)
            } else {
                extended.surfaceInset.copy(alpha = DISCUSSION_REPLY_INSET_ALPHA)
            },
        animationSpec = LitHubMotion.specOrSnap(tween(durationMillis = DISCUSSION_COMMENT_HIGHLIGHT_ANIM_MS)),
        label = "discussionReplyHighlight",
    )

    Box(
        modifier =
            outerModifier.padding(
                start = 16.dp,
                end = 16.dp,
                bottom = if (row.isLastReply) 12.dp else 0.dp,
            ),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(replyInsetColor)
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = 10.dp,
                        bottom = if (row.isLastReply) 10.dp else 0.dp,
                    ),
        ) {
            DiscussionReplyItem(
                owner = owner,
                repo = repo,
                reply = row.reply,
                pageWebUrl = pageWebUrl,
                onUserClick = onUserClick,
                onLinkClick = onLinkClick,
            )
        }
    }
}

@Composable
internal fun DiscussionReplyItem(
    owner: String,
    repo: String,
    reply: DiscussionComment,
    onUserClick: (String) -> Unit = {},
    onLinkClick: (String) -> Unit,
    pageWebUrl: String? = null,
) {
    val compositionObserver = LocalDiscussionItemCompositionObserver.current
    if (compositionObserver != null) {
        SideEffect { compositionObserver("reply_${reply.id}") }
    }
    val clickableAuthor = clickableDiscussionAuthorLogin(reply.authorLogin)
    val createdLabel = rememberFormattedRelativeTime(reply.createdAt)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier =
                    if (clickableAuthor != null) {
                        Modifier
                            .clip(LitHubControlShape)
                            .clickable { onUserClick(clickableAuthor) }
                    } else {
                        Modifier
                    },
            ) {
                LitHubAvatar(
                    avatarUrl = reply.authorAvatarUrl,
                    fallbackName = reply.authorLogin.ifBlank { "?" },
                    size = 18.dp,
                )
                Text(
                    text = reply.authorLogin.ifBlank { "ghost" },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (createdLabel.isNotBlank()) {
                Text(
                    text = "· $createdLabel",
                    style = LitHubMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (reply.body.isNotBlank()) {
            val webBaseUrl = LocalGitHubWebBaseUrl.current
            CollapsibleDiscussionMarkdown(
                itemKey = reply.id,
                markdown = reply.body,
                baseWebUrl = GitHubUrlBuilder.blobBaseUrl(owner, repo, "HEAD", webBaseUrl = webBaseUrl),
                pageWebUrl = pageWebUrl,
                onLinkClick = onLinkClick,
                onUserClick = onUserClick,
            )
        }
    }
}

@Composable
internal fun DiscussionCommentComposer(
    discussionNumber: Int?,
    replyingTo: DiscussionComment?,
    onCancelReply: () -> Unit,
    isSubmitting: Boolean,
    focusRequester: FocusRequester,
    onSubmitComment: (String, () -> Unit) -> Unit,
    onHasUnsavedDraftChange: (Boolean) -> Unit = {},
    savedReplies: List<SavedReply> = emptyList(),
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    composerSuggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingComposerSuggestions: Boolean = false,
    onComposerTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
    baseWebUrl: String? = null,
    onLinkClick: ((String) -> Unit)? = null,
    onUserClick: ((String) -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    var commentDraft by rememberSaveable(discussionNumber) { mutableStateOf("") }
    val hasDraft = commentDraft.isNotBlank()
    val latestOnHasUnsavedDraftChange by rememberUpdatedState(onHasUnsavedDraftChange)
    LaunchedEffect(hasDraft) {
        latestOnHasUnsavedDraftChange(hasDraft)
    }
    DisposableEffect(Unit) {
        onDispose {
            latestOnHasUnsavedDraftChange(false)
        }
    }
    LitHubCommentComposerBar(
        draft = commentDraft,
        onDraftChange = { commentDraft = it },
        onSubmit = {
            onSubmitComment(commentDraft) {
                commentDraft = ""
            }
        },
        placeholder =
            if (replyingTo != null) {
                stringResource(R.string.repo_discussions_reply_placeholder)
            } else {
                stringResource(DesignSystemR.string.designsystem_comments_placeholder)
            },
        isPosting = isSubmitting,
        focusRequester = focusRequester,
        docked = true,
        applyBottomInsets = false,
        submitContentDescription =
            if (replyingTo != null) {
                stringResource(R.string.repo_discussions_post_reply_cd)
            } else {
                stringResource(R.string.repo_discussions_post_comment_cd)
            },
        surfaceColor = extended.codeWell,
        savedReplies = savedReplies,
        onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
        suggestions = composerSuggestions,
        isLoadingSuggestions = isLoadingComposerSuggestions,
        onTriggerChanged = onComposerTriggerChanged,
        baseWebUrl = baseWebUrl,
        onLinkClick = onLinkClick,
        onUserClick = onUserClick,
        contextBanner =
            replyingTo?.let { target ->
                { DiscussionReplyContextBanner(replyingTo = target, onCancelReply = onCancelReply) }
            },
    )
}

@Composable
private fun DiscussionCommentsSectionHeader(
    count: Int,
    isLoading: Boolean,
) {
    LitHubCommentSectionHeader(
        title = stringResource(DesignSystemR.string.designsystem_comments_header),
        count = count,
        isLoading = isLoading,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 10.dp),
    )
}

@Composable
private fun DiscussionCommentsEmptyItem(onClick: () -> Unit) {
    LitHubCommentEmptyCard(
        title = stringResource(DesignSystemR.string.designsystem_comments_empty),
        subtitle = null,
        onClick = onClick,
    )
}

@Composable
private fun DiscussionReplyContextBanner(
    replyingTo: DiscussionComment,
    onCancelReply: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text =
                stringResource(
                    R.string.repo_discussions_replying_to,
                    replyingTo.authorLogin.ifBlank {
                        stringResource(R.string.repo_discussions_replying_to_fallback)
                    },
                ),
            style = LitHubMetaTextStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        LitHubIconButton(onClick = onCancelReply) {
            Icon(
                imageVector = LitHubIcons.Close,
                contentDescription = stringResource(R.string.repo_discussions_cancel_reply_cd),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
internal fun CreateDiscussionComposerContent(
    repoFullName: String,
    categories: List<DiscussionCategory>,
    initialCategoryId: String?,
    isSubmitting: Boolean,
    errorMessage: GitHubError?,
    isScopeError: Boolean,
    onDismiss: () -> Unit,
    onCreate: (categoryId: String, title: String, body: String) -> Unit,
    initialCategorySlug: String? = null,
    initialTitle: String? = null,
    initialBody: String? = null,
    savedReplies: List<SavedReply> = emptyList(),
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    composerSuggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingComposerSuggestions: Boolean = false,
    onComposerTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
    onLinkClick: ((String) -> Unit)? = null,
    onUserClick: ((String) -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val initialResolvedCategoryId =
        remember(categories, initialCategoryId, initialCategorySlug) {
            initialCategoryId?.takeIf { id -> categories.any { it.id == id } }
                ?: resolveDiscussionCategoryBySlugOrName(categories, initialCategorySlug)?.id
                ?: categories.firstOrNull()?.id.orEmpty()
        }
    var userSelectedCategory by rememberSaveable(initialCategoryId, initialCategorySlug) { mutableStateOf(false) }
    var selectedCategoryId by rememberSaveable(initialCategoryId, initialCategorySlug) {
        mutableStateOf(initialResolvedCategoryId)
    }
    LaunchedEffect(categories, initialResolvedCategoryId, userSelectedCategory) {
        if (!userSelectedCategory || selectedCategoryId.isBlank() || categories.none { it.id == selectedCategoryId }) {
            selectedCategoryId = initialResolvedCategoryId
        }
    }
    var title by rememberSaveable(initialTitle) { mutableStateOf(initialTitle.orEmpty()) }
    var body by rememberSaveable(initialBody) { mutableStateOf(initialBody.orEmpty()) }
    val hasUnsavedChanges =
        title.isNotBlank() ||
            body.isNotBlank() ||
            selectedCategoryId != initialResolvedCategoryId
    val canSubmit =
        !isSubmitting &&
            categories.isNotEmpty() &&
            selectedCategoryId.isNotBlank() &&
            title.isNotBlank() &&
            body.isNotBlank()

    LitHubComposerScaffold(
        title = stringResource(R.string.repo_discussions_new),
        subtitle = repoFullName,
        subtitleStyle = LitHubMetaTextStyle,
        hasUnsavedChanges = hasUnsavedChanges,
        isSubmitting = isSubmitting,
        onDismiss = onDismiss,
        showTopDivider = true,
        actions = {
            TextButton(
                onClick = { onCreate(selectedCategoryId, title.trim(), body) },
                enabled = canSubmit,
                modifier = Modifier.padding(end = 6.dp),
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.repo_action_create),
                        style =
                            MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                        color =
                            if (canSubmit) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                extended.textTertiary
                            },
                    )
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (errorMessage != null) {
                LitHubInlineStatusPill(
                    message =
                        formatDiscussionBannerMessage(
                            error = errorMessage,
                            isScopeError = isScopeError,
                        ),
                    onRetry = null,
                )
            }

            if (categories.isEmpty()) {
                Text(
                    text = stringResource(R.string.repo_discussions_no_categories),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.repo_discussions_category_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        categories.forEach { category ->
                            val label =
                                buildString {
                                    if (category.emoji.isNotBlank()) {
                                        append(GitHubEmoji.resolveShortcode(category.emoji))
                                        append(' ')
                                    }
                                    append(category.name)
                                }
                            DiscussionCategoryChip(
                                label = label,
                                selected = selectedCategoryId == category.id,
                                onClick = {
                                    if (!isSubmitting) {
                                        userSelectedCategory = true
                                        selectedCategoryId = category.id
                                    }
                                },
                            )
                        }
                    }
                }

                LitHubOutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.repo_discussions_title_label)) },
                    singleLine = true,
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth(),
                )

                val composerBaseWebUrl =
                    remember(repoFullName) {
                        GitHubUrlBuilder.blobBaseUrlOrNull(repoFullName)
                    }
                LitHubMarkdownComposer(
                    text = body,
                    onTextChange = { body = it },
                    placeholder = stringResource(R.string.repo_discussions_body_placeholder),
                    enabled = !isSubmitting,
                    minEditorHeight = 180.dp,
                    savedReplies = savedReplies,
                    onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
                    suggestions = composerSuggestions,
                    isLoadingSuggestions = isLoadingComposerSuggestions,
                    onTriggerChanged = onComposerTriggerChanged,
                    horizontalContentPadding = 0.dp,
                    baseWebUrl = composerBaseWebUrl,
                    onLinkClick = onLinkClick,
                    onUserClick = onUserClick,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
internal fun formatDiscussionBannerMessage(
    error: GitHubError,
    isScopeError: Boolean,
): String {
    val resolved = error.asString()
    return if (isScopeError &&
        !resolved.contains("permission", ignoreCase = true) &&
        !resolved.contains("scope", ignoreCase = true)
    ) {
        stringResource(R.string.repo_discussions_missing_permission, resolved)
    } else {
        resolved
    }
}
