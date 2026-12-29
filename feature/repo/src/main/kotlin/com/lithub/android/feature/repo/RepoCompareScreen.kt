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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.ClipboardFeedbackHost
import com.lithub.android.core.designsystem.component.LitHubDetailExternalActions
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubLineWrapToggleButton
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubModalBottomSheet
import com.lithub.android.core.designsystem.component.LitHubSegmentedControl
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubSyntaxHighlighter
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.ZenScrollChromeState
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.defaultLitHubTopAppBarWindowInsets
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalCodeTheme
import com.lithub.android.core.designsystem.theme.LocalCodeWordWrapDefault
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoComparison
import java.util.Locale
import com.lithub.android.core.designsystem.R as DesignSystemR

private enum class ComparePickerTarget {
    BASE,
    HEAD,
}

private val RepoComparison.isIdentical: Boolean
    get() =
        status.equals("identical", ignoreCase = true) ||
            (commits.isEmpty() && files.isEmpty() && totalCommits == 0)

private val RepoCompareSheetState.canCreatePr: Boolean
    get() {
        val base = baseRef.trim()
        val head = headRef.trim()
        val branchNames = branches.mapTo(HashSet(branches.size)) { it.name }
        val tagNames = tags.mapTo(HashSet(tags.size)) { it.name }
        return when {
            base.isBlank() || head.isBlank() || base == head -> false
            branchNames.isNotEmpty() -> base in branchNames && head in branchNames
            else -> base !in tagNames && head !in tagNames
        }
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
    onRetryRefs: () -> Unit = {},
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptics = rememberLitHubHaptics()
    val feedbackHost =
        remember(scope, snackbarHostState, haptics) { ClipboardFeedbackHost(scope, snackbarHostState, haptics) }
    var activePickerTarget by remember { mutableStateOf<ComparePickerTarget?>(null) }
    var wrapLinesOverride by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val wrapLines = wrapLinesOverride ?: LocalCodeWordWrapDefault.current
    val commitsListState = rememberLazyListState()
    val filesListState = rememberLazyListState()

    RepoCompareChrome.Scaffold(
        owner = owner,
        repoName = repoName,
        state = state,
        wrapLines = wrapLines,
        commitsListState = commitsListState,
        filesListState = filesListState,
        snackbarHostState = snackbarHostState,
        feedbackHost = feedbackHost,
        onRefresh = onRefresh,
        onDismiss = onDismiss,
        onToggleWrapLines = { wrapLinesOverride = !wrapLines },
        onOpenInBrowser = onOpenInBrowser,
    ) {
        RepoCompareScaffoldContent(
            owner = owner,
            repoName = repoName,
            defaultBranch = defaultBranch,
            state = state,
            wrapLines = wrapLines,
            navBarBottom = navBarBottom,
            commitsListState = commitsListState,
            filesListState = filesListState,
            onOpenPicker = { activePickerTarget = it },
            onSwapRefs = onSwapRefs,
            onSelectTab = onSelectTab,
            onSelectCommit = onSelectCommit,
            onCreatePullRequest = onCreatePullRequest,
            onRetry = onRetry,
            onOpenInBrowser = onOpenInBrowser,
            onUserClick = onUserClick,
        )
    }

    RepoCompareChrome.PickerOverlay(
        activeTarget = activePickerTarget,
        defaultBranch = defaultBranch,
        state = state,
        onRetryRefs = onRetryRefs,
        onDismiss = { activePickerTarget = null },
        onSelectBase = onSelectBase,
        onSelectHead = onSelectHead,
    )
}

private object RepoCompareChrome {
    @Composable
    fun Scaffold(
        owner: String,
        repoName: String,
        state: RepoCompareSheetState,
        wrapLines: Boolean,
        commitsListState: LazyListState,
        filesListState: LazyListState,
        snackbarHostState: SnackbarHostState,
        feedbackHost: ClipboardFeedbackHost,
        onRefresh: () -> Unit,
        onDismiss: () -> Unit,
        onToggleWrapLines: () -> Unit,
        onOpenInBrowser: (String) -> Unit,
        content: @Composable () -> Unit,
    ) {
        val zenEnabled = LitHubTheme.zenMode.isImmersiveReadingActive
        val scrollChromeState = rememberState(zenEnabled, state, commitsListState, filesListState)
        val contentModifier =
            if (zenEnabled && !scrollChromeState.isChromeVisible) {
                Modifier.windowInsetsPadding(defaultLitHubTopAppBarWindowInsets())
            } else {
                Modifier
            }
        RepoSubpageScaffold(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.nestedScroll(scrollChromeState.nestedScrollConnection),
            contentModifier = contentModifier,
            snackbarHost = { LitHubSnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopBar(
                    owner = owner,
                    repoName = repoName,
                    state = state,
                    wrapLines = wrapLines,
                    scrollChromeState = scrollChromeState,
                    onDismiss = onDismiss,
                    onToggleWrapLines = onToggleWrapLines,
                    clipboardFeedbackHost = feedbackHost,
                    onOpenInBrowser = onOpenInBrowser,
                )
            },
            content = { content() },
        )
    }

    @Composable
    fun rememberState(
        enabled: Boolean,
        state: RepoCompareSheetState,
        commitsListState: LazyListState,
        filesListState: LazyListState,
    ): ZenScrollChromeState {
        val scrollChromeState = rememberZenScrollChromeState(enabled = enabled)
        val comparison = state.comparison
        val activeListState =
            when {
                comparison == null || comparison.isIdentical -> null
                state.selectedTab == 0 && comparison.commits.isNotEmpty() -> commitsListState
                state.selectedTab != 0 && comparison.files.isNotEmpty() -> filesListState
                else -> null
            }
        if (activeListState != null) {
            SyncZenChromeAtTop(listState = activeListState, chromeState = scrollChromeState)
        } else {
            LaunchedEffect(scrollChromeState) {
                scrollChromeState.canScroll = false
                scrollChromeState.show()
            }
        }
        LaunchedEffect(enabled, state.selectedTab, state.baseRef, state.headRef) {
            scrollChromeState.show()
        }
        return scrollChromeState
    }

    @Composable
    fun TopBar(
        owner: String,
        repoName: String,
        state: RepoCompareSheetState,
        wrapLines: Boolean,
        scrollChromeState: ZenScrollChromeState,
        onDismiss: () -> Unit,
        onToggleWrapLines: () -> Unit,
        clipboardFeedbackHost: ClipboardFeedbackHost,
        onOpenInBrowser: (String) -> Unit,
    ) {
        ZenAutoHideHeader(state = scrollChromeState) {
            Column(modifier = Modifier.fillMaxWidth()) {
                LitHubTopAppBar(
                    title = stringResource(R.string.repo_compare_title),
                    subtitle = "$owner/$repoName",
                    onBack = onDismiss,
                    actions = {
                        if (state.selectedTab == 1 && state.comparison?.isIdentical == false) {
                            LitHubLineWrapToggleButton(
                                wrapped = wrapLines,
                                onToggle = onToggleWrapLines,
                            )
                        }
                        if (owner.isNotBlank() && repoName.isNotBlank()) {
                            val cleanBase = state.baseRef.trim()
                            val cleanHead = state.headRef.trim()
                            val compareUrl =
                                GitHubUrlBuilder.compareUrl(
                                    owner = owner,
                                    repo = repoName,
                                    baseRef = cleanBase,
                                    headRef = cleanHead,
                                    webBaseUrl = LocalGitHubWebBaseUrl.current,
                                )
                            val compareSubject =
                                if (cleanBase.isNotEmpty() && cleanHead.isNotEmpty()) {
                                    "$owner/$repoName ($cleanBase...$cleanHead)"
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
                )
                LitHubHairlineDivider()
            }
        }
    }

    @Composable
    fun PickerOverlay(
        activeTarget: ComparePickerTarget?,
        defaultBranch: String,
        state: RepoCompareSheetState,
        onRetryRefs: () -> Unit,
        onDismiss: () -> Unit,
        onSelectBase: (String) -> Unit,
        onSelectHead: (String) -> Unit,
    ) {
        activeTarget?.let { target ->
            CompareRefPickerSheet(
                target = target,
                defaultBranch = defaultBranch.ifBlank { "main" },
                state = state,
                onRetryRefs = onRetryRefs,
                onDismiss = onDismiss,
            ) { ref ->
                onDismiss()
                if (target == ComparePickerTarget.BASE) onSelectBase(ref) else onSelectHead(ref)
            }
        }
    }
}

@Composable
private fun RepoCompareScaffoldContent(
    owner: String,
    repoName: String,
    defaultBranch: String,
    state: RepoCompareSheetState,
    wrapLines: Boolean,
    navBarBottom: Dp,
    commitsListState: LazyListState,
    filesListState: LazyListState,
    onOpenPicker: (ComparePickerTarget) -> Unit,
    onSwapRefs: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onSelectCommit: (String) -> Unit,
    onCreatePullRequest: (base: String, head: String) -> Unit,
    onRetry: () -> Unit,
    onOpenInBrowser: (String) -> Unit,
    onUserClick: (String) -> Unit,
) {
    val branchNames = remember(state.branches) { state.branches.mapTo(HashSet(state.branches.size)) { it.name } }
    val tagNames = remember(state.tags) { state.tags.mapTo(HashSet(state.tags.size)) { it.name } }
    Column(modifier = Modifier.fillMaxSize()) {
        CompareRefPickerBar(
            baseRef = state.baseRef.ifBlank { defaultBranch.ifBlank { "main" } },
            headRef = state.headRef.ifBlank { defaultBranch.ifBlank { "main" } },
            isLoadingRefs = state.isLoadingRefs,
            isTagBase = state.baseRef in tagNames && state.baseRef !in branchNames,
            isTagHead = state.headRef in tagNames && state.headRef !in branchNames,
            onClickBase = { onOpenPicker(ComparePickerTarget.BASE) },
            onClickHead = { onOpenPicker(ComparePickerTarget.HEAD) },
            onSwap = onSwapRefs,
        )
        LitHubHairlineDivider()
        val comparison = state.comparison
        when {
            state.isLoading && comparison == null ->
                Box(modifier = Modifier.fillMaxSize().padding(top = 8.dp)) { LitHubListSkeleton(itemCount = 6) }
            state.errorMessage != null && comparison == null -> {
                val webBaseUrl = LocalGitHubWebBaseUrl.current
                val externalUrlOpener = LocalExternalUrlOpener.current
                val compareUrl =
                    owner.takeIf { it.isNotBlank() && repoName.isNotBlank() }?.let {
                        GitHubUrlBuilder.compareUrl(owner, repoName, state.baseRef, state.headRef, webBaseUrl)
                    }
                val openInBrowserLabel =
                    stringResource(DesignSystemR.string.designsystem_action_open_in_browser)
                Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    LitHubErrorState(
                        error = state.errorMessage,
                        onRetry = onRetry,
                        secondaryActionLabel = compareUrl?.let { openInBrowserLabel },
                        onSecondaryAction =
                            compareUrl?.let { url ->
                                { externalUrlOpener?.invoke(url) ?: onOpenInBrowser(url) }
                            },
                    )
                }
            }
            comparison != null ->
                RepoCompareLoadedContent(
                    state = state,
                    comparison = comparison,
                    canCreatePr = remember(state) { state.canCreatePr },
                    wrapLines = wrapLines,
                    navBarBottom = navBarBottom,
                    commitsListState = commitsListState,
                    filesListState = filesListState,
                    onSelectTab = onSelectTab,
                    onSelectCommit = onSelectCommit,
                    onCreatePullRequest = onCreatePullRequest,
                    onRetry = onRetry,
                    onUserClick = onUserClick,
                )
        }
    }
}

@Composable
private fun RepoCompareLoadedContent(
    state: RepoCompareSheetState,
    comparison: RepoComparison,
    canCreatePr: Boolean,
    wrapLines: Boolean,
    navBarBottom: Dp,
    commitsListState: LazyListState,
    filesListState: LazyListState,
    onSelectTab: (Int) -> Unit,
    onSelectCommit: (String) -> Unit,
    onCreatePullRequest: (base: String, head: String) -> Unit,
    onRetry: () -> Unit,
    onUserClick: (String) -> Unit,
) {
    val retryLabel = stringResource(R.string.repo_action_retry)
    state.errorMessage?.let { LitHubInlineStatusPill(it.asString(), onRetry = onRetry, retryLabel = retryLabel) }
    val isIdentical = comparison.isIdentical
    CompareSummaryBar(comparison, canCreatePr && !isIdentical) { onCreatePullRequest(state.baseRef, state.headRef) }
    LitHubHairlineDivider()
    if (isIdentical) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            val title = stringResource(R.string.repo_compare_identical_title)
            val sub = stringResource(R.string.repo_compare_identical_subtitle, comparison.baseRef, comparison.headRef)
            LitHubEmptyState(title, sub, icon = LitHubIcons.CompareArrows)
        }
    } else {
        val commitCount = maxOf(comparison.totalCommits, comparison.commits.size)
        val tabs =
            listOf(
                stringResource(R.string.repo_compare_commits_tab, commitCount),
                stringResource(R.string.repo_compare_files_changed_tab, comparison.files.size),
            )
        LitHubSegmentedControl(tabs, state.selectedTab, onSelectTab, Modifier.padding(16.dp, 10.dp))
        when {
            state.selectedTab != 0 -> RepoCompareFilesTab(comparison, wrapLines, navBarBottom, filesListState)
            comparison.commits.isEmpty() ->
                Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    val title = stringResource(R.string.repo_compare_no_commits_title)
                    val sub = stringResource(R.string.repo_compare_no_commits_subtitle, comparison.headRef)
                    LitHubEmptyState(title, sub, icon = LitHubIcons.Commit)
                }
            else ->
                LazyColumn(
                    state = commitsListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
                ) {
                    itemsIndexed(
                        comparison.commits,
                        key = { _, c -> c.sha },
                        contentType = { _, _ -> "compare_commit_row" },
                    ) { i, commit ->
                        val author = commit.authorLogin.ifBlank { commit.authorName }
                        CommitHistoryRow(
                            commit,
                            { onSelectCommit(commit.sha) },
                            { if (author.isNotBlank()) onUserClick(author) },
                        )
                        if (i < comparison.commits.lastIndex) {
                            LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                        }
                    }
                }
        }
    }
}

@Composable
private fun RepoCompareFilesTab(
    comparison: RepoComparison,
    wrapLines: Boolean,
    navBarBottom: Dp,
    listState: LazyListState = rememberLazyListState(),
) {
    val extended = LitHubTheme.extendedColors
    if (comparison.files.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            LitHubEmptyState(
                title = stringResource(R.string.repo_commits_no_diffs_title),
                subtitle = stringResource(R.string.repo_compare_no_diffs_subtitle),
                icon = LitHubIcons.Description,
            )
        }
        return
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
    ) {
        comparison.files.forEach { diffFile ->
            item(key = "compare_diff_header_${diffFile.path}", contentType = "diff_file_header") {
                CommitDiffFileHeader(diffFile = diffFile)
            }
            if (diffFile.hunks.isNotEmpty()) {
                itemsIndexed(
                    items = diffFile.hunks,
                    key = { hunkIndex, _ -> "compare_diff_hunk_${diffFile.path}_$hunkIndex" },
                    contentType = { _, _ -> "diff_hunk" },
                ) { _, hunk ->
                    val inferredLanguage =
                        remember(diffFile.path) { LitHubSyntaxHighlighter.inferLanguage(diffFile.path) }
                    val codeTheme = LocalCodeTheme.current
                    Column(modifier = Modifier.fillMaxWidth().background(extended.codeWell)) {
                        CommitDiffHunkBlock(hunk, inferredLanguage, extended.isDark, codeTheme, wrapLines)
                    }
                }
            } else {
                item(key = "compare_diff_omitted_${diffFile.path}", contentType = "diff_omitted_notice") {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .background(
                                    extended.codeWell,
                                ).padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.repo_compare_diff_omitted),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item(key = "compare_diff_divider_${diffFile.path}", contentType = "diff_file_divider") {
                LitHubHairlineDivider()
            }
        }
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
    target: ComparePickerTarget,
    defaultBranch: String,
    state: RepoCompareSheetState,
    onRetryRefs: () -> Unit,
    onDismiss: () -> Unit,
    onSelectRef: (String) -> Unit,
) {
    val isBase = target == ComparePickerTarget.BASE
    val selectedRef = if (isBase) state.baseRef else state.headRef
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    var selectedTab by remember {
        mutableIntStateOf(
            if (state.tags.any { it.name == selectedRef } && state.branches.none { it.name == selectedRef }) 1 else 0,
        )
    }
    val bottomInsets = WindowInsets.navigationBars.union(WindowInsets.ime)

    LitHubModalBottomSheet(onDismiss, sheetState = sheetState, contentWindowInsets = { WindowInsets(0, 0, 0, 0) }) {
        Column(
            modifier = Modifier.fillMaxWidth().windowInsetsPadding(bottomInsets).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val titleRes =
                if (isBase) R.string.repo_compare_select_base_ref else R.string.repo_compare_select_compare_ref
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            val branchesLabel =
                if (state.branches.isNotEmpty()) {
                    stringResource(R.string.repo_branches_tab_count, state.branches.size)
                } else {
                    stringResource(R.string.repo_branches_tab)
                }
            val tagsLabel =
                if (state.tags.isNotEmpty()) {
                    stringResource(R.string.repo_tags_tab_count, state.tags.size)
                } else {
                    stringResource(R.string.repo_tags_tab)
                }
            LitHubSegmentedControl(
                options = listOf(branchesLabel, tagsLabel),
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            CompareRefPickerTabContent(
                selectedTab = selectedTab,
                selectedRef = selectedRef,
                defaultBranch = defaultBranch,
                items = if (selectedTab == 0) state.branches else state.tags,
                activeError = if (selectedTab == 0) state.branchesError else state.tagsError,
                isLoading = state.isLoadingRefs,
                onSelectRef = onSelectRef,
                onRetryRefs = onRetryRefs,
            )
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun CompareRefPickerTabContent(
    selectedTab: Int,
    selectedRef: String,
    defaultBranch: String,
    items: List<RepoBranchItem>,
    activeError: GitHubError?,
    isLoading: Boolean,
    onSelectRef: (String) -> Unit,
    onRetryRefs: () -> Unit,
) {
    val isBranches = selectedTab == 0
    val (tabIcon, emptyTitleRes, emptySubtitleRes) =
        if (isBranches) {
            Triple(LitHubIcons.AccountTree, R.string.repo_no_branches_title, R.string.repo_no_branches_subtitle)
        } else {
            Triple(LitHubIcons.LocalOffer, R.string.repo_no_tags_title, R.string.repo_no_tags_subtitle)
        }
    val retryLabel = stringResource(R.string.repo_action_retry)
    if (items.isEmpty()) {
        when {
            isLoading -> LitHubListSkeleton(itemCount = 4)
            activeError != null ->
                Box(Modifier.padding(horizontal = 16.dp)) {
                    LitHubErrorState(error = activeError, retryLabel = retryLabel, onRetry = onRetryRefs)
                }
            else ->
                Box(Modifier.padding(horizontal = 16.dp)) {
                    LitHubEmptyState(stringResource(emptyTitleRes), stringResource(emptySubtitleRes), icon = tabIcon)
                }
        }
    } else {
        activeError?.let { LitHubInlineStatusPill(it.asString(), onRetry = onRetryRefs, retryLabel = retryLabel) }
        val colors = MaterialTheme.colorScheme
        val defaultBadge = stringResource(R.string.repo_branch_default_badge)
        val selectedCd = stringResource(DesignSystemR.string.designsystem_triage_selected_cd)
        val iconSize = Modifier.size(16.dp)
        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
            itemsIndexed(
                items,
                key = { _, item -> "compare_ref_${selectedTab}_${item.name}" },
                contentType = { _, _ -> "compare_ref_row" },
            ) { _, item ->
                val isSelected = item.name == selectedRef
                val (iconTint, textColor) =
                    if (isSelected) colors.primary to colors.primary else colors.onSurfaceVariant to colors.onSurface
                val mod = Modifier.fillMaxWidth().clickable { onSelectRef(item.name) }.padding(16.dp, 12.dp)
                Row(mod, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                    Icon(tabIcon, null, iconSize, iconTint)
                    Text(
                        item.name,
                        Modifier.weight(1f),
                        textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = LitHubMonoMetaTextStyle,
                    )
                    if (isBranches && item.name == defaultBranch) {
                        Text(defaultBadge, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    }
                    if (isSelected) Icon(LitHubIcons.Check, selectedCd, iconSize, colors.primary)
                }
            }
        }
    }
}
