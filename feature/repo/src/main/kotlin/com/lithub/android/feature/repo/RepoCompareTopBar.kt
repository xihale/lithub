package com.lithub.android.feature.repo

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.lithub.android.core.designsystem.component.ClipboardFeedbackHost
import com.lithub.android.core.designsystem.component.LitHubDetailExternalActions
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubLineWrapToggleButton
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.ZenScrollChromeState
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.model.GitHubUrlBuilder

@Composable
internal fun rememberRepoCompareScrollChrome(
    state: RepoCompareSheetState,
    commitsListState: LazyListState,
    filesListState: LazyListState,
): ZenScrollChromeState {
    val zenMode = LitHubTheme.zenMode
    val scrollChromeState = rememberZenScrollChromeState(enabled = zenMode.isImmersiveReadingActive)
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
    LaunchedEffect(zenMode.isImmersiveReadingActive, state.selectedTab, state.baseRef, state.headRef) {
        scrollChromeState.show()
    }
    return scrollChromeState
}

@Composable
internal fun RepoCompareTopBar(
    owner: String,
    repoName: String,
    state: RepoCompareSheetState,
    scrollChromeState: ZenScrollChromeState,
    snackbarHostState: SnackbarHostState,
    wrapLines: Boolean,
    onToggleWrapLines: () -> Unit,
    onOpenInBrowser: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptics = rememberLitHubHaptics()
    val feedbackHost =
        remember(scope, snackbarHostState, haptics) { ClipboardFeedbackHost(scope, snackbarHostState, haptics) }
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
                            feedbackHost = feedbackHost,
                            onOpenInBrowser = onOpenInBrowser,
                        )
                    }
                },
            )
            LitHubHairlineDivider()
        }
    }
}
