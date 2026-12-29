package com.lithub.android.download

import android.app.Application
import android.content.ComponentName
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import com.lithub.android.core.database.DownloadChunkEntity
import com.lithub.android.core.database.DownloadDao
import com.lithub.android.core.database.DownloadTaskEntity
import com.lithub.android.core.model.DownloadConflictStrategy
import com.lithub.android.core.model.DownloadEnqueueResult
import com.lithub.android.core.model.DownloadErrorReason
import com.lithub.android.core.model.DownloadStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class AndroidFileDownloadControllerEnqueueTest {
    private val mainExecutor =
        Executors.newSingleThreadExecutor { runnable -> Thread(runnable, MAIN_THREAD_NAME) }
    private val ioExecutor =
        Executors.newSingleThreadExecutor { runnable -> Thread(runnable, IO_THREAD_NAME) }
    private val mainDispatcher = mainExecutor.asCoroutineDispatcher()
    private val ioDispatcher = ioExecutor.asCoroutineDispatcher()

    private lateinit var tempFilesDir: File

    @Before
    fun setUp() {
        tempFilesDir = Files.createTempDirectory("lithub-download-enqueue-test").toFile()
    }

    @After
    fun tearDown() {
        mainDispatcher.close()
        ioDispatcher.close()
        tempFilesDir.deleteRecursively()
    }

    @Test
    fun `enqueue called from main thread performs staging directory creation on IO dispatcher`() =
        runBlocking {
            val filesDirThreads = CopyOnWriteArrayList<String>()
            val startedIntents = CopyOnWriteArrayList<Intent>()
            val context =
                RecordingDownloadContext(
                    base = ApplicationProvider.getApplicationContext(),
                    filesDirOverride = tempFilesDir,
                    onFilesDirAccess = { filesDirThreads += Thread.currentThread().name },
                    onStartService = { startedIntents += it },
                )
            val dao = FakeDownloadDao()
            val controller =
                AndroidFileDownloadController(
                    context = context,
                    downloadDao = dao,
                    okHttpClient = OkHttpClient(),
                    exporter = DownloadStorageExporter(context),
                    notificationManager = DownloadNotificationManager(context),
                    ioDispatcher = ioDispatcher,
                )

            val result =
                withContext(mainDispatcher) {
                    assertTrue(Thread.currentThread().name.startsWith(MAIN_THREAD_NAME))
                    controller.enqueue(
                        url = "https://github.com/owner/repo/releases/download/v1.0/app.apk",
                        fileName = "app.apk",
                        expectedSizeBytes = 2048L,
                        conflictStrategy = DownloadConflictStrategy.KEEP_BOTH,
                    )
                }

            assertTrue(result is DownloadEnqueueResult.Started)
            assertTrue("Expected filesDir to be accessed", filesDirThreads.isNotEmpty())
            assertTrue(
                "Expected filesDir and staging mkdirs to run on $IO_THREAD_NAME, got $filesDirThreads",
                filesDirThreads.all { it.startsWith(IO_THREAD_NAME) },
            )
            assertFalse(
                "Staging disk I/O must never run on $MAIN_THREAD_NAME",
                filesDirThreads.any { it.startsWith(MAIN_THREAD_NAME) },
            )
            assertTrue(File(tempFilesDir, "downloads_staging").isDirectory)
            assertEquals(1, startedIntents.size)
        }

    @Test
    fun `enqueue preserves Failed, Resumed, AlreadyRunning, and Conflict outcomes`() =
        runBlocking {
            val baseContext = ApplicationProvider.getApplicationContext<Context>()
            val context =
                RecordingDownloadContext(
                    base = baseContext,
                    filesDirOverride = tempFilesDir,
                    onFilesDirAccess = {},
                    onStartService = {},
                )
            val dao = FakeDownloadDao()
            val controller =
                AndroidFileDownloadController(
                    context = context,
                    downloadDao = dao,
                    okHttpClient = OkHttpClient(),
                    exporter = DownloadStorageExporter(context),
                    notificationManager = DownloadNotificationManager(context),
                    ioDispatcher = ioDispatcher,
                )

            // 1. Failed (blank URL)
            val blankResult =
                withContext(mainDispatcher) {
                    controller.enqueue(url = "   ", fileName = "app.apk")
                }
            assertTrue(blankResult is DownloadEnqueueResult.Failed)
            assertEquals(
                DownloadErrorReason.INSECURE_URL,
                (blankResult as DownloadEnqueueResult.Failed).reason,
            )

            // 2. Failed (non-HTTPS URL)
            val insecureResult =
                withContext(mainDispatcher) {
                    controller.enqueue(url = "http://example.com/app.apk", fileName = "app.apk")
                }
            assertTrue(insecureResult is DownloadEnqueueResult.Failed)
            assertEquals(
                DownloadErrorReason.INSECURE_URL,
                (insecureResult as DownloadEnqueueResult.Failed).reason,
            )

            // 3. Resumed (existing PAUSED task with same URL)
            val pausedEntity =
                DownloadTaskEntity(
                    id = "paused-task",
                    url = "https://github.com/owner/repo/releases/download/v1.0/paused.apk",
                    resolvedUrl = null,
                    fileName = "paused.apk",
                    partFilePath = File(tempFilesDir, "paused.part").absolutePath,
                    savedUri = null,
                    mimeType = null,
                    etag = null,
                    lastModified = null,
                    totalBytes = 1024L,
                    downloadedBytes = 256L,
                    threadCount = 1,
                    supportsRange = true,
                    status = DownloadStatus.PAUSED.name,
                    errorMessage = null,
                    notificationId = 5101,
                    createdAtMs = 1L,
                    updatedAtMs = 2L,
                )
            dao.upsertTask(pausedEntity)
            val resumedResult =
                withContext(mainDispatcher) {
                    controller.enqueue(
                        url = pausedEntity.url,
                        fileName = pausedEntity.fileName,
                    )
                }
            assertTrue(resumedResult is DownloadEnqueueResult.Resumed)
            assertEquals("paused-task", (resumedResult as DownloadEnqueueResult.Resumed).task.id)

            // 4. AlreadyRunning (active job for same URL)
            val jobEnteredEngine = CompletableDeferred<Unit>()
            val releaseEngine = CompletableDeferred<Unit>()
            dao.holdGetTaskForId(
                taskId = "paused-task",
                skipCount = 1,
                entered = jobEnteredEngine,
                release = releaseEngine,
            )
            controller.startExecutionFromService("paused-task")
            jobEnteredEngine.await()
            val alreadyRunningResult =
                withContext(mainDispatcher) {
                    controller.enqueue(
                        url = pausedEntity.url,
                        fileName = pausedEntity.fileName,
                    )
                }
            assertTrue(alreadyRunningResult is DownloadEnqueueResult.AlreadyRunning)
            assertEquals("paused-task", (alreadyRunningResult as DownloadEnqueueResult.AlreadyRunning).task.id)
            releaseEngine.complete(Unit)
            controller.cancelAndWait("paused-task")

            // 5. Conflict (existing file in MediaStore with ASK strategy)
            ShadowContentResolver.registerProviderInternal(
                MediaStore.AUTHORITY,
                SingleMatchMediaStoreProvider(fileName = "existing.apk", fileSizeBytes = 4096L),
            )
            val conflictResult =
                withContext(mainDispatcher) {
                    controller.enqueue(
                        url = "https://github.com/owner/repo/releases/download/v1.0/existing.apk",
                        fileName = "existing.apk",
                        conflictStrategy = DownloadConflictStrategy.ASK,
                    )
                }
            assertTrue(conflictResult is DownloadEnqueueResult.Conflict)
            assertEquals(
                "existing.apk",
                (conflictResult as DownloadEnqueueResult.Conflict).conflict.fileName,
            )
        }

    private class RecordingDownloadContext(
        base: Context,
        private val filesDirOverride: File,
        private val onFilesDirAccess: () -> Unit,
        private val onStartService: (Intent) -> Unit,
    ) : ContextWrapper(base) {
        override fun getFilesDir(): File {
            onFilesDirAccess()
            return filesDirOverride
        }

        override fun startForegroundService(service: Intent): ComponentName? {
            onStartService(service)
            return service.component
        }

        override fun startService(service: Intent): ComponentName? {
            onStartService(service)
            return service.component
        }
    }

    private class SingleMatchMediaStoreProvider(
        private val fileName: String,
        private val fileSizeBytes: Long,
    ) : ContentProvider() {
        override fun onCreate(): Boolean = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor {
            val cursor = MatrixCursor(arrayOf(MediaStore.Downloads._ID, MediaStore.Downloads.SIZE))
            if (selectionArgs?.firstOrNull() == fileName) {
                cursor.addRow(arrayOf(42L, fileSizeBytes))
            }
            return cursor
        }

        override fun getType(uri: Uri): String? = null

        override fun insert(
            uri: Uri,
            values: ContentValues?,
        ): Uri? = null

        override fun delete(
            uri: Uri,
            selection: String?,
            selectionArgs: Array<out String>?,
        ): Int = 0

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?,
        ): Int = 0
    }

    private class FakeDownloadDao : DownloadDao {
        private val tasks = MutableStateFlow<Map<String, DownloadTaskEntity>>(emptyMap())
        private val chunks = mutableMapOf<String, List<DownloadChunkEntity>>()

        @Volatile
        private var holdTaskId: String? = null

        @Volatile
        private var holdSkipRemaining: Int = 0

        @Volatile
        private var holdEntered: CompletableDeferred<Unit>? = null

        @Volatile
        private var holdRelease: CompletableDeferred<Unit>? = null

        fun holdGetTaskForId(
            taskId: String,
            skipCount: Int,
            entered: CompletableDeferred<Unit>,
            release: CompletableDeferred<Unit>,
        ) {
            holdTaskId = taskId
            holdSkipRemaining = skipCount
            holdEntered = entered
            holdRelease = release
        }

        override fun observeAllTasks(): Flow<List<DownloadTaskEntity>> =
            tasks.map { map -> map.values.sortedByDescending { it.createdAtMs } }

        override suspend fun getTask(taskId: String): DownloadTaskEntity? {
            if (taskId == holdTaskId) {
                if (holdSkipRemaining > 0) {
                    holdSkipRemaining -= 1
                } else {
                    val entered = holdEntered
                    val release = holdRelease
                    holdTaskId = null
                    entered?.complete(Unit)
                    release?.await()
                }
            }
            return tasks.value[taskId]
        }

        override suspend fun findReusableTaskByUrl(url: String): DownloadTaskEntity? =
            tasks.value.values
                .filter {
                    it.url == url &&
                        it.status in setOf("QUEUED", "RUNNING", "PAUSED", "FAILED")
                }.maxByOrNull { it.updatedAtMs }

        override suspend fun getTasksByStatuses(statuses: List<String>): List<DownloadTaskEntity> =
            tasks.value.values
                .filter { it.status in statuses }
                .sortedBy { it.createdAtMs }

        override suspend fun upsertTask(task: DownloadTaskEntity) {
            tasks.value = tasks.value + (task.id to task)
        }

        override suspend fun updateTaskProgress(
            taskId: String,
            downloadedBytes: Long,
            updatedAtMs: Long,
        ) {
            val current = tasks.value[taskId] ?: return
            tasks.value =
                tasks.value + (
                    taskId to
                        current.copy(
                            downloadedBytes = downloadedBytes,
                            updatedAtMs = updatedAtMs,
                        )
                )
        }

        override suspend fun updateTaskStatus(
            taskId: String,
            status: String,
            errorMessage: String?,
            updatedAtMs: Long,
        ) {
            val current = tasks.value[taskId] ?: return
            tasks.value =
                tasks.value + (
                    taskId to
                        current.copy(
                            status = status,
                            errorMessage = errorMessage,
                            updatedAtMs = updatedAtMs,
                        )
                )
        }

        override suspend fun markTaskCompleted(
            taskId: String,
            downloadedBytes: Long,
            totalBytes: Long,
            savedUri: String?,
            updatedAtMs: Long,
        ) {
            val current = tasks.value[taskId] ?: return
            tasks.value =
                tasks.value + (
                    taskId to
                        current.copy(
                            status = DownloadStatus.COMPLETED.name,
                            downloadedBytes = downloadedBytes,
                            totalBytes = totalBytes,
                            savedUri = savedUri,
                            errorMessage = null,
                            updatedAtMs = updatedAtMs,
                        )
                )
        }

        override suspend fun deleteTask(taskId: String) {
            tasks.value = tasks.value - taskId
            chunks.remove(taskId)
        }

        override suspend fun getChunks(taskId: String): List<DownloadChunkEntity> = chunks[taskId].orEmpty()

        override suspend fun upsertChunks(chunks: List<DownloadChunkEntity>) {
            val taskId = chunks.firstOrNull()?.taskId ?: return
            this.chunks[taskId] = chunks
        }

        override suspend fun updateChunkProgress(
            taskId: String,
            chunkIndex: Int,
            downloadedBytes: Long,
        ) {
            val existing = chunks[taskId].orEmpty()
            chunks[taskId] =
                existing.map { chunk ->
                    if (chunk.chunkIndex == chunkIndex) {
                        chunk.copy(downloadedBytes = downloadedBytes)
                    } else {
                        chunk
                    }
                }
        }

        override suspend fun deleteChunksForTask(taskId: String) {
            chunks.remove(taskId)
        }
    }

    companion object {
        private const val MAIN_THREAD_NAME = "test-main-thread"
        private const val IO_THREAD_NAME = "test-io-thread"
    }
}
