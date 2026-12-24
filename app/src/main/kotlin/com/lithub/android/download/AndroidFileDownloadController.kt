package com.lithub.android.download

import android.content.Context
import com.lithub.android.core.data.download.DownloadFileNameSanitizer
import com.lithub.android.core.data.download.DownloadProgressSnapshot
import com.lithub.android.core.data.download.FileDownloadController
import com.lithub.android.core.data.download.MultiThreadDownloadEngine
import com.lithub.android.core.database.DownloadDao
import com.lithub.android.core.database.DownloadTaskEntity
import com.lithub.android.core.model.DownloadConflictStrategy
import com.lithub.android.core.model.DownloadDigestParser
import com.lithub.android.core.model.DownloadEnqueueResult
import com.lithub.android.core.model.DownloadStatus
import com.lithub.android.core.model.DownloadTask
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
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
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidFileDownloadController
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val downloadDao: DownloadDao,
    okHttpClient: OkHttpClient,
    private val exporter: DownloadStorageExporter,
    private val notificationManager: DownloadNotificationManager,
) : FileDownloadController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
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

    override fun observeDownloads(): Flow<List<DownloadTask>> = combine(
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
            return DownloadEnqueueResult.Failed("Download URL is unavailable.")
        }
        val trimmedUrl =
            validateHttpsDownloadUrl(rawUrl)
                ?: return DownloadEnqueueResult.Failed("Only HTTPS download URLs are supported.")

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
        val stagingDir = File(context.filesDir, STAGING_DIR_NAME).apply { mkdirs() }
        val partFile = File(stagingDir, "$taskId.part")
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

    private suspend fun runDownloadJob(taskId: String, control: TaskControl, initialRunningTask: DownloadTask) {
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
                Timber.w(error, "Download failed for task %s", taskId)
                clearLiveProgress(taskId)
                activeTasks.remove(taskId)
                control.mutex.withLock {
                    if (control.job === currentJob) {
                        control.job = null
                    }
                    control.pendingCommand = PendingCommand.NONE
                }
                val message = error.message?.takeIf { it.isNotBlank() } ?: error::class.java.simpleName
                val now = System.currentTimeMillis()
                downloadDao.updateTaskStatus(taskId, DownloadStatus.FAILED.name, message, now)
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
            runCatching { File(entity.partFilePath).delete() }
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
        }.onFailure { error ->
            Timber.e(error, "Could not start FileDownloadService; running in-process fallback")
            notificationManager.notifyTask(task)
            startExecutionFromService(task.id)
        }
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

    private fun findAnotherActiveTask(excludingTaskId: String): DownloadTask? = activeTasks.values.firstOrNull {
        it.id != excludingTaskId && it.isActive
    }

    private fun clearLiveProgress(taskId: String) {
        liveProgress.update { it - taskId }
    }

    private fun DownloadTaskEntity.toModel(snapshot: DownloadProgressSnapshot?): DownloadTask {
        val parsedStatus =
            runCatching { DownloadStatus.valueOf(status) }
                .getOrDefault(DownloadStatus.FAILED)
        return DownloadTask(
            id = id,
            url = url,
            resolvedUrl = resolvedUrl,
            fileName = fileName,
            totalBytes = snapshot?.totalBytes ?: totalBytes,
            downloadedBytes = snapshot?.downloadedBytes ?: downloadedBytes,
            speedBytesPerSec = snapshot?.speedBytesPerSec ?: 0L,
            threadCount = snapshot?.threadCount ?: threadCount,
            supportsRange = snapshot?.supportsRange ?: supportsRange,
            expectedSha256 = expectedSha256,
            status = parsedStatus,
            errorMessage = errorMessage,
            savedUri = savedUri,
            notificationId = notificationId,
            createdAtMs = createdAtMs,
            updatedAtMs = updatedAtMs,
        )
    }

    companion object {
        private const val STAGING_DIR_NAME = "downloads_staging"

        internal fun validateHttpsDownloadUrl(rawUrl: String): String? {
            val trimmed = rawUrl.trim()
            if (trimmed.isBlank()) return null
            val parsed = trimmed.toHttpUrlOrNull() ?: return null
            if (!parsed.isHttps) return null
            return trimmed
        }
    }
}
