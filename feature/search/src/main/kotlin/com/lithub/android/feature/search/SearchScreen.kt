package com.lithub.android.feature.search

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubLabelChip
import com.lithub.android.core.designsystem.component.LitHubLanguageDot
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubRepoRow
import com.lithub.android.core.designsystem.component.LitHubScreenHeader
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.component.LitHubStatusPill
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.CommitSearchResult
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.SearchHistoryEntry
import com.lithub.android.core.model.UserSummary
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private val EXPLORE_TOPICS = listOf(
    ExploreTopic("Kotlin", language = "Kotlin"),
    ExploreTopic("Android", language = null),
    ExploreTopic("Compose", language = null),
    ExploreTopic("Rust", language = "Rust"),
    ExploreTopic("TypeScript", language = "TypeScript"),
    ExploreTopic("LLM", language = null),
)

private data class ExploreTopic(
    val label: String,
    val language: String?,
)

@Composable
fun SearchScreen(
    onOpenRepo: (owner: String, name: String) -> Unit = { _, _ -> },
    onOpenPr: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    onUserClick: (String) -> Unit = {},
    onIssueClick: (owner: String, repo: String, number: Int) -> Unit = { _, _, _ -> },
    onOpenCommit: ((owner: String, repo: String, sha: String) -> Unit)? = null,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    SearchCodeScreen(
        onOpenRepo = onOpenRepo,
        onOpenPr = onOpenPr,
        onUserClick = onUserClick,
        onIssueClick = onIssueClick,
        onOpenCommit = onOpenCommit,
        modifier = modifier,
        viewModel = viewModel,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SearchCodeScreen(
    onOpenRepo: (owner: String, name: String) -> Unit = { _, _ -> },
    onOpenPr: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    onUserClick: (String) -> Unit = {},
    onIssueClick: (owner: String, repo: String, number: Int) -> Unit = { _, _, _ -> },
    onOpenCommit: ((owner: String, repo: String, sha: String) -> Unit)? = null,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val motionScheme = MaterialTheme.motionScheme
    var isSearchFocused by remember { mutableStateOf(false) }

    val dismissKeyboard: () -> Unit = {
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    val scrollDismissKeyboardConnection = remember(focusManager, keyboardController) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y != 0f && isSearchFocused) {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                }
                return Offset.Zero
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            LitHubScreenHeader(title = "Explore")

            Spacer(modifier = Modifier.height(4.dp))

            SearchInputBar(
                query = uiState.query,
                placeholder = uiState.activeScope.placeholder,
                onQueryChange = viewModel::onQueryChange,
                onFocusChanged = { isSearchFocused = it },
                onSearchSubmit = {
                    dismissKeyboard()
                    viewModel.submitQuery(uiState.query)
                },
                onClear = viewModel::clearQuery,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            Spacer(modifier = Modifier.height(6.dp))

            ScopeFilterRow(
                activeScope = uiState.activeScope,
                onSelectScope = viewModel::selectScope,
            )

            AnimatedVisibility(
                visible = uiState.query.isNotBlank() && uiState.activeScope == SearchScope.REPOSITORIES,
                enter = LitHubMotion.expandEnter(),
                exit = LitHubMotion.collapseExit(),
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
                visible = uiState.query.isNotBlank() && uiState.activeScope == SearchScope.USERS,
                enter = LitHubMotion.expandEnter(),
                exit = LitHubMotion.collapseExit(),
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
                visible = uiState.query.isNotBlank() &&
                    (uiState.activeScope == SearchScope.ISSUES || uiState.activeScope == SearchScope.PULL_REQUESTS),
                enter = LitHubMotion.expandEnter(),
                exit = LitHubMotion.collapseExit(),
            ) {
                Column {
                    Spacer(modifier = Modifier.height(10.dp))
                    IssuePrFilterAndSortSection(
                        activeStateFilter = uiState.issuePrStateFilter,
                        activeSort = uiState.issuePrSort,
                        onSelectStateFilter = viewModel::selectIssuePrStateFilter,
                        onSelectSort = viewModel::selectIssuePrSort,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val isPullRefreshing = if (uiState.query.isBlank()) {
                uiState.isTrendingLoading && uiState.trendingRepos.isNotEmpty()
            } else {
                uiState.isLoading && uiState.hasSearched
            }

            PullToRefreshBox(
                isRefreshing = isPullRefreshing,
                onRefresh = {
                    if (uiState.query.isBlank()) {
                        viewModel.retryTrending()
                    } else {
                        viewModel.retrySearch()
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .nestedScroll(scrollDismissKeyboardConnection),
            ) {
                if (uiState.query.isBlank()) {
                    ExploreDiscoveryFeed(
                        searchHistory = uiState.searchHistory,
                        trendingRepos = uiState.trendingRepos,
                        isTrendingLoading = uiState.isTrendingLoading,
                        trendingError = uiState.trendingError,
                        onSelectHistory = { entry ->
                            dismissKeyboard()
                            viewModel.selectHistoryEntry(entry)
                        },
                        onRemoveHistory = viewModel::deleteSearchHistory,
                        onClearHistory = viewModel::clearSearchHistory,
                        onSelectTopic = { topic ->
                            dismissKeyboard()
                            viewModel.submitQuery(topic, forceReposScope = true)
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
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    ActiveSearchResultsPane(
                        uiState = uiState,
                        onRetry = viewModel::retrySearch,
                        onClearQuery = viewModel::clearQuery,
                        onLoadMore = viewModel::loadNextPage,
                        onOpenRepo = { owner, name ->
                            dismissKeyboard()
                            onOpenRepo(owner, name)
                        },
                        onUserClick = { login ->
                            dismissKeyboard()
                            onUserClick(login)
                        },
                        onIssueClick = { issue ->
                            dismissKeyboard()
                            if (issue.owner.isNotBlank() && issue.repo.isNotBlank()) {
                                onIssueClick(issue.owner, issue.repo, issue.number)
                            } else {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Unable to open issue #${issue.number}")
                                }
                            }
                        },
                        onOpenPr = { repoFullName, number ->
                            dismissKeyboard()
                            onOpenPr(repoFullName, number)
                        },
                        onOpenCommit = { commit ->
                            dismissKeyboard()
                            val parts = commit.repoFullName.split("/")
                            if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                                if (onOpenCommit != null) {
                                    onOpenCommit(parts[0], parts[1], commit.sha)
                                } else {
                                    onOpenRepo(parts[0], parts[1])
                                }
                            } else {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Unable to open commit ${commit.shortSha}")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) { data ->
            LitHubSnackbar(snackbarData = data)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchInputBar(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onSearchSubmit: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val motionScheme = MaterialTheme.motionScheme
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp),
        shape = RoundedCornerShape(8.dp),
        color = extended.surfaceInset,
        border = null,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = LitHubIcons.Search,
                contentDescription = "Search",
                modifier = Modifier.size(20.dp),
                tint = extended.textTertiary,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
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
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { onFocusChanged(it.isFocused) },
                )
            }
            AnimatedVisibility(
                visible = query.isNotEmpty(),
                enter = fadeIn(motionScheme.fastEffectsSpec()) + scaleIn(animationSpec = motionScheme.fastSpatialSpec()),
                exit = fadeOut(motionScheme.fastEffectsSpec()) + scaleOut(animationSpec = motionScheme.fastSpatialSpec()),
            ) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.Close,
                        contentDescription = "Clear search",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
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
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(SearchScope.entries, key = { it.name }, contentType = { "search_scope" }) { scope ->
                val selected = scope == activeScope
                val contentColor by animateColorAsState(
                    targetValue = if (selected) {
                        primaryColor
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = motionScheme.fastEffectsSpec(),
                    label = "scopeTabFg",
                )
                Box(
                    modifier = Modifier
                        .clickable { onSelectScope(scope) }
                        .drawBehind {
                            if (selected) {
                                val indicatorHeight = 2.dp.toPx()
                                drawRoundRect(
                                    color = primaryColor,
                                    topLeft = Offset(0f, size.height - indicatorHeight),
                                    size = Size(size.width, indicatorHeight),
                                    cornerRadius = CornerRadius(
                                        indicatorHeight / 2f,
                                        indicatorHeight / 2f,
                                    ),
                                )
                            }
                        }
                        .padding(horizontal = 2.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = scope.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = contentColor,
                        maxLines = 1,
                    )
                }
            }
        }
        LitHubHairlineDivider()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RepoSortRow(
    activeSort: RepoSortOption,
    onSelectSort: (RepoSortOption) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val motionScheme = MaterialTheme.motionScheme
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
                contentDescription = "Sort",
                modifier = Modifier.size(15.dp),
                tint = extended.textTertiary,
            )
            Text(
                text = "Sort",
                style = MaterialTheme.typography.labelMedium,
                color = extended.textTertiary,
            )
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(RepoSortOption.entries, key = { it.name }, contentType = { "repo_sort" }) { option ->
                val selected = option == activeSort
                val bg by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        extended.surfaceInset
                    },
                    animationSpec = motionScheme.fastEffectsSpec(),
                    label = "sortPillBg",
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = motionScheme.fastEffectsSpec(),
                    label = "sortPillFg",
                )
                Surface(
                    onClick = { onSelectSort(option) },
                    shape = RoundedCornerShape(4.dp),
                    color = bg,
                    border = null,
                    modifier = Modifier.height(28.dp),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = fg,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UserFilterRow(
    organizationsOnly: Boolean,
    onToggleOrganizationsOnly: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val motionScheme = MaterialTheme.motionScheme
    val bg by animateColorAsState(
        targetValue = if (organizationsOnly) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            extended.surfaceInset
        },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "orgFilterBg",
    )
    val fg by animateColorAsState(
        targetValue = if (organizationsOnly) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "orgFilterFg",
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Filter",
            style = MaterialTheme.typography.labelMedium,
            color = extended.textTertiary,
        )
        Surface(
            onClick = onToggleOrganizationsOnly,
            shape = RoundedCornerShape(4.dp),
            color = bg,
            border = null,
            modifier = Modifier.height(28.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = LitHubIcons.Business,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = fg,
                )
                Text(
                    text = "Organizations only",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (organizationsOnly) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = fg,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun IssuePrFilterAndSortSection(
    activeStateFilter: IssuePrStateFilter,
    activeSort: IssuePrSortOption,
    onSelectStateFilter: (IssuePrStateFilter) -> Unit,
    onSelectSort: (IssuePrSortOption) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val motionScheme = MaterialTheme.motionScheme

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "State",
                style = MaterialTheme.typography.labelMedium,
                color = extended.textTertiary,
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(
                    IssuePrStateFilter.entries,
                    key = { it.name },
                    contentType = { "issue_state_filter" },
                ) { filter ->
                    val selected = filter == activeStateFilter
                    val bg by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            extended.surfaceInset
                        },
                        animationSpec = motionScheme.fastEffectsSpec(),
                        label = "issueStateBg",
                    )
                    val fg by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = motionScheme.fastEffectsSpec(),
                        label = "issueStateFg",
                    )
                    Surface(
                        onClick = { onSelectStateFilter(filter) },
                        shape = RoundedCornerShape(4.dp),
                        color = bg,
                        border = null,
                        modifier = Modifier.height(28.dp),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = fg,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = LitHubIcons.Sort,
                    contentDescription = "Sort",
                    modifier = Modifier.size(15.dp),
                    tint = extended.textTertiary,
                )
                Text(
                    text = "Sort",
                    style = MaterialTheme.typography.labelMedium,
                    color = extended.textTertiary,
                )
            }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(
                    IssuePrSortOption.entries,
                    key = { it.name },
                    contentType = { "issue_sort" },
                ) { option ->
                    val selected = option == activeSort
                    val bg by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            extended.surfaceInset
                        },
                        animationSpec = motionScheme.fastEffectsSpec(),
                        label = "issueSortBg",
                    )
                    val fg by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = motionScheme.fastEffectsSpec(),
                        label = "issueSortFg",
                    )
                    Surface(
                        onClick = { onSelectSort(option) },
                        shape = RoundedCornerShape(4.dp),
                        color = bg,
                        border = null,
                        modifier = Modifier.height(28.dp),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = fg,
                                maxLines = 1,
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
    searchHistory: ImmutableList<SearchHistoryEntry>,
    trendingRepos: ImmutableList<RepoSummary>,
    isTrendingLoading: Boolean,
    trendingError: String?,
    onSelectHistory: (SearchHistoryEntry) -> Unit,
    onRemoveHistory: (Long) -> Unit,
    onClearHistory: () -> Unit,
    onSelectTopic: (String) -> Unit,
    onOpenRepo: (owner: String, name: String) -> Unit,
    onUserClick: (String) -> Unit,
    onRetryTrending: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (searchHistory.isNotEmpty()) {
            item(key = "section-recent", contentType = "section-header") {
                LitHubSectionHeader(
                    title = "Recent Searches",
                    modifier = Modifier.animateItem(),
                    trailing = {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .clickable(onClick = onClearHistory)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    },
                )
            }
            item(key = "recent-chips", contentType = "recent-row") {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items(
                        searchHistory,
                        key = { entry -> "recent:${entry.id}:${entry.scope}:${entry.query}" },
                        contentType = { "recent_search" },
                    ) { entry ->
                        val scopeLabel = remember(entry.scope) {
                            SearchScope.entries
                                .firstOrNull { it.name.equals(entry.scope, ignoreCase = true) }
                                ?.label
                        }
                        Surface(
                            onClick = { onSelectHistory(entry) },
                            shape = RoundedCornerShape(4.dp),
                            color = extended.surfaceInset,
                            border = null,
                            modifier = Modifier.height(28.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.History,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = extended.textTertiary,
                                )
                                Text(
                                    text = entry.query,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (scopeLabel != null) {
                                    Text(
                                        text = scopeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extended.textTertiary,
                                        maxLines = 1,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable { onRemoveHistory(entry.id) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.Close,
                                        contentDescription = "Remove ${entry.query}",
                                        modifier = Modifier.size(13.dp),
                                        tint = extended.textTertiary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "section-topics", contentType = "section-header") {
            LitHubSectionHeader(
                title = "Topics",
                modifier = Modifier.animateItem(),
            )
        }

        item(key = "topics-row", contentType = "topics-row") {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem(),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(EXPLORE_TOPICS, key = { "topic:${it.label}" }, contentType = { "explore_topic" }) { topic ->
                    Surface(
                        onClick = { onSelectTopic(topic.label) },
                        shape = RoundedCornerShape(4.dp),
                        color = extended.surfaceInset,
                        border = null,
                        modifier = Modifier.height(28.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (topic.language != null) {
                                LitHubLanguageDot(language = topic.language, size = 7.dp)
                            }
                            Text(
                                text = topic.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        item(key = "section-trending", contentType = "section-header") {
            LitHubSectionHeader(
                title = "Trending Repositories",
                modifier = Modifier
                    .padding(top = 4.dp)
                    .animateItem(),
            )
        }

        when {
            isTrendingLoading -> {
                item(key = "trending-skeleton", contentType = "skeleton") {
                    LitHubListSkeleton(
                        itemCount = 5,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            trendingError != null -> {
                item(key = "trending-error", contentType = "error") {
                    LitHubErrorState(
                        title = "Couldn't load trending",
                        message = trendingError,
                        onRetry = onRetryTrending,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .animateItem(),
                    )
                }
            }
            trendingRepos.isEmpty() -> {
                item(key = "trending-empty", contentType = "empty") {
                    LitHubEmptyState(
                        title = "No trending repositories yet",
                        subtitle = "Tap a topic above or type a query to search GitHub.",
                        icon = LitHubIcons.Explore,
                        actionLabel = "Refresh",
                        onAction = onRetryTrending,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .animateItem(),
                    )
                }
            }
            else -> {
                item(key = "trending-repos-card", contentType = "repo-group-card") {
                    LitHubGroupedCard(
                        modifier = Modifier.animateItem(),
                    ) {
                        trendingRepos.forEachIndexed { index, repo ->
                            LitHubRepoRow(
                                owner = repo.owner,
                                name = repo.name,
                                ownerAvatarUrl = repo.ownerAvatarUrl,
                                description = repo.description,
                                language = repo.primaryLanguage,
                                starsCount = repo.starsCount,
                                forksCount = repo.forksCount,
                                updatedAt = repo.updatedAtRelative,
                                onClick = { onOpenRepo(repo.owner, repo.name) },
                                onOwnerClick = { onUserClick(repo.owner) },
                            )
                            if (index < trendingRepos.lastIndex) {
                                LitHubHairlineDivider(startIndent = 16.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ActiveSearchResultsPane(
    uiState: SearchUiState,
    onRetry: () -> Unit,
    onClearQuery: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenRepo: (owner: String, name: String) -> Unit,
    onUserClick: (String) -> Unit,
    onIssueClick: (IssueSearchItem) -> Unit,
    onOpenPr: (repoFullName: String, number: Int) -> Unit,
    onOpenCommit: (CommitSearchResult) -> Unit,
    modifier: Modifier = Modifier,
) {
    val motionScheme = MaterialTheme.motionScheme

    when {
        uiState.isLoading -> {
            Box(modifier = modifier) {
                LitHubListSkeleton(itemCount = 6)
            }
        }
        uiState.errorMessage != null -> {
            Box(modifier = modifier.padding(horizontal = 16.dp)) {
                LitHubErrorState(
                    title = "Search failed",
                    message = uiState.errorMessage,
                    onRetry = onRetry,
                )
            }
        }
        else -> {
            AnimatedContent(
                targetState = uiState.activeScope,
                modifier = modifier,
                transitionSpec = {
                    val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                    LitHubMotion.tabSwitchTransform(direction = dir)
                },
                label = "searchScopeResults",
            ) { scope ->
                val pagination = uiState.paginationByScope[scope] ?: ScopePaginationState()
                when (scope) {
                    SearchScope.REPOSITORIES -> {
                        if (uiState.repos.isEmpty() && uiState.hasSearched) {
                            ScopeEmptyResult(
                                scopeName = "repositories",
                                query = uiState.query,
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
                                    Column(modifier = Modifier.animateItem()) {
                                        if (index == 0) {
                                            LitHubHairlineDivider()
                                        }
                                        RepoResultCard(
                                            repo = repo,
                                            onClick = { onOpenRepo(repo.owner, repo.name) },
                                            onOwnerClick = { onUserClick(repo.owner) },
                                        )
                                        LitHubHairlineDivider(
                                            startIndent = if (index < uiState.repos.lastIndex) 16.dp else 0.dp,
                                        )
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
                            ScopeEmptyResult(
                                scopeName = if (uiState.organizationsOnly) "organizations" else "users",
                                query = uiState.query,
                                onClearQuery = onClearQuery,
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
                                    Column(modifier = Modifier.animateItem()) {
                                        if (index == 0) {
                                            LitHubHairlineDivider()
                                        }
                                        UserResultCard(
                                            user = user,
                                            onClick = { onUserClick(user.login) },
                                        )
                                        LitHubHairlineDivider(
                                            startIndent = if (index < uiState.users.lastIndex) 68.dp else 0.dp,
                                        )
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
                                query = uiState.query,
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
                                    Column(modifier = Modifier.animateItem()) {
                                        if (index == 0) {
                                            LitHubHairlineDivider()
                                        }
                                        IssueResultCard(
                                            issue = issue,
                                            onClick = { onIssueClick(issue) },
                                        )
                                        LitHubHairlineDivider(
                                            startIndent = if (index < uiState.issues.lastIndex) 44.dp else 0.dp,
                                        )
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
                                query = uiState.query,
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
                                    Column(modifier = Modifier.animateItem()) {
                                        if (index == 0) {
                                            LitHubHairlineDivider()
                                        }
                                        PrResultCard(
                                            pr = pr,
                                            onClick = { onOpenPr(pr.repoFullName, pr.number) },
                                        )
                                        LitHubHairlineDivider(
                                            startIndent = if (index < uiState.pullRequests.lastIndex) 44.dp else 0.dp,
                                        )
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
                                query = uiState.query,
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
                                    Column(modifier = Modifier.animateItem()) {
                                        if (index == 0) {
                                            LitHubHairlineDivider()
                                        }
                                        CodeMatchResultCard(
                                            match = match,
                                            onClick = {
                                                val parts = match.repoFullName.split("/")
                                                if (parts.size == 2) {
                                                    onOpenRepo(parts[0], parts[1])
                                                }
                                            },
                                        )
                                        LitHubHairlineDivider(
                                            startIndent = if (index < uiState.codeMatches.lastIndex) 16.dp else 0.dp,
                                        )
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
                                query = uiState.query,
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
                                    Column(modifier = Modifier.animateItem()) {
                                        if (index == 0) {
                                            LitHubHairlineDivider()
                                        }
                                        CommitResultCard(
                                            commit = commit,
                                            onClick = { onOpenCommit(commit) },
                                        )
                                        LitHubHairlineDivider(
                                            startIndent = if (index < uiState.commits.lastIndex) 44.dp else 0.dp,
                                        )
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

@Composable
private fun RepoResultCard(
    repo: RepoSummary,
    onClick: () -> Unit,
    onOwnerClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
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
    val badgeLabel = remember(user.type) {
        if (user.type.equals("Organization", ignoreCase = true)) "Organization" else "User"
    }

    Row(
        modifier = modifier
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
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(extended.surfaceInset)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.1.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IssueResultCard(
    issue: IssueSearchItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val relativeTime = remember(issue.updatedAt) { formatRelativeTime(issue.updatedAt) }
    val repoMeta = remember(issue.repoFullName, issue.number) {
        listOfNotNull(
            issue.repoFullName.takeIf { it.isNotBlank() },
            "#${issue.number}",
        ).joinToString(" · ")
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = LitHubIcons.IssueOpened,
            contentDescription = if (issue.isOpen) "Open issue" else "Closed issue",
            modifier = Modifier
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrResultCard(
    pr: PrSearchItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val relativeTime = remember(pr.updatedAt) { formatRelativeTime(pr.updatedAt) }
    val repoMeta = remember(pr.repoFullName, pr.number) {
        listOfNotNull(
            pr.repoFullName.takeIf { it.isNotBlank() },
            "#${pr.number}",
        ).joinToString(" · ")
    }
    val (statusLabel, statusTone, iconTint) = when {
        pr.isDraft -> Triple("Draft", LitHubStatusTone.DRAFT, extended.textTertiary)
        pr.isOpen -> Triple("Open", LitHubStatusTone.OPEN, extended.emerald)
        else -> Triple("Closed", LitHubStatusTone.MERGED, extended.purple)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = LitHubIcons.GitPullRequest,
            contentDescription = statusLabel,
            modifier = Modifier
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
        modifier = modifier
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
                style = LitHubMonoMetaTextStyle.copy(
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
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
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
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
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
    val relativeTime = remember(commit.committedAt) { formatRelativeTime(commit.committedAt) }
    val headline = remember(commit.message, commit.sha) {
        commit.messageHeadline.ifBlank {
            commit.message.trim().ifBlank { "Commit ${commit.shortSha}" }
        }
    }
    val authorDisplay = remember(commit.authorLogin, commit.authorName) {
        commit.authorLogin.ifBlank { commit.authorName }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = LitHubIcons.Commit,
            contentDescription = "Commit",
            modifier = Modifier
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
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(extended.surfaceInset)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = commit.shortSha,
                        style = LitHubMonoMetaTextStyle,
                        color = MaterialTheme.colorScheme.primary,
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
    LaunchedEffect(
        listState,
        itemCount,
        pagination.hasNextPage,
        pagination.isLoadingMore,
        pagination.loadMoreError,
    ) {
        if (!pagination.hasNextPage || pagination.isLoadingMore || pagination.loadMoreError != null || itemCount == 0) {
            return@LaunchedEffect
        }
        snapshotFlow {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible >= (itemCount - 3).coerceAtLeast(0)
        }
            .distinctUntilChanged()
            .collect { nearBottom ->
                if (nearBottom) {
                    onLoadMore()
                }
            }
    }
}

private fun LazyListScope.paginationFooterItem(
    pagination: ScopePaginationState,
    onLoadMore: () -> Unit,
) {
    if (!pagination.isLoadingMore && !pagination.hasNextPage && pagination.loadMoreError == null) {
        return
    }
    item(key = "pagination-footer", contentType = "pagination-footer") {
        val extended = LitHubTheme.extendedColors
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            when {
                pagination.isLoadingMore -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Loading more…",
                            style = MaterialTheme.typography.labelMedium,
                            color = extended.textTertiary,
                        )
                    }
                }
                pagination.loadMoreError != null -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = pagination.loadMoreError,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Surface(
                            onClick = onLoadMore,
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.height(28.dp),
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Retry",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
                pagination.hasNextPage -> {
                    Surface(
                        onClick = onLoadMore,
                        shape = RoundedCornerShape(4.dp),
                        color = extended.surfaceInset,
                        modifier = Modifier.height(32.dp),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Load more",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScopeEmptyResult(
    scopeName: String,
    query: String,
    onClearQuery: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp),
    ) {
        LitHubEmptyState(
            title = "No $scopeName found",
            subtitle = "No results matched \"${query.trim()}\". Try another keyword or switch scopes.",
            icon = LitHubIcons.Search,
            actionLabel = "Clear search",
            onAction = onClearQuery,
        )
    }
}
