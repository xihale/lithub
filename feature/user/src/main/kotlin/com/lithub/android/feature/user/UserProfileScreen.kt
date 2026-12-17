package com.lithub.android.feature.user

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubSnackbar
import com.lithub.android.core.designsystem.icon.LitHubIcons

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UserProfileScreen(
    username: String,
    onBack: () -> Unit,
    onRepoClick: (owner: String, repo: String) -> Unit,
    onUserClick: (username: String) -> Unit,
    onOpenUrl: (String) -> Unit = {},
    viewModel: UserProfileViewModel = hiltViewModel(),
) {
    LaunchedEffect(username) {
        viewModel.load(username)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    val defaultEffects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val fastEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val defaultSpatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()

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
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = LitHubIcons.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                title = {
                    Text(
                        text = uiState.profile?.login?.let { "@$it" }
                            ?: username.trim().let { if (it.isNotEmpty()) "@$it" else "Profile" },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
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
            val profile = uiState.profile
            when {
                uiState.isLoadingProfile && profile == null -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 24.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item(key = "hero_skeleton") {
                            UserProfileHeroSkeleton()
                        }
                        item(key = "list_skeleton") {
                            LitHubListSkeleton(itemCount = 5)
                        }
                    }
                }

                uiState.profileError != null && profile == null -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 24.dp,
                            bottom = 24.dp,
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
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                    ) {
                        UserProfileHeroCard(
                            profile = profile,
                            selectedTab = uiState.selectedTab,
                            socialSegment = uiState.socialSegment,
                            isFollowPending = uiState.isFollowPending,
                            onToggleFollow = viewModel::toggleFollow,
                            onOpenUrl = onOpenUrl,
                            onStatClick = viewModel::selectStatTarget,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        UserProfileTabStrip(
                            selectedTab = uiState.selectedTab,
                            onSelectTab = viewModel::selectTab,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )

                        AnimatedContent(
                            targetState = uiState.selectedTab,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            transitionSpec = {
                                val direction = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                                (fadeIn(defaultEffects) + slideInHorizontally(defaultSpatial) { width ->
                                    (width / 10) * direction
                                }) togetherWith fadeOut(fastEffects)
                            },
                            label = "userProfileTabContent",
                        ) { tab ->
                            when (tab) {
                                UserProfileTab.OVERVIEW -> OverviewTabContent(
                                    popularRepos = uiState.popularRepos,
                                    isLoadingRepos = uiState.isLoadingRepos,
                                    events = uiState.events,
                                    isLoadingEvents = uiState.isLoadingEvents,
                                    eventsError = uiState.eventsError,
                                    onRetryEvents = viewModel::retryEvents,
                                    onViewAllRepos = { viewModel.selectTab(UserProfileTab.REPOSITORIES) },
                                    onRepoClick = onRepoClick,
                                )

                                UserProfileTab.REPOSITORIES -> RepositoriesTabContent(
                                    repos = uiState.sortedRepos,
                                    selectedSort = uiState.repoSort,
                                    isLoading = uiState.isLoadingRepos,
                                    errorMessage = uiState.reposError,
                                    onSelectSort = viewModel::selectRepoSort,
                                    onRetry = viewModel::retryRepos,
                                    onRepoClick = onRepoClick,
                                )

                                UserProfileTab.STARRED -> StarredTabContent(
                                    starredRepos = uiState.starredRepos,
                                    isLoading = uiState.isLoadingStarred,
                                    errorMessage = uiState.starredError,
                                    onRetry = viewModel::retryStarred,
                                    onRepoClick = onRepoClick,
                                )

                                UserProfileTab.SOCIAL -> SocialTabContent(
                                    segment = uiState.socialSegment,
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

                                UserProfileTab.GISTS -> GistsTabContent(
                                    gists = uiState.gists,
                                    isLoading = uiState.isLoadingGists,
                                    errorMessage = uiState.gistsError,
                                    onRetry = viewModel::retryGists,
                                    onGistClick = viewModel::openGist,
                                )
                            }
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
