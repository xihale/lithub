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
    fun `commitsUrlFromTail encodes tail segments and honors custom GHES webBaseUrl`() {
        assertEquals(
            "https://github.com/xihale/lithub/commits",
            GitHubUrlBuilder.commitsUrlFromTail(
                owner = "xihale",
                repo = "lithub",
            ),
        )
        assertEquals(
            "https://github.com/xihale/lithub/commits/main/README.md",
            GitHubUrlBuilder.commitsUrlFromTail(
                owner = "xihale",
                repo = "lithub",
                refAndPath = "main/README.md",
            ),
        )
        assertEquals(
            "https://github.com/xihale/lithub/commits/feature/nav%20%231/docs/design%20spec%20%232.md",
            GitHubUrlBuilder.commitsUrlFromTail(
                owner = "xihale",
                repo = "lithub",
                refAndPath = "feature/nav #1/docs/design spec #2.md",
            ),
        )
        assertEquals(
            "https://git.corp.example:8443/acme/service/commits/feature/auth/src/App.kt",
            GitHubUrlBuilder.commitsUrlFromTail(
                owner = "acme",
                repo = "service",
                refAndPath = "feature/auth/src/App.kt",
                webBaseUrl = "https://git.corp.example:8443/",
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
    fun `workflowRunUrl builds canonical GitHub and GHES URLs with optional attempt, job, and segment encoding`() {
        assertEquals(
            "https://github.com/xihale/lithub/actions/runs/123456",
            GitHubUrlBuilder.workflowRunUrl(
                owner = "xihale",
                repo = "lithub",
                runId = 123456L,
            ),
        )
        assertEquals(
            "https://github.com/xihale/lithub/actions/runs/123456/attempts/2",
            GitHubUrlBuilder.workflowRunUrl(
                owner = "xihale",
                repo = "lithub",
                runId = 123456L,
                attemptNumber = 2,
            ),
        )
        assertEquals(
            "https://github.com/xihale/lithub/actions/runs/123456/job/987654",
            GitHubUrlBuilder.workflowRunUrl(
                owner = "xihale",
                repo = "lithub",
                runId = 123456L,
                jobId = 987654L,
            ),
        )
        assertEquals(
            "https://git.corp.example:8443/acme%20org/my%20repo%231/actions/runs/42/attempts/3/job/99",
            GitHubUrlBuilder.workflowRunUrl(
                owner = "acme org",
                repo = "my repo#1",
                runId = 42L,
                attemptNumber = 3,
                jobId = 99L,
                webBaseUrl = "https://git.corp.example:8443/",
            ),
        )
        // Non-positive attemptNumber and jobId are omitted.
        assertEquals(
            "https://github.com/xihale/lithub/actions/runs/123456",
            GitHubUrlBuilder.workflowRunUrl(
                owner = "xihale",
                repo = "lithub",
                runId = 123456L,
                attemptNumber = 0,
                jobId = -5L,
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
    fun `enterprise webBaseUrl builds GHES repo, blob, tree, release, raw, user, and gist URLs`() {
        val ghes = "https://git.corp.example:8443/"
        assertEquals(
            "https://git.corp.example:8443/acme/service",
            GitHubUrlBuilder.repoUrl("acme", "service", ghes),
        )
        assertEquals(
            "https://git.corp.example:8443/acme/service/blob/main/src/App.kt#L12",
            GitHubUrlBuilder.blobUrl("acme", "service", "main", "src/App.kt", startLine = 12, webBaseUrl = ghes),
        )
        assertEquals(
            "https://git.corp.example:8443/acme/service/tree/main/docs",
            GitHubUrlBuilder.treeUrl("acme", "service", "main", "docs", webBaseUrl = ghes),
        )
        assertEquals(
            "https://git.corp.example:8443/acme/service/releases/tag/v1.0.0",
            GitHubUrlBuilder.releaseTagUrl("acme", "service", "v1.0.0", webBaseUrl = ghes),
        )
        assertEquals(
            "https://git.corp.example:8443/acme/service/raw/main/docs/",
            GitHubUrlBuilder.rawBaseUrl("acme", "service", "main", "docs", webBaseUrl = ghes),
        )
        assertEquals(
            "https://git.corp.example:8443/acme/service/blob/main/docs/",
            GitHubUrlBuilder.blobBaseUrl("acme", "service", "main", "docs", webBaseUrl = ghes),
        )
        assertEquals(
            "https://git.corp.example:8443/octocat",
            GitHubUrlBuilder.userUrl("octocat", ghes),
        )
        assertEquals(
            "https://git.corp.example:8443/gist",
            GitHubUrlBuilder.gistBaseUrl(ghes),
        )
        assertEquals(
            "https://gist.github.com",
            GitHubUrlBuilder.gistBaseUrl("https://github.com/"),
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

    @Test
    fun `normalizeWebBaseUrl trims trailing slashes and rejects unsafe schemes`() {
        assertEquals("https://git.corp.example", GitHubUrlBuilder.normalizeWebBaseUrl("https://git.corp.example///"))
        assertEquals("http://git.local:3000", GitHubUrlBuilder.normalizeWebBaseUrl("http://git.local:3000/"))
        assertEquals("https://github.com", GitHubUrlBuilder.normalizeWebBaseUrl("javascript:alert(1)"))
        assertEquals("https://github.com", GitHubUrlBuilder.normalizeWebBaseUrl("   "))
    }

    @Test
    fun `pullDiffUrl builds files and commit range URLs with GHES support`() {
        val ghes = "https://git.corp.example:8443/"
        assertEquals(
            "https://github.com/xihale/lithub/pull/42/files",
            GitHubUrlBuilder.pullDiffUrl(owner = "xihale", repo = "lithub", prNumber = 42),
        )
        assertEquals(
            "https://github.com/xihale/lithub/pull/42/changes/abc1234..def5678",
            GitHubUrlBuilder.pullDiffUrl(
                owner = "xihale",
                repo = "lithub",
                prNumber = 42,
                baseSha = "abc1234",
                headSha = "def5678",
            ),
        )
        assertEquals(
            "https://github.com/xihale/lithub/pull/42/files",
            GitHubUrlBuilder.pullDiffUrl(
                owner = "xihale",
                repo = "lithub",
                prNumber = 42,
                baseSha = "abc1234",
                headSha = "  ",
            ),
        )
        assertEquals(
            "https://git.corp.example:8443/acme/service/pull/19/changes/base%201..head%232",
            GitHubUrlBuilder.pullDiffUrl(
                owner = "acme",
                repo = "service",
                prNumber = 19,
                baseSha = "base 1",
                headSha = "head#2",
                webBaseUrl = ghes,
            ),
        )
        assertEquals(
            "https://git.corp.example:8443/acme/service/pull/19/files",
            GitHubUrlBuilder.pullDiffUrl(
                repoFullName = "acme/service",
                prNumber = 19,
                webBaseUrl = ghes,
            ),
        )
        assertEquals(
            null,
            GitHubUrlBuilder.pullDiffUrl(repoFullName = "invalid", prNumber = 19),
        )
    }

    @Test
    fun `discussionsUrl builds root, category, detail, and comment anchor URLs with GHES support`() {
        val ghes = "https://git.corp.example:8443/"
        assertEquals(
            "https://github.com/xihale/lithub/discussions",
            GitHubUrlBuilder.discussionsUrl(owner = "xihale", repo = "lithub"),
        )
        assertEquals(
            "https://github.com/xihale/lithub/discussions/categories/q-a",
            GitHubUrlBuilder.discussionsUrl(owner = "xihale", repo = "lithub", categorySlug = "q-a"),
        )
        assertEquals(
            "https://github.com/xihale/lithub/discussions/categories/show%20and%20tell",
            GitHubUrlBuilder.discussionsUrl(owner = "xihale", repo = "lithub", categorySlug = "show and tell"),
        )
        assertEquals(
            "https://github.com/xihale/lithub/discussions/17",
            GitHubUrlBuilder.discussionsUrl(owner = "xihale", repo = "lithub", discussionNumber = 17),
        )
        assertEquals(
            "https://github.com/xihale/lithub/discussions/17#discussioncomment-9001",
            GitHubUrlBuilder.discussionsUrl(
                owner = "xihale",
                repo = "lithub",
                discussionNumber = 17,
                commentId = 9001L,
            ),
        )
        assertEquals(
            "https://git.corp.example:8443/acme/service/discussions/categories/announcements",
            GitHubUrlBuilder.discussionsUrl(
                owner = "acme",
                repo = "service",
                categorySlug = "announcements",
                webBaseUrl = ghes,
            ),
        )
        assertEquals(
            "https://git.corp.example:8443/acme/service/discussions/8#discussioncomment-42",
            GitHubUrlBuilder.discussionsUrl(
                owner = "acme",
                repo = "service",
                categorySlug = "announcements",
                discussionNumber = 8,
                commentId = 42L,
                webBaseUrl = ghes,
            ),
        )
    }

    @Test
    fun `tracked item helpers honor custom GHES webBaseUrl and default to github com`() {
        val prKey = TrackedItemKey(owner = "acme", repo = "service", number = 42, isPullRequest = true)
        val issueKey = TrackedItemKey(owner = "acme", repo = "service", number = 7, isPullRequest = false)
        assertEquals("https://github.com/acme/service/pull/42", prKey.githubUrl)
        assertEquals("https://git.corp.example/acme/service/pull/42", prKey.githubUrl("https://git.corp.example/"))
        assertEquals("https://git.corp.example/acme/service/issues/7", issueKey.githubUrl("https://git.corp.example"))

        val summary =
            TrackedItemSummary(
                owner = "acme",
                repo = "service",
                number = 42,
                title = "Fix build",
                state = "OPEN",
                isPullRequest = true,
            )
        assertEquals(
            "https://git.corp.example/acme/service/pull/42",
            summary.githubUrl("https://git.corp.example/"),
        )
    }

    @Test
    fun `commitUrl encodes segments, falls back to commits on blank sha, and honors GHES`() {
        assertEquals(
            "https://github.com/xihale/lithub/commit/abc1234",
            GitHubUrlBuilder.commitUrl("xihale", "lithub", "abc1234"),
        )
        assertEquals(
            "https://git.corp.example:8443/acme%20org/my%20repo%231/commit/dead%20beef",
            GitHubUrlBuilder.commitUrl(
                owner = "acme org",
                repo = "my repo#1",
                sha = "dead beef",
                webBaseUrl = "https://git.corp.example:8443/",
            ),
        )
        assertEquals(
            "https://github.com/xihale/lithub/commits",
            GitHubUrlBuilder.commitUrl("xihale", "lithub", "   "),
        )
    }

    @Test
    fun `compareUrl encodes refs, handles blank refs, and honors GHES`() {
        assertEquals(
            "https://github.com/xihale/lithub/compare/main...feature/nav%20%231",
            GitHubUrlBuilder.compareUrl(
                owner = "xihale",
                repo = "lithub",
                baseRef = "main",
                headRef = "feature/nav #1",
            ),
        )
        assertEquals(
            "https://github.com/xihale/lithub/compare/feature/nav%20%231",
            GitHubUrlBuilder.compareUrl(
                owner = "xihale",
                repo = "lithub",
                baseRef = "",
                headRef = "feature/nav #1",
            ),
        )
        assertEquals(
            "https://git.corp.example:8443/acme/service/compare",
            GitHubUrlBuilder.compareUrl(
                owner = "acme",
                repo = "service",
                webBaseUrl = "https://git.corp.example:8443/",
            ),
        )
    }

    @Test
    fun `blameUrl encodes ref and path segments, preserves line anchors, and honors GHES`() {
        assertEquals(
            "https://github.com/xihale/lithub/blame/feature/nav%20%231/docs/design%20spec%20%232.md#L10-L20",
            GitHubUrlBuilder.blameUrl(
                owner = "xihale",
                repo = "lithub",
                ref = "feature/nav #1",
                path = "docs/design spec #2.md",
                startLine = 10,
                endLine = 20,
            ),
        )
        assertEquals(
            "https://git.corp.example:8443/acme/service/blame/HEAD/src/App.kt#L5",
            GitHubUrlBuilder.blameUrl(
                owner = "acme",
                repo = "service",
                ref = "",
                path = "src/App.kt",
                startLine = 5,
                endLine = 5,
                webBaseUrl = "https://git.corp.example:8443/",
            ),
        )
    }

    @Test
    fun `actionsUrl encodes segments, honors GHES, and rejects malformed repoFullName`() {
        assertEquals(
            "https://github.com/xihale/lithub/actions",
            GitHubUrlBuilder.actionsUrl("xihale", "lithub"),
        )
        assertEquals(
            "https://git.corp.example:8443/acme%20org/my%20repo%231/actions",
            GitHubUrlBuilder.actionsUrl(
                owner = "acme org",
                repo = "my repo#1",
                webBaseUrl = "https://git.corp.example:8443/",
            ),
        )
        assertEquals(
            "https://git.corp.example:8443/acme/service/actions",
            GitHubUrlBuilder.actionsUrlOrNull("acme/service", webBaseUrl = "https://git.corp.example:8443/"),
        )
        assertEquals(null, GitHubUrlBuilder.actionsUrlOrNull("invalid-repo-name"))
        assertEquals(null, GitHubUrlBuilder.actionsUrlOrNull("acme/"))
    }

    @Test
    fun `gistUrl encodes owner and id, handles optional owner, honors GHES, and rejects blank id`() {
        assertEquals(
            "https://gist.github.com/octocat/abc123",
            GitHubUrlBuilder.gistUrl(gistId = "abc123", ownerLogin = "octocat"),
        )
        assertEquals(
            "https://gist.github.com/abc123",
            GitHubUrlBuilder.gistUrl(gistId = "abc123", ownerLogin = "  "),
        )
        assertEquals(
            "https://git.corp.example:8443/gist/octo%20cat/gist%20%231",
            GitHubUrlBuilder.gistUrl(
                gistId = "gist #1",
                ownerLogin = "octo cat",
                webBaseUrl = "https://git.corp.example:8443/",
            ),
        )
        assertEquals(null, GitHubUrlBuilder.gistUrl(gistId = "   ", ownerLogin = "octocat"))
    }
}
