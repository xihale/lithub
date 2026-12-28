package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalZenStatusBarHidden
import com.lithub.android.core.designsystem.theme.ThemeContrast

/**
 * Unified flat filter chip with quiet `subtlePill` fill when unselected and
 * `primaryContainer`/`primary` fill when selected. Borders appear only in
 * [ThemeContrast.MEDIUM] / [ThemeContrast.HIGH].
 */
@Composable
fun LitHubFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    shape: Shape = LitHubControlShape,
    interactionSource: MutableInteractionSource? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LitHubTheme.extendedColors
    val contrast = LitHubTheme.themeContrast
    val chipBorder =
        if (contrast == ThemeContrast.STANDARD) {
            null
        } else {
            val strokeWidth = if (contrast == ThemeContrast.HIGH) 1.dp else 0.5.dp
            FilterChipDefaults.filterChipBorder(
                enabled = enabled,
                selected = selected,
                borderColor = extended.cardBorder,
                selectedBorderColor = colorScheme.primary.copy(alpha = 0.35f),
                disabledBorderColor = extended.cardBorder.copy(alpha = 0.5f),
                disabledSelectedBorderColor = colorScheme.primary.copy(alpha = 0.20f),
                borderWidth = strokeWidth,
                selectedBorderWidth = strokeWidth,
            )
        }
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier,
        enabled = enabled,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        shape = shape,
        colors =
            FilterChipDefaults.filterChipColors(
                containerColor = extended.subtlePill,
                labelColor = colorScheme.onSurfaceVariant,
                iconColor = colorScheme.onSurfaceVariant,
                selectedContainerColor = colorScheme.primaryContainer,
                selectedLabelColor = colorScheme.primary,
                selectedLeadingIconColor = colorScheme.primary,
                selectedTrailingIconColor = colorScheme.primary,
                disabledContainerColor = extended.subtlePill.copy(alpha = 0.5f),
                disabledLabelColor = colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                disabledLeadingIconColor = colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                disabledTrailingIconColor = colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            ),
        elevation =
            FilterChipDefaults.filterChipElevation(
                elevation = 0.dp,
                pressedElevation = 0.dp,
                focusedElevation = 0.dp,
                hoveredElevation = 0.dp,
                draggedElevation = 0.dp,
                disabledElevation = 0.dp,
            ),
        border = chipBorder,
        interactionSource = interactionSource,
    )
}

/**
 * Shared flat segmented control with `0.dp` corners (`LitHubControlShape`), `segmentedTrack`
 * background, lifted `segmentedActive` active segment with hairline border, `48.dp` minimum
 * touch targets, and semantic `segmentTick()` haptic feedback.
 */
@Composable
fun LitHubSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    disabledIndices: Set<Int> = emptySet(),
    segmentHorizontalPadding: Dp = 10.dp,
) {
    val extended = LitHubTheme.extendedColors
    val contrast = LitHubTheme.themeContrast
    val hapticFeedbackEnabled = LitHubTheme.hapticFeedbackEnabled
    val haptics = rememberLitHubHaptics()
    val borderWidth = if (contrast == ThemeContrast.HIGH) 1.dp else 0.5.dp
    val activeShadowElevation = if (extended.isDark) 0.dp else 1.dp

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(LitHubControlShape)
                .background(extended.segmentedTrack)
                .padding(3.dp)
                .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val isOptionEnabled = enabled && index !in disabledIndices
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .then(
                            if (selected && activeShadowElevation > 0.dp) {
                                Modifier.shadow(
                                    elevation = activeShadowElevation,
                                    shape = LitHubControlShape,
                                    clip = false,
                                )
                            } else {
                                Modifier
                            },
                        ).clip(LitHubControlShape)
                        .then(
                            if (selected) {
                                Modifier
                                    .background(extended.segmentedActive)
                                    .border(borderWidth, extended.cardBorder, LitHubControlShape)
                            } else {
                                Modifier
                            },
                        ).selectable(
                            selected = selected,
                            enabled = isOptionEnabled,
                            role = Role.Tab,
                            onClick = {
                                if (isOptionEnabled && !selected) {
                                    if (hapticFeedbackEnabled) haptics.segmentTick()
                                    onSelect(index)
                                }
                            },
                        ).padding(vertical = 8.dp, horizontal = segmentHorizontalPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style =
                        MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                    color =
                        when {
                            selected -> MaterialTheme.colorScheme.onSurface
                            !isOptionEnabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Unified flat outlined text field backed by [TextFieldState] with `0.dp` corners, quiet recessed
 * `codeWell` fill, and borders shown on focus, error, or [ThemeContrast.MEDIUM] / [ThemeContrast.HIGH].
 */
@Composable
fun LitHubOutlinedTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    prefix: (@Composable () -> Unit)? = null,
    suffix: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    inputTransformation: InputTransformation? = null,
    outputTransformation: OutputTransformation? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.Default,
    interactionSource: MutableInteractionSource? = null,
    shape: Shape = LitHubControlShape,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LitHubTheme.extendedColors
    val contrast = LitHubTheme.themeContrast
    val unfocusedBorder =
        if (contrast == ThemeContrast.STANDARD) {
            Color.Transparent
        } else {
            extended.cardBorder
        }
    OutlinedTextField(
        state = state,
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        textStyle = textStyle,
        label = label?.let { labelContent -> { labelContent() } },
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        prefix = prefix,
        suffix = suffix,
        supportingText = supportingText,
        isError = isError,
        inputTransformation = inputTransformation,
        outputTransformation = outputTransformation,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction,
        lineLimits = lineLimits,
        interactionSource = interactionSource,
        shape = shape,
        colors = litHubOutlinedTextFieldColors(colorScheme, extended, unfocusedBorder),
    )
}

/**
 * Typed overload of [LitHubSegmentedControl] mapping value-label pairs to the index-based
 * implementation. Unmatched [selected] values (such as nullable presets) render unselected.
 */
@Composable
fun <T> LitHubSegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    disabledValues: Set<T> = emptySet(),
    segmentHorizontalPadding: Dp = 10.dp,
) {
    val labels = remember(options) { options.map { it.second } }
    val selectedIndex = options.indexOfFirst { it.first == selected }
    val disabledIndices =
        remember(options, disabledValues) {
            if (disabledValues.isEmpty()) {
                emptySet()
            } else {
                options
                    .mapIndexedNotNull { index, (value, _) ->
                        index.takeIf { value in disabledValues }
                    }.toSet()
            }
        }
    LitHubSegmentedControl(
        options = labels,
        selectedIndex = selectedIndex,
        onSelect = { index ->
            options.getOrNull(index)?.let { (value, _) -> onSelect(value) }
        },
        modifier = modifier,
        enabled = enabled,
        disabledIndices = disabledIndices,
        segmentHorizontalPadding = segmentHorizontalPadding,
    )
}

/**
 * Unified flat outlined text field with `0.dp` corners, quiet recessed `codeWell` fill,
 * and borders shown on focus, error, or [ThemeContrast.MEDIUM] / [ThemeContrast.HIGH].
 */
@Composable
fun LitHubOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    prefix: (@Composable () -> Unit)? = null,
    suffix: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    outputTransformation: OutputTransformation? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    interactionSource: MutableInteractionSource? = null,
    shape: Shape = LitHubControlShape,
) {
    val textFieldState = rememberSyncedTextFieldState(value = value, onValueChange = onValueChange)
    val lineLimits =
        if (singleLine) {
            TextFieldLineLimits.SingleLine
        } else {
            TextFieldLineLimits.MultiLine(minHeightInLines = minLines, maxHeightInLines = maxLines)
        }
    val onKeyboardAction = buildKeyboardActionHandler(keyboardOptions, keyboardActions)
    LitHubOutlinedTextField(
        state = textFieldState,
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        textStyle = textStyle,
        label = label,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        prefix = prefix,
        suffix = suffix,
        supportingText = supportingText,
        isError = isError,
        outputTransformation = outputTransformation,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction,
        lineLimits = lineLimits,
        interactionSource = interactionSource,
        shape = shape,
    )
}

/**
 * Unified recessed search field backed by [TextFieldState] with `0.dp` corners
 * ([LitHubControlShape]), `codeWell` fill, focus-aware and contrast-aware borders per
 * `DESIGN.md`, default [ImeAction.Search] handling, and a built-in 48dp clear button.
 */
@Composable
fun LitHubSearchField(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null,
    onClear: (() -> Unit)? = null,
    clearContentDescription: String = stringResource(R.string.designsystem_search_clear_cd),
    textStyle: TextStyle? = null,
    compact: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable RowScope.() -> Unit)? = null,
    outputTransformation: OutputTransformation? = null,
    focusRequester: FocusRequester? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
) {
    val extended = LitHubTheme.extendedColors
    val contrast = LitHubTheme.themeContrast
    var isFocused by remember { mutableStateOf(false) }
    val resolvedTextStyle =
        textStyle ?: if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium
    val borderStroke =
        litHubSearchFieldBorder(
            isFocused = isFocused,
            contrast = contrast,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedContrastBorderColor = extended.cardBorder,
        )
    val startPadding = if (compact) 10.dp else 12.dp
    val endPadding = if (state.text.isNotEmpty() || trailingContent != null) 4.dp else startPadding

    Surface(
        modifier = modifier.fillMaxWidth().heightIn(min = if (compact) 40.dp else 48.dp),
        shape = LitHubControlShape,
        color = extended.codeWell,
        border = borderStroke,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = startPadding, end = endPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LitHubSearchFieldLeadingIcon(
                isFocused = isFocused,
                compact = compact,
                leadingIcon = leadingIcon,
            )
            Spacer(modifier = Modifier.width(if (compact) 6.dp else 8.dp))
            LitHubSearchFieldTextInput(
                state = state,
                placeholder = placeholder,
                textStyle = resolvedTextStyle,
                compact = compact,
                onSearch = onSearch,
                outputTransformation = outputTransformation,
                focusRequester = focusRequester,
                onFocusChanged = { focused ->
                    isFocused = focused
                    onFocusChanged?.invoke(focused)
                },
                keyboardOptions = keyboardOptions,
            )
            LitHubSearchFieldClearButton(
                state = state,
                compact = compact,
                clearContentDescription = clearContentDescription,
                onClear = onClear,
            )
            trailingContent?.invoke(this)
        }
    }
}

@Composable
private fun LitHubSearchFieldLeadingIcon(
    isFocused: Boolean,
    compact: Boolean,
    leadingIcon: (@Composable () -> Unit)?,
) {
    if (leadingIcon != null) {
        leadingIcon()
    } else {
        Icon(
            imageVector = LitHubIcons.Search,
            contentDescription = null,
            tint = if (isFocused) MaterialTheme.colorScheme.primary else LitHubTheme.extendedColors.textTertiary,
            modifier = Modifier.size(if (compact) 16.dp else 18.dp),
        )
    }
}

@Composable
private fun RowScope.LitHubSearchFieldTextInput(
    state: TextFieldState,
    placeholder: String,
    textStyle: TextStyle,
    compact: Boolean,
    onSearch: (() -> Unit)?,
    outputTransformation: OutputTransformation?,
    focusRequester: FocusRequester?,
    onFocusChanged: (Boolean) -> Unit,
    keyboardOptions: KeyboardOptions,
) {
    val extended = LitHubTheme.extendedColors
    val keyboardController = LocalSoftwareKeyboardController.current
    val verticalTextPadding = if (compact) 8.dp else 10.dp
    BasicTextField(
        state = state,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = textStyle.copy(color = MaterialTheme.colorScheme.onSurface),
        outputTransformation = outputTransformation,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = keyboardOptions,
        onKeyboardAction =
            KeyboardActionHandler {
                if (onSearch != null) {
                    onSearch()
                } else {
                    keyboardController?.hide()
                }
            },
        modifier =
            Modifier
                .weight(1f)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .onFocusChanged { focusState -> onFocusChanged(focusState.isFocused) },
        decorator = { innerTextField ->
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = verticalTextPadding),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (state.text.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = textStyle,
                        color = extended.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                innerTextField()
            }
        },
    )
}

@Composable
private fun LitHubSearchFieldClearButton(
    state: TextFieldState,
    compact: Boolean,
    clearContentDescription: String,
    onClear: (() -> Unit)?,
) {
    if (state.text.isEmpty()) return
    LitHubIconButton(
        onClick = {
            if (onClear != null) {
                onClear()
            } else {
                state.edit { replace(0, length, "") }
            }
        },
    ) {
        Icon(
            imageVector = LitHubIcons.Close,
            contentDescription = clearContentDescription,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(if (compact) 16.dp else 18.dp),
        )
    }
}

/**
 * Hoisted [String] overload of [LitHubSearchField] backed by [rememberSyncedTextFieldState].
 */
@Composable
fun LitHubSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null,
    onClear: (() -> Unit)? = null,
    clearContentDescription: String = stringResource(R.string.designsystem_search_clear_cd),
    textStyle: TextStyle? = null,
    compact: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable RowScope.() -> Unit)? = null,
    outputTransformation: OutputTransformation? = null,
    focusRequester: FocusRequester? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
) {
    val textFieldState = rememberSyncedTextFieldState(value = value, onValueChange = onValueChange)
    LitHubSearchField(
        state = textFieldState,
        placeholder = placeholder,
        modifier = modifier,
        onSearch = onSearch,
        onClear =
            onClear ?: {
                textFieldState.edit { replace(0, length, "") }
                onValueChange("")
            },
        clearContentDescription = clearContentDescription,
        textStyle = textStyle,
        compact = compact,
        leadingIcon = leadingIcon,
        trailingContent = trailingContent,
        outputTransformation = outputTransformation,
        focusRequester = focusRequester,
        onFocusChanged = onFocusChanged,
        keyboardOptions = keyboardOptions,
    )
}

private fun litHubSearchFieldBorder(
    isFocused: Boolean,
    contrast: ThemeContrast,
    focusedBorderColor: Color,
    unfocusedContrastBorderColor: Color,
): BorderStroke? =
    when {
        isFocused -> BorderStroke(1.dp, focusedBorderColor)
        contrast == ThemeContrast.HIGH -> BorderStroke(1.dp, unfocusedContrastBorderColor)
        contrast == ThemeContrast.MEDIUM -> BorderStroke(0.5.dp, unfocusedContrastBorderColor)
        else -> null
    }

@Composable
private fun litHubOutlinedTextFieldColors(
    colorScheme: androidx.compose.material3.ColorScheme,
    extended: com.lithub.android.core.designsystem.theme.LitHubExtendedColors,
    unfocusedBorder: Color,
) = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = extended.codeWell,
    unfocusedContainerColor = extended.codeWell,
    disabledContainerColor = extended.codeWell.copy(alpha = 0.6f),
    errorContainerColor = extended.codeWell,
    focusedBorderColor = colorScheme.primary,
    unfocusedBorderColor = unfocusedBorder,
    disabledBorderColor = unfocusedBorder.copy(alpha = 0.5f),
    errorBorderColor = extended.coral,
    focusedTextColor = colorScheme.onSurface,
    unfocusedTextColor = colorScheme.onSurface,
    disabledTextColor = colorScheme.onSurface.copy(alpha = 0.45f),
    errorTextColor = colorScheme.onSurface,
    cursorColor = colorScheme.primary,
    errorCursorColor = extended.coral,
    focusedLabelColor = colorScheme.primary,
    unfocusedLabelColor = colorScheme.onSurfaceVariant,
    errorLabelColor = extended.coral,
    focusedPlaceholderColor = colorScheme.outline,
    unfocusedPlaceholderColor = colorScheme.outline,
    focusedLeadingIconColor = colorScheme.onSurfaceVariant,
    unfocusedLeadingIconColor = colorScheme.onSurfaceVariant,
    focusedTrailingIconColor = colorScheme.onSurfaceVariant,
    unfocusedTrailingIconColor = colorScheme.onSurfaceVariant,
)

/**
 * Remembers a [TextFieldState] kept in two-way sync with a hoisted [String] [value].
 *
 * External updates replace the buffer and place the cursor at the end; local edits are forwarded
 * via [onValueChange] only when the text differs from the latest [value].
 */
@Composable
fun rememberSyncedTextFieldState(
    value: String,
    onValueChange: (String) -> Unit,
): TextFieldState {
    val textFieldState = rememberTextFieldState(initialText = value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentValue by rememberUpdatedState(value)
    LaunchedEffect(value) {
        if (textFieldState.text.toString() != value) {
            textFieldState.setTextAndPlaceCursorAtEnd(value)
        }
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .collect { updated ->
                if (updated != currentValue) {
                    currentOnValueChange(updated)
                }
            }
    }
    return textFieldState
}

/**
 * Remembers a [TextFieldState] kept in two-way sync with a hoisted [TextFieldValue] [value].
 *
 * External selection-only updates adjust [TextFieldState.selection] without rewriting the text
 * buffer, and selection bounds are clamped to `0..value.text.length`.
 */
@Composable
fun rememberSyncedTextFieldState(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
): TextFieldState {
    val initialSelection =
        TextRange(
            value.selection.start.coerceIn(0, value.text.length),
            value.selection.end.coerceIn(0, value.text.length),
        )
    val textFieldState =
        rememberTextFieldState(
            initialText = value.text,
            initialSelection = initialSelection,
        )
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(value) {
        val currentText = textFieldState.text.toString()
        val safeSelection =
            TextRange(
                value.selection.start.coerceIn(0, value.text.length),
                value.selection.end.coerceIn(0, value.text.length),
            )
        if (currentText != value.text || textFieldState.selection != safeSelection) {
            textFieldState.edit {
                if (currentText != value.text) {
                    replace(0, length, value.text)
                }
                selection = safeSelection
            }
        }
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow {
            TextFieldValue(
                text = textFieldState.text.toString(),
                selection = textFieldState.selection,
            )
        }.collect { next ->
            if (next.text != currentValue.text || next.selection != currentValue.selection) {
                currentOnValueChange(next)
            }
        }
    }
    return textFieldState
}

private fun buildKeyboardActionHandler(
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
): KeyboardActionHandler? {
    if (keyboardActions == KeyboardActions.Default) return null
    return KeyboardActionHandler { performDefaultAction ->
        val handler =
            when (keyboardOptions.imeAction) {
                ImeAction.Done -> keyboardActions.onDone
                ImeAction.Go -> keyboardActions.onGo
                ImeAction.Next -> keyboardActions.onNext
                ImeAction.Previous -> keyboardActions.onPrevious
                ImeAction.Search -> keyboardActions.onSearch
                ImeAction.Send -> keyboardActions.onSend
                else -> null
            }
        if (handler != null) {
            val scope =
                object : androidx.compose.foundation.text.KeyboardActionScope {
                    override fun defaultKeyboardAction(imeAction: ImeAction) {
                        performDefaultAction()
                    }
                }
            scope.handler()
        } else {
            performDefaultAction()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun defaultLitHubTopAppBarWindowInsets(): WindowInsets {
    val defaultInsets = TopAppBarDefaults.windowInsets
    return if (LocalZenStatusBarHidden.current) {
        defaultInsets.only(WindowInsetsSides.Horizontal)
    } else {
        defaultInsets
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
    }
}

/**
 * Unified Things 3 × MD3E top app bar with calm `background` container and scrolled container
 * colors matching [LitHubScreenHeader] and `DESIGN.md`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LitHubTopAppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    windowInsets: WindowInsets = defaultLitHubTopAppBarWindowInsets(),
) {
    val colorScheme = MaterialTheme.colorScheme
    TopAppBar(
        title = title,
        modifier = modifier,
        navigationIcon = navigationIcon,
        actions = actions,
        windowInsets = windowInsets,
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = colorScheme.background,
                scrolledContainerColor = colorScheme.background,
                navigationIconContentColor = colorScheme.onSurface,
                titleContentColor = colorScheme.onSurface,
                actionIconContentColor = colorScheme.onSurfaceVariant,
            ),
    )
}

/**
 * Convenience [LitHubTopAppBar] overload for standard detail screens with title, optional
 * subtitle, and optional back button.
 */
@Composable
fun LitHubTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    windowInsets: WindowInsets = defaultLitHubTopAppBarWindowInsets(),
) {
    LitHubTopAppBar(
        title = {
            if (subtitle.isNullOrBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        modifier = modifier,
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = LitHubIcons.ArrowBack,
                        contentDescription = stringResource(R.string.designsystem_action_back),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
        actions = actions,
        windowInsets = windowInsets,
    )
}
