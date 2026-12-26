package com.lithub.android.feature.pr

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubModalBottomSheet
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.PendingPullRequestReview

internal fun canSubmitPrReview(
    option: DiffReviewSubmitOption,
    summaryDraft: String,
    pendingCommentCount: Int,
): Boolean =
    when (option) {
        DiffReviewSubmitOption.APPROVE -> true
        DiffReviewSubmitOption.COMMENT,
        DiffReviewSubmitOption.REQUEST_CHANGES,
        -> summaryDraft.isNotBlank() || pendingCommentCount > 0
    }

internal fun reviewSummaryValidationMessage(
    option: DiffReviewSubmitOption,
    summaryDraft: String,
    pendingCommentCount: Int,
): String? {
    if (canSubmitPrReview(option, summaryDraft, pendingCommentCount)) return null
    return when (option) {
        DiffReviewSubmitOption.APPROVE -> null
        DiffReviewSubmitOption.COMMENT -> "Add a summary comment to submit a Comment review."
        DiffReviewSubmitOption.REQUEST_CHANGES -> "Add a summary explaining the requested changes."
    }
}

internal fun pendingReviewCommentCountLabel(count: Int): String =
    when (count) {
        0 -> "Pending review active"
        1 -> "1 pending comment"
        else -> "$count pending comments"
    }

@Composable
internal fun PendingReviewCountBadge(
    count: Int,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Box(
        modifier =
            modifier
                .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                .clip(CircleShape)
                .background(extended.amber.copy(alpha = 0.22f))
                .padding(horizontal = 5.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = count.toString(),
            style =
                MaterialTheme.typography.labelSmall
                    .copy(fontWeight = FontWeight.Bold)
                    .tabularNumbers(),
            color = extended.amber,
            maxLines = 1,
        )
    }
}

@Composable
internal fun PendingReviewBanner(
    pendingReview: PendingPullRequestReview,
    onOpenReviewSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = LitHubControlShape,
        color = extended.amberContainer.copy(alpha = 0.35f),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onOpenReviewSheet)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.EditNote,
                contentDescription = null,
                tint = extended.amber,
                modifier = Modifier.size(18.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Your review",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                    FlatStatusTag(
                        label = "Pending",
                        tone = LitHubStatusTone.WARNING,
                    )
                }
                Text(
                    text = pendingReviewCommentCountLabel(pendingReview.commentCount),
                    style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "Finish review",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = extended.amber,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UnifiedReviewComposerBottomSheet(
    selectedOption: DiffReviewSubmitOption,
    summaryDraft: String,
    pendingReview: PendingPullRequestReview?,
    pendingCommentCount: Int,
    isSubmitting: Boolean,
    isDiscarding: Boolean,
    viewedProgressText: String? = null,
    onSelectOption: (DiffReviewSubmitOption) -> Unit,
    onSummaryChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
    onDiscardPendingReview: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val colorSpec = LitHubMotion.colorSpec()
    var showDiscardConfirm by remember { mutableStateOf(false) }

    val hasPendingReview = pendingReview != null
    val effectivePendingCount = if (hasPendingReview) pendingCommentCount else 0
    val isBusy = isSubmitting || isDiscarding
    val latestIsBusy by rememberUpdatedState(isBusy)
    val latestHasSummaryDraft by rememberUpdatedState(summaryDraft.isNotBlank())
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            confirmValueChange = { targetValue ->
                !(targetValue == SheetValue.Hidden && (latestIsBusy || latestHasSummaryDraft))
            },
        )
    val canSubmit =
        canSubmitPrReview(
            option = selectedOption,
            summaryDraft = summaryDraft,
            pendingCommentCount = effectivePendingCount,
        )
    val validationHint =
        reviewSummaryValidationMessage(
            option = selectedOption,
            summaryDraft = summaryDraft,
            pendingCommentCount = effectivePendingCount,
        )

    val submitContainerColor by animateColorAsState(
        targetValue =
            when (selectedOption) {
                DiffReviewSubmitOption.APPROVE -> extended.emerald
                DiffReviewSubmitOption.REQUEST_CHANGES -> extended.amber
                DiffReviewSubmitOption.COMMENT -> MaterialTheme.colorScheme.primary
            },
        animationSpec = colorSpec,
        label = "submitReviewContainerColor",
    )

    LitHubModalBottomSheet(
        onDismissRequest = { if (!isBusy) onDismiss() },
        sheetState = sheetState,
        dismissEnabled = !isBusy,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header: title + optional viewed progress
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Submit review",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!viewedProgressText.isNullOrBlank()) {
                    Text(
                        text = viewedProgressText,
                        style = LitHubMetaTextStyle.tabularNumbers(),
                        color = extended.textTertiary,
                    )
                }
            }

            if (hasPendingReview) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(LitHubControlShape)
                            .background(extended.amberContainer.copy(alpha = 0.35f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FlatStatusTag(
                        label = "Pending",
                        tone = LitHubStatusTone.WARNING,
                    )
                    Text(
                        text = pendingReviewCommentCountLabel(effectivePendingCount),
                        style =
                            MaterialTheme.typography.labelMedium
                                .copy(fontWeight = FontWeight.Medium)
                                .tabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Roomy borderless tonal summary input
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 104.dp)
                            .clip(LitHubControlShape)
                            .background(extended.surfaceInset)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    if (summaryDraft.isEmpty()) {
                        Text(
                            text = "Write a summary comment for the author…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = extended.textTertiary,
                        )
                    }
                    val summaryState = rememberTextFieldState(initialText = summaryDraft)
                    val currentSummaryDraft by rememberUpdatedState(summaryDraft)
                    val currentOnSummaryChange by rememberUpdatedState(onSummaryChange)
                    LaunchedEffect(summaryDraft) {
                        if (summaryState.text.toString() != summaryDraft) {
                            summaryState.edit {
                                replace(0, length, summaryDraft)
                                selection = TextRange(summaryDraft.length)
                            }
                        }
                    }
                    LaunchedEffect(summaryState) {
                        snapshotFlow { summaryState.text.toString() }
                            .collect { updated ->
                                if (updated != currentSummaryDraft) {
                                    currentOnSummaryChange(updated)
                                }
                            }
                    }
                    BasicTextField(
                        state = summaryState,
                        enabled = !isBusy,
                        textStyle =
                            MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions =
                            KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                            ),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 80.dp),
                    )
                }
                if (validationHint != null) {
                    Text(
                        text = validationHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.textTertiary,
                    )
                }
            }

            // Clean vertical decision options
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DiffReviewSubmitOption.entries.forEach { option ->
                    val selected = option == selectedOption
                    val (icon, tint, subtitle) =
                        when (option) {
                            DiffReviewSubmitOption.COMMENT ->
                                Triple(
                                    LitHubIcons.ChatBubbleOutline,
                                    MaterialTheme.colorScheme.primary,
                                    "General feedback without explicit approval",
                                )
                            DiffReviewSubmitOption.APPROVE ->
                                Triple(
                                    LitHubIcons.CheckCircle,
                                    extended.emerald,
                                    "Approve merging these changes",
                                )
                            DiffReviewSubmitOption.REQUEST_CHANGES ->
                                Triple(
                                    LitHubIcons.ErrorOutline,
                                    extended.amber,
                                    "Feedback that must be addressed before merging",
                                )
                        }
                    val rowBg by animateColorAsState(
                        targetValue = if (selected) tint.copy(alpha = 0.12f) else Color.Transparent,
                        animationSpec = colorSpec,
                        label = "reviewOptionRowBg_${option.name}",
                    )
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(LitHubControlShape)
                                .background(rowBg)
                                .selectable(
                                    selected = selected,
                                    enabled = !isBusy,
                                    role = Role.RadioButton,
                                    onClick = { onSelectOption(option) },
                                ).padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) tint else extended.textTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            Text(
                                text = option.label,
                                style =
                                    MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                color =
                                    if (selected) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.textTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector =
                                if (selected) {
                                    LitHubIcons.CheckCircle
                                } else {
                                    LitHubIcons.RadioButtonUnchecked
                                },
                            contentDescription = null,
                            tint = if (selected) tint else extended.textTertiary.copy(alpha = 0.5f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // Action row
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasPendingReview) {
                    TextButton(
                        onClick = { showDiscardConfirm = true },
                        enabled = !isBusy,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        if (isDiscarding) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = extended.coral,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = "Discard review",
                            color = if (!isBusy) extended.coral else extended.textTertiary,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isBusy,
                    ) {
                        Text(
                            text = "Cancel",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onSubmit,
                        enabled = canSubmit && !isBusy,
                        shape = LitHubControlShape,
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = submitContainerColor,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                disabledContentColor = extended.textTertiary,
                            ),
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text =
                                when (selectedOption) {
                                    DiffReviewSubmitOption.APPROVE -> "Approve"
                                    DiffReviewSubmitOption.REQUEST_CHANGES -> "Request changes"
                                    DiffReviewSubmitOption.COMMENT -> "Submit comment"
                                },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
            }
        }
    }

    if (showDiscardConfirm && hasPendingReview) {
        LitHubAlertDialog(
            onDismissRequest = { if (!isDiscarding) showDiscardConfirm = false },
            title = {
                Text(
                    text = "Discard pending review?",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            text = {
                Text(
                    text =
                        if (effectivePendingCount > 0) {
                            "This will permanently delete your pending review and its $effectivePendingCount pending " +
                                "${if (effectivePendingCount == 1) "comment" else "comments"} on GitHub."
                        } else {
                            "This will permanently delete your pending review on GitHub."
                        },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isBusy,
                    onClick = {
                        showDiscardConfirm = false
                        onDiscardPendingReview()
                    },
                ) {
                    Text(
                        text = "Discard",
                        color = extended.coral,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDiscarding,
                    onClick = { showDiscardConfirm = false },
                ) {
                    Text(
                        text = "Cancel",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }
}
