package com.lithub.android.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

@Serializable
data class GitHubUserDto(
    val id: Long = 0,
    val login: String = "",
    val name: String? = null,
    @SerialName("avatar_url") val avatarUrl: String = "",
    val bio: String? = null,
    @SerialName("public_repos") val publicRepos: Int = 0,
    val followers: Int = 0,
)

@Serializable
data class GitHubOwnerDto(
    val login: String = "",
    @SerialName("avatar_url") val avatarUrl: String = "",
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
    ): GitHubSearchReposResponseDto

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
}
