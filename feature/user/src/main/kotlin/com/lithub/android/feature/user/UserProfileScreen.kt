package com.lithub.android.feature.user
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.ClipboardCopyRequest
import com.lithub.android.core.designsystem.component.ClipboardFeedbackHost
import com.lithub.android.core.designsystem.component.ClipboardFeedbackMessages
import com.lithub.android.core.designsystem.component.LitHubBackHandler
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubPaginationEffect
import com.lithub.android.core.designsystem.component.LitHubPaginationState
import com.lithub.android.core.designsystem.component.LitHubPullToRefreshBox
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenAutoHideHeader
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.copyTextWithFeedback
import com.lithub.android.core.designsystem.component.defaultLitHubTopAppBarWindowInsets
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.component.resolve
import com.lithub.android.core.designsystem.component.shareTextUrl
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.dispatchTarget
import com.lithub.android.core.designsystem.R as DesignSystemR

@Composable
fun UserProfileScreen(
    username: String,
    onBack: () -> Unit,
    onRepoClick: (owner: String, repo: String) -> Unit,
    onUserClick: (username: String) -> Unit,
    onOpenPr: ((repoFullName: String, number: Int, targetCommentId: Long?) -> Unit)? = null,
    onOpenPrReviewComment: ((repoFullName: String, number: Int, targetReviewCommentId: Long) -> Unit)? = null,
    onOpenIssue: ((owner: String, repo: String, number: Int, targetCommentId: Long?) -> Unit)? = null,
    onOpenRelease: ((owner: String, repo: String, tag: String?, releaseId: Long?) -> Unit)? = null,
    onOpenCommit: ((owner: String, repo: String, sha: String) -> Unit)? = null,
    onOpenDiscussions: ((owner: String, repo: String, discussionNumber: Int?) -> Unit)? = null,
    onOpenCodeBrowser: ((owner: String, repo: String, ref: String) -> Unit)? = null,
    onOpenGist: (gistId: String, owner: String?) -> Unit = { _, _ -> },
    onOpenUrl: (String) -> Unit = {},
    initialTab: UserProfileTab = UserProfileTab.OVERVIEW,
    initialSocialSegment: UserSocialSegment = UserSocialSegment.FOLLOWERS,
    gistMutationVersion: Int = 0,
    viewModel: UserProfileViewModel = hiltViewModel(),
) {
    LaunchedEffect(username, initialTab, initialSocialSegment) {
        viewModel.load(username, initialTab, initialSocialSegment)
    }
    var lastHandledGistMutationVersion by rememberSaveable { mutableIntStateOf(gistMutationVersion) }
    LaunchedEffect(gistMutationVersion) {
        if (gistMutationVersion != lastHandledGistMutationVersion) {
            lastHandledGistMutationVersion = gistMutationVersion
            viewModel.refreshGistsIfLoaded()
        }
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val zenMode = LitHubTheme.zenMode
    val chromeState = rememberZenScrollChromeState(enabled = zenMode.isMinimalistUiActive)
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val haptics = rememberLitHubHaptics()
    val context = LocalContext.current
    val listState = rememberLazyListState()
    SyncZenChromeAtTop(listState = listState, chromeState = chromeState)

    val onEventClick =
        remember(
            onRepoClick,
            onOpenPr,
            onOpenPrReviewComment,
            onOpenIssue,
            onOpenRelease,
            onOpenCommit,
            onOpenDiscussions,
            onOpenCodeBrowser,
        ) {
            { event: GitHubEventItem ->
                event.dispatchTarget(
                    onOpenRepo = onRepoClick,
                    onOpenPr = onOpenPr,
                    onOpenPrReviewComment = onOpenPrReviewComment,
                    onOpenIssue = onOpenIssue,
                    onOpenRelease = onOpenRelease,
                    onOpenCommit = onOpenCommit,
                    onOpenDiscussions = onOpenDiscussions,
                    onOpenCodeBrowser = onOpenCodeBrowser,
                )
            }
        }

    val isSocialSubview = uiState.selectedTab == UserProfileTab.SOCIAL
    val canReturnFromSocial = isSocialSubview && uiState.returnTabAfterSocial != null

    LaunchedEffect(uiState.snackbarMessage, uiState.snackbarError) {
        val message =
            uiState.snackbarError?.resolve(context)
                ?: uiState.snackbarMessage?.resolve(context)
                ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    LitHubPaginationEffect(
        listState = listState,
        itemCount = uiState.starredRepos.size,
        state =
            LitHubPaginationState(
                hasMore = uiState.hasMoreStarred,
                isLoading = uiState.isLoadingStarred,
                isLoadingMore = uiState.isLoadingMoreStarred,
                loadMoreError = uiState.starredLoadMoreError,
            ),
        onLoadMore = viewModel::loadMoreStarred,
        enabled = uiState.selectedTab == UserProfileTab.STARRED,
    )

    LitHubPaginationEffect(
        listState = listState,
        itemCount = uiState.repos.size,
        state =
            LitHubPaginationState(
                hasMore = uiState.hasMoreRepos,
                isLoading = uiState.isLoadingRepos,
                isLoadingMore = uiState.isLoadingMoreRepos,
                loadMoreError = uiState.reposLoadMoreError,
            ),
        onLoadMore = viewModel::loadMoreRepos,
        enabled = uiState.selectedTab == UserProfileTab.REPOSITORIES,
    )

    LitHubPaginationEffect(
        listState = listState,
        itemCount = uiState.orgMembers.size,
        state =
            LitHubPaginationState(
                hasMore = uiState.hasMoreOrgMembers,
                isLoading = uiState.isLoadingOrgMembers,
                isLoadingMore = uiState.isLoadingMoreOrgMembers,
                loadMoreError = uiState.orgMembersLoadMoreError,
            ),
        onLoadMore = viewModel::loadMoreOrgMembers,
        enabled = uiState.selectedTab == UserProfileTab.MEMBERS,
    )

    LitHubPaginationEffect(
        listState = listState,
        itemCount = uiState.gists.size,
        state =
            LitHubPaginationState(
                hasMore = uiState.hasMoreGists,
                isLoading = uiState.isLoadingGists,
                isLoadingMore = uiState.isLoadingMoreGists,
                loadMoreError = uiState.gistsLoadMoreError,
                hasLoadedAdditionalPage = uiState.gistsPage > 1,
            ),
        onLoadMore = viewModel::loadMoreGists,
        enabled = uiState.selectedTab == UserProfileTab.GISTS,
    )

    val showTopBarTitle by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset >= 120
        }
    }

    val profile = uiState.profile
    val activeLogin = profile?.login?.takeIf { it.isNotBlank() } ?: username.trim()
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    val externalUrlOpener = LocalExternalUrlOpener.current
    val profileUrl =
        remember(activeLogin, webBaseUrl) {
            if (activeLogin.isNotBlank()) {
                GitHubUrlBuilder.userUrl(activeLogin, webBaseUrl)
            } else {
                ""
            }
        }
    val displayTitle =
        remember(profile?.name, profile?.login, activeLogin) {
            val rawName = profile?.name?.trim().orEmpty()
            if (rawName.isNotEmpty() && !rawName.equals(activeLogin, ignoreCase = true)) {
                rawName
            } else {
                activeLogin.ifBlank { "Profile" }
            }
        }

    val isOwnProfile = profile?.isCurrentUser == true

    Box(modifier = Modifier.fillMaxSize()) {
        LitHubBackHandler(
            enabled = canReturnFromSocial,
            onBack = { viewModel.closeSocialSubview() },
        )
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .nestedScroll(chromeState.nestedScrollConnection),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    LitHubSnackbarHost(hostState = snackbarHostState)
                },
                topBar = {
                    ZenAutoHideHeader(state = chromeState) {
                        // Applies defaultLitHubTopAppBarWindowInsets() via modifier for ZenAutoHideHeader layout.
                        @Suppress("LitHubDesignSystemGuardrail")
                        LitHubTopAppBar(
                            modifier = Modifier.windowInsetsPadding(defaultLitHubTopAppBarWindowInsets()),
                            windowInsets = WindowInsets(0, 0, 0, 0),
                            navigationIcon = {
                                IconButton(
                                    onClick = {
                                        if (canReturnFromSocial) {
                                            viewModel.closeSocialSubview()
                                        } else {
                                            onBack()
                                        }
                                    },
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.ArrowBack,
                                        contentDescription = stringResource(R.string.user_back_cd),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            },
                            title = {
                                if (isSocialSubview) {
                                    Text(
                                        text = displayTitle,
                                        style =
                                            MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                } else {
                                    AnimatedVisibility(
                                        visible = showTopBarTitle && profile != null,
                                        enter = LitHubMotion.fadeEnter(),
                                        exit = LitHubMotion.fadeExit(),
                                    ) {
                                        Text(
                                            text = displayTitle,
                                            style =
                                                MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            },
                            actions = {
                                if (!isSocialSubview && uiState.selectedTab == UserProfileTab.GISTS && isOwnProfile) {
                                    IconButton(onClick = viewModel::openCreateGistDialog) {
                                        Icon(
                                            imageVector = LitHubIcons.Add,
                                            contentDescription = stringResource(R.string.user_new_gist_cd),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                                if (!isSocialSubview && activeLogin.isNotBlank()) {
                                    val shareProfileTitle =
                                        stringResource(
                                            DesignSystemR.string.designsystem_share_chooser_title,
                                            "@$activeLogin",
                                        )
                                    val copiedValueFormat =
                                        stringResource(
                                            DesignSystemR.string.designsystem_clipboard_copied_value,
                                        )
                                    val copyFailedMessage =
                                        stringResource(
                                            DesignSystemR.string.designsystem_clipboard_copy_failed,
                                        )
                                    var overflowExpanded by remember(activeLogin) { mutableStateOf(false) }
                                    IconButton(
                                        onClick = {
                                            shareTextUrl(
                                                context = context,
                                                url = profileUrl,
                                                title = shareProfileTitle,
                                                subject = "@$activeLogin",
                                            )
                                        },
                                    ) {
                                        Icon(
                                            imageVector = LitHubIcons.Share,
                                            contentDescription =
                                                stringResource(
                                                    R.string.user_share_profile_cd,
                                                ),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    Box {
                                        IconButton(onClick = { overflowExpanded = true }) {
                                            Icon(
                                                imageVector = LitHubIcons.MoreVert,
                                                contentDescription =
                                                    stringResource(
                                                        DesignSystemR.string.designsystem_action_more_options,
                                                    ),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        LitHubDropdownMenu(
                                            expanded = overflowExpanded,
                                            onDismissRequest = { overflowExpanded = false },
                                            offset = DpOffset((-12).dp, 4.dp),
                                        ) {
                                            val profileUrlLabel = stringResource(R.string.user_profile_url_label)
                                            LitHubDropdownMenuItem(
                                                text =
                                                    stringResource(
                                                        DesignSystemR.string.designsystem_action_copy_url,
                                                    ),
                                                leadingIcon = LitHubIcons.ContentCopy,
                                                onClick = {
                                                    overflowExpanded = false
                                                    copyTextWithFeedback(
                                                        context = context,
                                                        request =
                                                            ClipboardCopyRequest(
                                                                label = profileUrlLabel,
                                                                text = profileUrl,
                                                            ),
                                                        messages =
                                                            ClipboardFeedbackMessages(
                                                                copied =
                                                                    String.format(
                                                                        copiedValueFormat,
                                                                        profileUrl,
                                                                    ),
                                                                failed = copyFailedMessage,
                                                            ),
                                                        feedbackHost =
                                                            ClipboardFeedbackHost(
                                                                coroutineScope,
                                                                snackbarHostState,
                                                                haptics,
                                                            ),
                                                    )
                                                },
                                            )
                                            LitHubDropdownMenuItem(
                                                text = stringResource(R.string.user_open_in_browser),
                                                leadingIcon = LitHubIcons.OpenInNew,
                                                onClick = {
                                                    overflowExpanded = false
                                                    externalUrlOpener?.invoke(profileUrl) ?: onOpenUrl(profileUrl)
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
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = viewModel::refresh,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                ) {
                    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    when {
                        isSocialSubview -> {
                            SocialTabContent(
                                segment = uiState.socialSegment,
                                followersCount = profile?.followers ?: uiState.followers.size,
                                followingCount = profile?.following ?: uiState.following.size,
                                followers = uiState.followers,
                                isLoadingFollowers = uiState.isLoadingFollowers,
                                followersError = uiState.followersError,
                                following = uiState.following,
                                isLoadingFollowing = uiState.isLoadingFollowing,
                                followingError = uiState.followingError,
                                onSelectSegment = viewModel::selectSocialSegment,
                                onRetry = viewModel::retrySocial,
                                onUserClick = onUserClick,
                                hasMoreFollowers = uiState.hasMoreFollowers,
                                isLoadingMoreFollowers = uiState.isLoadingMoreFollowers,
                                followersLoadMoreError = uiState.followersLoadMoreError,
                                hasMoreFollowing = uiState.hasMoreFollowing,
                                isLoadingMoreFollowing = uiState.isLoadingMoreFollowing,
                                followingLoadMoreError = uiState.followingLoadMoreError,
                                onLoadMore = viewModel::loadMoreSocial,
                            )
                        }

                        uiState.isLoadingProfile && profile == null -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding =
                                    PaddingValues(
                                        top = 0.dp,
                                        bottom = navBarBottom + 24.dp,
                                    ),
                            ) {
                                item(key = "hero_skeleton") {
                                    UserProfileHeroSkeleton()
                                }
                                item(key = "list_skeleton") {
                                    LitHubListSkeleton(itemCount = 5, showDividers = false)
                                }
                            }
                        }

                        uiState.profileError != null && profile == null -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding =
                                    PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 24.dp,
                                        bottom = navBarBottom + 24.dp,
                                    ),
                            ) {
                                item(key = "profile_error") {
                                    LitHubErrorState(
                                        error = uiState.profileError!!,
                                        title = stringResource(R.string.user_load_profile_error),
                                        onRetry = viewModel::retryProfile,
                                        secondaryActionLabel =
                                            if (profileUrl.isNotBlank()) {
                                                stringResource(DesignSystemR.string.designsystem_action_open_in_browser)
                                            } else {
                                                null
                                            },
                                        onSecondaryAction =
                                            profileUrl.takeIf { it.isNotBlank() }?.let { url ->
                                                { externalUrlOpener?.invoke(url) ?: onOpenUrl(url) }
                                            },
                                    )
                                }
                            }
                        }

                        profile != null -> {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding =
                                    PaddingValues(
                                        top = 0.dp,
                                        bottom = navBarBottom + 24.dp,
                                    ),
                            ) {
                                val profileRefreshError = uiState.profileError
                                if (profileRefreshError != null) {
                                    item(key = "profile_refresh_error", contentType = "status_pill") {
                                        LitHubInlineStatusPill(
                                            message = profileRefreshError.asString(),
                                            onRetry = viewModel::retryProfile,
                                        )
                                    }
                                }

                                item(key = "hero", contentType = "hero") {
                                    UserProfileHeroCard(
                                        profile = profile,
                                        isFollowPending = uiState.isFollowPending,
                                        onToggleFollow = viewModel::toggleFollow,
                                        onOpenUrl = onOpenUrl,
                                        onOpenSocial = viewModel::openSocial,
                                    )
                                }

                                val isOrganization = profile.type.equals("Organization", ignoreCase = true)
                                stickyHeader(key = "tabs", contentType = "tabs") {
                                    UserProfileTabStrip(
                                        selectedTab = uiState.selectedTab,
                                        publicRepos = profile.publicRepos,
                                        isOrganization = isOrganization,
                                        onSelectTab = viewModel::selectTab,
                                    )
                                }

                                when (uiState.selectedTab) {
                                    UserProfileTab.OVERVIEW ->
                                        overviewTabItems(
                                            ownerLogin = profile.login,
                                            pinnedRepos = uiState.pinnedRepos,
                                            popularRepos = uiState.popularRepos,
                                            isLoadingRepos = uiState.isLoadingRepos,
                                            contributionCalendar = uiState.contributionCalendar,
                                            events = uiState.events,
                                            isLoadingEvents = uiState.isLoadingEvents,
                                            eventsError = uiState.eventsError,
                                            onRetryEvents = viewModel::retryEvents,
                                            onViewAllRepos = { viewModel.selectTab(UserProfileTab.REPOSITORIES) },
                                            onRepoClick = onRepoClick,
                                            onEventClick = onEventClick,
                                        )

                                    UserProfileTab.REPOSITORIES ->
                                        repositoriesTabItems(
                                            ownerLogin = profile.login,
                                            repos = uiState.sortedRepos,
                                            selectedSort = uiState.repoSort,
                                            isLoading = uiState.isLoadingRepos,
                                            errorMessage = uiState.reposError,
                                            onSelectSort = viewModel::selectRepoSort,
                                            onRetry = viewModel::retryRepos,
                                            onRepoClick = onRepoClick,
                                            hasMore = uiState.hasMoreRepos,
                                            isLoadingMore = uiState.isLoadingMoreRepos,
                                            loadMoreError = uiState.reposLoadMoreError,
                                            onLoadMore = viewModel::loadMoreRepos,
                                        )

                                    UserProfileTab.STARRED ->
                                        starredTabItems(
                                            starredRepos = uiState.starredRepos,
                                            isLoading = uiState.isLoadingStarred,
                                            errorMessage = uiState.starredError,
                                            onRetry = viewModel::retryStarred,
                                            onRepoClick = onRepoClick,
                                            hasMore = uiState.hasMoreStarred,
                                            isLoadingMore = uiState.isLoadingMoreStarred,
                                            loadMoreError = uiState.starredLoadMoreError,
                                            onLoadMore = viewModel::loadMoreStarred,
                                        )

                                    UserProfileTab.GISTS ->
                                        gistsTabItems(
                                            state =
                                                GistsTabState(
                                                    gists = uiState.gists,
                                                    isLoading = uiState.isLoadingGists,
                                                    errorMessage = uiState.gistsError,
                                                    pagination =
                                                        LitHubPaginationState(
                                                            hasMore = uiState.hasMoreGists,
                                                            isLoading = uiState.isLoadingGists,
                                                            isLoadingMore = uiState.isLoadingMoreGists,
                                                            loadMoreError = uiState.gistsLoadMoreError,
                                                            hasLoadedAdditionalPage = uiState.gistsPage > 1,
                                                        ),
                                                ),
                                            onRetry = viewModel::retryGists,
                                            onLoadMore = viewModel::loadMoreGists,
                                            onGistClick = { gist ->
                                                val owner =
                                                    gist.ownerLogin
                                                        .trim()
                                                        .ifEmpty { activeLogin.trim() }
                                                        .ifEmpty { null }
                                                onOpenGist(gist.id, owner)
                                            },
                                        )

                                    UserProfileTab.MEMBERS ->
                                        orgMembersTabItems(
                                            members = uiState.orgMembers,
                                            isLoading = uiState.isLoadingOrgMembers,
                                            errorMessage = uiState.orgMembersError,
                                            hasMore = uiState.hasMoreOrgMembers,
                                            isLoadingMore = uiState.isLoadingMoreOrgMembers,
                                            loadMoreError = uiState.orgMembersLoadMoreError,
                                            onRetry = viewModel::retryOrgMembers,
                                            onLoadMore = viewModel::loadMoreOrgMembers,
                                            onUserClick = onUserClick,
                                        )

                                    UserProfileTab.TEAMS ->
                                        orgTeamsTabItems(
                                            orgLogin = activeLogin,
                                            teams = uiState.orgTeams,
                                            isLoading = uiState.isLoadingOrgTeams,
                                            errorMessage = uiState.orgTeamsError,
                                            isScopeMissing = uiState.orgTeamsScopeMissing,
                                            onRetry = viewModel::retryOrgTeams,
                                        )

                                    UserProfileTab.SOCIAL -> Unit
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.isCreateGistDialogVisible) {
        GistEditorDialog(
            existingGist = null,
            isSubmitting = uiState.isCreatingGist,
            errorMessage = uiState.createGistError,
            onSave = { description, _, filename, content, isPublic ->
                viewModel.createGist(
                    description = description,
                    filename = filename,
                    content = content,
                    isPublic = isPublic,
                )
            },
            onDismiss = viewModel::dismissCreateGistDialog,
        )
    }
}
