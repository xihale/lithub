package com.lithub.android.feature.search
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubBackHandler
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubFilterChip
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubIconActionButton
import com.lithub.android.core.designsystem.component.LitHubIconButton
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubLabelChip
import com.lithub.android.core.designsystem.component.LitHubLanguageColors
import com.lithub.android.core.designsystem.component.LitHubLanguageDot
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubLoadableSectionState
import com.lithub.android.core.designsystem.component.LitHubModalBottomSheet
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubPaginationEffect
import com.lithub.android.core.designsystem.component.LitHubPaginationState
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.component.LitHubPullToRefreshBox
import com.lithub.android.core.designsystem.component.LitHubRepoRow
import com.lithub.android.core.designsystem.component.LitHubScreenHeader
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubStatusPill
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.LitHubTouchTarget
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.litHubPaginationFooter
import com.lithub.android.core.designsystem.component.rememberFormattedRelativeTime
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.component.resolveLoadableSectionState
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubAnimatedContent
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubInlineCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.CommitSearchResult
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.SavedSearch
import com.lithub.android.core.model.SearchHistoryEntry
import com.lithub.android.core.model.UserSummary
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(
    onOpenRepo: (owner: String, name: String) -> Unit = { _, _ -> },
    onOpenPr: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    onUserClick: (String) -> Unit = {},
    onIssueClick: (owner: String, repo: String, number: Int) -> Unit = { _, _, _ -> },
    onOpenCommit: ((owner: String, repo: String, sha: String) -> Unit)? = null,
    onOpenCodeViewer: ((owner: String, repo: String, ref: String, path: String, startLine: Int?) -> Unit)? = null,
    onOpenCodeFile: ((owner: String, repo: String, path: String, lineNumber: Int?) -> Unit)? = null,
    initialQuery: String? = null,
    initialScope: SearchScope? = null,
    initialIssuePrStateFilter: IssuePrStateFilter? = null,
    initialIssuePrSort: IssuePrSortOption? = null,
    autoFocusSearch: Boolean = false,
    isStandaloneSearch: Boolean = false,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    SearchCodeScreen(
        onOpenRepo = onOpenRepo,
        onOpenPr = onOpenPr,
        onUserClick = onUserClick,
        onIssueClick = onIssueClick,
        onOpenCommit = onOpenCommit,
        onOpenCodeViewer = onOpenCodeViewer,
        onOpenCodeFile = onOpenCodeFile,
        initialQuery = initialQuery,
        initialScope = initialScope,
        initialIssuePrStateFilter = initialIssuePrStateFilter,
        initialIssuePrSort = initialIssuePrSort,
        autoFocusSearch = autoFocusSearch,
        isStandaloneSearch = isStandaloneSearch,
        onBack = onBack,
        modifier = modifier,
        viewModel = viewModel,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SearchCodeScreen(
    onOpenRepo: (owner: String, name: String) -> Unit = { _, _ -> },
    onOpenPr: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    onUserClick: (String) -> Unit = {},
    onIssueClick: (owner: String, repo: String, number: Int) -> Unit = { _, _, _ -> },
    onOpenCommit: ((owner: String, repo: String, sha: String) -> Unit)? = null,
    onOpenCodeViewer: ((owner: String, repo: String, ref: String, path: String, startLine: Int?) -> Unit)? = null,
    onOpenCodeFile: ((owner: String, repo: String, path: String, lineNumber: Int?) -> Unit)? = null,
    initialQuery: String? = null,
    initialScope: SearchScope? = null,
    initialIssuePrStateFilter: IssuePrStateFilter? = null,
    initialIssuePrSort: IssuePrSortOption? = null,
    autoFocusSearch: Boolean = false,
    isStandaloneSearch: Boolean = false,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val searchFocusRequester = remember { FocusRequester() }
    val haptics = rememberLitHubHaptics()
    val reducedMotion = LitHubTheme.reducedMotion
    val motionScheme = MaterialTheme.motionScheme
    var isSearchFocused by remember { mutableStateOf(false) }
    var showTopicPickerSheet by remember { mutableStateOf(false) }
    var saveSearchDraft by remember { mutableStateOf<SaveSearchDraft?>(null) }
    var hasAppliedInitialQuery by rememberSaveable { mutableStateOf(false) }
    val isSearchMode = isStandaloneSearch || isSearchFocused || uiState.hasQuery
    val parsedHistoryQualifiers =
        remember(uiState.searchHistory) {
            uiState.searchHistory.map { SearchQueryParser.parse(it.query).qualifiers }
        }
    val recentRepoSlugs =
        remember(uiState.trendingRepos, parsedHistoryQualifiers) {
            buildList {
                for (qualifiers in parsedHistoryQualifiers) {
                    qualifiers
                        .filter { it.key == "repo" && !it.negated }
                        .forEach { add(it.value) }
                }
                for (repo in uiState.trendingRepos) {
                    add("${repo.owner}/${repo.name}")
                }
            }.distinctBy { it.lowercase() }.take(20)
        }
    val recentOwners =
        remember(uiState.trendingRepos, parsedHistoryQualifiers) {
            buildList {
                for (qualifiers in parsedHistoryQualifiers) {
                    qualifiers
                        .filter { (it.key == "user" || it.key == "org") && !it.negated }
                        .forEach { add(it.value) }
                    qualifiers
                        .filter { it.key == "repo" && !it.negated }
                        .forEach { q ->
                            val owner = q.value.substringBefore('/', "")
                            if (owner.isNotBlank()) add(owner)
                        }
                }
                for (repo in uiState.trendingRepos) {
                    if (repo.owner.isNotBlank()) add(repo.owner)
                }
            }.distinctBy { it.lowercase() }.take(20)
        }

    LaunchedEffect(isStandaloneSearch) {
        if (!isStandaloneSearch) {
            viewModel.ensureDiscoveryLoaded()
        }
    }

    LaunchedEffect(initialQuery, initialScope, initialIssuePrStateFilter, initialIssuePrSort) {
        if (!hasAppliedInitialQuery && !initialQuery.isNullOrBlank()) {
            hasAppliedInitialQuery = true
            viewModel.applyInitialSearch(
                query = initialQuery,
                scope = initialScope,
                issuePrStateFilter = initialIssuePrStateFilter,
                issuePrSort = initialIssuePrSort,
            )
        }
    }

    LaunchedEffect(autoFocusSearch) {
        if (autoFocusSearch) {
            withFrameNanos { }
            runCatching { searchFocusRequester.requestFocus() }.fold(onSuccess = {}, onFailure = {})
            keyboardController?.show()
        }
    }

    val currentOnBack by rememberUpdatedState(onBack)
    val currentOnOpenRepo by rememberUpdatedState(onOpenRepo)
    val currentOnUserClick by rememberUpdatedState(onUserClick)
    val currentOnIssueClick by rememberUpdatedState(onIssueClick)
    val currentOnOpenPr by rememberUpdatedState(onOpenPr)
    val currentOnOpenCodeFile by rememberUpdatedState(onOpenCodeFile)
    val currentOnOpenCommit by rememberUpdatedState(onOpenCommit)
    val currentOnOpenCodeViewer by rememberUpdatedState(onOpenCodeViewer)

    val dismissKeyboard: () -> Unit =
        remember(focusManager, keyboardController) {
            {
                focusManager.clearFocus()
                keyboardController?.hide()
            }
        }

    val exitSearchMode: () -> Unit =
        remember(dismissKeyboard, isStandaloneSearch, viewModel) {
            {
                dismissKeyboard()
                val back = currentOnBack
                if (isStandaloneSearch && back != null) {
                    back()
                } else {
                    viewModel.clearQuery()
                }
            }
        }

    val onClearResultsQuery: () -> Unit =
        remember(isStandaloneSearch, viewModel, searchFocusRequester, keyboardController, exitSearchMode) {
            {
                if (isStandaloneSearch) {
                    viewModel.clearQuery()
                    runCatching { searchFocusRequester.requestFocus() }
                        .fold(onSuccess = {}, onFailure = {})
                    keyboardController?.show()
                } else {
                    exitSearchMode()
                }
            }
        }

    val onOpenResultRepo: (String, String) -> Unit =
        remember(dismissKeyboard, viewModel) {
            { owner, name ->
                dismissKeyboard()
                viewModel.recordCurrentSearchHistory()
                currentOnOpenRepo(owner, name)
            }
        }

    val onResultUserClick: (String) -> Unit =
        remember(dismissKeyboard, viewModel) {
            { login ->
                dismissKeyboard()
                viewModel.recordCurrentSearchHistory()
                currentOnUserClick(login)
            }
        }

    val onResultIssueClick: (IssueSearchItem) -> Unit =
        remember(dismissKeyboard, viewModel, coroutineScope, snackbarHostState) {
            { issue ->
                dismissKeyboard()
                if (issue.owner.isNotBlank() && issue.repo.isNotBlank()) {
                    viewModel.recordCurrentSearchHistory()
                    currentOnIssueClick(issue.owner, issue.repo, issue.number)
                } else {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Unable to open issue #${issue.number}")
                    }
                }
            }
        }

    val onOpenResultPr: (String, Int) -> Unit =
        remember(dismissKeyboard, viewModel) {
            { repoFullName, number ->
                dismissKeyboard()
                viewModel.recordCurrentSearchHistory()
                currentOnOpenPr(repoFullName, number)
            }
        }

    val onOpenResultCodeFile: (String, String, String, Int?) -> Unit =
        remember(dismissKeyboard, viewModel) {
            { owner, repo, path, lineNumber ->
                dismissKeyboard()
                viewModel.recordCurrentSearchHistory()
                val openCodeFile = currentOnOpenCodeFile
                if (openCodeFile != null) {
                    openCodeFile(owner, repo, path, lineNumber)
                } else {
                    currentOnOpenRepo(owner, repo)
                }
            }
        }

    val onOpenResultCommit: (CommitSearchResult) -> Unit =
        remember(dismissKeyboard, viewModel, coroutineScope, snackbarHostState) {
            { commit ->
                dismissKeyboard()
                val parts = commit.repoFullName.split("/")
                if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                    viewModel.recordCurrentSearchHistory()
                    val openCommit = currentOnOpenCommit
                    if (openCommit != null) {
                        openCommit(parts[0], parts[1], commit.sha)
                    } else {
                        currentOnOpenRepo(parts[0], parts[1])
                    }
                } else {
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Unable to open commit ${commit.shortSha}")
                    }
                }
            }
        }

    val onOpenResultCodeMatch: (CodeSearchMatch) -> Unit =
        remember(dismissKeyboard, viewModel) {
            { match ->
                dismissKeyboard()
                val parts = match.repoFullName.split("/")
                if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                    viewModel.recordCurrentSearchHistory()
                    val path = match.filePath.trim()
                    val openCodeViewer = currentOnOpenCodeViewer
                    if (path.isNotBlank() && openCodeViewer != null) {
                        openCodeViewer(
                            parts[0],
                            parts[1],
                            "",
                            path,
                            match.lineNumber.takeIf { it > 0 },
                        )
                    } else {
                        currentOnOpenRepo(parts[0], parts[1])
                    }
                }
            }
        }

    LitHubBackHandler(
        enabled = !isStandaloneSearch && isSearchMode,
        onBack = exitSearchMode,
    )

    val zenMode = LitHubTheme.zenMode
    val chromeState =
        rememberZenScrollChromeState(
            enabled = zenMode.isMinimalistUiActive && !isSearchMode,
        )
    val exploreListState = rememberLazyListState()
    SyncZenChromeAtTop(listState = exploreListState, chromeState = chromeState)

    val scrollDismissKeyboardConnection =
        remember(focusManager, keyboardController) {
            object : NestedScrollConnection {
                override fun onPreScroll(
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (source == NestedScrollSource.UserInput && available.y != 0f && isSearchFocused) {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    }
                    return Offset.Zero
                }
            }
        }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .nestedScroll(chromeState.nestedScrollConnection),
        ) {
            ZenAutoHideHeader(
                state = chromeState,
                forceVisible = isSearchMode,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AnimatedVisibility(
                        visible = !isSearchMode,
                        enter = LitHubMotion.expandEnter(),
                        exit = LitHubMotion.collapseExit(),
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(4.dp))
                            LitHubScreenHeader(title = stringResource(R.string.search_explore_title))
                            Spacer(modifier = Modifier.height(2.dp))
                        }
                    }

                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = if (isSearchMode) 10.dp else 0.dp,
                                ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SearchInputBarSection(
                            queryFlow = viewModel.query,
                            isFocused = isSearchFocused,
                            placeholder =
                                if (isSearchMode) {
                                    uiState.activeScope.placeholder
                                } else {
                                    "Search GitHub…"
                                },
                            focusRequester = searchFocusRequester,
                            onQueryChange = viewModel::onQueryChange,
                            onFocusChanged = { isSearchFocused = it },
                            onSearchSubmit = {
                                dismissKeyboard()
                                viewModel.submitQuery()
                            },
                            onSaveSearch = { currentQuery ->
                                dismissKeyboard()
                                val normalized = SavedSearch.normalizeQuery(currentQuery)
                                if (normalized.isNotEmpty()) {
                                    val supportsIssuePr = SavedSearch.supportsIssuePrFilters(uiState.activeScope)
                                    saveSearchDraft =
                                        SaveSearchDraft(
                                            id = 0L,
                                            initialName = SavedSearch.defaultNameForQuery(normalized),
                                            query = normalized,
                                            scope = uiState.activeScope,
                                            issuePrStateFilter =
                                                if (supportsIssuePr) uiState.issuePrStateFilter else null,
                                            issuePrSort = if (supportsIssuePr) uiState.issuePrSort else null,
                                            initialPinnedToHome = false,
                                        )
                                }
                            },
                            onClear = viewModel::clearQuery,
                            modifier = Modifier.weight(1f),
                        )
                        AnimatedVisibility(
                            visible = isSearchMode,
                            enter = fadeIn(motionScheme.fastEffectsSpec()),
                            exit = fadeOut(motionScheme.fastEffectsSpec()),
                        ) {
                            SearchCancelAction(onClick = exitSearchMode)
                        }
                    }

                    if (!isSearchMode) {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }

            SearchSuggestionsSection(
                queryFlow = viewModel.query,
                showSuggestions = isSearchFocused || isStandaloneSearch,
                activeScope = uiState.activeScope,
                recentRepoSlugs = recentRepoSlugs,
                recentOwners = recentOwners,
                reducedMotion = reducedMotion,
                onSelectSuggestion = { suggestion ->
                    haptics.segmentTick()
                    viewModel.applySuggestion(suggestion)
                },
            )

            AnimatedVisibility(
                visible = isSearchMode,
                enter = LitHubMotion.expandEnter(reducedMotion = reducedMotion),
                exit = LitHubMotion.collapseExit(reducedMotion = reducedMotion),
            ) {
                Column {
                    Spacer(modifier = Modifier.height(6.dp))
                    ScopeFilterRow(
                        activeScope = uiState.activeScope,
                        onSelectScope = { scope ->
                            haptics.segmentTick()
                            viewModel.selectScope(scope)
                        },
                    )
                }
            }

            SearchQueryAuxStrips(
                queryFlow = viewModel.query,
                isSearchMode = isSearchMode,
                reducedMotion = reducedMotion,
                onRemoveQualifier = { qualifier ->
                    haptics.segmentTick()
                    viewModel.removeQualifier(qualifier)
                },
                onOpenRepo = onOpenResultRepo,
                onOpenUser = onResultUserClick,
            )

            AnimatedVisibility(
                visible = uiState.hasQuery && uiState.activeScope == SearchScope.REPOSITORIES,
                enter = LitHubMotion.expandEnter(reducedMotion = reducedMotion),
                exit = LitHubMotion.collapseExit(reducedMotion = reducedMotion),
            ) {
                Column {
                    Spacer(modifier = Modifier.height(10.dp))
                    RepoSortRow(
                        activeSort = uiState.repoSort,
                        onSelectSort = viewModel::selectRepoSort,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible = uiState.hasQuery && uiState.activeScope == SearchScope.USERS,
                enter = LitHubMotion.expandEnter(reducedMotion = reducedMotion),
                exit = LitHubMotion.collapseExit(reducedMotion = reducedMotion),
            ) {
                Column {
                    Spacer(modifier = Modifier.height(10.dp))
                    UserFilterRow(
                        organizationsOnly = uiState.organizationsOnly,
                        onToggleOrganizationsOnly = viewModel::toggleOrganizationsOnly,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible =
                    uiState.hasQuery &&
                        (uiState.activeScope == SearchScope.ISSUES || uiState.activeScope == SearchScope.PULL_REQUESTS),
                enter = LitHubMotion.expandEnter(reducedMotion = reducedMotion),
                exit = LitHubMotion.collapseExit(reducedMotion = reducedMotion),
            ) {
                Column {
                    Spacer(modifier = Modifier.height(10.dp))
                    IssuePrFilterAndSortSection(
                        activeStateFilter = uiState.issuePrStateFilter,
                        activeSort = uiState.issuePrSort,
                        onSelectStateFilter = viewModel::selectIssuePrStateFilter,
                        onSelectSort = viewModel::selectIssuePrSort,
                    )
                }
            }

            if (isSearchMode) {
                Spacer(modifier = Modifier.height(8.dp))
            }

            val isPullRefreshing =
                if (!uiState.hasQuery) {
                    uiState.isTrendingLoading && uiState.trendingRepos.isNotEmpty()
                } else {
                    uiState.isLoading && !uiState.activeScopeIsEmpty()
                }

            if ((isSearchFocused || isStandaloneSearch) && !uiState.hasQuery) {
                SearchFocusPane(
                    savedSearches = uiState.savedSearches,
                    searchHistory = uiState.searchHistory,
                    activeScope = uiState.activeScope,
                    onSelectSavedSearch = { saved ->
                        dismissKeyboard()
                        viewModel.applySavedSearch(saved)
                    },
                    onEditSavedSearch = { saved ->
                        dismissKeyboard()
                        saveSearchDraft =
                            SaveSearchDraft(
                                id = saved.id,
                                initialName = saved.name,
                                query = saved.query,
                                scope = saved.scope,
                                issuePrStateFilter = saved.issuePrStateFilter,
                                issuePrSort = saved.issuePrSort,
                                initialPinnedToHome = saved.pinnedToHome,
                            )
                    },
                    onMoveSavedSearchUp = { id -> viewModel.moveSavedSearch(id, direction = -1) },
                    onMoveSavedSearchDown = { id -> viewModel.moveSavedSearch(id, direction = 1) },
                    onDeleteSavedSearch = viewModel::deleteSavedSearch,
                    onSelectHistory = { entry ->
                        dismissKeyboard()
                        viewModel.selectHistoryEntry(entry)
                    },
                    onSaveHistory = { entry ->
                        dismissKeyboard()
                        val resolvedScope =
                            SearchScope.entries.firstOrNull {
                                it.name.equals(entry.scope, ignoreCase = true)
                            } ?: uiState.activeScope
                        saveSearchDraft =
                            SaveSearchDraft(
                                id = 0L,
                                initialName = SavedSearch.defaultNameForQuery(entry.query),
                                query = SavedSearch.normalizeQuery(entry.query),
                                scope = resolvedScope,
                                issuePrStateFilter = null,
                                issuePrSort = null,
                                initialPinnedToHome = false,
                            )
                    },
                    onRemoveHistory = viewModel::deleteSearchHistory,
                    onClearHistory = viewModel::clearSearchHistory,
                    onSelectQualifier = { qualifier ->
                        haptics.segmentTick()
                        viewModel.onQueryChange(qualifier)
                    },
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .nestedScroll(scrollDismissKeyboardConnection),
                )
            } else {
                LitHubPullToRefreshBox(
                    isRefreshing = isPullRefreshing,
                    onRefresh = {
                        if (!uiState.hasQuery) {
                            viewModel.retryTrending()
                        } else {
                            viewModel.retrySearch()
                        }
                    },
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .nestedScroll(scrollDismissKeyboardConnection),
                ) {
                    if (!uiState.hasQuery) {
                        ExploreDiscoveryFeed(
                            listState = exploreListState,
                            featuredTopics = uiState.featuredTopics,
                            selectedTopic = uiState.selectedExploreTopic,
                            trendingSort = uiState.trendingSort,
                            trendingRepos = uiState.trendingRepos,
                            trendingPagination = uiState.trendingPagination,
                            isTrendingLoading = uiState.isTrendingLoading,
                            trendingError = uiState.trendingError,
                            onSelectTopic = { topic ->
                                haptics.segmentTick()
                                viewModel.selectExploreTopic(topic)
                            },
                            onSelectTrendingSort = { sort ->
                                haptics.segmentTick()
                                viewModel.selectTrendingSort(sort)
                            },
                            onOpenAllTopics = { showTopicPickerSheet = true },
                            onSearchTopic = { topic ->
                                dismissKeyboard()
                                viewModel.submitQuery(topic.query, forceReposScope = true)
                            },
                            onOpenRepo = { owner, name ->
                                dismissKeyboard()
                                onOpenRepo(owner, name)
                            },
                            onUserClick = { login ->
                                dismissKeyboard()
                                onUserClick(login)
                            },
                            onRetryTrending = viewModel::retryTrending,
                            onLoadMoreTrending = viewModel::loadMoreTrendingRepos,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        ActiveSearchResultsPane(
                            uiState = uiState,
                            onRetry = viewModel::retrySearch,
                            onClearQuery = onClearResultsQuery,
                            onSwitchScope = viewModel::selectScope,
                            onLoadMore = viewModel::loadNextPage,
                            onOpenRepo = onOpenResultRepo,
                            onUserClick = onResultUserClick,
                            onIssueClick = onResultIssueClick,
                            onOpenPr = onOpenResultPr,
                            onOpenCodeFile = onOpenResultCodeFile,
                            onOpenCommit = onOpenResultCommit,
                            onOpenCodeMatch = onOpenResultCodeMatch,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }

        if (showTopicPickerSheet) {
            ExploreTopicPickerSheetSection(
                selectedTopic = uiState.selectedExploreTopic,
                topicSearchQueryFlow = viewModel.topicSearchQuery,
                topics = uiState.topicCatalogItems,
                isLoading = uiState.isTopicsLoading,
                isLoadingMore = uiState.isLoadingMoreTopics,
                hasMore = uiState.hasMoreTopics,
                error = uiState.topicsError,
                onSearchQueryChange = viewModel::onTopicSearchQueryChange,
                onSelectTopic = { topic ->
                    haptics.segmentTick()
                    viewModel.selectExploreTopic(topic)
                    viewModel.onTopicSearchQueryChange("")
                    showTopicPickerSheet = false
                },
                onSelectCustomSlug = { slug ->
                    haptics.segmentTick()
                    viewModel.selectCustomTopicSlug(slug)
                    viewModel.onTopicSearchQueryChange("")
                    showTopicPickerSheet = false
                },
                onLoadMore = viewModel::loadMoreTopics,
                onRetry = viewModel::retryTopics,
                onDismiss = {
                    viewModel.onTopicSearchQueryChange("")
                    showTopicPickerSheet = false
                },
            )
        }

        val activeDraft = saveSearchDraft
        if (activeDraft != null) {
            SaveSearchSheet(
                draft = activeDraft,
                onDismiss = { saveSearchDraft = null },
                onSave = { name, pinnedToHome ->
                    viewModel.saveSearch(
                        id = activeDraft.id,
                        name = name,
                        query = activeDraft.query,
                        scope = activeDraft.scope,
                        issuePrStateFilter = activeDraft.issuePrStateFilter,
                        issuePrSort = activeDraft.issuePrSort,
                        pinnedToHome = pinnedToHome,
                    ) { result ->
                        result
                            .onSuccess { saved ->
                                saveSearchDraft = null
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(
                                        resources.getString(R.string.search_saved_feedback, saved.name),
                                    )
                                }
                            }.onFailure {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(
                                        resources.getString(R.string.search_saved_error_generic),
                                    )
                                }
                            }
                    }
                },
                onDelete =
                    if (activeDraft.id > 0L) {
                        {
                            viewModel.deleteSavedSearch(activeDraft.id)
                            saveSearchDraft = null
                        }
                    } else {
                        null
                    },
            )
        }

        LitHubSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun SearchInputBarSection(
    queryFlow: StateFlow<String>,
    isFocused: Boolean,
    placeholder: String,
    focusRequester: FocusRequester,
    onQueryChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onSearchSubmit: () -> Unit,
    onSaveSearch: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val query by queryFlow.collectAsStateWithLifecycle()
    val parsedQuery = remember(query) { SearchQueryParser.parse(query) }
    SearchInputBar(
        query = query,
        parsedQuery = parsedQuery,
        isFocused = isFocused,
        placeholder = placeholder,
        focusRequester = focusRequester,
        onQueryChange = onQueryChange,
        onFocusChanged = onFocusChanged,
        onSearchSubmit = onSearchSubmit,
        onSaveSearch = { onSaveSearch(query) },
        onClear = onClear,
        modifier = modifier,
    )
}

@Composable
private fun SearchSuggestionsSection(
    queryFlow: StateFlow<String>,
    showSuggestions: Boolean,
    activeScope: SearchScope,
    recentRepoSlugs: List<String>,
    recentOwners: List<String>,
    reducedMotion: Boolean,
    onSelectSuggestion: (SearchSuggestionItem) -> Unit,
) {
    val query by queryFlow.collectAsStateWithLifecycle()
    val liveSuggestions =
        remember(query, activeScope, recentRepoSlugs, recentOwners) {
            SearchQueryParser.suggest(
                rawQuery = query,
                activeScope = activeScope,
                recentRepoSlugs = recentRepoSlugs,
                recentOwners = recentOwners,
            )
        }
    AnimatedVisibility(
        visible = showSuggestions && liveSuggestions.isNotEmpty(),
        enter = LitHubMotion.expandEnter(reducedMotion = reducedMotion),
        exit = LitHubMotion.collapseExit(reducedMotion = reducedMotion),
    ) {
        Column {
            Spacer(modifier = Modifier.height(8.dp))
            SearchSuggestionsStrip(
                suggestions = liveSuggestions,
                onSelectSuggestion = onSelectSuggestion,
            )
        }
    }
}

@Composable
private fun SearchQueryAuxStrips(
    queryFlow: StateFlow<String>,
    isSearchMode: Boolean,
    reducedMotion: Boolean,
    onRemoveQualifier: (ParsedSearchQualifier) -> Unit,
    onOpenRepo: (owner: String, name: String) -> Unit,
    onOpenUser: (String) -> Unit,
) {
    val query by queryFlow.collectAsStateWithLifecycle()
    val parsedQuery = remember(query) { SearchQueryParser.parse(query) }

    AnimatedVisibility(
        visible = isSearchMode && parsedQuery.qualifiers.isNotEmpty(),
        enter = LitHubMotion.expandEnter(reducedMotion = reducedMotion),
        exit = LitHubMotion.collapseExit(reducedMotion = reducedMotion),
    ) {
        Column {
            Spacer(modifier = Modifier.height(8.dp))
            ParsedQualifiersStrip(
                qualifiers = parsedQuery.qualifiers,
                onRemoveQualifier = onRemoveQualifier,
            )
        }
    }

    AnimatedVisibility(
        visible =
            isSearchMode &&
                (parsedQuery.directRepoTarget != null || parsedQuery.directUserTarget != null),
        enter = LitHubMotion.expandEnter(reducedMotion = reducedMotion),
        exit = LitHubMotion.collapseExit(reducedMotion = reducedMotion),
    ) {
        Column {
            Spacer(modifier = Modifier.height(8.dp))
            DirectJumpBanner(
                repoTarget = parsedQuery.directRepoTarget,
                userTarget = parsedQuery.directUserTarget,
                onOpenRepo = onOpenRepo,
                onOpenUser = onOpenUser,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
private fun ExploreTopicPickerSheetSection(
    selectedTopic: ExploreTopic?,
    topicSearchQueryFlow: StateFlow<String>,
    topics: ImmutableList<ExploreTopic>,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    error: GitHubError?,
    onSearchQueryChange: (String) -> Unit,
    onSelectTopic: (ExploreTopic?) -> Unit,
    onSelectCustomSlug: (String) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val topicSearchQuery by topicSearchQueryFlow.collectAsStateWithLifecycle()
    ExploreTopicPickerSheet(
        selectedTopic = selectedTopic,
        searchQuery = topicSearchQuery,
        topics = topics,
        isLoading = isLoading,
        isLoadingMore = isLoadingMore,
        hasMore = hasMore,
        error = error,
        onSearchQueryChange = onSearchQueryChange,
        onSelectTopic = onSelectTopic,
        onSelectCustomSlug = onSelectCustomSlug,
        onLoadMore = onLoadMore,
        onRetry = onRetry,
        onDismiss = onDismiss,
    )
}

@Composable
private fun rememberQualifierHighlightTransformation(
    parsedQuery: ParsedSearchQuery,
    qualifierColor: Color,
    qualifierBackground: Color,
): OutputTransformation =
    remember(parsedQuery, qualifierColor, qualifierBackground) {
        OutputTransformation {
            val text = asCharSequence().toString()
            if (parsedQuery.qualifiers.isNotEmpty() && text == parsedQuery.rawQuery) {
                for (q in parsedQuery.qualifiers) {
                    val start = q.startIndex.coerceIn(0, length)
                    val end = q.endIndex.coerceIn(start, length)
                    if (end > start) {
                        addStyle(
                            spanStyle =
                                SpanStyle(
                                    color = qualifierColor,
                                    background = qualifierBackground,
                                    fontWeight = FontWeight.Medium,
                                ),
                            start = start,
                            end = end,
                        )
                    }
                }
            }
        }
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchInputBar(
    query: String,
    parsedQuery: ParsedSearchQuery,
    isFocused: Boolean,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onSearchSubmit: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    onSaveSearch: (() -> Unit)? = null,
    focusRequester: FocusRequester = remember { FocusRequester() },
) {
    val extended = LitHubTheme.extendedColors
    val motionScheme = MaterialTheme.motionScheme
    val textFieldState = rememberTextFieldState(initialText = query)
    val currentQuery by rememberUpdatedState(query)
    val currentOnQueryChange by rememberUpdatedState(onQueryChange)
    LaunchedEffect(query) {
        if (textFieldState.text.toString() != query) {
            textFieldState.setTextAndPlaceCursorAtEnd(query)
        }
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { updated ->
            if (updated != currentQuery) {
                currentOnQueryChange(updated)
            }
        }
    }
    val outputTransformation =
        rememberQualifierHighlightTransformation(
            parsedQuery = parsedQuery,
            qualifierColor = MaterialTheme.colorScheme.primary,
            qualifierBackground = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        )
    val borderColor by animateColorAsState(
        targetValue =
            if (isFocused) {
                MaterialTheme.colorScheme.primary
            } else {
                extended.cardBorder
            },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "searchInputBorder",
    )
    val leadingIconTint by animateColorAsState(
        targetValue =
            if (isFocused) {
                MaterialTheme.colorScheme.primary
            } else {
                extended.textTertiary
            },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "searchInputIconTint",
    )
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        shape = LitHubControlShape,
        color = extended.surfaceInset,
        border = if (isFocused) BorderStroke(1.dp, borderColor) else null,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = LitHubIcons.Search,
                contentDescription = stringResource(R.string.search_cd),
                modifier = Modifier.size(19.dp),
                tint = leadingIconTint,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .padding(vertical = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = extended.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    state = textFieldState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle =
                        MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                    outputTransformation = outputTransformation,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    onKeyboardAction = KeyboardActionHandler { onSearchSubmit() },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .onFocusChanged { onFocusChanged(it.isFocused) },
                )
            }
            if (onSaveSearch != null) {
                AnimatedVisibility(
                    visible = query.isNotBlank(),
                    enter = LitHubMotion.scaleFadeEnter(),
                    exit = LitHubMotion.scaleFadeExit(),
                ) {
                    LitHubIconButton(
                        onClick = onSaveSearch,
                    ) {
                        Icon(
                            imageVector = LitHubIcons.StarOutline,
                            contentDescription = stringResource(R.string.search_save_cd),
                            modifier = Modifier.size(19.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = query.isNotEmpty(),
                enter = LitHubMotion.scaleFadeEnter(),
                exit = LitHubMotion.scaleFadeExit(),
            ) {
                LitHubIconButton(
                    onClick = onClear,
                ) {
                    Icon(
                        imageVector = LitHubIcons.Close,
                        contentDescription = stringResource(R.string.search_clear_cd),
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchSuggestionsStrip(
    suggestions: List<SearchSuggestionItem>,
    onSelectSuggestion: (SearchSuggestionItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(suggestions, key = { it.id }, contentType = { "search_suggestion" }) { suggestion ->
            LitHubTouchTarget(
                onClick = { onSelectSuggestion(suggestion) },
                role = Role.Button,
            ) {
                Surface(
                    shape = RoundedCornerShape(0.dp),
                    color =
                        if (suggestion.isQualifierKey) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            extended.cardSurface
                        },
                    border = null,
                    modifier = Modifier.height(34.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (suggestion.language != null) {
                            LitHubLanguageDot(language = suggestion.language, size = 8.dp)
                        }
                        Text(
                            text = suggestion.label,
                            style =
                                LitHubMonoMetaTextStyle.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color =
                                        if (suggestion.isQualifierKey) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                ),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ParsedQualifiersStrip(
    qualifiers: List<ParsedSearchQualifier>,
    onRemoveQualifier: (ParsedSearchQualifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(
            items = qualifiers,
            key = { "${it.startIndex}:${it.canonicalToken}" },
            contentType = { "parsed_qualifier" },
        ) { qualifier ->
            Box(
                contentAlignment = Alignment.CenterStart,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier =
                        Modifier
                            .padding(end = 12.dp)
                            .height(30.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp, end = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (qualifier.key == "language") {
                            LitHubLanguageDot(language = qualifier.value, size = 7.dp)
                            Spacer(modifier = Modifier.width(2.dp))
                        }
                        Text(
                            text = "${if (qualifier.negated) "-" else ""}${qualifier.key}:",
                            style =
                                LitHubMonoMetaTextStyle.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                ),
                            maxLines = 1,
                        )
                        Text(
                            text = qualifier.value,
                            style =
                                LitHubMonoMetaTextStyle.copy(
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                            maxLines = 1,
                        )
                    }
                }
                LitHubIconActionButton(
                    imageVector = LitHubIcons.Close,
                    contentDescription = stringResource(R.string.search_remove_cd, qualifier.canonicalToken),
                    onClick = { onRemoveQualifier(qualifier) },
                    iconSize = 13.dp,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }
        }
    }
}

@Composable
private fun DirectJumpBanner(
    repoTarget: Pair<String, String>?,
    userTarget: String?,
    onOpenRepo: (owner: String, name: String) -> Unit,
    onOpenUser: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val label =
        when {
            repoTarget != null ->
                stringResource(
                    R.string.search_jump_to_repo,
                    "${repoTarget.first}/${repoTarget.second}",
                )
            userTarget != null -> stringResource(R.string.search_jump_to_user, userTarget)
            else -> return
        }
    val icon = if (repoTarget != null) LitHubIcons.Folder else LitHubIcons.Person
    Surface(
        onClick = {
            if (repoTarget != null) {
                onOpenRepo(repoTarget.first, repoTarget.second)
            } else if (userTarget != null) {
                onOpenUser(userTarget)
            }
        },
        shape = RoundedCornerShape(0.dp),
        color = extended.cardSurface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(28.dp)
                        .background(
                            MaterialTheme.colorScheme.primaryContainer,
                            CircleShape,
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = label,
                style =
                    MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium,
                    ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = LitHubIcons.ArrowForward,
                contentDescription = stringResource(R.string.search_open_cd),
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private fun SearchScope.icon(): ImageVector =
    when (this) {
        SearchScope.REPOSITORIES -> LitHubIcons.Folder
        SearchScope.USERS -> LitHubIcons.Person
        SearchScope.ISSUES -> LitHubIcons.IssueOpened
        SearchScope.PULL_REQUESTS -> LitHubIcons.GitPullRequest
        SearchScope.CODE -> LitHubIcons.Code
        SearchScope.COMMITS -> LitHubIcons.Commit
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScopeFilterRow(
    activeScope: SearchScope,
    onSelectScope: (SearchScope) -> Unit,
    modifier: Modifier = Modifier,
) {
    val motionScheme = MaterialTheme.motionScheme
    val primaryColor = MaterialTheme.colorScheme.primary
    Column(modifier = modifier.fillMaxWidth()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(SearchScope.entries, key = { it.name }, contentType = { "search_scope" }) { scope ->
                val selected = scope == activeScope
                val contentColor by animateColorAsState(
                    targetValue =
                        if (selected) {
                            primaryColor
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    animationSpec = motionScheme.fastEffectsSpec(),
                    label = "scopeTabFg",
                )
                Row(
                    modifier =
                        Modifier
                            .heightIn(min = 40.dp)
                            .clickable { onSelectScope(scope) }
                            .drawBehind {
                                if (selected) {
                                    val indicatorHeight = 2.dp.toPx()
                                    drawRoundRect(
                                        color = primaryColor,
                                        topLeft = Offset(0f, size.height - indicatorHeight),
                                        size = Size(size.width, indicatorHeight),
                                        cornerRadius =
                                            CornerRadius(
                                                indicatorHeight / 2f,
                                                indicatorHeight / 2f,
                                            ),
                                    )
                                }
                            }.padding(horizontal = 2.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = scope.icon(),
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = contentColor,
                    )
                    Text(
                        text = scope.label,
                        style =
                            MaterialTheme.typography.labelLarge.copy(
                                fontSize = 14.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                        color = contentColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun RepoSortRow(
    activeSort: RepoSortOption,
    onSelectSort: (RepoSortOption) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.Sort,
                contentDescription = stringResource(R.string.search_sort_label),
                modifier = Modifier.size(15.dp),
                tint = extended.textTertiary,
            )
            Text(
                text = stringResource(R.string.search_sort_label),
                style = MaterialTheme.typography.labelMedium,
                color = extended.textTertiary,
            )
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(RepoSortOption.entries, key = { it.name }, contentType = { "repo_sort" }) { option ->
                val isSelected = option == activeSort
                LitHubFilterChip(
                    selected = isSelected,
                    onClick = { onSelectSort(option) },
                    label = {
                        Text(
                            text = option.label,
                            style =
                                MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                            maxLines = 1,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun UserFilterRow(
    organizationsOnly: Boolean,
    onToggleOrganizationsOnly: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.search_filter_label),
            style = MaterialTheme.typography.labelMedium,
            color = extended.textTertiary,
        )
        LitHubFilterChip(
            selected = organizationsOnly,
            onClick = onToggleOrganizationsOnly,
            leadingIcon = {
                Icon(
                    imageVector = LitHubIcons.Business,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
            },
            label = {
                Text(
                    text = stringResource(R.string.search_orgs_only),
                    style =
                        MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (organizationsOnly) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                    maxLines = 1,
                )
            },
        )
    }
}

@Composable
private fun IssuePrFilterAndSortSection(
    activeStateFilter: IssuePrStateFilter,
    activeSort: IssuePrSortOption,
    onSelectStateFilter: (IssuePrStateFilter) -> Unit,
    onSelectSort: (IssuePrSortOption) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(
            IssuePrStateFilter.entries,
            key = { "state:${it.name}" },
            contentType = { "issue_state_filter" },
        ) { filter ->
            val isSelected = filter == activeStateFilter
            LitHubFilterChip(
                selected = isSelected,
                onClick = { onSelectStateFilter(filter) },
                label = {
                    Text(
                        text = filter.label,
                        style =
                            MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                        maxLines = 1,
                    )
                },
            )
        }

        item(key = "issue-filter-divider", contentType = "divider") {
            Box(
                modifier =
                    Modifier
                        .padding(horizontal = 2.dp)
                        .width(1.dp)
                        .height(18.dp)
                        .background(extended.hairline),
            )
        }

        item(key = "issue-sort-label", contentType = "sort_label") {
            Icon(
                imageVector = LitHubIcons.Sort,
                contentDescription = stringResource(R.string.search_sort_label),
                modifier = Modifier.size(16.dp),
                tint = extended.textTertiary,
            )
        }

        items(
            IssuePrSortOption.entries,
            key = { "sort:${it.name}" },
            contentType = { "issue_sort" },
        ) { option ->
            val isSelected = option == activeSort
            LitHubFilterChip(
                selected = isSelected,
                onClick = { onSelectSort(option) },
                label = {
                    Text(
                        text = option.label,
                        style =
                            MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                        maxLines = 1,
                    )
                },
            )
        }
    }
}

@Composable
private fun topicAccentColor(topic: ExploreTopic): Color {
    val extended = LitHubTheme.extendedColors
    val primary = MaterialTheme.colorScheme.primary
    if (topic.language != null) {
        return LitHubLanguageColors.colorFor(topic.language)
    }
    return when (topic.id) {
        "android" -> extended.emerald
        "compose" -> primary
        "llm", "machine-learning" -> extended.purple
        "react" -> primary
        "cli" -> extended.emerald
        "devops" -> extended.amber
        "self-hosted" -> primary
        else -> primary
    }
}

private fun topicIcon(topic: ExploreTopic): ImageVector =
    when (topic.id) {
        "android" -> LitHubIcons.PlayCircle
        "compose" -> LitHubIcons.DataObject
        "llm", "machine-learning" -> LitHubIcons.WbSunny
        "react", "flutter" -> LitHubIcons.Language
        "cli" -> LitHubIcons.Code
        "devops" -> LitHubIcons.Sync
        "self-hosted" -> LitHubIcons.FolderOpen
        else -> LitHubIcons.LocalOffer
    }

private const val MAX_VISIBLE_SEARCH_HISTORY = 6

@Composable
internal fun SearchCancelAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LitHubTouchTarget(
        onClick = onClick,
        role = Role.Button,
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.search_action_cancel),
            style =
                MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Medium,
                ),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
internal fun SearchFocusPane(
    searchHistory: ImmutableList<SearchHistoryEntry>,
    activeScope: SearchScope,
    onSelectHistory: (SearchHistoryEntry) -> Unit,
    onRemoveHistory: (Long) -> Unit,
    onClearHistory: () -> Unit,
    onSelectQualifier: (String) -> Unit,
    modifier: Modifier = Modifier,
    savedSearches: ImmutableList<SavedSearch> = persistentListOf(),
    onSelectSavedSearch: (SavedSearch) -> Unit = {},
    onEditSavedSearch: (SavedSearch) -> Unit = {},
    onMoveSavedSearchUp: (Long) -> Unit = {},
    onMoveSavedSearchDown: (Long) -> Unit = {},
    onDeleteSavedSearch: (Long) -> Unit = {},
    onSaveHistory: ((SearchHistoryEntry) -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val visibleHistory = remember(searchHistory) { searchHistory.take(MAX_VISIBLE_SEARCH_HISTORY) }
    val shortOperators =
        remember {
            listOf(
                "@user" to "@",
                "#topic" to "#",
                ">1k" to ">1k ",
                "*.kt" to "*.",
                "r:" to "r:",
                "u:" to "u:",
                "l:" to "l:",
                "s:" to "s:",
                "by:" to "by:",
            )
        }
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (savedSearches.isNotEmpty()) {
            item(key = "focus-section-saved", contentType = "section-header") {
                LitHubSectionHeader(
                    title = stringResource(R.string.search_saved_searches),
                )
            }
            item(key = "focus-saved-card", contentType = "saved-list") {
                LitHubGroupedCard {
                    savedSearches.forEachIndexed { index, saved ->
                        SavedSearchFocusRow(
                            savedSearch = saved,
                            canMoveUp = index > 0,
                            canMoveDown = index < savedSearches.lastIndex,
                            onSelect = { onSelectSavedSearch(saved) },
                            onEdit = { onEditSavedSearch(saved) },
                            onMoveUp = { onMoveSavedSearchUp(saved.id) },
                            onMoveDown = { onMoveSavedSearchDown(saved.id) },
                            onDelete = { onDeleteSavedSearch(saved.id) },
                        )
                        if (index < savedSearches.lastIndex) {
                            LitHubHairlineDivider(startIndent = 46.dp, endIndent = 16.dp)
                        }
                    }
                }
            }
        }

        if (visibleHistory.isNotEmpty()) {
            item(key = "focus-section-recent", contentType = "section-header") {
                LitHubSectionHeader(
                    title = stringResource(R.string.search_recent_searches),
                    modifier = Modifier.padding(top = if (savedSearches.isNotEmpty()) 6.dp else 0.dp),
                    trailing = {
                        LitHubTouchTarget(
                            onClick = onClearHistory,
                            role = Role.Button,
                        ) {
                            Text(
                                text = stringResource(R.string.search_clear_all),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    },
                )
            }
            item(key = "focus-recent-card", contentType = "recent-list") {
                LitHubGroupedCard {
                    visibleHistory.forEachIndexed { _, entry ->
                        val scopeLabel =
                            remember(entry.scope) {
                                SearchScope.entries
                                    .firstOrNull { it.name.equals(entry.scope, ignoreCase = true) }
                                    ?.label
                            }
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectHistory(entry) }
                                    .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = LitHubIcons.History,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = extended.textTertiary,
                            )
                            Text(
                                text = entry.query,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (scopeLabel != null) {
                                Surface(
                                    shape = CircleShape,
                                    color = extended.surfaceInset,
                                ) {
                                    Text(
                                        text = scopeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                            if (onSaveHistory != null) {
                                LitHubIconButton(
                                    onClick = { onSaveHistory(entry) },
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.StarOutline,
                                        contentDescription =
                                            stringResource(
                                                R.string.search_save_history_cd,
                                                entry.query,
                                            ),
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            LitHubIconButton(
                                onClick = { onRemoveHistory(entry.id) },
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.Close,
                                    contentDescription = stringResource(R.string.search_remove_cd, entry.query),
                                    modifier = Modifier.size(16.dp),
                                    tint = extended.textTertiary,
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "focus-section-short-ops", contentType = "section-header") {
            LitHubSectionHeader(
                title = stringResource(R.string.search_quick_operators),
                modifier =
                    Modifier.padding(
                        top = if (savedSearches.isNotEmpty() || visibleHistory.isNotEmpty()) 6.dp else 0.dp,
                    ),
            )
        }

        item(key = "focus-short-ops-strip", contentType = "short-ops") {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    shortOperators,
                    key = { it.first },
                    contentType = { "short_operator" },
                ) { (label, insert) ->
                    LitHubTouchTarget(
                        onClick = { onSelectQualifier(insert) },
                        role = Role.Button,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(0.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style =
                                        LitHubMonoMetaTextStyle.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                        ),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "focus-section-qualifiers", contentType = "section-header") {
            LitHubSectionHeader(
                title = stringResource(R.string.search_syntax_title, activeScope.localizedLabel()),
                modifier = Modifier.padding(top = 6.dp),
                trailing = {
                    Text(
                        text = stringResource(R.string.search_no_colon_needed),
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.textTertiary,
                    )
                },
            )
        }

        item(key = "focus-syntax-card", contentType = "syntax-builders") {
            val specs =
                remember(activeScope) {
                    SearchQueryParser.qualifierSpecs
                        .sortedByDescending { activeScope in it.scopes }
                        .take(8)
                }
            LitHubGroupedCard {
                specs.forEachIndexed { index, spec ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { onSelectQualifier("${spec.canonicalKey}:") }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(0.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        ) {
                            Text(
                                text = "${spec.canonicalKey}:",
                                style =
                                    LitHubMonoMetaTextStyle.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    ),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            Text(
                                text = spec.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val shortHints =
                                remember(spec.canonicalKey) {
                                    when (spec.canonicalKey) {
                                        "user" -> "u:, @"
                                        "repo" -> "r:"
                                        "org" -> "o:"
                                        "language" -> "l:"
                                        "topic" -> "t:, #"
                                        "stars" -> "s:, >1k"
                                        "forks" -> "f:"
                                        "author" -> "by:"
                                        "label" -> "lbl:"
                                        "path" -> "p:"
                                        "extension" -> "ext:, e:, *.kt"
                                        else -> null
                                    }
                                }
                            Text(
                                text =
                                    buildString {
                                        append("e.g. ${spec.canonicalKey} ${spec.example}")
                                        if (shortHints != null) {
                                            append(" · $shortHints")
                                        }
                                    },
                                style =
                                    LitHubMonoMetaTextStyle.copy(
                                        fontSize = 11.5.sp,
                                        color = extended.textTertiary,
                                    ),
                                maxLines = 1,
                            )
                        }
                        Icon(
                            imageVector = LitHubIcons.Add,
                            contentDescription = stringResource(R.string.search_insert_operator_cd, spec.canonicalKey),
                            modifier = Modifier.size(16.dp),
                            tint = extended.textTertiary,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExploreTopicCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    accentColor: Color,
    language: String?,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val minimalistUi = LitHubTheme.zenMode.isMinimalistUiActive
    val motionScheme = MaterialTheme.motionScheme
    val containerColor by animateColorAsState(
        targetValue =
            if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                extended.cardSurface
            },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "topicCardBg",
    )
    val borderColor by animateColorAsState(
        targetValue =
            if (selected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else if (minimalistUi) {
                MaterialTheme.colorScheme.outlineVariant
            } else {
                extended.cardBorder
            },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "topicCardBorder",
    )
    val titleColor by animateColorAsState(
        targetValue =
            if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "topicCardTitle",
    )
    val subtitleColor by animateColorAsState(
        targetValue =
            if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
            } else {
                extended.textTertiary
            },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "topicCardSubtitle",
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(0.dp),
        color = containerColor,
        border = if (selected) BorderStroke(1.dp, borderColor) else null,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        modifier =
            modifier
                .widthIn(min = 126.dp, max = 158.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(26.dp)
                            .background(
                                color =
                                    if (minimalistUi && !selected) {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    } else {
                                        accentColor.copy(alpha = if (selected) 0.2f else 0.12f)
                                    },
                                shape = CircleShape,
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (language != null) {
                        LitHubLanguageDot(language = language, size = 10.dp)
                    } else {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint =
                                if (minimalistUi && !selected) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    accentColor
                                },
                        )
                    }
                }
                if (selected) {
                    Icon(
                        imageVector = LitHubIcons.CheckCircle,
                        contentDescription = stringResource(R.string.search_selected_cd),
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style =
                        MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun ExploreTopicPickerSheet(
    selectedTopic: ExploreTopic?,
    searchQuery: String,
    topics: ImmutableList<ExploreTopic>,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    error: GitHubError?,
    onSearchQueryChange: (String) -> Unit,
    onSelectTopic: (ExploreTopic?) -> Unit,
    onSelectCustomSlug: (String) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val trimmedQuery = searchQuery.trim()
    val customSlugCandidate =
        remember(trimmedQuery) {
            normalizeTopicSlug(trimmedQuery)
        }
    val hasExactSlugMatch =
        remember(topics, customSlugCandidate) {
            customSlugCandidate.isNotEmpty() && topics.any { it.id.equals(customSlugCandidate, ignoreCase = true) }
        }

    LitHubPredictiveBackContainer(
        enabled = true,
        onBack = onDismiss,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LitHubTopAppBar(
                        modifier = Modifier.statusBarsPadding(),
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = LitHubIcons.ArrowBack,
                                    contentDescription = stringResource(R.string.search_back_cd),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = {
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = stringResource(R.string.search_github_topics_title),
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
                                        if (trimmedQuery.isEmpty()) {
                                            "Browse featured or search any topic"
                                        } else {
                                            "Searching for \"$trimmedQuery\""
                                        },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        },
                        actions = {
                            if (selectedTopic != null) {
                                Text(
                                    text = stringResource(R.string.search_action_reset),
                                    style =
                                        MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.Medium,
                                        ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier =
                                        Modifier
                                            .padding(end = 8.dp)
                                            .clip(RoundedCornerShape(0.dp))
                                            .clickable { onSelectTopic(null) }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        },
                    )
                }
            },
        ) { innerPadding ->
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .navigationBarsPadding()
                        .imePadding(),
            ) {
                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(0.dp),
                    color = extended.surfaceInset,
                ) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = 12.dp,
                                    end = if (searchQuery.isNotEmpty()) 0.dp else 12.dp,
                                ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = LitHubIcons.Search,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                            tint = extended.textTertiary,
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.search_topics_placeholder),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = extended.textTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            val topicSearchState = rememberTextFieldState(initialText = searchQuery)
                            val currentSearchQuery by rememberUpdatedState(searchQuery)
                            val currentOnSearchQueryChange by rememberUpdatedState(onSearchQueryChange)
                            LaunchedEffect(searchQuery) {
                                if (topicSearchState.text.toString() != searchQuery) {
                                    topicSearchState.setTextAndPlaceCursorAtEnd(searchQuery)
                                }
                            }
                            LaunchedEffect(topicSearchState) {
                                snapshotFlow { topicSearchState.text.toString() }.collect { updated ->
                                    if (updated != currentSearchQuery) {
                                        currentOnSearchQueryChange(updated)
                                    }
                                }
                            }
                            BasicTextField(
                                state = topicSearchState,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                textStyle =
                                    MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                    ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            LitHubIconActionButton(
                                imageVector = LitHubIcons.Close,
                                contentDescription = stringResource(R.string.search_clear_topic_cd),
                                onClick = { onSearchQueryChange("") },
                                iconSize = 18.dp,
                                tint = extended.textTertiary,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                when {
                    isLoading && topics.isEmpty() -> {
                        LitHubListSkeleton(
                            itemCount = 6,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                        )
                    }
                    error != null && topics.isEmpty() -> {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(horizontal = 20.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = error.asString(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                onClick = onRetry,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = stringResource(R.string.search_action_retry),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                    else -> {
                        val topicsListState = rememberLazyListState()
                        val topicsPaginationState =
                            LitHubPaginationState(
                                hasMore = hasMore,
                                isLoading = isLoading,
                                isLoadingMore = isLoadingMore,
                                loadMoreError = error.takeIf { topics.isNotEmpty() },
                            )
                        LitHubPaginationEffect(
                            listState = topicsListState,
                            itemCount = topics.size,
                            state = topicsPaginationState,
                            onLoadMore = onLoadMore,
                        )
                        LazyColumn(
                            state = topicsListState,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                            contentPadding = PaddingValues(bottom = 16.dp),
                        ) {
                            if (trimmedQuery.isEmpty()) {
                                item(key = "sheet-header-featured") {
                                    LitHubSectionHeader(
                                        title = stringResource(R.string.search_featured_on_github),
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                    )
                                }
                            } else if (customSlugCandidate.isNotEmpty() && !hasExactSlugMatch) {
                                item(key = "sheet-custom-slug") {
                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .clickable { onSelectCustomSlug(customSlugCandidate) }
                                                .padding(horizontal = 20.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .size(30.dp)
                                                    .background(
                                                        MaterialTheme.colorScheme.primaryContainer,
                                                        CircleShape,
                                                    ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = LitHubIcons.LocalOffer,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text =
                                                    stringResource(
                                                        R.string.search_filter_by_topic,
                                                        customSlugCandidate,
                                                    ),
                                                style =
                                                    MaterialTheme.typography.bodyMedium.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            Text(
                                                text =
                                                    stringResource(
                                                        R.string.search_use_custom_topic,
                                                        customSlugCandidate,
                                                    ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = extended.textTertiary,
                                            )
                                        }
                                        Icon(
                                            imageVector = LitHubIcons.ArrowForward,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }

                            if (topics.isEmpty() && !isLoading) {
                                item(key = "sheet-empty") {
                                    Text(
                                        text =
                                            stringResource(
                                                R.string.search_no_curated_topics,
                                                trimmedQuery,
                                                customSlugCandidate,
                                            ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
                                    )
                                }
                            } else {
                                itemsIndexed(
                                    items = topics,
                                    key = { _, topic -> "sheet_topic:${topic.id}" },
                                    contentType = { _, _ -> "sheet_topic" },
                                ) { index, topic ->
                                    val selected = selectedTopic?.id == topic.id
                                    val accent = topicAccentColor(topic)
                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .background(
                                                    if (selected) {
                                                        MaterialTheme.colorScheme.primaryContainer
                                                            .copy(alpha = 0.45f)
                                                    } else {
                                                        Color.Transparent
                                                    },
                                                ).clickable { onSelectTopic(topic) }
                                                .padding(horizontal = 20.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .size(30.dp)
                                                    .background(accent.copy(alpha = 0.14f), CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (topic.language != null) {
                                                LitHubLanguageDot(language = topic.language, size = 10.dp)
                                            } else {
                                                Icon(
                                                    imageVector = topicIcon(topic),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp),
                                                    tint = accent,
                                                )
                                            }
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = topic.label,
                                                    style =
                                                        MaterialTheme.typography.bodyMedium.copy(
                                                            fontWeight = FontWeight.SemiBold,
                                                        ),
                                                    color =
                                                        if (selected) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurface
                                                        },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "#${topic.id}",
                                                    style =
                                                        LitHubMonoMetaTextStyle.copy(
                                                            fontSize = 11.sp,
                                                            color = extended.textTertiary,
                                                        ),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            if (topic.subtitle.isNotBlank() && topic.subtitle != "#${topic.id}") {
                                                Text(
                                                    text = topic.subtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        if (selected) {
                                            Icon(
                                                imageVector = LitHubIcons.CheckCircle,
                                                contentDescription = stringResource(R.string.search_selected_cd),
                                                modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                    if (index < topics.lastIndex) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                    }
                                }
                            }

                            litHubPaginationFooter(
                                state = topicsPaginationState,
                                onRetry = onRetry,
                                key = "sheet-load-more",
                                verticalPadding = 12.dp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreDiscoveryFeed(
    listState: LazyListState,
    featuredTopics: ImmutableList<ExploreTopic>,
    selectedTopic: ExploreTopic?,
    trendingSort: TrendingSortOption,
    trendingRepos: ImmutableList<RepoSummary>,
    trendingPagination: ScopePaginationState,
    isTrendingLoading: Boolean,
    trendingError: GitHubError?,
    onSelectTopic: (ExploreTopic?) -> Unit,
    onSelectTrendingSort: (TrendingSortOption) -> Unit,
    onOpenAllTopics: () -> Unit,
    onSearchTopic: (ExploreTopic) -> Unit,
    onOpenRepo: (owner: String, name: String) -> Unit,
    onUserClick: (String) -> Unit,
    onRetryTrending: () -> Unit,
    onLoadMoreTrending: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val trendingErrorText = trendingError?.asString()
    val railTopics =
        remember(featuredTopics, selectedTopic) {
            if (selectedTopic != null && featuredTopics.none { it.id == selectedTopic.id }) {
                listOf(selectedTopic) + featuredTopics
            } else {
                featuredTopics
            }
        }

    // 4 header items precede the trending repository rows.
    AutoPaginateEffect(
        listState = listState,
        itemCount = if (trendingRepos.isEmpty()) 0 else 4 + trendingRepos.size,
        pagination = trendingPagination,
        onLoadMore = onLoadMoreTrending,
    )

    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
    ) {
        item(key = "section-topics", contentType = "section-header") {
            LitHubSectionHeader(
                title = stringResource(R.string.search_topics_title),
                modifier =
                    Modifier
                        .padding(bottom = 10.dp)
                        .animateItem(),
                trailing = {
                    Row(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(0.dp))
                                .clickable(onClick = onOpenAllTopics)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.search_all_topics),
                            style =
                                MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                ),
                            color = primaryColor,
                        )
                        Icon(
                            imageVector = LitHubIcons.ChevronRight,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = primaryColor,
                        )
                    }
                },
            )
        }

        item(key = "topics-row", contentType = "topics-row") {
            LazyRow(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .animateItem(),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                item(key = "topic:all", contentType = "explore_topic") {
                    ExploreTopicCard(
                        title = stringResource(R.string.search_topic_all),
                        subtitle = stringResource(R.string.search_global_trending),
                        selected = selectedTopic == null,
                        accentColor = primaryColor,
                        language = null,
                        icon = LitHubIcons.Explore,
                        onClick = { onSelectTopic(null) },
                    )
                }
                items(
                    items = railTopics,
                    key = { "topic:${it.id}" },
                    contentType = { "explore_topic" },
                ) { topic ->
                    ExploreTopicCard(
                        title = topic.label,
                        subtitle = topic.subtitle,
                        selected = selectedTopic?.id == topic.id,
                        accentColor = topicAccentColor(topic),
                        language = topic.language,
                        icon = topicIcon(topic),
                        onClick = { onSelectTopic(topic) },
                    )
                }
            }
        }

        item(key = "section-trending", contentType = "section-header") {
            LitHubSectionHeader(
                title =
                    if (selectedTopic != null) {
                        "Trending · ${selectedTopic.label}"
                    } else {
                        "Trending Repositories"
                    },
                modifier =
                    Modifier
                        .padding(top = 6.dp, bottom = 10.dp)
                        .animateItem(),
                trailing =
                    if (selectedTopic != null) {
                        {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.search_action_reset),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier =
                                        Modifier
                                            .clip(RoundedCornerShape(0.dp))
                                            .clickable { onSelectTopic(null) }
                                            .padding(horizontal = 6.dp, vertical = 3.dp),
                                )
                                Surface(
                                    onClick = { onSearchTopic(selectedTopic) },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Text(
                                        text = stringResource(R.string.search_all_action),
                                        style =
                                            MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    } else {
                        null
                    },
            )
        }

        item(key = "trending-sort-row", contentType = "trending-sort") {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                        .animateItem(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrendingSortOption.entries.forEach { option ->
                    val isSelected = option == trendingSort
                    LitHubFilterChip(
                        selected = isSelected,
                        onClick = { onSelectTrendingSort(option) },
                        label = {
                            Text(
                                text = option.label,
                                style =
                                    MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                maxLines = 1,
                            )
                        },
                    )
                }
            }
        }

        val trendingSectionState =
            resolveLoadableSectionState(
                isLoading = isTrendingLoading,
                isEmpty = trendingRepos.isEmpty(),
                errorMessage = trendingErrorText,
            )

        if (trendingSectionState == LitHubLoadableSectionState.CONTENT_WITH_ERROR) {
            item(key = "trending-error-banner", contentType = "banner") {
                LitHubInlineStatusPill(
                    message = trendingErrorText.orEmpty(),
                    retryLabel = stringResource(R.string.search_action_retry),
                    onRetry = onRetryTrending,
                    modifier = Modifier.animateItem(),
                )
            }
        }

        when (trendingSectionState) {
            LitHubLoadableSectionState.LOADING -> {
                item(key = "trending-skeleton", contentType = "skeleton") {
                    LitHubListSkeleton(
                        itemCount = 5,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            LitHubLoadableSectionState.ERROR_EMPTY -> {
                item(key = "trending-error", contentType = "error") {
                    LitHubErrorState(
                        error = trendingError ?: GitHubError.Unknown,
                        title = stringResource(R.string.search_trending_error_title),
                        onRetry = onRetryTrending,
                        modifier =
                            Modifier
                                .padding(horizontal = 16.dp)
                                .animateItem(),
                    )
                }
            }
            LitHubLoadableSectionState.EMPTY -> {
                item(key = "trending-empty", contentType = "empty") {
                    LitHubEmptyState(
                        title =
                            if (selectedTopic != null) {
                                "No trending repos in ${selectedTopic.label}"
                            } else {
                                "No trending repositories yet"
                            },
                        subtitle =
                            if (selectedTopic != null) {
                                "Try another topic or search all repositories in ${selectedTopic.label}."
                            } else {
                                "Pick a topic above or type a query to search GitHub."
                            },
                        icon = LitHubIcons.Explore,
                        actionLabel =
                            if (selectedTopic != null) {
                                stringResource(R.string.search_topic_action, selectedTopic.label)
                            } else {
                                stringResource(R.string.search_action_refresh)
                            },
                        onAction = {
                            if (selectedTopic != null) {
                                onSearchTopic(selectedTopic)
                            } else {
                                onRetryTrending()
                            }
                        },
                        modifier =
                            Modifier
                                .padding(horizontal = 16.dp)
                                .animateItem(),
                    )
                }
            }
            LitHubLoadableSectionState.CONTENT,
            LitHubLoadableSectionState.CONTENT_WITH_ERROR,
            -> {
                itemsIndexed(
                    items = trendingRepos,
                    key = { _, repo -> "trending:${repo.id}" },
                    contentType = { _, _ -> "trending-repo-row" },
                ) { index, repo ->
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .animateItem(),
                    ) {
                        RepoResultCard(
                            repo = repo,
                            onClick = { onOpenRepo(repo.owner, repo.name) },
                            onOwnerClick = { onUserClick(repo.owner) },
                        )
                        if (index < trendingRepos.lastIndex) {
                            LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                        }
                    }
                }
                paginationFooterItem(
                    pagination = trendingPagination,
                    onLoadMore = onLoadMoreTrending,
                )
            }
        }
    }
}

internal fun SearchUiState.activeScopeIsEmpty(): Boolean =
    when (activeScope) {
        SearchScope.REPOSITORIES -> repos.isEmpty()
        SearchScope.USERS -> users.isEmpty()
        SearchScope.ISSUES -> issues.isEmpty()
        SearchScope.PULL_REQUESTS -> pullRequests.isEmpty()
        SearchScope.CODE -> codeMatches.isEmpty()
        SearchScope.COMMITS -> commits.isEmpty()
    }

@Composable
internal fun ActiveSearchResultsPane(
    uiState: SearchUiState,
    onRetry: () -> Unit,
    onClearQuery: () -> Unit,
    onSwitchScope: (SearchScope) -> Unit,
    onLoadMore: () -> Unit,
    onOpenRepo: (owner: String, name: String) -> Unit,
    onUserClick: (String) -> Unit,
    onIssueClick: (IssueSearchItem) -> Unit,
    onOpenPr: (repoFullName: String, number: Int) -> Unit,
    onOpenCodeFile: (owner: String, repo: String, path: String, lineNumber: Int?) -> Unit = { owner, repo, _, _ ->
        onOpenRepo(owner, repo)
    },
    onOpenCommit: (CommitSearchResult) -> Unit,
    onOpenCodeMatch: (CodeSearchMatch) -> Unit,
    modifier: Modifier = Modifier,
) {
    val motionScheme = MaterialTheme.motionScheme
    val searchErrorText = uiState.error?.asString()
    val sectionState =
        resolveLoadableSectionState(
            isLoading = uiState.isLoading,
            isEmpty = uiState.activeScopeIsEmpty(),
            errorMessage = searchErrorText,
        )

    when (sectionState) {
        LitHubLoadableSectionState.LOADING -> {
            Box(modifier = modifier) {
                LitHubListSkeleton(itemCount = 6)
            }
        }
        LitHubLoadableSectionState.ERROR_EMPTY -> {
            Box(modifier = modifier.padding(horizontal = 16.dp)) {
                LitHubErrorState(
                    error = uiState.error ?: GitHubError.Unknown,
                    title = stringResource(R.string.search_failed_title),
                    onRetry = onRetry,
                )
            }
        }
        LitHubLoadableSectionState.EMPTY,
        LitHubLoadableSectionState.CONTENT,
        LitHubLoadableSectionState.CONTENT_WITH_ERROR,
        -> {
            Column(modifier = modifier) {
                if (sectionState == LitHubLoadableSectionState.CONTENT_WITH_ERROR) {
                    LitHubInlineStatusPill(
                        message = searchErrorText.orEmpty(),
                        retryLabel = stringResource(R.string.search_action_retry),
                        onRetry = onRetry,
                    )
                }
                LitHubAnimatedContent(
                    targetState = uiState.activeScope,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    transitionSpec = { reducedMotion ->
                        val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                        LitHubMotion.tabSwitchTransform(direction = dir, reducedMotion = reducedMotion)
                    },
                    label = "searchScopeResults",
                ) { scope ->
                    val pagination = uiState.paginationByScope[scope] ?: ScopePaginationState()
                    when (scope) {
                        SearchScope.REPOSITORIES -> {
                            if (uiState.repos.isEmpty() && uiState.hasSearched) {
                                ScopeEmptyResult(
                                    scopeName = "repositories",
                                    query = uiState.lastExecutedQuery,
                                    onClearQuery = onClearQuery,
                                )
                            } else {
                                val listState = rememberLazyListState()
                                AutoPaginateEffect(
                                    listState = listState,
                                    itemCount = uiState.repos.size,
                                    pagination = pagination,
                                    onLoadMore = onLoadMore,
                                )
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                                ) {
                                    itemsIndexed(
                                        items = uiState.repos,
                                        key = { _, repo -> "repo:${repo.id}" },
                                        contentType = { _, _ -> "repo-row" },
                                    ) { index, repo ->
                                        Column(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .animateItem(),
                                        ) {
                                            RepoResultCard(
                                                repo = repo,
                                                onClick = { onOpenRepo(repo.owner, repo.name) },
                                                onOwnerClick = { onUserClick(repo.owner) },
                                            )
                                            if (index < uiState.repos.lastIndex) {
                                                LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                                            }
                                        }
                                    }
                                    paginationFooterItem(
                                        pagination = pagination,
                                        onLoadMore = onLoadMore,
                                    )
                                }
                            }
                        }
                        SearchScope.USERS -> {
                            if (uiState.users.isEmpty() && uiState.hasSearched) {
                                val parsedExecutedQuery =
                                    remember(uiState.lastExecutedQuery) {
                                        SearchQueryParser.parse(uiState.lastExecutedQuery)
                                    }
                                val scopedOwner =
                                    parsedExecutedQuery.qualifiers
                                        .firstOrNull { (it.key == "user" || it.key == "org") && !it.negated }
                                        ?.value
                                val suggestReposScope =
                                    scopedOwner != null && parsedExecutedQuery.freeText.isNotBlank()
                                ScopeEmptyResult(
                                    scopeName = if (uiState.organizationsOnly) "organizations" else "users",
                                    query = uiState.lastExecutedQuery,
                                    subtitleOverride =
                                        if (suggestReposScope) {
                                            "Looking for \"${parsedExecutedQuery.freeText}\" under $scopedOwner? " +
                                                "Try searching Repositories instead."
                                        } else {
                                            null
                                        },
                                    actionLabel =
                                        stringResource(
                                            if (suggestReposScope) {
                                                R.string.search_in_repos
                                            } else {
                                                R.string.search_clear_cd
                                            },
                                        ),
                                    onAction =
                                        if (suggestReposScope) {
                                            { onSwitchScope(SearchScope.REPOSITORIES) }
                                        } else {
                                            onClearQuery
                                        },
                                )
                            } else {
                                val listState = rememberLazyListState()
                                AutoPaginateEffect(
                                    listState = listState,
                                    itemCount = uiState.users.size,
                                    pagination = pagination,
                                    onLoadMore = onLoadMore,
                                )
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                                ) {
                                    itemsIndexed(
                                        items = uiState.users,
                                        key = { _, user -> "user:${user.login}" },
                                        contentType = { _, _ -> "user-row" },
                                    ) { index, user ->
                                        Column(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .animateItem(),
                                        ) {
                                            UserResultCard(
                                                user = user,
                                                onClick = { onUserClick(user.login) },
                                            )
                                            if (index < uiState.users.lastIndex) {
                                                LitHubHairlineDivider(startIndent = 68.dp, endIndent = 16.dp)
                                            }
                                        }
                                    }
                                    paginationFooterItem(
                                        pagination = pagination,
                                        onLoadMore = onLoadMore,
                                    )
                                }
                            }
                        }
                        SearchScope.ISSUES -> {
                            if (uiState.issues.isEmpty() && uiState.hasSearched) {
                                ScopeEmptyResult(
                                    scopeName = "issues",
                                    query = uiState.lastExecutedQuery,
                                    onClearQuery = onClearQuery,
                                )
                            } else {
                                val listState = rememberLazyListState()
                                AutoPaginateEffect(
                                    listState = listState,
                                    itemCount = uiState.issues.size,
                                    pagination = pagination,
                                    onLoadMore = onLoadMore,
                                )
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                                ) {
                                    itemsIndexed(
                                        items = uiState.issues,
                                        key = { _, issue -> issue.id },
                                        contentType = { _, _ -> "issue-row" },
                                    ) { index, issue ->
                                        Column(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .animateItem(),
                                        ) {
                                            IssueResultCard(
                                                issue = issue,
                                                onClick = { onIssueClick(issue) },
                                            )
                                            if (index < uiState.issues.lastIndex) {
                                                LitHubHairlineDivider(startIndent = 44.dp, endIndent = 16.dp)
                                            }
                                        }
                                    }
                                    paginationFooterItem(
                                        pagination = pagination,
                                        onLoadMore = onLoadMore,
                                    )
                                }
                            }
                        }
                        SearchScope.PULL_REQUESTS -> {
                            if (uiState.pullRequests.isEmpty() && uiState.hasSearched) {
                                ScopeEmptyResult(
                                    scopeName = "pull requests",
                                    query = uiState.lastExecutedQuery,
                                    onClearQuery = onClearQuery,
                                )
                            } else {
                                val listState = rememberLazyListState()
                                AutoPaginateEffect(
                                    listState = listState,
                                    itemCount = uiState.pullRequests.size,
                                    pagination = pagination,
                                    onLoadMore = onLoadMore,
                                )
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                                ) {
                                    itemsIndexed(
                                        items = uiState.pullRequests,
                                        key = { _, pr -> pr.id },
                                        contentType = { _, _ -> "pr-row" },
                                    ) { index, pr ->
                                        Column(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .animateItem(),
                                        ) {
                                            PrResultCard(
                                                pr = pr,
                                                onClick = { onOpenPr(pr.repoFullName, pr.number) },
                                            )
                                            if (index < uiState.pullRequests.lastIndex) {
                                                LitHubHairlineDivider(startIndent = 44.dp, endIndent = 16.dp)
                                            }
                                        }
                                    }
                                    paginationFooterItem(
                                        pagination = pagination,
                                        onLoadMore = onLoadMore,
                                    )
                                }
                            }
                        }
                        SearchScope.CODE -> {
                            if (uiState.codeMatches.isEmpty() && uiState.hasSearched) {
                                ScopeEmptyResult(
                                    scopeName = "code matches",
                                    query = uiState.lastExecutedQuery,
                                    onClearQuery = onClearQuery,
                                )
                            } else {
                                val listState = rememberLazyListState()
                                AutoPaginateEffect(
                                    listState = listState,
                                    itemCount = uiState.codeMatches.size,
                                    pagination = pagination,
                                    onLoadMore = onLoadMore,
                                )
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                                ) {
                                    itemsIndexed(
                                        items = uiState.codeMatches,
                                        key = { _, match -> match.id },
                                        contentType = { _, _ -> "code-row" },
                                    ) { index, match ->
                                        Column(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .animateItem(),
                                        ) {
                                            CodeMatchResultCard(
                                                match = match,
                                                onClick = { onOpenCodeMatch(match) },
                                            )
                                            if (index < uiState.codeMatches.lastIndex) {
                                                LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                                            }
                                        }
                                    }
                                    paginationFooterItem(
                                        pagination = pagination,
                                        onLoadMore = onLoadMore,
                                    )
                                }
                            }
                        }
                        SearchScope.COMMITS -> {
                            if (uiState.commits.isEmpty() && uiState.hasSearched) {
                                ScopeEmptyResult(
                                    scopeName = "commits",
                                    query = uiState.lastExecutedQuery,
                                    onClearQuery = onClearQuery,
                                )
                            } else {
                                val listState = rememberLazyListState()
                                AutoPaginateEffect(
                                    listState = listState,
                                    itemCount = uiState.commits.size,
                                    pagination = pagination,
                                    onLoadMore = onLoadMore,
                                )
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                                ) {
                                    itemsIndexed(
                                        items = uiState.commits,
                                        key = { _, commit -> "commit:${commit.repoFullName}@${commit.sha}" },
                                        contentType = { _, _ -> "commit-row" },
                                    ) { index, commit ->
                                        Column(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .animateItem(),
                                        ) {
                                            CommitResultCard(
                                                commit = commit,
                                                onClick = { onOpenCommit(commit) },
                                            )
                                            if (index < uiState.commits.lastIndex) {
                                                LitHubHairlineDivider(startIndent = 44.dp, endIndent = 16.dp)
                                            }
                                        }
                                    }
                                    paginationFooterItem(
                                        pagination = pagination,
                                        onLoadMore = onLoadMore,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RepoResultCard(
    repo: RepoSummary,
    onClick: () -> Unit,
    onOwnerClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background),
    ) {
        LitHubRepoRow(
            owner = repo.owner,
            name = repo.name,
            ownerAvatarUrl = repo.ownerAvatarUrl,
            description = repo.description,
            language = repo.primaryLanguage,
            starsCount = repo.starsCount,
            forksCount = repo.forksCount,
            updatedAt = repo.updatedAtRelative,
            onClick = onClick,
            onOwnerClick = onOwnerClick,
        )
    }
}

@Composable
private fun UserResultCard(
    user: UserSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val badgeLabel =
        remember(user.type) {
            if (user.type.equals("Organization", ignoreCase = true)) "Organization" else "User"
        }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LitHubAvatar(
            avatarUrl = user.avatarUrl,
            fallbackName = user.login,
            size = 40.dp,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "@${user.login}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!LitHubTheme.zenMode.isMinimalistUiActive || user.type.equals("Organization", ignoreCase = true)) {
                    Box(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(0.dp))
                                .background(extended.surfaceInset)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = badgeLabel,
                            style =
                                MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.1.sp,
                                ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
            val secondaryText = user.name.ifBlank { user.bio }
            if (secondaryText.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun IssueResultCard(
    issue: IssueSearchItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val relativeTime = rememberFormattedRelativeTime(issue.updatedAt)
    val repoMeta =
        remember(issue.repoFullName, issue.number) {
            listOfNotNull(
                issue.repoFullName.takeIf { it.isNotBlank() },
                "#${issue.number}",
            ).joinToString(" · ")
        }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = LitHubIcons.IssueOpened,
            contentDescription =
                stringResource(
                    if (issue.isOpen) R.string.search_open_issue_cd else R.string.search_closed_issue_cd,
                ),
            modifier =
                Modifier
                    .padding(top = 2.dp)
                    .size(18.dp),
            tint = if (issue.isOpen) extended.emerald else extended.purple,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = repoMeta,
                    style = LitHubMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (relativeTime.isNotBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = relativeTime,
                        style = LitHubMetaTextStyle,
                        color = extended.textTertiary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = issue.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (issue.labels.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    issue.labels.take(3).forEach { label ->
                        LitHubLabelChip(
                            name = label.name,
                            colorHex = label.colorHex,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrResultCard(
    pr: PrSearchItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val relativeTime = rememberFormattedRelativeTime(pr.updatedAt)
    val repoMeta =
        remember(pr.repoFullName, pr.number) {
            listOfNotNull(
                pr.repoFullName.takeIf { it.isNotBlank() },
                "#${pr.number}",
            ).joinToString(" · ")
        }
    val (statusLabel, statusTone, iconTint) =
        when {
            pr.isDraft -> Triple("Draft", LitHubStatusTone.DRAFT, extended.textTertiary)
            pr.isOpen -> Triple("Open", LitHubStatusTone.OPEN, extended.emerald)
            else -> Triple("Closed", LitHubStatusTone.MERGED, extended.purple)
        }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = LitHubIcons.GitPullRequest,
            contentDescription = statusLabel,
            modifier =
                Modifier
                    .padding(top = 2.dp)
                    .size(18.dp),
            tint = iconTint,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = repoMeta,
                    style = LitHubMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (relativeTime.isNotBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = relativeTime,
                        style = LitHubMetaTextStyle,
                        color = extended.textTertiary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = pr.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LitHubStatusPill(label = statusLabel, tone = statusTone)
                pr.labels.take(2).forEach { label ->
                    LitHubLabelChip(
                        name = label.name,
                        colorHex = label.colorHex,
                    )
                }
            }
        }
    }
}

@Composable
private fun CodeMatchResultCard(
    match: CodeSearchMatch,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = LitHubIcons.Code,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = match.filePath,
                style =
                    LitHubMonoMetaTextStyle.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(0.dp))
                    .background(extended.surfaceInset)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
        ) {
            Text(
                text = match.repoFullName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (match.matchedLine.isNotBlank() && match.matchedLine != match.filePath) {
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(0.dp))
                        .background(extended.surfaceInset)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Text(
                    text = match.matchedLine,
                    style = LitHubCodeTextStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CommitResultCard(
    commit: CommitSearchResult,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val relativeTime = rememberFormattedRelativeTime(commit.committedAt)
    val headline =
        remember(commit.message, commit.sha) {
            commit.messageHeadline.ifBlank {
                commit.message.trim().ifBlank { "Commit ${commit.shortSha}" }
            }
        }
    val authorDisplay =
        remember(commit.authorLogin, commit.authorName) {
            commit.authorLogin.ifBlank { commit.authorName }
        }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = LitHubIcons.Commit,
            contentDescription = stringResource(R.string.search_commit_cd),
            modifier =
                Modifier
                    .padding(top = 2.dp)
                    .size(18.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = commit.repoFullName,
                    style = LitHubMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (relativeTime.isNotBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = relativeTime,
                        style = LitHubMetaTextStyle,
                        color = extended.textTertiary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = headline,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(0.dp))
                            .background(Color.Black.copy(alpha = if (extended.isDark) 0.28f else 0.05f))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = commit.shortSha,
                        style = LitHubInlineCodeTextStyle,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                        maxLines = 1,
                    )
                }
                if (authorDisplay.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        LitHubAvatar(
                            avatarUrl = commit.authorAvatarUrl,
                            fallbackName = authorDisplay,
                            size = 16.dp,
                        )
                        Text(
                            text = authorDisplay,
                            style = LitHubMetaTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoPaginateEffect(
    listState: LazyListState,
    itemCount: Int,
    pagination: ScopePaginationState,
    onLoadMore: () -> Unit,
) {
    LitHubPaginationEffect(
        listState = listState,
        itemCount = itemCount,
        state =
            LitHubPaginationState(
                hasMore = pagination.hasNextPage,
                isLoadingMore = pagination.isLoadingMore,
                loadMoreError = pagination.loadMoreError,
            ),
        onLoadMore = onLoadMore,
        prefetchDistance = 3,
    )
}

internal fun LazyListScope.paginationFooterItem(
    pagination: ScopePaginationState,
    onLoadMore: () -> Unit,
) {
    litHubPaginationFooter(
        state =
            LitHubPaginationState(
                hasMore = pagination.hasNextPage,
                isLoadingMore = pagination.isLoadingMore,
                loadMoreError = pagination.loadMoreError,
            ),
        onRetry = onLoadMore,
        key = "pagination-footer",
        contentType = "pagination-footer",
    )
}

@Composable
private fun ScopeEmptyResult(
    scopeName: String,
    query: String,
    onClearQuery: () -> Unit = {},
    subtitleOverride: String? = null,
    actionLabel: String = "Clear search",
    onAction: () -> Unit = onClearQuery,
) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp),
    ) {
        LitHubEmptyState(
            title = stringResource(R.string.search_no_results_title, scopeName),
            subtitle =
                subtitleOverride
                    ?: "No results matched \"${query.trim()}\". Try another keyword or switch scopes.",
            icon = LitHubIcons.Search,
            actionLabel = actionLabel,
            onAction = onAction,
        )
    }
}

private data class SaveSearchDraft(
    val id: Long,
    val initialName: String,
    val query: String,
    val scope: SearchScope,
    val issuePrStateFilter: IssuePrStateFilter?,
    val issuePrSort: IssuePrSortOption?,
    val initialPinnedToHome: Boolean,
)

private fun searchScopeIcon(scope: SearchScope): ImageVector =
    when (scope) {
        SearchScope.REPOSITORIES -> LitHubIcons.Folder
        SearchScope.USERS -> LitHubIcons.Person
        SearchScope.ISSUES -> LitHubIcons.IssueOpened
        SearchScope.PULL_REQUESTS -> LitHubIcons.GitPullRequest
        SearchScope.CODE -> LitHubIcons.Code
        SearchScope.COMMITS -> LitHubIcons.Commit
    }

@Composable
private fun SavedSearchFocusRow(
    savedSearch: SavedSearch,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onSelect)
                .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = searchScopeIcon(savedSearch.scope),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = savedSearch.name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (savedSearch.pinnedToHome) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = stringResource(R.string.search_saved_pinned_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Text(
                text = savedSearch.query,
                style = LitHubMetaTextStyle,
                color = extended.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (canMoveUp) {
            LitHubIconButton(onClick = onMoveUp) {
                Icon(
                    imageVector = LitHubIcons.KeyboardArrowUp,
                    contentDescription = stringResource(R.string.search_saved_move_up_cd, savedSearch.name),
                    modifier = Modifier.size(18.dp),
                    tint = extended.textTertiary,
                )
            }
        }
        if (canMoveDown) {
            LitHubIconButton(onClick = onMoveDown) {
                Icon(
                    imageVector = LitHubIcons.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.search_saved_move_down_cd, savedSearch.name),
                    modifier = Modifier.size(18.dp),
                    tint = extended.textTertiary,
                )
            }
        }
        LitHubIconButton(onClick = onEdit) {
            Icon(
                imageVector = LitHubIcons.Edit,
                contentDescription = stringResource(R.string.search_saved_edit_cd, savedSearch.name),
                modifier = Modifier.size(16.dp),
                tint = extended.textTertiary,
            )
        }
        LitHubIconButton(onClick = onDelete) {
            Icon(
                imageVector = LitHubIcons.DeleteOutline,
                contentDescription = stringResource(R.string.search_saved_delete_cd, savedSearch.name),
                modifier = Modifier.size(16.dp),
                tint = extended.textTertiary,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SaveSearchSheet(
    draft: SaveSearchDraft,
    onDismiss: () -> Unit,
    onSave: (name: String, pinnedToHome: Boolean) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val extended = LitHubTheme.extendedColors
    val sheetState =
        rememberBottomSheetState(
            SheetValue.Hidden,
            setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    var name by remember(draft.id, draft.initialName) { mutableStateOf(draft.initialName) }
    var pinnedToHome by remember(draft.id, draft.initialPinnedToHome) { mutableStateOf(draft.initialPinnedToHome) }
    var showEmptyNameError by remember(draft.id) { mutableStateOf(false) }

    val normalizedName = SavedSearch.normalizeName(name)
    val canSave = normalizedName.isNotEmpty() && normalizedName.length <= SavedSearch.MAX_NAME_LENGTH

    LitHubModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text =
                    stringResource(
                        if (draft.id > 0L) R.string.search_edit_sheet_title else R.string.search_save_sheet_title,
                    ),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )

            LitHubOutlinedTextField(
                value = name,
                onValueChange = { updated ->
                    name = updated.take(SavedSearch.MAX_NAME_LENGTH)
                    if (showEmptyNameError && name.isNotBlank()) {
                        showEmptyNameError = false
                    }
                },
                label = { Text(stringResource(R.string.search_save_name_label)) },
                placeholder = { Text(stringResource(R.string.search_save_name_placeholder)) },
                singleLine = true,
                isError = showEmptyNameError,
                supportingText = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text =
                                if (showEmptyNameError) {
                                    stringResource(R.string.search_saved_error_empty_name)
                                } else {
                                    ""
                                },
                            color = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text =
                                stringResource(
                                    R.string.search_save_name_counter,
                                    normalizedName.length,
                                    SavedSearch.MAX_NAME_LENGTH,
                                ),
                            color = extended.textTertiary,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Surface(
                shape = LitHubControlShape,
                color = extended.surfaceInset,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.search_save_query_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.textTertiary,
                    )
                    Text(
                        text = draft.query,
                        style = LitHubInlineCodeTextStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { pinnedToHome = !pinnedToHome }
                        .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.search_save_pin_to_today),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.search_save_pin_to_today_desc),
                        style = LitHubMetaTextStyle,
                        color = extended.textTertiary,
                    )
                }
                Switch(
                    checked = pinnedToHome,
                    onCheckedChange = { pinnedToHome = it },
                )
            }

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(
                            text = stringResource(R.string.search_action_delete),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.search_action_cancel))
                }
                Button(
                    onClick = {
                        if (canSave) {
                            onSave(normalizedName, pinnedToHome)
                        } else {
                            showEmptyNameError = true
                        }
                    },
                ) {
                    Text(text = stringResource(R.string.search_action_save))
                }
            }
        }
    }
}

@Composable
private fun SearchScope.localizedLabel(): String =
    when (this) {
        SearchScope.REPOSITORIES -> stringResource(R.string.search_scope_repos)
        SearchScope.USERS -> stringResource(R.string.search_scope_users)
        SearchScope.ISSUES -> stringResource(R.string.search_scope_issues)
        SearchScope.PULL_REQUESTS -> stringResource(R.string.search_scope_prs)
        SearchScope.CODE -> stringResource(R.string.search_scope_code)
        SearchScope.COMMITS -> stringResource(R.string.search_scope_commits)
    }
