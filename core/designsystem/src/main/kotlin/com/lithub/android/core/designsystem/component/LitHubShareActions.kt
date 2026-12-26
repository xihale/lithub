package com.lithub.android.core.designsystem.component

import android.content.Context
import android.content.Intent
import androidx.compose.material3.SnackbarHostState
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
