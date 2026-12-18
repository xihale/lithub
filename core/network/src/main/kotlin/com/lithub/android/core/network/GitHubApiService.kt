package com.lithub.android.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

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
    @SerialName("forks_count") val forksCount: Int = 0,
    @SerialName("open_issues_count") val openIssuesCount: Int = 0,
    @SerialName("default_branch") val defaultBranch: String = "main",
    val private: Boolean = false,
    @SerialName("updated_at") val updatedAt: String = "",
    val homepage: String? = null,
    val license: GitHubLicenseDto? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    val permissions: RepoPermissionsDto? = null,
)

@Serializable
data class GitHubNotificationSubjectDto(
    val title: String = "",
    val type: String = "PullRequest",
    val url: String? = null,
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
data class GitHubPullRequestBranchDto(
    val ref: String = "",
    val sha: String = "",
)

@Serializable
data class GitHubLabelDto(
    val name: String = "",
    val color: String = "",
)

@Serializable
data class GitHubPullRequestDto(
    val id: Long = 0,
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
    @SerialName("requested_reviewers") val requestedReviewers: List<GitHubUserDto> = emptyList(),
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
)

@Serializable
data class GitHubCreateCommentRequestDto(
    val body: String,
)

@Serializable
data class GitHubCheckRunDto(
    val id: Long = 0,
    val name: String = "",
    val status: String = "",
    val conclusion: String? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("completed_at") val completedAt: String? = null,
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
)

@Serializable
data class GitHubEventPayloadDto(
    val action: String? = null,
    val ref: String? = null,
    @SerialName("ref_type") val refType: String? = null,
    @SerialName("pull_request") val pullRequest: GitHubEventNumberRefDto? = null,
    val issue: GitHubEventNumberRefDto? = null,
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
    val read: Boolean = true,
)

@Serializable
data class GitHubCreateReviewRequestDto(
    val event: String, // "APPROVE", "REQUEST_CHANGES", "COMMENT"
    val body: String = "",
)

@Serializable
data class GitHubPullRequestReviewDto(
    val id: Long = 0,
    val state: String = "",
    val body: String? = null,
)

@Serializable
data class GitHubMergePullRequestRequestDto(
    @SerialName("merge_method") val mergeMethod: String = "squash",
    @SerialName("commit_title") val commitTitle: String? = null,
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
    val ignored: Boolean = false,
)

@Serializable
data class GitHubThreadSubscriptionRequestDto(
    val ignored: Boolean,
)

@Serializable
data class GitHubMilestoneDto(
    val title: String = "",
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
data class GitHubIssueDto(
    val id: Long = 0,
    val number: Int = 0,
    val title: String = "",
    val body: String? = null,
    val state: String = "open",
    val user: GitHubOwnerDto = GitHubOwnerDto(),
    val labels: List<GitHubLabelDto> = emptyList(),
    val assignees: List<GitHubOwnerDto> = emptyList(),
    val milestone: GitHubMilestoneDto? = null,
    val comments: Int = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("pull_request") val pullRequest: JsonObject? = null,
    val reactions: GitHubReactionsDto? = null,
)

@Serializable
data class GitHubUpdateIssueRequestDto(
    val title: String? = null,
    val body: String? = null,
    val state: String? = null,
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
data class GitHubCreatePullRequestCommentRequestDto(
    val body: String,
    @SerialName("commit_id") val commitId: String,
    val path: String,
    val line: Int,
    val side: String,
)

@Serializable
data class GitHubPullRequestReviewCommentDto(
    val id: Long = 0,
    val user: GitHubOwnerDto = GitHubOwnerDto(),
    val body: String = "",
    val path: String = "",
    val line: Int? = null,
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class GitHubCreateRepoRequestDto(
    val name: String,
    val description: String = "",
    val private: Boolean,
    @SerialName("auto_init") val autoInit: Boolean,
)

interface GitHubApiService {
    @GET("user")
    suspend fun getAuthenticatedUser(): GitHubUserDto

    @GET("notifications")
    suspend fun getNotifications(
        @Query("all") all: Boolean = false,
        @Query("per_page") perPage: Int = 30,
    ): List<GitHubNotificationDto>

    @GET("user/repos")
    suspend fun getUserRepos(
        @Query("sort") sort: String = "updated",
        @Query("per_page") perPage: Int = 20,
    ): List<GitHubRepoDto>

    @GET("repos/{owner}/{repo}")
    suspend fun getRepo(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
    ): GitHubRepoDto

    @GET("repos/{owner}/{repo}/readme")
    suspend fun getRepoReadme(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
    ): GitHubReadmeDto

    @GET("repos/{owner}/{repo}/pulls")
    suspend fun getPullRequests(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("state") state: String = "open",
        @Query("per_page") perPage: Int = 10,
    ): List<GitHubPullRequestDto>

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
    ): List<GitHubPullRequestFileDto>

    @GET("search/repositories")
    suspend fun searchRepositories(
        @Query("q") query: String,
        @Query("per_page") perPage: Int = 20,
        @Query("sort") sort: String? = null,
    ): GitHubSearchReposResponseDto

    @GET("search/users")
    suspend fun searchUsers(
        @Query("q") query: String,
        @Query("sort") sort: String? = null,
        @Query("per_page") perPage: Int = 20,
    ): GitHubSearchUsersResponseDto

    @Headers("Accept: application/vnd.github.text-match+json")
    @GET("search/code")
    suspend fun searchCode(
        @Query("q") query: String,
        @Query("per_page") perPage: Int = 20,
    ): GitHubSearchCodeResponseDto

    @GET("search/issues")
    suspend fun searchIssues(
        @Query("q") query: String,
        @Query("per_page") perPage: Int = 20,
    ): GitHubSearchIssuesResponseDto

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

    @PUT("notifications")
    suspend fun markAllNotificationsRead(
        @Body request: GitHubMarkNotificationsReadRequestDto = GitHubMarkNotificationsReadRequestDto(),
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
        @Body request: GitHubMergePullRequestRequestDto = GitHubMergePullRequestRequestDto(),
    ): GitHubMergePullRequestResponseDto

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
    ): List<GitHubRepoDto>

    @GET("users/{username}/starred")
    suspend fun getUserStarredRepos(
        @Path("username") username: String,
        @Query("per_page") perPage: Int = 30,
    ): List<GitHubRepoDto>

    @GET("users/{username}/followers")
    suspend fun getUserFollowers(
        @Path("username") username: String,
        @Query("per_page") perPage: Int = 30,
    ): List<GitHubUserDto>

    @GET("users/{username}/following")
    suspend fun getUserFollowing(
        @Path("username") username: String,
        @Query("per_page") perPage: Int = 30,
    ): List<GitHubUserDto>

    @GET("users/{username}/events/public")
    suspend fun getUserPublicEvents(
        @Path("username") username: String,
        @Query("per_page") perPage: Int = 30,
    ): List<GitHubEventDto>

    @GET("users/{username}/received_events")
    suspend fun getUserReceivedEvents(
        @Path("username") username: String,
        @Query("per_page") perPage: Int = 30,
    ): List<GitHubEventDto>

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
    ): List<GitHubRepoDto>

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
    ): List<GitHubCommitDto>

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
    ): List<GitHubReleaseDto>

    @GET("repos/{owner}/{repo}/actions/runs")
    suspend fun getRepoWorkflowRuns(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("per_page") perPage: Int = 25,
    ): GitHubWorkflowRunsResponseDto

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
        @Body request: GitHubRepoSubscriptionRequestDto = GitHubRepoSubscriptionRequestDto(subscribed = true),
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

    @GET("repos/{owner}/{repo}/issues")
    suspend fun getRepoIssues(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Query("state") state: String = "open",
        @Query("per_page") perPage: Int = 30,
    ): List<GitHubIssueDto>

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

    @POST("repos/{owner}/{repo}/issues/{issue_number}/reactions")
    suspend fun createIssueReaction(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("issue_number") issueNumber: Int,
        @Body request: GitHubCreateReactionRequestDto,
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

    @POST("repos/{owner}/{repo}/pulls/{pull_number}/comments")
    suspend fun createPullRequestComment(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
        @Path("pull_number") pullNumber: Int,
        @Body request: GitHubCreatePullRequestCommentRequestDto,
    ): GitHubPullRequestReviewCommentDto

    @PUT("notifications/threads/{thread_id}/subscription")
    suspend fun setNotificationThreadSubscription(
        @Path("thread_id") threadId: String,
        @Body request: GitHubThreadSubscriptionRequestDto = GitHubThreadSubscriptionRequestDto(ignored = true),
    ): Response<Unit>
}
