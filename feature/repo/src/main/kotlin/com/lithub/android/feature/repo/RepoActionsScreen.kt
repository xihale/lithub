package com.lithub.android.feature.repo

import com.lithub.android.core.model.GitHubError

import com.lithub.android.core.designsystem.component.asString

import androidx.compose.ui.res.stringResource

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubFreePanCodeSurface
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.WorkflowArtifact
import com.lithub.android.core.model.WorkflowJobItem
import com.lithub.android.core.model.WorkflowRunItem
import com.lithub.android.core.model.WorkflowStepItem
import com.lithub.android.core.model.WorkflowSummary
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

// --- 6. Actions / Workflow Runs Sheet ---

private const val LOG_VIEWER_INITIAL_MAX_LINES = 1000
private val ANSI_ESCAPE_REGEX = Regex("\u001B\\[[;\\d]*[ -/]*[@-~]")
private val LOG_TIMESTAMP_REGEX = Regex("^(\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(?:\\.\\d+)?Z)(\\s+|$)")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RepoActionsScreen(
    repoFullName: String,
    defaultBranch: String,
    activeBranch: String,
    canManageActions: Boolean,
    state: RepoActionsSheetState,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit = {},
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
    onDispatchWorkflow: (workflowId: Long, ref: String) -> Unit,
    onViewWorkflowYaml: (String) -> Unit = {},
    onDownloadArtifact: (WorkflowArtifact) -> Unit = {},
    directRunId: Long? = null,
    onNavigateUp: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var wrapLogs by rememberSaveable { mutableStateOf(false) }
    var selectedActionsTab by rememberSaveable { mutableStateOf(0) } // 0 = Runs, 1 = Workflows

    val selectedRun = state.selectedRun
    val selectedJob = state.selectedJob

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            when {
                selectedJob != null -> {
                    val jobSubtitle = listOfNotNull(
                        formatWorkflowDuration(selectedJob.durationSeconds),
                        selectedJob.runnerName?.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                    val browserUrl = selectedJob.htmlUrl.ifBlank { selectedRun?.htmlUrl.orEmpty() }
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
                            IconButton(
                                onClick = { wrapLogs = !wrapLogs },
                                colors = if (wrapLogs) {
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
                                    contentDescription = if (wrapLogs) "Disable line wrap" else "Wrap lines",
                                )
                            }
                            if (!state.jobLogs.isNullOrEmpty()) {
                                IconButton(
                                    onClick = { onCopyLogs(state.jobLogs) },
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.ContentCopy,
                                        contentDescription = "Copy logs",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (browserUrl.isNotBlank()) {
                                IconButton(
                                    onClick = { onOpenUrl(browserUrl) },
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.OpenInNew,
                                        contentDescription = "Open in browser",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        },
                    )
                }

                selectedRun == null && directRunId != null -> {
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
                                text = "Workflow Run #$directRunId",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }

                selectedRun != null -> {
                    val runTitle = selectedRun.displayTitle.ifBlank { selectedRun.name }
                    val runSubtitle = listOfNotNull(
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
                                    isActionInProgress = state.isPerformingRunAction &&
                                        state.activeRunActionId == selectedRun.id,
                                    enabled = !state.isPerformingRunAction,
                                    onCancelRun = { onCancelRun(selectedRun) },
                                    onRerunAll = { onRerunAll(selectedRun) },
                                    onRerunFailedJobs = { onRerunFailedJobs(selectedRun) },
                                )
                            }
                            if (selectedRun.htmlUrl.isNotBlank()) {
                                IconButton(onClick = { onOpenUrl(selectedRun.htmlUrl) }) {
                                    Icon(
                                        imageVector = LitHubIcons.OpenInNew,
                                        contentDescription = "Open in browser",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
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
                                    text = "Actions",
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
                                    colors = ButtonDefaults.filledTonalButtonColors(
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
                                        text = "Run workflow",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        },
                    )
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                selectedJob != null -> {
                    val browserUrl = selectedJob.htmlUrl.ifBlank { selectedRun?.htmlUrl.orEmpty() }
                    when {
                        state.isLoadingLogs && state.jobLogs == null -> LitHubListSkeleton(itemCount = 8)
                        state.logsError != null && state.jobLogs == null -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LitHubErrorState(
                                    error = state.logsError,
                                    onRetry = onRetryJobLogs,
                                )
                                if (browserUrl.isNotBlank()) {
                                    TextButton(onClick = { onOpenUrl(browserUrl) }) {
                                        Icon(
                                            imageVector = LitHubIcons.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Open in browser",
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                }
                            }
                        }
                        state.jobLogs.isNullOrBlank() -> Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                        ) {
                            LitHubEmptyState(
                                title = "No logs available",
                                subtitle = "This job has no log output to display.",
                                icon = LitHubIcons.Description,
                            )
                        }
                        else -> {
                            WorkflowJobLogsViewer(
                                logs = state.jobLogs,
                                wrapLines = wrapLogs,
                                modifier = Modifier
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
                    val matchedWorkflowPath = remember(selectedRun.name, state.workflows) {
                        state.workflows.firstOrNull {
                            it.name.equals(selectedRun.name, ignoreCase = true)
                        }?.path?.takeIf { it.isNotBlank() }
                    }
                    WorkflowRunDetailContent(
                        run = selectedRun,
                        jobs = state.jobs,
                        isLoading = state.isLoadingJobs,
                        errorMessage = state.jobsError,
                        artifacts = state.artifacts,
                        isLoadingArtifacts = state.isLoadingArtifacts,
                        artifactsError = state.artifactsError,
                        downloadingArtifactId = state.downloadingArtifactId,
                        workflowPath = matchedWorkflowPath,
                        canManageActions = canManageActions,
                        isPerformingRunAction = state.isPerformingRunAction &&
                            state.activeRunActionId == selectedRun.id,
                        navBarBottom = navBarBottom,
                        onRetry = onRetryJobs,
                        onOpenJobLogs = onOpenJobLogs,
                        onOpenUrl = onOpenUrl,
                        onCancelRun = { onCancelRun(selectedRun) },
                        onRerunAll = { onRerunAll(selectedRun) },
                        onRerunFailedJobs = { onRerunFailedJobs(selectedRun) },
                        onViewWorkflowYaml = onViewWorkflowYaml,
                        onDownloadArtifact = onDownloadArtifact,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                }

                else -> {
                    RepoSegmentedControl(
                        options = listOf(
                            "Runs",
                            if (state.workflows.isNotEmpty()) "Workflows (${state.workflows.size})" else "Workflows",
                        ),
                        selectedIndex = selectedActionsTab,
                        onSelect = { selectedActionsTab = it },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )

                    if (selectedActionsTab == 1) {
                        when {
                            state.isLoadingWorkflows && state.workflows.isEmpty() -> LitHubListSkeleton(itemCount = 5)
                            state.workflowsError != null && state.workflows.isEmpty() -> Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                            ) {
                                LitHubErrorState(
                                    error = state.workflowsError,
                                    onRetry = onRetryWorkflows,
                                )
                            }
                            state.workflows.isEmpty() -> Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                            ) {
                                LitHubEmptyState(
                                    title = "No workflows found",
                                    subtitle = "Workflow YAML files under .github/workflows will appear here.",
                                    icon = LitHubIcons.Code,
                                )
                            }
                            else -> {
                                LazyColumn(
                                    modifier = Modifier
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
                        when {
                            state.isLoading && state.runs.isEmpty() -> LitHubListSkeleton(itemCount = 7)
                            state.errorMessage != null && state.runs.isEmpty() -> Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                            ) {
                                LitHubErrorState(
                                    error = state.errorMessage,
                                    onRetry = onRetry,
                                )
                            }
                            state.runs.isEmpty() -> Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                            ) {
                                LitHubEmptyState(
                                    title = "No workflow runs",
                                    subtitle = "GitHub Actions workflow runs for this repository will appear here.",
                                    icon = LitHubIcons.PlayCircle,
                                )
                            }
                            else -> {
                                val runsListState = rememberLazyListState()
                                LaunchedEffect(
                                    runsListState,
                                    state.runs.size,
                                    state.hasMore,
                                    state.isLoading,
                                    state.isLoadingMore,
                                ) {
                                    if (!state.hasMore || state.isLoading || state.isLoadingMore || state.runs.isEmpty()) {
                                        return@LaunchedEffect
                                    }
                                    snapshotFlow {
                                        val lastVisible = runsListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                                        lastVisible >= (state.runs.size - 4).coerceAtLeast(0)
                                    }
                                        .distinctUntilChanged()
                                        .collect { nearBottom ->
                                            if (nearBottom) {
                                                onLoadMore()
                                            }
                                        }
                                }
                                LazyColumn(
                                    state = runsListState,
                                    modifier = Modifier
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
                                            isActionInProgress = state.isPerformingRunAction &&
                                                state.activeRunActionId == run.id,
                                            actionsEnabled = !state.isPerformingRunAction,
                                            onCancelRun = { onCancelRun(run) },
                                            onRerunAll = { onRerunAll(run) },
                                            onRerunFailedJobs = { onRerunFailedJobs(run) },
                                            onClick = { onOpenRun(run) },
                                        )
                                        if (index < state.runs.lastIndex) {
                                            LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                                        }
                                    }
                                    if (state.isLoadingMore) {
                                        item(key = "runs_loading_more") {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(16.dp),
                                                        strokeWidth = 2.dp,
                                                    )
                                                    Text(
                                                        text = "Loading more…",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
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
            isSubmitting = state.isDispatchingWorkflow,
            onRetryWorkflows = onRetryWorkflows,
            onViewWorkflowYaml = onViewWorkflowYaml,
            onCancel = { if (!state.isDispatchingWorkflow) onDismissDispatchSheet() },
            onSubmit = onDispatchWorkflow,
        )
    }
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
) {
    val extended = LitHubTheme.extendedColors
    val (runStatusDesc, runStatusIcon, runStatusTint) = workflowRunStatusVisual(run)
    val metaStrip = remember(run) {
        buildList {
            if (run.branch.isNotBlank()) add(run.branch)
            if (run.event.isNotBlank()) add(run.event.replace('_', ' '))
            if (run.actorLogin.isNotBlank()) add(run.actorLogin)
            if (run.updatedAt.isNotBlank()) add(run.updatedAt)
        }.joinToString(" · ")
    }

    var expandedJobIds by remember(run.id, jobs) {
        mutableStateOf(
            if (jobs.size <= 2) {
                jobs.map { it.id }.toSet()
            } else {
                jobs.filter { isWorkflowFailure(it.status, it.conclusion) }
                    .map { it.id }
                    .toSet()
            },
        )
    }

    Column(modifier = modifier) {
        if (metaStrip.isNotBlank()) {
            Row(
                modifier = Modifier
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

        if (canManageActions || !workflowPath.isNullOrBlank()) {
            val isActive = isWorkflowRunActive(run)
            val isFailed = isWorkflowRunFailed(run)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (canManageActions) {
                    if (isPerformingRunAction) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                    if (isActive) {
                        TextButton(
                            onClick = onCancelRun,
                            enabled = !isPerformingRunAction,
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                        ) {
                            Icon(
                                imageVector = LitHubIcons.Close,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Cancel run",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    } else {
                        TextButton(
                            onClick = onRerunAll,
                            enabled = !isPerformingRunAction,
                        ) {
                            Icon(
                                imageVector = LitHubIcons.Sync,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Re-run all jobs",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        if (isFailed) {
                            TextButton(
                                onClick = onRerunFailedJobs,
                                enabled = !isPerformingRunAction,
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.PlayCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Re-run failed jobs",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
                if (!workflowPath.isNullOrBlank()) {
                    TextButton(
                        onClick = { onViewWorkflowYaml(workflowPath) },
                    ) {
                        Icon(
                            imageVector = LitHubIcons.Code,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "View YAML",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }

        when {
            isLoading && jobs.isEmpty() -> LitHubListSkeleton(itemCount = 6)
            errorMessage != null && jobs.isEmpty() -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LitHubErrorState(
                    error = errorMessage,
                    onRetry = onRetry,
                )
                if (run.htmlUrl.isNotBlank()) {
                    TextButton(onClick = { onOpenUrl(run.htmlUrl) }) {
                        Icon(
                            imageVector = LitHubIcons.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Open in browser",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
            jobs.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                LitHubEmptyState(
                    title = "No jobs found",
                    subtitle = "This workflow run has no jobs yet.",
                    icon = LitHubIcons.PlayCircle,
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = navBarBottom + 20.dp),
                ) {
                    itemsIndexed(
                        items = jobs,
                        key = { _, job -> job.id },
                        contentType = { _, _ -> "workflow_job" },
                    ) { index, job ->
                        val isExpanded = job.id in expandedJobIds
                        WorkflowJobSection(
                            job = job,
                            isExpanded = isExpanded,
                            onToggleExpand = {
                                expandedJobIds = if (isExpanded) {
                                    expandedJobIds - job.id
                                } else {
                                    expandedJobIds + job.id
                                }
                            },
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
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = if (artifacts.isNotEmpty()) "ARTIFACTS (${artifacts.size})" else "ARTIFACTS",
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
                        text = "Loading artifacts…",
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(LitHubControlShape)
                        .background(extended.surfaceInset),
                ) {
                    artifacts.forEachIndexed { index, artifact ->
                        val isDownloading = downloadingArtifactId == artifact.id
                        val canDownload = !artifact.expired && downloadingArtifactId == null
                        Row(
                            modifier = Modifier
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
                                    contentDescription = "Download ${artifact.name}",
                                    tint = if (artifact.expired) {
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
                                    color = if (artifact.expired) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val meta = listOfNotNull(
                                    artifact.sizeInBytes.takeIf { it > 0L }?.let {
                                        Formatter.formatShortFileSize(context, it)
                                    },
                                    if (artifact.expired) "Expired" else "ZIP archive",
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
    onViewYaml: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = workflow.path.isNotBlank(), onClick = onViewYaml)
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
                    text = "View YAML",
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
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clickable(
                    onClick = if (hasSteps) onToggleExpand else onOpenLogs,
                )
                .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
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
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
                    .clip(LitHubControlShape)
                    .clickable(onClick = onOpenLogs)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Logs",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (hasSteps) {
                Icon(
                    imageVector = LitHubIcons.KeyboardArrowDown,
                    contentDescription = if (isExpanded) "Collapse steps" else "Expand steps",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(if (isExpanded) 180f else 0f),
                )
            }
        }

        if (isExpanded && hasSteps) {
            Column(
                modifier = Modifier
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
    val isMuted = step.conclusion.equals("skipped", ignoreCase = true) ||
        step.conclusion.equals("cancelled", ignoreCase = true)

    Row(
        modifier = Modifier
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
private fun WorkflowJobLogsViewer(
    logs: String,
    wrapLines: Boolean,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val allLines by produceState(
        initialValue = emptyList<String>(),
        logs,
    ) {
        value = withContext(Dispatchers.Default) {
            val raw = logs.replace("\r\n", "\n").replace("\r", "\n").split("\n")
            if (raw.size > 1 && raw.last().isEmpty()) raw.dropLast(1) else raw
        }
    }
    var showAllLines by remember(logs) { mutableStateOf(false) }

    val totalLines = allLines.size
    val hasMoreLines = !showAllLines && totalLines > LOG_VIEWER_INITIAL_MAX_LINES
    val visibleLines = remember(allLines, showAllLines) {
        if (showAllLines || totalLines <= LOG_VIEWER_INITIAL_MAX_LINES) {
            allLines
        } else {
            allLines.take(LOG_VIEWER_INITIAL_MAX_LINES)
        }
    }

    val defaultColor = MaterialTheme.colorScheme.onSurface
    val timestampColor = extended.textTertiary
    val errorColor = extended.coral
    val errorBgColor = extended.coralContainer.copy(alpha = 0.45f)
    val warningColor = extended.amber
    val warningBgColor = extended.amberContainer.copy(alpha = 0.4f)
    val groupColor = MaterialTheme.colorScheme.primary

    val plainLines = remember(visibleLines) { visibleLines.map(::AnnotatedString) }
    val styledState by produceState(
        initialValue = plainLines to emptyList<Color>(),
        visibleLines,
        defaultColor,
        timestampColor,
        errorColor,
        errorBgColor,
        warningColor,
        warningBgColor,
        groupColor,
    ) {
        value = plainLines to emptyList()
        if (visibleLines.isEmpty()) return@produceState
        value = withContext(Dispatchers.Default) {
            val lines = ArrayList<AnnotatedString>(visibleLines.size)
            val backgrounds = ArrayList<Color>(visibleLines.size)
            visibleLines.forEach { rawLine ->
                val (styled, bg) = styleLogLineWithBackground(
                    rawLine = rawLine,
                    defaultColor = defaultColor,
                    timestampColor = timestampColor,
                    errorColor = errorColor,
                    errorBgColor = errorBgColor,
                    warningColor = warningColor,
                    warningBgColor = warningBgColor,
                    groupColor = groupColor,
                )
                lines.add(styled)
                backgrounds.add(bg)
            }
            lines to backgrounds
        }
    }
    val (styledLogLines, logLineBackgrounds) = styledState

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(extended.codeWell),
    ) {
        if (hasMoreLines) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(extended.codeWell)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Showing first $LOG_VIEWER_INITIAL_MAX_LINES of $totalLines lines",
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = { showAllLines = true },
                    shape = LitHubControlShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "Show all $totalLines lines",
                        style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                    )
                }
            }
        }

        LitHubFreePanCodeSurface(
            lines = styledLogLines,
            wrapLines = wrapLines,
            lineBackgrounds = logLineBackgrounds,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(bottom = navBarBottom),
        )
    }
}

private fun styleLogLineWithBackground(
    rawLine: String,
    defaultColor: Color,
    timestampColor: Color,
    errorColor: Color,
    errorBgColor: Color,
    warningColor: Color,
    warningBgColor: Color,
    groupColor: Color,
): Pair<AnnotatedString, Color> {
    val cleanLine = ANSI_ESCAPE_REGEX.replace(rawLine, "").replace("\t", "    ")
    val tsMatch = LOG_TIMESTAMP_REGEX.find(cleanLine)
    val content = if (tsMatch != null) {
        cleanLine.substring(tsMatch.range.last + 1)
    } else {
        cleanLine
    }

    val isError = content.contains("##[error]", ignoreCase = true) ||
        content.contains("Error:", ignoreCase = true) ||
        content.contains("FAILED") ||
        content.contains("FAILURE:", ignoreCase = true)
    val isWarning = !isError && (
        content.contains("##[warning]", ignoreCase = true) ||
            content.contains("Warning:", ignoreCase = true) ||
            content.contains("WARN:", ignoreCase = true)
        )
    val isGroup = !isError && !isWarning && (
        content.startsWith("##[group]") || content.startsWith("##[endgroup]")
        )

    val rowBackground = when {
        isError -> errorBgColor
        isWarning -> warningBgColor
        else -> Color.Transparent
    }

    val styled = buildAnnotatedString {
        if (tsMatch != null) {
            val tsEnd = tsMatch.range.last + 1
            pushStyle(SpanStyle(color = timestampColor))
            append(cleanLine.substring(0, tsEnd))
            pop()
        }
        when {
            isError -> {
                pushStyle(SpanStyle(color = errorColor))
                append(content)
                pop()
            }
            isWarning -> {
                pushStyle(SpanStyle(color = warningColor))
                append(content)
                pop()
            }
            isGroup -> {
                pushStyle(SpanStyle(color = groupColor, fontWeight = FontWeight.Medium))
                append(content)
                pop()
            }
            else -> {
                pushStyle(SpanStyle(color = defaultColor))
                append(content)
                pop()
            }
        }
    }

    return styled to rowBackground
}

private fun isWorkflowFailure(status: String, conclusion: String?): Boolean =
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
        run.conclusion == "cancelled" -> Triple(
            "Cancelled",
            LitHubIcons.Schedule,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        run.conclusion == "skipped" -> Triple(
            "Skipped",
            LitHubIcons.Schedule,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        run.status == CheckStatus.PASSING -> Triple(
            "Passing",
            LitHubIcons.CheckCircle,
            extended.emerald,
        )
        run.status == CheckStatus.RUNNING -> Triple(
            "Running",
            LitHubIcons.Sync,
            MaterialTheme.colorScheme.primary,
        )
        run.status == CheckStatus.FAILING -> Triple(
            "Failing",
            LitHubIcons.ErrorOutline,
            extended.coral,
        )
        else -> Triple(
            "Pending",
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
        conclusion.equals("success", ignoreCase = true) -> Triple(
            "Success",
            LitHubIcons.CheckCircle,
            extended.emerald,
        )
        isWorkflowFailure(status, conclusion) -> Triple(
            "Failed",
            LitHubIcons.ErrorOutline,
            extended.coral,
        )
        conclusion.equals("cancelled", ignoreCase = true) ||
            conclusion.equals("skipped", ignoreCase = true) ||
            conclusion.equals("neutral", ignoreCase = true) ||
            conclusion.equals("stale", ignoreCase = true) -> Triple(
            conclusion.orEmpty().replaceFirstChar { it.titlecase(LocalLocale.current.platformLocale) },
            LitHubIcons.Schedule,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        status.equals("in_progress", ignoreCase = true) -> Triple(
            "In progress",
            LitHubIcons.Sync,
            MaterialTheme.colorScheme.primary,
        )
        else -> Triple(
            "Pending",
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
        run.conclusion?.lowercase(Locale.ROOT) in setOf(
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
                    contentDescription = "Workflow run actions",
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
                    text = "Cancel run",
                    leadingIcon = LitHubIcons.Close,
                    destructive = true,
                    onClick = {
                        expanded = false
                        onCancelRun()
                    },
                )
            } else {
                LitHubDropdownMenuItem(
                    text = "Re-run all jobs",
                    leadingIcon = LitHubIcons.Sync,
                    onClick = {
                        expanded = false
                        onRerunAll()
                    },
                )
                if (isFailed) {
                    LitHubDropdownMenuItem(
                        text = "Re-run failed jobs",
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

@OptIn(ExperimentalMaterial3Api::class)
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
    isSubmitting: Boolean,
    onRetryWorkflows: () -> Unit,
    onViewWorkflowYaml: (String) -> Unit = {},
    onCancel: () -> Unit,
    onSubmit: (workflowId: Long, ref: String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val branchNames = remember(branches, defaultBranch, activeBranch) {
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

    val canSubmit = selectedWorkflowId != null && selectedBranch.isNotBlank() && !isSubmitting

    LitHubPredictiveBackContainer(
        enabled = !isSubmitting,
        onBack = {
            if (!isSubmitting) onCancel()
        },
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LitHubTopAppBar(
                        modifier = Modifier.statusBarsPadding(),
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        navigationIcon = {
                            IconButton(
                                onClick = onCancel,
                                enabled = !isSubmitting,
                            ) {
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
                                    text = "Run workflow",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = repoFullName,
                                    style = LitHubMonoMetaTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        },
                    )
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {

        FlatBranchPickerField(
            label = "Use workflow from branch",
            selectedBranch = selectedBranch,
            branches = branchNames,
            isLoading = isLoadingBranches,
            enabled = !isSubmitting,
            onSelect = { selectedBranch = it },
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            text = "WORKFLOW",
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
                    title = "No workflows found",
                    subtitle = "Add a workflow with workflow_dispatch to run it manually.",
                    icon = LitHubIcons.PlayCircle,
                )
            }

            else -> {
                Column(
                    modifier = Modifier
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
                            modifier = Modifier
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
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = if (isSelected) {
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
                                IconButton(
                                    onClick = { onViewWorkflowYaml(workflow.path) },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.Code,
                                        contentDescription = "View YAML",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = LitHubIcons.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = {
                    val workflowId = selectedWorkflowId ?: return@Button
                    onSubmit(workflowId, selectedBranch)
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
                Text("Run workflow")
            }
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
    val metaLine = buildList {
        if (run.name.isNotBlank() && !run.name.equals(primaryTitle, ignoreCase = true)) {
            add(run.name)
        }
        if (run.runNumber > 0) add("#${run.runNumber}")
        if (run.branch.isNotBlank()) add(run.branch)
        if (run.event.isNotBlank()) add(run.event.replace('_', ' '))
    }.joinToString(" · ")

    Row(
        modifier = Modifier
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
            modifier = Modifier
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

