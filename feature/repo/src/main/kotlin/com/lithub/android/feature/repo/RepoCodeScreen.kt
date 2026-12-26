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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubFilterChip
import com.lithub.android.core.designsystem.component.LitHubFreePanCodeSurface
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubLoadableSectionState
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubPaginationEffect
import com.lithub.android.core.designsystem.component.LitHubPaginationState
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.LitHubTouchTarget
import com.lithub.android.core.designsystem.component.LitHubTouchTargetClusterSpacing
import com.lithub.android.core.designsystem.component.LocalImagePreviewer
import com.lithub.android.core.designsystem.component.MediaPreviewRequest
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.ZoomableImageCanvas
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.copySensitiveTextToClipboard
import com.lithub.android.core.designsystem.component.defaultLitHubTopAppBarWindowInsets
import com.lithub.android.core.designsystem.component.isImageFilePath
import com.lithub.android.core.designsystem.component.isMarkdownFilePath
import com.lithub.android.core.designsystem.component.isSvgFilePath
import com.lithub.android.core.designsystem.component.litHubMarkdownItems
import com.lithub.android.core.designsystem.component.litHubPaginationFooter
import com.lithub.android.core.designsystem.component.rememberHighlightedCodeLines
import com.lithub.android.core.designsystem.component.rememberMarkdownAnchorNavigator
import com.lithub.android.core.designsystem.component.rememberMarkdownDetailsState
import com.lithub.android.core.designsystem.component.rememberParsedMarkdown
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
import com.lithub.android.core.designsystem.theme.LocalReducedMotion
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.RepoContentItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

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
    val coroutineScope = rememberCoroutineScope()
    val zenMode = LitHubTheme.zenMode
    val selectedFile = browserState.selectedFile
    val isImageFile = selectedFile?.let { isImageFilePath(it.path) } == true
    val isSvgFile = selectedFile?.let { isSvgFilePath(it.path) } == true
    val isMarkdownFile = selectedFile?.let { isMarkdownFilePath(it.path) } == true
    val isBinaryImage = isImageFile && !isSvgFile
    val canTogglePreviewSource = isSvgFile || isMarkdownFile
    var showSource by rememberSaveable(selectedFile?.path, browserState.targetStartLine != null) {
        mutableStateOf(browserState.targetStartLine != null)
    }
    val defaultWordWrap = LocalCodeWordWrapDefault.current
    var wrapLinesOverride by rememberSaveable(selectedFile?.path) { mutableStateOf<Boolean?>(null) }
    val wrapLines = wrapLinesOverride ?: defaultWordWrap
    var showOverflowMenu by remember(selectedFile?.path) { mutableStateOf(false) }
    var isExplicitImmersive by rememberSaveable(selectedFile?.path) { mutableStateOf(false) }
    val scrollChromeState =
        rememberZenScrollChromeState(
            enabled = zenMode.isImmersiveReadingActive && selectedFile != null,
        )
    val explicitImmersiveActive = zenMode.isImmersiveReadingActive && isExplicitImmersive && selectedFile != null
    val hideTopChrome =
        explicitImmersiveActive ||
            (zenMode.isImmersiveReadingActive && selectedFile != null && !scrollChromeState.isChromeVisible)

    LaunchedEffect(zenMode.isImmersiveReadingActive, selectedFile?.path) {
        if (!zenMode.isImmersiveReadingActive || selectedFile == null) {
            isExplicitImmersive = false
        }
        scrollChromeState.show()
    }

    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val powerState by powerViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(powerState.actionMessage, powerState.actionError) {
        val message = powerState.actionMessage ?: powerState.actionError?.resolve(context) ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        powerViewModel.consumeActionMessage()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        RepoSubpageScaffold(
            isRefreshing = browserState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.nestedScroll(scrollChromeState.nestedScrollConnection),
            contentModifier =
                if (hideTopChrome) {
                    Modifier.windowInsetsPadding(defaultLitHubTopAppBarWindowInsets())
                } else {
                    Modifier
                },
            transientBackEnabled = explicitImmersiveActive,
            onTransientBack = { isExplicitImmersive = false },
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
                            IconButton(onClick = onNavigateUp) {
                                Icon(
                                    imageVector = LitHubIcons.ArrowBack,
                                    contentDescription = stringResource(R.string.repo_back_cd),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = {
                            val canSwitchBranch = onOpenBranchSwitcher != null && branch.isNotBlank()
                            val branchClickableModifier =
                                Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(LitHubControlShape)
                                    .then(
                                        if (canSwitchBranch) {
                                            Modifier.clickable(
                                                role = Role.Button,
                                                onClickLabel = "Switch branch or tag",
                                                onClick = onOpenBranchSwitcher,
                                            )
                                        } else {
                                            Modifier
                                        },
                                    ).padding(vertical = 2.dp)

                            if (selectedFile != null) {
                                val fileName = selectedFile.path.substringAfterLast('/')
                                val fileMeta =
                                    if (zenMode.isMinimalistUiActive) {
                                        ""
                                    } else if (browserState.selectedFileSize > 0L) {
                                        Formatter.formatShortFileSize(context, browserState.selectedFileSize)
                                    } else if (isBinaryImage) {
                                        "Image"
                                    } else {
                                        val count = selectedFile.lines.size
                                        "$count ${if (count == 1) "line" else "lines"}"
                                    }
                                Column(
                                    modifier = branchClickableModifier,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = fileName,
                                        style =
                                            MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                            ),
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
                                                contentDescription = "Switch branch or tag",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            if (fileMeta.isNotBlank()) {
                                                Text(
                                                    text = "· $fileMeta",
                                                    style = LitHubMetaTextStyle,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    } else {
                                        val fallbackSubtitle =
                                            listOf(branch, fileMeta)
                                                .filter { it.isNotBlank() }
                                                .joinToString(" · ")
                                                .ifBlank { selectedFile.path }
                                        Text(
                                            text = fallbackSubtitle,
                                            style = LitHubMetaTextStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            } else if (!initialFilePath.isNullOrBlank()) {
                                val fileName = initialFilePath.substringAfterLast('/')
                                Column(
                                    modifier = branchClickableModifier,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = fileName,
                                        style =
                                            MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                            ),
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
                                                contentDescription = "Switch branch or tag",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = branch.ifBlank { initialFilePath },
                                            style = LitHubMetaTextStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            } else {
                                val dirTitle =
                                    browserState.currentPath
                                        .substringAfterLast('/', missingDelimiterValue = "")
                                        .ifBlank { repoName }
                                Column(
                                    modifier = branchClickableModifier,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = dirTitle,
                                        style = MaterialTheme.typography.titleLarge,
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
                                                contentDescription = "Switch branch or tag",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = branch,
                                            style = LitHubMonoMetaTextStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        },
                        actions = {
                            if (selectedFile != null) {
                                val knownSha =
                                    remember(selectedFile.path, browserState.entries) {
                                        browserState.entries.firstOrNull { it.path == selectedFile.path }?.sha
                                    }
                                if (zenMode.isImmersiveReadingActive) {
                                    IconButton(
                                        onClick = { isExplicitImmersive = true },
                                    ) {
                                        Icon(
                                            imageVector = LitHubIcons.Zen,
                                            contentDescription = "Immersive reading",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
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
                                            contentDescription = if (showSource) "Preview file" else "View source",
                                        )
                                    }
                                }
                                if (!isBinaryImage && (!canTogglePreviewSource || showSource)) {
                                    IconButton(
                                        onClick = { wrapLinesOverride = !wrapLines },
                                        colors =
                                            if (wrapLines) {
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
                                            contentDescription = if (wrapLines) "Disable line wrap" else "Wrap lines",
                                        )
                                    }
                                }
                                if (canEditCode && !isBinaryImage) {
                                    IconButton(
                                        onClick = {
                                            powerViewModel.openEditFileSheet(
                                                path = selectedFile.path,
                                                content = selectedFile.lines.joinToString("\n"),
                                                knownSha = knownSha,
                                            )
                                        },
                                    ) {
                                        Icon(
                                            imageVector = LitHubIcons.Edit,
                                            contentDescription = "Edit file",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        powerViewModel.openFileHistory(
                                            owner = owner,
                                            repo = repoName,
                                            path = selectedFile.path,
                                            ref = branch,
                                        )
                                    },
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.History,
                                        contentDescription = "File history",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Box {
                                    IconButton(onClick = { showOverflowMenu = true }) {
                                        Icon(
                                            imageVector = LitHubIcons.MoreVert,
                                            contentDescription = "More actions",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    LitHubDropdownMenu(
                                        expanded = showOverflowMenu,
                                        onDismissRequest = { showOverflowMenu = false },
                                        offset = DpOffset((-12).dp, 4.dp),
                                    ) {
                                        LitHubDropdownMenuItem(
                                            text = "Jump to file / Search",
                                            leadingIcon = LitHubIcons.Search,
                                            onClick = {
                                                showOverflowMenu = false
                                                powerViewModel.openFinder(
                                                    owner = owner,
                                                    repo = repoName,
                                                    ref = branch,
                                                )
                                            },
                                        )
                                        LitHubDropdownMenuItem(
                                            text = "Copy file",
                                            leadingIcon = LitHubIcons.ContentCopy,
                                            onClick = {
                                                showOverflowMenu = false
                                                onCopyFile(selectedFile.lines.joinToString("\n"))
                                            },
                                        )
                                        LitHubDropdownMenuItem(
                                            text = "Open in browser",
                                            leadingIcon = LitHubIcons.OpenInNew,
                                            onClick = {
                                                showOverflowMenu = false
                                                val url =
                                                    GitHubUrlBuilder.blobUrl(
                                                        owner = owner,
                                                        repo = repoName,
                                                        ref = branch,
                                                        path = selectedFile.path,
                                                    )
                                                onOpenInBrowser(url)
                                            },
                                        )
                                        if (canEditCode) {
                                            LitHubDropdownMenuItem(
                                                text = "Delete file",
                                                leadingIcon = LitHubIcons.DeleteOutline,
                                                destructive = true,
                                                onClick = {
                                                    showOverflowMenu = false
                                                    powerViewModel.openDeleteFileSheet(
                                                        path = selectedFile.path,
                                                        knownSha = knownSha,
                                                    )
                                                },
                                            )
                                        }
                                    }
                                }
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
                                        contentDescription = "Jump to file",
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
                                            contentDescription = "New file",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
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
                                val result = copySensitiveTextToClipboard(context, "code_permalink", permalink)
                                coroutineScope.launch {
                                    val message =
                                        if (result.copied) {
                                            "Copied link ($rangeLabel)"
                                        } else {
                                            "Failed to copy link"
                                        }
                                    snackbarHostState.showSnackbar(message)
                                }
                            },
                            onCopyLines = { content, lineCount ->
                                val result = copySensitiveTextToClipboard(context, "code_lines", content)
                                coroutineScope.launch {
                                    val unit = if (lineCount == 1) "line" else "lines"
                                    val message =
                                        when {
                                            !result.copied -> "Failed to copy selected lines"
                                            result.truncated -> "Copied $lineCount $unit (truncated to 256 KB)"
                                            else -> "Copied $lineCount $unit"
                                        }
                                    snackbarHostState.showSnackbar(message)
                                }
                            },
                            onOpenUrl = onOpenUrl,
                            onUserClick = onUserClick,
                            onOpenInBrowser = onOpenInBrowser,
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
                                title = "Empty directory",
                                subtitle = "No files found at this path on $branch.",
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

        val reducedMotion = LocalReducedMotion.current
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
                            text = "Show controls",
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
    LaunchedEffect(currentPath) {
        withTimeoutOrNull(300L) {
            snapshotFlow { scrollState.maxValue }.first { it > 0 }
        }
        scrollState.animateScrollTo(scrollState.maxValue)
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

private const val CODE_VIEWER_INITIAL_MAX_LINES = 2000

@Composable
private fun CodeFileViewer(
    codeFile: CodeFile,
    owner: String,
    repoName: String,
    branch: String,
    wrapLines: Boolean,
    showSource: Boolean,
    targetStartLine: Int? = null,
    targetEndLine: Int? = null,
    targetLineRequestId: Int = 0,
    onCopyLink: (permalink: String, rangeLabel: String) -> Unit = { _, _ -> },
    onCopyLines: (content: String, lineCount: Int) -> Unit = { _, _ -> },
    onOpenUrl: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onOpenInBrowser: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val isDark = extended.isDark
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val totalLines = codeFile.lines.size
    val initialTargetRange =
        remember(codeFile.path, branch, targetStartLine, targetEndLine, totalLines) {
            clampTargetLineRange(targetStartLine, targetEndLine, totalLines)
        }
    var showAllLines by remember(codeFile.path, branch) {
        mutableStateOf(
            initialTargetRange != null && (initialTargetRange.last + 1) > CODE_VIEWER_INITIAL_MAX_LINES,
        )
    }
    var selectedLineRange by remember(codeFile.path, branch) {
        mutableStateOf(initialTargetRange)
    }
    var scrollToLine by remember(codeFile.path, branch) {
        mutableStateOf(initialTargetRange?.let { it.first + 1 })
    }
    var scrollToLineKey by remember(codeFile.path, branch) {
        mutableIntStateOf(targetLineRequestId)
    }
    LaunchedEffect(codeFile.path, branch, targetStartLine, targetEndLine, targetLineRequestId, totalLines) {
        val clamped = clampTargetLineRange(targetStartLine, targetEndLine, totalLines)
        if (clamped != null) {
            if (clamped.last + 1 > CODE_VIEWER_INITIAL_MAX_LINES) {
                showAllLines = true
            }
            selectedLineRange = clamped
            scrollToLine = clamped.first + 1
            scrollToLineKey = targetLineRequestId
        } else {
            selectedLineRange = null
            scrollToLine = null
        }
    }

    val isImageFile = remember(codeFile.path) { isImageFilePath(codeFile.path) }
    val isSvgFile = remember(codeFile.path) { isSvgFilePath(codeFile.path) }
    val isMarkdownFile = remember(codeFile.path) { isMarkdownFilePath(codeFile.path) }

    if (isImageFile && (!isSvgFile || !showSource)) {
        val rawUrl =
            remember(codeFile.rawUrl, owner, repoName, branch, codeFile.path) {
                codeFile.rawUrl?.takeIf { it.isNotBlank() }
                    ?: "https://raw.githubusercontent.com/$owner/$repoName/$branch/${codeFile.path}"
            }
        val blobUrl =
            remember(owner, repoName, branch, codeFile.path) {
                "https://github.com/$owner/$repoName/blob/$branch/${codeFile.path}"
            }
        val imagePreviewer = LocalImagePreviewer.current
        var useLightBackdrop by remember(codeFile.path) { mutableStateOf(!isDark) }
        var currentScale by remember(codeFile.path) { mutableFloatStateOf(1f) }
        var resetSignal by remember(codeFile.path) { mutableIntStateOf(0) }
        val backdropColor =
            when {
                useLightBackdrop && !isDark -> extended.codeWell
                useLightBackdrop && isDark -> MaterialTheme.colorScheme.inverseSurface
                !useLightBackdrop && isDark -> MaterialTheme.colorScheme.background
                else -> MaterialTheme.colorScheme.inverseSurface
            }
        val contentColor =
            when {
                useLightBackdrop && !isDark -> MaterialTheme.colorScheme.onSurface
                useLightBackdrop && isDark -> MaterialTheme.colorScheme.inverseOnSurface
                !useLightBackdrop && isDark -> MaterialTheme.colorScheme.onBackground
                else -> MaterialTheme.colorScheme.inverseOnSurface
            }

        Box(
            modifier =
                modifier
                    .fillMaxSize()
                    .background(backdropColor)
                    .padding(bottom = navBarBottom),
        ) {
            ZoomableImageCanvas(
                imageUrl = rawUrl,
                contentDescription = codeFile.path.substringAfterLast('/'),
                applySvgDarkModeAdaptation = !useLightBackdrop,
                contentColor = contentColor,
                resetSignal = resetSignal,
                onTap = {
                    imagePreviewer?.invoke(
                        MediaPreviewRequest(
                            imageUrl = rawUrl,
                            title = codeFile.path.substringAfterLast('/'),
                            sourceUrl = blobUrl,
                        ),
                    )
                },
                onScaleChanged = { currentScale = it },
                onOpenExternal = { onOpenInBrowser(blobUrl) },
                modifier = Modifier.fillMaxSize(),
            )

            Row(
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = { useLightBackdrop = !useLightBackdrop },
                    shape = RoundedCornerShape(0.dp),
                    color = Color.Black.copy(alpha = 0.68f),
                ) {
                    Text(
                        text = if (useLightBackdrop) "Light" else "Dark",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
                if (currentScale > 1.02f) {
                    Surface(
                        onClick = { resetSignal++ },
                        shape = RoundedCornerShape(0.dp),
                        color = Color.Black.copy(alpha = 0.68f),
                    ) {
                        Text(
                            text = "${(currentScale * 100).toInt()}% · Reset",
                            style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                } else if (imagePreviewer != null) {
                    Surface(
                        onClick = {
                            imagePreviewer(
                                MediaPreviewRequest(
                                    imageUrl = rawUrl,
                                    title = codeFile.path.substringAfterLast('/'),
                                    sourceUrl = blobUrl,
                                ),
                            )
                        },
                        shape = RoundedCornerShape(0.dp),
                        color = Color.Black.copy(alpha = 0.68f),
                    ) {
                        Text(
                            text = "Fullscreen",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
        return
    }

    if (isMarkdownFile && !showSource && codeFile.lines.isNotEmpty()) {
        val smallMarkdown =
            remember(codeFile.lines) {
                if (codeFile.lines.size <= 200) codeFile.lines.joinToString("\n") else null
            }
        val markdownText by produceState(
            initialValue = smallMarkdown.orEmpty(),
            codeFile.lines,
            smallMarkdown,
        ) {
            if (smallMarkdown != null) {
                value = smallMarkdown
                return@produceState
            }
            value =
                withContext(Dispatchers.Default) {
                    codeFile.lines.joinToString("\n")
                }
        }
        val parentDir =
            remember(codeFile.path) {
                codeFile.path.substringBeforeLast('/', missingDelimiterValue = "")
            }
        val repoRootRawImageUrl =
            remember(owner, repoName, branch) {
                GitHubUrlBuilder.rawBaseUrl(owner, repoName, branch)
            }
        val repoRootWebUrl =
            remember(owner, repoName, branch) {
                GitHubUrlBuilder.blobBaseUrl(owner, repoName, branch)
            }
        val baseRawImageUrl =
            remember(owner, repoName, branch, parentDir) {
                GitHubUrlBuilder.rawBaseUrl(owner, repoName, branch, parentDir)
            }
        val baseWebUrl =
            remember(owner, repoName, branch, parentDir) {
                GitHubUrlBuilder.blobBaseUrl(owner, repoName, branch, parentDir)
            }
        val markdownBlocks =
            rememberParsedMarkdown(
                markdown = markdownText,
                baseRawImageUrl = baseRawImageUrl,
                baseWebUrl = baseWebUrl,
                repoRootRawImageUrl = repoRootRawImageUrl,
                repoRootWebUrl = repoRootWebUrl,
            )
        val fileBlobUrl =
            remember(owner, repoName, branch, codeFile.path) {
                "https://github.com/$owner/$repoName/blob/$branch/${codeFile.path.trimStart('/')}"
            }
        val detailsState = rememberMarkdownDetailsState(owner, repoName, branch, codeFile.path)
        val markdownListState = rememberLazyListState()
        val onMarkdownAnchorClick =
            rememberMarkdownAnchorNavigator(
                listState = markdownListState,
                blocks = markdownBlocks,
                keyPrefix = "code_md",
                headerItemCount = { 0 },
                detailsState = detailsState,
            )
        LazyColumn(
            state = markdownListState,
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp + navBarBottom),
        ) {
            litHubMarkdownItems(
                blocks = markdownBlocks,
                keyPrefix = "code_md",
                onLinkClick = onOpenUrl,
                onUserClick = onUserClick,
                onAnchorClick = onMarkdownAnchorClick,
                baseRawImageUrl = baseRawImageUrl,
                baseWebUrl = baseWebUrl,
                pageWebUrl = fileBlobUrl,
                contentPadding = PaddingValues(horizontal = 16.dp),
                detailsState = detailsState,
            )
        }
        return
    }

    if (codeFile.lines.isEmpty()) {
        Box(
            modifier =
                modifier
                    .fillMaxSize()
                    .background(extended.codeWell)
                    .padding(16.dp),
        ) {
            LitHubEmptyState(
                title = "Empty file",
                subtitle = "This file contains no text.",
                icon = LitHubIcons.Description,
            )
        }
        return
    }

    val hasMoreLines = !showAllLines && totalLines > CODE_VIEWER_INITIAL_MAX_LINES
    val visibleLines =
        remember(codeFile.lines, showAllLines) {
            if (showAllLines || totalLines <= CODE_VIEWER_INITIAL_MAX_LINES) {
                codeFile.lines
            } else {
                codeFile.lines.take(CODE_VIEWER_INITIAL_MAX_LINES)
            }
        }
    val fileName = codeFile.path.ifBlank { codeFile.language }
    val highlightedLines =
        rememberHighlightedCodeLines(
            lines = visibleLines,
            languageOrFileName = fileName,
            isDark = isDark,
        )

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(extended.codeWell),
    ) {
        if (hasMoreLines) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(extended.codeWell)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Showing first $CODE_VIEWER_INITIAL_MAX_LINES of $totalLines lines",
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

        val lineRangeReducedMotion = LocalReducedMotion.current
        AnimatedVisibility(
            visible = selectedLineRange != null,
            enter = LitHubMotion.expandEnter(),
            exit = LitHubMotion.collapseExit(),
        ) {
            val activeRange = selectedLineRange ?: return@AnimatedVisibility
            val rangeLabel = remember(activeRange) { formatLineRangeLabel(activeRange) }
            val lineCount = activeRange.last - activeRange.first + 1
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(extended.surfaceInset),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .clip(LitHubControlShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = rangeLabel,
                            style = LitHubMonoMetaTextStyle.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Surface(
                        onClick = {
                            val permalink =
                                buildCodePermalink(
                                    owner = owner,
                                    repoName = repoName,
                                    ref = branch,
                                    path = codeFile.path,
                                    selectedLineRange = activeRange,
                                )
                            onCopyLink(permalink, rangeLabel)
                        },
                        shape = LitHubControlShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "Copy link",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                    Surface(
                        onClick = {
                            val text = extractSelectedLinesText(codeFile.lines, activeRange)
                            onCopyLines(text, lineCount)
                        },
                        shape = LitHubControlShape,
                        color = extended.cardSurface,
                        border = BorderStroke(0.5.dp, extended.cardBorder),
                    ) {
                        Text(
                            text = "Copy lines",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                    Surface(
                        onClick = {
                            selectedLineRange = null
                            scrollToLine = null
                        },
                        shape = LitHubControlShape,
                        color = Color.Transparent,
                    ) {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                }
                LitHubHairlineDivider()
            }
        }

        LitHubFreePanCodeSurface(
            lines = highlightedLines,
            wrapLines = wrapLines,
            selectedLineRange = selectedLineRange,
            onLineClick = { clickedIndex ->
                selectedLineRange =
                    toggleCodeLineSelection(
                        current = selectedLineRange,
                        clickedIndex = clickedIndex,
                        totalLines = visibleLines.size,
                    )
            },
            scrollToLineIndex = scrollToLine,
            scrollToLineRequestId = scrollToLineKey,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = navBarBottom),
        )
    }
}

private const val CODE_FINDER_FILTER_DEBOUNCE_MS = 120L

@Composable
private fun CodeFinderSheet(
    owner: String,
    repoName: String,
    branch: String,
    state: RepoCodePowerUiState,
    onSelectMode: (CodeFinderMode) -> Unit,
    onFileQueryChange: (String) -> Unit,
    onCodeQueryChange: (String) -> Unit,
    onSubmitCodeSearch: () -> Unit,
    onRetryTree: () -> Unit,
    onOpenFilePath: (String, Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val shouldFilterSync = state.indexedFilePaths.size <= 200 || state.fileQuery.isBlank()
    val syncFilteredPaths =
        remember(state.indexedFilePaths, state.fileQuery, shouldFilterSync) {
            if (shouldFilterSync) {
                filterAndRankFilePaths(state.indexedFilePaths, state.fileQuery)
            } else {
                emptyList()
            }
        }
    val filteredPaths by produceState(
        initialValue = syncFilteredPaths,
        state.indexedFilePaths,
        state.fileQuery,
        shouldFilterSync,
    ) {
        if (shouldFilterSync) {
            value = syncFilteredPaths
            return@produceState
        }
        delay(CODE_FINDER_FILTER_DEBOUNCE_MS)
        value =
            withContext(Dispatchers.Default) {
                filterAndRankFilePaths(state.indexedFilePaths, state.fileQuery)
            }
    }

    LitHubPredictiveBackContainer(
        enabled = true,
        onBack = onDismiss,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Column {
                    LitHubTopAppBar(
                        modifier = Modifier.statusBarsPadding(),
                        windowInsets = WindowInsets(0, 0, 0, 0),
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
                            Column {
                                Text(
                                    text = "Find in $repoName",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "$owner/$repoName · $branch",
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
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .navigationBarsPadding()
                        .imePadding(),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LitHubFilterChip(
                        selected = state.finderMode == CodeFinderMode.FILES,
                        onClick = { onSelectMode(CodeFinderMode.FILES) },
                        label = { Text("Jump to file") },
                        leadingIcon = {
                            Icon(
                                imageVector = LitHubIcons.Description,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                    LitHubFilterChip(
                        selected = state.finderMode == CodeFinderMode.CODE_SEARCH,
                        onClick = { onSelectMode(CodeFinderMode.CODE_SEARCH) },
                        label = { Text("Search code") },
                        leadingIcon = {
                            Icon(
                                imageVector = LitHubIcons.Code,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }

                if (state.finderMode == CodeFinderMode.FILES) {
                    LitHubOutlinedTextField(
                        value = state.fileQuery,
                        onValueChange = onFileQueryChange,
                        singleLine = true,
                        placeholder = { Text("Filter file paths (fuzzy)...") },
                        leadingIcon = {
                            Icon(
                                imageVector = LitHubIcons.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        trailingIcon = {
                            if (state.fileQuery.isNotEmpty()) {
                                IconButton(onClick = { onFileQueryChange("") }) {
                                    Icon(
                                        imageVector = LitHubIcons.Close,
                                        contentDescription = "Clear query",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                } else {
                    LitHubOutlinedTextField(
                        value = state.codeQuery,
                        onValueChange = onCodeQueryChange,
                        singleLine = true,
                        placeholder = { Text("Search code in $owner/$repoName...") },
                        leadingIcon = {
                            Icon(
                                imageVector = LitHubIcons.Code,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (state.codeQuery.isNotEmpty()) {
                                    IconButton(onClick = { onCodeQueryChange("") }) {
                                        Icon(
                                            imageVector = LitHubIcons.Close,
                                            contentDescription = "Clear query",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onSubmitCodeSearch,
                                    enabled = state.codeQuery.isNotBlank() && !state.isSearchingCode,
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.Search,
                                        contentDescription = "Search code",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSubmitCodeSearch() }),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (state.finderMode == CodeFinderMode.FILES) {
                    when {
                        state.isLoadingTree -> LitHubListSkeleton(itemCount = 6)
                        state.treeError != null ->
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                            ) {
                                LitHubErrorState(error = state.treeError, onRetry = onRetryTree)
                            }
                        filteredPaths.isEmpty() ->
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                            ) {
                                LitHubEmptyState(
                                    title = if (state.fileQuery.isBlank()) "No files in tree" else "No matching files",
                                    subtitle =
                                        if (state.fileQuery.isBlank()) {
                                            "Repository tree returned no files for $branch."
                                        } else {
                                            "No files matched \"${state.fileQuery}\"."
                                        },
                                    icon = LitHubIcons.Search,
                                )
                            }
                        else -> {
                            LazyColumn(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                contentPadding = PaddingValues(bottom = 16.dp),
                            ) {
                                itemsIndexed(
                                    items = filteredPaths,
                                    key = { _, path -> path },
                                    contentType = { _, _ -> "finder_file_path" },
                                ) { index, path ->
                                    val fileName = path.substringAfterLast('/')
                                    val parentDir = path.substringBeforeLast('/', missingDelimiterValue = "")
                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .clickable { onOpenFilePath(path, null) }
                                                .padding(horizontal = 16.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(
                                            imageVector = LitHubIcons.Description,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = fileName,
                                                style =
                                                    MaterialTheme.typography.titleSmall.copy(
                                                        fontWeight = FontWeight.Medium,
                                                    ),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (parentDir.isNotEmpty()) {
                                                Text(
                                                    text = parentDir,
                                                    style = LitHubMonoMetaTextStyle,
                                                    color = extended.textTertiary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        Icon(
                                            imageVector = LitHubIcons.ChevronRight,
                                            contentDescription = null,
                                            tint = extended.textTertiary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    if (index < filteredPaths.lastIndex) {
                                        LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    when {
                        state.isSearchingCode -> LitHubListSkeleton(itemCount = 5)
                        state.codeSearchError != null ->
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                            ) {
                                LitHubErrorState(error = state.codeSearchError, onRetry = onSubmitCodeSearch)
                            }
                        !state.hasSearchedCode ->
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                            ) {
                                LitHubEmptyState(
                                    title = "Search repository code",
                                    subtitle = "Enter symbols, strings, or expressions and tap Search.",
                                    icon = LitHubIcons.Code,
                                )
                            }
                        state.codeMatches.isEmpty() ->
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                            ) {
                                LitHubEmptyState(
                                    title = "No code matches",
                                    subtitle = "No results found for \"${state.codeQuery}\" in $owner/$repoName.",
                                    icon = LitHubIcons.Search,
                                )
                            }
                        else -> {
                            LazyColumn(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                contentPadding = PaddingValues(bottom = 16.dp),
                            ) {
                                itemsIndexed(
                                    items = state.codeMatches,
                                    key = { _, match -> match.id },
                                    contentType = { _, _ -> "code_search_match" },
                                ) { index, match ->
                                    RepoCodeSearchResultRow(
                                        match = match,
                                        onClick = {
                                            onOpenFilePath(
                                                match.filePath,
                                                match.lineNumber.takeIf { it > 0 },
                                            )
                                        },
                                    )
                                    if (index < state.codeMatches.lastIndex) {
                                        LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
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

@Composable
private fun RepoCodeSearchResultRow(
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
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(LitHubCodeShape)
                        .background(extended.codeWell)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(
                    text = match.matchedLine.trim(),
                    style = LitHubCodeTextStyle,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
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

    LitHubPredictiveBackContainer(
        enabled = true,
        onBack = onDismiss,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Column {
                    LitHubTopAppBar(
                        modifier = Modifier.statusBarsPadding(),
                        windowInsets = WindowInsets(0, 0, 0, 0),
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
                            Column {
                                Text(
                                    text = "File history",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${state.fileHistoryPath} · $branch",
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
                                title = "No commit history",
                                subtitle = "No commits found for ${state.fileHistoryPath} on $branch.",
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
}
