package com.lithub.android.feature.pr

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubFreePanCodeSurface
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubModalBottomSheet
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.parseGitHubHexColor
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCodeShape
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CheckRunAnnotation
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.SimpleUser

enum class TriagePickerKind(val title: String) {
    LABELS("Labels"),
    ASSIGNEES("Assignees"),
    MILESTONE("Milestone"),
    REVIEWERS("Reviewers"),
}

internal data class ReactionOption(
    val apiContent: String,
    val emoji: String,
)

internal val CollabQuickReactionOptions = listOf(
    ReactionOption("+1", "👍"),
    ReactionOption("heart", "❤️"),
    ReactionOption("hooray", "🎉"),
    ReactionOption("rocket", "🚀"),
    ReactionOption("eyes", "👀"),
)

internal fun reactionApiContentToEmoji(key: String): String = when (key.lowercase()) {
    "+1", "👍" -> "👍"
    "-1", "👎" -> "👎"
    "laugh", "😄" -> "😄"
    "hooray", "🎉" -> "🎉"
    "confused", "😕" -> "😕"
    "heart", "❤️" -> "❤️"
    "rocket", "🚀" -> "🚀"
    "eyes", "👀" -> "👀"
    else -> key
}

internal fun reactionKeyToApiContent(key: String): String = when (key.lowercase()) {
    "👍", "+1" -> "+1"
    "👎", "-1" -> "-1"
    "😄", "laugh" -> "laugh"
    "🎉", "hooray" -> "hooray"
    "😕", "confused" -> "confused"
    "❤️", "heart" -> "heart"
    "🚀", "rocket" -> "rocket"
    "👀", "eyes" -> "eyes"
    else -> key
}

internal fun formatQuoteReply(body: String): String {
    val quoted = body.trim()
        .lines()
        .joinToString("\n") { line -> if (line.isBlank()) ">" else "> $line" }
    return if (quoted.isBlank()) "" else "$quoted\n\n"
}

@Composable
internal fun CommentOverflowMenu(
    canEditOrDelete: Boolean,
    onQuoteReply: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier.size(32.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.MoreVert,
                contentDescription = "Comment actions",
                tint = extended.textTertiary,
                modifier = Modifier.size(18.dp),
            )
        }
        LitHubDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            LitHubDropdownMenuItem(
                text = "Quote reply",
                leadingIcon = LitHubIcons.ChatBubbleOutline,
                onClick = {
                    expanded = false
                    onQuoteReply()
                },
            )
            if (canEditOrDelete) {
                LitHubDropdownMenuItem(
                    text = "Edit",
                    leadingIcon = LitHubIcons.Edit,
                    onClick = {
                        expanded = false
                        onEdit()
                    },
                )
                LitHubDropdownMenuItem(
                    text = "Delete",
                    leadingIcon = LitHubIcons.DeleteOutline,
                    destructive = true,
                    onClick = {
                        expanded = false
                        onDelete()
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CommentReactionBar(
    reactions: Map<String, Int>,
    viewerReactions: Set<String>,
    onToggleReaction: (String) -> Unit,
    onReply: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    var pickerExpanded by remember { mutableStateOf(false) }

    val normalizedEntries = remember(reactions) {
        val merged = linkedMapOf<String, Int>()
        reactions.forEach { (rawKey, count) ->
            if (count > 0) {
                val apiKey = reactionKeyToApiContent(rawKey)
                merged[apiKey] = (merged[apiKey] ?: 0) + count
            }
        }
        merged.entries.toList()
    }

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        normalizedEntries.forEach { (apiContent, count) ->
            val emoji = reactionApiContentToEmoji(apiContent)
            val selected = apiContent in viewerReactions || emoji in viewerReactions
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 36.dp, minHeight = 36.dp)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Toggle $emoji reaction",
                    ) { onToggleReaction(apiContent) },
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = LitHubControlShape,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        extended.surfaceInset
                    },
                    border = BorderStroke(
                        width = 0.5.dp,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        } else {
                            extended.cardBorder
                        },
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .height(28.dp)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(text = emoji, fontSize = 13.sp)
                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.labelSmall.tabularNumbers(),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 36.dp, minHeight = 36.dp)
                .clickable(
                    role = Role.Button,
                    onClickLabel = "Add reaction",
                ) { pickerExpanded = true },
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = LitHubControlShape,
                color = extended.surfaceInset,
                border = BorderStroke(0.5.dp, extended.cardBorder),
            ) {
                Box(
                    modifier = Modifier
                        .height(28.dp)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = LitHubIcons.AddReaction,
                        contentDescription = "Add reaction",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            LitHubDropdownMenu(
                expanded = pickerExpanded,
                onDismissRequest = { pickerExpanded = false },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CollabQuickReactionOptions.forEach { option ->
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
                                .clip(LitHubControlShape)
                                .clickable {
                                    pickerExpanded = false
                                    onToggleReaction(option.apiContent)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = option.emoji, fontSize = 18.sp)
                        }
                    }
                }
            }
        }

        if (onReply != null) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 36.dp, minHeight = 36.dp)
                    .clickable(role = Role.Button, onClick = onReply),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = LitHubControlShape,
                    color = Color.Transparent,
                    border = BorderStroke(0.5.dp, extended.cardBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .height(28.dp)
                            .padding(horizontal = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = LitHubIcons.ChatBubbleOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "Reply",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TriageMetadataSection(
    labels: List<String>,
    assignees: List<String>,
    milestone: String?,
    reviewers: List<String> = emptyList(),
    showReviewers: Boolean = false,
    canTriage: Boolean,
    onUserClick: (String) -> Unit,
    onEditTriage: (TriagePickerKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val hasAnyMetadata = labels.isNotEmpty() ||
        assignees.isNotEmpty() ||
        !milestone.isNullOrBlank() ||
        (showReviewers && reviewers.isNotEmpty())

    if (!hasAnyMetadata && !canTriage) return

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEach { label ->
            Surface(
                shape = LitHubControlShape,
                color = extended.surfaceInset,
                border = BorderStroke(0.5.dp, extended.cardBorder),
                modifier = if (canTriage) {
                    Modifier
                        .clip(LitHubControlShape)
                        .clickable(role = Role.Button) { onEditTriage(TriagePickerKind.LABELS) }
                } else {
                    Modifier
                },
            ) {
                Row(
                    modifier = Modifier
                        .height(26.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.LocalOffer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        assignees.forEach { assignee ->
            Surface(
                shape = LitHubControlShape,
                color = extended.surfaceInset,
                border = BorderStroke(0.5.dp, extended.cardBorder),
                modifier = Modifier
                    .clip(LitHubControlShape)
                    .clickable { onUserClick(assignee) },
            ) {
                Row(
                    modifier = Modifier
                        .height(26.dp)
                        .padding(start = 5.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    LitHubAvatar(
                        avatarUrl = githubAvatarUrl(assignee),
                        fallbackName = assignee,
                        size = 16.dp,
                    )
                    Text(
                        text = assignee,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }

        if (showReviewers) {
            reviewers.forEach { reviewer ->
                Surface(
                    shape = LitHubControlShape,
                    color = extended.surfaceInset,
                    border = BorderStroke(0.5.dp, extended.cardBorder),
                    modifier = Modifier
                        .clip(LitHubControlShape)
                        .clickable { onUserClick(reviewer) },
                ) {
                    Row(
                        modifier = Modifier
                            .height(26.dp)
                            .padding(start = 5.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        LitHubAvatar(
                            avatarUrl = githubAvatarUrl(reviewer),
                            fallbackName = reviewer,
                            size = 16.dp,
                        )
                        Text(
                            text = "Review: $reviewer",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        milestone?.takeIf { it.isNotBlank() }?.let { ms ->
            Surface(
                shape = LitHubControlShape,
                color = extended.surfaceInset,
                border = BorderStroke(0.5.dp, extended.cardBorder),
                modifier = if (canTriage) {
                    Modifier
                        .clip(LitHubControlShape)
                        .clickable(role = Role.Button) { onEditTriage(TriagePickerKind.MILESTONE) }
                } else {
                    Modifier
                },
            ) {
                Row(
                    modifier = Modifier
                        .height(26.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = ms,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (canTriage) {
            if (labels.isEmpty()) {
                TriageActionTrigger(
                    label = "Label",
                    onClick = { onEditTriage(TriagePickerKind.LABELS) },
                )
            }
            if (assignees.isEmpty()) {
                TriageActionTrigger(
                    label = "Assignee",
                    onClick = { onEditTriage(TriagePickerKind.ASSIGNEES) },
                )
            } else {
                TriageIconTrigger(
                    icon = LitHubIcons.PersonAdd,
                    contentDescription = "Edit assignees",
                    onClick = { onEditTriage(TriagePickerKind.ASSIGNEES) },
                )
            }
            if (milestone.isNullOrBlank()) {
                TriageActionTrigger(
                    label = "Milestone",
                    onClick = { onEditTriage(TriagePickerKind.MILESTONE) },
                )
            }
            if (showReviewers) {
                if (reviewers.isEmpty()) {
                    TriageActionTrigger(
                        label = "Reviewer",
                        onClick = { onEditTriage(TriagePickerKind.REVIEWERS) },
                    )
                } else {
                    TriageActionTrigger(
                        label = "Reviewers",
                        showPlusIcon = false,
                        onClick = { onEditTriage(TriagePickerKind.REVIEWERS) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TriageActionTrigger(
    label: String,
    showPlusIcon: Boolean = true,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Surface(
        shape = LitHubControlShape,
        color = Color.Transparent,
        border = BorderStroke(0.5.dp, extended.cardBorder),
        modifier = Modifier
            .clip(LitHubControlShape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .height(26.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (showPlusIcon) {
                Icon(
                    imageVector = LitHubIcons.Add,
                    contentDescription = null,
                    tint = extended.textTertiary,
                    modifier = Modifier.size(12.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = extended.textTertiary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TriageIconTrigger(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Surface(
        shape = LitHubControlShape,
        color = Color.Transparent,
        border = BorderStroke(0.5.dp, extended.cardBorder),
        modifier = Modifier
            .clip(LitHubControlShape)
            .clickable(role = Role.Button, onClickLabel = contentDescription, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .height(26.dp)
                .padding(horizontal = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = extended.textTertiary,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TriagePickerSheet(
    kind: TriagePickerKind,
    isLoading: Boolean,
    isSaving: Boolean,
    errorMessage: String?,
    availableLabels: List<RepoLabel>,
    selectedLabels: Set<String>,
    availableUsers: List<SimpleUser>,
    selectedUsers: Set<String>,
    availableMilestones: List<RepoMilestone>,
    selectedMilestoneNumber: Int?,
    onToggleLabel: (String) -> Unit,
    onToggleUser: (String) -> Unit,
    onSelectMilestone: (Int?) -> Unit,
    onRetry: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LitHubModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = kind.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Button(
                    onClick = onSave,
                    enabled = !isLoading && !isSaving,
                    shape = LitHubControlShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Text("Save", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                }

                errorMessage != null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = extended.coral,
                        )
                        TextButton(onClick = onRetry) {
                            Text("Retry")
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                    ) {
                        when (kind) {
                            TriagePickerKind.LABELS -> {
                                if (availableLabels.isEmpty()) {
                                    item(key = "empty-labels") {
                                        EmptyPickerRow("No labels found in this repository.")
                                    }
                                } else {
                                    items(
                                        items = availableLabels,
                                        key = { it.name },
                                        contentType = { "triage_label" },
                                    ) { label ->
                                        val isSelected = label.name in selectedLabels
                                        val dotColor = remember(label.colorHex, extended.textTertiary) {
                                            parseGitHubHexColor(label.colorHex, extended.textTertiary)
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onToggleLabel(label.name) }
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(dotColor),
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = label.name,
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontWeight = FontWeight.Medium,
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (label.description.isNotBlank()) {
                                                    Text(
                                                        text = label.description,
                                                        style = LitHubMetaTextStyle,
                                                        color = extended.textTertiary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = LitHubIcons.Check,
                                                    contentDescription = "Selected",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
                                    }
                                }
                            }

                            TriagePickerKind.ASSIGNEES,
                            TriagePickerKind.REVIEWERS,
                            -> {
                                if (availableUsers.isEmpty()) {
                                    item(key = "empty-users") {
                                        EmptyPickerRow("No assignable users found.")
                                    }
                                } else {
                                    items(
                                        items = availableUsers,
                                        key = { it.login },
                                        contentType = { "triage_user" },
                                    ) { user ->
                                        val isSelected = user.login in selectedUsers
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onToggleUser(user.login) }
                                                .padding(horizontal = 16.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            LitHubAvatar(
                                                avatarUrl = user.avatarUrl.ifBlank { githubAvatarUrl(user.login) },
                                                fallbackName = user.login,
                                                size = 28.dp,
                                            )
                                            Text(
                                                text = user.login,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = FontWeight.Medium,
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = LitHubIcons.Check,
                                                    contentDescription = "Selected",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
                                    }
                                }
                            }

                            TriagePickerKind.MILESTONE -> {
                                item(key = "clear-milestone") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onSelectMilestone(null) }
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "No milestone",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (selectedMilestoneNumber == null) {
                                            Icon(
                                                imageVector = LitHubIcons.Check,
                                                contentDescription = "Selected",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                    HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
                                }
                                if (availableMilestones.isEmpty()) {
                                    item(key = "empty-milestones") {
                                        EmptyPickerRow("No open milestones in this repository.")
                                    }
                                } else {
                                    items(
                                        items = availableMilestones,
                                        key = { it.number },
                                        contentType = { "triage_milestone" },
                                    ) { milestone ->
                                        val isSelected = selectedMilestoneNumber == milestone.number
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onSelectMilestone(milestone.number) }
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = milestone.title,
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontWeight = FontWeight.Medium,
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "${milestone.openIssues} open · ${milestone.closedIssues} closed",
                                                    style = LitHubMetaTextStyle.tabularNumbers(),
                                                    color = extended.textTertiary,
                                                )
                                            }
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = LitHubIcons.Check,
                                                    contentDescription = "Selected",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun EmptyPickerRow(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = LitHubTheme.extendedColors.textTertiary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditCommentBottomSheet(
    bodyDraft: String,
    isSaving: Boolean,
    onBodyChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    LitHubPredictiveBackContainer(
        enabled = true,
        onBack = { if (!isSaving) onDismiss() },
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LitHubTopAppBar(
                        modifier = Modifier.statusBarsPadding(),
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        navigationIcon = {
                            IconButton(onClick = onDismiss, enabled = !isSaving) {
                                Icon(
                                    imageVector = LitHubIcons.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = {
                            Text(
                                text = "Edit comment",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        actions = {
                            Button(
                                onClick = onSave,
                                enabled = bodyDraft.isNotBlank() && !isSaving,
                                shape = LitHubControlShape,
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .height(34.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            ) {
                                if (isSaving) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                } else {
                                    Text(
                                        text = "Save",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        },
                    )
                    LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LitHubOutlinedTextField(
                    value = bodyDraft,
                    onValueChange = onBodyChange,
                    label = { Text("Comment (Markdown)") },
                    minLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
internal fun DeleteCommentConfirmDialog(
    isDeleting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    LitHubAlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        title = {
            Text(
                text = "Delete comment?",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Text(
                text = "This action permanently removes the comment from GitHub.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isDeleting,
                shape = LitHubControlShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                if (isDeleting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onError,
                    )
                } else {
                    Text("Delete")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDeleting) {
                Text("Cancel")
            }
        },
    )
}

internal data class LockReasonOption(
    val apiValue: String?,
    val label: String,
)

internal val ConversationLockReasonOptions = listOf(
    LockReasonOption(null, "No reason"),
    LockReasonOption("off-topic", "Off-topic"),
    LockReasonOption("too heated", "Too heated"),
    LockReasonOption("resolved", "Resolved"),
    LockReasonOption("spam", "Spam"),
)

@Composable
internal fun LockedConversationBanner(
    lockReason: String?,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val reasonLabel = remember(lockReason) {
        lockReason?.trim()?.takeIf { it.isNotEmpty() }?.lowercase()
    }
    val message = if (reasonLabel != null) {
        "Conversation locked as $reasonLabel"
    } else {
        "This conversation is locked"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(extended.surfaceInset),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.Key,
                contentDescription = "Locked",
                tint = extended.amber,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
    }
}

@Composable
internal fun LockConversationDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String?) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    var selectedReason by remember { mutableStateOf<String?>(null) }

    LitHubAlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Text(
                text = "Lock conversation",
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
                    text = "Only collaborators can comment while this conversation is locked.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                ConversationLockReasonOptions.forEach { option ->
                    val isSelected = selectedReason == option.apiValue
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(LitHubControlShape)
                            .clickable(enabled = !isSubmitting, role = Role.RadioButton) {
                                selectedReason = option.apiValue
                            }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = if (isSelected) {
                                LitHubIcons.CheckCircle
                            } else {
                                LitHubIcons.RadioButtonUnchecked
                            },
                            contentDescription = null,
                            tint = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                extended.textTertiary
                            },
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedReason) },
                enabled = !isSubmitting,
                shape = LitHubControlShape,
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text("Lock")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("Cancel")
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PrReviewersSummaryStrip(
    reviews: List<PrReviewSummary>,
    onUserClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (reviews.isEmpty()) return
    val extended = LitHubTheme.extendedColors

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Reviews",
                style = LitHubMetaTextStyle.copy(fontWeight = FontWeight.Medium),
                color = extended.textTertiary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                reviews.forEach { review ->
                    val normalizedState = review.state.uppercase()
                    val (icon, tint, label) = when (normalizedState) {
                        "APPROVED" -> Triple(LitHubIcons.CheckCircle, extended.emerald, "Approved")
                        "CHANGES_REQUESTED" -> Triple(LitHubIcons.ErrorOutline, extended.coral, "Changes requested")
                        "DISMISSED" -> Triple(LitHubIcons.Close, extended.textTertiary, "Dismissed")
                        else -> Triple(LitHubIcons.ChatBubbleOutline, MaterialTheme.colorScheme.onSurfaceVariant, "Commented")
                    }
                    Surface(
                        onClick = { onUserClick(review.reviewerLogin) },
                        shape = LitHubControlShape,
                        color = extended.surfaceInset,
                        border = BorderStroke(0.5.dp, extended.hairline),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            LitHubAvatar(
                                avatarUrl = review.reviewerAvatarUrl.ifBlank {
                                    "https://github.com/${review.reviewerLogin}.png"
                                },
                                fallbackName = review.reviewerLogin,
                                size = 16.dp,
                            )
                            Text(
                                text = review.reviewerLogin,
                                style = LitHubMetaTextStyle.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = tint,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = label,
                                style = LitHubMetaTextStyle,
                                color = tint,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
    }
}

@Composable
internal fun PrTimelineEventRow(
    event: PrTimelineEvent,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    onUserClick: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val type = event.eventType.lowercase()
    val actor = event.actorLogin.ifBlank { "Someone" }
    val shortSha = event.commitSha?.trim()?.take(7)?.takeIf { it.isNotEmpty() }

    val (icon, iconTint, summaryText) = when (type) {
        "committed" -> {
            val firstLine = event.commitMessage?.lineSequence()?.firstOrNull()?.trim().orEmpty()
            val msg = buildString {
                append("committed")
                if (firstLine.isNotEmpty()) append(" \"$firstLine\"")
            }
            Triple(LitHubIcons.Commit, extended.textTertiary, msg)
        }
        "reviewed" -> {
            when (event.reviewState?.uppercase()) {
                "APPROVED" -> Triple(LitHubIcons.CheckCircle, extended.emerald, "approved these changes")
                "CHANGES_REQUESTED" -> Triple(LitHubIcons.ErrorOutline, extended.coral, "requested changes")
                "DISMISSED" -> Triple(LitHubIcons.Close, extended.textTertiary, "dismissed a review")
                else -> Triple(LitHubIcons.ChatBubbleOutline, MaterialTheme.colorScheme.onSurfaceVariant, "reviewed")
            }
        }
        "labeled" -> Triple(LitHubIcons.LocalOffer, extended.textTertiary, "added label")
        "unlabeled" -> Triple(LitHubIcons.LocalOffer, extended.textTertiary, "removed label")
        "assigned" -> {
            val target = event.targetLogin?.takeIf { it.isNotBlank() }
            Triple(LitHubIcons.Person, extended.textTertiary, if (target != null) "assigned $target" else "assigned this")
        }
        "unassigned" -> {
            val target = event.targetLogin?.takeIf { it.isNotBlank() }
            Triple(LitHubIcons.Person, extended.textTertiary, if (target != null) "unassigned $target" else "unassigned this")
        }
        "review_requested" -> {
            val target = event.targetLogin?.takeIf { it.isNotBlank() }
            Triple(LitHubIcons.PersonAdd, extended.textTertiary, if (target != null) "requested review from $target" else "requested a review")
        }
        "review_request_removed" -> {
            val target = event.targetLogin?.takeIf { it.isNotBlank() }
            Triple(LitHubIcons.PersonAdd, extended.textTertiary, if (target != null) "removed review request for $target" else "removed a review request")
        }
        "renamed" -> {
            val desc = if (!event.renameFrom.isNullOrBlank() && !event.renameTo.isNullOrBlank()) {
                "changed title from \"${event.renameFrom}\" to \"${event.renameTo}\""
            } else {
                "renamed this pull request"
            }
            Triple(LitHubIcons.Edit, extended.textTertiary, desc)
        }
        "head_ref_force_pushed" -> Triple(LitHubIcons.Sync, extended.amber, "force-pushed the branch")
        "merged" -> Triple(LitHubIcons.GitMerge, extended.purple, "merged this pull request")
        "closed" -> Triple(LitHubIcons.Close, extended.coral, "closed this pull request")
        "reopened" -> Triple(LitHubIcons.CheckCircleOutline, extended.emerald, "reopened this pull request")
        "locked" -> {
            val reason = event.lockReason?.trim()?.takeIf { it.isNotEmpty() }
            Triple(
                LitHubIcons.Key,
                extended.amber,
                if (reason != null) "locked this conversation as $reason" else "locked this conversation",
            )
        }
        "unlocked" -> Triple(LitHubIcons.Key, extended.emerald, "unlocked this conversation")
        "convert_to_draft" -> Triple(LitHubIcons.EditNote, extended.textTertiary, "marked this pull request as draft")
        "ready_for_review" -> Triple(LitHubIcons.CheckCircleOutline, extended.emerald, "marked this pull request as ready for review")
        else -> Triple(LitHubIcons.History, extended.textTertiary, type.replace('_', ' '))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(extended.surfaceInset),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(13.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                            ) {
                                append(actor)
                            }
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                                append(" $summaryText")
                            }
                        },
                        style = LitHubMetaTextStyle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable(enabled = event.actorLogin.isNotBlank()) {
                            onUserClick(event.actorLogin)
                        },
                    )
                }

                if (shortSha != null && (type == "committed" || type == "merged" || type == "head_ref_force_pushed")) {
                    Surface(
                        shape = LitHubControlShape,
                        color = extended.surfaceInset,
                    ) {
                        Text(
                            text = shortSha,
                            style = LitHubMonoMetaTextStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }

                if ((type == "labeled" || type == "unlabeled") && !event.labelName.isNullOrBlank()) {
                    val labelTint = parseGitHubHexColor(
                        hex = event.labelColor.orEmpty(),
                        fallback = MaterialTheme.colorScheme.primary,
                    )
                    Surface(
                        shape = LitHubControlShape,
                        color = labelTint.copy(alpha = 0.14f),
                        border = BorderStroke(0.5.dp, labelTint.copy(alpha = 0.4f)),
                    ) {
                        Text(
                            text = event.labelName.orEmpty(),
                            style = LitHubMetaTextStyle.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }

                if (event.createdAt.isNotBlank()) {
                    Text(
                        text = event.createdAt,
                        style = LitHubMetaTextStyle.tabularNumbers(),
                        color = extended.textTertiary,
                        maxLines = 1,
                    )
                }
            }

            if (type == "reviewed" && event.body.isNotBlank()) {
                Surface(
                    shape = LitHubControlShape,
                    color = extended.surfaceInset,
                    border = BorderStroke(0.5.dp, extended.hairline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 30.dp),
                ) {
                    Box(modifier = Modifier.padding(vertical = 8.dp)) {
                        CollapsibleLitHubMarkdown(
                            markdown = event.body,
                            stateKey = "pr-event-body-${event.id}",
                            baseRawImageUrl = baseRawImageUrl,
                            baseWebUrl = baseWebUrl,
                            contentHorizontalPadding = 10.dp,
                            onLinkClick = onOpenUrl,
                            onUserClick = onUserClick,
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CheckRunDetailSheet(
    check: PrCheckRunItem,
    externalUrl: String,
    annotations: List<CheckRunAnnotation>,
    isLoadingAnnotations: Boolean,
    annotationsError: String?,
    jobLogs: String?,
    jobLogsTruncated: Boolean,
    isLoadingJobLogs: Boolean,
    jobLogsError: String?,
    onRetry: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onLogsCopied: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val context = LocalContext.current
    val externalUrlOpener = LocalExternalUrlOpener.current
    val isGitHubActions = check.appSlug.equals("github-actions", ignoreCase = true) && check.checkRunId > 0L

    val (statusIcon, statusTint, statusLabel) = when (check.status) {
        CheckStatus.PASSING -> Triple(LitHubIcons.CheckCircle, extended.emerald, "Passed")
        CheckStatus.RUNNING -> Triple(LitHubIcons.Sync, MaterialTheme.colorScheme.primary, "Running")
        CheckStatus.FAILING -> Triple(LitHubIcons.ErrorOutline, extended.coral, "Failed")
        CheckStatus.PENDING -> Triple(LitHubIcons.Schedule, extended.amber, "Pending")
    }

    val meta = listOfNotNull(
        statusLabel,
        check.duration.takeIf { it.isNotBlank() },
        check.appSlug?.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

    LitHubPredictiveBackContainer(
        enabled = true,
        onBack = onDismiss,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LitHubTopAppBar(
                        modifier = Modifier.statusBarsPadding(),
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = LitHubIcons.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = statusIcon,
                                    contentDescription = statusLabel,
                                    tint = statusTint,
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = check.name,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = meta,
                                        style = LitHubMetaTextStyle,
                                        color = extended.textTertiary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        },
                        actions = {
                            if (isGitHubActions && !jobLogs.isNullOrBlank()) {
                                IconButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        clipboard?.setPrimaryClip(ClipData.newPlainText(check.name, jobLogs))
                                        onLogsCopied()
                                    },
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.ContentCopy,
                                        contentDescription = "Copy logs",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            IconButton(onClick = { externalUrlOpener?.invoke(externalUrl) ?: onOpenUrl(externalUrl) }) {
                                Icon(
                                    imageVector = LitHubIcons.OpenInNew,
                                    contentDescription = "Open check on GitHub",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                    )
                    LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!check.outputTitle.isNullOrBlank() || !check.outputSummary.isNullOrBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (!check.outputTitle.isNullOrBlank()) {
                            Text(
                                text = check.outputTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (!check.outputSummary.isNullOrBlank()) {
                            Text(
                                text = check.outputSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)
                }

                // Annotations section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (annotations.isNotEmpty()) "Annotations (${annotations.size})" else "Annotations",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )

                when {
                    isLoadingAnnotations -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 8.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Text(
                                text = "Loading annotations…",
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.textTertiary,
                            )
                        }
                    }
                    annotationsError != null -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = annotationsError,
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.coral,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onRetry) {
                                Text("Retry")
                            }
                        }
                    }
                    annotations.isEmpty() -> {
                        Text(
                            text = "No annotations reported.",
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.textTertiary,
                        )
                    }
                    else -> {
                        annotations.forEach { annotation ->
                            val level = annotation.annotationLevel.lowercase()
                            val levelColor = when (level) {
                                "failure" -> extended.coral
                                "warning" -> extended.amber
                                else -> MaterialTheme.colorScheme.primary
                            }
                            val lineRange = if (annotation.endLine > annotation.startLine) {
                                "${annotation.startLine}-${annotation.endLine}"
                            } else {
                                "${annotation.startLine}"
                            }
                            Surface(
                                shape = LitHubControlShape,
                                color = extended.surfaceInset,
                                border = BorderStroke(0.5.dp, extended.hairline),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Surface(
                                            shape = LitHubControlShape,
                                            color = levelColor.copy(alpha = 0.14f),
                                        ) {
                                            Text(
                                                text = level.uppercase(),
                                                style = LitHubMetaTextStyle.copy(
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                                color = levelColor,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                            )
                                        }
                                        Text(
                                            text = "${annotation.path}:$lineRange",
                                            style = LitHubMonoMetaTextStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (!annotation.title.isNullOrBlank()) {
                                        Text(
                                            text = annotation.title.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    Text(
                                        text = annotation.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isGitHubActions) {
                HorizontalDivider(thickness = 0.5.dp, color = extended.hairline)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Job Logs",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (!jobLogs.isNullOrBlank()) {
                            TextButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText(check.name, jobLogs))
                                    onLogsCopied()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Copy logs")
                            }
                        }
                    }

                    when {
                        isLoadingJobLogs -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(vertical = 8.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text(
                                    text = "Fetching Actions job logs…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extended.textTertiary,
                                )
                            }
                        }
                        jobLogsError != null -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = jobLogsError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extended.coral,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onRetry) {
                                    Text("Retry")
                                }
                            }
                        }
                        jobLogs.isNullOrBlank() -> {
                            Text(
                                text = "No job logs available.",
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.textTertiary,
                            )
                        }
                        else -> {
                            val jobLogLines = remember(jobLogs) {
                                jobLogs.lines().map(::AnnotatedString)
                            }
                            Surface(
                                shape = LitHubCodeShape,
                                color = extended.surfaceInset,
                                border = BorderStroke(0.5.dp, extended.hairline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(420.dp),
                            ) {
                                LitHubFreePanCodeSurface(
                                    lines = jobLogLines,
                                    wrapLines = false,
                                    showLineNumbers = true,
                                    contentPadding = PaddingValues(vertical = 8.dp),
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            if (jobLogsTruncated) {
                                Text(
                                    text = "Showing first 1,000 lines. Open on GitHub for full logs.",
                                    style = LitHubMetaTextStyle,
                                    color = extended.textTertiary,
                                )
                            }
                        }
                    }
                }
            }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

private val LowSignalPrTimelineEventTypes = setOf(
    "labeled",
    "unlabeled",
    "referenced",
    "milestoned",
    "demilestoned",
    "assigned",
    "unassigned",
    "renamed",
    "review_requested",
    "review_request_removed",
    "subscribed",
    "unsubscribed",
    "mentioned",
    "base_ref_changed",
    "head_ref_deleted",
    "head_ref_restored",
    "convert_to_draft",
    "ready_for_review",
    "auto_merge_enabled",
    "auto_merge_disabled",
)

internal fun isLowSignalPrTimelineEvent(event: PrTimelineEvent): Boolean =
    event.eventType.lowercase() in LowSignalPrTimelineEventTypes

/**
 * Whisper-quiet floating pill to exit explicit Immersive Reading mode.
 * Maintains a 48dp minimum touch target with a calm 36dp visual pill height.
 */
@Composable
internal fun ZenImmersiveRevealPill(
    visible: Boolean,
    onReveal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
            .navigationBarsPadding()
            .padding(end = 12.dp, bottom = 12.dp),
    ) {
        Box(
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .clickable(role = Role.Button, onClick = onReveal),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 0.dp,
                shadowElevation = 1.dp,
            ) {
                Row(
                    modifier = Modifier
                        .height(36.dp)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.Zen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Show controls",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
