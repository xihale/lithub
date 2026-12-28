package com.lithub.android.feature.pr

import com.lithub.android.core.data.ComposerAutocompleteController
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.ComposerTriggerKind
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.TimelineComment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal data class CommentReactionToggleSpec(
    val apiContent: String,
    val delta: Int,
    val wasReacted: Boolean,
    val optimisticReactions: Map<String, Int>,
    val optimisticViewerReactions: Set<String>,
)

internal data class QuoteReplyDraftUpdate(
    val draft: String,
    val wasBlank: Boolean,
)

internal fun applyReactionDelta(
    reactions: Map<String, Int>,
    viewerReactions: Set<String>,
    apiContent: String,
    change: Int,
    nextReacted: Boolean,
): Pair<Map<String, Int>, Set<String>> {
    val nextCounts = reactions.toMutableMap()
    val nextVal = (nextCounts[apiContent] ?: 0) + change
    if (nextVal <= 0) nextCounts.remove(apiContent) else nextCounts[apiContent] = nextVal
    val nextViewer = if (nextReacted) viewerReactions + apiContent else viewerReactions - apiContent
    return nextCounts to nextViewer
}

internal fun computeCommentReactionToggle(
    baseReactions: Map<String, Int>,
    baseViewerReactions: Set<String>,
    rawContent: String,
): CommentReactionToggleSpec {
    val apiContent = reactionKeyToApiContent(rawContent)
    val wasReacted = apiContent in baseViewerReactions
    val delta = if (wasReacted) -1 else 1
    val (optimisticCounts, optimisticViewer) =
        applyReactionDelta(
            reactions = baseReactions,
            viewerReactions = baseViewerReactions,
            apiContent = apiContent,
            change = delta,
            nextReacted = !wasReacted,
        )
    return CommentReactionToggleSpec(
        apiContent = apiContent,
        delta = delta,
        wasReacted = wasReacted,
        optimisticReactions = optimisticCounts,
        optimisticViewerReactions = optimisticViewer,
    )
}

internal fun TimelineComment.withReactionDelta(
    apiContent: String,
    change: Int,
    nextReacted: Boolean,
): TimelineComment {
    val (nextCounts, nextViewer) = applyReactionDelta(reactions, viewerReactions, apiContent, change, nextReacted)
    return copy(reactions = nextCounts, viewerReactions = nextViewer)
}

internal fun PrTimelineEvent.withReactionDelta(
    apiContent: String,
    change: Int,
    nextReacted: Boolean,
): PrTimelineEvent {
    val (nextCounts, nextViewer) = applyReactionDelta(reactions, viewerReactions, apiContent, change, nextReacted)
    return copy(reactions = nextCounts, viewerReactions = nextViewer)
}

internal data class CommentReactionToggleRequest(
    val owner: String,
    val repo: String,
    val commentId: Long,
    val apiContent: String,
)

internal fun executeCommentReactionToggle(
    repository: LitHubRepository,
    scope: CoroutineScope,
    request: CommentReactionToggleRequest,
    onFailure: (GitHubError) -> Unit,
) {
    scope.launch {
        repository
            .toggleIssueCommentReaction(request.owner, request.repo, request.commentId, request.apiContent)
            .onFailure { error ->
                onFailure(GitHubErrorFormatter.classify(error))
            }
    }
}

internal fun canOpenLockDialog(
    canEdit: Boolean,
    isLocked: Boolean,
    isUpdatingLock: Boolean,
): Boolean = canEdit && !isLocked && !isUpdatingLock

internal fun canDismissLockDialog(isUpdatingLock: Boolean): Boolean = !isUpdatingLock

internal fun appendQuoteReplyToDraft(
    currentDraft: String,
    body: String,
    prefixBlankWithNewlines: Boolean = false,
): QuoteReplyDraftUpdate? {
    val quote = formatQuoteReply(body)
    if (quote.isEmpty()) return null
    val wasBlank = currentDraft.isBlank()
    val nextDraft =
        if (wasBlank) {
            if (prefixBlankWithNewlines) "\n\n$quote" else quote
        } else {
            "${currentDraft.trimEnd()}\n\n$quote"
        }
    return QuoteReplyDraftUpdate(draft = nextDraft, wasBlank = wasBlank)
}

internal fun forwardComposerTriggerChanged(
    controller: ComposerAutocompleteController,
    kind: ComposerTriggerKind?,
    query: String,
) {
    controller.onTriggerChanged(kind, query)
}
