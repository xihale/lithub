package com.lithub.android.feature.repo

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubExtendedColors
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.BlameRange

private const val BLAME_MIN_AGE = 1
private const val BLAME_MAX_AGE = 10
private const val BLAME_VERY_RECENT_MIN_AGE = 8
private const val BLAME_RECENT_MIN_AGE = 5
private const val BLAME_MODERATE_MIN_AGE = 3
private const val BLAME_SHORT_SHA_LENGTH = 7

internal enum class BlameRecencyTier {
    VERY_RECENT,
    RECENT,
    MODERATE,
    OLDER,
}

@Immutable
internal data class VisibleBlameGroup(
    val range: BlameRange,
    val lineIndices: IntRange,
)

internal fun resolveBlameRecencyTier(age: Int): BlameRecencyTier =
    when (age.coerceIn(BLAME_MIN_AGE, BLAME_MAX_AGE)) {
        in BLAME_VERY_RECENT_MIN_AGE..BLAME_MAX_AGE -> BlameRecencyTier.VERY_RECENT
        in BLAME_RECENT_MIN_AGE until BLAME_VERY_RECENT_MIN_AGE -> BlameRecencyTier.RECENT
        in BLAME_MODERATE_MIN_AGE until BLAME_RECENT_MIN_AGE -> BlameRecencyTier.MODERATE
        else -> BlameRecencyTier.OLDER
    }

internal fun buildVisibleBlameGroups(
    ranges: List<BlameRange>,
    visibleLineCount: Int,
): List<VisibleBlameGroup> {
    if (ranges.isEmpty() || visibleLineCount <= 0) return emptyList()
    return ranges.mapNotNull { range ->
        val startOneBased = maxOf(1, range.startingLine)
        val endOneBased = minOf(visibleLineCount, range.endingLine)
        if (startOneBased <= endOneBased) {
            VisibleBlameGroup(
                range = range,
                lineIndices = (startOneBased - 1)..(endOneBased - 1),
            )
        } else {
            null
        }
    }
}

internal enum class CodeBackAction {
    EXIT_IMMERSIVE,
    STEP_BACK_BLAME,
    NAVIGATE_UP,
}

internal fun resolveCodeBackAction(
    explicitImmersiveActive: Boolean,
    blameEnabled: Boolean,
    hasPriorBlameRefs: Boolean,
): CodeBackAction =
    when {
        explicitImmersiveActive -> CodeBackAction.EXIT_IMMERSIVE
        blameEnabled && hasPriorBlameRefs -> CodeBackAction.STEP_BACK_BLAME
        else -> CodeBackAction.NAVIGATE_UP
    }

internal fun resolveBlameListItemIndex(
    visibleGroups: List<VisibleBlameGroup>,
    targetLineIndex: Int,
): Int? {
    if (targetLineIndex < 0 || visibleGroups.isEmpty()) return null
    var itemIndex = 0
    var resolvedIndex: Int? = null
    for (group in visibleGroups) {
        itemIndex += 1
        if (targetLineIndex in group.lineIndices) {
            resolvedIndex = itemIndex + (targetLineIndex - group.lineIndices.first)
            break
        }
        itemIndex += group.lineIndices.last - group.lineIndices.first + 1
    }
    return resolvedIndex
}

internal fun blameAgeAccentColor(
    age: Int,
    extended: LitHubExtendedColors,
    colorScheme: ColorScheme,
): Color =
    when (resolveBlameRecencyTier(age)) {
        BlameRecencyTier.VERY_RECENT -> extended.coral
        BlameRecencyTier.RECENT -> extended.amber
        BlameRecencyTier.MODERATE -> colorScheme.outline
        BlameRecencyTier.OLDER -> colorScheme.outlineVariant
    }

@Composable
internal fun BlameToggleButton(
    active: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val containerColor = if (active) MaterialTheme.colorScheme.primaryContainer else extended.subtlePill
    val contentColor =
        if (active) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
    val actionLabel =
        stringResource(
            if (active) R.string.repo_code_blame_disable_cd else R.string.repo_code_blame_enable_cd,
        )

    Box(
        modifier =
            modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .clip(CircleShape)
                .semantics { toggleableState = ToggleableState(active) }
                .clickable(
                    role = Role.Button,
                    onClickLabel = actionLabel,
                    onClick = onToggle,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = containerColor,
            border = if (active) null else BorderStroke(0.5.dp, extended.cardBorder),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = LitHubIcons.Commit,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.repo_code_blame),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = contentColor,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
internal fun BlamePriorRefBanner(
    activeRef: String,
    baseRef: String,
    canStepBack: Boolean,
    onStepBack: () -> Unit,
    onReturnToBase: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val shortRef = remember(activeRef) { activeRef.take(BLAME_SHORT_SHA_LENGTH) }
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(extended.surfaceInset),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(R.string.repo_code_blame_prior_banner, shortRef),
                style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (canStepBack) {
                BlameBannerActionButton(
                    label = stringResource(R.string.repo_code_blame_step_back),
                    emphasized = false,
                    onClick = onStepBack,
                )
            }
            BlameBannerActionButton(
                label = stringResource(R.string.repo_code_blame_back_to_branch, baseRef),
                emphasized = true,
                onClick = onReturnToBase,
            )
        }
        LitHubHairlineDivider()
    }
}

@Composable
private fun BlameBannerActionButton(
    label: String,
    emphasized: Boolean,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Box(
        modifier =
            Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .clip(LitHubControlShape)
                .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = LitHubControlShape,
            color = if (emphasized) MaterialTheme.colorScheme.primaryContainer else extended.cardSurface,
            border = if (emphasized) null else BorderStroke(0.5.dp, extended.cardBorder),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color =
                    if (emphasized) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}
