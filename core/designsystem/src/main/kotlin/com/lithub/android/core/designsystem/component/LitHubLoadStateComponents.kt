package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubExtendedColors
import com.lithub.android.core.designsystem.theme.LitHubTheme

private const val INLINE_STATUS_DARK_CONTAINER_ALPHA = 0.72f
private const val INLINE_STATUS_LIGHT_CONTAINER_ALPHA = 0.75f

/**
 * Semantic tone for [LitHubInlineStatusPill].
 */
enum class LitHubInlineStatusTone {
    Error,
    Warning,
}

internal data class LitHubInlineStatusColors(
    val containerColor: Color,
    val iconTint: Color,
)

internal fun resolveInlineStatusColors(
    extended: LitHubExtendedColors,
    tone: LitHubInlineStatusTone,
): LitHubInlineStatusColors {
    val alpha =
        if (extended.isDark) {
            INLINE_STATUS_DARK_CONTAINER_ALPHA
        } else {
            INLINE_STATUS_LIGHT_CONTAINER_ALPHA
        }
    return when (tone) {
        LitHubInlineStatusTone.Error ->
            LitHubInlineStatusColors(
                containerColor = extended.coralContainer.copy(alpha = alpha),
                iconTint = extended.coral,
            )
        LitHubInlineStatusTone.Warning ->
            LitHubInlineStatusColors(
                containerColor = extended.amberContainer.copy(alpha = alpha),
                iconTint = extended.amber,
            )
    }
}

/**
 * Quiet, flat 0dp full-width inline status bar shown above cached content or inside
 * modal sheets and forms when a request or validation fails. Announces dynamic messages
 * politely via [Modifier.litHubLiveRegion] and offers an optional 48dp minimum touch
 * target Retry action.
 */
@Composable
fun LitHubInlineStatusPill(
    message: String,
    onRetry: (() -> Unit)? = null,
    retryLabel: String = stringResource(R.string.designsystem_pagination_retry),
    modifier: Modifier = Modifier,
    title: String? = null,
    tone: LitHubInlineStatusTone = LitHubInlineStatusTone.Error,
    maxLines: Int = 2,
) {
    val colors = resolveInlineStatusColors(LitHubTheme.extendedColors, tone)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RectangleShape,
        color = colors.containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = if (onRetry != null) 4.dp else 16.dp, top = 4.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = LitHubIcons.ErrorOutline,
                    contentDescription = null,
                    tint = colors.iconTint,
                    modifier = Modifier.size(18.dp),
                )
                LitHubInlineStatusText(
                    title = title,
                    message = message,
                    maxLines = maxLines,
                    modifier = Modifier.weight(1f),
                )
                if (onRetry != null) {
                    LitHubInlineStatusRetryButton(
                        retryLabel = retryLabel,
                        onRetry = onRetry,
                    )
                }
            }
            LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
        }
    }
}

@Composable
private fun LitHubInlineStatusText(
    title: String?,
    message: String,
    maxLines: Int,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .padding(vertical = 8.dp)
                .semantics(mergeDescendants = true) {}
                .litHubLiveRegion(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LitHubInlineStatusRetryButton(
    retryLabel: String,
    onRetry: () -> Unit,
) {
    TextButton(
        onClick = onRetry,
        shape = RectangleShape,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        colors =
            ButtonDefaults.textButtonColors(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.primary,
            ),
        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
    ) {
        Text(
            text = retryLabel,
            style =
                MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                ),
            maxLines = 1,
        )
    }
}

/**
 * Compact, flat 0dp hairline-separated section error row for failed sections that
 * have no cached data. Displays a clear failure reason and a 48dp minimum touch
 * target Retry action directly inline on the canvas.
 */
@Composable
fun LitHubSectionErrorRow(
    title: String,
    message: String,
    onRetry: (() -> Unit)? = null,
    retryLabel: String = stringResource(R.string.designsystem_pagination_retry),
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background),
    ) {
        LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = if (onRetry != null) 4.dp else 16.dp, top = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LitHubSectionErrorRowBody(
                title = title,
                message = message,
                iconTint = extended.coral,
                modifier = Modifier.weight(1f),
            )
            if (onRetry != null) {
                LitHubSectionErrorRetryButton(
                    retryLabel = retryLabel,
                    onRetry = onRetry,
                )
            }
        }
        LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
    }
}

@Composable
private fun LitHubSectionErrorRowBody(
    title: String,
    message: String,
    iconTint: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = LitHubIcons.ErrorOutline,
            contentDescription = null,
            tint = iconTint,
            modifier =
                Modifier
                    .padding(top = 2.dp)
                    .size(18.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LitHubSectionErrorRetryButton(
    retryLabel: String,
    onRetry: () -> Unit,
) {
    TextButton(
        onClick = onRetry,
        shape = RectangleShape,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        colors =
            ButtonDefaults.textButtonColors(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.primary,
            ),
        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
    ) {
        Text(
            text = retryLabel,
            style =
                MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                ),
            maxLines = 1,
        )
    }
}
