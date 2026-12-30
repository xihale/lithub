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
enum class CodeTheme(
    val label: String,
) {
    VITESSE("Vitesse"),
    TOKYO_NIGHT("Tokyo Night"),
    FLEXOKI("Flexoki"),
    ATOM_ONE("Atom One"),
}

@Serializable
data class CacheStorageStats(
    val httpCacheBytes: Long = 0L,
    val imageCacheBytes: Long = 0L,
    val memoryEntryCount: Int = 0,
) {
    val totalDiskBytes: Long get() = httpCacheBytes + imageCacheBytes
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
    TEAM_MENTION,
    ASSIGN,
    APPROVAL_REQUESTED,
    SECURITY_ALERT,
    COMMENT,
    AUTHOR,
    SUBSCRIBED,
    CI_ACTIVITY,
    STATE_CHANGE,
    MANUAL,
    INVITATION,
    OTHER,
}

val NotificationReason.isHighSignalFocus: Boolean
    get() =
        this == NotificationReason.REVIEW_REQUESTED ||
            this == NotificationReason.ASSIGN ||
            this == NotificationReason.MENTION ||
            this == NotificationReason.TEAM_MENTION ||
            this == NotificationReason.SECURITY_ALERT ||
            this == NotificationReason.APPROVAL_REQUESTED

@Serializable
enum class DiffLineType {
    CONTEXT,
    ADD,
    DELETE,
}

@Serializable
enum class RepoWatchState {
    NOT_WATCHING,
    WATCHING,
    IGNORING,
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
    val watchState: RepoWatchState = RepoWatchState.NOT_WATCHING,
    val watchersCount: Int = 0,
    val ownerAvatarUrl: String = "",
    val licenseName: String? = null,
    val homepage: String? = null,
    val readmeError: GitHubError? = null,
    val viewerCanPush: Boolean? = null,
    val viewerIsAdmin: Boolean? = null,
    val viewerCanTriage: Boolean? = null,
    val isArchived: Boolean = false,
) {
    val fullName: String get() = "$owner/$name"
}

@Serializable
data class PrCheckRun(
    val id: String,
    val name: String,
    val status: CheckStatus,
    val duration: String = "",
    val checkRunId: Long = id.toLongOrNull() ?: 0L,
    val appSlug: String? = null,
    val outputTitle: String? = null,
    val outputSummary: String? = null,
    val workflowRunId: Long? = null,
)

@Serializable
data class CheckRunAnnotation(
    val path: String,
    val startLine: Int,
    val endLine: Int,
    val annotationLevel: String,
    val message: String,
    val title: String? = null,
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
    val databaseId: Long = id.toLongOrNull() ?: 0L,
    val viewerReactions: Set<String> = emptySet(),
    val nodeId: String = "",
    val isMinimized: Boolean = false,
    val minimizedReason: String? = null,
    val viewerCanMinimize: Boolean = false,
    val viewerCanUnminimize: Boolean = false,
) {
    val canMinimizeNow: Boolean
        get() = nodeId.isNotBlank() && viewerCanMinimize && !isMinimized

    val canUnminimizeNow: Boolean
        get() = nodeId.isNotBlank() && viewerCanUnminimize && isMinimized
}

@Serializable
data class CommentModerationState(
    val nodeId: String,
    val isMinimized: Boolean = false,
    val minimizedReason: String? = null,
    val viewerCanMinimize: Boolean = false,
    val viewerCanUnminimize: Boolean = false,
)

@Serializable
data class RepoLabel(
    val name: String,
    val colorHex: String = "",
    val description: String = "",
)

@Serializable
data class RepoMilestone(
    val number: Int,
    val title: String,
    val state: String = "open",
    val openIssues: Int = 0,
    val closedIssues: Int = 0,
)

@Serializable
data class SimpleUser(
    val login: String,
    val avatarUrl: String = "",
)

@Serializable
data class PrReviewThreadComment(
    val id: String,
    val databaseId: Long = 0L,
    val authorLogin: String = "",
    val authorAvatarUrl: String = "",
    val body: String = "",
    val createdAt: String = "",
    val isPending: Boolean = false,
    val nodeId: String = id,
    val isMinimized: Boolean = false,
    val minimizedReason: String? = null,
    val viewerCanMinimize: Boolean = false,
    val viewerCanUnminimize: Boolean = false,
)

@Serializable
data class PullRequestReviewThread(
    val threadId: String,
    val isResolved: Boolean,
    val commentDatabaseIds: List<Long> = emptyList(),
    val path: String = "",
    val line: Int? = null,
    val startLine: Int? = null,
    val diffSide: String = "RIGHT",
    val isOutdated: Boolean = false,
    val isPending: Boolean = false,
    val comments: List<PrReviewThreadComment> = emptyList(),
)

@Serializable
data class PendingPullRequestReview(
    val reviewId: String,
    val databaseId: Long = 0L,
    val body: String = "",
    val commentCount: Int = 0,
    val authorLogin: String = "",
)

@Serializable
data class PrTimelineEvent(
    val id: String,
    val eventType: String,
    val actorLogin: String = "",
    val actorAvatarUrl: String = "",
    val createdAt: String = "",
    val body: String = "",
    val commitSha: String? = null,
    val commitMessage: String? = null,
    val labelName: String? = null,
    val labelColor: String? = null,
    val reviewState: String? = null,
    val targetLogin: String? = null,
    val renameFrom: String? = null,
    val renameTo: String? = null,
    val lockReason: String? = null,
    val referenceTitle: String? = null,
    val referenceNumber: Int? = null,
    val referenceUrl: String? = null,
    val referenceRepoFullName: String? = null,
    val referenceIsPullRequest: Boolean = false,
    val referenceState: String? = null,
    val commitUrl: String? = null,
    val issueTypeName: String? = null,
    val issueTypeColor: String? = null,
    val milestoneTitle: String? = null,
    val stateReason: String? = null,
    val dismissalMessage: String? = null,
    val authorRole: String = "",
    val reactions: Map<String, Int> = emptyMap(),
    val viewerReactions: Set<String> = emptySet(),
    val nodeId: String = "",
    val isMinimized: Boolean = false,
    val minimizedReason: String? = null,
    val viewerCanMinimize: Boolean = false,
    val viewerCanUnminimize: Boolean = false,
)

@Serializable
data class PrReviewSummary(
    val id: Long,
    val reviewerLogin: String,
    val reviewerAvatarUrl: String = "",
    val state: String,
    val body: String = "",
    val submittedAt: String = "",
    val nodeId: String = "",
)

@Serializable
data class CommentReaction(
    val id: Long,
    val content: String,
    val userLogin: String = "",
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
    val labelColors: Map<String, String> = emptyMap(),
    val comments: List<TimelineComment> = emptyList(),
    val isReviewRequested: Boolean = false,
    val authorAvatarUrl: String = "",
    val authorRole: String = "",
    val viewerCanMerge: Boolean = false,
    val viewerCanClose: Boolean = false,
    val viewerCanReview: Boolean = false,
    val isViewerAuthor: Boolean = false,
    val nodeId: String = "",
    val assignees: List<String> = emptyList(),
    val milestone: String? = null,
    val milestoneNumber: Int? = null,
    val requestedReviewers: List<String> = emptyList(),
    val requestedTeamReviewers: List<String> = emptyList(),
    val isDraft: Boolean = false,
    val locked: Boolean = false,
    val activeLockReason: String? = null,
    val mergedBy: String? = null,
    val mergedAt: String? = null,
    val closedAt: String? = null,
    val autoMergeEnabled: Boolean = false,
    val headRepoFullName: String? = null,
    val viewerCanWrite: Boolean = false,
    val mergeableState: String? = null,
    val headSha: String? = null,
) {
    val pullRequestNodeId: String? get() = nodeId.takeIf { it.isNotBlank() }
}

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
    val updatedAtEpochMs: Long? = null,
    val subjectUrl: String? = null,
    val latestCommentUrl: String? = null,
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
    val databaseId: Long = id.toLongOrNull() ?: 0L,
    val threadId: String? = null,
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
    val rawUrl: String? = null,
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
    val target: EventTarget = EventTarget.Repository,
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
data class UserStatus(
    val emoji: String = "",
    val message: String = "",
    val indicatesLimitedAvailability: Boolean = false,
    val expiresAt: String = "",
    val organizationLogin: String = "",
) {
    val isEmpty: Boolean
        get() = emoji.isBlank() && message.isBlank() && !indicatesLimitedAvailability
}

@Serializable
data class UpdateUserProfileRequest(
    val name: String? = null,
    val bio: String? = null,
    val company: String? = null,
    val location: String? = null,
    val blog: String? = null,
    val twitterUsername: String? = null,
) {
    val hasChanges: Boolean
        get() =
            name != null ||
                bio != null ||
                company != null ||
                location != null ||
                blog != null ||
                twitterUsername != null
}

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
    val privateGists: Int = 0,
    val followers: Int = 0,
    val following: Int = 0,
    val createdAt: String = "",
    val isFollowing: Boolean = false,
    val isCurrentUser: Boolean = false,
    val status: UserStatus? = null,
) {
    val totalGists: Int
        get() = publicGists + privateGists

    companion object {
        const val MAX_BIO_LENGTH = 160
    }
}

@Serializable
data class UserSummary(
    val login: String,
    val name: String = "",
    val avatarUrl: String = "",
    val type: String = "User",
    val bio: String = "",
)

@Serializable
sealed interface EventTarget {
    @Serializable
    data class PullRequest(
        val number: Int,
        val commentId: Long? = null,
        val commentKind: NotificationCommentKind? = null,
    ) : EventTarget

    @Serializable
    data class Issue(
        val number: Int,
        val commentId: Long? = null,
    ) : EventTarget

    @Serializable
    data class Release(
        val releaseId: Long? = null,
        val tagName: String? = null,
    ) : EventTarget

    @Serializable
    data class Commit(
        val sha: String,
    ) : EventTarget

    @Serializable
    data class Discussion(
        val number: Int? = null,
    ) : EventTarget

    @Serializable
    data class CodeBrowser(
        val ref: String,
    ) : EventTarget

    @Serializable
    data object Repository : EventTarget
}

@Serializable
data class GitHubEventItem(
    val id: String,
    val type: String,
    val actorLogin: String,
    val actorAvatarUrl: String = "",
    val repoFullName: String,
    val summary: String,
    val createdAt: String = "",
    val target: EventTarget = EventTarget.Repository,
)

private fun parseRepoOwnerAndName(repoFullName: String): Pair<String, String>? {
    val slash = repoFullName.indexOf('/')
    val hasSingleInternalSlash =
        slash > 0 && slash < repoFullName.lastIndex && repoFullName.indexOf('/', slash + 1) < 0
    return if (!hasSingleInternalSlash) {
        null
    } else {
        val owner = repoFullName.substring(0, slash).trim()
        val repo = repoFullName.substring(slash + 1).trim()
        if (owner.isNotEmpty() && repo.isNotEmpty()) owner to repo else null
    }
}

fun GitHubEventItem.repoOwnerAndName(): Pair<String, String>? = parseRepoOwnerAndName(repoFullName)

fun ActivityEvent.repoOwnerAndName(): Pair<String, String>? = parseRepoOwnerAndName(repoFullName)

private fun EventTarget.PullRequest.dispatchTo(
    owner: String,
    repo: String,
    onOpenPr: ((repoFullName: String, number: Int, targetCommentId: Long?) -> Unit)?,
    onOpenPrReviewComment: ((repoFullName: String, number: Int, targetReviewCommentId: Long) -> Unit)?,
): Boolean {
    if (number <= 0) return false
    val repoFullName = "$owner/$repo"
    val reviewCommentId =
        commentId
            ?.takeIf { it > 0L && commentKind == NotificationCommentKind.PULL_REQUEST_REVIEW_COMMENT }
    return when {
        reviewCommentId != null && onOpenPrReviewComment != null -> {
            onOpenPrReviewComment(repoFullName, number, reviewCommentId)
            true
        }
        onOpenPr != null -> {
            onOpenPr(repoFullName, number, commentId)
            true
        }
        else -> false
    }
}

private fun EventTarget.Release.dispatchTo(
    owner: String,
    repo: String,
    onOpenRelease: ((owner: String, repo: String, tag: String?, releaseId: Long?) -> Unit)?,
): Boolean {
    val hasIdentifier = releaseId != null || !tagName.isNullOrBlank()
    if (onOpenRelease == null || !hasIdentifier) return false
    onOpenRelease(owner, repo, tagName, releaseId)
    return true
}

private fun EventTarget.CodeBrowser.dispatchTo(
    owner: String,
    repo: String,
    onOpenCodeBrowser: ((owner: String, repo: String, ref: String) -> Unit)?,
): Boolean {
    val trimmedRef = ref.trim()
    if (onOpenCodeBrowser == null || trimmedRef.isEmpty()) return false
    onOpenCodeBrowser(owner, repo, trimmedRef)
    return true
}

@Suppress("LongParameterList")
fun EventTarget.dispatch(
    repoFullName: String,
    onOpenRepo: (owner: String, name: String) -> Unit,
    onOpenPr: ((repoFullName: String, number: Int, targetCommentId: Long?) -> Unit)? = null,
    onOpenPrReviewComment: ((repoFullName: String, number: Int, targetReviewCommentId: Long) -> Unit)? = null,
    onOpenIssue: ((owner: String, repo: String, number: Int, targetCommentId: Long?) -> Unit)? = null,
    onOpenRelease: ((owner: String, repo: String, tag: String?, releaseId: Long?) -> Unit)? = null,
    onOpenCommit: ((owner: String, repo: String, sha: String) -> Unit)? = null,
    onOpenDiscussions: ((owner: String, repo: String, discussionNumber: Int?) -> Unit)? = null,
    onOpenCodeBrowser: ((owner: String, repo: String, ref: String) -> Unit)? = null,
) {
    val (owner, repo) = parseRepoOwnerAndName(repoFullName) ?: return
    val handled =
        when (this) {
            is EventTarget.PullRequest -> dispatchTo(owner, repo, onOpenPr, onOpenPrReviewComment)
            is EventTarget.Issue ->
                onOpenIssue?.takeIf { number > 0 }?.also { it(owner, repo, number, commentId) } != null
            is EventTarget.Release -> dispatchTo(owner, repo, onOpenRelease)
            is EventTarget.Commit ->
                onOpenCommit?.takeIf { sha.isNotBlank() }?.also { it(owner, repo, sha) } != null
            is EventTarget.Discussion ->
                onOpenDiscussions?.also { it(owner, repo, number?.takeIf { n -> n > 0 }) } != null
            is EventTarget.CodeBrowser -> dispatchTo(owner, repo, onOpenCodeBrowser)
            EventTarget.Repository -> false
        }
    if (!handled) {
        onOpenRepo(owner, repo)
    }
}

@Suppress("LongParameterList")
fun GitHubEventItem.dispatchTarget(
    onOpenRepo: (owner: String, name: String) -> Unit,
    onOpenPr: ((repoFullName: String, number: Int, targetCommentId: Long?) -> Unit)? = null,
    onOpenPrReviewComment: ((repoFullName: String, number: Int, targetReviewCommentId: Long) -> Unit)? = null,
    onOpenIssue: ((owner: String, repo: String, number: Int, targetCommentId: Long?) -> Unit)? = null,
    onOpenRelease: ((owner: String, repo: String, tag: String?, releaseId: Long?) -> Unit)? = null,
    onOpenCommit: ((owner: String, repo: String, sha: String) -> Unit)? = null,
    onOpenDiscussions: ((owner: String, repo: String, discussionNumber: Int?) -> Unit)? = null,
    onOpenCodeBrowser: ((owner: String, repo: String, ref: String) -> Unit)? = null,
) {
    target.dispatch(
        repoFullName = repoFullName,
        onOpenRepo = onOpenRepo,
        onOpenPr = onOpenPr,
        onOpenPrReviewComment = onOpenPrReviewComment,
        onOpenIssue = onOpenIssue,
        onOpenRelease = onOpenRelease,
        onOpenCommit = onOpenCommit,
        onOpenDiscussions = onOpenDiscussions,
        onOpenCodeBrowser = onOpenCodeBrowser,
    )
}

@Suppress("LongParameterList")
fun ActivityEvent.dispatchTarget(
    onOpenRepo: (owner: String, name: String) -> Unit,
    onOpenPr: ((repoFullName: String, number: Int, targetCommentId: Long?) -> Unit)? = null,
    onOpenPrReviewComment: ((repoFullName: String, number: Int, targetReviewCommentId: Long) -> Unit)? = null,
    onOpenIssue: ((owner: String, repo: String, number: Int, targetCommentId: Long?) -> Unit)? = null,
    onOpenRelease: ((owner: String, repo: String, tag: String?, releaseId: Long?) -> Unit)? = null,
    onOpenCommit: ((owner: String, repo: String, sha: String) -> Unit)? = null,
    onOpenDiscussions: ((owner: String, repo: String, discussionNumber: Int?) -> Unit)? = null,
    onOpenCodeBrowser: ((owner: String, repo: String, ref: String) -> Unit)? = null,
) {
    target.dispatch(
        repoFullName = repoFullName,
        onOpenRepo = onOpenRepo,
        onOpenPr = onOpenPr,
        onOpenPrReviewComment = onOpenPrReviewComment,
        onOpenIssue = onOpenIssue,
        onOpenRelease = onOpenRelease,
        onOpenCommit = onOpenCommit,
        onOpenDiscussions = onOpenDiscussions,
        onOpenCodeBrowser = onOpenCodeBrowser,
    )
}

@Serializable
data class ContributionDay(
    val date: String,
    val count: Int,
    val level: Int,
)

@Serializable
data class ContributionCalendar(
    val totalContributions: Int = 0,
    val weeks: List<List<ContributionDay>> = emptyList(),
) {
    val isEmpty: Boolean get() = weeks.isEmpty()
}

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
    val ownerLogin: String = "",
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
data class BlameRange(
    val startingLine: Int,
    val endingLine: Int,
    val age: Int,
    val commitSha: String,
    val abbreviatedSha: String,
    val messageHeadline: String,
    val committedDate: String,
    val authorName: String,
    val authorAvatarUrl: String = "",
    val parentCommitSha: String? = null,
)

@Serializable
data class CommitDetail(
    val summary: CommitSummary,
    val additions: Int = 0,
    val deletions: Int = 0,
    val files: List<DiffFile> = emptyList(),
)

@Serializable
data class RepoComparison(
    val baseRef: String,
    val headRef: String,
    val status: String = "",
    val aheadBy: Int = 0,
    val behindBy: Int = 0,
    val totalCommits: Int = 0,
    val commits: List<CommitSummary> = emptyList(),
    val files: List<DiffFile> = emptyList(),
) {
    val totalAdditions: Int
        get() = files.sumOf { it.additions }

    val totalDeletions: Int
        get() = files.sumOf { it.deletions }
}

@Serializable
data class ReleaseAsset(
    val name: String,
    val sizeBytes: Long = 0L,
    val downloadCount: Int = 0,
    val downloadUrl: String = "",
    val sha256Digest: String? = null,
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
data class WorkflowSummary(
    val id: Long,
    val name: String,
    val path: String,
    val state: String = "active",
)

@Serializable
data class IssueSummary(
    val id: String,
    val owner: String,
    val repo: String,
    val number: Int,
    val title: String,
    val state: String, // "OPEN" / "CLOSED"
    val stateReason: String? = null,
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
    val stateReason: String? = null,
    val author: String,
    val authorAvatarUrl: String = "",
    val authorRole: String = "",
    val issueType: String? = null,
    val issueTypeColor: String? = null,
    val labels: List<String> = emptyList(),
    val labelColors: Map<String, String> = emptyMap(),
    val assignees: List<String> = emptyList(),
    val milestone: String? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
    val closedAt: String? = null,
    val closedBy: String? = null,
    val comments: List<TimelineComment> = emptyList(),
    val reactions: Map<String, Int> = emptyMap(),
    val viewerCanEdit: Boolean = false,
    val nodeId: String = "",
    val milestoneNumber: Int? = null,
    val locked: Boolean = false,
    val activeLockReason: String? = null,
    val isPullRequest: Boolean = false,
    val isPinned: Boolean = false,
)

@Serializable
data class TransferableRepo(
    val id: String,
    val owner: String,
    val name: String,
    val description: String = "",
    val isPrivate: Boolean = false,
) {
    val fullName: String get() = "$owner/$name"
}

@Serializable
data class TransferredIssue(
    val owner: String,
    val repo: String,
    val number: Int,
)

@Serializable
data class LinkedIssueSummary(
    val repoFullName: String,
    val number: Int,
    val title: String,
    val state: String, // "OPEN" / "CLOSED"
    val stateReason: String? = null,
) {
    val owner: String
        get() = repoFullName.substringBefore('/', "")

    val repo: String
        get() = repoFullName.substringAfter('/', "")

    val isClosed: Boolean
        get() = state.equals("CLOSED", ignoreCase = true)
}

@Serializable
data class LinkedPullRequestSummary(
    val repoFullName: String,
    val number: Int,
    val title: String,
    val state: PrState,
    val isDraft: Boolean = false,
)

@Serializable
data class SubIssuesSummary(
    val total: Int = 0,
    val completed: Int = 0,
    val percentCompleted: Int = 0,
)

@Serializable
data class IssueRelationships(
    val parent: LinkedIssueSummary? = null,
    val subIssuesSummary: SubIssuesSummary = SubIssuesSummary(),
    val subIssues: List<LinkedIssueSummary> = emptyList(),
    val subIssuesHasNextPage: Boolean = false,
    val subIssuesEndCursor: String? = null,
    val linkedPullRequests: List<LinkedPullRequestSummary> = emptyList(),
) {
    val hasSubIssues: Boolean
        get() = subIssuesSummary.total > 0 || subIssues.isNotEmpty()

    val isEmpty: Boolean
        get() = parent == null && !hasSubIssues && linkedPullRequests.isEmpty()
}

@Serializable
data class PullRequestRelationships(
    val closingIssues: List<LinkedIssueSummary> = emptyList(),
) {
    val isEmpty: Boolean
        get() = closingIssues.isEmpty()
}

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

data class UserStarList(
    val id: String,
    val name: String,
    val description: String = "",
    val isPrivate: Boolean = false,
    val itemsCount: Int = 0,
    val containsRepo: Boolean = false,
)

data class RepoStarListsState(
    val repoNodeId: String,
    val viewerHasStarred: Boolean,
    val lists: List<UserStarList> = emptyList(),
)

@Serializable
data class PagedResult<T>(
    val items: List<T>,
    val page: Int,
    val hasNextPage: Boolean,
    val lastPage: Int? = null,
)

@Serializable
data class CursorPagedResult<T>(
    val items: List<T>,
    val hasNextPage: Boolean,
    val endCursor: String? = null,
)

@Serializable
data class CommitSearchResult(
    val sha: String,
    val message: String,
    val repoFullName: String,
    val authorName: String,
    val authorLogin: String = "",
    val authorAvatarUrl: String = "",
    val committedAt: String = "",
    val htmlUrl: String = "",
) {
    val shortSha: String get() = sha.take(7)
    val messageHeadline: String get() =
        message
            .lineSequence()
            .firstOrNull()
            .orEmpty()
            .trim()
}

@Serializable
data class SearchHistoryEntry(
    val id: Long = 0L,
    val query: String,
    val scope: String,
    val updatedAtMs: Long,
)

@Serializable
data class TopicSearchItem(
    val name: String,
    val displayName: String = "",
    val shortDescription: String = "",
    val description: String = "",
    val createdBy: String = "",
    val featured: Boolean = false,
    val curated: Boolean = false,
) {
    val effectiveTitle: String get() = displayName.ifBlank { name }
}

// --- Phase 3: Discussions, Commit/Gist Comments, User Status, Org Teams, Repo Governance, Artifacts & Security ---

@Serializable
data class DiscussionCategory(
    val id: String,
    val name: String,
    val slug: String = "",
    val emoji: String = "",
    val description: String = "",
    val isAnswerable: Boolean = false,
)

@Serializable
data class DiscussionSummary(
    val id: String,
    val number: Int,
    val title: String,
    val authorLogin: String = "",
    val authorAvatarUrl: String = "",
    val categoryName: String = "",
    val categoryEmoji: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
    val commentsCount: Int = 0,
    val upvoteCount: Int = 0,
    val isAnswered: Boolean = false,
)

@Serializable
data class DiscussionComment(
    val id: String,
    val databaseId: Long? = null,
    val authorLogin: String = "",
    val authorAvatarUrl: String = "",
    val body: String = "",
    val createdAt: String = "",
    val isAnswer: Boolean = false,
    val upvoteCount: Int = 0,
    val replies: List<DiscussionComment> = emptyList(),
)

@Serializable
data class DiscussionDetail(
    val summary: DiscussionSummary,
    val body: String = "",
    val comments: List<DiscussionComment> = emptyList(),
    val htmlUrl: String = "",
)

@Serializable
data class CommitCommentItem(
    val id: Long,
    val authorLogin: String = "",
    val authorAvatarUrl: String = "",
    val body: String = "",
    val path: String? = null,
    val line: Int? = null,
    val createdAt: String = "",
)

@Serializable
data class GistCommentItem(
    val id: Long,
    val authorLogin: String = "",
    val authorAvatarUrl: String = "",
    val body: String = "",
    val createdAt: String = "",
)

@Serializable
data class OrgTeamSummary(
    val id: Long,
    val name: String,
    val slug: String,
    val description: String? = null,
    val membersCount: Int = 0,
    val reposCount: Int = 0,
    val privacy: String? = null,
)

@Serializable
data class RepoContributor(
    val login: String,
    val avatarUrl: String = "",
    val contributions: Int = 0,
    val htmlUrl: String = "",
)

@Serializable
data class WorkflowArtifact(
    val id: Long,
    val name: String,
    val sizeInBytes: Long = 0L,
    val expired: Boolean = false,
    val createdAt: String = "",
    val archiveDownloadUrl: String = "",
)

@Serializable
data class SecurityAlertItem(
    val number: Int,
    val severity: String,
    val packageName: String,
    val summary: String,
    val vulnerableRange: String? = null,
    val patchedVersion: String? = null,
    val htmlUrl: String = "",
    val state: String = "open",
)

@Serializable
data class SavedReply(
    val id: Long = 0L,
    val title: String,
    val body: String,
    val updatedAtMs: Long = 0L,
)

@Serializable
enum class ComposerTriggerKind {
    MENTION,
    REFERENCE,
}

@Serializable
enum class ComposerSuggestionKind {
    USER,
    ISSUE,
    PULL_REQUEST,
}

@Serializable
data class ComposerSuggestion(
    val kind: ComposerSuggestionKind,
    val insertToken: String,
    val primaryText: String,
    val secondaryText: String = "",
    val avatarUrl: String? = null,
    val badgeText: String? = null,
)

@Serializable
data class OfflinePendingAction(
    val id: Long = 0L,
    val accountLogin: String,
    val actionType: String,
    val targetKey: String,
    val payloadJson: String,
    val status: String = STATUS_PENDING,
    val retryCount: Int = 0,
    val createdAtMs: Long = 0L,
) {
    companion object {
        const val ACTION_ISSUE_COMMENT = "ISSUE_COMMENT"
        const val ACTION_STAR_REPO = "STAR_REPO"
        const val ACTION_MARK_NOTIFICATION_READ = "MARK_NOTIFICATION_READ"

        const val STATUS_PENDING = "PENDING"
        const val STATUS_FAILED = "FAILED"
    }
}

@Serializable
data class RepoSettings(
    val owner: String,
    val name: String,
    val description: String = "",
    val homepage: String = "",
    val defaultBranch: String = "main",
    val isPrivate: Boolean = false,
    val isArchived: Boolean = false,
    val isTemplate: Boolean = false,
    val hasIssues: Boolean = true,
    val hasProjects: Boolean = true,
    val hasWiki: Boolean = true,
    val hasDiscussions: Boolean = false,
    val allowMergeCommit: Boolean = true,
    val allowSquashMerge: Boolean = true,
    val allowRebaseMerge: Boolean = true,
    val deleteBranchOnMerge: Boolean = false,
    val topics: List<String> = emptyList(),
    val viewerIsAdmin: Boolean = false,
)

@Serializable
data class UpdateRepoSettingsRequest(
    val description: String? = null,
    val homepage: String? = null,
    val defaultBranch: String? = null,
    val isPrivate: Boolean? = null,
    val isArchived: Boolean? = null,
    val isTemplate: Boolean? = null,
    val hasIssues: Boolean? = null,
    val hasProjects: Boolean? = null,
    val hasWiki: Boolean? = null,
    val hasDiscussions: Boolean? = null,
    val allowMergeCommit: Boolean? = null,
    val allowSquashMerge: Boolean? = null,
    val allowRebaseMerge: Boolean? = null,
    val deleteBranchOnMerge: Boolean? = null,
)

@Serializable
enum class ThreadSubscriptionState {
    SUBSCRIBED,
    UNSUBSCRIBED,
    IGNORED,
}

@Serializable
data class ThreadSubscriptionStatus(
    val state: ThreadSubscriptionState,
    val viewerCanSubscribe: Boolean = true,
)
