package com.lithub.android.core.designsystem.component

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle

internal const val MAX_CLIPBOARD_CHARS = 128 * 1024 // 128K UTF-16 chars (~256 KB)

data class ClipboardCopyResult(
    val copied: Boolean,
    val truncated: Boolean,
)

fun sanitizeClipboardPayload(
    text: String,
    maxChars: Int = MAX_CLIPBOARD_CHARS,
): Pair<String, Boolean> {
    val safeLimit = maxChars.coerceAtLeast(0)
    if (text.length <= safeLimit) return text to false
    return text.substring(0, safeLimit) to true
}

fun copyTextToClipboard(
    context: Context,
    label: String,
    text: String,
    maxChars: Int = MAX_CLIPBOARD_CHARS,
): ClipboardCopyResult =
    copyToClipboard(
        context = context,
        label = label,
        text = text,
        maxChars = maxChars,
        sensitive = false,
    )

fun copySensitiveTextToClipboard(
    context: Context,
    label: String,
    text: String,
    maxChars: Int = MAX_CLIPBOARD_CHARS,
): ClipboardCopyResult =
    copyToClipboard(
        context = context,
        label = label,
        text = text,
        maxChars = maxChars,
        sensitive = true,
    )

private fun copyToClipboard(
    context: Context,
    label: String,
    text: String,
    maxChars: Int,
    sensitive: Boolean,
): ClipboardCopyResult =
    copyToClipboardInternal(
        clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager,
        label = label,
        text = text,
        maxChars = maxChars,
        sensitive = sensitive,
    ) { clipboard, clipLabel, payload, isSensitive ->
        val clip =
            ClipData.newPlainText(clipLabel, payload).apply {
                if (isSensitive) {
                    val sensitiveKey =
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            ClipDescription.EXTRA_IS_SENSITIVE
                        } else {
                            "android.content.extra.IS_SENSITIVE"
                        }
                    description.extras =
                        PersistableBundle().apply {
                            putBoolean(sensitiveKey, true)
                        }
                }
            }
        clipboard.setPrimaryClip(clip)
    }

internal fun <T> copyToClipboardInternal(
    clipboard: T?,
    label: String,
    text: String,
    maxChars: Int = MAX_CLIPBOARD_CHARS,
    sensitive: Boolean = false,
    writeClip: (clipboard: T, label: String, payload: String, sensitive: Boolean) -> Unit,
): ClipboardCopyResult {
    if (clipboard == null) {
        return ClipboardCopyResult(copied = false, truncated = false)
    }
    val (payload, truncated) = sanitizeClipboardPayload(text, maxChars)
    val copied =
        runCatching {
            writeClip(clipboard, label, payload, sensitive)
        }.isSuccess
    return ClipboardCopyResult(copied = copied, truncated = truncated)
}
