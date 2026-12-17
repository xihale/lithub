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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubLabelChip
import com.lithub.android.core.designsystem.component.LitHubLanguageDot
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubSectionHeader
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.component.LitHubStatusPill
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.formatCompactCount
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubNumericTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.UserSummary
import kotlinx.collections.immutable.ImmutableList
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
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    SearchCodeScreen(
        onOpenRepo = onOpenRepo,
        onOpenPr = onOpenPr,
        onUserClick = onUserClick,
        onIssueClick = onIssueClick,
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
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val motionScheme = MaterialTheme.motionScheme

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            ExploreTopHeader()

            Spacer(modifier = Modifier.height(14.dp))

            SearchInputBar(
                query = uiState.query,
                placeholder = uiState.activeScope.placeholder,
                onQueryChange = viewModel::onQueryChange,
                onSearchSubmit = {
                    focusManager.clearFocus()
                    viewModel.submitQuery(uiState.query)
                },
                onClear = viewModel::clearQuery,
            )

            Spacer(modifier = Modifier.height(12.dp))

            ScopeFilterRow(
                activeScope = uiState.activeScope,
                onSelectScope = viewModel::selectScope,
            )

            AnimatedVisibility(
                visible = uiState.query.isNotBlank() && uiState.activeScope == SearchScope.REPOSITORIES,
                enter = fadeIn(motionScheme.fastEffectsSpec()) + expandVertically(motionScheme.fastSpatialSpec()),
                exit = fadeOut(motionScheme.fastEffectsSpec()) + shrinkVertically(motionScheme.fastSpatialSpec()),
            ) {
                Column {
                    Spacer(modifier = Modifier.height(10.dp))
                    RepoSortRow(
                        activeSort = uiState.repoSort,
                        onSelectSort = viewModel::selectRepoSort,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (uiState.query.isBlank()) {
                ExploreDiscoveryFeed(
                    recentSearches = uiState.recentSearches,
                    trendingRepos = uiState.trendingRepos,
                    isTrendingLoading = uiState.isTrendingLoading,
                    trendingError = uiState.trendingError,
                    onSelectRecent = { term ->
                        focusManager.clearFocus()
                        viewModel.submitQuery(term)
                    },
                    onRemoveRecent = viewModel::removeRecentSearch,
                    onClearRecent = viewModel::clearRecentSearches,
                    onSelectTopic = { topic ->
                        focusManager.clearFocus()
                        viewModel.submitQuery(topic, forceReposScope = true)
                    },
                    onOpenRepo = onOpenRepo,
                    onRetryTrending = viewModel::retryTrending,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            } else {
                ActiveSearchResultsPane(
                    uiState = uiState,
                    onRetry = viewModel::retrySearch,
                    onClearQuery = viewModel::clearQuery,
                    onOpenRepo = onOpenRepo,
                    onUserClick = onUserClick,
                    onIssueClick = { issue ->
                        if (issue.owner.isNotBlank() && issue.repo.isNotBlank()) {
                            onIssueClick(issue.owner, issue.repo, issue.number)
                        } else {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Unable to open issue #${issue.number}")
                            }
                        }
                    },
                    onOpenPr = onOpenPr,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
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

@Composable
private fun ExploreTopHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Explore",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Repositories, people, issues & code",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = LitHubIcons.Explore,
                contentDescription = "Explore",
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchInputBar(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onClear: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val motionScheme = MaterialTheme.motionScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        color = extended.surfaceInset,
        border = BorderStroke(0.5.dp, extended.cardBorder),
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
                    modifier = Modifier.fillMaxWidth(),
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
) {
    val extended = LitHubTheme.extendedColors
    val motionScheme = MaterialTheme.motionScheme
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(SearchScope.entries, key = { it.name }) { scope ->
            val selected = scope == activeScope
            val containerColor by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    extended.surfaceInset
                },
                animationSpec = motionScheme.fastEffectsSpec(),
                label = "scopeChipBg",
            )
            val contentColor by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = motionScheme.fastEffectsSpec(),
                label = "scopeChipFg",
            )
            val borderColor by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                } else {
                    extended.cardBorder
                },
                animationSpec = motionScheme.fastEffectsSpec(),
                label = "scopeChipBorder",
            )
            Surface(
                onClick = { onSelectScope(scope) },
                shape = CircleShape,
                color = containerColor,
                border = BorderStroke(0.5.dp, borderColor),
                modifier = Modifier.height(38.dp),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = scope.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 13.5.sp,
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RepoSortRow(
    activeSort: RepoSortOption,
    onSelectSort: (RepoSortOption) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val motionScheme = MaterialTheme.motionScheme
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
            items(RepoSortOption.entries, key = { it.name }) { option ->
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
                    shape = CircleShape,
                    color = bg,
                    border = BorderStroke(
                        width = 0.5.dp,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        } else {
                            extended.cardBorder
                        },
                    ),
                    modifier = Modifier.height(30.dp),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp),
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

@Composable
private fun ExploreDiscoveryFeed(
    recentSearches: ImmutableList<String>,
    trendingRepos: ImmutableList<RepoSummary>,
    isTrendingLoading: Boolean,
    trendingError: String?,
    onSelectRecent: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
    onSelectTopic: (String) -> Unit,
    onOpenRepo: (owner: String, name: String) -> Unit,
    onRetryTrending: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (recentSearches.isNotEmpty()) {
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
                                .clip(CircleShape)
                                .clickable(onClick = onClearRecent)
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items(recentSearches, key = { "recent:$it" }) { term ->
                        Surface(
                            onClick = { onSelectRecent(term) },
                            shape = CircleShape,
                            color = extended.surfaceInset,
                            border = BorderStroke(0.5.dp, extended.cardBorder),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 11.dp, end = 6.dp),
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
                                    text = term,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .clickable { onRemoveRecent(term) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.Close,
                                        contentDescription = "Remove $term",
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(EXPLORE_TOPICS, key = { "topic:${it.label}" }) { topic ->
                    Surface(
                        onClick = { onSelectTopic(topic.label) },
                        shape = CircleShape,
                        color = extended.cardSurface,
                        border = BorderStroke(0.5.dp, extended.cardBorder),
                        modifier = Modifier.height(36.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            if (topic.language != null) {
                                LitHubLanguageDot(language = topic.language, size = 8.dp)
                            } else {
                                Icon(
                                    imageVector = LitHubIcons.LocalOffer,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Text(
                                text = topic.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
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
                        modifier = Modifier.animateItem(),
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
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            else -> {
                items(
                    items = trendingRepos,
                    key = { repo -> "trending:${repo.id}" },
                    contentType = { "repo-card" },
                ) { repo ->
                    RepoResultCard(
                        repo = repo,
                        onClick = { onOpenRepo(repo.owner, repo.name) },
                        modifier = Modifier.animateItem(),
                    )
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
    onOpenRepo: (owner: String, name: String) -> Unit,
    onUserClick: (String) -> Unit,
    onIssueClick: (IssueSearchItem) -> Unit,
    onOpenPr: (repoFullName: String, number: Int) -> Unit,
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
            Box(modifier = modifier) {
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
                    fadeIn(motionScheme.fastEffectsSpec()) togetherWith fadeOut(motionScheme.fastEffectsSpec())
                },
                label = "searchScopeResults",
            ) { scope ->
                when (scope) {
                    SearchScope.REPOSITORIES -> {
                        if (uiState.repos.isEmpty() && uiState.hasSearched) {
                            ScopeEmptyResult(
                                scopeName = "repositories",
                                query = uiState.query,
                                onClearQuery = onClearQuery,
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(
                                    items = uiState.repos,
                                    key = { repo -> "repo:${repo.id}" },
                                    contentType = { "repo-card" },
                                ) { repo ->
                                    RepoResultCard(
                                        repo = repo,
                                        onClick = { onOpenRepo(repo.owner, repo.name) },
                                        modifier = Modifier.animateItem(),
                                    )
                                }
                            }
                        }
                    }
                    SearchScope.USERS -> {
                        if (uiState.users.isEmpty() && uiState.hasSearched) {
                            ScopeEmptyResult(
                                scopeName = "users",
                                query = uiState.query,
                                onClearQuery = onClearQuery,
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(
                                    items = uiState.users,
                                    key = { user -> "user:${user.login}" },
                                    contentType = { "user-card" },
                                ) { user ->
                                    UserResultCard(
                                        user = user,
                                        onClick = { onUserClick(user.login) },
                                        modifier = Modifier.animateItem(),
                                    )
                                }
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
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(
                                    items = uiState.issues,
                                    key = { issue -> issue.id },
                                    contentType = { "issue-card" },
                                ) { issue ->
                                    IssueResultCard(
                                        issue = issue,
                                        onClick = { onIssueClick(issue) },
                                        modifier = Modifier.animateItem(),
                                    )
                                }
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
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(
                                    items = uiState.pullRequests,
                                    key = { pr -> pr.id },
                                    contentType = { "pr-card" },
                                ) { pr ->
                                    PrResultCard(
                                        pr = pr,
                                        onClick = { onOpenPr(pr.repoFullName, pr.number) },
                                        modifier = Modifier.animateItem(),
                                    )
                                }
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
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(
                                    items = uiState.codeMatches,
                                    key = { match -> match.id },
                                    contentType = { "code-card" },
                                ) { match ->
                                    CodeMatchResultCard(
                                        match = match,
                                        onClick = {
                                            val parts = match.repoFullName.split("/")
                                            if (parts.size == 2) {
                                                onOpenRepo(parts[0], parts[1])
                                            }
                                        },
                                        modifier = Modifier.animateItem(),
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
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val relativeTime = remember(repo.updatedAtRelative) {
        formatRelativeTime(repo.updatedAtRelative)
    }

    LitHubGroupedCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LitHubAvatar(
                avatarUrl = repo.ownerAvatarUrl,
                fallbackName = repo.owner,
                size = 22.dp,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Normal,
                        ),
                    ) {
                        append("${repo.owner} / ")
                    }
                    withStyle(
                        SpanStyle(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    ) {
                        append(repo.name)
                    }
                },
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (relativeTime.isNotBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = relativeTime,
                    style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                    color = extended.textTertiary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        if (repo.description.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = repo.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (repo.primaryLanguage.isNotBlank()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LitHubLanguageDot(language = repo.primaryLanguage, size = 9.dp)
                    Text(
                        text = repo.primaryLanguage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = LitHubIcons.StarOutline,
                    contentDescription = "Stars",
                    modifier = Modifier.size(14.dp),
                    tint = extended.amber,
                )
                Text(
                    text = formatCompactCount(repo.starsCount),
                    style = LitHubNumericTextStyle.copy(fontSize = 12.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            if (repo.forksCount > 0) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = LitHubIcons.CallSplit,
                        contentDescription = "Forks",
                        modifier = Modifier.size(13.dp),
                        tint = extended.textTertiary,
                    )
                    Text(
                        text = formatCompactCount(repo.forksCount),
                        style = LitHubNumericTextStyle.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                        color = extended.textTertiary,
                        maxLines = 1,
                    )
                }
            }
        }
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

    LitHubGroupedCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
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
                            .clip(CircleShape)
                            .background(extended.surfaceInset)
                            .border(0.5.dp, extended.cardBorder, CircleShape)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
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
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = LitHubIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = extended.textTertiary,
            )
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

    LitHubGroupedCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = LitHubIcons.BugReport,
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
                        style = LitHubMonoMetaTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (relativeTime.isNotBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = relativeTime,
                            style = MaterialTheme.typography.labelMedium.tabularNumbers(),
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

    LitHubGroupedCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = LitHubIcons.MergeType,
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
                        style = LitHubMonoMetaTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (relativeTime.isNotBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = relativeTime,
                            style = MaterialTheme.typography.labelMedium.tabularNumbers(),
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
}

@Composable
private fun CodeMatchResultCard(
    match: CodeSearchMatch,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors

    LitHubGroupedCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = onClick,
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
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = LitHubIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = extended.textTertiary,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(extended.surfaceInset)
                .border(0.5.dp, extended.cardBorder, CircleShape)
                .padding(horizontal = 9.dp, vertical = 3.dp),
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
                    .clip(RoundedCornerShape(8.dp))
                    .background(extended.surfaceInset)
                    .border(0.5.dp, extended.cardBorder, RoundedCornerShape(8.dp))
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
private fun ScopeEmptyResult(
    scopeName: String,
    query: String,
    onClearQuery: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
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
