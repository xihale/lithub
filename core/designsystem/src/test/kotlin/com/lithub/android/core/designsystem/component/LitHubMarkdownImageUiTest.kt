package com.lithub.android.core.designsystem.component

import android.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.ColorImage
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.ImageResult
import coil3.request.SuccessResult
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalReducedMotion
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

@OptIn(coil3.annotation.DelicateCoilApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LitHubMarkdownImageUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setUp() {
        clearImageLayoutMetaCacheForTesting()
    }

    @After
    fun tearDown() {
        clearImageLayoutMetaCacheForTesting()
        SingletonImageLoader.reset()
    }

    @Test
    fun blockImage_uncachedLoading_reservesBoundedShimmerHeight_andHonorsReducedMotion() {
        val gate = CompletableDeferred<Unit>()
        installTestImageLoader { chain ->
            gate.await()
            SuccessResult(
                image = ColorImage(color = Color.GRAY, width = 800, height = 400),
                request = chain.request,
                dataSource = DataSource.NETWORK,
            )
        }

        var measuredSize = IntSize.Zero
        var densityValue = 1f
        composeRule.setContent {
            LitHubTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    densityValue = LocalDensity.current.density
                    Box(
                        modifier =
                            Modifier
                                .width(320.dp)
                                .onSizeChanged { measuredSize = it },
                    ) {
                        LitHubMarkdown(markdown = "![](https://example.com/slow.png)")
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val heightDp = measuredSize.height / densityValue
        assertTrue("Expected non-zero loading shimmer height, got ${heightDp}dp", heightDp >= 100f)
        assertTrue("Expected loading height <= 420dp, got ${heightDp}dp", heightDp <= 420f)
        gate.complete(Unit)
    }

    @Test
    fun blockImage_cachedAspectRatio_reservesExactHeightImmediately() {
        val url = "https://example.com/cached-wide.png"
        recordCachedImageAspectRatio(url, 2f)
        val gate = CompletableDeferred<Unit>()
        installTestImageLoader { chain ->
            gate.await()
            SuccessResult(
                image = ColorImage(color = Color.BLUE, width = 800, height = 400),
                request = chain.request,
                dataSource = DataSource.NETWORK,
            )
        }

        var measuredSize = IntSize.Zero
        var densityValue = 1f
        composeRule.setContent {
            LitHubTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    densityValue = LocalDensity.current.density
                    Box(
                        modifier =
                            Modifier
                                .width(300.dp)
                                .onSizeChanged { measuredSize = it },
                    ) {
                        LitHubMarkdown(markdown = "![Wide]($url)")
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val widthDp = measuredSize.width / densityValue
        val heightDp = measuredSize.height / densityValue
        assertEquals(300f, widthDp, 4f)
        assertEquals(150f, heightDp, 12f)
        gate.complete(Unit)
    }

    @Test
    fun blockImage_badge_staysCompactWhileLoading() {
        val gate = CompletableDeferred<Unit>()
        installTestImageLoader { chain ->
            gate.await()
            SuccessResult(
                image = ColorImage(color = Color.GREEN, width = 120, height = 22),
                request = chain.request,
                dataSource = DataSource.NETWORK,
            )
        }

        var measuredSize = IntSize.Zero
        var densityValue = 1f
        composeRule.setContent {
            LitHubTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    densityValue = LocalDensity.current.density
                    Box(
                        modifier =
                            Modifier
                                .width(360.dp)
                                .onSizeChanged { measuredSize = it },
                    ) {
                        LitHubMarkdown(
                            markdown = "![CI](https://img.shields.io/badge/ci-passing-green.svg)",
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val heightDp = measuredSize.height / densityValue
        assertTrue("Expected compact badge height <= 48dp, got ${heightDp}dp", heightDp <= 48f)
        gate.complete(Unit)
    }

    @Test
    fun blockImage_blankAltFailure_showsFallbackCard_andRetryReloadsAndCachesAspectRatio() {
        val attempts = AtomicInteger(0)
        val url = "https://example.com/transient-block.png"
        installTestImageLoader { chain ->
            if (attempts.incrementAndGet() == 1) {
                ErrorResult(
                    image = null,
                    request = chain.request,
                    throwable = IOException("offline"),
                )
            } else {
                SuccessResult(
                    image = ColorImage(color = Color.RED, width = 600, height = 300),
                    request = chain.request,
                    dataSource = DataSource.NETWORK,
                )
            }
        }

        composeRule.setContent {
            LitHubTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        LitHubMarkdown(markdown = "![]($url)")
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Couldn't load image").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(2, attempts.get())
        val cached = getCachedImageLayoutMeta(url)
        assertNotNull("Expected decoded aspect ratio to be cached after retry", cached?.aspectRatio)
        assertEquals(2f, cached!!.aspectRatio!!, 0.05f)
    }

    @Test
    fun tableCellImage_screenshotFailure_showsFallbackCard_preservesLinkAndRetries() {
        val attempts = AtomicInteger(0)
        val openedUrls = mutableListOf<String>()
        val url = "https://example.com/table-shot.png"
        val linkUrl = "https://github.com/xihale/lithub"
        installTestImageLoader { chain ->
            if (attempts.incrementAndGet() == 1) {
                ErrorResult(
                    image = null,
                    request = chain.request,
                    throwable = IOException("timeout"),
                )
            } else {
                SuccessResult(
                    image = ColorImage(color = Color.CYAN, width = 320, height = 640),
                    request = chain.request,
                    dataSource = DataSource.NETWORK,
                )
            }
        }

        val markdownTable =
            """
            | Preview |
            | --- |
            | [![Screenshot preview]($url)]($linkUrl) |
            """.trimIndent()

        composeRule.setContent {
            LitHubTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        LitHubMarkdown(
                            markdown = markdownTable,
                            onLinkClick = { openedUrls += it },
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Screenshot preview").assertIsDisplayed().performClick()
        assertEquals(listOf(linkUrl), openedUrls)

        composeRule.onNodeWithText("Retry").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(2, attempts.get())
        val cached = getCachedImageLayoutMeta(url)
        assertNotNull("Expected table screenshot aspect ratio to be cached", cached?.aspectRatio)
        assertEquals(0.5f, cached!!.aspectRatio!!, 0.05f)
    }

    @Test
    fun tableCellImage_uncachedLoading_reservesBoundedShimmerHeight() {
        val gate = CompletableDeferred<Unit>()
        installTestImageLoader { chain ->
            gate.await()
            SuccessResult(
                image = ColorImage(color = Color.YELLOW, width = 400, height = 400),
                request = chain.request,
                dataSource = DataSource.NETWORK,
            )
        }

        val markdownTable =
            """
            | Preview |
            | --- |
            | ![](https://example.com/loading-shot.png) |
            """.trimIndent()

        var measuredSize = IntSize.Zero
        var densityValue = 1f
        composeRule.setContent {
            LitHubTheme {
                CompositionLocalProvider(LocalReducedMotion provides true) {
                    densityValue = LocalDensity.current.density
                    Box(
                        modifier =
                            Modifier
                                .width(320.dp)
                                .onSizeChanged { measuredSize = it },
                    ) {
                        LitHubMarkdown(markdown = markdownTable)
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val heightDp = measuredSize.height / densityValue
        assertTrue("Expected non-zero table shimmer height, got ${heightDp}dp", heightDp >= 100f)
        assertTrue(
            "Expected table shimmer height <= 460dp (header + max 360dp cell), got ${heightDp}dp",
            heightDp <= 460f,
        )
        gate.complete(Unit)
    }

    private fun installTestImageLoader(handler: suspend (Interceptor.Chain) -> ImageResult) {
        val context = RuntimeEnvironment.getApplication()
        val loader =
            ImageLoader
                .Builder(context)
                .components {
                    add(Interceptor { chain -> handler(chain) })
                }.build()
        SingletonImageLoader.setUnsafe(loader)
    }
}
