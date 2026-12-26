package com.lithub.android.navigation

import androidx.navigation3.runtime.NavKey
import com.lithub.android.shareableGitHubUrlFor
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LitHubRoutesTest {
    @Test
    fun settingsAndSavedRepliesRoutesAreSerializableNavKeys() {
        val settings: NavKey = LitHubRoute.Settings
        val savedReplies: NavKey = LitHubRoute.SavedReplies

        assertTrue(settings is LitHubRoute)
        assertTrue(savedReplies is LitHubRoute)

        val encodedSettings = Json.encodeToString<LitHubRoute>(LitHubRoute.Settings)
        val decodedSettings = Json.decodeFromString<LitHubRoute>(encodedSettings)
        assertEquals(LitHubRoute.Settings, decodedSettings)

        val encodedSavedReplies = Json.encodeToString<LitHubRoute>(LitHubRoute.SavedReplies)
        val decodedSavedReplies = Json.decodeFromString<LitHubRoute>(encodedSavedReplies)
        assertEquals(LitHubRoute.SavedReplies, decodedSavedReplies)
    }

    @Test
    fun repoCompareRouteIsSerializableNavKey() {
        val compareRoute =
            LitHubRoute.RepoCompare(
                owner = "xihale",
                repo = "lithub",
                base = "v1.0.0",
                head = "feature/auth",
            )
        val navKey: NavKey = compareRoute
        assertTrue(navKey is LitHubRoute)

        val encoded = Json.encodeToString<LitHubRoute>(compareRoute)
        val decoded = Json.decodeFromString<LitHubRoute>(encoded)
        assertEquals(compareRoute, decoded)
    }

    @Test
    fun codeViewerAndCodeBrowserPreserveRefAndPathAcrossSerialization() {
        val viewer =
            LitHubRoute.CodeViewer(
                owner = "xihale",
                repo = "lithub",
                ref = "feature",
                path = "nav/src/App.kt",
                startLine = 10,
                endLine = 20,
                refAndPath = "feature/nav/src/App.kt",
            )
        val decodedViewer = Json.decodeFromString<LitHubRoute>(Json.encodeToString<LitHubRoute>(viewer))
        assertEquals(viewer, decodedViewer)

        val browser =
            LitHubRoute.CodeBrowser(
                owner = "xihale",
                repo = "lithub",
                ref = "feature",
                path = "nav/docs",
                refAndPath = "feature/nav/docs",
            )
        val decodedBrowser = Json.decodeFromString<LitHubRoute>(Json.encodeToString<LitHubRoute>(browser))
        assertEquals(browser, decodedBrowser)
    }

    @Test
    fun shareableGitHubUrlForPercentEncodesRefsPathsAndTagsWithoutDoubleEncodingSlashes() {
        assertEquals(
            "https://github.com/xihale/lithub/blob/feature/nav%20%231/docs/design%20spec%20%232%3F100%25.md#L10-L20",
            shareableGitHubUrlFor(
                LitHubRoute.CodeViewer(
                    owner = "xihale",
                    repo = "lithub",
                    ref = "feature/nav #1",
                    path = "docs/design spec #2?100%.md",
                    startLine = 10,
                    endLine = 20,
                ),
            ),
        )
        assertEquals(
            "https://github.com/xihale/lithub/tree/feature/my%20branch/docs/dir%20%231",
            shareableGitHubUrlFor(
                LitHubRoute.CodeBrowser(
                    owner = "xihale",
                    repo = "lithub",
                    ref = "feature/my branch",
                    path = "docs/dir #1",
                ),
            ),
        )
        assertEquals(
            "https://github.com/xihale/lithub/releases/tag/release/v1.0%20%232%3F100%25",
            shareableGitHubUrlFor(
                LitHubRoute.RepoReleases(
                    owner = "xihale",
                    repo = "lithub",
                    tag = "release/v1.0 #2?100%",
                ),
            ),
        )
    }

    @Test
    fun repoDiscussionsRouteSupportsOptionalDiscussionNumber() {
        val listRoute = LitHubRoute.RepoDiscussions(owner = "xihale", repo = "lithub")
        assertEquals(null, listRoute.discussionNumber)

        val encodedList = Json.encodeToString<LitHubRoute>(listRoute)
        val decodedList = Json.decodeFromString<LitHubRoute>(encodedList)
        assertEquals(listRoute, decodedList)

        val detailRoute = LitHubRoute.RepoDiscussions(owner = "xihale", repo = "lithub", discussionNumber = 42)
        val encodedDetail = Json.encodeToString<LitHubRoute>(detailRoute)
        val decodedDetail = Json.decodeFromString<LitHubRoute>(encodedDetail)
        assertEquals(detailRoute, decodedDetail)
    }

    @Test
    fun gistDetailRouteIsSerializableAndBuildsShareableGistUrls() {
        val withOwner = GistDetailRoute(gistId = "6cad326836d38bd3a7ae", owner = "octocat")
        val decodedWithOwner = Json.decodeFromString<LitHubRoute>(Json.encodeToString<LitHubRoute>(withOwner))
        assertEquals(withOwner, decodedWithOwner)
        assertEquals(
            "https://gist.github.com/octocat/6cad326836d38bd3a7ae",
            shareableGitHubUrlFor(withOwner),
        )

        val ownerless = GistDetailRoute(gistId = "6cad326836d38bd3a7ae")
        val decodedOwnerless = Json.decodeFromString<LitHubRoute>(Json.encodeToString<LitHubRoute>(ownerless))
        assertEquals(ownerless, decodedOwnerless)
        assertEquals(
            "https://gist.github.com/6cad326836d38bd3a7ae",
            shareableGitHubUrlFor(ownerless),
        )
    }
}
