package com.lithub.android

import android.app.Application
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.lithub.android.core.designsystem.component.LitHubBackHandler
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.navigation.LitHubRoute
import com.lithub.android.navigation.TabsHostKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs
import android.view.KeyEvent as AndroidKeyEvent

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1200dp-h800dp-xhdpi", application = Application::class)
class AdaptiveShellStateAndRoutingTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun crossing840dpBreakpoint_preservesKeepAliveTabsScrollAndDetailStateWithoutRemounting() {
        var isExpandedWidth by mutableStateOf(false)
        var selectedTab by mutableStateOf(TopLevelTab.TODAY)
        val detailBackStack =
            mutableStateListOf<Any>(
                TabsHostKey,
                LitHubRoute.DiffReview(repoFullName = "xihale/lithub", number = 42),
            )
        var todayMountCount = 0
        var inboxMountCount = 0
        var detailMountCount = 0
        var todayLocalCounter = -1
        var detailLocalCounter = -1
        var todayListState: androidx.compose.foundation.lazy.LazyListState? = null
        var scrollToIndexAction: (() -> Unit)? = null

        composeRule.setContent {
            LitHubTheme {
                val saveableStateHolder = rememberSaveableStateHolder()
                val currentSelectedTab by rememberUpdatedState(selectedTab)
                val currentIsExpandedWidth by rememberUpdatedState(isExpandedWidth)
                val currentIsShowingDetail by rememberUpdatedState(detailBackStack.size > 1)

                val tabsPaneContent =
                    remember {
                        movableContentOf<Modifier> { paneModifier ->
                            KeepAliveTopLevelTabs(
                                selectedTab = currentSelectedTab,
                                saveableStateHolder = saveableStateHolder,
                                isObscured = !currentIsExpandedWidth && currentIsShowingDetail,
                                modifier = paneModifier,
                            ) { tab ->
                                when (tab) {
                                    TopLevelTab.TODAY -> {
                                        val localCount = remember { mutableIntStateOf(7) }
                                        val listState = rememberLazyListState()
                                        todayLocalCounter = localCount.intValue
                                        todayListState = listState
                                        scrollToIndexAction = {
                                            listState.requestScrollToItem(15)
                                        }
                                        DisposableEffect(Unit) {
                                            todayMountCount++
                                            onDispose {}
                                        }
                                        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                                            items(40) { index ->
                                                Text("Today item $index", modifier = Modifier.size(48.dp))
                                            }
                                        }
                                    }
                                    TopLevelTab.INBOX -> {
                                        DisposableEffect(Unit) {
                                            inboxMountCount++
                                            onDispose {}
                                        }
                                        Text("Inbox tab")
                                    }
                                    else -> Text(tab.name)
                                }
                            }
                        }
                    }

                val detailNavDisplay =
                    remember {
                        movableContentOf<Modifier> { navModifier ->
                            NavDisplay(
                                backStack = detailBackStack,
                                onBack = {
                                    if (detailBackStack.size > 1) {
                                        detailBackStack.removeAt(detailBackStack.lastIndex)
                                    }
                                },
                                modifier = navModifier,
                                entryProvider =
                                    entryProvider {
                                        entry<TabsHostKey> {
                                            Box(modifier = Modifier.fillMaxSize())
                                        }
                                        entry<LitHubRoute.DiffReview> {
                                            val draftCounter = remember { mutableIntStateOf(99) }
                                            detailLocalCounter = draftCounter.intValue
                                            DisposableEffect(Unit) {
                                                detailMountCount++
                                                onDispose {}
                                            }
                                            Text("Diff review detail")
                                        }
                                    },
                            )
                        }
                    }

                AdaptiveShellBody(
                    shellWidthClass =
                        if (isExpandedWidth) ShellWidthClass.EXPANDED else ShellWidthClass.COMPACT,
                    isShowingDetail = detailBackStack.size > 1,
                    isNavReady = true,
                    selectedTab = selectedTab,
                    unreadNotificationCount = 0,
                    hideSocialMetrics = false,
                    navLabelStyle = MaterialTheme.typography.labelSmall,
                    topSafeInsets = WindowInsets(0, 0, 0, 0),
                    bottomBarPadding = 0.dp,
                    onRailTabClick = { selectedTab = it },
                    tabsPaneContent = tabsPaneContent,
                    detailNavDisplay = detailNavDisplay,
                    startCutoutInsets = WindowInsets(0, 0, 0, 0),
                )
            }
        }
        composeRule.waitForIdle()

        // Scroll Today tab and mount Inbox tab before crossing breakpoint
        composeRule.runOnIdle { scrollToIndexAction?.invoke() }
        composeRule.waitForIdle()
        selectedTab = TopLevelTab.INBOX
        composeRule.waitForIdle()
        selectedTab = TopLevelTab.TODAY
        composeRule.waitForIdle()

        assertEquals(1, todayMountCount)
        assertEquals(1, inboxMountCount)
        assertEquals(1, detailMountCount)
        assertEquals(7, todayLocalCounter)
        assertEquals(99, detailLocalCounter)
        assertEquals(15, todayListState?.firstVisibleItemIndex)

        // Cross 840.dp upward: compact -> expanded
        isExpandedWidth = true
        composeRule.waitForIdle()

        assertEquals(1, todayMountCount)
        assertEquals(1, inboxMountCount)
        assertEquals(1, detailMountCount)
        assertEquals(7, todayLocalCounter)
        assertEquals(99, detailLocalCounter)
        assertEquals(15, todayListState?.firstVisibleItemIndex)

        // Cross 840.dp downward: expanded -> compact
        isExpandedWidth = false
        composeRule.waitForIdle()

        assertEquals(1, todayMountCount)
        assertEquals(1, inboxMountCount)
        assertEquals(1, detailMountCount)
        assertEquals(7, todayLocalCounter)
        assertEquals(99, detailLocalCounter)
        assertEquals(15, todayListState?.firstVisibleItemIndex)
    }

    @Test
    fun ctrlMetaShortcutsAndRailTap_shareDraftGuardAndDetailClearingPolicy() {
        var selectedTab by mutableStateOf(TopLevelTab.TODAY)
        val detailBackStack =
            mutableStateListOf<Any>(
                TabsHostKey,
                LitHubRoute.PrDetail(repoFullName = "xihale/lithub", number = 7),
                LitHubRoute.DiffReview(repoFullName = "xihale/lithub", number = 7),
            )
        var hasUnsavedDraft by mutableStateOf(true)
        var discardPromptCount by mutableIntStateOf(0)
        var dispatcher: OnBackPressedDispatcher? = null
        var onSelectPrimaryTabRef: ((TopLevelTab) -> Boolean)? = null

        composeRule.setContent {
            LitHubTheme {
                dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
                val clearDetailStack = {
                    while (detailBackStack.size > 1) {
                        detailBackStack.removeAt(detailBackStack.lastIndex)
                    }
                }
                val onSelectPrimaryTab: (TopLevelTab) -> Boolean = { tab ->
                    selectPrimaryTabWithGuard(
                        tab = tab,
                        detailStackSize = { detailBackStack.size },
                        backDispatcher = dispatcher,
                        clearDetailStack = clearDetailStack,
                        selectTab = { selectedTab = it },
                    )
                }
                onSelectPrimaryTabRef = onSelectPrimaryTab

                val tabsPaneContent =
                    remember {
                        movableContentOf<Modifier> { modifier ->
                            Box(modifier = modifier.testTag("tabs_pane")) {
                                Text("Selected: ${selectedTab.name}")
                            }
                        }
                    }
                val detailNavDisplay =
                    remember {
                        movableContentOf<Modifier> { modifier ->
                            NavDisplay(
                                backStack = detailBackStack,
                                onBack = {
                                    if (detailBackStack.size > 1) {
                                        detailBackStack.removeAt(detailBackStack.lastIndex)
                                    }
                                },
                                modifier = modifier.testTag("detail_pane"),
                                entryProvider =
                                    entryProvider {
                                        entry<TabsHostKey> {
                                            Box(modifier = Modifier.fillMaxSize())
                                        }
                                        entry<LitHubRoute.PrDetail> {
                                            Text("PrDetail")
                                        }
                                        entry<LitHubRoute.DiffReview> {
                                            // Mirrors DiffReviewScreen's LitHubBackHandler unsaved-draft guard.
                                            LitHubBackHandler(enabled = hasUnsavedDraft) {
                                                discardPromptCount++
                                            }
                                            Text("DiffReview")
                                        }
                                    },
                            )
                        }
                    }

                AdaptiveShellBody(
                    shellWidthClass = ShellWidthClass.EXPANDED,
                    isShowingDetail = detailBackStack.size > 1,
                    isNavReady = true,
                    selectedTab = selectedTab,
                    unreadNotificationCount = 0,
                    hideSocialMetrics = false,
                    navLabelStyle = MaterialTheme.typography.labelSmall,
                    topSafeInsets = WindowInsets(0, 0, 0, 0),
                    bottomBarPadding = 0.dp,
                    onRailTabClick = { tab ->
                        if (onSelectPrimaryTab(tab)) Unit
                    },
                    tabsPaneContent = tabsPaneContent,
                    detailNavDisplay = detailNavDisplay,
                    startCutoutInsets = WindowInsets(0, 0, 0, 0),
                )
            }
        }
        composeRule.waitForIdle()

        val callbacks =
            ShellKeyShortcutCallbacks(
                onOpenSearch = {},
                onSelectTab = { tab ->
                    if (onSelectPrimaryTabRef?.invoke(tab) == true) Unit
                },
                onPopBack = {},
            )

        // 1. Ctrl+2 with unsaved draft triggers draft guard and keeps detail + tab intact.
        composeRule.runOnIdle {
            assertTrue(
                handleShellPreviewKeyEvent(
                    keyEvent =
                        KeyEvent(
                            AndroidKeyEvent(
                                0L,
                                0L,
                                AndroidKeyEvent.ACTION_DOWN,
                                AndroidKeyEvent.KEYCODE_2,
                                0,
                                AndroidKeyEvent.META_CTRL_ON,
                            ),
                        ),
                    isAppLocked = false,
                    isShowingDetail = detailBackStack.size > 1,
                    backDispatcher = dispatcher,
                    callbacks = callbacks,
                ),
            )
        }
        composeRule.waitForIdle()
        assertEquals(1, discardPromptCount)
        assertEquals(3, detailBackStack.size)
        assertEquals(TopLevelTab.TODAY, selectedTab)

        // 2. Meta+2 with unsaved draft triggers draft guard and keeps detail + tab intact.
        composeRule.runOnIdle {
            assertTrue(
                handleShellPreviewKeyEvent(
                    keyEvent =
                        KeyEvent(
                            AndroidKeyEvent(
                                0L,
                                0L,
                                AndroidKeyEvent.ACTION_DOWN,
                                AndroidKeyEvent.KEYCODE_2,
                                0,
                                AndroidKeyEvent.META_META_ON,
                            ),
                        ),
                    isAppLocked = false,
                    isShowingDetail = detailBackStack.size > 1,
                    backDispatcher = dispatcher,
                    callbacks = callbacks,
                ),
            )
        }
        composeRule.waitForIdle()
        assertEquals(2, discardPromptCount)
        assertEquals(3, detailBackStack.size)
        assertEquals(TopLevelTab.TODAY, selectedTab)

        // 3. Tapping Inbox NavigationRailItem with unsaved draft triggers the same guard.
        composeRule.onNodeWithText("Inbox").performClick()
        composeRule.waitForIdle()
        assertEquals(3, discardPromptCount)
        assertEquals(3, detailBackStack.size)
        assertEquals(TopLevelTab.TODAY, selectedTab)

        // 4. Once draft guard is inactive, tapping Inbox rail item clears detail stack and switches tab.
        hasUnsavedDraft = false
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Inbox").performClick()
        composeRule.waitForIdle()
        assertEquals(1, detailBackStack.size)
        assertEquals(TopLevelTab.INBOX, selectedTab)

        // 5. Re-open detail with no draft guard: Ctrl+3 clears detail stack and switches to Explore.
        detailBackStack.add(LitHubRoute.PrDetail(repoFullName = "xihale/lithub", number = 8))
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertTrue(
                handleShellPreviewKeyEvent(
                    keyEvent =
                        KeyEvent(
                            AndroidKeyEvent(
                                0L,
                                0L,
                                AndroidKeyEvent.ACTION_DOWN,
                                AndroidKeyEvent.KEYCODE_3,
                                0,
                                AndroidKeyEvent.META_CTRL_ON,
                            ),
                        ),
                    isAppLocked = false,
                    isShowingDetail = detailBackStack.size > 1,
                    backDispatcher = dispatcher,
                    callbacks = callbacks,
                ),
            )
        }
        composeRule.waitForIdle()
        assertEquals(1, detailBackStack.size)
        assertEquals(TopLevelTab.EXPLORE, selectedTab)
    }

    @Test
    fun expandedWidth_railAppliesStartCutoutInset_andSinglePaneCapsCenteredWidth() {
        var isShowingDetail by mutableStateOf(false)
        var tabsPaneLeftDp = -1f
        var tabsPaneWidthDp = -1f
        var detailPaneWidthDp = -1f
        val startCutoutDp = 48.dp

        composeRule.setContent {
            val density = LocalDensity.current
            LitHubTheme {
                Box(modifier = Modifier.size(width = 1200.dp, height = 800.dp)) {
                    AdaptiveShellBody(
                        shellWidthClass = ShellWidthClass.EXPANDED,
                        isShowingDetail = isShowingDetail,
                        isNavReady = true,
                        selectedTab = TopLevelTab.TODAY,
                        unreadNotificationCount = 0,
                        hideSocialMetrics = false,
                        navLabelStyle = MaterialTheme.typography.labelSmall,
                        topSafeInsets = WindowInsets(0, 0, 0, 0),
                        bottomBarPadding = 0.dp,
                        onRailTabClick = {},
                        tabsPaneContent = { modifier ->
                            Box(
                                modifier =
                                    modifier
                                        .testTag("tabs_pane_box")
                                        .onGloballyPositioned { coords ->
                                            val bounds = coords.boundsInRoot()
                                            with(density) {
                                                tabsPaneLeftDp = bounds.left.toDp().value
                                                tabsPaneWidthDp = bounds.width.toDp().value
                                            }
                                        },
                            )
                        },
                        detailNavDisplay = { modifier ->
                            Box(
                                modifier =
                                    modifier
                                        .testTag("detail_pane_box")
                                        .onGloballyPositioned { coords ->
                                            with(density) {
                                                detailPaneWidthDp =
                                                    coords
                                                        .boundsInRoot()
                                                        .width
                                                        .toDp()
                                                        .value
                                            }
                                        },
                            )
                        },
                        startCutoutInsets = WindowInsets(left = startCutoutDp),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // NavigationRail items must shift clear of the 48.dp start display cutout.
        val todayRailBounds = composeRule.onNodeWithText("Today").getUnclippedBoundsInRoot()
        assertTrue(
            "Expected Today rail item left (${todayRailBounds.left}) to clear start cutout ($startCutoutDp)",
            todayRailBounds.left >= startCutoutDp,
        )

        // Single-pane tabsPaneContent must be capped at 840.dp and centered in remaining space.
        assertEquals(EXPANDED_SINGLE_PANE_MAX_WIDTH.value, tabsPaneWidthDp, 1f)
        // Remaining space after rail (~80.dp + 48.dp = 128.dp) is ~1072.dp, so centered left > 128.dp + 100.dp.
        assertTrue(
            "Expected tabsPaneContent to be centered horizontally (left=$tabsPaneLeftDp)",
            tabsPaneLeftDp > 200f,
        )

        // When detail is open, two-pane split must follow 0.42f / 0.58f ratio.
        isShowingDetail = true
        composeRule.waitForIdle()
        assertTrue("Expected detail pane to be visible", detailPaneWidthDp > 0f)
        val ratio = tabsPaneWidthDp / (tabsPaneWidthDp + detailPaneWidthDp)
        assertTrue(
            "Expected two-pane list ratio near 0.42f, got $ratio",
            abs(ratio - 0.42f) < 0.02f,
        )
    }

    @Test
    fun selectPrimaryTabWithGuard_returnsFalseWhenBackHandlerBlocksExit() {
        val stack = mutableListOf("root", "detail")
        var selected = TopLevelTab.TODAY
        var clearCalls = 0
        val dispatcher = OnBackPressedDispatcher()
        dispatcher.addCallback(
            object : androidx.activity.OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    // Intercept without popping stack (simulating unsaved-draft confirmation dialog).
                }
            },
        )

        val switched =
            selectPrimaryTabWithGuard(
                tab = TopLevelTab.INBOX,
                detailStackSize = { stack.size },
                backDispatcher = dispatcher,
                clearDetailStack = {
                    clearCalls++
                    while (stack.size > 1) stack.removeAt(stack.lastIndex)
                },
                selectTab = { selected = it },
            )

        assertFalse(switched)
        assertEquals(0, clearCalls)
        assertEquals(2, stack.size)
        assertEquals(TopLevelTab.TODAY, selected)
    }
}
