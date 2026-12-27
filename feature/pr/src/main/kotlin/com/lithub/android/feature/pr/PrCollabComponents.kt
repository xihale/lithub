package com.lithub.android.feature.pr
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lithub.android.core.designsystem.component.ClipboardCopyResult
import com.lithub.android.core.designsystem.component.ComposerTriggerToken
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubFreePanCodeSurface
import com.lithub.android.core.designsystem.component.LitHubFreePanInlineCodeViewport
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubIconActionButton
import com.lithub.android.core.designsystem.component.LitHubMarkdownComposer
import com.lithub.android.core.designsystem.component.LitHubModalBottomSheet
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.LitHubTouchTarget
import com.lithub.android.core.designsystem.component.LitHubUnsavedChangesDialog
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.copySensitiveTextToClipboard
import com.lithub.android.core.designsystem.component.parseGitHubHexColor
import com.lithub.android.core.designsystem.component.rememberFormattedRelativeTime
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubCodeShape
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubInlineCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMotion
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalCodeTheme
import com.lithub.android.core.designsystem.theme.LocalExternalUrlOpener
import com.lithub.android.core.designsystem.theme.LocalReducedMotion
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.CheckRunAnnotation
import com.lithub.android.core.model.CheckStatus
import com.lithub.android.core.model.ComposerSuggestion
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.OrgTeamSummary
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.SimpleUser
import com.lithub.android.core.model.ThreadSubscriptionState
import com.lithub.android.core.model.TimelineComment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import com.lithub.android.core.designsystem.R as DesignSystemR

enum class TriagePickerKind(
    val title: String,
) {
    LABELS("Labels"),
    ASSIGNEES("Assignees"),
    MILESTONE("Milestone"),
    REVIEWERS("Reviewers"),
}

internal data class ReactionOption(
    val apiContent: String,
    val emoji: String,
)

internal val CollabQuickReactionOptions =
    listOf(
        ReactionOption("+1", "👍"),
        ReactionOption("-1", "👎"),
        ReactionOption("laugh", "😄"),
        ReactionOption("hooray", "🎉"),
        ReactionOption("confused", "😕"),
        ReactionOption("heart", "❤️"),
        ReactionOption("rocket", "🚀"),
        ReactionOption("eyes", "👀"),
    )

internal fun reactionApiContentToEmoji(key: String): String =
    when (key.lowercase()) {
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

internal fun reactionKeyToApiContent(key: String): String =
    when (key.lowercase()) {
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
    val quoted =
        body
            .trim()
            .lines()
            .joinToString("\n") { line -> if (line.isBlank()) ">" else "> $line" }
    return if (quoted.isBlank()) "" else "\n\n$quoted"
}

internal fun appendReplyMention(
    currentDraft: String,
    authorLogin: String?,
): String {
    val trimmedAuthor = authorLogin?.trim()?.removePrefix("@").orEmpty()
    if (trimmedAuthor.isEmpty()) return currentDraft
    val mention = "@$trimmedAuthor"
    val prefix = "$mention "
    if (currentDraft.isBlank()) return prefix
    val mentionRegex = Regex("""(?i)(?:^|\s)@${Regex.escape(trimmedAuthor)}(?:\s|$|[,.:;!?])""")
    return if (!mentionRegex.containsMatchIn(currentDraft)) {
        "${currentDraft.trimEnd()} $prefix"
    } else {
        currentDraft
    }
}

internal fun nextThreadSubscriptionState(current: ThreadSubscriptionState?): ThreadSubscriptionState =
    if (current == ThreadSubscriptionState.SUBSCRIBED) {
        ThreadSubscriptionState.UNSUBSCRIBED
    } else {
        ThreadSubscriptionState.SUBSCRIBED
    }

internal fun threadSubscriptionSnackbarMessage(state: ThreadSubscriptionState): String =
    if (state == ThreadSubscriptionState.SUBSCRIBED) {
        "Subscribed to GitHub notifications"
    } else {
        "Unsubscribed from GitHub notifications"
    }

@Composable
internal fun ThreadDetailTopBar(
    repoFullName: String,
    number: Int,
    hasEntity: Boolean,
    entityLabel: String,
    isTracked: Boolean = false,
    showSubscriptionToggle: Boolean = false,
    isSubscribed: Boolean = false,
    isUpdatingSubscription: Boolean = false,
    showImmersiveToggle: Boolean = false,
    onEnterImmersive: () -> Unit = {},
    onBack: () -> Unit,
    onRepoClick: () -> Unit,
    onCopyRef: () -> Unit = {},
    onShare: (() -> Unit)? = null,
    onCopyUrl: (() -> Unit)? = null,
    onOpenInBrowser: () -> Unit = {},
    onToggleTracked: () -> Unit = {},
    onToggleSubscription: () -> Unit = {},
    modifier: Modifier = Modifier,
    menuContent: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit = {},
) {
    val extended = LitHubTheme.extendedColors
    val isPullRequestEntity = entityLabel.contains("pull request", ignoreCase = true)

    Column(modifier = modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = LitHubIcons.ArrowBack,
                    contentDescription = stringResource(R.string.pr_back_cd),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
            ThreadDetailTopBarTitle(
                repoFullName = repoFullName,
                number = number,
                entityLabel = entityLabel,
                onRepoClick = onRepoClick,
                onCopyRef = onCopyRef,
                modifier = Modifier.weight(1f),
            )
            if (showImmersiveToggle) {
                IconButton(onClick = onEnterImmersive, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = LitHubIcons.Zen,
                        contentDescription = stringResource(R.string.pr_immersive_reading_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            if (hasEntity) {
                ThreadDetailTopBarEntityActions(
                    showSubscriptionToggle = showSubscriptionToggle,
                    isSubscribed = isSubscribed,
                    isUpdatingSubscription = isUpdatingSubscription,
                    isTracked = isTracked,
                    isPullRequestEntity = isPullRequestEntity,
                    onToggleSubscription = onToggleSubscription,
                    onToggleTracked = onToggleTracked,
                    onShare = onShare,
                    onCopyUrl = onCopyUrl,
                    onOpenInBrowser = onOpenInBrowser,
                    menuContent = menuContent,
                )
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(extended.hairline))
    }
}

@Composable
private fun ThreadDetailTopBarEntityActions(
    showSubscriptionToggle: Boolean,
    isSubscribed: Boolean,
    isUpdatingSubscription: Boolean,
    isTracked: Boolean,
    isPullRequestEntity: Boolean,
    onToggleSubscription: () -> Unit,
    onToggleTracked: () -> Unit,
    onShare: (() -> Unit)?,
    onCopyUrl: (() -> Unit)?,
    onOpenInBrowser: () -> Unit,
    menuContent: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
) {
    if (showSubscriptionToggle) {
        ThreadSubscriptionIconButton(
            isSubscribed = isSubscribed,
            isUpdating = isUpdatingSubscription,
            onClick = onToggleSubscription,
        )
    }
    ThreadDetailTrackButton(
        isTracked = isTracked,
        isPullRequestEntity = isPullRequestEntity,
        onClick = onToggleTracked,
    )
    ThreadDetailOverflowMenu(
        onShare = onShare,
        onCopyUrl = onCopyUrl,
        onOpenInBrowser = onOpenInBrowser,
        menuContent = menuContent,
    )
}

@Composable
private fun ThreadDetailTopBarTitle(
    repoFullName: String,
    number: Int,
    entityLabel: String,
    onRepoClick: () -> Unit,
    onCopyRef: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .defaultMinSize(minHeight = 48.dp)
                .clip(LitHubControlShape)
                .combinedClickable(
                    onClick = onRepoClick,
                    onLongClick = onCopyRef,
                    onLongClickLabel = "Copy $entityLabel reference",
                ).padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = repoFullName,
            style =
                MaterialTheme.typography.titleSmall
                    .copy(
                        fontWeight = FontWeight.Medium,
                    ).tabularNumbers(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Text(
            text = " #$number",
            style =
                MaterialTheme.typography.titleSmall
                    .copy(
                        fontWeight = FontWeight.SemiBold,
                    ).tabularNumbers(),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun ThreadSubscriptionIconButton(
    isSubscribed: Boolean,
    isUpdating: Boolean,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = !isUpdating,
        modifier = Modifier.size(48.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSubscribed) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            Color.Transparent
                        },
                    ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isSubscribed) LitHubIcons.Notifications else LitHubIcons.NotificationsOff,
                contentDescription =
                    stringResource(
                        if (isSubscribed) {
                            R.string.pr_unsubscribe_notifications_cd
                        } else {
                            R.string.pr_subscribe_notifications_cd
                        },
                    ),
                tint =
                    if (isSubscribed) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun ThreadDetailTrackButton(
    isTracked: Boolean,
    isPullRequestEntity: Boolean,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp),
    ) {
        Icon(
            imageVector = LitHubIcons.PushPin,
            contentDescription =
                if (isTracked) {
                    stringResource(
                        if (isPullRequestEntity) R.string.pr_untrack_pr_cd else R.string.pr_untrack_issue_cd,
                    )
                } else {
                    stringResource(
                        if (isPullRequestEntity) R.string.pr_track_pr_cd else R.string.pr_track_issue_cd,
                    )
                },
            tint =
                if (isTracked) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun ThreadDetailOverflowMenu(
    onShare: (() -> Unit)?,
    onCopyUrl: (() -> Unit)?,
    onOpenInBrowser: () -> Unit,
    menuContent: @Composable ColumnScope.(dismiss: () -> Unit) -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box {
        IconButton(
            onClick = { menuExpanded = true },
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.MoreVert,
                contentDescription = stringResource(R.string.pr_more_options_cd),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }

        LitHubDropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            offset = DpOffset((-12).dp, 4.dp),
        ) {
            if (onShare != null) {
                LitHubDropdownMenuItem(
                    text = stringResource(DesignSystemR.string.designsystem_action_share),
                    leadingIcon = LitHubIcons.Share,
                    onClick = {
                        menuExpanded = false
                        onShare()
                    },
                )
            }
            if (onCopyUrl != null) {
                LitHubDropdownMenuItem(
                    text = stringResource(DesignSystemR.string.designsystem_action_copy_url),
                    leadingIcon = LitHubIcons.ContentCopy,
                    onClick = {
                        menuExpanded = false
                        onCopyUrl()
                    },
                )
            }
            LitHubDropdownMenuItem(
                text = stringResource(R.string.pr_open_in_browser),
                leadingIcon = LitHubIcons.OpenInNew,
                onClick = {
                    menuExpanded = false
                    onOpenInBrowser()
                },
            )
            menuContent { menuExpanded = false }
        }
    }
}

@Composable
internal fun HighlightedCodeSnippetBlock(code: String) {
    val extended = LitHubTheme.extendedColors
    val isDark = extended.isDark
    val codeTheme = LocalCodeTheme.current
    val defaultColor = MaterialTheme.colorScheme.onSurface
    val plainText = remember(code) { AnnotatedString(code) }
    val highlighted by produceState(initialValue = plainText, code, isDark, codeTheme) {
        value = plainText
        value =
            withContext(Dispatchers.Default) {
                highlightCodeSnippet(
                    code = code,
                    isDark = isDark,
                    codeTheme = codeTheme,
                )
            }
    }

    val accentColor = MaterialTheme.colorScheme.primary
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(extended.surfaceInset.copy(alpha = 0.55f))
                .drawBehind {
                    drawRect(
                        color = accentColor,
                        size = Size(width = 2.dp.toPx(), height = size.height),
                    )
                },
    ) {
        LitHubFreePanInlineCodeViewport(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            SelectionContainer {
                Text(
                    text = highlighted,
                    style = LitHubTheme.codeTextStyle,
                    color = defaultColor,
                    softWrap = false,
                )
            }
        }
    }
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
        LitHubIconActionButton(
            imageVector = LitHubIcons.MoreVert,
            contentDescription = stringResource(R.string.pr_comment_actions_cd),
            onClick = { expanded = true },
            iconSize = 18.dp,
            tint = extended.textTertiary,
        )
        LitHubDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            LitHubDropdownMenuItem(
                text = stringResource(R.string.pr_quote_reply),
                leadingIcon = LitHubIcons.ChatBubbleOutline,
                onClick = {
                    expanded = false
                    onQuoteReply()
                },
            )
            if (canEditOrDelete) {
                LitHubDropdownMenuItem(
                    text = stringResource(R.string.pr_action_edit),
                    leadingIcon = LitHubIcons.Edit,
                    onClick = {
                        expanded = false
                        onEdit()
                    },
                )
                LitHubDropdownMenuItem(
                    text = stringResource(R.string.pr_action_delete),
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

    val normalizedEntries =
        remember(reactions) {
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
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        normalizedEntries.forEach { (apiContent, count) ->
            val emoji = reactionApiContentToEmoji(apiContent)
            val selected = apiContent in viewerReactions || emoji in viewerReactions
            Box(
                modifier =
                    Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "Toggle $emoji reaction",
                        ) { onToggleReaction(apiContent) },
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    modifier =
                        Modifier
                            .clip(LitHubControlShape)
                            .background(
                                if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.background
                                },
                            ).border(
                                width = 0.5.dp,
                                color =
                                    if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        extended.cardBorder
                                    },
                                shape = LitHubControlShape,
                            ).padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(text = emoji, fontSize = 13.sp)
                    Text(
                        text = count.toString(),
                        style =
                            MaterialTheme.typography.labelSmall.tabularNumbers().copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                        color =
                            if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                extended.textTertiary
                            },
                    )
                }
            }
        }

        Box(
            modifier =
                Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Add reaction",
                    ) { pickerExpanded = true },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = LitHubIcons.AddReaction,
                contentDescription = stringResource(R.string.pr_add_reaction_cd),
                tint = extended.textTertiary,
                modifier = Modifier.size(18.dp),
            )
            LitHubDropdownMenu(
                expanded = pickerExpanded,
                onDismissRequest = { pickerExpanded = false },
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CollabQuickReactionOptions.chunked(4).forEach { rowOptions ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            rowOptions.forEach { option ->
                                val isSelected =
                                    option.apiContent in viewerReactions || option.emoji in viewerReactions
                                Box(
                                    modifier =
                                        Modifier
                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            .clip(LitHubControlShape)
                                            .background(
                                                if (isSelected) {
                                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                                } else {
                                                    Color.Transparent
                                                },
                                            ).clickable(
                                                role = Role.Button,
                                                onClickLabel = "Toggle ${option.emoji} reaction",
                                            ) {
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
            }
        }

        if (onReply != null) {
            Box(
                modifier =
                    Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clickable(role = Role.Button, onClick = onReply)
                        .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.pr_action_reply),
                    style = MaterialTheme.typography.labelMedium,
                    color = extended.textTertiary,
                )
            }
        }
    }
}

@Composable
internal fun TriageMetadataSection(
    labels: List<String>,
    assignees: List<String>,
    milestone: String?,
    labelColors: Map<String, String> = emptyMap(),
    issueType: String? = null,
    issueTypeColor: String? = null,
    reviewers: List<String> = emptyList(),
    teamReviewers: List<String> = emptyList(),
    repoOwner: String = "",
    showReviewers: Boolean = false,
    canTriage: Boolean,
    onUserClick: (String) -> Unit,
    onEditTriage: (TriagePickerKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val hasAnyMetadata =
        !issueType.isNullOrBlank() ||
            labels.isNotEmpty() ||
            assignees.isNotEmpty() ||
            !milestone.isNullOrBlank() ||
            (showReviewers && (reviewers.isNotEmpty() || teamReviewers.isNotEmpty()))

    if (!hasAnyMetadata && !canTriage) return

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (!issueType.isNullOrBlank()) {
            val typeTint =
                parseGitHubHexColor(
                    hex = gitHubNamedColorHex(issueTypeColor.orEmpty()),
                    fallback = extended.coral,
                )
            Surface(
                shape = LitHubControlShape,
                color = typeTint.copy(alpha = 0.16f),
            ) {
                Row(
                    modifier =
                        Modifier
                            .height(26.dp)
                            .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = LitHubIcons.BugReport,
                        contentDescription = null,
                        tint = typeTint,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = issueType,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        labels.forEach { label ->
            val rawHex = labelColors[label].orEmpty()
            val hasCustomColor = rawHex.isNotBlank()
            val labelTint =
                if (hasCustomColor) {
                    parseGitHubHexColor(hex = rawHex, fallback = MaterialTheme.colorScheme.primary)
                } else {
                    Color.Unspecified
                }
            val labelChip: @Composable () -> Unit = {
                Surface(
                    shape = LitHubControlShape,
                    color = if (hasCustomColor) labelTint.copy(alpha = 0.16f) else extended.subtlePill,
                ) {
                    Row(
                        modifier =
                            Modifier
                                .height(26.dp)
                                .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = LitHubIcons.LocalOffer,
                            contentDescription = null,
                            tint = if (hasCustomColor) labelTint else MaterialTheme.colorScheme.onSurfaceVariant,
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
            if (canTriage) {
                LitHubTouchTarget(
                    onClick = { onEditTriage(TriagePickerKind.LABELS) },
                    role = Role.Button,
                ) {
                    labelChip()
                }
            } else {
                labelChip()
            }
        }

        assignees.forEach { assignee ->
            LitHubTouchTarget(
                onClick = { onUserClick(assignee) },
                role = Role.Button,
            ) {
                Surface(
                    shape = LitHubControlShape,
                    color = extended.subtlePill,
                ) {
                    Row(
                        modifier =
                            Modifier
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
        }

        if (showReviewers) {
            teamReviewers.forEach { teamSlug ->
                val teamLabel = if (repoOwner.isNotBlank()) "@$repoOwner/$teamSlug" else "@$teamSlug"
                val teamChip: @Composable () -> Unit = {
                    Surface(
                        shape = LitHubControlShape,
                        color = extended.subtlePill,
                    ) {
                        Row(
                            modifier =
                                Modifier
                                    .height(26.dp)
                                    .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = LitHubIcons.Group,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = teamLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (canTriage) {
                    LitHubTouchTarget(
                        onClick = { onEditTriage(TriagePickerKind.REVIEWERS) },
                        role = Role.Button,
                    ) {
                        teamChip()
                    }
                } else {
                    teamChip()
                }
            }

            reviewers.forEach { reviewer ->
                LitHubTouchTarget(
                    onClick = { onUserClick(reviewer) },
                    role = Role.Button,
                ) {
                    Surface(
                        shape = LitHubControlShape,
                        color = extended.subtlePill,
                    ) {
                        Row(
                            modifier =
                                Modifier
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
                                text = stringResource(R.string.pr_review_by, reviewer),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        milestone?.takeIf { it.isNotBlank() }?.let { ms ->
            val milestoneChip: @Composable () -> Unit = {
                Surface(
                    shape = LitHubControlShape,
                    color = extended.subtlePill,
                ) {
                    Row(
                        modifier =
                            Modifier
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
                LitHubTouchTarget(
                    onClick = { onEditTriage(TriagePickerKind.MILESTONE) },
                    role = Role.Button,
                ) {
                    milestoneChip()
                }
            } else {
                milestoneChip()
            }
        }

        if (canTriage) {
            if (labels.isEmpty()) {
                TriageActionTrigger(
                    label = stringResource(R.string.pr_triage_label),
                    onClick = { onEditTriage(TriagePickerKind.LABELS) },
                )
            }
            if (assignees.isEmpty()) {
                TriageActionTrigger(
                    label = stringResource(R.string.pr_triage_assignee),
                    onClick = { onEditTriage(TriagePickerKind.ASSIGNEES) },
                )
            } else {
                TriageIconTrigger(
                    icon = LitHubIcons.PersonAdd,
                    contentDescription = stringResource(R.string.pr_edit_assignees_cd),
                    onClick = { onEditTriage(TriagePickerKind.ASSIGNEES) },
                )
            }
            if (milestone.isNullOrBlank()) {
                TriageActionTrigger(
                    label = stringResource(R.string.pr_triage_milestone),
                    onClick = { onEditTriage(TriagePickerKind.MILESTONE) },
                )
            }
            if (showReviewers) {
                if (reviewers.isEmpty() && teamReviewers.isEmpty()) {
                    TriageActionTrigger(
                        label = stringResource(R.string.pr_triage_reviewer),
                        onClick = { onEditTriage(TriagePickerKind.REVIEWERS) },
                    )
                } else {
                    TriageActionTrigger(
                        label = stringResource(R.string.pr_triage_reviewers),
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
    LitHubTouchTarget(
        onClick = onClick,
        role = Role.Button,
    ) {
        Surface(
            shape = LitHubControlShape,
            color = extended.subtlePill.copy(alpha = 0.65f),
        ) {
            Row(
                modifier =
                    Modifier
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
}

@Composable
private fun TriageIconTrigger(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    LitHubTouchTarget(
        onClick = onClick,
        role = Role.Button,
        onClickLabel = contentDescription,
    ) {
        Surface(
            shape = LitHubControlShape,
            color = extended.subtlePill.copy(alpha = 0.65f),
        ) {
            Box(
                modifier =
                    Modifier
                        .height(26.dp)
                        .padding(horizontal = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = extended.textTertiary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TriagePickerSheet(
    kind: TriagePickerKind,
    isLoading: Boolean,
    isSaving: Boolean,
    errorMessage: GitHubError?,
    availableLabels: List<RepoLabel>,
    selectedLabels: Set<String>,
    availableUsers: List<SimpleUser>,
    selectedUsers: Set<String>,
    availableTeams: List<OrgTeamSummary> = emptyList(),
    selectedTeams: Set<String> = emptySet(),
    availableMilestones: List<RepoMilestone>,
    selectedMilestoneNumber: Int?,
    onToggleLabel: (String) -> Unit,
    onToggleUser: (String) -> Unit,
    onToggleTeam: (String) -> Unit = {},
    onSelectMilestone: (Int?) -> Unit,
    onRetry: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val sheetState =
        rememberBottomSheetState(
            SheetValue.Hidden,
            setOf(SheetValue.Hidden, SheetValue.Expanded),
        )

    LitHubModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        ) {
            Row(
                modifier =
                    Modifier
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
                        Text(stringResource(R.string.pr_action_save), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            when {
                isLoading -> {
                    Box(
                        modifier =
                            Modifier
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
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = errorMessage.asString(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = extended.coral,
                        )
                        TextButton(onClick = onRetry) {
                            Text(stringResource(R.string.pr_action_retry))
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier =
                            Modifier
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
                                        val dotColor =
                                            remember(label.colorHex, extended.textTertiary) {
                                                parseGitHubHexColor(label.colorHex, extended.textTertiary)
                                            }
                                        Row(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .clickable { onToggleLabel(label.name) }
                                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Box(
                                                modifier =
                                                    Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(dotColor),
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = label.name,
                                                    style =
                                                        MaterialTheme.typography.bodyMedium.copy(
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
                                                    contentDescription = stringResource(R.string.pr_selected_cd),
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                                    }
                                }
                            }

                            TriagePickerKind.ASSIGNEES -> {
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
                                        TriageUserPickerRow(
                                            user = user,
                                            isSelected = user.login in selectedUsers,
                                            onClick = { onToggleUser(user.login) },
                                        )
                                    }
                                }
                            }

                            TriagePickerKind.REVIEWERS -> {
                                if (availableTeams.isEmpty() && availableUsers.isEmpty()) {
                                    item(key = "empty-reviewers") {
                                        EmptyPickerRow(stringResource(R.string.pr_no_reviewers_found))
                                    }
                                } else {
                                    if (availableTeams.isNotEmpty()) {
                                        item(key = "section-teams", contentType = "triage_section_header") {
                                            TriagePickerSectionHeader(
                                                title = stringResource(R.string.pr_reviewers_section_teams),
                                            )
                                        }
                                        items(
                                            items = availableTeams,
                                            key = { "team-${it.slug}" },
                                            contentType = { "triage_team" },
                                        ) { team ->
                                            TriageTeamPickerRow(
                                                team = team,
                                                isSelected = team.slug in selectedTeams,
                                                onClick = { onToggleTeam(team.slug) },
                                            )
                                        }
                                        if (availableUsers.isNotEmpty()) {
                                            item(key = "section-divider", contentType = "triage_section_divider") {
                                                LitHubHairlineDivider(
                                                    modifier = Modifier.padding(vertical = 4.dp),
                                                )
                                            }
                                        }
                                    }
                                    if (availableUsers.isNotEmpty()) {
                                        item(key = "section-people", contentType = "triage_section_header") {
                                            TriagePickerSectionHeader(
                                                title = stringResource(R.string.pr_reviewers_section_people),
                                            )
                                        }
                                        items(
                                            items = availableUsers,
                                            key = { "user-${it.login}" },
                                            contentType = { "triage_user" },
                                        ) { user ->
                                            TriageUserPickerRow(
                                                user = user,
                                                isSelected = user.login in selectedUsers,
                                                onClick = { onToggleUser(user.login) },
                                            )
                                        }
                                    }
                                }
                            }

                            TriagePickerKind.MILESTONE -> {
                                item(key = "clear-milestone") {
                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .clickable { onSelectMilestone(null) }
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.pr_no_milestone),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (selectedMilestoneNumber == null) {
                                            Icon(
                                                imageVector = LitHubIcons.Check,
                                                contentDescription = stringResource(R.string.pr_selected_cd),
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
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
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .clickable { onSelectMilestone(milestone.number) }
                                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = milestone.title,
                                                    style =
                                                        MaterialTheme.typography.bodyMedium.copy(
                                                            fontWeight = FontWeight.Medium,
                                                        ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text =
                                                        stringResource(
                                                            R.string.pr_milestone_counts,
                                                            milestone.openIssues,
                                                            milestone.closedIssues,
                                                        ),
                                                    style = LitHubMetaTextStyle.tabularNumbers(),
                                                    color = extended.textTertiary,
                                                )
                                            }
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = LitHubIcons.Check,
                                                    contentDescription = stringResource(R.string.pr_selected_cd),
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                        LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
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
private fun TriagePickerSectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
    )
}

@Composable
private fun TriageTeamPickerRow(
    team: OrgTeamSummary,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = LitHubIcons.Group,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = team.slug.ifBlank { team.name },
            style =
                MaterialTheme.typography.bodyMedium.copy(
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
                contentDescription = stringResource(R.string.pr_selected_cd),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
    LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
}

@Composable
private fun TriageUserPickerRow(
    user: SimpleUser,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(onClick = onClick)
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
            style =
                MaterialTheme.typography.bodyMedium.copy(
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
                contentDescription = stringResource(R.string.pr_selected_cd),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
    LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
}

@Composable
private fun EmptyPickerRow(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = LitHubTheme.extendedColors.textTertiary,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
    )
}

@Composable
internal fun DetailEditSheetScaffold(
    title: String,
    isSaving: Boolean,
    canSave: Boolean,
    contentHorizontalPadding: Dp,
    hasUnsavedChanges: Boolean,
    showDiscardDialog: Boolean,
    onDismiss: () -> Unit,
    onKeepEditing: () -> Unit,
    onConfirmDiscard: () -> Unit,
    onSave: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    LitHubPredictiveBackContainer(
        enabled = !isSaving,
        interceptExit = hasUnsavedChanges,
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
                                    contentDescription = stringResource(R.string.pr_back_cd),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        },
                        title = {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        actions = {
                            Button(
                                onClick = onSave,
                                enabled = canSave && !isSaving,
                                shape = LitHubControlShape,
                                modifier =
                                    Modifier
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
                                        text = stringResource(R.string.pr_action_save),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        },
                    )
                }
            },
        ) { innerPadding ->
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .navigationBarsPadding()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = contentHorizontalPadding, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }

    if (showDiscardDialog) {
        LitHubUnsavedChangesDialog(
            onKeepEditing = onKeepEditing,
            onDiscard = onConfirmDiscard,
        )
    }
}

@Composable
internal fun EditCommentBottomSheet(
    bodyDraft: String,
    isSaving: Boolean,
    hasUnsavedChanges: Boolean,
    showDiscardDialog: Boolean,
    onBodyChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onKeepEditing: () -> Unit,
    onConfirmDiscard: () -> Unit,
    onSave: () -> Unit,
    savedReplies: List<SavedReply> = emptyList(),
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    suggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingSuggestions: Boolean = false,
    onTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
) {
    DetailEditSheetScaffold(
        title = stringResource(R.string.pr_edit_comment_title),
        isSaving = isSaving,
        canSave = bodyDraft.isNotBlank(),
        contentHorizontalPadding = 0.dp,
        hasUnsavedChanges = hasUnsavedChanges,
        showDiscardDialog = showDiscardDialog,
        onDismiss = onDismiss,
        onKeepEditing = onKeepEditing,
        onConfirmDiscard = onConfirmDiscard,
        onSave = onSave,
    ) {
        LitHubMarkdownComposer(
            text = bodyDraft,
            onTextChange = onBodyChange,
            placeholder = stringResource(R.string.pr_field_comment_md),
            enabled = !isSaving,
            minEditorHeight = 200.dp,
            savedReplies = savedReplies,
            showSavedRepliesAction = true,
            onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
            suggestions = suggestions,
            isLoadingSuggestions = isLoadingSuggestions,
            onTriggerChanged = onTriggerChanged,
            horizontalContentPadding = 16.dp,
        )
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
                text = stringResource(R.string.pr_delete_comment_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.pr_delete_comment_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isDeleting,
                shape = LitHubControlShape,
                colors =
                    ButtonDefaults.buttonColors(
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
                    Text(stringResource(R.string.pr_action_delete))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDeleting) {
                Text(stringResource(R.string.pr_action_cancel))
            }
        },
    )
}

internal data class LockReasonOption(
    val apiValue: String?,
    val label: String,
)

internal val ConversationLockReasonOptions =
    listOf(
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
    val reasonLabel =
        remember(lockReason) {
            lockReason?.trim()?.takeIf { it.isNotEmpty() }?.lowercase()
        }
    val message =
        if (reasonLabel != null) {
            "Conversation locked as $reasonLabel"
        } else {
            "This conversation is locked"
        }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(extended.amberContainer.copy(alpha = 0.55f))
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = LitHubIcons.Key,
            contentDescription = stringResource(R.string.pr_locked_cd),
            tint = extended.amber,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
                text = stringResource(R.string.pr_lock_conversation_title),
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
                    text = stringResource(R.string.pr_lock_conversation_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                ConversationLockReasonOptions.forEach { option ->
                    val isSelected = selectedReason == option.apiValue
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(LitHubControlShape)
                                .selectable(
                                    selected = isSelected,
                                    enabled = !isSubmitting,
                                    role = Role.RadioButton,
                                    onClick = { selectedReason = option.apiValue },
                                ).padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector =
                                if (isSelected) {
                                    LitHubIcons.CheckCircle
                                } else {
                                    LitHubIcons.RadioButtonUnchecked
                                },
                            contentDescription = null,
                            tint =
                                if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    extended.textTertiary
                                },
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = option.label,
                            style =
                                MaterialTheme.typography.bodyMedium.copy(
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
                    Text(stringResource(R.string.pr_action_lock))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text(stringResource(R.string.pr_action_cancel))
            }
        },
    )
}

@Composable
internal fun PrReviewersSummaryStrip(
    reviews: List<PrReviewSummary>,
    onUserClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (reviews.isEmpty()) return
    val extended = LitHubTheme.extendedColors

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.pr_section_reviews),
            style = LitHubMetaTextStyle.copy(fontWeight = FontWeight.Medium),
            color = extended.textTertiary,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            reviews.forEach { review ->
                val normalizedState = review.state.uppercase()
                val (icon, tint, label) =
                    when (normalizedState) {
                        "APPROVED" -> Triple(LitHubIcons.CheckCircle, extended.emerald, "Approved")
                        "CHANGES_REQUESTED" -> Triple(LitHubIcons.ErrorOutline, extended.coral, "Changes requested")
                        "DISMISSED" -> Triple(LitHubIcons.Close, extended.textTertiary, "Dismissed")
                        else ->
                            Triple(
                                LitHubIcons.ChatBubbleOutline,
                                MaterialTheme.colorScheme.onSurfaceVariant,
                                "Commented",
                            )
                    }
                val chipContainer =
                    when (normalizedState) {
                        "APPROVED" -> extended.emeraldContainer.copy(alpha = 0.45f)
                        "CHANGES_REQUESTED" -> extended.coralContainer.copy(alpha = 0.45f)
                        else -> extended.surfaceInset
                    }
                Surface(
                    onClick = { onUserClick(review.reviewerLogin) },
                    shape = LitHubControlShape,
                    color = chipContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        LitHubAvatar(
                            avatarUrl =
                                review.reviewerAvatarUrl.ifBlank {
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
}

@Composable
internal fun PrTimelineEventRow(
    event: PrTimelineEvent,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    onUserClick: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
    pageWebUrl: String? = null,
    isPullRequest: Boolean = true,
    currentRepoFullName: String? = null,
    fallbackCloseReason: String? = null,
) {
    val extended = LitHubTheme.extendedColors
    val type = event.eventType.lowercase()
    val actor = event.actorLogin.ifBlank { "Someone" }
    val fullSha = event.commitSha?.trim()?.takeIf { it.isNotEmpty() }
    val shortSha = fullSha?.take(7)
    val itemNoun = if (isPullRequest) "pull request" else "issue"

    val (icon, iconTint, summaryText) =
        when (type) {
            "committed" -> {
                val firstLine =
                    event.commitMessage
                        ?.lineSequence()
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                val msg =
                    buildString {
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
                    else ->
                        Triple(LitHubIcons.ChatBubbleOutline, MaterialTheme.colorScheme.onSurfaceVariant, "reviewed")
                }
            }
            "labeled" -> Triple(LitHubIcons.LocalOffer, extended.textTertiary, "added label")
            "unlabeled" -> Triple(LitHubIcons.LocalOffer, extended.textTertiary, "removed label")
            "issue_type_added" -> Triple(LitHubIcons.BugReport, extended.textTertiary, "added issue type")
            "issue_type_removed" -> Triple(LitHubIcons.BugReport, extended.textTertiary, "removed issue type")
            "issue_type_changed" -> Triple(LitHubIcons.BugReport, extended.textTertiary, "changed issue type")
            "milestoned" -> {
                val title = event.milestoneTitle?.takeIf { it.isNotBlank() }
                Triple(
                    LitHubIcons.History,
                    extended.textTertiary,
                    if (title != null) "added milestone \"$title\"" else "added a milestone",
                )
            }
            "demilestoned" -> {
                val title = event.milestoneTitle?.takeIf { it.isNotBlank() }
                Triple(
                    LitHubIcons.History,
                    extended.textTertiary,
                    if (title != null) "removed milestone \"$title\"" else "removed a milestone",
                )
            }
            "assigned" -> {
                val target = event.targetLogin?.takeIf { it.isNotBlank() }
                Triple(
                    LitHubIcons.Person,
                    extended.textTertiary,
                    if (target != null) "assigned $target" else "assigned this",
                )
            }
            "unassigned" -> {
                val target = event.targetLogin?.takeIf { it.isNotBlank() }
                Triple(
                    LitHubIcons.Person,
                    extended.textTertiary,
                    if (target != null) "unassigned $target" else "unassigned this",
                )
            }
            "review_requested" -> {
                val target = event.targetLogin?.takeIf { it.isNotBlank() }
                Triple(
                    LitHubIcons.PersonAdd,
                    extended.textTertiary,
                    if (target != null) "requested review from $target" else "requested a review",
                )
            }
            "review_request_removed" -> {
                val target = event.targetLogin?.takeIf { it.isNotBlank() }
                Triple(
                    LitHubIcons.PersonAdd,
                    extended.textTertiary,
                    if (target != null) "removed review request for $target" else "removed a review request",
                )
            }
            "renamed" -> {
                val desc =
                    if (!event.renameFrom.isNullOrBlank() && !event.renameTo.isNullOrBlank()) {
                        "changed title from \"${event.renameFrom}\" to \"${event.renameTo}\""
                    } else {
                        "renamed this $itemNoun"
                    }
                Triple(LitHubIcons.Edit, extended.textTertiary, desc)
            }
            "head_ref_force_pushed" -> Triple(LitHubIcons.Sync, extended.amber, "force-pushed the branch")
            "referenced" -> Triple(LitHubIcons.Commit, extended.textTertiary, "referenced this in a commit")
            "cross-referenced" -> Triple(LitHubIcons.OpenInNew, extended.textTertiary, "mentioned this")
            "connected" -> {
                val targetLabel =
                    if (event.referenceIsPullRequest) {
                        "a pull request that will close this $itemNoun"
                    } else {
                        "a related issue"
                    }
                Triple(LitHubIcons.GitPullRequest, extended.purple, "linked $targetLabel")
            }
            "disconnected" -> {
                val targetLabel = if (event.referenceIsPullRequest) "a pull request" else "a related issue"
                Triple(LitHubIcons.Close, extended.textTertiary, "unlinked $targetLabel")
            }
            "merged" -> Triple(LitHubIcons.GitMerge, extended.purple, "merged this pull request")
            "closed" -> {
                val effectiveReason = event.stateReason?.takeIf { it.isNotBlank() } ?: fallbackCloseReason
                val reasonText =
                    when (effectiveReason?.lowercase()) {
                        "completed" -> " as completed"
                        "not_planned" -> " as not planned"
                        "duplicate" -> " as duplicate"
                        else -> ""
                    }
                val isMutedClose =
                    effectiveReason.equals("not_planned", ignoreCase = true) ||
                        effectiveReason.equals("duplicate", ignoreCase = true)
                val closeTint =
                    when {
                        isMutedClose -> extended.textTertiary
                        !isPullRequest -> extended.purple
                        else -> extended.coral
                    }
                val closeIcon =
                    if (!isPullRequest && !isMutedClose) {
                        LitHubIcons.CheckCircleOutline
                    } else {
                        LitHubIcons.Close
                    }
                Triple(closeIcon, closeTint, "closed this $itemNoun$reasonText")
            }
            "reopened" -> Triple(LitHubIcons.CheckCircleOutline, extended.emerald, "reopened this $itemNoun")
            "locked" -> {
                val reason = event.lockReason?.trim()?.takeIf { it.isNotEmpty() }
                Triple(
                    LitHubIcons.Key,
                    extended.amber,
                    if (reason != null) "locked this conversation as $reason" else "locked this conversation",
                )
            }
            "unlocked" -> Triple(LitHubIcons.Key, extended.emerald, "unlocked this conversation")
            "pinned" -> Triple(LitHubIcons.History, extended.textTertiary, "pinned this $itemNoun")
            "unpinned" -> Triple(LitHubIcons.History, extended.textTertiary, "unpinned this $itemNoun")
            "marked_as_duplicate" -> Triple(LitHubIcons.Close, extended.textTertiary, "marked this as a duplicate")
            "unmarked_as_duplicate" ->
                Triple(
                    LitHubIcons.CheckCircleOutline,
                    extended.emerald,
                    "unmarked this as a duplicate",
                )
            "transferred" -> Triple(LitHubIcons.OpenInNew, extended.textTertiary, "transferred this $itemNoun")
            "review_dismissed" -> Triple(LitHubIcons.Close, extended.textTertiary, "dismissed a review")
            "comment_deleted" -> Triple(LitHubIcons.Close, extended.textTertiary, "deleted a comment")
            "convert_to_draft" ->
                Triple(LitHubIcons.EditNote, extended.textTertiary, "marked this pull request as draft")
            "ready_for_review" ->
                Triple(
                    LitHubIcons.CheckCircleOutline,
                    extended.emerald,
                    "marked this pull request as ready for review",
                )
            else -> Triple(LitHubIcons.History, extended.textTertiary, type.replace('_', ' '))
        }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier =
                Modifier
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
                    modifier =
                        Modifier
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

                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text =
                            buildAnnotatedString {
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
                        modifier =
                            Modifier.clickable(enabled = event.actorLogin.isNotBlank()) {
                                onUserClick(event.actorLogin)
                            },
                    )

                    val isCommitEvent =
                        type == "committed" ||
                            type == "merged" ||
                            type == "head_ref_force_pushed" ||
                            type == "referenced"
                    if (shortSha != null && isCommitEvent) {
                        val commitWebUrl =
                            event.commitUrl
                                ?: currentRepoFullName
                                    ?.takeIf { it.contains("/") }
                                    ?.let { "https://github.com/$it/commit/${fullSha.orEmpty()}" }
                        Surface(
                            shape = LitHubControlShape,
                            color = Color.Black.copy(alpha = if (extended.isDark) 0.28f else 0.05f),
                            modifier =
                                Modifier
                                    .clip(LitHubControlShape)
                                    .clickable(enabled = !commitWebUrl.isNullOrBlank()) {
                                        commitWebUrl?.let(onOpenUrl)
                                    },
                        ) {
                            Text(
                                text = shortSha,
                                style = LitHubInlineCodeTextStyle,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                    }

                    if ((type == "labeled" || type == "unlabeled") && !event.labelName.isNullOrBlank()) {
                        val labelTint =
                            parseGitHubHexColor(
                                hex = event.labelColor.orEmpty(),
                                fallback = MaterialTheme.colorScheme.primary,
                            )
                        Surface(
                            shape = LitHubControlShape,
                            color = labelTint.copy(alpha = 0.16f),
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

                    val isIssueTypeEvent =
                        type == "issue_type_added" ||
                            type == "issue_type_removed" ||
                            type == "issue_type_changed"
                    if (isIssueTypeEvent && !event.issueTypeName.isNullOrBlank()) {
                        val typeTint =
                            parseGitHubHexColor(
                                hex = gitHubNamedColorHex(event.issueTypeColor.orEmpty()),
                                fallback = extended.coral,
                            )
                        Surface(
                            shape = LitHubControlShape,
                            color = typeTint.copy(alpha = 0.16f),
                        ) {
                            Text(
                                text = event.issueTypeName.orEmpty(),
                                style = LitHubMetaTextStyle.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                if (event.createdAt.isNotBlank()) {
                    val eventRelativeTime = rememberFormattedRelativeTime(event.createdAt)
                    Text(
                        text = eventRelativeTime,
                        style = LitHubMetaTextStyle.tabularNumbers(),
                        color = extended.textTertiary,
                        maxLines = 1,
                    )
                }
            }

            if ((type == "cross-referenced" || type == "connected" || type == "disconnected") &&
                (!event.referenceTitle.isNullOrBlank() || event.referenceNumber != null)
            ) {
                val refIcon =
                    when {
                        event.referenceIsPullRequest &&
                            event.referenceState.equals("merged", ignoreCase = true) -> LitHubIcons.GitMerge
                        event.referenceIsPullRequest -> LitHubIcons.GitPullRequest
                        event.referenceState.equals("closed", ignoreCase = true) -> LitHubIcons.CheckCircleOutline
                        else -> LitHubIcons.RadioButtonUnchecked
                    }
                val isMergedOrClosedRef =
                    event.referenceState.equals("merged", ignoreCase = true) ||
                        event.referenceState.equals("closed", ignoreCase = true)
                val refTint =
                    when {
                        event.referenceIsPullRequest && isMergedOrClosedRef -> extended.purple
                        event.referenceIsPullRequest -> extended.emerald
                        event.referenceState.equals("closed", ignoreCase = true) -> extended.purple
                        else -> extended.emerald
                    }
                val refNumberLabel =
                    event.referenceNumber?.let { num ->
                        val refRepo = event.referenceRepoFullName?.takeIf { it.isNotBlank() }
                        val isCrossRepo = refRepo != null && !refRepo.equals(currentRepoFullName, ignoreCase = true)
                        if (isCrossRepo) "$refRepo#$num" else "#$num"
                    }
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 30.dp)
                            .clip(LitHubControlShape)
                            .clickable(enabled = !event.referenceUrl.isNullOrBlank()) {
                                event.referenceUrl?.let(onOpenUrl)
                            }.padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = refIcon,
                        contentDescription = null,
                        tint = refTint,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text =
                            buildAnnotatedString {
                                if (!event.referenceTitle.isNullOrBlank()) {
                                    withStyle(
                                        SpanStyle(
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        ),
                                    ) {
                                        append(event.referenceTitle)
                                    }
                                }
                                if (refNumberLabel != null) {
                                    if (!event.referenceTitle.isNullOrBlank()) append(" ")
                                    withStyle(
                                        SpanStyle(
                                            fontWeight = FontWeight.Normal,
                                            color = extended.textTertiary,
                                        ),
                                    ) {
                                        append(refNumberLabel)
                                    }
                                }
                            },
                        style = LitHubMetaTextStyle.tabularNumbers(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            val dismissalMessage = event.dismissalMessage
            if (type == "review_dismissed" && !dismissalMessage.isNullOrBlank()) {
                Text(
                    text = dismissalMessage,
                    style = LitHubMetaTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 30.dp),
                )
            }

            if (type == "reviewed" && event.body.isNotBlank()) {
                Surface(
                    shape = LitHubCodeShape,
                    color = extended.codeWell,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 30.dp),
                ) {
                    Box(modifier = Modifier.padding(vertical = 8.dp)) {
                        CollapsibleLitHubMarkdown(
                            markdown = event.body,
                            stateKey = "pr-event-body-${event.id}",
                            baseRawImageUrl = baseRawImageUrl,
                            baseWebUrl = baseWebUrl,
                            pageWebUrl = pageWebUrl,
                            contentHorizontalPadding = 10.dp,
                            onLinkClick = onOpenUrl,
                            onUserClick = onUserClick,
                        )
                    }
                }
            }
        }
    }
}

private fun gitHubNamedColorHex(color: String): String =
    when (color.lowercase()) {
        "red" -> "d1242f"
        "orange" -> "bc4c00"
        "yellow" -> "9a6700"
        "green" -> "1a7f37"
        "blue" -> "0969da"
        "purple" -> "8250df"
        "pink" -> "bf3989"
        "gray", "grey" -> "656d76"
        else -> color
    }

@Composable
internal fun CheckRunDetailSheet(
    check: PrCheckRunItem,
    externalUrl: String,
    annotations: List<CheckRunAnnotation>,
    isLoadingAnnotations: Boolean,
    annotationsError: GitHubError?,
    jobLogs: String?,
    jobLogsTruncated: Boolean,
    isLoadingJobLogs: Boolean,
    jobLogsError: GitHubError?,
    onRetry: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onLogsCopied: (ClipboardCopyResult) -> Unit,
    onDismiss: () -> Unit,
    rerunningWorkflowRunId: Long? = null,
    snackbarHostState: SnackbarHostState? = null,
    onRerunFailedJobs: (Long) -> Unit = {},
    onRerunAllJobs: (Long) -> Unit = {},
) {
    val extended = LitHubTheme.extendedColors
    val context = LocalContext.current
    val externalUrlOpener = LocalExternalUrlOpener.current
    val isGitHubActions = check.appSlug.equals("github-actions", ignoreCase = true) && check.checkRunId > 0L
    val workflowRunId = check.workflowRunId.takeIf { check.canRerunWorkflow() }
    var rerunMenuExpanded by remember(check.id, workflowRunId) { mutableStateOf(false) }

    val (statusIcon, statusTint, statusLabel) =
        when (check.status) {
            CheckStatus.PASSING -> Triple(LitHubIcons.CheckCircle, extended.emerald, "Passed")
            CheckStatus.RUNNING -> Triple(LitHubIcons.Sync, MaterialTheme.colorScheme.primary, "Running")
            CheckStatus.FAILING -> Triple(LitHubIcons.ErrorOutline, extended.coral, "Failed")
            CheckStatus.PENDING -> Triple(LitHubIcons.Schedule, extended.amber, "Pending")
        }

    val meta =
        listOfNotNull(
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
            snackbarHost = {
                if (snackbarHostState != null) {
                    LitHubSnackbarHost(
                        hostState = snackbarHostState,
                        windowInsets = WindowInsets.navigationBars,
                    )
                }
            },
            topBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LitHubTopAppBar(
                        modifier = Modifier.statusBarsPadding(),
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = LitHubIcons.ArrowBack,
                                    contentDescription = stringResource(R.string.pr_back_cd),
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
                                        style =
                                            MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                            ),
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
                            if (workflowRunId != null) {
                                Box {
                                    if (rerunningWorkflowRunId == workflowRunId) {
                                        Box(
                                            modifier = Modifier.size(48.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                            )
                                        }
                                    } else {
                                        IconButton(
                                            onClick = { rerunMenuExpanded = true },
                                            enabled = rerunningWorkflowRunId == null,
                                        ) {
                                            Icon(
                                                imageVector = LitHubIcons.Sync,
                                                contentDescription = stringResource(R.string.pr_rerun_workflow_cd),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                    LitHubDropdownMenu(
                                        expanded = rerunMenuExpanded,
                                        onDismissRequest = { rerunMenuExpanded = false },
                                    ) {
                                        if (check.status == CheckStatus.FAILING) {
                                            LitHubDropdownMenuItem(
                                                text = stringResource(R.string.pr_rerun_failed_jobs),
                                                leadingIcon = LitHubIcons.PlayCircle,
                                                onClick = {
                                                    rerunMenuExpanded = false
                                                    onRerunFailedJobs(workflowRunId)
                                                },
                                            )
                                        }
                                        LitHubDropdownMenuItem(
                                            text = stringResource(R.string.pr_rerun_all_jobs),
                                            leadingIcon = LitHubIcons.Sync,
                                            onClick = {
                                                rerunMenuExpanded = false
                                                onRerunAllJobs(workflowRunId)
                                            },
                                        )
                                    }
                                }
                            }
                            if (isGitHubActions && !jobLogs.isNullOrBlank()) {
                                IconButton(
                                    onClick = {
                                        val result = copySensitiveTextToClipboard(context, check.name, jobLogs)
                                        onLogsCopied(result)
                                    },
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.ContentCopy,
                                        contentDescription = stringResource(R.string.pr_copy_logs),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            IconButton(
                                onClick = { externalUrlOpener?.invoke(externalUrl) ?: onOpenUrl(externalUrl) },
                            ) {
                                Icon(
                                    imageVector = LitHubIcons.OpenInNew,
                                    contentDescription = stringResource(R.string.pr_open_check_github_cd),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                    )
                }
            },
        ) { innerPadding ->
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!check.outputTitle.isNullOrBlank() || !check.outputSummary.isNullOrBlank()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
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
                }

                // Annotations section
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text =
                            if (annotations.isNotEmpty()) {
                                stringResource(R.string.pr_annotations_count, annotations.size)
                            } else {
                                stringResource(R.string.pr_annotations_title)
                            },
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
                                    text = stringResource(R.string.pr_loading_annotations),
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
                                    text = annotationsError.asString(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extended.coral,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onRetry) {
                                    Text(stringResource(R.string.pr_action_retry))
                                }
                            }
                        }
                        annotations.isEmpty() -> {
                            Text(
                                text = stringResource(R.string.pr_no_annotations),
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.textTertiary,
                            )
                        }
                        else -> {
                            annotations.forEach { annotation ->
                                val level = annotation.annotationLevel.lowercase()
                                val levelColor =
                                    when (level) {
                                        "failure" -> extended.coral
                                        "warning" -> extended.amber
                                        else -> MaterialTheme.colorScheme.primary
                                    }
                                val lineRange =
                                    if (annotation.endLine > annotation.startLine) {
                                        "${annotation.startLine}-${annotation.endLine}"
                                    } else {
                                        "${annotation.startLine}"
                                    }
                                Surface(
                                    shape = LitHubCodeShape,
                                    color = extended.codeWell,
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
                                                    style =
                                                        LitHubMetaTextStyle.copy(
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
                                                style =
                                                    MaterialTheme.typography.bodySmall.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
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
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.pr_job_logs_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (!jobLogs.isNullOrBlank()) {
                                TextButton(
                                    onClick = {
                                        val result = copySensitiveTextToClipboard(context, check.name, jobLogs)
                                        onLogsCopied(result)
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    Icon(
                                        imageVector = LitHubIcons.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.pr_copy_logs))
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
                                        text = stringResource(R.string.pr_fetching_job_logs),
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
                                        text = jobLogsError.asString(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extended.coral,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = onRetry) {
                                        Text(stringResource(R.string.pr_action_retry))
                                    }
                                }
                            }
                            jobLogs.isNullOrBlank() -> {
                                Text(
                                    text = stringResource(R.string.pr_no_job_logs),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = extended.textTertiary,
                                )
                            }
                            else -> {
                                val jobLogLines =
                                    remember(jobLogs) {
                                        jobLogs.lines().map(::AnnotatedString)
                                    }
                                Surface(
                                    shape = LitHubCodeShape,
                                    color = extended.codeWell,
                                    modifier =
                                        Modifier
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
                                        text = stringResource(R.string.pr_job_logs_truncated),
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

private val LowSignalPrTimelineEventTypes =
    setOf(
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

internal data class DetailTimelinePartition(
    val commentsById: Map<String, TimelineComment>,
    val commentsByDbId: Map<String, TimelineComment>,
    val displayEvents: List<PrTimelineEvent>,
    val primaryEvents: List<PrTimelineEvent>,
    val lowSignalEvents: List<PrTimelineEvent>,
    val commentedEventIds: Set<String>,
    val unmatchedComments: List<TimelineComment>,
) {
    val totalCommentCount: Int
        get() = commentedEventIds.size + unmatchedComments.size
}

internal fun PrTimelineEvent.toTimelineComment(): TimelineComment =
    TimelineComment(
        id = id,
        authorLogin = actorLogin,
        authorRole = authorRole,
        body = body,
        createdAtRelative = createdAt,
        reactions = reactions,
        authorAvatarUrl = actorAvatarUrl,
        databaseId = id.toLongOrNull() ?: 0L,
        viewerReactions = viewerReactions,
    )

internal fun partitionDetailTimeline(
    timelineEvents: List<PrTimelineEvent>,
    comments: List<TimelineComment>,
    collapseLowSignal: Boolean,
    dedupeClosedAfterMerged: Boolean,
): DetailTimelinePartition {
    val commentsById = comments.associateBy { it.id }
    val commentsByDbId =
        comments
            .filter { it.databaseId > 0L }
            .associateBy { it.databaseId.toString() }
    val supportedEvents = timelineEvents.filter(::isSupportedPrTimelineEvent)
    val displayEvents =
        if (dedupeClosedAfterMerged) {
            var seenMerged = false
            supportedEvents.filter { event ->
                val type = event.eventType.lowercase()
                if (type == "merged") {
                    seenMerged = true
                    true
                } else if (type == "closed" && seenMerged) {
                    false
                } else {
                    true
                }
            }
        } else {
            supportedEvents
        }
    val primaryEvents =
        if (collapseLowSignal) {
            displayEvents.filterNot(::isLowSignalPrTimelineEvent)
        } else {
            displayEvents
        }
    val lowSignalEvents =
        if (collapseLowSignal) {
            displayEvents.filter(::isLowSignalPrTimelineEvent)
        } else {
            emptyList()
        }
    val commentedEventIds =
        displayEvents
            .filter { it.eventType.equals("commented", ignoreCase = true) }
            .mapTo(HashSet()) { it.id }
    val unmatchedComments =
        comments.filter { comment ->
            val dbIdKey = comment.databaseId.takeIf { it > 0L }?.toString()
            comment.id !in commentedEventIds && (dbIdKey == null || dbIdKey !in commentedEventIds)
        }
    return DetailTimelinePartition(
        commentsById = commentsById,
        commentsByDbId = commentsByDbId,
        displayEvents = displayEvents,
        primaryEvents = primaryEvents,
        lowSignalEvents = lowSignalEvents,
        commentedEventIds = commentedEventIds,
        unmatchedComments = unmatchedComments,
    )
}

internal fun calculateTargetCommentOffsetFromEnd(
    targetCommentId: Long?,
    partition: DetailTimelinePartition,
    comments: List<TimelineComment>,
    useTimelineBranch: Boolean,
    timelineEventsExpanded: Boolean,
    loadingMoreTrailingCount: Int = 0,
): Int? {
    if (targetCommentId == null || targetCommentId <= 0L) {
        return null
    }
    val lowSignalTrailingCount =
        if (partition.lowSignalEvents.isNotEmpty()) {
            1 + if (timelineEventsExpanded) partition.lowSignalEvents.size else 0
        } else {
            0
        }
    return if (useTimelineBranch) {
        val primaryIdx =
            partition.primaryEvents.indexOfFirst { event ->
                if (!event.eventType.equals("commented", ignoreCase = true)) {
                    false
                } else {
                    val matched = partition.commentsById[event.id] ?: partition.commentsByDbId[event.id]
                    val dbId = matched?.databaseId ?: event.id.toLongOrNull() ?: 0L
                    dbId == targetCommentId ||
                        event.id == targetCommentId.toString() ||
                        matched?.id == targetCommentId.toString()
                }
            }
        if (primaryIdx >= 0) {
            (partition.primaryEvents.size - primaryIdx) +
                lowSignalTrailingCount +
                partition.unmatchedComments.size +
                loadingMoreTrailingCount
        } else {
            val unmatchedIdx =
                partition.unmatchedComments.indexOfFirst {
                    it.databaseId == targetCommentId || it.id == targetCommentId.toString()
                }
            if (unmatchedIdx >= 0) partition.unmatchedComments.size - unmatchedIdx else null
        }
    } else {
        val commentIdx =
            comments.indexOfFirst {
                it.databaseId == targetCommentId || it.id == targetCommentId.toString()
            }
        if (commentIdx >= 0) comments.size - commentIdx else null
    }
}

@Composable
internal fun DetailCommentDeepLinkEffect(
    targetCommentId: Long?,
    targetOffsetFromEnd: Int?,
    hasScrolledToTargetComment: Boolean,
    listState: LazyListState,
    onMarkScrolled: () -> Unit,
    onHighlightedCommentChange: (Long?) -> Unit,
    getHighlightedCommentId: () -> Long?,
) {
    LaunchedEffect(targetCommentId, targetOffsetFromEnd, hasScrolledToTargetComment) {
        val target = targetCommentId ?: return@LaunchedEffect
        val offsetFromEnd = targetOffsetFromEnd ?: return@LaunchedEffect
        if (hasScrolledToTargetComment) return@LaunchedEffect
        val totalItems = snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it > 0 }
        val targetIndex = (totalItems - offsetFromEnd).coerceIn(0, totalItems - 1)
        onMarkScrolled()
        listState.animateScrollToItem(targetIndex)
        onHighlightedCommentChange(target)
        delay(2400L)
        if (getHighlightedCommentId() == target) {
            onHighlightedCommentChange(null)
        }
    }
}

@Composable
internal fun DetailCommentCard(
    comment: TimelineComment,
    threadAuthor: String,
    canEditOrDelete: Boolean,
    baseRawImageUrl: String?,
    baseWebUrl: String?,
    stateKeyPrefix: String,
    highlightLabel: String,
    surfaceColor: Color = Color.Unspecified,
    isHighlighted: Boolean = false,
    showPendingSyncBadge: Boolean = false,
    onUserClick: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onReplyClick: () -> Unit,
    onQuoteReplyClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onToggleReaction: (String) -> Unit,
    onTaskCheckboxToggle: ((Int, Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
    pageWebUrl: String? = null,
    codeSnippetContent: (@Composable (String) -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val relativeTime = rememberFormattedRelativeTime(comment.createdAtRelative)
    val commentAvatarUrl =
        remember(comment.authorLogin, comment.authorAvatarUrl) {
            comment.authorAvatarUrl.ifBlank { githubAvatarUrl(comment.authorLogin) }
        }
    val isThreadAuthor =
        remember(comment.authorLogin, threadAuthor) {
            threadAuthor.isNotBlank() && comment.authorLogin.equals(threadAuthor, ignoreCase = true)
        }
    val roleLabel =
        remember(comment.authorRole, isThreadAuthor) {
            comment.authorRole.ifBlank { if (isThreadAuthor) "Author" else "" }
        }
    val isHighlightedRole =
        remember(roleLabel) {
            roleLabel.equals("Author", ignoreCase = true) ||
                roleLabel.equals("Owner", ignoreCase = true) ||
                roleLabel.equals("Maintainer", ignoreCase = true)
        }
    val resolvedSurface =
        if (surfaceColor != Color.Unspecified) {
            surfaceColor
        } else {
            MaterialTheme.colorScheme.background
        }
    val targetSurface by animateColorAsState(
        targetValue =
            if (isHighlighted) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
            } else {
                resolvedSurface
            },
        animationSpec = LitHubMotion.specOrSnap(tween(durationMillis = 360)),
        label = highlightLabel,
    )

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(targetSurface),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 12.dp),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LitHubAvatar(
                    avatarUrl = commentAvatarUrl,
                    fallbackName = comment.authorLogin,
                    size = 24.dp,
                    onClick = { onUserClick(comment.authorLogin) },
                )
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = comment.authorLogin,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            Modifier
                                .weight(1f, fill = false)
                                .clickable { onUserClick(comment.authorLogin) },
                    )
                    if (showPendingSyncBadge && comment.isPendingSync) {
                        FlatStatusTag(
                            label = stringResource(R.string.pr_status_queued),
                            tone = LitHubStatusTone.NEUTRAL,
                        )
                    }
                    if (roleLabel.isNotBlank()) {
                        Text(
                            text = roleLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color =
                                if (isHighlightedRole) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    extended.textTertiary
                                },
                            maxLines = 1,
                        )
                    }
                    if (relativeTime.isNotBlank()) {
                        Text(
                            text = "· $relativeTime",
                            style = LitHubMetaTextStyle,
                            color = extended.textTertiary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                CommentOverflowMenu(
                    canEditOrDelete = canEditOrDelete,
                    onQuoteReply = onQuoteReplyClick,
                    onEdit = onEditClick,
                    onDelete = onDeleteClick,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            CollapsibleLitHubMarkdown(
                markdown = comment.body,
                stateKey = "$stateKeyPrefix-${comment.id}",
                baseRawImageUrl = baseRawImageUrl,
                baseWebUrl = baseWebUrl,
                pageWebUrl = pageWebUrl,
                contentHorizontalPadding = 16.dp,
                onLinkClick = onOpenUrl,
                onUserClick = onUserClick,
                onTaskCheckboxToggle = onTaskCheckboxToggle,
            )

            if (codeSnippetContent != null && !comment.codeSnippet.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                codeSnippetContent(comment.codeSnippet!!)
            }

            Spacer(modifier = Modifier.height(6.dp))

            CommentReactionBar(
                reactions = comment.reactions,
                viewerReactions = comment.viewerReactions,
                onToggleReaction = onToggleReaction,
                onReply = onReplyClick,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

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
    val reducedMotion = LocalReducedMotion.current
    AnimatedVisibility(
        visible = visible,
        enter = LitHubMotion.fadeEnter(),
        exit = LitHubMotion.fadeExit(),
        modifier =
            modifier
                .navigationBarsPadding()
                .padding(end = 12.dp, bottom = 12.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable(role = Role.Button, onClick = onReveal),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = CircleShape,
                color = LitHubTheme.extendedColors.cardSurface.copy(alpha = 0.94f),
                tonalElevation = 0.dp,
                shadowElevation = 2.dp,
            ) {
                Row(
                    modifier =
                        Modifier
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
                        text = stringResource(R.string.pr_show_controls),
                        style =
                            MaterialTheme.typography.labelMedium.copy(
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

@Composable
internal fun CommentFullscreenComposer(
    subtitle: String,
    draft: String,
    isPosting: Boolean,
    cursorToStartRequestId: Int = 0,
    onDraftChange: (String) -> Unit,
    onCollapse: () -> Unit,
    onSend: () -> Unit,
    savedReplies: List<SavedReply> = emptyList(),
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    suggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingSuggestions: Boolean = false,
    onTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }.fold(onSuccess = {}, onFailure = {})
    }
    val canSubmit = draft.isNotBlank() && !isPosting

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                LitHubTopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = { if (!isPosting) onCollapse() },
                            enabled = !isPosting,
                        ) {
                            Icon(
                                imageVector = LitHubIcons.Close,
                                contentDescription = stringResource(R.string.pr_collapse_editor_cd),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    },
                    title = {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = stringResource(R.string.pr_comment_label),
                                style =
                                    MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = subtitle,
                                style = LitHubMetaTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = onSend,
                            enabled = canSubmit,
                            modifier = Modifier.padding(end = 6.dp),
                        ) {
                            if (isPosting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.pr_action_send),
                                    style =
                                        MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    color =
                                        if (canSubmit) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            extended.textTertiary
                                        },
                                )
                            }
                        }
                    },
                )
                LitHubHairlineDivider()
            }
        },
    ) { innerPadding ->
        LitHubMarkdownComposer(
            text = draft,
            onTextChange = onDraftChange,
            placeholder = stringResource(R.string.pr_markdown_comment_placeholder),
            enabled = !isPosting,
            minEditorHeight = 240.dp,
            fillAvailableHeight = true,
            focusRequester = focusRequester,
            cursorToStartRequestId = cursorToStartRequestId,
            savedReplies = savedReplies,
            showSavedRepliesAction = true,
            onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
            suggestions = suggestions,
            isLoadingSuggestions = isLoadingSuggestions,
            onTriggerChanged = onTriggerChanged,
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .imePadding(),
        )
    }
}
