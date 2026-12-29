package com.lithub.android

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.navigation.DetailPaneWidthPreference
import com.lithub.android.navigation.GistDetailRoute
import com.lithub.android.navigation.IssueDetailRoute
import com.lithub.android.navigation.LitHubRoute
import com.lithub.android.navigation.TabsHostKey
import com.lithub.android.navigation.UserProfileRoute
import com.lithub.android.navigation.defaultExpandedPanePreferenceFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1200dp-h800dp-xhdpi", application = Application::class)
class AdaptiveShellBreakpointsAndMotionTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun shellWidthClassFor_andBottomBarPolicy_coverCompactMediumAndExpandedTiers() {
        assertEquals(ShellWidthClass.COMPACT, shellWidthClassFor(360.dp))
        assertEquals(ShellWidthClass.COMPACT, shellWidthClassFor(599.dp))
        assertEquals(ShellWidthClass.MEDIUM, shellWidthClassFor(600.dp))
        assertEquals(ShellWidthClass.MEDIUM, shellWidthClassFor(760.dp))
        assertEquals(ShellWidthClass.MEDIUM, shellWidthClassFor(839.dp))
        assertEquals(ShellWidthClass.EXPANDED, shellWidthClassFor(840.dp))
        assertEquals(ShellWidthClass.EXPANDED, shellWidthClassFor(1200.dp))

        assertTrue(shouldShowShellBottomBar(ShellWidthClass.COMPACT, isShowingDetail = false))
        assertFalse(shouldShowShellBottomBar(ShellWidthClass.COMPACT, isShowingDetail = true))
        assertFalse(shouldShowShellBottomBar(ShellWidthClass.MEDIUM, isShowingDetail = false))
        assertFalse(shouldShowShellBottomBar(ShellWidthClass.MEDIUM, isShowingDetail = true))
        assertFalse(shouldShowShellBottomBar(ShellWidthClass.EXPANDED, isShowingDetail = false))
        assertFalse(shouldShowShellBottomBar(ShellWidthClass.EXPANDED, isShowingDetail = true))
    }

    @Test
    fun routeExpandedPanePreferences_defaultWideRoutesToFullWidthAndListRoutesToSplit() {
        val fullWidthRoutes =
            listOf(
                LitHubRoute.DiffReview("xihale/lithub", 42),
                LitHubRoute.CodeViewer("xihale", "lithub", "main", "README.md"),
                LitHubRoute.RepoCompare("xihale", "lithub", "main", "dev"),
                LitHubRoute.Settings,
            )
        fullWidthRoutes.forEach { route ->
            assertEquals(DetailPaneWidthPreference.FULL_WIDTH, defaultExpandedPanePreferenceFor(route))
        }
        val splitRoutes =
            listOf(
                LitHubRoute.PrDetail("xihale/lithub", 42),
                LitHubRoute.Repo("xihale", "lithub"),
                IssueDetailRoute("xihale", "lithub", 7),
                UserProfileRoute("xihale"),
                GistDetailRoute("abc123"),
                TabsHostKey,
            )
        splitRoutes.forEach { route ->
            assertEquals(DetailPaneWidthPreference.SPLIT, defaultExpandedPanePreferenceFor(route))
        }
    }

    @Test
    fun compactWidth_keepsTabsFullWidthWithoutNavigationRail() {
        val metrics = ShellPaneMetrics()
        composeRule.setContent {
            TestAdaptiveShellHost(viewportWidth = 500.dp, isShowingDetail = false, metrics = metrics)
        }
        composeRule.waitForIdle()

        assertEquals(0, composeRule.onAllNodesWithText("Today").fetchSemanticsNodes().size)
        assertEquals(500f, metrics.tabsWidthDp, 1f)
    }

    @Test
    fun mediumWidth_showsRailWithCutoutClearance_capsCenteredSinglePane_andOpensDetailFullWidth() {
        var isShowingDetail by mutableStateOf(false)
        val metrics = ShellPaneMetrics()
        val startCutoutDp = 32.dp

        composeRule.setContent {
            TestAdaptiveShellHost(
                viewportWidth = 800.dp,
                isShowingDetail = isShowingDetail,
                metrics = metrics,
                startCutoutInsets = WindowInsets(left = startCutoutDp),
                onToggleDetailFullWidth = {},
            )
        }
        composeRule.waitForIdle()

        val todayRailBounds = composeRule.onNodeWithText("Today").getUnclippedBoundsInRoot()
        assertTrue(todayRailBounds.left >= startCutoutDp)
        assertEquals(MEDIUM_SINGLE_PANE_MAX_WIDTH.value, metrics.tabsWidthDp, 1f)
        assertTrue("Expected centered Medium tabs (left=${metrics.tabsLeftDp})", metrics.tabsLeftDp > 120f)

        isShowingDetail = true
        composeRule.waitForIdle()
        assertTrue(metrics.detailWidthDp > MEDIUM_SINGLE_PANE_MAX_WIDTH.value)
        assertEquals(0, composeRule.onAllNodesWithTag(DETAIL_PANE_EXPAND_TOGGLE_TEST_TAG).fetchSemanticsNodes().size)
    }

    @Test
    fun expandedWidth_wideRouteDefaultsFullWidth_andToggleSwitchesSplitWithoutLosingState() {
        val detailBackStack =
            mutableStateListOf<Any>(TabsHostKey, LitHubRoute.DiffReview("xihale/lithub", 42))
        var overridePreference by mutableStateOf<DetailPaneWidthPreference?>(null)
        val metrics = ShellPaneMetrics()

        composeRule.setContent {
            val effectivePref = overridePreference ?: defaultExpandedPanePreferenceFor(detailBackStack.lastOrNull())
            val isFullWidth = effectivePref == DetailPaneWidthPreference.FULL_WIDTH
            val navDisplay = rememberMeasuredDiffDetailNavDisplay(detailBackStack, metrics)
            TestAdaptiveShellHost(
                viewportWidth = 1200.dp,
                isShowingDetail = detailBackStack.size > 1,
                isDetailFullWidth = isFullWidth,
                metrics = metrics,
                onToggleDetailFullWidth = {
                    overridePreference =
                        if (isFullWidth) DetailPaneWidthPreference.SPLIT else DetailPaneWidthPreference.FULL_WIDTH
                },
                detailNavDisplay = navDisplay,
            )
        }
        composeRule.waitForIdle()
        assertEquals(1, metrics.detailMountCount)
        assertEquals(77, metrics.detailDraftCounter)
        assertTrue("Expected full-width detail (>1000dp), got ${metrics.detailWidthDp}", metrics.detailWidthDp > 1000f)

        composeRule.onNodeWithTag(DETAIL_PANE_EXPAND_TOGGLE_TEST_TAG).assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(1, metrics.detailMountCount)
        assertEquals(77, metrics.detailDraftCounter)
        val splitRatio = metrics.tabsWidthDp / (metrics.tabsWidthDp + metrics.detailWidthDp)
        assertTrue("Expected two-pane split ratio near 0.42f, got $splitRatio", abs(splitRatio - 0.42f) < 0.02f)

        composeRule.onNodeWithTag(DETAIL_PANE_EXPAND_TOGGLE_TEST_TAG).performClick()
        composeRule.waitForIdle()
        assertEquals(1, metrics.detailMountCount)
        assertEquals(77, metrics.detailDraftCounter)
        assertTrue("Expected full-width detail (>1000dp), got ${metrics.detailWidthDp}", metrics.detailWidthDp > 1000f)
    }

    @Test
    fun expandedWidth_poppingLastDetailAnimatesExitWithMotion_andSnapsWithReducedMotion() {
        var reducedMotion by mutableStateOf(false)
        var isShowingDetail by mutableStateOf(true)
        val metrics = ShellPaneMetrics()

        composeRule.mainClock.autoAdvance = false
        try {
            composeRule.setContent {
                TestAdaptiveShellHost(
                    viewportWidth = 1200.dp,
                    isShowingDetail = isShowingDetail,
                    metrics = metrics,
                    reducedMotion = reducedMotion,
                )
            }
            composeRule.mainClock.advanceTimeBy(500L)
            composeRule.waitForIdle()
            val settledSplitWidth = metrics.detailWidthDp
            assertEquals(1, metrics.detailMountCount)
            assertTrue("Expected split detail > 500dp, got $settledSplitWidth", settledSplitWidth > 500f)

            metrics.observedDetailWidths.clear()
            composeRule.runOnIdle { isShowingDetail = false }
            repeat(6) {
                composeRule.mainClock.advanceTimeByFrame()
                composeRule.waitForIdle()
            }
            assertEquals(1, metrics.detailMountCount)
            assertTrue(
                "Expected intermediate exit widths, got ${metrics.observedDetailWidths}",
                metrics.observedDetailWidths.any { it > 0f && it < settledSplitWidth - 1f },
            )

            composeRule.mainClock.advanceTimeBy(600L)
            composeRule.waitForIdle()
            composeRule.runOnIdle {
                reducedMotion = true
                isShowingDetail = true
            }
            composeRule.waitForIdle()
            repeat(2) {
                composeRule.mainClock.advanceTimeByFrame()
                composeRule.waitForIdle()
            }
            assertEquals(settledSplitWidth, metrics.detailWidthDp, 2f)

            metrics.observedDetailWidths.clear()
            composeRule.runOnIdle { isShowingDetail = false }
            composeRule.waitForIdle()
            repeat(4) {
                composeRule.mainClock.advanceTimeByFrame()
                composeRule.waitForIdle()
            }
            assertEquals(1, metrics.detailMountCount)
            assertTrue(
                "Expected no intermediate shrink widths with reducedMotion, got ${metrics.observedDetailWidths}",
                metrics.observedDetailWidths.none { it > 0f && it < settledSplitWidth - 1f },
            )
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }
}

private class ShellPaneMetrics {
    var tabsLeftDp = -1f
    var tabsWidthDp = -1f
    var detailWidthDp = -1f
    var detailMountCount = 0
    var detailDraftCounter = -1
    val observedDetailWidths = mutableListOf<Float>()
}

@Composable
private fun rememberMeasuredDiffDetailNavDisplay(
    detailBackStack: SnapshotStateList<Any>,
    metrics: ShellPaneMetrics,
): @Composable (Modifier) -> Unit {
    val density = LocalDensity.current
    return remember {
        movableContentOf<Modifier> { navModifier ->
            NavDisplay(
                backStack = detailBackStack,
                onBack = { if (detailBackStack.size > 1) detailBackStack.removeAt(detailBackStack.lastIndex) },
                modifier =
                    navModifier.onGloballyPositioned { coords ->
                        with(density) {
                            metrics.detailWidthDp =
                                coords
                                    .boundsInRoot()
                                    .width
                                    .toDp()
                                    .value
                        }
                    },
                entryProvider =
                    entryProvider {
                        entry<TabsHostKey> { Box(modifier = Modifier.fillMaxSize()) }
                        entry<LitHubRoute.DiffReview> {
                            val draft = remember { mutableIntStateOf(77) }
                            metrics.detailDraftCounter = draft.intValue
                            DisposableEffect(Unit) {
                                metrics.detailMountCount++
                                onDispose {}
                            }
                            Text("DiffReview body")
                        }
                    },
            )
        }
    }
}

@Composable
private fun TestAdaptiveShellHost(
    viewportWidth: Dp,
    isShowingDetail: Boolean,
    metrics: ShellPaneMetrics,
    isDetailFullWidth: Boolean = false,
    reducedMotion: Boolean = false,
    startCutoutInsets: WindowInsets = WindowInsets(0, 0, 0, 0),
    onToggleDetailFullWidth: (() -> Unit)? = null,
    detailNavDisplay: (@Composable (Modifier) -> Unit)? = null,
) {
    val density = LocalDensity.current
    val resolvedDetail: @Composable (Modifier) -> Unit =
        detailNavDisplay ?: { modifier ->
            DisposableEffect(Unit) {
                metrics.detailMountCount++
                onDispose {}
            }
            Box(
                modifier =
                    modifier.onGloballyPositioned { coords ->
                        with(density) {
                            val widthDp =
                                coords
                                    .boundsInRoot()
                                    .width
                                    .toDp()
                                    .value
                            metrics.detailWidthDp = widthDp
                            metrics.observedDetailWidths.add(widthDp)
                        }
                    },
            )
        }
    LitHubTheme(reducedMotion = reducedMotion) {
        Box(modifier = Modifier.size(width = viewportWidth, height = 800.dp)) {
            AdaptiveShellBody(
                shellWidthClass = shellWidthClassFor(viewportWidth),
                isShowingDetail = isShowingDetail,
                isDetailFullWidth = isDetailFullWidth,
                isNavReady = true,
                selectedTab = TopLevelTab.TODAY,
                unreadNotificationCount = 0,
                hideSocialMetrics = false,
                navLabelStyle = MaterialTheme.typography.labelSmall,
                topSafeInsets = WindowInsets(0, 0, 0, 0),
                bottomBarPadding = 0.dp,
                onRailTabClick = {},
                onToggleDetailFullWidth = onToggleDetailFullWidth,
                tabsPaneContent = { modifier ->
                    Box(
                        modifier =
                            modifier.onGloballyPositioned { coords ->
                                val bounds = coords.boundsInRoot()
                                with(density) {
                                    metrics.tabsLeftDp = bounds.left.toDp().value
                                    metrics.tabsWidthDp = bounds.width.toDp().value
                                }
                            },
                    )
                },
                detailNavDisplay = resolvedDetail,
                startCutoutInsets = startCutoutInsets,
            )
        }
    }
}
