package com.lithub.android.feature.repo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.ClipboardFeedbackHost
import com.lithub.android.core.designsystem.component.LitHubDetailExternalActions
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubFilterChip
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubLoadableSectionState
import com.lithub.android.core.designsystem.component.LitHubPaginationEffect
import com.lithub.android.core.designsystem.component.LitHubPaginationState
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.litHubPaginationFooter
import com.lithub.android.core.designsystem.component.resolveLoadableSectionState
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.scrollToItemRespectingMotion
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.SecurityAlertItem

@Composable
internal fun RepoSecurityTopBar(
    owner: String,
    repo: String,
    targetAlertWebUrl: String,
    clipboardFeedbackHost: ClipboardFeedbackHost,
    onDismiss: () -> Unit,
    onOpenExternalUrl: (String) -> Unit,
) {
    LitHubTopAppBar(
        navigationIcon = {
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = LitHubIcons.ArrowBack,
                    contentDescription = stringResource(R.string.repo_back_cd),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = stringResource(R.string.repo_security_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.repo_security_subtitle, owner, repo),
                    style = LitHubMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        actions = {
            LitHubDetailExternalActions(
                url = targetAlertWebUrl,
                copyLabel = "Dependabot alerts URL",
                shareSubject = "$owner/$repo Dependabot alerts",
                feedbackHost = clipboardFeedbackHost,
                onOpenInBrowser = onOpenExternalUrl,
            )
        },
    )
}

@Composable
internal fun SecuritySeverityFilterRow(
    totalCount: Int,
    selectedSeverity: String?,
    severityCounts: Map<String, Int>,
    onSelectSeverity: (String?) -> Unit,
    severityLabel: @Composable (String) -> String,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LitHubFilterChip(
            selected = selectedSeverity == null,
            onClick = { onSelectSeverity(null) },
            label = {
                Text(
                    text = stringResource(R.string.repo_security_filter_all, totalCount),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
        listOf("critical", "high", "medium", "low").forEach { key ->
            val count = severityCounts[key] ?: 0
            if (count > 0) {
                LitHubFilterChip(
                    selected = selectedSeverity == key,
                    onClick = { onSelectSeverity(key) },
                    label = {
                        Text(
                            text = stringResource(R.string.repo_security_filter_severity, severityLabel(key), count),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        }
    }
}

@Composable
internal fun RepoSecuritySheetBody(
    uiState: RepoSecurityUiState,
    focusedAlertNumber: Int?,
    dependabotWebUrl: String,
    targetAlertWebUrl: String,
    onSelectSeverity: (String?) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    severityLabel: @Composable (String) -> String,
    permissionState: @Composable (String, () -> Unit, () -> Unit) -> Unit,
    alertRow: @Composable (SecurityAlertItem) -> Unit,
) {
    val filteredAlerts =
        remember(uiState.alerts, uiState.selectedSeverity) {
            val filter = uiState.selectedSeverity ?: return@remember uiState.alerts
            uiState.alerts.filter { normalizeSeverityKey(it.severity) == filter }
        }
    val severityCounts =
        remember(uiState.alerts) {
            uiState.alerts.groupingBy { normalizeSeverityKey(it.severity) }.eachCount()
        }
    Column(modifier = Modifier.fillMaxSize()) {
        if (uiState.alerts.isNotEmpty()) {
            SecuritySeverityFilterRow(
                totalCount = uiState.alerts.size,
                selectedSeverity = uiState.selectedSeverity,
                severityCounts = severityCounts,
                onSelectSeverity = onSelectSeverity,
                severityLabel = severityLabel,
            )
        }
        val securityErrorText = uiState.errorMessage?.asString()
        val securitySectionState =
            resolveLoadableSectionState(
                isLoading = uiState.isLoading,
                isEmpty = uiState.alerts.isEmpty(),
                errorMessage = securityErrorText,
            )
        if (securitySectionState == LitHubLoadableSectionState.CONTENT_WITH_ERROR) {
            LitHubInlineStatusPill(
                message = securityErrorText.orEmpty(),
                onRetry = onRefresh,
                retryLabel = stringResource(R.string.repo_action_retry),
            )
        }
        if (shouldShowMissingTargetAlertBanner(focusedAlertNumber, uiState, targetAlertWebUrl)) {
            MissingTargetAlertBanner(
                alertNumber = requireNotNull(focusedAlertNumber),
                onOpenInGitHub = { onOpenExternalUrl(targetAlertWebUrl) },
            )
        }
        RepoSecuritySectionContent(
            uiState = uiState,
            securitySectionState = securitySectionState,
            filteredAlerts = filteredAlerts,
            focusedAlertNumber = focusedAlertNumber,
            dependabotWebUrl = dependabotWebUrl,
            targetAlertWebUrl = targetAlertWebUrl,
            onSelectSeverity = onSelectSeverity,
            onRefresh = onRefresh,
            onLoadMore = onLoadMore,
            onOpenExternalUrl = onOpenExternalUrl,
            permissionState = permissionState,
            alertRow = alertRow,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun shouldShowMissingTargetAlertBanner(
    focusedAlertNumber: Int?,
    uiState: RepoSecurityUiState,
    targetAlertWebUrl: String,
): Boolean =
    focusedAlertNumber != null &&
        targetAlertWebUrl.isNotBlank() &&
        uiState.hasLoaded &&
        !uiState.isLoading &&
        uiState.errorMessage == null &&
        uiState.alerts.none { it.number == focusedAlertNumber }

@Composable
private fun RepoSecuritySectionContent(
    uiState: RepoSecurityUiState,
    securitySectionState: LitHubLoadableSectionState,
    filteredAlerts: List<SecurityAlertItem>,
    focusedAlertNumber: Int?,
    dependabotWebUrl: String,
    targetAlertWebUrl: String,
    onSelectSeverity: (String?) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    permissionState: @Composable (String, () -> Unit, () -> Unit) -> Unit,
    alertRow: @Composable (SecurityAlertItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        securitySectionState == LitHubLoadableSectionState.LOADING -> {
            LitHubListSkeleton(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
        uiState.isPermissionOrDisabledError && uiState.alerts.isEmpty() -> {
            permissionState(
                (uiState.errorMessage ?: GitHubError.Forbidden).asString(),
                { onOpenExternalUrl(targetAlertWebUrl) },
                onRefresh,
            )
        }
        securitySectionState == LitHubLoadableSectionState.ERROR_EMPTY -> {
            LitHubErrorState(
                title = stringResource(R.string.repo_security_load_failed),
                error = uiState.errorMessage ?: GitHubError.Unknown,
                onRetry = onRefresh,
            )
        }
        securitySectionState == LitHubLoadableSectionState.EMPTY -> {
            LitHubEmptyState(
                title = stringResource(R.string.repo_security_empty_title),
                subtitle = stringResource(R.string.repo_security_empty_subtitle),
                icon = LitHubIcons.CheckCircleOutline,
                actionLabel = stringResource(R.string.repo_view_on_github),
                onAction = { onOpenExternalUrl(dependabotWebUrl) },
            )
        }
        filteredAlerts.isEmpty() -> {
            LitHubEmptyState(
                title = stringResource(R.string.repo_security_no_matching_title),
                subtitle = stringResource(R.string.repo_security_no_matching_subtitle),
                icon = LitHubIcons.CheckCircleOutline,
                actionLabel = stringResource(R.string.repo_security_show_all_alerts),
                onAction = { onSelectSeverity(null) },
            )
        }
        else -> {
            SecurityAlertsList(
                owner = uiState.owner,
                repo = uiState.repo,
                filteredAlerts = filteredAlerts,
                focusedAlertNumber = focusedAlertNumber,
                paginationState = uiState.toPaginationState(),
                onLoadMore = onLoadMore,
                alertRow = alertRow,
                modifier = modifier,
            )
        }
    }
}

private fun RepoSecurityUiState.toPaginationState(): LitHubPaginationState =
    LitHubPaginationState(
        hasMore = hasMore,
        isLoading = isLoading || isRefreshing,
        isLoadingMore = isLoadingMore,
        loadMoreError = loadMoreError,
        hasLoadedAdditionalPage = hasLoadedAdditionalPage,
    )

@Composable
internal fun MissingTargetAlertBanner(
    alertNumber: Int,
    onOpenInGitHub: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = LitHubControlShape,
        color = extended.surfaceInset,
        border = BorderStroke(0.5.dp, extended.cardBorder),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.repo_security_alert_not_on_page, alertNumber.toString()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onOpenInGitHub,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.repo_open_in_github),
                    style = MaterialTheme.typography.labelMedium,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = LitHubIcons.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
internal fun SecurityAlertsList(
    owner: String,
    repo: String,
    filteredAlerts: List<SecurityAlertItem>,
    focusedAlertNumber: Int?,
    paginationState: LitHubPaginationState,
    onLoadMore: () -> Unit,
    alertRow: @Composable (SecurityAlertItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val currentReducedMotion by rememberUpdatedState(LitHubTheme.reducedMotion)
    var scrolledAlertNumber by remember(owner, repo, focusedAlertNumber) {
        mutableStateOf<Int?>(null)
    }
    LaunchedEffect(focusedAlertNumber, filteredAlerts) {
        val targetNumber = focusedAlertNumber ?: return@LaunchedEffect
        if (scrolledAlertNumber == targetNumber) return@LaunchedEffect
        val targetIndex = filteredAlerts.indexOfFirst { it.number == targetNumber }
        if (targetIndex >= 0) {
            scrolledAlertNumber = targetNumber
            listState.scrollToItemRespectingMotion(targetIndex, currentReducedMotion)
        }
    }
    LitHubPaginationEffect(
        listState = listState,
        itemCount = filteredAlerts.size,
        state = paginationState,
        onLoadMore = onLoadMore,
    )
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
    ) {
        items(
            items = filteredAlerts,
            key = { "${it.number}-${it.packageName}" },
            contentType = { "security_alert" },
        ) { alert ->
            val highlightModifier =
                if (focusedAlertNumber == alert.number) {
                    Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f))
                } else {
                    Modifier
                }
            Box(modifier = Modifier.fillMaxWidth().then(highlightModifier)) {
                alertRow(alert)
            }
            LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
        }
        litHubPaginationFooter(
            state = paginationState,
            onRetry = onLoadMore,
            key = "security_alerts_load_more",
            contentType = "load_more",
        )
    }
}
