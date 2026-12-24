package com.lithub.android.core.data

import com.lithub.android.core.database.FollowingEventEntity
import com.lithub.android.core.database.NotificationEntity
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.EventTarget
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.network.GitHubCommitAuthorDto
import com.lithub.android.core.network.GitHubCommitDto
import com.lithub.android.core.network.GitHubCommitInnerDto
import com.lithub.android.core.network.GitHubEventCommentRefDto
import com.lithub.android.core.network.GitHubEventDiscussionRefDto
import com.lithub.android.core.network.GitHubEventDto
import com.lithub.android.core.network.GitHubEventNumberRefDto
import com.lithub.android.core.network.GitHubEventPayloadDto
import com.lithub.android.core.network.GitHubEventReleaseRefDto
import com.lithub.android.core.network.GitHubEventRepoDto
import com.lithub.android.core.network.GitHubGistDto
import com.lithub.android.core.network.GitHubGistFileDto
import com.lithub.android.core.network.GitHubIssueCommentDto
import com.lithub.android.core.network.GitHubIssueDto
import com.lithub.android.core.network.GitHubLabelDto
import com.lithub.android.core.network.GitHubMilestoneDto
import com.lithub.android.core.network.GitHubOwnerDto
import com.lithub.android.core.network.GitHubPullRequestBranchDto
import com.lithub.android.core.network.GitHubPullRequestBranchRepoDto
import com.lithub.android.core.network.GitHubPullRequestDto
import com.lithub.android.core.network.GitHubReactionsDto
import com.lithub.android.core.network.GitHubReleaseAssetDto
import com.lithub.android.core.network.GitHubReleaseDto
import com.lithub.android.core.network.GitHubRepoDto
import com.lithub.android.core.network.GitHubSearchIssueItemDto
import com.lithub.android.core.network.GitHubUserDto
import com.lithub.android.core.network.GitHubWorkflowJobsResponseDto
import com.lithub.android.core.network.GitHubWorkflowRunsResponseDto
import com.lithub.android.core.network.RepoPermissionsDto
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubMappersTest {

    @Test
    fun `maps user dto to profile detail with fallback name and flags`() {
        val dto = GitHubUserDto(
            id = 42,
            login = "octocat",
            name = null,
            avatarUrl = "https://avatars.example/octocat.png",
            bio = "GitHub mascot",
            type = "Organization",
            company = "@github",
            location = "San Francisco",
            blog = "https://github.blog",
            email = "octo@github.com",
            twitterUsername = "github",
            publicRepos = 12,
            publicGists = 5,
            privateGists = 3,
            followers = 999,
            following = 10,
            createdAt = "2011-01-25T18:44:36Z",
        )

        val profile = dto.toUserProfileDetail(isFollowing = true, isCurrentUser = false)
        assertEquals("octocat", profile.login)
        assertEquals("octocat", profile.name)
        assertEquals("Organization", profile.type)
        assertEquals(5, profile.publicGists)
        assertEquals(0, profile.privateGists)
        assertEquals(5, profile.totalGists)
        assertEquals(10, profile.following)
        assertTrue(profile.isFollowing)
        assertFalse(profile.isCurrentUser)

        val ownProfile = dto.toUserProfileDetail(isFollowing = false, isCurrentUser = true)
        assertEquals(3, ownProfile.privateGists)
        assertEquals(8, ownProfile.totalGists)
    }

    @Test
    fun `splits commit message into headline and body with 7-char short sha`() {
        val dto = GitHubCommitDto(
            sha = "abcdef1234567890",
            commit = GitHubCommitInnerDto(
                message = "feat: add commit viewer\n\nSupports unified diff hunks.\nIncludes stats.",
                author = GitHubCommitAuthorDto(name = "Ada", date = "2026-01-01T00:00:00Z"),
            ),
            author = GitHubOwnerDto(login = "ada", avatarUrl = "https://avatars.example/ada.png"),
        )

        val summary = dto.toCommitSummary()
        assertEquals("abcdef1", summary.shortSha)
        assertEquals("feat: add commit viewer", summary.messageHeadline)
        assertEquals("Supports unified diff hunks.\nIncludes stats.", summary.messageBody)
        assertEquals("Ada", summary.authorName)
        assertEquals("ada", summary.authorLogin)
    }

    @Test
    fun `maps issue dto and non-zero reactions cleanly`() {
        val dto = GitHubIssueDto(
            id = 101,
            number = 7,
            title = "Fix dark mode contrast",
            body = "Details here",
            state = "closed",
            user = GitHubOwnerDto(login = "dev", avatarUrl = "https://avatars.example/dev.png"),
            labels = listOf(GitHubLabelDto(name = "bug"), GitHubLabelDto(name = "ui")),
            assignees = listOf(GitHubOwnerDto(login = "maintainer")),
            milestone = GitHubMilestoneDto(title = "v1.2"),
            comments = 3,
            pullRequest = JsonObject(emptyMap()),
            reactions = GitHubReactionsDto(plusOne = 4, heart = 2, rocket = 0),
        )

        val summary = dto.toIssueSummary(owner = "org", repo = "app")
        assertEquals("CLOSED", summary.state)
        assertTrue(summary.isPullRequest)
        assertEquals(listOf("bug", "ui"), summary.labels)

        val detail = dto.toIssueDetail(owner = "org", repo = "app")
        assertEquals(listOf("maintainer"), detail.assignees)
        assertEquals("v1.2", detail.milestone)
        assertEquals(mapOf("+1" to 4, "heart" to 2), detail.reactions)
        assertEquals("https://avatars.example/dev.png", detail.authorAvatarUrl)
    }

    @Test
    fun `plumbs authorAvatarUrl into PR detail, PR summary, and timeline comments`() {
        val prDetail = GitHubPullRequestDto(
            id = 55,
            number = 12,
            title = "Add avatar support",
            user = GitHubOwnerDto(login = "alice", avatarUrl = "https://avatars.example/alice.png"),
        ).toPullRequestDetail(
            repoFullName = "org/repo",
            comments = emptyList(),
            checks = PrCheckSummary(passed = 0, total = 0, status = CheckStatus.PENDING),
        )
        assertEquals("https://avatars.example/alice.png", prDetail.authorAvatarUrl)

        val prSummary = GitHubSearchIssueItemDto(
            id = 56,
            number = 13,
            title = "Fix 401 loop",
            user = GitHubOwnerDto(login = "bob", avatarUrl = "https://avatars.example/bob.png"),
            repositoryUrl = "https://api.github.com/repos/org/repo",
        ).toPullRequestSummary()
        assertEquals("https://avatars.example/bob.png", prSummary.authorAvatarUrl)

        val comment = GitHubIssueCommentDto(
            id = 77,
            user = GitHubOwnerDto(login = "carol", avatarUrl = "https://avatars.example/carol.png"),
            authorAssociation = "MEMBER",
            body = "LGTM!",
        ).toTimelineComment()
        assertEquals("https://avatars.example/carol.png", comment.authorAvatarUrl)
    }

    @Test
    fun `maps event, gist, and release dtos`() {
        val event = GitHubEventDto(
            id = "e1",
            type = "PullRequestEvent",
            actor = GitHubOwnerDto(login = "alice", avatarUrl = "https://avatars.example/a.png"),
            repo = GitHubEventRepoDto(name = "org/repo"),
            payload = GitHubEventPayloadDto(action = "opened", pullRequest = GitHubEventNumberRefDto(number = 15)),
        ).toGitHubEventItem()
        assertEquals("opened pull request #15 in org/repo", event.summary)

        val gist = GitHubGistDto(
            id = "g1",
            description = "Snippet",
            public = false,
            comments = 2,
            files = mapOf(
                "Main.kt" to
                    GitHubGistFileDto(filename = "Main.kt", language = "Kotlin", size = 42, content = "fun main() {}"),
            ),
        ).toGistSummary()
        assertFalse(gist.isPublic)
        assertEquals(1, gist.files.size)
        assertEquals("fun main() {}", gist.files.single().content)

        val release = GitHubReleaseDto(
            id = 9,
            tagName = "v2.0.0",
            name = "",
            prerelease = true,
            assets = listOf(
                GitHubReleaseAssetDto(
                    name = "app.apk",
                    size = 1024,
                    downloadCount = 50,
                    browserDownloadUrl = "https://example/app.apk",
                ),
            ),
        ).toReleaseItem()
        assertEquals("v2.0.0", release.name)
        assertTrue(release.isPrerelease)
        assertEquals("app.apk", release.assets.single().name)
    }

    @Test
    fun `computes PR detail permissions from repo permissions and viewer login`() {
        val openPr = GitHubPullRequestDto(
            id = 200,
            number = 42,
            title = "Refactor parser",
            state = "open",
            user = GitHubOwnerDto(login = "alice"),
        )
        val checks = PrCheckSummary(passed = 0, total = 0, status = CheckStatus.PENDING)

        val maintainerView = openPr.toPullRequestDetail(
            repoFullName = "org/repo",
            comments = emptyList(),
            checks = checks,
            repoPermissions = RepoPermissionsDto(push = true, pull = true),
            viewerLogin = "bob",
        )
        assertTrue(maintainerView.viewerCanMerge)
        assertTrue(maintainerView.viewerCanClose)
        assertTrue(maintainerView.viewerCanReview)
        assertFalse(maintainerView.isViewerAuthor)

        val authorReadOnlyView = openPr.toPullRequestDetail(
            repoFullName = "org/repo",
            comments = emptyList(),
            checks = checks,
            repoPermissions = RepoPermissionsDto(pull = true),
            viewerLogin = "ALICE",
        )
        assertFalse(authorReadOnlyView.viewerCanMerge)
        assertTrue(authorReadOnlyView.viewerCanClose)
        assertFalse(authorReadOnlyView.viewerCanReview)
        assertTrue(authorReadOnlyView.isViewerAuthor)

        val closedPr = openPr.copy(state = "closed")
        val closedMaintainerView = closedPr.toPullRequestDetail(
            repoFullName = "org/repo",
            comments = emptyList(),
            checks = checks,
            repoPermissions = RepoPermissionsDto(admin = true),
            viewerLogin = "bob",
        )
        assertFalse(closedMaintainerView.viewerCanMerge)
        assertTrue(closedMaintainerView.viewerCanClose)
        assertFalse(closedMaintainerView.viewerCanReview)
        assertFalse(closedMaintainerView.isViewerAuthor)

        val signedOutView = openPr.toPullRequestDetail(
            repoFullName = "org/repo",
            comments = emptyList(),
            checks = checks,
            repoPermissions = null,
            viewerLogin = null,
        )
        assertFalse(signedOutView.viewerCanMerge)
        assertFalse(signedOutView.viewerCanClose)
        assertFalse(signedOutView.viewerCanReview)
        assertFalse(signedOutView.isViewerAuthor)

        val externalViewerView = openPr.toPullRequestDetail(
            repoFullName = "org/repo",
            comments = emptyList(),
            checks = checks,
            repoPermissions = RepoPermissionsDto(pull = true),
            viewerLogin = "charlie",
        )
        assertFalse(externalViewerView.viewerCanMerge)
        assertFalse(externalViewerView.viewerCanClose)
        assertFalse(externalViewerView.viewerCanReview)
        assertFalse(externalViewerView.isViewerAuthor)

        val triageCollaboratorView = openPr.toPullRequestDetail(
            repoFullName = "org/repo",
            comments = emptyList(),
            checks = checks,
            repoPermissions = RepoPermissionsDto(triage = true, pull = true),
            viewerLogin = "charlie",
        )
        assertFalse(triageCollaboratorView.viewerCanMerge)
        assertFalse(triageCollaboratorView.viewerCanClose)
        assertTrue(triageCollaboratorView.viewerCanReview)
        assertFalse(triageCollaboratorView.isViewerAuthor)

        val requestedReviewerPr = openPr.copy(
            requestedReviewers = listOf(GitHubUserDto(login = "Charlie")),
        )
        val requestedReviewerView = requestedReviewerPr.toPullRequestDetail(
            repoFullName = "org/repo",
            comments = emptyList(),
            checks = checks,
            repoPermissions = RepoPermissionsDto(pull = true),
            viewerLogin = "charlie",
        )
        assertFalse(requestedReviewerView.viewerCanMerge)
        assertFalse(requestedReviewerView.viewerCanClose)
        assertTrue(requestedReviewerView.viewerCanReview)
        assertTrue(requestedReviewerView.isReviewRequested)
        assertFalse(requestedReviewerView.isViewerAuthor)
    }

    @Test
    fun `maps headRepoFullName and viewerCanWrite on merged PR details`() {
        val checks = PrCheckSummary(passed = 0, total = 0, status = CheckStatus.PENDING)
        val mergedSameRepoPr = GitHubPullRequestDto(
            id = 201,
            number = 43,
            title = "Merge feature",
            state = "closed",
            merged = true,
            user = GitHubOwnerDto(login = "alice"),
            head = GitHubPullRequestBranchDto(
                ref = "feat/cleanup",
                sha = "sha1",
                repo = GitHubPullRequestBranchRepoDto(fullName = "org/repo"),
            ),
            base = GitHubPullRequestBranchDto(
                ref = "main",
                sha = "sha0",
                repo = GitHubPullRequestBranchRepoDto(fullName = "org/repo"),
            ),
        )

        val mergedMaintainerView = mergedSameRepoPr.toPullRequestDetail(
            repoFullName = "org/repo",
            comments = emptyList(),
            checks = checks,
            repoPermissions = RepoPermissionsDto(push = true, pull = true),
            viewerLogin = "bob",
        )
        assertEquals("org/repo", mergedMaintainerView.headRepoFullName)
        assertFalse(mergedMaintainerView.viewerCanMerge)
        assertTrue(mergedMaintainerView.viewerCanWrite)

        val mergedForkPr = mergedSameRepoPr.copy(
            head = GitHubPullRequestBranchDto(
                ref = "feat/external",
                sha = "sha2",
                repo = GitHubPullRequestBranchRepoDto(fullName = "external/repo"),
            ),
        )
        val forkView = mergedForkPr.toPullRequestDetail(
            repoFullName = "org/repo",
            comments = emptyList(),
            checks = checks,
            repoPermissions = RepoPermissionsDto(pull = true),
            viewerLogin = "charlie",
        )
        assertEquals("external/repo", forkView.headRepoFullName)
        assertFalse(forkView.viewerCanWrite)

        val deletedForkPr = mergedSameRepoPr.copy(
            head = GitHubPullRequestBranchDto(ref = "feat/gone", sha = "sha3", repo = null),
        )
        val deletedForkView = deletedForkPr.toPullRequestDetail(
            repoFullName = "org/repo",
            comments = emptyList(),
            checks = checks,
        )
        assertEquals(null, deletedForkView.headRepoFullName)
    }

    @Test
    fun `computes issue detail viewerCanEdit from author or triage-write permissions`() {
        val issue = GitHubIssueDto(
            id = 300,
            number = 99,
            title = "Crash on launch",
            state = "open",
            user = GitHubOwnerDto(login = "alice"),
        )

        assertTrue(
            issue.toIssueDetail(
                owner = "org",
                repo = "repo",
                repoPermissions = RepoPermissionsDto(pull = true),
                viewerLogin = "alice",
            ).viewerCanEdit,
        )
        assertTrue(
            issue.toIssueDetail(
                owner = "org",
                repo = "repo",
                repoPermissions = RepoPermissionsDto(triage = true, pull = true),
                viewerLogin = "bob",
            ).viewerCanEdit,
        )
        assertFalse(
            issue.toIssueDetail(
                owner = "org",
                repo = "repo",
                repoPermissions = RepoPermissionsDto(pull = true),
                viewerLogin = "bob",
            ).viewerCanEdit,
        )
        assertFalse(
            issue.toIssueDetail(
                owner = "org",
                repo = "repo",
                repoPermissions = null,
                viewerLogin = null,
            ).viewerCanEdit,
        )
    }

    @Test
    fun `deserializes real github actions json with null fields and maps workflow runs cleanly`() {
        val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            isLenient = true
        }
        val rawPayload = """
            {
              "total_count": 4,
              "workflow_runs": [
                {
                  "id": 50111826291,
                  "name": "Release",
                  "head_branch": "v0.0.1-beta.49",
                  "display_title": "chore(release): prepare v0.0.1-beta.49",
                  "run_number": 57,
                  "event": "push",
                  "status": "completed",
                  "conclusion": "success",
                  "html_url": "https://github.com/xihale/goke/actions/runs/50111826291",
                  "created_at": "2026-12-17T17:17:33Z",
                  "updated_at": "2026-12-17T17:21:33Z",
                  "actor": {
                    "login": "xihale",
                    "avatar_url": "https://avatars.githubusercontent.com/u/62087089?v=4"
                  }
                },
                {
                  "id": 50111826292,
                  "name": "CI",
                  "head_branch": "main",
                  "display_title": "feat: add actions support",
                  "run_number": 58,
                  "event": "pull_request",
                  "status": "in_progress",
                  "conclusion": null,
                  "html_url": "https://github.com/xihale/goke/actions/runs/50111826292",
                  "created_at": "2026-12-18T01:00:00Z",
                  "updated_at": "2026-12-18T01:02:00Z",
                  "actor": null
                },
                {
                  "id": 50111826293,
                  "name": "Lint",
                  "head_branch": null,
                  "display_title": null,
                  "run_number": 59,
                  "event": "schedule",
                  "status": "completed",
                  "conclusion": "failure",
                  "html_url": "https://github.com/xihale/goke/actions/runs/50111826293",
                  "created_at": "2026-12-17T12:00:00Z",
                  "updated_at": null
                },
                {
                  "id": 50111826294,
                  "name": null,
                  "head_branch": null,
                  "display_title": null,
                  "run_number": 60,
                  "event": "workflow_dispatch",
                  "status": "completed",
                  "conclusion": "cancelled",
                  "html_url": null
                }
              ]
            }
        """.trimIndent()

        val decoded = json.decodeFromString<GitHubWorkflowRunsResponseDto>(rawPayload)
        assertEquals(4, decoded.totalCount)
        assertEquals(4, decoded.workflowRuns.size)

        val mapped = decoded.workflowRuns.map { it.toWorkflowRunItem() }

        assertEquals("50111826291", mapped[0].id)
        assertEquals("Release", mapped[0].name)
        assertEquals("chore(release): prepare v0.0.1-beta.49", mapped[0].displayTitle)
        assertEquals(57, mapped[0].runNumber)
        assertEquals("v0.0.1-beta.49", mapped[0].branch)
        assertEquals("push", mapped[0].event)
        assertEquals(CheckStatus.PASSING, mapped[0].status)
        assertEquals("success", mapped[0].conclusion)
        assertEquals("xihale", mapped[0].actorLogin)
        assertEquals("https://github.com/xihale/goke/actions/runs/50111826291", mapped[0].htmlUrl)

        assertEquals(CheckStatus.RUNNING, mapped[1].status)
        assertEquals(null, mapped[1].conclusion)
        assertEquals("", mapped[1].actorLogin)

        assertEquals(CheckStatus.FAILING, mapped[2].status)
        assertEquals("Lint", mapped[2].displayTitle)
        assertEquals("", mapped[2].branch)

        assertEquals("Workflow", mapped[3].name)
        assertEquals("Workflow", mapped[3].displayTitle)
        assertEquals(CheckStatus.PENDING, mapped[3].status)
        assertEquals("cancelled", mapped[3].conclusion)
        assertEquals("", mapped[3].htmlUrl)
    }

    @Test
    fun `deserializes real github actions jobs and steps json with duration calculation and nulls`() {
        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }
        val rawPayload = """
            {
              "total_count": 2,
              "jobs": [
                {
                  "id": 9001001,
                  "run_id": 50111826291,
                  "name": "Build & Test",
                  "status": "completed",
                  "conclusion": "failure",
                  "started_at": "2026-12-17T10:00:00Z",
                  "completed_at": "2026-12-17T10:02:14Z",
                  "runner_name": "GitHub Actions 4",
                  "html_url": "https://github.com/xihale/lithub/actions/runs/50111826291/job/9001001",
                  "steps": [
                    {
                      "name": "Run tests",
                      "status": "completed",
                      "conclusion": "failure",
                      "number": 2,
                      "started_at": "2026-12-17T10:00:15Z",
                      "completed_at": "2026-12-17T10:02:14Z"
                    },
                    {
                      "name": "Checkout",
                      "status": "completed",
                      "conclusion": "success",
                      "number": 1,
                      "started_at": "2026-12-17T10:00:00Z",
                      "completed_at": "2026-12-17T10:00:12Z"
                    }
                  ]
                },
                {
                  "id": 9001002,
                  "run_id": 50111826291,
                  "name": "Deploy",
                  "status": "in_progress",
                  "conclusion": null,
                  "started_at": "2026-12-17T10:03:00Z",
                  "completed_at": null,
                  "runner_name": null,
                  "html_url": null,
                  "steps": [
                    {
                      "name": "Upload artifact",
                      "status": "in_progress",
                      "conclusion": null,
                      "number": 1,
                      "started_at": "2026-12-17T10:03:01Z",
                      "completed_at": null
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        val decoded = json.decodeFromString<GitHubWorkflowJobsResponseDto>(rawPayload)
        assertEquals(2, decoded.totalCount)
        assertEquals(2, decoded.jobs.size)

        val mapped = decoded.jobs.map { it.toWorkflowJobItem() }

        val first = mapped[0]
        assertEquals(9001001L, first.id)
        assertEquals("Build & Test", first.name)
        assertEquals("completed", first.status)
        assertEquals("failure", first.conclusion)
        assertEquals("GitHub Actions 4", first.runnerName)
        assertEquals(134L, first.durationSeconds)
        assertEquals("https://github.com/xihale/lithub/actions/runs/50111826291/job/9001001", first.htmlUrl)
        assertEquals(2, first.steps.size)
        // Sorted by step number
        assertEquals(1, first.steps[0].number)
        assertEquals("Checkout", first.steps[0].name)
        assertEquals("success", first.steps[0].conclusion)
        assertEquals(12L, first.steps[0].durationSeconds)
        assertEquals(2, first.steps[1].number)
        assertEquals("Run tests", first.steps[1].name)
        assertEquals("failure", first.steps[1].conclusion)
        assertEquals(119L, first.steps[1].durationSeconds)

        val second = mapped[1]
        assertEquals(9001002L, second.id)
        assertEquals("in_progress", second.status)
        assertEquals(null, second.conclusion)
        assertEquals(null, second.runnerName)
        assertEquals(null, second.durationSeconds)
        assertEquals("", second.htmlUrl)
        assertEquals(1, second.steps.size)
        assertEquals(null, second.steps[0].conclusion)
        assertEquals(null, second.steps[0].durationSeconds)
    }

    @Test
    fun `strips ansi escape sequences and keeps tail when job logs exceed byte cap`() {
        val rawLog = "2026-12-17T10:01:00Z \u001B[31;1m##[error]Test failed\u001B[0m\n" +
            "2026-12-17T10:01:01Z \u001B[32mDone\u001B[0m"
        val cleaned = stripAnsiEscapeSequences(rawLog)
        assertEquals(
            "2026-12-17T10:01:00Z ##[error]Test failed\n2026-12-17T10:01:01Z Done",
            cleaned,
        )

        val oversized = "A".repeat(40) + "\u001B[31mTAIL_FAILURE\u001B[0m"
        val capped = readWorkflowJobLogs(oversized.byteInputStream(), maxBytes = 25)
        assertTrue(capped.startsWith("... (showing last 512 KB of logs) ...\n"))
        assertTrue(capped.endsWith("TAIL_FAILURE"))
        assertFalse(capped.contains("\u001B["))
    }

    @Test
    fun `maps GitHubRepoDto to RepoSettings and RepoSummary admin flag`() {
        val dto = GitHubRepoDto(
            id = 42L,
            name = "lithub",
            fullName = "octocat/lithub",
            owner = GitHubOwnerDto(login = "octocat"),
            description = "Android GitHub client",
            homepage = "https://lithub.dev",
            defaultBranch = "develop",
            private = true,
            permissions = RepoPermissionsDto(admin = true, push = true, pull = true),
            hasIssues = true,
            hasProjects = false,
            hasWiki = false,
            hasDiscussions = true,
            isTemplate = true,
            allowMergeCommit = false,
            allowSquashMerge = true,
            allowRebaseMerge = true,
            deleteBranchOnMerge = true,
            archived = true,
            topics = listOf("android", "compose"),
        )

        val summary = dto.toSummary(isPinned = false, isStarred = false)
        assertEquals(true, summary.viewerIsAdmin)
        assertEquals(true, summary.viewerCanPush)
        assertTrue(summary.isArchived)

        val settings = dto.toRepoSettings()
        assertEquals("octocat", settings.owner)
        assertEquals("lithub", settings.name)
        assertEquals("Android GitHub client", settings.description)
        assertEquals("https://lithub.dev", settings.homepage)
        assertEquals("develop", settings.defaultBranch)
        assertTrue(settings.isPrivate)
        assertTrue(settings.isArchived)
        assertTrue(settings.isTemplate)
        assertTrue(settings.hasIssues)
        assertFalse(settings.hasProjects)
        assertFalse(settings.hasWiki)
        assertTrue(settings.hasDiscussions)
        assertFalse(settings.allowMergeCommit)
        assertTrue(settings.allowSquashMerge)
        assertTrue(settings.allowRebaseMerge)
        assertTrue(settings.deleteBranchOnMerge)
        assertEquals(listOf("android", "compose"), settings.topics)
        assertTrue(settings.viewerIsAdmin)
    }

    @Test
    fun `maps timeline events with references, issue types, commits, and state reasons`() {
        val crossRef = Json.parseToJsonElement(
            """
            {
              "event": "cross-referenced",
              "actor": { "login": "xihale" },
              "created_at": "2026-12-14T08:03:19Z",
              "source": {
                "issue": {
                  "number": 511,
                  "title": "fix: Shizuku workaround",
                  "state": "closed",
                  "html_url": "https://github.com/D4vidDf/HyperBridge/pull/511",
                  "pull_request": {}
                }
              }
            }
            """.trimIndent(),
        ) as JsonObject
        val mappedCrossRef = crossRef.toPrTimelineEvent(0)!!
        assertEquals("cross-referenced", mappedCrossRef.eventType)
        assertEquals("xihale", mappedCrossRef.actorLogin)
        assertEquals(511, mappedCrossRef.referenceNumber)
        assertEquals("fix: Shizuku workaround", mappedCrossRef.referenceTitle)
        assertEquals("https://github.com/D4vidDf/HyperBridge/pull/511", mappedCrossRef.referenceUrl)
        assertTrue(mappedCrossRef.referenceIsPullRequest)
        assertEquals("closed", mappedCrossRef.referenceState)

        val sha = "dac2c24fc1f51df9e6facb11170a6d9f269b34d8"
        val referenced = Json.parseToJsonElement(
            """
            {
              "event": "referenced",
              "actor": { "login": "D4vidDf" },
              "commit_id": "$sha",
              "commit_url": "https://api.github.com/repos/D4vidDf/HyperBridge/commits/$sha"
            }
            """.trimIndent(),
        ) as JsonObject
        val mappedRef = referenced.toPrTimelineEvent(1)!!
        assertEquals("dac2c24fc1f51df9e6facb11170a6d9f269b34d8", mappedRef.commitSha)
        assertEquals(
            "https://github.com/D4vidDf/HyperBridge/commit/dac2c24fc1f51df9e6facb11170a6d9f269b34d8",
            mappedRef.commitUrl,
        )

        val issueType = Json.parseToJsonElement(
            """
            {
              "event": "issue_type_added",
              "actor": { "login": "D4vidDf" },
              "issue_type": { "name": "Bug", "color": "red" }
            }
            """.trimIndent(),
        ) as JsonObject
        val mappedType = issueType.toPrTimelineEvent(2)!!
        assertEquals("Bug", mappedType.issueTypeName)
        assertEquals("red", mappedType.issueTypeColor)

        val connected = Json.parseToJsonElement(
            """
            {
              "event": "connected",
              "actor": { "login": "D4vidDf" },
              "subject": {
                "type": "pull_request",
                "number": 511,
                "title": "fix: Shizuku workaround",
                "state": "merged",
                "repository": { "full_name": "D4vidDf/HyperBridge" },
                "url": "https://github.com/D4vidDf/HyperBridge/pulls/511"
              }
            }
            """.trimIndent(),
        ) as JsonObject
        val mappedConnected = connected.toPrTimelineEvent(3)!!
        assertEquals("https://github.com/D4vidDf/HyperBridge/pull/511", mappedConnected.referenceUrl)
        assertEquals("D4vidDf/HyperBridge", mappedConnected.referenceRepoFullName)
        assertTrue(mappedConnected.referenceIsPullRequest)
        assertEquals("merged", mappedConnected.referenceState)

        val closed = Json.parseToJsonElement(
            """
            {
              "event": "closed",
              "actor": { "login": "D4vidDf" },
              "state_reason": "completed"
            }
            """.trimIndent(),
        ) as JsonObject
        assertEquals("completed", closed.toPrTimelineEvent(4)!!.stateReason)
    }

    @Test
    fun `mapNotificationReason maps canonical GitHub reasons and falls back to OTHER`() {
        assertEquals(NotificationReason.REVIEW_REQUESTED, mapNotificationReason("review_requested"))
        assertEquals(NotificationReason.MENTION, mapNotificationReason("mention"))
        assertEquals(NotificationReason.TEAM_MENTION, mapNotificationReason("team_mention"))
        assertEquals(NotificationReason.ASSIGN, mapNotificationReason("assign"))
        assertEquals(NotificationReason.COMMENT, mapNotificationReason("comment"))
        assertEquals(NotificationReason.CI_ACTIVITY, mapNotificationReason("ci_activity"))
        assertEquals(NotificationReason.STATE_CHANGE, mapNotificationReason("state_change"))
        assertEquals(NotificationReason.SUBSCRIBED, mapNotificationReason("subscribed"))
        assertEquals(NotificationReason.AUTHOR, mapNotificationReason("author"))
        assertEquals(NotificationReason.SECURITY_ALERT, mapNotificationReason("security_alert"))
        assertEquals(NotificationReason.MANUAL, mapNotificationReason("manual"))
        assertEquals(NotificationReason.INVITATION, mapNotificationReason("invitation"))
        assertEquals(NotificationReason.APPROVAL_REQUESTED, mapNotificationReason("approval_requested"))

        // Case-insensitive and whitespace-tolerant
        assertEquals(NotificationReason.SUBSCRIBED, mapNotificationReason(" SUBSCRIBED "))
        assertEquals(NotificationReason.SECURITY_ALERT, mapNotificationReason("Security_Alert"))

        // Unknown / future / blank values fall back to OTHER, not MENTION
        assertEquals(NotificationReason.OTHER, mapNotificationReason("unknown_future_reason"))
        assertEquals(NotificationReason.OTHER, mapNotificationReason(""))
        assertEquals(NotificationReason.OTHER, mapNotificationReason("   "))
    }

    @Test
    fun `NotificationEntity toModel preserves known reasons and falls back to OTHER on unknown value`() {
        val baseEntity = NotificationEntity(
            id = "n1",
            repoFullName = "octocat/hello-world",
            title = "Watched repo update",
            subjectType = "Issue",
            subjectNumber = 42,
            reason = NotificationReason.SUBSCRIBED.name,
            authorLogin = "octocat",
            updatedAtRelative = "5m ago",
            isUnread = true,
            isSaved = false,
            isDone = false,
            groupSection = "TODAY",
        )

        assertEquals(NotificationReason.SUBSCRIBED, baseEntity.toModel().reason)
        assertEquals(
            NotificationReason.TEAM_MENTION,
            baseEntity.copy(reason = NotificationReason.TEAM_MENTION.name).toModel().reason,
        )
        assertEquals(
            NotificationReason.SECURITY_ALERT,
            baseEntity.copy(reason = NotificationReason.SECURITY_ALERT.name).toModel().reason,
        )
        assertEquals(
            NotificationReason.APPROVAL_REQUESTED,
            baseEntity.copy(reason = NotificationReason.APPROVAL_REQUESTED.name).toModel().reason,
        )
        assertEquals(
            NotificationReason.OTHER,
            baseEntity.copy(reason = "LEGACY_OR_FUTURE_REASON").toModel().reason,
        )
    }

    @Test
    fun `toGitHubEventItem populates typed EventTarget for all supported event types`() {
        val baseRepo = GitHubEventRepoDto(name = "octocat/hello-world")
        val baseActor = GitHubOwnerDto(login = "alice", avatarUrl = "https://avatars.example/a.png")

        val prEvent = GitHubEventDto(
            id = "pr-1",
            type = "PullRequestEvent",
            actor = baseActor,
            repo = baseRepo,
            payload = GitHubEventPayloadDto(action = "opened", pullRequest = GitHubEventNumberRefDto(number = 42)),
        ).toGitHubEventItem()
        assertEquals(EventTarget.PullRequest(number = 42), prEvent.target)

        val prReviewEvent = GitHubEventDto(
            id = "pr-review-1",
            type = "PullRequestReviewEvent",
            actor = baseActor,
            repo = baseRepo,
            payload = GitHubEventPayloadDto(pullRequest = GitHubEventNumberRefDto(number = 43)),
        ).toGitHubEventItem()
        assertEquals(EventTarget.PullRequest(number = 43), prReviewEvent.target)

        val prReviewCommentEvent = GitHubEventDto(
            id = "pr-comment-1",
            type = "PullRequestReviewCommentEvent",
            actor = baseActor,
            repo = baseRepo,
            payload = GitHubEventPayloadDto(
                pullRequest = GitHubEventNumberRefDto(number = 44),
                comment = GitHubEventCommentRefDto(id = 9001L),
            ),
        ).toGitHubEventItem()
        assertEquals(EventTarget.PullRequest(number = 44, commentId = 9001L), prReviewCommentEvent.target)

        val issueEvent = GitHubEventDto(
            id = "issue-1",
            type = "IssuesEvent",
            actor = baseActor,
            repo = baseRepo,
            payload = GitHubEventPayloadDto(action = "opened", issue = GitHubEventNumberRefDto(number = 12)),
        ).toGitHubEventItem()
        assertEquals(EventTarget.Issue(number = 12), issueEvent.target)

        val issueCommentEvent = GitHubEventDto(
            id = "issue-comment-1",
            type = "IssueCommentEvent",
            actor = baseActor,
            repo = baseRepo,
            payload = GitHubEventPayloadDto(
                issue = GitHubEventNumberRefDto(number = 13),
                comment = GitHubEventCommentRefDto(id = 555L),
            ),
        ).toGitHubEventItem()
        assertEquals(EventTarget.Issue(number = 13, commentId = 555L), issueCommentEvent.target)

        val prIssueCommentEvent = GitHubEventDto(
            id = "issue-comment-pr",
            type = "IssueCommentEvent",
            actor = baseActor,
            repo = baseRepo,
            payload = GitHubEventPayloadDto(
                issue = GitHubEventNumberRefDto(number = 14, pullRequest = JsonObject(emptyMap())),
                comment = GitHubEventCommentRefDto(id = 556L),
            ),
        ).toGitHubEventItem()
        assertEquals(EventTarget.PullRequest(number = 14, commentId = 556L), prIssueCommentEvent.target)

        val releaseEvent = GitHubEventDto(
            id = "rel-1",
            type = "ReleaseEvent",
            actor = baseActor,
            repo = baseRepo,
            payload = GitHubEventPayloadDto(
                release = GitHubEventReleaseRefDto(id = 777L, tagName = "v2.1.0"),
            ),
        ).toGitHubEventItem()
        assertEquals(EventTarget.Release(releaseId = 777L, tagName = "v2.1.0"), releaseEvent.target)

        val pushEvent = GitHubEventDto(
            id = "push-1",
            type = "PushEvent",
            actor = baseActor,
            repo = baseRepo,
            payload = GitHubEventPayloadDto(ref = "refs/heads/main", head = "deadbeef1234567890"),
        ).toGitHubEventItem()
        assertEquals(EventTarget.Commit(sha = "deadbeef1234567890"), pushEvent.target)

        val discussionEvent = GitHubEventDto(
            id = "disc-1",
            type = "DiscussionEvent",
            actor = baseActor,
            repo = baseRepo,
            payload = GitHubEventPayloadDto(
                action = "created",
                discussion = GitHubEventDiscussionRefDto(number = 5, title = "Roadmap"),
            ),
        ).toGitHubEventItem()
        assertEquals(EventTarget.Discussion(number = 5), discussionEvent.target)
        assertEquals("created discussion #5 in octocat/hello-world", discussionEvent.summary)
    }

    @Test
    fun `toGitHubEventItem falls back to Repository for repo-level events and null payloads`() {
        val baseRepo = GitHubEventRepoDto(name = "octocat/hello-world")
        val baseActor = GitHubOwnerDto(login = "alice")

        listOf("WatchEvent", "ForkEvent", "CreateEvent", "DeleteEvent", "PublicEvent").forEach { type ->
            val item = GitHubEventDto(id = type, type = type, actor = baseActor, repo = baseRepo).toGitHubEventItem()
            assertEquals("Expected Repository target for $type", EventTarget.Repository, item.target)
        }

        listOf(
            "PullRequestEvent",
            "PullRequestReviewEvent",
            "PullRequestReviewCommentEvent",
            "IssuesEvent",
            "IssueCommentEvent",
            "ReleaseEvent",
            "PushEvent",
            "DiscussionEvent",
        ).forEach { type ->
            val item = GitHubEventDto(
                id = "null-$type",
                type = type,
                actor = baseActor,
                repo = baseRepo,
                payload = null,
            ).toGitHubEventItem()
            assertEquals("Expected Repository fallback for null payload $type", EventTarget.Repository, item.target)
        }

        val zeroShaPush = GitHubEventDto(
            id = "zero-push",
            type = "PushEvent",
            actor = baseActor,
            repo = baseRepo,
            payload = GitHubEventPayloadDto(head = "0000000000000000000000000000000000000000"),
        ).toGitHubEventItem()
        assertEquals(EventTarget.Repository, zeroShaPush.target)
    }

    @Test
    fun `FollowingEventEntity round-trips EventTarget and handles null or corrupt targetJson safely`() {
        val targets = listOf(
            EventTarget.PullRequest(number = 10, commentId = 200L),
            EventTarget.Issue(number = 11, commentId = null),
            EventTarget.Release(releaseId = 300L, tagName = "v1.0.0"),
            EventTarget.Commit(sha = "abcdef123456"),
            EventTarget.Discussion(number = 4),
            EventTarget.Repository,
        )

        targets.forEachIndexed { idx, target ->
            val item = GitHubEventItem(
                id = "evt-$idx",
                type = "TestEvent",
                actorLogin = "octocat",
                repoFullName = "octocat/hello-world",
                summary = "did something",
                createdAt = "2m",
                target = target,
            )
            val entity = item.toFollowingEventEntity(orderIndex = idx)
            assertEquals(target, entity.toModel().target)
        }

        val legacyRow = FollowingEventEntity(
            id = "legacy-1",
            type = "PullRequestEvent",
            actorLogin = "octocat",
            actorAvatarUrl = "",
            repoFullName = "octocat/hello-world",
            summary = "opened pull request #1",
            createdAt = "1h",
            orderIndex = 0,
            targetJson = null,
        )
        assertEquals(EventTarget.Repository, legacyRow.toModel().target)

        val corruptRow = legacyRow.copy(id = "corrupt-1", targetJson = "{not-valid-json")
        assertEquals(EventTarget.Repository, corruptRow.toModel().target)
    }
}
