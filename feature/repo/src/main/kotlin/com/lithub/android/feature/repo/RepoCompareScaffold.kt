package com.lithub.android.feature.repo

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import com.lithub.android.core.designsystem.component.ClipboardFeedbackHost
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.ZenScrollChromeState
import com.lithub.android.core.designsystem.component.defaultLitHubTopAppBarWindowInsets
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics

@Composable
internal fun SyncCompareZenChrome(
    state: RepoCompareSheetState,
    commitsListState: LazyListState,
    filesListState: LazyListState,
    isImmersiveReadingActive: Boolean,
    scrollChromeState: ZenScrollChromeState,
) {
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
    LaunchedEffect(isImmersiveReadingActive, state.selectedTab, state.baseRef, state.headRef) {
        scrollChromeState.show()
    }
}

@Composable
internal fun RepoCompareScaffold(
    owner: String,
    repoName: String,
    defaultBranch: String,
    state: RepoCompareSheetState,
    wrapLines: Boolean,
    hideTopChrome: Boolean,
    scrollChromeState: ZenScrollChromeState,
    commitsListState: LazyListState,
    filesListState: LazyListState,
    onToggleWrapLines: () -> Unit,
    onOpenBasePicker: () -> Unit,
    onOpenHeadPicker: () -> Unit,
    onSwapRefs: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onSelectCommit: (String) -> Unit,
    onCreatePullRequest: (base: String, head: String) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onOpenInBrowser: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptics = rememberLitHubHaptics()
    val feedbackHost =
        remember(scope, snackbarHostState, haptics) { ClipboardFeedbackHost(scope, snackbarHostState, haptics) }

    RepoSubpageScaffold(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.nestedScroll(scrollChromeState.nestedScrollConnection),
        contentModifier =
            if (hideTopChrome) {
                Modifier.windowInsetsPadding(defaultLitHubTopAppBarWindowInsets())
            } else {
                Modifier
            },
        snackbarHost = { LitHubSnackbarHost(hostState = snackbarHostState) },
        topBar = {
            RepoCompareTopBar(
                owner = owner,
                repoName = repoName,
                state = state,
                wrapLines = wrapLines,
                scrollChromeState = scrollChromeState,
                feedbackHost = feedbackHost,
                onDismiss = onDismiss,
                onToggleWrapLines = onToggleWrapLines,
                onOpenInBrowser = onOpenInBrowser,
            )
        },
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
            onOpenBasePicker = onOpenBasePicker,
            onOpenHeadPicker = onOpenHeadPicker,
            onSwapRefs = onSwapRefs,
            onSelectTab = onSelectTab,
            onSelectCommit = onSelectCommit,
            onCreatePullRequest = onCreatePullRequest,
            onRetry = onRetry,
            onOpenInBrowser = onOpenInBrowser,
            onUserClick = onUserClick,
        )
    }
}

@Composable
private fun RepoCompareTopBar(
    owner: String,
    repoName: String,
    state: RepoCompareSheetState,
    wrapLines: Boolean,
    scrollChromeState: ZenScrollChromeState,
    feedbackHost: ClipboardFeedbackHost,
    onDismiss: () -> Unit,
    onToggleWrapLines: () -> Unit,
    onOpenInBrowser: (String) -> Unit,
) {
    ZenAutoHideHeader(state = scrollChromeState) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LitHubTopAppBar(
                title = stringResource(R.string.repo_compare_title),
                subtitle = "$owner/$repoName",
                onBack = onDismiss,
                actions = {
                    RepoCompareTopBarActions(
                        owner = owner,
                        repoName = repoName,
                        state = state,
                        wrapLines = wrapLines,
                        onToggleWrapLines = onToggleWrapLines,
                        clipboardFeedbackHost = feedbackHost,
                        onOpenInBrowser = onOpenInBrowser,
                    )
                },
            )
            LitHubHairlineDivider()
        }
    }
}
