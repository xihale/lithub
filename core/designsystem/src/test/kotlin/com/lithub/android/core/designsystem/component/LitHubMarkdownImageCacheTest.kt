package com.lithub.android.core.designsystem.component

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import com.mikepenz.markdown.model.ImageWidth
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LitHubMarkdownImageCacheTest {
    @Before
    fun setUp() {
        clearImageLayoutMetaCacheForTesting()
    }

    @After
    fun tearDown() {
        clearImageLayoutMetaCacheForTesting()
    }

    @Test
    fun `clampImageAspectRatio and sanitizeImageAspectRatio clamp to valid range and reject invalid values`() {
        assertNull(clampImageAspectRatio(null))
        assertNull(clampImageAspectRatio(0f))
        assertNull(clampImageAspectRatio(-1.5f))
        assertNull(clampImageAspectRatio(Float.NaN))
        assertNull(clampImageAspectRatio(Float.POSITIVE_INFINITY))

        assertEquals(MIN_CACHED_IMAGE_ASPECT_RATIO, clampImageAspectRatio(0.01f)!!, 0.0001f)
        assertEquals(MAX_CACHED_IMAGE_ASPECT_RATIO, clampImageAspectRatio(50f)!!, 0.0001f)
        assertEquals(1.6f, clampImageAspectRatio(1.6f)!!, 0.0001f)

        assertNull(sanitizeImageAspectRatio(0f, 100f))
        assertNull(sanitizeImageAspectRatio(100f, 0f))
        assertNull(sanitizeImageAspectRatio(Float.NaN, 100f))
        assertEquals(2f, sanitizeImageAspectRatio(800f, 400f)!!, 0.0001f)
        assertEquals(MIN_CACHED_IMAGE_ASPECT_RATIO, sanitizeImageAspectRatio(10f, 5000f)!!, 0.0001f)
        assertEquals(MAX_CACHED_IMAGE_ASPECT_RATIO, sanitizeImageAspectRatio(5000f, 10f)!!, 0.0001f)
    }

    @Test
    fun `recordCachedImageAspectRatio merges with existing badge metadata and preserves 256-entry LRU bound`() {
        val badgeUrl = "https://img.shields.io/badge/build-passing-brightgreen.svg"
        putCachedImageLayoutMeta(
            badgeUrl,
            CachedImageLayoutMeta(isBadge = true, badgeHeightDp = 24f),
        )
        recordCachedImageAspectRatio(badgeUrl, 4.5f)

        val merged = getCachedImageLayoutMeta(badgeUrl)
        assertNotNull(merged)
        assertTrue(merged!!.isBadge)
        assertEquals(24f, merged.badgeHeightDp!!, 0.001f)
        assertEquals(4.5f, merged.aspectRatio!!, 0.001f)

        // Updating badge metadata without aspectRatio preserves previously recorded aspectRatio
        putCachedImageLayoutMeta(
            badgeUrl,
            CachedImageLayoutMeta(isBadge = true, badgeHeightDp = 28f),
        )
        assertEquals(4.5f, getCachedImageLayoutMeta(badgeUrl)?.aspectRatio!!, 0.001f)

        // Verify LRU eviction beyond 256 entries
        clearImageLayoutMetaCacheForTesting()
        for (i in 0 until 260) {
            recordCachedImageAspectRatio("https://example.com/img-$i.png", 1.5f)
        }
        assertNull(getCachedImageLayoutMeta("https://example.com/img-0.png"))
        assertNull(getCachedImageLayoutMeta("https://example.com/img-3.png"))
        assertNotNull(getCachedImageLayoutMeta("https://example.com/img-4.png"))
        assertNotNull(getCachedImageLayoutMeta("https://example.com/img-259.png"))
    }

    @Test
    fun `computeCachedMarkdownImagePlaceholderSize uses cachedAspectRatio for uncached intrinsic size`() {
        val density = Density(density = 3f)
        val container = Size(1080f, 2400f) // 360dp wide

        // Landscape 2:1 cached ratio -> 360x180dp
        val landscape =
            computeCachedMarkdownImagePlaceholderSize(
                density = density,
                containerSize = container,
                cachedAspectRatio = 2f,
            )!!
        assertEquals(360f, landscape.width, 0.5f)
        assertEquals(180f, landscape.height, 0.5f)

        // Tall portrait 0.5 cached ratio -> capped at 420dp height, width = 210dp
        val portrait =
            computeCachedMarkdownImagePlaceholderSize(
                density = density,
                containerSize = container,
                cachedAspectRatio = 0.5f,
            )!!
        assertEquals(210f, portrait.width, 0.5f)
        assertEquals(420f, portrait.height, 0.5f)

        // Width-only hint with cached aspect ratio -> 200x100dp
        val widthHint =
            computeCachedMarkdownImagePlaceholderSize(
                density = density,
                containerSize = container,
                sizeHint = MarkdownImageSizeHint(widthDp = 200),
                cachedAspectRatio = 2f,
            )!!
        assertEquals(200f, widthHint.width, 0.5f)
        assertEquals(100f, widthHint.height, 0.5f)

        // Badge preserves compact height even with cached aspect ratio
        val badge =
            computeCachedMarkdownImagePlaceholderSize(
                density = density,
                containerSize = container,
                isLikelyBadge = true,
                cachedAspectRatio = 5f,
            )!!
        assertEquals(100f, badge.width, 0.5f)
        assertEquals(20f, badge.height, 0.5f)

        // Uncached image falls back to 240x96dp via computeMarkdownImagePlaceholderSize
        val uncached =
            computeMarkdownImagePlaceholderSize(
                density = density,
                containerSize = container,
                intrinsicImageSize = Size.Unspecified,
            )
        assertEquals(240f, uncached.width, 0.5f)
        assertEquals(96f, uncached.height, 0.5f)
    }

    @Test
    fun `SafeCoil3ImageTransformer placeholderConfig reads cached aspect ratio`() {
        val url = "https://example.com/inline-chart.png"
        recordCachedImageAspectRatio(url, 1.5f)

        val config =
            SafeCoil3ImageTransformer.placeholderConfig(
                link = url,
                density = Density(density = 2f),
                containerSize = Size(720f, 1600f), // 360dp wide
                imageWidth = ImageWidth.MAX_WIDTH,
                imageSize = Size.Unspecified,
                imageSizeChanged = null,
            )
        assertEquals(360f, config.size.width, 0.5f)
        assertEquals(240f, config.size.height, 0.5f)
    }
}
