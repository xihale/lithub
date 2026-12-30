package com.lithub.android.feature.pr

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubCommentTextArea
import com.lithub.android.core.designsystem.component.LitHubDestructiveConfirmDialog
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme

internal fun isDismissibleReviewState(state: String): Boolean =
    state.equals("APPROVED", ignoreCase = true) || state.equals("CHANGES_REQUESTED", ignoreCase = true)

internal enum class CommentMinimizeClassifier(
    val apiValue: String,
    @param:StringRes val labelRes: Int,
) {
    OFF_TOPIC("OFF_TOPIC", R.string.pr_minimize_reason_off_topic),
    OUTDATED("OUTDATED", R.string.pr_minimize_reason_outdated),
    RESOLVED("RESOLVED", R.string.pr_minimize_reason_resolved),
    DUPLICATE("DUPLICATE", R.string.pr_minimize_reason_duplicate),
    SPAM("SPAM", R.string.pr_minimize_reason_spam),
    ABUSE("ABUSE", R.string.pr_minimize_reason_abuse),
}

@StringRes
internal fun minimizedReasonLabelRes(reason: String?): Int? {
    val normalized =
        reason
            ?.trim()
            ?.uppercase()
            ?.replace('-', '_')
            ?.replace(' ', '_') ?: return null
    return CommentMinimizeClassifier.entries.firstOrNull { it.apiValue == normalized }?.labelRes
}

@Composable
internal fun MinimizedCommentCard(
    commentKey: String,
    minimizedReason: String?,
    canUnminimize: Boolean,
    onUnminimize: (() -> Unit)?,
    surfaceColor: Color,
    modifier: Modifier = Modifier,
    revealedContent: @Composable () -> Unit,
) {
    var isLocallyRevealed by rememberSaveable(commentKey) { mutableStateOf(false) }
    val reasonLabelRes = minimizedReasonLabelRes(minimizedReason)
    val bannerMessage =
        when {
            reasonLabelRes != null ->
                stringResource(R.string.pr_comment_hidden_by_reason, stringResource(reasonLabelRes))
            !minimizedReason.isNullOrBlank() ->
                stringResource(R.string.pr_comment_hidden_by_reason, minimizedReason)
            else -> stringResource(R.string.pr_comment_hidden_generic)
        }

    Column(modifier = modifier.fillMaxWidth().background(surfaceColor)) {
        MinimizedCommentBannerRow(
            bannerMessage = bannerMessage,
            isLocallyRevealed = isLocallyRevealed,
            canUnminimize = canUnminimize,
            onToggleReveal = { isLocallyRevealed = !isLocallyRevealed },
            onUnminimize = onUnminimize,
        )
        if (isLocallyRevealed) {
            revealedContent()
        }
    }
}

@Composable
private fun MinimizedCommentBannerRow(
    bannerMessage: String,
    isLocallyRevealed: Boolean,
    canUnminimize: Boolean,
    onToggleReveal: () -> Unit,
    onUnminimize: (() -> Unit)?,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(extended.surfaceInset.copy(alpha = 0.65f))
                .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = LitHubIcons.VisibilityOff,
            contentDescription = stringResource(R.string.pr_comment_hidden_cd),
            tint = extended.textTertiary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = bannerMessage,
            style = LitHubMetaTextStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier =
                Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(LitHubControlShape)
                    .clickable(role = Role.Button, onClick = onToggleReveal)
                    .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text =
                    stringResource(
                        if (isLocallyRevealed) R.string.pr_action_hide_comment else R.string.pr_action_show_comment,
                    ),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
        }
        if (canUnminimize && onUnminimize != null) {
            CommentOverflowMenu(
                canEditOrDelete = false,
                onQuoteReply = {},
                onEdit = {},
                onDelete = {},
                showQuoteReply = false,
                canUnminimize = true,
                onUnminimize = onUnminimize,
            )
        }
    }
}

@Composable
internal fun MinimizeCommentDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var selectedClassifier by remember { mutableStateOf(CommentMinimizeClassifier.OFF_TOPIC) }

    LitHubAlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Text(
                text = stringResource(R.string.pr_minimize_comment_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.pr_minimize_comment_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                CommentMinimizeClassifier.entries.forEach { option ->
                    MinimizeClassifierRadioRow(
                        option = option,
                        isSelected = selectedClassifier == option,
                        enabled = !isSubmitting,
                        onSelect = { selectedClassifier = option },
                    )
                }
            }
        },
        confirmButton = {
            ModerationSubmitButton(
                labelRes = R.string.pr_action_hide,
                enabled = !isSubmitting,
                isSubmitting = isSubmitting,
                onClick = { onConfirm(selectedClassifier.apiValue) },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text(stringResource(R.string.pr_action_cancel))
            }
        },
    )
}

@Composable
private fun MinimizeClassifierRadioRow(
    option: CommentMinimizeClassifier,
    isSelected: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(LitHubControlShape)
                .selectable(
                    selected = isSelected,
                    enabled = enabled,
                    role = Role.RadioButton,
                    onClick = onSelect,
                ).padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = if (isSelected) LitHubIcons.CheckCircle else LitHubIcons.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (isSelected) MaterialTheme.colorScheme.primary else extended.textTertiary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = stringResource(option.labelRes),
            style =
                MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                ),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
internal fun DismissReviewDialog(
    reviewerLogin: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var reason by rememberSaveable(reviewerLogin) { mutableStateOf("") }
    val canSubmit = reason.trim().isNotEmpty() && !isSubmitting

    LitHubAlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Text(
                text = stringResource(R.string.pr_dismiss_review_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.pr_dismiss_review_body, reviewerLogin),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.pr_dismiss_review_reason_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                LitHubCommentTextArea(
                    value = reason,
                    onValueChange = { reason = it },
                    placeholder = stringResource(R.string.pr_dismiss_review_reason_placeholder),
                    minLines = 2,
                    maxLines = 4,
                    enabled = !isSubmitting,
                )
            }
        },
        confirmButton = {
            ModerationSubmitButton(
                labelRes = R.string.pr_action_dismiss_review,
                enabled = canSubmit,
                isSubmitting = isSubmitting,
                onClick = { onConfirm(reason.trim()) },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text(stringResource(R.string.pr_action_cancel))
            }
        },
    )
}

@Composable
private fun ModerationSubmitButton(
    @StringRes labelRes: Int,
    enabled: Boolean,
    isSubmitting: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = LitHubControlShape,
    ) {
        if (isSubmitting) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        } else {
            Text(stringResource(labelRes))
        }
    }
}

@Composable
internal fun DetailCommentDialogsHost(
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
