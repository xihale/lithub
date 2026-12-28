package com.lithub.android.core.designsystem.component

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.designsystem.icon.LitHubIcons
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal data class ShareTextUrlSpec(
    val url: String,
    val title: String?,
    val subject: String?,
)

data class ClipboardCopyRequest(
    val label: String,
    val text: String,
    val sensitive: Boolean = false,
    val maxChars: Int = MAX_CLIPBOARD_CHARS,
)

data class ClipboardFeedbackMessages(
    val copied: String,
    val failed: String,
    val truncated: String = copied,
)

class ClipboardFeedbackHost(
    val coroutineScope: CoroutineScope,
    val snackbarHostState: SnackbarHostState,
    val haptics: LitHubHaptics? = null,
)

internal fun buildShareTextUrlSpec(
    url: String,
    title: String? = null,
    subject: String? = null,
): ShareTextUrlSpec? {
    val trimmedUrl = url.trim()
    if (trimmedUrl.isEmpty()) return null
    return ShareTextUrlSpec(
        url = trimmedUrl,
        title = title?.trim()?.takeIf { it.isNotEmpty() },
        subject = subject?.trim()?.takeIf { it.isNotEmpty() },
    )
}

internal fun shareTextUrlInternal(
    url: String,
    title: String? = null,
    subject: String? = null,
    launchShare: (ShareTextUrlSpec) -> Unit,
): Boolean {
    val spec = buildShareTextUrlSpec(url = url, title = title, subject = subject) ?: return false
    return runCatching {
        launchShare(spec)
    }.isSuccess
}

fun shareTextUrl(
    context: Context,
    url: String,
    title: String? = null,
    subject: String? = null,
): Boolean =
    shareTextUrlInternal(
        url = url,
        title = title,
        subject = subject,
    ) { spec ->
        val sendIntent =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, spec.url)
                if (spec.subject != null) {
                    putExtra(Intent.EXTRA_SUBJECT, spec.subject)
                }
            }
        context.startActivity(Intent.createChooser(sendIntent, spec.title))
    }

internal fun resolveClipboardFeedbackMessage(
    result: ClipboardCopyResult,
    messages: ClipboardFeedbackMessages,
): String =
    when {
        !result.copied -> messages.failed
        result.truncated -> messages.truncated
        else -> messages.copied
    }

internal fun deliverClipboardFeedback(
    result: ClipboardCopyResult,
    messages: ClipboardFeedbackMessages,
    onSuccessHaptic: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    if (result.copied) {
        onSuccessHaptic()
    }
    val message = resolveClipboardFeedbackMessage(result = result, messages = messages)
    if (message.isNotBlank()) {
        onShowMessage(message)
    }
}

fun copyTextWithFeedback(
    context: Context,
    request: ClipboardCopyRequest,
    messages: ClipboardFeedbackMessages,
    feedbackHost: ClipboardFeedbackHost,
): ClipboardCopyResult {
    val result =
        if (request.sensitive) {
            copySensitiveTextToClipboard(
                context = context,
                label = request.label,
                text = request.text,
                maxChars = request.maxChars,
            )
        } else {
            copyTextToClipboard(
                context = context,
                label = request.label,
                text = request.text,
                maxChars = request.maxChars,
            )
        }
    deliverClipboardFeedback(
        result = result,
        messages = messages,
        onSuccessHaptic = { feedbackHost.haptics?.confirm() },
        onShowMessage = { message ->
            feedbackHost.coroutineScope.launch {
                feedbackHost.snackbarHostState.currentSnackbarData?.dismiss()
                feedbackHost.snackbarHostState.showSnackbar(message)
            }
        },
    )
    return result
}

private val DetailExternalActionsMenuOffset = DpOffset((-12).dp, 4.dp)

@Composable
fun LitHubDetailExternalActions(
    url: String,
    copyLabel: String,
    feedbackHost: ClipboardFeedbackHost,
    onOpenInBrowser: (String) -> Unit,
    shareSubject: String? = null,
    shareTitle: String? = null,
    showShareButton: Boolean = true,
    onShare: ((String) -> Unit)? = null,
    onCopyUrl: ((String) -> Unit)? = null,
    leadingMenuItems: (@Composable ColumnScope.(dismiss: () -> Unit) -> Unit)? = null,
    trailingMenuItems: (@Composable ColumnScope.(dismiss: () -> Unit) -> Unit)? = null,
) {
    val trimmedUrl = url.trim()
    val hasUrl = trimmedUrl.isNotEmpty()
    if (!hasUrl && leadingMenuItems == null && trailingMenuItems == null) return

    val context = LocalContext.current
    val shareLabel = stringResource(R.string.designsystem_action_share)
    val copiedValueFormat = stringResource(R.string.designsystem_clipboard_copied_value)
    val copyFailedMessage = stringResource(R.string.designsystem_clipboard_copy_failed)
    val resolvedShareTitle =
        shareTitle?.trim()?.takeIf { it.isNotEmpty() }
            ?: shareSubject?.trim()?.takeIf { it.isNotEmpty() }?.let {
                stringResource(R.string.designsystem_share_chooser_title, it)
            }
            ?: shareLabel
    val triggerShare: () -> Unit = {
        if (onShare != null) {
            onShare(trimmedUrl)
        } else {
            shareTextUrl(context = context, url = trimmedUrl, title = resolvedShareTitle, subject = shareSubject)
        }
    }
    val triggerCopyUrl: () -> Unit = {
        if (onCopyUrl != null) {
            onCopyUrl(trimmedUrl)
        } else {
            copyTextWithFeedback(
                context = context,
                request = ClipboardCopyRequest(label = copyLabel, text = trimmedUrl),
                messages =
                    ClipboardFeedbackMessages(
                        copied = String.format(copiedValueFormat, trimmedUrl),
                        failed = copyFailedMessage,
                    ),
                feedbackHost = feedbackHost,
            )
        }
    }

    if (hasUrl && showShareButton) {
        IconButton(onClick = triggerShare) {
            Icon(
                imageVector = LitHubIcons.Share,
                contentDescription = shareLabel,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    LitHubDetailExternalActionsOverflow(
        trimmedUrl = trimmedUrl,
        showShareInMenu = hasUrl && !showShareButton,
        onShare = triggerShare,
        onCopyUrl = triggerCopyUrl,
        onOpenInBrowser = { onOpenInBrowser(trimmedUrl) },
        leadingMenuItems = leadingMenuItems,
        trailingMenuItems = trailingMenuItems,
    )
}

@Composable
private fun LitHubDetailExternalActionsOverflow(
    trimmedUrl: String,
    showShareInMenu: Boolean,
    onShare: () -> Unit,
    onCopyUrl: () -> Unit,
    onOpenInBrowser: () -> Unit,
    leadingMenuItems: (@Composable ColumnScope.(dismiss: () -> Unit) -> Unit)?,
    trailingMenuItems: (@Composable ColumnScope.(dismiss: () -> Unit) -> Unit)?,
) {
    val hasUrl = trimmedUrl.isNotEmpty()
    val shareLabel = stringResource(R.string.designsystem_action_share)
    val copyUrlLabel = stringResource(R.string.designsystem_action_copy_url)
    val openInBrowserLabel = stringResource(R.string.designsystem_action_open_in_browser)
    val moreOptionsLabel = stringResource(R.string.designsystem_action_more_options)
    var overflowExpanded by remember(trimmedUrl) { mutableStateOf(false) }

    Box {
        IconButton(onClick = { overflowExpanded = true }) {
            Icon(
                imageVector = LitHubIcons.MoreVert,
                contentDescription = moreOptionsLabel,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LitHubDropdownMenu(
            expanded = overflowExpanded,
            onDismissRequest = { overflowExpanded = false },
            offset = DetailExternalActionsMenuOffset,
        ) {
            val dismiss = { overflowExpanded = false }
            leadingMenuItems?.invoke(this, dismiss)
            if (hasUrl) {
                if (showShareInMenu) {
                    LitHubDropdownMenuItem(
                        text = shareLabel,
                        leadingIcon = LitHubIcons.Share,
                        onClick = {
                            dismiss()
                            onShare()
                        },
                    )
                }
                LitHubDropdownMenuItem(
                    text = copyUrlLabel,
                    leadingIcon = LitHubIcons.ContentCopy,
                    onClick = {
                        dismiss()
                        onCopyUrl()
                    },
                )
                LitHubDropdownMenuItem(
                    text = openInBrowserLabel,
                    leadingIcon = LitHubIcons.OpenInNew,
                    onClick = {
                        dismiss()
                        onOpenInBrowser()
                    },
                )
            }
            trailingMenuItems?.invoke(this, dismiss)
        }
    }
}
