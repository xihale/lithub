package com.lithub.android.core.data.download

import com.lithub.android.core.database.DownloadChunkEntity
import com.lithub.android.core.database.DownloadDao
import com.lithub.android.core.database.DownloadTaskEntity
import com.lithub.android.core.model.DownloadStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import okhttp3.ConnectionSpec
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

data class DownloadProgressSnapshot(
    val taskId: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long,
    val threadCount: Int,
    val supportsRange: Boolean,
)

fun interface DownloadFileExporter {
    suspend fun export(
        partFile: File,
        fileName: String,
        mimeType: String?,
        overwriteExisting: Boolean,
    ): String
}

class ChecksumMismatchException(
    val expectedSha256: String,
    val actualSha256: String,
) : IOException("SHA-256 verification failed")

object DownloadHashUtils {
    fun computeSha256Hex(file: File): String = file.inputStream().use(::computeSha256Hex)

    fun computeSha256Hex(inputStream: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(32 * 1024)
        while (true) {
            val read = inputStream.read(buffer)
            if (read == -1) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

/**
 * Multi-threaded HTTP download engine with byte-range checkpointing (resume across pauses/restarts).
 *
 * Uses a clean OkHttpClient (no API auth interceptor, no HTTP disk cache, no global call timeout)
 * and non-overlapping per-chunk [RandomAccessFile] writes persisted in Room [DownloadDao].
 */
class MultiThreadDownloadEngine(
    private val okHttpClient: OkHttpClient,
    private val downloadDao: DownloadDao,
    private val exporter: DownloadFileExporter,
    private val defaultMaxThreads: Int = DEFAULT_MAX_THREADS,
    private val requireHttps: Boolean = true,
) {
    data class ProbeResult(
        val resolvedUrl: String,
        val totalBytes: Long,
        val supportsRange: Boolean,
        val etag: String?,
        val lastModified: String?,
        val mimeType: String?,
    )

    private class RangeNotHonoredException : IOException("Server ignored Range header and returned 200 OK")

    suspend fun download(
        taskId: String,
        onProgress: (DownloadProgressSnapshot) -> Unit,
    ): DownloadTaskEntity =
        withContext(Dispatchers.IO) {
            val initialTask =
                downloadDao.getTask(taskId)
                    ?: throw IllegalStateException("Download task $taskId not found")

            val partFile = File(initialTask.partFilePath)
            partFile.parentFile?.mkdirs()

            val probe = probeRemoteFile(initialTask.url)
            val existingChunks = downloadDao.getChunks(taskId)
            val canResumeExisting =
                canReuseExistingChunks(
                    task = initialTask,
                    probe = probe,
                    partFile = partFile,
                    chunks = existingChunks,
                )

            val chunks: List<DownloadChunkEntity>
            val effectiveSupportsRange: Boolean
            val effectiveTotalBytes: Long

            if (canResumeExisting) {
                chunks = existingChunks
                effectiveSupportsRange = initialTask.supportsRange
                effectiveTotalBytes = initialTask.totalBytes
            } else {
                if (partFile.exists()) {
                    partFile.delete()
                }
                downloadDao.deleteChunksForTask(taskId)
                effectiveSupportsRange = probe.supportsRange
                effectiveTotalBytes = probe.totalBytes
                chunks =
                    planChunks(
                        taskId = taskId,
                        totalBytes = effectiveTotalBytes,
                        supportsRange = effectiveSupportsRange,
                        maxThreads = defaultMaxThreads,
                    )
                if (effectiveTotalBytes > 0L) {
                    RandomAccessFile(partFile, "rw").use { raf ->
                        raf.setLength(effectiveTotalBytes)
                    }
                }
                downloadDao.upsertChunks(chunks)
            }

            val alreadyDownloaded = chunks.sumOf { it.downloadedBytes }
            val updatedTask =
                initialTask.copy(
                    resolvedUrl = probe.resolvedUrl,
                    mimeType = probe.mimeType ?: initialTask.mimeType,
                    etag = probe.etag,
                    lastModified = probe.lastModified,
                    totalBytes = effectiveTotalBytes,
                    downloadedBytes = alreadyDownloaded,
                    threadCount = chunks.size,
                    supportsRange = effectiveSupportsRange,
                    status = DownloadStatus.RUNNING.name,
                    errorMessage = null,
                    updatedAtMs = System.currentTimeMillis(),
                )
            downloadDao.upsertTask(updatedTask)

            onProgress(
                DownloadProgressSnapshot(
                    taskId = taskId,
                    downloadedBytes = alreadyDownloaded,
                    totalBytes = effectiveTotalBytes,
                    speedBytesPerSec = 0L,
                    threadCount = chunks.size,
                    supportsRange = effectiveSupportsRange,
                ),
            )

            try {
                if (effectiveSupportsRange && effectiveTotalBytes > 0L) {
                    try {
                        runChunkedDownload(
                            task = updatedTask,
                            chunks = chunks,
                            partFile = partFile,
                            onProgress = onProgress,
                        )
                    } catch (_: RangeNotHonoredException) {
                        Timber.w("Server did not honor Range for %s; falling back to single-thread stream", taskId)
                        if (partFile.exists()) partFile.delete()
                        downloadDao.deleteChunksForTask(taskId)
                        val fallbackChunk =
                            DownloadChunkEntity(
                                taskId = taskId,
                                chunkIndex = 0,
                                startByte = 0L,
                                endByte = if (effectiveTotalBytes > 0L) effectiveTotalBytes - 1L else -1L,
                                downloadedBytes = 0L,
                            )
                        downloadDao.upsertChunks(listOf(fallbackChunk))
                        downloadDao.upsertTask(
                            updatedTask.copy(
                                threadCount = 1,
                                supportsRange = false,
                                downloadedBytes = 0L,
                                updatedAtMs = System.currentTimeMillis(),
                            ),
                        )
                        runSingleStreamDownload(
                            task = updatedTask.copy(threadCount = 1, supportsRange = false),
                            partFile = partFile,
                            onProgress = onProgress,
                        )
                    }
                } else {
                    runSingleStreamDownload(
                        task = updatedTask,
                        partFile = partFile,
                        onProgress = onProgress,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            }

            val expectedSha256 = updatedTask.expectedSha256?.takeIf { it.isNotBlank() }
            if (expectedSha256 != null) {
                val actualSha256 = DownloadHashUtils.computeSha256Hex(partFile)
                if (!actualSha256.equals(expectedSha256, ignoreCase = true)) {
                    Timber.w(
                        "SHA-256 mismatch for %s (expected=%s, actual=%s); clearing corrupted partial file",
                        taskId,
                        expectedSha256,
                        actualSha256,
                    )
                    partFile.delete()
                    downloadDao.deleteChunksForTask(taskId)
                    downloadDao.updateTaskProgress(taskId, 0L, System.currentTimeMillis())
                    throw ChecksumMismatchException(
                        expectedSha256 = expectedSha256,
                        actualSha256 = actualSha256,
                    )
                }
            }

            val finalSize = partFile.length()
            val exportedUri =
                exporter.export(
                    partFile = partFile,
                    fileName = updatedTask.fileName,
                    mimeType = updatedTask.mimeType,
                    overwriteExisting = updatedTask.overwriteExisting,
                )
            partFile.delete()
            downloadDao.deleteChunksForTask(taskId)

            val completedAt = System.currentTimeMillis()
            val finalTotal = if (effectiveTotalBytes > 0L) effectiveTotalBytes else finalSize
            downloadDao.markTaskCompleted(
                taskId = taskId,
                downloadedBytes = finalTotal,
                totalBytes = finalTotal,
                savedUri = exportedUri,
                updatedAtMs = completedAt,
            )

            updatedTask.copy(
                downloadedBytes = finalTotal,
                totalBytes = finalTotal,
                savedUri = exportedUri,
                status = DownloadStatus.COMPLETED.name,
                errorMessage = null,
                updatedAtMs = completedAt,
            )
        }

    internal suspend fun probeRemoteFile(url: String): ProbeResult {
        val requestUrl =
            url.toHttpUrlOrNull()
                ?: throw IOException("Invalid download URL")
        if (requireHttps && !requestUrl.isHttps) {
            throw IOException("Only HTTPS download URLs are supported")
        }

        val request =
            Request
                .Builder()
                .url(requestUrl)
                .header("Range", "bytes=0-0")
                .header("Accept-Encoding", "identity")
                .header("User-Agent", USER_AGENT)
                .get()
                .build()

        val call = okHttpClient.newCall(request)
        val cancelHandle =
            currentCoroutineContext().job.invokeOnCompletion {
                call.cancel()
            }

        try {
            call.execute().use { response ->
                if (!response.isSuccessful && response.code != 206) {
                    throw IOException("HTTP ${response.code} ${response.message}")
                }
                if (requireHttps && !response.request.url.isHttps) {
                    throw IOException("Refusing insecure non-HTTPS download redirect")
                }
                val resolvedUrl = response.request.url.toString()
                val etag = response.header("ETag")
                val lastModified = response.header("Last-Modified")
                val mimeType = response.header("Content-Type")?.substringBefore(';')?.trim()

                if (response.code == 206) {
                    val totalFromRange = parseTotalLengthFromContentRange(response.header("Content-Range"))
                    if (totalFromRange != null && totalFromRange > 0L) {
                        return ProbeResult(
                            resolvedUrl = resolvedUrl,
                            totalBytes = totalFromRange,
                            supportsRange = true,
                            etag = etag,
                            lastModified = lastModified,
                            mimeType = mimeType,
                        )
                    }
                }

                val contentLength = response.header("Content-Length")?.toLongOrNull() ?: -1L
                return ProbeResult(
                    resolvedUrl = resolvedUrl,
                    totalBytes = contentLength,
                    supportsRange = false,
                    etag = etag,
                    lastModified = lastModified,
                    mimeType = mimeType,
                )
            }
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive()
            throw e
        } finally {
            cancelHandle.dispose()
        }
    }

    private suspend fun runChunkedDownload(
        task: DownloadTaskEntity,
        chunks: List<DownloadChunkEntity>,
        partFile: File,
        onProgress: (DownloadProgressSnapshot) -> Unit,
    ) {
        val totalDownloaded = AtomicLong(chunks.sumOf { it.downloadedBytes })
        val progressReporter =
            ProgressReporter(
                taskId = task.id,
                totalBytes = task.totalBytes,
                threadCount = chunks.size,
                supportsRange = true,
                initialDownloaded = totalDownloaded.get(),
                onProgress = onProgress,
            )
        val downloadUrl = task.resolvedUrl ?: task.url

        coroutineScope {
            chunks
                .map { chunk ->
                    async(Dispatchers.IO) {
                        downloadChunk(
                            task = task,
                            downloadUrl = downloadUrl,
                            chunk = chunk,
                            partFile = partFile,
                            totalDownloaded = totalDownloaded,
                            progressReporter = progressReporter,
                        )
                    }
                }.awaitAll()
        }

        val finalDownloaded = totalDownloaded.get()
        downloadDao.updateTaskProgress(task.id, finalDownloaded, System.currentTimeMillis())
        progressReporter.emitNow(finalDownloaded, force = true)
    }

    private suspend fun downloadChunk(
        task: DownloadTaskEntity,
        downloadUrl: String,
        chunk: DownloadChunkEntity,
        partFile: File,
        totalDownloaded: AtomicLong,
        progressReporter: ProgressReporter,
    ) {
        val chunkLength = (chunk.endByte - chunk.startByte) + 1L
        var chunkWritten = chunk.downloadedBytes.coerceIn(0L, chunkLength)
        if (chunkWritten >= chunkLength) {
            return
        }

        val rangeStart = chunk.startByte + chunkWritten
        val requestBuilder =
            Request
                .Builder()
                .url(downloadUrl)
                .header("Accept-Encoding", "identity")
                .header("User-Agent", USER_AGENT)
                .header("Range", "bytes=$rangeStart-${chunk.endByte}")
                .get()

        val ifRange = task.etag ?: task.lastModified
        if (!ifRange.isNullOrBlank()) {
            requestBuilder.header("If-Range", ifRange)
        }

        val call = okHttpClient.newCall(requestBuilder.build())
        val cancelHandle =
            currentCoroutineContext().job.invokeOnCompletion {
                call.cancel()
            }

        var lastCheckpointMs = System.currentTimeMillis()

        try {
            call.execute().use { response ->
                when (response.code) {
                    206 -> Unit
                    200 -> throw RangeNotHonoredException()
                    416 -> {
                        if (chunkWritten >= chunkLength) return
                        throw IOException("HTTP 416 Range Not Satisfiable for chunk ${chunk.chunkIndex}")
                    }
                    else -> throw IOException("HTTP ${response.code} ${response.message}")
                }
                if (requireHttps && !response.request.url.isHttps) {
                    throw IOException("Refusing insecure non-HTTPS download URL")
                }

                val body = response.body
                val inputStream = body.byteStream()
                val buffer = ByteArray(IO_BUFFER_SIZE)

                RandomAccessFile(partFile, "rw").use { raf ->
                    raf.seek(rangeStart)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = inputStream.read(buffer)
                        if (read == -1) break
                        val remaining = chunkLength - chunkWritten
                        val toWrite = minOf(read.toLong(), remaining).toInt()
                        if (toWrite <= 0) break

                        raf.write(buffer, 0, toWrite)
                        chunkWritten += toWrite
                        val globalDownloaded = totalDownloaded.addAndGet(toWrite.toLong())

                        val now = System.currentTimeMillis()
                        if (now - lastCheckpointMs >= CHECKPOINT_INTERVAL_MS) {
                            downloadDao.updateChunkAndTaskProgress(
                                taskId = task.id,
                                chunkIndex = chunk.chunkIndex,
                                chunkDownloadedBytes = chunkWritten,
                                taskDownloadedBytes = globalDownloaded,
                                updatedAtMs = now,
                            )
                            lastCheckpointMs = now
                        }
                        progressReporter.maybeEmit(globalDownloaded)
                        if (chunkWritten >= chunkLength) break
                    }
                }
                if (chunkWritten < chunkLength) {
                    throw IOException(
                        "Truncated chunk ${chunk.chunkIndex} for task ${task.id}: " +
                            "expected $chunkLength bytes, got $chunkWritten bytes",
                    )
                }
            }
        } catch (e: IOException) {
            // If coroutine was cancelled (pause/cancel), convert socket close error to CancellationException
            currentCoroutineContext().ensureActive()
            throw e
        } finally {
            cancelHandle.dispose()
            withContext(NonCancellable) {
                runCatching {
                    downloadDao.updateChunkAndTaskProgress(
                        taskId = task.id,
                        chunkIndex = chunk.chunkIndex,
                        chunkDownloadedBytes = chunkWritten,
                        taskDownloadedBytes = totalDownloaded.get(),
                        updatedAtMs = System.currentTimeMillis(),
                    )
                }
            }
        }
    }

    private suspend fun runSingleStreamDownload(
        task: DownloadTaskEntity,
        partFile: File,
        onProgress: (DownloadProgressSnapshot) -> Unit,
    ) {
        val downloadUrl = task.resolvedUrl ?: task.url
        val request =
            Request
                .Builder()
                .url(downloadUrl)
                .header("Accept-Encoding", "identity")
                .header("User-Agent", USER_AGENT)
                .get()
                .build()

        val call = okHttpClient.newCall(request)
        val cancelHandle =
            currentCoroutineContext().job.invokeOnCompletion {
                call.cancel()
            }

        val progressReporter =
            ProgressReporter(
                taskId = task.id,
                totalBytes = task.totalBytes,
                threadCount = 1,
                supportsRange = false,
                initialDownloaded = 0L,
                onProgress = onProgress,
            )

        var written = 0L
        var lastCheckpointMs = System.currentTimeMillis()

        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code} ${response.message}")
                }
                if (requireHttps && !response.request.url.isHttps) {
                    throw IOException("Refusing insecure non-HTTPS download URL")
                }
                val body = response.body
                val inputStream = body.byteStream()
                val buffer = ByteArray(IO_BUFFER_SIZE)

                RandomAccessFile(partFile, "rw").use { raf ->
                    raf.setLength(0L)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = inputStream.read(buffer)
                        if (read == -1) break
                        raf.write(buffer, 0, read)
                        written += read

                        val now = System.currentTimeMillis()
                        if (now - lastCheckpointMs >= CHECKPOINT_INTERVAL_MS) {
                            downloadDao.updateChunkAndTaskProgress(
                                taskId = task.id,
                                chunkIndex = 0,
                                chunkDownloadedBytes = written,
                                taskDownloadedBytes = written,
                                updatedAtMs = now,
                            )
                            lastCheckpointMs = now
                        }
                        progressReporter.maybeEmit(written)
                    }
                }
                if (task.totalBytes > 0L && written < task.totalBytes) {
                    throw IOException(
                        "Truncated stream for task ${task.id}: " +
                            "expected ${task.totalBytes} bytes, got $written bytes",
                    )
                }
            }
            progressReporter.emitNow(written, force = true)
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive()
            throw e
        } finally {
            cancelHandle.dispose()
            withContext(NonCancellable) {
                runCatching {
                    downloadDao.updateChunkAndTaskProgress(
                        taskId = task.id,
                        chunkIndex = 0,
                        chunkDownloadedBytes = written,
                        taskDownloadedBytes = written,
                        updatedAtMs = System.currentTimeMillis(),
                    )
                }
            }
        }
    }

    private fun canReuseExistingChunks(
        task: DownloadTaskEntity,
        probe: ProbeResult,
        partFile: File,
        chunks: List<DownloadChunkEntity>,
    ): Boolean {
        if (!task.supportsRange || !probe.supportsRange) return false
        if (task.totalBytes <= 0L || probe.totalBytes != task.totalBytes) return false
        if (chunks.isEmpty() || !partFile.isFile) return false
        if (!task.etag.isNullOrBlank() && !probe.etag.isNullOrBlank() && task.etag != probe.etag) {
            return false
        }
        if (task.etag.isNullOrBlank() &&
            !task.lastModified.isNullOrBlank() &&
            !probe.lastModified.isNullOrBlank() &&
            task.lastModified != probe.lastModified
        ) {
            return false
        }
        return chunks.all { chunk ->
            chunk.endByte >= chunk.startByte &&
                chunk.downloadedBytes >= 0L &&
                chunk.downloadedBytes <= (chunk.endByte - chunk.startByte + 1L)
        }
    }

    private class ProgressReporter(
        private val taskId: String,
        private val totalBytes: Long,
        private val threadCount: Int,
        private val supportsRange: Boolean,
        initialDownloaded: Long,
        private val onProgress: (DownloadProgressSnapshot) -> Unit,
    ) {
        private val lock = Any()
        private var lastEmitMs = System.currentTimeMillis()
        private var lastEmitBytes = initialDownloaded
        private var smoothedSpeed = 0L

        fun maybeEmit(downloadedBytes: Long) {
            emitNow(downloadedBytes, force = false)
        }

        fun emitNow(
            downloadedBytes: Long,
            force: Boolean,
        ) {
            val snapshot =
                synchronized(lock) {
                    val now = System.currentTimeMillis()
                    val elapsedMs = now - lastEmitMs
                    if (!force && elapsedMs < PROGRESS_EMIT_INTERVAL_MS) {
                        return
                    }
                    val deltaBytes = (downloadedBytes - lastEmitBytes).coerceAtLeast(0L)
                    val instantSpeed = if (elapsedMs > 0L) (deltaBytes * 1000L) / elapsedMs else 0L
                    smoothedSpeed =
                        if (smoothedSpeed == 0L) {
                            instantSpeed
                        } else {
                            ((smoothedSpeed * 7L) + (instantSpeed * 3L)) / 10L
                        }
                    lastEmitMs = now
                    lastEmitBytes = downloadedBytes
                    DownloadProgressSnapshot(
                        taskId = taskId,
                        downloadedBytes = downloadedBytes,
                        totalBytes = totalBytes,
                        speedBytesPerSec = smoothedSpeed,
                        threadCount = threadCount,
                        supportsRange = supportsRange,
                    )
                }
            onProgress(snapshot)
        }
    }

    companion object {
        const val DEFAULT_MAX_THREADS = 4
        const val MIN_MULTI_THREAD_BYTES = 512L * 1024L // 512 KB
        const val FOUR_THREAD_THRESHOLD_BYTES = 4L * 1024L * 1024L // 4 MB
        private const val IO_BUFFER_SIZE = 32 * 1024
        private const val CHECKPOINT_INTERVAL_MS = 1_500L
        private const val PROGRESS_EMIT_INTERVAL_MS = 350L
        private const val USER_AGENT = "LitHub-Android/1.0"

        fun createDownloadOkHttpClient(baseClient: OkHttpClient): OkHttpClient =
            baseClient
                .newBuilder()
                .cache(null)
                .apply { interceptors().clear() }
                .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS))
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .callTimeout(0, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(false)
                .build()

        internal fun parseTotalLengthFromContentRange(header: String?): Long? {
            if (header.isNullOrBlank()) return null
            val slashIndex = header.lastIndexOf('/')
            if (slashIndex == -1 || slashIndex >= header.lastIndex) return null
            val totalPart = header.substring(slashIndex + 1).trim()
            if (totalPart == "*") return null
            return totalPart.toLongOrNull()?.takeIf { it > 0L }
        }

        internal fun chooseThreadCount(
            totalBytes: Long,
            maxThreads: Int = DEFAULT_MAX_THREADS,
        ): Int {
            val clampedMax = maxThreads.coerceIn(1, 8)
            return when {
                totalBytes < MIN_MULTI_THREAD_BYTES -> 1
                totalBytes < FOUR_THREAD_THRESHOLD_BYTES -> minOf(2, clampedMax)
                else -> clampedMax
            }
        }

        internal fun planChunks(
            taskId: String,
            totalBytes: Long,
            supportsRange: Boolean,
            maxThreads: Int = DEFAULT_MAX_THREADS,
        ): List<DownloadChunkEntity> {
            if (!supportsRange || totalBytes <= 0L) {
                return listOf(
                    DownloadChunkEntity(
                        taskId = taskId,
                        chunkIndex = 0,
                        startByte = 0L,
                        endByte = if (totalBytes > 0L) totalBytes - 1L else -1L,
                        downloadedBytes = 0L,
                    ),
                )
            }
            val threadCount = chooseThreadCount(totalBytes, maxThreads)
            val baseSize = totalBytes / threadCount
            val remainder = totalBytes % threadCount
            val result = ArrayList<DownloadChunkEntity>(threadCount)
            var cursor = 0L
            for (index in 0 until threadCount) {
                val length = baseSize + if (index < remainder) 1L else 0L
                val endByte = cursor + length - 1L
                result.add(
                    DownloadChunkEntity(
                        taskId = taskId,
                        chunkIndex = index,
                        startByte = cursor,
                        endByte = endByte,
                        downloadedBytes = 0L,
                    ),
                )
                cursor = endByte + 1L
            }
            return result
        }
    }
}
