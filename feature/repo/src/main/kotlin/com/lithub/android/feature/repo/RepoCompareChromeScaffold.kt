package com.lithub.android.feature.repo

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState

@Composable
internal fun RepoCompareChromeScaffold(
    owner: String,
    repoName: String,
    state: RepoCompareSheetState,
    wrapLines: Boolean,
    zenEnabled: Boolean,
    commitsListState: LazyListState,
    filesListState: LazyListState,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
    onToggleWrapLines: () -> Unit,
    onOpenInBrowser: (String) -> Unit,
    content: @Composable () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptics = rememberLitHubHaptics()
    val feedbackHost =
        remember(scope, snackbarHostState, haptics) { ClipboardFeedbackHost(scope, snackbarHostState, haptics) }
    val scrollChromeState =
        rememberRepoCompareScrollChromeState(
            zenEnabled = zenEnabled,
            state = state,
            commitsListState = commitsListState,
            filesListState = filesListState,
        )
    val hideTopChrome = zenEnabled && !scrollChromeState.isChromeVisible
    RepoSubpageScaffold(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.nestedScroll(scrollChromeState.nestedScrollConnection),
        contentModifier =
            if (hideTopChrome) Modifier.windowInsetsPadding(defaultLitHubTopAppBarWindowInsets()) else Modifier,
        snackbarHost = { LitHubSnackbarHost(hostState = snackbarHostState) },
        topBar = {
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
        },
    ) {
        content()
    }
}

@Composable
private fun rememberRepoCompareScrollChromeState(
    zenEnabled: Boolean,
    state: RepoCompareSheetState,
    commitsListState: LazyListState,
    filesListState: LazyListState,
): ZenScrollChromeState {
    val scrollChromeState = rememberZenScrollChromeState(enabled = zenEnabled)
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
    LaunchedEffect(zenEnabled, state.selectedTab, state.baseRef, state.headRef) {
        scrollChromeState.show()
    }
    return scrollChromeState
}
