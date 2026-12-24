package com.lithub.android.download

import com.lithub.android.core.data.download.ChecksumMismatchException
import com.lithub.android.core.database.DownloadTaskEntity
import com.lithub.android.core.model.DownloadErrorReason
import com.lithub.android.core.model.DownloadStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.FileNotFoundException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class AndroidFileDownloadControllerTest {
    @Test
    fun `validateHttpsDownloadUrl accepts valid HTTPS URLs and trims surrounding whitespace`() {
        assertEquals(
            "https://github.com/owner/repo/releases/download/v1.0/app.apk",
            AndroidFileDownloadController.validateHttpsDownloadUrl(
                "  https://github.com/owner/repo/releases/download/v1.0/app.apk  ",
            ),
        )
        assertEquals(
            "HTTPS://ghes.internal.example/owner/repo/releases/download/v1.0/app.apk",
            AndroidFileDownloadController.validateHttpsDownloadUrl(
                "HTTPS://ghes.internal.example/owner/repo/releases/download/v1.0/app.apk",
            ),
        )
    }

    @Test
    fun `validateHttpsDownloadUrl rejects cleartext HTTP and non-HTTPS schemes`() {
        assertNull(
            AndroidFileDownloadController.validateHttpsDownloadUrl(
                "http://github.com/owner/repo/releases/download/v1.0/app.apk",
            ),
        )
        assertNull(AndroidFileDownloadController.validateHttpsDownloadUrl("HTTP://example.com/app.apk"))
        assertNull(AndroidFileDownloadController.validateHttpsDownloadUrl("ftp://example.com/app.apk"))
        assertNull(AndroidFileDownloadController.validateHttpsDownloadUrl("file:///sdcard/Download/app.apk"))
        assertNull(AndroidFileDownloadController.validateHttpsDownloadUrl("javascript:alert(1)"))
        assertNull(AndroidFileDownloadController.validateHttpsDownloadUrl("https://"))
        assertNull(AndroidFileDownloadController.validateHttpsDownloadUrl(""))
        assertNull(AndroidFileDownloadController.validateHttpsDownloadUrl("   "))
    }

    @Test
    fun `classifyDownloadError maps transfer, integrity, URL, server, and storage errors to typed reasons`() {
        assertEquals(
            DownloadErrorReason.CHECKSUM_MISMATCH,
            AndroidFileDownloadController.classifyDownloadError(
                ChecksumMismatchException(expectedSha256 = "aaa", actualSha256 = "bbb"),
            ),
        )
        assertEquals(
            DownloadErrorReason.SERVER_ERROR,
            AndroidFileDownloadController.classifyDownloadError(
                IOException("HTTP 416 Range Not Satisfiable for chunk 0"),
            ),
        )
        assertEquals(
            DownloadErrorReason.SERVER_ERROR,
            AndroidFileDownloadController.classifyDownloadError(
                IOException("HTTP 503 Service Unavailable"),
            ),
        )
        assertEquals(
            DownloadErrorReason.INSECURE_URL,
            AndroidFileDownloadController.classifyDownloadError(
                IOException("Refusing insecure non-HTTPS download redirect"),
            ),
        )
        assertEquals(
            DownloadErrorReason.INSECURE_URL,
            AndroidFileDownloadController.classifyDownloadError(
                IOException("Only HTTPS download URLs are supported"),
            ),
        )
        assertEquals(
            DownloadErrorReason.NETWORK_UNAVAILABLE,
            AndroidFileDownloadController.classifyDownloadError(
                IOException("Truncated chunk 1 for task t1: expected 100 bytes, got 40 bytes"),
            ),
        )
        assertEquals(
            DownloadErrorReason.NETWORK_UNAVAILABLE,
            AndroidFileDownloadController.classifyDownloadError(UnknownHostException("objects.githubusercontent.com")),
        )
        assertEquals(
            DownloadErrorReason.NETWORK_UNAVAILABLE,
            AndroidFileDownloadController.classifyDownloadError(ConnectException("Failed to connect")),
        )
        assertEquals(
            DownloadErrorReason.TIMEOUT,
            AndroidFileDownloadController.classifyDownloadError(SocketTimeoutException("Read timed out")),
        )
        assertEquals(
            DownloadErrorReason.STORAGE_ERROR,
            AndroidFileDownloadController.classifyDownloadError(
                DownloadStorageException("Failed to create MediaStore entry for app.apk"),
            ),
        )
        assertEquals(
            DownloadErrorReason.STORAGE_ERROR,
            AndroidFileDownloadController.classifyDownloadError(
                IOException("Failed to open MediaStore output stream for app.apk"),
            ),
        )
        assertEquals(
            DownloadErrorReason.STORAGE_ERROR,
            AndroidFileDownloadController.classifyDownloadError(FileNotFoundException("part file missing")),
        )
        assertEquals(
            DownloadErrorReason.UNKNOWN,
            AndroidFileDownloadController.classifyDownloadError(RuntimeException("unexpected")),
        )
    }

    @Test
    fun `toDownloadTask parses typed DownloadErrorReason and falls back safely for legacy raw strings`() {
        val baseEntity =
            DownloadTaskEntity(
                id = "task-1",
                url = "https://github.com/owner/repo/releases/download/v1.0/app.apk",
                resolvedUrl = null,
                fileName = "app.apk",
                partFilePath = "/tmp/task-1.part",
                savedUri = null,
                mimeType = "application/vnd.android.package-archive",
                etag = null,
                lastModified = null,
                totalBytes = 1024L,
                downloadedBytes = 512L,
                threadCount = 2,
                supportsRange = true,
                status = DownloadStatus.FAILED.name,
                errorMessage = DownloadErrorReason.STORAGE_ERROR.name,
                notificationId = 5101,
                createdAtMs = 1L,
                updatedAtMs = 2L,
            )

        val typedTask = AndroidFileDownloadController.toDownloadTask(baseEntity)
        assertEquals(DownloadErrorReason.STORAGE_ERROR, typedTask.errorReason)
        assertNull(typedTask.errorMessage)

        val legacyRawTask =
            AndroidFileDownloadController.toDownloadTask(
                baseEntity.copy(errorMessage = "HTTP 500 Internal Server Error"),
            )
        assertEquals(DownloadErrorReason.UNKNOWN, legacyRawTask.errorReason)
        assertNull(legacyRawTask.errorMessage)

        val runningTask =
            AndroidFileDownloadController.toDownloadTask(
                baseEntity.copy(status = DownloadStatus.RUNNING.name, errorMessage = null),
            )
        assertNull(runningTask.errorReason)
        assertNull(runningTask.errorMessage)
    }
}
