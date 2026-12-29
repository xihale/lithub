package com.lithub.android.feature.repo

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.scrollToItemRespectingMotion
import com.lithub.android.core.model.CommitCommentItem
import com.lithub.android.core.model.CommitDetail
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

internal fun findTargetCommitCommentIndex(
    comments: List<CommitCommentItem>,
    targetCommentId: Long?,
): Int? {
    val target = targetCommentId?.takeIf { it > 0L } ?: return null
    return comments.indexOfFirst { it.id == target }.takeIf { it >= 0 }
}

private const val COMMIT_COMMENT_HIGHLIGHT_DURATION_MS = 2_400L
private const val COMMIT_DETAIL_FIXED_HEADER_ITEMS = 2

@Composable
internal fun rememberCommitCommentAnchorHighlight(
    sha: String,
    detail: CommitDetail?,
    comments: List<CommitCommentItem>,
    targetCommentId: Long?,
    listState: LazyListState,
): Long? {
    val targetOffsetFromEnd =
        remember(comments, targetCommentId) {
            findTargetCommitCommentIndex(comments, targetCommentId)?.let { comments.size - it }
        }
    val expectedMinItems =
        remember(detail, comments.size) {
            detail?.let { commitDetail ->
                val diffItems =
                    if (commitDetail.files.isEmpty()) {
                        1
                    } else {
                        commitDetail.files.sumOf { 1 + it.hunks.size }
                    }
                COMMIT_DETAIL_FIXED_HEADER_ITEMS + diffItems + comments.size
            }
        }
    var hasScrolledToTargetComment by
        rememberSaveable(sha, targetCommentId) {
            mutableStateOf(false)
        }
    var highlightedCommentId by
        remember(sha, targetCommentId) {
            mutableStateOf<Long?>(null)
        }
    val currentReducedMotion by rememberUpdatedState(LitHubTheme.reducedMotion)
    LaunchedEffect(expectedMinItems, targetCommentId, targetOffsetFromEnd, hasScrolledToTargetComment) {
        val target = targetCommentId?.takeIf { it > 0L } ?: return@LaunchedEffect
        val offsetFromEnd = targetOffsetFromEnd ?: return@LaunchedEffect
        val minTotalItems = expectedMinItems ?: return@LaunchedEffect
        if (hasScrolledToTargetComment) return@LaunchedEffect
        val totalItems = snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it >= minTotalItems }
        val targetIndex = (totalItems - offsetFromEnd).coerceIn(0, totalItems - 1)
        hasScrolledToTargetComment = true
        listState.scrollToItemRespectingMotion(targetIndex, currentReducedMotion)
        highlightedCommentId = target
        delay(COMMIT_COMMENT_HIGHLIGHT_DURATION_MS)
        if (highlightedCommentId == target) {
            highlightedCommentId = null
        }
    }
    return highlightedCommentId
}
