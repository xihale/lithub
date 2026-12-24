package com.lithub.android.core.data.download

import com.lithub.android.core.model.DownloadConflictStrategy
import com.lithub.android.core.model.DownloadEnqueueResult
import com.lithub.android.core.model.DownloadTask
import kotlinx.coroutines.flow.Flow

interface FileDownloadController {
    fun observeDownloads(): Flow<List<DownloadTask>>

    suspend fun enqueue(
        url: String,
        fileName: String,
        expectedSizeBytes: Long = -1L,
        expectedSha256: String? = null,
        conflictStrategy: DownloadConflictStrategy = DownloadConflictStrategy.ASK,
    ): DownloadEnqueueResult

    fun pause(taskId: String)

    fun resume(taskId: String)

    fun retry(taskId: String)

    fun cancel(taskId: String)
}

object DownloadFileNameSanitizer {
    fun sanitize(rawName: String): String {
        val cleaned =
            rawName
                .trim()
                .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
                .replace("..", "_")
                .trimStart('.', ' ')
        return cleaned.ifBlank { "download-file" }.take(180)
    }
}
