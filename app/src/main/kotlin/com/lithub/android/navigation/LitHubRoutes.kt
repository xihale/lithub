package com.lithub.android.navigation

import androidx.navigation3.runtime.NavKey
import com.lithub.android.core.model.IssuePrSortOption
import com.lithub.android.core.model.IssuePrStateFilter
import com.lithub.android.core.model.SearchScope
import kotlinx.serialization.Serializable

@Serializable
data object TabsHostKey : NavKey

@Serializable
enum class PrInitialSection {
    CONVERSATION,
    COMMITS,
    CHECKS,
}

enum class DetailPaneWidthPreference {
    SPLIT,
    FULL_WIDTH,
}

@Serializable
sealed interface LitHubRoute : NavKey {
    val expandedPanePreference: DetailPaneWidthPreference
        get() = DetailPaneWidthPreference.SPLIT

    @Serializable
    data object Today : LitHubRoute

    @Serializable
    data object Inbox : LitHubRoute

    @Serializable
    data object Explore : LitHubRoute

    @Serializable
    data object Profile : LitHubRoute

    @Serializable
    data class Repo(
        val owner: String,
        val name: String,
    ) : LitHubRoute

    @Serializable
    data class PrDetail(
        val repoFullName: String,
        val number: Int,
        val targetCommentId: Long? = null,
        val initialSection: PrInitialSection = PrInitialSection.CONVERSATION,
    ) : LitHubRoute

    @Serializable
    data class DiffReview(
        val repoFullName: String,
        val number: Int,
        val baseSha: String? = null,
        val headSha: String? = null,
        val targetReviewCommentId: Long? = null,
        val targetFileHash: String? = null,
        val targetDiffSide: String? = null,
        val targetStartLine: Int? = null,
        val targetEndLine: Int? = null,
    ) : LitHubRoute {
        override val expandedPanePreference: DetailPaneWidthPreference
            get() = DetailPaneWidthPreference.FULL_WIDTH
    }

    @Serializable
    data class CommitDetail(
        val owner: String,
        val repo: String,
        val sha: String,
        val targetCommentId: Long? = null,
    ) : LitHubRoute

    @Serializable
    data class CodeViewer(
        val owner: String,
        val repo: String,
        val ref: String,
        val path: String,
        val startLine: Int? = null,
        val endLine: Int? = null,
        val refAndPath: String = listOf(ref, path).filter { it.isNotBlank() }.joinToString("/"),
    ) : LitHubRoute {
        override val expandedPanePreference: DetailPaneWidthPreference
            get() = DetailPaneWidthPreference.FULL_WIDTH
    }

    @Serializable
    data class CodeBrowser(
        val owner: String,
        val repo: String,
        val ref: String,
        val path: String = "",
        val refAndPath: String = listOf(ref, path).filter { it.isNotBlank() }.joinToString("/"),
    ) : LitHubRoute

    @Serializable
    data class WorkflowRunDetail(
        val owner: String,
        val repo: String,
        val runId: Long,
        val jobId: Long? = null,
        val attemptNumber: Int? = null,
    ) : LitHubRoute

    @Serializable
    data class RepoActions(
        val owner: String,
        val repo: String,
        val workflowFile: String? = null,
    ) : LitHubRoute

    @Serializable
    data class RepoIssues(
        val owner: String,
        val repo: String,
        val openComposer: Boolean = false,
        val preferChooser: Boolean = false,
        val initialTitle: String? = null,
        val initialBody: String? = null,
        val initialLabels: List<String> = emptyList(),
        val initialTemplate: String? = null,
        val initialAssignees: List<String> = emptyList(),
        val initialMilestone: String? = null,
        val initialQuery: String? = null,
    ) : LitHubRoute

    @Serializable
    data class RepoPullRequests(
        val owner: String,
        val repo: String,
        val initialQuery: String? = null,
    ) : LitHubRoute

    @Serializable
    data class RepoCommits(
        val owner: String,
        val repo: String,
        val branch: String? = null,
        val refAndPath: String? = branch,
    ) : LitHubRoute

    @Serializable
    data class RepoCompare(
        val owner: String,
        val repo: String,
        val base: String? = null,
        val head: String? = null,
    ) : LitHubRoute {
        override val expandedPanePreference: DetailPaneWidthPreference
            get() = DetailPaneWidthPreference.FULL_WIDTH
    }

    @Serializable
    data class RepoDiscussions(
        val owner: String,
        val repo: String,
        val discussionNumber: Int? = null,
        val categorySlug: String? = null,
        val openComposer: Boolean = false,
        val initialTitle: String? = null,
        val initialBody: String? = null,
        val targetCommentId: Long? = null,
    ) : LitHubRoute

    @Serializable
    data class RepoReleases(
        val owner: String,
        val repo: String,
        val tag: String? = null,
        val releaseId: Long? = null,
        val selectLatest: Boolean = false,
    ) : LitHubRoute

    @Serializable
    data class RepoSecurity(
        val owner: String,
        val repo: String,
        val alertNumber: Int? = null,
    ) : LitHubRoute

    @Serializable
    data class RepoSettings(
        val owner: String,
        val repo: String,
    ) : LitHubRoute

    @Serializable
    data class RepoForks(
        val owner: String,
        val repo: String,
    ) : LitHubRoute

    @Serializable
    data class RepoPeople(
        val owner: String,
        val repo: String,
        val initialTab: Int = 0,
    ) : LitHubRoute

    @Serializable
    data class Search(
        val query: String? = null,
        val scope: SearchScope? = null,
        val issuePrStateFilter: IssuePrStateFilter? = null,
        val issuePrSort: IssuePrSortOption? = null,
    ) : LitHubRoute

    @Serializable
    data object Settings : LitHubRoute {
        override val expandedPanePreference: DetailPaneWidthPreference
            get() = DetailPaneWidthPreference.FULL_WIDTH
    }

    @Serializable
    data object SavedReplies : LitHubRoute
}

@Serializable
data class UserProfileRoute(
    val username: String,
    val initialTab: Int = 0,
    val initialSocialSegment: Int = 0,
) : LitHubRoute

@Serializable
data class IssueDetailRoute(
    val owner: String,
    val repo: String,
    val number: Int,
    val targetCommentId: Long? = null,
) : LitHubRoute

@Serializable
data class GistDetailRoute(
    val gistId: String,
    val owner: String? = null,
) : LitHubRoute

fun defaultExpandedPanePreferenceFor(route: Any?): DetailPaneWidthPreference =
    (route as? LitHubRoute)?.expandedPanePreference ?: DetailPaneWidthPreference.SPLIT
