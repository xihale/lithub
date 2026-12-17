package com.lithub.android.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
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
