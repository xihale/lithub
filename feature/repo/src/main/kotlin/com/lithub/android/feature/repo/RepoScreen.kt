package com.lithub.android.feature.repo

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubCodeBlock
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.component.LitHubStatusPill
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.RepoContentItem
import com.lithub.android.core.model.RepoSummary
import kotlinx.coroutines.delay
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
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
    val defaultEffectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                LitHubSnackbar(snackbarData = data)
            }
        },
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
                            imageVector = LitHubIcons.ArrowBack,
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
                            imageVector = LitHubIcons.Share,
                            contentDescription = "Share repository",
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
        val contentState = when {
            repo != null -> "content"
            uiState.isLoading -> "loading"
            else -> "error"
        }
        AnimatedContent(
            targetState = contentState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            transitionSpec = {
                fadeIn(defaultEffectsSpec) togetherWith fadeOut(defaultEffectsSpec)
            },
            label = "repoOverviewContent",
        ) { target ->
            when (target) {
                "loading" -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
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
                    }
                }

                "error" -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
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

                else -> {
                    val loadedRepo = repo ?: return@AnimatedContent
                    PullToRefreshBox(
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = viewModel::refresh,
                        modifier = Modifier.fillMaxSize(),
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
                                item(key = "repo-error-banner", contentType = "error-banner") {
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

                            item(key = "hero", contentType = "hero") {
                                RepoHeroCard(
                                    repo = loadedRepo,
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
                                                else "Forked ${loadedRepo.fullName} to your account",
                                            )
                                        }
                                    },
                                )
                            }

                            item(key = "navigation-group", contentType = "navigation") {
                                RepoNavigationCard(
                                    branchName = uiState.selectedBranch,
                                    openIssuesCount = loadedRepo.openIssuesCount,
                                    openPrsCount = loadedRepo.openPrsCount,
                                    onCodeClick = {
                                        viewModel.openCodeBrowser()
                                    },
                                    onIssuesClick = {
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar("${loadedRepo.openIssuesCount} open issues in ${loadedRepo.fullName}")
                                        }
                                    },
                                    onPrsClick = {
                                        val prNum = uiState.primaryPrNumber
                                        if (prNum != null) {
                                            onOpenPr(loadedRepo.fullName, prNum)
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

                            item(key = "readme-card", contentType = "readme") {
                                RepoReadmeCard(
                                    repo = loadedRepo,
                                )
                            }
                        }
                    }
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
            modifier = Modifier.heightIn(min = 40.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = LitHubIcons.AccountTree,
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
                icon = LitHubIcons.Visibility,
                label = if (isWatching) "Watching" else "Watch",
                isActive = isWatching,
                onClick = onToggleWatch,
            )

            QuietRepoActionButton(
                icon = LitHubIcons.CallSplit,
                label = "Fork · $forksCount",
                isActive = hasForked,
                onClick = onFork,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StarSplitButton(
    isStarred: Boolean,
    starsCount: Int,
    onToggleStar: () -> Unit,
    onOpenLists: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val colorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val containerColor by animateColorAsState(
        targetValue = if (isStarred) MaterialTheme.colorScheme.primaryContainer else extended.subtlePill,
        animationSpec = colorSpec,
        label = "starContainerColor",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isStarred) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        animationSpec = colorSpec,
        label = "starContentColor",
    )
    val starTint by animateColorAsState(
        targetValue = if (isStarred) extended.amber else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = colorSpec,
        label = "starIconTint",
    )
    var starPulse by remember { mutableStateOf(false) }
    var previousStarred by remember { mutableStateOf(isStarred) }
    LaunchedEffect(isStarred) {
        if (previousStarred != isStarred) {
            previousStarred = isStarred
            starPulse = true
            delay(140)
            starPulse = false
        }
    }
    val starScale by animateFloatAsState(
        targetValue = if (starPulse) 1.25f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "starIconScale",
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
                    imageVector = if (isStarred) LitHubIcons.Star else LitHubIcons.StarOutline,
                    contentDescription = if (isStarred) "Unstar repository" else "Star repository",
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer {
                            scaleX = starScale
                            scaleY = starScale
                        },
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
                    imageVector = LitHubIcons.KeyboardArrowDown,
                    contentDescription = "Manage star lists",
                    modifier = Modifier.size(18.dp),
                    tint = contentColor,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun QuietRepoActionButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val colorSpec = MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val background by animateColorAsState(
        targetValue = if (isActive) MaterialTheme.colorScheme.primaryContainer else extended.subtlePill,
        animationSpec = colorSpec,
        label = "quietActionBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        animationSpec = colorSpec,
        label = "quietActionContent",
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = background,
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
            icon = LitHubIcons.Code,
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
            icon = LitHubIcons.Adjust,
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
            icon = LitHubIcons.MergeType,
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
            icon = LitHubIcons.PlayCircle,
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
            imageVector = LitHubIcons.ChevronRight,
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
                imageVector = LitHubIcons.Description,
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
                    imageVector = LitHubIcons.AccountTree,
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
                        imageVector = LitHubIcons.Check,
                        contentDescription = "Selected",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (index < branches.lastIndex) {
                Spacer(modifier = Modifier.height(4.dp))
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
                        imageVector = LitHubIcons.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (index < lists.lastIndex) Spacer(modifier = Modifier.height(2.dp))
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
                    imageVector = LitHubIcons.CheckCircle,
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
                val (statusLabel, statusTone) = when (run.status) {
                    CheckStatus.PASSING -> "Passing" to LitHubStatusTone.OPEN
                    CheckStatus.FAILING -> "Failing" to LitHubStatusTone.CLOSED
                    CheckStatus.RUNNING -> "Running" to LitHubStatusTone.WARNING
                    CheckStatus.PENDING -> "Pending" to LitHubStatusTone.NEUTRAL
                }
                LitHubStatusPill(label = statusLabel, tone = statusTone)
            }
            if (index < runs.lastIndex) Spacer(modifier = Modifier.height(4.dp))
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    val defaultEffectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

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
                ) {
                    Icon(
                        imageVector = LitHubIcons.ArrowBack,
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

        val browserStateKey = when {
            state.isLoading -> "loading"
            state.errorMessage != null -> "error"
            selectedFile != null -> "file:${selectedFile.path}"
            state.entries.isEmpty() -> "empty:${state.currentPath}"
            else -> "dir:${state.currentPath}"
        }

        AnimatedContent(
            targetState = browserStateKey,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            transitionSpec = {
                fadeIn(defaultEffectsSpec) togetherWith fadeOut(defaultEffectsSpec)
            },
            label = "codeBrowserContent",
        ) { targetKey ->
            when {
                targetKey == "loading" -> {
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

                targetKey == "error" -> {
                    LitHubGroupedCard(contentPadding = PaddingValues(16.dp)) {
                        Text(
                            text = "Could not load contents",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = LitHubTheme.extendedColors.coral,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = state.errorMessage.orEmpty(),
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

                targetKey.startsWith("file:") && selectedFile != null -> {
                    val numberedCode = remember(selectedFile.path, selectedFile.lines) {
                        val width = selectedFile.lines.size.coerceAtLeast(1).toString().length.coerceAtLeast(2)
                        selectedFile.lines.mapIndexed { idx, line ->
                            "${(idx + 1).toString().padStart(width, ' ')}  $line"
                        }.joinToString("\n")
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        LitHubCodeBlock(
                            code = numberedCode.ifEmpty { "(Empty file)" },
                            softWrap = false,
                        )
                    }
                }

                targetKey.startsWith("empty:") -> {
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
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(
                            items = state.entries,
                            key = { it.path },
                            contentType = { if (it.isDirectory) "directory" else "file" },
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
                                    imageVector = if (item.isDirectory) LitHubIcons.Folder else LitHubIcons.Description,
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
                                    imageVector = LitHubIcons.ChevronRight,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.outline,
                                )
                            }
                        }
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
