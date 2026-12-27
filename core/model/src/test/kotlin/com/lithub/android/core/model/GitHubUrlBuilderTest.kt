package com.lithub.android.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class GitHubUrlBuilderTest {
    @Test
    fun `encodePathSegments encodes spaces, hash, question mark, and percent without encoding slashes`() {
        assertEquals(
            "docs/design%20spec%20%232%3F.md",
            GitHubUrlBuilder.encodePathSegments("docs/design spec #2?.md"),
        )
        assertEquals(
            "feature/100%25%20done/file.kt",
            GitHubUrlBuilder.encodePathSegments("feature/100% done/file.kt"),
        )
        assertEquals(
            "v1.0.0-beta_1~rc/path",
            GitHubUrlBuilder.encodePathSegments("v1.0.0-beta_1~rc/path"),
        )
    }

    @Test
    fun `blobUrl encodes ref and path segments and preserves line anchors`() {
        assertEquals(
            "https://github.com/xihale/lithub/blob/feature/nav%20%231/docs/design%20spec%20%232.md#L10-L20",
            GitHubUrlBuilder.blobUrl(
                owner = "xihale",
                repo = "lithub",
                ref = "feature/nav #1",
                path = "docs/design spec #2.md",
                startLine = 10,
                endLine = 20,
            ),
        )
        assertEquals(
            "https://github.com/xihale/lithub/blob/HEAD/README.md#L5",
            GitHubUrlBuilder.blobUrl(
                owner = "xihale",
                repo = "lithub",
                ref = "",
                path = "README.md",
                startLine = 5,
                endLine = 5,
            ),
        )
    }

    @Test
    fun `treeUrl encodes slash-containing refs and nested paths`() {
        assertEquals(
            "https://github.com/xihale/lithub/tree/feature/my%20branch/docs/api%20%3Fv2",
            GitHubUrlBuilder.treeUrl(
                owner = "xihale",
                repo = "lithub",
                ref = "feature/my branch",
                path = "docs/api ?v2",
            ),
        )
        assertEquals(
            "https://github.com/xihale/lithub/tree/feature/nav",
            GitHubUrlBuilder.treeUrl(
                owner = "xihale",
                repo = "lithub",
                ref = "feature/nav",
            ),
        )
        assertEquals(
            "https://github.com/xihale/lithub",
            GitHubUrlBuilder.treeUrl(
                owner = "xihale",
                repo = "lithub",
                ref = "",
            ),
        )
    }

    @Test
    fun `releaseTagUrl encodes special characters without double-encoding slashes`() {
        assertEquals(
            "https://github.com/xihale/lithub/releases/tag/release/2026%20%231%3F100%25",
            GitHubUrlBuilder.releaseTagUrl(
                owner = "xihale",
                repo = "lithub",
                tag = "release/2026 #1?100%",
            ),
        )
    }

    @Test
    fun `rawBaseUrl and blobBaseUrl encode slash refs and parent directories`() {
        assertEquals(
            "https://raw.githubusercontent.com/xihale/lithub/feature/nav%20%231/docs/my%20guides/",
            GitHubUrlBuilder.rawBaseUrl(
                owner = "xihale",
                repo = "lithub",
                ref = "feature/nav #1",
                directory = "docs/my guides",
            ),
        )
        assertEquals(
            "https://github.com/xihale/lithub/blob/feature/nav%20%231/",
            GitHubUrlBuilder.blobBaseUrl(
                owner = "xihale",
                repo = "lithub",
                ref = "feature/nav #1",
            ),
        )
    }

    @Test
    fun `rawFileUrl encodes special characters, non-ASCII bytes, slash refs, and defaults blank ref to HEAD`() {
        assertEquals(
            "https://raw.githubusercontent.com/xihale/lithub/feature/nav%20%231/" +
                "docs/design%20spec%20%232%3F100%25%20%E4%B8%AD%E6%96%87.png",
            GitHubUrlBuilder.rawFileUrl(
                owner = "xihale",
                repo = "lithub",
                ref = "feature/nav #1",
                path = "/docs/design spec #2?100% 中文.png",
            ),
        )
        assertEquals(
            "https://raw.githubusercontent.com/xihale/lithub/HEAD/assets/logo.svg",
            GitHubUrlBuilder.rawFileUrl(
                owner = "xihale",
                repo = "lithub",
                ref = "   ",
                path = "assets/logo.svg",
            ),
        )
        assertEquals(
            "https://raw.githubusercontent.com/xihale/lithub/main",
            GitHubUrlBuilder.rawFileUrl(
                owner = "xihale",
                repo = "lithub",
                ref = "main",
                path = "",
            ),
        )
    }

    @Test
    fun `blobBaseUrlOrNull builds encoded base url and rejects malformed repoFullName`() {
        assertEquals(
            "https://github.com/xihale/lithub/blob/HEAD/",
            GitHubUrlBuilder.blobBaseUrlOrNull("xihale/lithub"),
        )
        assertEquals(
            "https://github.com/xihale/lithub/blob/release/v1%20%232/",
            GitHubUrlBuilder.blobBaseUrlOrNull("xihale/lithub", ref = "release/v1 #2"),
        )
        assertEquals(
            "https://github.com/xihale/lithub/blob/HEAD/",
            GitHubUrlBuilder.blobBaseUrlOrNull("xihale/lithub", ref = "  "),
        )
        assertEquals(null, GitHubUrlBuilder.blobBaseUrlOrNull(""))
        assertEquals(null, GitHubUrlBuilder.blobBaseUrlOrNull("xihale"))
        assertEquals(null, GitHubUrlBuilder.blobBaseUrlOrNull("xihale/"))
        assertEquals(null, GitHubUrlBuilder.blobBaseUrlOrNull("/lithub"))
        assertEquals(null, GitHubUrlBuilder.blobBaseUrlOrNull("xihale/lithub/extra"))
    }
}
