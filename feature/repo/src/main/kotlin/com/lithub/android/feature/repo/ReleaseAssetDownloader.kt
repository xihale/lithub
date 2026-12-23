package com.lithub.android.feature.repo

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import com.lithub.android.core.model.ReleaseAsset

internal sealed interface ReleaseDownloadOutcome {
    data class Enqueued(val downloadId: Long, val fileName: String) : ReleaseDownloadOutcome
    data class OpenedInBrowser(val fileName: String) : ReleaseDownloadOutcome
    data class Failed(val message: String) : ReleaseDownloadOutcome
}

internal object ReleaseAssetDownloader {

    fun download(
        context: Context,
        asset: ReleaseAsset,
        onFallbackOpenUrl: (String) -> Unit,
    ): ReleaseDownloadOutcome = downloadUrl(
        context = context,
        rawUrl = asset.downloadUrl,
        rawFileName = asset.name,
        onFallbackOpenUrl = onFallbackOpenUrl,
    )

    fun downloadUrl(
        context: Context,
        rawUrl: String,
        rawFileName: String,
        onFallbackOpenUrl: (String) -> Unit,
    ): ReleaseDownloadOutcome {
        val url = rawUrl.trim()
        if (url.isBlank()) {
            return ReleaseDownloadOutcome.Failed("Download URL is unavailable.")
        }
        val uri = runCatching { Uri.parse(url) }.getOrNull()
        if (uri == null || !uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank()) {
            return ReleaseDownloadOutcome.Failed("Only HTTPS download URLs are supported.")
        }

        val sanitizedName = sanitizeFileName(rawFileName)
        val displayTitle = rawFileName.trim().ifBlank { sanitizedName }

        val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        if (downloadManager == null) {
            onFallbackOpenUrl(url)
            return ReleaseDownloadOutcome.OpenedInBrowser(displayTitle)
        }

        return try {
            val request = DownloadManager.Request(uri)
                .setTitle(displayTitle)
                .setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED,
                )
                .setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_DOWNLOADS,
                    sanitizedName,
                )
                .setAllowedOverMetered(true)

            val downloadId = downloadManager.enqueue(request)
            ReleaseDownloadOutcome.Enqueued(
                downloadId = downloadId,
                fileName = displayTitle,
            )
        } catch (_: SecurityException) {
            onFallbackOpenUrl(url)
            ReleaseDownloadOutcome.OpenedInBrowser(displayTitle)
        } catch (_: IllegalArgumentException) {
            onFallbackOpenUrl(url)
            ReleaseDownloadOutcome.OpenedInBrowser(displayTitle)
        } catch (_: IllegalStateException) {
            onFallbackOpenUrl(url)
            ReleaseDownloadOutcome.OpenedInBrowser(displayTitle)
        }
    }

    internal fun sanitizeFileName(rawName: String): String {
        val cleaned = rawName
            .trim()
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
            .replace("..", "_")
            .trimStart('.', ' ')
        return cleaned.ifBlank { "release-asset" }.take(180)
    }
}
