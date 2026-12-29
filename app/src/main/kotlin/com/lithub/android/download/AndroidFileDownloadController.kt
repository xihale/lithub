package com.lithub.android.download

import android.content.Context
import com.lithub.android.R
import com.lithub.android.core.data.download.ChecksumMismatchException
import com.lithub.android.core.data.download.DownloadFileNameSanitizer
import com.lithub.android.core.data.download.DownloadProgressSnapshot
import com.lithub.android.core.data.download.FileDownloadController
import com.lithub.android.core.data.download.MultiThreadDownloadEngine
import com.lithub.android.core.database.DownloadDao
import com.lithub.android.core.database.DownloadTaskEntity
import com.lithub.android.core.model.DownloadConflictStrategy
import com.lithub.android.core.model.DownloadDigestParser
import com.lithub.android.core.model.DownloadEnqueueResult
import com.lithub.android.core.model.DownloadErrorReason
import com.lithub.android.core.model.DownloadStatus
import com.lithub.android.core.model.DownloadTask
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import timber.log.Timber
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import javax.net.ssl.SSLException

@Singleton
class AndroidFileDownloadController
    internal constructor(
        private val context: Context,
        private val downloadDao: DownloadDao,
        okHttpClient: OkHttpClient,
        private val exporter: DownloadStorageExporter,
        private val notificationManager: DownloadNotificationManager,
        private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ) : FileDownloadController {
        @Inject
        constructor(
            @ApplicationContext context: Context,
            downloadDao: DownloadDao,
            okHttpClient: OkHttpClient,
            exporter: DownloadStorageExporter,
            notificationManager: DownloadNotificationManager,
        ) : this(
            context = context,
            downloadDao = downloadDao,
            okHttpClient = okHttpClient,
            exporter = exporter,
            notificationManager = notificationManager,
            ioDispatcher = Dispatchers.IO,
        )

        private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
        private val downloadOkHttpClient: OkHttpClient by lazy {
            MultiThreadDownloadEngine.createDownloadOkHttpClient(okHttpClient)
        }
        private val engine: MultiThreadDownloadEngine by lazy {
            MultiThreadDownloadEngine(
                okHttpClient = downloadOkHttpClient,
                downloadDao = downloadDao,
                exporter = exporter,
            )
        }

        private enum class PendingCommand {
            NONE,
            PAUSE,
            CANCEL,
        }

        private class TaskControl {
            val mutex = Mutex()
            var job: Job? = null
            var pendingCommand: PendingCommand = PendingCommand.NONE
        }

        private val taskControls = ConcurrentHashMap<String, TaskControl>()
        private val activeTasks = ConcurrentHashMap<String, DownloadTask>()
        private val liveProgress = MutableStateFlow<Map<String, DownloadProgressSnapshot>>(emptyMap())
        private val recoveryReady = CompletableDeferred<Unit>()

        @Volatile
        private var onTaskNotificationUpdated: ((DownloadTask, DownloadTask?) -> Unit)? = null

        @Volatile
        private var onAllActiveFinished: ((Boolean) -> Unit)? = null

        init {
            recoverInterruptedTasks()
        }

        private fun controlFor(taskId: String): TaskControl = taskControls.computeIfAbsent(taskId) { TaskControl() }

        internal fun bindServiceCallbacks(
            onTaskNotificationUpdated: (DownloadTask, DownloadTask?) -> Unit,
            onAllActiveFinished: (Boolean) -> Unit,
        ) {
            this.onTaskNotificationUpdated = onTaskNotificationUpdated
            this.onAllActiveFinished = onAllActiveFinished
        }

        internal fun unbindServiceCallbacks() {
            this.onTaskNotificationUpdated = null
            this.onAllActiveFinished = null
        }

        internal fun hasActiveJobs(): Boolean = activeTasks.isNotEmpty()

        override fun observeDownloads(): Flow<List<DownloadTask>> =
            combine(
                downloadDao.observeAllTasks(),
                liveProgress,
            ) { entities, progressMap ->
                entities.map { entity ->
                    val snapshot = progressMap[entity.id]
                    entity.toModel(snapshot)
                }
            }

        override suspend fun enqueue(
            url: String,
            fileName: String,
            expectedSizeBytes: Long,
            expectedSha256: String?,
            conflictStrategy: DownloadConflictStrategy,
        ): DownloadEnqueueResult {
            recoveryReady.await()

            val rawUrl = url.trim()
            if (rawUrl.isBlank()) {
                return DownloadEnqueueResult.Failed(
                    message = context.getString(R.string.download_error_url_unavailable),
                    reason = DownloadErrorReason.INSECURE_URL,
                )
            }
            val trimmedUrl =
                validateHttpsDownloadUrl(rawUrl)
                    ?: return DownloadEnqueueResult.Failed(
                        message = context.getString(R.string.download_error_https_only),
                        reason = DownloadErrorReason.INSECURE_URL,
                    )

            val normalizedSha256 = DownloadDigestParser.normalizeSha256(expectedSha256)
            val sanitizedName = DownloadFileNameSanitizer.sanitize(fileName)

            val existing = downloadDao.findReusableTaskByUrl(trimmedUrl)
            if (existing != null) {
                val existingStatus =
                    runCatching { DownloadStatus.valueOf(existing.status) }
                        .getOrDefault(DownloadStatus.FAILED)
                if (existingStatus == DownloadStatus.RUNNING || existingStatus == DownloadStatus.QUEUED) {
                    val control = controlFor(existing.id)
                    val isAlreadyRunning =
                        control.mutex.withLock {
                            control.job?.isActive == true
                        }
                    if (isAlreadyRunning) {
                        return DownloadEnqueueResult.AlreadyRunning(existing.toModel(liveProgress.value[existing.id]))
                    }
                }
                resumeAndWait(existing.id)
                return DownloadEnqueueResult.Resumed(
                    existing.copy(status = DownloadStatus.QUEUED.name).toModel(null),
                )
            }

            if (conflictStrategy == DownloadConflictStrategy.ASK) {
                val conflict =
                    exporter.inspectExistingFile(
                        fileName = sanitizedName,
                        expectedSha256 = normalizedSha256,
                    )
                if (conflict != null) {
                    return DownloadEnqueueResult.Conflict(conflict)
                }
            }

            val taskId = UUID.randomUUID().toString()
            val partFile =
                withContext(ioDispatcher) {
                    val stagingDir = File(context.filesDir, STAGING_DIR_NAME).apply { mkdirs() }
                    File(stagingDir, "$taskId.part")
                }
            val now = System.currentTimeMillis()
            val notificationId =
                DownloadNotificationManager.NOTIFICATION_ID_BASE +
                    ((taskId.hashCode() and 0x7FFFFFFF) % DownloadNotificationManager.NOTIFICATION_ID_RANGE)

            val entity =
                DownloadTaskEntity(
                    id = taskId,
                    url = trimmedUrl,
                    resolvedUrl = null,
                    fileName = sanitizedName,
                    partFilePath = partFile.absolutePath,
                    savedUri = null,
                    mimeType = null,
                    etag = null,
                    lastModified = null,
                    totalBytes = expectedSizeBytes,
                    downloadedBytes = 0L,
                    threadCount = 1,
                    supportsRange = false,
                    expectedSha256 = normalizedSha256,
                    overwriteExisting = conflictStrategy == DownloadConflictStrategy.OVERWRITE,
                    status = DownloadStatus.QUEUED.name,
                    errorMessage = null,
                    notificationId = notificationId,
                    createdAtMs = now,
                    updatedAtMs = now,
                )
            val control = controlFor(taskId)
            val model =
                control.mutex.withLock {
                    control.pendingCommand = PendingCommand.NONE
                    downloadDao.upsertTask(entity)
                    entity.toModel(null)
                }
            startForegroundServiceFor(model)
            return DownloadEnqueueResult.Started(model)
        }

        override fun pause(taskId: String) {
            scope.launch {
                pauseAndWait(taskId)
            }
        }

        internal suspend fun pauseAndWait(taskId: String) {
            recoveryReady.await()
            val control = controlFor(taskId)
            var runningJob: Job? = null
            control.mutex.withLock {
                val currentJob = control.job
                if (currentJob != null && currentJob.isActive) {
                    control.pendingCommand = PendingCommand.PAUSE
                    runningJob = currentJob
                    currentJob.cancel()
                } else {
                    // Record PAUSE so a pending FileDownloadService start does not drop it.
                    control.pendingCommand = PendingCommand.PAUSE
                    activeTasks.remove(taskId)
                    val entity = downloadDao.getTask(taskId)
                    if (entity != null) {
                        val status =
                            runCatching { DownloadStatus.valueOf(entity.status) }
                                .getOrDefault(DownloadStatus.FAILED)
                        if (status == DownloadStatus.QUEUED || status == DownloadStatus.RUNNING) {
                            val now = System.currentTimeMillis()
                            downloadDao.updateTaskStatus(taskId, DownloadStatus.PAUSED.name, null, now)
                            clearLiveProgress(taskId)
                            val pausedTask =
                                entity
                                    .copy(
                                        status = DownloadStatus.PAUSED.name,
                                        errorMessage = null,
                                        updatedAtMs = now,
                                    ).toModel(null)
                            dispatchNotificationUpdate(pausedTask)
                        }
                    }
                }
            }
            runningJob?.join()
        }

        override fun resume(taskId: String) {
            scope.launch {
                resumeAndWait(taskId)
            }
        }

        internal suspend fun resumeAndWait(taskId: String) {
            recoveryReady.await()
            val control = controlFor(taskId)
            val queuedTask =
                control.mutex.withLock {
                    if (control.job?.isActive == true) return
                    val entity = downloadDao.getTask(taskId) ?: return
                    control.pendingCommand = PendingCommand.NONE
                    val now = System.currentTimeMillis()
                    downloadDao.updateTaskStatus(taskId, DownloadStatus.QUEUED.name, null, now)
                    entity
                        .copy(
                            status = DownloadStatus.QUEUED.name,
                            errorMessage = null,
                            updatedAtMs = now,
                        ).toModel(null)
                }
            startForegroundServiceFor(queuedTask)
        }

        override fun retry(taskId: String) {
            resume(taskId)
        }

        internal suspend fun retryAndWait(taskId: String) {
            resumeAndWait(taskId)
        }

        override fun cancel(taskId: String) {
            scope.launch {
                cancelAndWait(taskId)
            }
        }

        internal suspend fun cancelAndWait(taskId: String) {
            recoveryReady.await()
            val control = controlFor(taskId)
            var runningJob: Job? = null
            control.mutex.withLock {
                val currentJob = control.job
                if (currentJob != null && currentJob.isActive) {
                    control.pendingCommand = PendingCommand.CANCEL
                    runningJob = currentJob
                    currentJob.cancel()
                } else {
                    // Record CANCEL so a pending FileDownloadService start does not drop it.
                    control.pendingCommand = PendingCommand.CANCEL
                    activeTasks.remove(taskId)
                    cleanupCancelledTask(taskId)
                }
            }
            runningJob?.join()
        }

        internal fun pauseAllActive() {
            val ids = activeTasks.keys.toList()
            ids.forEach { pause(it) }
        }

        internal fun startExecutionFromService(taskId: String) {
            scope.launch {
                recoveryReady.await()
                val control = controlFor(taskId)
                control.mutex.withLock {
                    if (control.job?.isActive == true) return@withLock

                    when (control.pendingCommand) {
                        PendingCommand.CANCEL -> {
                            control.pendingCommand = PendingCommand.NONE
                            activeTasks.remove(taskId)
                            cleanupCancelledTask(taskId)
                            if (activeTasks.isEmpty()) {
                                onAllActiveFinished?.invoke(true)
                            }
                            return@withLock
                        }
                        PendingCommand.PAUSE -> {
                            control.pendingCommand = PendingCommand.NONE
                            activeTasks.remove(taskId)
                            val current = downloadDao.getTask(taskId)
                            if (current != null &&
                                (
                                    current.status == DownloadStatus.QUEUED.name ||
                                        current.status == DownloadStatus.RUNNING.name
                                )
                            ) {
                                val now = System.currentTimeMillis()
                                downloadDao.updateTaskStatus(taskId, DownloadStatus.PAUSED.name, null, now)
                                clearLiveProgress(taskId)
                                dispatchNotificationUpdate(
                                    current
                                        .copy(
                                            status = DownloadStatus.PAUSED.name,
                                            errorMessage = null,
                                            updatedAtMs = now,
                                        ).toModel(null),
                                )
                            } else if (activeTasks.isEmpty()) {
                                onAllActiveFinished?.invoke(false)
                            }
                            return@withLock
                        }
                        PendingCommand.NONE -> Unit
                    }

                    val initial = downloadDao.getTask(taskId)
                    if (initial == null ||
                        (initial.status != DownloadStatus.QUEUED.name && initial.status != DownloadStatus.RUNNING.name)
                    ) {
                        if (activeTasks.isEmpty()) {
                            onAllActiveFinished?.invoke(initial == null)
                        }
                        return@withLock
                    }

                    val runningTask = initial.copy(status = DownloadStatus.RUNNING.name).toModel(null)
                    activeTasks[taskId] = runningTask
                    val job =
                        scope.launch(start = CoroutineStart.LAZY) {
                            runDownloadJob(taskId = taskId, control = control, initialRunningTask = runningTask)
                        }
                    control.job = job
                    job.start()
                }
            }
        }

        private suspend fun runDownloadJob(
            taskId: String,
            control: TaskControl,
            initialRunningTask: DownloadTask,
        ) {
            val currentJob = currentCoroutineContext()[Job]
            var latestTask = initialRunningTask
            dispatchNotificationUpdate(latestTask)

            try {
                val completedEntity =
                    engine.download(taskId) { snapshot ->
                        if (!activeTasks.containsKey(taskId)) return@download
                        liveProgress.update { it + (taskId to snapshot) }
                        val updatedTask =
                            latestTask.copy(
                                totalBytes = snapshot.totalBytes,
                                downloadedBytes = snapshot.downloadedBytes,
                                speedBytesPerSec = snapshot.speedBytesPerSec,
                                threadCount = snapshot.threadCount,
                                supportsRange = snapshot.supportsRange,
                                status = DownloadStatus.RUNNING,
                                updatedAtMs = System.currentTimeMillis(),
                            )
                        latestTask = updatedTask
                        activeTasks[taskId] = updatedTask
                        dispatchNotificationUpdate(updatedTask)
                    }
                withContext(NonCancellable) {
                    clearLiveProgress(taskId)
                    activeTasks.remove(taskId)
                    control.mutex.withLock {
                        if (control.job === currentJob) {
                            control.job = null
                        }
                        control.pendingCommand = PendingCommand.NONE
                    }
                    dispatchNotificationUpdate(completedEntity.toModel(null))
                }
            } catch (_: CancellationException) {
                withContext(NonCancellable) {
                    clearLiveProgress(taskId)
                    activeTasks.remove(taskId)
                    val command =
                        control.mutex.withLock {
                            if (control.job === currentJob) {
                                control.job = null
                            }
                            val cmd = control.pendingCommand
                            control.pendingCommand = PendingCommand.NONE
                            cmd
                        }
                    when (command) {
                        PendingCommand.CANCEL -> {
                            cleanupCancelledTask(taskId)
                        }
                        PendingCommand.PAUSE, PendingCommand.NONE -> {
                            val current = downloadDao.getTask(taskId)
                            if (current != null &&
                                (command == PendingCommand.PAUSE || current.status == DownloadStatus.RUNNING.name)
                            ) {
                                val now = System.currentTimeMillis()
                                downloadDao.updateTaskStatus(taskId, DownloadStatus.PAUSED.name, null, now)
                                val paused =
                                    current
                                        .copy(
                                            status = DownloadStatus.PAUSED.name,
                                            errorMessage = null,
                                            updatedAtMs = now,
                                        ).toModel(null)
                                dispatchNotificationUpdate(paused)
                            }
                        }
                    }
                }
            } catch (error: Throwable) {
                withContext(NonCancellable) {
                    val reason = classifyDownloadError(error)
                    Timber.w(error, "Download failed for task %s (reason=%s)", taskId, reason)
                    clearLiveProgress(taskId)
                    activeTasks.remove(taskId)
                    control.mutex.withLock {
                        if (control.job === currentJob) {
                            control.job = null
                        }
                        control.pendingCommand = PendingCommand.NONE
                    }
                    val now = System.currentTimeMillis()
                    downloadDao.updateTaskStatus(taskId, DownloadStatus.FAILED.name, reason.name, now)
                    val failed = downloadDao.getTask(taskId)?.toModel(null)
                    if (failed != null) {
                        dispatchNotificationUpdate(failed)
                    }
                }
            }
        }

        private suspend fun cleanupCancelledTask(taskId: String) {
            clearLiveProgress(taskId)
            val entity = downloadDao.getTask(taskId)
            if (entity != null) {
                runCatching { File(entity.partFilePath).delete() }.fold(onSuccess = {}, onFailure = {})
                downloadDao.deleteTask(taskId)
                val cancelledModel = entity.copy(status = DownloadStatus.CANCELLED.name).toModel(null)
                dispatchNotificationUpdate(cancelledModel)
            }
        }

        private fun recoverInterruptedTasks() {
            scope.launch {
                try {
                    val stale =
                        downloadDao.getTasksByStatuses(
                            listOf(DownloadStatus.RUNNING.name, DownloadStatus.QUEUED.name),
                        )
                    val now = System.currentTimeMillis()
                    stale.forEach { entity ->
                        downloadDao.updateTaskStatus(entity.id, DownloadStatus.PAUSED.name, null, now)
                        val paused =
                            entity
                                .copy(
                                    status = DownloadStatus.PAUSED.name,
                                    errorMessage = null,
                                    updatedAtMs = now,
                                ).toModel(null)
                        notificationManager.notifyTask(paused)
                    }
                } catch (error: Throwable) {
                    Timber.w(error, "Failed to recover interrupted downloads")
                } finally {
                    recoveryReady.complete(Unit)
                }
            }
        }

        private fun startForegroundServiceFor(task: DownloadTask) {
            runCatching {
                FileDownloadService.startForTask(
                    context = context,
                    taskId = task.id,
                    fileName = task.fileName,
                    notificationId = task.notificationId,
                )
            }.fold(
                onSuccess = {},
                onFailure = { error ->
                    Timber.e(error, "Could not start FileDownloadService; running in-process fallback")
                    notificationManager.notifyTask(task)
                    startExecutionFromService(task.id)
                },
            )
        }

        private fun dispatchNotificationUpdate(task: DownloadTask) {
            val nextActive = findAnotherActiveTask(excludingTaskId = task.id)
            val callback = onTaskNotificationUpdated
            if (callback != null) {
                callback(task, nextActive)
            } else {
                notificationManager.notifyTask(task)
            }
            if (!task.isActive && activeTasks.isEmpty() && nextActive == null) {
                onAllActiveFinished?.invoke(task.status == DownloadStatus.CANCELLED)
            }
        }

        private fun findAnotherActiveTask(excludingTaskId: String): DownloadTask? =
            activeTasks.values.firstOrNull {
                it.id != excludingTaskId && it.isActive
            }

        private fun clearLiveProgress(taskId: String) {
            liveProgress.update { it - taskId }
        }

        private fun DownloadTaskEntity.toModel(snapshot: DownloadProgressSnapshot?): DownloadTask =
            toDownloadTask(this, snapshot)

        companion object {
            private const val STAGING_DIR_NAME = "downloads_staging"
            private const val MAX_CAUSE_DEPTH = 6
            private val HTTP_STATUS_REGEX = Regex("""(?i)\bHTTP\s+\d{3}\b""")
            private val CHECKSUM_MARKERS = listOf("SHA-256", "checksum")
            private val STORAGE_MARKERS =
                listOf(
                    "MediaStore",
                    "ENOSPC",
                    "No space left",
                    "Read-only file system",
                    "Permission denied",
                )
            private val INSECURE_URL_MARKERS = listOf("Only HTTPS", "non-HTTPS", "Invalid download URL")
            private val TRUNCATED_STREAM_MARKERS = listOf("Truncated chunk", "Truncated stream")

            internal fun toDownloadTask(
                entity: DownloadTaskEntity,
                snapshot: DownloadProgressSnapshot? = null,
            ): DownloadTask {
                val parsedStatus =
                    runCatching { DownloadStatus.valueOf(entity.status) }
                        .getOrDefault(DownloadStatus.FAILED)
                val parsedErrorReason =
                    if (parsedStatus == DownloadStatus.FAILED) {
                        DownloadErrorReason.fromStorageValue(entity.errorMessage) ?: DownloadErrorReason.UNKNOWN
                    } else {
                        null
                    }
                return DownloadTask(
                    id = entity.id,
                    url = entity.url,
                    resolvedUrl = entity.resolvedUrl,
                    fileName = entity.fileName,
                    totalBytes = snapshot?.totalBytes ?: entity.totalBytes,
                    downloadedBytes = snapshot?.downloadedBytes ?: entity.downloadedBytes,
                    speedBytesPerSec = snapshot?.speedBytesPerSec ?: 0L,
                    threadCount = snapshot?.threadCount ?: entity.threadCount,
                    supportsRange = snapshot?.supportsRange ?: entity.supportsRange,
                    expectedSha256 = entity.expectedSha256,
                    status = parsedStatus,
                    errorReason = parsedErrorReason,
                    errorMessage = null,
                    savedUri = entity.savedUri,
                    notificationId = entity.notificationId,
                    createdAtMs = entity.createdAtMs,
                    updatedAtMs = entity.updatedAtMs,
                )
            }

            internal fun classifyDownloadError(error: Throwable): DownloadErrorReason {
                val chain =
                    buildList {
                        var current: Throwable? = error
                        var depth = 0
                        while (current != null && depth < MAX_CAUSE_DEPTH) {
                            add(current)
                            current = current.cause
                            depth++
                        }
                    }
                val typeReason = classifyByExceptionType(chain)
                val messageReason =
                    chain
                        .mapNotNull { it.message?.trim()?.takeIf { msg -> msg.isNotEmpty() } }
                        .firstNotNullOfOrNull(::classifyByErrorMessage)
                return typeReason
                    ?: messageReason
                    ?: if (chain.any { it is IOException }) {
                        DownloadErrorReason.NETWORK_UNAVAILABLE
                    } else {
                        DownloadErrorReason.UNKNOWN
                    }
            }

            private fun classifyByExceptionType(chain: List<Throwable>): DownloadErrorReason? =
                when {
                    chain.any { it is ChecksumMismatchException } -> DownloadErrorReason.CHECKSUM_MISMATCH
                    chain.any {
                        it is DownloadStorageException ||
                            it is FileNotFoundException ||
                            it is SecurityException
                    } -> DownloadErrorReason.STORAGE_ERROR
                    chain.any { it is SocketTimeoutException || it is InterruptedIOException } ->
                        DownloadErrorReason.TIMEOUT
                    chain.any {
                        it is UnknownHostException ||
                            it is ConnectException ||
                            it is NoRouteToHostException ||
                            it is SSLException
                    } -> DownloadErrorReason.NETWORK_UNAVAILABLE
                    else -> null
                }

            private fun classifyByErrorMessage(msg: String): DownloadErrorReason? =
                when {
                    CHECKSUM_MARKERS.any { msg.contains(it, ignoreCase = true) } ->
                        DownloadErrorReason.CHECKSUM_MISMATCH
                    STORAGE_MARKERS.any { msg.contains(it, ignoreCase = true) } ->
                        DownloadErrorReason.STORAGE_ERROR
                    INSECURE_URL_MARKERS.any { msg.contains(it, ignoreCase = true) } ->
                        DownloadErrorReason.INSECURE_URL
                    HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                        msg.contains("Range Not Satisfiable", ignoreCase = true) ->
                        DownloadErrorReason.SERVER_ERROR
                    TRUNCATED_STREAM_MARKERS.any { msg.contains(it, ignoreCase = true) } ->
                        DownloadErrorReason.NETWORK_UNAVAILABLE
                    else -> null
                }

            internal fun validateHttpsDownloadUrl(rawUrl: String): String? {
                val trimmed = rawUrl.trim()
                if (trimmed.isBlank()) return null
                val parsed = trimmed.toHttpUrlOrNull() ?: return null
                if (!parsed.isHttps) return null
                return trimmed
            }
        }
    }
