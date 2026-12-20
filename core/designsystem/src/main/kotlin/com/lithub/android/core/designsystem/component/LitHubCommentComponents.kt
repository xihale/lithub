package com.lithub.android.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCardShape
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubPillShape
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.ThemeContrast
import com.lithub.android.core.designsystem.theme.tabularNumbers

/**
 * Quiet editorial section header for comment lists across commits, issues, discussions, and gists.
 * Displays an optional tabular count pill only when [count] > 0.
 */
@Composable
fun LitHubCommentSectionHeader(
    title: String = "Comments",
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
            Box(
                modifier = Modifier
                    .clip(LitHubPillShape)
                    .background(extended.surfaceInset)
                    .padding(horizontal = 7.dp, vertical = 1.5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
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
    title: String = "No comments yet",
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val contrast = LitHubTheme.themeContrast
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = LitHubCardShape,
        color = extended.codeWell,
        border = if (contrast != ThemeContrast.STANDARD) {
            BorderStroke(0.5.dp, extended.cardBorder)
        } else {
            null
        },
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(LitHubPillShape)
                    .background(extended.surfaceInset),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = LitHubIcons.ChatBubbleOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.textTertiary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Compact grouped loading card matching [LitHubCommentEmptyCard].
 */
@Composable
fun LitHubCommentLoadingCard(
    label: String = "Loading comments…",
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val contrast = LitHubTheme.themeContrast
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = LitHubCardShape,
        color = extended.codeWell,
        border = if (contrast != ThemeContrast.STANDARD) {
            BorderStroke(0.5.dp, extended.cardBorder)
        } else {
            null
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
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
    val contrast = LitHubTheme.themeContrast
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = LitHubCardShape,
        color = extended.coralContainer.copy(alpha = 0.45f),
        border = if (contrast != ThemeContrast.STANDARD) {
            BorderStroke(0.5.dp, extended.coral.copy(alpha = 0.35f))
        } else {
            null
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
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
                    text = "Retry",
                    style = MaterialTheme.typography.labelLarge,
                    color = extended.coral,
                )
            }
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
    placeholder: String = "Add a comment…",
    isPosting: Boolean = false,
    errorMessage: String? = null,
    focusRequester: FocusRequester? = null,
    docked: Boolean = true,
    applyBottomInsets: Boolean = docked,
    maxLines: Int = 5,
    submitContentDescription: String = "Post comment",
    contextBanner: (@Composable () -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val contrast = LitHubTheme.themeContrast
    val haptics = rememberLitHubHaptics()
    var isFocused by remember { mutableStateOf(false) }
    val canSubmit = draft.isNotBlank() && !isPosting

    val borderColor by animateColorAsState(
        targetValue = when {
            errorMessage != null -> extended.coral.copy(alpha = 0.65f)
            isFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.60f)
            contrast != ThemeContrast.STANDARD -> extended.cardBorder
            else -> Color.Transparent
        },
        animationSpec = LitHubMotion.ColorSpec,
        label = "comment_composer_border",
    )
    val sendContainerColor by animateColorAsState(
        targetValue = when {
            canSubmit -> MaterialTheme.colorScheme.primary
            isPosting -> MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        },
        animationSpec = LitHubMotion.ColorSpec,
        label = "comment_send_bg",
    )
    val sendContentColor by animateColorAsState(
        targetValue = when {
            canSubmit || isPosting -> MaterialTheme.colorScheme.onPrimary
            else -> extended.textTertiary
        },
        animationSpec = LitHubMotion.ColorSpec,
        label = "comment_send_fg",
    )

    val outerModifier = modifier
        .fillMaxWidth()
        .then(if (docked) Modifier.background(MaterialTheme.colorScheme.background) else Modifier)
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
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(extended.hairline),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (docked) {
                        Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    } else {
                        Modifier
                    },
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (contextBanner != null) {
                contextBanner()
            }

            if (errorMessage != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(0.dp),
                    color = extended.coralContainer.copy(alpha = 0.55f),
                    border = if (contrast != ThemeContrast.STANDARD) {
                        BorderStroke(0.5.dp, extended.coral.copy(alpha = 0.30f))
                    } else {
                        null
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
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
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(0.dp),
                color = extended.codeWell,
                border = if (isFocused || errorMessage != null || contrast != ThemeContrast.STANDARD) {
                    BorderStroke(if (isFocused) 1.dp else 0.5.dp, borderColor)
                } else {
                    null
                },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        val fieldModifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (focusRequester != null) {
                                    Modifier.focusRequester(focusRequester)
                                } else {
                                    Modifier
                                },
                            )
                            .onFocusChanged { isFocused = it.isFocused }
                        BasicTextField(
                            value = draft,
                            onValueChange = onDraftChange,
                            enabled = !isPosting,
                            maxLines = maxLines,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                            ),
                            modifier = fieldModifier,
                            decorationBox = { innerTextField ->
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

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(LitHubPillShape)
                            .background(sendContainerColor)
                            .clickable(
                                enabled = canSubmit,
                                role = Role.Button,
                                onClickLabel = submitContentDescription,
                            ) {
                                haptics.confirm()
                                onSubmit()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isPosting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = sendContentColor,
                            )
                        } else {
                            Icon(
                                imageVector = LitHubIcons.ArrowUpward,
                                contentDescription = submitContentDescription,
                                tint = sendContentColor,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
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
    placeholder: String = "Write a comment…",
    enabled: Boolean = true,
    minLines: Int = 2,
    maxLines: Int = 6,
    focusRequester: FocusRequester? = null,
) {
    val extended = LitHubTheme.extendedColors
    val contrast = LitHubTheme.themeContrast
    var isFocused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.60f)
            contrast != ThemeContrast.STANDARD -> extended.cardBorder
            else -> Color.Transparent
        },
        animationSpec = LitHubMotion.ColorSpec,
        label = "comment_textarea_border",
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = LitHubCardShape,
        color = extended.codeWell,
        border = if (isFocused || contrast != ThemeContrast.STANDARD) {
            BorderStroke(if (isFocused) 1.dp else 0.5.dp, borderColor)
        } else {
            null
        },
    ) {
        val fieldModifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .then(
                if (focusRequester != null) {
                    Modifier.focusRequester(focusRequester)
                } else {
                    Modifier
                },
            )
            .onFocusChanged { isFocused = it.isFocused }

        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            minLines = minLines,
            maxLines = maxLines,
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.5f),
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
            ),
            modifier = fieldModifier,
            decorationBox = { innerTextField ->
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
