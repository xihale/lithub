package com.lithub.android

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.OfflinePendingAction
import com.lithub.android.core.model.ZenModeConfig
import com.lithub.android.navigation.TabsHostKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1200dp-h800dp-xhdpi", application = Application::class)
class ShellChromeRecompositionTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun unreadCountUpdates_triggerZeroRootShellAdaptiveBodyAndNonInboxTabRecompositions_inCompactLayout() {
        val rawUnreadFlow = MutableStateFlow(0)
        var hideSocialMetrics by mutableStateOf(false)
        var upstreamSubscriptions = 0
        var rootShellRecompositions = 0
        var adaptiveBodyRecompositions = 0
        var tabsPaneRecompositions = 0
        var detailPaneRecompositions = 0
        val tabItemRecompositions = mutableMapOf<TopLevelTab, Int>()

        composeRule.setContent {
            LitHubTheme(
                reducedMotion = true,
                zenMode = ZenModeConfig(enabled = hideSocialMetrics, hideSocialMetrics = hideSocialMetrics),
            ) {
                val scope = rememberCoroutineScope()
                val unreadFlow =
                    remember(scope) {
                        rawUnreadFlow
                            .onStart { upstreamSubscriptions++ }
                            .toShellUnreadCountStateFlow(scope)
                    }
                val offlineCountsFlow =
                    remember(scope) {
                        MutableStateFlow(emptyList<OfflinePendingAction>())
                            .toShellOfflineCountsStateFlow(scope)
                    }
                val snackbarHostState = remember { SnackbarHostState() }
                val navLabelStyle = MaterialTheme.typography.labelSmall
                val zenMode = LitHubTheme.zenMode

                SideEffect { rootShellRecompositions++ }

                Scaffold(
                    modifier = Modifier.size(width = 400.dp, height = 800.dp),
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {
                        ShellSnackbarHost(
                            hostState = snackbarHostState,
                            isPostFirstFrame = true,
                            showBottomBar = true,
                            offlineCountsFlow = offlineCountsFlow,
                            selectedTab = TopLevelTab.TODAY,
                            isShowingDetail = false,
                            isExpandedWidth = false,
                            topDetailRoute = TabsHostKey,
                            activeSettingsCategory = null,
                            isDetailFullWidth = false,
                        )
                    },
                    bottomBar = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            ShellOfflineSyncBannerHost(
                                offlineCountsFlow = offlineCountsFlow,
                                showBottomBar = true,
                                selectedTab = TopLevelTab.TODAY,
                                isShowingDetail = false,
                                isExpandedWidth = false,
                                topDetailRoute = TabsHostKey,
                                activeSettingsCategory = null,
                                isDetailFullWidth = false,
                                onOpenSyncSettings = {},
                            )
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(56.dp)
                                        .selectableGroup(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TopLevelTab.entries.forEach { tab ->
                                    TrackedCompactTabItem(
                                        tab = tab,
                                        selected = tab == TopLevelTab.TODAY,
                                        unreadNotificationCountFlow = unreadFlow,
                                        hideSocialMetrics = zenMode.isHideSocialMetricsActive,
                                        navLabelStyle = navLabelStyle,
                                        onComposed = {
                                            tabItemRecompositions[tab] = (tabItemRecompositions[tab] ?: 0) + 1
                                        },
                                    )
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    SideEffect { adaptiveBodyRecompositions++ }
                    AdaptiveShellBody(
                        shellWidthClass = ShellWidthClass.COMPACT,
                        isShowingDetail = false,
                        isNavReady = true,
                        selectedTab = TopLevelTab.TODAY,
                        unreadNotificationCountFlow = unreadFlow,
                        hideSocialMetrics = zenMode.isHideSocialMetricsActive,
                        navLabelStyle = navLabelStyle,
                        topSafeInsets = WindowInsets(0, 0, 0, 0),
                        bottomBarPadding = innerPadding.calculateBottomPadding(),
                        onRailTabClick = {},
                        tabsPaneContent = { modifier ->
                            SideEffect { tabsPaneRecompositions++ }
                            Box(modifier = modifier.testTag("tabs_pane")) {
                                Text("Tabs content")
                            }
                        },
                        detailNavDisplay = { modifier ->
                            SideEffect { detailPaneRecompositions++ }
                            Box(modifier = modifier.testTag("detail_pane"))
                        },
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val initialRoot = rootShellRecompositions
        val initialBody = adaptiveBodyRecompositions
        val initialTabs = tabsPaneRecompositions
        val initialDetail = detailPaneRecompositions
        val initialTodayTab = tabItemRecompositions[TopLevelTab.TODAY] ?: 0
        val initialExploreTab = tabItemRecompositions[TopLevelTab.EXPLORE] ?: 0
        val initialProfileTab = tabItemRecompositions[TopLevelTab.PROFILE] ?: 0

        for (count in 1..10) {
            composeRule.runOnIdle { rawUnreadFlow.value = count }
            composeRule.waitForIdle()
        }

        assertEquals(1, upstreamSubscriptions)
        assertEquals(0, rootShellRecompositions - initialRoot)
        assertEquals(0, adaptiveBodyRecompositions - initialBody)
        assertEquals(0, tabsPaneRecompositions - initialTabs)
        assertEquals(0, detailPaneRecompositions - initialDetail)
        assertEquals(0, (tabItemRecompositions[TopLevelTab.TODAY] ?: 0) - initialTodayTab)
        assertEquals(0, (tabItemRecompositions[TopLevelTab.EXPLORE] ?: 0) - initialExploreTab)
        assertEquals(0, (tabItemRecompositions[TopLevelTab.PROFILE] ?: 0) - initialProfileTab)

        composeRule.onNodeWithText("10").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Inbox, 10").assertIsDisplayed()

        // Verify 99+ cap and Zen mode quiet indicator accessibility label.
        composeRule.runOnIdle { rawUnreadFlow.value = 120 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("99+").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Inbox, 120").assertIsDisplayed()

        composeRule.runOnIdle { hideSocialMetrics = true }
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithText("99+").fetchSemanticsNodes().size)
        assertTrue(
            composeRule
                .onAllNodesWithContentDescription("Inbox", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty(),
        )
    }

    @Test
    fun unreadCountUpdates_triggerZeroAdaptiveShellBodyAndPaneRecompositions_inExpandedRailLayout() {
        val rawUnreadFlow = MutableStateFlow(0)
        var rootShellRecompositions = 0
        var tabsPaneRecompositions = 0
        var detailPaneRecompositions = 0

        composeRule.setContent {
            LitHubTheme(reducedMotion = true) {
                val scope = rememberCoroutineScope()
                val unreadFlow =
                    remember(scope) {
                        rawUnreadFlow.toShellUnreadCountStateFlow(scope)
                    }
                SideEffect { rootShellRecompositions++ }
                Box(modifier = Modifier.size(width = 1200.dp, height = 800.dp)) {
                    AdaptiveShellBody(
                        shellWidthClass = ShellWidthClass.EXPANDED,
                        isShowingDetail = false,
                        isNavReady = true,
                        selectedTab = TopLevelTab.TODAY,
                        unreadNotificationCountFlow = unreadFlow,
                        hideSocialMetrics = false,
                        navLabelStyle = MaterialTheme.typography.labelSmall,
                        topSafeInsets = WindowInsets(0, 0, 0, 0),
                        bottomBarPadding = 0.dp,
                        onRailTabClick = {},
                        tabsPaneContent = { modifier ->
                            SideEffect { tabsPaneRecompositions++ }
                            Box(modifier = modifier.fillMaxSize()) {
                                Text("Expanded tabs")
                            }
                        },
                        detailNavDisplay = { modifier ->
                            SideEffect { detailPaneRecompositions++ }
                            Box(modifier = modifier.fillMaxSize())
                        },
                        startCutoutInsets = WindowInsets(0, 0, 0, 0),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val initialRoot = rootShellRecompositions
        val initialTabs = tabsPaneRecompositions
        val initialDetail = detailPaneRecompositions

        for (count in 1..10) {
            composeRule.runOnIdle { rawUnreadFlow.value = count }
            composeRule.waitForIdle()
        }

        assertEquals(0, rootShellRecompositions - initialRoot)
        assertEquals(0, tabsPaneRecompositions - initialTabs)
        assertEquals(0, detailPaneRecompositions - initialDetail)
        composeRule.onNodeWithText("10", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Inbox, 10", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun offlineQueueTransitions_triggerZeroRootShellAndPaneRecompositions_andShareSingleUpstream() {
        val rawPendingActionsFlow =
            MutableStateFlow(
                listOf(pendingAction(id = 1L, status = OfflinePendingAction.STATUS_PENDING)),
            )
        var upstreamSubscriptions = 0
        var rootShellRecompositions = 0
        var adaptiveBodyRecompositions = 0
        var tabsPaneRecompositions = 0
        var detailPaneRecompositions = 0

        composeRule.setContent {
            LitHubTheme(reducedMotion = true) {
                val scope = rememberCoroutineScope()
                val offlineCountsFlow =
                    remember(scope) {
                        rawPendingActionsFlow
                            .onStart { upstreamSubscriptions++ }
                            .toShellOfflineCountsStateFlow(scope)
                    }
                val unreadFlow = remember { MutableStateFlow(0) }
                val snackbarHostState = remember { SnackbarHostState() }

                SideEffect { rootShellRecompositions++ }

                Scaffold(
                    modifier = Modifier.size(width = 400.dp, height = 800.dp),
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {
                        ShellSnackbarHost(
                            hostState = snackbarHostState,
                            isPostFirstFrame = true,
                            showBottomBar = true,
                            offlineCountsFlow = offlineCountsFlow,
                            selectedTab = TopLevelTab.TODAY,
                            isShowingDetail = false,
                            isExpandedWidth = false,
                            topDetailRoute = TabsHostKey,
                            activeSettingsCategory = null,
                            isDetailFullWidth = false,
                        )
                    },
                    bottomBar = {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            ShellOfflineSyncBannerHost(
                                offlineCountsFlow = offlineCountsFlow,
                                showBottomBar = true,
                                selectedTab = TopLevelTab.TODAY,
                                isShowingDetail = false,
                                isExpandedWidth = false,
                                topDetailRoute = TabsHostKey,
                                activeSettingsCategory = null,
                                isDetailFullWidth = false,
                                onOpenSyncSettings = {},
                            )
                            ShellCompactBottomBar(
                                selectedTab = TopLevelTab.TODAY,
                                unreadNotificationCountFlow = unreadFlow,
                                hideSocialMetrics = false,
                                reducedMotion = true,
                                navLabelStyle = MaterialTheme.typography.labelSmall,
                                onTabClick = {},
                            )
                        }
                    },
                ) { innerPadding ->
                    SideEffect { adaptiveBodyRecompositions++ }
                    AdaptiveShellBody(
                        shellWidthClass = ShellWidthClass.COMPACT,
                        isShowingDetail = false,
                        isNavReady = true,
                        selectedTab = TopLevelTab.TODAY,
                        unreadNotificationCountFlow = unreadFlow,
                        hideSocialMetrics = false,
                        navLabelStyle = MaterialTheme.typography.labelSmall,
                        topSafeInsets = WindowInsets(0, 0, 0, 0),
                        bottomBarPadding = innerPadding.calculateBottomPadding(),
                        onRailTabClick = {},
                        tabsPaneContent = { modifier ->
                            SideEffect { tabsPaneRecompositions++ }
                            Box(modifier = modifier.fillMaxSize()) {
                                Text("Tabs content")
                            }
                        },
                        detailNavDisplay = { modifier ->
                            SideEffect { detailPaneRecompositions++ }
                            Box(modifier = modifier.fillMaxSize())
                        },
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val initialRoot = rootShellRecompositions
        val initialBody = adaptiveBodyRecompositions
        val initialTabs = tabsPaneRecompositions
        val initialDetail = detailPaneRecompositions

        // Drive 10 offline queue transitions with varying pending and failed counts.
        for (step in 2..11) {
            composeRule.runOnIdle {
                val pendingItems =
                    (1..step).map { idx ->
                        pendingAction(id = idx.toLong(), status = OfflinePendingAction.STATUS_PENDING)
                    }
                val failedItems =
                    if (step % 2 == 0) {
                        listOf(pendingAction(id = 100L + step, status = OfflinePendingAction.STATUS_FAILED))
                    } else {
                        emptyList()
                    }
                rawPendingActionsFlow.value = pendingItems + failedItems
            }
            composeRule.waitForIdle()
        }

        assertEquals(1, upstreamSubscriptions)
        assertEquals(0, rootShellRecompositions - initialRoot)
        assertEquals(0, adaptiveBodyRecompositions - initialBody)
        assertEquals(0, tabsPaneRecompositions - initialTabs)
        assertEquals(0, detailPaneRecompositions - initialDetail)
        composeRule.onNodeWithText("11", substring = true).assertIsDisplayed()
    }

    @Test
    fun offlineActionUpdatesWithoutCountChanges_triggerZeroBannerAndSnackbarHostRecompositions() {
        val rawPendingActionsFlow =
            MutableStateFlow(
                listOf(
                    pendingAction(id = 1L, status = OfflinePendingAction.STATUS_PENDING, retryCount = 0),
                    pendingAction(id = 2L, status = OfflinePendingAction.STATUS_FAILED, retryCount = 1),
                ),
            )
        var collectedCountsEmissions = 0
        var bannerObserverRecompositions = 0
        var snackbarObserverRecompositions = 0

        composeRule.setContent {
            LitHubTheme(reducedMotion = true) {
                val scope = rememberCoroutineScope()
                val offlineCountsFlow =
                    remember(scope) {
                        rawPendingActionsFlow.toShellOfflineCountsStateFlow(scope)
                    }
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(offlineCountsFlow) {
                    offlineCountsFlow.collect {
                        collectedCountsEmissions++
                    }
                }

                Column(modifier = Modifier.size(width = 400.dp, height = 300.dp)) {
                    OfflineCountsRecompositionProbe(
                        offlineCountsFlow = offlineCountsFlow,
                        onRecompose = { bannerObserverRecompositions++ },
                    ) {
                        ShellOfflineSyncBannerHost(
                            offlineCountsFlow = offlineCountsFlow,
                            showBottomBar = false,
                            selectedTab = TopLevelTab.TODAY,
                            isShowingDetail = false,
                            isExpandedWidth = false,
                            topDetailRoute = TabsHostKey,
                            activeSettingsCategory = null,
                            isDetailFullWidth = false,
                            onOpenSyncSettings = {},
                        )
                    }
                    OfflineCountsRecompositionProbe(
                        offlineCountsFlow = offlineCountsFlow,
                        onRecompose = { snackbarObserverRecompositions++ },
                    ) {
                        ShellSnackbarHost(
                            hostState = snackbarHostState,
                            isPostFirstFrame = true,
                            showBottomBar = false,
                            offlineCountsFlow = offlineCountsFlow,
                            selectedTab = TopLevelTab.TODAY,
                            isShowingDetail = false,
                            isExpandedWidth = false,
                            topDetailRoute = TabsHostKey,
                            activeSettingsCategory = null,
                            isDetailFullWidth = false,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val initialEmissions = collectedCountsEmissions
        val initialBannerRecompositions = bannerObserverRecompositions
        val initialSnackbarRecompositions = snackbarObserverRecompositions

        // Emit updates that mutate metadata/payload/order without changing pending (1) or failed (1) counts.
        repeat(5) { attempt ->
            composeRule.runOnIdle {
                rawPendingActionsFlow.value =
                    listOf(
                        pendingAction(
                            id = 2L,
                            status = OfflinePendingAction.STATUS_FAILED,
                            retryCount = attempt + 2,
                        ),
                        pendingAction(
                            id = 1L,
                            status = OfflinePendingAction.STATUS_PENDING,
                            retryCount = attempt + 1,
                        ),
                    )
            }
            composeRule.waitForIdle()
        }

        assertEquals(0, collectedCountsEmissions - initialEmissions)
        assertEquals(0, bannerObserverRecompositions - initialBannerRecompositions)
        assertEquals(0, snackbarObserverRecompositions - initialSnackbarRecompositions)
    }

    @Test
    fun offlineBannerVisibilityAndSnackbarHost_updateWhenQueueTransitionsBetweenEmptyAndPending() {
        val rawPendingActionsFlow = MutableStateFlow<List<OfflinePendingAction>>(emptyList())
        var rootShellRecompositions = 0

        composeRule.setContent {
            LitHubTheme(reducedMotion = true) {
                val scope = rememberCoroutineScope()
                val offlineCountsFlow =
                    remember(scope) {
                        rawPendingActionsFlow.toShellOfflineCountsStateFlow(scope)
                    }
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(snackbarHostState) {
                    snackbarHostState.showSnackbar("Saved offline")
                }

                SideEffect { rootShellRecompositions++ }

                Scaffold(
                    modifier = Modifier.size(width = 400.dp, height = 800.dp),
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {
                        ShellSnackbarHost(
                            hostState = snackbarHostState,
                            isPostFirstFrame = true,
                            showBottomBar = false,
                            offlineCountsFlow = offlineCountsFlow,
                            selectedTab = TopLevelTab.TODAY,
                            isShowingDetail = false,
                            isExpandedWidth = false,
                            topDetailRoute = TabsHostKey,
                            activeSettingsCategory = null,
                            isDetailFullWidth = false,
                        )
                    },
                    bottomBar = {
                        ShellOfflineSyncBannerHost(
                            offlineCountsFlow = offlineCountsFlow,
                            showBottomBar = false,
                            selectedTab = TopLevelTab.TODAY,
                            isShowingDetail = false,
                            isExpandedWidth = false,
                            topDetailRoute = TabsHostKey,
                            activeSettingsCategory = null,
                            isDetailFullWidth = false,
                            onOpenSyncSettings = {},
                        )
                    },
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding))
                }
            }
        }
        composeRule.waitForIdle()

        val initialRoot = rootShellRecompositions
        composeRule.onNodeWithText("Saved offline").assertIsDisplayed()
        assertEquals(
            0,
            composeRule
                .onAllNodesWithText("pending", substring = true, ignoreCase = true)
                .fetchSemanticsNodes()
                .size,
        )

        composeRule.runOnIdle {
            rawPendingActionsFlow.value =
                listOf(pendingAction(id = 1L, status = OfflinePendingAction.STATUS_PENDING))
        }
        composeRule.waitForIdle()

        assertEquals(0, rootShellRecompositions - initialRoot)
        composeRule.onNodeWithText("Saved offline").assertIsDisplayed()
        composeRule.onNodeWithText("1", substring = true).assertIsDisplayed()

        composeRule.runOnIdle {
            rawPendingActionsFlow.value = emptyList()
        }
        composeRule.waitForIdle()

        assertEquals(0, rootShellRecompositions - initialRoot)
        composeRule.onNodeWithText("Saved offline").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("1", substring = true).fetchSemanticsNodes().size)
    }

    @Composable
    private fun androidx.compose.foundation.layout.RowScope.TrackedCompactTabItem(
        tab: TopLevelTab,
        selected: Boolean,
        unreadNotificationCountFlow: kotlinx.coroutines.flow.StateFlow<Int>,
        hideSocialMetrics: Boolean,
        navLabelStyle: androidx.compose.ui.text.TextStyle,
        onComposed: () -> Unit,
    ) {
        SideEffect { onComposed() }
        CompactBottomBarTabItem(
            tab = tab,
            selected = selected,
            unreadNotificationCountFlow = unreadNotificationCountFlow,
            hideSocialMetrics = hideSocialMetrics,
            reducedMotion = true,
            navLabelStyle = navLabelStyle,
            onClick = {},
        )
    }

    @Composable
    private fun OfflineCountsRecompositionProbe(
        offlineCountsFlow: kotlinx.coroutines.flow.StateFlow<ShellOfflineCounts>,
        onRecompose: () -> Unit,
        content: @Composable () -> Unit,
    ) {
        val counts by offlineCountsFlow.collectAsStateWithLifecycle()
        SideEffect {
            if (counts.pendingCount >= 0) {
                onRecompose()
            }
        }
        content()
    }

    private fun pendingAction(
        id: Long,
        status: String,
        retryCount: Int = 0,
    ): OfflinePendingAction =
        OfflinePendingAction(
            id = id,
            accountLogin = "octocat",
            actionType = OfflinePendingAction.ACTION_MARK_NOTIFICATION_READ,
            targetKey = "thread-$id",
            payloadJson = """{"retry":$retryCount}""",
            status = status,
            retryCount = retryCount,
            createdAtMs = 1_700_000_000_000L + id,
        )
}
