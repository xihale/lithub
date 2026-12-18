package com.lithub.android.feature.user

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubFilterChip
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.formatCompactCount
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.GistCommentItem
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.OrgTeamSummary
import com.lithub.android.core.model.UserStatus
import com.lithub.android.core.model.UserSummary
import kotlinx.collections.immutable.ImmutableList

// ---------------------------------------------------------------------------
// B6: User Status Pill, Set Status Chip & Edit Status Dialog
// ---------------------------------------------------------------------------

private val StatusEmojiPresets: List<Pair<String, String>> = listOf(
    "🎯" to "Focusing",
    "🏠" to "WFH",
    "🌴" to "Vacation",
    "💻" to "Coding",
    "☕" to "Coffee",
    "💬" to "Available",
)

private val ShortcodeToEmoji: Map<String, String> = mapOf(
    ":dart:" to "🎯",
    ":house:" to "🏠",
    ":house_with_garden:" to "🏡",
    ":palm_tree:" to "🌴",
    ":computer:" to "💻",
    ":coffee:" to "☕",
    ":speech_balloon:" to "💬",
    ":thought_balloon:" to "💭",
    ":calendar:" to "📅",
    ":rocket:" to "🚀",
    ":sparkles:" to "✨",
    ":fire:" to "🔥",
    ":headphones:" to "🎧",
    ":no_entry:" to "⛔",
    ":face_with_thermometer:" to "🤒",
    ":sleeping:" to "😴",
    ":hammer_and_wrench:" to "🛠️",
    ":books:" to "📚",
)

internal fun resolveStatusEmoji(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return ""
    return ShortcodeToEmoji[trimmed.lowercase()] ?: trimmed
}

@Composable
internal fun UserStatusPill(
    status: UserStatus,
    canEdit: Boolean,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val displayEmoji = remember(status.emoji) { resolveStatusEmoji(status.emoji) }
    val message = status.message?.trim().orEmpty()
    val containerColor = if (status.indicatesLimitedAvailability) {
        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
    } else {
        extended.surfaceInset
    }
    val borderColor = if (status.indicatesLimitedAvailability) {
        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)
    } else {
        extended.hairline
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        border = BorderStroke(0.5.dp, borderColor),
        modifier = modifier
            .then(
                if (canEdit) {
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClick = onEdit)
                } else {
                    Modifier
                },
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (displayEmoji.isNotEmpty()) {
                Text(
                    text = displayEmoji,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                )
            }
            if (message.isNotEmpty()) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            } else if (status.indicatesLimitedAvailability) {
                Text(
                    text = "Busy",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
            if (status.indicatesLimitedAvailability && message.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = "Busy",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1,
                    )
                }
            }
            if (canEdit) {
                Icon(
                    imageVector = LitHubIcons.Edit,
                    contentDescription = "Edit status",
                    tint = extended.textTertiary,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

@Composable
internal fun SetUserStatusChip(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = extended.surfaceInset,
        border = BorderStroke(0.5.dp, extended.hairline),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.Edit,
                contentDescription = null,
                tint = extended.textTertiary,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = "Set status",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditUserStatusDialog(
    currentStatus: UserStatus?,
    isSubmitting: Boolean,
    errorMessage: String?,
    onSave: (emoji: String?, message: String?, busy: Boolean) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var emoji by remember(currentStatus) {
        mutableStateOf(resolveStatusEmoji(currentStatus?.emoji))
    }
    var message by remember(currentStatus) {
        mutableStateOf(currentStatus?.message.orEmpty())
    }
    var busy by remember(currentStatus) {
        mutableStateOf(currentStatus?.indicatesLimitedAvailability == true)
    }
    val hasExistingStatus = currentStatus != null &&
        (!currentStatus.emoji.isNullOrBlank() ||
            !currentStatus.message.isNullOrBlank() ||
            currentStatus.indicatesLimitedAvailability)

    LitHubAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (hasExistingStatus) "Edit status" else "Set status",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusEmojiPresets.forEach { (presetEmoji, label) ->
                        LitHubFilterChip(
                            selected = emoji == presetEmoji,
                            onClick = { emoji = if (emoji == presetEmoji) "" else presetEmoji },
                            label = { Text("$presetEmoji $label", maxLines = 1) },
                            enabled = !isSubmitting,
                        )
                    }
                }

                LitHubOutlinedTextField(
                    value = emoji,
                    onValueChange = { emoji = it },
                    label = { Text("Emoji or shortcode") },
                    placeholder = { Text("e.g. 🎯 or :dart:") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth(),
                )

                LitHubOutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Status message") },
                    placeholder = { Text("What's happening?") },
                    maxLines = 3,
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Busy",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Show limited availability badge",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = busy,
                        onCheckedChange = { busy = it },
                        enabled = !isSubmitting,
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(emoji, message, busy) },
                enabled = !isSubmitting,
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text("Save")
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (hasExistingStatus) {
                    TextButton(
                        onClick = onClear,
                        enabled = !isSubmitting,
                    ) {
                        Text("Clear")
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    enabled = !isSubmitting,
                ) {
                    Text("Cancel")
                }
            }
        },
    )
}

// ---------------------------------------------------------------------------
// B5: Gist Editor Dialog, Delete Confirmation & Comments Section
// ---------------------------------------------------------------------------

@Composable
internal fun GistEditorDialog(
    existingGist: GistSummary?,
    isSubmitting: Boolean,
    errorMessage: String?,
    onSave: (description: String, originalFilename: String?, filename: String, content: String, isPublic: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val isEdit = existingGist != null
    val initialFile = existingGist?.files?.firstOrNull()
    val originalFilename = initialFile?.filename

    var description by remember(existingGist?.id) {
        mutableStateOf(existingGist?.description.orEmpty())
    }
    var filename by remember(existingGist?.id, originalFilename) {
        mutableStateOf(originalFilename.orEmpty())
    }
    var content by remember(existingGist?.id, initialFile?.content) {
        mutableStateOf(initialFile?.content.orEmpty())
    }
    var isPublic by remember(existingGist?.id) {
        mutableStateOf(existingGist?.isPublic ?: true)
    }

    LitHubAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEdit) "Edit gist" else "New gist",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LitHubOutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth(),
                )
                LitHubOutlinedTextField(
                    value = filename,
                    onValueChange = { filename = it },
                    label = { Text("Filename") },
                    placeholder = { Text("snippet.kt") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth(),
                )
                LitHubOutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Content") },
                    minLines = 5,
                    maxLines = 10,
                    enabled = !isSubmitting,
                    textStyle = LitHubMonoMetaTextStyle.copy(fontSize = 13.sp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!isEdit) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isPublic) "Public gist" else "Secret gist",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (isPublic) {
                                    "Visible on your profile and search"
                                } else {
                                    "Accessible only via direct URL"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = isPublic,
                            onCheckedChange = { isPublic = it },
                            enabled = !isSubmitting,
                        )
                    }
                }
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(description, originalFilename, filename, content, isPublic) },
                enabled = !isSubmitting && filename.isNotBlank() && content.isNotBlank(),
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(if (isEdit) "Save" else "Create")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
            ) {
                Text("Cancel")
            }
        },
    )
}

@Composable
internal fun DeleteGistConfirmDialog(
    gist: GistSummary,
    isDeleting: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val label = gist.files.firstOrNull()?.filename?.ifBlank { null } ?: "gist:${gist.id.take(8)}"
    LitHubAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Delete gist?",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Text(
                text = "Are you sure you want to permanently delete \"$label\"? This action cannot be undone.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isDeleting,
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
            TextButton(
                onClick = onDismiss,
                enabled = !isDeleting,
            ) {
                Text("Cancel")
            }
        },
    )
}

@Composable
internal fun GistCommentsSection(
    gistId: String,
    comments: ImmutableList<GistCommentItem>,
    isLoading: Boolean,
    errorMessage: String?,
    isPosting: Boolean,
    onRetry: () -> Unit,
    onPostComment: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    var draft by remember(gistId) { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.ChatBubbleOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = if (comments.isEmpty()) "Comments" else "Comments (${comments.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        when {
            isLoading && comments.isEmpty() -> {
                Row(
                    modifier = Modifier.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                    Text(
                        text = "Loading comments…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            errorMessage != null && comments.isEmpty() -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onRetry) {
                        Text("Retry")
                    }
                }
            }
            comments.isEmpty() -> {
                Text(
                    text = "No comments yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.textTertiary,
                )
            }
            else -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    comments.forEach { comment ->
                        GistCommentRow(comment = comment)
                    }
                }
            }
        }

        // Comment composer
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LitHubOutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Add a comment…") },
                minLines = 1,
                maxLines = 4,
                enabled = !isPosting,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    val body = draft.trim()
                    if (body.isNotEmpty()) {
                        onPostComment(body)
                        draft = ""
                    }
                },
                enabled = !isPosting && draft.isNotBlank(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            ) {
                if (isPosting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text("Post")
                }
            }
        }
    }
}

@Composable
private fun GistCommentRow(
    comment: GistCommentItem,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val author = comment.authorLogin.ifBlank { "ghost" }
    val relativeTime = remember(comment.createdAt) { formatRelativeTime(comment.createdAt) }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = extended.surfaceInset,
        border = BorderStroke(0.5.dp, extended.hairline),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LitHubAvatar(
                    avatarUrl = comment.authorAvatarUrl,
                    fallbackName = author,
                    size = 22.dp,
                )
                Text(
                    text = author,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (relativeTime.isNotBlank()) {
                    Text(
                        text = relativeTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.textTertiary,
                        maxLines = 1,
                    )
                }
            }
            Text(
                text = comment.body.trim(),
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// B8: Organization Members & Teams Tabs
// ---------------------------------------------------------------------------

internal fun LazyListScope.orgMembersTabItems(
    members: ImmutableList<UserSummary>,
    isLoading: Boolean,
    errorMessage: String?,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onUserClick: (String) -> Unit,
) {
    when {
        isLoading && members.isEmpty() -> {
            item(key = "org_members_skeleton", contentType = "skeleton") {
                UserProfileListSkeleton(itemCount = 6)
            }
        }
        errorMessage != null && members.isEmpty() -> {
            item(key = "org_members_error", contentType = "error") {
                LitHubErrorState(
                    message = errorMessage,
                    onRetry = onRetry,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                )
            }
        }
        members.isEmpty() -> {
            item(key = "org_members_empty", contentType = "empty") {
                LitHubEmptyState(
                    title = "No public members",
                    subtitle = "Public organization members will appear here.",
                    icon = LitHubIcons.Group,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                )
            }
        }
        else -> {
            itemsIndexed(
                items = members,
                key = { _, user -> "org_member_${user.login}" },
                contentType = { _, _ -> "org_member_row" },
            ) { index, user ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(),
                ) {
                    UserSummaryRow(
                        user = user,
                        onClick = { onUserClick(user.login) },
                    )
                    if (index < members.lastIndex) {
                        LitHubHairlineDivider(startIndent = 68.dp, endIndent = 0.dp)
                    } else {
                        LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
                    }
                }
            }
            userListLoadMoreFooter(
                key = "org_members_load_more",
                hasMore = hasMore,
                isLoadingMore = isLoadingMore,
                onLoadMore = onLoadMore,
            )
        }
    }
}

internal fun LazyListScope.orgTeamsTabItems(
    teams: ImmutableList<OrgTeamSummary>,
    isLoading: Boolean,
    errorMessage: String?,
    isScopeMissing: Boolean,
    onRetry: () -> Unit,
) {
    when {
        isLoading && teams.isEmpty() -> {
            item(key = "org_teams_skeleton", contentType = "skeleton") {
                UserProfileListSkeleton(itemCount = 5)
            }
        }
        isScopeMissing && teams.isEmpty() -> {
            item(key = "org_teams_scope_hint", contentType = "empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LitHubEmptyState(
                        title = "Teams access restricted",
                        subtitle = errorMessage
                            ?: "Viewing organization teams requires membership and the read:org OAuth scope.",
                        icon = LitHubIcons.Group,
                    )
                    OutlinedButton(onClick = onRetry) {
                        Text("Retry")
                    }
                }
            }
        }
        errorMessage != null && teams.isEmpty() -> {
            item(key = "org_teams_error", contentType = "error") {
                LitHubErrorState(
                    message = errorMessage,
                    onRetry = onRetry,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                )
            }
        }
        teams.isEmpty() -> {
            item(key = "org_teams_empty", contentType = "empty") {
                LitHubEmptyState(
                    title = "No teams visible",
                    subtitle = "Teams in this organization that you have access to will appear here.",
                    icon = LitHubIcons.Group,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                )
            }
        }
        else -> {
            itemsIndexed(
                items = teams,
                key = { _, team -> "org_team_${team.id}" },
                contentType = { _, _ -> "org_team_row" },
            ) { index, team ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(),
                ) {
                    OrgTeamRow(team = team)
                    if (index < teams.lastIndex) {
                        LitHubHairlineDivider(startIndent = 16.dp, endIndent = 0.dp)
                    } else {
                        LitHubHairlineDivider(startIndent = 0.dp, endIndent = 0.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun OrgTeamRow(
    team: OrgTeamSummary,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val privacyLabel = remember(team.privacy) {
        val rawPrivacy = team.privacy?.trim().orEmpty()
        when (rawPrivacy.lowercase()) {
            "secret" -> "Secret"
            "closed" -> "Visible"
            "" -> null
            else -> rawPrivacy.replaceFirstChar { it.uppercase() }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.Group,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = team.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (privacyLabel != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(extended.surfaceInset)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = privacyLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }

        if (team.slug.isNotBlank()) {
            Text(
                text = "@${team.slug}",
                style = LitHubMonoMetaTextStyle,
                color = extended.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        val teamDescription = team.description?.trim().orEmpty()
        if (teamDescription.isNotEmpty()) {
            Text(
                text = teamDescription,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (team.membersCount > 0 || team.reposCount > 0) {
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.Person,
                        contentDescription = null,
                        tint = extended.textTertiary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "${formatCompactCount(team.membersCount)} ${if (team.membersCount == 1) "member" else "members"}",
                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.Folder,
                        contentDescription = null,
                        tint = extended.textTertiary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "${formatCompactCount(team.reposCount)} ${if (team.reposCount == 1) "repo" else "repos"}",
                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
