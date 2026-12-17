package com.lithub.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.NavDisplay
import com.lithub.android.auth.SignInScreen
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.feature.inbox.InboxScreen
import com.lithub.android.feature.pr.DiffReviewScreen
import com.lithub.android.feature.pr.PrDetailScreen
import com.lithub.android.feature.repo.RepoScreen
import com.lithub.android.feature.search.SearchScreen
import com.lithub.android.feature.today.TodayScreen
import com.lithub.android.navigation.LitHubRoute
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
                .collectAsStateWithLifecycle(initialValue = ThemeMode.LIGHT)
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

            LitHubTheme(darkTheme = isDark) {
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

private val topLevelContentKeys = setOf(
    LitHubRoute.Today.toString(),
    LitHubRoute.Inbox.toString(),
    LitHubRoute.Explore.toString(),
    LitHubRoute.Profile.toString(),
)

private fun Scene<LitHubRoute>.isTopLevel(): Boolean {
    val sceneKey = key
    return sceneKey in topLevelContentKeys ||
        sceneKey is LitHubRoute.Today ||
        sceneKey is LitHubRoute.Inbox ||
        sceneKey is LitHubRoute.Explore ||
        sceneKey is LitHubRoute.Profile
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LitHubAppShell() {
    val backStack = remember { mutableStateListOf<LitHubRoute>(LitHubRoute.Today) }
    val currentRoute = backStack.lastOrNull() ?: LitHubRoute.Today
    val showBottomBar = currentRoute is LitHubRoute.Today ||
        currentRoute is LitHubRoute.Inbox ||
        currentRoute is LitHubRoute.Explore ||
        currentRoute is LitHubRoute.Profile

    val motionScheme = MaterialTheme.motionScheme
    val defaultSpatialSpec = motionScheme.defaultSpatialSpec<IntOffset>()
    val fastEffectsSpec = motionScheme.fastEffectsSpec<Float>()

    val navItemColors = ShortNavigationBarItemDefaults.colors(
        selectedIndicatorColor = MaterialTheme.colorScheme.primaryContainer,
        selectedIconColor = MaterialTheme.colorScheme.primary,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    val popBack: () -> Unit = {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        }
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
                Column {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = LitHubTheme.extendedColors.hairline,
                    )
                    ShortNavigationBar(
                        containerColor = LitHubTheme.extendedColors.cardSurface,
                    ) {
                        topLevelTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            ShortNavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (!selected) {
                                        backStack.clear()
                                        backStack.add(tab.route)
                                    }
                                },
                                colors = navItemColors,
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        val bottomBarPadding = innerPadding.calculateBottomPadding()

        NavDisplay(
            backStack = backStack,
            onBack = popBack,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                if (initialState.isTopLevel() && targetState.isTopLevel()) {
                    fadeIn(fastEffectsSpec) togetherWith fadeOut(fastEffectsSpec)
                } else {
                    (slideInHorizontally(defaultSpatialSpec) { it / 6 } + fadeIn(fastEffectsSpec)) togetherWith
                        (slideOutHorizontally(defaultSpatialSpec) { -it / 6 } + fadeOut(fastEffectsSpec))
                }
            },
            popTransitionSpec = {
                if (initialState.isTopLevel() && targetState.isTopLevel()) {
                    fadeIn(fastEffectsSpec) togetherWith fadeOut(fastEffectsSpec)
                } else {
                    (slideInHorizontally(defaultSpatialSpec) { -it / 6 } + fadeIn(fastEffectsSpec)) togetherWith
                        (slideOutHorizontally(defaultSpatialSpec) { it / 6 } + fadeOut(fastEffectsSpec))
                }
            },
            predictivePopTransitionSpec = { _ ->
                if (initialState.isTopLevel() && targetState.isTopLevel()) {
                    fadeIn(fastEffectsSpec) togetherWith fadeOut(fastEffectsSpec)
                } else {
                    (slideInHorizontally(defaultSpatialSpec) { -it / 6 } + fadeIn(fastEffectsSpec)) togetherWith
                        (slideOutHorizontally(defaultSpatialSpec) { it / 6 } + fadeOut(fastEffectsSpec))
                }
            },
            entryProvider = entryProvider {
                entry<LitHubRoute.Today> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(bottom = bottomBarPadding),
                    ) {
                        TodayScreen(
                            onOpenRepo = { owner, name ->
                                backStack.add(LitHubRoute.Repo(owner, name))
                            },
                            onOpenPr = { repoFullName, number ->
                                backStack.add(LitHubRoute.PrDetail(repoFullName, number))
                            },
                            onOpenSearch = {
                                if (backStack.lastOrNull() != LitHubRoute.Explore) {
                                    backStack.add(LitHubRoute.Explore)
                                }
                            },
                        )
                    }
                }
                entry<LitHubRoute.Inbox> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(bottom = bottomBarPadding),
                    ) {
                        InboxScreen(
                            onOpenPr = { repoFullName, number ->
                                backStack.add(LitHubRoute.PrDetail(repoFullName, number))
                            },
                            onOpenRepo = { owner, name ->
                                backStack.add(LitHubRoute.Repo(owner, name))
                            },
                        )
                    }
                }
                entry<LitHubRoute.Explore> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(bottom = bottomBarPadding),
                    ) {
                        SearchScreen(
                            onOpenRepo = { owner, name ->
                                backStack.add(LitHubRoute.Repo(owner, name))
                            },
                            onOpenPr = { repoFullName, number ->
                                backStack.add(LitHubRoute.PrDetail(repoFullName, number))
                            },
                        )
                    }
                }
                entry<LitHubRoute.Profile> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(bottom = bottomBarPadding),
                    ) {
                        ProfileScreen()
                    }
                }
                entry<LitHubRoute.Repo> { route ->
                    RepoScreen(
                        owner = route.owner,
                        name = route.name,
                        onBack = popBack,
                        onOpenPr = { repoFullName, number ->
                            backStack.add(LitHubRoute.PrDetail(repoFullName, number))
                        },
                        onOpenCode = { _, _ ->
                            backStack.add(LitHubRoute.Explore)
                        },
                    )
                }
                entry<LitHubRoute.PrDetail> { route ->
                    PrDetailScreen(
                        repoFullName = route.repoFullName,
                        prNumber = route.number,
                        onBack = popBack,
                        onOpenDiff = { repoFullName, number ->
                            backStack.add(LitHubRoute.DiffReview(repoFullName, number))
                        },
                    )
                }
                entry<LitHubRoute.DiffReview> { route ->
                    DiffReviewScreen(
                        repoFullName = route.repoFullName,
                        prNumber = route.number,
                        onBack = popBack,
                    )
                }
            },
        )
    }
}
