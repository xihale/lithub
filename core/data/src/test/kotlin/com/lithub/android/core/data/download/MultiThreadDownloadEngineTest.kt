package com.lithub.android.core.data.download

import com.lithub.android.core.database.DownloadChunkEntity
import com.lithub.android.core.database.DownloadDao
import com.lithub.android.core.database.DownloadTaskEntity
import com.lithub.android.core.model.DownloadDigestParser
import com.lithub.android.core.model.DownloadStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import okhttp3.ConnectionSpec
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class MultiThreadDownloadEngineTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeDownloadDao : DownloadDao {
        private val tasks = ConcurrentHashMap<String, DownloadTaskEntity>()
        private val chunks = ConcurrentHashMap<String, MutableMap<Int, DownloadChunkEntity>>()
        private val tasksFlow = MutableStateFlow<List<DownloadTaskEntity>>(emptyList())

        private fun emit() {
            tasksFlow.value = tasks.values.sortedByDescending { it.createdAtMs }
        }

        override fun observeAllTasks(): Flow<List<DownloadTaskEntity>> = tasksFlow

        override suspend fun getTask(taskId: String): DownloadTaskEntity? = tasks[taskId]

        override suspend fun findReusableTaskByUrl(url: String): DownloadTaskEntity? {
            val reusable = setOf("QUEUED", "RUNNING", "PAUSED", "FAILED")
            return tasks.values
                .filter { it.url == url && it.status in reusable }
                .maxByOrNull { it.updatedAtMs }
        }

        override suspend fun getTasksByStatuses(statuses: List<String>): List<DownloadTaskEntity> =
            tasks.values
                .filter {
                    it.status in statuses
                }.sortedBy { it.createdAtMs }

        override suspend fun upsertTask(task: DownloadTaskEntity) {
            tasks[task.id] = task
            emit()
        }

        override suspend fun updateTaskProgress(
            taskId: String,
            downloadedBytes: Long,
            updatedAtMs: Long,
        ) {
            tasks.computeIfPresent(taskId) { _, existing ->
                existing.copy(downloadedBytes = downloadedBytes, updatedAtMs = updatedAtMs)
            }
            emit()
        }

        override suspend fun updateTaskStatus(
            taskId: String,
            status: String,
            errorMessage: String?,
            updatedAtMs: Long,
        ) {
            tasks.computeIfPresent(taskId) { _, existing ->
                existing.copy(status = status, errorMessage = errorMessage, updatedAtMs = updatedAtMs)
            }
            emit()
        }

        override suspend fun markTaskCompleted(
            taskId: String,
            downloadedBytes: Long,
            totalBytes: Long,
            savedUri: String?,
            updatedAtMs: Long,
        ) {
            tasks.computeIfPresent(taskId) { _, existing ->
                existing.copy(
                    status = DownloadStatus.COMPLETED.name,
                    downloadedBytes = downloadedBytes,
                    totalBytes = totalBytes,
                    savedUri = savedUri,
                    errorMessage = null,
                    updatedAtMs = updatedAtMs,
                )
            }
            emit()
        }

        override suspend fun deleteTask(taskId: String) {
            tasks.remove(taskId)
            chunks.remove(taskId)
            emit()
        }

        override suspend fun getChunks(taskId: String): List<DownloadChunkEntity> =
            chunks[taskId]
                ?.values
                ?.sortedBy {
                    it.chunkIndex
                }.orEmpty()

        override suspend fun upsertChunks(chunks: List<DownloadChunkEntity>) {
            chunks.forEach { chunk ->
                val map = this.chunks.computeIfAbsent(chunk.taskId) { ConcurrentHashMap() }
                map[chunk.chunkIndex] = chunk
            }
        }

        override suspend fun updateChunkProgress(
            taskId: String,
            chunkIndex: Int,
            downloadedBytes: Long,
        ) {
            chunks[taskId]?.computeIfPresent(chunkIndex) { _, existing ->
                existing.copy(downloadedBytes = downloadedBytes)
            }
        }

        override suspend fun deleteChunksForTask(taskId: String) {
            chunks.remove(taskId)
        }
    }

    @Test
    fun `planChunks splits large range-capable files into contiguous non-overlapping segments`() {
        val total = 5L * 1024L * 1024L + 7L
        val chunks =
            MultiThreadDownloadEngine.planChunks(
                taskId = "task-1",
                totalBytes = total,
                supportsRange = true,
                maxThreads = 4,
            )
        assertEquals(4, chunks.size)
        assertEquals(0L, chunks.first().startByte)
        assertEquals(total - 1L, chunks.last().endByte)
        for (i in 1 until chunks.size) {
            assertEquals(chunks[i - 1].endByte + 1L, chunks[i].startByte)
        }
        assertEquals(total, chunks.sumOf { it.endByte - it.startByte + 1L })
    }

    @Test
    fun `parseTotalLengthFromContentRange parses valid range headers and rejects invalid`() {
        assertEquals(1048576L, MultiThreadDownloadEngine.parseTotalLengthFromContentRange("bytes 0-0/1048576"))
        assertEquals(null, MultiThreadDownloadEngine.parseTotalLengthFromContentRange("bytes 0-0/*"))
        assertEquals(null, MultiThreadDownloadEngine.parseTotalLengthFromContentRange(null))
    }

    @Test
    fun `multi-threaded download assembles exact payload across concurrent range requests`() =
        runBlocking {
            val payload = ByteArray(1_200_000) { i -> ((i * 31 + 7) and 0xFF).toByte() }
            val receivedRanges = CopyOnWriteArrayList<String>()
            val server =
                startRangeServer(
                    payload = payload,
                    supportRange = true,
                    etag = "\"v1\"",
                    receivedRanges = receivedRanges,
                )

            try {
                val dao = FakeDownloadDao()
                val partFile = File(tempFolder.root, "multi.part")
                val exportedFile = File(tempFolder.root, "multi-out.bin")
                val taskId = "multi-task"
                val url = "http://127.0.0.1:${server.port}/asset.bin"

                dao.upsertTask(
                    DownloadTaskEntity(
                        id = taskId,
                        url = url,
                        resolvedUrl = null,
                        fileName = "asset.bin",
                        partFilePath = partFile.absolutePath,
                        savedUri = null,
                        mimeType = null,
                        etag = null,
                        lastModified = null,
                        totalBytes = -1L,
                        downloadedBytes = 0L,
                        threadCount = 1,
                        supportsRange = false,
                        status = DownloadStatus.QUEUED.name,
                        errorMessage = null,
                        notificationId = 5101,
                        createdAtMs = 1L,
                        updatedAtMs = 1L,
                    ),
                )

                val engine =
                    MultiThreadDownloadEngine(
                        okHttpClient = OkHttpClient(),
                        downloadDao = dao,
                        exporter =
                            DownloadFileExporter { src, _, _, _ ->
                                src.copyTo(exportedFile, overwrite = true)
                                exportedFile.toURI().toString()
                            },
                        defaultMaxThreads = 4,
                        requireHttps = false,
                    )

                val completed = engine.download(taskId) { }

                assertEquals(DownloadStatus.COMPLETED.name, completed.status)
                assertEquals(payload.size.toLong(), completed.totalBytes)
                assertEquals(2, completed.threadCount) // 1.2 MB -> 2 threads
                assertTrue(receivedRanges.size >= 3) // 1 probe (0-0) + 2 chunk range requests
                assertArrayEquals(payload, exportedFile.readBytes())
            } finally {
                server.close()
            }
        }

    @Test
    fun `resume continues from persisted chunk checkpoints without re-downloading completed chunks`() =
        runBlocking {
            val payload = ByteArray(1_048_576) { i -> ((i * 17 + 3) and 0xFF).toByte() }
            val receivedRanges = CopyOnWriteArrayList<String>()
            val server =
                startRangeServer(
                    payload = payload,
                    supportRange = true,
                    etag = "\"resume-etag\"",
                    receivedRanges = receivedRanges,
                )

            try {
                val dao = FakeDownloadDao()
                val partFile = File(tempFolder.root, "resume.part")
                val exportedFile = File(tempFolder.root, "resume-out.bin")
                val taskId = "resume-task"
                val url = "http://127.0.0.1:${server.port}/resume.bin"

                val half = payload.size / 2 // 524,288
                val partialChunk1Bytes = 200_000

                // Pre-populate part file with full chunk 0 and partial chunk 1
                RandomAccessFile(partFile, "rw").use { raf ->
                    raf.setLength(payload.size.toLong())
                    raf.seek(0L)
                    raf.write(payload, 0, half)
                    raf.seek(half.toLong())
                    raf.write(payload, half, partialChunk1Bytes)
                }

                dao.upsertTask(
                    DownloadTaskEntity(
                        id = taskId,
                        url = url,
                        resolvedUrl = url,
                        fileName = "resume.bin",
                        partFilePath = partFile.absolutePath,
                        savedUri = null,
                        mimeType = "application/octet-stream",
                        etag = "\"resume-etag\"",
                        lastModified = null,
                        totalBytes = payload.size.toLong(),
                        downloadedBytes = (half + partialChunk1Bytes).toLong(),
                        threadCount = 2,
                        supportsRange = true,
                        status = DownloadStatus.PAUSED.name,
                        errorMessage = null,
                        notificationId = 5102,
                        createdAtMs = 1L,
                        updatedAtMs = 1L,
                    ),
                )
                dao.upsertChunks(
                    listOf(
                        DownloadChunkEntity(
                            taskId = taskId,
                            chunkIndex = 0,
                            startByte = 0L,
                            endByte = (half - 1).toLong(),
                            downloadedBytes = half.toLong(), // already complete
                        ),
                        DownloadChunkEntity(
                            taskId = taskId,
                            chunkIndex = 1,
                            startByte = half.toLong(),
                            endByte = (payload.size - 1).toLong(),
                            downloadedBytes = partialChunk1Bytes.toLong(), // resume from half + 200_000
                        ),
                    ),
                )

                val engine =
                    MultiThreadDownloadEngine(
                        okHttpClient = OkHttpClient(),
                        downloadDao = dao,
                        exporter =
                            DownloadFileExporter { src, _, _, _ ->
                                src.copyTo(exportedFile, overwrite = true)
                                exportedFile.toURI().toString()
                            },
                        requireHttps = false,
                    )

                val completed = engine.download(taskId) { }

                assertEquals(DownloadStatus.COMPLETED.name, completed.status)
                assertArrayEquals(payload, exportedFile.readBytes())
                // Expect only probe (bytes=0-0) and the remaining slice of chunk 1
                assertEquals(
                    listOf(
                        "bytes=0-0",
                        "bytes=${half + partialChunk1Bytes}-${payload.size - 1}",
                    ),
                    receivedRanges.toList(),
                )
            } finally {
                server.close()
            }
        }

    @Test
    fun `falls back cleanly to single-thread streaming when server ignores Range`() =
        runBlocking {
            val payload = ByteArray(128_000) { i -> (i and 0xFF).toByte() }
            val server =
                startRangeServer(
                    payload = payload,
                    supportRange = false,
                    etag = null,
                    receivedRanges = CopyOnWriteArrayList(),
                )

            try {
                val dao = FakeDownloadDao()
                val partFile = File(tempFolder.root, "single.part")
                val exportedFile = File(tempFolder.root, "single-out.bin")
                val taskId = "single-task"
                val url = "http://127.0.0.1:${server.port}/single.bin"

                dao.upsertTask(
                    DownloadTaskEntity(
                        id = taskId,
                        url = url,
                        resolvedUrl = null,
                        fileName = "single.bin",
                        partFilePath = partFile.absolutePath,
                        savedUri = null,
                        mimeType = null,
                        etag = null,
                        lastModified = null,
                        totalBytes = -1L,
                        downloadedBytes = 0L,
                        threadCount = 1,
                        supportsRange = false,
                        status = DownloadStatus.QUEUED.name,
                        errorMessage = null,
                        notificationId = 5103,
                        createdAtMs = 1L,
                        updatedAtMs = 1L,
                    ),
                )

                val engine =
                    MultiThreadDownloadEngine(
                        okHttpClient = OkHttpClient(),
                        downloadDao = dao,
                        exporter =
                            DownloadFileExporter { src, _, _, _ ->
                                src.copyTo(exportedFile, overwrite = true)
                                exportedFile.toURI().toString()
                            },
                        requireHttps = false,
                    )

                val completed = engine.download(taskId) { }

                assertEquals(DownloadStatus.COMPLETED.name, completed.status)
                assertEquals(1, completed.threadCount)
                assertArrayEquals(payload, exportedFile.readBytes())
            } finally {
                server.close()
            }
        }

    @Test
    fun `normalizeSha256 extracts lowercase hex from GitHub release digest format`() {
        val hex = "a".repeat(64)
        assertEquals(hex, DownloadDigestParser.normalizeSha256("sha256:${hex.uppercase()}"))
        assertEquals(hex, DownloadDigestParser.normalizeSha256("  $hex  "))
        assertEquals(null, DownloadDigestParser.normalizeSha256("md5:1234"))
        assertEquals(null, DownloadDigestParser.normalizeSha256("sha256:short"))
        assertEquals(null, DownloadDigestParser.normalizeSha256(null))
    }

    @Test
    fun `sha256 mismatch deletes corrupted partial file and chunks and throws ChecksumMismatchException`() =
        runBlocking {
            val payload = ByteArray(128_000) { i -> (i and 0xFF).toByte() }
            val server =
                startRangeServer(
                    payload = payload,
                    supportRange = true,
                    etag = "\"bad\"",
                    receivedRanges = CopyOnWriteArrayList(),
                )

            try {
                val dao = FakeDownloadDao()
                val partFile = File(tempFolder.root, "corrupt.part")
                val taskId = "corrupt-task"
                val url = "http://127.0.0.1:${server.port}/corrupt.bin"

                dao.upsertTask(
                    DownloadTaskEntity(
                        id = taskId,
                        url = url,
                        resolvedUrl = null,
                        fileName = "corrupt.bin",
                        partFilePath = partFile.absolutePath,
                        savedUri = null,
                        mimeType = null,
                        etag = null,
                        lastModified = null,
                        totalBytes = -1L,
                        downloadedBytes = 0L,
                        threadCount = 1,
                        supportsRange = false,
                        expectedSha256 = "0".repeat(64),
                        overwriteExisting = false,
                        status = DownloadStatus.QUEUED.name,
                        errorMessage = null,
                        notificationId = 5104,
                        createdAtMs = 1L,
                        updatedAtMs = 1L,
                    ),
                )

                val engine =
                    MultiThreadDownloadEngine(
                        okHttpClient = OkHttpClient(),
                        downloadDao = dao,
                        exporter =
                            DownloadFileExporter { _, _, _, _ ->
                                throw AssertionError("Exporter must not be called when checksum fails")
                            },
                        requireHttps = false,
                    )

                var threwMismatch = false
                try {
                    engine.download(taskId) { }
                } catch (_: ChecksumMismatchException) {
                    threwMismatch = true
                }

                assertTrue(threwMismatch)
                assertTrue(!partFile.exists())
                assertTrue(dao.getChunks(taskId).isEmpty())
                assertEquals(0L, dao.getTask(taskId)?.downloadedBytes)
            } finally {
                server.close()
            }
        }

    @Test
    fun `sha256 match succeeds and passes overwriteExisting flag to exporter`() =
        runBlocking {
            val payload = ByteArray(64_000) { i -> ((i * 13) and 0xFF).toByte() }
            val expectedHash = DownloadHashUtils.computeSha256Hex(payload.inputStream())
            val server =
                startRangeServer(
                    payload = payload,
                    supportRange = true,
                    etag = "\"ok\"",
                    receivedRanges = CopyOnWriteArrayList(),
                )

            try {
                val dao = FakeDownloadDao()
                val partFile = File(tempFolder.root, "verified.part")
                val exportedFile = File(tempFolder.root, "verified-out.bin")
                val taskId = "verified-task"
                val url = "http://127.0.0.1:${server.port}/verified.bin"
                var observedOverwrite = false

                dao.upsertTask(
                    DownloadTaskEntity(
                        id = taskId,
                        url = url,
                        resolvedUrl = null,
                        fileName = "verified.bin",
                        partFilePath = partFile.absolutePath,
                        savedUri = null,
                        mimeType = null,
                        etag = null,
                        lastModified = null,
                        totalBytes = -1L,
                        downloadedBytes = 0L,
                        threadCount = 1,
                        supportsRange = false,
                        expectedSha256 = expectedHash,
                        overwriteExisting = true,
                        status = DownloadStatus.QUEUED.name,
                        errorMessage = null,
                        notificationId = 5105,
                        createdAtMs = 1L,
                        updatedAtMs = 1L,
                    ),
                )

                val engine =
                    MultiThreadDownloadEngine(
                        okHttpClient = OkHttpClient(),
                        downloadDao = dao,
                        exporter =
                            DownloadFileExporter { src, _, _, overwriteExisting ->
                                observedOverwrite = overwriteExisting
                                src.copyTo(exportedFile, overwrite = true)
                                exportedFile.toURI().toString()
                            },
                        requireHttps = false,
                    )

                val completed = engine.download(taskId) { }

                assertEquals(DownloadStatus.COMPLETED.name, completed.status)
                assertTrue(observedOverwrite)
                assertArrayEquals(payload, exportedFile.readBytes())
            } finally {
                server.close()
            }
        }

    private class LocalRangeHttpServer(
        private val payload: ByteArray,
        private val supportRange: Boolean,
        private val etag: String?,
        private val receivedRanges: CopyOnWriteArrayList<String>,
    ) : AutoCloseable {
        private val socket = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        private val pool = Executors.newCachedThreadPool()
        private val running = AtomicBoolean(true)

        val port: Int get() = socket.localPort

        init {
            pool.execute {
                while (running.get()) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    pool.execute {
                        client.use { s ->
                            val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                            val requestLine = reader.readLine() ?: return@use
                            if (requestLine.isBlank()) return@use
                            var rangeHeader: String? = null
                            while (true) {
                                val line = reader.readLine() ?: break
                                if (line.isEmpty()) break
                                if (line.startsWith("Range:", ignoreCase = true)) {
                                    rangeHeader = line.substringAfter(':').trim()
                                }
                            }
                            if (rangeHeader != null) {
                                receivedRanges.add(rangeHeader)
                            }
                            val out = s.getOutputStream()
                            val etagLine = if (etag != null) "ETag: $etag\r\n" else ""
                            if (supportRange && rangeHeader != null && rangeHeader.startsWith("bytes=")) {
                                val spec = rangeHeader.removePrefix("bytes=").trim()
                                val parts = spec.split("-")
                                val start = parts[0].toInt()
                                val end = parts.getOrNull(1)?.takeIf { it.isNotBlank() }?.toInt() ?: (payload.size - 1)
                                val length = (end - start + 1).coerceAtLeast(0)
                                val headers =
                                    buildString {
                                        append("HTTP/1.1 206 Partial Content\r\n")
                                        append("Content-Type: application/octet-stream\r\n")
                                        append("Accept-Ranges: bytes\r\n")
                                        append(etagLine)
                                        append("Content-Range: bytes $start-$end/${payload.size}\r\n")
                                        append("Content-Length: $length\r\n")
                                        append("Connection: close\r\n\r\n")
                                    }
                                out.write(headers.toByteArray(Charsets.US_ASCII))
                                out.write(payload, start, length)
                                out.flush()
                            } else {
                                val headers =
                                    buildString {
                                        append("HTTP/1.1 200 OK\r\n")
                                        append("Content-Type: application/octet-stream\r\n")
                                        append(etagLine)
                                        append("Content-Length: ${payload.size}\r\n")
                                        append("Connection: close\r\n\r\n")
                                    }
                                out.write(headers.toByteArray(Charsets.US_ASCII))
                                out.write(payload)
                                out.flush()
                            }
                        }
                    }
                }
            }
        }

        override fun close() {
            running.set(false)
            runCatching { socket.close() }.getOrElse { }
            pool.shutdownNow()
        }
    }

    @Test
    fun `truncated HTTP 206 chunk throws IOException instead of exporting corrupted file`() =
        runBlocking {
            val totalSize = 600_000
            val payload = ByteArray(totalSize) { i -> (i and 0xFF).toByte() }
            val server = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
            val executor = Executors.newCachedThreadPool()
            val running = AtomicBoolean(true)
            executor.execute {
                while (running.get()) {
                    val client = runCatching { server.accept() }.getOrNull() ?: break
                    executor.execute {
                        client.use { s ->
                            val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                            val requestLine = reader.readLine() ?: return@use
                            if (requestLine.isBlank()) return@use
                            var rangeHeader: String? = null
                            while (true) {
                                val line = reader.readLine() ?: break
                                if (line.isEmpty()) break
                                if (line.startsWith("Range:", ignoreCase = true)) {
                                    rangeHeader = line.substringAfter(":").trim()
                                }
                            }
                            val out = s.getOutputStream()
                            if (rangeHeader == "bytes=0-0") {
                                val headers =
                                    buildString {
                                        append("HTTP/1.1 206 Partial Content\r\n")
                                        append("Content-Type: application/octet-stream\r\n")
                                        append("Content-Range: bytes 0-0/$totalSize\r\n")
                                        append("Content-Length: 1\r\n")
                                        append("Connection: close\r\n\r\n")
                                    }
                                out.write(headers.toByteArray(Charsets.US_ASCII))
                                out.write(payload, 0, 1)
                                out.flush()
                            } else {
                                val spec = rangeHeader!!.removePrefix("bytes=").trim()
                                val parts = spec.split("-")
                                val start = parts[0].toInt()
                                val end = parts[1].toInt()
                                val fullLength = end - start + 1
                                // Intentionally truncate body to half the requested range and close socket
                                val truncatedLength = fullLength / 2
                                val headers =
                                    buildString {
                                        append("HTTP/1.1 206 Partial Content\r\n")
                                        append("Content-Type: application/octet-stream\r\n")
                                        append("Content-Range: bytes $start-$end/$totalSize\r\n")
                                        append("Connection: close\r\n\r\n")
                                    }
                                out.write(headers.toByteArray(Charsets.US_ASCII))
                                out.write(payload, start, truncatedLength)
                                out.flush()
                            }
                        }
                    }
                }
            }

            try {
                val dao = FakeDownloadDao()
                val partFile = File(tempFolder.root, "truncated.part")
                val exported = AtomicBoolean(false)
                val taskId = "truncated-task"
                dao.upsertTask(
                    DownloadTaskEntity(
                        id = taskId,
                        url = "http://127.0.0.1:${server.localPort}/truncated.bin",
                        resolvedUrl = null,
                        fileName = "truncated.bin",
                        partFilePath = partFile.absolutePath,
                        savedUri = null,
                        mimeType = null,
                        etag = null,
                        lastModified = null,
                        totalBytes = -1L,
                        downloadedBytes = 0L,
                        threadCount = 1,
                        supportsRange = false,
                        status = DownloadStatus.QUEUED.name,
                        errorMessage = null,
                        notificationId = 5109,
                        createdAtMs = 1L,
                        updatedAtMs = 1L,
                    ),
                )
                val engine =
                    MultiThreadDownloadEngine(
                        okHttpClient = OkHttpClient(),
                        downloadDao = dao,
                        exporter =
                            DownloadFileExporter { _, _, _, _ ->
                                exported.set(true)
                                "file://should-not-export"
                            },
                        defaultMaxThreads = 2,
                        requireHttps = false,
                    )

                var caught: Throwable? = null
                try {
                    engine.download(taskId) {}
                } catch (t: Throwable) {
                    caught = t
                }

                assertTrue("Expected IOException on truncated chunk but got $caught", caught is java.io.IOException)
                assertTrue(
                    "Truncated message expected, got ${caught?.message}",
                    caught?.message?.contains("Truncated") == true,
                )
                assertTrue("Corrupted file must never be exported", !exported.get())
            } finally {
                running.set(false)
                runCatching { server.close() }.getOrElse { }
                executor.shutdownNow()
            }
        }

    @Test
    fun `createDownloadOkHttpClient disables SSL downgrade redirects and enforces TLS-only connection specs`() {
        val baseClient =
            OkHttpClient
                .Builder()
                .followSslRedirects(true)
                .build()
        val downloadClient = MultiThreadDownloadEngine.createDownloadOkHttpClient(baseClient)

        assertTrue(downloadClient.followRedirects)
        assertFalse(downloadClient.followSslRedirects)
        assertEquals(
            listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS),
            downloadClient.connectionSpecs,
        )
        assertTrue(downloadClient.connectionSpecs.all { it.isTls })

        val server =
            startRangeServer(
                payload = byteArrayOf(1, 2, 3),
                supportRange = true,
                etag = null,
                receivedRanges = CopyOnWriteArrayList(),
            )
        try {
            val request =
                Request
                    .Builder()
                    .url("http://127.0.0.1:${server.port}/cleartext.bin")
                    .get()
                    .build()
            var caught: Throwable? = null
            try {
                downloadClient.newCall(request).execute().use { }
            } catch (t: Throwable) {
                caught = t
            }
            assertTrue("Expected IOException for cleartext request, got $caught", caught is java.io.IOException)
        } finally {
            server.close()
        }
    }

    @Test
    fun `download rejects cleartext http URLs by default without persisting resolvedUrl`() =
        runBlocking {
            val dao = FakeDownloadDao()
            val partFile = File(tempFolder.root, "insecure.part")
            val exported = AtomicBoolean(false)
            val taskId = "insecure-http-task"

            dao.upsertTask(
                DownloadTaskEntity(
                    id = taskId,
                    url = "http://example.com/release.apk",
                    resolvedUrl = null,
                    fileName = "release.apk",
                    partFilePath = partFile.absolutePath,
                    savedUri = null,
                    mimeType = null,
                    etag = null,
                    lastModified = null,
                    totalBytes = -1L,
                    downloadedBytes = 0L,
                    threadCount = 1,
                    supportsRange = false,
                    status = DownloadStatus.QUEUED.name,
                    errorMessage = null,
                    notificationId = 5110,
                    createdAtMs = 1L,
                    updatedAtMs = 1L,
                ),
            )

            val engine =
                MultiThreadDownloadEngine(
                    okHttpClient = OkHttpClient(),
                    downloadDao = dao,
                    exporter =
                        DownloadFileExporter { _, _, _, _ ->
                            exported.set(true)
                            "file://should-not-export"
                        },
                )

            var caught: Throwable? = null
            try {
                engine.download(taskId) { }
            } catch (t: Throwable) {
                caught = t
            }

            assertTrue("Expected IOException for cleartext URL, got $caught", caught is java.io.IOException)
            assertNull(dao.getTask(taskId)?.resolvedUrl)
            assertFalse(exported.get())
        }

    @Test
    fun `probeRemoteFile rejects HTTPS to HTTP downgrade redirect responses`() =
        runBlocking {
            val redirectClient =
                OkHttpClient
                    .Builder()
                    .followRedirects(true)
                    .followSslRedirects(false)
                    .addInterceptor { chain ->
                        Response
                            .Builder()
                            .request(chain.request())
                            .protocol(Protocol.HTTP_1_1)
                            .code(302)
                            .message("Found")
                            .header("Location", "http://insecure.example.com/release.apk")
                            .body("".toResponseBody("text/plain".toMediaType()))
                            .build()
                    }.build()

            val engine =
                MultiThreadDownloadEngine(
                    okHttpClient = redirectClient,
                    downloadDao = FakeDownloadDao(),
                    exporter = DownloadFileExporter { _, _, _, _ -> "file://unused" },
                )

            var caught: Throwable? = null
            try {
                engine.probeRemoteFile("https://github.com/owner/repo/releases/download/v1/release.apk")
            } catch (t: Throwable) {
                caught = t
            }

            assertTrue(
                "Expected IOException on unfollowed 302 downgrade redirect, got $caught",
                caught is java.io.IOException,
            )
        }

    @Test
    fun `probeRemoteFile rejects non-HTTPS final response URL before returning ProbeResult`() =
        runBlocking {
            val downgradedResponseClient =
                OkHttpClient
                    .Builder()
                    .addInterceptor {
                        val downgradedRequest =
                            Request
                                .Builder()
                                .url("http://insecure.example.com/release.apk")
                                .get()
                                .build()
                        Response
                            .Builder()
                            .request(downgradedRequest)
                            .protocol(Protocol.HTTP_1_1)
                            .code(200)
                            .message("OK")
                            .header("Content-Length", "1024")
                            .body("x".toResponseBody("application/octet-stream".toMediaType()))
                            .build()
                    }.build()

            val engine =
                MultiThreadDownloadEngine(
                    okHttpClient = downgradedResponseClient,
                    downloadDao = FakeDownloadDao(),
                    exporter = DownloadFileExporter { _, _, _, _ -> "file://unused" },
                )

            var caught: Throwable? = null
            try {
                engine.probeRemoteFile("https://github.com/owner/repo/releases/download/v1/release.apk")
            } catch (t: Throwable) {
                caught = t
            }

            assertTrue("Expected IOException for downgraded response URL, got $caught", caught is java.io.IOException)
        }

    @Test
    fun `probeRemoteFile accepts HTTPS to HTTPS redirected response`() =
        runBlocking {
            val redirectedHttpsUrl = "https://objects.githubusercontent.com/github-production-release-asset/release.apk"
            val httpsRedirectClient =
                OkHttpClient
                    .Builder()
                    .addInterceptor {
                        val finalRequest =
                            Request
                                .Builder()
                                .url(redirectedHttpsUrl)
                                .get()
                                .build()
                        Response
                            .Builder()
                            .request(finalRequest)
                            .protocol(Protocol.HTTP_1_1)
                            .code(206)
                            .message("Partial Content")
                            .header("Content-Range", "bytes 0-0/2048")
                            .header("Content-Type", "application/vnd.android.package-archive")
                            .body("a".toResponseBody("application/vnd.android.package-archive".toMediaType()))
                            .build()
                    }.build()

            val engine =
                MultiThreadDownloadEngine(
                    okHttpClient = httpsRedirectClient,
                    downloadDao = FakeDownloadDao(),
                    exporter = DownloadFileExporter { _, _, _, _ -> "file://unused" },
                )

            val probe = engine.probeRemoteFile("https://github.com/owner/repo/releases/download/v1/release.apk")
            assertEquals(redirectedHttpsUrl, probe.resolvedUrl)
            assertEquals(2048L, probe.totalBytes)
            assertTrue(probe.supportsRange)
        }

    private fun startRangeServer(
        payload: ByteArray,
        supportRange: Boolean,
        etag: String?,
        receivedRanges: CopyOnWriteArrayList<String>,
    ): LocalRangeHttpServer =
        LocalRangeHttpServer(
            payload = payload,
            supportRange = supportRange,
            etag = etag,
            receivedRanges = receivedRanges,
        )
}
