package com.lithub.android.feature.search

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.component.LitHubStatusPill
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(
    onOpenRepo: (owner: String, name: String) -> Unit = { _, _ -> },
    onOpenPr: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    SearchCodeScreen(
        onOpenRepo = onOpenRepo,
        onOpenPr = onOpenPr,
        modifier = modifier,
        viewModel = viewModel,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SearchCodeScreen(
    onOpenRepo: (owner: String, name: String) -> Unit = { _, _ -> },
    onOpenPr: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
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

            SearchInputBar(
                query = uiState.query,
                onQueryChange = viewModel::onQueryChange,
                onClear = viewModel::clearQuery,
            )

            Spacer(modifier = Modifier.height(12.dp))

            ScopeFilterRow(
                activeScope = uiState.activeScope,
                onSelectScope = viewModel::selectScope,
            )

            Spacer(modifier = Modifier.height(14.dp))

            AnimatedContent(
                targetState = uiState.activeScope,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                transitionSpec = {
                    fadeIn(motionScheme.fastEffectsSpec()) togetherWith fadeOut(motionScheme.fastEffectsSpec())
                },
                label = "searchScopeContent",
            ) { scope ->
                when (scope) {
                    SearchScope.REPOS -> {
                        ReposResultsList(
                            repos = uiState.repos,
                            query = uiState.query,
                            onClearQuery = viewModel::clearQuery,
                            onOpenRepo = onOpenRepo,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    SearchScope.CODE -> {
                        CodeMatchesResultsList(
                            matches = uiState.codeMatches,
                            query = uiState.query,
                            onClearQuery = viewModel::clearQuery,
                            onOpenRepo = onOpenRepo,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    SearchScope.ISSUES -> {
                        IssuesResultsList(
                            issues = uiState.issues,
                            query = uiState.query,
                            onClearQuery = viewModel::clearQuery,
                            onOpenIssue = { issue ->
                                val parts = issue.repoFullName.split("/")
                                if (parts.size == 2) {
                                    onOpenRepo(parts[0], parts[1])
                                } else {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Opened #${issue.number}")
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    SearchScope.PRS -> {
                        PrsResultsList(
                            pullRequests = uiState.pullRequests,
                            query = uiState.query,
                            onClearQuery = viewModel::clearQuery,
                            onOpenPr = onOpenPr,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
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
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val motionScheme = MaterialTheme.motionScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        shape = CircleShape,
        color = extended.cardSurface,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = LitHubIcons.Search,
                contentDescription = "Search",
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.outline,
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
                        text = "Search GitHub repositories & code",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.outline,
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
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            AnimatedVisibility(
                visible = query.isNotEmpty(),
                enter = fadeIn(motionScheme.fastEffectsSpec()) + scaleIn(animationSpec = motionScheme.fastSpatialSpec()),
                exit = fadeOut(motionScheme.fastEffectsSpec()) + scaleOut(animationSpec = motionScheme.fastSpatialSpec()),
            ) {
                IconButton(onClick = onClear) {
                    Icon(
                        imageVector = LitHubIcons.Close,
                        contentDescription = "Clear search",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.outline,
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
    val motionScheme = MaterialTheme.motionScheme
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(SearchScope.entries, key = { it.name }) { scope ->
            val selected = scope == activeScope
            val containerColor by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                animationSpec = motionScheme.fastEffectsSpec(),
                label = "scopeChipBg",
            )
            val contentColor by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = motionScheme.fastEffectsSpec(),
                label = "scopeChipFg",
            )
            Surface(
                onClick = { onSelectScope(scope) },
                shape = CircleShape,
                color = containerColor,
                modifier = Modifier.heightIn(min = 44.dp),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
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
    }
}

@Composable
private fun CodeMatchesResultsList(
    matches: List<CodeSearchMatch>,
    query: String,
    onClearQuery: () -> Unit,
    onOpenRepo: (owner: String, name: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (matches.isEmpty()) {
        SearchEmptyState(
            scopeLabel = "code",
            query = query,
            onClearQuery = onClearQuery,
            modifier = modifier,
        )
        return
    }

    val extended = LitHubTheme.extendedColors
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        itemsIndexed(
            items = matches,
            key = { _, match -> match.id },
            contentType = { _, _ -> "code-match-row" },
        ) { index, match ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem(),
                shape = groupedItemShape(index, matches.size),
                color = extended.cardSurface,
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val parts = match.repoFullName.split("/")
                                if (parts.size == 2) {
                                    onOpenRepo(parts[0], parts[1])
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = LitHubIcons.Description,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.outline,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = match.filePath,
                                style = LitHubMonoMetaTextStyle.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.MiddleEllipsis,
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = match.repoFullName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (match.matchedLine.isNotBlank() && match.matchedLine != match.filePath) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(extended.codeWell)
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = match.matchedLine,
                                        style = LitHubCodeTextStyle,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = LitHubIcons.ChevronRight,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.outline,
                        )
                    }
                    if (index < matches.lastIndex) {
                        LitHubHairlineDivider(startIndent = 46.dp, endIndent = 16.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReposResultsList(
    repos: List<RepoSummary>,
    query: String,
    onClearQuery: () -> Unit,
    onOpenRepo: (owner: String, name: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (repos.isEmpty()) {
        SearchEmptyState(
            scopeLabel = "repositories",
            query = query,
            onClearQuery = onClearQuery,
            modifier = modifier,
        )
        return
    }

    val extended = LitHubTheme.extendedColors
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        itemsIndexed(
            items = repos,
            key = { _, repo -> repo.id },
            contentType = { _, _ -> "repo-result-row" },
        ) { index, repo ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem(),
                shape = groupedItemShape(index, repos.size),
                color = extended.cardSurface,
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenRepo(repo.owner, repo.name) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${repo.owner} / ${repo.name}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (repo.description.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = repo.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color(repo.languageColorHex)),
                                    )
                                    Text(
                                        text = repo.primaryLanguage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.StarOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.outline,
                                    )
                                    Text(
                                        text = repo.starsCount.toString(),
                                        style = LitHubMonoMetaTextStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = LitHubIcons.ChevronRight,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.outline,
                        )
                    }
                    if (index < repos.lastIndex) {
                        LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun IssuesResultsList(
    issues: List<IssueSearchItem>,
    query: String,
    onClearQuery: () -> Unit,
    onOpenIssue: (IssueSearchItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (issues.isEmpty()) {
        SearchEmptyState(
            scopeLabel = "issues",
            query = query,
            onClearQuery = onClearQuery,
            modifier = modifier,
        )
        return
    }

    val extended = LitHubTheme.extendedColors
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        itemsIndexed(
            items = issues,
            key = { _, issue -> "${issue.repoFullName}#${issue.number}" },
            contentType = { _, _ -> "issue-result-row" },
        ) { index, issue ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem(),
                shape = groupedItemShape(index, issues.size),
                color = extended.cardSurface,
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenIssue(issue) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = LitHubIcons.Adjust,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp),
                            tint = if (issue.isOpen) extended.emerald else extended.purple,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = issue.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${issue.repoFullName} #${issue.number}",
                                    style = LitHubMonoMetaTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (issue.label.isNotBlank()) {
                                    LitHubStatusPill(label = issue.label, tone = LitHubStatusTone.NEUTRAL)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = LitHubIcons.ChevronRight,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.outline,
                        )
                    }
                    if (index < issues.lastIndex) {
                        LitHubHairlineDivider(startIndent = 46.dp, endIndent = 16.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun PrsResultsList(
    pullRequests: List<PullRequestDetail>,
    query: String,
    onClearQuery: () -> Unit,
    onOpenPr: (repoFullName: String, number: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (pullRequests.isEmpty()) {
        SearchEmptyState(
            scopeLabel = "pull requests",
            query = query,
            onClearQuery = onClearQuery,
            modifier = modifier,
        )
        return
    }

    val extended = LitHubTheme.extendedColors
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        itemsIndexed(
            items = pullRequests,
            key = { _, pr -> pr.id },
            contentType = { _, _ -> "pr-result-row" },
        ) { index, pr ->
            val tone = when (pr.state) {
                PrState.OPEN -> LitHubStatusTone.OPEN
                PrState.MERGED -> LitHubStatusTone.MERGED
                PrState.CLOSED -> LitHubStatusTone.CLOSED
                PrState.DRAFT -> LitHubStatusTone.NEUTRAL
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem(),
                shape = groupedItemShape(index, pullRequests.size),
                color = extended.cardSurface,
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenPr(pr.repoFullName, pr.number) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = LitHubIcons.MergeType,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp),
                            tint = when (pr.state) {
                                PrState.OPEN -> extended.emerald
                                PrState.MERGED -> extended.purple
                                PrState.CLOSED -> extended.coral
                                PrState.DRAFT -> MaterialTheme.colorScheme.outline
                            },
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pr.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LitHubStatusPill(
                                    label = pr.state.name.lowercase().replaceFirstChar { it.uppercase() },
                                    tone = tone,
                                )
                                Text(
                                    text = "${pr.repoFullName} #${pr.number}",
                                    style = LitHubMonoMetaTextStyle,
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
                            tint = MaterialTheme.colorScheme.outline,
                        )
                    }
                    if (index < pullRequests.lastIndex) {
                        LitHubHairlineDivider(startIndent = 46.dp, endIndent = 16.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchEmptyState(
    scopeLabel: String,
    query: String,
    onClearQuery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        LitHubGroupedCard(contentPadding = PaddingValues(20.dp)) {
            Text(
                text = if (query.isBlank()) {
                    "Search GitHub repositories & code"
                } else {
                    "No matching $scopeLabel"
                },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (query.isBlank()) {
                    "Type a keyword above to search $scopeLabel on GitHub."
                } else {
                    "Nothing in $scopeLabel matched \"$query\"."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (query.isNotBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    onClick = onClearQuery,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.heightIn(min = 44.dp),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Clear search",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

private fun groupedItemShape(index: Int, count: Int): Shape = when {
    count <= 1 -> RoundedCornerShape(12.dp)
    index == 0 -> RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
    index == count - 1 -> RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
    else -> RectangleShape
}
