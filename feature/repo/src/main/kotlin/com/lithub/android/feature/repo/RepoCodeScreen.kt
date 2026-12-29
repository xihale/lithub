package com.lithub.android.feature.repo
import android.text.format.Formatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.ClipboardCopyRequest
import com.lithub.android.core.designsystem.component.ClipboardFeedbackHost
import com.lithub.android.core.designsystem.component.ClipboardFeedbackMessages
import com.lithub.android.core.designsystem.component.LitHubDetailExternalActions
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubFullScreenSheetScaffold
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubLineWrapToggleButton
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubLoadableSectionState
import com.lithub.android.core.designsystem.component.LitHubPaginationEffect
import com.lithub.android.core.designsystem.component.LitHubPaginationState
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.LitHubTouchTarget
import com.lithub.android.core.designsystem.component.LitHubTouchTargetClusterSpacing
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.copyTextWithFeedback
import com.lithub.android.core.designsystem.component.defaultLitHubTopAppBarWindowInsets
import com.lithub.android.core.designsystem.component.isImageFilePath
import com.lithub.android.core.designsystem.component.isMarkdownFilePath
import com.lithub.android.core.designsystem.component.isSvgFilePath
import com.lithub.android.core.designsystem.component.litHubPaginationFooter
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.component.resolve
import com.lithub.android.core.designsystem.component.resolveLoadableSectionState
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCodeShape
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalCodeWordWrapDefault
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.designsystem.theme.scrollToRespectingMotion
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.RepoContentItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import com.lithub.android.core.designsystem.R as DesignSystemR

// --- 2. Enhanced Code Browser Sheet ---

@Composable
internal fun CodeBrowserScreen(
    owner: String,
    repoName: String,
    branch: String,
    browserState: RepoCodeBrowserState,
    canEditCode: Boolean = false,
    onNavigateUp: () -> Unit,
    onNavigateToPath: (String) -> Unit,
    onOpenItem: (RepoContentItem) -> Unit,
    onOpenBranchSwitcher: (() -> Unit)? = null,
    onOpenCommit: (String) -> Unit = {},
    onRetry: () -> Unit,
    onRefresh: () -> Unit,
    onCopyFile: (String) -> Unit,
    onOpenInBrowser: (String) -> Unit,
    onOpenUrl: (String) -> Unit = onOpenInBrowser,
    onUserClick: (String) -> Unit = {},
    onOpenFileAtLine: (path: String, lineNumber: Int?) -> Unit = { path, _ ->
        onOpenItem(
            RepoContentItem(
                name = path.substringAfterLast('/'),
                path = path,
                type = "file",
            ),
        )
    },
    initialFilePath: String? = null,
    powerViewModel: RepoCodePowerViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    val externalUrlOpener = LocalExternalUrlOpener.current
    val openExternalBrowser: (String) -> Unit = { url ->
        externalUrlOpener?.invoke(url) ?: onOpenInBrowser(url)
    }
    val coroutineScope = rememberCoroutineScope()
    val zenMode = LitHubTheme.zenMode
    val selectedFile = browserState.selectedFile
    val activeFilePath =
        selectedFile?.path?.takeIf { it.isNotBlank() }
            ?: initialFilePath?.takeIf { it.isNotBlank() }
    val currentExternalUrl =
        when {
            owner.isBlank() || repoName.isBlank() -> ""
            activeFilePath != null ->
                GitHubUrlBuilder.blobUrl(
                    owner = owner,
                    repo = repoName,
                    ref = branch,
                    path = activeFilePath,
                    startLine = browserState.targetStartLine,
                    endLine = browserState.targetEndLine,
                    webBaseUrl = webBaseUrl,
                )
            else ->
                GitHubUrlBuilder.treeUrl(
                    owner = owner,
                    repo = repoName,
                    ref = branch,
                    path = browserState.currentPath,
                    webBaseUrl = webBaseUrl,
                )
        }
    val isImageFile = selectedFile?.let { isImageFilePath(it.path) } == true
    val isSvgFile = selectedFile?.let { isSvgFilePath(it.path) } == true
    val isMarkdownFile = selectedFile?.let { isMarkdownFilePath(it.path) } == true
    val isBinaryImage = isImageFile && !isSvgFile
    val canTogglePreviewSource = isSvgFile || isMarkdownFile
    var showSource by rememberSaveable(selectedFile?.path, browserState.targetStartLine != null) {
        mutableStateOf(browserState.targetStartLine != null)
    }
    val isBlameEligible =
        selectedFile != null &&
            !isBinaryImage &&
            selectedFile.lines.isNotEmpty() &&
            (!canTogglePreviewSource || showSource)
    val defaultWordWrap = LocalCodeWordWrapDefault.current
    var wrapLinesOverride by rememberSaveable(selectedFile?.path) { mutableStateOf<Boolean?>(null) }
    val wrapLines = wrapLinesOverride ?: defaultWordWrap
    var isExplicitImmersive by rememberSaveable(selectedFile?.path) { mutableStateOf(false) }
    val scrollChromeState =
        rememberZenScrollChromeState(
            enabled = zenMode.isImmersiveReadingActive && selectedFile != null,
        )
    val explicitImmersiveActive = zenMode.isImmersiveReadingActive && isExplicitImmersive && selectedFile != null
    val hideTopChrome =
        explicitImmersiveActive ||
            (zenMode.isImmersiveReadingActive && selectedFile != null && !scrollChromeState.isChromeVisible)

    LaunchedEffect(zenMode.isImmersiveReadingActive, selectedFile?.path, showSource, isBlameEligible) {
        if (!zenMode.isImmersiveReadingActive || selectedFile == null) {
            isExplicitImmersive = false
        }
        scrollChromeState.show()
    }

    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val powerState by powerViewModel.uiState.collectAsStateWithLifecycle()
    val haptics = rememberLitHubHaptics()
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboardFeedbackHost =
        remember(coroutineScope, snackbarHostState, haptics) {
            ClipboardFeedbackHost(
                coroutineScope = coroutineScope,
                snackbarHostState = snackbarHostState,
                haptics = haptics,
            )
        }

    LaunchedEffect(powerState.actionMessage, powerState.actionError) {
        val message = powerState.actionMessage ?: powerState.actionError?.resolve(context) ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        powerViewModel.consumeActionMessage()
    }

    LaunchedEffect(owner, repoName, branch, selectedFile?.path, isBlameEligible) {
        powerViewModel.syncBlameContext(
            owner = owner,
            repo = repoName,
            path = selectedFile?.path,
            ref = branch,
            eligible = isBlameEligible,
        )
    }

    val canStepBackBlame =
        selectedFile != null &&
            powerState.blame.isEnabled &&
            powerState.blame.priorRefStack.isNotEmpty()
    val backAction =
        resolveCodeBackAction(
            explicitImmersiveActive = explicitImmersiveActive,
            blameEnabled = selectedFile != null && powerState.blame.isEnabled,
            hasPriorBlameRefs = powerState.blame.priorRefStack.isNotEmpty(),
        )
    val isBlameRefreshing = selectedFile != null && powerState.blame.isEnabled && powerState.blame.isRefreshing

    Box(modifier = Modifier.fillMaxSize()) {
        RepoSubpageScaffold(
            isRefreshing = browserState.isRefreshing || isBlameRefreshing,
            onRefresh = {
                onRefresh()
                if (selectedFile != null && powerState.blame.isEnabled) {
                    powerViewModel.refreshBlame(
                        owner = owner,
                        repo = repoName,
                        path = selectedFile.path,
                    )
                }
            },
            modifier = Modifier.nestedScroll(scrollChromeState.nestedScrollConnection),
            contentModifier =
                if (hideTopChrome) {
                    Modifier.windowInsetsPadding(defaultLitHubTopAppBarWindowInsets())
                } else {
                    Modifier
                },
            transientBackEnabled = explicitImmersiveActive || canStepBackBlame,
            onTransientBack = {
                when (backAction) {
                    CodeBackAction.EXIT_IMMERSIVE -> isExplicitImmersive = false
                    CodeBackAction.STEP_BACK_BLAME ->
                        selectedFile?.let { file ->
                            powerViewModel.stepBackPriorBlame(
                                owner = owner,
                                repo = repoName,
                                path = file.path,
                            )
                        }
                    CodeBackAction.NAVIGATE_UP -> Unit
                }
            },
            snackbarHost = {
                LitHubSnackbarHost(hostState = snackbarHostState)
            },
            topBar = {
                ZenAutoHideHeader(
                    state = scrollChromeState,
                    forceVisible = selectedFile == null,
                    forceHidden = explicitImmersiveActive,
                ) {
                    LitHubTopAppBar(
                        navigationIcon = {
                            IconButton(
                                onClick = {
                                    when (backAction) {
                                        CodeBackAction.EXIT_IMMERSIVE -> isExplicitImmersive = false
                                        CodeBackAction.STEP_BACK_BLAME ->
                                            selectedFile?.let { file ->
                                                powerViewModel.stepBackPriorBlame(
                                                    owner = owner,
                                                    repo = repoName,
                                                    path = file.path,
                                                )
                                            }
                                        CodeBackAction.NAVIGATE_UP -> onNavigateUp()
                                    }
                                },
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.ArrowBack,
                                    contentDescription = stringResource(R.string.repo_back_cd),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = {
                            val canSwitchBranch = onOpenBranchSwitcher != null && branch.isNotBlank()
                            val switchBranchLabel = stringResource(R.string.repo_switch_branch_or_tag_cd)
                            val branchClickableModifier =
                                Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(LitHubControlShape)
                                    .then(
                                        if (canSwitchBranch) {
                                            Modifier.clickable(
                                                role = Role.Button,
                                                onClickLabel = switchBranchLabel,
                                                onClick = onOpenBranchSwitcher,
                                            )
                                        } else {
                                            Modifier
                                        },
                                    ).padding(vertical = 2.dp)

                            val title: String
                            val titleStyle: TextStyle
                            val trailingMeta: String
                            val fallbackSubtitle: String
                            val fallbackSubtitleStyle: TextStyle
                            when {
                                selectedFile != null -> {
                                    val fileMeta =
                                        if (zenMode.isMinimalistUiActive) {
                                            ""
                                        } else if (browserState.selectedFileSize > 0L) {
                                            Formatter.formatShortFileSize(context, browserState.selectedFileSize)
                                        } else if (isBinaryImage) {
                                            stringResource(R.string.repo_code_image_meta)
                                        } else {
                                            val count = selectedFile.lines.size
                                            pluralStringResource(R.plurals.repo_code_line_count, count, count)
                                        }
                                    title = selectedFile.path.substringAfterLast('/')
                                    titleStyle =
                                        MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    trailingMeta = fileMeta
                                    fallbackSubtitle =
                                        listOf(branch, fileMeta)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" · ")
                                            .ifBlank { selectedFile.path }
                                    fallbackSubtitleStyle = LitHubMetaTextStyle
                                }

                                !initialFilePath.isNullOrBlank() -> {
                                    title = initialFilePath.substringAfterLast('/')
                                    titleStyle =
                                        MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    trailingMeta = ""
                                    fallbackSubtitle = branch.ifBlank { initialFilePath }
                                    fallbackSubtitleStyle = LitHubMetaTextStyle
                                }

                                else -> {
                                    title =
                                        browserState.currentPath
                                            .substringAfterLast('/', missingDelimiterValue = "")
                                            .ifBlank { repoName }
                                    titleStyle = MaterialTheme.typography.titleLarge
                                    trailingMeta = ""
                                    fallbackSubtitle = branch
                                    fallbackSubtitleStyle = LitHubMonoMetaTextStyle
                                }
                            }
                            CodeBrowserTopBarTitle(
                                title = title,
                                titleStyle = titleStyle,
                                branch = branch,
                                canSwitchBranch = canSwitchBranch,
                                switchBranchLabel = switchBranchLabel,
                                trailingMeta = trailingMeta,
                                fallbackSubtitle = fallbackSubtitle,
                                fallbackSubtitleStyle = fallbackSubtitleStyle,
                                modifier = branchClickableModifier,
                            )
                        },
                        actions = {
                            if (selectedFile != null) {
                                val knownSha =
                                    remember(selectedFile.path, browserState.entries) {
                                        browserState.entries.firstOrNull { it.path == selectedFile.path }?.sha
                                    }
                                if (canTogglePreviewSource) {
                                    IconButton(
                                        onClick = { showSource = !showSource },
                                        colors =
                                            if (showSource) {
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
                                            imageVector = if (showSource) LitHubIcons.Description else LitHubIcons.Code,
                                            contentDescription =
                                                if (showSource) {
                                                    stringResource(R.string.repo_code_preview_file_cd)
                                                } else {
                                                    stringResource(R.string.repo_code_view_source_cd)
                                                },
                                        )
                                    }
                                }
                                if (!isBinaryImage && (!canTogglePreviewSource || showSource)) {
                                    LitHubLineWrapToggleButton(
                                        wrapped = wrapLines,
                                        onToggle = { wrapLinesOverride = !wrapLines },
                                    )
                                }
                                LitHubDetailExternalActions(
                                    url = currentExternalUrl,
                                    copyLabel = "File URL",
                                    shareSubject = "$owner/$repoName/${selectedFile.path}",
                                    feedbackHost = clipboardFeedbackHost,
                                    onOpenInBrowser = openExternalBrowser,
                                    showShareButton = false,
                                    leadingMenuItems = { dismiss ->
                                        if (isBlameEligible) {
                                            val blameEnabled = powerState.blame.isEnabled
                                            LitHubDropdownMenuItem(
                                                text =
                                                    stringResource(
                                                        if (blameEnabled) {
                                                            R.string.repo_code_blame_disable_cd
                                                        } else {
                                                            R.string.repo_code_blame_enable_cd
                                                        },
                                                    ),
                                                leadingIcon = LitHubIcons.Commit,
                                                leadingIconTint =
                                                    if (blameEnabled) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        null
                                                    },
                                                trailingIcon =
                                                    if (blameEnabled) {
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
                                                selected = blameEnabled,
                                                onClick = {
                                                    dismiss()
                                                    powerViewModel.toggleBlame(
                                                        owner = owner,
                                                        repo = repoName,
                                                        path = selectedFile.path,
                                                        ref = branch,
                                                    )
                                                },
                                            )
                                        }
                                        if (canEditCode && !isBinaryImage) {
                                            LitHubDropdownMenuItem(
                                                text = stringResource(R.string.repo_code_edit_edit_file),
                                                leadingIcon = LitHubIcons.Edit,
                                                onClick = {
                                                    dismiss()
                                                    powerViewModel.openEditFileSheet(
                                                        path = selectedFile.path,
                                                        content = selectedFile.lines.joinToString("\n"),
                                                        knownSha = knownSha,
                                                    )
                                                },
                                            )
                                        }
                                        LitHubDropdownMenuItem(
                                            text = stringResource(R.string.repo_code_file_history),
                                            leadingIcon = LitHubIcons.History,
                                            onClick = {
                                                dismiss()
                                                powerViewModel.openFileHistory(
                                                    owner = owner,
                                                    repo = repoName,
                                                    path = selectedFile.path,
                                                    ref = branch,
                                                )
                                            },
                                        )
                                        if (zenMode.isImmersiveReadingActive) {
                                            LitHubDropdownMenuItem(
                                                text = stringResource(R.string.repo_code_immersive_reading_cd),
                                                leadingIcon = LitHubIcons.Zen,
                                                onClick = {
                                                    dismiss()
                                                    isExplicitImmersive = true
                                                },
                                            )
                                        }
                                        LitHubDropdownMenuItem(
                                            text = stringResource(R.string.repo_code_jump_to_file_or_search),
                                            leadingIcon = LitHubIcons.Search,
                                            onClick = {
                                                dismiss()
                                                powerViewModel.openFinder(
                                                    owner = owner,
                                                    repo = repoName,
                                                    ref = branch,
                                                )
                                            },
                                        )
                                        LitHubDropdownMenuItem(
                                            text = stringResource(R.string.repo_code_copy_file),
                                            leadingIcon = LitHubIcons.ContentCopy,
                                            onClick = {
                                                dismiss()
                                                onCopyFile(selectedFile.lines.joinToString("\n"))
                                            },
                                        )
                                    },
                                    trailingMenuItems =
                                        if (canEditCode) {
                                            { dismiss ->
                                                LitHubDropdownMenuItem(
                                                    text = stringResource(R.string.repo_code_edit_delete_file),
                                                    leadingIcon = LitHubIcons.DeleteOutline,
                                                    destructive = true,
                                                    onClick = {
                                                        dismiss()
                                                        powerViewModel.openDeleteFileSheet(
                                                            path = selectedFile.path,
                                                            knownSha = knownSha,
                                                        )
                                                    },
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                )
                            } else {
                                IconButton(
                                    onClick = {
                                        powerViewModel.openFinder(
                                            owner = owner,
                                            repo = repoName,
                                            ref = branch,
                                        )
                                    },
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.Search,
                                        contentDescription = stringResource(R.string.repo_code_jump_to_file),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (canEditCode) {
                                    IconButton(
                                        onClick = {
                                            powerViewModel.openCreateFileSheet(browserState.currentPath)
                                        },
                                    ) {
                                        Icon(
                                            imageVector = LitHubIcons.Add,
                                            contentDescription = stringResource(R.string.repo_code_edit_new_file),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                val externalCopyLabel =
                                    if (activeFilePath != null) {
                                        "File URL"
                                    } else {
                                        "Directory URL"
                                    }
                                val externalSubject =
                                    when {
                                        activeFilePath != null -> "$owner/$repoName/$activeFilePath"
                                        browserState.currentPath.isNotBlank() ->
                                            "$owner/$repoName/${browserState.currentPath}"
                                        else -> "$owner/$repoName"
                                    }
                                LitHubDetailExternalActions(
                                    url = currentExternalUrl,
                                    copyLabel = externalCopyLabel,
                                    shareSubject = externalSubject,
                                    feedbackHost = clipboardFeedbackHost,
                                    onOpenInBrowser = openExternalBrowser,
                                )
                            }
                        },
                    )
                }
            },
        ) { _ ->
            Column(
                modifier = Modifier.fillMaxSize(),
            ) {
                val activeBreadcrumbPath =
                    selectedFile?.path?.takeIf { it.isNotBlank() }
                        ?: initialFilePath?.takeIf { it.isNotBlank() }
                        ?: browserState.currentPath
                val isViewingFile = selectedFile != null || !initialFilePath.isNullOrBlank()
                if (activeBreadcrumbPath.isNotEmpty()) {
                    CodeBreadcrumbBar(
                        repoName = repoName,
                        currentPath = activeBreadcrumbPath,
                        isFile = isViewingFile,
                        onSelectPath = onNavigateToPath,
                    )
                }

                val codeErrorText = browserState.errorMessage?.asString()
                val hasActiveContent = selectedFile != null || browserState.entries.isNotEmpty()
                val isInitialFileLoading =
                    selectedFile == null &&
                        !initialFilePath.isNullOrBlank() &&
                        browserState.errorMessage == null
                val codeSectionState =
                    resolveLoadableSectionState(
                        isLoading = browserState.isLoading || isInitialFileLoading,
                        isEmpty = !hasActiveContent,
                        errorMessage = codeErrorText,
                    )

                if (codeSectionState == LitHubLoadableSectionState.CONTENT_WITH_ERROR) {
                    LitHubInlineStatusPill(
                        message = codeErrorText.orEmpty(),
                        onRetry = onRetry,
                        retryLabel = stringResource(R.string.repo_action_retry),
                    )
                }

                when {
                    codeSectionState == LitHubLoadableSectionState.LOADING -> {
                        LitHubListSkeleton(itemCount = 8)
                    }

                    codeSectionState == LitHubLoadableSectionState.ERROR_EMPTY -> {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                        ) {
                            LitHubErrorState(
                                error = browserState.errorMessage ?: GitHubError.Unknown,
                                onRetry = onRetry,
                                secondaryActionLabel =
                                    if (currentExternalUrl.isNotBlank()) {
                                        stringResource(DesignSystemR.string.designsystem_action_open_in_browser)
                                    } else {
                                        null
                                    },
                                onSecondaryAction =
                                    currentExternalUrl.takeIf { it.isNotBlank() }?.let { url ->
                                        { openExternalBrowser(url) }
                                    },
                            )
                        }
                    }

                    selectedFile != null -> {
                        CodeFileViewer(
                            codeFile = selectedFile,
                            owner = owner,
                            repoName = repoName,
                            branch = branch,
                            wrapLines = wrapLines,
                            showSource = showSource,
                            targetStartLine = browserState.targetStartLine,
                            targetEndLine = browserState.targetEndLine,
                            targetLineRequestId = browserState.targetLineRequestId,
                            onCopyLink = { permalink, rangeLabel ->
                                copyTextWithFeedback(
                                    context = context,
                                    request =
                                        ClipboardCopyRequest(
                                            label = "code_permalink",
                                            text = permalink,
                                            sensitive = true,
                                        ),
                                    messages =
                                        ClipboardFeedbackMessages(
                                            copied = resources.getString(R.string.repo_code_copied_link, rangeLabel),
                                            failed = resources.getString(R.string.repo_code_copy_link_failed),
                                        ),
                                    feedbackHost = clipboardFeedbackHost,
                                )
                            },
                            onCopyLines = { content, lineCount ->
                                copyTextWithFeedback(
                                    context = context,
                                    request =
                                        ClipboardCopyRequest(
                                            label = "code_lines",
                                            text = content,
                                            sensitive = true,
                                        ),
                                    messages =
                                        ClipboardFeedbackMessages(
                                            copied =
                                                resources.getQuantityString(
                                                    R.plurals.repo_code_copied_lines,
                                                    lineCount,
                                                    lineCount,
                                                ),
                                            failed = resources.getString(R.string.repo_code_copy_lines_failed),
                                            truncated =
                                                resources.getQuantityString(
                                                    R.plurals.repo_code_copied_lines_truncated,
                                                    lineCount,
                                                    lineCount,
                                                ),
                                        ),
                                    feedbackHost = clipboardFeedbackHost,
                                )
                            },
                            onOpenUrl = onOpenUrl,
                            onUserClick = onUserClick,
                            onOpenInBrowser = onOpenInBrowser,
                            blameState = powerState.blame,
                            onOpenCommit = onOpenCommit,
                            onOpenPriorBlame = { parentSha ->
                                powerViewModel.openPriorBlame(
                                    owner = owner,
                                    repo = repoName,
                                    path = selectedFile.path,
                                    parentSha = parentSha,
                                )
                            },
                            onStepBackPriorBlame = {
                                powerViewModel.stepBackPriorBlame(
                                    owner = owner,
                                    repo = repoName,
                                    path = selectedFile.path,
                                )
                            },
                            onReturnToBaseBlame = {
                                powerViewModel.returnToOriginalBlameRef(
                                    owner = owner,
                                    repo = repoName,
                                    path = selectedFile.path,
                                )
                            },
                            onRetryBlame = {
                                powerViewModel.retryBlame(
                                    owner = owner,
                                    repo = repoName,
                                    path = selectedFile.path,
                                )
                            },
                            scrollChromeState = scrollChromeState,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                        )
                    }

                    browserState.entries.isEmpty() -> {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                        ) {
                            LitHubEmptyState(
                                title = stringResource(R.string.repo_code_empty_directory_title),
                                subtitle = stringResource(R.string.repo_code_empty_directory_subtitle, branch),
                                icon = LitHubIcons.FolderOpen,
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                            contentPadding = PaddingValues(bottom = navBarBottom + 16.dp),
                        ) {
                            itemsIndexed(
                                items = browserState.entries,
                                key = { _, item -> "${item.type}:${item.path}" },
                                contentType = { _, item -> item.type },
                            ) { index, item ->
                                CodeDirectoryRow(
                                    item = item,
                                    onClick = { onOpenItem(item) },
                                )
                                if (index < browserState.entries.lastIndex) {
                                    LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = explicitImmersiveActive,
            enter = LitHubMotion.fadeEnter(),
            exit = LitHubMotion.fadeExit(),
            modifier =
                Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 12.dp, bottom = 12.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { isExplicitImmersive = false },
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = CircleShape,
                    color = LitHubTheme.extendedColors.cardSurface.copy(alpha = 0.94f),
                    border = BorderStroke(0.5.dp, LitHubTheme.extendedColors.cardBorder),
                    tonalElevation = 0.dp,
                    shadowElevation = 1.dp,
                ) {
                    Row(
                        modifier =
                            Modifier
                                .height(36.dp)
                                .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = LitHubIcons.Zen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.repo_code_show_controls),
                            style =
                                MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // B2: Jump to File & Repo Code Search Sheet
        if (powerState.isFinderOpen) {
            CodeFinderSheet(
                owner = owner,
                repoName = repoName,
                branch = branch,
                state = powerState,
                fileQueryFlow = powerViewModel.fileQuery,
                codeQueryFlow = powerViewModel.codeQuery,
                onSelectMode = { mode ->
                    powerViewModel.setFinderMode(mode = mode, owner = owner, repo = repoName, ref = branch)
                },
                onFileQueryChange = powerViewModel::setFileQuery,
                onCodeQueryChange = powerViewModel::setCodeQuery,
                onSubmitCodeSearch = { powerViewModel.searchCodeInRepo(owner = owner, repo = repoName) },
                onRetryTree = {
                    powerViewModel.ensureFileTreeLoaded(owner = owner, repo = repoName, ref = branch, force = true)
                },
                onOpenFilePath = { path, lineNumber ->
                    powerViewModel.closeFinder()
                    onOpenFileAtLine(path, lineNumber)
                },
                onDismiss = powerViewModel::closeFinder,
            )
        }

        // B3: Quick File Create / Edit / Delete + Commit / New Branch PR Sheet
        if (canEditCode) {
            RepoCodeEditSheet(
                baseBranch = branch,
                state = powerState.editSheet,
                pathFlow = powerViewModel.editPath,
                contentFlow = powerViewModel.editContent,
                commitMessageFlow = powerViewModel.editCommitMessage,
                newBranchNameFlow = powerViewModel.editNewBranchName,
                prTitleFlow = powerViewModel.editPrTitle,
                prBodyFlow = powerViewModel.editPrBody,
                hasUnsavedChangesFlow = powerViewModel.hasUnsavedEditChanges,
                onPathChange = powerViewModel::updateEditPath,
                onContentChange = powerViewModel::updateEditContent,
                onCommitMessageChange = powerViewModel::updateEditCommitMessage,
                onCommitTargetChange = powerViewModel::updateEditCommitTarget,
                onNewBranchNameChange = powerViewModel::updateEditNewBranchName,
                onPrTitleChange = powerViewModel::updateEditPrTitle,
                onPrBodyChange = powerViewModel::updateEditPrBody,
                onSubmit = {
                    powerViewModel.submitFileEdit(
                        owner = owner,
                        repo = repoName,
                        baseBranch = branch,
                    ) { mode, path, committedDirectly ->
                        if (committedDirectly) {
                            when (mode) {
                                FileEditMode.CREATE -> onNavigateToPath(browserState.currentPath)
                                FileEditMode.EDIT ->
                                    onOpenItem(
                                        RepoContentItem(
                                            name = path.substringAfterLast('/'),
                                            path = path,
                                            type = "file",
                                        ),
                                    )
                                FileEditMode.DELETE -> {
                                    val parentDir = path.substringBeforeLast('/', missingDelimiterValue = "")
                                    onNavigateToPath(parentDir)
                                }
                            }
                        }
                    }
                },
                onDismiss = powerViewModel::requestDismissEditSheet,
                onKeepEditing = powerViewModel::keepEditingEditSheet,
                onConfirmDiscard = powerViewModel::dismissEditSheet,
            )
        }

        // B4: Single-File Commit History Sheet
        if (powerState.isFileHistoryOpen) {
            FileCommitHistorySheet(
                branch = branch,
                state = powerState,
                onRetry = { powerViewModel.retryFileHistory(owner = owner, repo = repoName, ref = branch) },
                onLoadMore = { powerViewModel.loadMoreFileHistory(owner = owner, repo = repoName, ref = branch) },
                onOpenCommit = { sha ->
                    powerViewModel.closeFileHistory()
                    onOpenCommit(sha)
                },
                onDismiss = powerViewModel::closeFileHistory,
            )
        }
    }
}

@Composable
private fun CodeBrowserTopBarTitle(
    title: String,
    titleStyle: TextStyle,
    branch: String,
    canSwitchBranch: Boolean,
    switchBranchLabel: String,
    trailingMeta: String,
    fallbackSubtitle: String,
    fallbackSubtitleStyle: TextStyle,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = title,
            style = titleStyle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (canSwitchBranch) {
            Row(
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
                    text = branch,
                    style = LitHubMonoMetaTextStyle,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                    imageVector = LitHubIcons.KeyboardArrowDown,
                    contentDescription = switchBranchLabel,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
                if (trailingMeta.isNotBlank()) {
                    Text(
                        text = "· $trailingMeta",
                        style = LitHubMetaTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            Text(
                text = fallbackSubtitle,
                style = fallbackSubtitleStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun CodeBreadcrumbBar(
    repoName: String,
    currentPath: String,
    isFile: Boolean,
    onSelectPath: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val segments =
        remember(currentPath) {
            currentPath.split('/').filter { it.isNotBlank() }
        }
    val scrollState = rememberScrollState()
    val currentReducedMotion by rememberUpdatedState(LitHubTheme.reducedMotion)
    LaunchedEffect(currentPath) {
        withTimeoutOrNull(300L) {
            snapshotFlow { scrollState.maxValue }.first { it > 0 }
        }
        scrollState.scrollToRespectingMotion(scrollState.maxValue, currentReducedMotion)
    }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(extended.surfaceInset.copy(alpha = 0.6f))
                .horizontalScroll(scrollState)
                .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LitHubTouchTargetClusterSpacing),
    ) {
        LitHubTouchTarget(
            onClick = { onSelectPath("") },
            role = Role.Button,
        ) {
            Text(
                text = repoName,
                style =
                    LitHubMonoMetaTextStyle.copy(
                        fontWeight = if (segments.isEmpty()) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                color =
                    if (segments.isEmpty()) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
        segments.forEachIndexed { index, segment ->
            Text(
                text = "/",
                style = LitHubMonoMetaTextStyle,
                color = extended.textTertiary,
            )
            val isLast = index == segments.lastIndex
            val isClickable = !(isLast && isFile)
            val targetPath = segments.take(index + 1).joinToString("/")
            val segmentText: @Composable () -> Unit = {
                Text(
                    text = segment,
                    style =
                        LitHubMonoMetaTextStyle.copy(
                            fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                    color =
                        when {
                            isLast -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.primary
                        },
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
            if (isClickable) {
                LitHubTouchTarget(
                    onClick = { onSelectPath(targetPath) },
                    role = Role.Button,
                ) {
                    segmentText()
                }
            } else {
                segmentText()
            }
        }
    }
}

@Composable
private fun CodeDirectoryRow(
    item: RepoContentItem,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            imageVector = if (item.isDirectory) LitHubIcons.Folder else LitHubIcons.Description,
            contentDescription = null,
            tint =
                if (item.isDirectory) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = item.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!item.isDirectory && item.size > 0L) {
            Text(
                text = Formatter.formatShortFileSize(context, item.size),
                style = LitHubMetaTextStyle,
                color = LitHubTheme.extendedColors.textTertiary,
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
internal fun RepoCodeSearchResultRow(
    match: CodeSearchMatch,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = match.filePath,
                style = LitHubMonoMetaTextStyle.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (match.lineNumber > 0) {
                Box(
                    modifier =
                        Modifier
                            .clip(LitHubControlShape)
                            .background(extended.surfaceInset)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "L${match.lineNumber}",
                        style = LitHubMonoMetaTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (match.matchedLine.isNotBlank()) {
            RepoCodeSearchMatchSnippet(matchedLine = match.matchedLine)
        }
    }
}

@Composable
private fun RepoCodeSearchMatchSnippet(matchedLine: String) {
    val extended = LitHubTheme.extendedColors
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(LitHubCodeShape)
                .background(extended.codeWell)
                .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = matchedLine.trim(),
            style = LitHubCodeTextStyle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FileCommitHistorySheet(
    branch: String,
    state: RepoCodePowerUiState,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenCommit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors

    LitHubFullScreenSheetScaffold(
        title = stringResource(R.string.repo_code_file_history),
        subtitle = "${state.fileHistoryPath} · $branch",
        onBack = onDismiss,
        navigationContentDescription = stringResource(R.string.repo_back_cd),
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .imePadding(),
        ) {
            when {
                state.isLoadingFileHistory -> LitHubListSkeleton(itemCount = 6)
                state.fileHistoryError != null ->
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                    ) {
                        LitHubErrorState(error = state.fileHistoryError, onRetry = onRetry)
                    }
                state.fileHistoryCommits.isEmpty() ->
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                    ) {
                        LitHubEmptyState(
                            title = stringResource(R.string.repo_code_no_history_title),
                            subtitle =
                                stringResource(
                                    R.string.repo_code_no_history_subtitle,
                                    state.fileHistoryPath,
                                    branch,
                                ),
                            icon = LitHubIcons.History,
                        )
                    }
                else -> {
                    val historyListState = rememberLazyListState()
                    val historyPaginationState =
                        LitHubPaginationState(
                            hasMore = state.fileHistoryHasMore,
                            isLoading = state.isLoadingFileHistory,
                            isLoadingMore = state.isLoadingMoreFileHistory,
                            loadMoreError = state.fileHistoryLoadMoreError,
                        )
                    LitHubPaginationEffect(
                        listState = historyListState,
                        itemCount = state.fileHistoryCommits.size,
                        state = historyPaginationState,
                        onLoadMore = onLoadMore,
                    )
                    LazyColumn(
                        state = historyListState,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        contentPadding = PaddingValues(bottom = 16.dp),
                    ) {
                        itemsIndexed(
                            items = state.fileHistoryCommits,
                            key = { _, commit -> commit.sha },
                            contentType = { _, _ -> "file_history_commit" },
                        ) { index, commit ->
                            CommitHistoryRow(
                                commit = commit,
                                onClick = { onOpenCommit(commit.sha) },
                                onAuthorClick = null,
                                avatarSize = 28.dp,
                                headlineStyle =
                                    MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Medium,
                                    ),
                                authorStyle = MaterialTheme.typography.bodySmall,
                                contentSpacing = 4.dp,
                            )
                            if (index < state.fileHistoryCommits.lastIndex) {
                                LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                            }
                        }
                        litHubPaginationFooter(
                            state = historyPaginationState,
                            onRetry = onLoadMore,
                            key = "load_more_file_history",
                            verticalPadding = 12.dp,
                        )
                    }
                }
            }
        }
    }
}
