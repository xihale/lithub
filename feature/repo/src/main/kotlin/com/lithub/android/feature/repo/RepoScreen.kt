package com.lithub.android.feature.repo
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.ClipboardCopyRequest
import com.lithub.android.core.designsystem.component.ClipboardFeedbackHost
import com.lithub.android.core.designsystem.component.ClipboardFeedbackMessages
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubBackHandler
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubLanguageDot
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubMarkdownSkeleton
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.component.LitHubPullToRefreshBox
import com.lithub.android.core.designsystem.component.LitHubRepoHeroSkeleton
import com.lithub.android.core.designsystem.component.LitHubSectionErrorRow
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.LitHubTouchTarget
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.copyTextWithFeedback
import com.lithub.android.core.designsystem.component.formatCompactCount
import com.lithub.android.core.designsystem.component.litHubMarkdownItems
import com.lithub.android.core.designsystem.component.rememberFormattedRelativeTime
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.rememberMarkdownAnchorNavigator
import com.lithub.android.core.designsystem.component.rememberMarkdownDetailsState
import com.lithub.android.core.designsystem.component.rememberParsedMarkdown
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.component.resolve
import com.lithub.android.core.designsystem.component.shareTextUrl
import com.lithub.android.core.designsystem.component.toLocalizedErrorMessage
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubAnimatedContent
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.DownloadConflictStrategy
import com.lithub.android.core.model.DownloadEnqueueResult
import com.lithub.android.core.model.ExistingDownloadConflict
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.RepoWatchState
import com.lithub.android.core.model.WorkflowRunItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import com.lithub.android.core.designsystem.R as DesignSystemR

private val DefaultOpenUrl: (String) -> Unit = {}

private data class PendingDownloadConflict(
    val url: String,
    val fileName: String,
    val expectedSizeBytes: Long,
    val expectedSha256: String?,
    val conflict: ExistingDownloadConflict,
)

sealed interface RepoInitialDestination {
    data object Overview : RepoInitialDestination

    data class CodeBrowser(
        val ref: String? = null,
        val path: String? = null,
        val refAndPath: String? = null,
    ) : RepoInitialDestination

    data class CodeViewer(
        val ref: String,
        val path: String,
        val startLine: Int? = null,
        val endLine: Int? = null,
        val refAndPath: String? = null,
    ) : RepoInitialDestination

    data class CommitDetail(
        val sha: String,
        val targetCommentId: Long? = null,
    ) : RepoInitialDestination

    data class Actions(
        val runId: Long? = null,
        val jobId: Long? = null,
        val attemptNumber: Int? = null,
        val workflowFile: String? = null,
    ) : RepoInitialDestination

    data class Releases(
        val tag: String? = null,
        val releaseId: Long? = null,
        val selectLatest: Boolean = false,
    ) : RepoInitialDestination

    data class Issues(
        val openComposer: Boolean = false,
        val preferChooser: Boolean = false,
        val initialTitle: String? = null,
        val initialBody: String? = null,
        val initialLabels: List<String> = emptyList(),
        val initialTemplate: String? = null,
        val initialAssignees: List<String> = emptyList(),
        val initialMilestone: String? = null,
        val initialQuery: String? = null,
    ) : RepoInitialDestination

    data class PullRequests(
        val initialQuery: String? = null,
    ) : RepoInitialDestination

    data class Commits(
        val branch: String? = null,
        val refAndPath: String? = branch,
    ) : RepoInitialDestination

    data class Compare(
        val base: String? = null,
        val head: String? = null,
    ) : RepoInitialDestination

    data class Discussions(
        val discussionNumber: Int? = null,
        val categorySlug: String? = null,
        val openComposer: Boolean = false,
        val initialTitle: String? = null,
        val initialBody: String? = null,
        val targetCommentId: Long? = null,
    ) : RepoInitialDestination

    data class Security(
        val alertNumber: Int? = null,
    ) : RepoInitialDestination

    data object Settings : RepoInitialDestination

    data object Forks : RepoInitialDestination

    data class People(
        val initialTab: Int = 0,
    ) : RepoInitialDestination
}

@Composable
fun RepoScreen(
    owner: String,
    name: String,
    onBack: () -> Unit = {},
    onOpenPr: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    onOpenCodeBrowser: (owner: String, repo: String, ref: String) -> Unit = { _, _, _ -> },
    onOpenTopic: (String) -> Unit = {},
    onUserClick: (String) -> Unit = {},
    onIssueClick: (owner: String, repo: String, number: Int) -> Unit = { _, _, _ -> },
    onOpenRepo: (owner: String, name: String) -> Unit = { _, _ -> },
    onOpenUrl: (String) -> Unit = DefaultOpenUrl,
    onOpenSavedReplies: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    initialDestination: RepoInitialDestination = RepoInitialDestination.Overview,
    viewModel: RepoViewModel = hiltViewModel(),
) {
    RepoOverviewScreen(
        owner = owner,
        name = name,
        onBack = onBack,
        onOpenPr = onOpenPr,
        onOpenCodeBrowser = onOpenCodeBrowser,
        onOpenTopic = onOpenTopic,
        onUserClick = onUserClick,
        onIssueClick = onIssueClick,
        onOpenRepo = onOpenRepo,
        onOpenUrl = onOpenUrl,
        onOpenSavedReplies = onOpenSavedReplies,
        modifier = modifier,
        initialDestination = initialDestination,
        viewModel = viewModel,
    )
}

@Composable
fun RepoOverviewScreen(
    owner: String,
    name: String,
    onBack: () -> Unit = {},
    onOpenPr: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    onOpenCodeBrowser: (owner: String, repo: String, ref: String) -> Unit = { _, _, _ -> },
    onOpenTopic: (String) -> Unit = {},
    onUserClick: (String) -> Unit = {},
    onIssueClick: (owner: String, repo: String, number: Int) -> Unit = { _, _, _ -> },
    onOpenRepo: (owner: String, name: String) -> Unit = { _, _ -> },
    onOpenUrl: (String) -> Unit = DefaultOpenUrl,
    onOpenSavedReplies: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    initialDestination: RepoInitialDestination = RepoInitialDestination.Overview,
    viewModel: RepoViewModel = hiltViewModel(),
) {
    LaunchedEffect(owner, name, initialDestination) {
        viewModel.loadRepo(owner, name, initialDestination)
    }

    val overviewState by viewModel.overviewState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    LaunchedEffect(overviewState.transientNotice) {
        val notice = overviewState.transientNotice ?: return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        snackbarHostState.showSnackbar(notice)
        viewModel.consumeTransientNotice()
    }
    val context = LocalContext.current
    val resources = LocalResources.current
    val uriHandler = LocalUriHandler.current
    val haptics = rememberLitHubHaptics()

    var pendingDownloadConflict by remember { mutableStateOf<PendingDownloadConflict?>(null) }

    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { }

    val startManagedDownload: (
        url: String,
        fileName: String,
        expectedSizeBytes: Long,
        expectedSha256: String?,
        conflictStrategy: DownloadConflictStrategy,
    ) -> Unit =
        remember(context, viewModel, coroutineScope, snackbarHostState) {
            { url, fileName, expectedSizeBytes, expectedSha256, conflictStrategy ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                viewModel.enqueueDownload(
                    url = url,
                    fileName = fileName,
                    expectedSizeBytes = expectedSizeBytes,
                    expectedSha256 = expectedSha256,
                    conflictStrategy = conflictStrategy,
                ) { outcome ->
                    when (outcome) {
                        is DownloadEnqueueResult.Conflict -> {
                            pendingDownloadConflict =
                                PendingDownloadConflict(
                                    url = url,
                                    fileName = fileName,
                                    expectedSizeBytes = expectedSizeBytes,
                                    expectedSha256 = expectedSha256,
                                    conflict = outcome.conflict,
                                )
                        }
                        else -> {
                            coroutineScope.launch {
                                val message =
                                    when (outcome) {
                                        is DownloadEnqueueResult.Started ->
                                            resources.getString(R.string.repo_download_started, outcome.task.fileName)
                                        is DownloadEnqueueResult.Resumed ->
                                            resources.getString(R.string.repo_download_resumed, outcome.task.fileName)
                                        is DownloadEnqueueResult.AlreadyRunning ->
                                            resources.getString(
                                                R.string.repo_download_already_running,
                                                outcome.task.fileName,
                                            )
                                        is DownloadEnqueueResult.Failed -> outcome.reason.resolve(context)
                                        is DownloadEnqueueResult.Conflict -> return@launch
                                    }
                                snackbarHostState.showSnackbar(message)
                            }
                        }
                    }
                }
            }
        }

    val openUrl: (String) -> Unit =
        remember(onOpenUrl, context, uriHandler) {
            { rawUrl ->
                val trimmed = rawUrl.trim()
                if (trimmed.isNotEmpty() && !trimmed.startsWith("#")) {
                    when {
                        trimmed.startsWith("mailto:", ignoreCase = true) -> {
                            if (onOpenUrl === DefaultOpenUrl) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_SENDTO, trimmed.toUri()))
                                }.getOrElse { }
                            } else {
                                onOpenUrl(trimmed)
                            }
                        }
                        trimmed.startsWith("http://", ignoreCase = true) ||
                            trimmed.startsWith("https://", ignoreCase = true) -> {
                            if (onOpenUrl === DefaultOpenUrl) {
                                runCatching { uriHandler.openUri(trimmed) }.getOrElse { }
                            } else {
                                onOpenUrl(trimmed)
                            }
                        }
                        !trimmed.contains("://") && !trimmed.contains(":") -> {
                            val normalized = "https://$trimmed"
                            if (onOpenUrl === DefaultOpenUrl) {
                                runCatching { uriHandler.openUri(normalized) }.getOrElse { }
                            } else {
                                onOpenUrl(normalized)
                            }
                        }
                    }
                }
            }
        }
    val externalUrlOpener = LocalExternalUrlOpener.current
    val openExternalUrl: (String) -> Unit =
        remember(externalUrlOpener, openUrl) {
            { url -> externalUrlOpener?.invoke(url) ?: openUrl(url) }
        }
    CodeBrowserFallbackUrlEffect(
        viewModel = viewModel,
        openExternalUrl = openExternalUrl,
    )
    CommitsFallbackUrlEffect(
        viewModel = viewModel,
        openExternalUrl = openExternalUrl,
    )

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showForkDialog by remember { mutableStateOf(false) }

    val repo =
        overviewState.repo?.takeIf {
            it.owner.equals(owner, ignoreCase = true) && it.name.equals(name, ignoreCase = true)
        }
    val isRepoMismatch = overviewState.repo != null && repo == null
    val resolvedOwner = repo?.owner ?: owner
    val resolvedName = repo?.name ?: name
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    val repoUrl = GitHubUrlBuilder.repoUrl(resolvedOwner, resolvedName, webBaseUrl)

    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val zenMode = LitHubTheme.zenMode
    val chromeState = rememberZenScrollChromeState(enabled = zenMode.isMinimalistUiActive)
    val repoListState = rememberLazyListState()
    SyncZenChromeAtTop(listState = repoListState, chromeState = chromeState)

    val repoShareTitle =
        stringResource(
            DesignSystemR.string.designsystem_share_chooser_title,
            "$resolvedOwner/$resolvedName",
        )
    val copiedValueFormat = stringResource(DesignSystemR.string.designsystem_clipboard_copied_value)
    val copyFailedMessage = stringResource(DesignSystemR.string.designsystem_clipboard_copy_failed)
    val clipboardFeedbackHost =
        remember(coroutineScope, snackbarHostState, haptics) {
            ClipboardFeedbackHost(
                coroutineScope = coroutineScope,
                snackbarHostState = snackbarHostState,
                haptics = haptics,
            )
        }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier =
                Modifier
                    .fillMaxSize()
                    .nestedScroll(chromeState.nestedScrollConnection),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                ZenAutoHideHeader(
                    state = chromeState,
                    preserveTopInsets = true,
                ) {
                    LitHubTopAppBar(
                        title = resolvedName.ifBlank { stringResource(R.string.repo_default_title) },
                        onBack = onBack,
                        actions = {
                            IconButton(
                                onClick = {
                                    shareTextUrl(
                                        context = context,
                                        url = repoUrl,
                                        title = repoShareTitle,
                                        subject = "$resolvedOwner/$resolvedName",
                                    )
                                },
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.Share,
                                    contentDescription = stringResource(DesignSystemR.string.designsystem_action_share),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Box {
                                IconButton(onClick = { showOverflowMenu = true }) {
                                    Icon(
                                        imageVector = LitHubIcons.MoreVert,
                                        contentDescription =
                                            stringResource(
                                                DesignSystemR.string.designsystem_action_more_options,
                                            ),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                LitHubDropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false },
                                    offset = DpOffset((-12).dp, 4.dp),
                                ) {
                                    LitHubDropdownMenuItem(
                                        text = stringResource(R.string.repo_open_in_github),
                                        leadingIcon = LitHubIcons.OpenInNew,
                                        onClick = {
                                            showOverflowMenu = false
                                            openExternalUrl(repoUrl)
                                        },
                                    )
                                    LitHubDropdownMenuItem(
                                        text = stringResource(DesignSystemR.string.designsystem_action_copy_url),
                                        leadingIcon = LitHubIcons.ContentCopy,
                                        onClick = {
                                            showOverflowMenu = false
                                            copyTextWithFeedback(
                                                context = context,
                                                request =
                                                    ClipboardCopyRequest(
                                                        label = resources.getString(R.string.repo_clipboard_url_label),
                                                        text = repoUrl,
                                                    ),
                                                messages =
                                                    ClipboardFeedbackMessages(
                                                        copied = String.format(copiedValueFormat, repoUrl),
                                                        failed = copyFailedMessage,
                                                    ),
                                                feedbackHost = clipboardFeedbackHost,
                                            )
                                        },
                                    )
                                    LitHubDropdownMenuItem(
                                        text = stringResource(R.string.repo_action_copy_clone_url),
                                        leadingIcon = LitHubIcons.ContentCopy,
                                        onClick = {
                                            showOverflowMenu = false
                                            val cloneUrl = "$repoUrl.git"
                                            copyTextWithFeedback(
                                                context = context,
                                                request =
                                                    ClipboardCopyRequest(
                                                        label =
                                                            resources.getString(
                                                                R.string.repo_clipboard_clone_url_label,
                                                            ),
                                                        text = cloneUrl,
                                                    ),
                                                messages =
                                                    ClipboardFeedbackMessages(
                                                        copied = String.format(copiedValueFormat, cloneUrl),
                                                        failed = copyFailedMessage,
                                                    ),
                                                feedbackHost = clipboardFeedbackHost,
                                            )
                                        },
                                    )
                                    if (repo != null) {
                                        LitHubDropdownMenuItem(
                                            text =
                                                stringResource(
                                                    if (repo.isPinned) {
                                                        R.string.repo_action_unpin_from_today
                                                    } else {
                                                        R.string.repo_action_pin_to_today
                                                    },
                                                ),
                                            leadingIcon = LitHubIcons.PushPin,
                                            onClick = {
                                                showOverflowMenu = false
                                                viewModel.togglePinned { isPinned ->
                                                    if (isPinned) haptics.toggleOn() else haptics.toggleOff()
                                                    coroutineScope.launch {
                                                        snackbarHostState.showSnackbar(
                                                            if (isPinned) {
                                                                resources.getString(
                                                                    R.string.repo_snackbar_pinned_to_today,
                                                                    repo.fullName,
                                                                )
                                                            } else {
                                                                resources.getString(
                                                                    R.string.repo_snackbar_unpinned,
                                                                    repo.fullName,
                                                                )
                                                            },
                                                        )
                                                    }
                                                }
                                            },
                                        )
                                    }
                                    if (overviewState.canManageSettings && repo != null) {
                                        LitHubDropdownMenuItem(
                                            text = stringResource(R.string.repo_settings_title),
                                            leadingIcon = LitHubIcons.Settings,
                                            onClick = {
                                                showOverflowMenu = false
                                                viewModel.openSettingsPage()
                                            },
                                        )
                                    }
                                }
                            }
                        },
                    )
                }
            },
        ) { innerPadding ->
            LitHubPullToRefreshBox(
                isRefreshing = overviewState.isRefreshing,
                onRefresh = viewModel::refresh,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding()),
            ) {
                when {
                    (overviewState.isLoading || isRepoMismatch) && repo == null -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding =
                                PaddingValues(
                                    top = 8.dp,
                                    bottom = navBarBottom + 24.dp,
                                ),
                        ) {
                            item(key = "hero_skeleton") {
                                LitHubRepoHeroSkeleton()
                            }
                            item(key = "nav_skeleton") {
                                LitHubListSkeleton(itemCount = 5)
                            }
                        }
                    }

                    repo == null -> {
                        val fallbackRepoUrl =
                            repoUrl.takeIf {
                                resolvedOwner.isNotBlank() && resolvedName.isNotBlank() && it.isNotBlank()
                            }
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            LitHubErrorState(
                                title = stringResource(R.string.repo_unavailable_title),
                                error = overviewState.errorMessage ?: GitHubError.Unknown,
                                onRetry = viewModel::refresh,
                                secondaryActionLabel =
                                    if (fallbackRepoUrl != null) {
                                        stringResource(DesignSystemR.string.designsystem_action_open_in_browser)
                                    } else {
                                        null
                                    },
                                onSecondaryAction =
                                    fallbackRepoUrl?.let { url ->
                                        { openExternalUrl(url) }
                                    },
                            )
                        }
                    }

                    else -> {
                        val baseRawImageUrl =
                            remember(repo.owner, repo.name, overviewState.activeBranch, webBaseUrl) {
                                GitHubUrlBuilder.rawBaseUrl(
                                    repo.owner,
                                    repo.name,
                                    overviewState.activeBranch,
                                    webBaseUrl = webBaseUrl,
                                )
                            }
                        val baseWebUrl =
                            remember(repo.owner, repo.name, overviewState.activeBranch, webBaseUrl) {
                                GitHubUrlBuilder.blobBaseUrl(
                                    repo.owner,
                                    repo.name,
                                    overviewState.activeBranch,
                                    webBaseUrl = webBaseUrl,
                                )
                            }
                        val pageWebUrl =
                            remember(repo.owner, repo.name, overviewState.activeBranch, webBaseUrl) {
                                GitHubUrlBuilder.treeUrl(
                                    repo.owner,
                                    repo.name,
                                    overviewState.activeBranch,
                                    webBaseUrl = webBaseUrl,
                                )
                            }
                        val readmeBlocks =
                            rememberParsedMarkdown(
                                markdown = overviewState.effectiveReadme,
                                baseRawImageUrl = baseRawImageUrl,
                                baseWebUrl = baseWebUrl,
                                repoRootRawImageUrl = baseRawImageUrl,
                                repoRootWebUrl = baseWebUrl,
                            )
                        val readmeDetailsState =
                            rememberMarkdownDetailsState(
                                repo.owner,
                                repo.name,
                                overviewState.activeBranch,
                            )
                        val onReadmeAnchorClick =
                            rememberMarkdownAnchorNavigator(
                                listState = repoListState,
                                blocks = readmeBlocks,
                                keyPrefix = "readme",
                                headerItemCount = { 3 + if (overviewState.errorMessage != null) 1 else 0 },
                                detailsState = readmeDetailsState,
                            )

                        LazyColumn(
                            state = repoListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding =
                                PaddingValues(
                                    bottom = navBarBottom + 24.dp,
                                ),
                        ) {
                            val overviewError = overviewState.errorMessage
                            if (overviewError != null) {
                                item(key = "repo_refresh_error", contentType = "status_pill") {
                                    LitHubInlineStatusPill(
                                        message = overviewError.asString(),
                                        onRetry = viewModel::refresh,
                                        retryLabel = stringResource(R.string.repo_action_retry),
                                    )
                                }
                            }

                            item(key = "repo_hero", contentType = "repo_hero") {
                                RepoHeroCard(
                                    repo = repo,
                                    activeBranch = overviewState.activeBranch,
                                    licenseName = overviewState.effectiveLicenseName,
                                    topics = overviewState.topics,
                                    watchState = overviewState.watchState,
                                    watchersCount = overviewState.watchersCount,
                                    isTogglingWatch = overviewState.isTogglingWatch,
                                    isForking = overviewState.isForking,
                                    hasForked = overviewState.hasForked,
                                    effectiveForksCount = overviewState.effectiveForksCount,
                                    onUserClick = { onUserClick(repo.owner) },
                                    onOpenHomepage = { url -> openUrl(url) },
                                    onTopicClick = onOpenTopic,
                                    onOpenBranchSwitcher = viewModel::openBranchSheet,
                                    onToggleStar = {
                                        viewModel.onStarActionClick { result ->
                                            result.onFailure { error ->
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar(
                                                        error.toLocalizedErrorMessage(context),
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    onWatchClick = viewModel::openWatchSheet,
                                    onForkClick = { showForkDialog = true },
                                    onForkLongClick = viewModel::openForksSheet,
                                )
                            }

                            item(key = "repo_nav", contentType = "repo_nav") {
                                RepoNavigationCard(
                                    repo = repo,
                                    activeBranch = overviewState.activeBranch,
                                    openPrsCount = overviewState.effectiveOpenPrsCount,
                                    workflowRuns = overviewState.workflowRuns,
                                    onCodeClick = { viewModel.openCodeBrowser() },
                                    onIssuesClick = viewModel::openIssuesSheet,
                                    onPullRequestsClick = viewModel::openPullRequestsSheet,
                                    onCommitsClick = viewModel::openCommitsSheet,
                                    onActionsClick = viewModel::openActionsSheet,
                                    onReleasesClick = viewModel::openReleasesSheet,
                                    onDiscussionsClick = viewModel::openDiscussionsPage,
                                    onSecurityClick = viewModel::openSecurityPage,
                                    onPeopleClick = { viewModel.openPeopleSheet(0) },
                                    showSettings = overviewState.canManageSettings,
                                    onSettingsClick = viewModel::openSettingsPage,
                                )
                            }

                            item(key = "repo_readme_header", contentType = "readme_header") {
                                RepoReadmeHeader(
                                    activeBranch = overviewState.activeBranch,
                                    isLoading = overviewState.isLoadingReadme,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }

                            if (overviewState.isLoadingReadme) {
                                item(key = "repo_readme_skeleton", contentType = "readme_skeleton") {
                                    LitHubMarkdownSkeleton()
                                }
                            } else if (repo.readmeError != null) {
                                item(key = "repo_readme_error", contentType = "readme_error") {
                                    LitHubSectionErrorRow(
                                        title = stringResource(R.string.repo_readme_load_failed),
                                        message = repo.readmeError?.asString().orEmpty(),
                                        onRetry = viewModel::retryBranchReadme,
                                        retryLabel = stringResource(R.string.repo_action_retry),
                                    )
                                }
                            } else if (readmeBlocks.isNotEmpty()) {
                                litHubMarkdownItems(
                                    blocks = readmeBlocks,
                                    keyPrefix = "readme",
                                    onLinkClick = openUrl,
                                    onUserClick = onUserClick,
                                    onAnchorClick = onReadmeAnchorClick,
                                    baseRawImageUrl = baseRawImageUrl,
                                    baseWebUrl = baseWebUrl,
                                    pageWebUrl = pageWebUrl,
                                    webBaseUrl = webBaseUrl,
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    detailsState = readmeDetailsState,
                                )
                            } else if (overviewState.effectiveReadme.isBlank()) {
                                item(key = "repo_readme_empty", contentType = "readme_empty") {
                                    Column(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 24.dp, vertical = 24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.repo_readme_empty_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text =
                                                stringResource(
                                                    R.string.repo_readme_empty_subtitle,
                                                    overviewState.activeBranch,
                                                ),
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

        RepoSubpageHost(
            viewModel = viewModel,
            repo = repo,
            resolvedOwner = resolvedOwner,
            resolvedName = resolvedName,
            activeBranch = overviewState.activeBranch,
            canManageActions = overviewState.canManageActions,
            canTriageIssues = overviewState.canTriageIssues,
            initialDestination = initialDestination,
            onBack = onBack,
            onOpenPr = onOpenPr,
            onOpenCodeBrowser = onOpenCodeBrowser,
            onUserClick = onUserClick,
            onIssueClick = onIssueClick,
            onOpenRepo = onOpenRepo,
            onOpenUrl = onOpenUrl,
            openUrl = openUrl,
            openExternalUrl = openExternalUrl,
            onOpenSavedReplies = onOpenSavedReplies,
            startManagedDownload = startManagedDownload,
            snackbarHostState = snackbarHostState,
            coroutineScope = coroutineScope,
        )

        // --- Shared SnackbarHost above Overview and Full-Screen Subpages ---
        LitHubSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        // --- Genuine Quick-Picker ModalBottomSheets ---
        StarListsSheetHost(
            viewModel = viewModel,
            repo = repo,
            snackbarHostState = snackbarHostState,
            coroutineScope = coroutineScope,
        )

        if (showForkDialog && repo != null) {
            ForkRepoSheet(
                repoFullName = repo.fullName,
                repoName = repo.name,
                hasForked = overviewState.hasForked,
                isForking = overviewState.isForking,
                onConfirmFork = {
                    showForkDialog = false
                    viewModel.forkRepo { result ->
                        coroutineScope.launch {
                            result
                                .onSuccess { forked ->
                                    val action =
                                        snackbarHostState.showSnackbar(
                                            message =
                                                resources.getString(R.string.repo_snackbar_forked_to, forked.fullName),
                                            actionLabel = resources.getString(R.string.repo_action_open),
                                            duration = SnackbarDuration.Long,
                                        )
                                    if (action == SnackbarResult.ActionPerformed) {
                                        viewModel.loadRepo(forked.owner, forked.name)
                                    }
                                }.onFailure { error ->
                                    snackbarHostState.showSnackbar(
                                        error.toLocalizedErrorMessage(context),
                                    )
                                }
                        }
                    }
                },
                onDismiss = { showForkDialog = false },
            )
        }

        if (overviewState.isWatchSheetOpen && repo != null) {
            WatchOptionsSheet(
                repoFullName = repo.fullName,
                currentState = overviewState.watchState,
                onSelectState = { selectedState ->
                    haptics.segmentTick()
                    viewModel.setWatchState(selectedState) { result ->
                        coroutineScope.launch {
                            result
                                .onSuccess { confirmed ->
                                    val message =
                                        when (confirmed) {
                                            RepoWatchState.WATCHING ->
                                                resources.getString(R.string.repo_snackbar_watching_all, repo.fullName)
                                            RepoWatchState.NOT_WATCHING ->
                                                resources.getString(
                                                    R.string.repo_snackbar_watching_participating,
                                                    repo.fullName,
                                                )
                                            RepoWatchState.IGNORING ->
                                                resources.getString(
                                                    R.string.repo_snackbar_watching_ignoring,
                                                    repo.fullName,
                                                )
                                        }
                                    snackbarHostState.showSnackbar(message)
                                }.onFailure { error ->
                                    snackbarHostState.showSnackbar(error.toLocalizedErrorMessage(context))
                                }
                        }
                    }
                },
                onDismiss = viewModel::dismissWatchSheet,
            )
        }

        BranchTagSwitcherSheetHost(
            viewModel = viewModel,
            activeBranch = overviewState.activeBranch,
            defaultBranch = repo?.defaultBranch?.ifBlank { "main" } ?: "main",
            canManageBranches = overviewState.canManageActions,
            snackbarHostState = snackbarHostState,
            coroutineScope = coroutineScope,
        )

        val conflictState = pendingDownloadConflict
        if (conflictState != null) {
            val conflict = conflictState.conflict
            val sizeText = Formatter.formatShortFileSize(context, conflict.existingSizeBytes.coerceAtLeast(0L))
            val title =
                when {
                    conflict.hashVerifiedMatch -> stringResource(R.string.repo_download_conflict_title_verified)
                    conflict.hashMismatch -> stringResource(R.string.repo_download_conflict_title_mismatch)
                    else -> stringResource(R.string.repo_download_conflict_title)
                }
            val body =
                when {
                    conflict.hashVerifiedMatch -> {
                        val shortHash = conflict.expectedSha256?.take(12).orEmpty()
                        stringResource(
                            R.string.repo_download_conflict_body_verified,
                            conflict.fileName,
                            sizeText,
                            shortHash,
                        )
                    }
                    conflict.hashMismatch -> {
                        val localShort = conflict.localSha256?.take(12).orEmpty()
                        val remoteShort = conflict.expectedSha256?.take(12).orEmpty()
                        stringResource(
                            R.string.repo_download_conflict_body_mismatch,
                            conflict.fileName,
                            sizeText,
                            localShort,
                            remoteShort,
                        )
                    }
                    else -> {
                        stringResource(
                            R.string.repo_download_conflict_body,
                            conflict.fileName,
                            sizeText,
                        )
                    }
                }
            LitHubAlertDialog(
                onDismissRequest = { pendingDownloadConflict = null },
                title = { Text(text = title) },
                text = { Text(text = body) },
                confirmButton = {
                    if (conflict.hashVerifiedMatch) {
                        TextButton(
                            onClick = {
                                pendingDownloadConflict = null
                                val opened =
                                    runCatching {
                                        val viewIntent =
                                            Intent(Intent.ACTION_VIEW).apply {
                                                setDataAndType(conflict.existingUri.toUri(), "*/*")
                                                addFlags(
                                                    Intent.FLAG_ACTIVITY_NEW_TASK or
                                                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                                                )
                                            }
                                        context.startActivity(viewIntent)
                                    }.isSuccess
                                if (!opened) {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            resources.getString(
                                                R.string.repo_download_no_app_to_open,
                                                conflict.fileName,
                                            ),
                                        )
                                    }
                                }
                            },
                        ) {
                            Text(stringResource(R.string.repo_action_open))
                        }
                    } else {
                        TextButton(
                            onClick = {
                                pendingDownloadConflict = null
                                startManagedDownload(
                                    conflictState.url,
                                    conflictState.fileName,
                                    conflictState.expectedSizeBytes,
                                    conflictState.expectedSha256,
                                    DownloadConflictStrategy.OVERWRITE,
                                )
                            },
                        ) {
                            Text(stringResource(R.string.repo_download_action_overwrite))
                        }
                    }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { pendingDownloadConflict = null }) {
                            Text(stringResource(R.string.repo_action_cancel))
                        }
                        if (conflict.hashVerifiedMatch) {
                            TextButton(
                                onClick = {
                                    pendingDownloadConflict = null
                                    startManagedDownload(
                                        conflictState.url,
                                        conflictState.fileName,
                                        conflictState.expectedSizeBytes,
                                        conflictState.expectedSha256,
                                        DownloadConflictStrategy.OVERWRITE,
                                    )
                                },
                            ) {
                                Text(stringResource(R.string.repo_download_action_redownload))
                            }
                        } else {
                            TextButton(
                                onClick = {
                                    pendingDownloadConflict = null
                                    startManagedDownload(
                                        conflictState.url,
                                        conflictState.fileName,
                                        conflictState.expectedSizeBytes,
                                        conflictState.expectedSha256,
                                        DownloadConflictStrategy.KEEP_BOTH,
                                    )
                                },
                            ) {
                                Text(stringResource(R.string.repo_download_action_keep_both))
                            }
                        }
                    }
                },
            )
        }
    }
}

@Composable
internal fun RepoHeroCard(
    repo: RepoSummary,
    activeBranch: String,
    licenseName: String?,
    topics: List<String>,
    watchState: RepoWatchState,
    watchersCount: Int,
    isTogglingWatch: Boolean,
    isForking: Boolean,
    hasForked: Boolean,
    effectiveForksCount: Int,
    onUserClick: () -> Unit,
    onOpenHomepage: (String) -> Unit,
    onTopicClick: (String) -> Unit = {},
    onOpenBranchSwitcher: () -> Unit,
    onToggleStar: () -> Unit,
    onWatchClick: () -> Unit,
    onForkClick: () -> Unit,
    onForkLongClick: (() -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val zenMode = LitHubTheme.zenMode
    val hideSocialMetrics = zenMode.isHideSocialMetricsActive
    val minimalistUi = zenMode.isMinimalistUiActive
    val homepage = repo.homepage?.trim().orEmpty()
    val updatedRelative = rememberFormattedRelativeTime(repo.updatedAtRelative)

    // Spring scale pulse for Star button
    var starPulsing by remember { mutableStateOf(false) }
    val starScale by animateFloatAsState(
        targetValue = if (starPulsing) 1.14f else 1f,
        animationSpec = LitHubMotion.pressScaleSpec(),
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
            modifier =
                Modifier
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
                LitHubTouchTarget(
                    onClick = onUserClick,
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(vertical = 2.dp, horizontal = 2.dp),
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
                }
                Text(
                    text = "/",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = extended.textTertiary,
                )
                Text(
                    text = repo.name,
                    style =
                        MaterialTheme.typography.titleLarge.copy(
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
                        modifier =
                            Modifier
                                .clip(LitHubControlShape)
                                .background(extended.surfaceInset)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.repo_badge_private),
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
                val displayHomepage =
                    remember(homepage) {
                        homepage.removePrefix("https://").removePrefix("http://").trimEnd('/')
                    }
                LitHubTouchTarget(
                    onClick = { onOpenHomepage(homepage) },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 2.dp),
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
            }

            // Topics chips (hidden in minimalist UI)
            if (topics.isNotEmpty() && !minimalistUi) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    topics.forEach { topic ->
                        val trimmedTopic = topic.trim()
                        Box(
                            modifier =
                                Modifier
                                    .clip(LitHubControlShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                                    .then(
                                        if (trimmedTopic.isNotEmpty()) {
                                            Modifier.clickable { onTopicClick(trimmedTopic) }
                                        } else {
                                            Modifier
                                        },
                                    ).padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = topic,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Clean inline typography metadata: ● Kotlin · main ▾ · MIT · 2h ago (zero capsules)
            val hasLanguage =
                repo.primaryLanguage.isNotBlank() && !repo.primaryLanguage.equals("Unknown", ignoreCase = true)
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
                LitHubTouchTarget(
                    onClick = onOpenBranchSwitcher,
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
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
                            contentDescription = stringResource(R.string.repo_switch_branch_or_tag),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }

                if (!licenseName.isNullOrBlank() && !minimalistUi) {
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

        // Full-width flat 48.dp action strip: Star | Watch | Fork
        val heroHaptics = rememberLitHubHaptics()
        val actionColorSpec = LitHubMotion.colorSpec()
        val starContent by animateColorAsState(
            targetValue = if (repo.isStarred) extended.amber else MaterialTheme.colorScheme.onSurface,
            animationSpec = actionColorSpec,
            label = "starFg",
        )
        val watchContent by animateColorAsState(
            targetValue =
                when (watchState) {
                    RepoWatchState.WATCHING -> MaterialTheme.colorScheme.primary
                    RepoWatchState.IGNORING -> MaterialTheme.colorScheme.onSurfaceVariant
                    RepoWatchState.NOT_WATCHING -> MaterialTheme.colorScheme.onSurface
                },
            animationSpec = actionColorSpec,
            label = "watchFg",
        )
        val forkContent by animateColorAsState(
            targetValue = if (hasForked) extended.emerald else MaterialTheme.colorScheme.onSurface,
            animationSpec = actionColorSpec,
            label = "forkFg",
        )

        LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RepoActionSegment(
                icon = if (repo.isStarred) LitHubIcons.Star else LitHubIcons.StarBorder,
                label =
                    stringResource(
                        if (repo.isStarred) R.string.repo_action_starred else R.string.repo_action_star,
                    ),
                countText = if (hideSocialMetrics) null else formatCompactCount(repo.starsCount),
                contentColor = starContent,
                iconModifier =
                    Modifier.graphicsLayer {
                        scaleX = starScale
                        scaleY = starScale
                    },
                onClick = {
                    if (repo.isStarred) heroHaptics.toggleOff() else heroHaptics.toggleOn()
                    starPulsing = true
                    onToggleStar()
                },
                modifier = Modifier.weight(if (hideSocialMetrics) 1f else 1.15f),
            )
            Box(
                modifier =
                    Modifier
                        .width(0.5.dp)
                        .fillMaxHeight()
                        .background(extended.hairline),
            )
            RepoActionSegment(
                icon = if (watchState == RepoWatchState.IGNORING) LitHubIcons.VisibilityOff else LitHubIcons.Visibility,
                label =
                    stringResource(
                        when (watchState) {
                            RepoWatchState.WATCHING -> R.string.repo_action_watching
                            RepoWatchState.IGNORING -> R.string.repo_action_ignoring
                            RepoWatchState.NOT_WATCHING -> R.string.repo_action_watch
                        },
                    ),
                countText =
                    if (hideSocialMetrics) {
                        null
                    } else if (watchersCount > 0 || watchState == RepoWatchState.WATCHING) {
                        formatCompactCount(watchersCount)
                    } else {
                        null
                    },
                contentColor = watchContent,
                enabled = !isTogglingWatch,
                onClick = onWatchClick,
                modifier = Modifier.weight(if (hideSocialMetrics) 1f else 1.1f),
            )
            Box(
                modifier =
                    Modifier
                        .width(0.5.dp)
                        .fillMaxHeight()
                        .background(extended.hairline),
            )
            RepoActionSegment(
                icon = LitHubIcons.CallSplit,
                label = stringResource(if (isForking) R.string.repo_action_forking else R.string.repo_action_fork),
                countText = if (hideSocialMetrics) null else formatCompactCount(effectiveForksCount),
                contentColor = forkContent,
                enabled = !isForking,
                onClick = onForkClick,
                onLongClick = onForkLongClick,
                onLongClickLabel = stringResource(R.string.repo_action_view_forks),
                modifier = Modifier.weight(1f),
            )
        }
        LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
    }
}

@Composable
private fun RepoActionSegment(
    icon: ImageVector,
    label: String,
    countText: String?,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    iconModifier: Modifier = Modifier,
) {
    val haptics = rememberLitHubHaptics()
    val clickModifier =
        if (onLongClick != null) {
            Modifier.combinedClickable(
                enabled = enabled,
                onClick = onClick,
                onLongClickLabel = onLongClickLabel,
                onLongClick = {
                    haptics.confirm()
                    onLongClick()
                },
            )
        } else {
            Modifier.clickable(enabled = enabled, onClick = onClick)
        }
    Box(
        modifier =
            modifier
                .fillMaxHeight()
                .then(clickModifier)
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
    onDiscussionsClick: () -> Unit,
    onSecurityClick: () -> Unit,
    onPeopleClick: () -> Unit,
    showSettings: Boolean = false,
    onSettingsClick: () -> Unit = {},
) {
    val extended = LitHubTheme.extendedColors
    val latestWorkflow = workflowRuns.firstOrNull()
    val isCiFailing = latestWorkflow?.status == CheckStatus.FAILING

    Column(modifier = Modifier.fillMaxWidth()) {
        RepoNavRow(
            icon = LitHubIcons.Code,
            title = stringResource(R.string.repo_nav_code),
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
        LitHubHairlineDivider(startIndent = 46.dp, endIndent = 16.dp)

        RepoNavRow(
            icon = LitHubIcons.IssueOpened,
            title = stringResource(R.string.repo_settings_issues),
            countText = if (repo.openIssuesCount > 0) formatCompactCount(repo.openIssuesCount) else null,
            onClick = onIssuesClick,
        )
        LitHubHairlineDivider(startIndent = 46.dp, endIndent = 16.dp)

        RepoNavRow(
            icon = LitHubIcons.GitPullRequest,
            title = stringResource(R.string.repo_settings_section_pull_requests),
            countText = if (openPrsCount > 0) formatCompactCount(openPrsCount) else null,
            onClick = onPullRequestsClick,
        )
        LitHubHairlineDivider(startIndent = 46.dp, endIndent = 16.dp)

        RepoNavRow(
            icon = LitHubIcons.Commit,
            title = stringResource(R.string.repo_commits_title),
            onClick = onCommitsClick,
        )
        LitHubHairlineDivider(startIndent = 46.dp, endIndent = 16.dp)

        val activeCiDotColor =
            when (latestWorkflow?.status) {
                CheckStatus.FAILING -> extended.coral
                CheckStatus.RUNNING -> MaterialTheme.colorScheme.primary
                else -> null
            }
        RepoNavRow(
            icon = LitHubIcons.PlayCircle,
            iconTint = if (isCiFailing) extended.coral else MaterialTheme.colorScheme.onSurfaceVariant,
            title = stringResource(R.string.repo_actions_title),
            trailing =
                activeCiDotColor?.let { dotColor ->
                    {
                        Box(
                            modifier =
                                Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                        )
                    }
                },
            onClick = onActionsClick,
        )
        LitHubHairlineDivider(startIndent = 46.dp, endIndent = 16.dp)

        RepoNavRow(
            icon = LitHubIcons.LocalOffer,
            title = stringResource(R.string.repo_nav_releases),
            onClick = onReleasesClick,
        )
        LitHubHairlineDivider(startIndent = 46.dp, endIndent = 16.dp)

        RepoNavRow(
            icon = LitHubIcons.ChatBubbleOutline,
            title = stringResource(R.string.repo_discussions_title),
            onClick = onDiscussionsClick,
        )
        LitHubHairlineDivider(startIndent = 46.dp, endIndent = 16.dp)

        RepoNavRow(
            icon = LitHubIcons.ErrorOutline,
            title = stringResource(R.string.repo_security_title),
            onClick = onSecurityClick,
        )
        LitHubHairlineDivider(startIndent = 46.dp, endIndent = 16.dp)

        RepoNavRow(
            icon = LitHubIcons.Group,
            title = stringResource(R.string.repo_nav_people),
            onClick = onPeopleClick,
        )
        if (showSettings) {
            LitHubHairlineDivider(startIndent = 46.dp, endIndent = 16.dp)
            RepoNavRow(
                icon = LitHubIcons.Settings,
                title = stringResource(R.string.repo_settings_title),
                onClick = onSettingsClick,
            )
        }
        LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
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
        modifier =
            Modifier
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
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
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
                text = stringResource(R.string.repo_readme_filename),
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
    }
}

@Composable
private fun CodeBrowserFallbackUrlEffect(
    viewModel: RepoViewModel,
    openExternalUrl: (String) -> Unit,
) {
    val fallbackUrlFlow =
        remember(viewModel) {
            viewModel.codeBrowserState
                .map { it.fallbackExternalUrl }
                .distinctUntilChanged()
        }
    val fallbackExternalUrl by fallbackUrlFlow.collectAsStateWithLifecycle(initialValue = null)
    LaunchedEffect(fallbackExternalUrl) {
        val url = fallbackExternalUrl
        if (!url.isNullOrBlank()) {
            viewModel.consumeCodeBrowserFallbackUrl()
            openExternalUrl(url)
        }
    }
}

@Composable
private fun CommitsFallbackUrlEffect(
    viewModel: RepoViewModel,
    openExternalUrl: (String) -> Unit,
) {
    val fallbackUrlFlow =
        remember(viewModel) {
            viewModel.commitsState
                .map { it.fallbackExternalUrl }
                .distinctUntilChanged()
        }
    val fallbackExternalUrl by fallbackUrlFlow.collectAsStateWithLifecycle(initialValue = null)
    LaunchedEffect(fallbackExternalUrl) {
        val url = fallbackExternalUrl
        if (!url.isNullOrBlank()) {
            viewModel.consumeCommitsFallbackUrl()
            openExternalUrl(url)
        }
    }
}

@Composable
private fun RepoSubpageHost(
    viewModel: RepoViewModel,
    repo: RepoSummary?,
    resolvedOwner: String,
    resolvedName: String,
    activeBranch: String,
    canManageActions: Boolean,
    canTriageIssues: Boolean,
    initialDestination: RepoInitialDestination,
    onBack: () -> Unit,
    onOpenPr: (repoFullName: String, number: Int) -> Unit,
    onOpenCodeBrowser: (owner: String, repo: String, ref: String) -> Unit,
    onUserClick: (String) -> Unit,
    onIssueClick: (owner: String, repo: String, number: Int) -> Unit,
    onOpenRepo: (owner: String, name: String) -> Unit,
    onOpenUrl: (String) -> Unit,
    openUrl: (String) -> Unit,
    openExternalUrl: (String) -> Unit,
    onOpenSavedReplies: (() -> Unit)?,
    startManagedDownload: (
        url: String,
        fileName: String,
        expectedSizeBytes: Long,
        expectedSha256: String?,
        conflictStrategy: DownloadConflictStrategy,
    ) -> Unit,
    snackbarHostState: SnackbarHostState,
    coroutineScope: CoroutineScope,
) {
    val rawActiveSubpage by viewModel.activeSubpage.collectAsStateWithLifecycle()
    val backState by viewModel.subpageBackState.collectAsStateWithLifecycle()

    val isDirectDiscussions = initialDestination is RepoInitialDestination.Discussions
    var hasNestedDiscussionsLayer by remember { mutableStateOf(false) }
    val directDiscussions = initialDestination as? RepoInitialDestination.Discussions
    val directDiscussionNumber = directDiscussions?.discussionNumber

    val directCommitDetail = initialDestination as? RepoInitialDestination.CommitDetail
    val isDirectCommitDetail = directCommitDetail != null
    val isDirectCommits = initialDestination is RepoInitialDestination.Commits
    val isAtCommitsExit =
        isDirectCommitDetail ||
            (isDirectCommits && !backState.hasSelectedCommit)
    val isDirectCompare = initialDestination is RepoInitialDestination.Compare
    val isAtCompareExit = isDirectCompare
    val isDirectIssues = initialDestination is RepoInitialDestination.Issues
    val isAtIssuesExit = isDirectIssues && !backState.isIssueComposerOpen
    val isDirectPullRequests = initialDestination is RepoInitialDestination.PullRequests
    val isAtPullRequestsExit = isDirectPullRequests && !backState.isPrComposerOpen
    val isDirectCodeViewer = initialDestination is RepoInitialDestination.CodeViewer
    val isDirectCodeBrowser = initialDestination is RepoInitialDestination.CodeBrowser
    val directCodeBrowserPath =
        backState.codeResolvedInitialPath
            ?: (initialDestination as? RepoInitialDestination.CodeBrowser)
                ?.path
                .orEmpty()
                .trim()
                .trim('/')
    val isAtCodeExit =
        when {
            isDirectCodeViewer -> true
            isDirectCodeBrowser ->
                !backState.hasSelectedCodeFile &&
                    backState.codeCurrentPath.trim().trim('/') == directCodeBrowserPath
            else -> false
        }
    val isDirectActions = initialDestination is RepoInitialDestination.Actions
    val directWorkflowRunId = (initialDestination as? RepoInitialDestination.Actions)?.runId
    val isDirectWorkflowRun = directWorkflowRunId != null
    val isAtActionsExit =
        when {
            backState.hasSelectedActionJob -> false
            isDirectWorkflowRun -> true
            isDirectActions -> !backState.hasSelectedActionRun
            else -> false
        }
    val isDirectReleases = initialDestination is RepoInitialDestination.Releases
    val isAtReleasesExit =
        isAtReleasesDirectExit(
            initialDestination = initialDestination,
            backState = backState,
        )
    val isDirectPeople = initialDestination is RepoInitialDestination.People
    val isDirectForks = initialDestination is RepoInitialDestination.Forks
    val isDirectSettings = initialDestination is RepoInitialDestination.Settings
    val isDirectSecurity = initialDestination is RepoInitialDestination.Security
    val directSecurityAlertNumber = (initialDestination as? RepoInitialDestination.Security)?.alertNumber
    val activeSubpage =
        when {
            rawActiveSubpage == RepoActiveSubpage.COMMITS &&
                backState.hasSelectedCommit -> RepoActiveSubpage.COMMITS
            rawActiveSubpage == RepoActiveSubpage.PULL_REQUESTS &&
                backState.isPrComposerOpen -> RepoActiveSubpage.PULL_REQUESTS
            isDirectCodeViewer || isDirectCodeBrowser -> RepoActiveSubpage.CODE
            isDirectIssues -> RepoActiveSubpage.ISSUES
            isDirectPullRequests -> RepoActiveSubpage.PULL_REQUESTS
            isDirectCommitDetail || isDirectCommits -> RepoActiveSubpage.COMMITS
            isDirectCompare -> RepoActiveSubpage.COMPARE
            isDirectActions -> RepoActiveSubpage.ACTIONS
            isDirectReleases -> RepoActiveSubpage.RELEASES
            isDirectDiscussions -> RepoActiveSubpage.DISCUSSIONS
            isDirectPeople -> RepoActiveSubpage.PEOPLE
            isDirectForks -> RepoActiveSubpage.FORKS
            isDirectSettings -> RepoActiveSubpage.SETTINGS
            isDirectSecurity -> RepoActiveSubpage.SECURITY
            rawActiveSubpage == RepoActiveSubpage.CODE ||
                rawActiveSubpage == RepoActiveSubpage.ISSUES ||
                rawActiveSubpage == RepoActiveSubpage.PULL_REQUESTS ->
                if (repo != null) rawActiveSubpage else RepoActiveSubpage.NONE
            else -> rawActiveSubpage
        }
    val navigateBackFromSubpage: () -> Unit = {
        when (activeSubpage) {
            RepoActiveSubpage.NONE -> Unit
            RepoActiveSubpage.CODE -> {
                if (isAtCodeExit) {
                    onBack()
                } else {
                    viewModel.navigateUpInCodeBrowser()
                }
            }
            RepoActiveSubpage.ISSUES -> {
                if (isAtIssuesExit) {
                    onBack()
                } else if (!backState.isIssueComposerOpen) {
                    viewModel.dismissIssuesSheet()
                }
            }
            RepoActiveSubpage.PULL_REQUESTS -> {
                if (isAtPullRequestsExit) {
                    onBack()
                } else if (!backState.isPrComposerOpen) {
                    viewModel.dismissPullRequestsSheet()
                }
            }
            RepoActiveSubpage.COMMITS -> {
                if (isAtCommitsExit) {
                    onBack()
                } else if (backState.hasSelectedCommit) {
                    viewModel.closeCommitDetail()
                } else {
                    viewModel.dismissCommitsSheet()
                }
            }
            RepoActiveSubpage.COMPARE -> {
                if (isAtCompareExit) {
                    onBack()
                } else {
                    viewModel.dismissCompare()
                }
            }
            RepoActiveSubpage.ACTIONS -> {
                if (isAtActionsExit) {
                    onBack()
                } else {
                    viewModel.navigateUpInActions()
                }
            }
            RepoActiveSubpage.RELEASES -> {
                if (isAtReleasesExit) {
                    onBack()
                } else if (!backState.isReleaseComposerOpen) {
                    if (backState.selectedReleaseId != null) {
                        viewModel.dismissReleaseDetail()
                    } else {
                        viewModel.dismissReleasesSheet()
                    }
                }
            }
            RepoActiveSubpage.PEOPLE -> if (isDirectPeople) onBack() else viewModel.dismissPeopleSheet()
            RepoActiveSubpage.FORKS -> if (isDirectForks) onBack() else viewModel.dismissForksSheet()
            RepoActiveSubpage.SETTINGS -> if (isDirectSettings) onBack() else viewModel.dismissSettingsPage()
            RepoActiveSubpage.DISCUSSIONS -> if (isDirectDiscussions) onBack() else viewModel.dismissDiscussionsPage()
            RepoActiveSubpage.SECURITY -> if (isDirectSecurity) onBack() else viewModel.dismissSecurityPage()
        }
    }

    val isAtDirectSubpageExit =
        when (activeSubpage) {
            RepoActiveSubpage.COMMITS -> isAtCommitsExit
            RepoActiveSubpage.COMPARE -> isAtCompareExit
            RepoActiveSubpage.ISSUES -> isAtIssuesExit
            RepoActiveSubpage.PULL_REQUESTS -> isAtPullRequestsExit
            RepoActiveSubpage.CODE -> isAtCodeExit
            RepoActiveSubpage.ACTIONS -> isAtActionsExit
            RepoActiveSubpage.RELEASES -> isAtReleasesExit
            RepoActiveSubpage.DISCUSSIONS -> isDirectDiscussions
            RepoActiveSubpage.PEOPLE -> isDirectPeople
            RepoActiveSubpage.FORKS -> isDirectForks
            RepoActiveSubpage.SETTINGS -> isDirectSettings
            RepoActiveSubpage.SECURITY -> isDirectSecurity
            else -> false
        }
    val handleSubpageBackInternally = activeSubpage != RepoActiveSubpage.NONE && !isAtDirectSubpageExit
    val willDismissSubpage =
        shouldDismissRepoSubpageOnBack(
            activeSubpage = activeSubpage,
            backState = backState,
            hasNestedDiscussionsLayer = hasNestedDiscussionsLayer,
        )
    LaunchedEffect(activeSubpage) {
        if (activeSubpage != RepoActiveSubpage.DISCUSSIONS) {
            hasNestedDiscussionsLayer = false
        }
    }
    val isActiveSubpageComposerOpen =
        (activeSubpage == RepoActiveSubpage.ISSUES && backState.isIssueComposerOpen) ||
            (activeSubpage == RepoActiveSubpage.PULL_REQUESTS && backState.isPrComposerOpen) ||
            (activeSubpage == RepoActiveSubpage.RELEASES && backState.isReleaseComposerOpen)
    LitHubBackHandler(
        enabled = handleSubpageBackInternally && !willDismissSubpage && !isActiveSubpageComposerOpen,
        onBack = navigateBackFromSubpage,
    )
    LitHubPredictiveBackContainer(
        enabled = handleSubpageBackInternally && willDismissSubpage,
        dismissHandlesExit = true,
        onBack = navigateBackFromSubpage,
    ) {
        LitHubAnimatedContent(
            targetState = activeSubpage,
            transitionSpec = { reducedMotion ->
                when {
                    initialState == RepoActiveSubpage.NONE && targetState != RepoActiveSubpage.NONE ->
                        LitHubMotion.screenPushTransform(fromTabsHost = true, reducedMotion = reducedMotion)
                    initialState != RepoActiveSubpage.NONE && targetState == RepoActiveSubpage.NONE ->
                        LitHubMotion.screenPopTransform(toTabsHost = true, reducedMotion = reducedMotion)
                    else -> LitHubMotion.tabSwitchTransform(0, reducedMotion = reducedMotion)
                }
            },
            label = "repo_subpage_transition",
        ) { subpage ->
            when (subpage) {
                RepoActiveSubpage.NONE -> Unit

                RepoActiveSubpage.CODE ->
                    if (repo != null || isDirectCodeViewer || isDirectCodeBrowser) {
                        RepoCodeSubpageHost(
                            viewModel = viewModel,
                            resolvedOwner = resolvedOwner,
                            resolvedName = resolvedName,
                            activeBranch = activeBranch,
                            canManageActions = canManageActions,
                            initialDestination = initialDestination,
                            isAtCodeExit = isAtCodeExit,
                            onBack = onBack,
                            onUserClick = onUserClick,
                            openUrl = openUrl,
                            openExternalUrl = openExternalUrl,
                            snackbarHostState = snackbarHostState,
                            coroutineScope = coroutineScope,
                        )
                    }

                RepoActiveSubpage.ISSUES ->
                    if (repo != null || isDirectIssues) {
                        RepoIssuesSubpageHost(
                            viewModel = viewModel,
                            resolvedOwner = resolvedOwner,
                            resolvedName = resolvedName,
                            canTriageIssues = canTriageIssues,
                            isDirectIssues = isDirectIssues,
                            onIssueClick = onIssueClick,
                            onUserClick = onUserClick,
                            onBack = onBack,
                            openUrl = openUrl,
                            openExternalUrl = openExternalUrl,
                            onOpenSavedReplies = onOpenSavedReplies,
                            snackbarHostState = snackbarHostState,
                            coroutineScope = coroutineScope,
                        )
                    }

                RepoActiveSubpage.PULL_REQUESTS ->
                    if (
                        repo != null ||
                        isDirectPullRequests ||
                        backState.isPrComposerOpen
                    ) {
                        RepoPullRequestsSubpageHost(
                            viewModel = viewModel,
                            resolvedOwner = resolvedOwner,
                            resolvedName = resolvedName,
                            defaultBranch = repo?.defaultBranch ?: activeBranch,
                            activeBranch = activeBranch,
                            isDirectPullRequests = isDirectPullRequests,
                            onOpenPr = onOpenPr,
                            onUserClick = onUserClick,
                            onBack = onBack,
                            openUrl = openUrl,
                            onOpenSavedReplies = onOpenSavedReplies,
                            snackbarHostState = snackbarHostState,
                            coroutineScope = coroutineScope,
                        )
                    }

                RepoActiveSubpage.COMMITS -> {
                    RepoCommitsSubpageHost(
                        viewModel = viewModel,
                        resolvedOwner = resolvedOwner,
                        resolvedName = resolvedName,
                        activeBranch = activeBranch,
                        isDirectCommitDetail = isDirectCommitDetail,
                        isDirectCommits = isDirectCommits,
                        directCommitDetail = directCommitDetail,
                        onBack = onBack,
                        onUserClick = onUserClick,
                        openUrl = openUrl,
                        openExternalUrl = openExternalUrl,
                        onOpenSavedReplies = onOpenSavedReplies,
                        snackbarHostState = snackbarHostState,
                        coroutineScope = coroutineScope,
                    )
                }

                RepoActiveSubpage.COMPARE -> {
                    RepoCompareSubpageHost(
                        viewModel = viewModel,
                        resolvedOwner = resolvedOwner,
                        resolvedName = resolvedName,
                        defaultBranch = repo?.defaultBranch?.ifBlank { "main" } ?: "main",
                        isDirectCompare = isDirectCompare,
                        onBack = onBack,
                        onUserClick = onUserClick,
                        openExternalUrl = openExternalUrl,
                    )
                }

                RepoActiveSubpage.ACTIONS -> {
                    RepoActionsSubpageHost(
                        viewModel = viewModel,
                        repo = repo,
                        resolvedOwner = resolvedOwner,
                        resolvedName = resolvedName,
                        activeBranch = activeBranch,
                        canManageActions = canManageActions,
                        directWorkflowRunId = directWorkflowRunId,
                        isAtActionsExit = isAtActionsExit,
                        onBack = onBack,
                        onOpenUrl = onOpenUrl,
                        openUrl = openUrl,
                        openExternalUrl = openExternalUrl,
                        startManagedDownload = startManagedDownload,
                        snackbarHostState = snackbarHostState,
                        coroutineScope = coroutineScope,
                    )
                }

                RepoActiveSubpage.RELEASES -> {
                    RepoReleasesSubpageHost(
                        viewModel = viewModel,
                        resolvedOwner = resolvedOwner,
                        resolvedName = resolvedName,
                        activeBranch = activeBranch,
                        canManageActions = canManageActions,
                        isDirectReleases = isDirectReleases,
                        isAtReleasesExit = isAtReleasesExit,
                        onBack = onBack,
                        onOpenCodeBrowser = onOpenCodeBrowser,
                        onUserClick = onUserClick,
                        openUrl = openUrl,
                        onOpenSavedReplies = onOpenSavedReplies,
                        startManagedDownload = startManagedDownload,
                        snackbarHostState = snackbarHostState,
                        coroutineScope = coroutineScope,
                    )
                }

                RepoActiveSubpage.PEOPLE -> {
                    RepoPeopleSubpageHost(
                        viewModel = viewModel,
                        resolvedOwner = resolvedOwner,
                        resolvedName = resolvedName,
                        isDirectPeople = isDirectPeople,
                        onBack = onBack,
                        onUserClick = onUserClick,
                    )
                }

                RepoActiveSubpage.FORKS -> {
                    RepoForksSubpageHost(
                        viewModel = viewModel,
                        resolvedOwner = resolvedOwner,
                        resolvedName = resolvedName,
                        isDirectForks = isDirectForks,
                        onBack = onBack,
                        onOpenRepo = onOpenRepo,
                        onUserClick = onUserClick,
                    )
                }

                RepoActiveSubpage.SETTINGS -> {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        RepoSettingsScreen(
                            owner = resolvedOwner,
                            repo = resolvedName,
                            onDismiss = {
                                if (isDirectSettings) onBack() else viewModel.dismissSettingsPage()
                            },
                            onOpenExternalUrl = openExternalUrl,
                            onShowMessage = { message ->
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(message)
                                }
                            },
                            onRepoSettingsUpdated = { newDefaultBranch, newTopics ->
                                viewModel.onRepoSettingsUpdated(
                                    newDefaultBranch = newDefaultBranch,
                                    newTopics = newTopics,
                                )
                            },
                        )
                    }
                }

                RepoActiveSubpage.DISCUSSIONS -> {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        RepoDiscussionsSheet(
                            owner = resolvedOwner,
                            repo = resolvedName,
                            onUserClick = onUserClick,
                            onDismiss = if (isDirectDiscussions) onBack else viewModel::dismissDiscussionsPage,
                            onOpenUrl = openUrl,
                            onOpenSavedReplies = onOpenSavedReplies,
                            onNestedLayerOpenChanged = { hasNestedDiscussionsLayer = it },
                            initialDiscussionNumber = directDiscussionNumber,
                            initialCategorySlug = directDiscussions?.categorySlug,
                            openComposer = directDiscussions?.openComposer == true,
                            initialTitle = directDiscussions?.initialTitle,
                            initialBody = directDiscussions?.initialBody,
                            targetCommentId = directDiscussions?.targetCommentId,
                            exitOnInitialDiscussionBack = directDiscussionNumber != null,
                        )
                    }
                }

                RepoActiveSubpage.SECURITY -> {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        RepoSecuritySheet(
                            owner = resolvedOwner,
                            repo = resolvedName,
                            targetAlertNumber = directSecurityAlertNumber,
                            onDismiss = {
                                if (isDirectSecurity) onBack() else viewModel.dismissSecurityPage()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RepoCodeSubpageHost(
    viewModel: RepoViewModel,
    resolvedOwner: String,
    resolvedName: String,
    activeBranch: String,
    canManageActions: Boolean,
    initialDestination: RepoInitialDestination,
    isAtCodeExit: Boolean,
    onBack: () -> Unit,
    onUserClick: (String) -> Unit,
    openUrl: (String) -> Unit,
    openExternalUrl: (String) -> Unit,
    snackbarHostState: SnackbarHostState,
    coroutineScope: CoroutineScope,
) {
    val context = LocalContext.current
    val haptics = rememberLitHubHaptics()
    val resources = LocalResources.current
    val codeBrowserState by viewModel.codeBrowserState.collectAsStateWithLifecycle()
    val directCodeViewer = initialDestination as? RepoInitialDestination.CodeViewer
    val directCodeBrowser = initialDestination as? RepoInitialDestination.CodeBrowser
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        CodeBrowserScreen(
            owner = resolvedOwner,
            repoName = resolvedName,
            branch =
                activeBranch.ifBlank {
                    directCodeViewer?.ref ?: directCodeBrowser?.ref.orEmpty()
                },
            browserState = codeBrowserState,
            canEditCode = canManageActions,
            initialFilePath = directCodeViewer?.path,
            onNavigateUp = {
                if (isAtCodeExit) {
                    onBack()
                } else {
                    viewModel.navigateUpInCodeBrowser()
                }
            },
            onNavigateToPath = { path -> viewModel.loadDirectory(path) },
            onOpenItem = viewModel::openContentItem,
            onOpenFileAtLine = { path, lineNumber ->
                viewModel.openCodeFile(
                    path = path,
                    startLine = lineNumber,
                )
            },
            onOpenBranchSwitcher = viewModel::openBranchSheet,
            onOpenCommit = { sha ->
                viewModel.openCommitDetail(
                    sha = sha,
                    returnSubpage = RepoActiveSubpage.CODE,
                )
            },
            onRetry = {
                if (directCodeViewer != null && codeBrowserState.selectedFile == null) {
                    viewModel.openCodeFile(
                        path = directCodeViewer.path,
                        refOverride = directCodeViewer.ref,
                        startLine = directCodeViewer.startLine,
                        endLine = directCodeViewer.endLine,
                        rawRefAndPath = directCodeViewer.refAndPath,
                    )
                } else {
                    viewModel.retryCodeBrowser()
                }
            },
            onRefresh = {
                viewModel.refreshCodeBrowser(
                    directFilePath = directCodeViewer?.path,
                    directRef = activeBranch.ifBlank { directCodeViewer?.ref },
                )
            },
            onCopyFile = { content ->
                copyTextWithFeedback(
                    context = context,
                    request = ClipboardCopyRequest(label = "file", text = content, sensitive = true),
                    messages =
                        ClipboardFeedbackMessages(
                            copied = resources.getString(R.string.repo_snackbar_copy_file_success),
                            failed = resources.getString(R.string.repo_snackbar_copy_file_failed),
                            truncated = resources.getString(R.string.repo_snackbar_copy_file_truncated),
                        ),
                    feedbackHost =
                        ClipboardFeedbackHost(
                            coroutineScope = coroutineScope,
                            snackbarHostState = snackbarHostState,
                            haptics = haptics,
                        ),
                )
            },
            onOpenUrl = openUrl,
            onUserClick = onUserClick,
            onOpenInBrowser = openExternalUrl,
        )
    }
}

@Composable
internal fun RepoIssuesSubpageHost(
    viewModel: RepoViewModel,
    resolvedOwner: String,
    resolvedName: String,
    canTriageIssues: Boolean,
    isDirectIssues: Boolean,
    onIssueClick: (owner: String, repo: String, number: Int) -> Unit,
    onUserClick: (String) -> Unit,
    onBack: () -> Unit,
    openUrl: (String) -> Unit,
    openExternalUrl: (String) -> Unit,
    onOpenSavedReplies: (() -> Unit)?,
    snackbarHostState: SnackbarHostState,
    coroutineScope: CoroutineScope,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val issuesState by viewModel.issuesState.collectAsStateWithLifecycle()
    val savedReplies by viewModel.savedReplies.collectAsStateWithLifecycle()
    val composerAutocomplete by viewModel.composerAutocomplete.collectAsStateWithLifecycle()
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                RepoIssuesScreen(
                    owner = resolvedOwner,
                    repoName = resolvedName,
                    state = issuesState,
                    searchQueryFlow = viewModel.issuesSearchQuery,
                    canTriageIssues = canTriageIssues,
                    onSelectFilter = viewModel::setIssuesFilter,
                    onSearchQueryChange = viewModel::setIssuesSearchQuery,
                    onSearchSubmit = { viewModel.loadIssues() },
                    onLabelFilterChange = viewModel::setIssuesLabelFilter,
                    onAuthorFilterChange = viewModel::setIssuesAuthorFilter,
                    onSortOptionChange = viewModel::setIssuesSortOption,
                    onClearFilters = viewModel::clearIssuesFilters,
                    onRetry = { viewModel.loadIssues() },
                    onRefresh = viewModel::refreshIssues,
                    onLoadMore = viewModel::loadMoreIssues,
                    onOpenIssue = { issueNumber ->
                        onIssueClick(resolvedOwner, resolvedName, issueNumber)
                    },
                    onOpenComposer = viewModel::openIssueComposer,
                    onDismissComposer = viewModel::dismissIssueComposer,
                    onLoadTriageOptions = viewModel::loadIssueComposerTriageOptions,
                    onRetryTemplates = { viewModel.loadIssueTemplates(force = true) },
                    onOpenUrl = openUrl,
                    onUserClick = onUserClick,
                    onOpenExternalUrl = openExternalUrl,
                    onCreateIssue = { title, body, labels, assignees, milestone ->
                        viewModel.createIssue(
                            title = title,
                            body = body,
                            labels = labels,
                            assignees = assignees,
                            milestone = milestone,
                        ) { result ->
                            coroutineScope.launch {
                                result
                                    .onSuccess { number ->
                                        snackbarHostState.showSnackbar(
                                            resources.getString(R.string.repo_snackbar_created_issue, number),
                                        )
                                    }.onFailure { error ->
                                        snackbarHostState.showSnackbar(error.toLocalizedErrorMessage(context))
                                    }
                            }
                        }
                    },
                    onDismiss = {
                        if (isDirectIssues) {
                            onBack()
                        } else {
                            viewModel.dismissIssuesSheet()
                        }
                    },
                    savedReplies = savedReplies,
                    onOpenSavedRepliesSettings = onOpenSavedReplies,
                    composerSuggestions = composerAutocomplete.suggestions,
                    isLoadingComposerSuggestions = composerAutocomplete.isLoading,
                    onComposerTriggerChanged = { trigger ->
                        viewModel.onComposerTriggerChanged(trigger?.kind, trigger?.query.orEmpty())
                    },
                )
            }
        }
    }
}

@Composable
internal fun RepoPullRequestsSubpageHost(
    viewModel: RepoViewModel,
    resolvedOwner: String,
    resolvedName: String,
    defaultBranch: String,
    activeBranch: String,
    isDirectPullRequests: Boolean,
    onOpenPr: (repoFullName: String, number: Int) -> Unit,
    onUserClick: (String) -> Unit,
    onBack: () -> Unit,
    openUrl: (String) -> Unit,
    onOpenSavedReplies: (() -> Unit)?,
    snackbarHostState: SnackbarHostState,
    coroutineScope: CoroutineScope,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val pullRequestsState by viewModel.pullRequestsState.collectAsStateWithLifecycle()
    val savedReplies by viewModel.savedReplies.collectAsStateWithLifecycle()
    val composerAutocomplete by viewModel.composerAutocomplete.collectAsStateWithLifecycle()
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                RepoPullRequestsScreen(
                    owner = resolvedOwner,
                    repoName = resolvedName,
                    defaultBranch = defaultBranch,
                    activeBranch = activeBranch,
                    state = pullRequestsState,
                    searchQueryFlow = viewModel.pullRequestsSearchQuery,
                    onSelectFilter = viewModel::setPullRequestsFilter,
                    onSearchQueryChange = viewModel::setPullRequestsSearchQuery,
                    onSearchSubmit = { viewModel.loadPullRequests() },
                    onLabelFilterChange = viewModel::setPullRequestsLabelFilter,
                    onAuthorFilterChange = viewModel::setPullRequestsAuthorFilter,
                    onSortOptionChange = viewModel::setPullRequestsSortOption,
                    onClearFilters = viewModel::clearPullRequestsFilters,
                    onRetry = { viewModel.loadPullRequests() },
                    onRefresh = viewModel::refreshPullRequests,
                    onLoadMore = viewModel::loadMorePullRequests,
                    onOpenPr = onOpenPr,
                    onOpenComposer = { viewModel.openPrComposer() },
                    onDismissComposer = viewModel::dismissPrComposer,
                    onRetryBranches = viewModel::loadPrComposerBranches,
                    onCompareBranches = { base, head ->
                        viewModel.openCompare(base, head, RepoActiveSubpage.PULL_REQUESTS)
                    },
                    onBaseBranchChange = viewModel::loadPrTemplates,
                    onOpenUrl = openUrl,
                    onUserClick = onUserClick,
                    onCreatePullRequest = { title, body, head, base, draft ->
                        viewModel.createPullRequest(title, body, head, base, draft) { result ->
                            coroutineScope.launch {
                                result
                                    .onSuccess { createdPr ->
                                        snackbarHostState.showSnackbar(
                                            resources.getString(R.string.repo_snackbar_created_pr, createdPr.number),
                                        )
                                    }.onFailure { error ->
                                        snackbarHostState.showSnackbar(error.toLocalizedErrorMessage(context))
                                    }
                            }
                        }
                    },
                    onDismiss = {
                        if (isDirectPullRequests) onBack() else viewModel.dismissPullRequestsSheet()
                    },
                    savedReplies = savedReplies,
                    onOpenSavedRepliesSettings = onOpenSavedReplies,
                    composerSuggestions = composerAutocomplete.suggestions,
                    isLoadingComposerSuggestions = composerAutocomplete.isLoading,
                    onComposerTriggerChanged = { trigger ->
                        viewModel.onComposerTriggerChanged(trigger?.kind, trigger?.query.orEmpty())
                    },
                )
            }
        }
    }
}

@Composable
private fun RepoCommitsSubpageHost(
    viewModel: RepoViewModel,
    resolvedOwner: String,
    resolvedName: String,
    activeBranch: String,
    isDirectCommitDetail: Boolean,
    isDirectCommits: Boolean,
    directCommitDetail: RepoInitialDestination.CommitDetail? = null,
    onBack: () -> Unit,
    onUserClick: (String) -> Unit,
    openUrl: (String) -> Unit,
    openExternalUrl: (String) -> Unit,
    onOpenSavedReplies: (() -> Unit)?,
    snackbarHostState: SnackbarHostState,
    coroutineScope: CoroutineScope,
) {
    val context = LocalContext.current
    val haptics = rememberLitHubHaptics()
    val resources = LocalResources.current
    val copiedValueFormat = stringResource(DesignSystemR.string.designsystem_clipboard_copied_value)
    val copyFailedMessage = stringResource(DesignSystemR.string.designsystem_clipboard_copy_failed)
    val clipboardFeedbackHost =
        remember(coroutineScope, snackbarHostState, haptics) {
            ClipboardFeedbackHost(
                coroutineScope = coroutineScope,
                snackbarHostState = snackbarHostState,
                haptics = haptics,
            )
        }
    val commitsState by viewModel.commitsState.collectAsStateWithLifecycle()
    val activeTargetCommentId =
        directCommitDetail
            ?.takeIf { commitsState.selectedCommitSha?.equals(it.sha, ignoreCase = true) == true }
            ?.targetCommentId
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                RepoCommitsScreen(
                    activeBranch = activeBranch,
                    state = commitsState,
                    owner = resolvedOwner,
                    repoName = resolvedName,
                    repoViewModel = viewModel,
                    targetCommentId = activeTargetCommentId,
                    onRetryCommits = viewModel::retryCommits,
                    onRefresh = viewModel::refreshCommits,
                    onLoadMore = viewModel::loadMoreCommits,
                    onSelectCommit = { sha -> viewModel.openCommitDetail(sha) },
                    onCloseCommitDetail = {
                        if (isDirectCommitDetail) {
                            onBack()
                        } else {
                            viewModel.closeCommitDetail()
                        }
                    },
                    isDirectCommitDetail = isDirectCommitDetail,
                    onRetryCommitDetail = {
                        commitsState.selectedCommitSha?.let { sha ->
                            viewModel.openCommitDetail(
                                sha = sha,
                                returnSubpage = commitsState.returnSubpage,
                            )
                        }
                    },
                    onCopySha = { sha ->
                        copyTextWithFeedback(
                            context = context,
                            request =
                                ClipboardCopyRequest(
                                    label = resources.getString(R.string.repo_clipboard_commit_sha_label),
                                    text = sha,
                                ),
                            messages =
                                ClipboardFeedbackMessages(
                                    copied = resources.getString(R.string.repo_snackbar_copied_commit, sha.take(7)),
                                    failed = copyFailedMessage,
                                ),
                            feedbackHost = clipboardFeedbackHost,
                        )
                    },
                    onCopyCommitUrl = { url ->
                        copyTextWithFeedback(
                            context = context,
                            request =
                                ClipboardCopyRequest(
                                    label = resources.getString(R.string.repo_clipboard_commit_url_label),
                                    text = url,
                                ),
                            messages =
                                ClipboardFeedbackMessages(
                                    copied = String.format(copiedValueFormat, url),
                                    failed = copyFailedMessage,
                                ),
                            feedbackHost = clipboardFeedbackHost,
                        )
                    },
                    onOpenCommitInBrowser = openExternalUrl,
                    onOpenUrl = openUrl,
                    onOpenSavedReplies = onOpenSavedReplies,
                    onOpenBranchSwitcher = viewModel::openBranchSheet,
                    onOpenCompare = {
                        viewModel.openCompare(returnSubpage = RepoActiveSubpage.COMMITS)
                    },
                    onUserClick = { login ->
                        if (!isDirectCommitDetail && !isDirectCommits) {
                            viewModel.dismissCommitsSheet()
                        }
                        onUserClick(login)
                    },
                    onDismiss = {
                        if (isDirectCommitDetail || isDirectCommits) {
                            onBack()
                        } else {
                            viewModel.dismissCommitsSheet()
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun RepoCompareSubpageHost(
    viewModel: RepoViewModel,
    resolvedOwner: String,
    resolvedName: String,
    defaultBranch: String,
    isDirectCompare: Boolean,
    onBack: () -> Unit,
    onUserClick: (String) -> Unit,
    openExternalUrl: (String) -> Unit,
) {
    val compareState by viewModel.compareState.collectAsStateWithLifecycle()
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                RepoCompareScreen(
                    owner = resolvedOwner,
                    repoName = resolvedName,
                    defaultBranch = defaultBranch,
                    state = compareState,
                    onSelectBase = viewModel::setCompareBase,
                    onSelectHead = viewModel::setCompareHead,
                    onSwapRefs = viewModel::swapCompareRefs,
                    onSelectTab = viewModel::selectCompareTab,
                    onSelectCommit = { sha ->
                        viewModel.openCommitDetail(
                            sha = sha,
                            returnSubpage = RepoActiveSubpage.COMPARE,
                        )
                    },
                    onCreatePullRequest = { base, head ->
                        viewModel.openPrComposer(
                            initialBase = base,
                            initialHead = head,
                            returnSubpage = RepoActiveSubpage.COMPARE,
                        )
                    },
                    onOpenInBrowser = openExternalUrl,
                    onRefresh = viewModel::refreshCompare,
                    onRetry = viewModel::retryCompare,
                    onRetryRefs = viewModel::retryCompareRefs,
                    onUserClick = { login ->
                        if (!isDirectCompare) {
                            viewModel.dismissCompare()
                        }
                        onUserClick(login)
                    },
                    onDismiss = {
                        if (isDirectCompare) {
                            onBack()
                        } else {
                            viewModel.dismissCompare()
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun RepoActionsSubpageHost(
    viewModel: RepoViewModel,
    repo: RepoSummary?,
    resolvedOwner: String,
    resolvedName: String,
    activeBranch: String,
    canManageActions: Boolean,
    directWorkflowRunId: Long?,
    isAtActionsExit: Boolean,
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
    openUrl: (String) -> Unit,
    openExternalUrl: (String) -> Unit,
    startManagedDownload: (
        url: String,
        fileName: String,
        expectedSizeBytes: Long,
        expectedSha256: String?,
        conflictStrategy: DownloadConflictStrategy,
    ) -> Unit,
    snackbarHostState: SnackbarHostState,
    coroutineScope: CoroutineScope,
) {
    val context = LocalContext.current
    val haptics = rememberLitHubHaptics()
    val resources = LocalResources.current
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    val actionsState by viewModel.actionsState.collectAsStateWithLifecycle()
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                RepoActionsScreen(
                    repoFullName = "$resolvedOwner/$resolvedName",
                    defaultBranch = repo?.defaultBranch?.ifBlank { activeBranch } ?: activeBranch,
                    activeBranch = activeBranch,
                    canManageActions = canManageActions,
                    state = actionsState,
                    onRetry = viewModel::loadWorkflowRuns,
                    onRefresh = viewModel::refreshActions,
                    onLoadMore = viewModel::loadMoreWorkflowRuns,
                    onWorkflowFilterChange = viewModel::updateActionsWorkflowFilter,
                    onBranchFilterChange = viewModel::updateActionsBranchFilter,
                    onStatusFilterChange = viewModel::updateActionsStatusFilter,
                    onEventFilterChange = viewModel::updateActionsEventFilter,
                    onActorFilterChange = viewModel::updateActionsActorFilter,
                    onClearFilters = viewModel::clearActionsFilters,
                    onOpenRun = viewModel::openWorkflowRun,
                    onOpenJobLogs = viewModel::openWorkflowJobLogs,
                    onRetryJobs = viewModel::retryJobs,
                    onRetryJobLogs = viewModel::retryJobLogs,
                    onCopyLogs = { logs ->
                        copyTextWithFeedback(
                            context = context,
                            request = ClipboardCopyRequest(label = "logs", text = logs, sensitive = true),
                            messages =
                                ClipboardFeedbackMessages(
                                    copied = resources.getString(R.string.repo_snackbar_copy_logs_success),
                                    failed = resources.getString(R.string.repo_snackbar_copy_logs_failed),
                                    truncated = resources.getString(R.string.repo_snackbar_copy_logs_truncated),
                                ),
                            feedbackHost =
                                ClipboardFeedbackHost(
                                    coroutineScope = coroutineScope,
                                    snackbarHostState = snackbarHostState,
                                    haptics = haptics,
                                ),
                        )
                    },
                    snackbarHostState = snackbarHostState,
                    onOpenUrl = openExternalUrl,
                    onCancelRun = { run ->
                        viewModel.cancelWorkflowRun(run) { result ->
                            coroutineScope.launch {
                                result
                                    .onSuccess {
                                        snackbarHostState.showSnackbar(
                                            resources.getString(R.string.repo_snackbar_cancelled_run),
                                        )
                                    }.onFailure { error ->
                                        snackbarHostState.showSnackbar(error.toLocalizedErrorMessage(context))
                                    }
                            }
                        }
                    },
                    onRerunAll = { run ->
                        viewModel.rerunWorkflowRun(run) { result ->
                            coroutineScope.launch {
                                result
                                    .onSuccess {
                                        snackbarHostState.showSnackbar(
                                            resources.getString(R.string.repo_snackbar_rerun_requested),
                                        )
                                    }.onFailure { error ->
                                        snackbarHostState.showSnackbar(error.toLocalizedErrorMessage(context))
                                    }
                            }
                        }
                    },
                    onRerunFailedJobs = { run ->
                        viewModel.rerunWorkflowFailedJobs(run) { result ->
                            coroutineScope.launch {
                                result
                                    .onSuccess {
                                        snackbarHostState.showSnackbar(
                                            resources.getString(R.string.repo_snackbar_rerunning_failed),
                                        )
                                    }.onFailure { error ->
                                        snackbarHostState.showSnackbar(error.toLocalizedErrorMessage(context))
                                    }
                            }
                        }
                    },
                    onOpenDispatchSheet = viewModel::openDispatchWorkflowSheet,
                    onDismissDispatchSheet = viewModel::dismissDispatchWorkflowSheet,
                    onRetryWorkflows = viewModel::loadRepoWorkflows,
                    onLoadWorkflowInputs = viewModel::loadWorkflowDispatchInputs,
                    onDispatchWorkflow = { workflowId, ref, inputs ->
                        viewModel.dispatchWorkflow(workflowId, ref, inputs) { result ->
                            coroutineScope.launch {
                                result
                                    .onSuccess {
                                        snackbarHostState.showSnackbar(
                                            resources.getString(R.string.repo_snackbar_dispatched_workflow, ref),
                                        )
                                    }.onFailure { error ->
                                        snackbarHostState.showSnackbar(error.toLocalizedErrorMessage(context))
                                    }
                            }
                        }
                    },
                    onViewWorkflowYaml = { path ->
                        val cleanPath = path.trim().trimStart('/')
                        if (cleanPath.isNotEmpty()) {
                            val branch =
                                repo?.defaultBranch?.ifBlank { activeBranch }
                                    ?: activeBranch
                            if (onOpenUrl !== DefaultOpenUrl && branch.isNotBlank()) {
                                openUrl(
                                    GitHubUrlBuilder.blobUrl(
                                        owner = resolvedOwner,
                                        repo = resolvedName,
                                        ref = branch,
                                        path = cleanPath,
                                        webBaseUrl = webBaseUrl,
                                    ),
                                )
                            } else {
                                viewModel.openWorkflowYaml(cleanPath)
                            }
                        }
                    },
                    onDownloadArtifact = { artifact ->
                        viewModel.resolveArtifactDownloadUrl(artifact) { result ->
                            coroutineScope.launch {
                                result
                                    .onSuccess { resolvedUrl ->
                                        val fileName =
                                            if (artifact.name.endsWith(".zip", ignoreCase = true)) {
                                                artifact.name
                                            } else {
                                                "${artifact.name}.zip"
                                            }
                                        startManagedDownload(
                                            resolvedUrl,
                                            fileName,
                                            artifact.sizeInBytes,
                                            null,
                                            DownloadConflictStrategy.ASK,
                                        )
                                    }.onFailure { error ->
                                        snackbarHostState.showSnackbar(error.toLocalizedErrorMessage(context))
                                    }
                            }
                        }
                    },
                    directRunId = directWorkflowRunId,
                    onNavigateUp = {
                        if (isAtActionsExit) {
                            onBack()
                        } else {
                            viewModel.navigateUpInActions()
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun RepoReleasesSubpageHost(
    viewModel: RepoViewModel,
    resolvedOwner: String,
    resolvedName: String,
    activeBranch: String,
    canManageActions: Boolean,
    isDirectReleases: Boolean,
    isAtReleasesExit: Boolean,
    onBack: () -> Unit,
    onOpenCodeBrowser: (owner: String, repo: String, ref: String) -> Unit,
    onUserClick: (String) -> Unit,
    openUrl: (String) -> Unit,
    onOpenSavedReplies: (() -> Unit)? = null,
    startManagedDownload: (
        url: String,
        fileName: String,
        expectedSizeBytes: Long,
        expectedSha256: String?,
        conflictStrategy: DownloadConflictStrategy,
    ) -> Unit,
    snackbarHostState: SnackbarHostState,
    coroutineScope: CoroutineScope,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val releasesState by viewModel.releasesState.collectAsStateWithLifecycle()
    val savedReplies by viewModel.savedReplies.collectAsStateWithLifecycle()
    val composerAutocomplete by viewModel.composerAutocomplete.collectAsStateWithLifecycle()
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                RepoReleasesScreen(
                    owner = resolvedOwner,
                    repoName = resolvedName,
                    branch = activeBranch,
                    state = releasesState,
                    canManageReleases = canManageActions,
                    downloadsByUrlFlow = viewModel.downloadsByUrl,
                    onRetry = viewModel::loadReleases,
                    onRefresh = viewModel::refreshReleases,
                    onLoadMore = viewModel::loadMoreReleases,
                    onDownloadAsset = { asset ->
                        startManagedDownload(
                            asset.downloadUrl,
                            asset.name,
                            asset.sizeBytes,
                            asset.sha256Digest,
                            DownloadConflictStrategy.ASK,
                        )
                    },
                    onPauseDownload = viewModel::pauseDownload,
                    onResumeDownload = viewModel::resumeDownload,
                    onRetryDownload = viewModel::retryDownload,
                    onCancelDownload = viewModel::cancelDownload,
                    onOpenUrl = openUrl,
                    onTagClick = { tag ->
                        val trimmedTag = tag.trim()
                        if (trimmedTag.isNotEmpty()) {
                            onOpenCodeBrowser(resolvedOwner, resolvedName, trimmedTag)
                        }
                    },
                    onUserClick = { login ->
                        if (!isDirectReleases) {
                            viewModel.dismissReleasesSheet()
                        }
                        onUserClick(login)
                    },
                    onSelectRelease = viewModel::openReleaseDetail,
                    onDismissReleaseDetail = {
                        if (isAtReleasesExit) {
                            onBack()
                        } else {
                            viewModel.dismissReleaseDetail()
                        }
                    },
                    onOpenCreateRelease = { viewModel.openReleaseComposer(null) },
                    onOpenEditRelease = { release -> viewModel.openReleaseComposer(release) },
                    onDismissReleaseComposer = viewModel::dismissReleaseComposer,
                    savedReplies = savedReplies,
                    onOpenSavedRepliesSettings = onOpenSavedReplies,
                    composerSuggestions = composerAutocomplete.suggestions,
                    isLoadingComposerSuggestions = composerAutocomplete.isLoading,
                    onComposerTriggerChanged = { trigger ->
                        viewModel.onComposerTriggerChanged(trigger?.kind, trigger?.query.orEmpty())
                    },
                    onGenerateReleaseNotes = { tagName, onGenerated ->
                        viewModel.generateReleaseNotes(tagName) { result ->
                            result
                                .onSuccess { notes ->
                                    onGenerated(notes)
                                }.onFailure { error ->
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(error.toLocalizedErrorMessage(context))
                                    }
                                }
                        }
                    },
                    onSaveRelease = { editing, tagName, releaseName, body, draft, prerelease ->
                        if (editing == null) {
                            viewModel.createRelease(tagName, releaseName, body, draft, prerelease) { result ->
                                coroutineScope.launch {
                                    result
                                        .onSuccess { created ->
                                            snackbarHostState.showSnackbar(
                                                resources.getString(
                                                    R.string.repo_snackbar_published_release,
                                                    created.tagName,
                                                ),
                                            )
                                        }.onFailure { error ->
                                            snackbarHostState.showSnackbar(error.toLocalizedErrorMessage(context))
                                        }
                                }
                            }
                        } else {
                            viewModel.updateRelease(editing, tagName, releaseName, body, draft, prerelease) { result ->
                                coroutineScope.launch {
                                    result
                                        .onSuccess { updated ->
                                            snackbarHostState.showSnackbar(
                                                resources.getString(
                                                    R.string.repo_snackbar_updated_release,
                                                    updated.tagName,
                                                ),
                                            )
                                        }.onFailure { error ->
                                            snackbarHostState.showSnackbar(error.toLocalizedErrorMessage(context))
                                        }
                                }
                            }
                        }
                    },
                    onDeleteRelease = { release ->
                        viewModel.deleteRelease(release) { result ->
                            coroutineScope.launch {
                                result
                                    .onSuccess {
                                        snackbarHostState.showSnackbar(
                                            resources.getString(
                                                R.string.repo_snackbar_deleted_release,
                                                release.tagName,
                                            ),
                                        )
                                    }.onFailure { error ->
                                        snackbarHostState.showSnackbar(error.toLocalizedErrorMessage(context))
                                    }
                            }
                        }
                    },
                    onDismiss = {
                        if (isDirectReleases) {
                            onBack()
                        } else {
                            viewModel.dismissReleasesSheet()
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun RepoPeopleSubpageHost(
    viewModel: RepoViewModel,
    resolvedOwner: String,
    resolvedName: String,
    isDirectPeople: Boolean,
    onBack: () -> Unit,
    onUserClick: (String) -> Unit,
) {
    val peopleState by viewModel.peopleState.collectAsStateWithLifecycle()
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        RepoPeopleScreen(
            repoFullName = "$resolvedOwner/$resolvedName",
            state = peopleState,
            onSelectTab = viewModel::selectPeopleTab,
            onRetry = {
                if (peopleState.selectedTab == 0) {
                    viewModel.loadContributors()
                } else {
                    viewModel.loadStargazers()
                }
            },
            onRefresh = viewModel::refreshPeople,
            onUserClick = { login ->
                if (!isDirectPeople) {
                    viewModel.dismissPeopleSheet()
                }
                onUserClick(login)
            },
            onDismiss = {
                if (isDirectPeople) onBack() else viewModel.dismissPeopleSheet()
            },
        )
    }
}

@Composable
private fun RepoForksSubpageHost(
    viewModel: RepoViewModel,
    resolvedOwner: String,
    resolvedName: String,
    isDirectForks: Boolean,
    onBack: () -> Unit,
    onOpenRepo: (owner: String, name: String) -> Unit,
    onUserClick: (String) -> Unit,
) {
    val forksState by viewModel.forksState.collectAsStateWithLifecycle()
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                RepoForksScreen(
                    repoFullName = "$resolvedOwner/$resolvedName",
                    state = forksState,
                    onSelectSort = viewModel::selectForksSort,
                    onRetry = { viewModel.loadForks() },
                    onRefresh = viewModel::refreshForks,
                    onLoadMore = viewModel::loadMoreForks,
                    onRepoClick = onOpenRepo,
                    onUserClick = onUserClick,
                    onDismiss = {
                        if (isDirectForks) onBack() else viewModel.dismissForksSheet()
                    },
                )
            }
        }
    }
}

@Composable
private fun StarListsSheetHost(
    viewModel: RepoViewModel,
    repo: RepoSummary?,
    snackbarHostState: SnackbarHostState,
    coroutineScope: CoroutineScope,
) {
    val starSheet by viewModel.starSheetState.collectAsStateWithLifecycle()
    if (!starSheet.isOpen || repo == null) return
    val context = LocalContext.current
    val resources = LocalResources.current
    val haptics = rememberLitHubHaptics()
    StarListsSheet(
        repoFullName = repo.fullName,
        state = starSheet,
        onToggleList = viewModel::toggleStarListSelection,
        onCreateList = { name, description, isPrivate ->
            viewModel.createStarList(name, description, isPrivate) { result ->
                result.onSuccess { created ->
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(
                            resources.getString(R.string.repo_snackbar_created_list, created.name),
                        )
                    }
                }
            }
        },
        onDeleteList = { listId ->
            viewModel.deleteStarList(listId) { result ->
                coroutineScope.launch {
                    result
                        .onSuccess {
                            snackbarHostState.showSnackbar(
                                resources.getString(R.string.repo_snackbar_deleted_star_list),
                            )
                        }.onFailure { error ->
                            snackbarHostState.showSnackbar(error.toLocalizedErrorMessage(context))
                        }
                }
            }
        },
        onSave = {
            haptics.confirm()
            viewModel.saveStarLists { result ->
                coroutineScope.launch {
                    result
                        .onSuccess { count ->
                            val msg =
                                if (count == 0) {
                                    resources.getString(R.string.repo_snackbar_removed_from_lists, repo.fullName)
                                } else {
                                    resources.getQuantityString(
                                        R.plurals.repo_snackbar_saved_to_lists,
                                        count,
                                        repo.fullName,
                                        count,
                                    )
                                }
                            snackbarHostState.showSnackbar(msg)
                        }.onFailure { error ->
                            snackbarHostState.showSnackbar(error.toLocalizedErrorMessage(context))
                        }
                }
            }
        },
        onUnstar = {
            val offerUndo = !starSheet.requiresUnstarConfirmation
            haptics.toggleOff()
            viewModel.unstarRepo { result ->
                coroutineScope.launch {
                    result
                        .onSuccess {
                            if (offerUndo) {
                                val action =
                                    snackbarHostState.showSnackbar(
                                        message =
                                            resources.getString(
                                                R.string.repo_snackbar_removed_star,
                                                repo.fullName,
                                            ),
                                        actionLabel = resources.getString(R.string.repo_action_undo),
                                        duration = SnackbarDuration.Long,
                                    )
                                if (action == SnackbarResult.ActionPerformed) {
                                    haptics.toggleOn()
                                    viewModel.undoUnstarRepo { undoResult ->
                                        undoResult.onFailure { error ->
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar(
                                                    error.toLocalizedErrorMessage(context),
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                snackbarHostState.showSnackbar(
                                    resources.getString(R.string.repo_snackbar_removed_star, repo.fullName),
                                )
                            }
                        }.onFailure { error ->
                            snackbarHostState.showSnackbar(error.toLocalizedErrorMessage(context))
                        }
                }
            }
        },
        onRetry = viewModel::loadStarLists,
        onDismiss = viewModel::dismissStarSheet,
    )
}

@Composable
private fun BranchTagSwitcherSheetHost(
    viewModel: RepoViewModel,
    activeBranch: String,
    defaultBranch: String,
    canManageBranches: Boolean,
    snackbarHostState: SnackbarHostState,
    coroutineScope: CoroutineScope,
) {
    val branchSheet by viewModel.branchSheetState.collectAsStateWithLifecycle()
    if (!branchSheet.isOpen) return
    val context = LocalContext.current
    val resources = LocalResources.current
    val haptics = rememberLitHubHaptics()
    BranchTagSwitcherSheet(
        state = branchSheet,
        activeBranch = activeBranch,
        defaultBranch = defaultBranch,
        canManageBranches = canManageBranches,
        onSelectTab = viewModel::selectBranchSheetTab,
        onSelectRef = { ref ->
            haptics.segmentTick()
            viewModel.selectBranch(ref)
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    resources.getString(R.string.repo_snackbar_switched_to_ref, ref),
                )
            }
        },
        onCreateBranch = { newBranchName, fromBranch ->
            viewModel.createBranch(newBranchName, fromBranch) { result ->
                coroutineScope.launch {
                    result
                        .onSuccess {
                            snackbarHostState.showSnackbar(
                                resources.getString(R.string.repo_snackbar_created_branch, newBranchName),
                            )
                        }.onFailure { error ->
                            snackbarHostState.showSnackbar(error.toLocalizedErrorMessage(context))
                        }
                }
            }
        },
        onDeleteBranch = { branchName ->
            viewModel.deleteBranch(branchName) { result ->
                coroutineScope.launch {
                    result
                        .onSuccess {
                            snackbarHostState.showSnackbar(
                                resources.getString(R.string.repo_snackbar_deleted_branch, branchName),
                            )
                        }.onFailure { error ->
                            snackbarHostState.showSnackbar(error.toLocalizedErrorMessage(context))
                        }
                }
            }
        },
        onCompareRefs = { viewModel.openCompare() },
        onRetry = viewModel::loadBranchesAndTags,
        onDismiss = viewModel::dismissBranchSheet,
    )
}

internal fun isAtReleasesDirectExit(
    initialDestination: RepoInitialDestination?,
    backState: RepoSubpageBackState,
): Boolean {
    val releasesDestination = initialDestination as? RepoInitialDestination.Releases
    val directReleaseId = releasesDestination?.releaseId
    val directReleaseTag = releasesDestination?.tag?.trim()?.ifBlank { null }
    val isDirectLatestSelected =
        releasesDestination?.selectLatest == true &&
            backState.autoSelectedLatestReleaseId != null &&
            backState.selectedReleaseId == backState.autoSelectedLatestReleaseId
    val isDirectTagSelected =
        directReleaseTag != null &&
            backState.autoSelectedTagReleaseId != null &&
            backState.selectedReleaseId == backState.autoSelectedTagReleaseId
    return releasesDestination != null &&
        !backState.isReleaseComposerOpen &&
        (
            backState.selectedReleaseId == null ||
                (directReleaseId != null && backState.selectedReleaseId == directReleaseId.toString()) ||
                isDirectLatestSelected ||
                isDirectTagSelected
        )
}

internal fun shouldDismissRepoSubpageOnBack(
    activeSubpage: RepoActiveSubpage,
    backState: RepoSubpageBackState,
    hasNestedDiscussionsLayer: Boolean,
): Boolean =
    when (activeSubpage) {
        RepoActiveSubpage.NONE -> false
        RepoActiveSubpage.CODE ->
            !backState.hasSelectedCodeFile && backState.codeCurrentPath.isEmpty()
        RepoActiveSubpage.ISSUES -> !backState.isIssueComposerOpen
        RepoActiveSubpage.PULL_REQUESTS -> !backState.isPrComposerOpen
        RepoActiveSubpage.COMMITS -> !backState.hasSelectedCommit
        RepoActiveSubpage.ACTIONS ->
            !backState.hasSelectedActionJob && !backState.hasSelectedActionRun
        RepoActiveSubpage.RELEASES ->
            !backState.isReleaseComposerOpen && backState.selectedReleaseId == null
        RepoActiveSubpage.DISCUSSIONS -> !hasNestedDiscussionsLayer
        else -> true
    }

internal fun shouldDismissRepoSubpageOnBack(
    activeSubpage: RepoActiveSubpage,
    uiState: RepoUiState,
    hasNestedDiscussionsLayer: Boolean,
): Boolean =
    shouldDismissRepoSubpageOnBack(
        activeSubpage = activeSubpage,
        backState =
            RepoSubpageBackState(
                hasSelectedCommit = uiState.commitsSheet.selectedCommitSha != null,
                isIssueComposerOpen = uiState.issuesSheet.isComposerOpen,
                isPrComposerOpen = uiState.pullRequestsSheet.isComposerOpen,
                hasSelectedCodeFile = uiState.codeBrowser.selectedFile != null,
                codeCurrentPath = uiState.codeBrowser.currentPath,
                codeResolvedInitialPath = uiState.codeBrowser.resolvedInitialPath,
                hasSelectedActionJob = uiState.actionsSheet.selectedJob != null,
                hasSelectedActionRun = uiState.actionsSheet.selectedRun != null,
                isReleaseComposerOpen = uiState.releasesSheet.isComposerOpen,
                selectedReleaseId = uiState.releasesSheet.selectedRelease?.id,
                autoSelectedLatestReleaseId = uiState.releasesSheet.autoSelectedLatestReleaseId,
                autoSelectedTagReleaseId = uiState.releasesSheet.autoSelectedTagReleaseId,
            ),
        hasNestedDiscussionsLayer = hasNestedDiscussionsLayer,
    )
