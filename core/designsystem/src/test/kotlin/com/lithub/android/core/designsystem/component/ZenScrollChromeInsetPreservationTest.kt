package com.lithub.android.core.designsystem.component

import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalZenStatusBarHidden
import com.lithub.android.core.model.ZenModeConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.roundToInt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ZenScrollChromeInsetPreservationTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun preserveTopInsets_keepsSafeTopInsetConstantAndSuppressesDuplicateTopBarInsets() {
        val state = ZenScrollChromeState(initialEnabled = true, initialReducedMotion = true)
        var forceHidden by mutableStateOf(false)
        var hostView: View? = null
        var headerHeightPx = -1
        var topBarHeightPx = -1
        var parentHandledInsideHeader = false
        val cutoutTopPx = 56

        composeRule.setContent {
            PreserveTopInsetsHarness(
                state = state,
                forceHidden = forceHidden,
                onHostView = { hostView = it },
                onHeaderHeight = { headerHeightPx = it },
                onTopBarHeight = { topBarHeightPx = it },
                onParentHandled = { parentHandledInsideHeader = it },
            )
        }

        composeRule.runOnIdle {
            dispatchTopInsets(view = requireNotNull(hostView), statusBarTopPx = 40, cutoutTopPx = cutoutTopPx)
        }
        composeRule.waitForIdle()

        assertTrue(parentHandledInsideHeader)
        assertTrue("Expected non-zero top bar height, got $topBarHeightPx", topBarHeightPx > 0)
        // Nested LitHubTopAppBar must not duplicate the 56px safe-top inset.
        assertEquals(cutoutTopPx + topBarHeightPx, headerHeightPx)
        // heightLimitPx must reflect only the collapsible bar height, excluding the pinned safe-top inset.
        assertEquals(topBarHeightPx.toFloat(), state.heightLimitPx, 0.5f)

        // Collapse 50%: header height drops by exact half of bar height, with zero jump.
        val halfDrag = -(topBarHeightPx / 2f)
        composeRule.runOnIdle {
            state.nestedScrollConnection.onPreScroll(Offset(0f, halfDrag), NestedScrollSource.UserInput)
        }
        composeRule.waitForIdle()
        assertEquals(cutoutTopPx + (topBarHeightPx + halfDrag).roundToInt(), headerHeightPx)

        // Collapse 100%: header height equals the pinned safe-top inset.
        composeRule.runOnIdle { state.hide() }
        composeRule.waitForIdle()
        assertEquals(cutoutTopPx, headerHeightPx)

        // forceHidden = true: pinned safe-top inset still stays reserved.
        composeRule.runOnIdle { forceHidden = true }
        composeRule.waitForIdle()
        assertEquals(cutoutTopPx, headerHeightPx)
    }

    @Composable
    private fun PreserveTopInsetsHarness(
        state: ZenScrollChromeState,
        forceHidden: Boolean,
        onHostView: (View) -> Unit,
        onHeaderHeight: (Int) -> Unit,
        onTopBarHeight: (Int) -> Unit,
        onParentHandled: (Boolean) -> Unit,
    ) {
        LitHubTheme(reducedMotion = true, zenMode = ZenModeConfig.Default) {
            onHostView(LocalView.current)
            Column(modifier = Modifier.width(360.dp).height(640.dp)) {
                ZenAutoHideHeader(
                    state = state,
                    forceHidden = forceHidden,
                    preserveTopInsets = true,
                    modifier = Modifier.testTag("header").onSizeChanged { onHeaderHeight(it.height) },
                ) {
                    onParentHandled(LocalTopAppBarInsetsHandledByParent.current)
                    LitHubTopAppBar(
                        title = "Detail",
                        modifier = Modifier.onSizeChanged { onTopBarHeight(it.height) },
                    )
                }
                Box(modifier = Modifier.fillMaxSize())
            }
        }
    }

    @Test
    fun preserveTopInsets_dropsTopInsetWhenLocalZenStatusBarHiddenIsTrue() {
        val state =
            ZenScrollChromeState(
                initialEnabled = true,
                initialReducedMotion = true,
            )
        var forceHidden by mutableStateOf(false)
        var hostView: View? = null
        var headerHeightPx = -1
        var topBarHeightPx = -1

        composeRule.setContent {
            LitHubTheme(reducedMotion = true, zenMode = ZenModeConfig.Default) {
                CompositionLocalProvider(LocalZenStatusBarHidden provides true) {
                    hostView = LocalView.current
                    Column(modifier = Modifier.width(360.dp).height(640.dp)) {
                        ZenAutoHideHeader(
                            state = state,
                            forceHidden = forceHidden,
                            preserveTopInsets = true,
                            modifier = Modifier.onSizeChanged { headerHeightPx = it.height },
                        ) {
                            LitHubTopAppBar(
                                title = "Immersive",
                                modifier = Modifier.onSizeChanged { topBarHeightPx = it.height },
                            )
                        }
                    }
                }
            }
        }

        composeRule.runOnIdle {
            dispatchTopInsets(
                view = requireNotNull(hostView),
                statusBarTopPx = 40,
                cutoutTopPx = 56,
            )
        }
        composeRule.waitForIdle()

        assertEquals(topBarHeightPx, headerHeightPx)

        composeRule.runOnIdle { state.hide() }
        composeRule.waitForIdle()
        assertEquals(0, headerHeightPx)

        composeRule.runOnIdle { forceHidden = true }
        composeRule.waitForIdle()
        assertEquals(0, headerHeightPx)
    }

    @Test
    fun defaultPreserveTopInsetsFalse_keepsUnchangedFullCollapseBehavior() {
        val state =
            ZenScrollChromeState(
                initialEnabled = true,
                initialReducedMotion = true,
            )
        var hostView: View? = null
        var headerHeightPx = -1
        var parentHandledInsideHeader = true

        composeRule.setContent {
            LitHubTheme(reducedMotion = true, zenMode = ZenModeConfig.Default) {
                hostView = LocalView.current
                Column(modifier = Modifier.width(360.dp).height(640.dp)) {
                    ZenAutoHideHeader(
                        state = state,
                        modifier = Modifier.onSizeChanged { headerHeightPx = it.height },
                    ) {
                        parentHandledInsideHeader = LocalTopAppBarInsetsHandledByParent.current
                        Box(modifier = Modifier.fillMaxWidth().height(56.dp))
                    }
                }
            }
        }

        composeRule.runOnIdle {
            dispatchTopInsets(
                view = requireNotNull(hostView),
                statusBarTopPx = 40,
                cutoutTopPx = 56,
            )
        }
        composeRule.waitForIdle()

        assertFalse(parentHandledInsideHeader)
        assertTrue(headerHeightPx > 0)

        composeRule.runOnIdle { state.hide() }
        composeRule.waitForIdle()
        assertEquals(0, headerHeightPx)
    }

    @Test
    fun defaultLitHubTopAppBarWindowInsets_returnsZeroWhenHandledByParent() {
        var hostView: View? = null
        var unhandledTopPx = -1
        var handledTopPx = -1

        composeRule.setContent {
            LitHubTheme(reducedMotion = true, zenMode = ZenModeConfig.Default) {
                hostView = LocalView.current
                val density = LocalDensity.current
                unhandledTopPx = defaultLitHubTopAppBarWindowInsets().getTop(density)
                CompositionLocalProvider(LocalTopAppBarInsetsHandledByParent provides true) {
                    handledTopPx = defaultLitHubTopAppBarWindowInsets().getTop(density)
                }
            }
        }

        composeRule.runOnIdle {
            dispatchTopInsets(
                view = requireNotNull(hostView),
                statusBarTopPx = 44,
                cutoutTopPx = 52,
            )
        }
        composeRule.waitForIdle()

        assertEquals(52, unhandledTopPx)
        assertEquals(0, handledTopPx)
    }

    private fun dispatchTopInsets(
        view: View,
        statusBarTopPx: Int,
        cutoutTopPx: Int,
    ) {
        val insets =
            WindowInsetsCompat
                .Builder()
                .setInsets(
                    WindowInsetsCompat.Type.statusBars(),
                    Insets.of(0, statusBarTopPx, 0, 0),
                ).setInsets(
                    WindowInsetsCompat.Type.displayCutout(),
                    Insets.of(0, cutoutTopPx, 0, 0),
                ).build()
        ViewCompat.dispatchApplyWindowInsets(view, insets)
    }
}
