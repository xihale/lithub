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
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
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
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubLanguageDot
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.component.LitHubStatusPill
import com.lithub.android.core.designsystem.component.LitHubStatusTone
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
    var showActionsSheet by remember { mutableStateOf(false) }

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
        showActionsSheet -> RepoActiveSubpage.ACTIONS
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
                            start = 16.dp,
                            top = 12.dp,
                            end = 16.dp,
                            bottom = navBarBottom + 24.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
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
                            start = 16.dp,
                            top = 8.dp,
                            end = 16.dp,
                            bottom = navBarBottom + 24.dp,
                        ),
                    ) {
                        item(key = "repo_hero", contentType = "repo_hero") {
                            Box(modifier = Modifier.padding(bottom = 16.dp)) {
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
                        }

                        item(key = "repo_nav", contentType = "repo_nav") {
                            Box(modifier = Modifier.padding(bottom = 16.dp)) {
                                RepoNavigationCard(
                                    repo = repo,
                                    activeBranch = uiState.activeBranch,
                                    openPrsCount = uiState.effectiveOpenPrsCount,
                                    workflowRuns = uiState.workflowRuns,
                                    onCodeClick = { viewModel.openCodeBrowser() },
                                    onIssuesClick = viewModel::openIssuesSheet,
                                    onPullRequestsClick = viewModel::openPullRequestsSheet,
                                    onCommitsClick = viewModel::openCommitsSheet,
                                    onActionsClick = { showActionsSheet = true },
                                    onReleasesClick = viewModel::openReleasesSheet,
                                    onPeopleClick = { viewModel.openPeopleSheet(0) },
                                )
                            }
                        }

                        item(key = "repo_readme_header", contentType = "readme_header") {
                            RepoReadmeHeader(
                                activeBranch = uiState.activeBranch,
                                isLoading = uiState.isLoadingReadme,
                                modifier = Modifier.padding(bottom = 12.dp),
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
                                contentPadding = PaddingValues(horizontal = 4.dp),
                            )
                        } else if (!uiState.isLoadingReadme && repo.readmeError != null) {
                            item(key = "repo_readme_error", contentType = "readme_error") {
                                LitHubGroupedCard(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp)) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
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
                            }
                        } else if (!uiState.isLoadingReadme && uiState.effectiveReadme.isBlank()) {
                            item(key = "repo_readme_empty", contentType = "readme_empty") {
                                LitHubGroupedCard(contentPadding = PaddingValues(horizontal = 24.dp, vertical = 24.dp)) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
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
                            onDismiss = viewModel::dismissCodeBrowser,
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
                            runs = uiState.workflowRuns,
                            onDismiss = { showActionsSheet = false },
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

    LitHubGroupedCard(
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                        .clip(RoundedCornerShape(6.dp))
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
                    LitHubStatusPill(label = "Private", tone = LitHubStatusTone.NEUTRAL)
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
                        .clip(RoundedCornerShape(8.dp))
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

            // Crisp Metadata Row: Language dot, License chip, Branch switcher chip, updated time
            val chipShape = RoundedCornerShape(7.dp)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                if (repo.primaryLanguage.isNotBlank() && !repo.primaryLanguage.equals("Unknown", ignoreCase = true)) {
                    Row(
                        modifier = Modifier
                            .clip(chipShape)
                            .background(extended.surfaceInset)
                            .border(0.5.dp, extended.cardBorder, chipShape)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        LitHubLanguageDot(language = repo.primaryLanguage, size = 8.dp)
                        Text(
                            text = repo.primaryLanguage,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                if (!licenseName.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(chipShape)
                            .background(extended.surfaceInset)
                            .border(0.5.dp, extended.cardBorder, chipShape)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = licenseName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }

                // Tappable Branch/Tag Switcher Chip
                Row(
                    modifier = Modifier
                        .clip(chipShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                        .border(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f), chipShape)
                        .clickable(onClick = onOpenBranchSwitcher)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                    )
                    Icon(
                        imageVector = LitHubIcons.KeyboardArrowDown,
                        contentDescription = "Switch branch or tag",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                }

                if (updatedRelative.isNotBlank()) {
                    Text(
                        text = updatedRelative,
                        style = LitHubMetaTextStyle,
                        color = extended.textTertiary,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }
            }

            // Unified 3-segment bordered action bar: Star | Watch | Fork
            val barShape = RoundedCornerShape(10.dp)
            val starSegmentBg by animateColorAsState(
                targetValue = if (repo.isStarred) extended.amber.copy(alpha = 0.10f) else Color.Transparent,
                label = "starBg",
            )
            val starContent by animateColorAsState(
                targetValue = if (repo.isStarred) extended.amber else MaterialTheme.colorScheme.onSurface,
                label = "starFg",
            )
            val watchSegmentBg by animateColorAsState(
                targetValue = if (isWatching) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else Color.Transparent,
                label = "watchBg",
            )
            val watchContent by animateColorAsState(
                targetValue = if (isWatching) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                label = "watchFg",
            )
            val forkSegmentBg by animateColorAsState(
                targetValue = if (hasForked) extended.emerald.copy(alpha = 0.10f) else Color.Transparent,
                label = "forkBg",
            )
            val forkContent by animateColorAsState(
                targetValue = if (hasForked) extended.emerald else MaterialTheme.colorScheme.onSurface,
                label = "forkFg",
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
                    .height(38.dp)
                    .clip(barShape)
                    .background(extended.surfaceInset)
                    .border(0.5.dp, extended.cardBorder, barShape),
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
                        .background(extended.cardBorder),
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
                        .background(extended.cardBorder),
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
        }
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
    workflowRuns: List<RepoWorkflowRun>,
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

    LitHubGroupedCard {
        RepoNavRow(
            icon = LitHubIcons.Code,
            title = "Code",
            trailing = {
                val badgeShape = RoundedCornerShape(6.dp)
                Box(
                    modifier = Modifier
                        .clip(badgeShape)
                        .background(extended.surfaceInset)
                        .border(0.5.dp, extended.cardBorder, badgeShape)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = activeBranch,
                        style = LitHubMonoMetaTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            onClick = onCodeClick,
        )
        LitHubHairlineDivider(startIndent = 56.dp, endIndent = 16.dp)

        RepoNavRow(
            icon = LitHubIcons.IssueOpened,
            title = "Issues",
            countText = if (repo.openIssuesCount > 0) formatCompactCount(repo.openIssuesCount) else null,
            onClick = onIssuesClick,
        )
        LitHubHairlineDivider(startIndent = 56.dp, endIndent = 16.dp)

        RepoNavRow(
            icon = LitHubIcons.GitPullRequest,
            title = "Pull Requests",
            countText = if (openPrsCount > 0) formatCompactCount(openPrsCount) else null,
            onClick = onPullRequestsClick,
        )
        LitHubHairlineDivider(startIndent = 56.dp, endIndent = 16.dp)

        RepoNavRow(
            icon = LitHubIcons.Commit,
            title = "Commits",
            onClick = onCommitsClick,
        )
        LitHubHairlineDivider(startIndent = 56.dp, endIndent = 16.dp)

        RepoNavRow(
            icon = LitHubIcons.PlayCircle,
            iconTint = if (isCiFailing) extended.coral else MaterialTheme.colorScheme.onSurfaceVariant,
            iconContainerColor = if (isCiFailing) extended.coralContainer else extended.surfaceInset,
            title = "Actions",
            trailing = latestWorkflow?.let { run ->
                {
                    val (label, tone) = when (run.status) {
                        CheckStatus.PASSING -> "Passing" to LitHubStatusTone.OPEN
                        CheckStatus.RUNNING -> "Running" to LitHubStatusTone.INFO
                        CheckStatus.FAILING -> "Failing" to LitHubStatusTone.CLOSED
                        CheckStatus.PENDING -> "Pending" to LitHubStatusTone.WARNING
                    }
                    LitHubStatusPill(label = label, tone = tone)
                }
            },
            onClick = onActionsClick,
        )
        LitHubHairlineDivider(startIndent = 56.dp, endIndent = 16.dp)

        RepoNavRow(
            icon = LitHubIcons.LocalOffer,
            title = "Releases",
            onClick = onReleasesClick,
        )
        LitHubHairlineDivider(startIndent = 56.dp, endIndent = 16.dp)

        RepoNavRow(
            icon = LitHubIcons.Group,
            title = "Contributors & Stargazers",
            onClick = onPeopleClick,
        )
    }
}

@Composable
private fun RepoNavRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    iconContainerColor: Color = LitHubTheme.extendedColors.surfaceInset,
    countText: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(iconContainerColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp),
            )
        }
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
    val badgeShape = RoundedCornerShape(6.dp)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 12.dp),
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
                Box(
                    modifier = Modifier
                        .clip(badgeShape)
                        .background(extended.surfaceInset)
                        .border(0.5.dp, extended.cardBorder, badgeShape)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = activeBranch,
                        style = LitHubMonoMetaTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
        LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
    }
}
