package com.lithub.android

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.OfflinePendingAction
import com.lithub.android.core.model.ZenModeConfig
import com.lithub.android.navigation.TabsHostKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
        val counters = ShellRecompositionCounters()

        composeRule.setContent {
            CompactShellTestHarness(
                rawUnreadFlow = rawUnreadFlow,
                rawPendingActionsFlow = remember { MutableStateFlow(emptyList()) },
                hideSocialMetrics = hideSocialMetrics,
                trackIndividualTabs = true,
                counters = counters,
            )
        }
        composeRule.waitForIdle()
        val baseline = counters.snapshot()

        for (count in 1..10) {
            composeRule.runOnIdle { rawUnreadFlow.value = count }
            composeRule.waitForIdle()
        }

        assertEquals(1, counters.unreadSubscriptions)
        assertEquals(0, counters.rootShell - baseline.rootShell)
        assertEquals(0, counters.adaptiveBody - baseline.adaptiveBody)
        assertEquals(0, counters.tabsPane - baseline.tabsPane)
        assertEquals(0, counters.detailPane - baseline.detailPane)
        assertEquals(0, counters.tabCount(TopLevelTab.TODAY) - baseline.tabCount(TopLevelTab.TODAY))
        assertEquals(0, counters.tabCount(TopLevelTab.EXPLORE) - baseline.tabCount(TopLevelTab.EXPLORE))
        assertEquals(0, counters.tabCount(TopLevelTab.PROFILE) - baseline.tabCount(TopLevelTab.PROFILE))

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
                val unreadFlow = remember(scope) { rawUnreadFlow.toShellUnreadCountStateFlow(scope) }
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
                            Box(modifier = modifier.fillMaxSize()) { Text("Expanded tabs") }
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
            MutableStateFlow(listOf(pendingAction(id = 1L, status = OfflinePendingAction.STATUS_PENDING)))
        val counters = ShellRecompositionCounters()

        composeRule.setContent {
            CompactShellTestHarness(
                rawUnreadFlow = remember { MutableStateFlow(0) },
                rawPendingActionsFlow = rawPendingActionsFlow,
                hideSocialMetrics = false,
                trackIndividualTabs = false,
                counters = counters,
            )
        }
        composeRule.waitForIdle()
        val baseline = counters.snapshot()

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

        assertEquals(1, counters.offlineSubscriptions)
        assertEquals(0, counters.rootShell - baseline.rootShell)
        assertEquals(0, counters.adaptiveBody - baseline.adaptiveBody)
        assertEquals(0, counters.tabsPane - baseline.tabsPane)
        assertEquals(0, counters.detailPane - baseline.detailPane)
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
            OfflineDeduplicationTestHarness(
                rawPendingActionsFlow = rawPendingActionsFlow,
                onCountsEmitted = { collectedCountsEmissions++ },
                onBannerRecompose = { bannerObserverRecompositions++ },
                onSnackbarRecompose = { snackbarObserverRecompositions++ },
            )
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
                        pendingAction(id = 2L, status = OfflinePendingAction.STATUS_FAILED, retryCount = attempt + 2),
                        pendingAction(id = 1L, status = OfflinePendingAction.STATUS_PENDING, retryCount = attempt + 1),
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
        val counters = ShellRecompositionCounters()

        composeRule.setContent {
            CompactShellTestHarness(
                rawUnreadFlow = remember { MutableStateFlow(0) },
                rawPendingActionsFlow = rawPendingActionsFlow,
                hideSocialMetrics = false,
                trackIndividualTabs = false,
                showBottomBar = false,
                initialSnackbarMessage = "Saved offline",
                counters = counters,
            )
        }
        composeRule.waitForIdle()

        val initialRoot = counters.rootShell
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

        assertEquals(0, counters.rootShell - initialRoot)
        composeRule.onNodeWithText("Saved offline").assertIsDisplayed()
        composeRule.onNodeWithText("1", substring = true).assertIsDisplayed()

        composeRule.runOnIdle { rawPendingActionsFlow.value = emptyList() }
        composeRule.waitForIdle()

        assertEquals(0, counters.rootShell - initialRoot)
        composeRule.onNodeWithText("Saved offline").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("1", substring = true).fetchSemanticsNodes().size)
    }

    @Composable
    private fun CompactShellTestHarness(
        rawUnreadFlow: MutableStateFlow<Int>,
        rawPendingActionsFlow: MutableStateFlow<List<OfflinePendingAction>>,
        hideSocialMetrics: Boolean,
        trackIndividualTabs: Boolean,
        counters: ShellRecompositionCounters,
        showBottomBar: Boolean = true,
        initialSnackbarMessage: String? = null,
    ) {
        LitHubTheme(
            reducedMotion = true,
            zenMode = ZenModeConfig(enabled = hideSocialMetrics, hideSocialMetrics = hideSocialMetrics),
        ) {
            val scope = rememberCoroutineScope()
            val unreadFlow =
                remember(scope, rawUnreadFlow) {
                    rawUnreadFlow.onStart { counters.unreadSubscriptions++ }.toShellUnreadCountStateFlow(scope)
                }
            val offlineCountsFlow =
                remember(scope, rawPendingActionsFlow) {
                    rawPendingActionsFlow
                        .onStart { counters.offlineSubscriptions++ }
                        .toShellOfflineCountsStateFlow(scope)
                }
            val snackbarHostState = remember { SnackbarHostState() }
            val navLabelStyle = MaterialTheme.typography.labelSmall
            val zenMode = LitHubTheme.zenMode

            if (initialSnackbarMessage != null) {
                LaunchedEffect(snackbarHostState, initialSnackbarMessage) {
                    snackbarHostState.showSnackbar(initialSnackbarMessage)
                }
            }
            SideEffect { counters.rootShell++ }

            Scaffold(
                modifier = Modifier.size(width = 400.dp, height = 800.dp),
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    TestShellSnackbarHost(
                        hostState = snackbarHostState,
                        showBottomBar = showBottomBar,
                        offlineCountsFlow = offlineCountsFlow,
                    )
                },
                bottomBar = {
                    CompactShellBottomChrome(
                        offlineCountsFlow = offlineCountsFlow,
                        showBottomBar = showBottomBar,
                        trackIndividualTabs = trackIndividualTabs,
                        unreadFlow = unreadFlow,
                        hideSocialMetrics = zenMode.isHideSocialMetricsActive,
                        navLabelStyle = navLabelStyle,
                        counters = counters,
                    )
                },
            ) { innerPadding ->
                CompactShellBodyContent(
                    showBottomBar = showBottomBar,
                    unreadFlow = unreadFlow,
                    hideSocialMetrics = zenMode.isHideSocialMetricsActive,
                    navLabelStyle = navLabelStyle,
                    innerPadding = innerPadding,
                    counters = counters,
                )
            }
        }
    }

    @Composable
    private fun OfflineDeduplicationTestHarness(
        rawPendingActionsFlow: MutableStateFlow<List<OfflinePendingAction>>,
        onCountsEmitted: () -> Unit,
        onBannerRecompose: () -> Unit,
        onSnackbarRecompose: () -> Unit,
    ) {
        LitHubTheme(reducedMotion = true) {
            val scope = rememberCoroutineScope()
            val offlineCountsFlow = remember(scope) { rawPendingActionsFlow.toShellOfflineCountsStateFlow(scope) }
            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(offlineCountsFlow) {
                offlineCountsFlow.collect { onCountsEmitted() }
            }

            Column(modifier = Modifier.size(width = 400.dp, height = 300.dp)) {
                OfflineCountsRecompositionProbe(offlineCountsFlow, onBannerRecompose) {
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
                OfflineCountsRecompositionProbe(offlineCountsFlow, onSnackbarRecompose) {
                    TestShellSnackbarHost(
                        hostState = snackbarHostState,
                        showBottomBar = false,
                        offlineCountsFlow = offlineCountsFlow,
                    )
                }
            }
        }
    }

    @Composable
    private fun OfflineCountsRecompositionProbe(
        offlineCountsFlow: StateFlow<ShellOfflineCounts>,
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

private class ShellRecompositionCounters {
    var unreadSubscriptions = 0
    var offlineSubscriptions = 0
    var rootShell = 0
    var adaptiveBody = 0
    var tabsPane = 0
    var detailPane = 0
    private val tabCounts = mutableMapOf<TopLevelTab, Int>()

    fun recordTab(tab: TopLevelTab) {
        tabCounts[tab] = (tabCounts[tab] ?: 0) + 1
    }

    fun tabCount(tab: TopLevelTab): Int = tabCounts[tab] ?: 0

    fun snapshot(): ShellRecompositionSnapshot =
        ShellRecompositionSnapshot(
            rootShell = rootShell,
            adaptiveBody = adaptiveBody,
            tabsPane = tabsPane,
            detailPane = detailPane,
            tabCounts = tabCounts.toMap(),
        )
}

private data class ShellRecompositionSnapshot(
    val rootShell: Int,
    val adaptiveBody: Int,
    val tabsPane: Int,
    val detailPane: Int,
    val tabCounts: Map<TopLevelTab, Int>,
) {
    fun tabCount(tab: TopLevelTab): Int = tabCounts[tab] ?: 0
}

@Composable
private fun CompactShellBottomChrome(
    offlineCountsFlow: StateFlow<ShellOfflineCounts>,
    showBottomBar: Boolean,
    trackIndividualTabs: Boolean,
    unreadFlow: StateFlow<Int>,
    hideSocialMetrics: Boolean,
    navLabelStyle: TextStyle,
    counters: ShellRecompositionCounters,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        ShellOfflineSyncBannerHost(
            offlineCountsFlow = offlineCountsFlow,
            showBottomBar = showBottomBar,
            selectedTab = TopLevelTab.TODAY,
            isShowingDetail = false,
            isExpandedWidth = false,
            topDetailRoute = TabsHostKey,
            activeSettingsCategory = null,
            isDetailFullWidth = false,
            onOpenSyncSettings = {},
        )
        if (!showBottomBar) return
        if (trackIndividualTabs) {
            Row(
                modifier = Modifier.fillMaxWidth().height(56.dp).selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TopLevelTab.entries.forEach { tab ->
                    TrackedCompactTabItem(
                        tab = tab,
                        selected = tab == TopLevelTab.TODAY,
                        unreadNotificationCountFlow = unreadFlow,
                        hideSocialMetrics = hideSocialMetrics,
                        navLabelStyle = navLabelStyle,
                        onComposed = { counters.recordTab(tab) },
                    )
                }
            }
        } else {
            ShellCompactBottomBar(
                selectedTab = TopLevelTab.TODAY,
                unreadNotificationCountFlow = unreadFlow,
                hideSocialMetrics = hideSocialMetrics,
                reducedMotion = true,
                navLabelStyle = navLabelStyle,
                onTabClick = {},
            )
        }
    }
}

@Composable
private fun CompactShellBodyContent(
    showBottomBar: Boolean,
    unreadFlow: StateFlow<Int>,
    hideSocialMetrics: Boolean,
    navLabelStyle: TextStyle,
    innerPadding: PaddingValues,
    counters: ShellRecompositionCounters,
) {
    if (!showBottomBar) {
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding))
    } else {
        SideEffect { counters.adaptiveBody++ }
        AdaptiveShellBody(
            shellWidthClass = ShellWidthClass.COMPACT,
            isShowingDetail = false,
            isNavReady = true,
            selectedTab = TopLevelTab.TODAY,
            unreadNotificationCountFlow = unreadFlow,
            hideSocialMetrics = hideSocialMetrics,
            navLabelStyle = navLabelStyle,
            topSafeInsets = WindowInsets(0, 0, 0, 0),
            bottomBarPadding = innerPadding.calculateBottomPadding(),
            onRailTabClick = {},
            tabsPaneContent = { modifier ->
                SideEffect { counters.tabsPane++ }
                Box(modifier = modifier.testTag("tabs_pane")) { Text("Tabs content") }
            },
            detailNavDisplay = { modifier ->
                SideEffect { counters.detailPane++ }
                Box(modifier = modifier.testTag("detail_pane"))
            },
        )
    }
}

@Composable
private fun TestShellSnackbarHost(
    hostState: SnackbarHostState,
    showBottomBar: Boolean,
    offlineCountsFlow: StateFlow<ShellOfflineCounts>,
) {
    ShellSnackbarHost(
        hostState = hostState,
        isPostFirstFrame = true,
        showBottomBar = showBottomBar,
        offlineCountsFlow = offlineCountsFlow,
        selectedTab = TopLevelTab.TODAY,
        isShowingDetail = false,
        isExpandedWidth = false,
        topDetailRoute = TabsHostKey,
        activeSettingsCategory = null,
        isDetailFullWidth = false,
    )
}

@Composable
private fun RowScope.TrackedCompactTabItem(
    tab: TopLevelTab,
    selected: Boolean,
    unreadNotificationCountFlow: StateFlow<Int>,
    hideSocialMetrics: Boolean,
    navLabelStyle: TextStyle,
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
