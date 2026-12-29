package com.lithub.android.feature.repo

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubFilterChip
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubLabelChip
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubLoadableSectionState
import com.lithub.android.core.designsystem.component.LitHubModalBottomSheet
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubPaginationEffect
import com.lithub.android.core.designsystem.component.LitHubPaginationState
import com.lithub.android.core.designsystem.component.LitHubSearchField
import com.lithub.android.core.designsystem.component.LitHubSegmentedControl
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.litHubPaginationFooter
import com.lithub.android.core.designsystem.component.resolveLoadableSectionState
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.RepoLabel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.lithub.android.core.designsystem.R as DesignSystemR

/**
 * Shared scaffold for repository work-item list screens (Issues and Pull Requests) in `:feature:repo`.
 *
 * Encapsulates [RepoSubpageScaffold], the top-bar filter toggle with active-filter indicator,
 * Open/Closed segmented control, animated [RepoListFilterBar], loading/error/empty/paginated list
 * states, near-bottom pagination trigger, and predictive-back composer overlay.
 */
@Composable
internal fun <T> RepoWorkItemListScaffold(
    title: String,
    subtitle: String,
    filterState: String,
    searchQueryFlow: StateFlow<String>,
    searchPlaceholder: String,
    labelFilter: String?,
    authorFilter: String?,
    sortOption: RepoIssueSort,
    availableLabels: ImmutableList<RepoLabel>,
    isLoadingLabels: Boolean,
    hasActiveFilters: Boolean,
    items: ImmutableList<T>,
    isLoading: Boolean,
    isRefreshing: Boolean,
    errorMessage: GitHubError?,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    loadMoreError: GitHubError?,
    isComposerOpen: Boolean,
    onSelectFilter: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onLabelFilterChange: (String?) -> Unit,
    onAuthorFilterChange: (String?) -> Unit,
    onSortOptionChange: (RepoIssueSort) -> Unit,
    onClearFilters: () -> Unit,
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onDismiss: () -> Unit,
    itemKey: (T) -> Any,
    itemContentType: (T) -> Any?,
    modifier: Modifier = Modifier,
    showTopBarDivider: Boolean = false,
    tintFilterIconWhenExpanded: Boolean = false,
    centerErrorState: Boolean = false,
    initialFiltersExpanded: Boolean = false,
    loadingMoreKey: Any = "work_items_loading_more",
    headerContent: (@Composable () -> Unit)? = null,
    primaryAction: @Composable RowScope.() -> Unit,
    emptyContent: @Composable ColumnScope.() -> Unit,
    composerContent: @Composable () -> Unit,
    itemContent: @Composable (T) -> Unit,
) {
    val filterExpansion = rememberFilterExpansionState(initialFiltersExpanded)
    RepoWorkItemScaffoldFrame(
        title = title,
        subtitle = subtitle,
        isRefreshing = isRefreshing,
        showTopBarDivider = showTopBarDivider,
        isComposerOpen = isComposerOpen,
        searchQueryFlow = searchQueryFlow,
        hasActiveFilters = hasActiveFilters,
        tintFilterIconWhenExpanded = tintFilterIconWhenExpanded,
        filterExpansion = filterExpansion,
        onDismiss = onDismiss,
        onRefresh = onRefresh,
        primaryAction = primaryAction,
        composerContent = composerContent,
        modifier = modifier,
    ) {
        RepoWorkItemListBody(
            filterState = filterState,
            isFilterExpanded = filterExpansion.isExpanded,
            searchQueryFlow = searchQueryFlow,
            searchPlaceholder = searchPlaceholder,
            labelFilter = labelFilter,
            authorFilter = authorFilter,
            sortOption = sortOption,
            availableLabels = availableLabels,
            isLoadingLabels = isLoadingLabels,
            hasActiveFilters = hasActiveFilters,
            items = items,
            isLoading = isLoading,
            errorMessage = errorMessage,
            hasMore = hasMore,
            isLoadingMore = isLoadingMore,
            loadMoreError = loadMoreError,
            centerErrorState = centerErrorState,
            loadingMoreKey = loadingMoreKey,
            onSelectFilter = onSelectFilter,
            onSearchQueryChange = onSearchQueryChange,
            onSearchSubmit = onSearchSubmit,
            onLabelFilterChange = onLabelFilterChange,
            onAuthorFilterChange = onAuthorFilterChange,
            onSortOptionChange = onSortOptionChange,
            onClearFilters = onClearFilters,
            onRetry = onRetry,
            onLoadMore = onLoadMore,
            itemKey = itemKey,
            itemContentType = itemContentType,
            headerContent = headerContent,
            emptyContent = emptyContent,
            itemContent = itemContent,
        )
    }
}

@Composable
private fun RepoWorkItemScaffoldFrame(
    title: String,
    subtitle: String,
    isRefreshing: Boolean,
    showTopBarDivider: Boolean,
    isComposerOpen: Boolean,
    searchQueryFlow: StateFlow<String>,
    hasActiveFilters: Boolean,
    tintFilterIconWhenExpanded: Boolean,
    filterExpansion: FilterExpansionState,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    primaryAction: @Composable RowScope.() -> Unit,
    composerContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    bodyContent: @Composable () -> Unit,
) {
    Box(modifier = modifier.fillMaxSize()) {
        RepoSubpageScaffold(
            title = title,
            subtitle = subtitle,
            onBack = onDismiss,
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            showTopBarDivider = showTopBarDivider,
            transientBackEnabled = filterExpansion.isExpanded && !isComposerOpen,
            onTransientBack = filterExpansion::collapse,
            actions = {
                RepoWorkItemTopBarActions(
                    searchQueryFlow = searchQueryFlow,
                    hasActiveFilters = hasActiveFilters,
                    filterExpansion = filterExpansion,
                    tintFilterIconWhenExpanded = tintFilterIconWhenExpanded,
                    primaryAction = primaryAction,
                )
            },
        ) { _ ->
            bodyContent()
        }
        if (isComposerOpen) {
            composerContent()
        }
    }
}

private class FilterExpansionState(
    initialExpanded: Boolean,
) {
    var isExpanded by mutableStateOf(initialExpanded)
        private set
    private var hasAutoExpanded = initialExpanded

    fun autoExpandIfNeeded(shouldExpand: Boolean) {
        if (shouldExpand && !hasAutoExpanded) {
            isExpanded = true
            hasAutoExpanded = true
        }
    }

    fun toggle() {
        isExpanded = !isExpanded
        hasAutoExpanded = true
    }

    fun collapse() {
        isExpanded = false
        hasAutoExpanded = true
    }
}

@Composable
private fun rememberFilterExpansionState(initialExpanded: Boolean): FilterExpansionState {
    val state = remember { FilterExpansionState(initialExpanded) }
    LaunchedEffect(initialExpanded) {
        state.autoExpandIfNeeded(initialExpanded)
    }
    return state
}

@Composable
private fun RowScope.RepoWorkItemTopBarActions(
    searchQueryFlow: StateFlow<String>,
    hasActiveFilters: Boolean,
    filterExpansion: FilterExpansionState,
    tintFilterIconWhenExpanded: Boolean,
    primaryAction: @Composable RowScope.() -> Unit,
) {
    RepoWorkItemFilterToggleButton(
        searchQueryFlow = searchQueryFlow,
        hasNonSearchFilters = hasActiveFilters,
        isFilterExpanded = filterExpansion.isExpanded,
        tintFilterIconWhenExpanded = tintFilterIconWhenExpanded,
        onToggle = filterExpansion::toggle,
    )
    primaryAction()
}

@Composable
private fun <T> RepoWorkItemListBody(
    filterState: String,
    isFilterExpanded: Boolean,
    searchQueryFlow: StateFlow<String>,
    searchPlaceholder: String,
    labelFilter: String?,
    authorFilter: String?,
    sortOption: RepoIssueSort,
    availableLabels: ImmutableList<RepoLabel>,
    isLoadingLabels: Boolean,
    hasActiveFilters: Boolean,
    items: ImmutableList<T>,
    isLoading: Boolean,
    errorMessage: GitHubError?,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    loadMoreError: GitHubError?,
    centerErrorState: Boolean,
    loadingMoreKey: Any,
    onSelectFilter: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onLabelFilterChange: (String?) -> Unit,
    onAuthorFilterChange: (String?) -> Unit,
    onSortOptionChange: (RepoIssueSort) -> Unit,
    onClearFilters: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    itemKey: (T) -> Any,
    itemContentType: (T) -> Any?,
    headerContent: (@Composable () -> Unit)?,
    emptyContent: @Composable ColumnScope.() -> Unit,
    itemContent: @Composable (T) -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Column(modifier = Modifier.fillMaxSize()) {
        RepoWorkItemFilterHeader(
            filterState = filterState,
            isFilterExpanded = isFilterExpanded,
            searchQueryFlow = searchQueryFlow,
            searchPlaceholder = searchPlaceholder,
            labelFilter = labelFilter,
            authorFilter = authorFilter,
            sortOption = sortOption,
            availableLabels = availableLabels,
            isLoadingLabels = isLoadingLabels,
            hasActiveFilters = hasActiveFilters,
            onSelectFilter = onSelectFilter,
            onSearchQueryChange = onSearchQueryChange,
            onSearchSubmit = onSearchSubmit,
            onLabelFilterChange = onLabelFilterChange,
            onAuthorFilterChange = onAuthorFilterChange,
            onSortOptionChange = onSortOptionChange,
            onClearFilters = onClearFilters,
        )
        RepoWorkItemSectionBody(
            items = items,
            isLoading = isLoading,
            errorMessage = errorMessage,
            hasMore = hasMore,
            isLoadingMore = isLoadingMore,
            loadMoreError = loadMoreError,
            centerErrorState = centerErrorState,
            navBarBottom = navBarBottom,
            loadingMoreKey = loadingMoreKey,
            onRetry = onRetry,
            onLoadMore = onLoadMore,
            itemKey = itemKey,
            itemContentType = itemContentType,
            headerContent = headerContent,
            emptyContent = emptyContent,
            itemContent = itemContent,
        )
    }
}

@Composable
private fun RepoWorkItemFilterHeader(
    filterState: String,
    isFilterExpanded: Boolean,
    searchQueryFlow: StateFlow<String>,
    searchPlaceholder: String,
    labelFilter: String?,
    authorFilter: String?,
    sortOption: RepoIssueSort,
    availableLabels: ImmutableList<RepoLabel>,
    isLoadingLabels: Boolean,
    hasActiveFilters: Boolean,
    onSelectFilter: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onLabelFilterChange: (String?) -> Unit,
    onAuthorFilterChange: (String?) -> Unit,
    onSortOptionChange: (RepoIssueSort) -> Unit,
    onClearFilters: () -> Unit,
) {
    val openLabel = stringResource(R.string.repo_state_open)
    val closedLabel = stringResource(R.string.repo_state_closed)
    val filterOptions =
        remember(openLabel, closedLabel) {
            listOf(openLabel, closedLabel)
        }
    LitHubSegmentedControl(
        options = filterOptions,
        selectedIndex = if (filterState.equals("closed", ignoreCase = true)) 1 else 0,
        onSelect = { idx -> onSelectFilter(if (idx == 0) "open" else "closed") },
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
    AnimatedVisibility(
        visible = isFilterExpanded,
        enter = LitHubMotion.expandEnter(),
        exit = LitHubMotion.collapseExit(),
    ) {
        RepoListFilterBar(
            searchQueryFlow = searchQueryFlow,
            searchPlaceholder = searchPlaceholder,
            labelFilter = labelFilter,
            authorFilter = authorFilter,
            sortOption = sortOption,
            availableLabels = availableLabels,
            isLoadingLabels = isLoadingLabels,
            hasActiveFilters = hasActiveFilters,
            onSearchQueryChange = onSearchQueryChange,
            onSearchSubmit = onSearchSubmit,
            onLabelFilterChange = onLabelFilterChange,
            onAuthorFilterChange = onAuthorFilterChange,
            onSortOptionChange = onSortOptionChange,
            onClearFilters = onClearFilters,
        )
    }
}

@Composable
private fun <T> ColumnScope.RepoWorkItemSectionBody(
    items: ImmutableList<T>,
    isLoading: Boolean,
    errorMessage: GitHubError?,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    loadMoreError: GitHubError?,
    centerErrorState: Boolean,
    navBarBottom: Dp,
    loadingMoreKey: Any,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    itemKey: (T) -> Any,
    itemContentType: (T) -> Any?,
    headerContent: (@Composable () -> Unit)?,
    emptyContent: @Composable ColumnScope.() -> Unit,
    itemContent: @Composable (T) -> Unit,
) {
    val errorText = errorMessage?.asString()
    val sectionState =
        resolveLoadableSectionState(
            isLoading = isLoading,
            isEmpty = items.isEmpty(),
            errorMessage = errorText,
        )

    if (sectionState == LitHubLoadableSectionState.CONTENT_WITH_ERROR) {
        LitHubInlineStatusPill(
            message = errorText.orEmpty(),
            onRetry = onRetry,
            retryLabel = stringResource(R.string.repo_action_retry),
        )
    }

    when (sectionState) {
        LitHubLoadableSectionState.LOADING -> LitHubListSkeleton(itemCount = 7)
        LitHubLoadableSectionState.ERROR_EMPTY ->
            RepoWorkItemErrorEmptyState(
                errorMessage = errorMessage,
                centerErrorState = centerErrorState,
                onRetry = onRetry,
            )
        LitHubLoadableSectionState.EMPTY -> emptyContent()
        LitHubLoadableSectionState.CONTENT,
        LitHubLoadableSectionState.CONTENT_WITH_ERROR,
        ->
            RepoWorkItemPaginatedList(
                items = items,
                isLoading = isLoading,
                hasMore = hasMore,
                isLoadingMore = isLoadingMore,
                loadMoreError = loadMoreError,
                navBarBottom = navBarBottom,
                loadingMoreKey = loadingMoreKey,
                onLoadMore = onLoadMore,
                itemKey = itemKey,
                itemContentType = itemContentType,
                headerContent = headerContent,
                itemContent = itemContent,
            )
    }
}

@Composable
private fun ColumnScope.RepoWorkItemErrorEmptyState(
    errorMessage: GitHubError?,
    centerErrorState: Boolean,
    onRetry: () -> Unit,
) {
    Box(
        modifier =
            if (centerErrorState) {
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 24.dp)
            } else {
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            },
        contentAlignment = if (centerErrorState) Alignment.Center else Alignment.TopStart,
    ) {
        LitHubErrorState(
            error = errorMessage ?: GitHubError.Unknown,
            onRetry = onRetry,
        )
    }
}

@Composable
private fun <T> ColumnScope.RepoWorkItemPaginatedList(
    items: ImmutableList<T>,
    isLoading: Boolean,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    loadMoreError: GitHubError?,
    navBarBottom: Dp,
    loadingMoreKey: Any,
    onLoadMore: () -> Unit,
    itemKey: (T) -> Any,
    itemContentType: (T) -> Any?,
    headerContent: (@Composable () -> Unit)?,
    itemContent: @Composable (T) -> Unit,
) {
    val listState = rememberLazyListState()
    val paginationState =
        LitHubPaginationState(
            hasMore = hasMore,
            isLoading = isLoading,
            isLoadingMore = isLoadingMore,
            loadMoreError = loadMoreError,
        )
    LitHubPaginationEffect(
        listState = listState,
        itemCount = items.size,
        state = paginationState,
        onLoadMore = onLoadMore,
    )
    LazyColumn(
        state = listState,
        modifier =
            Modifier
                .fillMaxWidth()
                .weight(1f),
        contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
    ) {
        if (headerContent != null) {
            item(
                key = "work_items_header",
                contentType = "work_items_header",
            ) {
                headerContent()
            }
        }
        itemsIndexed(
            items = items,
            key = { _, item -> itemKey(item) },
            contentType = { _, item -> itemContentType(item) },
        ) { index, item ->
            itemContent(item)
            if (index < items.lastIndex) {
                LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
            }
        }
        litHubPaginationFooter(
            state = paginationState,
            onRetry = onLoadMore,
            key = loadingMoreKey,
        )
    }
}

private fun StateFlow<String>.hasNonBlankValue(): Boolean = value.isNotBlank()

@Composable
internal fun rememberHasSearchQuery(searchQueryFlow: StateFlow<String>): Boolean {
    val hasSearchQuery by
        remember(searchQueryFlow) {
            searchQueryFlow.map { it.isNotBlank() }.distinctUntilChanged()
        }.collectAsStateWithLifecycle(initialValue = searchQueryFlow.hasNonBlankValue())
    return hasSearchQuery
}

@Composable
private fun RepoWorkItemFilterToggleButton(
    searchQueryFlow: StateFlow<String>,
    hasNonSearchFilters: Boolean,
    isFilterExpanded: Boolean,
    tintFilterIconWhenExpanded: Boolean,
    onToggle: () -> Unit,
) {
    val hasActiveFilters = hasNonSearchFilters || rememberHasSearchQuery(searchQueryFlow)
    IconButton(onClick = onToggle) {
        Box {
            val isFilterTinted = hasActiveFilters || (tintFilterIconWhenExpanded && isFilterExpanded)
            Icon(
                imageVector = LitHubIcons.Search,
                contentDescription =
                    stringResource(
                        if (isFilterExpanded) {
                            R.string.repo_work_items_hide_filters_cd
                        } else {
                            R.string.repo_work_items_show_filters_cd
                        },
                    ),
                tint =
                    if (isFilterTinted) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
            )
            if (hasActiveFilters) {
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}

@Composable
private fun RepoListSearchField(
    searchQueryFlow: StateFlow<String>,
    placeholder: String,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val searchQuery by searchQueryFlow.collectAsStateWithLifecycle()
    LitHubSearchField(
        value = searchQuery,
        onValueChange = onSearchQueryChange,
        placeholder = placeholder,
        onSearch = {
            keyboardController?.hide()
            onSearchSubmit()
        },
        clearContentDescription = stringResource(R.string.repo_clear_search_cd),
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RepoListFilterBar(
    searchQueryFlow: StateFlow<String>,
    searchPlaceholder: String,
    labelFilter: String?,
    authorFilter: String?,
    sortOption: RepoIssueSort,
    availableLabels: ImmutableList<RepoLabel>,
    isLoadingLabels: Boolean,
    hasActiveFilters: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onLabelFilterChange: (String?) -> Unit,
    onAuthorFilterChange: (String?) -> Unit,
    onSortOptionChange: (RepoIssueSort) -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showLabelSheet by remember { mutableStateOf(false) }
    var showAuthorDialog by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        RepoListSearchField(
            searchQueryFlow = searchQueryFlow,
            placeholder = searchPlaceholder,
            onSearchQueryChange = onSearchQueryChange,
            onSearchSubmit = onSearchSubmit,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        LitHubHairlineDivider()
        RepoListFilterChipsRow(
            searchQueryFlow = searchQueryFlow,
            labelFilter = labelFilter,
            authorFilter = authorFilter,
            sortOption = sortOption,
            hasActiveFilters = hasActiveFilters,
            showSortMenu = showSortMenu,
            onOpenLabelSheet = { showLabelSheet = true },
            onOpenAuthorDialog = { showAuthorDialog = true },
            onShowSortMenuChange = { showSortMenu = it },
            onSortOptionChange = onSortOptionChange,
            onClearFilters = onClearFilters,
        )
        LitHubHairlineDivider()
    }

    if (showLabelSheet) {
        RepoLabelFilterSheet(
            labelFilter = labelFilter,
            availableLabels = availableLabels,
            isLoadingLabels = isLoadingLabels,
            onSelectLabel = { chosen ->
                showLabelSheet = false
                onLabelFilterChange(chosen)
            },
            onDismiss = { showLabelSheet = false },
        )
    }

    if (showAuthorDialog) {
        RepoAuthorFilterDialog(
            initialAuthor = authorFilter.orEmpty(),
            onConfirm = { author ->
                showAuthorDialog = false
                onAuthorFilterChange(author)
            },
            onClear = {
                showAuthorDialog = false
                onAuthorFilterChange(null)
            },
            onDismiss = { showAuthorDialog = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RepoLabelFilterSheet(
    labelFilter: String?,
    availableLabels: ImmutableList<RepoLabel>,
    isLoadingLabels: Boolean,
    onSelectLabel: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val labelSheetState =
        rememberBottomSheetState(
            SheetValue.Hidden,
            setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    LitHubModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = labelSheetState,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        RepoLabelFilterPickerContent(
            selectedLabel = labelFilter,
            availableLabels = availableLabels,
            isLoading = isLoadingLabels,
            onSelectLabel = onSelectLabel,
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun RepoListFilterChipsRow(
    searchQueryFlow: StateFlow<String>,
    labelFilter: String?,
    authorFilter: String?,
    sortOption: RepoIssueSort,
    hasActiveFilters: Boolean,
    showSortMenu: Boolean,
    onOpenLabelSheet: () -> Unit,
    onOpenAuthorDialog: () -> Unit,
    onShowSortMenuChange: (Boolean) -> Unit,
    onSortOptionChange: (RepoIssueSort) -> Unit,
    onClearFilters: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LitHubFilterChip(
            selected = !labelFilter.isNullOrBlank(),
            onClick = onOpenLabelSheet,
            label = {
                Text(
                    text = labelFilter ?: stringResource(R.string.repo_work_items_filter_label),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
        LitHubFilterChip(
            selected = !authorFilter.isNullOrBlank(),
            onClick = onOpenAuthorDialog,
            leadingIcon = { Icon(LitHubIcons.Person, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = {
                Text(
                    text = authorFilter?.let { "@$it" } ?: stringResource(R.string.repo_work_items_filter_author),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
        RepoListSortChip(
            sortOption = sortOption,
            showSortMenu = showSortMenu,
            onShowSortMenuChange = onShowSortMenuChange,
            onSortOptionChange = onSortOptionChange,
        )
        RepoClearFiltersChip(
            searchQueryFlow = searchQueryFlow,
            hasNonSearchFilters = hasActiveFilters,
            onClearFilters = onClearFilters,
        )
    }
}

@Composable
private fun RepoClearFiltersChip(
    searchQueryFlow: StateFlow<String>,
    hasNonSearchFilters: Boolean,
    onClearFilters: () -> Unit,
) {
    val hasActiveFilters = hasNonSearchFilters || rememberHasSearchQuery(searchQueryFlow)
    if (hasActiveFilters) {
        LitHubFilterChip(
            selected = false,
            onClick = onClearFilters,
            label = { Text(stringResource(R.string.repo_action_clear)) },
            leadingIcon = { Icon(LitHubIcons.Close, contentDescription = null, modifier = Modifier.size(16.dp)) },
        )
    }
}

@Composable
private fun RepoListSortChip(
    sortOption: RepoIssueSort,
    showSortMenu: Boolean,
    onShowSortMenuChange: (Boolean) -> Unit,
    onSortOptionChange: (RepoIssueSort) -> Unit,
) {
    Box {
        LitHubFilterChip(
            selected = sortOption != RepoIssueSort.UPDATED,
            onClick = { onShowSortMenuChange(true) },
            leadingIcon = {
                Icon(
                    imageVector = LitHubIcons.Sort,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            },
            label = {
                Text(
                    text = stringResource(sortOption.labelRes),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
        LitHubDropdownMenu(
            expanded = showSortMenu,
            onDismissRequest = { onShowSortMenuChange(false) },
        ) {
            RepoIssueSort.entries.forEach { option ->
                LitHubDropdownMenuItem(
                    text = stringResource(option.labelRes),
                    trailingIcon =
                        if (option == sortOption) {
                            {
                                Icon(
                                    imageVector = LitHubIcons.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            null
                        },
                    onClick = {
                        onShowSortMenuChange(false)
                        onSortOptionChange(option)
                    },
                )
            }
        }
    }
}

@Composable
private fun RepoLabelFilterPickerContent(
    selectedLabel: String?,
    availableLabels: ImmutableList<RepoLabel>,
    isLoading: Boolean,
    onSelectLabel: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var customInput by remember(selectedLabel) { mutableStateOf(selectedLabel.orEmpty()) }
    val filteredLabels =
        remember(availableLabels, customInput) {
            val q = customInput.trim()
            if (q.isEmpty()) {
                availableLabels
            } else {
                availableLabels.filter { it.name.contains(q, ignoreCase = true) }
            }
        }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.repo_work_items_filter_by_label_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!selectedLabel.isNullOrBlank()) {
                TextButton(onClick = { onSelectLabel(null) }) {
                    Text(stringResource(R.string.repo_action_clear))
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LitHubOutlinedTextField(
                value = customInput,
                onValueChange = { customInput = it },
                placeholder = { Text(stringResource(R.string.repo_work_items_filter_label_placeholder)) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions =
                    KeyboardActions(
                        onDone = {
                            onSelectLabel(customInput.trim().takeIf { it.isNotEmpty() })
                        },
                    ),
            )
            FilledTonalButton(
                onClick = { onSelectLabel(customInput.trim().takeIf { it.isNotEmpty() }) },
                shape = LitHubControlShape,
            ) {
                Text(stringResource(R.string.repo_action_apply))
            }
        }

        when {
            isLoading && availableLabels.isEmpty() -> {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                }
            }
            filteredLabels.isNotEmpty() -> {
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                ) {
                    items(
                        items = filteredLabels,
                        key = { it.name },
                        contentType = { "filter_label_option" },
                    ) { label ->
                        val isSelected = label.name.equals(selectedLabel, ignoreCase = true)
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectLabel(label.name) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LitHubLabelChip(
                                name = label.name,
                                colorHex = label.colorHex,
                            )
                            if (label.description.isNotBlank()) {
                                Text(
                                    text = label.description,
                                    style = LitHubMetaTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = LitHubIcons.Check,
                                    contentDescription =
                                        stringResource(DesignSystemR.string.designsystem_triage_selected_cd),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                Text(
                    text =
                        stringResource(
                            if (availableLabels.isEmpty()) {
                                R.string.repo_work_items_filter_label_empty_hint
                            } else {
                                R.string.repo_work_items_filter_label_no_match
                            },
                        ),
                    style = LitHubMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.repo_action_cancel))
            }
        }
    }
}

@Composable
private fun RepoAuthorFilterDialog(
    initialAuthor: String,
    onConfirm: (String?) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var authorInput by remember(initialAuthor) { mutableStateOf(initialAuthor) }
    LitHubAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.repo_work_items_filter_by_author_title)) },
        text = {
            LitHubOutlinedTextField(
                value = authorInput,
                onValueChange = { authorInput = it },
                placeholder = { Text(stringResource(R.string.repo_work_items_filter_author_placeholder)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions =
                    KeyboardActions(
                        onDone = {
                            onConfirm(authorInput.trim().removePrefix("@").takeIf { it.isNotEmpty() })
                        },
                    ),
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(authorInput.trim().removePrefix("@").takeIf { it.isNotEmpty() })
                },
            ) {
                Text(stringResource(R.string.repo_action_apply))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (initialAuthor.isNotBlank()) {
                    TextButton(onClick = onClear) {
                        Text(stringResource(R.string.repo_action_clear))
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.repo_action_cancel))
                }
            }
        },
    )
}
