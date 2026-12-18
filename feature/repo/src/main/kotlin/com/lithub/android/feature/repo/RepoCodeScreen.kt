package com.lithub.android.feature.repo

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubFreePanCodeSurface
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubSyntaxHighlighter
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalCodeTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.RepoContentItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
    val context = LocalContext.current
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
                            "${selectedFile.path} · ${Formatter.formatShortFileSize(context, browserState.selectedFileSize)}"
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
    val scrollState = rememberScrollState()
    LaunchedEffect(currentPath, scrollState.maxValue) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(extended.surfaceInset.copy(alpha = 0.6f))
            .horizontalScroll(scrollState)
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
            maxLines = 1,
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
                maxLines = 1,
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
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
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
                text = Formatter.formatShortFileSize(context, item.size),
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

private const val CODE_VIEWER_INITIAL_MAX_LINES = 2000

@Composable
private fun CodeFileViewer(
    codeFile: CodeFile,
    wrapLines: Boolean,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val isDark = extended.isDark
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
    val plainLines = remember(visibleLines) {
        visibleLines.map(::AnnotatedString)
    }
    val codeTheme = LocalCodeTheme.current
    val fileName = codeFile.path.ifBlank { codeFile.language }
    val highlightedLines by produceState(
        initialValue = plainLines,
        visibleLines,
        fileName,
        isDark,
        codeTheme,
    ) {
        value = plainLines
        value = withContext(Dispatchers.Default) {
            LitHubSyntaxHighlighter.highlightLines(
                code = visibleLines.joinToString("\n"),
                language = LitHubSyntaxHighlighter.inferLanguage(fileName),
                isDark = isDark,
                codeTheme = codeTheme,
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(extended.codeWell),
    ) {
        if (hasMoreLines) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Showing first $CODE_VIEWER_INITIAL_MAX_LINES of $totalLines lines",
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = { showAllLines = true },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "Show all $totalLines lines",
                        style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                    )
                }
            }
            LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
        }

        LitHubFreePanCodeSurface(
            lines = highlightedLines,
            wrapLines = wrapLines,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(bottom = navBarBottom),
        )
    }
}

