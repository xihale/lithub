package com.lithub.android.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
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
data class GitHubCodeSearchItemDto(
    val name: String = "",
    val path: String = "",
    val sha: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val repository: GitHubRepoDto = GitHubRepoDto(),
)

@Serializable
data class GitHubSearchCodeResponseDto(
    @SerialName("total_count") val totalCount: Int = 0,
    val items: List<GitHubCodeSearchItemDto> = emptyList(),
)

@Serializable
data class GraphQlRequestDto(
    val query: String,
    val variables: JsonObject? = null,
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

    @GET("search/code")
    suspend fun searchCode(
        @Query("q") query: String,
        @Query("per_page") perPage: Int = 20,
    ): GitHubSearchCodeResponseDto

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

    @POST("graphql")
    suspend fun executeGraphQl(
        @Body request: GraphQlRequestDto,
    ): JsonObject
}
