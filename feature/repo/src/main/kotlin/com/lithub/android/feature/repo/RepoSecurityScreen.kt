package com.lithub.android.feature.repo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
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
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubStatusPill
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.litHubPaginationFooter
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.resolveLoadableSectionState
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.SecurityAlertItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@Immutable
data class RepoSecurityUiState(
    val owner: String = "",
    val repo: String = "",
    val alerts: ImmutableList<SecurityAlertItem> = persistentListOf(),
    val selectedSeverity: String? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val hasLoaded: Boolean = false,
    val errorMessage: GitHubError? = null,
    val isPermissionOrDisabledError: Boolean = false,
    val nextCursor: String? = null,
    val hasMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMoreError: GitHubError? = null,
    val hasLoadedAdditionalPage: Boolean = false,
)

@HiltViewModel
class RepoSecurityViewModel : ViewModel {
    private val repository: LitHubRepository

    @Inject
    constructor(repository: LitHubRepository) : super() {
        this.repository = repository
    }

    internal constructor(
        repository: LitHubRepository,
        viewModelScope: CoroutineScope,
    ) : super(viewModelScope) {
        this.repository = repository
    }

    private val _uiState = MutableStateFlow(RepoSecurityUiState())
    val uiState: StateFlow<RepoSecurityUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var loadMoreJob: Job? = null

    fun bind(
        owner: String,
        repo: String,
    ) {
        val current = _uiState.value
        if (current.owner == owner && current.repo == repo && (current.isLoading || current.hasLoaded)) {
            return
        }
        loadJob?.cancel()
        loadMoreJob?.cancel()
        _uiState.value =
            RepoSecurityUiState(
                owner = owner,
                repo = repo,
                isLoading = true,
            )
        loadAlerts(owner, repo)
    }

    fun refresh() {
        val state = _uiState.value
        if (state.owner.isBlank() || state.repo.isBlank()) return
        loadAlerts(state.owner, state.repo, isRefresh = state.hasLoaded)
    }

    fun selectSeverity(severity: String?) {
        _uiState.update { it.copy(selectedSeverity = severity) }
    }

    fun loadMore() {
        val state = _uiState.value
        val cursor = state.nextCursor?.takeIf { it.isNotBlank() } ?: return
        if (!canLoadMoreAlerts(state)) return
        val owner = state.owner
        val repo = state.repo
        _uiState.update { it.copy(isLoadingMore = true, loadMoreError = null) }
        loadMoreJob?.cancel()
        loadMoreJob =
            viewModelScope.launch {
                repository.getDependabotAlerts(owner, repo, after = cursor).fold(
                    onSuccess = { page ->
                        val currentState = _uiState.value
                        if (currentState.owner != owner || currentState.repo != repo) return@fold
                        val sorted =
                            withContext(Dispatchers.Default) {
                                mergeAndSortAlerts(currentState.alerts, page.items)
                            }
                        _uiState.update { current ->
                            if (current.owner != owner || current.repo != repo) return@update current
                            current.copy(
                                alerts = sorted,
                                nextCursor = page.endCursor,
                                hasMore = page.hasNextPage,
                                isLoadingMore = false,
                                loadMoreError = null,
                                hasLoadedAdditionalPage = true,
                            )
                        }
                    },
                    onFailure = { error ->
                        _uiState.update { current ->
                            if (current.owner != owner || current.repo != repo) return@update current
                            current.copy(
                                isLoadingMore = false,
                                loadMoreError = GitHubErrorFormatter.classify(error),
                            )
                        }
                    },
                )
            }
    }

    private fun canLoadMoreAlerts(state: RepoSecurityUiState): Boolean {
        val hasTarget = state.owner.isNotBlank() && state.repo.isNotBlank() && state.hasMore
        val isBusy = state.isLoadingMore || state.isLoading || state.isRefreshing
        return hasTarget && !isBusy
    }

    private fun loadAlerts(
        owner: String,
        repo: String,
        isRefresh: Boolean = false,
    ) {
        loadJob?.cancel()
        loadMoreJob?.cancel()
        _uiState.update {
            it.copy(
                isLoading = !isRefresh,
                isRefreshing = isRefresh,
                isLoadingMore = false,
                loadMoreError = null,
                errorMessage = null,
                isPermissionOrDisabledError = if (isRefresh) it.isPermissionOrDisabledError else false,
            )
        }
        loadJob =
            viewModelScope.launch {
                repository.getDependabotAlerts(owner, repo).fold(
                    onSuccess = { page -> applyInitialAlertsPage(owner, repo, page) },
                    onFailure = { error -> applyInitialAlertsError(owner, repo, isRefresh, error) },
                )
            }
    }

    private suspend fun applyInitialAlertsPage(
        owner: String,
        repo: String,
        page: com.lithub.android.core.model.CursorPagedResult<SecurityAlertItem>,
    ) {
        val sorted =
            withContext(Dispatchers.Default) {
                mergeAndSortAlerts(emptyList(), page.items)
            }
        _uiState.update {
            if (it.owner != owner || it.repo != repo) return@update it
            it.copy(
                alerts = sorted,
                nextCursor = page.endCursor,
                hasMore = page.hasNextPage,
                isLoadingMore = false,
                loadMoreError = null,
                hasLoadedAdditionalPage = false,
                isLoading = false,
                isRefreshing = false,
                hasLoaded = true,
                errorMessage = null,
                isPermissionOrDisabledError = false,
            )
        }
    }

    private fun applyInitialAlertsError(
        owner: String,
        repo: String,
        isRefresh: Boolean,
        error: Throwable,
    ) {
        val isPermissionOrDisabled = isDependabotPermissionOrDisabledError(error)
        _uiState.update {
            if (it.owner != owner || it.repo != repo) return@update it
            val preserveExisting = isRefresh && it.alerts.isNotEmpty()
            it.copy(
                isLoading = false,
                isRefreshing = false,
                isLoadingMore = false,
                hasLoaded = true,
                isPermissionOrDisabledError =
                    if (preserveExisting) false else isPermissionOrDisabled,
                errorMessage =
                    if (isPermissionOrDisabled) {
                        GitHubError.Forbidden
                    } else {
                        GitHubErrorFormatter.classify(error)
                    },
            )
        }
    }
}

private fun mergeAndSortAlerts(
    existing: List<SecurityAlertItem>,
    incoming: List<SecurityAlertItem>,
): ImmutableList<SecurityAlertItem> {
    val byNumber = LinkedHashMap<Int, SecurityAlertItem>(existing.size + incoming.size)
    existing.forEach { byNumber[it.number] = it }
    incoming.forEach { alert -> byNumber.putIfAbsent(alert.number, alert) }
    return byNumber.values
        .sortedWith(
            compareBy<SecurityAlertItem> { severityRank(it.severity) }
                .thenByDescending { it.number },
        ).toImmutableList()
}

private fun severityRank(severity: String): Int =
    when (severity.trim().lowercase()) {
        "critical" -> 0
        "high" -> 1
        "medium", "moderate" -> 2
        "low" -> 3
        else -> 4
    }

private fun isDependabotPermissionOrDisabledError(error: Throwable): Boolean {
    val raw =
        buildString {
            append(error.message.orEmpty())
            append(' ')
            append(error.cause?.message.orEmpty())
        }.lowercase()
    return raw.contains("403") ||
        raw.contains("404") ||
        raw.contains("forbidden") ||
        raw.contains("dependabot") ||
        raw.contains("disabled") ||
        raw.contains("not enabled") ||
        raw.contains("resource not accessible") ||
        raw.contains("permission") ||
        raw.contains("must have admin") ||
        raw.contains("security_events")
}

@Composable
fun RepoSecuritySheet(
    owner: String,
    repo: String,
    onDismiss: () -> Unit,
) {
    val viewModel: RepoSecurityViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val externalUrlOpener = LocalExternalUrlOpener.current
    val openExternalUrl: (String) -> Unit =
        remember(externalUrlOpener, uriHandler) {
            { url ->
                if (externalUrlOpener != null) {
                    externalUrlOpener(url)
                } else {
                    runCatching { uriHandler.openUri(url) }.getOrElse {}
                }
            }
        }
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    val dependabotWebUrl =
        if (owner.isNotBlank() && repo.isNotBlank()) {
            "${GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)}/$owner/$repo/security/dependabot"
        } else {
            ""
        }

    LaunchedEffect(owner, repo) {
        viewModel.bind(owner, repo)
    }

    val filteredAlerts =
        remember(uiState.alerts, uiState.selectedSeverity) {
            val filter = uiState.selectedSeverity ?: return@remember uiState.alerts
            uiState.alerts.filter { normalizeSeverityKey(it.severity) == filter }
        }

    val severityCounts =
        remember(uiState.alerts) {
            uiState.alerts.groupingBy { normalizeSeverityKey(it.severity) }.eachCount()
        }
    val haptics = rememberLitHubHaptics()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val clipboardFeedbackHost =
        remember(coroutineScope, snackbarHostState, haptics) {
            ClipboardFeedbackHost(
                coroutineScope = coroutineScope,
                snackbarHostState = snackbarHostState,
                haptics = haptics,
            )
        }

    RepoSubpageScaffold(
        isRefreshing = uiState.isRefreshing,
        onRefresh = viewModel::refresh,
        snackbarHost = {
            LitHubSnackbarHost(hostState = snackbarHostState)
        },
        contentModifier =
            Modifier
                .navigationBarsPadding()
                .imePadding(),
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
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
                                style =
                                    MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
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
                            url = dependabotWebUrl,
                            copyLabel = "Dependabot alerts URL",
                            shareSubject = "$owner/$repo Dependabot alerts",
                            feedbackHost = clipboardFeedbackHost,
                            onOpenInBrowser = openExternalUrl,
                        )
                    },
                )
            }
        },
    ) { _ ->
        Column(modifier = Modifier.fillMaxSize()) {
            if (uiState.alerts.isNotEmpty()) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SecuritySeverityFilterChip(
                        label = stringResource(R.string.repo_security_filter_all, uiState.alerts.size),
                        selected = uiState.selectedSeverity == null,
                        onClick = {
                            haptics.segmentTick()
                            viewModel.selectSeverity(null)
                        },
                    )
                    listOf("critical", "high", "medium", "low").forEach { key ->
                        val count = severityCounts[key] ?: 0
                        if (count > 0) {
                            SecuritySeverityFilterChip(
                                label =
                                    stringResource(
                                        R.string.repo_security_filter_severity,
                                        localizedSeverityLabel(key),
                                        count,
                                    ),
                                selected = uiState.selectedSeverity == key,
                                onClick = {
                                    haptics.segmentTick()
                                    viewModel.selectSeverity(key)
                                },
                            )
                        }
                    }
                }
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
                    onRetry = viewModel::refresh,
                    retryLabel = stringResource(R.string.repo_action_retry),
                )
            }

            when {
                securitySectionState == LitHubLoadableSectionState.LOADING -> {
                    LitHubListSkeleton(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                    )
                }

                uiState.isPermissionOrDisabledError && uiState.alerts.isEmpty() -> {
                    DependabotPermissionState(
                        message = (uiState.errorMessage ?: GitHubError.Forbidden).asString(),
                        onOpenGitHub = { openExternalUrl(dependabotWebUrl) },
                        onRetry = viewModel::refresh,
                    )
                }

                securitySectionState == LitHubLoadableSectionState.ERROR_EMPTY -> {
                    LitHubErrorState(
                        title = stringResource(R.string.repo_security_load_failed),
                        error = uiState.errorMessage ?: GitHubError.Unknown,
                        onRetry = viewModel::refresh,
                    )
                }

                securitySectionState == LitHubLoadableSectionState.EMPTY -> {
                    LitHubEmptyState(
                        title = stringResource(R.string.repo_security_empty_title),
                        subtitle = stringResource(R.string.repo_security_empty_subtitle),
                        icon = LitHubIcons.CheckCircleOutline,
                        actionLabel = stringResource(R.string.repo_view_on_github),
                        onAction = { openExternalUrl(dependabotWebUrl) },
                    )
                }

                filteredAlerts.isEmpty() -> {
                    LitHubEmptyState(
                        title = stringResource(R.string.repo_security_no_matching_title),
                        subtitle = stringResource(R.string.repo_security_no_matching_subtitle),
                        icon = LitHubIcons.CheckCircleOutline,
                        actionLabel = stringResource(R.string.repo_security_show_all_alerts),
                        onAction = { viewModel.selectSeverity(null) },
                    )
                }

                else -> {
                    val listState = rememberLazyListState()
                    val paginationState =
                        LitHubPaginationState(
                            hasMore = uiState.hasMore,
                            isLoading = uiState.isLoading || uiState.isRefreshing,
                            isLoadingMore = uiState.isLoadingMore,
                            loadMoreError = uiState.loadMoreError,
                            hasLoadedAdditionalPage = uiState.hasLoadedAdditionalPage,
                        )
                    LitHubPaginationEffect(
                        listState = listState,
                        itemCount = filteredAlerts.size,
                        state = paginationState,
                        onLoadMore = viewModel::loadMore,
                    )
                    LazyColumn(
                        state = listState,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
                    ) {
                        items(
                            items = filteredAlerts,
                            key = { "${it.number}-${it.packageName}" },
                            contentType = { "security_alert" },
                        ) { alert ->
                            SecurityAlertRow(
                                alert = alert,
                                fallbackUrl = "$dependabotWebUrl/${alert.number}",
                                onOpenInGitHub = openExternalUrl,
                            )
                            LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                        }
                        litHubPaginationFooter(
                            state = paginationState,
                            onRetry = viewModel::loadMore,
                            key = "security_alerts_load_more",
                            contentType = "load_more",
                        )
                    }
                }
            }
        }
    }
}

private fun normalizeSeverityKey(severity: String): String =
    when (severity.trim().lowercase()) {
        "critical" -> "critical"
        "high" -> "high"
        "medium", "moderate" -> "medium"
        "low" -> "low"
        else -> severity.trim().lowercase()
    }

@Composable
private fun SecuritySeverityFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    LitHubFilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}

@Composable
private fun DependabotPermissionState(
    message: String,
    onOpenGitHub: () -> Unit,
    onRetry: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = LitHubIcons.Key,
            contentDescription = null,
            tint = extended.amber,
            modifier = Modifier.size(30.dp),
        )
        Text(
            text = stringResource(R.string.repo_security_unavailable_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                onClick = onOpenGitHub,
                shape = LitHubControlShape,
            ) {
                Icon(
                    imageVector = LitHubIcons.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.repo_open_in_github),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            OutlinedButton(
                onClick = onRetry,
                shape = LitHubControlShape,
                border = BorderStroke(0.5.dp, extended.cardBorder),
                colors =
                    ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
            ) {
                Text(
                    text = stringResource(R.string.repo_action_try_again),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun SecurityAlertRow(
    alert: SecurityAlertItem,
    fallbackUrl: String,
    onOpenInGitHub: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val targetUrl = alert.htmlUrl.ifBlank { fallbackUrl }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                SeverityPill(severity = alert.severity)
                if (alert.packageName.isNotBlank()) {
                    Text(
                        text = alert.packageName,
                        style = LitHubMonoMetaTextStyle.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (alert.state.isNotBlank() && !alert.state.equals("open", ignoreCase = true)) {
                    LitHubStatusPill(
                        label = alert.state.replaceFirstChar { it.uppercase() },
                        tone = LitHubStatusTone.NEUTRAL,
                    )
                }
                Text(
                    text = "#${alert.number}",
                    style = LitHubMetaTextStyle,
                    color = extended.textTertiary,
                )
            }
        }

        if (alert.summary.isNotBlank()) {
            Text(
                text = alert.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        if (!alert.vulnerableRange.isNullOrBlank() || !alert.patchedVersion.isNullOrBlank()) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(LitHubControlShape)
                        .background(extended.surfaceInset)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (!alert.vulnerableRange.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.repo_security_vulnerable_label),
                            style = LitHubMetaTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = alert.vulnerableRange.orEmpty(),
                            style = LitHubMonoMetaTextStyle,
                            color = extended.coral,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (!alert.patchedVersion.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.repo_security_patched_in_label),
                            style = LitHubMetaTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = alert.patchedVersion.orEmpty(),
                            style = LitHubMonoMetaTextStyle,
                            color = extended.emerald,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = { onOpenInGitHub(targetUrl) },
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
private fun localizedSeverityLabel(normalizedKey: String): String =
    when (normalizedKey) {
        "critical" -> stringResource(R.string.repo_security_severity_critical)
        "high" -> stringResource(R.string.repo_security_severity_high)
        "medium" -> stringResource(R.string.repo_security_severity_medium)
        "low" -> stringResource(R.string.repo_security_severity_low)
        else ->
            normalizedKey
                .replaceFirstChar { it.uppercase() }
                .ifBlank { stringResource(R.string.repo_security_severity_unknown) }
    }

@Composable
private fun SeverityPill(
    severity: String,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val normalized = normalizeSeverityKey(severity)
    val label = localizedSeverityLabel(normalized)
    val (containerColor, contentColor) =
        when (normalized) {
            "critical" -> extended.coral to MaterialTheme.colorScheme.onError
            "high" -> extended.coral.copy(alpha = 0.14f) to extended.coral
            "medium" -> extended.amber.copy(alpha = 0.16f) to extended.amber
            "low" -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) to MaterialTheme.colorScheme.primary
            else -> extended.surfaceInset to MaterialTheme.colorScheme.onSurfaceVariant
        }

    Row(
        modifier =
            modifier
                .clip(LitHubControlShape)
                .background(containerColor)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor,
            maxLines = 1,
        )
    }
}
