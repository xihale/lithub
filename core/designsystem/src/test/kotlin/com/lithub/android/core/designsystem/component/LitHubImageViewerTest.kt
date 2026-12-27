package com.lithub.android.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LitHubImageViewerTest {
    @Test
    fun `isImageFilePath recognizes raster and svg extensions ignoring query and fragment`() {
        assertTrue(isImageFilePath("docs/screenshot.png"))
        assertTrue(isImageFilePath("assets/LOGO.SVG"))
        assertTrue(isImageFilePath("img/demo.webp?raw=true#gh-dark-mode-only"))
        assertTrue(isImageFilePath("photo.jpeg"))
        assertTrue(isImageFilePath("anim.gif"))
        assertFalse(isImageFilePath("README.md"))
        assertFalse(isImageFilePath("src/Main.kt"))
        assertFalse(isImageFilePath("Makefile"))
    }

    @Test
    fun `isSvgFilePath and isMarkdownFilePath match expected extensions`() {
        assertTrue(isSvgFilePath("diagram.svg"))
        assertTrue(isSvgFilePath("icons/logo.SVG?v=2"))
        assertFalse(isSvgFilePath("diagram.png"))

        assertTrue(isMarkdownFilePath("README.md"))
        assertTrue(isMarkdownFilePath("docs/CHANGELOG.markdown"))
        assertFalse(isMarkdownFilePath("docs/README.txt"))
    }

    @Test
    fun `isLikelyImageUrl matches direct image URLs and GitHub image CDN hosts`() {
        assertTrue(isLikelyImageUrl("https://raw.githubusercontent.com/org/repo/main/docs/preview.png"))
        assertTrue(isLikelyImageUrl("https://example.com/banner.webp?width=800"))
        assertTrue(isLikelyImageUrl("https://avatars.githubusercontent.com/u/12345?v=4"))
        assertTrue(isLikelyImageUrl("https://user-images.githubusercontent.com/1/2"))
        assertTrue(isLikelyImageUrl("https://camo.githubusercontent.com/abcdef123456"))

        assertFalse(isLikelyImageUrl("https://github.com/org/repo"))
        assertFalse(isLikelyImageUrl("https://github.com/org/repo/issues/42"))
        assertFalse(isLikelyImageUrl("javascript:alert(1)"))
        assertFalse(isLikelyImageUrl("mailto:test@example.com"))
    }

    @Test
    fun `resolveGitHubBlobToRawImageUrl converts blob image URLs to raw URLs`() {
        assertEquals(
            "https://raw.githubusercontent.com/square/okhttp/master/docs/arch.png",
            resolveGitHubBlobToRawImageUrl("https://github.com/square/okhttp/blob/master/docs/arch.png"),
        )
        assertEquals(
            "https://raw.githubusercontent.com/org/repo/main/assets/logo.svg",
            resolveGitHubBlobToRawImageUrl("https://www.github.com/org/repo/blob/main/assets/logo.svg?raw=true"),
        )
        assertNull(resolveGitHubBlobToRawImageUrl("https://github.com/org/repo/blob/main/README.md"))
        assertNull(resolveGitHubBlobToRawImageUrl("https://example.com/org/repo/blob/main/a.png"))
    }

    @Test
    fun `resolveGitHubBlobToRawImageUrl supports configured GHES host and rejects untrusted hosts`() {
        val ghes = "https://git.corp.example:8443/"
        assertEquals(
            "https://git.corp.example:8443/acme/service/raw/main/docs/arch.png",
            resolveGitHubBlobToRawImageUrl(
                url = "https://git.corp.example:8443/acme/service/blob/main/docs/arch.png?raw=true",
                webBaseUrl = ghes,
            ),
        )
        assertEquals(
            "https://raw.githubusercontent.com/org/repo/main/logo.png",
            resolveGitHubBlobToRawImageUrl(
                url = "https://github.com/org/repo/blob/main/logo.png",
                webBaseUrl = ghes,
            ),
        )
        assertNull(
            resolveGitHubBlobToRawImageUrl(
                url = "https://evil.example/acme/service/blob/main/docs/arch.png",
                webBaseUrl = ghes,
            ),
        )
        assertNull(
            resolveGitHubBlobToRawImageUrl(
                url = "https://git.corp.example/acme/service/blob/main/docs/arch.png",
                webBaseUrl = ghes,
            ),
        )
    }

    @Test
    fun `extractMediaTitleFromUrl decodes filename cleanly`() {
        assertEquals(
            "app screenshot.png",
            extractMediaTitleFromUrl("https://raw.githubusercontent.com/a/b/main/app%20screenshot.png?raw=true"),
        )
        assertEquals(
            "logo.svg",
            extractMediaTitleFromUrl("https://example.com/assets/logo.svg#gh-dark-mode-only"),
        )
    }

    @Test
    fun `upgradeAvatarUrlForPreview bumps small size query parameters`() {
        assertEquals(
            "https://github.com/octocat.png?size=512",
            upgradeAvatarUrlForPreview("https://github.com/octocat.png?size=128"),
        )
        assertEquals(
            "https://avatars.githubusercontent.com/u/1?v=4&s=512",
            upgradeAvatarUrlForPreview("https://avatars.githubusercontent.com/u/1?v=4&s=64"),
        )
        assertEquals(
            "https://avatars.githubusercontent.com/u/1?v=4",
            upgradeAvatarUrlForPreview("https://avatars.githubusercontent.com/u/1?v=4"),
        )
    }

    @Test
    fun `createMarkdownUriHandler intercepts image links when onImagePreview is provided`() {
        val openedLinks = mutableListOf<String>()
        val openedUsers = mutableListOf<String>()
        val previewed = mutableListOf<MediaPreviewRequest>()
        val fallback =
            object : UriHandler {
                override fun openUri(uri: String) {
                    openedLinks += "fallback:$uri"
                }
            }

        val handler =
            createMarkdownUriHandler(
                onLinkClick = { openedLinks += it },
                onUserClick = { openedUsers += it },
                fallbackUriHandler = fallback,
                onImagePreview = { previewed += it },
            )

        handler.openUri("https://example.com/demo.png")
        handler.openUri("https://github.com/org/repo/blob/main/docs/flow.svg")
        handler.openUri("https://github.com/org/repo/issues/12")
        handler.openUri("lithub-user://octocat")

        assertEquals(2, previewed.size)
        assertEquals("https://example.com/demo.png", previewed[0].imageUrl)
        assertEquals("https://raw.githubusercontent.com/org/repo/main/docs/flow.svg", previewed[1].imageUrl)
        assertEquals("https://github.com/org/repo/blob/main/docs/flow.svg", previewed[1].sourceUrl)
        assertEquals(listOf("https://github.com/org/repo/issues/12"), openedLinks)
        assertEquals(listOf("octocat"), openedUsers)
    }

    @Test
    fun `computePanBounds and clampPanOffset keep zoomed image within container edges`() {
        val size = IntSize(width = 1000, height = 2000)
        assertEquals(Offset.Zero, computePanBounds(scale = 1f, containerSize = size))
        assertEquals(Offset.Zero, clampPanOffset(Offset(100f, -200f), scale = 1f, containerSize = size))

        assertEquals(Offset(500f, 1000f), computePanBounds(scale = 2f, containerSize = size))
        assertEquals(
            Offset(500f, -1000f),
            clampPanOffset(Offset(900f, -1500f), scale = 2f, containerSize = size),
        )
        assertEquals(
            Offset(-120f, 340f),
            clampPanOffset(Offset(-120f, 340f), scale = 2f, containerSize = size),
        )
    }
}
