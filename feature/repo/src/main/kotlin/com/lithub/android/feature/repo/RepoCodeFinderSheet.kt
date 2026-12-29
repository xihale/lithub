package com.lithub.android.feature.repo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubFilterChip
import com.lithub.android.core.designsystem.component.LitHubFullScreenSheetScaffold
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubIconButton
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubSearchField
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

private const val CODE_FINDER_FILTER_DEBOUNCE_MS = 120L
private const val CODE_FINDER_SYNC_FILTER_THRESHOLD = 200

@Composable
internal fun CodeFinderSheet(
    owner: String,
    repoName: String,
    branch: String,
    state: RepoCodePowerUiState,
    fileQueryFlow: StateFlow<String>,
    codeQueryFlow: StateFlow<String>,
    onSelectMode: (CodeFinderMode) -> Unit,
    onFileQueryChange: (String) -> Unit,
    onCodeQueryChange: (String) -> Unit,
    onSubmitCodeSearch: () -> Unit,
    onRetryTree: () -> Unit,
    onOpenFilePath: (String, Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val fileQuery by fileQueryFlow.collectAsStateWithLifecycle()
    val codeQuery by codeQueryFlow.collectAsStateWithLifecycle()
    val filteredPaths by rememberFilteredCodePaths(
        indexedFilePaths = state.indexedFilePaths,
        fileQuery = fileQuery,
    )

    LitHubFullScreenSheetScaffold(
        title = stringResource(R.string.repo_code_find_in_repo, repoName),
        subtitle = "$owner/$repoName · $branch",
        onBack = onDismiss,
        navigationContentDescription = stringResource(R.string.repo_back_cd),
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .imePadding(),
        ) {
            CodeFinderModeChipsRow(
                finderMode = state.finderMode,
                onSelectMode = onSelectMode,
            )
            CodeFinderSearchInput(
                owner = owner,
                repoName = repoName,
                state = state,
                fileQuery = fileQuery,
                codeQuery = codeQuery,
                onFileQueryChange = onFileQueryChange,
                onCodeQueryChange = onCodeQueryChange,
                onSubmitCodeSearch = onSubmitCodeSearch,
            )
            Spacer(modifier = Modifier.height(6.dp))
            CodeFinderModeContent(
                owner = owner,
                repoName = repoName,
                branch = branch,
                state = state,
                fileQuery = fileQuery,
                codeQuery = codeQuery,
                filteredPaths = filteredPaths,
                onFileQueryChange = onFileQueryChange,
                onCodeQueryChange = onCodeQueryChange,
                onSubmitCodeSearch = onSubmitCodeSearch,
                onRetryTree = onRetryTree,
                onOpenFilePath = onOpenFilePath,
            )
        }
    }
}

@Composable
private fun ColumnScope.CodeFinderModeContent(
    owner: String,
    repoName: String,
    branch: String,
    state: RepoCodePowerUiState,
    fileQuery: String,
    codeQuery: String,
    filteredPaths: List<String>,
    onFileQueryChange: (String) -> Unit,
    onCodeQueryChange: (String) -> Unit,
    onSubmitCodeSearch: () -> Unit,
    onRetryTree: () -> Unit,
    onOpenFilePath: (String, Int?) -> Unit,
) {
    if (state.finderMode == CodeFinderMode.FILES) {
        CodeFinderFilesContent(
            branch = branch,
            state = state,
            fileQuery = fileQuery,
            filteredPaths = filteredPaths,
            onFileQueryChange = onFileQueryChange,
            onRetryTree = onRetryTree,
            onOpenFilePath = onOpenFilePath,
        )
    } else {
        CodeFinderCodeSearchContent(
            owner = owner,
            repoName = repoName,
            state = state,
            codeQuery = codeQuery,
            onCodeQueryChange = onCodeQueryChange,
            onSubmitCodeSearch = onSubmitCodeSearch,
            onOpenFilePath = onOpenFilePath,
        )
    }
}

@Composable
private fun rememberFilteredCodePaths(
    indexedFilePaths: List<IndexedFilePath>,
    fileQuery: String,
) = produceState(
    initialValue =
        remember(indexedFilePaths, fileQuery) {
            if (indexedFilePaths.size <= CODE_FINDER_SYNC_FILTER_THRESHOLD || fileQuery.isBlank()) {
                filterAndRankFilePaths(indexedFilePaths, fileQuery)
            } else {
                emptyList()
            }
        },
    indexedFilePaths,
    fileQuery,
) {
    val shouldFilterSync = indexedFilePaths.size <= CODE_FINDER_SYNC_FILTER_THRESHOLD || fileQuery.isBlank()
    if (shouldFilterSync) {
        value = filterAndRankFilePaths(indexedFilePaths, fileQuery)
        return@produceState
    }
    delay(CODE_FINDER_FILTER_DEBOUNCE_MS)
    value =
        withContext(Dispatchers.Default) {
            filterAndRankFilePaths(indexedFilePaths, fileQuery)
        }
}

@Composable
private fun CodeFinderModeChipsRow(
    finderMode: CodeFinderMode,
    onSelectMode: (CodeFinderMode) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LitHubFilterChip(
            selected = finderMode == CodeFinderMode.FILES,
            onClick = { onSelectMode(CodeFinderMode.FILES) },
            label = { Text(stringResource(R.string.repo_code_jump_to_file)) },
            leadingIcon = {
                Icon(
                    imageVector = LitHubIcons.Description,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            },
        )
        LitHubFilterChip(
            selected = finderMode == CodeFinderMode.CODE_SEARCH,
            onClick = { onSelectMode(CodeFinderMode.CODE_SEARCH) },
            label = { Text(stringResource(R.string.repo_code_search_code)) },
            leadingIcon = {
                Icon(
                    imageVector = LitHubIcons.Code,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            },
        )
    }
}

@Composable
private fun CodeFinderSearchInput(
    owner: String,
    repoName: String,
    state: RepoCodePowerUiState,
    fileQuery: String,
    codeQuery: String,
    onFileQueryChange: (String) -> Unit,
    onCodeQueryChange: (String) -> Unit,
    onSubmitCodeSearch: () -> Unit,
) {
    if (state.finderMode == CodeFinderMode.FILES) {
        LitHubSearchField(
            value = fileQuery,
            onValueChange = onFileQueryChange,
            placeholder = stringResource(R.string.repo_code_filter_paths_placeholder),
            clearContentDescription = stringResource(R.string.repo_code_clear_query_cd),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    } else {
        LitHubSearchField(
            value = codeQuery,
            onValueChange = onCodeQueryChange,
            placeholder = stringResource(R.string.repo_code_search_placeholder, owner, repoName),
            onSearch = onSubmitCodeSearch,
            clearContentDescription = stringResource(R.string.repo_code_clear_query_cd),
            leadingIcon = {
                Icon(
                    imageVector = LitHubIcons.Code,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            },
            trailingContent = {
                LitHubIconButton(
                    onClick = onSubmitCodeSearch,
                    enabled = codeQuery.isNotBlank() && !state.isSearchingCode,
                ) {
                    Icon(
                        imageVector = LitHubIcons.Search,
                        contentDescription = stringResource(R.string.repo_code_search_code),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun ColumnScope.CodeFinderFilesContent(
    branch: String,
    state: RepoCodePowerUiState,
    fileQuery: String,
    filteredPaths: List<String>,
    onFileQueryChange: (String) -> Unit,
    onRetryTree: () -> Unit,
    onOpenFilePath: (String, Int?) -> Unit,
) {
    when {
        state.isLoadingTree -> LitHubListSkeleton(itemCount = 6)
        state.treeError != null ->
            Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                LitHubErrorState(error = state.treeError, onRetry = onRetryTree)
            }
        filteredPaths.isEmpty() ->
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
            ) {
                val hasQuery = fileQuery.isNotBlank()
                LitHubEmptyState(
                    title =
                        stringResource(
                            if (hasQuery) R.string.repo_code_no_matching_files else R.string.repo_code_no_files_in_tree,
                        ),
                    subtitle =
                        if (hasQuery) {
                            stringResource(R.string.repo_code_no_matching_files_subtitle, fileQuery)
                        } else {
                            stringResource(R.string.repo_code_no_files_in_tree_subtitle, branch)
                        },
                    icon = LitHubIcons.Search,
                    actionLabel = if (hasQuery) stringResource(R.string.repo_clear_search_cd) else null,
                    onAction = if (hasQuery) ({ onFileQueryChange("") }) else null,
                )
            }
        else ->
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                itemsIndexed(
                    items = filteredPaths,
                    key = { _, path -> path },
                    contentType = { _, _ -> "finder_file_path" },
                ) { index, path ->
                    CodeFinderFilePathRow(path = path, onClick = { onOpenFilePath(path, null) })
                    if (index < filteredPaths.lastIndex) {
                        LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                    }
                }
            }
    }
}

@Composable
private fun CodeFinderFilePathRow(
    path: String,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val fileName = path.substringAfterLast('/')
    val parentDir = path.substringBeforeLast('/', missingDelimiterValue = "")
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = LitHubIcons.Description,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = fileName,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (parentDir.isNotEmpty()) {
                Text(
                    text = parentDir,
                    style = LitHubMonoMetaTextStyle,
                    color = extended.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = LitHubIcons.ChevronRight,
            contentDescription = null,
            tint = extended.textTertiary,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun ColumnScope.CodeFinderCodeSearchContent(
    owner: String,
    repoName: String,
    state: RepoCodePowerUiState,
    codeQuery: String,
    onCodeQueryChange: (String) -> Unit,
    onSubmitCodeSearch: () -> Unit,
    onOpenFilePath: (String, Int?) -> Unit,
) {
    when {
        state.isSearchingCode -> LitHubListSkeleton(itemCount = 5)
        state.codeSearchError != null ->
            Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                LitHubErrorState(error = state.codeSearchError, onRetry = onSubmitCodeSearch)
            }
        !state.hasSearchedCode ->
            Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                LitHubEmptyState(
                    title = stringResource(R.string.repo_code_search_empty_title),
                    subtitle = stringResource(R.string.repo_code_search_empty_subtitle),
                    icon = LitHubIcons.Code,
                )
            }
        state.codeMatches.isEmpty() ->
            CodeFinderNoCodeMatchesEmptyState(
                owner = owner,
                repoName = repoName,
                codeQuery = codeQuery,
                onCodeQueryChange = onCodeQueryChange,
            )
        else ->
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                itemsIndexed(
                    items = state.codeMatches,
                    key = { _, match -> match.id },
                    contentType = { _, _ -> "code_search_match" },
                ) { index, match ->
                    RepoCodeSearchResultRow(
                        match = match,
                        onClick = {
                            onOpenFilePath(
                                match.filePath,
                                match.lineNumber.takeIf { it > 0 },
                            )
                        },
                    )
                    if (index < state.codeMatches.lastIndex) {
                        LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                    }
                }
            }
    }
}

@Composable
private fun ColumnScope.CodeFinderNoCodeMatchesEmptyState(
    owner: String,
    repoName: String,
    codeQuery: String,
    onCodeQueryChange: (String) -> Unit,
) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
    ) {
        val hasQuery = codeQuery.isNotBlank()
        LitHubEmptyState(
            title = stringResource(R.string.repo_code_no_matches_title),
            subtitle =
                stringResource(
                    R.string.repo_code_no_matches_subtitle,
                    codeQuery,
                    owner,
                    repoName,
                ),
            icon = LitHubIcons.Search,
            actionLabel = if (hasQuery) stringResource(R.string.repo_clear_search_cd) else null,
            onAction = if (hasQuery) ({ onCodeQueryChange("") }) else null,
        )
    }
}
