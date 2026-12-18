package com.lithub.android.core.data

import com.lithub.android.core.database.NotificationEntity
import com.lithub.android.core.database.RepoEntity
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.DiffHunk
import com.lithub.android.core.model.DiffLine
import com.lithub.android.core.model.DiffLineType
import com.lithub.android.core.model.GistFileItem
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.PrCheckRun
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.ReleaseAsset
import com.lithub.android.core.model.ReleaseItem
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoContentItem
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.TimelineComment
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.core.model.UserSummary
import com.lithub.android.core.model.WorkflowJobItem
import com.lithub.android.core.model.WorkflowRunItem
import com.lithub.android.core.model.WorkflowStepItem
import com.lithub.android.core.network.GitHubBranchDto
import com.lithub.android.core.network.GitHubCheckRunDto
import com.lithub.android.core.network.GitHubCommitDto
import com.lithub.android.core.network.GitHubContentItemDto
import com.lithub.android.core.network.GitHubEventDto
import com.lithub.android.core.network.GitHubGistDto
import com.lithub.android.core.network.GitHubIssueCommentDto
import com.lithub.android.core.network.GitHubIssueDto
import com.lithub.android.core.network.GitHubPullRequestDto
import com.lithub.android.core.network.GitHubPullRequestFileDto
import com.lithub.android.core.network.GitHubReactionsDto
import com.lithub.android.core.network.GitHubReleaseDto
import com.lithub.android.core.network.GitHubWorkflowJobDto
import com.lithub.android.core.network.GitHubWorkflowRunDto
import com.lithub.android.core.network.GitHubWorkflowStepDto
import com.lithub.android.core.network.GitHubRepoDto
import com.lithub.android.core.network.GitHubSearchIssueItemDto
import com.lithub.android.core.network.GitHubTagDto
import com.lithub.android.core.network.GitHubUserDto
import com.lithub.android.core.network.RepoPermissionsDto
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.map
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.time.Instant

private val HunkHeaderRegex = Regex("""^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@(.*)$""")

internal fun parseUnifiedDiffPatch(patch: String?): List<DiffHunk> {
    if (patch.isNullOrBlank()) return emptyList()
    val hunks = mutableListOf<DiffHunk>()
    var currentHeader: String? = null
    var currentLines = mutableListOf<DiffLine>()
    var oldLine = 0
    var newLine = 0

    for (rawLine in patch.lines()) {
        val headerMatch = HunkHeaderRegex.matchEntire(rawLine)
        if (headerMatch != null) {
            if (currentHeader != null) {
                hunks.add(DiffHunk(header = currentHeader, lines = currentLines.toList()))
            }
            currentHeader = rawLine
            currentLines = mutableListOf()
            oldLine = headerMatch.groupValues[1].toIntOrNull() ?: 1
            newLine = headerMatch.groupValues[3].toIntOrNull() ?: 1
            continue
        }
        if (currentHeader == null) continue
        if (rawLine.startsWith("\\ No newline at end of file")) continue

        when {
            rawLine.startsWith("+") -> {
                currentLines.add(
                    DiffLine(
                        oldLineNumber = null,
                        newLineNumber = newLine++,
                        content = rawLine.drop(1),
                        type = DiffLineType.ADD,
                    ),
                )
            }
            rawLine.startsWith("-") -> {
                currentLines.add(
                    DiffLine(
                        oldLineNumber = oldLine++,
                        newLineNumber = null,
                        content = rawLine.drop(1),
                        type = DiffLineType.DELETE,
                    ),
                )
            }
            rawLine.startsWith(" ") -> {
                currentLines.add(
                    DiffLine(
                        oldLineNumber = oldLine++,
                        newLineNumber = newLine++,
                        content = rawLine.drop(1),
                        type = DiffLineType.CONTEXT,
                    ),
                )
            }
            else -> {
                currentLines.add(
                    DiffLine(
                        oldLineNumber = oldLine++,
                        newLineNumber = newLine++,
                        content = rawLine,
                        type = DiffLineType.CONTEXT,
                    ),
                )
            }
        }
    }

    if (currentHeader != null) {
        hunks.add(DiffHunk(header = currentHeader, lines = currentLines.toList()))
    }
    return hunks
}

internal fun GitHubContentItemDto.toRepoContentItem(): RepoContentItem = RepoContentItem(
    name = name,
    path = path,
    type = type,
    size = size,
    sha = sha,
)

internal fun GitHubPullRequestFileDto.toDiffFile(isViewed: Boolean): DiffFile = DiffFile(
    path = filename,
    fileName = filename.substringAfterLast('/'),
    status = status,
    additions = additions,
    deletions = deletions,
    isViewed = isViewed,
    hunks = parseUnifiedDiffPatch(patch),
)

internal fun GitHubRepoDto.toSummary(
    isPinned: Boolean,
    isStarred: Boolean = false,
    readmePreview: String = "",
    isWatching: Boolean = false,
    readmeError: String? = null,
): RepoSummary {
    val lang = language ?: "Unknown"
    return RepoSummary(
        id = id.toString(),
        owner = owner.login,
        name = name,
        description = description.orEmpty(),
        primaryLanguage = lang,
        languageColorHex = languageColorHex(lang),
        starsCount = stargazersCount,
        forksCount = forksCount,
        openIssuesCount = openIssuesCount,
        openPrsCount = 0,
        defaultBranch = defaultBranch,
        isStarred = isStarred,
        isPinned = isPinned,
        isPrivate = private,
        updatedAtRelative = formatRelativeIsoTime(updatedAt),
        readmePreview = readmePreview,
        isWatching = isWatching,
        ownerAvatarUrl = owner.avatarUrl,
        licenseName = license?.spdxId?.takeIf { it.isNotBlank() && it != "NOASSERTION" }
            ?: license?.name?.takeIf { it.isNotBlank() },
        homepage = homepage?.takeIf { it.isNotBlank() },
        readmeError = readmeError,
    )
}

internal fun GitHubSearchIssueItemDto.toPullRequestSummary(): PullRequestDetail {
    val repoFullName = repositoryUrl.substringAfter("/repos/", missingDelimiterValue = "")
    val prState = when {
        draft -> PrState.DRAFT
        state.equals("closed", ignoreCase = true) -> PrState.CLOSED
        else -> PrState.OPEN
    }
    return PullRequestDetail(
        id = id.toString(),
        repoFullName = repoFullName,
        number = number,
        title = title,
        body = body.orEmpty(),
        authorLogin = user.login,
        state = prState,
        sourceBranch = "",
        targetBranch = "",
        createdAtRelative = formatRelativeIsoTime(createdAt.ifBlank { updatedAt }),
        additions = 0,
        deletions = 0,
        changedFilesCount = 0,
        checks = PrCheckSummary(passed = 0, total = 0, status = CheckStatus.PENDING),
        labels = labels.map { it.name },
        comments = emptyList(),
        isReviewRequested = false,
        authorAvatarUrl = user.avatarUrl,
    )
}

internal fun GitHubPullRequestDto.toPullRequestDetail(
    repoFullName: String,
    comments: List<TimelineComment>,
    checks: PrCheckSummary,
    repoPermissions: RepoPermissionsDto? = null,
    viewerLogin: String? = null,
): PullRequestDetail {
    val prState = when {
        merged -> PrState.MERGED
        draft -> PrState.DRAFT
        state.equals("closed", ignoreCase = true) -> PrState.CLOSED
        else -> PrState.OPEN
    }
    val hasWriteAccess = repoPermissions != null && (
        repoPermissions.admin || repoPermissions.maintain || repoPermissions.push
    )
    val hasReviewAccess = repoPermissions != null && (
        repoPermissions.admin || repoPermissions.maintain || repoPermissions.push || repoPermissions.triage
    )
    val isSignedIn = !viewerLogin.isNullOrBlank()
    val isAuthor = isSignedIn && user.login.equals(viewerLogin, ignoreCase = true)
    val isRequestedReviewer = isSignedIn && requestedReviewers.any {
        it.login.equals(viewerLogin, ignoreCase = true)
    }
    val isOpen = prState == PrState.OPEN
    return PullRequestDetail(
        id = id.toString(),
        repoFullName = repoFullName,
        number = number,
        title = title,
        body = body.orEmpty(),
        authorLogin = user.login,
        state = prState,
        sourceBranch = head.ref,
        targetBranch = base.ref,
        createdAtRelative = formatRelativeIsoTime(createdAt.ifBlank { updatedAt }),
        additions = additions,
        deletions = deletions,
        changedFilesCount = changedFiles,
        checks = checks,
        labels = labels.map { it.name },
        comments = comments,
        isReviewRequested = isRequestedReviewer,
        authorAvatarUrl = user.avatarUrl,
        viewerCanMerge = hasWriteAccess && isOpen,
        viewerCanClose = hasWriteAccess || isAuthor,
        viewerCanReview = !isAuthor && isOpen && (hasReviewAccess || isRequestedReviewer),
        isViewerAuthor = isAuthor,
    )
}

internal fun GitHubIssueCommentDto.toTimelineComment(): TimelineComment = TimelineComment(
    id = id.toString(),
    authorLogin = user.login,
    authorRole = authorAssociation
        .takeIf { it.isNotBlank() && !it.equals("NONE", ignoreCase = true) }
        ?.lowercase()
        ?.replaceFirstChar { it.uppercase() }
        .orEmpty(),
    body = body.orEmpty(),
    createdAtRelative = formatRelativeIsoTime(createdAt),
    authorAvatarUrl = user.avatarUrl,
)

internal fun List<GitHubCheckRunDto>.toCheckSummary(): PrCheckSummary {
    if (isEmpty()) {
        return PrCheckSummary(passed = 0, total = 0, status = CheckStatus.PENDING)
    }
    val runs = map { dto ->
        val runStatus = when {
            dto.status != "completed" -> if (dto.status == "in_progress") CheckStatus.RUNNING else CheckStatus.PENDING
            dto.conclusion in setOf("success", "neutral", "skipped") -> CheckStatus.PASSING
            else -> CheckStatus.FAILING
        }
        PrCheckRun(
            id = dto.id.toString(),
            name = dto.name,
            status = runStatus,
            duration = formatCheckDuration(dto.startedAt, dto.completedAt, runStatus),
        )
    }
    val passedCount = runs.count { it.status == CheckStatus.PASSING }
    val overallStatus = when {
        runs.any { it.status == CheckStatus.FAILING } -> CheckStatus.FAILING
        runs.any { it.status == CheckStatus.RUNNING } -> CheckStatus.RUNNING
        runs.any { it.status == CheckStatus.PENDING } -> CheckStatus.PENDING
        else -> CheckStatus.PASSING
    }
    val activeWorkflow = runs.firstOrNull { it.status == CheckStatus.RUNNING }?.name
        ?: runs.firstOrNull { it.status == CheckStatus.FAILING }?.name
        ?: runs.firstOrNull()?.name.orEmpty()

    return PrCheckSummary(
        passed = passedCount,
        total = runs.size,
        status = overallStatus,
        activeWorkflowName = activeWorkflow,
        runs = runs,
    )
}

private fun formatCheckDuration(startedAt: String?, completedAt: String?, status: CheckStatus): String {
    if (status == CheckStatus.RUNNING) return "running"
    if (status == CheckStatus.PENDING) return "queued"
    if (startedAt.isNullOrBlank() || completedAt.isNullOrBlank()) return ""
    return runCatching {
        val seconds = Duration.between(Instant.parse(startedAt), Instant.parse(completedAt)).seconds.coerceAtLeast(0)
        when {
            seconds < 60 -> "${seconds}s"
            else -> "${seconds / 60}m ${seconds % 60}s"
        }
    }.getOrDefault("")
}

internal fun GitHubEventDto.toActivityEvent(): ActivityEvent {
    val action = payload?.action
    val prNumber = payload?.pullRequest?.number
    val issueNumber = payload?.issue?.number
    val ref = payload?.ref?.removePrefix("refs/heads/")

    val (summary, targetRef) = when (type) {
        "PushEvent" -> "pushed to" to (ref ?: "main")
        "PullRequestEvent" -> "${action ?: "updated"} pull request" to (prNumber?.let { "#$it" } ?: "")
        "IssuesEvent" -> "${action ?: "updated"} issue" to (issueNumber?.let { "#$it" } ?: "")
        "IssueCommentEvent" -> "commented on" to (issueNumber?.let { "#$it" } ?: "")
        "PullRequestReviewEvent" -> "reviewed pull request" to (prNumber?.let { "#$it" } ?: "")
        "PullRequestReviewCommentEvent" -> "commented on PR" to (prNumber?.let { "#$it" } ?: "")
        "WatchEvent" -> "starred" to repo.name
        "ForkEvent" -> "forked" to repo.name
        "CreateEvent" -> "created ${payload?.refType ?: "branch"}" to (ref ?: repo.name)
        "ReleaseEvent" -> "published release in" to repo.name
        else -> type.removeSuffix("Event").lowercase() to repo.name
    }

    return ActivityEvent(
        id = id.ifBlank { "${actor.login}-${repo.name}-$createdAt" },
        actorLogin = actor.login,
        actionSummary = summary,
        repoFullName = repo.name,
        targetRef = targetRef,
        timestampRelative = formatRelativeIsoTime(createdAt),
    )
}

internal fun notificationGroupSection(isoTimestamp: String): String {
    if (isoTimestamp.isBlank()) return "TODAY"
    return runCatching {
        val hours = Duration.between(Instant.parse(isoTimestamp), Instant.now()).toHours()
        if (hours < 24) "TODAY" else "EARLIER"
    }.getOrDefault("TODAY")
}

internal fun mapNotificationReason(rawReason: String): NotificationReason = when (rawReason.lowercase()) {
    "review_requested" -> NotificationReason.REVIEW_REQUESTED
    "mention", "team_mention", "author" -> NotificationReason.MENTION
    "assign" -> NotificationReason.ASSIGN
    "comment" -> NotificationReason.COMMENT
    "ci_activity" -> NotificationReason.CI_ACTIVITY
    "state_change" -> NotificationReason.STATE_CHANGE
    else -> NotificationReason.MENTION
}

private fun languageColorHex(language: String): Long = when (language.lowercase()) {
    "kotlin" -> 0xFF7F52FF
    "java" -> 0xFFB07219
    "typescript" -> 0xFF3178C6
    "javascript" -> 0xFFF1E05A
    "python" -> 0xFF3572A5
    "rust" -> 0xFFDEA584
    "go" -> 0xFF00ADD8
    "swift" -> 0xFFF05138
    "c++" -> 0xFFF34B7D
    "c" -> 0xFF555555
    "dart" -> 0xFF00B4AB
    "shell" -> 0xFF89E051
    else -> 0xFF6E7681
}

internal fun formatRelativeIsoTime(isoTimestamp: String): String {
    if (isoTimestamp.isBlank()) return ""
    return runCatching {
        val instant = Instant.parse(isoTimestamp)
        val duration = Duration.between(instant, Instant.now())
        val minutes = duration.toMinutes().coerceAtLeast(0)
        when {
            minutes < 1 -> "Just now"
            minutes < 60 -> "${minutes}m ago"
            minutes < 60 * 24 -> "${duration.toHours()}h ago"
            minutes < 60 * 24 * 30 -> "${duration.toDays()}d ago"
            else -> "${duration.toDays() / 30}mo ago"
        }
    }.getOrDefault("")
}

internal fun RepoSummary.toEntity() = RepoEntity(
    id = id,
    owner = owner,
    name = name,
    description = description,
    primaryLanguage = primaryLanguage,
    languageColorHex = languageColorHex,
    starsCount = starsCount,
    forksCount = forksCount,
    openIssuesCount = openIssuesCount,
    openPrsCount = openPrsCount,
    defaultBranch = defaultBranch,
    isStarred = isStarred,
    isPinned = isPinned,
    isPrivate = isPrivate,
    updatedAtRelative = updatedAtRelative,
    readmePreview = readmePreview,
)

internal fun RepoEntity.toModel() = RepoSummary(
    id = id,
    owner = owner,
    name = name,
    description = description,
    primaryLanguage = primaryLanguage,
    languageColorHex = languageColorHex,
    starsCount = starsCount,
    forksCount = forksCount,
    openIssuesCount = openIssuesCount,
    openPrsCount = openPrsCount,
    defaultBranch = defaultBranch,
    isStarred = isStarred,
    isPinned = isPinned,
    isPrivate = isPrivate,
    updatedAtRelative = updatedAtRelative,
    readmePreview = readmePreview,
)

internal fun NotificationEntity.toModel() = NotificationItem(
    id = id,
    repoFullName = repoFullName,
    title = title,
    subjectType = subjectType,
    subjectNumber = subjectNumber,
    reason = runCatching { NotificationReason.valueOf(reason) }.getOrDefault(NotificationReason.MENTION),
    authorLogin = authorLogin,
    updatedAtRelative = updatedAtRelative,
    isUnread = isUnread,
    isSaved = isSaved,
    isDone = isDone,
    groupSection = groupSection,
)

internal fun GitHubUserDto.toUserProfileDetail(
    isFollowing: Boolean = false,
    isCurrentUser: Boolean = false,
): UserProfileDetail = UserProfileDetail(
    login = login,
    name = name?.takeIf { it.isNotBlank() } ?: login,
    avatarUrl = avatarUrl,
    bio = bio.orEmpty(),
    type = type.ifBlank { "User" },
    company = company.orEmpty(),
    location = location.orEmpty(),
    blog = blog.orEmpty(),
    email = email.orEmpty(),
    twitterUsername = twitterUsername.orEmpty(),
    publicRepos = publicRepos,
    publicGists = publicGists,
    followers = followers,
    following = following,
    createdAt = createdAt,
    isFollowing = isFollowing,
    isCurrentUser = isCurrentUser,
)

internal fun GitHubUserDto.toUserSummary(): UserSummary = UserSummary(
    login = login,
    name = name?.takeIf { it.isNotBlank() } ?: login,
    avatarUrl = avatarUrl,
    type = type.ifBlank { "User" },
    bio = bio.orEmpty(),
)

internal fun GitHubEventDto.toGitHubEventItem(): GitHubEventItem {
    val action = payload?.action
    val prNumber = payload?.pullRequest?.number
    val issueNumber = payload?.issue?.number
    val ref = payload?.ref?.removePrefix("refs/heads/")?.removePrefix("refs/tags/")

    val summary = when (type) {
        "PushEvent" -> "pushed to ${ref ?: "main"} in ${repo.name}"
        "PullRequestEvent" -> "${action ?: "updated"} pull request ${prNumber?.let { "#$it " }.orEmpty()}in ${repo.name}"
        "IssuesEvent" -> "${action ?: "updated"} issue ${issueNumber?.let { "#$it " }.orEmpty()}in ${repo.name}"
        "IssueCommentEvent" -> "commented on ${issueNumber?.let { "#$it " }.orEmpty()}in ${repo.name}"
        "PullRequestReviewEvent" -> "reviewed PR ${prNumber?.let { "#$it " }.orEmpty()}in ${repo.name}"
        "PullRequestReviewCommentEvent" -> "commented on PR ${prNumber?.let { "#$it " }.orEmpty()}in ${repo.name}"
        "WatchEvent" -> "starred ${repo.name}"
        "ForkEvent" -> "forked ${repo.name}"
        "CreateEvent" -> "created ${payload?.refType ?: "branch"} ${ref.orEmpty()} in ${repo.name}".replace("  ", " ")
        "DeleteEvent" -> "deleted ${payload?.refType ?: "branch"} ${ref.orEmpty()} in ${repo.name}".replace("  ", " ")
        "ReleaseEvent" -> "published a release in ${repo.name}"
        "PublicEvent" -> "made ${repo.name} public"
        else -> "${type.removeSuffix("Event").lowercase()} on ${repo.name}"
    }.trim()

    return GitHubEventItem(
        id = id.ifBlank { "${actor.login}-${repo.name}-$createdAt" },
        type = type,
        actorLogin = actor.login,
        actorAvatarUrl = actor.avatarUrl,
        repoFullName = repo.name,
        summary = summary,
        createdAt = formatRelativeIsoTime(createdAt).ifBlank { createdAt },
    )
}

internal fun GitHubGistDto.toGistSummary(): GistSummary = GistSummary(
    id = id,
    description = description.orEmpty(),
    isPublic = public,
    updatedAt = formatRelativeIsoTime(updatedAt).ifBlank { updatedAt },
    commentsCount = comments,
    files = files.values.map { file ->
        GistFileItem(
            filename = file.filename,
            language = file.language.orEmpty(),
            size = file.size,
            rawUrl = file.rawUrl,
            content = file.content,
        )
    },
    htmlUrl = htmlUrl,
)

internal fun GitHubBranchDto.toRepoBranchItem(): RepoBranchItem = RepoBranchItem(
    name = name,
    sha = commit.sha,
    isProtected = protected,
)

internal fun GitHubTagDto.toRepoBranchItem(): RepoBranchItem = RepoBranchItem(
    name = name,
    sha = commit.sha,
    isProtected = false,
)

internal fun GitHubCommitDto.toCommitSummary(): CommitSummary {
    val lines = commit.message.trim().lines()
    val headline = lines.firstOrNull().orEmpty()
    val body = lines.drop(1).joinToString("\n").trim()
    return CommitSummary(
        sha = sha,
        shortSha = sha.take(7),
        messageHeadline = headline,
        messageBody = body,
        authorName = commit.author.name.ifBlank { author?.login.orEmpty() },
        authorLogin = author?.login.orEmpty(),
        authorAvatarUrl = author?.avatarUrl.orEmpty(),
        authoredAt = formatRelativeIsoTime(commit.author.date).ifBlank { commit.author.date },
    )
}

internal fun GitHubReleaseDto.toReleaseItem(): ReleaseItem = ReleaseItem(
    id = id.toString(),
    tagName = tagName,
    name = name?.takeIf { it.isNotBlank() } ?: tagName,
    body = body.orEmpty(),
    authorLogin = author?.login.orEmpty(),
    publishedAt = formatRelativeIsoTime(publishedAt ?: createdAt).ifBlank { publishedAt ?: createdAt },
    isPrerelease = prerelease,
    isDraft = draft,
    htmlUrl = htmlUrl,
    assets = assets.map { asset ->
        ReleaseAsset(
            name = asset.name,
            sizeBytes = asset.size,
            downloadCount = asset.downloadCount,
            downloadUrl = asset.browserDownloadUrl,
        )
    },
)

internal fun GitHubWorkflowRunDto.toWorkflowRunItem(): WorkflowRunItem {
    val normalizedStatus = status?.lowercase().orEmpty()
    val normalizedConclusion = conclusion?.lowercase()
    val checkStatus = when (normalizedStatus) {
        "in_progress" -> CheckStatus.RUNNING
        "queued", "waiting", "requested", "pending" -> CheckStatus.PENDING
        "completed" -> when (normalizedConclusion) {
            "success", "neutral", "skipped" -> CheckStatus.PASSING
            "failure", "timed_out", "startup_failure", "action_required" -> CheckStatus.FAILING
            else -> CheckStatus.PENDING
        }
        else -> CheckStatus.PENDING
    }
    val resolvedName = name?.takeIf { it.isNotBlank() } ?: "Workflow"
    val resolvedTitle = displayTitle?.takeIf { it.isNotBlank() } ?: resolvedName
    val rawTimestamp = updatedAt?.takeIf { it.isNotBlank() } ?: createdAt.orEmpty()
    return WorkflowRunItem(
        id = id.toString(),
        name = resolvedName,
        displayTitle = resolvedTitle,
        runNumber = runNumber,
        branch = headBranch.orEmpty(),
        event = event.orEmpty(),
        status = checkStatus,
        conclusion = normalizedConclusion,
        actorLogin = actor?.login.orEmpty(),
        updatedAt = formatRelativeIsoTime(rawTimestamp).ifBlank { rawTimestamp },
        htmlUrl = htmlUrl.orEmpty(),
    )
}

internal fun computeIsoDurationSeconds(startedAt: String?, completedAt: String?): Long? {
    val startStr = startedAt?.takeIf { it.isNotBlank() } ?: return null
    val endStr = completedAt?.takeIf { it.isNotBlank() } ?: return null
    return runCatching {
        val start = Instant.parse(startStr)
        val end = Instant.parse(endStr)
        Duration.between(start, end).seconds.coerceAtLeast(0L)
    }.getOrNull()
}

internal fun GitHubWorkflowStepDto.toWorkflowStepItem(): WorkflowStepItem = WorkflowStepItem(
    number = number,
    name = name?.takeIf { it.isNotBlank() } ?: "Step $number",
    status = status?.lowercase().orEmpty().ifBlank { "queued" },
    conclusion = conclusion?.lowercase(),
    durationSeconds = computeIsoDurationSeconds(startedAt, completedAt),
)

internal fun GitHubWorkflowJobDto.toWorkflowJobItem(): WorkflowJobItem = WorkflowJobItem(
    id = id,
    name = name?.takeIf { it.isNotBlank() } ?: "Job #$id",
    status = status?.lowercase().orEmpty().ifBlank { "queued" },
    conclusion = conclusion?.lowercase(),
    runnerName = runnerName?.takeIf { it.isNotBlank() },
    durationSeconds = computeIsoDurationSeconds(startedAt, completedAt),
    htmlUrl = htmlUrl.orEmpty(),
    steps = steps.orEmpty()
        .sortedBy { it.number }
        .map { it.toWorkflowStepItem() }
        .toImmutableList(),
)

private const val MAX_WORKFLOW_LOG_BYTES = 512 * 1024
private const val WORKFLOW_LOG_TRUNCATED_PREFIX = "... (showing last 512 KB of logs) ...\n"
private val ANSI_ESCAPE_REGEX = Regex("\u001B\\[[0-9;]*[A-Za-z]")

internal fun stripAnsiEscapeSequences(raw: String): String =
    ANSI_ESCAPE_REGEX.replace(raw, "")

internal fun readWorkflowJobLogs(
    input: InputStream,
    maxBytes: Int = MAX_WORKFLOW_LOG_BYTES,
): String {
    require(maxBytes > 0) { "maxBytes must be positive" }
    val ring = ByteArray(maxBytes)
    var writePos = 0
    var totalRead = 0L
    val chunk = ByteArray(minOf(8192, maxBytes))
    while (true) {
        val count = input.read(chunk)
        if (count <= 0) break
        totalRead += count
        if (count >= maxBytes) {
            System.arraycopy(chunk, count - maxBytes, ring, 0, maxBytes)
            writePos = 0
        } else {
            val firstPart = minOf(count, maxBytes - writePos)
            System.arraycopy(chunk, 0, ring, writePos, firstPart)
            val remaining = count - firstPart
            if (remaining > 0) {
                System.arraycopy(chunk, firstPart, ring, 0, remaining)
            }
            writePos = (writePos + count) % maxBytes
        }
    }
    val truncated = totalRead > maxBytes
    val tailBytes = if (!truncated) {
        ring.copyOf(totalRead.toInt())
    } else {
        ByteArray(maxBytes).also { out ->
            val tailLen = maxBytes - writePos
            System.arraycopy(ring, writePos, out, 0, tailLen)
            if (writePos > 0) {
                System.arraycopy(ring, 0, out, tailLen, writePos)
            }
        }
    }
    val decoded = stripAnsiEscapeSequences(String(tailBytes, StandardCharsets.UTF_8))
    return if (truncated) WORKFLOW_LOG_TRUNCATED_PREFIX + decoded else decoded
}

internal fun GitHubReactionsDto?.toReactionMap(): Map<String, Int> {
    if (this == null) return emptyMap()
    return buildMap {
        if (plusOne > 0) put("+1", plusOne)
        if (minusOne > 0) put("-1", minusOne)
        if (laugh > 0) put("laugh", laugh)
        if (hooray > 0) put("hooray", hooray)
        if (confused > 0) put("confused", confused)
        if (heart > 0) put("heart", heart)
        if (rocket > 0) put("rocket", rocket)
        if (eyes > 0) put("eyes", eyes)
    }
}

internal fun GitHubIssueDto.toIssueSummary(owner: String, repo: String): IssueSummary = IssueSummary(
    id = id.toString(),
    owner = owner,
    repo = repo,
    number = number,
    title = title,
    state = if (state.equals("closed", ignoreCase = true)) "CLOSED" else "OPEN",
    author = user.login,
    authorAvatarUrl = user.avatarUrl,
    labels = labels.map { it.name },
    commentsCount = comments,
    updatedAt = formatRelativeIsoTime(updatedAt).ifBlank { updatedAt },
    isPullRequest = pullRequest != null,
)

internal fun GitHubIssueDto.toIssueDetail(
    owner: String,
    repo: String,
    comments: List<TimelineComment> = emptyList(),
    repoPermissions: RepoPermissionsDto? = null,
    viewerLogin: String? = null,
    viewerCanEditOverride: Boolean? = null,
): IssueDetail {
    val isAuthor = !viewerLogin.isNullOrBlank() && user.login.equals(viewerLogin, ignoreCase = true)
    val canTriageOrWrite = repoPermissions != null && (
        repoPermissions.admin || repoPermissions.maintain || repoPermissions.push || repoPermissions.triage
    )
    val viewerCanEdit = viewerCanEditOverride ?: (isAuthor || canTriageOrWrite)
    return IssueDetail(
        owner = owner,
        repo = repo,
        number = number,
        title = title,
        body = body.orEmpty(),
        state = if (state.equals("closed", ignoreCase = true)) "CLOSED" else "OPEN",
        author = user.login,
        authorAvatarUrl = user.avatarUrl,
        labels = labels.map { it.name },
        assignees = assignees.map { it.login },
        milestone = milestone?.title?.takeIf { it.isNotBlank() },
        createdAt = formatRelativeIsoTime(createdAt).ifBlank { createdAt },
        updatedAt = formatRelativeIsoTime(updatedAt).ifBlank { updatedAt },
        comments = comments,
        reactions = reactions.toReactionMap(),
        viewerCanEdit = viewerCanEdit,
    )
}
