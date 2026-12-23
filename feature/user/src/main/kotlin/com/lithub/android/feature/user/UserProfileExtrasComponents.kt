package com.lithub.android.feature.user

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubCommentErrorCard
import com.lithub.android.core.designsystem.component.LitHubCommentLoadingCard
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.LitHubMarkdown
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.formatCompactCount
import com.lithub.android.core.designsystem.component.formatRelativeTime
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCardShape
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GistCommentItem
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.OrgTeamSummary
import com.lithub.android.core.model.UserSummary
import kotlinx.collections.immutable.ImmutableList

// ---------------------------------------------------------------------------
// B5: Gist Editor Dialog, Delete Confirmation & Comments Section
// ---------------------------------------------------------------------------

@Composable
internal fun GistEditorDialog(
    existingGist: GistSummary?,
    isSubmitting: Boolean,
    errorMessage: GitHubError?,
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
                text = stringResource(if (isEdit) R.string.user_edit_gist else R.string.user_new_gist),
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
                    label = { Text(stringResource(R.string.user_field_description_optional)) },
                    singleLine = true,
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth(),
                )
                LitHubOutlinedTextField(
                    value = filename,
                    onValueChange = { filename = it },
                    label = { Text(stringResource(R.string.user_field_filename)) },
                    placeholder = { Text("snippet.kt") },
                    singleLine = true,
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth(),
                )
                LitHubOutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text(stringResource(R.string.user_field_content)) },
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
                                text = stringResource(if (isPublic) R.string.user_public_gist else R.string.user_secret_gist),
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
                if (errorMessage != null) {
                    Text(
                        text = errorMessage.asString(),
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
                    Text(stringResource(if (isEdit) R.string.user_action_save else R.string.user_action_create))
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
            ) {
                Text(stringResource(R.string.user_action_cancel))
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
                text = stringResource(R.string.user_delete_gist_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.user_delete_gist_message, label),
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
                    Text(stringResource(R.string.user_action_delete))
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isDeleting,
            ) {
                Text(stringResource(R.string.user_action_cancel))
            }
        },
    )
}

@Composable
internal fun GistCommentsSection(
    comments: ImmutableList<GistCommentItem>,
    isLoading: Boolean,
    errorMessage: GitHubError?,
    onRetry: () -> Unit,
    onSwitchToCode: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val uriHandler = LocalUriHandler.current

    when {
        isLoading && comments.isEmpty() -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                LitHubCommentLoadingCard()
            }
        }
        errorMessage != null && comments.isEmpty() -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                LitHubCommentErrorCard(
                    message = errorMessage.asString(),
                    onRetry = onRetry,
                )
            }
        }
        comments.isEmpty() -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.ChatBubbleOutline,
                        contentDescription = null,
                        tint = extended.textTertiary.copy(alpha = 0.7f),
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = stringResource(R.string.user_no_comments_yet),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.user_quote_line_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.textTertiary,
                    )
                }
            }
        }
        else -> {
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp),
            ) {
                itemsIndexed(
                    items = comments,
                    key = { index, item -> "${item.id}_$index" },
                ) { index, comment ->
                    GistCommentRow(
                        comment = comment,
                        onLinkClick = { url -> runCatching { uriHandler.openUri(url) } },
                    )
                    if (index < comments.lastIndex) {
                        LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun GistCommentRow(
    comment: GistCommentItem,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val author = comment.authorLogin.ifBlank { "ghost" }
    val relativeTime = remember(comment.createdAt) { formatRelativeTime(comment.createdAt) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        LitHubAvatar(
            avatarUrl = comment.authorAvatarUrl,
            fallbackName = author,
            size = 24.dp,
            modifier = Modifier.padding(top = 2.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = author,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (relativeTime.isNotBlank()) {
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.textTertiary,
                    )
                    Text(
                        text = relativeTime,
                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                        color = extended.textTertiary,
                        maxLines = 1,
                    )
                }
            }
            LitHubMarkdown(
                markdown = comment.body.trim(),
                onLinkClick = onLinkClick,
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
    errorMessage: GitHubError?,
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
                    message = errorMessage.asString(),
                    onRetry = onRetry,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                )
            }
        }
        members.isEmpty() -> {
            item(key = "org_members_empty", contentType = "empty") {
                LitHubEmptyState(
                    title = stringResource(R.string.user_empty_members_title),
                    subtitle = stringResource(R.string.user_empty_members_subtitle),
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
                        LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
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
    errorMessage: GitHubError?,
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
                        title = stringResource(R.string.user_teams_restricted_title),
                        subtitle = errorMessage?.asString()
                            ?: "Viewing organization teams requires membership and the read:org OAuth scope.",
                        icon = LitHubIcons.Group,
                    )
                    OutlinedButton(onClick = onRetry) {
                        Text(stringResource(R.string.user_action_retry))
                    }
                }
            }
        }
        errorMessage != null && teams.isEmpty() -> {
            item(key = "org_teams_error", contentType = "error") {
                LitHubErrorState(
                    message = errorMessage.asString(),
                    onRetry = onRetry,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                )
            }
        }
        teams.isEmpty() -> {
            item(key = "org_teams_empty", contentType = "empty") {
                LitHubEmptyState(
                    title = stringResource(R.string.user_empty_teams_title),
                    subtitle = stringResource(R.string.user_empty_teams_subtitle),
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
                        LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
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
    val rawPrivacy = team.privacy?.trim().orEmpty()
    val privacyLabel = when (rawPrivacy.lowercase()) {
        "secret" -> stringResource(R.string.user_badge_secret)
        "closed" -> stringResource(R.string.user_badge_visible)
        "" -> null
        else -> rawPrivacy.replaceFirstChar { it.uppercase() }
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
                        .clip(RoundedCornerShape(0.dp))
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

        if (!LitHubTheme.zenMode.isHideSocialMetricsActive && (team.membersCount > 0 || team.reposCount > 0)) {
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
                        text = stringResource(if (team.membersCount == 1) R.string.user_team_member_one else R.string.user_team_member_many, formatCompactCount(team.membersCount)),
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
                        text = stringResource(if (team.reposCount == 1) R.string.user_team_repo_one else R.string.user_team_repo_many, formatCompactCount(team.reposCount)),
                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
