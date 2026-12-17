package com.lithub.android.feature.repo

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.outlined.Adjust
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubCodeBlock
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubStatusPill
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.RepoContentItem
import com.lithub.android.core.model.RepoSummary
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

@Composable
fun RepoScreen(
    owner: String,
    name: String,
    onBack: () -> Unit = {},
    onOpenPr: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    onOpenCode: (repoFullName: String, path: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    viewModel: RepoViewModel = hiltViewModel(),
) {
    RepoOverviewScreen(
        owner = owner,
        name = name,
        onBack = onBack,
        onOpenPr = onOpenPr,
        onOpenCode = onOpenCode,
        modifier = modifier,
        viewModel = viewModel,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepoOverviewScreen(
    owner: String,
    name: String,
    onBack: () -> Unit = {},
    onOpenPr: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    onOpenCode: (repoFullName: String, path: String) -> Unit = { _, _ -> },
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

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showBranchSheet by remember { mutableStateOf(false) }
    var showStarListSheet by remember { mutableStateOf(false) }
    var showActionsSheet by remember { mutableStateOf(false) }

    val repo = uiState.repo

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Repository",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val url = "https://github.com/${repo?.fullName ?: "$owner/$name"}"
                            clipboardManager.setText(AnnotatedString(url))
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Copied $url")
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share repository",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Box {
                        IconButton(onClick = { showOverflowMenu = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More options",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            containerColor = LitHubTheme.extendedColors.cardSurface,
                        ) {
                            DropdownMenuItem(
                                text = { Text("Copy clone URL") },
                                onClick = {
                                    showOverflowMenu = false
                                    val cloneUrl = "https://github.com/${repo?.fullName ?: "$owner/$name"}.git"
                                    clipboardManager.setText(AnnotatedString(cloneUrl))
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Copied clone URL")
                                    }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Switch branch") },
                                onClick = {
                                    showOverflowMenu = false
                                    showBranchSheet = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if (uiState.isWatching) "Unwatch repository" else "Watch repository") },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.toggleWatch()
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
        if (repo == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (uiState.isLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Loading repository…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LitHubGroupedCard(contentPadding = PaddingValues(20.dp)) {
                        Text(
                            text = "Repository unavailable",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = uiState.errorMessage ?: "Could not load $owner/$name from GitHub.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = viewModel::refresh,
                            contentPadding = PaddingValues(horizontal = 0.dp),
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }
            return@Scaffold
        }

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = 28.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (uiState.errorMessage != null) {
                    item(key = "repo-error-banner") {
                        LitHubGroupedCard(contentPadding = PaddingValues(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = uiState.errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LitHubTheme.extendedColors.coral,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = viewModel::refresh) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }

                item(key = "hero") {
                    RepoHeroCard(
                        repo = repo,
                        licenseName = uiState.licenseName,
                        selectedBranch = uiState.selectedBranchInfo,
                        isWatching = uiState.isWatching,
                        forksCount = uiState.effectiveForksCount,
                        hasForked = uiState.hasForked,
                        onOpenBranchPicker = { showBranchSheet = true },
                        onToggleStar = { viewModel.toggleStar() },
                        onOpenStarLists = { showStarListSheet = true },
                        onToggleWatch = { viewModel.toggleWatch() },
                        onFork = {
                            val alreadyForked = uiState.hasForked
                            viewModel.forkRepo()
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(
                                    if (alreadyForked) "Already forked to your account"
                                    else "Forked ${repo.fullName} to your account",
                                )
                            }
                        },
                    )
                }

                item(key = "navigation-group") {
                    RepoNavigationCard(
                        branchName = uiState.selectedBranch,
                        openIssuesCount = repo.openIssuesCount,
                        openPrsCount = repo.openPrsCount,
                        onCodeClick = {
                            viewModel.openCodeBrowser()
                        },
                        onIssuesClick = {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("${repo.openIssuesCount} open issues in ${repo.fullName}")
                            }
                        },
                        onPrsClick = {
                            val prNum = uiState.primaryPrNumber
                            if (prNum != null) {
                                onOpenPr(repo.fullName, prNum)
                            } else {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("No open pull requests")
                                }
                            }
                        },
                        onActionsClick = {
                            showActionsSheet = true
                        },
                    )
                }

                item(key = "readme-card") {
                    RepoReadmeCard(
                        repo = repo,
                    )
                }
            }
        }
    }

    if (showBranchSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBranchSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LitHubTheme.extendedColors.cardSurface,
        ) {
            BranchPickerSheetContent(
                branches = uiState.branches,
                selectedBranch = uiState.selectedBranch,
                onSelect = { branch ->
                    viewModel.selectBranch(branch)
                    showBranchSheet = false
                },
            )
        }
    }

    if (showStarListSheet) {
        ModalBottomSheet(
            onDismissRequest = { showStarListSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LitHubTheme.extendedColors.cardSurface,
        ) {
            StarListSheetContent(
                selectedList = uiState.selectedStarList,
                onSelect = { listName ->
                    viewModel.selectStarList(listName)
                    showStarListSheet = false
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Saved to $listName")
                    }
                },
            )
        }
    }

    if (showActionsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showActionsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LitHubTheme.extendedColors.cardSurface,
        ) {
            ActionsSheetContent(
                runs = uiState.workflowRuns,
                onDismiss = { showActionsSheet = false },
            )
        }
    }

    if (uiState.codeBrowser.isOpen) {
        ModalBottomSheet(
            onDismissRequest = viewModel::dismissCodeBrowser,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LitHubTheme.extendedColors.cardSurface,
        ) {
            RepoCodeBrowserSheetContent(
                repoFullName = repo?.fullName ?: "$owner/$name",
                branch = uiState.selectedBranch,
                state = uiState.codeBrowser,
                onNavigateUp = viewModel::navigateUpInCodeBrowser,
                onOpenItem = viewModel::openContentItem,
                onRetry = viewModel::retryCodeBrowser,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepoHeroCard(
    repo: RepoSummary,
    licenseName: String,
    selectedBranch: RepoBranch?,
    isWatching: Boolean,
    forksCount: Int,
    hasForked: Boolean,
    onOpenBranchPicker: () -> Unit,
    onToggleStar: () -> Unit,
    onOpenStarLists: () -> Unit,
    onToggleWatch: () -> Unit,
    onFork: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val branchName = selectedBranch?.name ?: repo.defaultBranch.ifBlank { "main" }
    val commitsCount = selectedBranch?.commitsCount ?: 0
    val formattedCommits = remember(commitsCount) {
        NumberFormat.getIntegerInstance(Locale.US).format(commitsCount)
    }

    LitHubGroupedCard(contentPadding = PaddingValues(16.dp)) {
        Text(
            text = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Normal,
                    ),
                ) {
                    append("${repo.owner} / ")
                }
                withStyle(
                    SpanStyle(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    ),
                ) {
                    append(repo.name)
                }
            },
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 23.sp,
                lineHeight = 29.sp,
                letterSpacing = (-0.3).sp,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        if (repo.description.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = repo.description,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Language & License subtle pills
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(extended.subtlePill)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color(repo.languageColorHex)),
                )
                Text(
                    text = repo.primaryLanguage,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            if (licenseName.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(extended.subtlePill)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = licenseName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Branch selector chip
        Surface(
            onClick = onOpenBranchPicker,
            shape = CircleShape,
            color = extended.subtlePill,
            modifier = Modifier.heightIn(min = 36.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountTree,
                    contentDescription = "Select branch",
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (commitsCount > 0) "$branchName · $formattedCommits commits" else branchName,
                    style = LitHubMonoMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Star SplitButton + Watch + Fork quiet buttons in FlowRow so narrow screens never clip
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StarSplitButton(
                isStarred = repo.isStarred,
                starsCount = repo.starsCount,
                onToggleStar = onToggleStar,
                onOpenLists = onOpenStarLists,
            )

            QuietRepoActionButton(
                icon = if (isWatching) Icons.Rounded.Visibility else Icons.Outlined.Visibility,
                label = if (isWatching) "Watching" else "Watch",
                isActive = isWatching,
                onClick = onToggleWatch,
            )

            QuietRepoActionButton(
                icon = Icons.AutoMirrored.Rounded.CallSplit,
                label = "Fork · $forksCount",
                isActive = hasForked,
                onClick = onFork,
            )
        }
    }
}

@Composable
private fun StarSplitButton(
    isStarred: Boolean,
    starsCount: Int,
    onToggleStar: () -> Unit,
    onOpenLists: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val containerColor by animateColorAsState(
        targetValue = if (isStarred) MaterialTheme.colorScheme.primaryContainer else extended.subtlePill,
        label = "starContainerColor",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isStarred) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        label = "starContentColor",
    )
    val starTint by animateColorAsState(
        targetValue = if (isStarred) extended.amber else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "starIconTint",
    )
    val formattedStars = remember(starsCount) { formatStarCount(starsCount) }

    Row(
        horizontalArrangement = Arrangement.spacedBy(1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onToggleStar,
            shape = RoundedCornerShape(
                topStart = 999.dp,
                bottomStart = 999.dp,
                topEnd = 6.dp,
                bottomEnd = 6.dp,
            ),
            color = containerColor,
            modifier = Modifier.heightIn(min = 40.dp),
        ) {
            Row(
                modifier = Modifier.padding(start = 12.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (isStarred) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                    contentDescription = if (isStarred) "Unstar repository" else "Star repository",
                    modifier = Modifier.size(16.dp),
                    tint = starTint,
                )
                Text(
                    text = if (isStarred) "Starred · $formattedStars" else "Star · $formattedStars",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = contentColor,
                    maxLines = 1,
                )
            }
        }

        Surface(
            onClick = onOpenLists,
            shape = RoundedCornerShape(
                topStart = 6.dp,
                bottomStart = 6.dp,
                topEnd = 999.dp,
                bottomEnd = 999.dp,
            ),
            color = containerColor,
            modifier = Modifier.heightIn(min = 40.dp),
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Manage star lists",
                    modifier = Modifier.size(18.dp),
                    tint = contentColor,
                )
            }
        }
    }
}

@Composable
private fun QuietRepoActionButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val background by animateColorAsState(
        targetValue = if (isActive) MaterialTheme.colorScheme.primaryContainer else extended.cardSurface,
        label = "quietActionBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        label = "quietActionContent",
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = background,
        border = BorderStroke(1.dp, if (isActive) Color.Transparent else extended.hairline),
        modifier = Modifier.heightIn(min = 40.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun RepoNavigationCard(
    branchName: String,
    openIssuesCount: Int,
    openPrsCount: Int,
    onCodeClick: () -> Unit,
    onIssuesClick: () -> Unit,
    onPrsClick: () -> Unit,
    onActionsClick: () -> Unit,
) {
    LitHubGroupedCard(contentPadding = PaddingValues(0.dp)) {
        RepoNavRow(
            icon = Icons.Rounded.Code,
            title = "Code",
            trailing = {
                Text(
                    text = branchName,
                    style = LitHubMonoMetaTextStyle,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                )
            },
            onClick = onCodeClick,
        )
        LitHubHairlineDivider(startIndent = 52.dp)
        RepoNavRow(
            icon = Icons.Outlined.Adjust,
            title = "Issues",
            trailing = {
                Text(
                    text = openIssuesCount.toString(),
                    style = LitHubMonoMetaTextStyle,
                    color = MaterialTheme.colorScheme.outline,
                )
            },
            onClick = onIssuesClick,
        )
        LitHubHairlineDivider(startIndent = 52.dp)
        RepoNavRow(
            icon = Icons.AutoMirrored.Rounded.MergeType,
            title = "Pull Requests",
            trailing = {
                Text(
                    text = openPrsCount.toString(),
                    style = LitHubMonoMetaTextStyle,
                    color = MaterialTheme.colorScheme.outline,
                )
            },
            onClick = onPrsClick,
        )
        LitHubHairlineDivider(startIndent = 52.dp)
        RepoNavRow(
            icon = Icons.Outlined.PlayCircle,
            title = "Actions",
            trailing = {
                LitHubStatusPill(
                    label = "Passing",
                    tone = LitHubStatusTone.OPEN,
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(LitHubTheme.extendedColors.emerald),
                        )
                    },
                )
            },
            onClick = onActionsClick,
        )
    }
}

@Composable
private fun RepoNavRow(
    icon: ImageVector,
    title: String,
    trailing: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.width(8.dp))
        trailing()
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.outline,
        )
    }
}

@Composable
private fun RepoReadmeCard(
    repo: RepoSummary,
) {
    val readmeBody = remember(repo.readmePreview) {
        repo.readmePreview.trim().take(2400)
    }

    LitHubGroupedCard(contentPadding = PaddingValues(16.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Description,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.outline,
            )
            Text(
                text = "README.md",
                style = LitHubMonoMetaTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (readmeBody.isBlank()) {
            Text(
                text = "No README found for this repository.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                text = readmeBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun rememberKotlinSnippet(code: String): AnnotatedString {
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val purple = LitHubTheme.extendedColors.purple
    val emerald = LitHubTheme.extendedColors.emerald
    return remember(code, primary, onSurface, purple, emerald) {
        buildAnnotatedString {
            val lines = code.lines()
            lines.forEachIndexed { index, line ->
                val trimmed = line.trimStart()
                val indent = line.take(line.length - trimmed.length)
                append(indent)
                when {
                    trimmed.startsWith("@") -> {
                        withStyle(SpanStyle(color = purple)) { append(trimmed) }
                    }
                    trimmed.startsWith("fun ") -> {
                        withStyle(SpanStyle(color = primary, fontWeight = FontWeight.Medium)) {
                            append("fun")
                        }
                        withStyle(SpanStyle(color = onSurface)) {
                            append(trimmed.removePrefix("fun"))
                        }
                    }
                    trimmed.contains(".expressive()") -> {
                        val before = trimmed.substringBefore("expressive()")
                        withStyle(SpanStyle(color = onSurface)) { append(before) }
                        withStyle(SpanStyle(color = emerald)) { append("expressive") }
                        withStyle(SpanStyle(color = onSurface)) { append("()") }
                    }
                    else -> {
                        withStyle(SpanStyle(color = onSurface)) { append(trimmed) }
                    }
                }
                if (index < lines.lastIndex) append("\n")
            }
        }
    }
}

@Composable
private fun BranchPickerSheetContent(
    branches: List<RepoBranch>,
    selectedBranch: String,
    onSelect: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        Text(
            text = "Switch branch",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(12.dp))
        branches.forEachIndexed { index, branch ->
            val isSelected = branch.name == selectedBranch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable { onSelect(branch.name) }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountTree,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = branch.name,
                            style = LitHubMonoMetaTextStyle.copy(
                                fontSize = 13.5.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                        if (branch.isDefault) {
                            LitHubStatusPill(label = "default", tone = LitHubStatusTone.NEUTRAL)
                        }
                    }
                    Text(
                        text = "${branch.commitsCount} commits · updated ${branch.updatedRelative}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (index < branches.lastIndex) {
                LitHubHairlineDivider()
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun StarListSheetContent(
    selectedList: String,
    onSelect: (String) -> Unit,
) {
    val lists = remember { listOf("Starred", "Android Reference", "MD3 Expressive", "Weekend Reading") }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        Text(
            text = "Add to list",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(12.dp))
        lists.forEachIndexed { index, listName ->
            val isSelected = listName == selectedList
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { onSelect(listName) }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = listName,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (index < lists.lastIndex) LitHubHairlineDivider()
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun ActionsSheetContent(
    runs: List<RepoWorkflowRun>,
    onDismiss: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        Text(
            text = "Recent Actions",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(12.dp))
        if (runs.isEmpty()) {
            Text(
                text = "No recent workflow runs.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(16.dp))
            return
        }
        runs.forEachIndexed { index, run ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable(onClick = onDismiss)
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = when (run.status) {
                        CheckStatus.PASSING -> LitHubTheme.extendedColors.emerald
                        CheckStatus.FAILING -> LitHubTheme.extendedColors.coral
                        else -> LitHubTheme.extendedColors.amber
                    },
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = run.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${run.branch} · ${run.duration}",
                        style = LitHubMonoMetaTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LitHubStatusPill(label = "Passing", tone = LitHubStatusTone.OPEN)
            }
            if (index < runs.lastIndex) LitHubHairlineDivider()
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun RepoCodeBrowserSheetContent(
    repoFullName: String,
    branch: String,
    state: RepoCodeBrowserState,
    onNavigateUp: () -> Unit,
    onOpenItem: (RepoContentItem) -> Unit,
    onRetry: () -> Unit,
) {
    val selectedFile = state.selectedFile
    val canNavigateUp = selectedFile != null || state.currentPath.isNotEmpty()
    val breadcrumb = when {
        selectedFile != null -> selectedFile.path
        state.currentPath.isNotEmpty() -> state.currentPath
        else -> "/"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 320.dp, max = 640.dp)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (canNavigateUp) {
                IconButton(
                    onClick = onNavigateUp,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Up",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = selectedFile?.path?.substringAfterLast('/') ?: "Code",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$repoFullName · $branch · $breadcrumb",
                    style = LitHubMonoMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selectedFile != null) {
                LitHubStatusPill(
                    label = selectedFile.language.uppercase(Locale.US),
                    tone = LitHubStatusTone.INFO,
                )
            }
        }

        when {
            state.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Loading from GitHub…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            state.errorMessage != null -> {
                LitHubGroupedCard(contentPadding = PaddingValues(16.dp)) {
                    Text(
                        text = "Could not load contents",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = LitHubTheme.extendedColors.coral,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = onRetry,
                        contentPadding = PaddingValues(horizontal = 0.dp),
                    ) {
                        Text("Retry")
                    }
                }
            }

            selectedFile != null -> {
                val numberedCode = remember(selectedFile.path, selectedFile.lines) {
                    val width = selectedFile.lines.size.coerceAtLeast(1).toString().length.coerceAtLeast(2)
                    selectedFile.lines.mapIndexed { idx, line ->
                        "${(idx + 1).toString().padStart(width, ' ')}  $line"
                    }.joinToString("\n")
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                ) {
                    LitHubCodeBlock(
                        code = numberedCode.ifEmpty { "(Empty file)" },
                        softWrap = false,
                    )
                }
            }

            state.entries.isEmpty() -> {
                LitHubGroupedCard(contentPadding = PaddingValues(16.dp)) {
                    Text(
                        text = "Empty directory",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                ) {
                    items(
                        items = state.entries,
                        key = { it.path },
                    ) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { onOpenItem(item) }
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (item.isDirectory) Icons.Outlined.Folder else Icons.Outlined.Description,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = if (item.isDirectory) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (item.isDirectory) FontWeight.Medium else FontWeight.Normal,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (!item.isDirectory && item.size > 0L) {
                                Text(
                                    text = formatFileSize(item.size),
                                    style = LitHubMonoMetaTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.outline,
                            )
                        }
                        LitHubHairlineDivider(startIndent = 30.dp)
                    }
                }
            }
        }
    }
}

private fun formatFileSize(bytes: Long): String = when {
    bytes >= 1_048_576L -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576f)
    bytes >= 1_024L -> String.format(Locale.US, "%.1f KB", bytes / 1_024f)
    else -> "${bytes} B"
}

private fun formatStarCount(count: Int): String =
    NumberFormat.getIntegerInstance(Locale.US).format(count)
