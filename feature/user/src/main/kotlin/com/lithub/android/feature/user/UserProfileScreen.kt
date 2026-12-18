package com.lithub.android.feature.user

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.icon.LitHubIcons

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalFoundationApi::class,
)
@Composable
fun UserProfileScreen(
    username: String,
    onBack: () -> Unit,
    onRepoClick: (owner: String, repo: String) -> Unit,
    onUserClick: (username: String) -> Unit,
    onOpenUrl: (String) -> Unit = {},
    initialTab: UserProfileTab = UserProfileTab.OVERVIEW,
    initialSocialSegment: UserSocialSegment = UserSocialSegment.FOLLOWERS,
    viewModel: UserProfileViewModel = hiltViewModel(),
) {
    LaunchedEffect(username, initialTab, initialSocialSegment) {
        viewModel.load(username, initialTab, initialSocialSegment)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val listState = rememberLazyListState()

    val isSocialSubview = uiState.selectedTab == UserProfileTab.SOCIAL
    val canReturnFromSocial = isSocialSubview && uiState.returnTabAfterSocial != null

    BackHandler(enabled = canReturnFromSocial) {
        viewModel.closeSocialSubview()
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    val showTopBarTitle by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset >= 120
        }
    }

    val fastEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val profile = uiState.profile
    val activeLogin = profile?.login?.takeIf { it.isNotBlank() } ?: username.trim()
    val displayTitle = remember(profile?.name, profile?.login, activeLogin) {
        val rawName = profile?.name?.trim().orEmpty()
        if (rawName.isNotEmpty() && !rawName.equals(activeLogin, ignoreCase = true)) {
            rawName
        } else {
            activeLogin.ifBlank { "Profile" }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding(),
            ) { data ->
                LitHubSnackbar(snackbarData = data)
            }
        },
        topBar = {
            TopAppBar(
                modifier = Modifier.statusBarsPadding(),
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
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
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                title = {
                    if (isSocialSubview) {
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        AnimatedVisibility(
                            visible = showTopBarTitle && profile != null,
                            enter = fadeIn(fastEffects),
                            exit = fadeOut(fastEffects),
                        ) {
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.titleMedium.copy(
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
                    if (!isSocialSubview && activeLogin.isNotBlank()) {
                        IconButton(
                            onClick = { shareUserProfile(context, activeLogin) },
                        ) {
                            Icon(
                                imageVector = LitHubIcons.Share,
                                contentDescription = "Share profile",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(
                            onClick = { onOpenUrl("https://github.com/$activeLogin") },
                        ) {
                            Icon(
                                imageVector = LitHubIcons.OpenInNew,
                                contentDescription = "Open in browser",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier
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
                    )
                }

                uiState.isLoadingProfile && profile == null -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = 0.dp,
                            bottom = navBarBottom + 24.dp,
                        ),
                    ) {
                        item(key = "hero_skeleton") {
                            UserProfileHeroSkeleton()
                        }
                        item(key = "list_skeleton") {
                            UserProfileListSkeleton(itemCount = 5)
                        }
                    }
                }

                uiState.profileError != null && profile == null -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 24.dp,
                            bottom = navBarBottom + 24.dp,
                        ),
                    ) {
                        item(key = "profile_error") {
                            LitHubErrorState(
                                title = "Couldn't load profile",
                                message = uiState.profileError.orEmpty(),
                                onRetry = viewModel::retryProfile,
                            )
                        }
                    }
                }

                profile != null -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = 0.dp,
                            bottom = navBarBottom + 24.dp,
                        ),
                    ) {
                        item(key = "hero", contentType = "hero") {
                            UserProfileHeroCard(
                                profile = profile,
                                isFollowPending = uiState.isFollowPending,
                                onToggleFollow = viewModel::toggleFollow,
                                onOpenUrl = onOpenUrl,
                                onOpenSocial = viewModel::openSocial,
                            )
                        }

                        stickyHeader(key = "tabs", contentType = "tabs") {
                            UserProfileTabStrip(
                                selectedTab = uiState.selectedTab,
                                publicRepos = profile.publicRepos,
                                onSelectTab = viewModel::selectTab,
                            )
                        }

                        when (uiState.selectedTab) {
                            UserProfileTab.OVERVIEW -> overviewTabItems(
                                ownerLogin = profile.login,
                                popularRepos = uiState.popularRepos,
                                isLoadingRepos = uiState.isLoadingRepos,
                                events = uiState.events,
                                isLoadingEvents = uiState.isLoadingEvents,
                                eventsError = uiState.eventsError,
                                onRetryEvents = viewModel::retryEvents,
                                onViewAllRepos = { viewModel.selectTab(UserProfileTab.REPOSITORIES) },
                                onRepoClick = onRepoClick,
                            )

                            UserProfileTab.REPOSITORIES -> repositoriesTabItems(
                                ownerLogin = profile.login,
                                repos = uiState.sortedRepos,
                                selectedSort = uiState.repoSort,
                                isLoading = uiState.isLoadingRepos,
                                errorMessage = uiState.reposError,
                                onSelectSort = viewModel::selectRepoSort,
                                onRetry = viewModel::retryRepos,
                                onRepoClick = onRepoClick,
                            )

                            UserProfileTab.STARRED -> starredTabItems(
                                starredRepos = uiState.starredRepos,
                                isLoading = uiState.isLoadingStarred,
                                errorMessage = uiState.starredError,
                                onRetry = viewModel::retryStarred,
                                onRepoClick = onRepoClick,
                            )

                            UserProfileTab.GISTS -> gistsTabItems(
                                gists = uiState.gists,
                                isLoading = uiState.isLoadingGists,
                                errorMessage = uiState.gistsError,
                                onRetry = viewModel::retryGists,
                                onGistClick = viewModel::openGist,
                            )

                            UserProfileTab.SOCIAL -> Unit
                        }
                    }
                }
            }
        }
    }

    val selectedGist = uiState.selectedGist
    if (selectedGist != null) {
        GistDetailBottomSheet(
            gist = selectedGist,
            isLoading = uiState.isLoadingGistDetail,
            errorMessage = uiState.gistDetailError,
            onRetry = viewModel::retryGistDetail,
            onOpenUrl = onOpenUrl,
            onDismiss = viewModel::dismissGist,
        )
    }
}

private fun shareUserProfile(context: Context, login: String) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, "https://github.com/$login")
    }
    context.startActivity(Intent.createChooser(shareIntent, "Share @$login"))
}
