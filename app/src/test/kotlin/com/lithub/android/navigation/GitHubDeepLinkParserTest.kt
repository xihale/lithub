package com.lithub.android.navigation

import com.lithub.android.core.model.SearchScope
import com.lithub.android.feature.user.UserProfileTab
import com.lithub.android.feature.user.UserSocialSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GitHubDeepLinkParserTest {
    @Test
    fun `parses repo overview with https, http, www, trailing slash, query, and fragment`() {
        val expected = LitHubRoute.Repo(owner = "square", name = "okhttp")
        assertEquals(expected, GitHubDeepLinkParser.parse("https://github.com/square/okhttp"))
        assertEquals(expected, GitHubDeepLinkParser.parse("http://github.com/square/okhttp/"))
        assertEquals(
            expected,
            GitHubDeepLinkParser.parse("https://www.github.com/square/okhttp?tab=readme-ov-file#readme"),
        )
        assertEquals(expected, GitHubDeepLinkParser.parse("  HTTPS://GITHUB.COM/square/okhttp/  "))
    }

    @Test
    fun `parses issue detail and comment anchors`() {
        assertEquals(
            IssueDetailRoute(owner = "JetBrains", repo = "kotlin", number = 42),
            GitHubDeepLinkParser.parse("https://github.com/JetBrains/kotlin/issues/42"),
        )
        assertEquals(
            IssueDetailRoute(owner = "JetBrains", repo = "kotlin", number = 42, targetCommentId = 999L),
            GitHubDeepLinkParser.parse("https://github.com/JetBrains/kotlin/issues/42/#issuecomment-999"),
        )
        assertEquals(
            IssueDetailRoute(owner = "JetBrains", repo = "kotlin", number = 42, targetCommentId = 999L),
            GitHubDeepLinkParser.parse("https://github.com/JetBrains/kotlin/issues/42#issuecomment-999"),
        )
        assertEquals(
            IssueDetailRoute(owner = "JetBrains", repo = "kotlin", number = 42, targetCommentId = 55L),
            GitHubDeepLinkParser.parse("https://github.com/JetBrains/kotlin/issues/42#discussion_r55"),
        )
        assertEquals(
            IssueDetailRoute(owner = "JetBrains", repo = "kotlin", number = 42, targetCommentId = 123L),
            GitHubDeepLinkParser.parse("https://github.com/JetBrains/kotlin/issues/42#ISSUECOMMENT-123"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/JetBrains/kotlin/issues/not-a-number"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/JetBrains/kotlin/issues/0"))
    }

    @Test
    fun `parses pull request detail, comment anchors, and diff review`() {
        assertEquals(
            LitHubRoute.PrDetail(repoFullName = "google/guava", number = 1234),
            GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234"),
        )
        assertEquals(
            LitHubRoute.DiffReview(
                repoFullName = "google/guava",
                number = 1234,
                targetReviewCommentId = 55L,
            ),
            GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234/#discussion_r55"),
        )
        assertEquals(
            LitHubRoute.PrDetail(repoFullName = "google/guava", number = 1234, targetCommentId = 999L),
            GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234#issuecomment-999"),
        )
        assertEquals(
            LitHubRoute.PrDetail(repoFullName = "google/guava", number = 1234, targetCommentId = 888L),
            GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234#pullrequestreview-888"),
        )
        assertEquals(
            LitHubRoute.PrDetail(repoFullName = "google/guava", number = 1234, targetCommentId = 889L),
            GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234#PULLREQUESTREVIEW-889"),
        )
        assertEquals(
            LitHubRoute.DiffReview(
                repoFullName = "google/guava",
                number = 1234,
                targetReviewCommentId = null,
            ),
            GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234/files#pullrequestreview-888"),
        )
        assertEquals(
            IssueDetailRoute(owner = "JetBrains", repo = "kotlin", number = 42, targetCommentId = null),
            GitHubDeepLinkParser.parse("https://github.com/JetBrains/kotlin/issues/42#pullrequestreview-888"),
        )
        assertEquals(
            LitHubRoute.DiffReview(
                repoFullName = "google/guava",
                number = 1234,
                targetReviewCommentId = 456L,
            ),
            GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234#DISCUSSION_R456"),
        )
        assertEquals(
            LitHubRoute.DiffReview(
                repoFullName = "google/guava",
                number = 1234,
                targetReviewCommentId = 789L,
            ),
            GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234/files#discussion_r789"),
        )
        assertEquals(
            LitHubRoute.DiffReview(
                repoFullName = "xihale/puremail",
                number = 37,
                baseSha = "dee8fa0f",
                headSha = "5a8cb5f6",
                targetReviewCommentId = 321L,
            ),
            GitHubDeepLinkParser.parse(
                "https://github.com/xihale/puremail/pull/37/changes/dee8fa0f..5a8cb5f6#discussion_r321",
            ),
        )
        assertEquals(
            LitHubRoute.DiffReview(
                repoFullName = "google/guava",
                number = 1234,
                targetReviewCommentId = null,
            ),
            GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234/files#issuecomment-999"),
        )
        assertEquals(
            LitHubRoute.PrDetail(repoFullName = "D4vidDf/HyperBridge", number = 511),
            GitHubDeepLinkParser.parse("https://github.com/D4vidDf/HyperBridge/pulls/511"),
        )
        assertEquals(
            LitHubRoute.DiffReview(repoFullName = "google/guava", number = 1234),
            GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234/files"),
        )
        // Short/malformed #diff- fragment falls back to PR diff without anchor fields
        assertEquals(
            LitHubRoute.DiffReview(repoFullName = "google/guava", number = 1234),
            GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234/files?w=1#diff-abcd"),
        )
        val sha256Hash = "a1b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcdef0"
        val md5Hash = "0123456789abcdef0123456789abcdef"
        assertEquals(
            LitHubRoute.DiffReview(
                repoFullName = "google/guava",
                number = 1234,
                targetFileHash = sha256Hash,
            ),
            GitHubDeepLinkParser.parse(
                "https://github.com/google/guava/pull/1234/files#diff-${sha256Hash.uppercase()}",
            ),
        )
        assertEquals(
            LitHubRoute.DiffReview(
                repoFullName = "google/guava",
                number = 1234,
                targetFileHash = sha256Hash,
                targetDiffSide = "RIGHT",
                targetStartLine = 42,
            ),
            GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234/files#diff-${sha256Hash}R42"),
        )
        assertEquals(
            LitHubRoute.DiffReview(
                repoFullName = "google/guava",
                number = 1234,
                targetFileHash = sha256Hash,
                targetDiffSide = "LEFT",
                targetStartLine = 12,
                targetEndLine = 24,
            ),
            GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234/changes#diff-${sha256Hash}L24-L12"),
        )
        assertEquals(
            LitHubRoute.DiffReview(
                repoFullName = "xihale/puremail",
                number = 37,
                baseSha = "dee8fa0f",
                headSha = "5a8cb5f6",
                targetFileHash = sha256Hash,
                targetDiffSide = "RIGHT",
                targetStartLine = 40,
                targetEndLine = 48,
            ),
            GitHubDeepLinkParser.parse(
                "https://github.com/xihale/puremail/pull/37/changes/dee8fa0f..5a8cb5f6#diff-${sha256Hash}R40-R48",
            ),
        )
        assertEquals(
            LitHubRoute.DiffReview(
                repoFullName = "google/guava",
                number = 1234,
                targetFileHash = md5Hash,
                targetDiffSide = "LEFT",
                targetStartLine = 10,
                targetEndLine = 18,
            ),
            GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234/files#diff-${md5Hash}L10-R18"),
        )
        val malformedDiffFragments =
            listOf(
                "diff-",
                "diff-abcd",
                "diff-${"a".repeat(63)}",
                "diff-${"a".repeat(65)}",
                "diff-${"g".repeat(64)}",
                "diff-${sha256Hash}L0",
                "diff-${sha256Hash}R0",
                "diff-${sha256Hash}R48-L40",
                "diff-${sha256Hash}X12",
                "diff-${sha256Hash}R99999999999999999999",
            )
        for (fragment in malformedDiffFragments) {
            assertEquals(
                "Expected malformed diff fragment #$fragment to be ignored",
                LitHubRoute.DiffReview(repoFullName = "google/guava", number = 1234),
                GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234/files#$fragment"),
            )
        }
        assertEquals(
            LitHubRoute.DiffReview(repoFullName = "xihale/puremail", number = 37),
            GitHubDeepLinkParser.parse("https://github.com/xihale/puremail/pull/37/changes"),
        )
        assertEquals(
            LitHubRoute.DiffReview(
                repoFullName = "xihale/puremail",
                number = 37,
                baseSha = "dee8fa0f696bcb0c74e7088842c95cc627ac2e8c",
                headSha = "5a8cb5f69d789dddc8cd5efaad9bf953e7ce132b",
            ),
            GitHubDeepLinkParser.parse(
                "https://github.com/xihale/puremail/pull/37/changes/" +
                    "dee8fa0f696bcb0c74e7088842c95cc627ac2e8c..5a8cb5f69d789dddc8cd5efaad9bf953e7ce132b",
            ),
        )
        assertEquals(
            LitHubRoute.DiffReview(
                repoFullName = "xihale/puremail",
                number = 37,
                baseSha = "dee8fa0f",
                headSha = "5a8cb5f6",
            ),
            GitHubDeepLinkParser.parse("https://github.com/xihale/puremail/pull/37/files/dee8fa0f...5a8cb5f6"),
        )
        assertEquals(
            LitHubRoute.DiffReview(repoFullName = "xihale/puremail", number = 37),
            GitHubDeepLinkParser.parse("https://github.com/xihale/puremail/pull/37/changes/not-a-range"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/abc"))
    }

    @Test
    fun `ignores malformed or non-numeric comment fragments and still opens parent issue or pr`() {
        val malformedFragments =
            listOf(
                "issuecomment-abc",
                "issuecomment-",
                "issuecomment-0",
                "issuecomment--5",
                "issuecomment-999999999999999999999999",
                "discussion_rabc",
                "discussion_r",
                "discussion_r0",
                "discussion_r-42",
                "pullrequestreview-abc",
                "pullrequestreview-",
                "pullrequestreview-0",
                "pullrequestreview--5",
                "pullrequestreview-999999999999999999999999",
                "top",
                "partial-timeline",
            )
        for (fragment in malformedFragments) {
            assertEquals(
                "Issue should ignore malformed fragment #$fragment",
                IssueDetailRoute(owner = "JetBrains", repo = "kotlin", number = 42, targetCommentId = null),
                GitHubDeepLinkParser.parse("https://github.com/JetBrains/kotlin/issues/42#$fragment"),
            )
            assertEquals(
                "PR should ignore malformed fragment #$fragment",
                LitHubRoute.PrDetail(repoFullName = "google/guava", number = 1234, targetCommentId = null),
                GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234#$fragment"),
            )
        }
    }

    @Test
    fun `parses repo issues and pulls list routes with query filters`() {
        assertEquals(
            LitHubRoute.RepoIssues(owner = "square", repo = "okhttp"),
            GitHubDeepLinkParser.parse("https://github.com/square/okhttp/issues"),
        )
        assertEquals(
            LitHubRoute.RepoIssues(owner = "square", repo = "okhttp", initialQuery = "is:open"),
            GitHubDeepLinkParser.parse("https://www.github.com/square/okhttp/issues/?q=is%3Aopen"),
        )
        val issuesFilterUrl =
            "https://github.com/square/okhttp/issues" +
                "?q=is%3Aclosed+label%3A%22good+first+issue%22+author%3Aoctocat+crash"
        assertEquals(
            LitHubRoute.RepoIssues(
                owner = "square",
                repo = "okhttp",
                initialQuery = """is:closed label:"good first issue" author:octocat crash""",
            ),
            GitHubDeepLinkParser.parse(issuesFilterUrl),
        )
        assertEquals(
            LitHubRoute.RepoIssues(owner = "square", repo = "okhttp", initialQuery = null),
            GitHubDeepLinkParser.parse("https://github.com/square/okhttp/issues?q=%20%20"),
        )
        assertEquals(
            LitHubRoute.RepoPullRequests(owner = "square", repo = "okhttp"),
            GitHubDeepLinkParser.parse("https://github.com/square/okhttp/pulls"),
        )
        assertEquals(
            LitHubRoute.RepoPullRequests(owner = "square", repo = "okhttp"),
            GitHubDeepLinkParser.parse("http://github.com/square/okhttp/pulls/"),
        )
        assertEquals(
            LitHubRoute.RepoPullRequests(
                owner = "square",
                repo = "okhttp",
                initialQuery = """is:merged assignee:octocat label:"release blocker"""",
            ),
            GitHubDeepLinkParser.parse(
                "https://github.com/square/okhttp/pulls?q=is:merged+assignee:octocat+label:%22release+blocker%22",
            ),
        )
        assertEquals(
            LitHubRoute.RepoPullRequests(owner = "square", repo = "okhttp", initialQuery = null),
            GitHubDeepLinkParser.parse("https://github.com/square/okhttp/pulls?q=+"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/square/okhttp/pull"))
    }

    @Test
    fun `parses repo commits and discussions list routes`() {
        assertEquals(
            LitHubRoute.RepoCommits(owner = "square", repo = "okhttp"),
            GitHubDeepLinkParser.parse("https://github.com/square/okhttp/commits"),
        )
        assertEquals(
            LitHubRoute.RepoCommits(owner = "square", repo = "okhttp"),
            GitHubDeepLinkParser.parse("https://www.github.com/square/okhttp/commits/"),
        )
        assertEquals(
            LitHubRoute.RepoCommits(owner = "square", repo = "okhttp", branch = "main"),
            GitHubDeepLinkParser.parse("https://github.com/square/okhttp/commits/main"),
        )
        assertEquals(
            LitHubRoute.RepoDiscussions(owner = "square", repo = "okhttp"),
            GitHubDeepLinkParser.parse("https://github.com/square/okhttp/discussions"),
        )
        assertEquals(
            LitHubRoute.RepoDiscussions(owner = "square", repo = "okhttp"),
            GitHubDeepLinkParser.parse("https://www.github.com/square/okhttp/discussions/"),
        )
        assertEquals(
            LitHubRoute.RepoDiscussions(owner = "square", repo = "okhttp", discussionNumber = 12),
            GitHubDeepLinkParser.parse("https://github.com/square/okhttp/discussions/12"),
        )
    }

    @Test
    fun `parses discussion detail, comment anchors, and rejects invalid subpaths`() {
        assertEquals(
            LitHubRoute.RepoDiscussions(owner = "square", repo = "okhttp", discussionNumber = 42),
            GitHubDeepLinkParser.parse("https://github.com/square/okhttp/discussions/42/"),
        )
        assertEquals(
            LitHubRoute.RepoDiscussions(
                owner = "square",
                repo = "okhttp",
                discussionNumber = 42,
                targetCommentId = 1L,
            ),
            GitHubDeepLinkParser.parse(
                "https://www.github.com/square/okhttp/discussions/42?sort=top#discussioncomment-1",
            ),
        )
        assertEquals(
            LitHubRoute.RepoDiscussions(
                owner = "square",
                repo = "okhttp",
                discussionNumber = 42,
                targetCommentId = 987654321L,
            ),
            GitHubDeepLinkParser.parse(
                "https://github.com/square/okhttp/discussions/42#DISCUSSIONCOMMENT-987654321",
            ),
        )
        assertEquals(
            LitHubRoute.RepoDiscussions(owner = "square", repo = "okhttp", discussionNumber = 42),
            GitHubDeepLinkParser.parse("https://github.com/square/okhttp/discussions/42#discussioncomment-0"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/square/okhttp/discussions/0"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/square/okhttp/discussions/-5"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/square/okhttp/discussions/42/extra"))
    }

    @Test
    fun `parses discussion categories and new discussion composer prefills`() {
        assertEquals(
            LitHubRoute.RepoDiscussions(owner = "square", repo = "okhttp", categorySlug = "general"),
            GitHubDeepLinkParser.parse("https://github.com/square/okhttp/discussions/categories/general"),
        )
        assertEquals(
            LitHubRoute.RepoDiscussions(owner = "square", repo = "okhttp", categorySlug = "q-a"),
            GitHubDeepLinkParser.parse("https://github.com/square/okhttp/discussions/categories/q-a/"),
        )
        assertEquals(
            LitHubRoute.RepoDiscussions(owner = "square", repo = "okhttp", openComposer = true),
            GitHubDeepLinkParser.parse("https://github.com/square/okhttp/discussions/new"),
        )
        val composerUrl =
            "https://github.com/square/okhttp/discussions/new" +
                "?category=ideas&title=Support+HTTP%2F3&body=Details+here"
        assertEquals(
            LitHubRoute.RepoDiscussions(
                owner = "square",
                repo = "okhttp",
                categorySlug = "ideas",
                openComposer = true,
                initialTitle = "Support HTTP/3",
                initialBody = "Details here",
            ),
            GitHubDeepLinkParser.parse(composerUrl),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/square/okhttp/discussions/categories"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/square/okhttp/discussions/categories/general/extra"))
    }

    @Test
    fun `parses commit detail`() {
        assertEquals(
            LitHubRoute.CommitDetail(owner = "torvalds", repo = "linux", sha = "deadbeef1234"),
            GitHubDeepLinkParser.parse("https://github.com/torvalds/linux/commit/deadbeef1234"),
        )
        assertEquals(
            LitHubRoute.CommitDetail(owner = "torvalds", repo = "linux", sha = "deadbeef1234"),
            GitHubDeepLinkParser.parse("https://github.com/torvalds/linux/commit/deadbeef1234?w=1#diff-0"),
        )
        assertEquals(
            LitHubRoute.CommitDetail(
                owner = "torvalds",
                repo = "linux",
                sha = "deadbeef1234",
                targetCommentId = 123L,
            ),
            GitHubDeepLinkParser.parse("https://github.com/torvalds/linux/commit/deadbeef1234#commitcomment-123"),
        )
        assertEquals(
            LitHubRoute.CommitDetail(
                owner = "torvalds",
                repo = "linux",
                sha = "deadbeef1234",
                targetCommentId = 456L,
            ),
            GitHubDeepLinkParser.parse("https://github.com/torvalds/linux/commit/deadbeef1234#COMMITCOMMENT-456"),
        )
        assertEquals(
            LitHubRoute.CommitDetail(owner = "torvalds", repo = "linux", sha = "deadbeef1234", targetCommentId = null),
            GitHubDeepLinkParser.parse("https://github.com/torvalds/linux/commit/deadbeef1234#commitcomment-0"),
        )
        assertEquals(
            LitHubRoute.CommitDetail(owner = "torvalds", repo = "linux", sha = "deadbeef1234", targetCommentId = null),
            GitHubDeepLinkParser.parse("https://github.com/torvalds/linux/commit/deadbeef1234#commitcomment--5"),
        )
        assertEquals(
            LitHubRoute.CommitDetail(owner = "torvalds", repo = "linux", sha = "deadbeef1234", targetCommentId = null),
            GitHubDeepLinkParser.parse("https://github.com/torvalds/linux/commit/deadbeef1234#commitcomment-abc"),
        )
        assertEquals(
            LitHubRoute.CommitDetail(owner = "torvalds", repo = "linux", sha = "deadbeef1234", targetCommentId = null),
            GitHubDeepLinkParser.parse("https://github.com/torvalds/linux/commit/deadbeef1234#commitcomment-"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/torvalds/linux/commit/deadbeef1234.patch"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/torvalds/linux/commit/deadbeef1234.diff"))
        assertNull(
            GitHubDeepLinkParser.parse("https://github.com/torvalds/linux/commit/deadbeef1234.patch#commitcomment-123"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/torvalds/linux/commit/bad..sha"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/torvalds/linux/commit/bad%20sha"))
    }

    @Test
    fun `parses blob code viewer with nested and encoded paths`() {
        assertEquals(
            LitHubRoute.CodeViewer(
                owner = "owner",
                repo = "repo",
                ref = "main",
                path = "src/main/kotlin/App.kt",
                startLine = 10,
                endLine = 20,
            ),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/blob/main/src/main/kotlin/App.kt#L10-L20"),
        )
        assertEquals(
            LitHubRoute.CodeViewer(
                owner = "owner",
                repo = "repo",
                ref = "main",
                path = "src/main/kotlin/App.kt",
                startLine = 42,
                endLine = null,
            ),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/blob/main/src/main/kotlin/App.kt#L42"),
        )
        assertEquals(
            LitHubRoute.CodeViewer(
                owner = "owner",
                repo = "repo",
                ref = "main",
                path = "src/main/kotlin/App.kt",
                startLine = 10,
                endLine = 25,
            ),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/blob/main/src/main/kotlin/App.kt#L25-L10"),
        )
        assertEquals(
            LitHubRoute.CodeViewer(
                owner = "owner",
                repo = "repo",
                ref = "main",
                path = "src/main/kotlin/App.kt",
                startLine = null,
                endLine = null,
            ),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/blob/main/src/main/kotlin/App.kt#L0"),
        )
        assertEquals(
            LitHubRoute.CodeViewer(
                owner = "owner",
                repo = "repo",
                ref = "main",
                path = "src/main/kotlin/App.kt",
                startLine = null,
                endLine = null,
            ),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/blob/main/src/main/kotlin/App.kt#readme"),
        )
        assertEquals(
            LitHubRoute.CodeViewer(
                owner = "owner",
                repo = "repo",
                ref = "v2.0",
                path = "docs/C++ Guide.md",
            ),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/blob/v2.0/docs/C++%20Guide.md"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/owner/repo/blob/main"))
    }

    @Test
    fun `parses tree code browser with and without subpath`() {
        assertEquals(
            LitHubRoute.CodeBrowser(owner = "owner", repo = "repo", ref = "main", path = "core/network"),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/tree/main/core/network/"),
        )
        assertEquals(
            LitHubRoute.CodeBrowser(owner = "owner", repo = "repo", ref = "develop", path = ""),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/tree/develop"),
        )
    }

    @Test
    fun `parses actions and workflow run detail`() {
        assertEquals(
            LitHubRoute.RepoActions(owner = "owner", repo = "repo"),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/actions"),
        )
        assertEquals(
            LitHubRoute.RepoActions(owner = "owner", repo = "repo"),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/actions/"),
        )
        assertEquals(
            LitHubRoute.WorkflowRunDetail(owner = "owner", repo = "repo", runId = 9876543210L),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/actions/runs/9876543210"),
        )
        assertEquals(
            LitHubRoute.WorkflowRunDetail(owner = "owner", repo = "repo", runId = 9876543210L, jobId = 123L),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/actions/runs/9876543210/job/123"),
        )
        assertEquals(
            LitHubRoute.RepoActions(owner = "owner", repo = "repo", workflowFile = "ci.yml"),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/actions/workflows/ci.yml"),
        )
        assertEquals(
            LitHubRoute.RepoActions(owner = "owner", repo = "repo", workflowFile = "build-and-test.yaml"),
            GitHubDeepLinkParser.parse(
                "https://github.com/owner/repo/actions/workflows/build-and-test.yaml?query=branch%3Amain",
            ),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/owner/repo/actions/runs/not-a-run"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/owner/repo/actions/runs/9876543210/job/not-a-job"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/owner/repo/actions/runs/9876543210/job/0"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/owner/repo/actions/workflows/ci.yml/badge.svg"))
    }

    @Test
    fun `parses actions workflow run attempt and attempt job routes`() {
        assertEquals(
            LitHubRoute.WorkflowRunDetail(
                owner = "owner",
                repo = "repo",
                runId = 9876543210L,
                jobId = null,
                attemptNumber = 1,
            ),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/actions/runs/9876543210/attempts/1"),
        )
        assertEquals(
            LitHubRoute.WorkflowRunDetail(
                owner = "owner",
                repo = "repo",
                runId = 9876543210L,
                jobId = 123L,
                attemptNumber = 2,
            ),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/actions/runs/9876543210/attempts/2/job/123"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/owner/repo/actions/runs/0/attempts/1"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/owner/repo/actions/runs/9876543210/attempts/0"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/owner/repo/actions/runs/9876543210/attempts/-1"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/owner/repo/actions/runs/9876543210/attempts/abc"))
        assertNull(
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/actions/runs/9876543210/attempts/1/job/0"),
        )
        assertNull(
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/actions/runs/9876543210/attempts/1/job/bad"),
        )
        assertNull(
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/actions/runs/9876543210/attempts/1/extra"),
        )
    }

    @Test
    fun `parses releases, release tags, and release ids`() {
        assertEquals(
            LitHubRoute.RepoReleases(owner = "owner", repo = "repo", tag = null, releaseId = null),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/releases"),
        )
        assertEquals(
            LitHubRoute.RepoReleases(owner = "owner", repo = "repo", tag = null, releaseId = 9876543210L),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/releases?release_id=9876543210"),
        )
        assertEquals(
            LitHubRoute.RepoReleases(owner = "owner", repo = "repo", tag = null, releaseId = 9876543210L),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/releases/9876543210"),
        )
        assertEquals(
            LitHubRoute.RepoReleases(owner = "owner", repo = "repo", tag = null, releaseId = null),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/releases?release_id=invalid"),
        )
        assertEquals(
            LitHubRoute.RepoReleases(owner = "owner", repo = "repo", tag = null, releaseId = null),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/releases?release_id=0"),
        )
        assertEquals(
            LitHubRoute.RepoReleases(owner = "owner", repo = "repo", selectLatest = true),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/releases/latest"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/owner/repo/releases/0"))
        assertEquals(
            LitHubRoute.RepoReleases(owner = "owner", repo = "repo", tag = "v1.2.3"),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/releases/tag/v1.2.3"),
        )
        assertEquals(
            LitHubRoute.RepoReleases(owner = "owner", repo = "repo", tag = "release/2026.01"),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/releases/tag/release/2026.01"),
        )
    }

    @Test
    fun `parses user or org profile and rejects reserved top-level paths`() {
        assertEquals(
            UserProfileRoute(username = "octocat"),
            GitHubDeepLinkParser.parse("https://github.com/octocat"),
        )
        assertEquals(
            UserProfileRoute(
                username = "octocat",
                initialTab = UserProfileTab.REPOSITORIES.ordinal,
                initialSocialSegment = UserSocialSegment.FOLLOWERS.ordinal,
            ),
            GitHubDeepLinkParser.parse("https://github.com/octocat/?tab=repositories"),
        )
        assertEquals(
            UserProfileRoute(username = "google"),
            GitHubDeepLinkParser.parse("https://github.com/orgs/google"),
        )
        assertEquals(
            UserProfileRoute(username = "google"),
            GitHubDeepLinkParser.parse("https://www.github.com/orgs/google/"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/orgs"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/orgs/"))
        assertEquals(
            UserProfileRoute(username = "google", initialTab = UserProfileTab.TEAMS.ordinal),
            GitHubDeepLinkParser.parse("https://github.com/orgs/google/teams"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/orgs/google/projects"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/orgs/google/teams/android"))

        assertEquals(
            LitHubRoute.Search(query = "topic:sub"),
            GitHubDeepLinkParser.parse("https://github.com/topics/sub"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/topics"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/topics/sub/extra"))

        val reservedPaths =
            listOf(
                "settings",
                "login",
                "signup",
                "marketplace",
                "sponsors",
                "trending",
                "features",
                "pricing",
            )
        for (reserved in reservedPaths) {
            assertNull("Expected null for /$reserved", GitHubDeepLinkParser.parse("https://github.com/$reserved"))
            assertNull(
                "Expected null for /$reserved/sub",
                GitHubDeepLinkParser.parse("https://github.com/$reserved/sub"),
            )
        }
    }

    @Test
    fun `rejects expanded GitHub platform reserved paths across 1-segment, 2-segment, and mixed-case urls`() {
        val newlyReservedPaths =
            listOf(
                "stars",
                "watching",
                "dashboard",
                "advisories",
                "site",
                "solutions",
                "resources",
                "gist",
                "gists",
                "import",
                "session",
                "password_reset",
                "why-github",
                "mobile",
                "desktop",
                "cli",
                "education",
                "open-source",
                "blog",
                "status",
            )
        for (reserved in newlyReservedPaths) {
            assertNull("Expected null for /$reserved", GitHubDeepLinkParser.parse("https://github.com/$reserved"))
            assertNull(
                "Expected null for /$reserved/sub",
                GitHubDeepLinkParser.parse("https://github.com/$reserved/sub"),
            )
            val upper = reserved.uppercase()
            assertNull("Expected null for /$upper", GitHubDeepLinkParser.parse("https://github.com/$upper"))
            val mixed = reserved.replaceFirstChar { it.uppercaseChar() }
            assertNull(
                "Expected null for /$mixed/GHSA-1234",
                GitHubDeepLinkParser.parse("https://github.com/$mixed/GHSA-1234"),
            )
        }
    }

    @Test
    fun `rejects invalid owner and org segments while preserving valid profiles`() {
        val invalidOwners =
            listOf(
                "robots.txt",
                "favicon.ico",
                "foo_bar",
                "-leading",
                "trailing-",
                "double--hyphen",
                "a".repeat(40),
                "bad%20owner",
                "bad\$owner",
            )
        for (owner in invalidOwners) {
            assertNull("Expected null for /$owner", GitHubDeepLinkParser.parse("https://github.com/$owner"))
            assertNull(
                "Expected null for /$owner/repo",
                GitHubDeepLinkParser.parse("https://github.com/$owner/repo"),
            )
            assertNull(
                "Expected null for /orgs/$owner",
                GitHubDeepLinkParser.parse("https://github.com/orgs/$owner"),
            )
        }

        val maxLenOwner = "a".repeat(39)
        assertEquals(
            UserProfileRoute(username = "a"),
            GitHubDeepLinkParser.parse("https://github.com/a"),
        )
        assertEquals(
            UserProfileRoute(username = "my-org-1"),
            GitHubDeepLinkParser.parse("https://github.com/my-org-1"),
        )
        assertEquals(
            UserProfileRoute(username = maxLenOwner),
            GitHubDeepLinkParser.parse("https://github.com/$maxLenOwner"),
        )
        assertEquals(
            UserProfileRoute(username = "my-org-1"),
            GitHubDeepLinkParser.parse("https://github.com/orgs/my-org-1"),
        )
    }

    @Test
    fun `rejects invalid repository segments while allowing valid dots and underscores`() {
        val invalidRepos =
            listOf(
                ".",
                "..",
                "bad%20repo",
                "bad\$repo",
                "a".repeat(101),
            )
        for (repo in invalidRepos) {
            assertNull(
                "Expected null for /octocat/$repo",
                GitHubDeepLinkParser.parse("https://github.com/octocat/$repo"),
            )
            assertNull(
                "Expected null for /octocat/$repo/issues/1",
                GitHubDeepLinkParser.parse("https://github.com/octocat/$repo/issues/1"),
            )
        }

        val maxLenRepo = "r".repeat(100)
        assertEquals(
            LitHubRoute.Repo(owner = "owner", name = "my.repo_name"),
            GitHubDeepLinkParser.parse("https://github.com/owner/my.repo_name"),
        )
        assertEquals(
            LitHubRoute.Repo(owner = "owner", name = ".github"),
            GitHubDeepLinkParser.parse("https://github.com/owner/.github"),
        )
        assertEquals(
            LitHubRoute.Repo(owner = "owner", name = maxLenRepo),
            GitHubDeepLinkParser.parse("https://github.com/owner/$maxLenRepo"),
        )
    }

    @Test
    fun `strips trailing git suffix case-insensitively for repo urls and subpaths`() {
        val expectedRepo = LitHubRoute.Repo(owner = "square", name = "okhttp")
        assertEquals(expectedRepo, GitHubDeepLinkParser.parse("https://github.com/square/okhttp.git"))
        assertEquals(expectedRepo, GitHubDeepLinkParser.parse("http://github.com/square/okhttp.git/"))
        assertEquals(
            expectedRepo,
            GitHubDeepLinkParser.parse("https://www.github.com/square/okhttp.git?tab=readme-ov-file#readme"),
        )
        assertEquals(expectedRepo, GitHubDeepLinkParser.parse("https://github.com/square/okhttp.GIT"))
        assertEquals(expectedRepo, GitHubDeepLinkParser.parse("https://github.com/square/okhttp.Git"))

        // Subpaths route with normalized repo name
        assertEquals(
            LitHubRoute.RepoIssues(owner = "square", repo = "okhttp"),
            GitHubDeepLinkParser.parse("https://github.com/square/okhttp.git/issues"),
        )
        assertEquals(
            IssueDetailRoute(owner = "square", repo = "okhttp", number = 42),
            GitHubDeepLinkParser.parse("https://github.com/square/okhttp.git/issues/42"),
        )
        assertEquals(
            LitHubRoute.PrDetail(repoFullName = "square/okhttp", number = 1234),
            GitHubDeepLinkParser.parse("https://github.com/square/okhttp.GIT/pull/1234"),
        )
        assertEquals(
            LitHubRoute.CodeViewer(
                owner = "square",
                repo = "okhttp",
                ref = "main",
                path = "README.md",
                refAndPath = "main/README.md",
            ),
            GitHubDeepLinkParser.parse("https://github.com/square/okhttp.git/blob/main/README.md"),
        )

        // Dotted names, non-suffix git names, single-suffix stripping, and max length boundary
        assertEquals(
            LitHubRoute.Repo(owner = "owner", name = "my.repo_name"),
            GitHubDeepLinkParser.parse("https://github.com/owner/my.repo_name.git"),
        )
        assertEquals(
            LitHubRoute.Repo(owner = "owner", name = ".github"),
            GitHubDeepLinkParser.parse("https://github.com/owner/.github.git"),
        )
        assertEquals(
            LitHubRoute.Repo(owner = "owner", name = "git"),
            GitHubDeepLinkParser.parse("https://github.com/owner/git"),
        )
        assertEquals(
            LitHubRoute.Repo(owner = "owner", name = "foo.git-tools"),
            GitHubDeepLinkParser.parse("https://github.com/owner/foo.git-tools"),
        )
        assertEquals(
            LitHubRoute.Repo(owner = "owner", name = "repo.git"),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo.git.git"),
        )
        val maxLenRepo = "r".repeat(100)
        assertEquals(
            LitHubRoute.Repo(owner = "owner", name = maxLenRepo),
            GitHubDeepLinkParser.parse("https://github.com/owner/$maxLenRepo.git"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/owner/${"r".repeat(101)}.git"))
    }

    @Test
    fun `rejects invalid repository segments after stripping git suffix`() {
        val invalidGitRepos =
            listOf(
                ".git",
                "..git",
                "...git",
                ".GIT",
                "..GIT",
                "...GIT",
            )
        for (repo in invalidGitRepos) {
            assertNull(
                "Expected null for /octocat/$repo",
                GitHubDeepLinkParser.parse("https://github.com/octocat/$repo"),
            )
            assertNull(
                "Expected null for /octocat/$repo/issues/1",
                GitHubDeepLinkParser.parse("https://github.com/octocat/$repo/issues/1"),
            )
        }
    }

    @Test
    fun `parses notifications and search routes`() {
        assertEquals(
            LitHubRoute.Inbox,
            GitHubDeepLinkParser.parse("https://github.com/notifications"),
        )
        assertEquals(
            LitHubRoute.Inbox,
            GitHubDeepLinkParser.parse("https://github.com/notifications?query=is%3Aunread"),
        )
        assertEquals(
            LitHubRoute.Search(query = "compose navigation3", scope = SearchScope.REPOSITORIES),
            GitHubDeepLinkParser.parse("https://github.com/search?q=compose+navigation3&type=repositories"),
        )
        assertEquals(
            LitHubRoute.Search(query = null),
            GitHubDeepLinkParser.parse("https://github.com/search"),
        )
    }

    @Test
    fun `parses all native search scopes and returns null for unsupported search types`() {
        val supportedTypes =
            listOf(
                "repositories" to SearchScope.REPOSITORIES,
                "REPOSITORIES" to SearchScope.REPOSITORIES,
                "users" to SearchScope.USERS,
                "issues" to SearchScope.ISSUES,
                "pullrequests" to SearchScope.PULL_REQUESTS,
                "PullRequests" to SearchScope.PULL_REQUESTS,
                "code" to SearchScope.CODE,
                "commits" to SearchScope.COMMITS,
            )
        for ((typeParam, expectedScope) in supportedTypes) {
            assertEquals(
                LitHubRoute.Search(query = "kotlin", scope = expectedScope),
                GitHubDeepLinkParser.parse("https://github.com/search?q=kotlin&type=$typeParam"),
            )
        }
        assertEquals(
            LitHubRoute.Search(query = null, scope = SearchScope.CODE),
            GitHubDeepLinkParser.parse("https://github.com/search?type=code"),
        )

        val unsupportedTypes = listOf("discussions", "wikis", "marketplace", "topics", "packages", "unknown")
        for (typeParam in unsupportedTypes) {
            assertNull(
                "Expected unsupported search type=$typeParam to fall back to null",
                GitHubDeepLinkParser.parse("https://github.com/search?q=kotlin&type=$typeParam"),
            )
        }
    }

    @Test
    fun `parses new issue composer and template chooser deep links`() {
        assertEquals(
            LitHubRoute.RepoIssues(
                owner = "xihale",
                repo = "lithub",
                openComposer = true,
                preferChooser = false,
            ),
            GitHubDeepLinkParser.parse("https://github.com/xihale/lithub/issues/new"),
        )
        assertEquals(
            LitHubRoute.RepoIssues(
                owner = "xihale",
                repo = "lithub",
                openComposer = true,
                preferChooser = false,
                initialTitle = "Crash on launch",
                initialBody = "Steps to reproduce",
                initialLabels = listOf("bug", "help wanted"),
            ),
            GitHubDeepLinkParser.parse(
                "https://github.com/xihale/lithub/issues/new" +
                    "?title=Crash+on+launch&body=Steps+to+reproduce&labels=bug,help%20wanted",
            ),
        )
        assertEquals(
            LitHubRoute.RepoIssues(
                owner = "xihale",
                repo = "lithub",
                openComposer = true,
                preferChooser = false,
                initialLabels = listOf("bug", "triage"),
            ),
            GitHubDeepLinkParser.parse(
                "https://github.com/xihale/lithub/issues/new?labels=bug&labels=triage&labels=bug",
            ),
        )
        assertEquals(
            LitHubRoute.RepoIssues(
                owner = "xihale",
                repo = "lithub",
                openComposer = true,
                preferChooser = true,
            ),
            GitHubDeepLinkParser.parse("https://github.com/xihale/lithub/issues/new/choose"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/xihale/lithub/issues/new/extra"))
    }

    @Test
    fun `parses template, assignees, and milestone query params on new issue deep links`() {
        assertEquals(
            LitHubRoute.RepoIssues(
                owner = "xihale",
                repo = "lithub",
                openComposer = true,
                preferChooser = false,
                initialLabels = listOf("bug"),
                initialTemplate = "bug_report.yml",
                initialAssignees = listOf("alice", "bob"),
                initialMilestone = "v2.0",
            ),
            GitHubDeepLinkParser.parse(
                "https://github.com/xihale/lithub/issues/new" +
                    "?template=%20bug_report.yml%20&labels=bug&assignees=@alice,bob&milestone=%20v2.0%20",
            ),
        )
        assertEquals(
            LitHubRoute.RepoIssues(
                owner = "xihale",
                repo = "lithub",
                openComposer = true,
                preferChooser = false,
                initialTitle = "Crash",
                initialBody = "Trace",
                initialTemplate = ".github/ISSUE_TEMPLATE/bug.md",
                initialAssignees = listOf("alice", "bob"),
                initialMilestone = "4",
            ),
            GitHubDeepLinkParser.parse(
                "https://github.com/xihale/lithub/issues/new" +
                    "?template=.github%2FISSUE_TEMPLATE%2Fbug.md&title=Crash&body=Trace" +
                    "&assignees=@@alice,@%20&assignees=bob,alice&milestone=4",
            ),
        )
        assertEquals(
            LitHubRoute.RepoIssues(
                owner = "xihale",
                repo = "lithub",
                openComposer = true,
                preferChooser = false,
                initialTemplate = null,
                initialAssignees = emptyList(),
                initialMilestone = null,
            ),
            GitHubDeepLinkParser.parse(
                "https://github.com/xihale/lithub/issues/new?template=%20&assignees=,@,%20&milestone=%20",
            ),
        )
    }

    @Test
    fun `rejects non-github hosts, unsupported schemes, root, and malformed urls`() {
        assertNull(GitHubDeepLinkParser.parse(null))
        assertNull(GitHubDeepLinkParser.parse(""))
        assertNull(GitHubDeepLinkParser.parse("   "))
        assertNull(GitHubDeepLinkParser.parse("https://github.com"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/"))
        assertNull(GitHubDeepLinkParser.parse("https://gitlab.com/owner/repo"))
        assertNull(GitHubDeepLinkParser.parse("https://gist.github.com"))
        assertNull(GitHubDeepLinkParser.parse("https://gist.github.com/"))
        assertNull(GitHubDeepLinkParser.parse("lithub://oauth/callback?code=123"))
        assertNull(GitHubDeepLinkParser.parse("ftp://github.com/owner/repo"))
        assertNull(GitHubDeepLinkParser.parse("not a url at all"))
    }

    @Test
    fun `parses www github com sub-routes identically to github com`() {
        assertEquals(
            LitHubRoute.CommitDetail(owner = "torvalds", repo = "linux", sha = "abc1234"),
            GitHubDeepLinkParser.parse("https://www.github.com/torvalds/linux/commit/abc1234"),
        )
        assertEquals(
            LitHubRoute.CodeViewer(owner = "owner", repo = "repo", ref = "main", path = "README.md"),
            GitHubDeepLinkParser.parse("https://www.github.com/owner/repo/blob/main/README.md"),
        )
        assertEquals(
            LitHubRoute.CodeBrowser(owner = "owner", repo = "repo", ref = "main", path = "app/src"),
            GitHubDeepLinkParser.parse("http://www.github.com/owner/repo/tree/main/app/src"),
        )
        assertEquals(
            LitHubRoute.WorkflowRunDetail(owner = "owner", repo = "repo", runId = 555123L),
            GitHubDeepLinkParser.parse("https://www.github.com/owner/repo/actions/runs/555123"),
        )
        assertEquals(
            LitHubRoute.RepoActions(owner = "owner", repo = "repo"),
            GitHubDeepLinkParser.parse("https://www.github.com/owner/repo/actions"),
        )
        assertEquals(
            LitHubRoute.RepoReleases(owner = "owner", repo = "repo", tag = "v2.1.0"),
            GitHubDeepLinkParser.parse("https://www.github.com/owner/repo/releases/tag/v2.1.0"),
        )
        assertEquals(
            LitHubRoute.Inbox,
            GitHubDeepLinkParser.parse("https://www.github.com/notifications"),
        )
    }

    @Test
    fun `parses repo compare urls including dotted tags, slashed branches, two-dot ranges, and single ref`() {
        assertEquals(
            LitHubRoute.RepoCompare(owner = "xihale", repo = "lithub", base = "v1.0.0", head = "v1.1.0"),
            GitHubDeepLinkParser.parse("https://github.com/xihale/lithub/compare/v1.0.0...v1.1.0"),
        )
        assertEquals(
            LitHubRoute.RepoCompare(owner = "xihale", repo = "lithub", base = "main", head = "feature/auth"),
            GitHubDeepLinkParser.parse("https://github.com/xihale/lithub/compare/main...feature/auth"),
        )
        assertEquals(
            LitHubRoute.RepoCompare(owner = "xihale", repo = "lithub", base = "release/1.0", head = "feature/auth-v2"),
            GitHubDeepLinkParser.parse("https://github.com/xihale/lithub/compare/release/1.0...feature/auth-v2"),
        )
        assertEquals(
            LitHubRoute.RepoCompare(owner = "xihale", repo = "lithub", base = "main", head = "hotfix/login"),
            GitHubDeepLinkParser.parse("https://github.com/xihale/lithub/compare/main..hotfix/login"),
        )
        assertEquals(
            LitHubRoute.RepoCompare(owner = "xihale", repo = "lithub", base = "main", head = "feature/auth"),
            GitHubDeepLinkParser.parse("https://github.com/xihale/lithub/compare/main...feature%2Fauth"),
        )
        assertEquals(
            LitHubRoute.RepoCompare(owner = "xihale", repo = "lithub", base = null, head = "feature/auth"),
            GitHubDeepLinkParser.parse("https://github.com/xihale/lithub/compare/feature/auth"),
        )
        assertEquals(
            LitHubRoute.RepoCompare(owner = "xihale", repo = "lithub", base = null, head = "v1.2.0"),
            GitHubDeepLinkParser.parse("https://www.github.com/xihale/lithub/compare/v1.2.0"),
        )
        assertEquals(
            LitHubRoute.RepoCompare(owner = "xihale", repo = "lithub", base = null, head = null),
            GitHubDeepLinkParser.parse("https://github.com/xihale/lithub/compare"),
        )
        // Cross-fork specs and malformed specs are rejected
        assertNull(GitHubDeepLinkParser.parse("https://github.com/xihale/lithub/compare/main...forkowner:feature"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/xihale/lithub/compare/main..."))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/xihale/lithub/compare/...main"))
    }

    @Test
    fun `parses unencoded spaces, reserved characters, percent-encoded segments, and multiple hashes`() {
        assertEquals(
            LitHubRoute.CodeViewer(
                owner = "owner",
                repo = "repo",
                ref = "main",
                path = "docs/design spec.md",
                refAndPath = "main/docs/design spec.md",
            ),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/blob/main/docs/design spec.md"),
        )
        assertEquals(
            LitHubRoute.CodeViewer(
                owner = "owner",
                repo = "repo",
                ref = "main",
                path = "docs/design spec #2.md",
                startLine = 10,
                endLine = 20,
                refAndPath = "main/docs/design spec #2.md",
            ),
            GitHubDeepLinkParser.parse(
                "https://github.com/owner/repo/blob/main/docs/design%20spec%20%232.md#L10-L20",
            ),
        )
        assertEquals(
            LitHubRoute.CodeViewer(
                owner = "owner",
                repo = "repo",
                ref = "main",
                path = "docs/100% done [v1].md",
                refAndPath = "main/docs/100% done [v1].md",
            ),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/blob/main/docs/100% done [v1].md"),
        )
        assertEquals(
            LitHubRoute.CodeViewer(
                owner = "owner",
                repo = "repo",
                ref = "main",
                path = "src/App.kt",
                refAndPath = "main/src/App.kt",
            ),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/blob/main/src/App.kt#section#2"),
        )
        assertEquals(
            LitHubRoute.Search(query = "compose navigation3", scope = SearchScope.REPOSITORIES),
            GitHubDeepLinkParser.parse("https://github.com/search?q=compose navigation3&type=repositories"),
        )
    }

    @Test
    fun `allows fallback urls for github hosts and upgrades cleartext http to https`() {
        assertEquals(
            "https://github.com/settings/tokens",
            GitHubDeepLinkParser.resolveAllowedFallbackUrl("https://github.com/settings/tokens"),
        )
        assertEquals(
            "https://www.github.com/marketplace?type=apps#featured",
            GitHubDeepLinkParser.resolveAllowedFallbackUrl("https://www.github.com/marketplace?type=apps#featured"),
        )
        assertEquals(
            "https://GITHUB.COM/settings/profile",
            GitHubDeepLinkParser.resolveAllowedFallbackUrl("  HTTPS://GITHUB.COM/settings/profile  "),
        )
        assertEquals(
            "https://github.com/settings/tokens?a=1%202#sec",
            GitHubDeepLinkParser.resolveAllowedFallbackUrl("http://github.com/settings/tokens?a=1%202#sec"),
        )
        assertEquals(
            "https://www.github.com/marketplace",
            GitHubDeepLinkParser.resolveAllowedFallbackUrl("HTTP://www.github.com/marketplace"),
        )
        assertEquals(
            "https://gist.github.com/discover",
            GitHubDeepLinkParser.resolveAllowedFallbackUrl("https://gist.github.com/discover"),
        )
        assertEquals(
            "https://gist.github.com/octocat/6cad326836d38bd3a7ae/revisions",
            GitHubDeepLinkParser.resolveAllowedFallbackUrl(
                "http://gist.github.com/octocat/6cad326836d38bd3a7ae/revisions",
            ),
        )
    }

    @Test
    fun `normalizes unencoded characters in allowed fallback urls while preserving valid escapes`() {
        assertEquals(
            "https://github.com/orgs/my%20org/projects/1?query=a%20b%7Cc&filter=%5Bopen%5D",
            GitHubDeepLinkParser.resolveAllowedFallbackUrl(
                "https://github.com/orgs/my org/projects/1?query=a b|c&filter=[open]",
            ),
        )
        assertEquals(
            "https://github.com/settings/tokens?note=100%25%20ready#sec%232",
            GitHubDeepLinkParser.resolveAllowedFallbackUrl(
                "http://github.com/settings/tokens?note=100% ready#sec#2",
            ),
        )
        assertEquals(
            "https://github.com/marketplace/actions/my%20action%2F100%25?q=already%20encoded%20and%20raw",
            GitHubDeepLinkParser.resolveAllowedFallbackUrl(
                "https://github.com/marketplace/actions/my%20action%2F100%?q=already%20encoded and raw",
            ),
        )
        assertEquals(
            "https://git.corp.example:8443/settings/tokens?q=team%20%5Bcore%5D%7Cv1#part%232",
            GitHubDeepLinkParser.resolveAllowedFallbackUrl(
                rawUrl = "https://git.corp.example:8443/settings/tokens?q=team [core]|v1#part#2",
                configuredWebBaseUrl = "https://git.corp.example:8443/",
            ),
        )
        assertEquals(
            "https://git.corp.example/orgs/core%20team/discussions?q=100%25%20done",
            GitHubDeepLinkParser.resolveAllowedFallbackUrl(
                rawUrl = "http://git.corp.example/orgs/core team/discussions?q=100% done",
                configuredWebBaseUrl = "https://git.corp.example/",
            ),
        )
        assertEquals(
            "https://github.com/orgs/my%20org/projects/1?filter=%5Bopen%5D%7C100%25#sec%232",
            GitHubDeepLinkParser.resolveAllowedFallbackUrl(
                "https://github.com/orgs/my org/projects/1?filter=[open]|100%#sec#2",
            ),
        )
    }

    @Test
    fun `rejects malicious authority inputs even when path or query contains unencoded characters`() {
        val disallowedUrls =
            listOf(
                "https://github.com@example.invalid/settings/my tokens",
                "https://user:pass@github.com/settings/my tokens?q=[a]|b",
                "https://github.com\\example.invalid/settings/my tokens",
                "https://example.invalid\\@github.com/settings/my tokens",
                "https://github.com /settings/my tokens",
                "https://example.invalid/settings/my tokens?q=100%#a#b",
                "https://github.com:8443/settings/my tokens",
                "http://github.com:80/settings/my tokens",
            )
        for (url in disallowedUrls) {
            assertNull("Expected null for fallback URL: $url", GitHubDeepLinkParser.resolveAllowedFallbackUrl(url))
        }
    }

    @Test
    fun `allows fallback urls for configured enterprise webBaseUrl host only when configured with https`() {
        val enterpriseBase = "https://git.corp.example/"
        assertEquals(
            "https://git.corp.example/settings/tokens",
            GitHubDeepLinkParser.resolveAllowedFallbackUrl(
                rawUrl = "https://git.corp.example/settings/tokens",
                configuredWebBaseUrl = enterpriseBase,
            ),
        )
        assertEquals(
            "https://git.corp.example/settings/tokens",
            GitHubDeepLinkParser.resolveAllowedFallbackUrl(
                rawUrl = "http://git.corp.example/settings/tokens",
                configuredWebBaseUrl = enterpriseBase,
            ),
        )

        // Rejected when no custom enterprise base URL is configured
        assertNull(GitHubDeepLinkParser.resolveAllowedFallbackUrl("https://git.corp.example/settings/tokens"))

        // Rejected when configured enterprise base URL is cleartext http
        assertNull(
            GitHubDeepLinkParser.resolveAllowedFallbackUrl(
                rawUrl = "https://git.corp.example/settings/tokens",
                configuredWebBaseUrl = "http://git.corp.example/",
            ),
        )

        // Custom enterprise port is enforced
        val customPortBase = "https://git.corp.example:8443/"
        assertEquals(
            "https://git.corp.example:8443/settings/tokens",
            GitHubDeepLinkParser.resolveAllowedFallbackUrl(
                rawUrl = "https://git.corp.example:8443/settings/tokens",
                configuredWebBaseUrl = customPortBase,
            ),
        )
        assertNull(
            GitHubDeepLinkParser.resolveAllowedFallbackUrl(
                rawUrl = "https://git.corp.example/settings/tokens",
                configuredWebBaseUrl = customPortBase,
            ),
        )
    }

    @Test
    fun `parses explore and rejects explore subpaths`() {
        assertEquals(
            LitHubRoute.Explore,
            GitHubDeepLinkParser.parse("https://github.com/explore"),
        )
        assertEquals(
            LitHubRoute.Explore,
            GitHubDeepLinkParser.parse("https://www.github.com/explore/"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/explore/sub"))
    }

    @Test
    fun `parses user profile tab query parameters`() {
        assertEquals(
            UserProfileRoute(
                username = "octocat",
                initialTab = UserProfileTab.REPOSITORIES.ordinal,
                initialSocialSegment = UserSocialSegment.FOLLOWERS.ordinal,
            ),
            GitHubDeepLinkParser.parse("https://github.com/octocat?tab=repositories"),
        )
        assertEquals(
            UserProfileRoute(
                username = "octocat",
                initialTab = UserProfileTab.STARRED.ordinal,
                initialSocialSegment = UserSocialSegment.FOLLOWERS.ordinal,
            ),
            GitHubDeepLinkParser.parse("https://github.com/octocat?tab=stars"),
        )
        assertEquals(
            UserProfileRoute(
                username = "octocat",
                initialTab = UserProfileTab.SOCIAL.ordinal,
                initialSocialSegment = UserSocialSegment.FOLLOWERS.ordinal,
            ),
            GitHubDeepLinkParser.parse("https://github.com/octocat?tab=followers"),
        )
        assertEquals(
            UserProfileRoute(
                username = "octocat",
                initialTab = UserProfileTab.SOCIAL.ordinal,
                initialSocialSegment = UserSocialSegment.FOLLOWING.ordinal,
            ),
            GitHubDeepLinkParser.parse("https://github.com/octocat?tab=following"),
        )
        assertEquals(
            UserProfileRoute(
                username = "octocat",
                initialTab = UserProfileTab.OVERVIEW.ordinal,
                initialSocialSegment = UserSocialSegment.FOLLOWERS.ordinal,
            ),
            GitHubDeepLinkParser.parse("https://github.com/octocat?tab=overview"),
        )
        assertEquals(
            UserProfileRoute(
                username = "octocat",
                initialTab = UserProfileTab.OVERVIEW.ordinal,
                initialSocialSegment = UserSocialSegment.FOLLOWERS.ordinal,
            ),
            GitHubDeepLinkParser.parse("https://github.com/octocat?tab="),
        )
        assertEquals(
            UserProfileRoute(
                username = "octocat",
                initialTab = UserProfileTab.OVERVIEW.ordinal,
                initialSocialSegment = UserSocialSegment.FOLLOWERS.ordinal,
            ),
            GitHubDeepLinkParser.parse("https://github.com/octocat?tab=%20"),
        )
    }

    @Test
    fun `parses uppercase user profile tab query parameters and rejects unsupported tabs`() {
        assertEquals(
            UserProfileRoute(
                username = "octocat",
                initialTab = UserProfileTab.REPOSITORIES.ordinal,
                initialSocialSegment = UserSocialSegment.FOLLOWERS.ordinal,
            ),
            GitHubDeepLinkParser.parse("https://github.com/octocat?tab=REPOSITORIES"),
        )
        assertEquals(
            UserProfileRoute(
                username = "octocat",
                initialTab = UserProfileTab.STARRED.ordinal,
                initialSocialSegment = UserSocialSegment.FOLLOWERS.ordinal,
            ),
            GitHubDeepLinkParser.parse("https://github.com/octocat?tab=STARS"),
        )
        assertEquals(
            UserProfileRoute(
                username = "octocat",
                initialTab = UserProfileTab.OVERVIEW.ordinal,
                initialSocialSegment = UserSocialSegment.FOLLOWERS.ordinal,
            ),
            GitHubDeepLinkParser.parse("https://github.com/octocat?tab=OVERVIEW"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/octocat?tab=unknown"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/octocat?tab=projects"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/octocat?tab=packages"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/octocat?tab=achievements"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/octocat?tab=sponsoring"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/octocat?tab=lists"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/octocat?tab=gists"))
    }

    @Test
    fun `preserves full multi-segment refAndPath tail for blob and tree urls`() {
        assertEquals(
            LitHubRoute.CodeViewer(
                owner = "owner",
                repo = "repo",
                ref = "feature",
                path = "nav/src/App.kt",
                startLine = 12,
                endLine = 24,
                refAndPath = "feature/nav/src/App.kt",
            ),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/blob/feature/nav/src/App.kt#L12-L24"),
        )
        assertEquals(
            LitHubRoute.CodeBrowser(
                owner = "owner",
                repo = "repo",
                ref = "feature",
                path = "nav/core/network",
                refAndPath = "feature/nav/core/network",
            ),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/tree/feature/nav/core/network/"),
        )
        assertEquals(
            LitHubRoute.CodeBrowser(
                owner = "owner",
                repo = "repo",
                ref = "feature",
                path = "nav",
                refAndPath = "feature/nav",
            ),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/tree/feature/nav"),
        )
    }

    @Test
    fun `rejects non-allowlisted hosts, userinfo spoofing, and unexpected schemes in fallback validation`() {
        val disallowedUrls =
            listOf(
                null,
                "",
                "   ",
                "https://example.invalid/lithub-redirect-check",
                "http://example.invalid/lithub-redirect-check",
                "https://github.com.example.invalid/settings",
                "https://evilgithub.com/settings",
                "https://gist.github.com.example.invalid/octocat",
                "https://github.com@example.invalid/",
                "https://example.invalid@github.com/settings",
                "https://@github.com/settings",
                "http://user:pass@github.com/settings",
                "https://github.com:8443/settings",
                "http://github.com:80/settings",
                "javascript:alert(1)",
                "file:///etc/passwd",
                "ftp://github.com/owner/repo",
                "lithub://oauth/callback?code=123",
                "not a url at all",
            )
        for (url in disallowedUrls) {
            assertNull("Expected null for fallback URL: $url", GitHubDeepLinkParser.resolveAllowedFallbackUrl(url))
        }
        assertNull(GitHubDeepLinkParser.parse("https://github.com@example.invalid/owner/repo"))
        assertNull(GitHubDeepLinkParser.parse("https://attacker@github.com/owner/repo"))
    }

    @Test
    fun `parses branch commits including multi-segment and plus-containing branches`() {
        assertEquals(
            LitHubRoute.RepoCommits(owner = "square", repo = "okhttp", branch = "feature/auth-v2"),
            GitHubDeepLinkParser.parse("https://github.com/square/okhttp/commits/feature/auth-v2"),
        )
        assertEquals(
            LitHubRoute.RepoCommits(owner = "square", repo = "okhttp", branch = "release/v1+hotfix"),
            GitHubDeepLinkParser.parse("https://github.com/square/okhttp/commits/release/v1+hotfix"),
        )
    }

    @Test
    fun `parses file and folder commit deep links preserving raw refAndPath tail`() {
        val fileRoute =
            GitHubDeepLinkParser.parse("https://github.com/square/okhttp/commits/main/README.md")
                as LitHubRoute.RepoCommits
        assertEquals("square", fileRoute.owner)
        assertEquals("okhttp", fileRoute.repo)
        assertEquals("main/README.md", fileRoute.refAndPath)

        val folderRoute =
            GitHubDeepLinkParser.parse("https://github.com/square/okhttp/commits/feature/auth/src/App.kt")
                as LitHubRoute.RepoCommits
        assertEquals("feature/auth/src/App.kt", folderRoute.refAndPath)
    }

    @Test
    fun `parses latest release route`() {
        assertEquals(
            LitHubRoute.RepoReleases(owner = "owner", repo = "repo", selectLatest = true),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/releases/latest"),
        )
        assertEquals(
            LitHubRoute.RepoReleases(owner = "owner", repo = "repo", selectLatest = true),
            GitHubDeepLinkParser.parse("https://www.github.com/owner/repo/releases/latest/"),
        )
    }

    @Test
    fun `parses pull request commits and checks routes`() {
        assertEquals(
            LitHubRoute.PrDetail(
                repoFullName = "google/guava",
                number = 1234,
                initialSection = PrInitialSection.COMMITS,
            ),
            GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234/commits"),
        )
        assertEquals(
            LitHubRoute.PrDetail(
                repoFullName = "google/guava",
                number = 1234,
                initialSection = PrInitialSection.CHECKS,
            ),
            GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234/checks"),
        )
    }

    @Test
    fun `parses repo security, settings, forks, and stargazers routes`() {
        assertEquals(
            LitHubRoute.RepoSecurity(owner = "owner", repo = "repo"),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/security"),
        )
        assertEquals(
            LitHubRoute.RepoSecurity(owner = "owner", repo = "repo"),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/security/dependabot"),
        )
        assertEquals(
            LitHubRoute.RepoSecurity(owner = "owner", repo = "repo", alertNumber = 42),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/security/dependabot/42"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/owner/repo/security/dependabot/0"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/owner/repo/security/dependabot/-5"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/owner/repo/security/dependabot/abc"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/owner/repo/security/dependabot/42/extra"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/owner/repo/security/advisories"))

        assertEquals(
            LitHubRoute.RepoSettings(owner = "owner", repo = "repo"),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/settings"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/owner/repo/settings/branches"))

        assertEquals(
            LitHubRoute.RepoForks(owner = "owner", repo = "repo"),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/forks"),
        )
        assertEquals(
            LitHubRoute.RepoForks(owner = "owner", repo = "repo"),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/network/members"),
        )
        assertEquals(
            LitHubRoute.RepoForks(owner = "owner", repo = "repo"),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/network/members/"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/owner/repo/network"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/owner/repo/network/dependencies"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/owner/repo/network/members/extra"))
        assertEquals(
            LitHubRoute.RepoPeople(owner = "owner", repo = "repo", initialTab = 1),
            GitHubDeepLinkParser.parse("https://github.com/owner/repo/stargazers"),
        )
    }

    @Test
    fun `parses gist github com user profile, owner plus id, and id-only routes`() {
        val hex20 = "6cad326836d38bd3a7ae"
        val hex32 = "a1b2c3d4e5f60718293a4b5c6d7e8f90"

        assertEquals(
            UserProfileRoute(username = "octocat", initialTab = UserProfileTab.GISTS.ordinal),
            GitHubDeepLinkParser.parse("https://gist.github.com/octocat"),
        )
        assertEquals(
            UserProfileRoute(username = "octocat", initialTab = UserProfileTab.GISTS.ordinal),
            GitHubDeepLinkParser.parse("http://gist.github.com/octocat/"),
        )

        assertEquals(
            GistDetailRoute(gistId = hex20, owner = "octocat"),
            GitHubDeepLinkParser.parse("https://gist.github.com/octocat/$hex20"),
        )
        assertEquals(
            GistDetailRoute(gistId = hex32, owner = "octocat"),
            GitHubDeepLinkParser.parse("https://gist.github.com/octocat/$hex32/"),
        )
        assertEquals(
            GistDetailRoute(gistId = hex20, owner = "octocat"),
            GitHubDeepLinkParser.parse("http://gist.github.com/octocat/$hex20#file-hello-md"),
        )

        assertEquals(
            GistDetailRoute(gistId = hex20, owner = null),
            GitHubDeepLinkParser.parse("https://gist.github.com/$hex20"),
        )
        assertEquals(
            GistDetailRoute(gistId = hex32, owner = null),
            GitHubDeepLinkParser.parse("https://gist.github.com/$hex32/"),
        )
        assertEquals(
            GistDetailRoute(gistId = hex20.uppercase(), owner = null),
            GitHubDeepLinkParser.parse("https://gist.github.com/${hex20.uppercase()}"),
        )
    }

    @Test
    fun `rejects reserved gist paths and unsupported gist sub-paths for external fallback`() {
        val hex20 = "6cad326836d38bd3a7ae"
        val reservedPaths = listOf("discover", "forked", "starred", "search", "mine", "new", "login", "join")
        for (reserved in reservedPaths) {
            assertNull("Expected null for /$reserved", GitHubDeepLinkParser.parse("https://gist.github.com/$reserved"))
            assertNull(
                "Expected null for /${reserved.uppercase()}",
                GitHubDeepLinkParser.parse("https://gist.github.com/${reserved.uppercase()}"),
            )
            assertNull(
                "Expected null for /$reserved/$hex20",
                GitHubDeepLinkParser.parse("https://gist.github.com/$reserved/$hex20"),
            )
        }

        val unsupportedUrls =
            listOf(
                "https://gist.github.com",
                "https://gist.github.com/",
                "https://gist.github.com/octocat/$hex20/raw",
                "https://gist.github.com/octocat/$hex20/raw/abc123/file.kt",
                "https://gist.github.com/octocat/$hex20/revisions",
                "https://gist.github.com/octocat/$hex20/forks",
                "https://gist.github.com/octocat/$hex20/stargazers",
                "https://gist.github.com/$hex20/raw/file.kt",
                "https://gist.github.com/$hex20/revisions",
                "https://gist.github.com/$hex20/forks",
                "https://gist.github.com/$hex20/stargazers",
                "https://gist.github.com/octocat/not-a-gist-id",
                "https://gist.github.com/bad_owner/$hex20",
            )
        for (url in unsupportedUrls) {
            assertNull("Expected null for $url", GitHubDeepLinkParser.parse(url))
        }
    }

    @Test
    fun `parses enterprise links for configured webBaseUrl on default and explicit 443 port`() {
        val enterpriseBase = "https://git.corp.example/"
        assertEquals(
            LitHubRoute.Repo(owner = "acme", name = "service"),
            GitHubDeepLinkParser.parse("https://git.corp.example/acme/service", enterpriseBase),
        )
        assertEquals(
            LitHubRoute.Repo(owner = "acme", name = "service"),
            GitHubDeepLinkParser.parse("https://git.corp.example:443/acme/service", enterpriseBase),
        )
        assertEquals(
            IssueDetailRoute(owner = "acme", repo = "service", number = 42),
            GitHubDeepLinkParser.parse("https://git.corp.example/acme/service/issues/42", enterpriseBase),
        )
        assertEquals(
            LitHubRoute.PrDetail(repoFullName = "acme/service", number = 7),
            GitHubDeepLinkParser.parse("https://git.corp.example/acme/service/pull/7", enterpriseBase),
        )
        assertEquals(
            LitHubRoute.CommitDetail(owner = "acme", repo = "service", sha = "0123456789abcdef"),
            GitHubDeepLinkParser.parse("https://git.corp.example/acme/service/commit/0123456789abcdef", enterpriseBase),
        )
        assertEquals(
            LitHubRoute.CodeViewer(
                owner = "acme",
                repo = "service",
                ref = "main",
                path = "src/App.kt",
                startLine = 10,
                endLine = 20,
            ),
            GitHubDeepLinkParser.parse(
                "https://git.corp.example/acme/service/blob/main/src/App.kt#L10-L20",
                enterpriseBase,
            ),
        )
        assertEquals(
            UserProfileRoute(username = "octocat"),
            GitHubDeepLinkParser.parse("https://git.corp.example/octocat", enterpriseBase),
        )
        assertEquals(
            LitHubRoute.Search(query = "kotlin"),
            GitHubDeepLinkParser.parse("https://git.corp.example/search?q=kotlin", enterpriseBase),
        )
        assertEquals(
            LitHubRoute.Inbox,
            GitHubDeepLinkParser.parse("https://git.corp.example/notifications", enterpriseBase),
        )
        assertNull(
            GitHubDeepLinkParser.parse("https://git.corp.example/settings/tokens", enterpriseBase),
        )
    }

    @Test
    fun `parses enterprise links on custom https port and rejects mismatched port or cleartext`() {
        val customPortBase = "https://git.corp.example:8443/"
        assertEquals(
            LitHubRoute.Repo(owner = "acme", name = "service"),
            GitHubDeepLinkParser.parse("https://git.corp.example:8443/acme/service", customPortBase),
        )
        assertEquals(
            LitHubRoute.PrDetail(repoFullName = "acme/service", number = 12),
            GitHubDeepLinkParser.parse("https://git.corp.example:8443/acme/service/pull/12", customPortBase),
        )
        assertEquals(
            LitHubRoute.Inbox,
            GitHubDeepLinkParser.parse("https://git.corp.example:8443/notifications", customPortBase),
        )
        assertNull(GitHubDeepLinkParser.parse("https://git.corp.example/acme/service", customPortBase))
        assertNull(GitHubDeepLinkParser.parse("https://git.corp.example:9443/acme/service", customPortBase))
        assertNull(GitHubDeepLinkParser.parse("http://git.corp.example:8443/acme/service", customPortBase))
        assertNull(GitHubDeepLinkParser.parse("https://git.corp.example/acme/service", "http://git.corp.example/"))
    }

    @Test
    fun `preserves public github and gist parsing when enterprise webBaseUrl is configured`() {
        val customPortBase = "https://git.corp.example:8443/"
        val hex20 = "6cad326836d38bd3a7ae"
        assertEquals(
            LitHubRoute.Repo(owner = "square", name = "okhttp"),
            GitHubDeepLinkParser.parse("https://github.com/square/okhttp", customPortBase),
        )
        assertEquals(
            IssueDetailRoute(owner = "square", repo = "okhttp", number = 1),
            GitHubDeepLinkParser.parse("https://www.github.com/square/okhttp/issues/1", customPortBase),
        )
        assertEquals(
            GistDetailRoute(gistId = hex20, owner = "octocat"),
            GitHubDeepLinkParser.parse("https://gist.github.com/octocat/$hex20", customPortBase),
        )
    }

    @Test
    fun `rejects enterprise host spoofing, userinfo, and unconfigured enterprise hosts`() {
        val enterpriseBase = "https://git.corp.example/"
        val rejectedUrls =
            listOf(
                "https://evil-git.corp.example/acme/service",
                "https://sub.git.corp.example/acme/service",
                "https://git.corp.example.evil.com/acme/service",
                "https://other.corp.example/acme/service",
                "https://git.corp.example@evil.example/acme/service",
                "https://user:pass@git.corp.example/acme/service",
            )
        for (url in rejectedUrls) {
            assertNull("Expected null for $url", GitHubDeepLinkParser.parse(url, enterpriseBase))
        }
        assertNull(GitHubDeepLinkParser.parse("https://git.corp.example/acme/service"))
    }

    @Test
    fun `parses org tab routes and rejects unsupported org subpaths`() {
        assertEquals(
            UserProfileRoute(username = "google", initialTab = UserProfileTab.REPOSITORIES.ordinal),
            GitHubDeepLinkParser.parse("https://github.com/orgs/google/repositories"),
        )
        assertEquals(
            UserProfileRoute(username = "google", initialTab = UserProfileTab.REPOSITORIES.ordinal),
            GitHubDeepLinkParser.parse("https://www.github.com/ORGS/google/REPOSITORIES/"),
        )
        assertEquals(
            UserProfileRoute(username = "google", initialTab = UserProfileTab.MEMBERS.ordinal),
            GitHubDeepLinkParser.parse("https://github.com/orgs/google/people"),
        )
        assertEquals(
            UserProfileRoute(username = "google", initialTab = UserProfileTab.MEMBERS.ordinal),
            GitHubDeepLinkParser.parse("https://github.com/orgs/google/PEOPLE/"),
        )
        assertEquals(
            UserProfileRoute(username = "google", initialTab = UserProfileTab.TEAMS.ordinal),
            GitHubDeepLinkParser.parse("https://github.com/orgs/google/teams"),
        )
        assertEquals(
            UserProfileRoute(username = "google", initialTab = UserProfileTab.TEAMS.ordinal),
            GitHubDeepLinkParser.parse("https://github.com/orgs/google/TEAMS/"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/orgs/google/projects"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/orgs/google/teams/android"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/orgs/bad_org/teams"))
    }

    @Test
    fun `parses repo graphs contributors route and rejects other graphs subpaths`() {
        assertEquals(
            LitHubRoute.RepoPeople(owner = "xihale", repo = "lithub", initialTab = 0),
            GitHubDeepLinkParser.parse("https://github.com/xihale/lithub/graphs/contributors"),
        )
        assertEquals(
            LitHubRoute.RepoPeople(owner = "xihale", repo = "lithub", initialTab = 0),
            GitHubDeepLinkParser.parse("https://www.github.com/xihale/lithub/GRAPHS/CONTRIBUTORS/"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/xihale/lithub/graphs"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/xihale/lithub/graphs/traffic"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/xihale/lithub/graphs/contributors/extra"))
    }

    @Test
    fun `parses topic routes and rejects bare, nested, or invalid topic slugs`() {
        assertEquals(
            LitHubRoute.Search(query = "topic:kotlin"),
            GitHubDeepLinkParser.parse("https://github.com/topics/kotlin"),
        )
        assertEquals(
            LitHubRoute.Search(query = "topic:jetpack-compose"),
            GitHubDeepLinkParser.parse("https://www.github.com/topics/Jetpack-Compose/"),
        )
        assertEquals(
            LitHubRoute.Search(query = "topic:c"),
            GitHubDeepLinkParser.parse("https://github.com/topics/C"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/topics"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/topics/"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/topics/kotlin/extra"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/topics/-leading"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/topics/trailing-"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/topics/bad_topic"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/topics/bad%20topic"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/topics/${"a".repeat(51)}"))
    }

    @Test
    fun `parses pull request commit detail routes and rejects invalid numbers or shas`() {
        val fullSha = "5a8cb5f69d789dddc8cd5efaad9bf953e7ce132b"
        assertEquals(
            LitHubRoute.CommitDetail(owner = "google", repo = "guava", sha = fullSha),
            GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234/commits/$fullSha"),
        )
        assertEquals(
            LitHubRoute.CommitDetail(owner = "google", repo = "guava", sha = "deadbeef1234"),
            GitHubDeepLinkParser.parse("https://www.github.com/google/guava/pulls/1234/COMMITS/deadbeef1234/"),
        )
        assertEquals(
            LitHubRoute.CommitDetail(
                owner = "google",
                repo = "guava",
                sha = fullSha,
                targetCommentId = 123L,
            ),
            GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/42/commits/$fullSha#commitcomment-123"),
        )
        assertEquals(
            LitHubRoute.CommitDetail(owner = "google", repo = "guava", sha = fullSha, targetCommentId = null),
            GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/42/commits/$fullSha#commitcomment-0"),
        )
        assertEquals(
            LitHubRoute.CommitDetail(owner = "google", repo = "guava", sha = fullSha, targetCommentId = null),
            GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/42/commits/$fullSha#commitcomment-abc"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/0/commits/$fullSha"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/abc/commits/$fullSha"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234/commits/$fullSha.patch"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234/commits/$fullSha.diff"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234/commits/bad..sha"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234/commits/bad%20sha"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/google/guava/pull/1234/commits/$fullSha/extra"))
    }

    @Test
    fun `parses enterprise path-based gist routes and rejects bare or invalid gist paths`() {
        val enterpriseBase = "https://git.corp.example/"
        val hex20 = "6cad326836d38bd3a7ae"
        val hex32 = "a1b2c3d4e5f60718293a4b5c6d7e8f90"

        assertEquals(
            GistDetailRoute(gistId = hex20, owner = "octocat"),
            GitHubDeepLinkParser.parse("https://git.corp.example/gist/octocat/$hex20", enterpriseBase),
        )
        assertEquals(
            GistDetailRoute(gistId = hex32, owner = "octocat"),
            GitHubDeepLinkParser.parse("https://git.corp.example/GIST/octocat/$hex32/#file-hello-md", enterpriseBase),
        )
        assertEquals(
            GistDetailRoute(gistId = hex20, owner = null),
            GitHubDeepLinkParser.parse("https://git.corp.example/gist/$hex20", enterpriseBase),
        )
        assertEquals(
            UserProfileRoute(username = "octocat", initialTab = UserProfileTab.GISTS.ordinal),
            GitHubDeepLinkParser.parse("https://git.corp.example/gist/octocat", enterpriseBase),
        )
        assertEquals(
            UserProfileRoute(username = "octocat", initialTab = UserProfileTab.GISTS.ordinal),
            GitHubDeepLinkParser.parse("https://git.corp.example:443/gist/octocat/", enterpriseBase),
        )

        assertNull(GitHubDeepLinkParser.parse("https://git.corp.example/gist", enterpriseBase))
        assertNull(GitHubDeepLinkParser.parse("https://git.corp.example/gist/", enterpriseBase))
        assertNull(GitHubDeepLinkParser.parse("https://git.corp.example/gist/discover", enterpriseBase))
        assertNull(GitHubDeepLinkParser.parse("https://git.corp.example/gist/discover/$hex20", enterpriseBase))
        assertNull(GitHubDeepLinkParser.parse("https://git.corp.example/gist/octocat/$hex20/revisions", enterpriseBase))
        assertNull(GitHubDeepLinkParser.parse("https://git.corp.example/gist/octocat/not-a-gist-id", enterpriseBase))

        // Public github.com/gist remains rejected regardless of configuredWebBaseUrl
        assertNull(GitHubDeepLinkParser.parse("https://github.com/gist"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/gist/sub"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/gist/octocat/$hex20"))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/gist/octocat/$hex20", enterpriseBase))
        assertNull(GitHubDeepLinkParser.parse("https://github.com/gist/octocat/$hex20", "https://github.com"))
        assertNull(GitHubDeepLinkParser.parse("https://www.github.com/gist/octocat/$hex20", enterpriseBase))
    }

    @Test
    fun `parses enterprise subdomain gist routes and enforces configured host and port`() {
        val enterpriseBase = "https://git.corp.example/"
        val customPortBase = "https://git.corp.example:8443/"
        val hex20 = "6cad326836d38bd3a7ae"
        val hex32 = "a1b2c3d4e5f60718293a4b5c6d7e8f90"

        assertEquals(
            GistDetailRoute(gistId = hex20, owner = "octocat"),
            GitHubDeepLinkParser.parse("https://gist.git.corp.example/octocat/$hex20", enterpriseBase),
        )
        assertEquals(
            GistDetailRoute(gistId = hex32, owner = null),
            GitHubDeepLinkParser.parse("https://gist.git.corp.example/$hex32/", enterpriseBase),
        )
        assertEquals(
            UserProfileRoute(username = "octocat", initialTab = UserProfileTab.GISTS.ordinal),
            GitHubDeepLinkParser.parse("https://gist.git.corp.example/octocat", enterpriseBase),
        )
        assertEquals(
            GistDetailRoute(gistId = hex20, owner = "octocat"),
            GitHubDeepLinkParser.parse("https://gist.git.corp.example:443/octocat/$hex20", enterpriseBase),
        )

        // Custom HTTPS port support for both path-based and subdomain GHES Gist URLs
        assertEquals(
            GistDetailRoute(gistId = hex20, owner = "octocat"),
            GitHubDeepLinkParser.parse("https://git.corp.example:8443/gist/octocat/$hex20", customPortBase),
        )
        assertEquals(
            GistDetailRoute(gistId = hex20, owner = "octocat"),
            GitHubDeepLinkParser.parse("https://gist.git.corp.example:8443/octocat/$hex20", customPortBase),
        )
        assertEquals(
            UserProfileRoute(username = "octocat", initialTab = UserProfileTab.GISTS.ordinal),
            GitHubDeepLinkParser.parse("https://gist.git.corp.example:8443/octocat", customPortBase),
        )

        // Rejects missing config, cleartext config, mismatched port, cleartext custom port, and reserved/unsupported
        assertNull(GitHubDeepLinkParser.parse("https://gist.git.corp.example/octocat/$hex20"))
        assertNull(
            GitHubDeepLinkParser.parse("https://gist.git.corp.example/octocat/$hex20", "http://git.corp.example/"),
        )
        assertNull(GitHubDeepLinkParser.parse("https://gist.git.corp.example/octocat/$hex20", customPortBase))
        assertNull(GitHubDeepLinkParser.parse("https://gist.git.corp.example:9443/octocat/$hex20", customPortBase))
        assertNull(GitHubDeepLinkParser.parse("http://gist.git.corp.example:8443/octocat/$hex20", customPortBase))
        assertNull(GitHubDeepLinkParser.parse("http://git.corp.example:8443/gist/octocat/$hex20", customPortBase))
        assertNull(GitHubDeepLinkParser.parse("https://gist.git.corp.example/discover", enterpriseBase))
        assertNull(GitHubDeepLinkParser.parse("https://gist.git.corp.example/octocat/$hex20/revisions", enterpriseBase))
        assertNull(GitHubDeepLinkParser.parse("https://gist.www.github.com/octocat/$hex20", "https://www.github.com"))
        assertNull(
            GitHubDeepLinkParser.parse("https://gist.gist.corp.example/octocat/$hex20", "https://gist.corp.example"),
        )
    }

    @Test
    fun `resolves enterprise gist fallback URLs and rejects invalid gist hosts or ports`() {
        val enterpriseBase = "https://git.corp.example/"
        val customPortBase = "https://git.corp.example:8443/"
        val hex20 = "6cad326836d38bd3a7ae"

        assertEquals(
            "https://gist.git.corp.example/octocat/$hex20/revisions",
            GitHubDeepLinkParser.resolveAllowedFallbackUrl(
                "https://gist.git.corp.example/octocat/$hex20/revisions",
                enterpriseBase,
            ),
        )
        assertEquals(
            "https://gist.git.corp.example/discover",
            GitHubDeepLinkParser.resolveAllowedFallbackUrl("http://gist.git.corp.example/discover", enterpriseBase),
        )
        assertEquals(
            "https://git.corp.example/gist/octocat/$hex20/revisions",
            GitHubDeepLinkParser.resolveAllowedFallbackUrl(
                "https://git.corp.example/gist/octocat/$hex20/revisions",
                enterpriseBase,
            ),
        )
        assertEquals(
            "https://gist.git.corp.example:8443/octocat/$hex20/revisions",
            GitHubDeepLinkParser.resolveAllowedFallbackUrl(
                "https://gist.git.corp.example:8443/octocat/$hex20/revisions",
                customPortBase,
            ),
        )

        val rejectedCases =
            listOf(
                "https://gist.git.corp.example/octocat/$hex20/revisions" to null,
                "https://gist.git.corp.example/octocat/$hex20/revisions" to customPortBase,
                "https://gist.git.corp.example:9443/octocat/$hex20/revisions" to customPortBase,
                "http://gist.git.corp.example:8443/octocat/$hex20/revisions" to customPortBase,
                "https://gist.www.github.com/discover" to "https://www.github.com",
                "https://gist.gist.corp.example/discover" to "https://gist.corp.example",
            )
        for ((url, base) in rejectedCases) {
            assertNull(
                "Expected null for $url with base $base",
                GitHubDeepLinkParser.resolveAllowedFallbackUrl(url, base),
            )
        }
    }
}
