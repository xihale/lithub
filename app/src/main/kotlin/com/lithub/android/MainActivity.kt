package com.lithub.android

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.NavDisplay
import com.lithub.android.auth.SignInScreen
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.lithubPressScale
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.feature.inbox.InboxScreen
import com.lithub.android.feature.pr.DiffReviewScreen
import com.lithub.android.feature.pr.IssueDetailScreen
import com.lithub.android.feature.pr.PrDetailScreen
import com.lithub.android.feature.repo.RepoScreen
import com.lithub.android.feature.search.SearchScreen
import com.lithub.android.feature.today.TodayScreen
import com.lithub.android.feature.user.UserProfileScreen
import com.lithub.android.feature.user.UserProfileTab
import com.lithub.android.feature.user.UserSocialSegment
import com.lithub.android.navigation.IssueDetailRoute
import com.lithub.android.navigation.LitHubRoute
import com.lithub.android.navigation.UserProfileRoute
import com.lithub.android.profile.ProfileScreen
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var repository: LitHubRepository

    @Inject
    lateinit var authRepository: AuthRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleOAuthCallbackIntent(intent)

        setContent {
            val themeMode by repository.observeThemeMode()
                .collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val codeTheme by repository.observeCodeTheme()
                .collectAsStateWithLifecycle(initialValue = CodeTheme.VITESSE)
            val isDark = when (themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.Transparent.toArgb())
                    } else {
                        SystemBarStyle.light(
                            Color.Transparent.toArgb(),
                            Color.Transparent.toArgb(),
                        )
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(Color.Transparent.toArgb())
                    } else {
                        SystemBarStyle.light(
                            Color.Transparent.toArgb(),
                            Color.Transparent.toArgb(),
                        )
                    },
                )
            }

            LitHubTheme(darkTheme = isDark, codeTheme = codeTheme) {
                LitHubApp(authRepository = authRepository)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOAuthCallbackIntent(intent)
    }

    private fun handleOAuthCallbackIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != "lithub" || uri.host != "oauth" || uri.path?.startsWith("/callback") != true) {
            return
        }
        val code = uri.getQueryParameter("code")
        val state = uri.getQueryParameter("state")
        intent.data = null
        if (!code.isNullOrBlank() && !state.isNullOrBlank()) {
            lifecycleScope.launch {
                authRepository.completePkceCallback(code = code, state = state)
            }
        }
    }
}

private data class TopLevelTab(
    val route: LitHubRoute,
    val label: String,
    val icon: ImageVector,
)

private val topLevelTabs = listOf(
    TopLevelTab(LitHubRoute.Today, "Today", LitHubIcons.WbSunny),
    TopLevelTab(LitHubRoute.Inbox, "Inbox", LitHubIcons.Inbox),
    TopLevelTab(LitHubRoute.Explore, "Explore", LitHubIcons.Explore),
    TopLevelTab(LitHubRoute.Profile, "Profile", LitHubIcons.Person),
)

private data object TabsHostKey

private fun Scene<Any>.isTabsHost(): Boolean {
    val sceneKey = key
    return sceneKey == TabsHostKey || sceneKey == TabsHostKey.toString()
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LitHubApp(authRepository: AuthRepository) {
    val authState by authRepository.authState.collectAsStateWithLifecycle()
    val defaultEffectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    AnimatedContent(
        targetState = authState,
        transitionSpec = {
            fadeIn(defaultEffectsSpec) togetherWith fadeOut(defaultEffectsSpec)
        },
        contentKey = { state ->
            when (state) {
                AuthState.Restoring -> "restoring"
                is AuthState.SignedIn -> "signed-in"
                AuthState.SignedOut,
                AuthState.RequestingCode,
                is AuthState.AwaitingDeviceApproval,
                AuthState.SigningIn,
                is AuthState.Error,
                -> "signed-out"
            }
        },
        label = "auth-state",
    ) { state ->
        when (state) {
            AuthState.Restoring -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                )
            }

            is AuthState.SignedIn -> {
                LitHubAppShell()
            }

            AuthState.SignedOut,
            AuthState.RequestingCode,
            is AuthState.AwaitingDeviceApproval,
            AuthState.SigningIn,
            is AuthState.Error,
            -> {
                SignInScreen()
            }
        }
    }
}

private fun openUrl(context: Context, rawUrl: String) {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty() || trimmed.startsWith("#")) return
    if (trimmed.startsWith("mailto:", ignoreCase = true)) {
        runCatching {
            val emailIntent = Intent(Intent.ACTION_SENDTO, Uri.parse(trimmed))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(emailIntent)
        }
        return
    }
    val normalized = when {
        trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
        !trimmed.contains("://") && !trimmed.contains(":") -> "https://$trimmed"
        else -> return
    }
    val uri = runCatching { Uri.parse(normalized) }.getOrNull() ?: return
    try {
        CustomTabsIntent.Builder()
            .setShowTitle(true)
            .build()
            .launchUrl(context, uri)
    } catch (_: ActivityNotFoundException) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    } catch (_: Exception) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LitHubAppShell() {
    val context = LocalContext.current
    var activeTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val activeTab = topLevelTabs.getOrElse(activeTabIndex) { topLevelTabs.first() }.route
    val visitedTabs = remember { mutableStateListOf<LitHubRoute>(activeTab) }
    val detailBackStack = remember { mutableStateListOf<Any>(TabsHostKey) }
    val isShowingDetail = detailBackStack.size > 1
    val showBottomBar = !isShowingDetail

    val motionScheme = MaterialTheme.motionScheme
    val defaultSpatialSpec = motionScheme.defaultSpatialSpec<IntOffset>()
    val fastEffectsSpec = motionScheme.fastEffectsSpec<Float>()
    val fastEffectsColorSpec = motionScheme.fastEffectsSpec<Color>()
    val extended = LitHubTheme.extendedColors

    val selectTab: (LitHubRoute) -> Unit = { route ->
        val index = topLevelTabs.indexOfFirst { it.route == route }
        if (index >= 0) {
            if (route !in visitedTabs) {
                visitedTabs.add(route)
            }
            activeTabIndex = index
        }
    }

    val pushDetail: (LitHubRoute) -> Unit = { route ->
        detailBackStack.add(route)
    }

    val popBack: () -> Unit = {
        if (detailBackStack.size > 1) {
            detailBackStack.removeAt(detailBackStack.lastIndex)
        }
    }

    BackHandler(enabled = !isShowingDetail && activeTab != LitHubRoute.Today) {
        selectTab(LitHubRoute.Today)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar,
                enter = slideInVertically(defaultSpatialSpec) { it } + fadeIn(fastEffectsSpec),
                exit = slideOutVertically(defaultSpatialSpec) { it } + fadeOut(fastEffectsSpec),
            ) {
                Surface(
                    color = extended.cardSurface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding(),
                    ) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = extended.cardBorder,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .selectableGroup(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            topLevelTabs.forEachIndexed { index, tab ->
                                val selected = activeTabIndex == index
                                val interactionSource = remember { MutableInteractionSource() }
                                val itemColor by animateColorAsState(
                                    targetValue = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        extended.textTertiary
                                    },
                                    animationSpec = fastEffectsColorSpec,
                                    label = "bottom-nav-item-color",
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .lithubPressScale(interactionSource, pressedScale = 0.94f)
                                        .selectable(
                                            selected = selected,
                                            onClick = {
                                                if (!selected) {
                                                    selectTab(tab.route)
                                                }
                                            },
                                            interactionSource = interactionSource,
                                            indication = null,
                                            role = Role.Tab,
                                        ),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = null,
                                        tint = itemColor,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.5.sp,
                                            lineHeight = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            letterSpacing = 0.sp,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                                        ),
                                        color = itemColor,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        val bottomBarPadding = innerPadding.calculateBottomPadding()

        Box(modifier = Modifier.fillMaxSize()) {
            KeepAliveTabHost(
                activeTab = activeTab,
                visitedTabs = visitedTabs,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(bottom = bottomBarPadding),
            ) { tabRoute ->
                when (tabRoute) {
                    LitHubRoute.Today -> TodayScreen(
                        onOpenRepo = { owner, name ->
                            pushDetail(LitHubRoute.Repo(owner, name))
                        },
                        onOpenPr = { repoFullName, number ->
                            pushDetail(LitHubRoute.PrDetail(repoFullName, number))
                        },
                        onOpenSearch = {
                            selectTab(LitHubRoute.Explore)
                        },
                        onUserClick = { username ->
                            if (username.isNotBlank()) {
                                pushDetail(UserProfileRoute(username))
                            }
                        },
                    )
                    LitHubRoute.Inbox -> InboxScreen(
                        onOpenPr = { repoFullName, number ->
                            pushDetail(LitHubRoute.PrDetail(repoFullName, number))
                        },
                        onOpenRepo = { owner, name ->
                            pushDetail(LitHubRoute.Repo(owner, name))
                        },
                        onIssueClick = { owner, repo, number ->
                            pushDetail(IssueDetailRoute(owner, repo, number))
                        },
                    )
                    LitHubRoute.Explore -> SearchScreen(
                        onOpenRepo = { owner, name ->
                            pushDetail(LitHubRoute.Repo(owner, name))
                        },
                        onOpenPr = { repoFullName, number ->
                            pushDetail(LitHubRoute.PrDetail(repoFullName, number))
                        },
                        onUserClick = { username ->
                            if (username.isNotBlank()) {
                                pushDetail(UserProfileRoute(username))
                            }
                        },
                        onIssueClick = { owner, repo, number ->
                            pushDetail(IssueDetailRoute(owner, repo, number))
                        },
                    )
                    LitHubRoute.Profile -> ProfileScreen(
                        onOpenUserProfile = { username, initialTab, initialSocialSegment ->
                            if (username.isNotBlank()) {
                                pushDetail(
                                    UserProfileRoute(
                                        username = username,
                                        initialTab = initialTab.ordinal,
                                        initialSocialSegment = initialSocialSegment.ordinal,
                                    ),
                                )
                            }
                        },
                        onOpenRepo = { owner, name ->
                            pushDetail(LitHubRoute.Repo(owner, name))
                        },
                        onOpenUrl = { url -> openUrl(context, url) },
                    )
                    else -> Unit
                }
            }

            NavDisplay(
                backStack = detailBackStack,
                onBack = popBack,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    if (initialState.isTabsHost()) {
                        (slideInHorizontally(defaultSpatialSpec) { it / 6 } + fadeIn(fastEffectsSpec)) togetherWith
                            fadeOut(fastEffectsSpec)
                    } else {
                        (slideInHorizontally(defaultSpatialSpec) { it / 6 } + fadeIn(fastEffectsSpec)) togetherWith
                            (slideOutHorizontally(defaultSpatialSpec) { -it / 6 } + fadeOut(fastEffectsSpec))
                    }
                },
                popTransitionSpec = {
                    if (targetState.isTabsHost()) {
                        fadeIn(fastEffectsSpec) togetherWith
                            (slideOutHorizontally(defaultSpatialSpec) { it / 6 } + fadeOut(fastEffectsSpec))
                    } else {
                        (slideInHorizontally(defaultSpatialSpec) { -it / 6 } + fadeIn(fastEffectsSpec)) togetherWith
                            (slideOutHorizontally(defaultSpatialSpec) { it / 6 } + fadeOut(fastEffectsSpec))
                    }
                },
                predictivePopTransitionSpec = { _ ->
                    if (targetState.isTabsHost()) {
                        fadeIn(fastEffectsSpec) togetherWith
                            (slideOutHorizontally(defaultSpatialSpec) { it / 6 } + fadeOut(fastEffectsSpec))
                    } else {
                        (slideInHorizontally(defaultSpatialSpec) { -it / 6 } + fadeIn(fastEffectsSpec)) togetherWith
                            (slideOutHorizontally(defaultSpatialSpec) { it / 6 } + fadeOut(fastEffectsSpec))
                    }
                },
                entryProvider = entryProvider {
                    entry<TabsHostKey> {
                        // Empty root so KeepAliveTabHost stays mounted, interactive, and warm underneath.
                    }
                    entry<LitHubRoute.Repo> { route ->
                        DetailScreenContainer {
                            RepoScreen(
                                owner = route.owner,
                                name = route.name,
                                onBack = popBack,
                                onOpenPr = { repoFullName, number ->
                                    pushDetail(LitHubRoute.PrDetail(repoFullName, number))
                                },
                                onOpenCode = { _, _ ->
                                    while (detailBackStack.size > 1) {
                                        detailBackStack.removeAt(detailBackStack.lastIndex)
                                    }
                                    selectTab(LitHubRoute.Explore)
                                },
                                onUserClick = { username ->
                                    if (username.isNotBlank()) {
                                        pushDetail(UserProfileRoute(username))
                                    }
                                },
                                onIssueClick = { owner, repo, number ->
                                    pushDetail(IssueDetailRoute(owner, repo, number))
                                },
                                onOpenUrl = { url -> openUrl(context, url) },
                            )
                        }
                    }
                    entry<LitHubRoute.PrDetail> { route ->
                        DetailScreenContainer {
                            PrDetailScreen(
                                repoFullName = route.repoFullName,
                                prNumber = route.number,
                                onBack = popBack,
                                onOpenDiff = { repoFullName, number ->
                                    pushDetail(LitHubRoute.DiffReview(repoFullName, number))
                                },
                                onUserClick = { username ->
                                    if (username.isNotBlank()) {
                                        pushDetail(UserProfileRoute(username))
                                    }
                                },
                                onOpenUrl = { url -> openUrl(context, url) },
                            )
                        }
                    }
                    entry<LitHubRoute.DiffReview> { route ->
                        DetailScreenContainer {
                            DiffReviewScreen(
                                repoFullName = route.repoFullName,
                                prNumber = route.number,
                                onBack = popBack,
                                onUserClick = { username ->
                                    if (username.isNotBlank()) {
                                        pushDetail(UserProfileRoute(username))
                                    }
                                },
                                onOpenUrl = { url -> openUrl(context, url) },
                            )
                        }
                    }
                    entry<IssueDetailRoute> { route ->
                        DetailScreenContainer {
                            IssueDetailScreen(
                                owner = route.owner,
                                repo = route.repo,
                                issueNumber = route.number,
                                onBack = popBack,
                                onUserClick = { username ->
                                    if (username.isNotBlank()) {
                                        pushDetail(UserProfileRoute(username))
                                    }
                                },
                                onRepoClick = { owner, name ->
                                    pushDetail(LitHubRoute.Repo(owner, name))
                                },
                                onOpenUrl = { url -> openUrl(context, url) },
                            )
                        }
                    }
                    entry<UserProfileRoute> { route ->
                        DetailScreenContainer {
                            UserProfileScreen(
                                username = route.username,
                                initialTab = UserProfileTab.entries.getOrElse(route.initialTab) {
                                    UserProfileTab.OVERVIEW
                                },
                                initialSocialSegment = UserSocialSegment.entries.getOrElse(route.initialSocialSegment) {
                                    UserSocialSegment.FOLLOWERS
                                },
                                onBack = popBack,
                                onRepoClick = { owner, name ->
                                    pushDetail(LitHubRoute.Repo(owner, name))
                                },
                                onUserClick = { username ->
                                    if (username.isNotBlank() && !username.equals(route.username, ignoreCase = true)) {
                                        pushDetail(UserProfileRoute(username))
                                    }
                                },
                                onOpenUrl = { url -> openUrl(context, url) },
                            )
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun KeepAliveTabHost(
    activeTab: LitHubRoute,
    visitedTabs: List<LitHubRoute>,
    modifier: Modifier = Modifier,
    content: @Composable (LitHubRoute) -> Unit,
) {
    val activeIndex = visitedTabs.indexOf(activeTab)
    Layout(
        content = {
            visitedTabs.forEach { tab ->
                key(tab) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        content(tab)
                    }
                }
            }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val activePlaceable = if (activeIndex in measurables.indices) {
            measurables[activeIndex].measure(constraints)
        } else {
            null
        }
        val width = activePlaceable?.width ?: constraints.minWidth
        val height = activePlaceable?.height ?: constraints.minHeight
        layout(width, height) {
            activePlaceable?.placeRelative(0, 0)
        }
    }
}

@Composable
private fun DetailScreenContainer(
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        content()
    }
}
