package com.lithub.android.feature.repo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.ClipboardFeedbackHost
import com.lithub.android.core.designsystem.component.LitHubDetailExternalActions
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubModalBottomSheet
import com.lithub.android.core.designsystem.component.LitHubSegmentedControl
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubSyntaxHighlighter
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalCodeTheme
import com.lithub.android.core.designsystem.theme.LocalCodeWordWrapDefault
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.GitHubEndpointProvider
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoComparison
import java.util.Locale
import com.lithub.android.core.designsystem.R as DesignSystemR

private enum class ComparePickerTarget {
    BASE,
    HEAD,
}

@Composable
internal fun RepoCompareScreen(
    owner: String,
    repoName: String,
    defaultBranch: String,
    state: RepoCompareSheetState,
    onSelectBase: (String) -> Unit,
    onSelectHead: (String) -> Unit,
    onSwapRefs: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onSelectCommit: (String) -> Unit,
    onCreatePullRequest: (base: String, head: String) -> Unit,
    onOpenInBrowser: (String) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onUserClick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val haptics = rememberLitHubHaptics()
    val clipboardFeedbackHost =
        remember(coroutineScope, snackbarHostState, haptics) {
            ClipboardFeedbackHost(
                coroutineScope = coroutineScope,
                snackbarHostState = snackbarHostState,
                haptics = haptics,
            )
        }
    var activePickerTarget by remember { mutableStateOf<ComparePickerTarget?>(null) }
    val defaultWordWrap = LocalCodeWordWrapDefault.current
    var wrapLinesOverride by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val wrapLines = wrapLinesOverride ?: defaultWordWrap
    val comparison = state.comparison
    val isIdenticalComparison =
        comparison != null &&
            (
                comparison.status.equals("identical", ignoreCase = true) ||
                    (comparison.commits.isEmpty() && comparison.files.isEmpty() && comparison.totalCommits == 0)
            )
    val showWrapLinesToggle = state.selectedTab == 1 && comparison != null && !isIdenticalComparison

    val branchNames = remember(state.branches) { state.branches.map { it.name }.toSet() }
    val tagNames = remember(state.tags) { state.tags.map { it.name }.toSet() }
    val canCreatePr =
        remember(state.baseRef, state.headRef, branchNames, tagNames) {
            val base = state.baseRef.trim()
            val head = state.headRef.trim()
            if (base.isBlank() || head.isBlank() || base == head) {
                false
            } else if (branchNames.isNotEmpty()) {
                base in branchNames && head in branchNames
            } else {
                base !in tagNames && head !in tagNames
            }
        }

    RepoSubpageScaffold(
        title = stringResource(R.string.repo_compare_title),
        subtitle = "$owner/$repoName",
        onBack = onDismiss,
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        showTopBarDivider = true,
        snackbarHost = {
            LitHubSnackbarHost(hostState = snackbarHostState)
        },
        actions = {
            if (showWrapLinesToggle) {
                IconButton(
                    onClick = { wrapLinesOverride = !wrapLines },
                    colors =
                        if (wrapLines) {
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
                        contentDescription =
                            if (wrapLines) {
                                stringResource(R.string.repo_code_disable_line_wrap_cd)
                            } else {
                                stringResource(R.string.repo_code_wrap_lines_cd)
                            },
                    )
                }
            }
            if (owner.isNotBlank() && repoName.isNotBlank()) {
                val webBaseUrl = LocalGitHubWebBaseUrl.current
                val compareUrl =
                    buildCompareWebUrl(
                        owner = owner,
                        repo = repoName,
                        base = state.baseRef,
                        head = state.headRef,
                        webBaseUrl = webBaseUrl,
                    )
                val compareSubject =
                    if (state.baseRef.isNotBlank() && state.headRef.isNotBlank()) {
                        "$owner/$repoName (${state.baseRef}...${state.headRef})"
                    } else {
                        "$owner/$repoName"
                    }
                LitHubDetailExternalActions(
                    url = compareUrl,
                    copyLabel = "Comparison URL",
                    shareSubject = compareSubject,
                    feedbackHost = clipboardFeedbackHost,
                    onOpenInBrowser = onOpenInBrowser,
                )
            }
        },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Ref pickers: Base <-> Head
            CompareRefPickerBar(
                baseRef = state.baseRef.ifBlank { defaultBranch.ifBlank { "main" } },
                headRef = state.headRef.ifBlank { defaultBranch.ifBlank { "main" } },
                isLoadingRefs = state.isLoadingRefs,
                isTagBase = state.baseRef in tagNames && state.baseRef !in branchNames,
                isTagHead = state.headRef in tagNames && state.headRef !in branchNames,
                onClickBase = { activePickerTarget = ComparePickerTarget.BASE },
                onClickHead = { activePickerTarget = ComparePickerTarget.HEAD },
                onSwap = onSwapRefs,
            )

            LitHubHairlineDivider()

            val comparison = state.comparison
            when {
                state.isLoading && comparison == null -> {
                    Box(modifier = Modifier.fillMaxSize().padding(top = 8.dp)) {
                        LitHubListSkeleton(itemCount = 6)
                    }
                }

                state.errorMessage != null && comparison == null -> {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        LitHubErrorState(
                            error = state.errorMessage,
                            onRetry = onRetry,
                        )
                    }
                }

                comparison != null -> {
                    if (state.errorMessage != null) {
                        LitHubInlineStatusPill(
                            message = state.errorMessage.asString(),
                            onRetry = onRetry,
                            retryLabel = stringResource(R.string.repo_action_retry),
                        )
                    }
                    val isIdentical =
                        comparison.status.equals("identical", ignoreCase = true) ||
                            (comparison.commits.isEmpty() && comparison.files.isEmpty() && comparison.totalCommits == 0)

                    CompareSummaryBar(
                        comparison = comparison,
                        canCreatePr = canCreatePr && !isIdentical,
                        onCreatePullRequest = {
                            onCreatePullRequest(state.baseRef, state.headRef)
                        },
                    )

                    LitHubHairlineDivider()

                    if (isIdentical) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            LitHubEmptyState(
                                title = stringResource(R.string.repo_compare_identical_title),
                                subtitle =
                                    stringResource(
                                        R.string.repo_compare_identical_subtitle,
                                        comparison.baseRef,
                                        comparison.headRef,
                                    ),
                                icon = LitHubIcons.CompareArrows,
                            )
                        }
                    } else {
                        val commitCount = maxOf(comparison.totalCommits, comparison.commits.size)
                        val filesCount = comparison.files.size
                        LitHubSegmentedControl(
                            options =
                                listOf(
                                    stringResource(R.string.repo_compare_commits_tab, commitCount),
                                    stringResource(R.string.repo_compare_files_changed_tab, filesCount),
                                ),
                            selectedIndex = state.selectedTab,
                            onSelect = onSelectTab,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )

                        if (state.selectedTab == 0) {
                            if (comparison.commits.isEmpty()) {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxSize()
                                            .padding(16.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    LitHubEmptyState(
                                        title = stringResource(R.string.repo_compare_no_commits_title),
                                        subtitle =
                                            stringResource(
                                                R.string.repo_compare_no_commits_subtitle,
                                                comparison.headRef,
                                            ),
                                        icon = LitHubIcons.Commit,
                                    )
                                }
                            } else {
                                LazyColumn(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .weight(1f),
                                    contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
                                ) {
                                    itemsIndexed(
                                        items = comparison.commits,
                                        key = { _, commit -> commit.sha },
                                        contentType = { _, _ -> "compare_commit_row" },
                                    ) { index, commit ->
                                        CommitHistoryRow(
                                            commit = commit,
                                            onClick = { onSelectCommit(commit.sha) },
                                            onAuthorClick = {
                                                val login = commit.authorLogin.ifBlank { commit.authorName }
                                                if (login.isNotBlank()) onUserClick(login)
                                            },
                                        )
                                        if (index < comparison.commits.lastIndex) {
                                            LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                                        }
                                    }
                                }
                            }
                        } else {
                            if (comparison.files.isEmpty()) {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxSize()
                                            .padding(16.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    LitHubEmptyState(
                                        title = stringResource(R.string.repo_commits_no_diffs_title),
                                        subtitle = stringResource(R.string.repo_compare_no_diffs_subtitle),
                                        icon = LitHubIcons.Description,
                                    )
                                }
                            } else {
                                LazyColumn(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .weight(1f),
                                    contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
                                ) {
                                    comparison.files.forEach { diffFile ->
                                        item(
                                            key = "compare_diff_header_${diffFile.path}",
                                            contentType = "diff_file_header",
                                        ) {
                                            CommitDiffFileHeader(diffFile = diffFile)
                                        }
                                        if (diffFile.hunks.isNotEmpty()) {
                                            itemsIndexed(
                                                items = diffFile.hunks,
                                                key = { hunkIndex, _ ->
                                                    "compare_diff_hunk_${diffFile.path}_$hunkIndex"
                                                },
                                                contentType = { _, _ -> "diff_hunk" },
                                            ) { _, hunk ->
                                                val inferredLanguage =
                                                    remember(diffFile.path) {
                                                        LitHubSyntaxHighlighter.inferLanguage(diffFile.path)
                                                    }
                                                val codeTheme = LocalCodeTheme.current
                                                Column(
                                                    modifier =
                                                        Modifier
                                                            .fillMaxWidth()
                                                            .background(extended.codeWell),
                                                ) {
                                                    CommitDiffHunkBlock(
                                                        hunk = hunk,
                                                        inferredLanguage = inferredLanguage,
                                                        isDark = extended.isDark,
                                                        codeTheme = codeTheme,
                                                        wrapLines = wrapLines,
                                                    )
                                                }
                                            }
                                        } else {
                                            item(
                                                key = "compare_diff_omitted_${diffFile.path}",
                                                contentType = "diff_omitted_notice",
                                            ) {
                                                Box(
                                                    modifier =
                                                        Modifier
                                                            .fillMaxWidth()
                                                            .background(extended.codeWell)
                                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                                ) {
                                                    Text(
                                                        text = stringResource(R.string.repo_compare_diff_omitted),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                        item(
                                            key = "compare_diff_divider_${diffFile.path}",
                                            contentType = "diff_file_divider",
                                        ) {
                                            LitHubHairlineDivider()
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

    val pickerTarget = activePickerTarget
    if (pickerTarget != null) {
        CompareRefPickerSheet(
            title =
                stringResource(
                    if (pickerTarget == ComparePickerTarget.BASE) {
                        R.string.repo_compare_select_base_ref
                    } else {
                        R.string.repo_compare_select_compare_ref
                    },
                ),
            selectedRef = if (pickerTarget == ComparePickerTarget.BASE) state.baseRef else state.headRef,
            defaultBranch = defaultBranch.ifBlank { "main" },
            branches = state.branches,
            tags = state.tags,
            isLoading = state.isLoadingRefs,
            onSelectRef = { ref ->
                activePickerTarget = null
                if (pickerTarget == ComparePickerTarget.BASE) {
                    onSelectBase(ref)
                } else {
                    onSelectHead(ref)
                }
            },
            onDismiss = { activePickerTarget = null },
        )
    }
}

@Composable
private fun CompareRefPickerBar(
    baseRef: String,
    headRef: String,
    isLoadingRefs: Boolean,
    isTagBase: Boolean,
    isTagHead: Boolean,
    onClickBase: () -> Unit,
    onClickHead: () -> Unit,
    onSwap: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CompareRefButton(
            label = stringResource(R.string.repo_compare_label_base),
            refName = baseRef,
            isTag = isTagBase,
            isLoading = isLoadingRefs,
            onClick = onClickBase,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = onSwap,
        ) {
            Icon(
                imageVector = LitHubIcons.SwapHoriz,
                contentDescription = stringResource(R.string.repo_compare_swap_refs_cd),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        CompareRefButton(
            label = stringResource(R.string.repo_compare_label_compare),
            refName = headRef,
            isTag = isTagHead,
            isLoading = isLoadingRefs,
            onClick = onClickHead,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CompareRefButton(
    label: String,
    refName: String,
    isTag: Boolean,
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Column(
        modifier =
            modifier
                .clip(LitHubControlShape)
                .border(width = 1.dp, color = extended.cardBorder, shape = LitHubControlShape)
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = if (isTag) LitHubIcons.LocalOffer else LitHubIcons.AccountTree,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = refName,
                style = LitHubMonoMetaTextStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.5.dp,
                )
            } else {
                Icon(
                    imageVector = LitHubIcons.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun CompareSummaryBar(
    comparison: RepoComparison,
    canCreatePr: Boolean,
    onCreatePullRequest: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val normalizedStatus = comparison.status.lowercase(Locale.US)
    val (statusLabel, statusContainer, statusContent) =
        when (normalizedStatus) {
            "ahead" ->
                Triple(
                    stringResource(R.string.repo_compare_status_ahead),
                    extended.emeraldContainer,
                    extended.emerald,
                )
            "behind" ->
                Triple(
                    stringResource(R.string.repo_compare_status_behind),
                    extended.amberContainer,
                    extended.amber,
                )
            "diverged" ->
                Triple(
                    stringResource(R.string.repo_compare_status_diverged),
                    MaterialTheme.colorScheme.primaryContainer,
                    MaterialTheme.colorScheme.primary,
                )
            "identical" ->
                Triple(
                    stringResource(R.string.repo_compare_status_identical),
                    extended.surfaceInset,
                    MaterialTheme.colorScheme.onSurfaceVariant,
                )
            else ->
                Triple(
                    comparison.status.replaceFirstChar { it.uppercase(Locale.US) }.ifBlank {
                        stringResource(R.string.repo_compare_status_compared)
                    },
                    extended.surfaceInset,
                    MaterialTheme.colorScheme.onSurfaceVariant,
                )
        }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .clip(LitHubControlShape)
                        .background(statusContainer)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = statusContent,
                )
            }

            if (comparison.aheadBy > 0 || comparison.behindBy > 0) {
                val aheadText =
                    if (comparison.aheadBy > 0) {
                        pluralStringResource(R.plurals.repo_compare_ahead_by, comparison.aheadBy, comparison.aheadBy)
                    } else {
                        null
                    }
                val behindText =
                    if (comparison.behindBy > 0) {
                        pluralStringResource(R.plurals.repo_compare_behind_by, comparison.behindBy, comparison.behindBy)
                    } else {
                        null
                    }
                val divergenceText = listOfNotNull(aheadText, behindText).joinToString(" · ")
                Text(
                    text = divergenceText,
                    style = LitHubMetaTextStyle.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            val commitCount = maxOf(comparison.totalCommits, comparison.commits.size)
            Text(
                text = pluralStringResource(R.plurals.repo_compare_commit_count, commitCount, commitCount),
                style = LitHubMetaTextStyle.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text(
                text =
                    pluralStringResource(
                        R.plurals.repo_compare_file_count,
                        comparison.files.size,
                        comparison.files.size,
                    ),
                style = LitHubMetaTextStyle.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (comparison.totalAdditions > 0) {
                Text(
                    text = "+${comparison.totalAdditions}",
                    style = LitHubMonoMetaTextStyle.tabularNumbers(),
                    color = extended.emerald,
                )
            }
            if (comparison.totalDeletions > 0) {
                Text(
                    text = "-${comparison.totalDeletions}",
                    style = LitHubMonoMetaTextStyle.tabularNumbers(),
                    color = extended.coral,
                )
            }
        }

        if (canCreatePr) {
            FilledTonalButton(
                onClick = onCreatePullRequest,
                shape = LitHubControlShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors =
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
            ) {
                Icon(
                    imageVector = LitHubIcons.GitPullRequest,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.repo_compare_create_pr),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompareRefPickerSheet(
    title: String,
    selectedRef: String,
    defaultBranch: String,
    branches: List<RepoBranchItem>,
    tags: List<RepoBranchItem>,
    isLoading: Boolean,
    onSelectRef: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState =
        rememberBottomSheetState(
            SheetValue.Hidden,
            setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    var selectedTab by remember {
        mutableIntStateOf(
            if (tags.any { it.name == selectedRef } && branches.none { it.name == selectedRef }) 1 else 0,
        )
    }

    LitHubModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                    .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            LitHubSegmentedControl(
                options =
                    listOf(
                        if (branches.isNotEmpty()) {
                            stringResource(R.string.repo_branches_tab_count, branches.size)
                        } else {
                            stringResource(R.string.repo_branches_tab)
                        },
                        if (tags.isNotEmpty()) {
                            stringResource(R.string.repo_tags_tab_count, tags.size)
                        } else {
                            stringResource(R.string.repo_tags_tab)
                        },
                    ),
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it },
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            val items = if (selectedTab == 0) branches else tags
            when {
                isLoading && items.isEmpty() -> {
                    LitHubListSkeleton(itemCount = 4)
                }

                items.isEmpty() -> {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        LitHubEmptyState(
                            title =
                                stringResource(
                                    if (selectedTab == 0) {
                                        R.string.repo_no_branches_title
                                    } else {
                                        R.string.repo_no_tags_title
                                    },
                                ),
                            subtitle =
                                stringResource(
                                    if (selectedTab == 0) {
                                        R.string.repo_no_branches_subtitle
                                    } else {
                                        R.string.repo_no_tags_subtitle
                                    },
                                ),
                            icon = if (selectedTab == 0) LitHubIcons.AccountTree else LitHubIcons.LocalOffer,
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp),
                    ) {
                        itemsIndexed(
                            items = items,
                            key = { _, item -> "compare_ref_${selectedTab}_${item.name}" },
                            contentType = { _, _ -> "compare_ref_row" },
                        ) { _, item ->
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectRef(item.name) }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector =
                                        if (selectedTab == 1) {
                                            LitHubIcons.LocalOffer
                                        } else {
                                            LitHubIcons.AccountTree
                                        },
                                    contentDescription = null,
                                    tint =
                                        if (item.name == selectedRef) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = item.name,
                                    style = LitHubMonoMetaTextStyle,
                                    color =
                                        if (item.name == selectedRef) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (selectedTab == 0 && item.name == defaultBranch) {
                                    Text(
                                        text = stringResource(R.string.repo_branch_default_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (item.name == selectedRef) {
                                    Icon(
                                        imageVector = LitHubIcons.Check,
                                        contentDescription =
                                            stringResource(DesignSystemR.string.designsystem_triage_selected_cd),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

private fun buildCompareWebUrl(
    owner: String,
    repo: String,
    base: String,
    head: String,
    webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
): String {
    val cleanBase = base.trim()
    val cleanHead = head.trim()
    val normalizedBase = GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)
    return when {
        cleanBase.isNotEmpty() && cleanHead.isNotEmpty() ->
            "$normalizedBase/$owner/$repo/compare/$cleanBase...$cleanHead"
        cleanHead.isNotEmpty() ->
            "$normalizedBase/$owner/$repo/compare/$cleanHead"
        else ->
            "$normalizedBase/$owner/$repo/compare"
    }
}
