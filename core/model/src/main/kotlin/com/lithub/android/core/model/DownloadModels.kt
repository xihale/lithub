package com.lithub.android.core.model

enum class DownloadStatus {
    QUEUED,
    RUNNING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED,
}

enum class DownloadErrorReason {
    NETWORK_UNAVAILABLE,
    TIMEOUT,
    SERVER_ERROR,
    CHECKSUM_MISMATCH,
    INSECURE_URL,
    STORAGE_ERROR,
    UNKNOWN,
    ;

    companion object {
        fun fromStorageValue(raw: String?): DownloadErrorReason? {
            val normalized = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            return entries.firstOrNull { it.name == normalized }
        }
    }
}

enum class DownloadConflictStrategy {
    ASK,
    OVERWRITE,
    KEEP_BOTH,
}

data class ExistingDownloadConflict(
    val fileName: String,
    val existingUri: String,
    val existingSizeBytes: Long,
    val hashVerifiedMatch: Boolean = false,
    val hashMismatch: Boolean = false,
    val expectedSha256: String? = null,
    val localSha256: String? = null,
)

data class DownloadTask(
    val id: String,
    val url: String,
    val resolvedUrl: String? = null,
    val fileName: String,
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val threadCount: Int = 1,
    val supportsRange: Boolean = false,
    val expectedSha256: String? = null,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val errorReason: DownloadErrorReason? = null,
    val errorMessage: String? = null,
    val savedUri: String? = null,
    val notificationId: Int = 0,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
) {
    val isIndeterminate: Boolean
        get() = totalBytes <= 0L

    val progressPercent: Int
        get() =
            if (totalBytes > 0L) {
                ((downloadedBytes.coerceIn(0L, totalBytes) * 100L) / totalBytes).toInt()
            } else {
                0
            }

    val isActive: Boolean
        get() = status == DownloadStatus.QUEUED || status == DownloadStatus.RUNNING

    val isTerminal: Boolean
        get() = status == DownloadStatus.COMPLETED || status == DownloadStatus.CANCELLED
}

sealed interface DownloadEnqueueResult {
    data class Started(
        val task: DownloadTask,
    ) : DownloadEnqueueResult

    data class Resumed(
        val task: DownloadTask,
    ) : DownloadEnqueueResult

    data class AlreadyRunning(
        val task: DownloadTask,
    ) : DownloadEnqueueResult

    data class Conflict(
        val conflict: ExistingDownloadConflict,
    ) : DownloadEnqueueResult

    data class Failed(
        val message: String,
        val reason: DownloadErrorReason = DownloadErrorReason.UNKNOWN,
    ) : DownloadEnqueueResult
}

object DownloadDigestParser {
    private val SHA256_HEX_REGEX = Regex("^[0-9a-f]{64}$")

    fun normalizeSha256(rawDigest: String?): String? {
        val trimmed = rawDigest?.trim()?.lowercase() ?: return null
        if (trimmed.isEmpty()) return null
        val hex =
            when {
                trimmed.startsWith("sha256:") -> trimmed.removePrefix("sha256:").trim()
                SHA256_HEX_REGEX.matches(trimmed) -> trimmed
                else -> return null
            }
        return hex.takeIf { SHA256_HEX_REGEX.matches(it) }
    }
}
