package com.lithub.android.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming
import retrofit2.http.Url

@Serializable
data class GitHubUserDto(
    val id: Long = 0,
    val login: String = "",
    val name: String? = null,
    @SerialName("avatar_url") val avatarUrl: String = "",
    val bio: String? = null,
    val type: String = "User",
    val company: String? = null,
    val location: String? = null,
    val blog: String? = null,
    val email: String? = null,
    @SerialName("twitter_username") val twitterUsername: String? = null,
    @SerialName("public_repos") val publicRepos: Int = 0,
    @SerialName("public_gists") val publicGists: Int = 0,
    @SerialName("private_gists") val privateGists: Int = 0,
    val followers: Int = 0,
    val following: Int = 0,
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class GitHubOwnerDto(
    val login: String = "",
    @SerialName("avatar_url") val avatarUrl: String = "",
    val type: String = "User",
)

@Serializable
data class GitHubLicenseDto(
    val key: String = "",
    val name: String = "",
    @SerialName("spdx_id") val spdxId: String? = null,
)

@Serializable
data class RepoPermissionsDto(
    val admin: Boolean = false,
    val maintain: Boolean = false,
    val push: Boolean = false,
    val triage: Boolean = false,
    val pull: Boolean = false,
)

@Serializable
data class GitHubRepoDto(
    val id: Long = 0,
    val name: String = "",
    @SerialName("full_name") val fullName: String = "",
    val owner: GitHubOwnerDto = GitHubOwnerDto(),
    val description: String? = null,
    val language: String? = null,
    @SerialName("stargazers_count") val stargazersCount: Int = 0,
    @SerialName("subscribers_count") val subscribersCount: Int = 0,
    @SerialName("forks_count") val forksCount: Int = 0,
    @SerialName("open_issues_count") val openIssuesCount: Int = 0,
    @SerialName("default_branch") val defaultBranch: String = "main",
    val private: Boolean = false,
    @SerialName("updated_at") val updatedAt: String = "",
    val homepage: String? = null,
    val license: GitHubLicenseDto? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    val permissions: RepoPermissionsDto? = null,
    @SerialName("has_issues") val hasIssues: Boolean = true,
    @SerialName("has_projects") val hasProjects: Boolean = true,
    @SerialName("has_wiki") val hasWiki: Boolean = true,
    @SerialName("has_discussions") val hasDiscussions: Boolean = false,
    @SerialName("is_template") val isTemplate: Boolean = false,
    @SerialName("allow_squash_merge") val allowSquashMerge: Boolean = true,
    @SerialName("allow_merge_commit") val allowMergeCommit: Boolean = true,
    @SerialName("allow_rebase_merge") val allowRebaseMerge: Boolean = true,
    @SerialName("delete_branch_on_merge") val deleteBranchOnMerge: Boolean = false,
    val archived: Boolean = false,
    val topics: List<String> = emptyList(),
)

@Serializable
data class GitHubUpdateRepoRequestDto(
    val description: String? = null,
    val homepage: String? = null,
    val private: Boolean? = null,
    @SerialName("default_branch") val defaultBranch: String? = null,
    @SerialName("has_issues") val hasIssues: Boolean? = null,
    @SerialName("has_projects") val hasProjects: Boolean? = null,
    @SerialName("has_wiki") val hasWiki: Boolean? = null,
    @SerialName("has_discussions") val hasDiscussions: Boolean? = null,
    @SerialName("is_template") val isTemplate: Boolean? = null,
    @SerialName("allow_squash_merge") val allowSquashMerge: Boolean? = null,
    @SerialName("allow_merge_commit") val allowMergeCommit: Boolean? = null,
    @SerialName("allow_rebase_merge") val allowRebaseMerge: Boolean? = null,
    @SerialName("delete_branch_on_merge") val deleteBranchOnMerge: Boolean? = null,
    val archived: Boolean? = null,
)

@Serializable
data class GitHubNotificationSubjectDto(
    val title: String = "",
    val type: String = "PullRequest",
    val url: String? = null,
    @SerialName("latest_comment_url") val latestCommentUrl: String? = null,
)

@Serializable
data class GitHubNotificationDto(
    val id: String = "",
    val unread: Boolean = true,
    val reason: String = "mention",
    @SerialName("updated_at") val updatedAt: String = "",
    val subject: GitHubNotificationSubjectDto = GitHubNotificationSubjectDto(),
    val repository: GitHubRepoDto = GitHubRepoDto(),
)

@Serializable
data class GitHubPullRequestBranchRepoDto(
    @SerialName("full_name") val fullName: String = "",
)

@Serializable
data class GitHubPullRequestBranchDto(
    val ref: String = "",
    val sha: String = "",
    val repo: GitHubPullRequestBranchRepoDto? = null,
)

@Serializable
data class GitHubLabelDto(
    val name: String = "",
    val color: String = "",
    val description: String? = null,
)

@Serializable
data class GitHubPullRequestDto(
    val id: Long = 0,
    @SerialName("node_id") val nodeId: String = "",
    val number: Int = 0,
    val title: String = "",
    val body: String? = null,
    val state: String = "open",
    val draft: Boolean = false,
    val merged: Boolean = false,
    val user: GitHubOwnerDto = GitHubOwnerDto(),
    val head: GitHubPullRequestBranchDto = GitHubPullRequestBranchDto(),
    val base: GitHubPullRequestBranchDto = GitHubPullRequestBranchDto(),
    val additions: Int = 0,
    val deletions: Int = 0,
    @SerialName("changed_files") val changedFiles: Int = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    val labels: List<GitHubLabelDto> = emptyList(),
    val assignees: List<GitHubOwnerDto> = emptyList(),
    val milestone: GitHubMilestoneDto? = null,
    @SerialName("requested_reviewers") val requestedReviewers: List<GitHubUserDto> = emptyList(),
    @SerialName("requested_teams") val requestedTeams: List<GitHubOrgTeamDto> = emptyList(),
    @SerialName("mergeable_state") val mergeableState: String? = null,
    @SerialName("closed_at") val closedAt: String? = null,
    @SerialName("merged_at") val mergedAt: String? = null,
    @SerialName("merged_by") val mergedBy: GitHubOwnerDto? = null,
    @SerialName("auto_merge") val autoMerge: JsonObject? = null,
    @SerialName("author_association") val authorAssociation: String = "",
    val locked: Boolean = false,
    @SerialName("active_lock_reason") val activeLockReason: String? = null,
)

@Serializable
data class GitHubPullRequestFileDto(
    val sha: String = "",
    val filename: String = "",
    val status: String = "modified",
    val additions: Int = 0,
    val deletions: Int = 0,
    val changes: Int = 0,
    val patch: String? = null,
)

@Serializable
data class GitHubCompareCommitsDto(
    val status: String = "",
    @SerialName("ahead_by") val aheadBy: Int = 0,
    @SerialName("behind_by") val behindBy: Int = 0,
    @SerialName("total_commits") val totalCommits: Int = 0,
    val commits: List<GitHubCommitDto> = emptyList(),
    val files: List<GitHubPullRequestFileDto> = emptyList(),
)

@Serializable
data class GitHubSearchReposResponseDto(
    @SerialName("total_count") val totalCount: Int = 0,
    val items: List<GitHubRepoDto> = emptyList(),
)

@Serializable
data class GitHubTextMatchDto(
    val fragment: String = "",
)

@Serializable
data class GitHubCodeSearchItemDto(
    val name: String = "",
    val path: String = "",
    val sha: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val repository: GitHubRepoDto = GitHubRepoDto(),
    @SerialName("text_matches") val textMatches: List<GitHubTextMatchDto> = emptyList(),
)

@Serializable
data class GitHubSearchCodeResponseDto(
    @SerialName("total_count") val totalCount: Int = 0,
    val items: List<GitHubCodeSearchItemDto> = emptyList(),
)

@Serializable
data class GitHubReadmeDto(
    val name: String = "README.md",
    val path: String = "README.md",
    val content: String? = null,
    val encoding: String? = null,
)

@Serializable
data class GitHubIssueCommentDto(
    val id: Long = 0,
    val user: GitHubOwnerDto = GitHubOwnerDto(),
    @SerialName("author_association") val authorAssociation: String = "",
    val body: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    val reactions: GitHubReactionsDto? = null,
)

@Serializable
data class GitHubCreateCommentRequestDto(
    val body: String,
)

@Serializable
data class GitHubCheckRunAppDto(
    val slug: String? = null,
    val name: String? = null,
)

@Serializable
data class GitHubCheckRunOutputDto(
    val title: String? = null,
    val summary: String? = null,
)

@Serializable
data class GitHubCheckRunDto(
    val id: Long = 0,
    val name: String = "",
    val status: String = "",
    val conclusion: String? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("completed_at") val completedAt: String? = null,
    @SerialName("details_url") val detailsUrl: String? = null,
    @SerialName("html_url") val htmlUrl: String? = null,
    val app: GitHubCheckRunAppDto? = null,
    val output: GitHubCheckRunOutputDto? = null,
)

@Serializable
data class GitHubCheckRunAnnotationDto(
    val path: String = "",
    @SerialName("start_line") val startLine: Int = 0,
    @SerialName("end_line") val endLine: Int = 0,
    @SerialName("annotation_level") val annotationLevel: String = "notice",
    val message: String = "",
    val title: String? = null,
)

@Serializable
data class GitHubCheckRunsResponseDto(
    @SerialName("total_count") val totalCount: Int = 0,
    @SerialName("check_runs") val checkRuns: List<GitHubCheckRunDto> = emptyList(),
)

@Serializable
data class GitHubSearchIssueItemDto(
    val id: Long = 0,
    val number: Int = 0,
    val title: String = "",
    val body: String? = null,
    val state: String = "open",
    @SerialName("state_reason") val stateReason: String? = null,
    val draft: Boolean = false,
    val user: GitHubOwnerDto = GitHubOwnerDto(),
    @SerialName("repository_url") val repositoryUrl: String = "",
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    val labels: List<GitHubLabelDto> = emptyList(),
    @SerialName("pull_request") val pullRequest: JsonObject? = null,
)

@Serializable
data class GitHubSearchIssuesResponseDto(
    @SerialName("total_count") val totalCount: Int = 0,
    val items: List<GitHubSearchIssueItemDto> = emptyList(),
)

@Serializable
data class GitHubEventNumberRefDto(
    val number: Int? = null,
    @SerialName("pull_request") val pullRequest: JsonElement? = null,
)

@Serializable
data class GitHubEventCommentRefDto(
    val id: Long? = null,
)

@Serializable
data class GitHubEventReleaseRefDto(
    val id: Long? = null,
    @SerialName("tag_name") val tagName: String? = null,
)

@Serializable
data class GitHubEventDiscussionRefDto(
    val number: Int? = null,
    val title: String? = null,
)

@Serializable
data class GitHubEventPayloadDto(
    val action: String? = null,
    val ref: String? = null,
    @SerialName("ref_type") val refType: String? = null,
    val head: String? = null,
    @SerialName("pull_request") val pullRequest: GitHubEventNumberRefDto? = null,
    val issue: GitHubEventNumberRefDto? = null,
    val comment: GitHubEventCommentRefDto? = null,
    val release: GitHubEventReleaseRefDto? = null,
    val discussion: GitHubEventDiscussionRefDto? = null,
)

@Serializable
data class GitHubEventRepoDto(
    val id: Long = 0,
    val name: String = "",
)

@Serializable
data class GitHubEventDto(
    val id: String = "",
    val type: String = "",
    val actor: GitHubOwnerDto = GitHubOwnerDto(),
    val repo: GitHubEventRepoDto = GitHubEventRepoDto(),
    val payload: GitHubEventPayloadDto? = null,
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class GraphQlRequestDto(
    val query: String,
    val variables: JsonObject? = null,
)

@Serializable
data class GitHubMarkNotificationsReadRequestDto(
    val read: Boolean,
)

@Serializable
data class GitHubCreateReviewRequestDto(
    val event: String, // "APPROVE", "REQUEST_CHANGES", "COMMENT"
    val body: String = "",
)

@Serializable
data class GitHubPullRequestReviewDto(
    val id: Long = 0,
    val user: GitHubOwnerDto = GitHubOwnerDto(),
    val state: String = "",
    val body: String? = null,
    @SerialName("submitted_at") val submittedAt: String = "",
)

@Serializable
data class GitHubMergePullRequestRequestDto(
    @SerialName("merge_method") val mergeMethod: String,
    @SerialName("commit_title") val commitTitle: String? = null,
    @SerialName("commit_message") val commitMessage: String? = null,
)

@Serializable
data class GitHubMergePullRequestResponseDto(
    val sha: String = "",
    val merged: Boolean = false,
    val message: String = "",
)

@Serializable
data class GitHubCreateIssueRequestDto(
    val title: String,
    val body: String = "",
    val labels: List<String>? = null,
    val assignees: List<String>? = null,
    val milestone: Int? = null,
)

@Serializable
data class GitHubCreatedIssueDto(
    val id: Long = 0,
    val number: Int = 0,
    val title: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
)

@Serializable
data class GitHubContentItemDto(
    val name: String = "",
    val path: String = "",
    val sha: String = "",
    val size: Long = 0L,
    val type: String = "file",
    val content: String? = null,
    val encoding: String? = null,
    @SerialName("download_url") val downloadUrl: String? = null,
)

@Serializable
data class GitHubSearchUsersResponseDto(
    @SerialName("total_count") val totalCount: Int = 0,
    val items: List<GitHubUserDto> = emptyList(),
)

@Serializable
data class GitHubGistFileDto(
    val filename: String = "",
    val language: String? = null,
    val size: Long = 0L,
    @SerialName("raw_url") val rawUrl: String = "",
    val content: String? = null,
)

@Serializable
data class GitHubGistDto(
    val id: String = "",
    val owner: GitHubOwnerDto? = null,
    val description: String? = null,
    val public: Boolean = true,
    @SerialName("updated_at") val updatedAt: String = "",
    val comments: Int = 0,
    val files: Map<String, GitHubGistFileDto> = emptyMap(),
    @SerialName("html_url") val htmlUrl: String = "",
)

@Serializable
data class GitHubBranchCommitRefDto(
    val sha: String = "",
)

@Serializable
data class GitHubBranchDto(
    val name: String = "",
    val commit: GitHubBranchCommitRefDto = GitHubBranchCommitRefDto(),
    val protected: Boolean = false,
)

@Serializable
data class GitHubTagDto(
    val name: String = "",
    val commit: GitHubBranchCommitRefDto = GitHubBranchCommitRefDto(),
)

@Serializable
data class GitHubCommitAuthorDto(
    val name: String = "",
    val email: String = "",
    val date: String = "",
)

@Serializable
data class GitHubCommitInnerDto(
    val message: String = "",
    val author: GitHubCommitAuthorDto = GitHubCommitAuthorDto(),
    val committer: GitHubCommitAuthorDto? = null,
)

@Serializable
data class GitHubCommitSearchItemDto(
    val sha: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val commit: GitHubCommitInnerDto = GitHubCommitInnerDto(),
    val author: GitHubOwnerDto? = null,
    val committer: GitHubOwnerDto? = null,
    val repository: GitHubRepoDto = GitHubRepoDto(),
)

@Serializable
data class GitHubSearchCommitsResponseDto(
    @SerialName("total_count") val totalCount: Int = 0,
    val items: List<GitHubCommitSearchItemDto> = emptyList(),
)

@Serializable
data class GitHubTopicSearchItemDto(
    val name: String = "",
    @SerialName("display_name") val displayName: String? = null,
    @SerialName("short_description") val shortDescription: String? = null,
    val description: String? = null,
    @SerialName("created_by") val createdBy: String? = null,
    val featured: Boolean = false,
    val curated: Boolean = false,
)

@Serializable
data class GitHubSearchTopicsResponseDto(
    @SerialName("total_count") val totalCount: Int = 0,
    val items: List<GitHubTopicSearchItemDto> = emptyList(),
)

@Serializable
data class GitHubCommitStatsDto(
    val total: Int = 0,
    val additions: Int = 0,
    val deletions: Int = 0,
)

@Serializable
data class GitHubCommitDto(
    val sha: String = "",
    val commit: GitHubCommitInnerDto = GitHubCommitInnerDto(),
    val author: GitHubOwnerDto? = null,
    val stats: GitHubCommitStatsDto? = null,
    val files: List<GitHubPullRequestFileDto> = emptyList(),
)

@Serializable
data class GitHubReleaseAssetDto(
    val name: String = "",
    val size: Long = 0L,
    @SerialName("download_count") val downloadCount: Int = 0,
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    val digest: String? = null,
)

@Serializable
data class GitHubWorkflowRunDto(
    val id: Long = 0,
    val name: String? = null,
    @SerialName("display_title") val displayTitle: String? = null,
    @SerialName("run_number") val runNumber: Int = 0,
    @SerialName("head_branch") val headBranch: String? = null,
    val event: String? = null,
    val status: String? = null,
    val conclusion: String? = null,
    val actor: GitHubOwnerDto? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("html_url") val htmlUrl: String? = null,
)

@Serializable
data class GitHubWorkflowRunsResponseDto(
    @SerialName("total_count") val totalCount: Int = 0,
    @SerialName("workflow_runs") val workflowRuns: List<GitHubWorkflowRunDto> = emptyList(),
)

@Serializable
data class GitHubWorkflowStepDto(
    val name: String? = null,
    val status: String? = null,
    val conclusion: String? = null,
    val number: Int = 0,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("completed_at") val completedAt: String? = null,
)

@Serializable
data class GitHubWorkflowJobDto(
    val id: Long = 0,
    @SerialName("run_id") val runId: Long = 0,
    val name: String? = null,
    val status: String? = null,
    val conclusion: String? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("completed_at") val completedAt: String? = null,
    @SerialName("runner_name") val runnerName: String? = null,
    @SerialName("html_url") val htmlUrl: String? = null,
    val steps: List<GitHubWorkflowStepDto>? = null,
)

@Serializable
data class GitHubWorkflowJobsResponseDto(
    @SerialName("total_count") val totalCount: Int = 0,
    val jobs: List<GitHubWorkflowJobDto> = emptyList(),
)

@Serializable
data class GitHubReleaseDto(
    val id: Long = 0,
    @SerialName("tag_name") val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    val author: GitHubOwnerDto? = null,
    @SerialName("published_at") val publishedAt: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    val prerelease: Boolean = false,
    val draft: Boolean = false,
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<GitHubReleaseAssetDto> = emptyList(),
)

@Serializable
data class GitHubRepoSubscriptionDto(
    val subscribed: Boolean = false,
    val ignored: Boolean = false,
)

@Serializable
data class GitHubRepoSubscriptionRequestDto(
    val subscribed: Boolean,
    val ignored: Boolean,
)

@Serializable
data class GitHubThreadSubscriptionRequestDto(
    val ignored: Boolean,
)

@Serializable
data class GitHubMilestoneDto(
    val number: Int = 0,
    val title: String = "",
    val state: String = "open",
    @SerialName("open_issues") val openIssues: Int = 0,
    @SerialName("closed_issues") val closedIssues: Int = 0,
)

@Serializable
data class GitHubReactionsDto(
    @SerialName("+1") val plusOne: Int = 0,
    @SerialName("-1") val minusOne: Int = 0,
    val laugh: Int = 0,
    val hooray: Int = 0,
    val confused: Int = 0,
    val heart: Int = 0,
    val rocket: Int = 0,
    val eyes: Int = 0,
)

@Serializable
data class GitHubIssueTypeDto(
    val name: String = "",
    val color: String = "",
)

@Serializable
data class GitHubIssueDto(
    val id: Long = 0,
    @SerialName("node_id") val nodeId: String = "",
    val number: Int = 0,
    val title: String = "",
    val body: String? = null,
    val state: String = "open",
    @SerialName("state_reason") val stateReason: String? = null,
    val type: GitHubIssueTypeDto? = null,
    val user: GitHubOwnerDto = GitHubOwnerDto(),
    @SerialName("author_association") val authorAssociation: String = "",
    val labels: List<GitHubLabelDto> = emptyList(),
    val assignees: List<GitHubOwnerDto> = emptyList(),
    val milestone: GitHubMilestoneDto? = null,
    val comments: Int = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("closed_at") val closedAt: String? = null,
    @SerialName("closed_by") val closedBy: GitHubOwnerDto? = null,
    @SerialName("pull_request") val pullRequest: JsonObject? = null,
    val reactions: GitHubReactionsDto? = null,
    val locked: Boolean = false,
    @SerialName("active_lock_reason") val activeLockReason: String? = null,
)

@Serializable
data class LockIssueRequestDto(
    @SerialName("lock_reason") val lockReason: String? = null,
)

@Serializable
data class GitHubUpdateIssueRequestDto(
    val title: String? = null,
    val body: String? = null,
    val state: String? = null,
    @SerialName("state_reason") val stateReason: String? = null,
    val assignees: List<String>? = null,
    val milestone: Int? = null,
)

@Serializable
data class GitHubSetLabelsRequestDto(
    val labels: List<String>,
)

@Serializable
data class GitHubUpdateIssueAssigneesRequestDto(
    val assignees: List<String>,
)

@Serializable
data class GitHubUpdateIssueMilestoneRequestDto(
    val milestone: Int?,
)

@Serializable
data class GitHubRequestedReviewersRequestDto(
    val reviewers: List<String> = emptyList(),
    @SerialName("team_reviewers") val teamReviewers: List<String> = emptyList(),
)

@Serializable
data class GitHubUpdateBranchRequestDto(
    @SerialName("expected_head_sha") val expectedHeadSha: String? = null,
)

@Serializable
data class GitHubUpdateBranchResponseDto(
    val message: String = "",
    val url: String = "",
)

@Serializable
data class GitHubUpdateCommentRequestDto(
    val body: String,
)

@Serializable
data class GitHubReactionItemDto(
    val id: Long = 0,
    val content: String = "",
    val user: GitHubOwnerDto = GitHubOwnerDto(),
)

@Serializable
data class GitHubCreatePullRequestRequestDto(
    val title: String,
    val body: String? = null,
    val head: String,
    val base: String,
    val draft: Boolean,
)

@Serializable
data class GitHubWorkflowDto(
    val id: Long = 0,
    val name: String = "",
    val path: String = "",
    val state: String = "active",
)

@Serializable
data class GitHubWorkflowsResponseDto(
    @SerialName("total_count") val totalCount: Int = 0,
    val workflows: List<GitHubWorkflowDto> = emptyList(),
)

@Serializable
data class GitHubWorkflowDispatchRequestDto(
    val ref: String,
    val inputs: Map<String, String>? = null,
)

@Serializable
data class GitHubEnvironmentDto(
    val id: Long = 0,
    val name: String = "",
)

@Serializable
data class GitHubEnvironmentsResponseDto(
    @SerialName("total_count") val totalCount: Int = 0,
    val environments: List<GitHubEnvironmentDto> = emptyList(),
)

@Serializable
data class GitHubCreateReactionRequestDto(
    val content: String,
)

@Serializable
data class GitHubUpdatePullRequestRequestDto(
    val title: String? = null,
    val body: String? = null,
    val state: String? = null,
)

@Serializable
data class GitHubCreateRepoRequestDto(
    val name: String,
    val description: String = "",
    val private: Boolean,
    @SerialName("auto_init") val autoInit: Boolean,
)

// --- Phase 3: File Tree/CRUD, Git Refs, Commit/Gist Comments, Org Teams, Repo Governance, Artifacts & Dependabot ---

@Serializable
data class GitHubGitTreeEntryDto(
    val path: String = "",
    val mode: String = "",
    val type: String = "",
    val sha: String = "",
    val size: Long? = null,
)

@Serializable
data class GitHubGitTreeResponseDto(
    val sha: String = "",
    val truncated: Boolean = false,
    val tree: List<GitHubGitTreeEntryDto> = emptyList(),
)

@Serializable
data class GitHubUpsertFileRequestDto(
    val message: String,
    val content: String,
    val branch: String,
    val sha: String? = null,
)

@Serializable
data class GitHubDeleteFileRequestDto(
    val message: String,
    val sha: String,
    val branch: String,
)

@Serializable
data class GitHubFileCommitResultDto(
    val content: GitHubContentItemDto? = null,
    val commit: GitHubCommitDto? = null,
)

@Serializable
data class GitHubGitRefObjectDto(
    val sha: String = "",
    val type: String = "",
)

@Serializable
data class GitHubGitRefDto(
    val ref: String = "",
    @SerialName("object") val obj: GitHubGitRefObjectDto = GitHubGitRefObjectDto(),
)

@Serializable
data class GitHubCreateGitRefRequestDto(
    val ref: String,
    val sha: String,
)

@Serializable
data class GitHubCommitCommentDto(
    val id: Long = 0L,
    val user: GitHubOwnerDto? = null,
    val body: String = "",
    val path: String? = null,
    val line: Int? = null,
    val position: Int? = null,
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class GitHubCreateCommitCommentRequestDto(
    val body: String,
    val path: String? = null,
    val line: Int? = null,
)

@Serializable
data class GitHubGistFileContentDto(
    val content: String,
)

@Serializable
data class GitHubCreateGistRequestDto(
    val description: String = "",
    val public: Boolean = false,
    val files: Map<String, GitHubGistFileContentDto>,
)

@Serializable
data class GitHubUpdateGistRequestDto(
    val description: String? = null,
    val files: Map<String, GitHubGistFileContentDto?>,
)

@Serializable
data class GitHubGistCommentDto(
    val id: Long = 0L,
    val user: GitHubOwnerDto? = null,
    val body: String = "",
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class GitHubOrgTeamDto(
    val id: Long = 0L,
    val name: String = "",
    val slug: String = "",
    val description: String? = null,
    @SerialName("members_count") val membersCount: Int = 0,
    @SerialName("repos_count") val reposCount: Int = 0,
    val privacy: String? = null,
)

@Serializable
data class GitHubContributorDto(
    val login: String = "",
    @SerialName("avatar_url") val avatarUrl: String = "",
    val contributions: Int = 0,
    @SerialName("html_url") val htmlUrl: String = "",
)

@Serializable
data class GitHubReplaceTopicsRequestDto(
    val names: List<String>,
)

@Serializable
data class GitHubTopicsResponseDto(
    val names: List<String> = emptyList(),
)

@Serializable
data class GitHubCreateReleaseRequestDto(
    @SerialName("tag_name") val tagName: String,
    val name: String = "",
    val body: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
)

@Serializable
data class GitHubUpdateReleaseRequestDto(
    @SerialName("tag_name") val tagName: String? = null,
    val name: String? = null,
    val body: String? = null,
    val draft: Boolean? = null,
    val prerelease: Boolean? = null,
)

@Serializable
data class GitHubGenerateReleaseNotesRequestDto(
    @SerialName("tag_name") val tagName: String,
)

@Serializable
data class GitHubGeneratedReleaseNotesDto(
    val name: String = "",
    val body: String = "",
)

@Serializable
data class GitHubWorkflowArtifactDto(
    val id: Long = 0L,
    val name: String = "",
    @SerialName("size_in_bytes") val sizeInBytes: Long = 0L,
    val expired: Boolean = false,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("archive_download_url") val archiveDownloadUrl: String = "",
)

@Serializable
data class GitHubWorkflowArtifactsResponseDto(
    @SerialName("total_count") val totalCount: Int = 0,
    val artifacts: List<GitHubWorkflowArtifactDto> = emptyList(),
)

@Serializable
data class GitHubDependabotPackageDto(
    val ecosystem: String = "",
    val name: String = "",
)

@Serializable
data class GitHubDependabotDependencyDto(
    @SerialName("package") val pkg: GitHubDependabotPackageDto? = null,
)

@Serializable
data class GitHubDependabotFirstPatchedVersionDto(
    val identifier: String = "",
)

@Serializable
data class GitHubDependabotVulnerabilityDto(
    val severity: String = "",
    @SerialName("vulnerable_version_range") val vulnerableVersionRange: String? = null,
    @SerialName("first_patched_version") val firstPatchedVersion: GitHubDependabotFirstPatchedVersionDto? = null,
)

@Serializable
data class GitHubDependabotAdvisoryDto(
    val summary: String = "",
    val severity: String = "",
)

@Serializable
data class GitHubDependabotAlertDto(
    val number: Int = 0,
    val state: String = "open",
    val dependency: GitHubDependabotDependencyDto? = null,
    @SerialName("security_advisory") val securityAdvisory: GitHubDependabotAdvisoryDto? = null,
    @SerialName("security_vulnerability") val securityVulnerability: GitHubDependabotVulnerabilityDto? = null,
    @SerialName("html_url") val htmlUrl: String = "",
)

interface GitHubApiService {
    @GET("user")
    suspend fun getAuthenticatedUser(): GitHubUserDto

    @GET
    @Headers("${GitHubAuthInterceptor.HEADER_CREDENTIAL_PROBE}: true")
    suspend fun getAuthenticatedUserForValidation(
        @Url url: String,
        @Header("Authorization") authorization: String,
    ): GitHubUserDto

    @GET("notifications")
    suspend fun getNotifications(
        @Query("all") all: Boolean = false,
        @Query("per_page") perPage: Int = 50,
        @Query("page") page: Int = 1,
    ): List<GitHubNotificationDto>

    @GET("user/repos")
    suspend fun getUserRepos(
        @Query("sort") sort: String = "updated",
        @Query("per_page") perPage: Int = 20,
        @Query("affiliation") affiliation: String? = null,
        @Query("page") page: Int = 1,
    ): List<GitHubRepoDto>

    @GET("repos/{owner}/{repo}")
    suspend fun getRepo(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
    ): GitHubRepoDto

    @PATCH("repos/{owner}/{repo}")
    suspend fun updateRepo(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body request: GitHubUpdateRepoRequestDto,
    ): GitHubRepoDto

    @GET("repos/{owner}/{repo}/readme")
    suspend fun getRepoReadme(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("ref") ref: String? = null,
    ): GitHubReadmeDto

    @GET("repos/{owner}/{repo}/pulls")
    suspend fun getPullRequestsPaged(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("state") state: String = "open",
        @Query("per_page") perPage: Int = 30,
        @Query("page") page: Int = 1,
    ): Response<List<GitHubPullRequestDto>>

    @GET("repos/{owner}/{repo}/pulls/{pull_number}")
    suspend fun getPullRequest(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("pull_number") pullNumber: Int,
    ): GitHubPullRequestDto

    @GET("repos/{owner}/{repo}/issues/{issue_number}/comments")
    suspend fun getIssueComments(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("issue_number") issueNumber: Int,
        @Query("per_page") perPage: Int = 50,
    ): List<GitHubIssueCommentDto>

    @POST("repos/{owner}/{repo}/issues/{issue_number}/comments")
    suspend fun createIssueComment(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("issue_number") issueNumber: Int,
        @Body request: GitHubCreateCommentRequestDto,
    ): GitHubIssueCommentDto

    @GET("repos/{owner}/{repo}/commits/{ref}/check-runs")
    suspend fun getCheckRuns(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("ref") ref: String,
        @Query("per_page") perPage: Int = 50,
    ): GitHubCheckRunsResponseDto

    @GET("repos/{owner}/{repo}/pulls/{pull_number}/files")
    suspend fun getPullRequestFiles(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("pull_number") pullNumber: Int,
        @Query("per_page") perPage: Int = 50,
        @Query("page") page: Int = 1,
    ): List<GitHubPullRequestFileDto>

    @GET("repos/{owner}/{repo}/pulls/{pull_number}/files")
    suspend fun getPullRequestFilesPaged(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("pull_number") pullNumber: Int,
        @Query("per_page") perPage: Int = 50,
        @Query("page") page: Int = 1,
    ): Response<List<GitHubPullRequestFileDto>>

    @GET("repos/{owner}/{repo}/compare/{basehead}")
    suspend fun compareCommits(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path(value = "basehead", encoded = true) basehead: String,
        @Query("per_page") perPage: Int = 100,
        @Query("page") page: Int = 1,
    ): Response<GitHubCompareCommitsDto>

    @GET("search/repositories")
    suspend fun searchRepositories(
        @Query("q") query: String,
        @Query("per_page") perPage: Int = 20,
        @Query("sort") sort: String? = null,
        @Query("page") page: Int = 1,
    ): GitHubSearchReposResponseDto

    @GET("search/repositories")
    suspend fun searchRepositoriesPaged(
        @Query("q") query: String,
        @Query("sort") sort: String? = null,
        @Query("order") order: String? = null,
        @Query("per_page") perPage: Int = 20,
        @Query("page") page: Int = 1,
    ): Response<GitHubSearchReposResponseDto>

    @GET("search/users")
    suspend fun searchUsers(
        @Query("q") query: String,
        @Query("sort") sort: String? = null,
        @Query("per_page") perPage: Int = 20,
        @Query("page") page: Int = 1,
    ): GitHubSearchUsersResponseDto

    @GET("search/users")
    suspend fun searchUsersPaged(
        @Query("q") query: String,
        @Query("sort") sort: String? = null,
        @Query("order") order: String? = null,
        @Query("per_page") perPage: Int = 20,
        @Query("page") page: Int = 1,
    ): Response<GitHubSearchUsersResponseDto>

    @Headers("Accept: application/vnd.github.text-match+json")
    @GET("search/code")
    suspend fun searchCode(
        @Query("q") query: String,
        @Query("per_page") perPage: Int = 20,
        @Query("page") page: Int = 1,
    ): GitHubSearchCodeResponseDto

    @Headers("Accept: application/vnd.github.text-match+json")
    @GET("search/code")
    suspend fun searchCodePaged(
        @Query("q") query: String,
        @Query("per_page") perPage: Int = 20,
        @Query("page") page: Int = 1,
    ): Response<GitHubSearchCodeResponseDto>

    @GET("search/issues")
    suspend fun searchIssues(
        @Query("q") query: String,
        @Query("per_page") perPage: Int = 20,
        @Query("page") page: Int = 1,
    ): GitHubSearchIssuesResponseDto

    @GET("search/issues")
    suspend fun searchIssuesPaged(
        @Query("q") query: String,
        @Query("sort") sort: String? = null,
        @Query("order") order: String? = null,
        @Query("per_page") perPage: Int = 20,
        @Query("page") page: Int = 1,
    ): Response<GitHubSearchIssuesResponseDto>

    @GET("search/commits")
    suspend fun searchCommitsPaged(
        @Query("q") query: String,
        @Query("sort") sort: String? = null,
        @Query("order") order: String? = null,
        @Query("per_page") perPage: Int = 20,
        @Query("page") page: Int = 1,
    ): Response<GitHubSearchCommitsResponseDto>

    @GET("search/topics")
    suspend fun searchTopicsPaged(
        @Query("q") query: String,
        @Query("per_page") perPage: Int = 30,
        @Query("page") page: Int = 1,
    ): Response<GitHubSearchTopicsResponseDto>

    @GET("users/{username}/events")
    suspend fun getUserEvents(
        @Path("username") username: String,
        @Query("per_page") perPage: Int = 15,
    ): List<GitHubEventDto>

    @GET("user/starred/{owner}/{repo}")
    suspend fun isRepoStarred(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
    ): Response<Unit>

    @PUT("user/starred/{owner}/{repo}")
    suspend fun starRepository(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
    )

    @DELETE("user/starred/{owner}/{repo}")
    suspend fun unstarRepository(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
    )

    @PATCH("notifications/threads/{thread_id}")
    suspend fun markNotificationThreadRead(
        @Path("thread_id") threadId: String,
    )

    @DELETE("notifications/threads/{thread_id}")
    suspend fun markNotificationThreadDone(
        @Path("thread_id") threadId: String,
    ): Response<Unit>

    @DELETE("notifications/threads/{thread_id}/subscription")
    suspend fun unsubscribeNotificationThread(
        @Path("thread_id") threadId: String,
    ): Response<Unit>

    @PUT("notifications")
    suspend fun markAllNotificationsRead(
        @Body request: GitHubMarkNotificationsReadRequestDto = GitHubMarkNotificationsReadRequestDto(read = true),
    )

    @POST("repos/{owner}/{repo}/pulls/{pull_number}/reviews")
    suspend fun createPullRequestReview(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("pull_number") pullNumber: Int,
        @Body request: GitHubCreateReviewRequestDto,
    ): GitHubPullRequestReviewDto

    @PUT("repos/{owner}/{repo}/pulls/{pull_number}/merge")
    suspend fun mergePullRequest(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("pull_number") pullNumber: Int,
        @Body request: GitHubMergePullRequestRequestDto = GitHubMergePullRequestRequestDto(mergeMethod = "squash"),
    ): GitHubMergePullRequestResponseDto

    @PUT("repos/{owner}/{repo}/pulls/{pull_number}/update-branch")
    suspend fun updatePullRequestBranch(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("pull_number") pullNumber: Int,
        @Body request: GitHubUpdateBranchRequestDto = GitHubUpdateBranchRequestDto(),
    ): GitHubUpdateBranchResponseDto

    @POST("repos/{owner}/{repo}/issues")
    suspend fun createIssue(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body request: GitHubCreateIssueRequestDto,
    ): GitHubCreatedIssueDto

    @GET("repos/{owner}/{repo}/contents")
    suspend fun getRepoRootContents(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("ref") ref: String? = null,
    ): List<GitHubContentItemDto>

    @GET("repos/{owner}/{repo}/contents/{path}")
    suspend fun getRepoDirectoryContents(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path(value = "path", encoded = true) path: String,
        @Query("ref") ref: String? = null,
    ): List<GitHubContentItemDto>

    @GET("repos/{owner}/{repo}/contents/{path}")
    suspend fun getRepoFileContent(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path(value = "path", encoded = true) path: String,
        @Query("ref") ref: String? = null,
    ): GitHubContentItemDto

    @POST("graphql")
    suspend fun executeGraphQl(
        @Body request: GraphQlRequestDto,
    ): JsonObject

    // --- Users & Social ---

    @GET("users/{username}")
    suspend fun getUser(
        @Path("username") username: String,
    ): GitHubUserDto

    @GET("users/{username}/repos")
    suspend fun getPublicUserRepos(
        @Path("username") username: String,
        @Query("sort") sort: String = "updated",
        @Query("per_page") perPage: Int = 30,
        @Query("page") page: Int = 1,
    ): List<GitHubRepoDto>

    @GET("users/{username}/repos")
    suspend fun getPublicUserReposPaged(
        @Path("username") username: String,
        @Query("sort") sort: String = "updated",
        @Query("per_page") perPage: Int = 30,
        @Query("page") page: Int = 1,
    ): Response<List<GitHubRepoDto>>

    @GET("users/{username}/starred")
    suspend fun getUserStarredRepos(
        @Path("username") username: String,
        @Query("per_page") perPage: Int = 30,
        @Query("page") page: Int = 1,
    ): List<GitHubRepoDto>

    @GET("users/{username}/starred")
    suspend fun getUserStarredReposPaged(
        @Path("username") username: String,
        @Query("per_page") perPage: Int = 30,
        @Query("page") page: Int = 1,
    ): Response<List<GitHubRepoDto>>

    @GET("users/{username}/followers")
    suspend fun getUserFollowers(
        @Path("username") username: String,
        @Query("per_page") perPage: Int = 30,
        @Query("page") page: Int = 1,
    ): List<GitHubUserDto>

    @GET("users/{username}/followers")
    suspend fun getUserFollowersPaged(
        @Path("username") username: String,
        @Query("per_page") perPage: Int = 30,
        @Query("page") page: Int = 1,
    ): Response<List<GitHubUserDto>>

    @GET("users/{username}/following")
    suspend fun getUserFollowing(
        @Path("username") username: String,
        @Query("per_page") perPage: Int = 30,
        @Query("page") page: Int = 1,
    ): List<GitHubUserDto>

    @GET("users/{username}/following")
    suspend fun getUserFollowingPaged(
        @Path("username") username: String,
        @Query("per_page") perPage: Int = 30,
        @Query("page") page: Int = 1,
    ): Response<List<GitHubUserDto>>

    @GET("users/{username}/events/public")
    suspend fun getUserPublicEvents(
        @Path("username") username: String,
        @Query("per_page") perPage: Int = 30,
    ): List<GitHubEventDto>

    @GET("orgs/{org}/events")
    suspend fun getOrgPublicEvents(
        @Path("org") org: String,
        @Query("per_page") perPage: Int = 30,
    ): List<GitHubEventDto>

    @GET("users/{username}/received_events")
    suspend fun getUserReceivedEvents(
        @Path("username") username: String,
        @Query("per_page") perPage: Int = 30,
    ): List<GitHubEventDto>

    @GET("users/{username}/received_events")
    suspend fun getUserReceivedEventsPaged(
        @Path("username") username: String,
        @Query("per_page") perPage: Int = 30,
        @Query("page") page: Int = 1,
    ): Response<List<GitHubEventDto>>

    @GET("gists")
    suspend fun getAuthenticatedUserGists(
        @Query("per_page") perPage: Int = 30,
    ): List<GitHubGistDto>

    @GET("users/{username}/gists")
    suspend fun getUserGists(
        @Path("username") username: String,
        @Query("per_page") perPage: Int = 30,
    ): List<GitHubGistDto>

    @GET("gists/{gist_id}")
    suspend fun getGist(
        @Path("gist_id") gistId: String,
    ): GitHubGistDto

    @GET("user/following/{username}")
    suspend fun checkFollowingUser(
        @Path("username") username: String,
    ): Response<Unit>

    @PUT("user/following/{username}")
    suspend fun followUser(
        @Path("username") username: String,
    ): Response<Unit>

    @DELETE("user/following/{username}")
    suspend fun unfollowUser(
        @Path("username") username: String,
    ): Response<Unit>

    @GET("user/starred")
    suspend fun getAuthenticatedUserStarredRepos(
        @Query("per_page") perPage: Int = 30,
        @Query("page") page: Int = 1,
    ): List<GitHubRepoDto>

    @GET("user/starred")
    suspend fun getAuthenticatedUserStarredReposPaged(
        @Query("per_page") perPage: Int = 30,
        @Query("page") page: Int = 1,
    ): Response<List<GitHubRepoDto>>

    @POST("user/repos")
    suspend fun createRepository(
        @Body request: GitHubCreateRepoRequestDto,
    ): GitHubRepoDto

    // --- Repository Deep Dive ---

    @GET("repos/{owner}/{repo}/branches")
    suspend fun getRepoBranches(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 50,
    ): List<GitHubBranchDto>

    @GET("repos/{owner}/{repo}/tags")
    suspend fun getRepoTags(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 50,
    ): List<GitHubTagDto>

    @GET("repos/{owner}/{repo}/commits")
    suspend fun getRepoCommits(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("sha") sha: String? = null,
        @Query("per_page") perPage: Int = 30,
        @Query("page") page: Int = 1,
        @Query("path") path: String? = null,
    ): List<GitHubCommitDto>

    @GET("repos/{owner}/{repo}/commits")
    suspend fun getRepoCommitsPaged(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("sha") sha: String? = null,
        @Query("per_page") perPage: Int = 30,
        @Query("page") page: Int = 1,
        @Query("path") path: String? = null,
    ): Response<List<GitHubCommitDto>>

    @GET("repos/{owner}/{repo}/commits/{ref}")
    suspend fun getRepoCommit(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("ref") ref: String,
    ): GitHubCommitDto

    @GET("repos/{owner}/{repo}/releases")
    suspend fun getRepoReleases(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 20,
        @Query("page") page: Int = 1,
    ): List<GitHubReleaseDto>

    @GET("repos/{owner}/{repo}/releases")
    suspend fun getRepoReleasesPaged(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 20,
        @Query("page") page: Int = 1,
    ): Response<List<GitHubReleaseDto>>

    @GET("repos/{owner}/{repo}/actions/runs")
    suspend fun getRepoWorkflowRuns(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 25,
        @Query("page") page: Int = 1,
    ): GitHubWorkflowRunsResponseDto

    @GET("repos/{owner}/{repo}/actions/runs")
    suspend fun getRepoWorkflowRunsPaged(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 25,
        @Query("page") page: Int = 1,
        @Query("actor") actor: String? = null,
        @Query("branch") branch: String? = null,
        @Query("event") event: String? = null,
        @Query("status") status: String? = null,
    ): Response<GitHubWorkflowRunsResponseDto>

    @GET("repos/{owner}/{repo}/actions/workflows/{workflow_id}/runs")
    suspend fun getWorkflowRunsByWorkflowPaged(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("workflow_id") workflowId: Long,
        @Query("per_page") perPage: Int = 25,
        @Query("page") page: Int = 1,
        @Query("actor") actor: String? = null,
        @Query("branch") branch: String? = null,
        @Query("event") event: String? = null,
        @Query("status") status: String? = null,
    ): Response<GitHubWorkflowRunsResponseDto>

    @GET("repos/{owner}/{repo}/actions/runs/{runId}/jobs")
    suspend fun getWorkflowRunJobs(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("runId") runId: Long,
        @Query("per_page") perPage: Int = 50,
    ): GitHubWorkflowJobsResponseDto

    @Streaming
    @GET("repos/{owner}/{repo}/actions/jobs/{jobId}/logs")
    suspend fun getWorkflowJobLogs(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("jobId") jobId: Long,
    ): ResponseBody

    @GET("repos/{owner}/{repo}/contributors")
    suspend fun getRepoContributors(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 30,
    ): List<GitHubUserDto>

    @GET("repos/{owner}/{repo}/stargazers")
    suspend fun getRepoStargazers(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 30,
    ): List<GitHubUserDto>

    @GET("repos/{owner}/{repo}/subscription")
    suspend fun getRepoSubscription(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
    ): Response<GitHubRepoSubscriptionDto>

    @PUT("repos/{owner}/{repo}/subscription")
    suspend fun setRepoSubscription(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body request: GitHubRepoSubscriptionRequestDto =
            GitHubRepoSubscriptionRequestDto(
                subscribed = true,
                ignored = false,
            ),
    ): GitHubRepoSubscriptionDto

    @DELETE("repos/{owner}/{repo}/subscription")
    suspend fun deleteRepoSubscription(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
    ): Response<Unit>

    @POST("repos/{owner}/{repo}/forks")
    suspend fun forkRepository(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
    ): GitHubRepoDto

    @GET("repos/{owner}/{repo}/forks")
    suspend fun getRepoForks(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("sort") sort: String = "newest",
        @Query("per_page") perPage: Int = 30,
        @Query("page") page: Int = 1,
    ): Response<List<GitHubRepoDto>>

    @GET("repos/{owner}/{repo}/issues")
    suspend fun getRepoIssues(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("state") state: String = "open",
        @Query("per_page") perPage: Int = 30,
        @Query("page") page: Int = 1,
    ): List<GitHubIssueDto>

    @GET("repos/{owner}/{repo}/issues")
    suspend fun getRepoIssuesPaged(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("state") state: String = "open",
        @Query("per_page") perPage: Int = 30,
        @Query("page") page: Int = 1,
    ): Response<List<GitHubIssueDto>>

    // --- Issues & PR Write Actions ---

    @GET("repos/{owner}/{repo}/issues/{issue_number}")
    suspend fun getIssue(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("issue_number") issueNumber: Int,
    ): GitHubIssueDto

    @PATCH("repos/{owner}/{repo}/issues/{issue_number}")
    suspend fun updateIssue(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("issue_number") issueNumber: Int,
        @Body request: GitHubUpdateIssueRequestDto,
    ): GitHubIssueDto

    @GET("repos/{owner}/{repo}/issues/{issue_number}/reactions")
    suspend fun getIssueReactions(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("issue_number") issueNumber: Int,
        @Query("per_page") perPage: Int = 100,
    ): List<GitHubReactionItemDto>

    @POST("repos/{owner}/{repo}/issues/{issue_number}/reactions")
    suspend fun createIssueReaction(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("issue_number") issueNumber: Int,
        @Body request: GitHubCreateReactionRequestDto,
    ): Response<GitHubReactionItemDto>

    @DELETE("repos/{owner}/{repo}/issues/{issue_number}/reactions/{reaction_id}")
    suspend fun deleteIssueReaction(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("issue_number") issueNumber: Int,
        @Path("reaction_id") reactionId: Long,
    ): Response<Unit>

    @PATCH("repos/{owner}/{repo}/pulls/{pull_number}")
    suspend fun updatePullRequest(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("pull_number") pullNumber: Int,
        @Body request: GitHubUpdatePullRequestRequestDto,
    ): GitHubPullRequestDto

    @GET("repos/{owner}/{repo}/pulls/{pull_number}/commits")
    suspend fun getPullRequestCommits(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("pull_number") pullNumber: Int,
        @Query("per_page") perPage: Int = 50,
    ): List<GitHubCommitDto>

    @PUT("notifications/threads/{thread_id}/subscription")
    suspend fun setNotificationThreadSubscription(
        @Path("thread_id") threadId: String,
        @Body request: GitHubThreadSubscriptionRequestDto = GitHubThreadSubscriptionRequestDto(ignored = true),
    ): Response<Unit>

    // --- Triage Metadata & PR Reviewers ---

    @GET("repos/{owner}/{repo}/labels")
    suspend fun getRepoLabels(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 100,
    ): List<GitHubLabelDto>

    @GET("repos/{owner}/{repo}/assignees")
    suspend fun getRepoAssignees(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 100,
    ): List<GitHubUserDto>

    @GET("repos/{owner}/{repo}/milestones")
    suspend fun getRepoMilestones(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("state") state: String = "open",
        @Query("per_page") perPage: Int = 100,
    ): List<GitHubMilestoneDto>

    @PUT("repos/{owner}/{repo}/issues/{issue_number}/labels")
    suspend fun setIssueLabels(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("issue_number") issueNumber: Int,
        @Body request: GitHubSetLabelsRequestDto,
    ): List<GitHubLabelDto>

    @PATCH("repos/{owner}/{repo}/issues/{issue_number}")
    suspend fun updateIssueAssignees(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("issue_number") issueNumber: Int,
        @Body request: GitHubUpdateIssueAssigneesRequestDto,
    ): GitHubIssueDto

    @PATCH("repos/{owner}/{repo}/issues/{issue_number}")
    suspend fun updateIssueMilestone(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("issue_number") issueNumber: Int,
        @Body request: GitHubUpdateIssueMilestoneRequestDto,
    ): GitHubIssueDto

    @POST("repos/{owner}/{repo}/pulls/{pull_number}/requested_reviewers")
    suspend fun requestPullRequestReviewers(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("pull_number") pullNumber: Int,
        @Body request: GitHubRequestedReviewersRequestDto,
    ): GitHubPullRequestDto

    @HTTP(
        method = "DELETE",
        path = "repos/{owner}/{repo}/pulls/{pull_number}/requested_reviewers",
        hasBody = true,
    )
    suspend fun removePullRequestReviewers(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("pull_number") pullNumber: Int,
        @Body request: GitHubRequestedReviewersRequestDto,
    ): GitHubPullRequestDto

    // --- Comment Edit, Delete & Per-Comment Reactions ---

    @PATCH("repos/{owner}/{repo}/issues/comments/{comment_id}")
    suspend fun updateIssueComment(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("comment_id") commentId: Long,
        @Body request: GitHubUpdateCommentRequestDto,
    ): GitHubIssueCommentDto

    @DELETE("repos/{owner}/{repo}/issues/comments/{comment_id}")
    suspend fun deleteIssueComment(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("comment_id") commentId: Long,
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/issues/comments/{comment_id}/reactions")
    suspend fun getIssueCommentReactions(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("comment_id") commentId: Long,
        @Query("per_page") perPage: Int = 100,
    ): List<GitHubReactionItemDto>

    @POST("repos/{owner}/{repo}/issues/comments/{comment_id}/reactions")
    suspend fun createIssueCommentReaction(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("comment_id") commentId: Long,
        @Body request: GitHubCreateReactionRequestDto,
    ): Response<GitHubReactionItemDto>

    @DELETE("repos/{owner}/{repo}/issues/comments/{comment_id}/reactions/{reaction_id}")
    suspend fun deleteIssueCommentReaction(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("comment_id") commentId: Long,
        @Path("reaction_id") reactionId: Long,
    ): Response<Unit>

    // --- Create Pull Request ---

    @POST("repos/{owner}/{repo}/pulls")
    suspend fun createPullRequest(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body request: GitHubCreatePullRequestRequestDto,
    ): GitHubPullRequestDto

    // --- GitHub Actions Write Controls ---

    @POST("repos/{owner}/{repo}/actions/runs/{run_id}/rerun")
    suspend fun rerunWorkflowRun(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("run_id") runId: Long,
    ): Response<Unit>

    @POST("repos/{owner}/{repo}/actions/runs/{run_id}/rerun-failed-jobs")
    suspend fun rerunWorkflowFailedJobs(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("run_id") runId: Long,
    ): Response<Unit>

    @POST("repos/{owner}/{repo}/actions/runs/{run_id}/cancel")
    suspend fun cancelWorkflowRun(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("run_id") runId: Long,
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/actions/workflows")
    suspend fun getRepoWorkflows(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 50,
    ): GitHubWorkflowsResponseDto

    @POST("repos/{owner}/{repo}/actions/workflows/{workflow_id}/dispatches")
    suspend fun dispatchWorkflow(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("workflow_id") workflowId: Long,
        @Body request: GitHubWorkflowDispatchRequestDto,
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/environments")
    suspend fun getRepoEnvironments(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 100,
    ): Response<GitHubEnvironmentsResponseDto>

    // --- Phase 2: PR Timeline, Reviews, Check Annotations & Issue Lock ---

    @GET("repos/{owner}/{repo}/issues/{issue_number}/timeline")
    suspend fun getIssueTimeline(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("issue_number") issueNumber: Int,
        @Query("per_page") perPage: Int = 100,
        @Query("page") page: Int = 1,
    ): Response<List<JsonObject>>

    @GET("repos/{owner}/{repo}/pulls/{pull_number}/reviews")
    suspend fun getPullRequestReviews(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("pull_number") pullNumber: Int,
        @Query("per_page") perPage: Int = 100,
        @Query("page") page: Int = 1,
    ): List<GitHubPullRequestReviewDto>

    @GET("repos/{owner}/{repo}/check-runs/{check_run_id}/annotations")
    suspend fun getCheckRunAnnotations(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("check_run_id") checkRunId: Long,
        @Query("per_page") perPage: Int = 50,
    ): List<GitHubCheckRunAnnotationDto>

    @PUT("repos/{owner}/{repo}/issues/{issue_number}/lock")
    suspend fun lockIssue(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("issue_number") issueNumber: Int,
        @Body request: LockIssueRequestDto? = null,
    ): Response<Unit>

    @DELETE("repos/{owner}/{repo}/issues/{issue_number}/lock")
    suspend fun unlockIssue(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("issue_number") issueNumber: Int,
    ): Response<Unit>

    // --- Phase 3: File Tree, File CRUD, Branches, Commit/Gist Comments, Org Teams, Releases, Artifacts & Security ---

    @GET("repos/{owner}/{repo}/git/trees/{tree_sha}")
    suspend fun getRepoGitTree(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path(value = "tree_sha", encoded = true) treeSha: String,
        @Query("recursive") recursive: Int = 1,
    ): GitHubGitTreeResponseDto

    @PUT("repos/{owner}/{repo}/contents/{path}")
    suspend fun upsertRepoFile(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path(value = "path", encoded = true) path: String,
        @Body request: GitHubUpsertFileRequestDto,
    ): GitHubFileCommitResultDto

    @HTTP(
        method = "DELETE",
        path = "repos/{owner}/{repo}/contents/{path}",
        hasBody = true,
    )
    suspend fun deleteRepoFile(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path(value = "path", encoded = true) path: String,
        @Body request: GitHubDeleteFileRequestDto,
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/git/ref/heads/{branch}")
    suspend fun getGitBranchRef(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path(value = "branch", encoded = true) branch: String,
    ): GitHubGitRefDto

    @POST("repos/{owner}/{repo}/git/refs")
    suspend fun createGitRef(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body request: GitHubCreateGitRefRequestDto,
    ): GitHubGitRefDto

    @DELETE("repos/{owner}/{repo}/git/refs/heads/{branch}")
    suspend fun deleteGitBranchRef(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path(value = "branch", encoded = true) branch: String,
    ): Response<Unit>

    @GET("repos/{owner}/{repo}/commits/{commit_sha}/comments")
    suspend fun getCommitComments(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("commit_sha") commitSha: String,
        @Query("per_page") perPage: Int = 100,
    ): List<GitHubCommitCommentDto>

    @POST("repos/{owner}/{repo}/commits/{commit_sha}/comments")
    suspend fun createCommitComment(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("commit_sha") commitSha: String,
        @Body request: GitHubCreateCommitCommentRequestDto,
    ): GitHubCommitCommentDto

    @POST("gists")
    suspend fun createGist(
        @Body request: GitHubCreateGistRequestDto,
    ): GitHubGistDto

    @PATCH("gists/{gist_id}")
    suspend fun updateGist(
        @Path("gist_id") gistId: String,
        @Body request: GitHubUpdateGistRequestDto,
    ): GitHubGistDto

    @DELETE("gists/{gist_id}")
    suspend fun deleteGist(
        @Path("gist_id") gistId: String,
    ): Response<Unit>

    @GET("gists/{gist_id}/comments")
    suspend fun getGistComments(
        @Path("gist_id") gistId: String,
        @Query("per_page") perPage: Int = 100,
    ): List<GitHubGistCommentDto>

    @POST("gists/{gist_id}/comments")
    suspend fun createGistComment(
        @Path("gist_id") gistId: String,
        @Body request: GitHubCreateCommentRequestDto,
    ): GitHubGistCommentDto

    @GET("orgs/{org}/members")
    suspend fun getOrgMembersPaged(
        @Path("org") org: String,
        @Query("per_page") perPage: Int = 30,
        @Query("page") page: Int = 1,
    ): Response<List<GitHubOwnerDto>>

    @GET("orgs/{org}/teams")
    suspend fun getOrgTeams(
        @Path("org") org: String,
        @Query("per_page") perPage: Int = 100,
    ): List<GitHubOrgTeamDto>

    @GET("repos/{owner}/{repo}/contributors")
    suspend fun getRepoContributorStats(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 50,
    ): List<GitHubContributorDto>

    @PUT("repos/{owner}/{repo}/topics")
    suspend fun replaceRepoTopics(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body request: GitHubReplaceTopicsRequestDto,
    ): GitHubTopicsResponseDto

    @POST("repos/{owner}/{repo}/releases")
    suspend fun createRelease(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body request: GitHubCreateReleaseRequestDto,
    ): GitHubReleaseDto

    @GET("repos/{owner}/{repo}/releases/{release_id}")
    suspend fun getReleaseById(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("release_id") releaseId: Long,
    ): GitHubReleaseDto

    @PATCH("repos/{owner}/{repo}/releases/{release_id}")
    suspend fun updateRelease(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("release_id") releaseId: Long,
        @Body request: GitHubUpdateReleaseRequestDto,
    ): GitHubReleaseDto

    @DELETE("repos/{owner}/{repo}/releases/{release_id}")
    suspend fun deleteRelease(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("release_id") releaseId: Long,
    ): Response<Unit>

    @POST("repos/{owner}/{repo}/releases/generate-notes")
    suspend fun generateReleaseNotes(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Body request: GitHubGenerateReleaseNotesRequestDto,
    ): GitHubGeneratedReleaseNotesDto

    @GET("repos/{owner}/{repo}/actions/runs/{run_id}/artifacts")
    suspend fun getWorkflowRunArtifacts(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("run_id") runId: Long,
        @Query("per_page") perPage: Int = 50,
    ): GitHubWorkflowArtifactsResponseDto

    @GET("repos/{owner}/{repo}/dependabot/alerts")
    suspend fun getDependabotAlerts(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("state") state: String? = null,
        @Query("per_page") perPage: Int = 50,
    ): List<GitHubDependabotAlertDto>
}
