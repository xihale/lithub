package com.lithub.android.navigation

import androidx.navigation3.runtime.NavKey
import com.lithub.android.core.model.SearchScope
import com.lithub.android.shareableGitHubUrlFor
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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

    @Test
    fun diffReviewRoutePreservesTargetReviewCommentIdAcrossSerialization() {
        val route =
            LitHubRoute.DiffReview(
                repoFullName = "xihale/lithub",
                number = 42,
                baseSha = "abc1234",
                headSha = "def5678",
                targetReviewCommentId = 555111L,
            )
        val decoded = Json.decodeFromString<LitHubRoute>(Json.encodeToString<LitHubRoute>(route))
        assertEquals(route, decoded)

        val defaultRoute = LitHubRoute.DiffReview(repoFullName = "xihale/lithub", number = 42)
        assertEquals(null, defaultRoute.targetReviewCommentId)
        val decodedDefault = Json.decodeFromString<LitHubRoute>(Json.encodeToString<LitHubRoute>(defaultRoute))
        assertEquals(defaultRoute, decodedDefault)
    }

    @Test
    fun commitDetailRoutePreservesTargetCommentIdAcrossSerialization() {
        val withAnchor =
            LitHubRoute.CommitDetail(
                owner = "xihale",
                repo = "lithub",
                sha = "deadbeef1234",
                targetCommentId = 987654L,
            )
        val decodedWithAnchor = Json.decodeFromString<LitHubRoute>(Json.encodeToString<LitHubRoute>(withAnchor))
        assertEquals(withAnchor, decodedWithAnchor)

        val withoutAnchor = LitHubRoute.CommitDetail(owner = "xihale", repo = "lithub", sha = "deadbeef1234")
        assertEquals(null, withoutAnchor.targetCommentId)
        val decodedWithoutAnchor = Json.decodeFromString<LitHubRoute>(Json.encodeToString<LitHubRoute>(withoutAnchor))
        assertEquals(withoutAnchor, decodedWithoutAnchor)

        val legacyCommitDetailJson =
            """{"type":"com.lithub.android.navigation.LitHubRoute.CommitDetail",""" +
                """"owner":"xihale","repo":"lithub","sha":"deadbeef1234"}"""
        assertEquals(withoutAnchor, Json.decodeFromString<LitHubRoute>(legacyCommitDetailJson))
    }

    @Test
    fun workflowActionsAndIssuesRoutesPreserveSerializationDefaults() {
        val legacyWorkflowRunJson =
            """{"type":"com.lithub.android.navigation.LitHubRoute.WorkflowRunDetail",""" +
                """"owner":"xihale","repo":"lithub","runId":123456}"""
        assertEquals(
            LitHubRoute.WorkflowRunDetail(
                owner = "xihale",
                repo = "lithub",
                runId = 123456L,
                jobId = null,
                attemptNumber = null,
            ),
            Json.decodeFromString<LitHubRoute>(legacyWorkflowRunJson),
        )

        val legacySecurityJson =
            """{"type":"com.lithub.android.navigation.LitHubRoute.RepoSecurity",""" +
                """"owner":"xihale","repo":"lithub"}"""
        assertEquals(
            LitHubRoute.RepoSecurity(owner = "xihale", repo = "lithub", alertNumber = null),
            Json.decodeFromString<LitHubRoute>(legacySecurityJson),
        )

        val legacyActionsJson =
            """{"type":"com.lithub.android.navigation.LitHubRoute.RepoActions",""" +
                """"owner":"xihale","repo":"lithub"}"""
        assertEquals(
            LitHubRoute.RepoActions(owner = "xihale", repo = "lithub", workflowFile = null),
            Json.decodeFromString<LitHubRoute>(legacyActionsJson),
        )

        val legacyIssuesJson =
            """{"type":"com.lithub.android.navigation.LitHubRoute.RepoIssues",""" +
                """"owner":"xihale","repo":"lithub"}"""
        assertEquals(
            LitHubRoute.RepoIssues(
                owner = "xihale",
                repo = "lithub",
                openComposer = false,
                preferChooser = false,
                initialTitle = null,
                initialBody = null,
                initialLabels = emptyList(),
                initialTemplate = null,
                initialAssignees = emptyList(),
                initialMilestone = null,
            ),
            Json.decodeFromString<LitHubRoute>(legacyIssuesJson),
        )
    }

    @Test
    fun shareableRepoIssuesUrlEncodesTemplateAssigneesAndMilestone() {
        val route =
            LitHubRoute.RepoIssues(
                owner = "xihale",
                repo = "lithub",
                openComposer = true,
                initialTitle = "Crash on launch",
                initialBody = "Stack trace",
                initialLabels = listOf("bug", "help wanted"),
                initialTemplate = "bug_report.yml",
                initialAssignees = listOf("@alice", "bob", "alice"),
                initialMilestone = "v2.0 beta",
            )
        assertEquals(
            "https://github.com/xihale/lithub/issues/new" +
                "?template=bug_report.yml" +
                "&title=Crash%20on%20launch" +
                "&body=Stack%20trace" +
                "&labels=bug,help%20wanted" +
                "&assignees=alice,bob" +
                "&milestone=v2.0%20beta",
            shareableGitHubUrlFor(route),
        )
    }

    @Test
    fun shareableGitHubUrlForRoundTripsEverySupportedRouteThroughDeepLinkParser() {
        val routes = shareableRoutesForRoundTrip()
        for (route in routes) {
            val url = shareableGitHubUrlFor(route)
            assertNotNull("Expected non-null shareable URL for $route", url)
            assertEquals(
                "Expected $url to parse back to $route",
                route,
                GitHubDeepLinkParser.parse(url),
            )
        }
    }

    private fun shareableRoutesForRoundTrip(): List<LitHubRoute> =
        coreShareableRoutesForRoundTrip() +
            deepLinkShareableRoutesForRoundTrip() +
            searchShareableRoutesForRoundTrip()

    private fun coreShareableRoutesForRoundTrip(): List<LitHubRoute> =
        listOf(
            LitHubRoute.Repo(owner = "xihale", name = "lithub"),
            LitHubRoute.PrDetail(repoFullName = "xihale/lithub", number = 42),
            LitHubRoute.PrDetail(
                repoFullName = "xihale/lithub",
                number = 42,
                initialSection = PrInitialSection.COMMITS,
            ),
            LitHubRoute.PrDetail(
                repoFullName = "xihale/lithub",
                number = 42,
                initialSection = PrInitialSection.CHECKS,
            ),
            LitHubRoute.DiffReview(repoFullName = "xihale/lithub", number = 42),
            LitHubRoute.DiffReview(
                repoFullName = "xihale/lithub",
                number = 42,
                baseSha = "abc1234",
                headSha = "def5678",
            ),
            LitHubRoute.DiffReview(
                repoFullName = "xihale/lithub",
                number = 42,
                targetFileHash = "a1b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcdef0",
            ),
            LitHubRoute.DiffReview(
                repoFullName = "xihale/lithub",
                number = 42,
                targetFileHash = "a1b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcdef0",
                targetDiffSide = "RIGHT",
                targetStartLine = 42,
            ),
            LitHubRoute.DiffReview(
                repoFullName = "xihale/lithub",
                number = 42,
                baseSha = "abc1234",
                headSha = "def5678",
                targetFileHash = "0123456789abcdef0123456789abcdef",
                targetDiffSide = "LEFT",
                targetStartLine = 10,
                targetEndLine = 20,
            ),
            IssueDetailRoute(owner = "xihale", repo = "lithub", number = 7),
            GistDetailRoute(gistId = "6cad326836d38bd3a7ae", owner = "octocat"),
            GistDetailRoute(gistId = "6cad326836d38bd3a7ae"),
            UserProfileRoute(username = "octocat"),
            LitHubRoute.CommitDetail(owner = "xihale", repo = "lithub", sha = "deadbeef1234"),
            LitHubRoute.CodeViewer(
                owner = "xihale",
                repo = "lithub",
                ref = "main",
                path = "src/App.kt",
                startLine = 10,
                endLine = 20,
            ),
            LitHubRoute.CodeBrowser(owner = "xihale", repo = "lithub", ref = "main"),
            LitHubRoute.CodeBrowser(owner = "xihale", repo = "lithub", ref = "main", path = "core/model"),
            LitHubRoute.RepoPullRequests(owner = "xihale", repo = "lithub"),
            LitHubRoute.RepoPullRequests(
                owner = "xihale",
                repo = "lithub",
                initialQuery = """is:merged label:"release blocker" author:octocat""",
            ),
            LitHubRoute.RepoCompare(owner = "xihale", repo = "lithub"),
            LitHubRoute.RepoCompare(owner = "xihale", repo = "lithub", head = "feature/auth"),
            LitHubRoute.RepoCompare(owner = "xihale", repo = "lithub", base = "v1.0.0", head = "feature/auth"),
            LitHubRoute.RepoCommits(owner = "xihale", repo = "lithub"),
            LitHubRoute.RepoCommits(owner = "xihale", repo = "lithub", branch = "feature/auth"),
            LitHubRoute.RepoDiscussions(owner = "xihale", repo = "lithub"),
            LitHubRoute.RepoDiscussions(owner = "xihale", repo = "lithub", discussionNumber = 42),
            LitHubRoute.RepoReleases(owner = "xihale", repo = "lithub"),
            LitHubRoute.RepoReleases(owner = "xihale", repo = "lithub", selectLatest = true),
            LitHubRoute.RepoReleases(owner = "xihale", repo = "lithub", tag = "v1.2.3"),
            LitHubRoute.RepoSecurity(owner = "xihale", repo = "lithub"),
            LitHubRoute.RepoSecurity(owner = "xihale", repo = "lithub", alertNumber = 42),
            LitHubRoute.RepoSettings(owner = "xihale", repo = "lithub"),
            LitHubRoute.RepoForks(owner = "xihale", repo = "lithub"),
            LitHubRoute.RepoPeople(owner = "xihale", repo = "lithub", initialTab = 0),
            LitHubRoute.RepoPeople(owner = "xihale", repo = "lithub", initialTab = 1),
        )

    private fun deepLinkShareableRoutesForRoundTrip(): List<LitHubRoute> =
        listOf(
            LitHubRoute.WorkflowRunDetail(owner = "xihale", repo = "lithub", runId = 123456L),
            LitHubRoute.WorkflowRunDetail(owner = "xihale", repo = "lithub", runId = 123456L, jobId = 67890L),
            LitHubRoute.WorkflowRunDetail(
                owner = "xihale",
                repo = "lithub",
                runId = 123456L,
                attemptNumber = 2,
            ),
            LitHubRoute.WorkflowRunDetail(
                owner = "xihale",
                repo = "lithub",
                runId = 123456L,
                jobId = 67890L,
                attemptNumber = 2,
            ),
            LitHubRoute.RepoActions(owner = "xihale", repo = "lithub"),
            LitHubRoute.RepoActions(owner = "xihale", repo = "lithub", workflowFile = "ci.yml"),
            LitHubRoute.CommitDetail(
                owner = "xihale",
                repo = "lithub",
                sha = "deadbeef1234",
                targetCommentId = 987654L,
            ),
            LitHubRoute.RepoDiscussions(
                owner = "xihale",
                repo = "lithub",
                discussionNumber = 42,
                targetCommentId = 998877L,
            ),
            LitHubRoute.RepoDiscussions(owner = "xihale", repo = "lithub", categorySlug = "q-a"),
            LitHubRoute.RepoDiscussions(
                owner = "xihale",
                repo = "lithub",
                categorySlug = "ideas",
                openComposer = true,
                initialTitle = "RFC",
                initialBody = "Proposal body",
            ),
            LitHubRoute.RepoIssues(owner = "xihale", repo = "lithub"),
            LitHubRoute.RepoIssues(
                owner = "xihale",
                repo = "lithub",
                initialQuery = """is:closed label:bug sort:comments-desc crash""",
            ),
            LitHubRoute.RepoIssues(owner = "xihale", repo = "lithub", openComposer = true),
            LitHubRoute.RepoIssues(owner = "xihale", repo = "lithub", openComposer = true, preferChooser = true),
            LitHubRoute.RepoIssues(
                owner = "xihale",
                repo = "lithub",
                openComposer = true,
                initialTitle = "Bug report",
                initialBody = "Steps to reproduce",
                initialLabels = listOf("bug", "help wanted"),
                initialTemplate = "bug_report.yml",
                initialAssignees = listOf("alice", "bob"),
                initialMilestone = "v2.0",
            ),
        )

    private fun searchShareableRoutesForRoundTrip(): List<LitHubRoute> =
        listOf(
            LitHubRoute.Search(query = null),
            LitHubRoute.Search(query = null, scope = SearchScope.CODE),
            LitHubRoute.Search(query = "topic:kotlin"),
            LitHubRoute.Search(query = "compose navigation3 c++"),
            LitHubRoute.Search(query = "kotlin", scope = SearchScope.REPOSITORIES),
            LitHubRoute.Search(query = "octocat", scope = SearchScope.USERS),
            LitHubRoute.Search(query = "crash", scope = SearchScope.ISSUES),
            LitHubRoute.Search(query = "deep link", scope = SearchScope.PULL_REQUESTS),
            LitHubRoute.Search(query = "SearchScope", scope = SearchScope.CODE),
            LitHubRoute.Search(query = "fix", scope = SearchScope.COMMITS),
        )
}
