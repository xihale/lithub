package com.lithub.android.feature.user
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubDestructiveConfirmDialog
import com.lithub.android.core.designsystem.component.LitHubEmptyState
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubInlineStatusPill
import com.lithub.android.core.designsystem.component.LitHubListSkeleton
import com.lithub.android.core.designsystem.component.LitHubLoadableSectionState
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubPaginationState
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.formatCompactCount
import com.lithub.android.core.designsystem.component.litHubPaginationFooter
import com.lithub.android.core.designsystem.component.rememberLitHubUnsavedDraftGuard
import com.lithub.android.core.designsystem.component.resolveLoadableSectionState
import com.lithub.android.core.designsystem.component.toUiText
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.GitHubEndpointProvider
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.OrgTeamSummary
import com.lithub.android.core.model.UserSummary
import kotlinx.collections.immutable.ImmutableList

// ---------------------------------------------------------------------------
// B5: Gist Editor Dialog & Delete Confirmation
// ---------------------------------------------------------------------------

@Composable
internal fun GistEditorDialog(
    existingGist: GistSummary?,
    isSubmitting: Boolean,
    errorMessage: UiText?,
    onSave: (
        description: String,
        originalFilename: String?,
        filename: String,
        content: String,
        isPublic: Boolean,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val isEdit = existingGist != null
    val initialFile = existingGist?.files?.firstOrNull()
    val originalFilename = initialFile?.filename
    val initialDescription = existingGist?.description.orEmpty()
    val initialFilename = originalFilename.orEmpty()
    val initialContent = initialFile?.content.orEmpty()
    val initialIsPublic = existingGist?.isPublic ?: true

    var description by rememberSaveable(existingGist?.id) {
        mutableStateOf(initialDescription)
    }
    var filename by rememberSaveable(existingGist?.id, originalFilename) {
        mutableStateOf(initialFilename)
    }
    var content by rememberSaveable(existingGist?.id, initialFile?.content) {
        mutableStateOf(initialContent)
    }
    var isPublic by rememberSaveable(existingGist?.id) {
        mutableStateOf(initialIsPublic)
    }

    val hasUnsavedChanges =
        description != initialDescription ||
            filename != initialFilename ||
            content != initialContent ||
            (!isEdit && isPublic != initialIsPublic)

    val guard =
        rememberLitHubUnsavedDraftGuard(
            hasUnsavedChanges = hasUnsavedChanges,
            isSubmitting = isSubmitting,
            onConfirmExit = onDismiss,
            interceptSystemBack = false,
        )

    LitHubAlertDialog(
        onDismissRequest = guard::requestExit,
        properties =
            DialogProperties(
                dismissOnBackPress = !isSubmitting,
                dismissOnClickOutside = !isSubmitting,
            ),
        title = {
            Text(
                text = stringResource(if (isEdit) R.string.user_edit_gist else R.string.user_new_gist),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier =
                    Modifier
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
                    placeholder = { Text(stringResource(R.string.user_gist_filename_placeholder)) },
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
                                text =
                                    stringResource(
                                        if (isPublic) R.string.user_public_gist else R.string.user_secret_gist,
                                    ),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text =
                                    stringResource(
                                        if (isPublic) {
                                            R.string.user_public_gist_subtitle
                                        } else {
                                            R.string.user_secret_gist_subtitle
                                        },
                                    ),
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
                onClick = guard::requestExit,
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
    val label =
        gist.files
            .firstOrNull()
            ?.filename
            ?.ifBlank { null } ?: "gist:${gist.id.take(8)}"
    LitHubDestructiveConfirmDialog(
        title = stringResource(R.string.user_delete_gist_title),
        message = stringResource(R.string.user_delete_gist_message, label),
        confirmLabel = stringResource(R.string.user_action_delete),
        isLoading = isDeleting,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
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
    loadMoreError: GitHubError? = null,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onUserClick: (String) -> Unit,
) {
    val membersSectionState =
        resolveLoadableSectionState(
            isLoading = isLoading,
            isEmpty = members.isEmpty(),
            errorMessage = if (errorMessage != null) "error" else null,
        )
    if (membersSectionState == LitHubLoadableSectionState.CONTENT_WITH_ERROR && errorMessage != null) {
        item(key = "org_members_refresh_error", contentType = "status_pill") {
            LitHubInlineStatusPill(
                message = errorMessage.asString(),
                onRetry = onRetry,
            )
        }
    }
    when (membersSectionState) {
        LitHubLoadableSectionState.LOADING -> {
            item(key = "org_members_skeleton", contentType = "skeleton") {
                LitHubListSkeleton(itemCount = 6, showDividers = false)
            }
        }
        LitHubLoadableSectionState.ERROR_EMPTY -> {
            item(key = "org_members_error", contentType = "error") {
                LitHubErrorState(
                    message = (errorMessage ?: GitHubError.Unknown).asString(),
                    onRetry = onRetry,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                )
            }
        }
        LitHubLoadableSectionState.EMPTY -> {
            item(key = "org_members_empty", contentType = "empty") {
                LitHubEmptyState(
                    title = stringResource(R.string.user_empty_members_title),
                    subtitle = stringResource(R.string.user_empty_members_subtitle),
                    icon = LitHubIcons.Group,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                )
            }
        }
        LitHubLoadableSectionState.CONTENT,
        LitHubLoadableSectionState.CONTENT_WITH_ERROR,
        -> {
            itemsIndexed(
                items = members,
                key = { _, user -> "org_member_${user.login}" },
                contentType = { _, _ -> "org_member_row" },
            ) { index, user ->
                Column(
                    modifier =
                        Modifier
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
            litHubPaginationFooter(
                state =
                    LitHubPaginationState(
                        hasMore = hasMore,
                        isLoading = isLoading,
                        isLoadingMore = isLoadingMore,
                        loadMoreError = loadMoreError,
                    ),
                onRetry = onLoadMore,
                key = "org_members_load_more",
                contentType = "load_more",
            )
        }
    }
}

internal fun LazyListScope.orgTeamsTabItems(
    orgLogin: String,
    teams: ImmutableList<OrgTeamSummary>,
    isLoading: Boolean,
    errorMessage: UiText?,
    isScopeMissing: Boolean,
    onRetry: () -> Unit,
) {
    val teamsSectionState =
        resolveLoadableSectionState(
            isLoading = isLoading,
            isEmpty = teams.isEmpty(),
            errorMessage = if (errorMessage != null) "error" else null,
        )
    if (teamsSectionState == LitHubLoadableSectionState.CONTENT_WITH_ERROR && errorMessage != null) {
        item(key = "org_teams_refresh_error", contentType = "status_pill") {
            LitHubInlineStatusPill(
                message = errorMessage.asString(),
                onRetry = onRetry,
            )
        }
    }
    when {
        teamsSectionState == LitHubLoadableSectionState.LOADING -> {
            item(key = "org_teams_skeleton", contentType = "skeleton") {
                LitHubListSkeleton(itemCount = 5, showDividers = false)
            }
        }
        isScopeMissing && teams.isEmpty() -> {
            item(key = "org_teams_scope_hint", contentType = "empty") {
                LitHubEmptyState(
                    title = stringResource(R.string.user_teams_restricted_title),
                    subtitle =
                        errorMessage?.asString()
                            ?: stringResource(R.string.user_org_teams_member_required_error),
                    icon = LitHubIcons.Group,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                )
            }
        }
        teamsSectionState == LitHubLoadableSectionState.ERROR_EMPTY -> {
            item(key = "org_teams_error", contentType = "error") {
                LitHubErrorState(
                    message = (errorMessage ?: GitHubError.Unknown.toUiText()).asString(),
                    onRetry = onRetry,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                )
            }
        }
        teamsSectionState == LitHubLoadableSectionState.EMPTY -> {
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
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .animateItem(),
                ) {
                    OrgTeamRow(orgLogin = orgLogin, team = team)
                    if (index < teams.lastIndex) {
                        LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                    }
                }
            }
        }
    }
}

internal fun buildOrgTeamUrl(
    orgLogin: String,
    teamSlug: String,
    webBaseUrl: String = GitHubEndpointProvider.DEFAULT_WEB_BASE_URL,
): String? {
    val org = orgLogin.trim()
    val slug = teamSlug.trim()
    if (org.isEmpty() || slug.isEmpty()) return null
    val normalizedBase = GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)
    return "$normalizedBase/orgs/$org/teams/$slug"
}

@Composable
internal fun OrgTeamRow(
    orgLogin: String,
    team: OrgTeamSummary,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val externalUrlOpener = LocalExternalUrlOpener.current
    val webBaseUrl = LocalGitHubWebBaseUrl.current
    val teamUrl = buildOrgTeamUrl(orgLogin = orgLogin, teamSlug = team.slug, webBaseUrl = webBaseUrl)
    val rawPrivacy = team.privacy?.trim().orEmpty()
    val privacyLabel =
        when (rawPrivacy.lowercase()) {
            "secret" -> stringResource(R.string.user_badge_secret)
            "closed" -> stringResource(R.string.user_badge_visible)
            "" -> null
            else -> rawPrivacy.replaceFirstChar { it.uppercase() }
        }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .then(
                    if (teamUrl != null && externalUrlOpener != null) {
                        Modifier.clickable { externalUrlOpener(teamUrl) }
                    } else {
                        Modifier
                    },
                ).padding(horizontal = 16.dp, vertical = 14.dp),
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
                    modifier =
                        Modifier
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
                        text =
                            stringResource(
                                if (team.membersCount ==
                                    1
                                ) {
                                    R.string.user_team_member_one
                                } else {
                                    R.string.user_team_member_many
                                },
                                formatCompactCount(team.membersCount),
                            ),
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
                        text =
                            stringResource(
                                if (team.reposCount ==
                                    1
                                ) {
                                    R.string.user_team_repo_one
                                } else {
                                    R.string.user_team_repo_many
                                },
                                formatCompactCount(team.reposCount),
                            ),
                        style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
