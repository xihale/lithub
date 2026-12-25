package com.lithub.android.feature.pr

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.ComposerTriggerToken
import com.lithub.android.core.designsystem.component.LitHubCommentEmptyCard
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubSectionErrorRow
import com.lithub.android.core.designsystem.component.LitHubZenDisclosureRow
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.ComposerSuggestion
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.SimpleUser
import com.lithub.android.core.model.TimelineComment
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
internal fun DetailTimelineEffects(
    targetCommentId: Long?,
    timelinePartition: DetailTimelinePartition,
    comments: List<TimelineComment>,
    timelineEventsExpanded: Boolean,
    hasScrolledToTargetComment: Boolean,
    listState: LazyListState,
    timelineHasMore: Boolean,
    isLoadingMoreTimeline: Boolean,
    isLoadingTimeline: Boolean,
    timelineLoadMoreError: GitHubError? = null,
    onMarkScrolled: () -> Unit,
    onHighlightedCommentChange: (Long?) -> Unit,
    getHighlightedCommentId: () -> Long?,
    onLoadNextTimelinePage: () -> Unit,
) {
    val loadingMoreTrailingCount = if (isLoadingMoreTimeline || timelineLoadMoreError != null) 1 else 0
    val useTimelineBranch = timelinePartition.displayEvents.isNotEmpty()
    val targetOffsetFromEnd = remember(
        targetCommentId,
        timelinePartition,
        comments,
        useTimelineBranch,
        timelineEventsExpanded,
        loadingMoreTrailingCount,
    ) {
        calculateTargetCommentOffsetFromEnd(
            targetCommentId = targetCommentId,
            partition = timelinePartition,
            comments = comments,
            useTimelineBranch = useTimelineBranch,
            timelineEventsExpanded = timelineEventsExpanded,
            loadingMoreTrailingCount = loadingMoreTrailingCount,
        )
    }
    DetailCommentDeepLinkEffect(
        targetCommentId = targetCommentId,
        targetOffsetFromEnd = targetOffsetFromEnd,
        hasScrolledToTargetComment = hasScrolledToTargetComment,
        listState = listState,
        onMarkScrolled = onMarkScrolled,
        onHighlightedCommentChange = onHighlightedCommentChange,
        getHighlightedCommentId = getHighlightedCommentId,
    )
    LaunchedEffect(
        listState,
        timelineHasMore,
        isLoadingMoreTimeline,
        isLoadingTimeline,
        timelineLoadMoreError,
    ) {
        if (!timelineHasMore || isLoadingMoreTimeline || isLoadingTimeline || timelineLoadMoreError != null) {
            return@LaunchedEffect
        }
        snapshotFlow {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val lastVisibleIndex = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            totalItems > 0 && lastVisibleIndex >= (totalItems - 5).coerceAtLeast(0)
        }
            .distinctUntilChanged()
            .collect { nearEnd ->
                if (nearEnd) {
                    onLoadNextTimelinePage()
                }
            }
    }
}

internal data class DetailTimelineKeys(
    val primaryEventPrefix: String,
    val lowSignalToggleKey: String,
    val lowSignalEventPrefix: String,
    val extraCommentPrefix: String,
    val loadingMoreKey: String,
    val timelineErrorKey: String,
    val loadMoreErrorKey: String,
    val emptyCommentsKey: String,
    val commentContentType: String,
    val eventContentType: String,
    val loadingContentType: String,
    val errorContentType: String,
    val emptyCommentsContentType: Any? = null,
    val commentStateKeyPrefix: String,
    val commentHighlightLabel: String,
)

internal val IssueDetailTimelineKeys = DetailTimelineKeys(
    primaryEventPrefix = "issue-timeline",
    lowSignalToggleKey = "issue-low-signal-events-toggle",
    lowSignalEventPrefix = "issue-timeline-low",
    extraCommentPrefix = "issue-extra-comment",
    loadingMoreKey = "issue-timeline-loading-more",
    timelineErrorKey = "issue-timeline-error",
    loadMoreErrorKey = "issue-timeline-load-more-error",
    emptyCommentsKey = "issue-no-comments",
    commentContentType = "issue_comment",
    eventContentType = "issue_timeline_event",
    loadingContentType = "issue_timeline_loading",
    errorContentType = "issue_timeline_error",
    emptyCommentsContentType = null,
    commentStateKeyPrefix = "issue-comment",
    commentHighlightLabel = "issueCommentHighlight",
)

internal val PrDetailTimelineKeys = DetailTimelineKeys(
    primaryEventPrefix = "timeline",
    lowSignalToggleKey = "pr-low-signal-events-toggle",
    lowSignalEventPrefix = "timeline-low",
    extraCommentPrefix = "extra-comment",
    loadingMoreKey = "pr-timeline-loading-more",
    timelineErrorKey = "pr-timeline-error",
    loadMoreErrorKey = "pr-timeline-load-more-error",
    emptyCommentsKey = "pr-no-comments",
    commentContentType = "timeline-comment",
    eventContentType = "timeline-event",
    loadingContentType = "timeline-loading",
    errorContentType = "timeline-error",
    emptyCommentsContentType = "comments-empty",
    commentStateKeyPrefix = "pr-comment",
    commentHighlightLabel = "prCommentHighlight",
)

internal fun LazyListScope.detailTimelineItems(
    partition: DetailTimelinePartition,
    comments: List<TimelineComment>,
    threadAuthor: String,
    currentUserLogin: String?,
    currentRepoFullName: String,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    highlightedCommentId: Long?,
    timelineEventsExpanded: Boolean,
    timelineHasMore: Boolean,
    isLoadingMoreTimeline: Boolean,
    timelineError: GitHubError? = null,
    timelineLoadMoreError: GitHubError? = null,
    keys: DetailTimelineKeys,
    isPullRequest: Boolean,
    fallbackCloseReason: String? = null,
    showPendingSyncBadge: Boolean = false,
    codeSnippetContent: (@Composable (String) -> Unit)? = null,
    onTimelineEventsExpandedChange: (Boolean) -> Unit,
    onLoadNextTimelinePage: () -> Unit,
    onRetryTimeline: () -> Unit = {},
    onToggleCommentReaction: (TimelineComment, String) -> Unit,
    onToggleCommentTaskCheckbox: ((TimelineComment, Int, Boolean) -> Unit)? = null,
    onReplyClick: (String) -> Unit,
    onQuoteReplyClick: (String) -> Unit,
    onEditCommentClick: (TimelineComment) -> Unit,
    onDeleteCommentClick: (TimelineComment) -> Unit,
    onEmptyCommentsClick: () -> Unit,
    onUserClick: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val displayEvents = partition.displayEvents

    @Composable
    fun CommentRow(comment: TimelineComment, index: Int) {
        val canEditOrDelete = comment.databaseId > 0L &&
            comment.authorLogin.equals(currentUserLogin, ignoreCase = true)
        val slabColor = if (index % 2 == 0) {
            LitHubTheme.extendedColors.codeWell
        } else {
            MaterialTheme.colorScheme.background
        }
        DetailCommentCard(
            comment = comment,
            threadAuthor = threadAuthor,
            canEditOrDelete = canEditOrDelete,
            baseRawImageUrl = baseRawImageUrl,
            baseWebUrl = baseWebUrl,
            stateKeyPrefix = keys.commentStateKeyPrefix,
            highlightLabel = keys.commentHighlightLabel,
            surfaceColor = slabColor,
            isHighlighted = highlightedCommentId != null &&
                (
                    comment.databaseId == highlightedCommentId ||
                        comment.id == highlightedCommentId.toString()
                    ),
            showPendingSyncBadge = showPendingSyncBadge,
            onUserClick = onUserClick,
            onOpenUrl = onOpenUrl,
            onReplyClick = { onReplyClick(comment.authorLogin) },
            onQuoteReplyClick = { onQuoteReplyClick(comment.body) },
            onEditClick = { onEditCommentClick(comment) },
            onDeleteClick = { onDeleteCommentClick(comment) },
            onToggleReaction = { apiContent -> onToggleCommentReaction(comment, apiContent) },
            onTaskCheckboxToggle = if (canEditOrDelete && onToggleCommentTaskCheckbox != null) {
                { checkboxIndex, checked -> onToggleCommentTaskCheckbox(comment, checkboxIndex, checked) }
            } else {
                null
            },
            codeSnippetContent = codeSnippetContent,
        )
    }
    if (displayEvents.isNotEmpty()) {
        val latestClosedEventId = if (fallbackCloseReason != null) {
            displayEvents.lastOrNull { it.eventType.equals("closed", ignoreCase = true) }?.id
        } else {
            null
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
                val matchedComment = partition.commentsById[event.id]
                    ?: partition.commentsByDbId[event.id]
                val effectiveComment = matchedComment ?: TimelineComment(
                    id = event.id,
                    authorLogin = event.actorLogin,
                    body = event.body,
                    createdAtRelative = event.createdAt,
                    authorAvatarUrl = event.actorAvatarUrl,
                    databaseId = event.id.toLongOrNull() ?: 0L,
                )
                CommentRow(comment = effectiveComment, index = eventIndex)
            } else {
                PrTimelineEventRow(
                    event = event,
                    baseRawImageUrl = baseRawImageUrl,
                    baseWebUrl = baseWebUrl,
                    currentRepoFullName = currentRepoFullName,
                    onUserClick = onUserClick,
                    onOpenUrl = onOpenUrl,
                    isPullRequest = isPullRequest,
                    fallbackCloseReason = if (event.id == latestClosedEventId) fallbackCloseReason else null,
                    modifier = Modifier.animateItem(),
                )
            }
        }

        if (partition.lowSignalEvents.isNotEmpty()) {
            item(key = keys.lowSignalToggleKey) {
                val count = partition.lowSignalEvents.size
                LitHubZenDisclosureRow(
                    label = stringResource(
                        if (count == 1) R.string.pr_timeline_event_one else R.string.pr_timeline_event_many,
                        count,
                    ),
                    expanded = timelineEventsExpanded,
                    onToggle = {
                        val nextExpanded = !timelineEventsExpanded
                        onTimelineEventsExpandedChange(nextExpanded)
                        if (nextExpanded &&
                            timelineHasMore &&
                            !isLoadingMoreTimeline &&
                            timelineLoadMoreError == null
                        ) {
                            onLoadNextTimelinePage()
                        }
                    },
                )
            }
            if (timelineEventsExpanded) {
                itemsIndexed(
                    items = partition.lowSignalEvents,
                    key = { index, event -> "${keys.lowSignalEventPrefix}-${event.id.ifBlank { "event" }}-$index" },
                    contentType = { _, _ -> keys.eventContentType },
                ) { _, event ->
                    PrTimelineEventRow(
                        event = event,
                        baseRawImageUrl = baseRawImageUrl,
                        baseWebUrl = baseWebUrl,
                        currentRepoFullName = currentRepoFullName,
                        onUserClick = onUserClick,
                        onOpenUrl = onOpenUrl,
                        isPullRequest = isPullRequest,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }

        if (partition.unmatchedComments.isNotEmpty()) {
            itemsIndexed(
                items = partition.unmatchedComments,
                key = { _, item -> "${keys.extraCommentPrefix}-${item.id}" },
                contentType = { _, _ -> keys.commentContentType },
            ) { index, comment ->
                CommentRow(comment = comment, index = index)
            }
        }

        if (isLoadingMoreTimeline) {
            item(key = keys.loadingMoreKey, contentType = keys.loadingContentType) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                }
            }
        } else if (timelineLoadMoreError != null) {
            item(key = keys.loadMoreErrorKey, contentType = keys.errorContentType) {
                LitHubInlineStatusPill(
                    message = timelineLoadMoreError.asString(),
                    onRetry = onLoadNextTimelinePage,
                    retryLabel = stringResource(R.string.pr_action_retry),
                )
            }
        }
    } else {
        if (timelineError != null) {
            item(key = keys.timelineErrorKey, contentType = keys.errorContentType) {
                LitHubSectionErrorRow(
                    title = stringResource(R.string.pr_unable_load_timeline),
                    message = timelineError.asString(),
                    onRetry = onRetryTimeline,
                    retryLabel = stringResource(R.string.pr_action_retry),
                )
            }
        }
        if (comments.isNotEmpty()) {
            itemsIndexed(
                items = comments,
                key = { _, item -> item.id },
                contentType = { _, _ -> keys.commentContentType },
            ) { index, comment ->
                CommentRow(comment = comment, index = index)
            }
        } else if (timelineError == null) {
            item(key = keys.emptyCommentsKey, contentType = keys.emptyCommentsContentType) {
                LitHubCommentEmptyCard(
                    title = stringResource(R.string.pr_no_comments),
                    subtitle = null,
                    onClick = onEmptyCommentsClick,
                )
            }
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
    availableMilestones: List<RepoMilestone>,
    selectedMilestoneNumber: Int?,
    onToggleLabel: (String) -> Unit,
    onToggleUser: (String) -> Unit,
    onSelectMilestone: (Int?) -> Unit,
    onRetryTriageLoad: () -> Unit,
    onSaveTriageSelection: () -> Unit,
    onDismissTriagePicker: () -> Unit,
    editingCommentId: Long?,
    editCommentDraft: @Composable () -> String,
    isSavingCommentEdit: Boolean,
    hasUnsavedCommentEdit: @Composable () -> Boolean,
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
    savedReplies: List<SavedReply> = emptyList(),
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    suggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingSuggestions: Boolean = false,
    onTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
) {
    activeTriagePicker?.let { pickerKind ->
        TriagePickerSheet(
            kind = pickerKind,
            isLoading = isLoadingTriageOptions,
            isSaving = isSavingTriage,
            errorMessage = triageLoadError,
            availableLabels = availableLabels,
            selectedLabels = selectedLabels,
            availableUsers = availableUsers,
            selectedUsers = selectedUsers,
            availableMilestones = availableMilestones,
            selectedMilestoneNumber = selectedMilestoneNumber,
            onToggleLabel = onToggleLabel,
            onToggleUser = onToggleUser,
            onSelectMilestone = onSelectMilestone,
            onRetry = onRetryTriageLoad,
            onSave = onSaveTriageSelection,
            onDismiss = onDismissTriagePicker,
        )
    }

    if (editingCommentId != null) {
        DetailEditCommentSheetHost(
            bodyDraft = editCommentDraft,
            isSaving = isSavingCommentEdit,
            hasUnsavedChanges = hasUnsavedCommentEdit,
            showDiscardDialog = showEditCommentDiscardDialog,
            onBodyChange = onEditCommentDraftChange,
            onDismiss = onRequestDismissEditComment,
            onKeepEditing = onKeepEditingComment,
            onConfirmDiscard = onConfirmDiscardEditComment,
            onSave = onSaveCommentEdit,
            savedReplies = savedReplies,
            onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
            suggestions = suggestions,
            isLoadingSuggestions = isLoadingSuggestions,
            onTriggerChanged = onTriggerChanged,
        )
    }

    if (deletingCommentId != null) {
        DeleteCommentConfirmDialog(
            isDeleting = isDeletingComment,
            onDismiss = onDismissDeleteComment,
            onConfirm = onConfirmDeleteComment,
        )
    }

    if (isLockDialogOpen) {
        LockConversationDialog(
            isSubmitting = isUpdatingLock,
            onDismiss = onDismissLockDialog,
            onConfirm = onConfirmLock,
        )
    }
}

@Composable
private fun DetailEditCommentSheetHost(
    bodyDraft: @Composable () -> String,
    hasUnsavedChanges: @Composable () -> Boolean,
    isSaving: Boolean,
    showDiscardDialog: Boolean,
    onBodyChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onKeepEditing: () -> Unit,
    onConfirmDiscard: () -> Unit,
    onSave: () -> Unit,
    savedReplies: List<SavedReply> = emptyList(),
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    suggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingSuggestions: Boolean = false,
    onTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
) {
    EditCommentBottomSheet(
        bodyDraft = bodyDraft(),
        isSaving = isSaving,
        hasUnsavedChanges = hasUnsavedChanges(),
        showDiscardDialog = showDiscardDialog,
        onBodyChange = onBodyChange,
        onDismiss = onDismiss,
        onKeepEditing = onKeepEditing,
        onConfirmDiscard = onConfirmDiscard,
        onSave = onSave,
        savedReplies = savedReplies,
        onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
        suggestions = suggestions,
        isLoadingSuggestions = isLoadingSuggestions,
        onTriggerChanged = onTriggerChanged,
    )
}
