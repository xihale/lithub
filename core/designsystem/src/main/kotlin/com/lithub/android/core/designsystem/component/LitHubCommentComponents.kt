package com.lithub.android.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.ThemeContrast
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.ComposerSuggestion
import com.lithub.android.core.model.SavedReply

/**
 * Quiet editorial section header for comment lists across commits, issues, discussions, and gists.
 * Displays an optional tabular count pill only when [count] > 0.
 */
@Composable
fun LitHubCommentSectionHeader(
    title: String = stringResource(R.string.designsystem_comments_header),
    count: Int = 0,
    isLoading: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = LitHubIcons.ChatBubbleOutline,
            contentDescription = null,
            tint = extended.textTertiary,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (count > 0) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                color = extended.textTertiary,
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 1.8.dp,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/**
 * Compact grouped empty card for comment sections with an optional click action to focus a composer.
 */
@Composable
fun LitHubCommentEmptyCard(
    title: String = stringResource(R.string.designsystem_comments_empty),
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .then(
                    if (onClick != null) {
                        Modifier.clickable(role = Role.Button, onClick = onClick)
                    } else {
                        Modifier
                    },
                ).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall,
            color = extended.textTertiary,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = extended.textTertiary,
            )
        }
    }
}

/**
 * Compact full-width flat loading row matching [LitHubCommentEmptyCard].
 */
@Composable
fun LitHubCommentLoadingCard(
    label: String = stringResource(R.string.designsystem_comments_loading),
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(14.dp),
            strokeWidth = 1.8.dp,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Compact grouped error card matching [LitHubCommentEmptyCard] with a coral retry action.
 */
@Composable
fun LitHubCommentErrorCard(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(extended.coralContainer.copy(alpha = 0.45f))
                .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = LitHubIcons.ErrorOutline,
            contentDescription = null,
            tint = extended.coral,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onRetry) {
            Text(
                text = stringResource(R.string.designsystem_comments_retry),
                style = MaterialTheme.typography.labelLarge,
                color = extended.coral,
            )
        }
    }
}

/**
 * Unified capsule comment composer matching Linear Obsidian / Pure Black / Crisp Paper design tokens.
 *
 * When [docked] is true, renders a full-width dock surface with a subtle top hairline and optional
 * `navigationBars.union(ime)` padding ([applyBottomInsets]). Set [docked] to false when embedding
 * inline inside a scrollable section such as Gist comments.
 */
@Composable
fun LitHubCommentComposerBar(
    draft: String,
    onDraftChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(R.string.designsystem_comments_placeholder),
    isPosting: Boolean = false,
    errorMessage: String? = null,
    focusRequester: FocusRequester? = null,
    docked: Boolean = true,
    applyBottomInsets: Boolean = docked,
    maxLines: Int = 15,
    submitContentDescription: String = stringResource(R.string.designsystem_comments_send_cd),
    surfaceColor: Color = Color.Unspecified,
    cursorToStartRequestId: Int = 0,
    previewContent: (@Composable () -> Unit)? = null,
    onExpand: (() -> Unit)? = null,
    contextBanner: (@Composable () -> Unit)? = null,
    savedReplies: List<SavedReply> = emptyList(),
    showSavedRepliesAction: Boolean = false,
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    suggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingSuggestions: Boolean = false,
    onTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
    showFormattingToolbar: Boolean = true,
    baseWebUrl: String? = null,
    onLinkClick: ((String) -> Unit)? = null,
    onUserClick: ((String) -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val haptics = rememberLitHubHaptics()
    val effectiveFocusRequester = focusRequester ?: remember { FocusRequester() }
    var isPreview by remember { mutableStateOf(false) }
    var isSavedRepliesOpen by remember { mutableStateOf(false) }
    var dismissedTrigger by remember { mutableStateOf<ComposerTriggerToken?>(null) }
    var textFieldValue by remember {
        mutableStateOf(TextFieldValue(text = draft, selection = TextRange(draft.length)))
    }
    LaunchedEffect(draft, cursorToStartRequestId) {
        if (textFieldValue.text != draft) {
            val targetSelection =
                if (cursorToStartRequestId > 0) {
                    TextRange(0)
                } else {
                    TextRange(draft.length)
                }
            textFieldValue = TextFieldValue(text = draft, selection = targetSelection)
        } else if (cursorToStartRequestId > 0 && textFieldValue.selection.start != 0) {
            textFieldValue = textFieldValue.copy(selection = TextRange(0))
        }
    }
    val hasDraft = draft.isNotBlank()
    val effectivePreview = isPreview && hasDraft
    val canSubmit = hasDraft && !isPosting
    val resolvedSurface =
        if (surfaceColor != Color.Unspecified) {
            surfaceColor
        } else {
            MaterialTheme.colorScheme.background
        }
    val canShowSavedReplies =
        showSavedRepliesAction ||
            savedReplies.isNotEmpty() ||
            onOpenSavedRepliesSettings != null

    if (!hasDraft && isPreview) {
        isPreview = false
    }

    val detectedTrigger =
        remember(textFieldValue, effectivePreview, isPosting) {
            if (!effectivePreview && !isPosting) detectComposerTrigger(textFieldValue) else null
        }
    val activeTrigger =
        if (detectedTrigger != null && detectedTrigger != dismissedTrigger) {
            detectedTrigger
        } else {
            null
        }
    LaunchedEffect(detectedTrigger) {
        if (detectedTrigger == null) {
            dismissedTrigger = null
        }
    }
    LaunchedEffect(activeTrigger) {
        onTriggerChanged?.invoke(activeTrigger)
    }

    val applyComposerEdit: (TextFieldValue) -> Unit = { updated ->
        isPreview = false
        textFieldValue = updated
        if (updated.text != draft) {
            onDraftChange(updated.text)
        }
        runCatching { effectiveFocusRequester.requestFocus() }.fold(onSuccess = {}, onFailure = {})
    }

    val reducedMotion = LitHubTheme.reducedMotion
    val sendColor by animateColorAsState(
        targetValue =
            when {
                canSubmit || isPosting -> MaterialTheme.colorScheme.primary
                else -> extended.textTertiary
            },
        animationSpec = if (reducedMotion) snap() else LitHubMotion.ColorSpec,
        label = "comment_send_fg",
    )

    val outerModifier =
        modifier
            .fillMaxWidth()
            .background(resolvedSurface)
            .then(
                if (applyBottomInsets) {
                    Modifier.windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                } else {
                    Modifier
                },
            )

    Column(modifier = outerModifier) {
        if (docked) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(extended.hairline),
            )
        }
        val showSuggestions = activeTrigger != null && (suggestions.isNotEmpty() || isLoadingSuggestions)
        AnimatedVisibility(visible = showSuggestions) {
            activeTrigger?.let { trigger ->
                LitHubComposerSuggestionPopup(
                    triggerKind = trigger.kind,
                    suggestions = suggestions,
                    isLoading = isLoadingSuggestions,
                    onSelect = { suggestion ->
                        dismissedTrigger = null
                        applyComposerEdit(applyComposerSuggestion(textFieldValue, trigger, suggestion.insertToken))
                    },
                    onDismiss = {
                        dismissedTrigger = trigger
                        onTriggerChanged?.invoke(null)
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (contextBanner != null) {
                contextBanner()
            }

            if (errorMessage != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.ErrorOutline,
                        contentDescription = null,
                        tint = extended.coral,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.coral,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (hasDraft) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(LitHubTouchTargetClusterSpacing),
                ) {
                    LitHubTouchTarget(
                        onClick = { isPreview = false },
                        role = Role.Tab,
                    ) {
                        Text(
                            text = stringResource(R.string.designsystem_comments_write),
                            style =
                                MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (!effectivePreview) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                            color =
                                if (!effectivePreview) MaterialTheme.colorScheme.onSurface else extended.textTertiary,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                    LitHubTouchTarget(
                        onClick = { isPreview = true },
                        role = Role.Tab,
                    ) {
                        Text(
                            text = stringResource(R.string.designsystem_comments_preview),
                            style =
                                MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (effectivePreview) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                            color =
                                if (effectivePreview) MaterialTheme.colorScheme.onSurface else extended.textTertiary,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .padding(vertical = 4.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (effectivePreview) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 128.dp)
                                    .verticalScroll(rememberScrollState()),
                        ) {
                            if (previewContent != null) {
                                previewContent()
                            } else {
                                LitHubMarkdown(
                                    markdown = draft,
                                    baseWebUrl = baseWebUrl,
                                    onLinkClick = onLinkClick,
                                    onUserClick = onUserClick,
                                )
                            }
                        }
                    } else {
                        val composerState =
                            rememberTextFieldState(
                                initialText = textFieldValue.text,
                                initialSelection = textFieldValue.selection,
                            )
                        val currentTextFieldValue by rememberUpdatedState(textFieldValue)
                        val currentDraft by rememberUpdatedState(draft)
                        val currentOnDraftChange by rememberUpdatedState(onDraftChange)
                        val currentDismissedTrigger by rememberUpdatedState(dismissedTrigger)
                        LaunchedEffect(textFieldValue) {
                            val currentText = composerState.text.toString()
                            if (currentText != textFieldValue.text ||
                                composerState.selection != textFieldValue.selection
                            ) {
                                val safeStart = textFieldValue.selection.start.coerceIn(0, textFieldValue.text.length)
                                val safeEnd = textFieldValue.selection.end.coerceIn(0, textFieldValue.text.length)
                                composerState.edit {
                                    if (currentText != textFieldValue.text) {
                                        replace(0, length, textFieldValue.text)
                                    }
                                    selection = TextRange(safeStart, safeEnd)
                                }
                            }
                        }
                        LaunchedEffect(composerState) {
                            snapshotFlow {
                                TextFieldValue(
                                    text = composerState.text.toString(),
                                    selection = composerState.selection,
                                )
                            }.collect { next ->
                                if (next.text != currentTextFieldValue.text ||
                                    next.selection != currentTextFieldValue.selection
                                ) {
                                    if (currentDismissedTrigger != null &&
                                        detectComposerTrigger(next) != currentDismissedTrigger
                                    ) {
                                        dismissedTrigger = null
                                    }
                                    textFieldValue = next
                                    if (next.text != currentDraft) {
                                        currentOnDraftChange(next.text)
                                    }
                                }
                            }
                        }
                        BasicTextField(
                            state = composerState,
                            enabled = !isPosting,
                            lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = maxLines),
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
                                    .focusRequester(effectiveFocusRequester)
                                    .onPreviewKeyEvent { keyEvent ->
                                        if (keyEvent.type == KeyEventType.KeyDown &&
                                            keyEvent.key == Key.Escape &&
                                            activeTrigger != null
                                        ) {
                                            dismissedTrigger = activeTrigger
                                            onTriggerChanged?.invoke(null)
                                            true
                                        } else {
                                            false
                                        }
                                    },
                            decorator =
                                TextFieldDecorator { innerTextField ->
                                    if (draft.isEmpty()) {
                                        Text(
                                            text = placeholder,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = extended.textTertiary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    innerTextField()
                                },
                        )
                    }
                }

                if (onExpand != null) {
                    val expandLabel = stringResource(R.string.designsystem_comments_expand_cd)
                    LitHubIconButton(
                        onClick = onExpand,
                        enabled = !isPosting,
                        onClickLabel = expandLabel,
                    ) {
                        Icon(
                            imageVector = LitHubIcons.OpenInFull,
                            contentDescription = expandLabel,
                            tint = extended.textTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                LitHubTouchTarget(
                    onClick = {
                        haptics.confirm()
                        isPreview = false
                        onSubmit()
                    },
                    enabled = canSubmit,
                    role = Role.Button,
                    onClickLabel = submitContentDescription,
                ) {
                    if (isPosting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 1.8.dp,
                            color = sendColor,
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.designsystem_comments_send),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = sendColor,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }
        }
        if (showFormattingToolbar && !effectivePreview) {
            LitHubHairlineDivider()
            LitHubMarkdownFormattingToolbar(
                onFormatAction = { action ->
                    applyComposerEdit(applyMarkdownFormat(textFieldValue, action))
                },
                enabled = !isPosting,
                showSavedRepliesAction = canShowSavedReplies,
                onSavedRepliesClick = { isSavedRepliesOpen = true },
            )
        }
    }

    if (isSavedRepliesOpen) {
        LitHubSavedRepliesPickerSheet(
            savedReplies = savedReplies,
            onSelect = { reply ->
                isSavedRepliesOpen = false
                applyComposerEdit(insertSnippetAtCursor(textFieldValue, reply.body))
            },
            onDismiss = { isSavedRepliesOpen = false },
            onOpenSettings = onOpenSavedRepliesSettings,
        )
    }
}

/**
 * Soft-filled multi-line comment textarea for inline review threads and comment forms.
 * Replaces harsh high-contrast outlines with a recessed [extended.surfaceInset] well and
 * smooth animated focus border.
 */
@Composable
fun LitHubCommentTextArea(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(R.string.designsystem_comments_textarea_placeholder),
    enabled: Boolean = true,
    minLines: Int = 2,
    maxLines: Int = 6,
    focusRequester: FocusRequester? = null,
) {
    val extended = LitHubTheme.extendedColors
    val contrast = LitHubTheme.themeContrast
    var isFocused by remember { mutableStateOf(false) }
    val reducedMotion = LitHubTheme.reducedMotion
    val borderColor by animateColorAsState(
        targetValue =
            when {
                isFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.60f)
                contrast != ThemeContrast.STANDARD -> extended.cardBorder
                else -> Color.Transparent
            },
        animationSpec = if (reducedMotion) snap() else LitHubMotion.ColorSpec,
        label = "comment_textarea_border",
    )

    val borderWidth = if (isFocused || contrast == ThemeContrast.HIGH) 1.dp else 0.5.dp

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .background(extended.codeWell)
                .border(width = borderWidth, color = borderColor, shape = RectangleShape),
    ) {
        val fieldModifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .then(
                    if (focusRequester != null) {
                        Modifier.focusRequester(focusRequester)
                    } else {
                        Modifier
                    },
                ).onFocusChanged { isFocused = it.isFocused }

        val editState = rememberSyncedCommentTextFieldState(value = value, onValueChange = onValueChange)
        BasicTextField(
            state = editState,
            enabled = enabled,
            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = minLines, maxHeightInLines = maxLines),
            textStyle =
                MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.5f),
                ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                ),
            modifier = fieldModifier,
            decorator =
                TextFieldDecorator { innerTextField ->
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = extended.textTertiary,
                        )
                    }
                    innerTextField()
                },
        )
    }
}

@Composable
private fun rememberSyncedCommentTextFieldState(
    value: String,
    onValueChange: (String) -> Unit,
): androidx.compose.foundation.text.input.TextFieldState {
    val editState = rememberTextFieldState(initialText = value)
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(value) {
        if (editState.text.toString() != value) {
            editState.edit {
                replace(0, length, value)
                selection = TextRange(value.length)
            }
        }
    }
    LaunchedEffect(editState) {
        snapshotFlow { editState.text.toString() }
            .collect { updated ->
                if (updated != currentValue) {
                    currentOnValueChange(updated)
                }
            }
    }
    return editState
}
