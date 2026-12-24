package com.lithub.android.feature.repo

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.lithub.android.core.designsystem.component.LitHubBackHandler
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubPullToRefreshBox
import com.lithub.android.core.designsystem.component.LitHubTopAppBar

/**
 * Shared shell for full-screen repository subpages in `:feature:repo`.
 *
 * Standardizes the top app bar scaffold chrome, pull-to-refresh body wrapper,
 * and optional transient Back interception (e.g., collapsing expanded filter bars,
 * closing sub-views, or exiting immersive reading mode before subpage dismissal).
 */
@Composable
internal fun RepoSubpageScaffold(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    topBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
    pullToRefreshEnabled: Boolean = true,
    transientBackEnabled: Boolean = false,
    onTransientBack: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable BoxScope.(PaddingValues) -> Unit,
) {
    LitHubBackHandler(
        enabled = transientBackEnabled,
        onBack = onTransientBack,
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = topBar,
        bottomBar = bottomBar,
        snackbarHost = snackbarHost,
    ) { innerPadding ->
        val bodyModifier =
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .then(contentModifier)
        if (pullToRefreshEnabled) {
            LitHubPullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = bodyModifier,
            ) {
                content(innerPadding)
            }
        } else {
            Box(modifier = bodyModifier) {
                content(innerPadding)
            }
        }
    }
}

/**
 * Convenience [RepoSubpageScaffold] overload using a standard [LitHubTopAppBar].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RepoSubpageScaffold(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    showTopBarDivider: Boolean = false,
    pullToRefreshEnabled: Boolean = true,
    transientBackEnabled: Boolean = false,
    onTransientBack: () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable BoxScope.(PaddingValues) -> Unit,
) {
    RepoSubpageScaffold(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        contentModifier = contentModifier,
        pullToRefreshEnabled = pullToRefreshEnabled,
        transientBackEnabled = transientBackEnabled,
        onTransientBack = onTransientBack,
        bottomBar = bottomBar,
        snackbarHost = snackbarHost,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                LitHubTopAppBar(
                    title = title,
                    subtitle = subtitle,
                    onBack = onBack,
                    actions = actions,
                )
                if (showTopBarDivider) {
                    LitHubHairlineDivider()
                }
            }
        },
        content = content,
    )
}
