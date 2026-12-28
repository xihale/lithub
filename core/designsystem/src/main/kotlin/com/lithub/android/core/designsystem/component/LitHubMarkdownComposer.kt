package com.lithub.android.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.ComposerSuggestion
import com.lithub.android.core.model.ComposerSuggestionKind
import com.lithub.android.core.model.ComposerTriggerKind
import com.lithub.android.core.model.SavedReply

private const val MAX_INLINE_SUGGESTIONS = 8
private val SuggestionPopupMaxHeight = 200.dp
private val SavedRepliesSheetMaxHeight = 420.dp

private data class ToolbarActionItem(
    val action: MarkdownFormatAction,
    val label: String,
    val contentDescriptionRes: Int,
)

private val MarkdownToolbarItems =
    listOf(
        ToolbarActionItem(MarkdownFormatAction.HEADING, "H", R.string.designsystem_composer_format_heading_cd),
        ToolbarActionItem(MarkdownFormatAction.BOLD, "B", R.string.designsystem_composer_format_bold_cd),
        ToolbarActionItem(MarkdownFormatAction.ITALIC, "I", R.string.designsystem_composer_format_italic_cd),
        ToolbarActionItem(
            MarkdownFormatAction.STRIKETHROUGH,
            "S",
            R.string.designsystem_composer_format_strikethrough_cd,
        ),
        ToolbarActionItem(MarkdownFormatAction.INLINE_CODE, "`", R.string.designsystem_composer_format_inline_code_cd),
        ToolbarActionItem(MarkdownFormatAction.CODE_BLOCK, "</>", R.string.designsystem_composer_format_code_block_cd),
        ToolbarActionItem(MarkdownFormatAction.QUOTE, ">", R.string.designsystem_composer_format_quote_cd),
        ToolbarActionItem(MarkdownFormatAction.BULLET_LIST, "•", R.string.designsystem_composer_format_bullet_list_cd),
        ToolbarActionItem(MarkdownFormatAction.TASK_LIST, "☑", R.string.designsystem_composer_format_task_list_cd),
        ToolbarActionItem(MarkdownFormatAction.LINK, "Link", R.string.designsystem_composer_format_link_cd),
    )

/**
 * Shared horizontally scrollable Markdown formatting toolbar with optional saved replies trigger.
 * Every button enforces at least a 48dp touch target via [LitHubTouchTarget] / [LitHubIconButton].
 */
@Composable
fun LitHubMarkdownFormattingToolbar(
    onFormatAction: (MarkdownFormatAction) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showSavedRepliesAction: Boolean = false,
    onSavedRepliesClick: (() -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(extended.codeWell)
                .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showSavedRepliesAction && onSavedRepliesClick != null) {
            val savedRepliesCd = stringResource(R.string.designsystem_composer_saved_replies_cd)
            LitHubIconButton(
                onClick = onSavedRepliesClick,
                enabled = enabled,
                onClickLabel = savedRepliesCd,
            ) {
                Icon(
                    imageVector = LitHubIcons.EditNote,
                    contentDescription = savedRepliesCd,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LitHubTouchTargetClusterSpacing),
        ) {
            MarkdownToolbarItems.forEach { item ->
                val cd = stringResource(item.contentDescriptionRes)
                LitHubTouchTarget(
                    onClick = { onFormatAction(item.action) },
                    enabled = enabled,
                    role = Role.Button,
                    onClickLabel = cd,
                    modifier = Modifier.semantics { contentDescription = cd },
                ) {
                    Text(
                        text = item.label,
                        style =
                            MaterialTheme.typography.labelMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        color =
                            if (enabled) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                extended.textTertiary
                            },
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
        }
    }
}

/**
 * Compact IME-safe autocomplete suggestion surface anchored inside the composer column
 * so it never obscures the active text line or breaks docked insets.
 */
@Composable
fun LitHubComposerSuggestionPopup(
    triggerKind: ComposerTriggerKind,
    suggestions: List<ComposerSuggestion>,
    isLoading: Boolean,
    onSelect: (ComposerSuggestion) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val visibleSuggestions = remember(suggestions) { suggestions.take(MAX_INLINE_SUGGESTIONS) }
    val headerLabel =
        when (triggerKind) {
            ComposerTriggerKind.MENTION -> stringResource(R.string.designsystem_composer_suggestions_mentions)
            ComposerTriggerKind.REFERENCE -> stringResource(R.string.designsystem_composer_suggestions_references)
        }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = LitHubControlShape,
        color = litHubOverlayContainerColor(),
        border = BorderStroke(0.5.dp, extended.hairline),
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = headerLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = extended.textTertiary,
                    )
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 1.5.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                val dismissCd = stringResource(R.string.designsystem_composer_suggestions_dismiss_cd)
                LitHubIconButton(
                    onClick = onDismiss,
                    onClickLabel = dismissCd,
                ) {
                    Icon(
                        imageVector = LitHubIcons.Close,
                        contentDescription = dismissCd,
                        tint = extended.textTertiary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            LitHubHairlineDivider()
            if (visibleSuggestions.isEmpty() && isLoading) {
                Text(
                    text = stringResource(R.string.designsystem_composer_suggestions_loading),
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.textTertiary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
            } else {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = SuggestionPopupMaxHeight)
                            .verticalScroll(rememberScrollState()),
                ) {
                    visibleSuggestions.forEachIndexed { index, suggestion ->
                        ComposerSuggestionRow(
                            suggestion = suggestion,
                            onClick = { onSelect(suggestion) },
                        )
                        if (index < visibleSuggestions.lastIndex) {
                            LitHubHairlineDivider(startIndent = 12.dp, endIndent = 12.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComposerSuggestionRow(
    suggestion: ComposerSuggestion,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = LitHubMinTouchTargetSize)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (suggestion.kind) {
            ComposerSuggestionKind.USER -> {
                LitHubAvatar(
                    avatarUrl = suggestion.avatarUrl,
                    fallbackName = suggestion.primaryText.removePrefix("@"),
                    size = 24.dp,
                )
            }
            ComposerSuggestionKind.ISSUE -> {
                Icon(
                    imageVector = LitHubIcons.IssueOpened,
                    contentDescription = null,
                    tint = extended.emerald,
                    modifier = Modifier.size(18.dp),
                )
            }
            ComposerSuggestionKind.PULL_REQUEST -> {
                Icon(
                    imageVector = LitHubIcons.GitPullRequest,
                    contentDescription = null,
                    tint = extended.purple,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = suggestion.primaryText,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (suggestion.secondaryText.isNotBlank()) {
                Text(
                    text = suggestion.secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        val badge = suggestion.badgeText?.takeIf { it.isNotBlank() }
        if (badge != null) {
            Text(
                text = badge,
                style = LitHubMetaTextStyle,
                color = extended.textTertiary,
                maxLines = 1,
            )
        }
    }
}

/**
 * Shared modal bottom sheet for picking a [SavedReply] to insert at the active cursor position.
 * Displays a filter input when replies exist and a Settings shortcut when empty.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LitHubSavedRepliesPickerSheet(
    savedReplies: List<SavedReply>,
    onSelect: (SavedReply) -> Unit,
    onDismiss: () -> Unit,
    onOpenSettings: (() -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    var filterQuery by remember { mutableStateOf("") }
    val filteredReplies =
        remember(savedReplies, filterQuery) {
            val needle = filterQuery.trim()
            if (needle.isEmpty()) {
                savedReplies
            } else {
                savedReplies.filter { reply ->
                    reply.title.contains(needle, ignoreCase = true) ||
                        reply.body.contains(needle, ignoreCase = true)
                }
            }
        }

    LitHubModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.designsystem_composer_saved_replies_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (onOpenSettings != null && savedReplies.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onOpenSettings()
                        },
                    ) {
                        Text(text = stringResource(R.string.designsystem_composer_saved_replies_manage))
                    }
                }
            }

            if (savedReplies.isEmpty()) {
                SavedRepliesEmptyContent(
                    onOpenSettings =
                        onOpenSettings?.let { open ->
                            {
                                onDismiss()
                                open()
                            }
                        },
                )
            } else {
                LitHubOutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    placeholder = {
                        Text(stringResource(R.string.designsystem_composer_saved_replies_filter_placeholder))
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (filteredReplies.isEmpty()) {
                    Text(
                        text = stringResource(R.string.designsystem_composer_saved_replies_no_match),
                        style = MaterialTheme.typography.bodyMedium,
                        color = extended.textTertiary,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                } else {
                    LazyColumn(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = SavedRepliesSheetMaxHeight),
                    ) {
                        items(filteredReplies, key = { it.id }) { reply ->
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = LitHubMinTouchTargetSize)
                                        .clickable(role = Role.Button) { onSelect(reply) }
                                        .padding(vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = reply.title,
                                    style =
                                        MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = reply.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            LitHubHairlineDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedRepliesEmptyContent(onOpenSettings: (() -> Unit)?) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = LitHubIcons.EditNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(28.dp),
        )
        Text(
            text = stringResource(R.string.designsystem_composer_saved_replies_empty_title),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.designsystem_composer_saved_replies_empty_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (onOpenSettings != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onOpenSettings,
                shape = LitHubControlShape,
            ) {
                Icon(
                    imageVector = LitHubIcons.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.designsystem_composer_saved_replies_open_settings))
            }
        }
    }
}

/**
 * Shared stateless Markdown composer primitive operating on [TextFieldValue] and [SavedReply].
 *
 * Provides a Write/Preview toggle powered by [LitHubMarkdown], a full formatting toolbar,
 * a saved replies picker bottom sheet, and inline `@mention`/`#reference` autocomplete.
 */
@Composable
fun LitHubMarkdownComposer(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(R.string.designsystem_comments_textarea_placeholder),
    enabled: Boolean = true,
    minEditorHeight: Dp = 180.dp,
    fillAvailableHeight: Boolean = false,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    focusRequester: FocusRequester = remember { FocusRequester() },
    savedReplies: List<SavedReply> = emptyList(),
    showSavedRepliesAction: Boolean = true,
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    suggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingSuggestions: Boolean = false,
    onTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
    horizontalContentPadding: Dp = 16.dp,
    baseWebUrl: String? = null,
    onLinkClick: ((String) -> Unit)? = null,
    onUserClick: ((String) -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    var isPreview by rememberSaveable { mutableStateOf(false) }
    var isSavedRepliesOpen by remember { mutableStateOf(false) }
    var dismissedTrigger by remember { mutableStateOf<ComposerTriggerToken?>(null) }

    val detectedTrigger =
        remember(value, isPreview, enabled) {
            if (!isPreview && enabled) detectComposerTrigger(value) else null
        }
    val activeTrigger =
        if (detectedTrigger != null && detectedTrigger != dismissedTrigger) {
            detectedTrigger
        } else {
            null
        }

    LaunchedEffect(detectedTrigger) {
        if (detectedTrigger == null || detectedTrigger != dismissedTrigger) {
            if (detectedTrigger == null) {
                dismissedTrigger = null
            }
        }
    }
    LaunchedEffect(activeTrigger) {
        onTriggerChanged?.invoke(activeTrigger)
    }

    val applyAndFocus: (TextFieldValue) -> Unit = { updated ->
        isPreview = false
        onValueChange(updated)
        runCatching { focusRequester.requestFocus() }.fold(onSuccess = {}, onFailure = {})
    }

    Column(modifier = modifier.fillMaxWidth()) {
        MarkdownWritePreviewTabs(
            isPreview = isPreview,
            onSelectPreview = { isPreview = it },
            horizontalPadding = horizontalContentPadding,
        )
        LitHubHairlineDivider()

        val editorBoxModifier =
            if (fillAvailableHeight) {
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            } else {
                Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = minEditorHeight)
            }

        Box(
            modifier =
                editorBoxModifier
                    .clickable(enabled = enabled && !isPreview) {
                        runCatching { focusRequester.requestFocus() }.fold(onSuccess = {}, onFailure = {})
                    }.padding(horizontal = horizontalContentPadding, vertical = 12.dp),
        ) {
            if (isPreview) {
                if (value.text.isBlank()) {
                    Text(
                        text = stringResource(R.string.designsystem_composer_nothing_to_preview),
                        style = MaterialTheme.typography.bodyMedium,
                        color = extended.textTertiary,
                    )
                } else {
                    LitHubMarkdown(
                        markdown = value.text,
                        baseWebUrl = baseWebUrl,
                        onLinkClick = onLinkClick,
                        onUserClick = onUserClick,
                    )
                }
            } else {
                if (value.text.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = textStyle,
                        color = extended.textTertiary,
                    )
                }
                val editorState =
                    rememberTextFieldState(
                        initialText = value.text,
                        initialSelection = value.selection,
                    )
                val currentValue by rememberUpdatedState(value)
                val currentOnValueChange by rememberUpdatedState(onValueChange)
                val currentDismissedTrigger by rememberUpdatedState(dismissedTrigger)
                LaunchedEffect(value) {
                    val currentText = editorState.text.toString()
                    if (currentText != value.text || editorState.selection != value.selection) {
                        val safeStart = value.selection.start.coerceIn(0, value.text.length)
                        val safeEnd = value.selection.end.coerceIn(0, value.text.length)
                        editorState.edit {
                            if (currentText != value.text) {
                                replace(0, length, value.text)
                            }
                            selection = TextRange(safeStart, safeEnd)
                        }
                    }
                }
                LaunchedEffect(editorState) {
                    snapshotFlow {
                        TextFieldValue(
                            text = editorState.text.toString(),
                            selection = editorState.selection,
                        )
                    }.collect { next ->
                        if (next.text != currentValue.text || next.selection != currentValue.selection) {
                            if (currentDismissedTrigger != null &&
                                detectComposerTrigger(next) != currentDismissedTrigger
                            ) {
                                dismissedTrigger = null
                            }
                            currentOnValueChange(next)
                        }
                    }
                }
                BasicTextField(
                    state = editorState,
                    enabled = enabled,
                    textStyle = textStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions =
                        KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                        ),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = minEditorHeight)
                            .focusRequester(focusRequester)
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
                )
            }
        }

        val showSuggestions = activeTrigger != null && (suggestions.isNotEmpty() || isLoadingSuggestions)
        AnimatedVisibility(visible = showSuggestions) {
            activeTrigger?.let { trigger ->
                LitHubComposerSuggestionPopup(
                    triggerKind = trigger.kind,
                    suggestions = suggestions,
                    isLoading = isLoadingSuggestions,
                    onSelect = { suggestion ->
                        val updated = applyComposerSuggestion(value, trigger, suggestion.insertToken)
                        dismissedTrigger = null
                        applyAndFocus(updated)
                    },
                    onDismiss = {
                        dismissedTrigger = trigger
                        onTriggerChanged?.invoke(null)
                    },
                    modifier = Modifier.padding(horizontal = horizontalContentPadding, vertical = 6.dp),
                )
            }
        }

        if (!isPreview) {
            LitHubHairlineDivider()
            LitHubMarkdownFormattingToolbar(
                onFormatAction = { action ->
                    applyAndFocus(applyMarkdownFormat(value, action))
                },
                enabled = enabled,
                showSavedRepliesAction = showSavedRepliesAction,
                onSavedRepliesClick = { isSavedRepliesOpen = true },
            )
        }
    }

    if (isSavedRepliesOpen) {
        LitHubSavedRepliesPickerSheet(
            savedReplies = savedReplies,
            onSelect = { reply ->
                isSavedRepliesOpen = false
                applyAndFocus(insertSnippetAtCursor(value, reply.body))
            },
            onDismiss = { isSavedRepliesOpen = false },
            onOpenSettings = onOpenSavedRepliesSettings,
        )
    }
}

/**
 * Convenience overload of [LitHubMarkdownComposer] for callers managing plain [String] drafts.
 */
@Composable
fun LitHubMarkdownComposer(
    text: String,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(R.string.designsystem_comments_textarea_placeholder),
    enabled: Boolean = true,
    minEditorHeight: Dp = 180.dp,
    fillAvailableHeight: Boolean = false,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    focusRequester: FocusRequester = remember { FocusRequester() },
    cursorToStartRequestId: Int = 0,
    savedReplies: List<SavedReply> = emptyList(),
    showSavedRepliesAction: Boolean = true,
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    suggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingSuggestions: Boolean = false,
    onTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
    horizontalContentPadding: Dp = 16.dp,
    baseWebUrl: String? = null,
    onLinkClick: ((String) -> Unit)? = null,
    onUserClick: ((String) -> Unit)? = null,
) {
    var textFieldValue by remember {
        mutableStateOf(
            TextFieldValue(
                text = text,
                selection = TextRange(if (cursorToStartRequestId > 0) 0 else text.length),
            ),
        )
    }
    LaunchedEffect(text, cursorToStartRequestId) {
        if (textFieldValue.text != text) {
            val targetSelection = if (cursorToStartRequestId > 0) 0 else text.length
            textFieldValue = TextFieldValue(text = text, selection = TextRange(targetSelection))
        } else if (cursorToStartRequestId > 0 && textFieldValue.selection.start != 0) {
            textFieldValue = textFieldValue.copy(selection = TextRange(0))
        }
    }

    LitHubMarkdownComposer(
        value = textFieldValue,
        onValueChange = { next ->
            textFieldValue = next
            if (next.text != text) {
                onTextChange(next.text)
            }
        },
        modifier = modifier,
        placeholder = placeholder,
        enabled = enabled,
        minEditorHeight = minEditorHeight,
        fillAvailableHeight = fillAvailableHeight,
        textStyle = textStyle,
        focusRequester = focusRequester,
        savedReplies = savedReplies,
        showSavedRepliesAction = showSavedRepliesAction,
        onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
        suggestions = suggestions,
        isLoadingSuggestions = isLoadingSuggestions,
        onTriggerChanged = onTriggerChanged,
        horizontalContentPadding = horizontalContentPadding,
        baseWebUrl = baseWebUrl,
        onLinkClick = onLinkClick,
        onUserClick = onUserClick,
    )
}

@Composable
private fun MarkdownWritePreviewTabs(
    isPreview: Boolean,
    onSelectPreview: (Boolean) -> Unit,
    horizontalPadding: Dp,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LitHubTouchTargetClusterSpacing),
    ) {
        LitHubTouchTarget(
            onClick = { onSelectPreview(false) },
            role = Role.Tab,
            modifier = Modifier.semantics { selected = !isPreview },
        ) {
            Text(
                text = stringResource(R.string.designsystem_comments_write),
                style =
                    MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (!isPreview) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                color = if (!isPreview) MaterialTheme.colorScheme.onSurface else extended.textTertiary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        LitHubTouchTarget(
            onClick = { onSelectPreview(true) },
            role = Role.Tab,
            modifier = Modifier.semantics { selected = isPreview },
        ) {
            Text(
                text = stringResource(R.string.designsystem_comments_preview),
                style =
                    MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isPreview) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                color = if (isPreview) MaterialTheme.colorScheme.onSurface else extended.textTertiary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}
