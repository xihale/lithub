package com.lithub.android.feature.repo

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.ClipboardFeedbackHost
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubDestructiveConfirmDialog
import com.lithub.android.core.designsystem.component.LitHubDetailExternalActions
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubFilterChip
import com.lithub.android.core.designsystem.component.LitHubFreePanCodeSurface
import com.lithub.android.core.designsystem.component.LitHubFullScreenSheetScaffold
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubIconButton
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubLineWrapToggleButton
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubLoadableSectionState
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubPaginationEffect
import com.lithub.android.core.designsystem.component.LitHubPaginationState
import com.lithub.android.core.designsystem.component.LitHubSearchField
import com.lithub.android.core.designsystem.component.LitHubSegmentedControl
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.defaultLitHubTopAppBarWindowInsets
import com.lithub.android.core.designsystem.component.litHubPaginationFooter
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.component.resolveLoadableSectionState
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.GitHubEndpointProvider
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.WorkflowArtifact
import com.lithub.android.core.model.WorkflowDispatchInputError
import com.lithub.android.core.model.WorkflowDispatchParser
import com.lithub.android.core.model.WorkflowJobItem
import com.lithub.android.core.model.WorkflowRunItem
import com.lithub.android.core.model.WorkflowStepItem
import com.lithub.android.core.model.WorkflowSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import java.util.Locale
import com.lithub.android.core.designsystem.R as DesignSystemR

// --- 6. Actions / Workflow Runs Sheet ---

private val WORKFLOW_STATUS_FILTER_OPTIONS =
    listOf(
        "failure" to R.string.repo_actions_status_failure,
        "success" to R.string.repo_actions_status_success,
        "in_progress" to R.string.repo_actions_status_in_progress,
        "queued" to R.string.repo_actions_status_queued,
        "cancelled" to R.string.repo_actions_status_cancelled,
        "completed" to R.string.repo_actions_status_completed,
        "skipped" to R.string.repo_actions_status_skipped,
        "timed_out" to R.string.repo_actions_status_timed_out,
        "action_required" to R.string.repo_actions_status_action_required,
        "neutral" to R.string.repo_actions_status_neutral,
        "waiting" to R.string.repo_actions_status_waiting,
    )

private val WORKFLOW_EVENT_FILTER_OPTIONS =
    listOf(
        "push" to R.string.repo_actions_event_push,
        "pull_request" to R.string.repo_actions_event_pull_request,
        "workflow_dispatch" to R.string.repo_actions_event_manual_dispatch,
        "schedule" to R.string.repo_actions_event_schedule,
        "release" to R.string.repo_actions_event_release,
        "workflow_run" to R.string.repo_actions_event_workflow_run,
        "merge_group" to R.string.repo_actions_event_merge_group,
        "repository_dispatch" to R.string.repo_actions_event_repository_dispatch,
    )

@Composable
internal fun RepoActionsScreen(
    repoFullName: String,
    defaultBranch: String,
    activeBranch: String,
    canManageActions: Boolean,
    state: RepoActionsSheetState,
    onRetry: () -> Unit,
    onRefresh: (selectedTab: Int) -> Unit,
    onLoadMore: () -> Unit = {},
    onWorkflowFilterChange: (Long?) -> Unit = {},
    onBranchFilterChange: (String?) -> Unit = {},
    onStatusFilterChange: (String?) -> Unit = {},
    onEventFilterChange: (String?) -> Unit = {},
    onActorFilterChange: (String?) -> Unit = {},
    onClearFilters: () -> Unit = {},
    onOpenRun: (WorkflowRunItem) -> Unit,
    onOpenJobLogs: (WorkflowJobItem) -> Unit,
    onRetryJobs: () -> Unit,
    onRetryJobLogs: () -> Unit,
    onCopyLogs: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onCancelRun: (WorkflowRunItem) -> Unit,
    onRerunAll: (WorkflowRunItem) -> Unit,
    onRerunFailedJobs: (WorkflowRunItem) -> Unit,
    onOpenDispatchSheet: () -> Unit,
    onDismissDispatchSheet: () -> Unit,
    onRetryWorkflows: () -> Unit,
    onLoadWorkflowInputs: (workflowPath: String, ref: String) -> Unit = { _, _ -> },
    onDispatchWorkflow: (workflowId: Long, ref: String, inputs: Map<String, String>) -> Unit,
    onViewWorkflowYaml: (String) -> Unit = {},
    onDownloadArtifact: (WorkflowArtifact) -> Unit = {},
    directRunId: Long? = null,
    snackbarHostState: SnackbarHostState? = null,
    onNavigateUp: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val effectiveSnackbarHostState = snackbarHostState ?: remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val haptics = rememberLitHubHaptics()
    val clipboardFeedbackHost =
        remember(coroutineScope, effectiveSnackbarHostState, haptics) {
            ClipboardFeedbackHost(
                coroutineScope = coroutineScope,
                snackbarHostState = effectiveSnackbarHostState,
                haptics = haptics,
            )
        }
    var wrapLogs by rememberSaveable { mutableStateOf(false) }
    var selectedActionsTab by rememberSaveable { mutableStateOf(0) } // 0 = Runs, 1 = Workflows
    var runPendingCancel by remember { mutableStateOf<WorkflowRunItem?>(null) }

    val selectedRun = state.selectedRun
    val selectedJob = state.selectedJob
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    val externalUrlOpener = LocalExternalUrlOpener.current
    val actionsWebUrl =
        remember(repoFullName, webBaseUrl) {
            GitHubUrlBuilder.actionsUrlOrNull(repoFullName, webBaseUrl).orEmpty()
        }
    val openActionsExternalUrl: (String) -> Unit = { url ->
        externalUrlOpener?.invoke(url) ?: onOpenUrl(url)
    }
    val activeRunId = selectedRun?.id?.toLongOrNull() ?: directRunId
    val runFallbackUrl =
        resolveWorkflowRunExternalUrl(
            repoFullName = repoFullName,
            runId = activeRunId,
            htmlUrl = selectedRun?.htmlUrl,
            attemptNumber = state.selectedAttemptNumber,
            webBaseUrl = webBaseUrl,
        )
    val jobBrowserUrl =
        if (selectedJob != null) {
            selectedJob.htmlUrl.trim().ifEmpty {
                resolveWorkflowRunExternalUrl(
                    repoFullName = repoFullName,
                    runId = activeRunId,
                    htmlUrl = null,
                    attemptNumber = state.selectedAttemptNumber,
                    jobId = selectedJob.id,
                    webBaseUrl = webBaseUrl,
                ).ifBlank { runFallbackUrl }
            }
        } else {
            ""
        }

    val zenMode = LitHubTheme.zenMode
    val scrollChromeState = rememberZenScrollChromeState(enabled = zenMode.isImmersiveReadingActive)
    val jobLogsListState = rememberLazyListState()
    val runDetailListState = rememberLazyListState()
    val runsListState = rememberLazyListState()
    val workflowsListState = rememberLazyListState()
    val activeListState =
        when {
            selectedJob != null -> if (!state.jobLogs.isNullOrBlank()) jobLogsListState else null
            selectedRun == null && directRunId != null -> null
            selectedRun != null -> if (state.jobs.isNotEmpty()) runDetailListState else null
            selectedActionsTab == 1 -> if (state.workflows.isNotEmpty()) workflowsListState else null
            else -> if (state.runs.isNotEmpty()) runsListState else null
        }
    if (activeListState != null) {
        SyncZenChromeAtTop(listState = activeListState, chromeState = scrollChromeState)
    } else {
        LaunchedEffect(scrollChromeState) {
            scrollChromeState.canScroll = false
            scrollChromeState.show()
        }
    }
    LaunchedEffect(
        zenMode.isImmersiveReadingActive,
        selectedJob?.id,
        selectedRun?.id,
        directRunId,
        selectedActionsTab,
    ) {
        scrollChromeState.show()
    }
    val hideTopChrome = zenMode.isImmersiveReadingActive && !scrollChromeState.isChromeVisible

    Box(modifier = Modifier.fillMaxSize()) {
        RepoSubpageScaffold(
            isRefreshing = state.isRefreshing,
            onRefresh = { onRefresh(selectedActionsTab) },
            modifier = Modifier.nestedScroll(scrollChromeState.nestedScrollConnection),
            contentModifier =
                if (hideTopChrome) {
                    Modifier.windowInsetsPadding(defaultLitHubTopAppBarWindowInsets())
                } else {
                    Modifier
                },
            snackbarHost = {
                if (snackbarHostState == null) {
                    LitHubSnackbarHost(hostState = effectiveSnackbarHostState)
                }
            },
            topBar = {
                ZenAutoHideHeader(state = scrollChromeState) {
                    when {
                        selectedJob != null -> {
                            val jobSubtitle =
                                listOfNotNull(
                                    formatWorkflowDuration(selectedJob.durationSeconds),
                                    selectedJob.runnerName?.takeIf { it.isNotBlank() },
                                ).joinToString(" · ")
                            val browserUrl = jobBrowserUrl
                            LitHubTopAppBar(
                                navigationIcon = {
                                    IconButton(onClick = onNavigateUp) {
                                        Icon(
                                            imageVector = LitHubIcons.ArrowBack,
                                            contentDescription = stringResource(R.string.repo_back_cd),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                },
                                title = {
                                    Column {
                                        Text(
                                            text = selectedJob.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (jobSubtitle.isNotBlank()) {
                                            Text(
                                                text = jobSubtitle,
                                                style = LitHubMetaTextStyle.tabularNumbers(),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                },
                                actions = {
                                    LitHubLineWrapToggleButton(
                                        wrapped = wrapLogs,
                                        onToggle = { wrapLogs = !wrapLogs },
                                    )
                                    if (!state.jobLogs.isNullOrEmpty()) {
                                        IconButton(
                                            onClick = { onCopyLogs(state.jobLogs) },
                                        ) {
                                            Icon(
                                                imageVector = LitHubIcons.ContentCopy,
                                                contentDescription = stringResource(R.string.repo_actions_copy_logs_cd),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    LitHubDetailExternalActions(
                                        url = browserUrl,
                                        copyLabel = "Workflow job URL",
                                        shareSubject = "$repoFullName · ${selectedJob.name}",
                                        feedbackHost = clipboardFeedbackHost,
                                        onOpenInBrowser = onOpenUrl,
                                    )
                                },
                            )
                        }

                        selectedRun == null && directRunId != null -> {
                            val directRunTitle = stringResource(R.string.repo_actions_workflow_run_number, directRunId)
                            LitHubTopAppBar(
                                navigationIcon = {
                                    IconButton(onClick = onNavigateUp) {
                                        Icon(
                                            imageVector = LitHubIcons.ArrowBack,
                                            contentDescription = stringResource(R.string.repo_back_cd),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                },
                                title = {
                                    Text(
                                        text = directRunTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                actions = {
                                    LitHubDetailExternalActions(
                                        url = runFallbackUrl,
                                        copyLabel = "Workflow run URL",
                                        shareSubject = "$repoFullName · $directRunTitle",
                                        feedbackHost = clipboardFeedbackHost,
                                        onOpenInBrowser = onOpenUrl,
                                    )
                                },
                            )
                        }

                        selectedRun != null -> {
                            val runTitle = selectedRun.displayTitle.ifBlank { selectedRun.name }
                            val runSubtitle =
                                listOfNotNull(
                                    selectedRun.name.takeIf { it.isNotBlank() },
                                    selectedRun.runNumber.takeIf { it > 0 }?.let { "#$it" },
                                ).joinToString(" ")
                            LitHubTopAppBar(
                                navigationIcon = {
                                    IconButton(onClick = onNavigateUp) {
                                        Icon(
                                            imageVector = LitHubIcons.ArrowBack,
                                            contentDescription = stringResource(R.string.repo_back_cd),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                },
                                title = {
                                    Column {
                                        Text(
                                            text = runTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (runSubtitle.isNotBlank()) {
                                            Text(
                                                text = runSubtitle,
                                                style = LitHubMetaTextStyle,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                },
                                actions = {
                                    if (canManageActions) {
                                        WorkflowRunActionMenuButton(
                                            run = selectedRun,
                                            isActionInProgress =
                                                state.isPerformingRunAction &&
                                                    state.activeRunActionId == selectedRun.id,
                                            enabled = !state.isPerformingRunAction,
                                            onCancelRun = { runPendingCancel = selectedRun },
                                            onRerunAll = { onRerunAll(selectedRun) },
                                            onRerunFailedJobs = { onRerunFailedJobs(selectedRun) },
                                        )
                                    }
                                    LitHubDetailExternalActions(
                                        url = runFallbackUrl,
                                        copyLabel = "Workflow run URL",
                                        shareSubject = "$repoFullName · $runTitle",
                                        feedbackHost = clipboardFeedbackHost,
                                        onOpenInBrowser = onOpenUrl,
                                    )
                                },
                            )
                        }

                        else -> {
                            LitHubTopAppBar(
                                navigationIcon = {
                                    IconButton(onClick = onNavigateUp) {
                                        Icon(
                                            imageVector = LitHubIcons.ArrowBack,
                                            contentDescription = stringResource(R.string.repo_back_cd),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                },
                                title = {
                                    Column {
                                        Text(
                                            text = stringResource(R.string.repo_actions_title),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = repoFullName,
                                            style = LitHubMetaTextStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                },
                                actions = {
                                    if (canManageActions) {
                                        FilledTonalButton(
                                            onClick = onOpenDispatchSheet,
                                            shape = LitHubControlShape,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            colors =
                                                ButtonDefaults.filledTonalButtonColors(
                                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.primary,
                                                ),
                                            modifier = Modifier.padding(end = 12.dp),
                                        ) {
                                            Icon(
                                                imageVector = LitHubIcons.PlayCircle,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = stringResource(R.string.repo_actions_run_workflow),
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            },
        ) { _ ->
            Column(
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    selectedJob != null -> {
                        val browserUrl = jobBrowserUrl
                        when {
                            state.isLoadingLogs && state.jobLogs == null -> LitHubListSkeleton(itemCount = 8)
                            state.logsError != null && state.jobLogs == null -> {
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                ) {
                                    LitHubErrorState(
                                        error = state.logsError,
                                        onRetry = onRetryJobLogs,
                                        secondaryActionLabel =
                                            if (browserUrl.isNotBlank()) {
                                                stringResource(DesignSystemR.string.designsystem_action_open_in_browser)
                                            } else {
                                                null
                                            },
                                        onSecondaryAction =
                                            browserUrl.takeIf { it.isNotBlank() }?.let { url ->
                                                { openActionsExternalUrl(url) }
                                            },
                                    )
                                }
                            }
                            state.jobLogs.isNullOrBlank() ->
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                ) {
                                    LitHubEmptyState(
                                        title = stringResource(R.string.repo_actions_no_logs_title),
                                        subtitle = stringResource(R.string.repo_actions_no_logs_subtitle),
                                        icon = LitHubIcons.Description,
                                    )
                                }
                            else -> {
                                WorkflowJobLogsViewer(
                                    logs = state.jobLogs,
                                    wrapLines = wrapLogs,
                                    listState = jobLogsListState,
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .weight(1f),
                                )
                            }
                        }
                    }

                    selectedRun == null && directRunId != null -> {
                        LitHubListSkeleton(itemCount = 6)
                    }

                    selectedRun != null -> {
                        val matchedWorkflowPath =
                            remember(selectedRun.name, state.workflows) {
                                state.workflows
                                    .firstOrNull {
                                        it.name.equals(selectedRun.name, ignoreCase = true)
                                    }?.path
                                    ?.takeIf { it.isNotBlank() }
                            }
                        val displayRun =
                            if (selectedRun.htmlUrl.isBlank() && runFallbackUrl.isNotBlank()) {
                                selectedRun.copy(htmlUrl = runFallbackUrl)
                            } else {
                                selectedRun
                            }
                        WorkflowRunDetailContent(
                            run = displayRun,
                            jobs = state.jobs,
                            isLoading = state.isLoadingJobs,
                            errorMessage = state.jobsError,
                            artifacts = state.artifacts,
                            isLoadingArtifacts = state.isLoadingArtifacts,
                            artifactsError = state.artifactsError,
                            downloadingArtifactId = state.downloadingArtifactId,
                            workflowPath = matchedWorkflowPath,
                            canManageActions = canManageActions,
                            isPerformingRunAction =
                                state.isPerformingRunAction &&
                                    state.activeRunActionId == selectedRun.id,
                            navBarBottom = navBarBottom,
                            onRetry = onRetryJobs,
                            onOpenJobLogs = onOpenJobLogs,
                            onOpenUrl = onOpenUrl,
                            onCancelRun = { runPendingCancel = selectedRun },
                            onRerunAll = { onRerunAll(selectedRun) },
                            onRerunFailedJobs = { onRerunFailedJobs(selectedRun) },
                            onViewWorkflowYaml = onViewWorkflowYaml,
                            onDownloadArtifact = onDownloadArtifact,
                            listState = runDetailListState,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                        )
                    }

                    else -> {
                        LitHubSegmentedControl(
                            options =
                                listOf(
                                    stringResource(R.string.repo_actions_tab_runs),
                                    if (state.workflows.isNotEmpty()) {
                                        stringResource(R.string.repo_actions_tab_workflows_count, state.workflows.size)
                                    } else {
                                        stringResource(R.string.repo_actions_tab_workflows)
                                    },
                                ),
                            selectedIndex = selectedActionsTab,
                            onSelect = { selectedActionsTab = it },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )

                        if (selectedActionsTab == 1) {
                            when {
                                state.isLoadingWorkflows && state.workflows.isEmpty() ->
                                    LitHubListSkeleton(
                                        itemCount =
                                        5,
                                    )
                                state.workflowsError != null && state.workflows.isEmpty() ->
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                    ) {
                                        LitHubErrorState(
                                            error = state.workflowsError,
                                            onRetry = onRetryWorkflows,
                                            secondaryActionLabel =
                                                if (actionsWebUrl.isNotBlank()) {
                                                    stringResource(
                                                        DesignSystemR.string.designsystem_action_open_in_browser,
                                                    )
                                                } else {
                                                    null
                                                },
                                            onSecondaryAction =
                                                actionsWebUrl.takeIf { it.isNotBlank() }?.let { url ->
                                                    { openActionsExternalUrl(url) }
                                                },
                                        )
                                    }
                                state.workflows.isEmpty() ->
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                    ) {
                                        LitHubEmptyState(
                                            title = stringResource(R.string.repo_actions_no_workflows_title),
                                            subtitle = stringResource(R.string.repo_actions_no_workflows_subtitle),
                                            icon = LitHubIcons.Code,
                                        )
                                    }
                                else -> {
                                    LazyColumn(
                                        state = workflowsListState,
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .weight(1f),
                                        contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
                                    ) {
                                        itemsIndexed(
                                            items = state.workflows,
                                            key = { _, workflow -> workflow.id },
                                            contentType = { _, _ -> "workflow_definition" },
                                        ) { index, workflow ->
                                            WorkflowDefinitionRow(
                                                workflow = workflow,
                                                onSelectWorkflow = {
                                                    onWorkflowFilterChange(workflow.id)
                                                    selectedActionsTab = 0
                                                },
                                                onViewYaml = {
                                                    if (workflow.path.isNotBlank()) {
                                                        onViewWorkflowYaml(workflow.path)
                                                    }
                                                },
                                            )
                                            if (index < state.workflows.lastIndex) {
                                                LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            WorkflowRunsFilterBar(
                                state = state,
                                defaultBranch = defaultBranch,
                                activeBranch = activeBranch,
                                onWorkflowFilterChange = onWorkflowFilterChange,
                                onBranchFilterChange = onBranchFilterChange,
                                onStatusFilterChange = onStatusFilterChange,
                                onEventFilterChange = onEventFilterChange,
                                onActorFilterChange = onActorFilterChange,
                                onClearFilters = onClearFilters,
                            )
                            LitHubHairlineDivider()

                            val runsErrorText = state.errorMessage?.asString()
                            val runsSectionState =
                                resolveLoadableSectionState(
                                    isLoading = state.isLoading,
                                    isEmpty = state.runs.isEmpty(),
                                    errorMessage = runsErrorText,
                                )

                            if (runsSectionState == LitHubLoadableSectionState.CONTENT_WITH_ERROR) {
                                LitHubInlineStatusPill(
                                    message = runsErrorText.orEmpty(),
                                    onRetry = onRetry,
                                    retryLabel = stringResource(R.string.repo_action_retry),
                                )
                            }

                            when (runsSectionState) {
                                LitHubLoadableSectionState.LOADING -> LitHubListSkeleton(itemCount = 7)
                                LitHubLoadableSectionState.ERROR_EMPTY ->
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                    ) {
                                        LitHubErrorState(
                                            error = state.errorMessage ?: GitHubError.Unknown,
                                            onRetry = onRetry,
                                            secondaryActionLabel =
                                                if (actionsWebUrl.isNotBlank()) {
                                                    stringResource(
                                                        DesignSystemR.string.designsystem_action_open_in_browser,
                                                    )
                                                } else {
                                                    null
                                                },
                                            onSecondaryAction =
                                                actionsWebUrl.takeIf { it.isNotBlank() }?.let { url ->
                                                    { openActionsExternalUrl(url) }
                                                },
                                        )
                                    }
                                LitHubLoadableSectionState.EMPTY ->
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                    ) {
                                        LitHubEmptyState(
                                            title =
                                                stringResource(
                                                    if (state.hasActiveFilters) {
                                                        R.string.repo_actions_no_matching_runs_title
                                                    } else {
                                                        R.string.repo_actions_no_runs_title
                                                    },
                                                ),
                                            subtitle =
                                                stringResource(
                                                    if (state.hasActiveFilters) {
                                                        R.string.repo_actions_no_matching_runs_subtitle
                                                    } else {
                                                        R.string.repo_actions_no_runs_subtitle
                                                    },
                                                ),
                                            icon = LitHubIcons.PlayCircle,
                                            actionLabel =
                                                if (state.hasActiveFilters) {
                                                    stringResource(R.string.repo_actions_clear_filters)
                                                } else {
                                                    null
                                                },
                                            onAction = if (state.hasActiveFilters) onClearFilters else null,
                                        )
                                    }
                                LitHubLoadableSectionState.CONTENT,
                                LitHubLoadableSectionState.CONTENT_WITH_ERROR,
                                -> {
                                    val runsPaginationState =
                                        LitHubPaginationState(
                                            hasMore = state.hasMore,
                                            isLoading = state.isLoading,
                                            isLoadingMore = state.isLoadingMore,
                                            loadMoreError = state.loadMoreError,
                                        )
                                    LitHubPaginationEffect(
                                        listState = runsListState,
                                        itemCount = state.runs.size,
                                        state = runsPaginationState,
                                        onLoadMore = onLoadMore,
                                    )
                                    LazyColumn(
                                        state = runsListState,
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .weight(1f),
                                        contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
                                    ) {
                                        itemsIndexed(
                                            items = state.runs,
                                            key = { index, run -> run.id.ifBlank { "run_$index" } },
                                            contentType = { _, _ -> "workflow_run" },
                                        ) { index, run ->
                                            WorkflowRunRow(
                                                run = run,
                                                canManageActions = canManageActions,
                                                isActionInProgress =
                                                    state.isPerformingRunAction &&
                                                        state.activeRunActionId == run.id,
                                                actionsEnabled = !state.isPerformingRunAction,
                                                onCancelRun = { runPendingCancel = run },
                                                onRerunAll = { onRerunAll(run) },
                                                onRerunFailedJobs = { onRerunFailedJobs(run) },
                                                onClick = { onOpenRun(run) },
                                            )
                                            if (index < state.runs.lastIndex) {
                                                LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                                            }
                                        }
                                        litHubPaginationFooter(
                                            state = runsPaginationState,
                                            onRetry = onLoadMore,
                                            key = "runs_loading_more",
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (state.isDispatchSheetOpen) {
            DispatchWorkflowSheetContent(
                repoFullName = repoFullName,
                defaultBranch = defaultBranch.ifBlank { "main" },
                activeBranch = activeBranch,
                workflows = state.workflows,
                isLoadingWorkflows = state.isLoadingWorkflows,
                workflowsError = state.workflowsError,
                branches = state.dispatchBranches,
                isLoadingBranches = state.isLoadingDispatchBranches,
                inputsState = state.dispatchInputsState,
                isSubmitting = state.isDispatchingWorkflow,
                onRetryWorkflows = onRetryWorkflows,
                onLoadWorkflowInputs = onLoadWorkflowInputs,
                onViewWorkflowYaml = onViewWorkflowYaml,
                onCancel = { if (!state.isDispatchingWorkflow) onDismissDispatchSheet() },
                onSubmit = onDispatchWorkflow,
            )
        }

        val pendingCancel = runPendingCancel
        if (pendingCancel != null) {
            val runLabel =
                formatWorkflowRunCancelLabel(
                    run = pendingCancel,
                    fallbackTitle = stringResource(R.string.repo_actions_workflow_run_fallback),
                )
            LitHubDestructiveConfirmDialog(
                title = stringResource(R.string.repo_actions_cancel_run_title),
                message = stringResource(R.string.repo_actions_cancel_run_message, runLabel),
                confirmLabel = stringResource(R.string.repo_actions_cancel_run),
                dismissLabel = stringResource(R.string.repo_actions_keep_running),
                isLoading = state.isPerformingRunAction,
                onConfirm = {
                    runPendingCancel = null
                    onCancelRun(pendingCancel)
                },
                onDismiss = { runPendingCancel = null },
            )
        }
    }
}

internal fun formatWorkflowRunCancelLabel(
    run: WorkflowRunItem,
    fallbackTitle: String = "Workflow run",
): String {
    val base = run.displayTitle.ifBlank { run.name }.ifBlank { fallbackTitle }
    return if (run.runNumber > 0) "$base (#${run.runNumber})" else base
}

@Suppress("LongParameterList")
internal fun resolveWorkflowRunExternalUrl(
    repoFullName: String,
    runId: Long?,
    htmlUrl: String?,
    attemptNumber: Int? = null,
    jobId: Long? = null,
    webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
): String {
    val trimmed = htmlUrl?.trim().orEmpty()
    val validRunId = runId?.takeIf { it > 0L }
    val parts = repoFullName.trim().split('/')
    val owner = parts.getOrNull(0)?.trim().orEmpty()
    val repo = parts.getOrNull(1)?.trim().orEmpty()
    return when {
        trimmed.isNotEmpty() -> trimmed
        validRunId == null || parts.size != 2 || owner.isEmpty() || repo.isEmpty() -> ""
        else ->
            GitHubUrlBuilder.workflowRunUrl(
                owner = owner,
                repo = repo,
                runId = validRunId,
                attemptNumber = attemptNumber,
                jobId = jobId,
                webBaseUrl = webBaseUrl,
            )
    }
}

@Composable
private fun WorkflowRunDetailContent(
    run: WorkflowRunItem,
    jobs: List<WorkflowJobItem>,
    isLoading: Boolean,
    errorMessage: GitHubError?,
    artifacts: List<WorkflowArtifact>,
    isLoadingArtifacts: Boolean,
    artifactsError: GitHubError?,
    downloadingArtifactId: Long?,
    workflowPath: String?,
    canManageActions: Boolean,
    isPerformingRunAction: Boolean,
    navBarBottom: androidx.compose.ui.unit.Dp,
    onRetry: () -> Unit,
    onOpenJobLogs: (WorkflowJobItem) -> Unit,
    onOpenUrl: (String) -> Unit,
    onCancelRun: () -> Unit,
    onRerunAll: () -> Unit,
    onRerunFailedJobs: () -> Unit,
    onViewWorkflowYaml: (String) -> Unit,
    onDownloadArtifact: (WorkflowArtifact) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    var expandedJobIds by remember(run.id, jobs) {
        mutableStateOf(initialExpandedJobIds(jobs))
    }

    Column(modifier = modifier) {
        WorkflowRunMetaStrip(run = run)
        if (canManageActions || !workflowPath.isNullOrBlank()) {
            WorkflowRunActionBar(
                run = run,
                workflowPath = workflowPath,
                canManageActions = canManageActions,
                isPerformingRunAction = isPerformingRunAction,
                onCancelRun = onCancelRun,
                onRerunAll = onRerunAll,
                onRerunFailedJobs = onRerunFailedJobs,
                onViewWorkflowYaml = onViewWorkflowYaml,
            )
        }
        val jobsErrorText = errorMessage?.asString()
        val jobsSectionState =
            resolveLoadableSectionState(
                isLoading = isLoading,
                isEmpty = jobs.isEmpty(),
                errorMessage = jobsErrorText,
            )
        if (jobsSectionState == LitHubLoadableSectionState.CONTENT_WITH_ERROR) {
            LitHubInlineStatusPill(
                message = jobsErrorText.orEmpty(),
                onRetry = onRetry,
                retryLabel = stringResource(R.string.repo_action_retry),
            )
        }
        WorkflowRunJobsBody(
            jobsSectionState = jobsSectionState,
            run = run,
            jobs = jobs,
            errorMessage = errorMessage,
            expandedJobIds = expandedJobIds,
            onToggleJobExpanded = { jobId ->
                expandedJobIds = if (jobId in expandedJobIds) expandedJobIds - jobId else expandedJobIds + jobId
            },
            onRetry = onRetry,
            onOpenJobLogs = onOpenJobLogs,
            onOpenUrl = onOpenUrl,
            artifacts = artifacts,
            isLoadingArtifacts = isLoadingArtifacts,
            artifactsError = artifactsError,
            downloadingArtifactId = downloadingArtifactId,
            onDownloadArtifact = onDownloadArtifact,
            navBarBottom = navBarBottom,
            modifier = Modifier.fillMaxWidth().weight(1f),
            listState = listState,
        )
    }
}

@Composable
private fun WorkflowRunJobsBody(
    jobsSectionState: LitHubLoadableSectionState,
    run: WorkflowRunItem,
    jobs: List<WorkflowJobItem>,
    errorMessage: GitHubError?,
    expandedJobIds: Set<Long>,
    onToggleJobExpanded: (Long) -> Unit,
    onRetry: () -> Unit,
    onOpenJobLogs: (WorkflowJobItem) -> Unit,
    onOpenUrl: (String) -> Unit,
    artifacts: List<WorkflowArtifact>,
    isLoadingArtifacts: Boolean,
    artifactsError: GitHubError?,
    downloadingArtifactId: Long?,
    onDownloadArtifact: (WorkflowArtifact) -> Unit,
    navBarBottom: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    when (jobsSectionState) {
        LitHubLoadableSectionState.LOADING -> LitHubListSkeleton(itemCount = 6)
        LitHubLoadableSectionState.ERROR_EMPTY ->
            WorkflowRunJobsErrorEmpty(
                errorMessage = errorMessage,
                htmlUrl = run.htmlUrl,
                onRetry = onRetry,
                onOpenUrl = onOpenUrl,
            )
        LitHubLoadableSectionState.EMPTY ->
            Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                LitHubEmptyState(
                    title = stringResource(R.string.repo_actions_no_jobs_title),
                    subtitle = stringResource(R.string.repo_actions_no_jobs_subtitle),
                    icon = LitHubIcons.PlayCircle,
                )
            }
        LitHubLoadableSectionState.CONTENT,
        LitHubLoadableSectionState.CONTENT_WITH_ERROR,
        ->
            WorkflowRunJobsList(
                jobs = jobs,
                expandedJobIds = expandedJobIds,
                onToggleJobExpanded = onToggleJobExpanded,
                onOpenJobLogs = onOpenJobLogs,
                artifacts = artifacts,
                isLoadingArtifacts = isLoadingArtifacts,
                artifactsError = artifactsError,
                downloadingArtifactId = downloadingArtifactId,
                onDownloadArtifact = onDownloadArtifact,
                navBarBottom = navBarBottom,
                modifier = modifier,
                listState = listState,
            )
    }
}

private fun initialExpandedJobIds(jobs: List<WorkflowJobItem>): Set<Long> =
    if (jobs.size <= 2) {
        jobs.map { it.id }.toSet()
    } else {
        jobs
            .filter { isWorkflowFailure(it.conclusion) }
            .map { it.id }
            .toSet()
    }

@Composable
private fun WorkflowRunMetaStrip(run: WorkflowRunItem) {
    val (runStatusDesc, runStatusIcon, runStatusTint) = workflowRunStatusVisual(run)
    val metaStrip =
        remember(run) {
            buildList {
                if (run.branch.isNotBlank()) add(run.branch)
                if (run.event.isNotBlank()) add(run.event.replace('_', ' '))
                if (run.actorLogin.isNotBlank()) add(run.actorLogin)
                if (run.updatedAt.isNotBlank()) add(run.updatedAt)
            }.joinToString(" · ")
        }
    if (metaStrip.isNotBlank()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = runStatusIcon,
                contentDescription = runStatusDesc,
                tint = runStatusTint,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = metaStrip,
                style = LitHubMonoMetaTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WorkflowRunActionBar(
    run: WorkflowRunItem,
    workflowPath: String?,
    canManageActions: Boolean,
    isPerformingRunAction: Boolean,
    onCancelRun: () -> Unit,
    onRerunAll: () -> Unit,
    onRerunFailedJobs: () -> Unit,
    onViewWorkflowYaml: (String) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (canManageActions) {
            WorkflowRunManageActions(
                isActive = isWorkflowRunActive(run),
                isFailed = isWorkflowRunFailed(run),
                isPerformingRunAction = isPerformingRunAction,
                onCancelRun = onCancelRun,
                onRerunAll = onRerunAll,
                onRerunFailedJobs = onRerunFailedJobs,
            )
        }
        if (!workflowPath.isNullOrBlank()) {
            TextButton(onClick = { onViewWorkflowYaml(workflowPath) }) {
                Icon(imageVector = LitHubIcons.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.repo_dispatch_view_yaml),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun WorkflowRunManageActions(
    isActive: Boolean,
    isFailed: Boolean,
    isPerformingRunAction: Boolean,
    onCancelRun: () -> Unit,
    onRerunAll: () -> Unit,
    onRerunFailedJobs: () -> Unit,
) {
    if (isPerformingRunAction) {
        CircularProgressIndicator(
            modifier = Modifier.padding(horizontal = 8.dp).size(16.dp),
            strokeWidth = 2.dp,
        )
    }
    if (isActive) {
        TextButton(
            onClick = onCancelRun,
            enabled = !isPerformingRunAction,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
            Icon(imageVector = LitHubIcons.Close, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = stringResource(R.string.repo_actions_cancel_run), style = MaterialTheme.typography.labelLarge)
        }
    } else {
        TextButton(onClick = onRerunAll, enabled = !isPerformingRunAction) {
            Icon(imageVector = LitHubIcons.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.repo_actions_rerun_all_jobs),
                style = MaterialTheme.typography.labelLarge,
            )
        }
        if (isFailed) {
            TextButton(onClick = onRerunFailedJobs, enabled = !isPerformingRunAction) {
                Icon(imageVector = LitHubIcons.PlayCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.repo_actions_rerun_failed_jobs),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun WorkflowRunJobsErrorEmpty(
    errorMessage: GitHubError?,
    htmlUrl: String,
    onRetry: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LitHubErrorState(error = errorMessage ?: GitHubError.Unknown, onRetry = onRetry)
        if (htmlUrl.isNotBlank()) {
            TextButton(onClick = { onOpenUrl(htmlUrl) }) {
                Icon(imageVector = LitHubIcons.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.repo_open_in_browser), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun WorkflowRunJobsList(
    jobs: List<WorkflowJobItem>,
    expandedJobIds: Set<Long>,
    onToggleJobExpanded: (Long) -> Unit,
    onOpenJobLogs: (WorkflowJobItem) -> Unit,
    artifacts: List<WorkflowArtifact>,
    isLoadingArtifacts: Boolean,
    artifactsError: GitHubError?,
    downloadingArtifactId: Long?,
    onDownloadArtifact: (WorkflowArtifact) -> Unit,
    navBarBottom: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
    ) {
        itemsIndexed(
            items = jobs,
            key = { _, job -> job.id },
            contentType = { _, _ -> "workflow_job" },
        ) { index, job ->
            WorkflowJobSection(
                job = job,
                isExpanded = job.id in expandedJobIds,
                onToggleExpand = { onToggleJobExpanded(job.id) },
                onOpenLogs = { onOpenJobLogs(job) },
            )
            if (index < jobs.lastIndex) {
                LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
            }
        }
        if (isLoadingArtifacts || artifacts.isNotEmpty() || artifactsError != null) {
            item(key = "workflow_artifacts_section", contentType = "workflow_artifacts") {
                WorkflowArtifactsSection(
                    artifacts = artifacts,
                    isLoading = isLoadingArtifacts,
                    errorMessage = artifactsError,
                    downloadingArtifactId = downloadingArtifactId,
                    onDownloadArtifact = onDownloadArtifact,
                )
            }
        }
    }
}

@Composable
private fun WorkflowArtifactsSection(
    artifacts: List<WorkflowArtifact>,
    isLoading: Boolean,
    errorMessage: GitHubError?,
    downloadingArtifactId: Long?,
    onDownloadArtifact: (WorkflowArtifact) -> Unit,
) {
    val context = LocalContext.current
    val extended = LitHubTheme.extendedColors
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text =
                if (artifacts.isNotEmpty()) {
                    stringResource(R.string.repo_actions_artifacts_header_count, artifacts.size)
                } else {
                    stringResource(R.string.repo_actions_artifacts_header)
                },
            style = MaterialTheme.typography.labelSmall.tabularNumbers(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        when {
            isLoading && artifacts.isEmpty() -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text(
                        text = stringResource(R.string.repo_actions_loading_artifacts),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            errorMessage != null && artifacts.isEmpty() -> {
                Text(
                    text = errorMessage.asString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            artifacts.isEmpty() -> Unit
            else -> {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(LitHubControlShape)
                            .background(extended.surfaceInset),
                ) {
                    artifacts.forEachIndexed { index, artifact ->
                        val isDownloading = downloadingArtifactId == artifact.id
                        val canDownload = !artifact.expired && downloadingArtifactId == null
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = canDownload) { onDownloadArtifact(artifact) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (isDownloading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = LitHubIcons.Download,
                                    contentDescription =
                                        stringResource(R.string.repo_actions_download_artifact_cd, artifact.name),
                                    tint =
                                        if (artifact.expired) {
                                            extended.textTertiary
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = artifact.name,
                                    style = LitHubMonoMetaTextStyle,
                                    color =
                                        if (artifact.expired) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val artifactTypeLabel =
                                    stringResource(
                                        if (artifact.expired) {
                                            R.string.repo_actions_artifact_expired
                                        } else {
                                            R.string.repo_actions_artifact_zip
                                        },
                                    )
                                val meta =
                                    listOfNotNull(
                                        artifact.sizeInBytes.takeIf { it > 0L }?.let {
                                            Formatter.formatShortFileSize(context, it)
                                        },
                                        artifactTypeLabel,
                                    ).joinToString(" · ")
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                                    color = extended.textTertiary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkflowDefinitionRow(
    workflow: WorkflowSummary,
    onSelectWorkflow: () -> Unit,
    onViewYaml: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onSelectWorkflow)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = LitHubIcons.PlayCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = workflow.name.ifBlank { workflow.path },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (workflow.path.isNotBlank()) {
                Text(
                    text = workflow.path,
                    style = LitHubMonoMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (workflow.path.isNotBlank()) {
            TextButton(onClick = onViewYaml) {
                Icon(
                    imageVector = LitHubIcons.Code,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.repo_dispatch_view_yaml),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun WorkflowJobSection(
    job: WorkflowJobItem,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenLogs: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val (statusDesc, statusIcon, statusTint) = workflowJobStatusVisual(job.status, job.conclusion)
    val durationText = formatWorkflowDuration(job.durationSeconds)
    val hasSteps = job.steps.isNotEmpty()

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable(
                        onClick = if (hasSteps) onToggleExpand else onOpenLogs,
                    ).padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = statusIcon,
                contentDescription = statusDesc,
                tint = statusTint,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = job.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (durationText != null) {
                Text(
                    text = durationText,
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = extended.textTertiary,
                    maxLines = 1,
                )
            }
            Box(
                modifier =
                    Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(LitHubControlShape)
                        .clickable(onClick = onOpenLogs)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.repo_actions_logs),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (hasSteps) {
                Icon(
                    imageVector = LitHubIcons.KeyboardArrowDown,
                    contentDescription =
                        stringResource(
                            if (isExpanded) {
                                R.string.repo_actions_collapse_steps_cd
                            } else {
                                R.string.repo_actions_expand_steps_cd
                            },
                        ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        Modifier
                            .size(18.dp)
                            .rotate(if (isExpanded) 180f else 0f),
                )
            }
        }

        if (isExpanded && hasSteps) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
            ) {
                job.steps.forEach { step ->
                    WorkflowStepRow(
                        step = step,
                        onClick = onOpenLogs,
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkflowStepRow(
    step: WorkflowStepItem,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val (statusDesc, statusIcon, statusTint) = workflowJobStatusVisual(step.status, step.conclusion)
    val durationText = formatWorkflowDuration(step.durationSeconds)
    val isMuted =
        step.conclusion.equals("skipped", ignoreCase = true) ||
            step.conclusion.equals("cancelled", ignoreCase = true)

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = 40.dp, end = 16.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = statusIcon,
            contentDescription = statusDesc,
            tint = statusTint,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = step.name,
            style = MaterialTheme.typography.bodySmall,
            color = if (isMuted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (durationText != null) {
            Text(
                text = durationText,
                style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                color = extended.textTertiary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WorkflowRunsFilterBar(
    state: RepoActionsSheetState,
    defaultBranch: String,
    activeBranch: String,
    onWorkflowFilterChange: (Long?) -> Unit,
    onBranchFilterChange: (String?) -> Unit,
    onStatusFilterChange: (String?) -> Unit,
    onEventFilterChange: (String?) -> Unit,
    onActorFilterChange: (String?) -> Unit,
    onClearFilters: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    var showWorkflowMenu by remember { mutableStateOf(false) }
    var showBranchMenu by remember { mutableStateOf(false) }
    var showStatusMenu by remember { mutableStateOf(false) }
    var showEventMenu by remember { mutableStateOf(false) }
    var showActorDialog by remember { mutableStateOf(false) }

    val selectedWorkflowName =
        state.workflowIdFilter?.let { id ->
            val fallbackName = stringResource(R.string.repo_actions_workflow_number, id)
            state.workflows
                .firstOrNull { it.id == id }
                ?.name
                ?.ifBlank { fallbackName }
                ?: fallbackName
        }
    val selectedStatusLabel =
        state.statusFilter?.let { value ->
            WORKFLOW_STATUS_FILTER_OPTIONS.firstOrNull { it.first == value }?.second?.let { stringResource(it) }
                ?: value
        }
    val selectedEventLabel =
        state.eventFilter?.let { value ->
            WORKFLOW_EVENT_FILTER_OPTIONS.firstOrNull { it.first == value }?.second?.let { stringResource(it) }
                ?: value
        }
    val branchOptions =
        remember(defaultBranch, activeBranch, state.dispatchBranches, state.runs) {
            buildList {
                if (activeBranch.isNotBlank()) add(activeBranch)
                if (defaultBranch.isNotBlank()) add(defaultBranch)
                state.dispatchBranches.forEach { if (it.name.isNotBlank()) add(it.name) }
                state.runs.forEach { if (it.branch.isNotBlank()) add(it.branch) }
            }.distinct()
        }
    val recentActors =
        remember(state.runs) {
            state.runs
                .mapNotNull { it.actorLogin.trim().takeIf(String::isNotEmpty) }
                .distinct()
                .take(8)
        }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            LitHubFilterChip(
                selected = state.workflowIdFilter != null,
                onClick = { showWorkflowMenu = true },
                label = {
                    Text(
                        text = selectedWorkflowName ?: stringResource(R.string.repo_actions_filter_workflow),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingIcon = {
                    Icon(
                        imageVector = LitHubIcons.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
            LitHubDropdownMenu(
                expanded = showWorkflowMenu,
                onDismissRequest = { showWorkflowMenu = false },
            ) {
                LitHubDropdownMenuItem(
                    text = stringResource(R.string.repo_actions_filter_all_workflows),
                    trailingIcon =
                        if (state.workflowIdFilter == null) {
                            {
                                Icon(
                                    imageVector = LitHubIcons.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            null
                        },
                    onClick = {
                        showWorkflowMenu = false
                        onWorkflowFilterChange(null)
                    },
                )
                state.workflows.forEach { workflow ->
                    val selected = state.workflowIdFilter == workflow.id
                    val workflowFallback = stringResource(R.string.repo_actions_workflow_number, workflow.id)
                    LitHubDropdownMenuItem(
                        text = workflow.name.ifBlank { workflow.path.ifBlank { workflowFallback } },
                        trailingIcon =
                            if (selected) {
                                {
                                    Icon(
                                        imageVector = LitHubIcons.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else {
                                null
                            },
                        onClick = {
                            showWorkflowMenu = false
                            onWorkflowFilterChange(workflow.id)
                        },
                    )
                }
            }
        }

        Box {
            LitHubFilterChip(
                selected = !state.branchFilter.isNullOrBlank(),
                onClick = { showBranchMenu = true },
                leadingIcon = {
                    Icon(
                        imageVector = LitHubIcons.AccountTree,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                },
                label = {
                    Text(
                        text = state.branchFilter ?: stringResource(R.string.repo_actions_filter_branch),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingIcon = {
                    Icon(
                        imageVector = LitHubIcons.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
            LitHubDropdownMenu(
                expanded = showBranchMenu,
                onDismissRequest = { showBranchMenu = false },
            ) {
                LitHubDropdownMenuItem(
                    text = stringResource(R.string.repo_actions_filter_all_branches),
                    trailingIcon =
                        if (state.branchFilter.isNullOrBlank()) {
                            {
                                Icon(
                                    imageVector = LitHubIcons.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            null
                        },
                    onClick = {
                        showBranchMenu = false
                        onBranchFilterChange(null)
                    },
                )
                branchOptions.forEach { branchName ->
                    val selected = state.branchFilter == branchName
                    LitHubDropdownMenuItem(
                        text = branchName,
                        trailingIcon =
                            if (selected) {
                                {
                                    Icon(
                                        imageVector = LitHubIcons.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else {
                                null
                            },
                        onClick = {
                            showBranchMenu = false
                            onBranchFilterChange(branchName)
                        },
                    )
                }
            }
        }

        Box {
            LitHubFilterChip(
                selected = !state.statusFilter.isNullOrBlank(),
                onClick = { showStatusMenu = true },
                label = {
                    Text(
                        text = selectedStatusLabel ?: stringResource(R.string.repo_actions_filter_status),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingIcon = {
                    Icon(
                        imageVector = LitHubIcons.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
            LitHubDropdownMenu(
                expanded = showStatusMenu,
                onDismissRequest = { showStatusMenu = false },
            ) {
                LitHubDropdownMenuItem(
                    text = stringResource(R.string.repo_actions_filter_all_statuses),
                    trailingIcon =
                        if (state.statusFilter.isNullOrBlank()) {
                            {
                                Icon(
                                    imageVector = LitHubIcons.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            null
                        },
                    onClick = {
                        showStatusMenu = false
                        onStatusFilterChange(null)
                    },
                )
                WORKFLOW_STATUS_FILTER_OPTIONS.forEach { (apiValue, labelRes) ->
                    val selected = state.statusFilter == apiValue
                    LitHubDropdownMenuItem(
                        text = stringResource(labelRes),
                        trailingIcon =
                            if (selected) {
                                {
                                    Icon(
                                        imageVector = LitHubIcons.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else {
                                null
                            },
                        onClick = {
                            showStatusMenu = false
                            onStatusFilterChange(apiValue)
                        },
                    )
                }
            }
        }

        Box {
            LitHubFilterChip(
                selected = !state.eventFilter.isNullOrBlank(),
                onClick = { showEventMenu = true },
                label = {
                    Text(
                        text = selectedEventLabel ?: stringResource(R.string.repo_actions_filter_event),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingIcon = {
                    Icon(
                        imageVector = LitHubIcons.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
            LitHubDropdownMenu(
                expanded = showEventMenu,
                onDismissRequest = { showEventMenu = false },
            ) {
                LitHubDropdownMenuItem(
                    text = stringResource(R.string.repo_actions_filter_all_events),
                    trailingIcon =
                        if (state.eventFilter.isNullOrBlank()) {
                            {
                                Icon(
                                    imageVector = LitHubIcons.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            null
                        },
                    onClick = {
                        showEventMenu = false
                        onEventFilterChange(null)
                    },
                )
                WORKFLOW_EVENT_FILTER_OPTIONS.forEach { (apiValue, labelRes) ->
                    val selected = state.eventFilter == apiValue
                    LitHubDropdownMenuItem(
                        text = stringResource(labelRes),
                        trailingIcon =
                            if (selected) {
                                {
                                    Icon(
                                        imageVector = LitHubIcons.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else {
                                null
                            },
                        onClick = {
                            showEventMenu = false
                            onEventFilterChange(apiValue)
                        },
                    )
                }
            }
        }

        LitHubFilterChip(
            selected = !state.actorFilter.isNullOrBlank(),
            onClick = { showActorDialog = true },
            leadingIcon = {
                Icon(
                    imageVector = LitHubIcons.Person,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
            },
            label = {
                Text(
                    text = state.actorFilter?.let { "@$it" } ?: stringResource(R.string.repo_actions_filter_actor),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )

        if (state.hasActiveFilters) {
            LitHubFilterChip(
                selected = false,
                onClick = onClearFilters,
                label = { Text(stringResource(R.string.repo_action_clear)) },
                leadingIcon = {
                    Icon(
                        imageVector = LitHubIcons.Close,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
            )
        }
    }

    if (showActorDialog) {
        var draftActor by remember(state.actorFilter) { mutableStateOf(state.actorFilter.orEmpty()) }
        LitHubAlertDialog(
            onDismissRequest = { showActorDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.repo_actions_filter_actor_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LitHubOutlinedTextField(
                        value = draftActor,
                        onValueChange = { draftActor = it },
                        placeholder = { Text(stringResource(R.string.repo_actions_filter_actor_placeholder)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions =
                            KeyboardActions(
                                onDone = {
                                    showActorDialog = false
                                    onActorFilterChange(draftActor)
                                },
                            ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (recentActors.isNotEmpty()) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            recentActors.forEach { login ->
                                LitHubFilterChip(
                                    selected = draftActor.trim().equals(login, ignoreCase = true),
                                    onClick = { draftActor = login },
                                    label = { Text("@$login", maxLines = 1) },
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showActorDialog = false
                        onActorFilterChange(draftActor)
                    },
                ) {
                    Text(stringResource(R.string.repo_action_apply))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!state.actorFilter.isNullOrBlank()) {
                        TextButton(
                            onClick = {
                                showActorDialog = false
                                onActorFilterChange(null)
                            },
                        ) {
                            Text(stringResource(R.string.repo_action_clear))
                        }
                    }
                    TextButton(onClick = { showActorDialog = false }) {
                        Text(stringResource(R.string.repo_action_cancel))
                    }
                }
            },
        )
    }
}

@Composable
private fun WorkflowJobLogsViewer(
    logs: String,
    wrapLines: Boolean,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    val extended = LitHubTheme.extendedColors
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val viewerState = rememberWorkflowJobLogsViewerState(logs)
    val logColors = rememberWorkflowJobLogColors()
    val styledState = rememberStyledLogDisplayData(viewerState.visibleRows, logColors.rowColors)
    val readyScrollIndex =
        viewerState.targetVisibleIndex?.takeIf { idx ->
            styledState.lines.size == viewerState.visibleRows.size && idx in styledState.lines.indices
        }
    val highlightLineTransform =
        rememberLogHighlightTransform(
            searchQuery = viewerState.searchQuery,
            searchMatches = viewerState.searchMatches,
            visibleRows = viewerState.visibleRows,
            readyScrollIndex = readyScrollIndex,
            logColors = logColors,
        )

    Column(modifier = modifier.fillMaxSize().background(extended.codeWell)) {
        WorkflowJobLogSearchBar(
            searchFieldState = viewerState.searchFieldState,
            searchQuery = viewerState.searchQuery,
            searchMatches = viewerState.searchMatches,
            activeMatchIndex = viewerState.activeMatchIndex,
            onSubmitSearch = viewerState::onSubmitSearch,
            onClearSearch = viewerState::onClearSearch,
            onPreviousMatch = viewerState::jumpToPreviousMatch,
            onNextMatch = viewerState::jumpToNextMatch,
        )
        WorkflowJobLogToolbar(
            parsedLog = viewerState.parsedLog,
            activeErrorIndex = viewerState.activeErrorIndex,
            collapsedGroupIds = viewerState.collapsedGroupIds,
            showAllLines = viewerState.showAllLines,
            onJumpToNextError = viewerState::jumpToNextError,
            onToggleAllGroups = viewerState::toggleAllGroups,
            onShowAllLines = viewerState::enableShowAllLines,
        )
        LitHubHairlineDivider()
        LitHubFreePanCodeSurface(
            lines = styledState.lines,
            wrapLines = wrapLines,
            lineNumbers = styledState.lineNumbers,
            lineBackgrounds = styledState.backgrounds,
            selectedLineRange = readyScrollIndex?.let { it..it },
            lineTransform = highlightLineTransform,
            listState = listState,
            scrollToLineIndex = readyScrollIndex,
            scrollToLineRequestId = viewerState.scrollRequestId,
            resetScrollOnLinesChange = false,
            onRowClick = viewerState::toggleGroupAtVisibleIndex,
            modifier = Modifier.fillMaxWidth().weight(1f).padding(bottom = navBarBottom),
        )
    }
}

private class WorkflowJobLogsViewerState {
    var parsedLog by mutableStateOf(ParsedJobLog.EMPTY)
    val searchFieldState = TextFieldState()
    var searchQuery by mutableStateOf("")
    var searchMatches by mutableStateOf<List<Int>>(emptyList())
    var activeMatchIndex by mutableIntStateOf(0)
    var activeErrorIndex by mutableIntStateOf(-1)
    var showAllLines by mutableStateOf(false)
    var collapsedGroupIds by mutableStateOf<Set<Int>>(emptySet())
    var targetOriginalLine by mutableStateOf<Int?>(null)
    var scrollRequestId by mutableIntStateOf(0)
    var visibleRows by mutableStateOf<List<VisibleLogRow>>(emptyList())
    val targetVisibleIndex: Int?
        get() = targetOriginalLine?.let { findVisibleLogRowIndex(visibleRows, it) }

    fun jumpToOriginalLine(originalLineIndex: Int) {
        if (originalLineIndex >= LOG_VIEWER_INITIAL_MAX_LINES && !showAllLines) showAllLines = true
        val expanded = expandGroupsForLine(parsedLog, originalLineIndex, collapsedGroupIds)
        if (expanded !== collapsedGroupIds) collapsedGroupIds = expanded
        targetOriginalLine = originalLineIndex
        scrollRequestId += 1
    }

    fun onSubmitSearch() {
        val pendingText = searchFieldState.text.toString()
        if (pendingText != searchQuery) {
            searchQuery = pendingText
        } else {
            jumpToNextMatch()
        }
    }

    fun onClearSearch() {
        searchFieldState.edit { replace(0, length, "") }
        searchQuery = ""
    }

    fun jumpToPreviousMatch() {
        if (searchMatches.isEmpty()) return
        val prev = (activeMatchIndex - 1 + searchMatches.size) % searchMatches.size
        activeMatchIndex = prev
        activeErrorIndex = -1
        jumpToOriginalLine(searchMatches[prev])
    }

    fun jumpToNextMatch() {
        if (searchMatches.isEmpty()) return
        val next = (activeMatchIndex + 1) % searchMatches.size
        activeMatchIndex = next
        activeErrorIndex = -1
        jumpToOriginalLine(searchMatches[next])
    }

    fun jumpToNextError() {
        val errorIndices = parsedLog.errorLineIndices
        if (errorIndices.isEmpty()) return
        val next = if (activeErrorIndex < 0) 0 else (activeErrorIndex + 1) % errorIndices.size
        activeErrorIndex = next
        jumpToOriginalLine(errorIndices[next])
    }

    fun toggleAllGroups() {
        val allCollapsed = parsedLog.groups.isNotEmpty() && collapsedGroupIds.size >= parsedLog.groups.size
        collapsedGroupIds = if (allCollapsed) emptySet() else parsedLog.groups.keys.toSet()
    }

    fun enableShowAllLines() {
        showAllLines = true
    }

    fun toggleGroupAtVisibleIndex(visibleIndex: Int) {
        val groupId = visibleRows.getOrNull(visibleIndex)?.line?.groupStartId ?: return
        collapsedGroupIds =
            if (groupId in collapsedGroupIds) collapsedGroupIds - groupId else collapsedGroupIds + groupId
    }
}

@Composable
private fun rememberWorkflowJobLogsViewerState(logs: String): WorkflowJobLogsViewerState {
    val state = remember(logs) { WorkflowJobLogsViewerState() }

    LaunchedEffect(state, logs) {
        state.parsedLog = withContext(Dispatchers.Default) { parseJobLog(logs) }
    }
    LaunchedEffect(state) {
        snapshotFlow { state.searchFieldState.text.toString() }
            .collectLatest { updated ->
                if (updated.isEmpty()) {
                    state.searchQuery = ""
                } else if (updated != state.searchQuery) {
                    delay(LOG_SEARCH_DEBOUNCE_MS)
                    state.searchQuery = updated
                }
            }
    }
    LaunchedEffect(state, state.parsedLog, state.searchQuery) {
        val query = state.searchQuery
        val parsed = state.parsedLog
        state.searchMatches =
            if (query.isBlank() || parsed.lines.isEmpty()) {
                emptyList()
            } else {
                withContext(Dispatchers.Default) {
                    findSearchMatchLineIndices(parsed, query, coroutineContext::ensureActive)
                }
            }
        state.activeMatchIndex = 0
        if (query.isBlank()) {
            if (state.activeErrorIndex < 0) state.targetOriginalLine = null
        } else if (state.searchMatches.isNotEmpty()) {
            state.activeErrorIndex = -1
            state.jumpToOriginalLine(state.searchMatches[0])
        }
    }
    LaunchedEffect(state, state.parsedLog, state.showAllLines, state.collapsedGroupIds) {
        state.visibleRows =
            withContext(Dispatchers.Default) {
                buildVisibleLogRows(
                    state.parsedLog,
                    state.showAllLines,
                    state.collapsedGroupIds,
                    LOG_VIEWER_INITIAL_MAX_LINES,
                )
            }
    }

    return state
}

private data class WorkflowJobLogColors(
    val rowColors: LogRowColors,
    val matchHighlightBg: Color,
    val matchHighlightFg: Color,
    val activeMatchHighlightBg: Color,
    val activeMatchHighlightFg: Color,
)

@Composable
private fun rememberWorkflowJobLogColors(): WorkflowJobLogColors {
    val extended = LitHubTheme.extendedColors
    val defaultColor = MaterialTheme.colorScheme.onSurface
    val timestampColor = extended.textTertiary
    val errorColor = extended.coral
    val errorBgColor = extended.coralContainer.copy(alpha = LOG_ERROR_BG_ALPHA)
    val warningColor = extended.amber
    val warningBgColor = extended.amberContainer.copy(alpha = LOG_WARNING_BG_ALPHA)
    val groupColor = MaterialTheme.colorScheme.primary
    val groupBgAlpha = if (extended.isDark) LOG_GROUP_BG_DARK_ALPHA else LOG_GROUP_BG_LIGHT_ALPHA
    val groupBgColor = extended.subtlePill.copy(alpha = groupBgAlpha)
    val matchHighlightBg = extended.amberContainer
    val matchHighlightFg = MaterialTheme.colorScheme.onSurface
    val activeMatchHighlightBg = MaterialTheme.colorScheme.primary
    val activeMatchHighlightFg = MaterialTheme.colorScheme.onPrimary

    return remember(
        defaultColor,
        timestampColor,
        errorColor,
        errorBgColor,
        warningColor,
        warningBgColor,
        groupColor,
        groupBgColor,
        matchHighlightBg,
        matchHighlightFg,
        activeMatchHighlightBg,
        activeMatchHighlightFg,
    ) {
        WorkflowJobLogColors(
            rowColors =
                LogRowColors(
                    defaultColor = defaultColor,
                    timestampColor = timestampColor,
                    error = LogToneColors(foreground = errorColor, background = errorBgColor),
                    warning = LogToneColors(foreground = warningColor, background = warningBgColor),
                    group = LogToneColors(foreground = groupColor, background = groupBgColor),
                ),
            matchHighlightBg = matchHighlightBg,
            matchHighlightFg = matchHighlightFg,
            activeMatchHighlightBg = activeMatchHighlightBg,
            activeMatchHighlightFg = activeMatchHighlightFg,
        )
    }
}

@Composable
private fun rememberStyledLogDisplayData(
    visibleRows: List<VisibleLogRow>,
    logRowColors: LogRowColors,
): StyledLogDisplayData {
    val resources = LocalResources.current
    val styledState by produceState(
        initialValue = StyledLogDisplayData.EMPTY,
        visibleRows,
        logRowColors,
    ) {
        value =
            if (visibleRows.isEmpty()) {
                StyledLogDisplayData.EMPTY
            } else {
                withContext(Dispatchers.Default) {
                    val lines = ArrayList<AnnotatedString>(visibleRows.size)
                    val backgrounds = ArrayList<Color>(visibleRows.size)
                    val lineNumbers = ArrayList<Int>(visibleRows.size)
                    visibleRows.forEachIndexed { index, row ->
                        if (index and LOG_CANCELLATION_CHECK_MASK == 0) {
                            coroutineContext.ensureActive()
                        }
                        val (styled, bg) =
                            styleVisibleLogRowBase(
                                row = row,
                                colors = logRowColors,
                                formatCollapsedLineCount = { count ->
                                    "  " +
                                        resources.getQuantityString(
                                            R.plurals.repo_actions_collapsed_lines,
                                            count,
                                            count,
                                        )
                                },
                            )
                        lines.add(styled)
                        backgrounds.add(bg)
                        lineNumbers.add(row.displayLineNumber)
                    }
                    StyledLogDisplayData(lines = lines, backgrounds = backgrounds, lineNumbers = lineNumbers)
                }
            }
    }
    return styledState
}

@Composable
private fun rememberLogHighlightTransform(
    searchQuery: String,
    searchMatches: List<Int>,
    visibleRows: List<VisibleLogRow>,
    readyScrollIndex: Int?,
    logColors: WorkflowJobLogColors,
): ((Int, AnnotatedString) -> AnnotatedString)? {
    val trimmedSearchQuery = remember(searchQuery) { searchQuery.trim() }
    val searchMatchLineSet = remember(searchMatches) { searchMatches.toHashSet() }
    return remember(trimmedSearchQuery, searchMatchLineSet, visibleRows, readyScrollIndex, logColors) {
        if (trimmedSearchQuery.isEmpty() || searchMatchLineSet.isEmpty()) {
            null
        } else {
            { visibleIndex, baseLine ->
                val row = visibleRows.getOrNull(visibleIndex)
                if (row != null && row.originalLineIndex in searchMatchLineSet) {
                    val isActive = visibleIndex == readyScrollIndex
                    applySearchHighlights(
                        base = baseLine,
                        searchQuery = trimmedSearchQuery,
                        highlightBg =
                            if (isActive) logColors.activeMatchHighlightBg else logColors.matchHighlightBg,
                        highlightFg =
                            if (isActive) logColors.activeMatchHighlightFg else logColors.matchHighlightFg,
                    )
                } else {
                    baseLine
                }
            }
        }
    }
}

@Composable
private fun WorkflowJobLogSearchBar(
    searchFieldState: TextFieldState,
    searchQuery: String,
    searchMatches: List<Int>,
    activeMatchIndex: Int,
    onSubmitSearch: () -> Unit,
    onClearSearch: () -> Unit,
    onPreviousMatch: () -> Unit,
    onNextMatch: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        LitHubSearchField(
            state = searchFieldState,
            placeholder = stringResource(R.string.repo_actions_search_logs_placeholder),
            compact = true,
            clearContentDescription = stringResource(R.string.repo_actions_clear_search_cd),
            onSearch = onSubmitSearch,
            onClear = onClearSearch,
            trailingContent = {
                if (searchFieldState.text.isNotEmpty() && searchQuery.isNotEmpty()) {
                    val matchCountText =
                        if (searchMatches.isEmpty()) "0 / 0" else "${activeMatchIndex + 1} / ${searchMatches.size}"
                    val matchColor =
                        if (searchMatches.isEmpty()) extended.coral else MaterialTheme.colorScheme.onSurfaceVariant
                    Text(
                        text = matchCountText,
                        style = LitHubMonoMetaTextStyle.tabularNumbers(),
                        color = matchColor,
                        maxLines = 1,
                        modifier = Modifier.padding(end = 6.dp),
                    )
                }
            },
            modifier = Modifier.weight(1f),
        )
        LitHubIconButton(onClick = onPreviousMatch, enabled = searchMatches.isNotEmpty()) {
            Icon(
                imageVector = LitHubIcons.KeyboardArrowUp,
                contentDescription = stringResource(R.string.repo_actions_previous_match_cd),
                modifier = Modifier.size(20.dp),
            )
        }
        LitHubIconButton(onClick = onNextMatch, enabled = searchMatches.isNotEmpty()) {
            Icon(
                imageVector = LitHubIcons.KeyboardArrowDown,
                contentDescription = stringResource(R.string.repo_actions_next_match_cd),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun WorkflowJobLogToolbar(
    parsedLog: ParsedJobLog,
    activeErrorIndex: Int,
    collapsedGroupIds: Set<Int>,
    showAllLines: Boolean,
    onJumpToNextError: () -> Unit,
    onToggleAllGroups: () -> Unit,
    onShowAllLines: () -> Unit,
) {
    val totalLines = parsedLog.totalLines
    val hasMoreLines = !showAllLines && totalLines > LOG_VIEWER_INITIAL_MAX_LINES
    val allGroupsCollapsed = parsedLog.groups.isNotEmpty() && collapsedGroupIds.size >= parsedLog.groups.size

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WorkflowJobErrorJumpChip(
            errorCount = parsedLog.errorLineIndices.size,
            activeErrorIndex = activeErrorIndex,
            onJumpToNextError = onJumpToNextError,
        )
        if (parsedLog.groups.isNotEmpty()) {
            val groupLabelRes =
                if (allGroupsCollapsed) R.string.repo_actions_expand_groups else R.string.repo_actions_collapse_groups
            LitHubFilterChip(
                selected = allGroupsCollapsed,
                onClick = onToggleAllGroups,
                label = {
                    Text(
                        text = stringResource(groupLabelRes),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                    )
                },
            )
        }
        if (hasMoreLines) {
            LitHubFilterChip(
                selected = false,
                onClick = onShowAllLines,
                label = {
                    Text(
                        text = pluralStringResource(R.plurals.repo_commits_show_all_lines, totalLines, totalLines),
                        style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                        maxLines = 1,
                    )
                },
            )
        }
    }
}

@Composable
private fun WorkflowJobErrorJumpChip(
    errorCount: Int,
    activeErrorIndex: Int,
    onJumpToNextError: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val hasErrors = errorCount > 0
    LitHubFilterChip(
        selected = activeErrorIndex >= 0 && hasErrors,
        enabled = hasErrors,
        onClick = onJumpToNextError,
        leadingIcon = {
            Icon(
                imageVector = LitHubIcons.ErrorOutline,
                contentDescription = null,
                tint = if (hasErrors) extended.coral else extended.textTertiary,
                modifier = Modifier.size(15.dp),
            )
        },
        label = {
            val labelText =
                when {
                    !hasErrors -> stringResource(R.string.repo_actions_jump_to_error)
                    activeErrorIndex >= 0 ->
                        stringResource(
                            R.string.repo_actions_jump_to_error_progress,
                            activeErrorIndex + 1,
                            errorCount,
                        )
                    else -> stringResource(R.string.repo_actions_jump_to_error_count, errorCount)
                }
            Text(text = labelText, style = MaterialTheme.typography.labelMedium.tabularNumbers(), maxLines = 1)
        },
    )
}

private const val LOG_ERROR_BG_ALPHA = 0.45f
private const val LOG_WARNING_BG_ALPHA = 0.4f
private const val LOG_GROUP_BG_DARK_ALPHA = 0.55f
private const val LOG_GROUP_BG_LIGHT_ALPHA = 0.7f
private const val LOG_SEARCH_DEBOUNCE_MS = 180L
private const val LOG_CANCELLATION_CHECK_MASK = 0xFF

private data class StyledLogDisplayData(
    val lines: List<AnnotatedString>,
    val backgrounds: List<Color>,
    val lineNumbers: List<Int>,
) {
    companion object {
        val EMPTY = StyledLogDisplayData(emptyList(), emptyList(), emptyList())
    }
}

internal data class LogToneColors(
    val foreground: Color,
    val background: Color,
)

internal data class LogRowColors(
    val defaultColor: Color,
    val timestampColor: Color,
    val error: LogToneColors,
    val warning: LogToneColors,
    val group: LogToneColors,
)

internal fun styleVisibleLogRowBase(
    row: VisibleLogRow,
    colors: LogRowColors,
    formatCollapsedLineCount: (Int) -> String = { "  ($it lines)" },
): Pair<AnnotatedString, Color> {
    val parsed = row.line
    val groupInfo = row.groupInfo
    val rowBackground =
        when {
            parsed.isError -> colors.error.background
            parsed.isWarning -> colors.warning.background
            groupInfo != null -> colors.group.background
            else -> Color.Transparent
        }

    val styled =
        buildAnnotatedString {
            if (parsed.timestampEndIndex > 0) {
                pushStyle(SpanStyle(color = colors.timestampColor))
                append(parsed.cleanLine.substring(0, parsed.timestampEndIndex))
                pop()
            }
            when {
                groupInfo != null -> {
                    val chevron = if (row.isGroupCollapsed) "▸ " else "▾ "
                    pushStyle(SpanStyle(color = colors.group.foreground, fontWeight = FontWeight.SemiBold))
                    append(chevron)
                    append(groupInfo.title)
                    pop()
                    if (row.isGroupCollapsed && groupInfo.childLineCount > 0) {
                        pushStyle(SpanStyle(color = colors.timestampColor))
                        append(formatCollapsedLineCount(groupInfo.childLineCount))
                        pop()
                    }
                }
                parsed.isError -> {
                    pushStyle(SpanStyle(color = colors.error.foreground))
                    append(parsed.content)
                    pop()
                }
                parsed.isWarning -> {
                    pushStyle(SpanStyle(color = colors.warning.foreground))
                    append(parsed.content)
                    pop()
                }
                else -> {
                    pushStyle(SpanStyle(color = colors.defaultColor))
                    append(parsed.content)
                    pop()
                }
            }
        }

    return styled to rowBackground
}

internal fun applySearchHighlights(
    base: AnnotatedString,
    searchQuery: String,
    highlightBg: Color,
    highlightFg: Color,
): AnnotatedString {
    val text = base.text
    var found =
        if (searchQuery.isEmpty() || text.isEmpty()) {
            -1
        } else {
            text.indexOf(searchQuery, startIndex = 0, ignoreCase = true)
        }
    if (found < 0) return base
    val highlightSpan =
        SpanStyle(
            background = highlightBg,
            color = highlightFg,
            fontWeight = FontWeight.SemiBold,
        )
    return buildAnnotatedString {
        append(base)
        while (found >= 0) {
            val end = found + searchQuery.length
            addStyle(highlightSpan, start = found, end = end)
            found = text.indexOf(searchQuery, startIndex = end, ignoreCase = true)
        }
    }
}

private fun isWorkflowFailure(conclusion: String?): Boolean =
    conclusion.equals("failure", ignoreCase = true) ||
        conclusion.equals("timed_out", ignoreCase = true) ||
        conclusion.equals("action_required", ignoreCase = true)

private fun formatWorkflowDuration(seconds: Long?): String? {
    if (seconds == null || seconds < 0L) return null
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    return when {
        hours > 0 -> "${hours}h ${minutes}m"
        minutes > 0 -> "${minutes}m ${secs}s"
        else -> "${secs}s"
    }
}

@Composable
private fun workflowRunStatusVisual(
    run: WorkflowRunItem,
): Triple<String, androidx.compose.ui.graphics.vector.ImageVector, Color> {
    val extended = LitHubTheme.extendedColors
    return when {
        run.conclusion == "cancelled" ->
            Triple(
                stringResource(R.string.repo_actions_status_cancelled),
                LitHubIcons.Schedule,
                MaterialTheme.colorScheme.onSurfaceVariant,
            )
        run.conclusion == "skipped" ->
            Triple(
                stringResource(R.string.repo_actions_status_skipped),
                LitHubIcons.Schedule,
                MaterialTheme.colorScheme.onSurfaceVariant,
            )
        run.status == CheckStatus.PASSING ->
            Triple(
                stringResource(R.string.repo_actions_status_passing),
                LitHubIcons.CheckCircle,
                extended.emerald,
            )
        run.status == CheckStatus.RUNNING ->
            Triple(
                stringResource(R.string.repo_actions_status_running),
                LitHubIcons.Sync,
                MaterialTheme.colorScheme.primary,
            )
        run.status == CheckStatus.FAILING ->
            Triple(
                stringResource(R.string.repo_actions_status_failing),
                LitHubIcons.ErrorOutline,
                extended.coral,
            )
        else ->
            Triple(
                stringResource(R.string.repo_actions_status_pending),
                LitHubIcons.Schedule,
                extended.amber,
            )
    }
}

@Composable
private fun workflowJobStatusVisual(
    status: String,
    conclusion: String?,
): Triple<String, androidx.compose.ui.graphics.vector.ImageVector, Color> {
    val extended = LitHubTheme.extendedColors
    return when {
        conclusion.equals("success", ignoreCase = true) ->
            Triple(
                stringResource(R.string.repo_actions_status_success),
                LitHubIcons.CheckCircle,
                extended.emerald,
            )
        isWorkflowFailure(conclusion) ->
            Triple(
                stringResource(R.string.repo_actions_status_failed),
                LitHubIcons.ErrorOutline,
                extended.coral,
            )
        conclusion.equals("cancelled", ignoreCase = true) ->
            Triple(
                stringResource(R.string.repo_actions_status_cancelled),
                LitHubIcons.Schedule,
                MaterialTheme.colorScheme.onSurfaceVariant,
            )
        conclusion.equals("skipped", ignoreCase = true) ->
            Triple(
                stringResource(R.string.repo_actions_status_skipped),
                LitHubIcons.Schedule,
                MaterialTheme.colorScheme.onSurfaceVariant,
            )
        conclusion.equals("neutral", ignoreCase = true) ->
            Triple(
                stringResource(R.string.repo_actions_status_neutral),
                LitHubIcons.Schedule,
                MaterialTheme.colorScheme.onSurfaceVariant,
            )
        conclusion.equals("stale", ignoreCase = true) ->
            Triple(
                stringResource(R.string.repo_actions_status_stale),
                LitHubIcons.Schedule,
                MaterialTheme.colorScheme.onSurfaceVariant,
            )
        status.equals("in_progress", ignoreCase = true) ->
            Triple(
                stringResource(R.string.repo_actions_status_in_progress),
                LitHubIcons.Sync,
                MaterialTheme.colorScheme.primary,
            )
        else ->
            Triple(
                stringResource(R.string.repo_actions_status_pending),
                LitHubIcons.Schedule,
                extended.amber,
            )
    }
}

internal fun isWorkflowRunActive(run: WorkflowRunItem): Boolean =
    run.status == CheckStatus.RUNNING ||
        (run.status == CheckStatus.PENDING && run.conclusion.isNullOrBlank())

internal fun isWorkflowRunFailed(run: WorkflowRunItem): Boolean =
    run.status == CheckStatus.FAILING ||
        run.conclusion?.lowercase(Locale.ROOT) in
        setOf(
            "failure",
            "timed_out",
            "startup_failure",
            "action_required",
        )

@Composable
private fun WorkflowRunActionMenuButton(
    run: WorkflowRunItem,
    isActionInProgress: Boolean,
    enabled: Boolean,
    onCancelRun: () -> Unit,
    onRerunAll: () -> Unit,
    onRerunFailedJobs: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val isActive = isWorkflowRunActive(run)
    val isFailed = isWorkflowRunFailed(run)

    Box {
        if (isActionInProgress) {
            Box(
                modifier = Modifier.size(40.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                )
            }
        } else {
            IconButton(
                onClick = { expanded = true },
                enabled = enabled,
            ) {
                Icon(
                    imageVector = LitHubIcons.MoreVert,
                    contentDescription = stringResource(R.string.repo_actions_run_actions_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        LitHubDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            if (isActive) {
                LitHubDropdownMenuItem(
                    text = stringResource(R.string.repo_actions_cancel_run),
                    leadingIcon = LitHubIcons.Close,
                    destructive = true,
                    onClick = {
                        expanded = false
                        onCancelRun()
                    },
                )
            } else {
                LitHubDropdownMenuItem(
                    text = stringResource(R.string.repo_actions_rerun_all_jobs),
                    leadingIcon = LitHubIcons.Sync,
                    onClick = {
                        expanded = false
                        onRerunAll()
                    },
                )
                if (isFailed) {
                    LitHubDropdownMenuItem(
                        text = stringResource(R.string.repo_actions_rerun_failed_jobs),
                        leadingIcon = LitHubIcons.PlayCircle,
                        onClick = {
                            expanded = false
                            onRerunFailedJobs()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DispatchWorkflowSheetContent(
    repoFullName: String,
    defaultBranch: String,
    activeBranch: String,
    workflows: List<WorkflowSummary>,
    isLoadingWorkflows: Boolean,
    workflowsError: GitHubError?,
    branches: List<RepoBranchItem>,
    isLoadingBranches: Boolean,
    inputsState: DispatchWorkflowInputsState,
    isSubmitting: Boolean,
    onRetryWorkflows: () -> Unit,
    onLoadWorkflowInputs: (workflowPath: String, ref: String) -> Unit,
    onViewWorkflowYaml: (String) -> Unit = {},
    onCancel: () -> Unit,
    onSubmit: (workflowId: Long, ref: String, inputs: Map<String, String>) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val branchNames =
        remember(branches, defaultBranch, activeBranch) {
            buildList {
                branches.forEach { add(it.name) }
                if (activeBranch.isNotBlank() && none { it == activeBranch }) add(activeBranch)
                if (defaultBranch.isNotBlank() && none { it == defaultBranch }) add(defaultBranch)
            }.distinct()
        }

    var selectedWorkflowId by remember { mutableStateOf(workflows.firstOrNull()?.id) }
    var selectedBranch by remember(activeBranch, defaultBranch) {
        mutableStateOf(activeBranch.ifBlank { defaultBranch })
    }

    LaunchedEffect(workflows) {
        if (selectedWorkflowId == null || workflows.none { it.id == selectedWorkflowId }) {
            selectedWorkflowId = workflows.firstOrNull()?.id
        }
    }

    val selectedWorkflow =
        remember(workflows, selectedWorkflowId) {
            workflows.firstOrNull { it.id == selectedWorkflowId }
        }
    val selectedWorkflowPath = selectedWorkflow?.path.orEmpty()

    LaunchedEffect(selectedWorkflowPath, selectedBranch) {
        onLoadWorkflowInputs(selectedWorkflowPath, selectedBranch)
    }

    var inputValues by remember(inputsState.workflowPath, inputsState.ref, inputsState.inputs) {
        mutableStateOf(WorkflowDispatchParser.initialValues(inputsState.inputs))
    }
    var validationErrors by remember(inputsState.workflowPath, inputsState.ref, inputsState.inputs) {
        mutableStateOf<Map<String, WorkflowDispatchInputError>>(emptyMap())
    }

    val canSubmit =
        selectedWorkflowId != null &&
            selectedBranch.isNotBlank() &&
            !isSubmitting &&
            !inputsState.isLoading

    LitHubFullScreenSheetScaffold(
        title = stringResource(R.string.repo_actions_run_workflow),
        subtitle = repoFullName,
        onBack = {
            if (!isSubmitting) onCancel()
        },
        backEnabled = !isSubmitting,
        navigationContentDescription = stringResource(R.string.repo_back_cd),
        navigationEnabled = !isSubmitting,
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FlatBranchPickerField(
                label = stringResource(R.string.repo_actions_dispatch_branch_label),
                selectedBranch = selectedBranch,
                branches = branchNames,
                isLoading = isLoadingBranches,
                enabled = !isSubmitting,
                onSelect = { selectedBranch = it },
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = stringResource(R.string.repo_actions_dispatch_workflow_header),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            when {
                isLoadingWorkflows && workflows.isEmpty() -> {
                    LitHubListSkeleton(itemCount = 3)
                }

                workflowsError != null && workflows.isEmpty() -> {
                    LitHubErrorState(
                        error = workflowsError,
                        onRetry = onRetryWorkflows,
                    )
                }

                workflows.isEmpty() -> {
                    LitHubEmptyState(
                        title = stringResource(R.string.repo_actions_no_workflows_title),
                        subtitle = stringResource(R.string.repo_actions_dispatch_no_workflows_subtitle),
                        icon = LitHubIcons.PlayCircle,
                    )
                }

                else -> {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(LitHubControlShape)
                                .border(
                                    width = 1.dp,
                                    color = extended.cardBorder,
                                    shape = LitHubControlShape,
                                ),
                    ) {
                        workflows.forEachIndexed { index, workflow ->
                            val isSelected = workflow.id == selectedWorkflowId
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !isSubmitting) { selectedWorkflowId = workflow.id }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = workflow.name.ifBlank { workflow.path },
                                        style =
                                            MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight =
                                                    if (isSelected) {
                                                        FontWeight.SemiBold
                                                    } else {
                                                        FontWeight.Medium
                                                    },
                                            ),
                                        color =
                                            if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (workflow.path.isNotBlank()) {
                                        Text(
                                            text = workflow.path,
                                            style = LitHubMonoMetaTextStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                if (workflow.path.isNotBlank()) {
                                    LitHubIconButton(
                                        onClick = { onViewWorkflowYaml(workflow.path) },
                                    ) {
                                        Icon(
                                            imageVector = LitHubIcons.Code,
                                            contentDescription = stringResource(R.string.repo_dispatch_view_yaml),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = LitHubIcons.Check,
                                        contentDescription =
                                            stringResource(DesignSystemR.string.designsystem_triage_selected_cd),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (selectedWorkflowPath.isNotBlank() && selectedBranch.isNotBlank()) {
                DispatchWorkflowInputsSection(
                    inputsState = inputsState,
                    values = inputValues,
                    validationErrors = validationErrors,
                    enabled = !isSubmitting,
                    onValueChange = { key, updated ->
                        inputValues = inputValues + (key to updated)
                        if (validationErrors.containsKey(key)) {
                            validationErrors = validationErrors - key
                        }
                    },
                    onRetry = { onLoadWorkflowInputs(selectedWorkflowPath, selectedBranch) },
                    onViewWorkflowYaml = { onViewWorkflowYaml(selectedWorkflowPath) },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = {
                        val workflowId = selectedWorkflowId ?: return@Button
                        val errors = WorkflowDispatchParser.validate(inputsState.inputs, inputValues)
                        if (errors.isNotEmpty()) {
                            validationErrors = errors
                            return@Button
                        }
                        validationErrors = emptyMap()
                        val payload =
                            WorkflowDispatchParser.buildDispatchPayload(
                                inputs = inputsState.inputs,
                                values = inputValues,
                            )
                        onSubmit(workflowId, selectedBranch, payload)
                    },
                    enabled = canSubmit,
                    shape = LitHubControlShape,
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(stringResource(R.string.repo_actions_run_workflow))
                }
            }
        }
    }
}

@Composable
private fun WorkflowRunRow(
    run: WorkflowRunItem,
    canManageActions: Boolean,
    isActionInProgress: Boolean,
    actionsEnabled: Boolean,
    onCancelRun: () -> Unit,
    onRerunAll: () -> Unit,
    onRerunFailedJobs: () -> Unit,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val (statusDescription, icon, iconTint) = workflowRunStatusVisual(run)

    val primaryTitle = run.displayTitle.ifBlank { run.name }
    val metaLine =
        buildList {
            if (run.name.isNotBlank() && !run.name.equals(primaryTitle, ignoreCase = true)) {
                add(run.name)
            }
            if (run.runNumber > 0) add("#${run.runNumber}")
            if (run.branch.isNotBlank()) add(run.branch)
            if (run.event.isNotBlank()) add(run.event.replace('_', ' '))
        }.joinToString(" · ")

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(
                    start = 16.dp,
                    end = if (canManageActions) 4.dp else 16.dp,
                    top = 13.dp,
                    bottom = 13.dp,
                ),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = statusDescription,
            tint = iconTint,
            modifier =
                Modifier
                    .padding(top = 2.dp)
                    .size(18.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = primaryTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (run.updatedAt.isNotBlank()) {
                    Text(
                        text = run.updatedAt,
                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                        color = extended.textTertiary,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            if (metaLine.isNotBlank()) {
                Text(
                    text = metaLine,
                    style = LitHubMonoMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (canManageActions) {
            WorkflowRunActionMenuButton(
                run = run,
                isActionInProgress = isActionInProgress,
                enabled = actionsEnabled,
                onCancelRun = onCancelRun,
                onRerunAll = onRerunAll,
                onRerunFailedJobs = onRerunFailedJobs,
            )
        }
    }
}
