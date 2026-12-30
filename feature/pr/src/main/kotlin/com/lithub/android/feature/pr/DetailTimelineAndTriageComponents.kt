package com.lithub.android.feature.pr

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubCommentEmptyCard
import com.lithub.android.core.designsystem.component.LitHubDestructiveConfirmDialog
import com.lithub.android.core.designsystem.component.LitHubPaginationEffect
import com.lithub.android.core.designsystem.component.LitHubPaginationState
import com.lithub.android.core.designsystem.component.LitHubSectionErrorRow
import com.lithub.android.core.designsystem.component.LitHubTriagePickerContent
import com.lithub.android.core.designsystem.component.LitHubTriagePickerSheet
import com.lithub.android.core.designsystem.component.LitHubZenDisclosureRow
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.litHubPaginationFooter
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.litHubAnimateItem
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.OrgTeamSummary
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.SimpleUser
import com.lithub.android.core.model.TimelineComment
import kotlinx.coroutines.flow.StateFlow
import com.lithub.android.core.designsystem.R as DesignSystemR

@Composable
internal fun DetailTimelineEffects(
    targetCommentId: Long?,
    timelinePartition: DetailTimelinePartition,
    comments: List<TimelineComment>,
    chrome: DetailScreenChromeState,
    pagination: LitHubPaginationState,
    onLoadNextTimelinePage: () -> Unit,
) {
    val loadingMoreTrailingCount = if (pagination.isLoadingMore || pagination.loadMoreError != null) 1 else 0
    val useTimelineBranch = timelinePartition.displayEvents.isNotEmpty()
    val targetOffsetFromEnd =
        remember(
            targetCommentId,
            timelinePartition,
            comments,
            useTimelineBranch,
            chrome.timelineEventsExpanded,
            loadingMoreTrailingCount,
        ) {
            calculateTargetCommentOffsetFromEnd(
                targetCommentId = targetCommentId,
                partition = timelinePartition,
                comments = comments,
                useTimelineBranch = useTimelineBranch,
                timelineEventsExpanded = chrome.timelineEventsExpanded,
                loadingMoreTrailingCount = loadingMoreTrailingCount,
            )
        }
    DetailCommentDeepLinkEffect(
        targetCommentId = targetCommentId,
        targetOffsetFromEnd = targetOffsetFromEnd,
        hasScrolledToTargetComment = chrome.hasScrolledToTargetComment,
        listState = chrome.listState,
        onMarkScrolled = { chrome.hasScrolledToTargetComment = true },
        onHighlightedCommentChange = { chrome.highlightedCommentId = it },
        getHighlightedCommentId = { chrome.highlightedCommentId },
    )
    LitHubPaginationEffect(
        listState = chrome.listState,
        itemCount = if (useTimelineBranch) timelinePartition.displayEvents.size else comments.size,
        state = pagination,
        onLoadMore = onLoadNextTimelinePage,
        prefetchDistance = 5,
    )
}

internal data class DetailTimelineKeys(
    val primaryEventPrefix: String,
    val lowSignalToggleKey: String,
    val lowSignalEventPrefix: String,
    val extraCommentPrefix: String,
    val loadingMoreKey: String,
    val timelineErrorKey: String,
    val emptyCommentsKey: String,
    val commentContentType: String,
    val eventContentType: String,
    val loadingContentType: String,
    val errorContentType: String,
    val emptyCommentsContentType: Any? = null,
    val commentHighlightLabel: String,
)

internal val IssueDetailTimelineKeys =
    DetailTimelineKeys(
        primaryEventPrefix = "issue-timeline",
        lowSignalToggleKey = "issue-low-signal-events-toggle",
        lowSignalEventPrefix = "issue-timeline-low",
        extraCommentPrefix = "issue-extra-comment",
        loadingMoreKey = "issue-timeline-loading-more",
        timelineErrorKey = "issue-timeline-error",
        emptyCommentsKey = "issue-no-comments",
        commentContentType = "issue_comment",
        eventContentType = "issue_timeline_event",
        loadingContentType = "issue_timeline_loading",
        errorContentType = "issue_timeline_error",
        emptyCommentsContentType = null,
        commentHighlightLabel = "issueCommentHighlight",
    )

internal val PrDetailTimelineKeys =
    DetailTimelineKeys(
        primaryEventPrefix = "timeline",
        lowSignalToggleKey = "pr-low-signal-events-toggle",
        lowSignalEventPrefix = "timeline-low",
        extraCommentPrefix = "extra-comment",
        loadingMoreKey = "pr-timeline-loading-more",
        timelineErrorKey = "pr-timeline-error",
        emptyCommentsKey = "pr-no-comments",
        commentContentType = "timeline-comment",
        eventContentType = "timeline-event",
        loadingContentType = "timeline-loading",
        errorContentType = "timeline-error",
        emptyCommentsContentType = "comments-empty",
        commentHighlightLabel = "prCommentHighlight",
    )

@Immutable
internal data class DetailTimelineThreadContext(
    val partition: DetailTimelinePartition,
    val comments: List<TimelineComment>,
    val threadAuthor: String,
    val currentUserLogin: String?,
    val currentRepoFullName: String,
    val urls: DetailThreadUrls,
)

@Immutable
internal data class DetailTimelineOptions(
    val isPullRequest: Boolean,
    val fallbackCloseReason: String? = null,
    val showPendingSyncBadge: Boolean = false,
    val codeSnippetContent: (@Composable (String) -> Unit)? = null,
)

@Immutable
internal data class DetailTimelineDisplayState(
    val highlightedCommentId: Long?,
    val timelineEventsExpanded: Boolean,
    val pagination: LitHubPaginationState,
    val timelineError: GitHubError? = null,
    val keys: DetailTimelineKeys,
    val options: DetailTimelineOptions,
)

@Immutable
internal data class DetailCommentCallbacks(
    val onToggleReaction: (TimelineComment, String) -> Unit,
    val onToggleTaskCheckbox: ((TimelineComment, Int, Boolean) -> Unit)? = null,
    val onReplyClick: (String) -> Unit,
    val onQuoteReplyClick: (String) -> Unit,
    val onEditClick: (TimelineComment) -> Unit,
    val onDeleteClick: (TimelineComment) -> Unit,
    val onMinimizeClick: (TimelineComment) -> Unit = {},
    val onUnminimizeClick: (TimelineComment) -> Unit = {},
)

@Immutable
internal data class DetailTimelineCallbacks(
    val onTimelineEventsExpandedChange: (Boolean) -> Unit,
    val onLoadNextTimelinePage: () -> Unit,
    val onRetryTimeline: () -> Unit = {},
    val onEmptyCommentsClick: () -> Unit,
    val onUserClick: (String) -> Unit,
    val onOpenUrl: (String) -> Unit,
)

internal fun LazyListScope.detailTimelineItems(
    thread: DetailTimelineThreadContext,
    display: DetailTimelineDisplayState,
    commentCallbacks: DetailCommentCallbacks,
    timelineCallbacks: DetailTimelineCallbacks,
) {
    if (thread.partition.displayEvents.isNotEmpty()) {
        detailTimelineEventItems(
            thread = thread,
            display = display,
            commentCallbacks = commentCallbacks,
            timelineCallbacks = timelineCallbacks,
        )
    } else {
        detailTimelineFallbackItems(
            thread = thread,
            display = display,
            commentCallbacks = commentCallbacks,
            timelineCallbacks = timelineCallbacks,
        )
    }
}

@Composable
private fun DetailTimelineCommentRow(
    comment: TimelineComment,
    index: Int,
    thread: DetailTimelineThreadContext,
    display: DetailTimelineDisplayState,
    commentCallbacks: DetailCommentCallbacks,
    timelineCallbacks: DetailTimelineCallbacks,
) {
    val canEditOrDelete =
        comment.databaseId > 0L &&
            comment.authorLogin.equals(thread.currentUserLogin, ignoreCase = true)
    val slabColor =
        if (index % 2 == 0) {
            LitHubTheme.extendedColors.codeWell
        } else {
            MaterialTheme.colorScheme.background
        }
    DetailCommentCard(
        comment = comment,
        threadAuthor = thread.threadAuthor,
        canEditOrDelete = canEditOrDelete,
        baseRawImageUrl = thread.urls.baseRawImageUrl,
        baseWebUrl = thread.urls.baseWebUrl,
        pageWebUrl = thread.urls.pageWebUrl,
        highlightLabel = display.keys.commentHighlightLabel,
        surfaceColor = slabColor,
        isHighlighted =
            display.highlightedCommentId != null &&
                (
                    comment.databaseId == display.highlightedCommentId ||
                        comment.id == display.highlightedCommentId.toString()
                ),
        showPendingSyncBadge = display.options.showPendingSyncBadge,
        onUserClick = timelineCallbacks.onUserClick,
        onOpenUrl = timelineCallbacks.onOpenUrl,
        onReplyClick = { commentCallbacks.onReplyClick(comment.authorLogin) },
        onQuoteReplyClick = { commentCallbacks.onQuoteReplyClick(comment.body) },
        onEditClick = { commentCallbacks.onEditClick(comment) },
        onDeleteClick = { commentCallbacks.onDeleteClick(comment) },
        onMinimizeClick = { commentCallbacks.onMinimizeClick(comment) },
        onUnminimizeClick = { commentCallbacks.onUnminimizeClick(comment) },
        onToggleReaction = { apiContent -> commentCallbacks.onToggleReaction(comment, apiContent) },
        onTaskCheckboxToggle =
            if (canEditOrDelete && commentCallbacks.onToggleTaskCheckbox != null) {
                { checkboxIndex, checked ->
                    commentCallbacks.onToggleTaskCheckbox.invoke(comment, checkboxIndex, checked)
                }
            } else {
                null
            },
        codeSnippetContent = display.options.codeSnippetContent,
    )
}

private fun LazyListScope.detailTimelineEventItems(
    thread: DetailTimelineThreadContext,
    display: DetailTimelineDisplayState,
    commentCallbacks: DetailCommentCallbacks,
    timelineCallbacks: DetailTimelineCallbacks,
) {
    val partition = thread.partition
    val keys = display.keys
    val pagination = display.pagination

    detailPrimaryTimelineEventItems(
        thread = thread,
        display = display,
        commentCallbacks = commentCallbacks,
        timelineCallbacks = timelineCallbacks,
    )

    if (partition.lowSignalEvents.isNotEmpty()) {
        detailLowSignalTimelineItems(
            thread = thread,
            display = display,
            timelineCallbacks = timelineCallbacks,
        )
    }

    if (partition.unmatchedComments.isNotEmpty()) {
        itemsIndexed(
            items = partition.unmatchedComments,
            key = { _, item -> "${keys.extraCommentPrefix}-${item.id}" },
            contentType = { _, _ -> keys.commentContentType },
        ) { index, comment ->
            DetailTimelineCommentRow(
                comment = comment,
                index = index,
                thread = thread,
                display = display,
                commentCallbacks = commentCallbacks,
                timelineCallbacks = timelineCallbacks,
            )
        }
    }

    litHubPaginationFooter(
        state = pagination,
        onRetry = timelineCallbacks.onLoadNextTimelinePage,
        key = keys.loadingMoreKey,
        contentType = if (pagination.isLoadingMore) keys.loadingContentType else keys.errorContentType,
    )
}

private fun LazyListScope.detailPrimaryTimelineEventItems(
    thread: DetailTimelineThreadContext,
    display: DetailTimelineDisplayState,
    commentCallbacks: DetailCommentCallbacks,
    timelineCallbacks: DetailTimelineCallbacks,
) {
    val partition = thread.partition
    val keys = display.keys
    val options = display.options
    val latestClosedEventId =
        options.fallbackCloseReason?.let {
            partition.displayEvents.lastOrNull { it.eventType.equals("closed", ignoreCase = true) }?.id
        }

    itemsIndexed(
        items = partition.primaryEvents,
        key = { index, event -> "${keys.primaryEventPrefix}-${event.id.ifBlank { "event" }}-$index" },
        contentType = { _, event ->
            if (event.eventType.equals("commented", ignoreCase = true)) {
                keys.commentContentType
            } else {
                keys.eventContentType
            }
        },
    ) { eventIndex, event ->
        if (event.eventType.equals("commented", ignoreCase = true)) {
            val matchedComment = partition.commentsById[event.id] ?: partition.commentsByDbId[event.id]
            DetailTimelineCommentRow(
                comment = matchedComment ?: event.toTimelineComment(),
                index = eventIndex,
                thread = thread,
                display = display,
                commentCallbacks = commentCallbacks,
                timelineCallbacks = timelineCallbacks,
            )
        } else {
            PrTimelineEventRow(
                event = event,
                baseRawImageUrl = thread.urls.baseRawImageUrl,
                baseWebUrl = thread.urls.baseWebUrl,
                pageWebUrl = thread.urls.pageWebUrl,
                currentRepoFullName = thread.currentRepoFullName,
                onUserClick = timelineCallbacks.onUserClick,
                onOpenUrl = timelineCallbacks.onOpenUrl,
                isPullRequest = options.isPullRequest,
                fallbackCloseReason = if (event.id == latestClosedEventId) options.fallbackCloseReason else null,
                isHighlighted = event.matchesReviewedTarget(display.highlightedCommentId),
                modifier = litHubAnimateItem(),
            )
        }
    }
}

private fun LazyListScope.detailLowSignalTimelineItems(
    thread: DetailTimelineThreadContext,
    display: DetailTimelineDisplayState,
    timelineCallbacks: DetailTimelineCallbacks,
) {
    val lowSignalEvents = thread.partition.lowSignalEvents
    val keys = display.keys
    item(key = keys.lowSignalToggleKey) {
        val count = lowSignalEvents.size
        LitHubZenDisclosureRow(
            label =
                stringResource(
                    if (count == 1) R.string.pr_timeline_event_one else R.string.pr_timeline_event_many,
                    count,
                ),
            expanded = display.timelineEventsExpanded,
            onToggle = {
                val nextExpanded = !display.timelineEventsExpanded
                timelineCallbacks.onTimelineEventsExpandedChange(nextExpanded)
                val pagination = display.pagination
                val canLoadNextPage =
                    pagination.hasMore && !pagination.isLoadingMore && pagination.loadMoreError == null
                if (nextExpanded && canLoadNextPage) {
                    timelineCallbacks.onLoadNextTimelinePage()
                }
            },
        )
    }
    if (display.timelineEventsExpanded) {
        itemsIndexed(
            items = lowSignalEvents,
            key = { index, event -> "${keys.lowSignalEventPrefix}-${event.id.ifBlank { "event" }}-$index" },
            contentType = { _, _ -> keys.eventContentType },
        ) { _, event ->
            PrTimelineEventRow(
                event = event,
                baseRawImageUrl = thread.urls.baseRawImageUrl,
                baseWebUrl = thread.urls.baseWebUrl,
                pageWebUrl = thread.urls.pageWebUrl,
                currentRepoFullName = thread.currentRepoFullName,
                onUserClick = timelineCallbacks.onUserClick,
                onOpenUrl = timelineCallbacks.onOpenUrl,
                isPullRequest = display.options.isPullRequest,
                modifier = litHubAnimateItem(),
            )
        }
    }
}

private fun LazyListScope.detailTimelineFallbackItems(
    thread: DetailTimelineThreadContext,
    display: DetailTimelineDisplayState,
    commentCallbacks: DetailCommentCallbacks,
    timelineCallbacks: DetailTimelineCallbacks,
) {
    val keys = display.keys
    if (display.timelineError != null) {
        item(key = keys.timelineErrorKey, contentType = keys.errorContentType) {
            LitHubSectionErrorRow(
                title = stringResource(R.string.pr_unable_load_timeline),
                message = display.timelineError.asString(),
                onRetry = timelineCallbacks.onRetryTimeline,
                retryLabel = stringResource(R.string.pr_action_retry),
            )
        }
    }
    if (thread.comments.isNotEmpty()) {
        itemsIndexed(
            items = thread.comments,
            key = { _, item -> item.id },
            contentType = { _, _ -> keys.commentContentType },
        ) { index, comment ->
            DetailTimelineCommentRow(
                comment = comment,
                index = index,
                thread = thread,
                display = display,
                commentCallbacks = commentCallbacks,
                timelineCallbacks = timelineCallbacks,
            )
        }
    } else if (display.timelineError == null) {
        item(key = keys.emptyCommentsKey, contentType = keys.emptyCommentsContentType) {
            LitHubCommentEmptyCard(
                title = stringResource(R.string.pr_no_comments),
                subtitle = null,
                onClick = timelineCallbacks.onEmptyCommentsClick,
            )
        }
    }
}

@Composable
internal fun DetailTriageAndCommentSheets(
    activeTriagePicker: TriagePickerKind?,
    isLoadingTriageOptions: Boolean,
    isSavingTriage: Boolean,
    triageLoadError: GitHubError?,
    availableLabels: List<RepoLabel>,
    selectedLabels: Set<String>,
    availableUsers: List<SimpleUser>,
    selectedUsers: Set<String>,
    availableTeams: List<OrgTeamSummary> = emptyList(),
    selectedTeams: Set<String> = emptySet(),
    availableMilestones: List<RepoMilestone>,
    selectedMilestoneNumber: Int?,
    onToggleLabel: (String) -> Unit,
    onToggleUser: (String) -> Unit,
    onToggleTeam: (String) -> Unit = {},
    onSelectMilestone: (Int?) -> Unit,
    onRetryTriageLoad: () -> Unit,
    onSaveTriageSelection: () -> Unit,
    onDismissTriagePicker: () -> Unit,
    editingCommentId: Long?,
    editCommentDraftFlow: StateFlow<String>,
    isSavingCommentEdit: Boolean,
    hasUnsavedCommentEditFlow: StateFlow<Boolean>,
    showEditCommentDiscardDialog: Boolean,
    onEditCommentDraftChange: (String) -> Unit,
    onRequestDismissEditComment: () -> Unit,
    onKeepEditingComment: () -> Unit,
    onConfirmDiscardEditComment: () -> Unit,
    onSaveCommentEdit: () -> Unit,
    deletingCommentId: Long?,
    isDeletingComment: Boolean,
    onDismissDeleteComment: () -> Unit,
    onConfirmDeleteComment: () -> Unit,
    isLockDialogOpen: Boolean,
    isUpdatingLock: Boolean,
    onDismissLockDialog: () -> Unit,
    onConfirmLock: (String?) -> Unit,
    minimizingCommentNodeId: String? = null,
    isMinimizingComment: Boolean = false,
    onDismissMinimizeComment: () -> Unit = {},
    onConfirmMinimizeComment: (String) -> Unit = {},
    composerExtras: DetailComposerExtras = DetailComposerExtras(),
) {
    activeTriagePicker?.let { pickerKind ->
        DetailTriagePickerHost(
            pickerKind = pickerKind,
            isLoadingTriageOptions = isLoadingTriageOptions,
            isSavingTriage = isSavingTriage,
            triageLoadError = triageLoadError,
            availableLabels = availableLabels,
            selectedLabels = selectedLabels,
            availableUsers = availableUsers,
            selectedUsers = selectedUsers,
            availableTeams = availableTeams,
            selectedTeams = selectedTeams,
            availableMilestones = availableMilestones,
            selectedMilestoneNumber = selectedMilestoneNumber,
            onToggleLabel = onToggleLabel,
            onToggleUser = onToggleUser,
            onToggleTeam = onToggleTeam,
            onSelectMilestone = onSelectMilestone,
            onRetryTriageLoad = onRetryTriageLoad,
            onSaveTriageSelection = onSaveTriageSelection,
            onDismissTriagePicker = onDismissTriagePicker,
        )
    }

    if (editingCommentId != null) {
        DetailEditCommentSheetHost(
            editCommentDraftFlow = editCommentDraftFlow,
            isSavingCommentEdit = isSavingCommentEdit,
            hasUnsavedCommentEditFlow = hasUnsavedCommentEditFlow,
            showEditCommentDiscardDialog = showEditCommentDiscardDialog,
            onEditCommentDraftChange = onEditCommentDraftChange,
            onRequestDismissEditComment = onRequestDismissEditComment,
            onKeepEditingComment = onKeepEditingComment,
            onConfirmDiscardEditComment = onConfirmDiscardEditComment,
            onSaveCommentEdit = onSaveCommentEdit,
            composerExtras = composerExtras,
        )
    }

    DetailCommentDialogsHost(
        deletingCommentId = deletingCommentId,
        isDeletingComment = isDeletingComment,
        onDismissDeleteComment = onDismissDeleteComment,
        onConfirmDeleteComment = onConfirmDeleteComment,
        isLockDialogOpen = isLockDialogOpen,
        isUpdatingLock = isUpdatingLock,
        onDismissLockDialog = onDismissLockDialog,
        onConfirmLock = onConfirmLock,
        minimizingCommentNodeId = minimizingCommentNodeId,
        isMinimizingComment = isMinimizingComment,
        onDismissMinimizeComment = onDismissMinimizeComment,
        onConfirmMinimizeComment = onConfirmMinimizeComment,
    )
}

@Composable
private fun DetailCommentDialogsHost(
    deletingCommentId: Long?,
    isDeletingComment: Boolean,
    onDismissDeleteComment: () -> Unit,
    onConfirmDeleteComment: () -> Unit,
    isLockDialogOpen: Boolean,
    isUpdatingLock: Boolean,
    onDismissLockDialog: () -> Unit,
    onConfirmLock: (String?) -> Unit,
    minimizingCommentNodeId: String?,
    isMinimizingComment: Boolean,
    onDismissMinimizeComment: () -> Unit,
    onConfirmMinimizeComment: (String) -> Unit,
) {
    if (deletingCommentId != null) {
        LitHubDestructiveConfirmDialog(
            title = stringResource(R.string.pr_delete_comment_title),
            message = stringResource(R.string.pr_delete_comment_body),
            confirmLabel = stringResource(R.string.pr_action_delete),
            dismissLabel = stringResource(R.string.pr_action_cancel),
            isLoading = isDeletingComment,
            onConfirm = onConfirmDeleteComment,
            onDismiss = onDismissDeleteComment,
        )
    }

    if (isLockDialogOpen) {
        LockConversationDialog(
            isSubmitting = isUpdatingLock,
            onDismiss = onDismissLockDialog,
            onConfirm = onConfirmLock,
        )
    }

    if (minimizingCommentNodeId != null) {
        MinimizeCommentDialog(
            isSubmitting = isMinimizingComment,
            onDismiss = onDismissMinimizeComment,
            onConfirm = onConfirmMinimizeComment,
        )
    }
}

@Composable
private fun DetailEditCommentSheetHost(
    editCommentDraftFlow: StateFlow<String>,
    isSavingCommentEdit: Boolean,
    hasUnsavedCommentEditFlow: StateFlow<Boolean>,
    showEditCommentDiscardDialog: Boolean,
    onEditCommentDraftChange: (String) -> Unit,
    onRequestDismissEditComment: () -> Unit,
    onKeepEditingComment: () -> Unit,
    onConfirmDiscardEditComment: () -> Unit,
    onSaveCommentEdit: () -> Unit,
    composerExtras: DetailComposerExtras,
) {
    val bodyDraft by editCommentDraftFlow.collectAsStateWithLifecycle()
    val hasUnsavedChanges by hasUnsavedCommentEditFlow.collectAsStateWithLifecycle()
    EditCommentBottomSheet(
        bodyDraft = bodyDraft,
        isSaving = isSavingCommentEdit,
        hasUnsavedChanges = hasUnsavedChanges,
        showDiscardDialog = showEditCommentDiscardDialog,
        onBodyChange = onEditCommentDraftChange,
        onDismiss = onRequestDismissEditComment,
        onKeepEditing = onKeepEditingComment,
        onConfirmDiscard = onConfirmDiscardEditComment,
        onSave = onSaveCommentEdit,
        savedReplies = composerExtras.savedReplies,
        onOpenSavedRepliesSettings = composerExtras.onOpenSavedRepliesSettings,
        suggestions = composerExtras.autocomplete.suggestions,
        isLoadingSuggestions = composerExtras.autocomplete.isLoading,
        onTriggerChanged = composerExtras.onTriggerChanged,
        baseWebUrl = composerExtras.links.baseWebUrl,
        onOpenUrl = composerExtras.links.onOpenUrl,
        onUserClick = composerExtras.links.onUserClick,
    )
}

@Composable
private fun DetailTriagePickerHost(
    pickerKind: TriagePickerKind,
    isLoadingTriageOptions: Boolean,
    isSavingTriage: Boolean,
    triageLoadError: GitHubError?,
    availableLabels: List<RepoLabel>,
    selectedLabels: Set<String>,
    availableUsers: List<SimpleUser>,
    selectedUsers: Set<String>,
    availableTeams: List<OrgTeamSummary>,
    selectedTeams: Set<String>,
    availableMilestones: List<RepoMilestone>,
    selectedMilestoneNumber: Int?,
    onToggleLabel: (String) -> Unit,
    onToggleUser: (String) -> Unit,
    onToggleTeam: (String) -> Unit,
    onSelectMilestone: (Int?) -> Unit,
    onRetryTriageLoad: () -> Unit,
    onSaveTriageSelection: () -> Unit,
    onDismissTriagePicker: () -> Unit,
) {
    val pickerTitle =
        when (pickerKind) {
            TriagePickerKind.LABELS -> stringResource(DesignSystemR.string.designsystem_triage_title_labels)
            TriagePickerKind.ASSIGNEES -> stringResource(DesignSystemR.string.designsystem_triage_title_assignees)
            TriagePickerKind.REVIEWERS -> stringResource(DesignSystemR.string.designsystem_triage_title_reviewers)
            TriagePickerKind.MILESTONE -> stringResource(DesignSystemR.string.designsystem_triage_title_milestone)
        }
    val pickerContent =
        when (pickerKind) {
            TriagePickerKind.LABELS ->
                LitHubTriagePickerContent.Labels(availableLabels, selectedLabels, onToggleLabel)
            TriagePickerKind.ASSIGNEES ->
                LitHubTriagePickerContent.Users(availableUsers, selectedUsers, onToggleUser)
            TriagePickerKind.REVIEWERS ->
                LitHubTriagePickerContent.Users(
                    availableUsers = availableUsers,
                    selectedUsers = selectedUsers,
                    onToggleUser = onToggleUser,
                    availableTeams = availableTeams,
                    selectedTeams = selectedTeams,
                    onToggleTeam = onToggleTeam,
                    showTeamSections = true,
                )
            TriagePickerKind.MILESTONE ->
                LitHubTriagePickerContent.Milestones(
                    availableMilestones,
                    selectedMilestoneNumber,
                    onSelectMilestone,
                )
        }
    LitHubTriagePickerSheet(
        title = pickerTitle,
        primaryActionLabel = stringResource(DesignSystemR.string.designsystem_triage_action_save),
        content = pickerContent,
        isLoading = isLoadingTriageOptions,
        errorMessage = triageLoadError,
        onRetry = onRetryTriageLoad,
        onPrimaryAction = onSaveTriageSelection,
        onDismiss = onDismissTriagePicker,
        primaryActionEnabled = !isLoadingTriageOptions && !isSavingTriage,
        isPrimaryActionLoading = isSavingTriage,
    )
}
