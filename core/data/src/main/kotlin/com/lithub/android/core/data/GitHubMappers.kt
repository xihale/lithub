package com.lithub.android.core.data

import com.lithub.android.core.database.ActivePrEntity
import com.lithub.android.core.database.ActivePrSummaryProjection
import com.lithub.android.core.database.ActivityEventEntity
import com.lithub.android.core.database.FollowingEventEntity
import com.lithub.android.core.database.NotificationEntity
import com.lithub.android.core.database.RepoEntity
import com.lithub.android.core.database.RepoSummaryProjection
import com.lithub.android.core.database.SearchHistoryEntity
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.BlameRange
import com.lithub.android.core.model.CheckRunAnnotation
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.CommentModerationState
import com.lithub.android.core.model.CommentReaction
import com.lithub.android.core.model.CommitCommentItem
import com.lithub.android.core.model.CommitSearchResult
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.DiffHunk
import com.lithub.android.core.model.DiffLine
import com.lithub.android.core.model.DiffLineType
import com.lithub.android.core.model.DiscussionCategory
import com.lithub.android.core.model.DiscussionComment
import com.lithub.android.core.model.DiscussionDetail
import com.lithub.android.core.model.DiscussionSummary
import com.lithub.android.core.model.EventTarget
import com.lithub.android.core.model.GistCommentItem
import com.lithub.android.core.model.GistFileItem
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.NotificationCommentKind
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.NotificationReason
import com.lithub.android.core.model.OrgTeamSummary
import com.lithub.android.core.model.PrCheckRun
import com.lithub.android.core.model.PrCheckSummary
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrReviewThreadComment
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.PullRequestReviewThread
import com.lithub.android.core.model.ReleaseAsset
import com.lithub.android.core.model.ReleaseItem
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoContentItem
import com.lithub.android.core.model.RepoContributor
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.RepoSettings
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.RepoWatchState
import com.lithub.android.core.model.SearchHistoryEntry
import com.lithub.android.core.model.SecurityAlertItem
import com.lithub.android.core.model.SimpleUser
import com.lithub.android.core.model.TimelineComment
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.core.model.UserStatus
import com.lithub.android.core.model.UserSummary
import com.lithub.android.core.model.WorkflowArtifact
import com.lithub.android.core.model.WorkflowJobItem
import com.lithub.android.core.model.WorkflowRunItem
import com.lithub.android.core.model.WorkflowStepItem
import com.lithub.android.core.model.WorkflowSummary
import com.lithub.android.core.network.GitHubBranchDto
import com.lithub.android.core.network.GitHubCheckRunAnnotationDto
import com.lithub.android.core.network.GitHubCheckRunDto
import com.lithub.android.core.network.GitHubCodeSearchItemDto
import com.lithub.android.core.network.GitHubCommitCommentDto
import com.lithub.android.core.network.GitHubCommitDto
import com.lithub.android.core.network.GitHubCommitSearchItemDto
import com.lithub.android.core.network.GitHubContentItemDto
import com.lithub.android.core.network.GitHubContributorDto
import com.lithub.android.core.network.GitHubDependabotAlertDto
import com.lithub.android.core.network.GitHubEventDto
import com.lithub.android.core.network.GitHubEventPayloadDto
import com.lithub.android.core.network.GitHubGistCommentDto
import com.lithub.android.core.network.GitHubGistDto
import com.lithub.android.core.network.GitHubIssueCommentDto
import com.lithub.android.core.network.GitHubIssueDto
import com.lithub.android.core.network.GitHubLabelDto
import com.lithub.android.core.network.GitHubMilestoneDto
import com.lithub.android.core.network.GitHubOrgTeamDto
import com.lithub.android.core.network.GitHubOwnerDto
import com.lithub.android.core.network.GitHubPullRequestDto
import com.lithub.android.core.network.GitHubPullRequestFileDto
import com.lithub.android.core.network.GitHubPullRequestReviewDto
import com.lithub.android.core.network.GitHubReactionItemDto
import com.lithub.android.core.network.GitHubReactionsDto
import com.lithub.android.core.network.GitHubReleaseDto
import com.lithub.android.core.network.GitHubRepoDto
import com.lithub.android.core.network.GitHubRepoSubscriptionDto
import com.lithub.android.core.network.GitHubSearchIssueItemDto
import com.lithub.android.core.network.GitHubTagDto
import com.lithub.android.core.network.GitHubUserDto
import com.lithub.android.core.network.GitHubWorkflowArtifactDto
import com.lithub.android.core.network.GitHubWorkflowDto
import com.lithub.android.core.network.GitHubWorkflowJobDto
import com.lithub.android.core.network.GitHubWorkflowRunDto
import com.lithub.android.core.network.GitHubWorkflowStepDto
import com.lithub.android.core.network.RepoPermissionsDto
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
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

    for (rawLine in patch.lineSequence()) {
        if (rawLine.startsWith("@@ ")) {
            val headerMatch = HunkHeaderRegex.matchEntire(rawLine)
            if (headerMatch != null) {
                if (currentHeader != null) {
                    hunks.add(DiffHunk(header = currentHeader, lines = currentLines))
                }
                currentHeader = rawLine
                currentLines = mutableListOf()
                oldLine = headerMatch.groupValues[1].toIntOrNull() ?: 1
                newLine = headerMatch.groupValues[3].toIntOrNull() ?: 1
                continue
            }
        }
        if (currentHeader == null) continue
        if (rawLine.startsWith("\\ No newline at end of file")) continue

        if (rawLine.isNotEmpty()) {
            when (rawLine[0]) {
                '+' -> {
                    currentLines.add(
                        DiffLine(
                            oldLineNumber = null,
                            newLineNumber = newLine++,
                            content = rawLine.substring(1),
                            type = DiffLineType.ADD,
                        ),
                    )
                }
                '-' -> {
                    currentLines.add(
                        DiffLine(
                            oldLineNumber = oldLine++,
                            newLineNumber = null,
                            content = rawLine.substring(1),
                            type = DiffLineType.DELETE,
                        ),
                    )
                }
                ' ' -> {
                    currentLines.add(
                        DiffLine(
                            oldLineNumber = oldLine++,
                            newLineNumber = newLine++,
                            content = rawLine.substring(1),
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
        } else {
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

    if (currentHeader != null) {
        hunks.add(DiffHunk(header = currentHeader, lines = currentLines))
    }
    return hunks
}

internal fun GitHubContentItemDto.toRepoContentItem(): RepoContentItem =
    RepoContentItem(
        name = name,
        path = path,
        type = type,
        size = size,
        sha = sha,
    )

internal fun GitHubPullRequestFileDto.toDiffFile(isViewed: Boolean): DiffFile =
    DiffFile(
        path = filename,
        fileName = filename.substringAfterLast('/'),
        status = status,
        additions = additions,
        deletions = deletions,
        isViewed = isViewed,
        hunks = parseUnifiedDiffPatch(patch),
    )

internal fun GitHubRepoSubscriptionDto.toWatchState(): RepoWatchState =
    when {
        ignored -> RepoWatchState.IGNORING
        subscribed -> RepoWatchState.WATCHING
        else -> RepoWatchState.NOT_WATCHING
    }

internal fun GitHubRepoDto.toSummary(
    isPinned: Boolean,
    isStarred: Boolean = false,
    readmePreview: String = "",
    watchState: RepoWatchState = RepoWatchState.NOT_WATCHING,
    readmeError: GitHubError? = null,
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
        updatedAtRelative = updatedAt.trim(),
        readmePreview = readmePreview,
        watchState = watchState,
        watchersCount = subscribersCount,
        ownerAvatarUrl = owner.avatarUrl,
        licenseName =
            license?.spdxId?.takeIf { it.isNotBlank() && it != "NOASSERTION" }
                ?: license?.name?.takeIf { it.isNotBlank() },
        homepage = homepage?.takeIf { it.isNotBlank() },
        readmeError = readmeError,
        viewerCanPush = permissions?.let { it.admin || it.maintain || it.push },
        viewerIsAdmin = permissions?.admin,
        viewerCanTriage = permissions?.let { it.admin || it.maintain || it.push || it.triage },
        isArchived = archived,
    )
}

internal fun GitHubRepoDto.toRepoSettings(): RepoSettings =
    RepoSettings(
        owner = owner.login,
        name = name,
        description = description.orEmpty(),
        homepage = homepage.orEmpty(),
        defaultBranch = defaultBranch.ifBlank { "main" },
        isPrivate = private,
        isArchived = archived,
        isTemplate = isTemplate,
        hasIssues = hasIssues,
        hasProjects = hasProjects,
        hasWiki = hasWiki,
        hasDiscussions = hasDiscussions,
        allowMergeCommit = allowMergeCommit,
        allowSquashMerge = allowSquashMerge,
        allowRebaseMerge = allowRebaseMerge,
        deleteBranchOnMerge = deleteBranchOnMerge,
        topics = topics,
        viewerIsAdmin = permissions?.admin == true,
    )

internal fun GitHubSearchIssueItemDto.toPullRequestSummary(): PullRequestDetail {
    val repoFullName = repositoryUrl.substringAfter("/repos/", missingDelimiterValue = "")
    val prState =
        when {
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
        createdAtRelative = createdAt.ifBlank { updatedAt }.trim(),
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

internal fun GitHubSearchIssueItemDto.toIssueSummary(): IssueSummary {
    val repoFullName = repositoryUrl.substringAfter("/repos/", missingDelimiterValue = "")
    val owner = repoFullName.substringBefore("/", missingDelimiterValue = "")
    val repo = repoFullName.substringAfter("/", missingDelimiterValue = "")
    return IssueSummary(
        id = id.toString(),
        owner = owner,
        repo = repo,
        number = number,
        title = title,
        state = state.uppercase(),
        stateReason = stateReason?.takeIf { it.isNotBlank() },
        author = user.login,
        authorAvatarUrl = user.avatarUrl,
        labels = labels.map { it.name },
        commentsCount = 0,
        updatedAt = updatedAt.ifBlank { createdAt }.trim(),
        isPullRequest = pullRequest != null,
    )
}

internal fun GitHubCodeSearchItemDto.toCodeSearchMatch(
    index: Int,
    query: String,
): CodeSearchMatch {
    val fragment =
        textMatches
            .firstOrNull()
            ?.fragment
            ?.lineSequence()
            ?.map { it.trim() }
            ?.firstOrNull { it.isNotEmpty() }
            ?: path
    return CodeSearchMatch(
        id = "${repository.fullName}:$path:${sha.ifBlank { index.toString() }}",
        repoFullName = repository.fullName,
        filePath = path,
        lineNumber = 1,
        matchedLine = fragment,
        matchToken = query,
        language =
            path
                .substringAfterLast('.', missingDelimiterValue = "")
                .ifBlank { repository.language.orEmpty() },
    )
}

internal fun GitHubCommitSearchItemDto.toCommitSearchResult(): CommitSearchResult {
    val committedDate = commit.committer?.date?.takeIf { it.isNotBlank() } ?: commit.author.date
    val resolvedRepoFullName =
        repository.fullName.ifBlank {
            listOf(repository.owner.login, repository.name).filter { it.isNotBlank() }.joinToString("/")
        }
    return CommitSearchResult(
        sha = sha,
        message = commit.message.trim(),
        repoFullName = resolvedRepoFullName,
        authorName = commit.author.name.ifBlank { author?.login.orEmpty() },
        authorLogin = author?.login.orEmpty(),
        authorAvatarUrl = author?.avatarUrl.orEmpty(),
        committedAt = committedDate.trim(),
        htmlUrl = htmlUrl,
    )
}

internal fun SearchHistoryEntity.toModel(): SearchHistoryEntry =
    SearchHistoryEntry(
        id = id,
        query = query,
        scope = scope,
        updatedAtMs = updatedAtMs,
    )

internal fun GitHubPullRequestDto.toPullRequestDetail(
    repoFullName: String,
    comments: List<TimelineComment>,
    checks: PrCheckSummary,
    repoPermissions: RepoPermissionsDto? = null,
    viewerLogin: String? = null,
): PullRequestDetail {
    val prState =
        when {
            merged -> PrState.MERGED
            draft -> PrState.DRAFT
            state.equals("closed", ignoreCase = true) -> PrState.CLOSED
            else -> PrState.OPEN
        }
    val hasWriteAccess =
        repoPermissions != null &&
            (
                repoPermissions.admin || repoPermissions.maintain || repoPermissions.push
            )
    val hasReviewAccess =
        repoPermissions != null &&
            (
                repoPermissions.admin || repoPermissions.maintain || repoPermissions.push || repoPermissions.triage
            )
    val isSignedIn = !viewerLogin.isNullOrBlank()
    val isAuthor = isSignedIn && user.login.equals(viewerLogin, ignoreCase = true)
    val isRequestedReviewer =
        isSignedIn &&
            requestedReviewers.any {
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
        createdAtRelative = createdAt.ifBlank { updatedAt }.trim(),
        additions = additions,
        deletions = deletions,
        changedFilesCount = changedFiles,
        checks = checks,
        labels = labels.map { it.name },
        labelColors = labels.associate { it.name to it.color },
        comments = comments,
        isReviewRequested = isRequestedReviewer,
        authorAvatarUrl = user.avatarUrl,
        authorRole = formatAuthorAssociation(authorAssociation),
        viewerCanMerge = hasWriteAccess && isOpen,
        viewerCanClose = hasWriteAccess || isAuthor,
        viewerCanReview = !isAuthor && isOpen && (hasReviewAccess || isRequestedReviewer),
        isViewerAuthor = isAuthor,
        nodeId = nodeId,
        assignees = assignees.map { it.login },
        milestone = milestone?.title?.takeIf { it.isNotBlank() },
        milestoneNumber = milestone?.number?.takeIf { it > 0 },
        requestedReviewers = requestedReviewers.map { it.login },
        requestedTeamReviewers =
            requestedTeams
                .mapNotNull { it.slug.trim().takeIf { slug -> slug.isNotEmpty() } }
                .distinct(),
        isDraft = draft,
        locked = locked,
        activeLockReason = activeLockReason,
        mergedBy = mergedBy?.login?.takeIf { it.isNotBlank() },
        mergedAt = mergedAt?.trim()?.takeIf { it.isNotBlank() },
        closedAt = closedAt?.trim()?.takeIf { it.isNotBlank() },
        autoMergeEnabled = autoMerge != null,
        headRepoFullName =
            head.repo
                ?.fullName
                ?.trim()
                ?.takeIf { it.isNotBlank() },
        viewerCanWrite = hasWriteAccess,
        mergeableState = mergeableState?.trim()?.lowercase()?.takeIf { it.isNotBlank() },
        headSha = head.sha.trim().takeIf { it.isNotBlank() },
    )
}

private fun formatAuthorRole(authorAssociation: String?): String =
    authorAssociation
        ?.takeIf { it.isNotBlank() && !it.equals("NONE", ignoreCase = true) }
        ?.lowercase()
        ?.replaceFirstChar { it.uppercase() }
        .orEmpty()

internal fun GitHubIssueCommentDto.toTimelineComment(): TimelineComment =
    TimelineComment(
        id = id.toString(),
        authorLogin = user.login,
        authorRole = formatAuthorRole(authorAssociation),
        body = body.orEmpty(),
        createdAtRelative = createdAt.trim(),
        reactions = reactions.toReactionMap(),
        authorAvatarUrl = user.avatarUrl,
        databaseId = id,
        nodeId = nodeId.trim(),
    )

private val WORKFLOW_RUN_ID_REGEX = Regex("/actions/runs/(\\d+)")

internal fun extractWorkflowRunId(
    detailsUrl: String?,
    htmlUrl: String?,
): Long? {
    val match =
        detailsUrl?.let { WORKFLOW_RUN_ID_REGEX.find(it) }
            ?: htmlUrl?.let { WORKFLOW_RUN_ID_REGEX.find(it) }
    return match
        ?.groupValues
        ?.getOrNull(1)
        ?.toLongOrNull()
        ?.takeIf { it > 0L }
}

internal fun List<GitHubCheckRunDto>.toCheckSummary(): PrCheckSummary {
    if (isEmpty()) {
        return PrCheckSummary(passed = 0, total = 0, status = CheckStatus.PENDING)
    }
    var passedCount = 0
    var hasFailing = false
    var hasRunning = false
    var hasPending = false
    var firstRunningName: String? = null
    var firstFailingName: String? = null

    val runs = ArrayList<PrCheckRun>(size)
    for (dto in this) {
        val runStatus =
            when {
                dto.status != "completed" ->
                    if (dto.status ==
                        "in_progress"
                    ) {
                        CheckStatus.RUNNING
                    } else {
                        CheckStatus.PENDING
                    }
                dto.conclusion == "success" || dto.conclusion == "neutral" || dto.conclusion == "skipped" ->
                    CheckStatus.PASSING
                else -> CheckStatus.FAILING
            }
        when (runStatus) {
            CheckStatus.PASSING -> passedCount++
            CheckStatus.FAILING -> {
                hasFailing = true
                if (firstFailingName == null) firstFailingName = dto.name
            }
            CheckStatus.RUNNING -> {
                hasRunning = true
                if (firstRunningName == null) firstRunningName = dto.name
            }
            CheckStatus.PENDING -> hasPending = true
        }
        runs.add(
            PrCheckRun(
                id = dto.id.toString(),
                name = dto.name,
                status = runStatus,
                duration = formatCheckDuration(dto.startedAt, dto.completedAt, runStatus),
                checkRunId = dto.id,
                appSlug = dto.app?.slug,
                outputTitle = dto.output?.title,
                outputSummary = dto.output?.summary,
                workflowRunId = extractWorkflowRunId(dto.detailsUrl, dto.htmlUrl),
            ),
        )
    }
    val overallStatus =
        when {
            hasFailing -> CheckStatus.FAILING
            hasRunning -> CheckStatus.RUNNING
            hasPending -> CheckStatus.PENDING
            else -> CheckStatus.PASSING
        }
    val activeWorkflow =
        firstRunningName
            ?: firstFailingName
            ?: runs.firstOrNull()?.name.orEmpty()

    return PrCheckSummary(
        passed = passedCount,
        total = runs.size,
        status = overallStatus,
        activeWorkflowName = activeWorkflow,
        runs = runs,
    )
}

private fun formatCheckDuration(
    startedAt: String?,
    completedAt: String?,
    status: CheckStatus,
): String {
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

    val (summary, targetRef) =
        when (type) {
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
        timestampRelative = createdAt.trim(),
        target = resolveEventTarget(),
    )
}

internal fun notificationGroupSection(isoTimestamp: String): String {
    if (isoTimestamp.isBlank()) return "TODAY"
    return runCatching {
        val elapsedSeconds = (System.currentTimeMillis() / 1000L) - Instant.parse(isoTimestamp).epochSecond
        if (elapsedSeconds < 24L * 3600L) "TODAY" else "EARLIER"
    }.getOrDefault("TODAY")
}

internal fun mapNotificationReason(rawReason: String): NotificationReason =
    when (rawReason.trim().lowercase()) {
        "review_requested" -> NotificationReason.REVIEW_REQUESTED
        "mention" -> NotificationReason.MENTION
        "team_mention" -> NotificationReason.TEAM_MENTION
        "assign" -> NotificationReason.ASSIGN
        "comment" -> NotificationReason.COMMENT
        "ci_activity" -> NotificationReason.CI_ACTIVITY
        "state_change" -> NotificationReason.STATE_CHANGE
        "subscribed" -> NotificationReason.SUBSCRIBED
        "author" -> NotificationReason.AUTHOR
        "security_alert" -> NotificationReason.SECURITY_ALERT
        "manual" -> NotificationReason.MANUAL
        "invitation" -> NotificationReason.INVITATION
        "approval_requested" -> NotificationReason.APPROVAL_REQUESTED
        else -> NotificationReason.OTHER
    }

internal fun languageColorHex(language: String): Long =
    when (language.lowercase()) {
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

internal fun parseIsoToEpochMs(isoTimestamp: String): Long? {
    if (isoTimestamp.isBlank()) return null
    return runCatching { Instant.parse(isoTimestamp.trim()).toEpochMilli() }.getOrNull()
}

internal fun RepoSummary.toEntity() =
    RepoEntity(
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

internal fun RepoEntity.toModel() =
    RepoSummary(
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

internal fun RepoSummaryProjection.toModel() =
    RepoSummary(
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
        readmePreview = "",
    )

internal fun NotificationEntity.toModel(updatedAtEpochMs: Long? = null) =
    NotificationItem(
        id = id,
        repoFullName = repoFullName,
        title = title,
        subjectType = subjectType,
        subjectNumber = subjectNumber,
        reason = runCatching { NotificationReason.valueOf(reason) }.getOrDefault(NotificationReason.OTHER),
        authorLogin = authorLogin,
        updatedAtRelative = updatedAtRelative,
        isUnread = isUnread,
        isSaved = isSaved,
        isDone = isDone,
        groupSection = groupSection,
        updatedAtEpochMs = updatedAtEpochMs,
        subjectUrl = subjectUrl,
        latestCommentUrl = latestCommentUrl,
    )

internal fun PullRequestDetail.toActivePrEntity(orderIndex: Int) =
    ActivePrEntity(
        id = id,
        repoFullName = repoFullName,
        number = number,
        title = title,
        body = body,
        authorLogin = authorLogin,
        authorAvatarUrl = authorAvatarUrl,
        state = state.name,
        sourceBranch = sourceBranch,
        targetBranch = targetBranch,
        createdAtRelative = createdAtRelative,
        additions = additions,
        deletions = deletions,
        changedFilesCount = changedFilesCount,
        checksPassed = checks.passed,
        checksTotal = checks.total,
        checksStatus = checks.status.name,
        labelsJoined = labels.joinToString(separator = "\u001F"),
        isDraft = isDraft,
        orderIndex = orderIndex,
    )

internal fun ActivePrEntity.toModel() =
    PullRequestDetail(
        id = id,
        repoFullName = repoFullName,
        number = number,
        title = title,
        body = body,
        authorLogin = authorLogin,
        state = runCatching { PrState.valueOf(state) }.getOrDefault(PrState.OPEN),
        sourceBranch = sourceBranch,
        targetBranch = targetBranch,
        createdAtRelative = createdAtRelative,
        additions = additions,
        deletions = deletions,
        changedFilesCount = changedFilesCount,
        checks =
            PrCheckSummary(
                passed = checksPassed,
                total = checksTotal,
                status = runCatching { CheckStatus.valueOf(checksStatus) }.getOrDefault(CheckStatus.PENDING),
            ),
        labels = if (labelsJoined.isEmpty()) emptyList() else labelsJoined.split("\u001F"),
        comments = emptyList(),
        authorAvatarUrl = authorAvatarUrl,
        isDraft = isDraft,
    )

internal fun ActivePrSummaryProjection.toModel() =
    PullRequestDetail(
        id = id,
        repoFullName = repoFullName,
        number = number,
        title = title,
        body = "",
        authorLogin = authorLogin,
        state = runCatching { PrState.valueOf(state) }.getOrDefault(PrState.OPEN),
        sourceBranch = sourceBranch,
        targetBranch = targetBranch,
        createdAtRelative = createdAtRelative,
        additions = additions,
        deletions = deletions,
        changedFilesCount = changedFilesCount,
        checks =
            PrCheckSummary(
                passed = checksPassed,
                total = checksTotal,
                status = runCatching { CheckStatus.valueOf(checksStatus) }.getOrDefault(CheckStatus.PENDING),
            ),
        labels = if (labelsJoined.isEmpty()) emptyList() else labelsJoined.split("\u001F"),
        comments = emptyList(),
        authorAvatarUrl = authorAvatarUrl,
        isDraft = isDraft,
    )

private val EventTargetJson =
    Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

private const val ZERO_GIT_SHA = "0000000000000000000000000000000000000000"

private fun EventTarget.encodeEventTargetJson(): String? =
    takeUnless { it is EventTarget.Repository }?.let {
        EventTargetJson.encodeToString(EventTarget.serializer(), it)
    }

private fun decodeEventTargetJson(targetJson: String?): EventTarget? =
    targetJson
        ?.takeIf { it.isNotBlank() }
        ?.let { encoded ->
            runCatching { EventTargetJson.decodeFromString(EventTarget.serializer(), encoded) }.getOrNull()
        }

private fun EventTarget.toLegacyActivityTargetKind(): String =
    when (this) {
        is EventTarget.PullRequest -> "PULL_REQUEST"
        is EventTarget.Issue -> "ISSUE"
        else -> "REPOSITORY"
    }

private fun legacyActivityTarget(
    targetKind: String,
    targetRef: String,
): EventTarget {
    val number =
        targetRef
            .removePrefix("#")
            .toIntOrNull()
            ?.takeIf { it > 0 }
    return when (targetKind) {
        "PULL_REQUEST" -> number?.let { EventTarget.PullRequest(number = it) } ?: EventTarget.Repository
        "ISSUE" -> number?.let { EventTarget.Issue(number = it) } ?: EventTarget.Repository
        else -> EventTarget.Repository
    }
}

internal fun ActivityEvent.toEntity(orderIndex: Int) =
    ActivityEventEntity(
        id = id,
        actorLogin = actorLogin,
        actionSummary = actionSummary,
        repoFullName = repoFullName,
        targetRef = targetRef,
        timestampRelative = timestampRelative,
        orderIndex = orderIndex,
        targetKind = target.toLegacyActivityTargetKind(),
        targetJson = target.encodeEventTargetJson(),
    )

internal fun ActivityEventEntity.toModel() =
    ActivityEvent(
        id = id,
        actorLogin = actorLogin,
        actionSummary = actionSummary,
        repoFullName = repoFullName,
        targetRef = targetRef,
        timestampRelative = timestampRelative,
        target = decodeEventTargetJson(targetJson) ?: legacyActivityTarget(targetKind, targetRef),
    )

internal fun GitHubEventItem.toFollowingEventEntity(orderIndex: Int) =
    FollowingEventEntity(
        id = id,
        type = type,
        actorLogin = actorLogin,
        actorAvatarUrl = actorAvatarUrl,
        repoFullName = repoFullName,
        summary = summary,
        createdAt = createdAt,
        orderIndex = orderIndex,
        targetJson = target.encodeEventTargetJson(),
    )

internal fun FollowingEventEntity.toModel() =
    GitHubEventItem(
        id = id,
        type = type,
        actorLogin = actorLogin,
        actorAvatarUrl = actorAvatarUrl,
        repoFullName = repoFullName,
        summary = summary,
        createdAt = createdAt,
        target = decodeEventTargetJson(targetJson) ?: EventTarget.Repository,
    )

internal fun GitHubUserDto.toUserProfileDetail(
    isFollowing: Boolean = false,
    isCurrentUser: Boolean = false,
    status: UserStatus? = null,
): UserProfileDetail =
    UserProfileDetail(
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
        privateGists = if (isCurrentUser) privateGists else 0,
        followers = followers,
        following = following,
        createdAt = createdAt,
        isFollowing = isFollowing,
        isCurrentUser = isCurrentUser,
        status = status?.takeUnless { it.isEmpty },
    )

internal fun GitHubUserDto.toGitHubUser(): GitHubUser =
    GitHubUser(
        login = login,
        name = name?.takeIf { it.isNotBlank() } ?: login,
        avatarUrl = avatarUrl,
        bio = bio.orEmpty(),
        publicRepos = publicRepos,
        followers = followers,
    )

internal fun JsonObject.parseUserStatusQueryResponse(): UserStatus? =
    this["data"]
        ?.jsonObjectOrNull
        ?.get("user")
        ?.jsonObjectOrNull
        ?.get("status")
        ?.jsonObjectOrNull
        ?.toUserStatus()

internal fun JsonObject.parseChangeUserStatusResponse(): UserStatus? =
    this["data"]
        ?.jsonObjectOrNull
        ?.get("changeUserStatus")
        ?.jsonObjectOrNull
        ?.get("status")
        ?.jsonObjectOrNull
        ?.toUserStatus()

internal fun JsonObject.toUserStatus(): UserStatus? {
    val rawEmoji =
        this["emoji"]
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.trim()
            .orEmpty()
    val rawEmojiHtml =
        this["emojiHTML"]
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.trim()
            .orEmpty()
    val resolvedEmoji = resolveUserStatusEmoji(rawEmoji, rawEmojiHtml)
    val message =
        this["message"]
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.trim()
            .orEmpty()
    val indicatesLimitedAvailability =
        this["indicatesLimitedAvailability"]?.jsonPrimitiveOrNull?.booleanOrNull ?: false
    val expiresAt =
        this["expiresAt"]
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.trim()
            .orEmpty()
    val organizationLogin =
        this["organization"]
            ?.jsonObjectOrNull
            ?.get("login")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.trim()
            .orEmpty()
    val status =
        UserStatus(
            emoji = resolvedEmoji,
            message = message,
            indicatesLimitedAvailability = indicatesLimitedAvailability,
            expiresAt = expiresAt,
            organizationLogin = organizationLogin,
        )
    return status.takeUnless { it.isEmpty }
}

private val htmlTagRegex = Regex("<[^>]+>")

private fun resolveUserStatusEmoji(
    emoji: String,
    emojiHtml: String,
): String {
    val isShortcode = emoji.length > 2 && emoji.startsWith(":") && emoji.endsWith(":")
    val resolvedFromHtml =
        emojiHtml
            .takeIf { it.isNotEmpty() }
            ?.let { htmlTagRegex.replace(it, "").trim() }
            ?.takeIf { it.isNotEmpty() }
    return when {
        emoji.isNotEmpty() && !isShortcode -> emoji
        resolvedFromHtml != null -> resolvedFromHtml
        else -> emoji
    }
}

internal fun GitHubUserDto.toUserSummary(): UserSummary =
    UserSummary(
        login = login,
        name = name?.takeIf { it.isNotBlank() } ?: login,
        avatarUrl = avatarUrl,
        type = type.ifBlank { "User" },
        bio = bio.orEmpty(),
    )

private fun String?.toNonZeroSha(): String? = trimOrNull()?.takeIf { it != ZERO_GIT_SHA }

private fun String?.trimOrNull(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

private fun GitHubEventPayloadDto?.resolveIssueCommentTarget(): EventTarget {
    val issueNumber = this?.issue?.number?.takeIf { it > 0 } ?: return EventTarget.Repository
    val commentId = this.comment?.id?.takeIf { it > 0L }
    val isPrIssueComment = this.issue?.pullRequest?.let { it !is JsonNull } == true
    return if (isPrIssueComment) {
        EventTarget.PullRequest(
            number = issueNumber,
            commentId = commentId,
            commentKind = commentId?.let { NotificationCommentKind.ISSUE_COMMENT },
        )
    } else {
        EventTarget.Issue(number = issueNumber, commentId = commentId)
    }
}

private fun GitHubEventPayloadDto?.resolveReleaseTarget(): EventTarget {
    val releaseId = this?.release?.id?.takeIf { it > 0L }
    val releaseTag = this?.release?.tagName.trimOrNull()
    return if (releaseId != null || releaseTag != null) {
        EventTarget.Release(releaseId = releaseId, tagName = releaseTag)
    } else {
        EventTarget.Repository
    }
}

private fun GitHubEventPayloadDto?.resolveCreateTarget(): EventTarget {
    val isBranchOrTag =
        this?.refType.equals("branch", ignoreCase = true) ||
            this?.refType.equals("tag", ignoreCase = true)
    val createdRef =
        this
            ?.ref
            ?.removePrefix("refs/heads/")
            ?.removePrefix("refs/tags/")
            .trimOrNull()
    return if (isBranchOrTag && createdRef != null) {
        EventTarget.CodeBrowser(ref = createdRef)
    } else {
        EventTarget.Repository
    }
}

private fun GitHubEventPayloadDto?.resolvePullRequestTarget(includeCommentId: Boolean): EventTarget {
    val prNumber = this?.pullRequest?.number?.takeIf { it > 0 } ?: return EventTarget.Repository
    val commentId = if (includeCommentId) this.comment?.id?.takeIf { it > 0L } else null
    val commentKind = commentId?.let { NotificationCommentKind.PULL_REQUEST_REVIEW_COMMENT }
    return EventTarget.PullRequest(number = prNumber, commentId = commentId, commentKind = commentKind)
}

private fun GitHubEventPayloadDto?.resolveIssueTarget(): EventTarget {
    val issueNumber = this?.issue?.number?.takeIf { it > 0 } ?: return EventTarget.Repository
    return EventTarget.Issue(number = issueNumber)
}

private fun String?.toCommitTarget(): EventTarget =
    toNonZeroSha()?.let { EventTarget.Commit(sha = it) } ?: EventTarget.Repository

private fun GitHubEventPayloadDto?.resolveDiscussionTarget(): EventTarget {
    val discussion = this?.discussion ?: return EventTarget.Repository
    return EventTarget.Discussion(number = discussion.number?.takeIf { it > 0 })
}

internal fun GitHubEventDto.resolveEventTarget(): EventTarget =
    when (type) {
        "PullRequestEvent", "PullRequestReviewEvent" ->
            payload.resolvePullRequestTarget(includeCommentId = false)
        "PullRequestReviewCommentEvent" ->
            payload.resolvePullRequestTarget(includeCommentId = true)
        "IssuesEvent" -> payload.resolveIssueTarget()
        "IssueCommentEvent" -> payload.resolveIssueCommentTarget()
        "ReleaseEvent" -> payload.resolveReleaseTarget()
        "PushEvent" -> payload?.head.toCommitTarget()
        "CommitCommentEvent" -> payload?.comment?.commitId.toCommitTarget()
        "DiscussionEvent", "DiscussionCommentEvent" -> payload.resolveDiscussionTarget()
        "CreateEvent" -> payload.resolveCreateTarget()
        else -> EventTarget.Repository
    }

internal fun GitHubEventDto.toGitHubEventItem(): GitHubEventItem {
    val action = payload?.action
    val prNumber = payload?.pullRequest?.number?.takeIf { it > 0 }
    val issueNumber = payload?.issue?.number?.takeIf { it > 0 }
    val discussionNumber = payload?.discussion?.number?.takeIf { it > 0 }
    val ref = payload?.ref?.removePrefix("refs/heads/")?.removePrefix("refs/tags/")

    val summary =
        when (type) {
            "PushEvent" -> "pushed to ${ref ?: "main"} in ${repo.name}"
            "PullRequestEvent" ->
                "${action ?: "updated"} pull request ${prNumber?.let { "#$it " }.orEmpty()}in ${repo.name}"
            "IssuesEvent" -> "${action ?: "updated"} issue ${issueNumber?.let { "#$it " }.orEmpty()}in ${repo.name}"
            "IssueCommentEvent" -> "commented on ${issueNumber?.let { "#$it " }.orEmpty()}in ${repo.name}"
            "PullRequestReviewEvent" -> "reviewed PR ${prNumber?.let { "#$it " }.orEmpty()}in ${repo.name}"
            "PullRequestReviewCommentEvent" -> "commented on PR ${prNumber?.let { "#$it " }.orEmpty()}in ${repo.name}"
            "WatchEvent" -> "starred ${repo.name}"
            "ForkEvent" -> "forked ${repo.name}"
            "CreateEvent" ->
                "created ${payload?.refType ?: "branch"} ${ref.orEmpty()} in ${repo.name}".replace(
                    "  ",
                    " ",
                )
            "DeleteEvent" ->
                "deleted ${payload?.refType ?: "branch"} ${ref.orEmpty()} in ${repo.name}".replace(
                    "  ",
                    " ",
                )
            "ReleaseEvent" -> "published a release in ${repo.name}"
            "DiscussionEvent" ->
                "${action ?: "updated"} discussion ${discussionNumber?.let { "#$it " }.orEmpty()}in ${repo.name}"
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
        createdAt = createdAt.trim(),
        target = resolveEventTarget(),
    )
}

internal fun GitHubGistDto.toGistSummary(): GistSummary =
    GistSummary(
        id = id,
        ownerLogin = owner?.login.orEmpty(),
        description = description.orEmpty(),
        isPublic = public,
        updatedAt = updatedAt.trim(),
        commentsCount = comments,
        files =
            files.values.map { file ->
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

internal fun GitHubBranchDto.toRepoBranchItem(): RepoBranchItem =
    RepoBranchItem(
        name = name,
        sha = commit.sha,
        isProtected = protected,
    )

internal fun GitHubTagDto.toRepoBranchItem(): RepoBranchItem =
    RepoBranchItem(
        name = name,
        sha = commit.sha,
        isProtected = false,
    )

internal fun GitHubCommitDto.toCommitSummary(): CommitSummary {
    val trimmed = commit.message.trim()
    val newlineIndex = trimmed.indexOf('\n')
    val headline = if (newlineIndex < 0) trimmed else trimmed.substring(0, newlineIndex).trimEnd('\r')
    val body = if (newlineIndex < 0) "" else trimmed.substring(newlineIndex + 1).trim()
    return CommitSummary(
        sha = sha,
        shortSha = sha.take(7),
        messageHeadline = headline,
        messageBody = body,
        authorName = commit.author.name.ifBlank { author?.login.orEmpty() },
        authorLogin = author?.login.orEmpty(),
        authorAvatarUrl = author?.avatarUrl.orEmpty(),
        authoredAt = commit.author.date.trim(),
    )
}

internal fun GitHubReleaseDto.toReleaseItem(): ReleaseItem =
    ReleaseItem(
        id = id.toString(),
        tagName = tagName,
        name = name?.takeIf { it.isNotBlank() } ?: tagName,
        body = body.orEmpty(),
        authorLogin = author?.login.orEmpty(),
        publishedAt = (publishedAt ?: createdAt).trim(),
        isPrerelease = prerelease,
        isDraft = draft,
        htmlUrl = htmlUrl,
        assets =
            assets.map { asset ->
                ReleaseAsset(
                    name = asset.name,
                    sizeBytes = asset.size,
                    downloadCount = asset.downloadCount,
                    downloadUrl = asset.browserDownloadUrl,
                    sha256Digest =
                        com.lithub.android.core.model.DownloadDigestParser
                            .normalizeSha256(asset.digest),
                )
            },
    )

internal fun GitHubWorkflowRunDto.toWorkflowRunItem(): WorkflowRunItem {
    val normalizedStatus = status?.lowercase().orEmpty()
    val normalizedConclusion = conclusion?.lowercase()
    val checkStatus =
        when (normalizedStatus) {
            "in_progress" -> CheckStatus.RUNNING
            "queued", "waiting", "requested", "pending" -> CheckStatus.PENDING
            "completed" ->
                when (normalizedConclusion) {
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
        updatedAt = rawTimestamp.trim(),
        htmlUrl = htmlUrl.orEmpty(),
    )
}

internal fun computeIsoDurationSeconds(
    startedAt: String?,
    completedAt: String?,
): Long? {
    val startStr = startedAt?.takeIf { it.isNotBlank() } ?: return null
    val endStr = completedAt?.takeIf { it.isNotBlank() } ?: return null
    return runCatching {
        val start = Instant.parse(startStr)
        val end = Instant.parse(endStr)
        Duration.between(start, end).seconds.coerceAtLeast(0L)
    }.getOrNull()
}

internal fun GitHubWorkflowStepDto.toWorkflowStepItem(): WorkflowStepItem =
    WorkflowStepItem(
        number = number,
        name = name?.takeIf { it.isNotBlank() } ?: "Step $number",
        status = status?.lowercase().orEmpty().ifBlank { "queued" },
        conclusion = conclusion?.lowercase(),
        durationSeconds = computeIsoDurationSeconds(startedAt, completedAt),
    )

internal fun GitHubWorkflowJobDto.toWorkflowJobItem(): WorkflowJobItem =
    WorkflowJobItem(
        id = id,
        name = name?.takeIf { it.isNotBlank() } ?: "Job #$id",
        status = status?.lowercase().orEmpty().ifBlank { "queued" },
        conclusion = conclusion?.lowercase(),
        runnerName = runnerName?.takeIf { it.isNotBlank() },
        durationSeconds = computeIsoDurationSeconds(startedAt, completedAt),
        htmlUrl = htmlUrl.orEmpty(),
        steps =
            steps
                .orEmpty()
                .sortedBy { it.number }
                .map { it.toWorkflowStepItem() }
                .toImmutableList(),
    )

private const val MAX_WORKFLOW_LOG_BYTES = 512 * 1024
private const val WORKFLOW_LOG_TRUNCATED_PREFIX = "... (showing last 512 KB of logs) ...\n"
private val ANSI_ESCAPE_REGEX = Regex("\u001B\\[[0-9;]*[A-Za-z]")

internal fun stripAnsiEscapeSequences(raw: String): String =
    if (raw.indexOf('\u001B') < 0) raw else ANSI_ESCAPE_REGEX.replace(raw, "")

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
    val rawText =
        if (!truncated) {
            String(ring, 0, totalRead.toInt(), StandardCharsets.UTF_8)
        } else {
            val out = ByteArray(maxBytes)
            val tailLen = maxBytes - writePos
            System.arraycopy(ring, writePos, out, 0, tailLen)
            if (writePos > 0) {
                System.arraycopy(ring, 0, out, tailLen, writePos)
            }
            String(out, StandardCharsets.UTF_8)
        }
    val decoded = stripAnsiEscapeSequences(rawText)
    return if (truncated) WORKFLOW_LOG_TRUNCATED_PREFIX + decoded else decoded
}

private val TIMELINE_REACTION_KEYS =
    listOf(
        "+1",
        "-1",
        "laugh",
        "hooray",
        "confused",
        "heart",
        "rocket",
        "eyes",
    )

private val JsonElement.jsonObjectOrNull: JsonObject?
    get() = this as? JsonObject

private val JsonElement.jsonArrayOrNull: JsonArray?
    get() = this as? JsonArray

private val JsonElement.jsonPrimitiveOrNull: JsonPrimitive?
    get() = this as? JsonPrimitive

internal fun JsonObject?.toReactionMap(): Map<String, Int> {
    if (this == null) return emptyMap()
    return buildMap {
        for (key in TIMELINE_REACTION_KEYS) {
            val count = this@toReactionMap[key]?.jsonPrimitiveOrNull?.intOrNull ?: 0
            if (count > 0) put(key, count)
        }
    }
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

internal fun GitHubIssueDto.toIssueSummary(
    owner: String,
    repo: String,
): IssueSummary =
    IssueSummary(
        id = id.toString(),
        owner = owner,
        repo = repo,
        number = number,
        title = title,
        state = if (state.equals("closed", ignoreCase = true)) "CLOSED" else "OPEN",
        stateReason = stateReason?.takeIf { it.isNotBlank() },
        author = user.login,
        authorAvatarUrl = user.avatarUrl,
        labels = labels.map { it.name },
        commentsCount = comments,
        updatedAt = updatedAt.trim(),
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
    val canTriageOrWrite =
        repoPermissions != null &&
            (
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
        stateReason = stateReason?.takeIf { it.isNotBlank() },
        author = user.login,
        authorAvatarUrl = user.avatarUrl,
        authorRole = formatAuthorAssociation(authorAssociation),
        issueType = type?.name?.takeIf { it.isNotBlank() },
        issueTypeColor = type?.color?.takeIf { it.isNotBlank() },
        labels = labels.map { it.name },
        labelColors = labels.associate { it.name to it.color },
        assignees = assignees.map { it.login },
        milestone = milestone?.title?.takeIf { it.isNotBlank() },
        createdAt = createdAt.trim(),
        updatedAt = updatedAt.trim(),
        closedAt = closedAt?.trim()?.takeIf { it.isNotBlank() },
        closedBy = closedBy?.login?.takeIf { it.isNotBlank() },
        comments = comments,
        reactions = reactions.toReactionMap(),
        viewerCanEdit = viewerCanEdit,
        nodeId = nodeId,
        milestoneNumber = milestone?.number?.takeIf { it > 0 },
        locked = locked,
        activeLockReason = activeLockReason,
        isPullRequest = pullRequest != null,
    )
}

private fun formatAuthorAssociation(raw: String): String =
    when (raw.uppercase()) {
        "OWNER" -> "Owner"
        "MEMBER" -> "Member"
        "COLLABORATOR" -> "Collaborator"
        "CONTRIBUTOR" -> "Contributor"
        "FIRST_TIME_CONTRIBUTOR" -> "First-time contributor"
        else -> ""
    }

internal fun GitHubLabelDto.toRepoLabel(): RepoLabel =
    RepoLabel(
        name = name,
        colorHex = color,
        description = description.orEmpty(),
    )

internal fun GitHubMilestoneDto.toRepoMilestone(): RepoMilestone =
    RepoMilestone(
        number = number,
        title = title,
        state = state,
        openIssues = openIssues,
        closedIssues = closedIssues,
    )

internal fun GitHubUserDto.toSimpleUser(): SimpleUser =
    SimpleUser(
        login = login,
        avatarUrl = avatarUrl,
    )

internal fun GitHubReactionItemDto.toCommentReaction(): CommentReaction =
    CommentReaction(
        id = id,
        content = content,
        userLogin = user.login,
    )

internal fun GitHubWorkflowDto.toWorkflowSummary(): WorkflowSummary =
    WorkflowSummary(
        id = id,
        name = name,
        path = path,
        state = state,
    )

internal fun JsonObject.extractGraphQlErrorMessage(): String? {
    val errors = this["errors"] as? JsonArray ?: return null
    if (errors.isEmpty()) return null
    return errors
        .firstOrNull()
        ?.jsonObjectOrNull
        ?.get("message")
        ?.jsonPrimitiveOrNull
        ?.contentOrNull
        ?.takeIf { it.isNotBlank() }
        ?: "GraphQL request failed"
}

internal fun JsonObject.extractGraphQlError(): Pair<GitHubError, String>? {
    val errors = (this["errors"] as? JsonArray)?.takeIf { it.isNotEmpty() } ?: return null
    val firstObj = errors.firstOrNull()?.jsonObjectOrNull
    val rawMessage =
        firstObj
            ?.get("message")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.takeIf { it.isNotBlank() }
            ?: "GraphQL request failed"
    val errorType =
        firstObj
            ?.get("type")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.uppercase()
    val classified =
        when {
            GitHubErrorFormatter.isOAuthAppRestrictionError(IllegalStateException(rawMessage)) ->
                GitHubErrorFormatter.classify(IllegalStateException(rawMessage))
            errorType == "NOT_FOUND" -> GitHubError.NotFound
            errorType == "FORBIDDEN" || errorType == "INSUFFICIENT_SCOPES" -> GitHubError.Forbidden
            errorType == "RATE_LIMITED" -> GitHubError.RateLimited
            else -> {
                val formatted = GitHubErrorFormatter.classify(IllegalStateException(rawMessage))
                if (formatted is GitHubError.CustomMessage || formatted == GitHubError.Unknown) {
                    GitHubError.ServerUnavailable
                } else {
                    formatted
                }
            }
        }
    return classified to rawMessage
}

internal fun JsonObject.parsePullRequestReviewThreads(): List<PullRequestReviewThread> {
    val nodes =
        this["data"]
            ?.jsonObjectOrNull
            ?.get("repository")
            ?.jsonObjectOrNull
            ?.get("pullRequest")
            ?.jsonObjectOrNull
            ?.get("reviewThreads")
            ?.jsonObjectOrNull
            ?.get("nodes")
            ?.jsonArrayOrNull
            ?: return emptyList()

    return nodes.mapNotNull { element ->
        element.jsonObjectOrNull?.parseReviewThreadNode()
    }
}

internal fun JsonObject.parseReviewThreadNode(): PullRequestReviewThread? {
    val threadId =
        this["id"]?.jsonPrimitiveOrNull?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: return null
    val isResolved = this["isResolved"]?.jsonPrimitiveOrNull?.booleanOrNull ?: false
    val isOutdated = this["isOutdated"]?.jsonPrimitiveOrNull?.booleanOrNull ?: false
    val path = this["path"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty()
    val line =
        this["line"]?.jsonPrimitiveOrNull?.intOrNull
            ?: this["originalLine"]?.jsonPrimitiveOrNull?.intOrNull
    val startLine =
        this["startLine"]?.jsonPrimitiveOrNull?.intOrNull
            ?: this["originalStartLine"]?.jsonPrimitiveOrNull?.intOrNull
    val diffSide = this["diffSide"]?.jsonPrimitiveOrNull?.contentOrNull?.takeIf { it.isNotBlank() } ?: "RIGHT"

    val commentNodes =
        this["comments"]
            ?.jsonObjectOrNull
            ?.get("nodes")
            ?.jsonArrayOrNull
            .orEmpty()

    val comments = ArrayList<PrReviewThreadComment>(commentNodes.size)
    val commentIds = ArrayList<Long>(commentNodes.size)
    for (commentEl in commentNodes) {
        val commentObj = commentEl.jsonObjectOrNull ?: continue
        commentObj.parseReviewThreadCommentNode()?.let(comments::add)
        commentObj["databaseId"]?.jsonPrimitiveOrNull?.longOrNull?.let(commentIds::add)
    }
    val isPending = comments.any { it.isPending }
    return PullRequestReviewThread(
        threadId = threadId,
        isResolved = isResolved,
        commentDatabaseIds = commentIds,
        path = path,
        line = line,
        startLine = startLine,
        diffSide = diffSide,
        isOutdated = isOutdated,
        isPending = isPending,
        comments = comments,
    )
}

internal fun JsonObject.parseReviewThreadCommentNode(): PrReviewThreadComment? {
    val databaseId = this["databaseId"]?.jsonPrimitiveOrNull?.longOrNull ?: 0L
    val id =
        this["id"]?.jsonPrimitiveOrNull?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: databaseId.takeIf { it > 0L }?.toString()
            ?: return null
    val authorObj = this["author"]?.jsonObjectOrNull
    val authorLogin =
        authorObj
            ?.get("login")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            .orEmpty()
    val authorAvatarUrl =
        authorObj
            ?.get("avatarUrl")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            .orEmpty()
    val body = this["body"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty()
    val rawCreatedAt = this["createdAt"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty()
    val createdAt = rawCreatedAt.trim()
    val commentState = this["state"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty()
    val reviewState =
        this["pullRequestReview"]
            ?.jsonObjectOrNull
            ?.get("state")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            .orEmpty()
    val isPending =
        commentState.equals("PENDING", ignoreCase = true) ||
            reviewState.equals("PENDING", ignoreCase = true)
    val isMinimized = this["isMinimized"]?.jsonPrimitiveOrNull?.booleanOrNull ?: false
    val minimizedReason =
        this["minimizedReason"]
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    val viewerCanMinimize = this["viewerCanMinimize"]?.jsonPrimitiveOrNull?.booleanOrNull ?: false
    val viewerCanUnminimize = this["viewerCanUnminimize"]?.jsonPrimitiveOrNull?.booleanOrNull ?: false
    return PrReviewThreadComment(
        id = id,
        databaseId = databaseId,
        authorLogin = authorLogin,
        authorAvatarUrl = authorAvatarUrl,
        body = body,
        createdAt = createdAt,
        isPending = isPending,
        nodeId = id,
        isMinimized = isMinimized,
        minimizedReason = minimizedReason,
        viewerCanMinimize = viewerCanMinimize,
        viewerCanUnminimize = viewerCanUnminimize,
    )
}

internal fun JsonObject.parseCommentModerationStates(): Map<String, CommentModerationState> {
    val nodes = this["data"]?.jsonObjectOrNull?.get("nodes")?.jsonArrayOrNull ?: return emptyMap()
    val result = LinkedHashMap<String, CommentModerationState>(nodes.size)
    for (element in nodes) {
        val node = element.jsonObjectOrNull ?: continue
        val nodeId =
            node["id"]
                ?.jsonPrimitiveOrNull
                ?.contentOrNull
                ?.trim()
                .orEmpty()
        if (nodeId.isEmpty()) continue
        result[nodeId] = node.toCommentModerationState(nodeId = nodeId)
    }
    return result
}

internal fun JsonObject.parseCommentModerationMutationState(
    mutationKey: String,
    payloadKey: String,
    subjectId: String,
    defaultMinimized: Boolean,
    fallbackReason: String? = null,
): CommentModerationState {
    val payload =
        this["data"]
            ?.jsonObjectOrNull
            ?.get(mutationKey)
            ?.jsonObjectOrNull
            ?.get(payloadKey)
            ?.jsonObjectOrNull
            ?: error("Missing $payloadKey in $mutationKey response")
    return payload.toCommentModerationState(
        nodeId = subjectId,
        defaultMinimized = defaultMinimized,
        fallbackReason = fallbackReason,
    )
}

private fun JsonObject.toCommentModerationState(
    nodeId: String,
    defaultMinimized: Boolean = false,
    fallbackReason: String? = null,
): CommentModerationState {
    val isMinimized = this["isMinimized"]?.jsonPrimitiveOrNull?.booleanOrNull ?: defaultMinimized
    val minimizedReason =
        this["minimizedReason"]
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: if (isMinimized) fallbackReason else null
    val viewerCanMinimize = this["viewerCanMinimize"]?.jsonPrimitiveOrNull?.booleanOrNull ?: false
    val viewerCanUnminimize = this["viewerCanUnminimize"]?.jsonPrimitiveOrNull?.booleanOrNull ?: false
    return CommentModerationState(
        nodeId = nodeId,
        isMinimized = isMinimized,
        minimizedReason = minimizedReason,
        viewerCanMinimize = viewerCanMinimize,
        viewerCanUnminimize = viewerCanUnminimize,
    )
}

internal fun JsonObject.parsePendingPullRequestReview(
    viewerLogin: String? =
        null,
): com.lithub.android.core.model.PendingPullRequestReview? {
    val nodes =
        this["data"]
            ?.jsonObjectOrNull
            ?.get("repository")
            ?.jsonObjectOrNull
            ?.get("pullRequest")
            ?.jsonObjectOrNull
            ?.get("reviews")
            ?.jsonObjectOrNull
            ?.get("nodes")
            ?.jsonArrayOrNull
            ?: return null

    val normalizedViewer = viewerLogin?.trim()?.takeIf { it.isNotEmpty() }
    for (element in nodes) {
        val node = element.jsonObjectOrNull ?: continue
        val state = node["state"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty()
        if (state.isNotEmpty() && !state.equals("PENDING", ignoreCase = true)) continue
        val viewerDidAuthor = node["viewerDidAuthor"]?.jsonPrimitiveOrNull?.booleanOrNull
        val authorLogin =
            node["author"]
                ?.jsonObjectOrNull
                ?.get("login")
                ?.jsonPrimitiveOrNull
                ?.contentOrNull
                .orEmpty()
        val isOwnedByViewer =
            when {
                viewerDidAuthor != null -> viewerDidAuthor
                normalizedViewer != null -> authorLogin.equals(normalizedViewer, ignoreCase = true)
                else -> true
            }
        if (!isOwnedByViewer) continue
        val parsed = node.parsePendingReviewNode()
        if (parsed != null) return parsed
    }
    return null
}

internal fun JsonObject.parsePendingReviewNode(): com.lithub.android.core.model.PendingPullRequestReview? {
    val reviewId =
        this["id"]?.jsonPrimitiveOrNull?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: return null
    val databaseId = this["databaseId"]?.jsonPrimitiveOrNull?.longOrNull ?: 0L
    val body = this["body"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty()
    val commentCount =
        this["comments"]
            ?.jsonObjectOrNull
            ?.get("totalCount")
            ?.jsonPrimitiveOrNull
            ?.intOrNull
            ?: 0
    val authorLogin =
        this["author"]
            ?.jsonObjectOrNull
            ?.get("login")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            .orEmpty()
    return com.lithub.android.core.model.PendingPullRequestReview(
        reviewId = reviewId,
        databaseId = databaseId,
        body = body,
        commentCount = commentCount.coerceAtLeast(0),
        authorLogin = authorLogin,
    )
}

internal fun GitHubCheckRunAnnotationDto.toCheckRunAnnotation(): CheckRunAnnotation =
    CheckRunAnnotation(
        path = path,
        startLine = startLine,
        endLine = endLine,
        annotationLevel = annotationLevel,
        message = message,
        title = title?.takeIf { it.isNotBlank() },
    )

internal fun GitHubPullRequestReviewDto.toPrReviewSummary(): PrReviewSummary =
    PrReviewSummary(
        id = id,
        reviewerLogin = user.login,
        reviewerAvatarUrl = user.avatarUrl,
        state = state,
        body = body.orEmpty(),
        submittedAt = submittedAt.trim(),
        nodeId = nodeId.trim(),
    )

internal fun JsonObject.toPrTimelineEvent(index: Int = 0): PrTimelineEvent? {
    val eventType =
        this["event"]?.jsonPrimitiveOrNull?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: return null
    val nodeId =
        this["node_id"]
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.trim()
            .orEmpty()
    val id =
        this["id"]?.jsonPrimitiveOrNull?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: nodeId.takeIf { it.isNotBlank() }
            ?: this["sha"]?.jsonPrimitiveOrNull?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: "$eventType-$index"
    val actorObj =
        this["actor"]?.jsonObjectOrNull
            ?: this["user"]?.jsonObjectOrNull
    val authorObj = this["author"]?.jsonObjectOrNull
    val committerObj = this["committer"]?.jsonObjectOrNull
    val actorLogin =
        actorObj
            ?.get("login")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.takeIf { it.isNotBlank() }
            ?: authorObj
                ?.get("name")
                ?.jsonPrimitiveOrNull
                ?.contentOrNull
                .orEmpty()
    val actorAvatarUrl =
        actorObj
            ?.get("avatar_url")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            .orEmpty()
    val rawCreatedAt =
        this["created_at"]?.jsonPrimitiveOrNull?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: this["submitted_at"]?.jsonPrimitiveOrNull?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: authorObj
                ?.get("date")
                ?.jsonPrimitiveOrNull
                ?.contentOrNull
                ?.takeIf { it.isNotBlank() }
            ?: committerObj
                ?.get("date")
                ?.jsonPrimitiveOrNull
                ?.contentOrNull
                .orEmpty()
    val createdAt = rawCreatedAt.trim()
    val body = this["body"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty()
    val commitSha =
        this["sha"]?.jsonPrimitiveOrNull?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: this["commit_id"]?.jsonPrimitiveOrNull?.contentOrNull?.takeIf { it.isNotBlank() }
    val commitMessage = this["message"]?.jsonPrimitiveOrNull?.contentOrNull?.takeIf { it.isNotBlank() }
    val labelObj = this["label"]?.jsonObjectOrNull
    val labelName =
        labelObj
            ?.get("name")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.takeIf { it.isNotBlank() }
    val labelColor =
        labelObj
            ?.get("color")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.takeIf { it.isNotBlank() }
    val reviewState = this["state"]?.jsonPrimitiveOrNull?.contentOrNull?.takeIf { it.isNotBlank() }
    val targetLogin =
        this["assignee"]
            ?.jsonObjectOrNull
            ?.get("login")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?: this["requested_reviewer"]
                ?.jsonObjectOrNull
                ?.get("login")
                ?.jsonPrimitiveOrNull
                ?.contentOrNull
            ?: this["requested_team"]
                ?.jsonObjectOrNull
                ?.get("name")
                ?.jsonPrimitiveOrNull
                ?.contentOrNull
    val renameObj = this["rename"]?.jsonObjectOrNull
    val renameFrom =
        renameObj
            ?.get("from")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.takeIf { it.isNotBlank() }
    val renameTo =
        renameObj
            ?.get("to")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.takeIf { it.isNotBlank() }
    val lockReason = this["lock_reason"]?.jsonPrimitiveOrNull?.contentOrNull?.takeIf { it.isNotBlank() }
    val stateReason = this["state_reason"]?.jsonPrimitiveOrNull?.contentOrNull?.takeIf { it.isNotBlank() }
    val milestoneTitle =
        this["milestone"]
            ?.jsonObjectOrNull
            ?.get("title")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.takeIf { it.isNotBlank() }
    val issueTypeObj = this["issue_type"]?.jsonObjectOrNull
    val issueTypeName =
        issueTypeObj
            ?.get("name")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.takeIf { it.isNotBlank() }
    val issueTypeColor =
        issueTypeObj
            ?.get("color")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.takeIf { it.isNotBlank() }

    val sourceIssueObj = this["source"]?.jsonObjectOrNull?.get("issue")?.jsonObjectOrNull
    val subjectObj = this["subject"]?.jsonObjectOrNull
    val refObj = sourceIssueObj ?: subjectObj
    val referenceTitle =
        refObj
            ?.get("title")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.takeIf { it.isNotBlank() }
    val referenceNumber =
        refObj
            ?.get("number")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.toIntOrNull()
    val rawReferenceUrl =
        (
            refObj?.get("html_url")?.jsonPrimitiveOrNull?.contentOrNull
                ?: refObj?.get("url")?.jsonPrimitiveOrNull?.contentOrNull
        )?.takeIf { it.isNotBlank() }
    val referenceUrl = rawReferenceUrl?.let(::normalizeGitHubWebUrl)
    val referenceRepoFullName =
        refObj
            ?.get("repository")
            ?.jsonObjectOrNull
            ?.get("full_name")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.takeIf { it.isNotBlank() }
    val referenceIsPullRequest =
        sourceIssueObj?.containsKey("pull_request") == true ||
            subjectObj
                ?.get("type")
                ?.jsonPrimitiveOrNull
                ?.contentOrNull
                .equals("pull_request", ignoreCase = true)
    val referenceState =
        refObj
            ?.get("state")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.takeIf { it.isNotBlank() }
    val rawCommitUrl =
        (
            this["html_url"]?.jsonPrimitiveOrNull?.contentOrNull?.takeIf { it.contains("/commit/") }
                ?: this["commit_url"]?.jsonPrimitiveOrNull?.contentOrNull
        )?.takeIf { it.isNotBlank() }
    val commitUrl = rawCommitUrl?.let(::normalizeGitHubCommitUrl)

    val dismissalMessage =
        this["dismissed_review"]
            ?.jsonObjectOrNull
            ?.get("dismissal_message")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.takeIf { it.isNotBlank() }

    val isCommented = eventType.equals("commented", ignoreCase = true)
    val authorRole =
        if (isCommented) {
            formatAuthorRole(this["author_association"]?.jsonPrimitiveOrNull?.contentOrNull)
        } else {
            ""
        }
    val reactions =
        if (isCommented) {
            this["reactions"]?.jsonObjectOrNull.toReactionMap()
        } else {
            emptyMap()
        }

    return PrTimelineEvent(
        id = id,
        eventType = eventType,
        actorLogin = actorLogin,
        actorAvatarUrl = actorAvatarUrl,
        createdAt = createdAt,
        body = body,
        commitSha = commitSha,
        commitMessage = commitMessage,
        labelName = labelName,
        labelColor = labelColor,
        reviewState = reviewState,
        targetLogin = targetLogin,
        renameFrom = renameFrom,
        renameTo = renameTo,
        lockReason = lockReason,
        referenceTitle = referenceTitle,
        referenceNumber = referenceNumber,
        referenceUrl = referenceUrl,
        referenceRepoFullName = referenceRepoFullName,
        referenceIsPullRequest = referenceIsPullRequest,
        referenceState = referenceState,
        commitUrl = commitUrl,
        issueTypeName = issueTypeName,
        issueTypeColor = issueTypeColor,
        milestoneTitle = milestoneTitle,
        stateReason = stateReason,
        dismissalMessage = dismissalMessage,
        authorRole = authorRole,
        reactions = reactions,
        nodeId = nodeId,
    )
}

private val API_GITHUB_REPOS_PREFIX_REGEX =
    Regex("""^https?://api\.github\.com/repos/""", RegexOption.IGNORE_CASE)
private val GHES_API_V3_REPOS_PREFIX_REGEX =
    Regex("""^(https?://[^/?#]+)/api/v3/repos/""", RegexOption.IGNORE_CASE)
private val GITHUB_PULLS_PATH_REGEX =
    Regex("""/pulls/(\d+)(?=$|[/?#])""")
private val GITHUB_COMMITS_PATH_REGEX =
    Regex("""/commits/([0-9a-fA-F]{7,40})(?=$|[/?#])""")

private fun stripGitHubApiReposPrefix(url: String): String =
    API_GITHUB_REPOS_PREFIX_REGEX.find(url)?.let { match ->
        "https://github.com/" + url.substring(match.range.last + 1)
    } ?: GHES_API_V3_REPOS_PREFIX_REGEX.find(url)?.let { match ->
        "${match.groupValues[1]}/" + url.substring(match.range.last + 1)
    } ?: url

internal fun normalizeGitHubWebUrl(url: String): String {
    val web = stripGitHubApiReposPrefix(url)
    return web.replace(GITHUB_PULLS_PATH_REGEX, "/pull/$1")
}

internal fun normalizeGitHubCommitUrl(url: String): String {
    val web = stripGitHubApiReposPrefix(url)
    return web.replace(GITHUB_COMMITS_PATH_REGEX, "/commit/$1")
}

internal fun buildRepoIssuesSearchQuery(
    owner: String,
    repo: String,
    isPullRequest: Boolean? = null,
    state: String? = null,
    query: String = "",
    label: String? = null,
    author: String? = null,
): String {
    val repoQualifier = "repo:${owner.trim()}/${repo.trim()}"
    val cleanQuery = query.trim()
    val queryQualifiers = extractSearchQualifiers(cleanQuery)
    val parts = mutableListOf<String>()
    if (!queryQualifiers.any { it.equals(repoQualifier, ignoreCase = true) }) {
        parts.add(repoQualifier)
    }
    resolveTypeQualifier(isPullRequest, queryQualifiers)?.let(parts::add)
    resolveStateQualifier(state, queryQualifiers)?.let(parts::add)
    formatLabelQualifier(label)?.let(parts::add)
    val cleanAuthor = author?.trim()?.removePrefix("@").orEmpty()
    if (cleanAuthor.isNotEmpty()) {
        parts.add("author:$cleanAuthor")
    }
    if (cleanQuery.isNotEmpty()) {
        parts.add(cleanQuery)
    }
    return parts.joinToString(" ")
}

private val STATE_QUALIFIERS = setOf("is:open", "is:closed", "is:merged", "state:open", "state:closed")

private fun resolveTypeQualifier(
    isPullRequest: Boolean?,
    queryQualifiers: List<String>,
): String? {
    val hasTypeQualifier =
        queryQualifiers.any {
            it.equals("is:pr", ignoreCase = true) || it.equals("is:issue", ignoreCase = true)
        }
    return when {
        isPullRequest == null || hasTypeQualifier -> null
        isPullRequest -> "is:pr"
        else -> "is:issue"
    }
}

private fun resolveStateQualifier(
    state: String?,
    queryQualifiers: List<String>,
): String? {
    val normalizedState = state?.trim()?.lowercase()
    val isSupportedState = normalizedState == "open" || normalizedState == "closed"
    val hasStateQualifier = queryQualifiers.any { it.lowercase() in STATE_QUALIFIERS }
    return if (isSupportedState && !hasStateQualifier) "is:$normalizedState" else null
}

private fun formatLabelQualifier(label: String?): String? {
    val cleanLabel = label?.trim().orEmpty()
    if (cleanLabel.isEmpty()) return null
    val escaped = cleanLabel.replace("\"", "")
    return if (escaped.any { it.isWhitespace() }) """label:"$escaped"""" else "label:$escaped"
}

private fun extractSearchQualifiers(query: String): List<String> {
    if (query.isEmpty()) return emptyList()
    val tokens = mutableListOf<String>()
    val current = StringBuilder()
    var inQuotes = false
    for (ch in query) {
        when {
            ch == '"' -> {
                inQuotes = !inQuotes
                current.append(ch)
            }
            ch.isWhitespace() && !inQuotes -> {
                if (current.isNotEmpty()) {
                    tokens.add(current.toString())
                    current.clear()
                }
            }
            else -> current.append(ch)
        }
    }
    if (current.isNotEmpty()) {
        tokens.add(current.toString())
    }
    return tokens.filter { !it.startsWith('"') && !it.startsWith('-') && it.contains(':') }
}

// --- Phase 3 Mappers ---

internal fun GitHubCommitCommentDto.toCommitCommentItem(): CommitCommentItem =
    CommitCommentItem(
        id = id,
        authorLogin = user?.login.orEmpty(),
        authorAvatarUrl = user?.avatarUrl.orEmpty(),
        body = body,
        path = path?.takeIf { it.isNotBlank() },
        line = line ?: position,
        createdAt = createdAt.trim(),
    )

internal fun GitHubGistCommentDto.toGistCommentItem(): GistCommentItem =
    GistCommentItem(
        id = id,
        authorLogin = user?.login.orEmpty(),
        authorAvatarUrl = user?.avatarUrl.orEmpty(),
        body = body,
        createdAt = createdAt.trim(),
    )

internal fun GitHubOwnerDto.toUserSummary(): UserSummary =
    UserSummary(
        login = login,
        name = login,
        avatarUrl = avatarUrl,
        type = "User",
        bio = "",
    )

internal fun GitHubOrgTeamDto.toOrgTeamSummary(): OrgTeamSummary =
    OrgTeamSummary(
        id = id,
        name = name,
        slug = slug,
        description = description?.takeIf { it.isNotBlank() },
        membersCount = membersCount,
        reposCount = reposCount,
        privacy = privacy?.takeIf { it.isNotBlank() },
    )

internal fun GitHubContributorDto.toRepoContributor(): RepoContributor =
    RepoContributor(
        login = login,
        avatarUrl = avatarUrl,
        contributions = contributions,
        htmlUrl = htmlUrl,
    )

internal fun GitHubWorkflowArtifactDto.toWorkflowArtifact(): WorkflowArtifact =
    WorkflowArtifact(
        id = id,
        name = name,
        sizeInBytes = sizeInBytes,
        expired = expired,
        createdAt = createdAt.trim(),
        archiveDownloadUrl = archiveDownloadUrl,
    )

internal fun GitHubDependabotAlertDto.toSecurityAlertItem(): SecurityAlertItem {
    val severity =
        securityVulnerability?.severity?.takeIf { it.isNotBlank() }
            ?: securityAdvisory?.severity?.takeIf { it.isNotBlank() }
            ?: "unknown"
    val packageName = dependency?.pkg?.name?.takeIf { it.isNotBlank() } ?: "unknown"
    val summary = securityAdvisory?.summary?.takeIf { it.isNotBlank() } ?: "Security vulnerability"
    val vulnerableRange = securityVulnerability?.vulnerableVersionRange?.takeIf { it.isNotBlank() }
    val patchedVersion = securityVulnerability?.firstPatchedVersion?.identifier?.takeIf { it.isNotBlank() }
    return SecurityAlertItem(
        number = number,
        severity = severity,
        packageName = packageName,
        summary = summary,
        vulnerableRange = vulnerableRange,
        patchedVersion = patchedVersion,
        htmlUrl = htmlUrl,
        state = state.ifBlank { "open" },
    )
}

internal fun JsonObject.parseDiscussionCategoryNode(): DiscussionCategory? {
    val id = this["id"]?.jsonPrimitiveOrNull?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
    val name = this["name"]?.jsonPrimitiveOrNull?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
    return DiscussionCategory(
        id = id,
        name = name,
        slug = this["slug"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty(),
        emoji = this["emoji"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty(),
        description = this["description"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty(),
        isAnswerable = this["isAnswerable"]?.jsonPrimitiveOrNull?.booleanOrNull ?: false,
    )
}

internal fun JsonObject.parseDiscussionSummaryNode(): DiscussionSummary? {
    val id = this["id"]?.jsonPrimitiveOrNull?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
    val number = this["number"]?.jsonPrimitiveOrNull?.intOrNull ?: return null
    val title = this["title"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty()
    val authorObj = this["author"]?.jsonObjectOrNull
    val categoryObj = this["category"]?.jsonObjectOrNull
    val commentsObj = this["comments"]?.jsonObjectOrNull
    val rawCreatedAt = this["createdAt"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty()
    val rawUpdatedAt = this["updatedAt"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty()
    val isAnswered =
        this["isAnswered"]?.jsonPrimitiveOrNull?.booleanOrNull
            ?: (this["answer"] is JsonObject)
    return DiscussionSummary(
        id = id,
        number = number,
        title = title,
        authorLogin =
            authorObj
                ?.get("login")
                ?.jsonPrimitiveOrNull
                ?.contentOrNull
                .orEmpty(),
        authorAvatarUrl =
            authorObj
                ?.get("avatarUrl")
                ?.jsonPrimitiveOrNull
                ?.contentOrNull
                .orEmpty(),
        categoryName =
            categoryObj
                ?.get("name")
                ?.jsonPrimitiveOrNull
                ?.contentOrNull
                .orEmpty(),
        categoryEmoji =
            categoryObj
                ?.get("emoji")
                ?.jsonPrimitiveOrNull
                ?.contentOrNull
                .orEmpty(),
        createdAt = rawCreatedAt.trim(),
        updatedAt = rawUpdatedAt.trim(),
        commentsCount = commentsObj?.get("totalCount")?.jsonPrimitiveOrNull?.intOrNull ?: 0,
        upvoteCount = this["upvoteCount"]?.jsonPrimitiveOrNull?.intOrNull ?: 0,
        isAnswered = isAnswered,
    )
}

internal fun JsonObject.parseDiscussionCommentNode(): DiscussionComment? {
    val id = this["id"]?.jsonPrimitiveOrNull?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
    val authorObj = this["author"]?.jsonObjectOrNull
    val rawCreatedAt = this["createdAt"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty()
    val replyNodes =
        this["replies"]
            ?.jsonObjectOrNull
            ?.get("nodes")
            ?.jsonArrayOrNull
            .orEmpty()
    val replies =
        replyNodes.mapNotNull { el ->
            el.jsonObjectOrNull?.parseDiscussionCommentNode()
        }
    return DiscussionComment(
        id = id,
        databaseId = this["databaseId"]?.jsonPrimitiveOrNull?.longOrNull?.takeIf { it > 0L },
        authorLogin =
            authorObj
                ?.get("login")
                ?.jsonPrimitiveOrNull
                ?.contentOrNull
                .orEmpty(),
        authorAvatarUrl =
            authorObj
                ?.get("avatarUrl")
                ?.jsonPrimitiveOrNull
                ?.contentOrNull
                .orEmpty(),
        body = this["body"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty(),
        createdAt = rawCreatedAt.trim(),
        isAnswer = this["isAnswer"]?.jsonPrimitiveOrNull?.booleanOrNull ?: false,
        upvoteCount = this["upvoteCount"]?.jsonPrimitiveOrNull?.intOrNull ?: 0,
        replies = replies,
    )
}

internal fun JsonObject.parseDiscussionDetailNode(): DiscussionDetail? {
    val summary = parseDiscussionSummaryNode() ?: return null
    val body = this["body"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty()
    val htmlUrl = this["url"]?.jsonPrimitiveOrNull?.contentOrNull.orEmpty()
    val commentNodes =
        this["comments"]
            ?.jsonObjectOrNull
            ?.get("nodes")
            ?.jsonArrayOrNull
            .orEmpty()
    val comments =
        commentNodes.mapNotNull { el ->
            el.jsonObjectOrNull?.parseDiscussionCommentNode()
        }
    return DiscussionDetail(
        summary = summary,
        body = body,
        comments = comments,
        htmlUrl = htmlUrl,
    )
}

private const val BLAME_MIN_AGE = 1
private const val BLAME_MAX_AGE = 10
private const val BLAME_ABBREVIATED_SHA_LENGTH = 7

internal fun JsonObject.parseRepoFileBlameRanges(): List<BlameRange> {
    val rangesArray =
        this["data"]
            ?.jsonObjectOrNull
            ?.get("repository")
            ?.jsonObjectOrNull
            ?.get("object")
            ?.jsonObjectOrNull
            ?.get("blame")
            ?.jsonObjectOrNull
            ?.get("ranges")
            ?.jsonArrayOrNull
            ?: return emptyList()

    return rangesArray.mapNotNull { element -> element.jsonObjectOrNull?.parseBlameRangeNode() }
}

private fun JsonObject.parseBlameRangeNode(): BlameRange? {
    val startingLine = this["startingLine"]?.jsonPrimitiveOrNull?.contentOrNull?.toIntOrNull()
    val endingLine = this["endingLine"]?.jsonPrimitiveOrNull?.contentOrNull?.toIntOrNull()
    val commitObj = this["commit"]?.jsonObjectOrNull
    val commitSha =
        commitObj
            ?.get("oid")
            ?.jsonPrimitiveOrNull
            ?.contentOrNull
            ?.trim()
            .orEmpty()
    val invalidRange = startingLine == null || endingLine == null || startingLine <= 0 || endingLine < startingLine
    if (invalidRange || commitSha.isEmpty()) return null

    val age =
        (this["age"]?.jsonPrimitiveOrNull?.contentOrNull?.toIntOrNull() ?: BLAME_MIN_AGE)
            .coerceIn(BLAME_MIN_AGE, BLAME_MAX_AGE)
    val abbreviatedSha =
        commitObj?.stringField("abbreviatedOid")
            ?: commitSha.take(BLAME_ABBREVIATED_SHA_LENGTH)
    val authorObj = commitObj?.get("author")?.jsonObjectOrNull
    val authorUserObj = authorObj?.get("user")?.jsonObjectOrNull
    val authorName = authorUserObj?.stringField("login") ?: authorObj?.stringField("name").orEmpty()
    val authorAvatarUrl = authorUserObj?.stringField("avatarUrl") ?: authorObj?.stringField("avatarUrl").orEmpty()
    val parentCommitSha =
        commitObj
            ?.get("parents")
            ?.jsonObjectOrNull
            ?.get("nodes")
            ?.jsonArrayOrNull
            ?.firstOrNull()
            ?.jsonObjectOrNull
            ?.stringField("oid")

    return BlameRange(
        startingLine = startingLine,
        endingLine = endingLine,
        age = age,
        commitSha = commitSha,
        abbreviatedSha = abbreviatedSha,
        messageHeadline =
            commitObj
                ?.get("messageHeadline")
                ?.jsonPrimitiveOrNull
                ?.contentOrNull
                .orEmpty(),
        committedDate =
            commitObj
                ?.get("committedDate")
                ?.jsonPrimitiveOrNull
                ?.contentOrNull
                .orEmpty(),
        authorName = authorName,
        authorAvatarUrl = authorAvatarUrl,
        parentCommitSha = parentCommitSha,
    )
}

private fun JsonObject.stringField(key: String): String? =
    this[key]
        ?.jsonPrimitiveOrNull
        ?.contentOrNull
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
