package com.lithub.android.core.data

import com.lithub.android.core.database.ActivityEventEntity
import com.lithub.android.core.database.FollowingEventEntity
import com.lithub.android.core.database.NotificationEntity
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.EventTarget
import com.lithub.android.core.model.NotificationCommentKind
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
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubMappersTest {
    @Test
    fun `maps user dto to profile detail with fallback name and flags`() {
        val dto =
            GitHubUserDto(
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
        val dto =
            GitHubCommitDto(
                sha = "abcdef1234567890",
                commit =
                    GitHubCommitInnerDto(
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
        val dto =
            GitHubIssueDto(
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
        val prDetail =
            GitHubPullRequestDto(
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

        val prSummary =
            GitHubSearchIssueItemDto(
                id = 56,
                number = 13,
                title = "Fix 401 loop",
                user = GitHubOwnerDto(login = "bob", avatarUrl = "https://avatars.example/bob.png"),
                repositoryUrl = "https://api.github.com/repos/org/repo",
            ).toPullRequestSummary()
        assertEquals("https://avatars.example/bob.png", prSummary.authorAvatarUrl)

        val comment =
            GitHubIssueCommentDto(
                id = 77,
                user = GitHubOwnerDto(login = "carol", avatarUrl = "https://avatars.example/carol.png"),
                authorAssociation = "MEMBER",
                body = "LGTM!",
            ).toTimelineComment()
        assertEquals("https://avatars.example/carol.png", comment.authorAvatarUrl)
    }

    @Test
    fun `maps event, gist, and release dtos`() {
        val event =
            GitHubEventDto(
                id = "e1",
                type = "PullRequestEvent",
                actor = GitHubOwnerDto(login = "alice", avatarUrl = "https://avatars.example/a.png"),
                repo = GitHubEventRepoDto(name = "org/repo"),
                payload = GitHubEventPayloadDto(action = "opened", pullRequest = GitHubEventNumberRefDto(number = 15)),
            ).toGitHubEventItem()
        assertEquals("opened pull request #15 in org/repo", event.summary)

        val gist =
            GitHubGistDto(
                id = "g1",
                owner = GitHubOwnerDto(login = "octocat"),
                description = "Snippet",
                public = false,
                comments = 2,
                files =
                    mapOf(
                        "Main.kt" to
                            GitHubGistFileDto(
                                filename = "Main.kt",
                                language = "Kotlin",
                                size = 42,
                                content = "fun main() {}",
                            ),
                    ),
            ).toGistSummary()
        assertEquals("octocat", gist.ownerLogin)
        assertFalse(gist.isPublic)
        assertEquals(1, gist.files.size)
        assertEquals("fun main() {}", gist.files.single().content)

        val ownerlessGist = GitHubGistDto(id = "g2").toGistSummary()
        assertEquals("", ownerlessGist.ownerLogin)

        val release =
            GitHubReleaseDto(
                id = 9,
                tagName = "v2.0.0",
                name = "",
                prerelease = true,
                assets =
                    listOf(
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
        val openPr =
            GitHubPullRequestDto(
                id = 200,
                number = 42,
                title = "Refactor parser",
                state = "open",
                user = GitHubOwnerDto(login = "alice"),
            )
        val checks = PrCheckSummary(passed = 0, total = 0, status = CheckStatus.PENDING)

        val maintainerView =
            openPr.toPullRequestDetail(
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

        val authorReadOnlyView =
            openPr.toPullRequestDetail(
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
        val closedMaintainerView =
            closedPr.toPullRequestDetail(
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

        val signedOutView =
            openPr.toPullRequestDetail(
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

        val externalViewerView =
            openPr.toPullRequestDetail(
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

        val triageCollaboratorView =
            openPr.toPullRequestDetail(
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

        val requestedReviewerPr =
            openPr.copy(
                requestedReviewers = listOf(GitHubUserDto(login = "Charlie")),
            )
        val requestedReviewerView =
            requestedReviewerPr.toPullRequestDetail(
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
        val mergedSameRepoPr =
            GitHubPullRequestDto(
                id = 201,
                number = 43,
                title = "Merge feature",
                state = "closed",
                merged = true,
                user = GitHubOwnerDto(login = "alice"),
                head =
                    GitHubPullRequestBranchDto(
                        ref = "feat/cleanup",
                        sha = "sha1",
                        repo = GitHubPullRequestBranchRepoDto(fullName = "org/repo"),
                    ),
                base =
                    GitHubPullRequestBranchDto(
                        ref = "main",
                        sha = "sha0",
                        repo = GitHubPullRequestBranchRepoDto(fullName = "org/repo"),
                    ),
            )

        val mergedMaintainerView =
            mergedSameRepoPr.toPullRequestDetail(
                repoFullName = "org/repo",
                comments = emptyList(),
                checks = checks,
                repoPermissions = RepoPermissionsDto(push = true, pull = true),
                viewerLogin = "bob",
            )
        assertEquals("org/repo", mergedMaintainerView.headRepoFullName)
        assertFalse(mergedMaintainerView.viewerCanMerge)
        assertTrue(mergedMaintainerView.viewerCanWrite)

        val mergedForkPr =
            mergedSameRepoPr.copy(
                head =
                    GitHubPullRequestBranchDto(
                        ref = "feat/external",
                        sha = "sha2",
                        repo = GitHubPullRequestBranchRepoDto(fullName = "external/repo"),
                    ),
            )
        val forkView =
            mergedForkPr.toPullRequestDetail(
                repoFullName = "org/repo",
                comments = emptyList(),
                checks = checks,
                repoPermissions = RepoPermissionsDto(pull = true),
                viewerLogin = "charlie",
            )
        assertEquals("external/repo", forkView.headRepoFullName)
        assertFalse(forkView.viewerCanWrite)

        val deletedForkPr =
            mergedSameRepoPr.copy(
                head = GitHubPullRequestBranchDto(ref = "feat/gone", sha = "sha3", repo = null),
            )
        val deletedForkView =
            deletedForkPr.toPullRequestDetail(
                repoFullName = "org/repo",
                comments = emptyList(),
                checks = checks,
            )
        assertEquals(null, deletedForkView.headRepoFullName)
    }

    @Test
    fun `computes issue detail viewerCanEdit from author or triage-write permissions`() {
        val issue =
            GitHubIssueDto(
                id = 300,
                number = 99,
                title = "Crash on launch",
                state = "open",
                user = GitHubOwnerDto(login = "alice"),
            )

        assertTrue(
            issue
                .toIssueDetail(
                    owner = "org",
                    repo = "repo",
                    repoPermissions = RepoPermissionsDto(pull = true),
                    viewerLogin = "alice",
                ).viewerCanEdit,
        )
        assertTrue(
            issue
                .toIssueDetail(
                    owner = "org",
                    repo = "repo",
                    repoPermissions = RepoPermissionsDto(triage = true, pull = true),
                    viewerLogin = "bob",
                ).viewerCanEdit,
        )
        assertFalse(
            issue
                .toIssueDetail(
                    owner = "org",
                    repo = "repo",
                    repoPermissions = RepoPermissionsDto(pull = true),
                    viewerLogin = "bob",
                ).viewerCanEdit,
        )
        assertFalse(
            issue
                .toIssueDetail(
                    owner = "org",
                    repo = "repo",
                    repoPermissions = null,
                    viewerLogin = null,
                ).viewerCanEdit,
        )
    }

    @Test
    fun `deserializes real github actions json with null fields and maps workflow runs cleanly`() {
        val json =
            Json {
                ignoreUnknownKeys = true
                coerceInputValues = true
                isLenient = true
            }
        val rawPayload =
            """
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
        val json =
            Json {
                ignoreUnknownKeys = true
                isLenient = true
                coerceInputValues = true
            }
        val rawPayload =
            """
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
        val rawLog =
            "2026-12-17T10:01:00Z \u001B[31;1m##[error]Test failed\u001B[0m\n" +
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
        val dto =
            GitHubRepoDto(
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
        val crossRef =
            Json.parseToJsonElement(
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
        val referenced =
            Json.parseToJsonElement(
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

        val issueType =
            Json.parseToJsonElement(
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

        val connected =
            Json.parseToJsonElement(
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

        val closed =
            Json.parseToJsonElement(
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
        val baseEntity =
            NotificationEntity(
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
    fun `toActivityEvent classifies issue and issue comment targets`() {
        val repo = GitHubEventRepoDto(id = 1L, name = "octocat/hello-world")
        val actor = GitHubOwnerDto(login = "octocat")

        val issuesEvent =
            GitHubEventDto(
                id = "e-issue",
                type = "IssuesEvent",
                actor = actor,
                repo = repo,
                payload =
                    GitHubEventPayloadDto(
                        action = "opened",
                        issue = GitHubEventNumberRefDto(number = 12),
                    ),
                createdAt = "2026-01-01T00:00:00Z",
            ).toActivityEvent()
        assertEquals(EventTarget.Issue(number = 12), issuesEvent.target)
        assertEquals("#12", issuesEvent.targetRef)

        val issueCommentEvent =
            GitHubEventDto(
                id = "e-issue-comment",
                type = "IssueCommentEvent",
                actor = actor,
                repo = repo,
                payload =
                    GitHubEventPayloadDto(
                        issue = GitHubEventNumberRefDto(number = 15, pullRequest = null),
                        comment = GitHubEventCommentRefDto(id = 150L),
                    ),
                createdAt = "2026-01-01T00:00:00Z",
            ).toActivityEvent()
        assertEquals(EventTarget.Issue(number = 15, commentId = 150L), issueCommentEvent.target)
        assertEquals("#15", issueCommentEvent.targetRef)

        val issueCommentJsonNullDto =
            GitHubEventDto(
                id = "e-issue-comment-null",
                type = "IssueCommentEvent",
                actor = actor,
                repo = repo,
                payload =
                    GitHubEventPayloadDto(
                        issue = GitHubEventNumberRefDto(number = 16, pullRequest = JsonNull),
                        comment = GitHubEventCommentRefDto(id = 160L),
                    ),
                createdAt = "2026-01-01T00:00:00Z",
            )
        val issueCommentJsonNullEvent = issueCommentJsonNullDto.toActivityEvent()
        assertEquals(EventTarget.Issue(number = 16, commentId = 160L), issueCommentJsonNullEvent.target)
        assertEquals(
            EventTarget.Issue(number = 16, commentId = 160L),
            issueCommentJsonNullDto.toGitHubEventItem().target,
        )
        assertEquals("#16", issueCommentJsonNullEvent.targetRef)

        val prIssueCommentEvent =
            GitHubEventDto(
                id = "e-pr-comment",
                type = "IssueCommentEvent",
                actor = actor,
                repo = repo,
                payload =
                    GitHubEventPayloadDto(
                        issue = GitHubEventNumberRefDto(number = 18, pullRequest = JsonObject(emptyMap())),
                        comment = GitHubEventCommentRefDto(id = 180L),
                    ),
                createdAt = "2026-01-01T00:00:00Z",
            ).toActivityEvent()
        assertEquals(
            EventTarget.PullRequest(
                number = 18,
                commentId = 180L,
                commentKind = NotificationCommentKind.ISSUE_COMMENT,
            ),
            prIssueCommentEvent.target,
        )
        assertEquals("#18", prIssueCommentEvent.targetRef)
    }

    private fun sampleEventDto(
        id: String,
        type: String,
        payload: GitHubEventPayloadDto?,
    ) = GitHubEventDto(
        id = id,
        type = type,
        actor = GitHubOwnerDto(login = "octocat"),
        repo = GitHubEventRepoDto(id = 1L, name = "octocat/hello-world"),
        payload = payload,
        createdAt = "2026-01-01T00:00:00Z",
    )

    @Test
    fun `toActivityEvent and toGitHubEventItem resolve PR, push, and release targets`() {
        val prEvent =
            sampleEventDto(
                id = "e-pr",
                type = "PullRequestEvent",
                payload = GitHubEventPayloadDto(action = "opened", pullRequest = GitHubEventNumberRefDto(number = 21)),
            ).toActivityEvent()
        assertEquals(EventTarget.PullRequest(number = 21), prEvent.target)
        assertEquals("#21", prEvent.targetRef)

        val prReviewEvent =
            sampleEventDto(
                id = "e-pr-review",
                type = "PullRequestReviewEvent",
                payload = GitHubEventPayloadDto(pullRequest = GitHubEventNumberRefDto(number = 22)),
            ).toActivityEvent()
        assertEquals(EventTarget.PullRequest(number = 22), prReviewEvent.target)

        val prReviewCommentEvent =
            sampleEventDto(
                id = "e-pr-review-comment",
                type = "PullRequestReviewCommentEvent",
                payload =
                    GitHubEventPayloadDto(
                        pullRequest = GitHubEventNumberRefDto(number = 23),
                        comment = GitHubEventCommentRefDto(id = 999L),
                    ),
            ).toActivityEvent()
        assertEquals(
            EventTarget.PullRequest(
                number = 23,
                commentId = 999L,
                commentKind = NotificationCommentKind.PULL_REQUEST_REVIEW_COMMENT,
            ),
            prReviewCommentEvent.target,
        )

        val pushWithHeadDto =
            sampleEventDto(
                id = "e-push",
                type = "PushEvent",
                payload = GitHubEventPayloadDto(ref = "refs/heads/main", head = "abc123def456"),
            )
        assertEquals(EventTarget.Commit(sha = "abc123def456"), pushWithHeadDto.toActivityEvent().target)
        assertEquals(EventTarget.Commit(sha = "abc123def456"), pushWithHeadDto.toGitHubEventItem().target)
        assertEquals("main", pushWithHeadDto.toActivityEvent().targetRef)

        val pushWithoutHeadEvent =
            sampleEventDto(
                id = "e-push-empty",
                type = "PushEvent",
                payload = GitHubEventPayloadDto(ref = "refs/heads/main"),
            ).toActivityEvent()
        assertEquals(EventTarget.Repository, pushWithoutHeadEvent.target)

        val releaseDto =
            sampleEventDto(
                id = "e-release",
                type = "ReleaseEvent",
                payload = GitHubEventPayloadDto(release = GitHubEventReleaseRefDto(id = 55L, tagName = "v1.4.0")),
            )
        assertEquals(EventTarget.Release(releaseId = 55L, tagName = "v1.4.0"), releaseDto.toActivityEvent().target)
        assertEquals(EventTarget.Release(releaseId = 55L, tagName = "v1.4.0"), releaseDto.toGitHubEventItem().target)
    }

    @Test
    fun `toActivityEvent and toGitHubEventItem resolve commit comment and discussion comment targets`() {
        val commitCommentDto =
            sampleEventDto(
                id = "e-commit-comment",
                type = "CommitCommentEvent",
                payload =
                    GitHubEventPayloadDto(
                        comment = GitHubEventCommentRefDto(id = 88L, commitId = "deadbeef1234"),
                    ),
            )
        assertEquals(EventTarget.Commit(sha = "deadbeef1234"), commitCommentDto.toActivityEvent().target)
        assertEquals(EventTarget.Commit(sha = "deadbeef1234"), commitCommentDto.toGitHubEventItem().target)

        val zeroCommitCommentDto =
            sampleEventDto(
                id = "e-commit-comment-zero",
                type = "CommitCommentEvent",
                payload =
                    GitHubEventPayloadDto(
                        comment =
                            GitHubEventCommentRefDto(
                                id = 89L,
                                commitId = "0000000000000000000000000000000000000000",
                            ),
                    ),
            )
        assertEquals(EventTarget.Repository, zeroCommitCommentDto.toActivityEvent().target)
        assertEquals(EventTarget.Repository, zeroCommitCommentDto.toGitHubEventItem().target)

        val discussionCommentDto =
            sampleEventDto(
                id = "e-discussion-comment",
                type = "DiscussionCommentEvent",
                payload = GitHubEventPayloadDto(discussion = GitHubEventDiscussionRefDto(number = 42, title = "RFC")),
            )
        assertEquals(EventTarget.Discussion(number = 42), discussionCommentDto.toActivityEvent().target)
        assertEquals(EventTarget.Discussion(number = 42), discussionCommentDto.toGitHubEventItem().target)
    }

    @Test
    fun `toActivityEvent and toGitHubEventItem resolve CreateEvent branch and tag targets`() {
        val createBranchDto =
            sampleEventDto(
                id = "e-create-branch",
                type = "CreateEvent",
                payload = GitHubEventPayloadDto(refType = "branch", ref = "refs/heads/feature/routing"),
            )
        assertEquals(EventTarget.CodeBrowser(ref = "feature/routing"), createBranchDto.toActivityEvent().target)
        assertEquals(EventTarget.CodeBrowser(ref = "feature/routing"), createBranchDto.toGitHubEventItem().target)
        assertEquals("feature/routing", createBranchDto.toActivityEvent().targetRef)

        val createTagDto =
            sampleEventDto(
                id = "e-create-tag",
                type = "CreateEvent",
                payload = GitHubEventPayloadDto(refType = "tag", ref = "refs/tags/v2.0.0"),
            )
        assertEquals(EventTarget.CodeBrowser(ref = "v2.0.0"), createTagDto.toActivityEvent().target)
        assertEquals(EventTarget.CodeBrowser(ref = "v2.0.0"), createTagDto.toGitHubEventItem().target)

        val createRepoDto =
            sampleEventDto(
                id = "e-create-repo",
                type = "CreateEvent",
                payload = GitHubEventPayloadDto(refType = "repository", ref = null),
            )
        assertEquals(EventTarget.Repository, createRepoDto.toActivityEvent().target)
        assertEquals(EventTarget.Repository, createRepoDto.toGitHubEventItem().target)

        val createBlankBranchDto =
            sampleEventDto(
                id = "e-create-blank-branch",
                type = "CreateEvent",
                payload = GitHubEventPayloadDto(refType = "branch", ref = "   "),
            )
        assertEquals(EventTarget.Repository, createBlankBranchDto.toActivityEvent().target)
        assertEquals(EventTarget.Repository, createBlankBranchDto.toGitHubEventItem().target)
    }

    @Test
    fun `GitHubEventDto json decoding distinguishes PR-backed IssueCommentEvent from issue comment`() {
        val json = Json { ignoreUnknownKeys = true }
        val prCommentDto =
            json.decodeFromString<GitHubEventDto>(
                """
                {
                  "id": "100",
                  "type": "IssueCommentEvent",
                  "actor": { "login": "octocat" },
                  "repo": { "id": 1, "name": "octocat/hello-world" },
                  "payload": {
                    "comment": { "id": 7701 },
                    "issue": {
                      "number": 77,
                      "pull_request": { "url": "https://api.github.com/repos/octocat/hello-world/pulls/77" }
                    }
                  },
                  "created_at": "2026-01-01T00:00:00Z"
                }
                """.trimIndent(),
            )
        val issueCommentDto =
            json.decodeFromString<GitHubEventDto>(
                """
                {
                  "id": "101",
                  "type": "IssueCommentEvent",
                  "actor": { "login": "octocat" },
                  "repo": { "id": 1, "name": "octocat/hello-world" },
                  "payload": {
                    "comment": { "id": 7801 },
                    "issue": { "number": 78, "pull_request": null }
                  },
                  "created_at": "2026-01-01T00:00:00Z"
                }
                """.trimIndent(),
            )

        val expectedPrCommentTarget =
            EventTarget.PullRequest(
                number = 77,
                commentId = 7701L,
                commentKind = NotificationCommentKind.ISSUE_COMMENT,
            )
        assertEquals(expectedPrCommentTarget, prCommentDto.toActivityEvent().target)
        assertEquals(expectedPrCommentTarget, prCommentDto.toGitHubEventItem().target)
        assertEquals("#77", prCommentDto.toActivityEvent().targetRef)
        assertEquals(EventTarget.Issue(number = 78, commentId = 7801L), issueCommentDto.toActivityEvent().target)
        assertEquals(EventTarget.Issue(number = 78, commentId = 7801L), issueCommentDto.toGitHubEventItem().target)
        assertEquals("#78", issueCommentDto.toActivityEvent().targetRef)
    }

    @Test
    fun `GitHubEventDto json decoding parses commit_id for CommitCommentEvent`() {
        val json = Json { ignoreUnknownKeys = true }
        val commitCommentDto =
            json.decodeFromString<GitHubEventDto>(
                """
                {
                  "id": "102",
                  "type": "CommitCommentEvent",
                  "actor": { "login": "octocat" },
                  "repo": { "id": 1, "name": "octocat/hello-world" },
                  "payload": {
                    "comment": { "id": 7901, "commit_id": "feedface9999" }
                  },
                  "created_at": "2026-01-01T00:00:00Z"
                }
                """.trimIndent(),
            )

        assertEquals(EventTarget.Commit(sha = "feedface9999"), commitCommentDto.toActivityEvent().target)
        assertEquals(EventTarget.Commit(sha = "feedface9999"), commitCommentDto.toGitHubEventItem().target)
    }

    @Test
    fun `ActivityEvent entity round-trips every EventTarget variant`() {
        val allTargets =
            listOf(
                EventTarget.PullRequest(
                    number = 42,
                    commentId = 100L,
                    commentKind = NotificationCommentKind.ISSUE_COMMENT,
                ),
                EventTarget.PullRequest(
                    number = 42,
                    commentId = 101L,
                    commentKind = NotificationCommentKind.PULL_REQUEST_REVIEW_COMMENT,
                ),
                EventTarget.PullRequest(number = 42, commentId = 102L),
                EventTarget.PullRequest(number = 43),
                EventTarget.Issue(number = 15, commentId = 200L),
                EventTarget.Release(releaseId = 99L, tagName = "v1.2.3"),
                EventTarget.Commit(sha = "abc1234"),
                EventTarget.Discussion(number = 7),
                EventTarget.Discussion(number = null),
                EventTarget.CodeBrowser(ref = "feature/test"),
                EventTarget.Repository,
            )
        for ((index, target) in allTargets.withIndex()) {
            val model =
                ActivityEvent(
                    id = "evt-$index",
                    actorLogin = "octocat",
                    actionSummary = "updated",
                    repoFullName = "octocat/hello-world",
                    targetRef = "#42",
                    timestampRelative = "5m ago",
                    target = target,
                )
            assertEquals(model, model.toEntity(orderIndex = index).toModel())
        }
    }

    @Test
    fun `ActivityEvent entity falls back to legacy targetKind when targetJson is null`() {
        val legacyPrEntity =
            ActivityEventEntity(
                id = "evt-legacy-pr",
                actorLogin = "octocat",
                actionSummary = "opened pull request",
                repoFullName = "octocat/hello-world",
                targetRef = "#42",
                timestampRelative = "5m ago",
                orderIndex = 1,
                targetKind = "PULL_REQUEST",
                targetJson = null,
            )
        assertEquals(EventTarget.PullRequest(number = 42), legacyPrEntity.toModel().target)
        assertEquals(
            EventTarget.Issue(number = 17),
            legacyPrEntity.copy(id = "evt-legacy-issue", targetKind = "ISSUE", targetRef = "#17").toModel().target,
        )
        assertEquals(
            EventTarget.Repository,
            legacyPrEntity.copy(id = "evt-legacy-bad-ref", targetKind = "ISSUE", targetRef = "main").toModel().target,
        )
        assertEquals(
            EventTarget.Repository,
            legacyPrEntity.copy(id = "evt-unknown", targetKind = "FUTURE_KIND").toModel().target,
        )
    }

    @Test
    fun `cached PullRequest targetJson without commentKind decodes cleanly`() {
        val legacyJson =
            """{"type":"com.lithub.android.core.model.EventTarget.PullRequest","number":42,"commentId":555}"""
        val activityEntity =
            ActivityEventEntity(
                id = "evt-legacy-json",
                actorLogin = "octocat",
                actionSummary = "commented on pull request",
                repoFullName = "octocat/hello-world",
                targetRef = "#42",
                timestampRelative = "5m ago",
                orderIndex = 0,
                targetKind = "PULL_REQUEST",
                targetJson = legacyJson,
            )
        val followingEntity =
            FollowingEventEntity(
                id = "follow-legacy-json",
                type = "PullRequestReviewCommentEvent",
                actorLogin = "octocat",
                actorAvatarUrl = "",
                repoFullName = "octocat/hello-world",
                summary = "commented on PR #42",
                createdAt = "2026-01-01T00:00:00Z",
                orderIndex = 0,
                targetJson = legacyJson,
            )

        assertEquals(
            EventTarget.PullRequest(number = 42, commentId = 555L, commentKind = null),
            activityEntity.toModel().target,
        )
        assertEquals(
            EventTarget.PullRequest(number = 42, commentId = 555L, commentKind = null),
            followingEntity.toModel().target,
        )
    }

    @Test
    fun `toPrTimelineEvent parses authorRole and reactions on commented items matching toTimelineComment`() {
        val commented =
            Json.parseToJsonElement(
                """
                {
                  "id": 987654,
                  "event": "commented",
                  "actor": {
                    "login": "xihale",
                    "avatar_url": "https://avatars.example/xihale.png"
                  },
                  "created_at": "2026-04-01T12:00:00Z",
                  "body": "Looks good to me!",
                  "author_association": "OWNER",
                  "reactions": {
                    "url": "https://api.github.com/repos/xihale/lithub/issues/comments/987654/reactions",
                    "total_count": 7,
                    "+1": 3,
                    "-1": 0,
                    "laugh": 1,
                    "hooray": 0,
                    "confused": 0,
                    "heart": 2,
                    "rocket": 1,
                    "eyes": 0
                  }
                }
                """.trimIndent(),
            ) as JsonObject

        val mapped = commented.toPrTimelineEvent(0)!!
        assertEquals("987654", mapped.id)
        assertEquals("commented", mapped.eventType)
        assertEquals("xihale", mapped.actorLogin)
        assertEquals("https://avatars.example/xihale.png", mapped.actorAvatarUrl)
        assertEquals("Owner", mapped.authorRole)
        assertEquals("Looks good to me!", mapped.body)
        assertEquals(mapOf("+1" to 3, "laugh" to 1, "heart" to 2, "rocket" to 1), mapped.reactions)

        val noneRole =
            Json.parseToJsonElement(
                """
                {
                  "id": 111,
                  "event": "commented",
                  "actor": { "login": "guest" },
                  "body": "Hi",
                  "author_association": "NONE"
                }
                """.trimIndent(),
            ) as JsonObject
        val mappedNone = noneRole.toPrTimelineEvent(1)!!
        assertEquals("", mappedNone.authorRole)
        assertEquals(emptyMap<String, Int>(), mappedNone.reactions)

        val nonCommented =
            Json.parseToJsonElement(
                """
                {
                  "id": 222,
                  "event": "labeled",
                  "actor": { "login": "xihale" },
                  "author_association": "OWNER",
                  "reactions": { "+1": 5 }
                }
                """.trimIndent(),
            ) as JsonObject
        val mappedNonCommented = nonCommented.toPrTimelineEvent(2)!!
        assertEquals("", mappedNonCommented.authorRole)
        assertEquals(emptyMap<String, Int>(), mappedNonCommented.reactions)
    }

    @Test
    fun `normalizeGitHubWebUrl and normalizeGitHubCommitUrl handle github com and GHES api v3 URLs`() {
        assertEquals(
            "https://github.com/octocat/hello-world/pull/12",
            normalizeGitHubWebUrl("https://api.github.com/repos/octocat/hello-world/pulls/12"),
        )
        assertEquals(
            "https://git.corp.example/octocat/hello-world/issues/7",
            normalizeGitHubWebUrl("https://git.corp.example/api/v3/repos/octocat/hello-world/issues/7"),
        )
        assertEquals(
            "https://git.corp.example:8443/octocat/hello-world/commit/abcdef123",
            normalizeGitHubCommitUrl(
                "https://git.corp.example:8443/api/v3/repos/octocat/hello-world/commits/abcdef123",
            ),
        )
        assertEquals(
            "https://github.com/octocat/hello-world/commit/abcdef123",
            normalizeGitHubCommitUrl("https://api.github.com/repos/octocat/hello-world/commits/abcdef123"),
        )
    }

    @Test
    fun `parseDiscussionCategoryNode populates slug and defaults missing slug to empty string`() {
        val withSlug =
            Json.parseToJsonElement(
                """
                {
                  "id": "DIC_kwDO1",
                  "name": "Q&A",
                  "slug": "q-a",
                  "emoji": ":pray:",
                  "description": "Ask the community",
                  "isAnswerable": true
                }
                """.trimIndent(),
            ) as kotlinx.serialization.json.JsonObject
        val parsed = withSlug.parseDiscussionCategoryNode()!!
        assertEquals("DIC_kwDO1", parsed.id)
        assertEquals("Q&A", parsed.name)
        assertEquals("q-a", parsed.slug)
        assertEquals(":pray:", parsed.emoji)
        assertEquals(true, parsed.isAnswerable)

        val withoutSlug =
            Json.parseToJsonElement(
                """
                {
                  "id": "DIC_kwDO2",
                  "name": "General"
                }
                """.trimIndent(),
            ) as kotlinx.serialization.json.JsonObject
        val parsedWithoutSlug = withoutSlug.parseDiscussionCategoryNode()!!
        assertEquals("", parsedWithoutSlug.slug)
    }

    @Test
    fun `parseDiscussionCommentNode populates databaseId on comments and nested replies`() {
        val node =
            Json.parseToJsonElement(
                """
                {
                  "id": "DC_1",
                  "databaseId": 1001,
                  "body": "Parent comment",
                  "createdAt": "2026-04-01T12:00:00Z",
                  "isAnswer": true,
                  "upvoteCount": 4,
                  "author": { "login": "octocat", "avatarUrl": "https://avatars.example/octocat.png" },
                  "replies": {
                    "nodes": [
                      {
                        "id": "DC_1_1",
                        "databaseId": 1002,
                        "body": "Nested reply",
                        "createdAt": "2026-04-01T12:05:00Z",
                        "author": { "login": "hubot", "avatarUrl": "" }
                      },
                      {
                        "id": "DC_1_2",
                        "databaseId": 0,
                        "body": "Invalid id reply"
                      }
                    ]
                  }
                }
                """.trimIndent(),
            ) as kotlinx.serialization.json.JsonObject
        val parsed = node.parseDiscussionCommentNode()!!
        assertEquals("DC_1", parsed.id)
        assertEquals(1001L, parsed.databaseId)
        assertEquals(2, parsed.replies.size)
        assertEquals(1002L, parsed.replies[0].databaseId)
        assertEquals(null, parsed.replies[1].databaseId)
    }

    @Test
    fun `toPrTimelineEvent maps 100-item page with JsonNull fields consistently and measures mapping time`() {
        val page = buildTimelinePageWithJsonNulls(size = 100)

        // Warmup JIT
        var warmupCount = 0
        repeat(50) {
            warmupCount += page.mapIndexedNotNull { idx, obj -> obj.toPrTimelineEvent(idx) }.size
        }
        assertEquals(50 * 100, warmupCount)

        val iterations = 200
        val startNs = System.nanoTime()
        var mapped: List<com.lithub.android.core.model.PrTimelineEvent> = emptyList()
        repeat(iterations) {
            mapped = page.mapIndexedNotNull { idx, obj -> obj.toPrTimelineEvent(idx) }
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
        val perPageUs = (elapsedMs * 1000.0) / iterations
        println(
            "BENCHMARK toPrTimelineEvent(100 items with JsonNull): %.2f us/page (%.2f ms total)".format(
                perPageUs,
                elapsedMs,
            ),
        )

        assertEquals(100, mapped.size)
        assertTimelinePageWithJsonNulls(mapped)
    }

    @Test
    fun `parseReviewThreadNode preserves comment and databaseId inclusion semantics in single pass`() {
        val thread = buildSinglePassReviewThreadNode().parseReviewThreadNode()!!

        assertEquals("PRRT_single_pass", thread.threadId)
        assertFalse(thread.isResolved)
        assertTrue(thread.isOutdated)
        assertTrue(thread.isPending)
        assertEquals(42, thread.line)
        assertEquals("LEFT", thread.diffSide)
        assertEquals(listOf(501L, 0L, 502L), thread.commentDatabaseIds)
        assertEquals(listOf("PRRC_1", "PRRC_no_dbid", "502"), thread.comments.map { it.id })
        assertEquals("", thread.comments[0].authorLogin)
        assertEquals("2026-04-01T10:00:00Z", thread.comments[0].createdAt)
        assertTrue(thread.comments[1].isPending)
    }

    @Test
    fun `GraphQL error and review thread mappers handle JsonNull fields safely`() {
        val errorPayload =
            Json.parseToJsonElement("""{"errors":[null]}""") as JsonObject
        assertEquals("GraphQL request failed", errorPayload.extractGraphQlErrorMessage())
        assertEquals("GraphQL request failed", errorPayload.extractGraphQlError()?.second)

        val nullReviewThreads =
            Json.parseToJsonElement(
                """{"data":{"repository":{"pullRequest":{"reviewThreads":null}}}}""",
            ) as JsonObject
        assertEquals(emptyList<Any>(), nullReviewThreads.parsePullRequestReviewThreads())
    }

    @Test
    fun `pending review and discussion mappers handle JsonNull fields safely`() {
        val pendingPayload =
            Json.parseToJsonElement(
                """
                {
                  "data": {
                    "repository": {
                      "pullRequest": {
                        "reviews": {
                          "nodes": [
                            null,
                            {
                              "id": "PRR_1",
                              "databaseId": 77,
                              "state": "PENDING",
                              "viewerDidAuthor": true,
                              "author": null,
                              "comments": null,
                              "body": "Draft review"
                            }
                          ]
                        }
                      }
                    }
                  }
                }
                """.trimIndent(),
            ) as JsonObject
        val pending = pendingPayload.parsePendingPullRequestReview(viewerLogin = "octocat")!!
        assertEquals("PRR_1", pending.reviewId)
        assertEquals(77L, pending.databaseId)
        assertEquals(0, pending.commentCount)
        assertEquals("", pending.authorLogin)

        val discussionNode =
            Json.parseToJsonElement(
                """
                {
                  "id": "D_1",
                  "number": 9,
                  "title": "RFC",
                  "author": null,
                  "category": null,
                  "comments": { "totalCount": 1, "nodes": [null, { "id": "DC_1", "author": null, "replies": null }] },
                  "answer": null
                }
                """.trimIndent(),
            ) as JsonObject
        val detail = discussionNode.parseDiscussionDetailNode()!!
        assertEquals(9, detail.summary.number)
        assertFalse(detail.summary.isAnswered)
        assertEquals(1, detail.comments.size)
        assertEquals("DC_1", detail.comments[0].id)
    }

    @Test
    fun `normalizeGitHubWebUrl and normalizeGitHubCommitUrl handle edge cases without double scanning`() {
        assertEquals(
            "https://github.com/org/repo/pull/42?w=1#discussion",
            normalizeGitHubWebUrl("HTTP://API.GITHUB.COM/repos/org/repo/pulls/42?w=1#discussion"),
        )
        assertEquals(
            "https://github.com/org/repo/pull/42",
            normalizeGitHubWebUrl("https://github.com/org/repo/pull/42"),
        )
        assertEquals(
            "https://ghes.internal/org/repo/commit/deadbeef1234?diff=split",
            normalizeGitHubCommitUrl("https://ghes.internal/api/v3/repos/org/repo/commits/deadbeef1234?diff=split"),
        )
        assertEquals(
            "https://example.com/custom/path",
            normalizeGitHubCommitUrl("https://example.com/custom/path"),
        )
    }

    private fun buildSinglePassReviewThreadNode(): JsonObject =
        Json.parseToJsonElement(
            """
            {
              "id": "PRRT_single_pass",
              "isResolved": false,
              "isOutdated": true,
              "path": "src/App.kt",
              "line": null,
              "originalLine": 42,
              "diffSide": "LEFT",
              "comments": {
                "nodes": [
                  null,
                  {
                    "id": "PRRC_1",
                    "databaseId": 501,
                    "author": null,
                    "body": "First comment",
                    "createdAt": " 2026-04-01T10:00:00Z ",
                    "state": "SUBMITTED",
                    "pullRequestReview": null
                  },
                  {
                    "id": "PRRC_no_dbid",
                    "databaseId": null,
                    "author": { "login": "octocat", "avatarUrl": "https://avatars.example/octocat.png" },
                    "body": "Pending comment without databaseId",
                    "createdAt": "2026-04-01T10:05:00Z",
                    "pullRequestReview": { "state": "PENDING" }
                  },
                  {
                    "id": "",
                    "databaseId": 0,
                    "body": "Skipped comment with zero databaseId"
                  },
                  {
                    "id": "",
                    "databaseId": 502,
                    "body": "Fallback id from databaseId"
                  }
                ]
              }
            }
            """.trimIndent(),
        ) as JsonObject

    private fun buildTimelinePageWithJsonNulls(size: Int): List<JsonObject> {
        val nullFields =
            """"label":null,"assignee":null,"requested_reviewer":null,"requested_team":null,""" +
                """"rename":null,"milestone":null,"issue_type":null,"source":null,""" +
                """"subject":null,"dismissed_review":null"""
        return List(size) { i ->
            val raw =
                when (i % 4) {
                    0 ->
                        """{"id":${1000 + i},"event":"commented","actor":null,"author":null,"committer":null,""" +
                            """"user":{"login":"octocat","avatar_url":"https://avatars.example/octocat.png"},""" +
                            """"created_at":"2026-04-01T12:00:00Z","body":"Comment #$i",""" +
                            """"author_association":"MEMBER","reactions":null,$nullFields}"""
                    1 ->
                        """{"id":${1000 + i},"event":"labeled","actor":{"login":"hubot","avatar_url":""},""" +
                            """"author":null,"committer":null,"created_at":"2026-04-01T12:01:00Z",""" +
                            """"label":{"name":"bug","color":"d73a4a"},"assignee":null,"requested_reviewer":null,""" +
                            """"requested_team":null,"rename":null,"milestone":null,"issue_type":null,""" +
                            """"source":null,"subject":null,"dismissed_review":null}"""
                    2 ->
                        """{"sha":"abcdef1234567890","event":"committed","actor":null,"user":null,""" +
                            """"author":{"name":"Ada","date":"2026-04-01T12:02:00Z"},"committer":null,""" +
                            """"message":"Commit #$i",""" +
                            """"commit_url":"https://api.github.com/repos/org/repo/commits/abcdef1234567890",""" +
                            """$nullFields}"""
                    else ->
                        """{"id":${1000 + i},"event":"cross-referenced","actor":{"login":"alice","avatar_url":""},""" +
                            """"created_at":"2026-04-01T12:03:00Z","label":null,"assignee":null,""" +
                            """"requested_reviewer":null,"requested_team":null,"rename":null,"milestone":null,""" +
                            """"issue_type":null,"subject":null,"dismissed_review":null,"source":{"issue":{""" +
                            """"title":"Linked PR","number":99,"state":"open",""" +
                            """"url":"https://api.github.com/repos/org/repo/pulls/99",""" +
                            """"repository":{"full_name":"org/repo"},"pull_request":{}}}}"""
                }
            Json.parseToJsonElement(raw) as JsonObject
        }
    }

    private fun assertTimelinePageWithJsonNulls(mapped: List<com.lithub.android.core.model.PrTimelineEvent>) {
        assertEquals("commented", mapped[0].eventType)
        assertEquals("octocat", mapped[0].actorLogin)
        assertEquals("Member", mapped[0].authorRole)
        assertEquals(emptyMap<String, Int>(), mapped[0].reactions)

        assertEquals("labeled", mapped[1].eventType)
        assertEquals("bug", mapped[1].labelName)
        assertEquals("d73a4a", mapped[1].labelColor)

        assertEquals("committed", mapped[2].eventType)
        assertEquals("Ada", mapped[2].actorLogin)
        assertEquals("https://github.com/org/repo/commit/abcdef1234567890", mapped[2].commitUrl)

        assertEquals("cross-referenced", mapped[3].eventType)
        assertEquals("Linked PR", mapped[3].referenceTitle)
        assertEquals(99, mapped[3].referenceNumber)
        assertEquals("https://github.com/org/repo/pull/99", mapped[3].referenceUrl)
        assertEquals("org/repo", mapped[3].referenceRepoFullName)
        assertTrue(mapped[3].referenceIsPullRequest)
    }

    @Test
    fun `buildRepoIssuesSearchQuery omits duplicate repo, type, and state qualifiers`() {
        assertEquals(
            """repo:xihale/lithub is:pr label:"release blocker" is:merged assignee:octocat""",
            buildRepoIssuesSearchQuery(
                owner = "xihale",
                repo = "lithub",
                isPullRequest = true,
                state = "open",
                query = "is:merged assignee:octocat",
                label = "release blocker",
            ),
        )
        assertEquals(
            "repo:xihale/lithub is:issue is:closed crash",
            buildRepoIssuesSearchQuery(
                owner = "xihale",
                repo = "lithub",
                isPullRequest = false,
                state = "closed",
                query = "repo:xihale/lithub is:issue is:closed crash",
            ),
        )
        assertEquals(
            """repo:xihale/lithub is:issue is:open "is:closed" crash""",
            buildRepoIssuesSearchQuery(
                owner = "xihale",
                repo = "lithub",
                isPullRequest = false,
                state = "open",
                query = """"is:closed" crash""",
            ),
        )
    }

    @Test
    fun `maps node_id on issue comments, pull request reviews, and timeline events`() {
        val comment =
            GitHubIssueCommentDto(
                id = 88L,
                nodeId = "IC_kwDO1234",
                user = GitHubOwnerDto(login = "alice"),
                body = "Looks good",
            ).toTimelineComment()
        assertEquals("IC_kwDO1234", comment.nodeId)

        val review =
            com.lithub.android.core.network
                .GitHubPullRequestReviewDto(
                    id = 99L,
                    nodeId = "PRR_kwDO5678",
                    user = GitHubOwnerDto(login = "bob", avatarUrl = "https://avatars.example/bob.png"),
                    state = "APPROVED",
                    body = "Ship it",
                ).toPrReviewSummary()
        assertEquals("PRR_kwDO5678", review.nodeId)
        assertEquals("APPROVED", review.state)

        val timelineRaw =
            """{"id":88,"node_id":"IC_kwDO1234","event":"commented","actor":{"login":"alice"},"body":"Hi"}"""
        val timelineEvent = (Json.parseToJsonElement(timelineRaw) as JsonObject).toPrTimelineEvent()
        assertEquals("IC_kwDO1234", timelineEvent?.nodeId)
    }

    @Test
    fun `parses minimizable fields on review thread comments and moderation states`() {
        val commentNode =
            Json.parseToJsonElement(
                """
                {
                  "id": "PRRC_kwDO99",
                  "databaseId": 9901,
                  "body": "Off topic comment",
                  "createdAt": "2026-04-01T10:00:00Z",
                  "author": { "login": "carol", "avatarUrl": "https://avatars.example/carol.png" },
                  "isMinimized": true,
                  "minimizedReason": "OFF_TOPIC",
                  "viewerCanMinimize": false,
                  "viewerCanUnminimize": true
                }
                """.trimIndent(),
            ) as JsonObject
        val parsed = commentNode.parseReviewThreadCommentNode()
        assertEquals("PRRC_kwDO99", parsed?.nodeId)
        assertEquals(true, parsed?.isMinimized)
        assertEquals("OFF_TOPIC", parsed?.minimizedReason)
        assertEquals(false, parsed?.viewerCanMinimize)
        assertEquals(true, parsed?.viewerCanUnminimize)

        val nodesData =
            Json.parseToJsonElement(
                """
                {
                  "data": {
                    "nodes": [
                      {
                        "id": "IC_1",
                        "isMinimized": false,
                        "minimizedReason": null,
                        "viewerCanMinimize": true,
                        "viewerCanUnminimize": false
                      },
                      null
                    ]
                  }
                }
                """.trimIndent(),
            ) as JsonObject
        val states = nodesData.parseCommentModerationStates()
        assertEquals(1, states.size)
        assertTrue(states["IC_1"]?.viewerCanMinimize == true)
        assertFalse(states["IC_1"]?.isMinimized == true)
    }
}
