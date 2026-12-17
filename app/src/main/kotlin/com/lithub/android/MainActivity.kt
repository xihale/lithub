package com.lithub.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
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
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.feature.inbox.InboxScreen
import com.lithub.android.feature.pr.DiffReviewScreen
import com.lithub.android.feature.pr.PrDetailScreen
import com.lithub.android.feature.repo.RepoScreen
import com.lithub.android.feature.search.SearchScreen
import com.lithub.android.feature.today.TodayScreen
import com.lithub.android.navigation.LitHubRoute
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var repository: LitHubRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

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
                LitHubAppShell()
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
    TopLevelTab(LitHubRoute.Today, "Today", Icons.Outlined.WbSunny),
    TopLevelTab(LitHubRoute.Inbox, "Inbox", Icons.Outlined.Inbox),
    TopLevelTab(LitHubRoute.Explore, "Explore", Icons.Outlined.Explore),
    TopLevelTab(LitHubRoute.Profile, "Profile", Icons.Outlined.Person),
)

@Composable
private fun LitHubAppShell() {
    val backStack = remember { mutableStateListOf<LitHubRoute>(LitHubRoute.Today) }
    val currentRoute = backStack.lastOrNull() ?: LitHubRoute.Today
    val showBottomBar = currentRoute in listOf(
        LitHubRoute.Today,
        LitHubRoute.Inbox,
        LitHubRoute.Explore,
        LitHubRoute.Profile,
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                Column {
                    LitHubHairlineDivider()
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
        NavDisplay(
            backStack = backStack,
            onBack = {
                if (backStack.size > 1) {
                    backStack.removeAt(backStack.lastIndex)
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            entryProvider = entryProvider {
                entry<LitHubRoute.Today> {
                    TodayScreen(
                        onOpenRepo = { owner, name ->
                            backStack.add(LitHubRoute.Repo(owner, name))
                        },
                        onOpenPr = { repoFullName, number ->
                            backStack.add(LitHubRoute.PrDetail(repoFullName, number))
                        },
                    )
                }
                entry<LitHubRoute.Inbox> {
                    InboxScreen(
                        onOpenPr = { repoFullName, number ->
                            backStack.add(LitHubRoute.PrDetail(repoFullName, number))
                        },
                    )
                }
                entry<LitHubRoute.Explore> {
                    SearchScreen(
                        onOpenRepo = { owner, name ->
                            backStack.add(LitHubRoute.Repo(owner, name))
                        },
                    )
                }
                entry<LitHubRoute.Profile> {
                    ProfilePlaceholderScreen()
                }
                entry<LitHubRoute.Repo> { route ->
                    RepoScreen(
                        owner = route.owner,
                        name = route.name,
                        onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) },
                        onOpenPr = { repoFullName, number ->
                            backStack.add(LitHubRoute.PrDetail(repoFullName, number))
                        },
                    )
                }
                entry<LitHubRoute.PrDetail> { route ->
                    PrDetailScreen(
                        repoFullName = route.repoFullName,
                        prNumber = route.number,
                        onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) },
                        onOpenDiff = { repoFullName, number ->
                            backStack.add(LitHubRoute.DiffReview(repoFullName, number))
                        },
                    )
                }
                entry<LitHubRoute.DiffReview> { route ->
                    DiffReviewScreen(
                        repoFullName = route.repoFullName,
                        prNumber = route.number,
                        onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) },
                    )
                }
            },
        )
    }
}

@Composable
private fun ProfilePlaceholderScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Profile",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        LitHubGroupedCard(contentPadding = PaddingValues(16.dp)) {
            Text(
                text = "GitHub account, theme & offline sync preferences",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
