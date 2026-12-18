package com.lithub.android.feature.repo

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubLanguageDot
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.component.formatCompactCount
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.component.litHubMarkdownItems
import com.lithub.android.core.designsystem.component.rememberParsedMarkdown
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.WorkflowRunItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val DefaultOpenUrl: (String) -> Unit = {}

private enum class RepoActiveSubpage {
    NONE,
    CODE,
    ISSUES,
    PULL_REQUESTS,
    COMMITS,
    ACTIONS,
    RELEASES,
    PEOPLE,
}

@Composable
fun RepoScreen(
    owner: String,
    name: String,
    onBack: () -> Unit = {},
    onOpenPr: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    onOpenCode: (repoFullName: String, path: String) -> Unit = { _, _ -> },
    onUserClick: (String) -> Unit = {},
    onIssueClick: (owner: String, repo: String, number: Int) -> Unit = { _, _, _ -> },
    onOpenUrl: (String) -> Unit = DefaultOpenUrl,
    modifier: Modifier = Modifier,
    viewModel: RepoViewModel = hiltViewModel(),
) {
    RepoOverviewScreen(
        owner = owner,
        name = name,
        onBack = onBack,
        onOpenPr = onOpenPr,
        onOpenCode = onOpenCode,
        onUserClick = onUserClick,
        onIssueClick = onIssueClick,
        onOpenUrl = onOpenUrl,
        modifier = modifier,
        viewModel = viewModel,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RepoOverviewScreen(
    owner: String,
    name: String,
    onBack: () -> Unit = {},
    onOpenPr: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    onOpenCode: (repoFullName: String, path: String) -> Unit = { _, _ -> },
    onUserClick: (String) -> Unit = {},
    onIssueClick: (owner: String, repo: String, number: Int) -> Unit = { _, _, _ -> },
    onOpenUrl: (String) -> Unit = DefaultOpenUrl,
    modifier: Modifier = Modifier,
    viewModel: RepoViewModel = hiltViewModel(),
) {
    LaunchedEffect(owner, name) {
        viewModel.loadRepo(owner, name)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    val openUrl: (String) -> Unit = remember(onOpenUrl, context, uriHandler) {
        { rawUrl ->
            val trimmed = rawUrl.trim()
            if (trimmed.isNotEmpty() && !trimmed.startsWith("#")) {
                when {
                    trimmed.startsWith("mailto:", ignoreCase = true) -> {
                        if (onOpenUrl === DefaultOpenUrl) {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse(trimmed)))
                            }
                        } else {
                            onOpenUrl(trimmed)
                        }
                    }
                    trimmed.startsWith("http://", ignoreCase = true) ||
                        trimmed.startsWith("https://", ignoreCase = true) -> {
                        if (onOpenUrl === DefaultOpenUrl) {
                            runCatching { uriHandler.openUri(trimmed) }
                        } else {
                            onOpenUrl(trimmed)
                        }
                    }
                    !trimmed.contains("://") && !trimmed.contains(":") -> {
                        val normalized = "https://$trimmed"
                        if (onOpenUrl === DefaultOpenUrl) {
                            runCatching { uriHandler.openUri(normalized) }
                        } else {
                            onOpenUrl(normalized)
                        }
                    }
                }
            }
        }
    }

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showForkDialog by remember { mutableStateOf(false) }

    val repo = uiState.repo
    val resolvedOwner = repo?.owner ?: owner
    val resolvedName = repo?.name ?: name
    val repoUrl = "https://github.com/$resolvedOwner/$resolvedName"

    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val activeSubpage = when {
        uiState.codeBrowser.isOpen && repo != null -> RepoActiveSubpage.CODE
        uiState.issuesSheet.isOpen && repo != null -> RepoActiveSubpage.ISSUES
        uiState.pullRequestsSheet.isOpen && repo != null -> RepoActiveSubpage.PULL_REQUESTS
        uiState.commitsSheet.isOpen -> RepoActiveSubpage.COMMITS
        uiState.actionsSheet.isOpen -> RepoActiveSubpage.ACTIONS
        uiState.releasesSheet.isOpen -> RepoActiveSubpage.RELEASES
        uiState.peopleSheet.isOpen -> RepoActiveSubpage.PEOPLE
        else -> RepoActiveSubpage.NONE
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = resolvedName.ifBlank { "Repository" },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = LitHubIcons.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(repoUrl))
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Copied $repoUrl")
                            }
                        },
                    ) {
                        Icon(
                            imageVector = LitHubIcons.Share,
                            contentDescription = "Copy repository URL",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(
                                imageVector = LitHubIcons.MoreVert,
                                contentDescription = "More options",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Open on GitHub") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = LitHubIcons.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    openUrl(repoUrl)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Copy clone URL") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = LitHubIcons.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    val cloneUrl = "$repoUrl.git"
                                    clipboardManager.setText(AnnotatedString(cloneUrl))
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Copied $cloneUrl")
                                    }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Refresh") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = LitHubIcons.Sync,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.refresh()
                                },
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding()),
        ) {
            when {
                uiState.isLoading && repo == null -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = 8.dp,
                            bottom = navBarBottom + 24.dp,
                        ),
                    ) {
                        item(key = "hero_skeleton") {
                            LitHubListSkeleton(itemCount = 2)
                        }
                        item(key = "nav_skeleton") {
                            LitHubListSkeleton(itemCount = 5)
                        }
                    }
                }

                repo == null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        LitHubErrorState(
                            title = "Repository unavailable",
                            message = uiState.errorMessage ?: "Could not load $owner/$name.",
                            onRetry = viewModel::refresh,
                        )
                    }
                }

                else -> {
                    val baseRawImageUrl = remember(repo.owner, repo.name, uiState.activeBranch) {
                        "https://raw.githubusercontent.com/${repo.owner}/${repo.name}/${uiState.activeBranch}/"
                    }
                    val baseWebUrl = remember(repo.owner, repo.name, uiState.activeBranch) {
                        "https://github.com/${repo.owner}/${repo.name}/blob/${uiState.activeBranch}/"
                    }
                    val readmeBlocks = rememberParsedMarkdown(
                        markdown = uiState.effectiveReadme,
                        baseRawImageUrl = baseRawImageUrl,
                        baseWebUrl = baseWebUrl,
                    )

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            bottom = navBarBottom + 24.dp,
                        ),
                    ) {
                        item(key = "repo_hero", contentType = "repo_hero") {
                            RepoHeroCard(
                                repo = repo,
                                activeBranch = uiState.activeBranch,
                                licenseName = uiState.effectiveLicenseName,
                                isWatching = uiState.isWatching,
                                isTogglingWatch = uiState.isTogglingWatch,
                                isForking = uiState.isForking,
                                hasForked = uiState.hasForked,
                                effectiveForksCount = uiState.effectiveForksCount,
                                onUserClick = { onUserClick(repo.owner) },
                                onOpenHomepage = { url -> openUrl(url) },
                                onOpenBranchSwitcher = viewModel::openBranchSheet,
                                onToggleStar = {
                                    val nextStarred = !repo.isStarred
                                    viewModel.toggleStar()
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            if (nextStarred) "Starred ${repo.fullName}" else "Removed star from ${repo.fullName}",
                                        )
                                    }
                                },
                                onToggleWatch = {
                                    viewModel.toggleWatch { result ->
                                        coroutineScope.launch {
                                            result.onSuccess { watching ->
                                                snackbarHostState.showSnackbar(
                                                    if (watching) "Watching ${repo.fullName}" else "Stopped watching ${repo.fullName}",
                                                )
                                            }.onFailure { error ->
                                                snackbarHostState.showSnackbar(
                                                    GitHubErrorFormatter.format(error),
                                                )
                                            }
                                        }
                                    }
                                },
                                onForkClick = { showForkDialog = true },
                            )
                        }

                        item(key = "repo_nav", contentType = "repo_nav") {
                            RepoNavigationCard(
                                repo = repo,
                                activeBranch = uiState.activeBranch,
                                openPrsCount = uiState.effectiveOpenPrsCount,
                                workflowRuns = uiState.workflowRuns,
                                onCodeClick = { viewModel.openCodeBrowser() },
                                onIssuesClick = viewModel::openIssuesSheet,
                                onPullRequestsClick = viewModel::openPullRequestsSheet,
                                onCommitsClick = viewModel::openCommitsSheet,
                                onActionsClick = viewModel::openActionsSheet,
                                onReleasesClick = viewModel::openReleasesSheet,
                                onPeopleClick = { viewModel.openPeopleSheet(0) },
                            )
                        }

                        item(key = "repo_readme_header", contentType = "readme_header") {
                            RepoReadmeHeader(
                                activeBranch = uiState.activeBranch,
                                isLoading = uiState.isLoadingReadme,
                                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                            )
                        }

                        if (readmeBlocks.isNotEmpty()) {
                            litHubMarkdownItems(
                                blocks = readmeBlocks,
                                keyPrefix = "readme",
                                onLinkClick = openUrl,
                                onUserClick = onUserClick,
                                baseRawImageUrl = baseRawImageUrl,
                                baseWebUrl = baseWebUrl,
                                contentPadding = PaddingValues(horizontal = 16.dp),
                            )
                        } else if (!uiState.isLoadingReadme && repo.readmeError != null) {
                            item(key = "repo_readme_error", contentType = "readme_error") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "Couldn't load README",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = repo.readmeError.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    TextButton(onClick = viewModel::refresh) {
                                        Text("Retry")
                                    }
                                }
                            }
                        } else if (!uiState.isLoadingReadme && uiState.effectiveReadme.isBlank()) {
                            item(key = "repo_readme_empty", contentType = "readme_empty") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "No README.md",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "No README file was found on ${uiState.activeBranch}.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LitHubTheme.extendedColors.textTertiary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // --- Fork Confirmation Dialog ---
    if (showForkDialog && repo != null) {
        AlertDialog(
            onDismissRequest = { if (!uiState.isForking) showForkDialog = false },
            title = { Text("Fork ${repo.name}?") },
            text = {
                Text(
                    text = "Create a personal fork of ${repo.fullName} under your GitHub account.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    enabled = !uiState.isForking,
                    onClick = {
                        showForkDialog = false
                        viewModel.forkRepo { result ->
                            coroutineScope.launch {
                                result.onSuccess { forked ->
                                    val action = snackbarHostState.showSnackbar(
                                        message = "Forked to ${forked.fullName}",
                                        actionLabel = "Open",
                                        duration = SnackbarDuration.Long,
                                    )
                                    if (action == SnackbarResult.ActionPerformed) {
                                        viewModel.loadRepo(forked.owner, forked.name)
                                    }
                                }.onFailure { error ->
                                    snackbarHostState.showSnackbar(
                                        GitHubErrorFormatter.format(error),
                                    )
                                }
                            }
                        }
                    },
                ) {
                    Text("Fork")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !uiState.isForking,
                    onClick = { showForkDialog = false },
                ) {
                    Text("Cancel")
                }
            },
        )
    }

        // --- Full-Screen Subpages (preserved above Repo Overview) ---
        AnimatedContent(
            targetState = activeSubpage,
            transitionSpec = {
                fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(150))
            },
            label = "repo_subpage_transition",
        ) { subpage ->
            when (subpage) {
                RepoActiveSubpage.NONE -> Unit

                RepoActiveSubpage.CODE -> if (repo != null) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        CodeBrowserScreen(
                            owner = repo.owner,
                            repoName = repo.name,
                            branch = uiState.activeBranch,
                            browserState = uiState.codeBrowser,
                            onNavigateUp = viewModel::navigateUpInCodeBrowser,
                            onNavigateToPath = viewModel::loadDirectory,
                            onOpenItem = viewModel::openContentItem,
                            onRetry = viewModel::retryCodeBrowser,
                            onCopyFile = { content ->
                                clipboardManager.setText(AnnotatedString(content))
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Copied file contents")
                                }
                            },
                            onOpenInBrowser = openUrl,
                        )
                    }
                }

                RepoActiveSubpage.ISSUES -> if (repo != null) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        RepoIssuesScreen(
                            owner = repo.owner,
                            repoName = repo.name,
                            state = uiState.issuesSheet,
                            onSelectFilter = viewModel::setIssuesFilter,
                            onRetry = { viewModel.loadIssues() },
                            onOpenIssue = { issueNumber ->
                                viewModel.dismissIssuesSheet()
                                onIssueClick(repo.owner, repo.name, issueNumber)
                            },
                            onOpenComposer = viewModel::openIssueComposer,
                            onDismissComposer = viewModel::dismissIssueComposer,
                            onCreateIssue = { title, body ->
                                viewModel.createIssue(title, body) { result ->
                                    coroutineScope.launch {
                                        result.onSuccess { number ->
                                            snackbarHostState.showSnackbar("Created issue #$number")
                                        }.onFailure { error ->
                                            snackbarHostState.showSnackbar(GitHubErrorFormatter.format(error))
                                        }
                                    }
                                }
                            },
                            onDismiss = viewModel::dismissIssuesSheet,
                        )
                    }
                }

                RepoActiveSubpage.PULL_REQUESTS -> if (repo != null) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        RepoPullRequestsScreen(
                            owner = repo.owner,
                            repoName = repo.name,
                            state = uiState.pullRequestsSheet,
                            onSelectFilter = viewModel::setPullRequestsFilter,
                            onRetry = { viewModel.loadPullRequests() },
                            onOpenPr = { repoFullName, prNumber ->
                                viewModel.dismissPullRequestsSheet()
                                onOpenPr(repoFullName, prNumber)
                            },
                            onDismiss = viewModel::dismissPullRequestsSheet,
                        )
                    }
                }

                RepoActiveSubpage.COMMITS -> {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        RepoCommitsScreen(
                            activeBranch = uiState.activeBranch,
                            state = uiState.commitsSheet,
                            onRetryCommits = { viewModel.loadCommits() },
                            onSelectCommit = viewModel::openCommitDetail,
                            onCloseCommitDetail = viewModel::closeCommitDetail,
                            onRetryCommitDetail = {
                                uiState.commitsSheet.selectedCommitSha?.let(viewModel::openCommitDetail)
                            },
                            onCopySha = { sha ->
                                clipboardManager.setText(AnnotatedString(sha))
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Copied commit ${sha.take(7)}")
                                }
                            },
                            onUserClick = { login ->
                                viewModel.dismissCommitsSheet()
                                onUserClick(login)
                            },
                            onDismiss = viewModel::dismissCommitsSheet,
                        )
                    }
                }

                RepoActiveSubpage.ACTIONS -> {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        RepoActionsScreen(
                            repoFullName = "$resolvedOwner/$resolvedName",
                            state = uiState.actionsSheet,
                            onRetry = viewModel::loadWorkflowRuns,
                            onOpenRun = viewModel::openWorkflowRun,
                            onOpenJobLogs = viewModel::openWorkflowJobLogs,
                            onRetryJobs = viewModel::retryJobs,
                            onRetryJobLogs = viewModel::retryJobLogs,
                            onCopyLogs = { logs ->
                                clipboardManager.setText(AnnotatedString(logs))
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Copied job logs")
                                }
                            },
                            onOpenUrl = openUrl,
                            onNavigateUp = viewModel::navigateUpInActions,
                        )
                    }
                }

                RepoActiveSubpage.RELEASES -> {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        RepoReleasesScreen(
                            owner = resolvedOwner,
                            repoName = resolvedName,
                            branch = uiState.activeBranch,
                            state = uiState.releasesSheet,
                            onRetry = viewModel::loadReleases,
                            onOpenUrl = openUrl,
                            onUserClick = { login ->
                                viewModel.dismissReleasesSheet()
                                onUserClick(login)
                            },
                            onDismiss = viewModel::dismissReleasesSheet,
                        )
                    }
                }

                RepoActiveSubpage.PEOPLE -> {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        RepoPeopleScreen(
                            repoFullName = "$resolvedOwner/$resolvedName",
                            state = uiState.peopleSheet,
                            onSelectTab = viewModel::selectPeopleTab,
                            onRetry = {
                                if (uiState.peopleSheet.selectedTab == 0) {
                                    viewModel.loadContributors()
                                } else {
                                    viewModel.loadStargazers()
                                }
                            },
                            onUserClick = { login ->
                                viewModel.dismissPeopleSheet()
                                onUserClick(login)
                            },
                            onDismiss = viewModel::dismissPeopleSheet,
                        )
                    }
                }
            }
        }

        // --- Shared SnackbarHost above Overview and Full-Screen Subpages ---
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding(),
        ) { data ->
            LitHubSnackbar(snackbarData = data)
        }

        // --- Genuine Quick-Picker ModalBottomSheet ---
        if (uiState.branchSheet.isOpen && repo != null) {
            BranchTagSwitcherSheet(
                state = uiState.branchSheet,
                activeBranch = uiState.activeBranch,
                defaultBranch = repo.defaultBranch.ifBlank { "main" },
                onSelectTab = viewModel::selectBranchSheetTab,
                onSelectRef = { ref ->
                    viewModel.selectBranch(ref)
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Switched to $ref")
                    }
                },
                onRetry = viewModel::loadBranchesAndTags,
                onDismiss = viewModel::dismissBranchSheet,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RepoHeroCard(
    repo: RepoSummary,
    activeBranch: String,
    licenseName: String?,
    isWatching: Boolean,
    isTogglingWatch: Boolean,
    isForking: Boolean,
    hasForked: Boolean,
    effectiveForksCount: Int,
    onUserClick: () -> Unit,
    onOpenHomepage: (String) -> Unit,
    onOpenBranchSwitcher: () -> Unit,
    onToggleStar: () -> Unit,
    onToggleWatch: () -> Unit,
    onForkClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val homepage = repo.homepage?.trim().orEmpty()
    val updatedRelative = remember(repo.updatedAtRelative) { formatRelativeTime(repo.updatedAtRelative) }

    // Spring scale pulse for Star button
    var starPulsing by remember { mutableStateOf(false) }
    val starScale by animateFloatAsState(
        targetValue = if (starPulsing) 1.14f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "starPulseScale",
    )
    LaunchedEffect(starPulsing) {
        if (starPulsing) {
            delay(160)
            starPulsing = false
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Tappable owner / bold repo name
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = onUserClick)
                        .padding(vertical = 2.dp, horizontal = 2.dp),
                ) {
                    LitHubAvatar(
                        avatarUrl = repo.ownerAvatarUrl,
                        fallbackName = repo.owner,
                        size = 20.dp,
                    )
                    Text(
                        text = repo.owner,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "/",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = extended.textTertiary,
                )
                Text(
                    text = repo.name,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (repo.isPrivate) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(extended.surfaceInset)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "Private",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Description
            if (repo.description.isNotBlank()) {
                Text(
                    text = repo.description.trim(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Optional clickable homepage link
            if (homepage.isNotBlank()) {
                val displayHomepage = remember(homepage) {
                    homepage.removePrefix("https://").removePrefix("http://").trimEnd('/')
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { onOpenHomepage(homepage) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = displayHomepage,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Clean inline typography metadata: ● Kotlin · main ▾ · MIT · 2h ago (zero capsules)
            val hasLanguage = repo.primaryLanguage.isNotBlank() && !repo.primaryLanguage.equals("Unknown", ignoreCase = true)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasLanguage) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        LitHubLanguageDot(language = repo.primaryLanguage, size = 8.dp)
                        Text(
                            text = repo.primaryLanguage,
                            style = LitHubMetaTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = "·",
                        style = LitHubMetaTextStyle,
                        color = extended.textTertiary,
                    )
                }

                // Borderless tappable branch switcher
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(onClick = onOpenBranchSwitcher)
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.AccountTree,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = activeBranch,
                        style = LitHubMonoMetaTextStyle,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(
                        imageVector = LitHubIcons.KeyboardArrowDown,
                        contentDescription = "Switch branch or tag",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                }

                if (!licenseName.isNullOrBlank()) {
                    Text(
                        text = "·",
                        style = LitHubMetaTextStyle,
                        color = extended.textTertiary,
                    )
                    Text(
                        text = licenseName,
                        style = LitHubMetaTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (updatedRelative.isNotBlank()) {
                    Text(
                        text = "·",
                        style = LitHubMetaTextStyle,
                        color = extended.textTertiary,
                    )
                    Text(
                        text = updatedRelative,
                        style = LitHubMetaTextStyle,
                        color = extended.textTertiary,
                    )
                }
            }
        }

        // Full-bleed edge-to-edge 48.dp action strip: Star | Watch | Fork
        val starSegmentBg by animateColorAsState(
            targetValue = if (repo.isStarred) extended.amber.copy(alpha = 0.08f) else Color.Transparent,
            label = "starBg",
        )
        val starContent by animateColorAsState(
            targetValue = if (repo.isStarred) extended.amber else MaterialTheme.colorScheme.onSurface,
            label = "starFg",
        )
        val watchSegmentBg by animateColorAsState(
            targetValue = if (isWatching) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else Color.Transparent,
            label = "watchBg",
        )
        val watchContent by animateColorAsState(
            targetValue = if (isWatching) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            label = "watchFg",
        )
        val forkSegmentBg by animateColorAsState(
            targetValue = if (hasForked) extended.emerald.copy(alpha = 0.08f) else Color.Transparent,
            label = "forkBg",
        )
        val forkContent by animateColorAsState(
            targetValue = if (hasForked) extended.emerald else MaterialTheme.colorScheme.onSurface,
            label = "forkFg",
        )

        LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RepoActionSegment(
                icon = if (repo.isStarred) LitHubIcons.Star else LitHubIcons.StarBorder,
                label = if (repo.isStarred) "Starred" else "Star",
                countText = formatCompactCount(repo.starsCount),
                segmentColor = starSegmentBg,
                contentColor = starContent,
                iconModifier = Modifier.graphicsLayer {
                    scaleX = starScale
                    scaleY = starScale
                },
                onClick = {
                    starPulsing = true
                    onToggleStar()
                },
                modifier = Modifier.weight(1.15f),
            )
            Box(
                modifier = Modifier
                    .width(0.5.dp)
                    .fillMaxHeight()
                    .background(extended.hairline),
            )
            RepoActionSegment(
                icon = LitHubIcons.Visibility,
                label = if (isWatching) "Watching" else "Watch",
                countText = null,
                segmentColor = watchSegmentBg,
                contentColor = watchContent,
                enabled = !isTogglingWatch,
                onClick = onToggleWatch,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .width(0.5.dp)
                    .fillMaxHeight()
                    .background(extended.hairline),
            )
            RepoActionSegment(
                icon = LitHubIcons.CallSplit,
                label = if (isForking) "Forking" else "Fork",
                countText = formatCompactCount(effectiveForksCount),
                segmentColor = forkSegmentBg,
                contentColor = forkContent,
                enabled = !isForking,
                onClick = onForkClick,
                modifier = Modifier.weight(1f),
            )
        }
        LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
    }
}

@Composable
private fun RepoActionSegment(
    icon: ImageVector,
    label: String,
    countText: String?,
    segmentColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    iconModifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .background(segmentColor)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = iconModifier.size(15.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (!countText.isNullOrBlank()) {
                Text(
                    text = countText,
                    style = LitHubMetaTextStyle,
                    color = contentColor.copy(alpha = 0.78f),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun RepoNavigationCard(
    repo: RepoSummary,
    activeBranch: String,
    openPrsCount: Int,
    workflowRuns: List<WorkflowRunItem>,
    onCodeClick: () -> Unit,
    onIssuesClick: () -> Unit,
    onPullRequestsClick: () -> Unit,
    onCommitsClick: () -> Unit,
    onActionsClick: () -> Unit,
    onReleasesClick: () -> Unit,
    onPeopleClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val latestWorkflow = workflowRuns.firstOrNull()
    val isCiFailing = latestWorkflow?.status == CheckStatus.FAILING

    Column(modifier = Modifier.fillMaxWidth()) {
        RepoNavRow(
            icon = LitHubIcons.Code,
            title = "Code",
            trailing = {
                Text(
                    text = activeBranch,
                    style = LitHubMonoMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 160.dp),
                )
            },
            onClick = onCodeClick,
        )
        LitHubHairlineDivider(startIndent = 46.dp, endIndent = 0.dp)

        RepoNavRow(
            icon = LitHubIcons.IssueOpened,
            title = "Issues",
            countText = if (repo.openIssuesCount > 0) formatCompactCount(repo.openIssuesCount) else null,
            onClick = onIssuesClick,
        )
        LitHubHairlineDivider(startIndent = 46.dp, endIndent = 0.dp)

        RepoNavRow(
            icon = LitHubIcons.GitPullRequest,
            title = "Pull Requests",
            countText = if (openPrsCount > 0) formatCompactCount(openPrsCount) else null,
            onClick = onPullRequestsClick,
        )
        LitHubHairlineDivider(startIndent = 46.dp, endIndent = 0.dp)

        RepoNavRow(
            icon = LitHubIcons.Commit,
            title = "Commits",
            onClick = onCommitsClick,
        )
        LitHubHairlineDivider(startIndent = 46.dp, endIndent = 0.dp)

        val activeCiDotColor = when (latestWorkflow?.status) {
            CheckStatus.FAILING -> extended.coral
            CheckStatus.RUNNING -> MaterialTheme.colorScheme.primary
            else -> null
        }
        RepoNavRow(
            icon = LitHubIcons.PlayCircle,
            iconTint = if (isCiFailing) extended.coral else MaterialTheme.colorScheme.onSurfaceVariant,
            title = "Actions",
            trailing = activeCiDotColor?.let { dotColor ->
                {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                }
            },
            onClick = onActionsClick,
        )
        LitHubHairlineDivider(startIndent = 46.dp, endIndent = 0.dp)

        RepoNavRow(
            icon = LitHubIcons.LocalOffer,
            title = "Releases",
            onClick = onReleasesClick,
        )
        LitHubHairlineDivider(startIndent = 46.dp, endIndent = 0.dp)

        RepoNavRow(
            icon = LitHubIcons.Group,
            title = "Contributors & Stargazers",
            onClick = onPeopleClick,
        )
        LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
    }
}

@Composable
private fun RepoNavRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    countText: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            trailing()
        } else if (!countText.isNullOrBlank()) {
            Text(
                text = countText,
                style = LitHubMetaTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Icon(
            imageVector = LitHubIcons.ChevronRight,
            contentDescription = null,
            tint = LitHubTheme.extendedColors.textTertiary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun RepoReadmeHeader(
    activeBranch: String,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
            Text(
                text = "README.md",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Text(
                    text = activeBranch,
                    style = LitHubMonoMetaTextStyle,
                    color = extended.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 160.dp),
                )
            }
        }
        LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
    }
}
