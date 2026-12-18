package com.lithub.android.core.model

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

@Serializable
enum class CodeTheme(val label: String) {
    VITESSE("Vitesse"),
    TOKYO_NIGHT("Tokyo Night"),
    FLEXOKI("Flexoki"),
    ATOM_ONE("Atom One"),
}

@Serializable
enum class PrState {
    OPEN,
    DRAFT,
    MERGED,
    CLOSED,
}

@Serializable
enum class CheckStatus {
    PASSING,
    RUNNING,
    FAILING,
    PENDING,
}

@Serializable
enum class NotificationReason {
    REVIEW_REQUESTED,
    MENTION,
    ASSIGN,
    COMMENT,
    CI_ACTIVITY,
    STATE_CHANGE,
}

@Serializable
enum class DiffLineType {
    CONTEXT,
    ADD,
    DELETE,
}

@Serializable
data class RepoSummary(
    val id: String,
    val owner: String,
    val name: String,
    val description: String,
    val primaryLanguage: String,
    val languageColorHex: Long,
    val starsCount: Int,
    val forksCount: Int,
    val openIssuesCount: Int,
    val openPrsCount: Int,
    val defaultBranch: String = "main",
    val isStarred: Boolean = false,
    val isPinned: Boolean = false,
    val isPrivate: Boolean = false,
    val updatedAtRelative: String = "",
    val readmePreview: String = "",
    val isWatching: Boolean = false,
    val ownerAvatarUrl: String = "",
    val licenseName: String? = null,
    val homepage: String? = null,
    val readmeError: String? = null,
) {
    val fullName: String get() = "$owner/$name"
}

@Serializable
data class PrCheckRun(
    val id: String,
    val name: String,
    val status: CheckStatus,
    val duration: String = "",
)

@Serializable
data class PrCheckSummary(
    val passed: Int,
    val total: Int,
    val status: CheckStatus,
    val activeWorkflowName: String = "",
    val runs: List<PrCheckRun> = emptyList(),
)

@Serializable
data class TimelineComment(
    val id: String,
    val authorLogin: String,
    val authorRole: String = "",
    val body: String,
    val codeSnippet: String? = null,
    val createdAtRelative: String,
    val reactions: Map<String, Int> = emptyMap(),
    val isPendingSync: Boolean = false,
    val authorAvatarUrl: String = "",
)

@Serializable
data class PullRequestDetail(
    val id: String,
    val repoFullName: String,
    val number: Int,
    val title: String,
    val body: String,
    val authorLogin: String,
    val state: PrState,
    val sourceBranch: String,
    val targetBranch: String,
    val createdAtRelative: String,
    val additions: Int,
    val deletions: Int,
    val changedFilesCount: Int,
    val checks: PrCheckSummary,
    val labels: List<String> = emptyList(),
    val comments: List<TimelineComment> = emptyList(),
    val isReviewRequested: Boolean = false,
    val authorAvatarUrl: String = "",
    val viewerCanMerge: Boolean = false,
    val viewerCanClose: Boolean = false,
    val viewerCanReview: Boolean = false,
    val isViewerAuthor: Boolean = false,
)

@Serializable
data class NotificationItem(
    val id: String,
    val repoFullName: String,
    val title: String,
    val subjectType: String, // "PullRequest", "Issue", "Release", "CheckSuite"
    val subjectNumber: Int? = null,
    val reason: NotificationReason,
    val authorLogin: String,
    val updatedAtRelative: String,
    val isUnread: Boolean = true,
    val isSaved: Boolean = false,
    val isDone: Boolean = false,
    val groupSection: String = "TODAY",
)

@Serializable
data class DiffLine(
    val oldLineNumber: Int?,
    val newLineNumber: Int?,
    val content: String,
    val type: DiffLineType,
)

@Serializable
data class InlineReviewComment(
    val id: String,
    val lineNumber: Int,
    val authorLogin: String,
    val body: String,
    val createdAtRelative: String,
    val isResolved: Boolean = false,
)

@Serializable
data class DiffHunk(
    val header: String,
    val lines: List<DiffLine>,
    val inlineComments: List<InlineReviewComment> = emptyList(),
)

@Serializable
data class DiffFile(
    val path: String,
    val fileName: String,
    val status: String, // "modified", "added", "deleted"
    val additions: Int,
    val deletions: Int,
    val isViewed: Boolean = false,
    val hunks: List<DiffHunk> = emptyList(),
)

@Serializable
data class CodeFile(
    val repoFullName: String,
    val path: String,
    val branch: String,
    val language: String,
    val lines: List<String>,
    val highlightedLine: Int? = null,
)

@Serializable
data class CodeSearchMatch(
    val id: String,
    val repoFullName: String,
    val filePath: String,
    val lineNumber: Int,
    val matchedLine: String,
    val matchToken: String,
    val language: String,
)

@Serializable
data class ActivityEvent(
    val id: String,
    val actorLogin: String,
    val actionSummary: String,
    val repoFullName: String,
    val targetRef: String,
    val timestampRelative: String,
)

@Serializable
data class RepoContentItem(
    val name: String,
    val path: String,
    val type: String, // "dir", "file", "symlink", "submodule"
    val size: Long = 0L,
    val sha: String = "",
) {
    val isDirectory: Boolean get() = type.equals("dir", ignoreCase = true)
}

@Serializable
data class CreatedIssue(
    val number: Int,
    val title: String,
    val htmlUrl: String = "",
)

@Serializable
data class UserProfileDetail(
    val login: String,
    val name: String,
    val avatarUrl: String,
    val bio: String = "",
    val type: String = "User",
    val company: String = "",
    val location: String = "",
    val blog: String = "",
    val email: String = "",
    val twitterUsername: String = "",
    val publicRepos: Int = 0,
    val publicGists: Int = 0,
    val followers: Int = 0,
    val following: Int = 0,
    val createdAt: String = "",
    val isFollowing: Boolean = false,
    val isCurrentUser: Boolean = false,
)

@Serializable
data class UserSummary(
    val login: String,
    val name: String = "",
    val avatarUrl: String = "",
    val type: String = "User",
    val bio: String = "",
)

@Serializable
data class GitHubEventItem(
    val id: String,
    val type: String,
    val actorLogin: String,
    val actorAvatarUrl: String = "",
    val repoFullName: String,
    val summary: String,
    val createdAt: String = "",
)

@Serializable
data class GistFileItem(
    val filename: String,
    val language: String = "",
    val size: Long = 0L,
    val rawUrl: String = "",
    val content: String? = null,
)

@Serializable
data class GistSummary(
    val id: String,
    val description: String = "",
    val isPublic: Boolean = true,
    val updatedAt: String = "",
    val commentsCount: Int = 0,
    val files: List<GistFileItem> = emptyList(),
    val htmlUrl: String = "",
)

@Serializable
data class RepoBranchItem(
    val name: String,
    val sha: String,
    val isProtected: Boolean = false,
)

@Serializable
data class CommitSummary(
    val sha: String,
    val shortSha: String,
    val messageHeadline: String,
    val messageBody: String = "",
    val authorName: String,
    val authorLogin: String = "",
    val authorAvatarUrl: String = "",
    val authoredAt: String = "",
)

@Serializable
data class CommitDetail(
    val summary: CommitSummary,
    val additions: Int = 0,
    val deletions: Int = 0,
    val files: List<DiffFile> = emptyList(),
)

@Serializable
data class ReleaseAsset(
    val name: String,
    val sizeBytes: Long = 0L,
    val downloadCount: Int = 0,
    val downloadUrl: String = "",
)

@Serializable
data class ReleaseItem(
    val id: String,
    val tagName: String,
    val name: String,
    val body: String = "",
    val authorLogin: String = "",
    val publishedAt: String = "",
    val isPrerelease: Boolean = false,
    val isDraft: Boolean = false,
    val htmlUrl: String = "",
    val assets: List<ReleaseAsset> = emptyList(),
)

@Serializable
data class WorkflowRunItem(
    val id: String,
    val name: String,
    val displayTitle: String = "",
    val runNumber: Int = 0,
    val branch: String = "",
    val event: String = "",
    val status: CheckStatus = CheckStatus.PENDING,
    val conclusion: String? = null,
    val actorLogin: String = "",
    val updatedAt: String = "",
    val htmlUrl: String = "",
)

data class WorkflowStepItem(
    val number: Int,
    val name: String,
    val status: String,
    val conclusion: String? = null,
    val durationSeconds: Long? = null,
)

data class WorkflowJobItem(
    val id: Long,
    val name: String,
    val status: String,
    val conclusion: String? = null,
    val runnerName: String? = null,
    val durationSeconds: Long? = null,
    val htmlUrl: String = "",
    val steps: ImmutableList<WorkflowStepItem> = persistentListOf(),
)

@Serializable
data class IssueSummary(
    val id: String,
    val owner: String,
    val repo: String,
    val number: Int,
    val title: String,
    val state: String, // "OPEN" / "CLOSED"
    val author: String,
    val authorAvatarUrl: String = "",
    val labels: List<String> = emptyList(),
    val commentsCount: Int = 0,
    val updatedAt: String = "",
    val isPullRequest: Boolean = false,
)

@Serializable
data class IssueDetail(
    val owner: String,
    val repo: String,
    val number: Int,
    val title: String,
    val body: String = "",
    val state: String, // "OPEN" / "CLOSED"
    val author: String,
    val authorAvatarUrl: String = "",
    val labels: List<String> = emptyList(),
    val assignees: List<String> = emptyList(),
    val milestone: String? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
    val comments: List<TimelineComment> = emptyList(),
    val reactions: Map<String, Int> = emptyMap(),
    val viewerCanEdit: Boolean = false,
)

@Serializable
data class CreateRepoRequest(
    val name: String,
    val description: String = "",
    val isPrivate: Boolean = false,
    val autoInit: Boolean = true,
)

@Serializable
data class CreatedRepo(
    val name: String,
    val description: String = "",
    val isPrivate: Boolean = false,
    val fullName: String,
    val owner: String,
    val htmlUrl: String = "",
)
