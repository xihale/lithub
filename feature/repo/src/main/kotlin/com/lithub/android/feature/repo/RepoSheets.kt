package com.lithub.android.feature.repo

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubLabelChip
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubMarkdown
import com.lithub.android.core.designsystem.component.formatCompactCount
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubNumericTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.CommitDetail
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.DiffLineType
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.ReleaseItem
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoContentItem
import com.lithub.android.core.model.UserSummary
import com.lithub.android.core.model.WorkflowJobItem
import com.lithub.android.core.model.WorkflowRunItem
import com.lithub.android.core.model.WorkflowStepItem
import java.util.Locale

@Composable
private fun RepoMicroTag(
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(containerColor)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (leadingIcon != null) {
            leadingIcon()
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun RepoSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(extended.surfaceInset)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .then(
                        if (selected) {
                            Modifier
                                .background(extended.cardSurface)
                                .border(0.5.dp, extended.cardBorder, RoundedCornerShape(9.dp))
                        } else {
                            Modifier
                        },
                    )
                    .clickable { onSelect(index) }
                    .padding(vertical = 8.dp, horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// --- 1. Branch & Tag Switcher Sheet ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BranchTagSwitcherSheet(
    state: RepoBranchSheetState,
    activeBranch: String,
    defaultBranch: String,
    onSelectTab: (Int) -> Unit,
    onSelectRef: (String) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Switch branch or tag",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            RepoSegmentedControl(
                options = listOf(
                    if (state.branches.isNotEmpty()) "Branches (${state.branches.size})" else "Branches",
                    if (state.tags.isNotEmpty()) "Tags (${state.tags.size})" else "Tags",
                ),
                selectedIndex = state.selectedTab,
                onSelect = onSelectTab,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            val isLoading = if (state.selectedTab == 0) state.isLoadingBranches else state.isLoadingTags
            val items = if (state.selectedTab == 0) state.branches else state.tags

            when {
                isLoading && items.isEmpty() -> {
                    LitHubListSkeleton(itemCount = 4)
                }

                state.errorMessage != null && items.isEmpty() -> {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        LitHubErrorState(
                            message = state.errorMessage,
                            onRetry = onRetry,
                        )
                    }
                }

                items.isEmpty() -> {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        LitHubEmptyState(
                            title = if (state.selectedTab == 0) "No branches found" else "No tags found",
                            subtitle = if (state.selectedTab == 0) {
                                "This repository has no visible branches."
                            } else {
                                "No Git tags have been published yet."
                            },
                            icon = if (state.selectedTab == 0) LitHubIcons.AccountTree else LitHubIcons.LocalOffer,
                        )
                    }
                }

                else -> {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp),
                        ) {
                            itemsIndexed(
                                items = items,
                                key = { _, item -> "${state.selectedTab}_${item.name}" },
                            ) { index, item ->
                                BranchTagRow(
                                    item = item,
                                    isTag = state.selectedTab == 1,
                                    isSelected = item.name == activeBranch,
                                    isDefault = state.selectedTab == 0 && item.name == defaultBranch,
                                    onClick = { onSelectRef(item.name) },
                                )
                                if (index < items.lastIndex) {
                                    LitHubHairlineDivider(startIndent = 46.dp, endIndent = 0.dp)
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
private fun BranchTagRow(
    item: RepoBranchItem,
    isTag: Boolean,
    isSelected: Boolean,
    isDefault: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = if (isTag) LitHubIcons.LocalOffer else LitHubIcons.AccountTree,
            contentDescription = null,
            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isDefault) {
                    RepoMicroTag(
                        label = "Default",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                    )
                } else if (item.isProtected) {
                    RepoMicroTag(
                        label = "Protected",
                        containerColor = LitHubTheme.extendedColors.surfaceInset,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (item.sha.isNotBlank()) {
                Text(
                    text = item.sha.take(7),
                    style = LitHubMonoMetaTextStyle,
                    color = LitHubTheme.extendedColors.textTertiary,
                    maxLines = 1,
                )
            }
        }
        if (isSelected) {
            Icon(
                imageVector = LitHubIcons.Check,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

// --- 2. Enhanced Code Browser Sheet ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CodeBrowserScreen(
    owner: String,
    repoName: String,
    branch: String,
    browserState: RepoCodeBrowserState,
    onNavigateUp: () -> Unit,
    onNavigateToPath: (String) -> Unit,
    onOpenItem: (RepoContentItem) -> Unit,
    onRetry: () -> Unit,
    onCopyFile: (String) -> Unit,
    onOpenInBrowser: (String) -> Unit,
) {
    val selectedFile = browserState.selectedFile
    var wrapLines by rememberSaveable(selectedFile?.path) { mutableStateOf(false) }
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BackHandler(onBack = onNavigateUp)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(
                            imageVector = LitHubIcons.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                title = {
                    if (selectedFile != null) {
                        val fileName = selectedFile.path.substringAfterLast('/')
                        val metaDetail = if (browserState.selectedFileSize > 0L) {
                            "${selectedFile.path} · ${formatByteSize(browserState.selectedFileSize)}"
                        } else {
                            val count = selectedFile.lines.size
                            "${selectedFile.path} · $count ${if (count == 1) "line" else "lines"}"
                        }
                        Column {
                            Text(
                                text = fileName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = metaDetail,
                                style = LitHubMetaTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        val dirTitle = browserState.currentPath
                            .substringAfterLast('/', missingDelimiterValue = "")
                            .ifBlank { repoName }
                        Column {
                            Text(
                                text = dirTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = branch,
                                style = LitHubMonoMetaTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                actions = {
                    if (selectedFile != null) {
                        IconButton(
                            onClick = { wrapLines = !wrapLines },
                            colors = if (wrapLines) {
                                IconButtonDefaults.iconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.primary,
                                )
                            } else {
                                IconButtonDefaults.iconButtonColors(
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                        ) {
                            Icon(
                                imageVector = LitHubIcons.WrapText,
                                contentDescription = if (wrapLines) "Disable line wrap" else "Wrap lines",
                            )
                        }
                        IconButton(
                            onClick = { onCopyFile(selectedFile.lines.joinToString("\n")) },
                        ) {
                            Icon(
                                imageVector = LitHubIcons.ContentCopy,
                                contentDescription = "Copy file",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = {
                                val url = "https://github.com/$owner/$repoName/blob/$branch/${selectedFile.path}"
                                onOpenInBrowser(url)
                            },
                        ) {
                            Icon(
                                imageVector = LitHubIcons.OpenInNew,
                                contentDescription = "Open in browser",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (selectedFile == null && browserState.currentPath.isNotEmpty()) {
                CodeBreadcrumbBar(
                    repoName = repoName,
                    currentPath = browserState.currentPath,
                    isFile = false,
                    onSelectPath = onNavigateToPath,
                )
            }
            LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)

            when {
                browserState.isLoading -> {
                    LitHubListSkeleton(itemCount = 8)
                }

                browserState.errorMessage != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                    ) {
                        LitHubErrorState(
                            message = browserState.errorMessage,
                            onRetry = onRetry,
                        )
                    }
                }

                selectedFile != null -> {
                    CodeFileViewer(
                        codeFile = selectedFile,
                        wrapLines = wrapLines,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                }

                browserState.entries.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                    ) {
                        LitHubEmptyState(
                            title = "Empty directory",
                            subtitle = "No files found at this path on $branch.",
                            icon = LitHubIcons.FolderOpen,
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = navBarBottom + 16.dp),
                    ) {
                        itemsIndexed(
                            items = browserState.entries,
                            key = { _, item -> "${item.type}:${item.path}" },
                        ) { index, item ->
                            CodeDirectoryRow(
                                item = item,
                                onClick = { onOpenItem(item) },
                            )
                            if (index < browserState.entries.lastIndex) {
                                LitHubHairlineDivider(startIndent = 52.dp, endIndent = 0.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeBreadcrumbBar(
    repoName: String,
    currentPath: String,
    isFile: Boolean,
    onSelectPath: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val segments = remember(currentPath) {
        currentPath.split('/').filter { it.isNotBlank() }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(extended.surfaceInset.copy(alpha = 0.6f))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = repoName,
            style = LitHubMonoMetaTextStyle.copy(
                fontWeight = if (segments.isEmpty()) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (segments.isEmpty()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable { onSelectPath("") }
                .padding(horizontal = 4.dp, vertical = 2.dp),
        )
        segments.forEachIndexed { index, segment ->
            Text(
                text = "/",
                style = LitHubMonoMetaTextStyle,
                color = extended.textTertiary,
            )
            val isLast = index == segments.lastIndex
            val isClickable = !(isLast && isFile)
            val targetPath = segments.take(index + 1).joinToString("/")
            Text(
                text = segment,
                style = LitHubMonoMetaTextStyle.copy(
                    fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = when {
                    isLast -> MaterialTheme.colorScheme.onSurface
                    else -> MaterialTheme.colorScheme.primary
                },
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .then(
                        if (isClickable) {
                            Modifier.clickable { onSelectPath(targetPath) }
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun CodeDirectoryRow(
    item: RepoContentItem,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            imageVector = if (item.isDirectory) LitHubIcons.Folder else LitHubIcons.Description,
            contentDescription = null,
            tint = if (item.isDirectory) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = item.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!item.isDirectory && item.size > 0L) {
            Text(
                text = formatByteSize(item.size),
                style = LitHubMetaTextStyle,
                color = LitHubTheme.extendedColors.textTertiary,
            )
        }
        Icon(
            imageVector = LitHubIcons.ChevronRight,
            contentDescription = null,
            tint = LitHubTheme.extendedColors.textTertiary,
            modifier = Modifier.size(18.dp),
        )
    }
}

private const val CODE_VIEWER_CHUNK_SIZE = 120
private const val CODE_VIEWER_INITIAL_MAX_LINES = 2000

@Composable
private fun CodeFileViewer(
    codeFile: CodeFile,
    wrapLines: Boolean,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var showAllLines by remember(codeFile.path) { mutableStateOf(false) }

    if (codeFile.lines.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(extended.codeWell)
                .padding(16.dp),
        ) {
            LitHubEmptyState(
                title = "Empty file",
                subtitle = "This file contains no text.",
                icon = LitHubIcons.Description,
            )
        }
        return
    }

    val totalLines = codeFile.lines.size
    val hasMoreLines = !showAllLines && totalLines > CODE_VIEWER_INITIAL_MAX_LINES
    val visibleLines = remember(codeFile.lines, showAllLines) {
        if (showAllLines || totalLines <= CODE_VIEWER_INITIAL_MAX_LINES) {
            codeFile.lines
        } else {
            codeFile.lines.take(CODE_VIEWER_INITIAL_MAX_LINES)
        }
    }

    val gutterWidth = remember(totalLines) {
        when {
            totalLines >= 10000 -> 60.dp
            totalLines >= 1000 -> 52.dp
            totalLines >= 100 -> 44.dp
            else -> 36.dp
        }
    }

    val keywordColor = MaterialTheme.colorScheme.primary
    val stringColor = extended.emerald
    val commentColor = extended.textTertiary
    val numberColor = extended.amber
    val annotationColor = extended.purple
    val defaultColor = MaterialTheme.colorScheme.onSurface
    val hairlineColor = extended.hairline

    if (!wrapLines) {
        val vScrollState = rememberScrollState()
        val hScrollState = rememberScrollState()

        val lineChunks = remember(visibleLines) {
            visibleLines.chunked(CODE_VIEWER_CHUNK_SIZE)
        }
        val gutterChunks = remember(lineChunks) {
            var lineNumber = 1
            lineChunks.map { chunk ->
                val start = lineNumber
                lineNumber += chunk.size
                (start until lineNumber).joinToString(separator = "\n")
            }
        }
        val highlightedChunks = remember(
            lineChunks,
            keywordColor,
            stringColor,
            commentColor,
            numberColor,
            annotationColor,
            defaultColor,
        ) {
            lineChunks.map { chunk ->
                highlightCodeChunk(
                    lines = chunk,
                    keywordColor = keywordColor,
                    stringColor = stringColor,
                    commentColor = commentColor,
                    numberColor = numberColor,
                    annotationColor = annotationColor,
                    defaultColor = defaultColor,
                )
            }
        }

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(extended.codeWell)
                .verticalScroll(vScrollState)
                .padding(bottom = navBarBottom + 16.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                // Pinned left line-number gutter
                Column(
                    modifier = Modifier
                        .widthIn(min = gutterWidth)
                        .drawBehind {
                            drawLine(
                                color = hairlineColor,
                                start = Offset(size.width, 0f),
                                end = Offset(size.width, size.height),
                                strokeWidth = 0.5.dp.toPx(),
                            )
                        }
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    gutterChunks.forEach { gutterText ->
                        Text(
                            text = gutterText,
                            style = LitHubCodeTextStyle,
                            color = extended.textTertiary,
                            textAlign = TextAlign.End,
                            softWrap = false,
                        )
                    }
                }

                // Single unified horizontal-scroll code viewport
                SelectionContainer(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(hScrollState)
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                    ) {
                        Column {
                            highlightedChunks.forEach { chunkText ->
                                Text(
                                    text = chunkText,
                                    style = LitHubCodeTextStyle,
                                    color = defaultColor,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }

            if (hasMoreLines) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    FilledTonalButton(
                        onClick = { showAllLines = true },
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            text = "Show all $totalLines lines",
                            style = MaterialTheme.typography.labelLarge.tabularNumbers(),
                        )
                    }
                }
            }
        }
    } else {
        SelectionContainer(
            modifier = modifier
                .fillMaxSize()
                .background(extended.codeWell),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 12.dp, bottom = navBarBottom + 24.dp),
            ) {
                itemsIndexed(
                    items = visibleLines,
                    key = { index, _ -> index },
                ) { index, line ->
                    val highlighted = remember(
                        line,
                        keywordColor,
                        stringColor,
                        commentColor,
                        numberColor,
                        annotationColor,
                        defaultColor,
                    ) {
                        highlightCodeLine(
                            line = line.replace("\t", "    "),
                            keywordColor = keywordColor,
                            stringColor = stringColor,
                            commentColor = commentColor,
                            numberColor = numberColor,
                            annotationColor = annotationColor,
                            defaultColor = defaultColor,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = (index + 1).toString(),
                            style = LitHubCodeTextStyle,
                            color = extended.textTertiary,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier
                                .widthIn(min = gutterWidth)
                                .padding(horizontal = 10.dp),
                        )
                        Text(
                            text = highlighted,
                            style = LitHubCodeTextStyle,
                            color = defaultColor,
                            softWrap = true,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 10.dp, end = 12.dp),
                        )
                    }
                }

                if (hasMoreLines) {
                    item(key = "show_all_lines") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            FilledTonalButton(
                                onClick = { showAllLines = true },
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text(
                                    text = "Show all $totalLines lines",
                                    style = MaterialTheme.typography.labelLarge.tabularNumbers(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private val CodeKeywords = setOf(
    "fun", "val", "var", "class", "object", "interface", "enum", "sealed", "data",
    "private", "public", "internal", "protected", "override", "suspend", "inline",
    "return", "if", "else", "when", "for", "while", "try", "catch", "finally", "throw",
    "import", "package", "true", "false", "null", "this", "super", "companion",
    "const", "let", "function", "async", "await", "export", "default", "from", "type",
    "def", "lambda", "pass", "yield", "with", "as", "in", "is", "not", "and", "or",
    "struct", "impl", "fn", "pub", "mod", "use", "match", "mut", "static", "void",
    "int", "long", "boolean", "string", "float", "double", "new", "extends", "implements",
)

private val CodeTokenRegex = Regex(
    """(//.*$|#.*$|/\*.*?\*/|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|@[A-Za-z_][A-Za-z0-9_]*|\b\d+(?:\.\d+)?\b|\b[A-Za-z_][A-Za-z0-9_]*\b)""",
)

private fun highlightCodeChunk(
    lines: List<String>,
    keywordColor: Color,
    stringColor: Color,
    commentColor: Color,
    numberColor: Color,
    annotationColor: Color,
    defaultColor: Color,
): AnnotatedString = buildAnnotatedString {
    lines.forEachIndexed { idx, rawLine ->
        if (idx > 0) append('\n')
        val line = if (rawLine.contains('\t')) rawLine.replace("\t", "    ") else rawLine
        if (line.isNotEmpty()) {
            val lineStart = length
            append(line)
            addStyle(SpanStyle(color = defaultColor), lineStart, lineStart + line.length)
            CodeTokenRegex.findAll(line).forEach { match ->
                val token = match.value
                val range = match.range
                val color = when {
                    token.startsWith("//") || token.startsWith("#") || token.startsWith("/*") -> commentColor
                    token.startsWith("\"") || token.startsWith("'") -> stringColor
                    token.startsWith("@") -> annotationColor
                    token.first().isDigit() -> numberColor
                    token in CodeKeywords -> keywordColor
                    else -> null
                }
                if (color != null) {
                    addStyle(
                        style = SpanStyle(
                            color = color,
                            fontWeight = if (color == keywordColor) FontWeight.Medium else null,
                        ),
                        start = lineStart + range.first,
                        end = lineStart + range.last + 1,
                    )
                }
            }
        }
    }
}

private fun highlightCodeLine(
    line: String,
    keywordColor: Color,
    stringColor: Color,
    commentColor: Color,
    numberColor: Color,
    annotationColor: Color,
    defaultColor: Color,
): AnnotatedString = buildAnnotatedString {
    if (line.isEmpty()) return@buildAnnotatedString
    append(line)
    addStyle(SpanStyle(color = defaultColor), 0, line.length)
    CodeTokenRegex.findAll(line).forEach { match ->
        val token = match.value
        val range = match.range
        val color = when {
            token.startsWith("//") || token.startsWith("#") || token.startsWith("/*") -> commentColor
            token.startsWith("\"") || token.startsWith("'") -> stringColor
            token.startsWith("@") -> annotationColor
            token.first().isDigit() -> numberColor
            token in CodeKeywords -> keywordColor
            else -> null
        }
        if (color != null) {
            addStyle(
                style = SpanStyle(
                    color = color,
                    fontWeight = if (color == keywordColor) FontWeight.Medium else null,
                ),
                start = range.first,
                end = range.last + 1,
            )
        }
    }
}

// --- 3. Repo Issues Sheet + New Issue Composer ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RepoIssuesScreen(
    owner: String,
    repoName: String,
    state: RepoIssuesSheetState,
    onSelectFilter: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenIssue: (Int) -> Unit,
    onOpenComposer: () -> Unit,
    onDismissComposer: () -> Unit,
    onCreateIssue: (title: String, body: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BackHandler(enabled = !state.isComposerOpen, onBack = onDismiss)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = LitHubIcons.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Issues",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$owner/$repoName",
                            style = LitHubMetaTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = onOpenComposer,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier.padding(end = 12.dp),
                    ) {
                        Icon(
                            imageVector = LitHubIcons.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "New",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            RepoSegmentedControl(
                options = listOf("Open", "Closed"),
                selectedIndex = if (state.filterState.equals("closed", ignoreCase = true)) 1 else 0,
                onSelect = { idx -> onSelectFilter(if (idx == 0) "open" else "closed") },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)

            when {
                state.isLoading -> LitHubListSkeleton(itemCount = 7)
                state.errorMessage != null -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    LitHubErrorState(
                        message = state.errorMessage,
                        onRetry = onRetry,
                    )
                }
                state.issues.isEmpty() -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    LitHubEmptyState(
                        title = "No ${state.filterState} issues",
                        subtitle = "Issues for $owner/$repoName will appear here.",
                        icon = LitHubIcons.IssueOpened,
                        actionLabel = if (state.filterState == "open") "New Issue" else null,
                        onAction = if (state.filterState == "open") onOpenComposer else null,
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
                    ) {
                        itemsIndexed(
                            items = state.issues,
                            key = { _, issue -> issue.number },
                        ) { index, issue ->
                            RepoIssueRow(
                                issue = issue,
                                onClick = { onOpenIssue(issue.number) },
                            )
                            if (index < state.issues.lastIndex) {
                                LitHubHairlineDivider(startIndent = 42.dp, endIndent = 0.dp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.isComposerOpen) {
        val composerSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { if (!state.isCreatingIssue) onDismissComposer() },
            sheetState = composerSheetState,
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
            ) {
                NewIssueComposerContent(
                    repoFullName = "$owner/$repoName",
                    isSubmitting = state.isCreatingIssue,
                    onCancel = onDismissComposer,
                    onSubmit = onCreateIssue,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepoIssueRow(
    issue: IssueSummary,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val isClosed = issue.state.equals("closed", ignoreCase = true)
    val statusColor = if (isClosed) extended.purple else extended.emerald
    val relativeTime = remember(issue.updatedAt) { formatRelativeTime(issue.updatedAt) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.IssueOpened,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(16.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = issue.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (relativeTime.isNotBlank()) {
                Text(
                    text = relativeTime,
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = extended.textTertiary,
                    maxLines = 1,
                )
            }
        }

        if (issue.labels.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.padding(start = 26.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                issue.labels.take(4).forEach { label ->
                    LitHubLabelChip(name = label)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 26.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LitHubAvatar(
                avatarUrl = issue.authorAvatarUrl,
                fallbackName = issue.author,
                size = 18.dp,
            )
            val metaText = remember(issue.number, issue.author) {
                listOf("#${issue.number}", issue.author).filter { it.isNotBlank() }.joinToString(" · ")
            }
            Text(
                text = metaText,
                style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (issue.commentsCount > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.ChatBubbleOutline,
                        contentDescription = null,
                        tint = extended.textTertiary,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = formatCompactCount(issue.commentsCount),
                        style = LitHubNumericTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                        color = extended.textTertiary,
                    )
                }
            }
        }
    }
}

@Composable
private fun NewIssueComposerContent(
    repoFullName: String,
    isSubmitting: Boolean,
    onCancel: () -> Unit,
    onSubmit: (title: String, body: String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = "New Issue",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = repoFullName,
                    style = LitHubMonoMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(
                onClick = onCancel,
                enabled = !isSubmitting,
            ) {
                Text("Cancel")
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Title") },
            placeholder = { Text("Concise summary of the issue") },
            singleLine = true,
            enabled = !isSubmitting,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = body,
            onValueChange = { body = it },
            label = { Text("Description (Markdown)") },
            placeholder = { Text("Steps to reproduce, context, or expected behavior...") },
            minLines = 4,
            maxLines = 8,
            enabled = !isSubmitting,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = { onSubmit(title, body) },
                enabled = title.isNotBlank() && !isSubmitting,
                shape = RoundedCornerShape(12.dp),
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Create Issue")
            }
        }
    }
}

// --- 4. Repo Pull Requests Sheet ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RepoPullRequestsScreen(
    owner: String,
    repoName: String,
    state: RepoPullRequestsSheetState,
    onSelectFilter: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenPr: (repoFullName: String, number: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BackHandler(onBack = onDismiss)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = LitHubIcons.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Pull Requests",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$owner/$repoName",
                            style = LitHubMetaTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            RepoSegmentedControl(
                options = listOf("Open", "Closed"),
                selectedIndex = if (state.filterState.equals("closed", ignoreCase = true)) 1 else 0,
                onSelect = { idx -> onSelectFilter(if (idx == 0) "open" else "closed") },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)

            when {
                state.isLoading -> LitHubListSkeleton(itemCount = 7)
                state.errorMessage != null -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    LitHubErrorState(
                        message = state.errorMessage,
                        onRetry = onRetry,
                    )
                }
                state.pullRequests.isEmpty() -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    LitHubEmptyState(
                        title = "No ${state.filterState} pull requests",
                        subtitle = "Pull requests for $owner/$repoName will appear here.",
                        icon = LitHubIcons.GitPullRequest,
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
                    ) {
                        itemsIndexed(
                            items = state.pullRequests,
                            key = { _, pr -> pr.number },
                        ) { index, pr ->
                            RepoPullRequestRow(
                                pr = pr,
                                onClick = {
                                    val targetRepo = pr.repoFullName.ifBlank { "$owner/$repoName" }
                                    onOpenPr(targetRepo, pr.number)
                                },
                            )
                            if (index < state.pullRequests.lastIndex) {
                                LitHubHairlineDivider(startIndent = 56.dp, endIndent = 0.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RepoPullRequestRow(
    pr: PullRequestDetail,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val (statusLabel, statusBg, statusFg) = when (pr.state) {
        PrState.OPEN -> Triple("Open", extended.emeraldContainer, extended.emerald)
        PrState.DRAFT -> Triple("Draft", extended.surfaceInset, MaterialTheme.colorScheme.onSurfaceVariant)
        PrState.MERGED -> Triple("Merged", extended.purpleContainer, extended.purple)
        PrState.CLOSED -> Triple("Closed", extended.coralContainer, extended.coral)
    }
    val relativeTime = remember(pr.createdAtRelative) { formatRelativeTime(pr.createdAtRelative) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LitHubAvatar(
            avatarUrl = null,
            fallbackName = pr.authorLogin,
            size = 28.dp,
            modifier = Modifier.padding(top = 2.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = pr.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (relativeTime.isNotBlank()) {
                    Text(
                        text = relativeTime,
                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                        color = extended.textTertiary,
                        maxLines = 1,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RepoMicroTag(
                    label = statusLabel,
                    containerColor = statusBg,
                    contentColor = statusFg,
                )
                val metaText = remember(pr.number, pr.authorLogin) {
                    listOf("#${pr.number}", pr.authorLogin).filter { it.isNotBlank() }.joinToString(" · ")
                }
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (pr.additions > 0 || pr.deletions > 0) {
                    Text(
                        text = "+${pr.additions}",
                        style = LitHubMonoMetaTextStyle,
                        color = extended.emerald,
                    )
                    Text(
                        text = "-${pr.deletions}",
                        style = LitHubMonoMetaTextStyle,
                        color = extended.coral,
                    )
                }
            }
        }
    }
}

// --- 5. Commits History & Commit Detail / Unified Diff Sheet ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RepoCommitsScreen(
    activeBranch: String,
    state: RepoCommitsSheetState,
    onRetryCommits: () -> Unit,
    onSelectCommit: (String) -> Unit,
    onCloseCommitDetail: () -> Unit,
    onRetryCommitDetail: () -> Unit,
    onCopySha: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val selectedSha = state.selectedCommitSha
    val handleBack: () -> Unit = {
        if (selectedSha != null) onCloseCommitDetail() else onDismiss()
    }

    BackHandler(onBack = handleBack)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = handleBack) {
                        Icon(
                            imageVector = LitHubIcons.ArrowBack,
                            contentDescription = if (selectedSha != null) "Back to commits" else "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                title = {
                    if (selectedSha != null) {
                        Column {
                            Text(
                                text = "Commit ${selectedSha.take(7)}",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val detail = state.commitDetail
                            if (detail != null) {
                                Text(
                                    text = "${detail.files.size} ${if (detail.files.size == 1) "file" else "files"} changed",
                                    style = LitHubMetaTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Commits",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                actions = {
                    if (selectedSha != null) {
                        IconButton(onClick = { onCopySha(selectedSha) }) {
                            Icon(
                                imageVector = LitHubIcons.ContentCopy,
                                contentDescription = "Copy SHA",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.padding(end = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = LitHubIcons.AccountTree,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = activeBranch,
                                style = LitHubMonoMetaTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
            if (selectedSha != null) {
                CommitDetailDiffView(
                    sha = selectedSha,
                    detail = state.commitDetail,
                    isLoading = state.isLoadingDetail,
                    errorMessage = state.detailErrorMessage,
                    onRetry = onRetryCommitDetail,
                    onUserClick = onUserClick,
                    bottomPadding = navBarBottom + 20.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            } else {
                when {
                    state.isLoading -> LitHubListSkeleton(itemCount = 7)
                    state.errorMessage != null -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    ) {
                        LitHubErrorState(
                            message = state.errorMessage,
                            onRetry = onRetryCommits,
                        )
                    }
                    state.commits.isEmpty() -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    ) {
                        LitHubEmptyState(
                            title = "No commits found",
                            subtitle = "No commits were returned for $activeBranch.",
                            icon = LitHubIcons.Commit,
                        )
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
                        ) {
                            itemsIndexed(
                                items = state.commits,
                                key = { _, commit -> commit.sha },
                            ) { index, commit ->
                                CommitHistoryRow(
                                    commit = commit,
                                    onClick = { onSelectCommit(commit.sha) },
                                    onAuthorClick = {
                                        val login = commit.authorLogin.ifBlank { commit.authorName }
                                        if (login.isNotBlank()) onUserClick(login)
                                    },
                                )
                                if (index < state.commits.lastIndex) {
                                    LitHubHairlineDivider(startIndent = 58.dp, endIndent = 0.dp)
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
private fun CommitHistoryRow(
    commit: CommitSummary,
    onClick: () -> Unit,
    onAuthorClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val displayAuthor = commit.authorLogin.ifBlank { commit.authorName }
    val relativeTime = remember(commit.authoredAt) { formatRelativeTime(commit.authoredAt) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LitHubAvatar(
            avatarUrl = commit.authorAvatarUrl,
            fallbackName = displayAuthor.ifBlank { "?" },
            size = 30.dp,
            onClick = if (commit.authorLogin.isNotBlank()) onAuthorClick else null,
            modifier = Modifier.padding(top = 2.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = commit.messageHeadline.ifBlank { "(no commit message)" },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (relativeTime.isNotBlank()) {
                    Text(
                        text = relativeTime,
                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                        color = extended.textTertiary,
                        maxLines = 1,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (displayAuthor.isNotBlank()) {
                    Text(
                        text = displayAuthor,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .then(
                                if (commit.authorLogin.isNotBlank()) {
                                    Modifier.clickable(onClick = onAuthorClick)
                                } else {
                                    Modifier
                                },
                            ),
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(extended.surfaceInset)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = commit.shortSha.ifBlank { commit.sha.take(7) },
                        style = LitHubMonoMetaTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun CommitDetailDiffView(
    sha: String,
    detail: CommitDetail?,
    isLoading: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    onUserClick: (String) -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors

    when {
        isLoading -> LitHubListSkeleton(itemCount = 6)
        errorMessage != null -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            LitHubErrorState(message = errorMessage, onRetry = onRetry)
        }
        detail == null -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            LitHubEmptyState(
                title = "Commit unavailable",
                subtitle = "Unable to load diff details for ${sha.take(7)}.",
                icon = LitHubIcons.Commit,
            )
        }
        else -> {
            LazyColumn(
                modifier = modifier,
                contentPadding = PaddingValues(bottom = bottomPadding),
            ) {
                item(key = "commit_header") {
                    val summary = detail.summary
                    val displayAuthor = summary.authorLogin.ifBlank { summary.authorName }
                    val relativeTime = remember(summary.authoredAt) { formatRelativeTime(summary.authoredAt) }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = summary.messageHeadline,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (summary.messageBody.isNotBlank()) {
                            Text(
                                text = summary.messageBody,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LitHubAvatar(
                                avatarUrl = summary.authorAvatarUrl,
                                fallbackName = displayAuthor.ifBlank { "?" },
                                size = 22.dp,
                                onClick = if (summary.authorLogin.isNotBlank()) {
                                    { onUserClick(summary.authorLogin) }
                                } else {
                                    null
                                },
                            )
                            Text(
                                text = listOf(displayAuthor, relativeTime)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "+${detail.additions}",
                                style = LitHubNumericTextStyle,
                                color = extended.emerald,
                            )
                            Text(
                                text = "-${detail.deletions}",
                                style = LitHubNumericTextStyle,
                                color = extended.coral,
                            )
                        }
                    }
                    LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
                }

                if (detail.files.isEmpty()) {
                    item(key = "no_diff_files") {
                        Box(modifier = Modifier.padding(16.dp)) {
                            LitHubEmptyState(
                                title = "No file diffs available",
                                subtitle = "This commit may be empty or too large for inline patches.",
                                icon = LitHubIcons.Description,
                            )
                        }
                    }
                } else {
                    items(
                        items = detail.files,
                        key = { it.path },
                    ) { diffFile ->
                        CommitDiffFileCard(diffFile = diffFile)
                    }
                }
            }
        }
    }
}

@Composable
private fun CommitDiffFileCard(diffFile: DiffFile) {
    val extended = LitHubTheme.extendedColors
    val (badgeLabel, badgeContainer, badgeContent) = when (diffFile.status.lowercase(Locale.US)) {
        "added" -> Triple("A", extended.emeraldContainer, extended.emerald)
        "removed", "deleted" -> Triple("D", extended.coralContainer, extended.coral)
        "renamed" -> Triple("R", extended.amberContainer, extended.amber)
        else -> Triple("M", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(badgeContainer)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = badgeLabel,
                    style = LitHubMonoMetaTextStyle.copy(fontWeight = FontWeight.Bold),
                    color = badgeContent,
                )
            }
            Text(
                text = diffFile.path,
                style = LitHubMonoMetaTextStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (diffFile.additions > 0) {
                Text(
                    text = "+${diffFile.additions}",
                    style = LitHubMonoMetaTextStyle,
                    color = extended.emerald,
                )
            }
            if (diffFile.deletions > 0) {
                Text(
                    text = "-${diffFile.deletions}",
                    style = LitHubMonoMetaTextStyle,
                    color = extended.coral,
                )
            }
        }

        if (diffFile.hunks.isNotEmpty()) {
            LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(extended.codeWell),
            ) {
                diffFile.hunks.forEach { hunk ->
                    if (hunk.header.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = hunk.header,
                                style = LitHubMonoMetaTextStyle.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        hunk.lines.forEach { line ->
                            val rowBg = when (line.type) {
                                DiffLineType.ADD -> extended.diffAddBackground
                                DiffLineType.DELETE -> extended.diffDeleteBackground
                                DiffLineType.CONTEXT -> Color.Transparent
                            }
                            val prefix = when (line.type) {
                                DiffLineType.ADD -> "+"
                                DiffLineType.DELETE -> "-"
                                DiffLineType.CONTEXT -> " "
                            }
                            val prefixColor = when (line.type) {
                                DiffLineType.ADD -> extended.emerald
                                DiffLineType.DELETE -> extended.coral
                                DiffLineType.CONTEXT -> extended.textTertiary
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rowBg)
                                    .padding(horizontal = 8.dp, vertical = 1.5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = line.oldLineNumber?.toString()?.padStart(4) ?: "    ",
                                    style = LitHubCodeTextStyle.copy(fontSize = 11.sp),
                                    color = extended.textTertiary,
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = line.newLineNumber?.toString()?.padStart(4) ?: "    ",
                                    style = LitHubCodeTextStyle.copy(fontSize = 11.sp),
                                    color = extended.textTertiary,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = prefix,
                                    style = LitHubCodeTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                    color = prefixColor,
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = line.content,
                                    style = LitHubCodeTextStyle.copy(fontSize = 12.sp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }
        LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
    }
}

// --- 6. Actions / Workflow Runs Sheet ---

private const val LOG_VIEWER_INITIAL_MAX_LINES = 1000
private const val LOG_VIEWER_CHUNK_SIZE = 120
private val ANSI_ESCAPE_REGEX = Regex("\u001B\\[[;\\d]*[ -/]*[@-~]")
private val LOG_TIMESTAMP_REGEX = Regex("^(\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(?:\\.\\d+)?Z)(\\s+|$)")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RepoActionsScreen(
    repoFullName: String,
    state: RepoActionsSheetState,
    onRetry: () -> Unit,
    onOpenRun: (WorkflowRunItem) -> Unit,
    onOpenJobLogs: (WorkflowJobItem) -> Unit,
    onRetryJobs: () -> Unit,
    onRetryJobLogs: () -> Unit,
    onCopyLogs: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onNavigateUp: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var wrapLogs by rememberSaveable { mutableStateOf(false) }

    BackHandler(onBack = onNavigateUp)

    val selectedRun = state.selectedRun
    val selectedJob = state.selectedJob

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            when {
                selectedJob != null -> {
                    val jobSubtitle = listOfNotNull(
                        formatWorkflowDuration(selectedJob.durationSeconds),
                        selectedJob.runnerName?.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                    val browserUrl = selectedJob.htmlUrl.ifBlank { selectedRun?.htmlUrl.orEmpty() }
                    TopAppBar(
                        navigationIcon = {
                            IconButton(onClick = onNavigateUp) {
                                Icon(
                                    imageVector = LitHubIcons.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = selectedJob.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (jobSubtitle.isNotBlank()) {
                                    Text(
                                        text = jobSubtitle,
                                        style = LitHubMetaTextStyle.tabularNumbers(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { wrapLogs = !wrapLogs },
                                colors = if (wrapLogs) {
                                    IconButtonDefaults.iconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.primary,
                                    )
                                } else {
                                    IconButtonDefaults.iconButtonColors(
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.WrapText,
                                    contentDescription = if (wrapLogs) "Disable line wrap" else "Wrap lines",
                                )
                            }
                            if (!state.jobLogs.isNullOrEmpty()) {
                                IconButton(
                                    onClick = { onCopyLogs(state.jobLogs) },
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.ContentCopy,
                                        contentDescription = "Copy logs",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (browserUrl.isNotBlank()) {
                                IconButton(
                                    onClick = { onOpenUrl(browserUrl) },
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.OpenInNew,
                                        contentDescription = "Open in browser",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            scrolledContainerColor = MaterialTheme.colorScheme.background,
                        ),
                    )
                }

                selectedRun != null -> {
                    val runTitle = selectedRun.displayTitle.ifBlank { selectedRun.name }
                    val runSubtitle = listOfNotNull(
                        selectedRun.name.takeIf { it.isNotBlank() },
                        selectedRun.runNumber.takeIf { it > 0 }?.let { "#$it" },
                    ).joinToString(" ")
                    TopAppBar(
                        navigationIcon = {
                            IconButton(onClick = onNavigateUp) {
                                Icon(
                                    imageVector = LitHubIcons.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = runTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (runSubtitle.isNotBlank()) {
                                    Text(
                                        text = runSubtitle,
                                        style = LitHubMetaTextStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        },
                        actions = {
                            if (selectedRun.htmlUrl.isNotBlank()) {
                                IconButton(onClick = { onOpenUrl(selectedRun.htmlUrl) }) {
                                    Icon(
                                        imageVector = LitHubIcons.OpenInNew,
                                        contentDescription = "Open in browser",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            scrolledContainerColor = MaterialTheme.colorScheme.background,
                        ),
                    )
                }

                else -> {
                    TopAppBar(
                        navigationIcon = {
                            IconButton(onClick = onNavigateUp) {
                                Icon(
                                    imageVector = LitHubIcons.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = "Actions",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = repoFullName,
                                    style = LitHubMetaTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            scrolledContainerColor = MaterialTheme.colorScheme.background,
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
            when {
                selectedJob != null -> {
                    val browserUrl = selectedJob.htmlUrl.ifBlank { selectedRun?.htmlUrl.orEmpty() }
                    when {
                        state.isLoadingLogs && state.jobLogs == null -> LitHubListSkeleton(itemCount = 8)
                        state.logsError != null && state.jobLogs == null -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LitHubErrorState(
                                    message = state.logsError,
                                    onRetry = onRetryJobLogs,
                                )
                                if (browserUrl.isNotBlank()) {
                                    TextButton(onClick = { onOpenUrl(browserUrl) }) {
                                        Icon(
                                            imageVector = LitHubIcons.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Open in browser",
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                }
                            }
                        }
                        state.jobLogs.isNullOrBlank() -> Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                        ) {
                            LitHubEmptyState(
                                title = "No logs available",
                                subtitle = "This job has no log output to display.",
                                icon = LitHubIcons.Description,
                            )
                        }
                        else -> {
                            WorkflowJobLogsViewer(
                                logs = state.jobLogs,
                                wrapLines = wrapLogs,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                            )
                        }
                    }
                }

                selectedRun != null -> {
                    WorkflowRunDetailContent(
                        run = selectedRun,
                        jobs = state.jobs,
                        isLoading = state.isLoadingJobs,
                        errorMessage = state.jobsError,
                        navBarBottom = navBarBottom,
                        onRetry = onRetryJobs,
                        onOpenJobLogs = onOpenJobLogs,
                        onOpenUrl = onOpenUrl,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                }

                else -> {
                    when {
                        state.isLoading && state.runs.isEmpty() -> LitHubListSkeleton(itemCount = 7)
                        state.errorMessage != null && state.runs.isEmpty() -> Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                        ) {
                            LitHubErrorState(
                                message = state.errorMessage,
                                onRetry = onRetry,
                            )
                        }
                        state.runs.isEmpty() -> Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                        ) {
                            LitHubEmptyState(
                                title = "No workflow runs",
                                subtitle = "GitHub Actions workflow runs for this repository will appear here.",
                                icon = LitHubIcons.PlayCircle,
                            )
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
                            ) {
                                itemsIndexed(
                                    items = state.runs,
                                    key = { index, run -> "${run.id}_$index" },
                                ) { index, run ->
                                    WorkflowRunRow(
                                        run = run,
                                        onClick = { onOpenRun(run) },
                                    )
                                    if (index < state.runs.lastIndex) {
                                        LitHubHairlineDivider(startIndent = 46.dp, endIndent = 0.dp)
                                    }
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
private fun WorkflowRunDetailContent(
    run: WorkflowRunItem,
    jobs: List<WorkflowJobItem>,
    isLoading: Boolean,
    errorMessage: String?,
    navBarBottom: androidx.compose.ui.unit.Dp,
    onRetry: () -> Unit,
    onOpenJobLogs: (WorkflowJobItem) -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val (runStatusDesc, runStatusIcon, runStatusTint) = workflowRunStatusVisual(run)
    val metaStrip = remember(run) {
        buildList {
            if (run.branch.isNotBlank()) add(run.branch)
            if (run.event.isNotBlank()) add(run.event.replace('_', ' '))
            if (run.actorLogin.isNotBlank()) add(run.actorLogin)
            if (run.updatedAt.isNotBlank()) add(run.updatedAt)
        }.joinToString(" · ")
    }

    var expandedJobIds by remember(run.id, jobs) {
        mutableStateOf(
            if (jobs.size <= 2) {
                jobs.map { it.id }.toSet()
            } else {
                jobs.filter { isWorkflowFailure(it.status, it.conclusion) }
                    .map { it.id }
                    .toSet()
            },
        )
    }

    Column(modifier = modifier) {
        if (metaStrip.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = runStatusIcon,
                    contentDescription = runStatusDesc,
                    tint = runStatusTint,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = metaStrip,
                    style = LitHubMonoMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
        }

        when {
            isLoading && jobs.isEmpty() -> LitHubListSkeleton(itemCount = 6)
            errorMessage != null && jobs.isEmpty() -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LitHubErrorState(
                    message = errorMessage,
                    onRetry = onRetry,
                )
                if (run.htmlUrl.isNotBlank()) {
                    TextButton(onClick = { onOpenUrl(run.htmlUrl) }) {
                        Icon(
                            imageVector = LitHubIcons.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Open in browser",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
            jobs.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                LitHubEmptyState(
                    title = "No jobs found",
                    subtitle = "This workflow run has no jobs yet.",
                    icon = LitHubIcons.PlayCircle,
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
                ) {
                    itemsIndexed(
                        items = jobs,
                        key = { index, job -> "${job.id}_$index" },
                    ) { index, job ->
                        val isExpanded = job.id in expandedJobIds
                        WorkflowJobSection(
                            job = job,
                            isExpanded = isExpanded,
                            onToggleExpand = {
                                expandedJobIds = if (isExpanded) {
                                    expandedJobIds - job.id
                                } else {
                                    expandedJobIds + job.id
                                }
                            },
                            onOpenLogs = { onOpenJobLogs(job) },
                        )
                        if (index < jobs.lastIndex) {
                            LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkflowJobSection(
    job: WorkflowJobItem,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenLogs: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val (statusDesc, statusIcon, statusTint) = workflowJobStatusVisual(job.status, job.conclusion)
    val durationText = formatWorkflowDuration(job.durationSeconds)
    val hasSteps = job.steps.isNotEmpty()

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clickable(
                    onClick = if (hasSteps) onToggleExpand else onOpenLogs,
                )
                .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = statusIcon,
                contentDescription = statusDesc,
                tint = statusTint,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = job.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (durationText != null) {
                Text(
                    text = durationText,
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = extended.textTertiary,
                    maxLines = 1,
                )
            }
            Text(
                text = "Logs",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onOpenLogs)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
            if (hasSteps) {
                Icon(
                    imageVector = LitHubIcons.KeyboardArrowDown,
                    contentDescription = if (isExpanded) "Collapse steps" else "Expand steps",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(if (isExpanded) 180f else 0f),
                )
            }
        }

        if (isExpanded && hasSteps) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
            ) {
                job.steps.forEach { step ->
                    WorkflowStepRow(
                        step = step,
                        onClick = onOpenLogs,
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkflowStepRow(
    step: WorkflowStepItem,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val (statusDesc, statusIcon, statusTint) = workflowJobStatusVisual(step.status, step.conclusion)
    val durationText = formatWorkflowDuration(step.durationSeconds)
    val isMuted = step.conclusion.equals("skipped", ignoreCase = true) ||
        step.conclusion.equals("cancelled", ignoreCase = true)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 40.dp, end = 16.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = statusIcon,
            contentDescription = statusDesc,
            tint = statusTint,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = step.name,
            style = MaterialTheme.typography.bodySmall,
            color = if (isMuted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (durationText != null) {
            Text(
                text = durationText,
                style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                color = extended.textTertiary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WorkflowJobLogsViewer(
    logs: String,
    wrapLines: Boolean,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val allLines = remember(logs) {
        val raw = logs.replace("\r\n", "\n").replace("\r", "\n").split("\n")
        if (raw.size > 1 && raw.last().isEmpty()) raw.dropLast(1) else raw
    }
    var showAllLines by remember(logs) { mutableStateOf(false) }

    val totalLines = allLines.size
    val hasMoreLines = !showAllLines && totalLines > LOG_VIEWER_INITIAL_MAX_LINES
    val visibleLines = remember(allLines, showAllLines) {
        if (showAllLines || totalLines <= LOG_VIEWER_INITIAL_MAX_LINES) {
            allLines
        } else {
            allLines.take(LOG_VIEWER_INITIAL_MAX_LINES)
        }
    }

    val gutterWidth = remember(totalLines) {
        when {
            totalLines >= 10000 -> 60.dp
            totalLines >= 1000 -> 52.dp
            totalLines >= 100 -> 44.dp
            else -> 36.dp
        }
    }

    val defaultColor = MaterialTheme.colorScheme.onSurface
    val timestampColor = extended.textTertiary
    val errorColor = extended.coral
    val errorBgColor = extended.coralContainer.copy(alpha = 0.45f)
    val warningColor = extended.amber
    val warningBgColor = extended.amberContainer.copy(alpha = 0.4f)
    val groupColor = MaterialTheme.colorScheme.primary
    val hairlineColor = extended.hairline

    if (!wrapLines) {
        val vScrollState = rememberScrollState()
        val hScrollState = rememberScrollState()

        val lineChunks = remember(visibleLines) {
            visibleLines.chunked(LOG_VIEWER_CHUNK_SIZE)
        }
        val gutterChunks = remember(lineChunks) {
            var lineNumber = 1
            lineChunks.map { chunk ->
                val start = lineNumber
                lineNumber += chunk.size
                (start until lineNumber).joinToString(separator = "\n")
            }
        }
        val styledChunks = remember(
            lineChunks,
            defaultColor,
            timestampColor,
            errorColor,
            errorBgColor,
            warningColor,
            warningBgColor,
            groupColor,
        ) {
            lineChunks.map { chunk ->
                styleLogChunk(
                    lines = chunk,
                    defaultColor = defaultColor,
                    timestampColor = timestampColor,
                    errorColor = errorColor,
                    errorBgColor = errorBgColor,
                    warningColor = warningColor,
                    warningBgColor = warningBgColor,
                    groupColor = groupColor,
                )
            }
        }

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(extended.codeWell)
                .verticalScroll(vScrollState)
                .padding(bottom = navBarBottom + 16.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                // Pinned left line-number gutter
                Column(
                    modifier = Modifier
                        .widthIn(min = gutterWidth)
                        .drawBehind {
                            drawLine(
                                color = hairlineColor,
                                start = Offset(size.width, 0f),
                                end = Offset(size.width, size.height),
                                strokeWidth = 0.5.dp.toPx(),
                            )
                        }
                        .padding(horizontal = 10.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    gutterChunks.forEach { gutterText ->
                        Text(
                            text = gutterText,
                            style = LitHubCodeTextStyle,
                            color = extended.textTertiary,
                            textAlign = TextAlign.End,
                            softWrap = false,
                        )
                    }
                }

                // Single unified horizontal-scroll log viewport
                SelectionContainer(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(hScrollState)
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                    ) {
                        Column {
                            styledChunks.forEach { chunkText ->
                                Text(
                                    text = chunkText,
                                    style = LitHubCodeTextStyle,
                                    color = defaultColor,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }

            if (hasMoreLines) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    FilledTonalButton(
                        onClick = { showAllLines = true },
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            text = "Show all $totalLines lines",
                            style = MaterialTheme.typography.labelLarge.tabularNumbers(),
                        )
                    }
                }
            }
        }
    } else {
        SelectionContainer(
            modifier = modifier
                .fillMaxSize()
                .background(extended.codeWell),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 12.dp, bottom = navBarBottom + 24.dp),
            ) {
                itemsIndexed(
                    items = visibleLines,
                    key = { index, _ -> index },
                ) { index, line ->
                    val styledLine = remember(
                        line,
                        defaultColor,
                        timestampColor,
                        errorColor,
                        errorBgColor,
                        warningColor,
                        warningBgColor,
                        groupColor,
                    ) {
                        styleLogLine(
                            rawLine = line,
                            defaultColor = defaultColor,
                            timestampColor = timestampColor,
                            errorColor = errorColor,
                            errorBgColor = errorBgColor,
                            warningColor = warningColor,
                            warningBgColor = warningBgColor,
                            groupColor = groupColor,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = (index + 1).toString(),
                            style = LitHubCodeTextStyle,
                            color = extended.textTertiary,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier
                                .widthIn(min = gutterWidth)
                                .padding(horizontal = 10.dp),
                        )
                        Text(
                            text = styledLine,
                            style = LitHubCodeTextStyle,
                            color = defaultColor,
                            softWrap = true,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 10.dp, end = 12.dp),
                        )
                    }
                }

                if (hasMoreLines) {
                    item(key = "show_all_log_lines") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            FilledTonalButton(
                                onClick = { showAllLines = true },
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text(
                                    text = "Show all $totalLines lines",
                                    style = MaterialTheme.typography.labelLarge.tabularNumbers(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun styleLogChunk(
    lines: List<String>,
    defaultColor: Color,
    timestampColor: Color,
    errorColor: Color,
    errorBgColor: Color,
    warningColor: Color,
    warningBgColor: Color,
    groupColor: Color,
): AnnotatedString = buildAnnotatedString {
    lines.forEachIndexed { index, rawLine ->
        append(
            styleLogLine(
                rawLine = rawLine,
                defaultColor = defaultColor,
                timestampColor = timestampColor,
                errorColor = errorColor,
                errorBgColor = errorBgColor,
                warningColor = warningColor,
                warningBgColor = warningBgColor,
                groupColor = groupColor,
            ),
        )
        if (index < lines.lastIndex) append('\n')
    }
}

private fun styleLogLine(
    rawLine: String,
    defaultColor: Color,
    timestampColor: Color,
    errorColor: Color,
    errorBgColor: Color,
    warningColor: Color,
    warningBgColor: Color,
    groupColor: Color,
): AnnotatedString = buildAnnotatedString {
    val cleanLine = ANSI_ESCAPE_REGEX.replace(rawLine, "").replace("\t", "    ")
    val tsMatch = LOG_TIMESTAMP_REGEX.find(cleanLine)
    val content = if (tsMatch != null) {
        val tsEnd = tsMatch.range.last + 1
        pushStyle(SpanStyle(color = timestampColor))
        append(cleanLine.substring(0, tsEnd))
        pop()
        cleanLine.substring(tsEnd)
    } else {
        cleanLine
    }

    val isError = content.contains("##[error]", ignoreCase = true) ||
        content.contains("Error:", ignoreCase = true) ||
        content.contains("FAILED") ||
        content.contains("FAILURE:", ignoreCase = true)
    val isWarning = !isError && (
        content.contains("##[warning]", ignoreCase = true) ||
            content.contains("Warning:", ignoreCase = true) ||
            content.contains("WARN:", ignoreCase = true)
        )
    val isGroup = !isError && !isWarning && (
        content.startsWith("##[group]") || content.startsWith("##[endgroup]")
        )

    when {
        isError -> {
            pushStyle(SpanStyle(color = errorColor, background = errorBgColor))
            append(content)
            pop()
        }
        isWarning -> {
            pushStyle(SpanStyle(color = warningColor, background = warningBgColor))
            append(content)
            pop()
        }
        isGroup -> {
            pushStyle(SpanStyle(color = groupColor, fontWeight = FontWeight.Medium))
            append(content)
            pop()
        }
        else -> {
            pushStyle(SpanStyle(color = defaultColor))
            append(content)
            pop()
        }
    }
}

private fun isWorkflowFailure(status: String, conclusion: String?): Boolean =
    conclusion.equals("failure", ignoreCase = true) ||
        conclusion.equals("timed_out", ignoreCase = true) ||
        conclusion.equals("action_required", ignoreCase = true)

private fun formatWorkflowDuration(seconds: Long?): String? {
    if (seconds == null || seconds < 0L) return null
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    return when {
        hours > 0 -> "${hours}h ${minutes}m"
        minutes > 0 -> "${minutes}m ${secs}s"
        else -> "${secs}s"
    }
}

@Composable
private fun workflowRunStatusVisual(
    run: WorkflowRunItem,
): Triple<String, androidx.compose.ui.graphics.vector.ImageVector, Color> {
    val extended = LitHubTheme.extendedColors
    return when {
        run.conclusion == "cancelled" -> Triple(
            "Cancelled",
            LitHubIcons.Schedule,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        run.conclusion == "skipped" -> Triple(
            "Skipped",
            LitHubIcons.Schedule,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        run.status == CheckStatus.PASSING -> Triple(
            "Passing",
            LitHubIcons.CheckCircle,
            extended.emerald,
        )
        run.status == CheckStatus.RUNNING -> Triple(
            "Running",
            LitHubIcons.Sync,
            MaterialTheme.colorScheme.primary,
        )
        run.status == CheckStatus.FAILING -> Triple(
            "Failing",
            LitHubIcons.ErrorOutline,
            extended.coral,
        )
        else -> Triple(
            "Pending",
            LitHubIcons.Schedule,
            extended.amber,
        )
    }
}

@Composable
private fun workflowJobStatusVisual(
    status: String,
    conclusion: String?,
): Triple<String, androidx.compose.ui.graphics.vector.ImageVector, Color> {
    val extended = LitHubTheme.extendedColors
    return when {
        conclusion.equals("success", ignoreCase = true) -> Triple(
            "Success",
            LitHubIcons.CheckCircle,
            extended.emerald,
        )
        isWorkflowFailure(status, conclusion) -> Triple(
            "Failed",
            LitHubIcons.ErrorOutline,
            extended.coral,
        )
        conclusion.equals("cancelled", ignoreCase = true) ||
            conclusion.equals("skipped", ignoreCase = true) ||
            conclusion.equals("neutral", ignoreCase = true) ||
            conclusion.equals("stale", ignoreCase = true) -> Triple(
            conclusion.orEmpty().replaceFirstChar { it.titlecase(Locale.getDefault()) },
            LitHubIcons.Schedule,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        status.equals("in_progress", ignoreCase = true) -> Triple(
            "In progress",
            LitHubIcons.Sync,
            MaterialTheme.colorScheme.primary,
        )
        else -> Triple(
            "Pending",
            LitHubIcons.Schedule,
            extended.amber,
        )
    }
}

@Composable
private fun WorkflowRunRow(
    run: WorkflowRunItem,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val (statusDescription, icon, iconTint) = workflowRunStatusVisual(run)

    val primaryTitle = run.displayTitle.ifBlank { run.name }
    val metaLine = buildList {
        if (run.name.isNotBlank() && !run.name.equals(primaryTitle, ignoreCase = true)) {
            add(run.name)
        }
        if (run.runNumber > 0) add("#${run.runNumber}")
        if (run.branch.isNotBlank()) add(run.branch)
        if (run.event.isNotBlank()) add(run.event.replace('_', ' '))
    }.joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = statusDescription,
            tint = iconTint,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = primaryTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (run.updatedAt.isNotBlank()) {
                    Text(
                        text = run.updatedAt,
                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                        color = extended.textTertiary,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            if (metaLine.isNotBlank()) {
                Text(
                    text = metaLine,
                    style = LitHubMonoMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// --- 7. Releases Screen ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RepoReleasesScreen(
    owner: String,
    repoName: String,
    branch: String,
    state: RepoReleasesSheetState,
    onRetry: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val baseRawImageUrl = remember(owner, repoName, branch) {
        val ref = branch.ifBlank { "HEAD" }
        "https://raw.githubusercontent.com/$owner/$repoName/$ref/"
    }
    val baseWebUrl = remember(owner, repoName, branch) {
        val ref = branch.ifBlank { "HEAD" }
        "https://github.com/$owner/$repoName/blob/$ref/"
    }

    BackHandler(onBack = onDismiss)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = LitHubIcons.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Releases",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "$owner/$repoName",
                            style = LitHubMetaTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
            when {
                state.isLoading -> LitHubListSkeleton(itemCount = 6)
                state.errorMessage != null -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    LitHubErrorState(
                        message = state.errorMessage,
                        onRetry = onRetry,
                    )
                }
                state.releases.isEmpty() -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    LitHubEmptyState(
                        title = "No releases yet",
                        subtitle = "Published releases and downloadable assets will appear here.",
                        icon = LitHubIcons.LocalOffer,
                    )
                }
                else -> {
                    val latestReleaseId = remember(state.releases) {
                        state.releases.firstOrNull { !it.isPrerelease && !it.isDraft }?.id
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
                    ) {
                        itemsIndexed(
                            items = state.releases,
                            key = { _, it -> it.id },
                        ) { index, release ->
                            ReleaseCard(
                                release = release,
                                isLatest = release.id == latestReleaseId,
                                baseRawImageUrl = baseRawImageUrl,
                                baseWebUrl = baseWebUrl,
                                onOpenUrl = onOpenUrl,
                                onUserClick = onUserClick,
                            )
                            if (index < state.releases.lastIndex) {
                                LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReleaseCard(
    release: ReleaseItem,
    isLatest: Boolean,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    onOpenUrl: (String) -> Unit,
    onUserClick: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val publishedRelative = remember(release.publishedAt) { formatRelativeTime(release.publishedAt) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RepoMicroTag(
                    label = release.tagName,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                    leadingIcon = {
                        Icon(
                            imageVector = LitHubIcons.LocalOffer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp),
                        )
                    },
                )
                if (isLatest) {
                    RepoMicroTag(
                        label = "Latest",
                        containerColor = extended.emeraldContainer,
                        contentColor = extended.emerald,
                    )
                } else if (release.isPrerelease) {
                    RepoMicroTag(
                        label = "Pre-release",
                        containerColor = extended.amberContainer,
                        contentColor = extended.amber,
                    )
                } else if (release.isDraft) {
                    RepoMicroTag(
                        label = "Draft",
                        containerColor = extended.surfaceInset,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (release.htmlUrl.isNotBlank()) {
                    IconButton(
                        onClick = { onOpenUrl(release.htmlUrl) },
                    ) {
                        Icon(
                            imageVector = LitHubIcons.OpenInNew,
                            contentDescription = "Open release in browser",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            if (release.name.isNotBlank() && release.name != release.tagName) {
                Text(
                    text = release.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            val metaLine = listOf(release.authorLogin, publishedRelative)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            if (metaLine.isNotBlank()) {
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (release.body.isNotBlank()) {
                LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
                LitHubMarkdown(
                    markdown = release.body,
                    baseRawImageUrl = baseRawImageUrl,
                    baseWebUrl = baseWebUrl,
                    onLinkClick = onOpenUrl,
                    onUserClick = onUserClick,
                )
            }

            if (release.assets.isNotEmpty()) {
                LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
                Text(
                    text = "ASSETS (${release.assets.size})",
                    style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(extended.surfaceInset),
                ) {
                    release.assets.forEachIndexed { index, asset ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = asset.downloadUrl.isNotBlank()) {
                                    onOpenUrl(asset.downloadUrl)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = LitHubIcons.Download,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = asset.name,
                                    style = LitHubMonoMetaTextStyle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val assetMeta = listOfNotNull(
                                    asset.sizeBytes.takeIf { it > 0L }?.let { formatByteSize(it) },
                                    "${formatCompactCount(asset.downloadCount)} downloads",
                                ).joinToString(" · ")
                                Text(
                                    text = assetMeta,
                                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                                    color = extended.textTertiary,
                                )
                            }
                        }
                        if (index < release.assets.lastIndex) {
                            LitHubHairlineDivider(startIndent = 38.dp, endIndent = 12.dp)
                        }
                    }
                }
            }
    }
}

// --- 8. Contributors & Stargazers People Sheet ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RepoPeopleScreen(
    repoFullName: String,
    state: RepoPeopleSheetState,
    onSelectTab: (Int) -> Unit,
    onRetry: () -> Unit,
    onUserClick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BackHandler(onBack = onDismiss)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = LitHubIcons.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "People",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = repoFullName,
                            style = LitHubMetaTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            RepoSegmentedControl(
                options = listOf("Contributors", "Stargazers"),
                selectedIndex = state.selectedTab,
                onSelect = onSelectTab,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)

            val isLoading = if (state.selectedTab == 0) state.isLoadingContributors else state.isLoadingStargazers
            val users = if (state.selectedTab == 0) state.contributors else state.stargazers

            when {
                isLoading && users.isEmpty() -> LitHubListSkeleton(itemCount = 7)
                state.errorMessage != null && users.isEmpty() -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    LitHubErrorState(
                        message = state.errorMessage,
                        onRetry = onRetry,
                    )
                }
                users.isEmpty() -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    LitHubEmptyState(
                        title = if (state.selectedTab == 0) "No contributors found" else "No stargazers yet",
                        subtitle = if (state.selectedTab == 0) {
                            "Contributor stats are not available for this repository."
                        } else {
                            "Be the first to star this repository."
                        },
                        icon = LitHubIcons.Group,
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
                    ) {
                        itemsIndexed(
                            items = users,
                            key = { _, user -> "${state.selectedTab}_${user.login}" },
                        ) { index, user ->
                            RepoUserRow(
                                user = user,
                                onClick = { onUserClick(user.login) },
                            )
                            if (index < users.lastIndex) {
                                LitHubHairlineDivider(startIndent = 64.dp, endIndent = 0.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RepoUserRow(
    user: UserSummary,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LitHubAvatar(
            avatarUrl = user.avatarUrl,
            fallbackName = user.login,
            size = 36.dp,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = user.login,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = listOf(user.name, user.bio)
                .firstOrNull { it.isNotBlank() && !it.equals(user.login, ignoreCase = true) }
                ?: user.type.takeIf { it.isNotBlank() && !it.equals("User", ignoreCase = true) }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = LitHubIcons.ChevronRight,
            contentDescription = null,
            tint = LitHubTheme.extendedColors.textTertiary,
            modifier = Modifier.size(18.dp),
        )
    }
}

internal fun formatByteSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.US, "%.2f GB", gb)
}
