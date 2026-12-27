package com.lithub.android.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCodeShape
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme

/**
 * Shared flat, full-width (`0dp` [LitHubCodeShape]) offline sync status banner per DESIGN.md §4.1–4.2.
 *
 * Displays pending and/or failed offline outbox counts with a `>= 48dp` interactive touch target
 * that navigates directly to Sync and Cache recovery controls. Respects [LitHubTheme.reducedMotion].
 */
@Composable
fun LitHubOfflineSyncBanner(
    pendingCount: Int,
    failedCount: Int,
    onOpenSyncSettings: () -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
) {
    val visible = pendingCount > 0 || failedCount > 0
    val reducedMotion = LitHubTheme.reducedMotion
    val extended = LitHubTheme.extendedColors
    val hasFailed = failedCount > 0

    val resolvedMessage =
        if (visible) {
            message ?: defaultOfflineSyncBannerMessage(pendingCount = pendingCount, failedCount = failedCount)
        } else {
            ""
        }
    var lastMessage by remember { mutableStateOf("") }
    if (resolvedMessage.isNotEmpty()) {
        lastMessage = resolvedMessage
    }

    val accent by animateColorAsState(
        targetValue = if (hasFailed) extended.coral else extended.amber,
        animationSpec = LitHubMotion.colorSpec(reducedMotion),
        label = "offline-sync-banner-accent",
    )

    AnimatedVisibility(
        visible = visible,
        enter =
            if (reducedMotion) {
                EnterTransition.None
            } else {
                expandVertically(animationSpec = LitHubMotion.DefaultSizeSpatialSpec) +
                    fadeIn(animationSpec = LitHubMotion.FastFloatEffectsSpec)
            },
        exit =
            if (reducedMotion) {
                ExitTransition.None
            } else {
                shrinkVertically(animationSpec = LitHubMotion.DefaultSizeSpatialSpec) +
                    fadeOut(animationSpec = LitHubMotion.ExitFloatEffectsSpec)
            },
        modifier = modifier.fillMaxWidth(),
    ) {
        LitHubOfflineSyncBannerSurface(
            accent = accent,
            hasFailed = hasFailed,
            displayMessage = resolvedMessage.ifEmpty { lastMessage },
            onOpenSyncSettings = onOpenSyncSettings,
        )
    }
}

@Composable
private fun LitHubOfflineSyncBannerSurface(
    accent: androidx.compose.ui.graphics.Color,
    hasFailed: Boolean,
    displayMessage: String,
    onOpenSyncSettings: () -> Unit,
) {
    Surface(
        onClick = onOpenSyncSettings,
        modifier =
            Modifier
                .fillMaxWidth()
                .sizeIn(
                    minWidth = LitHubMinTouchTargetSize,
                    minHeight = LitHubMinTouchTargetSize,
                ),
        shape = LitHubCodeShape,
        color = accent.copy(alpha = 0.08f),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .sizeIn(minHeight = LitHubMinTouchTargetSize)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = if (hasFailed) LitHubIcons.ErrorOutline else LitHubIcons.Sync,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = displayMessage,
                    style =
                        MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                        ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.designsystem_offline_sync_status),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = accent,
                    maxLines = 1,
                )
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = accent.copy(alpha = 0.25f),
            )
        }
    }
}

@Composable
private fun defaultOfflineSyncBannerMessage(
    pendingCount: Int,
    failedCount: Int,
): String =
    when {
        pendingCount > 0 && failedCount > 0 ->
            pluralStringResource(
                R.plurals.designsystem_offline_sync_queued_and_failed,
                pendingCount,
                pendingCount,
                failedCount,
            )
        failedCount > 0 ->
            pluralStringResource(
                R.plurals.designsystem_offline_sync_failed,
                failedCount,
                failedCount,
            )
        else ->
            pluralStringResource(
                R.plurals.designsystem_offline_sync_pending,
                pendingCount,
                pendingCount,
            )
    }
