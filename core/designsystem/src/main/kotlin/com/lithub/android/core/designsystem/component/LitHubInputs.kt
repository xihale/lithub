package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalZenStatusBarHidden

/**
 * Unified Things 3 × MD3E filter chip with crisp `surfaceContainerLowest` + `1.dp` `outlineVariant`
 * border when unselected and `primaryContainer`/`primary` fill when selected.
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
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier,
        enabled = enabled,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        shape = shape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colorScheme.surfaceContainerLowest,
            labelColor = colorScheme.onSurfaceVariant,
            iconColor = colorScheme.onSurfaceVariant,
            selectedContainerColor = colorScheme.primaryContainer,
            selectedLabelColor = colorScheme.primary,
            selectedLeadingIconColor = colorScheme.primary,
            selectedTrailingIconColor = colorScheme.primary,
            disabledContainerColor = colorScheme.surfaceContainerLowest.copy(alpha = 0.5f),
            disabledLabelColor = colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            disabledLeadingIconColor = colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            disabledTrailingIconColor = colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
        ),
        elevation = FilterChipDefaults.filterChipElevation(
            elevation = 0.dp,
            pressedElevation = 0.dp,
            focusedElevation = 0.dp,
            hoveredElevation = 0.dp,
            draggedElevation = 0.dp,
            disabledElevation = 0.dp,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = enabled,
            selected = selected,
            borderColor = colorScheme.outlineVariant,
            selectedBorderColor = colorScheme.primary.copy(alpha = 0.30f),
            disabledBorderColor = colorScheme.outlineVariant.copy(alpha = 0.5f),
            disabledSelectedBorderColor = colorScheme.primary.copy(alpha = 0.20f),
            borderWidth = 1.dp,
            selectedBorderWidth = 1.dp,
        ),
        interactionSource = interactionSource,
    )
}

/**
 * Unified Things 3 × MD3E outlined text field with `8.dp` corners, `outlineVariant` unfocused
 * hairline border, `primary` focused border, and crisp `surfaceContainerLowest` fill.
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
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    interactionSource: MutableInteractionSource? = null,
    shape: Shape = LitHubControlShape,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extended = LitHubTheme.extendedColors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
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
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        interactionSource = interactionSource,
        shape = shape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colorScheme.surfaceContainerLowest,
            unfocusedContainerColor = colorScheme.surfaceContainerLowest,
            disabledContainerColor = colorScheme.surfaceContainerLow,
            errorContainerColor = colorScheme.surfaceContainerLowest,
            focusedBorderColor = colorScheme.primary,
            unfocusedBorderColor = colorScheme.outlineVariant,
            disabledBorderColor = colorScheme.outlineVariant.copy(alpha = 0.5f),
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
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun defaultLitHubTopAppBarWindowInsets(): WindowInsets {
    val defaultInsets = TopAppBarDefaults.windowInsets
    return if (LocalZenStatusBarHidden.current) {
        defaultInsets.only(WindowInsetsSides.Horizontal)
    } else {
        defaultInsets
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
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    TopAppBar(
        title = title,
        modifier = modifier,
        navigationIcon = navigationIcon,
        actions = actions,
        windowInsets = windowInsets,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = colorScheme.background,
            scrolledContainerColor = colorScheme.background,
            navigationIconContentColor = colorScheme.onSurface,
            titleContentColor = colorScheme.onSurface,
            actionIconContentColor = colorScheme.onSurfaceVariant,
        ),
        scrollBehavior = scrollBehavior,
    )
}

/**
 * Convenience [LitHubTopAppBar] overload for standard detail screens with title, optional
 * subtitle, and optional back button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LitHubTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    windowInsets: WindowInsets = defaultLitHubTopAppBarWindowInsets(),
    scrollBehavior: TopAppBarScrollBehavior? = null,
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
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
        actions = actions,
        windowInsets = windowInsets,
        scrollBehavior = scrollBehavior,
    )
}
