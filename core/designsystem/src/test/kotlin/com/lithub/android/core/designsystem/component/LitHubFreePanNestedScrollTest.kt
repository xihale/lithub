package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.theme.LitHubTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LitHubFreePanNestedScrollTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun litHubFreePanCodeSurface_unwrappedDragAndFling_collapsesAndRevealsZenHeader() {
        val lines = List(80) { index -> AnnotatedString("fun line$index() = \"${"segment_".repeat(14)}$index\"") }
        lateinit var chromeState: ZenScrollChromeState
        lateinit var listState: LazyListState

        composeRule.setContent {
            LitHubTheme(codeWordWrapDefault = false, reducedMotion = true) {
                chromeState = rememberZenScrollChromeState(enabled = true)
                listState = rememberLazyListState()
                FreePanCodeZenHarness(
                    lines = lines,
                    chromeState = chromeState,
                    listState = listState,
                )
            }
        }

        composeRule.waitForIdle()
        assertTrue("Expected header height limit > 0", chromeState.heightLimitPx > 0f)
        assertEquals(0f, chromeState.heightOffsetPx, 0.01f)

        composeRule.onNodeWithTag("free_pan_code_surface").performTouchInput {
            swipeUp(startY = bottom * 0.85f, endY = top + 40f, durationMillis = 150)
        }
        composeRule.waitForIdle()

        assertTrue("Expected ZenAutoHideHeader to collapse", chromeState.heightOffsetPx < 0f)
        assertTrue(listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)

        composeRule.onNodeWithTag("free_pan_code_surface").performTouchInput {
            swipeDown(startY = top + 40f, endY = bottom * 0.85f, durationMillis = 150)
        }
        composeRule.waitForIdle()
        assertEquals(0f, chromeState.heightOffsetPx, 0.01f)
    }

    @Test
    fun litHubFreePan2DScroll_withScrollStateAdapter_dispatchesNestedScrollAndPansHorizontally() {
        val recorder = RecordingNestedScrollConnection()
        lateinit var horizontalScrollState: ScrollState
        lateinit var chromeState: ZenScrollChromeState

        composeRule.setContent {
            LitHubTheme(reducedMotion = true) {
                chromeState = rememberZenScrollChromeState(enabled = true)
                horizontalScrollState = rememberScrollState()
                ScrollStateFreePanZenHarness(
                    chromeState = chromeState,
                    horizontalScrollState = horizontalScrollState,
                    recorder = recorder,
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diff_free_pan_list").performTouchInput {
            swipeUp(startY = bottom * 0.85f, endY = top + 40f, durationMillis = 150)
        }
        composeRule.waitForIdle()

        assertTrue("Expected onPreScroll dispatch", recorder.preScrollCalls > 0)
        assertTrue("Expected onPostScroll dispatch", recorder.postScrollCalls > 0)
        assertTrue("Expected onPreFling dispatch", recorder.preFlingCalls > 0)
        assertTrue("Expected onPostFling dispatch", recorder.postFlingCalls > 0)
        assertTrue("Expected ZenAutoHideHeader to collapse", chromeState.heightOffsetPx < 0f)

        composeRule.onNodeWithTag("diff_free_pan_list").performTouchInput {
            swipeLeft(startX = right * 0.85f, endX = left + 40f, durationMillis = 150)
        }
        composeRule.waitForIdle()

        assertTrue(
            "Expected shared ScrollState to pan horizontally, got ${horizontalScrollState.value}",
            horizontalScrollState.value > 0,
        )
    }
}

private class RecordingNestedScrollConnection : NestedScrollConnection {
    var preScrollCalls = 0
    var postScrollCalls = 0
    var preFlingCalls = 0
    var postFlingCalls = 0

    override fun onPreScroll(
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        preScrollCalls += 1
        return Offset.Zero
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        postScrollCalls += 1
        return Offset.Zero
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        preFlingCalls += 1
        return Velocity.Zero
    }

    override suspend fun onPostFling(
        consumed: Velocity,
        available: Velocity,
    ): Velocity {
        postFlingCalls += 1
        return Velocity.Zero
    }
}

@Composable
private fun FreePanCodeZenHarness(
    lines: List<AnnotatedString>,
    chromeState: ZenScrollChromeState,
    listState: LazyListState,
) {
    SyncZenChromeAtTop(listState = listState, chromeState = chromeState)
    Column(
        modifier =
            Modifier
                .width(360.dp)
                .height(640.dp)
                .nestedScroll(chromeState.nestedScrollConnection),
    ) {
        ZenAutoHideHeader(state = chromeState) {
            Box(modifier = Modifier.fillMaxWidth().height(72.dp)) {
                Text("Zen Header")
            }
        }
        LitHubFreePanCodeSurface(
            lines = lines,
            wrapLines = false,
            listState = listState,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("free_pan_code_surface"),
        )
    }
}

@Composable
private fun ScrollStateFreePanZenHarness(
    chromeState: ZenScrollChromeState,
    horizontalScrollState: ScrollState,
    recorder: NestedScrollConnection,
) {
    val listState = rememberLazyListState()
    SyncZenChromeAtTop(listState = listState, chromeState = chromeState)
    Column(
        modifier =
            Modifier
                .width(360.dp)
                .height(640.dp)
                .nestedScroll(recorder)
                .nestedScroll(chromeState.nestedScrollConnection),
    ) {
        ZenAutoHideHeader(state = chromeState) {
            Box(modifier = Modifier.fillMaxWidth().height(72.dp)) {
                Text("Diff Header")
            }
        }
        LazyColumn(
            state = listState,
            userScrollEnabled = false,
            modifier =
                Modifier
                    .fillMaxSize()
                    .litHubFreePan2DScroll(
                        listState = listState,
                        horizontalScrollState = horizontalScrollState,
                    ).testTag("diff_free_pan_list"),
        ) {
            items(60) { index ->
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(horizontalScrollState, enabled = false),
                ) {
                    Text(
                        text = "diff line $index ${"wide_token_".repeat(18)}",
                        softWrap = false,
                        maxLines = 1,
                        modifier = Modifier.width(900.dp).height(28.dp),
                    )
                }
            }
        }
    }
}
