package com.lithub.android.feature.pr

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubMarkdown
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.LitHubSyntaxHighlighter
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalCodeTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.DiffHunk
import com.lithub.android.core.model.DiffLine
import com.lithub.android.core.model.DiffLineType
import com.lithub.android.core.model.InlineReviewComment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DiffReviewScreen(
    repoFullName: String,
    prNumber: Int,
    onBack: () -> Unit = {},
    onUserClick: (String) -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: DiffReviewViewModel = hiltViewModel(),
) {
    LaunchedEffect(repoFullName, prNumber) {
        viewModel.bind(repoFullName, prNumber)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearSnackbar()
        }
    }

    val baseRawImageUrl = remember(repoFullName) {
        repoFullName.takeIf { it.contains("/") }?.let {
            "https://raw.githubusercontent.com/$it/HEAD/"
        }
    }
    val baseWebUrl = remember(repoFullName) {
        repoFullName.takeIf { it.contains("/") }?.let {
            "https://github.com/$it/blob/HEAD/"
        }
    }
    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding(),
        ) {
            DiffStickyHeader(
                file = uiState.currentFile,
                fileIndex = uiState.selectedFileIndex,
                totalFiles = uiState.totalFiles,
                viewedCount = uiState.viewedCount,
                diffMode = uiState.diffMode,
                wrapLines = uiState.wrapLines,
                onBack = onBack,
                onToggleViewed = viewModel::toggleCurrentFileViewed,
                onSelectDiffMode = viewModel::setDiffMode,
                onToggleWrap = viewModel::toggleWrapLines,
            )

            val currentFile = uiState.currentFile
            val defaultEffectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
            val contentTargetKey = when {
                currentFile != null -> "file:${currentFile.path}"
                uiState.isLoading -> "loading"
                else -> "empty"
            }

            AnimatedContent(
                targetState = contentTargetKey,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    fadeIn(defaultEffectsSpec) togetherWith fadeOut(defaultEffectsSpec)
                },
                label = "diffFileSwitch",
            ) { targetKey ->
                when {
                    targetKey == "loading" -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "Loading diff files…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    targetKey == "empty" || currentFile == null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "No diff files available.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                TextButton(onClick = viewModel::retry) {
                                    Text("Retry")
                                }
                            }
                        }
                    }

                    else -> {
                        val targetFile = remember(targetKey, uiState.files) {
                            uiState.files.firstOrNull { "file:${it.path}" == targetKey }
                        } ?: currentFile
                        val listState = rememberLazyListState()
                        LaunchedEffect(targetKey) {
                            listState.scrollToItem(0)
                        }
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                top = 0.dp,
                                bottom = 96.dp + navBarBottomPadding,
                            ),
                            verticalArrangement = Arrangement.spacedBy(0.dp),
                        ) {
                            itemsIndexed(
                                items = targetFile.hunks,
                                key = { idx, hunk -> "${targetFile.path}-hunk-$idx-${hunk.header}" },
                                contentType = { _, _ -> "diff-hunk" },
                            ) { _, hunk ->
                                DiffHunkCard(
                                    fileName = targetFile.path,
                                    hunk = hunk,
                                    diffMode = uiState.diffMode,
                                    wrapLines = uiState.wrapLines,
                                    activeComposerLine = uiState.activeComposerLine,
                                    composerDraft = uiState.composerDraft,
                                    baseRawImageUrl = baseRawImageUrl,
                                    baseWebUrl = baseWebUrl,
                                    onLineClick = { lineNum -> viewModel.openLineComposer(lineNum) },
                                    onReplyToComment = { comment ->
                                        viewModel.openLineComposer(comment.lineNumber, replyTo = comment.authorLogin)
                                    },
                                    onToggleResolve = viewModel::toggleResolveComment,
                                    onComposerDraftChange = viewModel::updateComposerDraft,
                                    onDismissComposer = viewModel::dismissLineComposer,
                                    onSubmitInlineComment = viewModel::submitInlineComment,
                                    onUserClick = onUserClick,
                                    onOpenUrl = onOpenUrl,
                                )
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .imePadding()
                .navigationBarsPadding()
                .padding(bottom = 84.dp, start = 16.dp, end = 16.dp),
        ) { data ->
            LitHubSnackbar(snackbarData = data)
        }

        DiffReviewFloatingDock(
            canGoPrev = uiState.canGoPrev,
            canGoNext = uiState.canGoNext,
            onPrevClick = viewModel::previousFile,
            onFilesClick = viewModel::openFileTreeSheet,
            onNextClick = viewModel::nextFile,
            onReviewClick = viewModel::openReviewSheet,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    if (uiState.isFileTreeSheetOpen) {
        FileTreeBottomSheet(
            files = uiState.files,
            selectedIndex = uiState.selectedFileIndex,
            viewedCount = uiState.viewedCount,
            onSelectFile = viewModel::selectFile,
            onToggleFileViewed = viewModel::toggleFileViewed,
            onDismiss = viewModel::dismissFileTreeSheet,
        )
    }

    if (uiState.isReviewSheetOpen) {
        SubmitReviewBottomSheet(
            viewedCount = uiState.viewedCount,
            totalFiles = uiState.totalFiles,
            selectedOption = uiState.selectedReviewOption,
            summaryDraft = uiState.reviewSummaryDraft,
            onSelectOption = viewModel::setReviewOption,
            onSummaryChange = viewModel::updateReviewSummaryDraft,
            onDismiss = viewModel::dismissReviewSheet,
            onSubmit = viewModel::submitReview,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DiffStickyHeader(
    file: DiffFile?,
    fileIndex: Int,
    totalFiles: Int,
    viewedCount: Int,
    diffMode: DiffViewMode,
    wrapLines: Boolean,
    onBack: () -> Unit,
    onToggleViewed: () -> Unit,
    onSelectDiffMode: (DiffViewMode) -> Unit,
    onToggleWrap: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val isViewed = file?.isViewed == true
    val colorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val viewedContainerColor by animateColorAsState(
        targetValue = if (isViewed) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            extended.subtlePill
        },
        animationSpec = colorSpec,
        label = "viewedPillBg",
    )
    val viewedIconTint by animateColorAsState(
        targetValue = if (isViewed) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = colorSpec,
        label = "viewedPillIcon",
    )
    val viewedTextColor by animateColorAsState(
        targetValue = if (isViewed) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = colorSpec,
        label = "viewedPillText",
    )
    val wrapContainerColor by animateColorAsState(
        targetValue = if (wrapLines) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            extended.subtlePill
        },
        animationSpec = colorSpec,
        label = "wrapPillBg",
    )
    val wrapContentColor by animateColorAsState(
        targetValue = if (wrapLines) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = colorSpec,
        label = "wrapPillContent",
    )

    Surface(
        color = MaterialTheme.colorScheme.background,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = LitHubIcons.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (file != null) {
                            DiffStatusBadge(status = file.status)
                        }
                        Text(
                            text = file?.let { smartTruncatePath(it.path) } ?: "Diff Review",
                            style = LitHubMonoMetaTextStyle.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.StartEllipsis,
                        )
                    }
                    if (file != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "${fileIndex + 1}/$totalFiles ·",
                                style = LitHubMonoMetaTextStyle.tabularNumbers(),
                                color = extended.textTertiary,
                            )
                            Text(
                                text = "+${file.additions}",
                                style = LitHubMonoMetaTextStyle.tabularNumbers(),
                                color = extended.emerald,
                            )
                            Text(
                                text = "-${file.deletions}",
                                style = LitHubMonoMetaTextStyle.tabularNumbers(),
                                color = extended.coral,
                            )
                            Text(
                                text = "· $viewedCount/$totalFiles viewed",
                                style = LitHubMonoMetaTextStyle.copy(fontSize = 11.5.sp).tabularNumbers(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Interactive Viewed checkbox pill with 48dp minimum touch target
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clickable(
                            role = Role.Checkbox,
                            onClickLabel = if (isViewed) "Mark file unviewed" else "Mark file viewed",
                            onClick = onToggleViewed,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = viewedContainerColor,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (isViewed) {
                                    LitHubIcons.CheckCircle
                                } else {
                                    LitHubIcons.RadioButtonUnchecked
                                },
                                contentDescription = null,
                                tint = viewedIconTint,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Viewed",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (isViewed) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = viewedTextColor,
                            )
                        }
                    }
                }
            }

            // Connected segmented toggle (Unified | Split) + Wrap toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = extended.subtlePill,
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DiffViewMode.entries.forEach { mode ->
                            val selected = diffMode == mode
                            val segmentBg by animateColorAsState(
                                targetValue = if (selected) extended.cardSurface else Color.Transparent,
                                animationSpec = colorSpec,
                                label = "diffModeBg_${mode.name}",
                            )
                            val segmentTextColor by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                animationSpec = colorSpec,
                                label = "diffModeText_${mode.name}",
                            )
                            Surface(
                                onClick = { onSelectDiffMode(mode) },
                                shape = RoundedCornerShape(4.dp),
                                color = segmentBg,
                                shadowElevation = 0.dp,
                                modifier = Modifier.heightIn(min = 34.dp),
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        ),
                                        color = segmentTextColor,
                                    )
                                }
                            }
                        }
                    }
                }

                // Wrap toggle button
                Surface(
                    onClick = onToggleWrap,
                    shape = RoundedCornerShape(6.dp),
                    color = wrapContainerColor,
                    modifier = Modifier.heightIn(min = 34.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = LitHubIcons.WrapText,
                            contentDescription = "Toggle line wrap",
                            tint = wrapContentColor,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "Wrap",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (wrapLines) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = wrapContentColor,
                        )
                    }
                }
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = extended.hairline,
            )
        }
    }
}

private sealed interface HunkSegment {
    data class CodeRun(val lines: List<DiffLine>, val startIndex: Int) : HunkSegment
    data class CommentThread(val comments: List<InlineReviewComment>) : HunkSegment
    data class Composer(val lineNumber: Int) : HunkSegment
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DiffHunkCard(
    fileName: String,
    hunk: DiffHunk,
    diffMode: DiffViewMode,
    wrapLines: Boolean,
    activeComposerLine: Int?,
    composerDraft: String,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    onLineClick: (Int) -> Unit,
    onReplyToComment: (InlineReviewComment) -> Unit,
    onToggleResolve: (String) -> Unit,
    onComposerDraftChange: (String) -> Unit,
    onDismissComposer: () -> Unit,
    onSubmitInlineComment: () -> Unit,
    onUserClick: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val isDark = extended.isDark
    val codeTheme = LocalCodeTheme.current
    val sharedHorizontalScroll = rememberScrollState()

    val normalizedLines = remember(hunk.lines) {
        hunk.lines.map {
            it.content
                .replace("\t", "    ")
                .replace("\r\n", " ")
                .replace('\r', ' ')
                .replace('\n', ' ')
        }
    }
    val plainLines = remember(normalizedLines) { normalizedLines.map(::AnnotatedString) }
    val highlightedHunkLines by produceState(
        initialValue = plainLines,
        normalizedLines,
        fileName,
        isDark,
        codeTheme,
    ) {
        value = plainLines
        if (normalizedLines.isEmpty()) return@produceState
        value = withContext(Dispatchers.Default) {
            LitHubSyntaxHighlighter.highlightLines(
                code = normalizedLines.joinToString("\n"),
                language = LitHubSyntaxHighlighter.inferLanguage(fileName),
                isDark = isDark,
                codeTheme = codeTheme,
            )
        }
    }

    val commentsByLine = remember(hunk.inlineComments) {
        hunk.inlineComments.groupBy { it.lineNumber }
    }

    val segments = remember(hunk.lines, commentsByLine, activeComposerLine) {
        buildList {
            val currentRun = mutableListOf<DiffLine>()
            var currentRunStart = 0
            fun flushRun() {
                if (currentRun.isNotEmpty()) {
                    add(HunkSegment.CodeRun(currentRun.toList(), currentRunStart))
                    currentRun.clear()
                }
            }
            hunk.lines.forEachIndexed { index, line ->
                if (currentRun.isEmpty()) {
                    currentRunStart = index
                }
                currentRun.add(line)
                val effectiveLineNum = line.newLineNumber ?: line.oldLineNumber
                val commentsHere = if (effectiveLineNum != null) commentsByLine[effectiveLineNum] else null
                val hasComposerHere = effectiveLineNum != null && effectiveLineNum == activeComposerLine

                if (!commentsHere.isNullOrEmpty() || hasComposerHere) {
                    flushRun()
                    if (!commentsHere.isNullOrEmpty()) {
                        add(HunkSegment.CommentThread(commentsHere))
                    }
                    if (hasComposerHere) {
                        add(HunkSegment.Composer(effectiveLineNum!!))
                    }
                }
            }
            flushRun()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(extended.codeWell)
            .animateContentSize(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()),
    ) {
        // Hunk header in subtle primaryContainer strip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                .padding(horizontal = 16.dp, vertical = 7.dp),
        ) {
            Text(
                text = hunk.header,
                style = LitHubMonoMetaTextStyle,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = extended.hairline,
        )

        segments.forEach { segment ->
            when (segment) {
                is HunkSegment.CodeRun -> {
                    val runHighlighted = remember(highlightedHunkLines, plainLines, segment) {
                        List(segment.lines.size) { offset ->
                            val idx = segment.startIndex + offset
                            highlightedHunkLines.getOrElse(idx) {
                                plainLines.getOrElse(idx) { AnnotatedString(segment.lines[offset].content) }
                            }
                        }
                    }
                    if (diffMode == DiffViewMode.UNIFIED) {
                        UnifiedCodeRun(
                            lines = segment.lines,
                            highlightedLines = runHighlighted,
                            wrapLines = wrapLines,
                            horizontalScrollState = sharedHorizontalScroll,
                            activeComposerLine = activeComposerLine,
                            onLineClick = onLineClick,
                        )
                    } else {
                        SplitCodeRun(
                            lines = segment.lines,
                            highlightedLines = runHighlighted,
                            wrapLines = wrapLines,
                            horizontalScrollState = sharedHorizontalScroll,
                            onLineClick = onLineClick,
                        )
                    }
                }

                is HunkSegment.CommentThread -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        segment.comments.forEach { comment ->
                            InlineReviewCommentCard(
                                comment = comment,
                                baseRawImageUrl = baseRawImageUrl,
                                baseWebUrl = baseWebUrl,
                                onReply = { onReplyToComment(comment) },
                                onToggleResolve = { onToggleResolve(comment.id) },
                                onUserClick = onUserClick,
                                onOpenUrl = onOpenUrl,
                            )
                        }
                    }
                }

                is HunkSegment.Composer -> {
                    InlineCommentComposerCard(
                        lineNumber = segment.lineNumber,
                        draft = composerDraft,
                        onDraftChange = onComposerDraftChange,
                        onCancel = onDismissComposer,
                        onSubmit = onSubmitInlineComment,
                    )
                }
            }
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = extended.hairline,
        )
    }
}

@Composable
private fun UnifiedCodeRun(
    lines: List<DiffLine>,
    highlightedLines: List<AnnotatedString>,
    wrapLines: Boolean,
    horizontalScrollState: ScrollState,
    activeComposerLine: Int?,
    onLineClick: (Int) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val scrollMod = if (wrapLines) Modifier else Modifier.horizontalScroll(horizontalScrollState)
    val defaultColor = MaterialTheme.colorScheme.onSurface

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(scrollMod),
    ) {
        lines.forEachIndexed { index, line ->
            val effectiveLineNum = line.newLineNumber ?: line.oldLineNumber
            val isSelected = effectiveLineNum != null && effectiveLineNum == activeComposerLine
            val rowBackground = when {
                isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                line.type == DiffLineType.ADD -> extended.diffAddBackground
                line.type == DiffLineType.DELETE -> extended.diffDeleteBackground
                else -> Color.Transparent
            }
            val marker = when (line.type) {
                DiffLineType.ADD -> "+"
                DiffLineType.DELETE -> "-"
                DiffLineType.CONTEXT -> " "
            }
            val markerColor = when (line.type) {
                DiffLineType.ADD -> extended.emerald
                DiffLineType.DELETE -> extended.coral
                DiffLineType.CONTEXT -> Color.Transparent
            }
            val highlightedCode = highlightedLines.getOrElse(index) {
                AnnotatedString(line.content.replace("\t", "    "))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .background(rowBackground)
                    .clickable(enabled = effectiveLineNum != null) {
                        if (effectiveLineNum != null) {
                            onLineClick(effectiveLineNum)
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.Top,
            ) {
                // Dual mono gutter line numbers (old | new) + 0.5dp hairline
                Text(
                    text = (line.oldLineNumber?.toString() ?: "").padStart(4, ' '),
                    style = LitHubCodeTextStyle.copy(fontSize = 11.sp).tabularNumbers(),
                    color = extended.textTertiary,
                    modifier = Modifier.width(30.dp),
                    maxLines = 1,
                )
                Text(
                    text = (line.newLineNumber?.toString() ?: "").padStart(4, ' '),
                    style = LitHubCodeTextStyle.copy(fontSize = 11.sp).tabularNumbers(),
                    color = extended.textTertiary,
                    modifier = Modifier.width(30.dp),
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .width(0.5.dp)
                        .fillMaxHeight()
                        .background(extended.hairline),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = marker,
                    style = LitHubCodeTextStyle.copy(fontWeight = FontWeight.Bold),
                    color = markerColor,
                    modifier = Modifier.width(14.dp),
                    maxLines = 1,
                )
                Text(
                    text = highlightedCode,
                    style = LitHubCodeTextStyle,
                    color = defaultColor,
                    softWrap = wrapLines,
                    maxLines = if (wrapLines) Int.MAX_VALUE else 1,
                )
            }
        }
    }
}

private data class SplitRow(
    val left: DiffLine?,
    val leftHighlighted: AnnotatedString,
    val right: DiffLine?,
    val rightHighlighted: AnnotatedString,
)

@Composable
private fun SplitCodeRun(
    lines: List<DiffLine>,
    highlightedLines: List<AnnotatedString>,
    wrapLines: Boolean,
    horizontalScrollState: ScrollState,
    onLineClick: (Int) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val splitRows = remember(lines, highlightedLines) {
        pairLinesForSplitView(lines, highlightedLines)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        splitRows.forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
            ) {
                SplitHalfCell(
                    line = row.left,
                    highlightedCode = row.leftHighlighted,
                    wrapLines = wrapLines,
                    horizontalScrollState = horizontalScrollState,
                    onLineClick = onLineClick,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(extended.hairline),
                )
                SplitHalfCell(
                    line = row.right,
                    highlightedCode = row.rightHighlighted,
                    wrapLines = wrapLines,
                    horizontalScrollState = horizontalScrollState,
                    onLineClick = onLineClick,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SplitHalfCell(
    line: DiffLine?,
    highlightedCode: AnnotatedString,
    wrapLines: Boolean,
    horizontalScrollState: ScrollState,
    onLineClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val bg = when (line?.type) {
        DiffLineType.ADD -> extended.diffAddBackground
        DiffLineType.DELETE -> extended.diffDeleteBackground
        else -> Color.Transparent
    }
    val lineNumber = line?.newLineNumber ?: line?.oldLineNumber
    val scrollMod = if (wrapLines) Modifier else Modifier.horizontalScroll(horizontalScrollState)

    Row(
        modifier = modifier
            .background(bg)
            .clickable(enabled = lineNumber != null) {
                if (lineNumber != null) onLineClick(lineNumber)
            }
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = (lineNumber?.toString() ?: "").padStart(4, ' '),
            style = LitHubCodeTextStyle.copy(fontSize = 11.sp).tabularNumbers(),
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.width(28.dp),
            maxLines = 1,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .then(scrollMod),
        ) {
            Text(
                text = highlightedCode,
                style = LitHubCodeTextStyle.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurface,
                softWrap = wrapLines,
                maxLines = if (wrapLines) Int.MAX_VALUE else 1,
            )
        }
    }
}

private fun pairLinesForSplitView(
    lines: List<DiffLine>,
    highlightedLines: List<AnnotatedString>,
): List<SplitRow> {
    val emptyText = AnnotatedString("")
    fun highlightedAt(index: Int): AnnotatedString =
        highlightedLines.getOrElse(index) { AnnotatedString(lines[index].content.replace("\t", "    ")) }

    val result = mutableListOf<SplitRow>()
    var i = 0
    while (i < lines.size) {
        val current = lines[i]
        if (current.type == DiffLineType.CONTEXT) {
            val highlighted = highlightedAt(i)
            result.add(
                SplitRow(
                    left = current,
                    leftHighlighted = highlighted,
                    right = current,
                    rightHighlighted = highlighted,
                ),
            )
            i++
        } else {
            val deletes = mutableListOf<Pair<DiffLine, AnnotatedString>>()
            val adds = mutableListOf<Pair<DiffLine, AnnotatedString>>()
            while (i < lines.size && lines[i].type != DiffLineType.CONTEXT) {
                if (lines[i].type == DiffLineType.DELETE) {
                    deletes.add(lines[i] to highlightedAt(i))
                } else {
                    adds.add(lines[i] to highlightedAt(i))
                }
                i++
            }
            val maxLen = maxOf(deletes.size, adds.size)
            for (k in 0 until maxLen) {
                val leftPair = deletes.getOrNull(k)
                val rightPair = adds.getOrNull(k)
                result.add(
                    SplitRow(
                        left = leftPair?.first,
                        leftHighlighted = leftPair?.second ?: emptyText,
                        right = rightPair?.first,
                        rightHighlighted = rightPair?.second ?: emptyText,
                    ),
                )
            }
        }
    }
    return result
}

@Composable
private fun InlineReviewCommentCard(
    comment: InlineReviewComment,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    onReply: () -> Unit,
    onToggleResolve: () -> Unit,
    onUserClick: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val relativeTime = remember(comment.createdAtRelative) {
        formatRelativeTime(comment.createdAtRelative)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(extended.cardSurface),
    ) {
        HorizontalDivider(
            thickness = 0.5.dp,
            color = extended.hairline,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LitHubAvatar(
                        avatarUrl = githubAvatarUrl(comment.authorLogin),
                        fallbackName = comment.authorLogin,
                        size = 24.dp,
                        onClick = { onUserClick(comment.authorLogin) },
                    )
                    Text(
                        text = comment.authorLogin,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clickable { onUserClick(comment.authorLogin) },
                    )
                    if (relativeTime.isNotBlank()) {
                        Text(
                            text = "· $relativeTime",
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.textTertiary,
                            maxLines = 1,
                        )
                    }
                }

                if (comment.isResolved) {
                    FlatStatusTag(
                        label = "Resolved",
                        tone = LitHubStatusTone.OPEN,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(extended.amber),
                    )
                }
            }

            LitHubMarkdown(
                markdown = comment.body,
                baseRawImageUrl = baseRawImageUrl,
                baseWebUrl = baseWebUrl,
                onLinkClick = onOpenUrl,
                onUserClick = onUserClick,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clickable(role = Role.Button, onClick = onReply),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = "Reply",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clickable(role = Role.Button, onClick = onToggleResolve),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = if (comment.isResolved) "Unresolve" else "Resolve",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = extended.hairline,
        )
    }
}

@Composable
private fun InlineCommentComposerCard(
    lineNumber: Int,
    draft: String,
    onDraftChange: (String) -> Unit,
    onCancel: () -> Unit,
    onSubmit: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(extended.cardSurface),
    ) {
        HorizontalDivider(
            thickness = 0.5.dp,
            color = extended.hairline,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = LitHubIcons.AddComment,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Comment on line $lineNumber",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            OutlinedTextField(
                value = draft,
                onValueChange = onDraftChange,
                placeholder = {
                    Text(
                        text = "Write an inline review comment…",
                        color = MaterialTheme.colorScheme.outline,
                    )
                },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(6.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = extended.hairline,
                    focusedContainerColor = extended.codeWell,
                    unfocusedContainerColor = extended.codeWell,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onCancel) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.width(6.dp))
                Button(
                    onClick = onSubmit,
                    enabled = draft.isNotBlank(),
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Text("Add comment")
                }
            }
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = extended.hairline,
        )
    }
}

@Composable
private fun DiffReviewFloatingDock(
    canGoPrev: Boolean,
    canGoNext: Boolean,
    onPrevClick: () -> Unit,
    onFilesClick: () -> Unit,
    onNextClick: () -> Unit,
    onReviewClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = extended.cardSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = extended.hairline,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    DockCompactIconLabelButton(
                        icon = LitHubIcons.ArrowBack,
                        label = "Prev",
                        enabled = canGoPrev,
                        onClick = onPrevClick,
                    )
                    DockCompactIconLabelButton(
                        icon = LitHubIcons.Folder,
                        label = "Files",
                        enabled = true,
                        onClick = onFilesClick,
                    )
                    DockCompactIconLabelButton(
                        icon = LitHubIcons.ArrowForward,
                        label = "Next",
                        enabled = canGoNext,
                        onClick = onNextClick,
                    )
                }

                Button(
                    onClick = onReviewClick,
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.height(38.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Review",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun DockCompactIconLabelButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val tint = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    }

    Column(
        modifier = Modifier
            .defaultMinSize(minWidth = 52.dp, minHeight = 44.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.sp,
            ),
            color = tint,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FileTreeBottomSheet(
    files: List<DiffFile>,
    selectedIndex: Int,
    viewedCount: Int,
    onSelectFile: (Int) -> Unit,
    onToggleFileViewed: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extended.cardSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Changed files",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlatStatusTag(
                    label = "$viewedCount/${files.size} viewed",
                    tone = if (viewedCount == files.size && files.isNotEmpty()) {
                        LitHubStatusTone.OPEN
                    } else {
                        LitHubStatusTone.INFO
                    },
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 6.dp),
            ) {
                itemsIndexed(
                    items = files,
                    key = { _, f -> f.path },
                    contentType = { _, _ -> "diff-file-row" },
                ) { idx, file ->
                    val isSelected = idx == selectedIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                } else {
                                    Color.Transparent
                                },
                            )
                            .clickable { onSelectFile(idx) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(onClick = { onToggleFileViewed(file.path) }) {
                            Icon(
                                imageVector = if (file.isViewed) {
                                    LitHubIcons.CheckCircle
                                } else {
                                    LitHubIcons.RadioButtonUnchecked
                                },
                                contentDescription = if (file.isViewed) "Viewed" else "Not viewed",
                                tint = if (file.isViewed) {
                                    extended.emerald
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = file.fileName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = file.path,
                                style = LitHubMonoMetaTextStyle.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.outline,
                                maxLines = 1,
                                overflow = TextOverflow.StartEllipsis,
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "+${file.additions}",
                                style = LitHubMonoMetaTextStyle,
                                color = extended.emerald,
                            )
                            Text(
                                text = "-${file.deletions}",
                                style = LitHubMonoMetaTextStyle,
                                color = extended.coral,
                            )
                        }
                    }

                    if (idx < files.lastIndex) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = extended.hairline,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SubmitReviewBottomSheet(
    viewedCount: Int,
    totalFiles: Int,
    selectedOption: DiffReviewSubmitOption,
    summaryDraft: String,
    onSelectOption: (DiffReviewSubmitOption) -> Unit,
    onSummaryChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val submitContainerColor by animateColorAsState(
        targetValue = when (selectedOption) {
            DiffReviewSubmitOption.APPROVE -> extended.emerald
            DiffReviewSubmitOption.REQUEST_CHANGES -> extended.amber
            DiffReviewSubmitOption.COMMENT -> MaterialTheme.colorScheme.primary
        },
        animationSpec = colorSpec,
        label = "submitReviewContainerColor",
    )
    val submitContentColor by animateColorAsState(
        targetValue = when (selectedOption) {
            DiffReviewSubmitOption.REQUEST_CHANGES -> Color(0xFF181B20)
            DiffReviewSubmitOption.APPROVE,
            DiffReviewSubmitOption.COMMENT,
            -> MaterialTheme.colorScheme.onPrimary
        },
        animationSpec = colorSpec,
        label = "submitReviewContentColor",
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extended.cardSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Submit review",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlatStatusTag(
                    label = "$viewedCount/$totalFiles viewed",
                    tone = LitHubStatusTone.NEUTRAL,
                )
            }

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = extended.subtlePill,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    DiffReviewSubmitOption.entries.forEach { option ->
                        val selected = option == selectedOption
                        val segmentBg by animateColorAsState(
                            targetValue = if (selected) extended.cardSurface else Color.Transparent,
                            animationSpec = colorSpec,
                            label = "reviewOptionBg_${option.name}",
                        )
                        val segmentTextColor by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = colorSpec,
                            label = "reviewOptionText_${option.name}",
                        )
                        Surface(
                            onClick = { onSelectOption(option) },
                            shape = RoundedCornerShape(4.dp),
                            color = segmentBg,
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .padding(horizontal = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = segmentTextColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = summaryDraft,
                onValueChange = onSummaryChange,
                placeholder = {
                    Text(
                        text = "Optional summary note for the author…",
                        color = MaterialTheme.colorScheme.outline,
                    )
                },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(6.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = extended.hairline,
                    focusedContainerColor = extended.codeWell,
                    unfocusedContainerColor = extended.codeWell,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onSubmit,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = submitContainerColor,
                        contentColor = submitContentColor,
                    ),
                ) {
                    Text("Submit review")
                }
            }
        }
    }
}

@Composable
private fun DiffStatusBadge(status: String) {
    val extended = LitHubTheme.extendedColors
    val (letter, bgColor, fgColor) = when (status.lowercase()) {
        "added" -> Triple("A", extended.emeraldContainer, extended.emerald)
        "deleted", "removed" -> Triple("D", extended.coralContainer, extended.coral)
        "renamed" -> Triple("R", extended.purpleContainer, extended.purple)
        else -> Triple("M", extended.amberContainer, extended.amber)
    }
    Box(
        modifier = Modifier
            .size(18.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(bgColor),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letter,
            style = LitHubMonoMetaTextStyle.copy(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = fgColor,
            maxLines = 1,
        )
    }
}

private fun smartTruncatePath(path: String): String {
    val trimmed = path.trim()
    if (trimmed.length <= 34) return trimmed
    val parts = trimmed.split('/')
    if (parts.size <= 2) return trimmed
    return "…/${parts[parts.lastIndex - 1]}/${parts.last()}"
}
