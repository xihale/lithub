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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import timber.log.Timber
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidFileDownloadController @Inject constructor(
    @ApplicationContext private val context: Context,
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

    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val pauseRequested = ConcurrentHashMap.newKeySet<String>()
    private val cancelRequested = ConcurrentHashMap.newKeySet<String>()
    private val liveProgress = MutableStateFlow<Map<String, DownloadProgressSnapshot>>(emptyMap())

    @Volatile
    private var onTaskNotificationUpdated: ((DownloadTask, DownloadTask?) -> Unit)? = null

    @Volatile
    private var onAllActiveFinished: ((Boolean) -> Unit)? = null

    init {
        recoverInterruptedTasks()
    }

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

    internal fun hasActiveJobs(): Boolean = activeJobs.isNotEmpty()

    override fun observeDownloads(): Flow<List<DownloadTask>> {
        return combine(
            downloadDao.observeAllTasks(),
            liveProgress,
        ) { entities, progressMap ->
            entities.map { entity ->
                val snapshot = progressMap[entity.id]
                entity.toModel(snapshot)
            }
        }
    }

    override suspend fun enqueue(
        url: String,
        fileName: String,
        expectedSizeBytes: Long,
        expectedSha256: String?,
        conflictStrategy: DownloadConflictStrategy,
    ): DownloadEnqueueResult {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isBlank() ||
            (!trimmedUrl.startsWith("https://", ignoreCase = true) &&
                !trimmedUrl.startsWith("http://", ignoreCase = true))
        ) {
            return DownloadEnqueueResult.Failed("Download URL is unavailable.")
        }

        val normalizedSha256 = DownloadDigestParser.normalizeSha256(expectedSha256)
        val sanitizedName = DownloadFileNameSanitizer.sanitize(fileName)

        val existing = downloadDao.findReusableTaskByUrl(trimmedUrl)
        if (existing != null) {
            val existingStatus = runCatching { DownloadStatus.valueOf(existing.status) }
                .getOrDefault(DownloadStatus.FAILED)
            if (existingStatus == DownloadStatus.RUNNING || existingStatus == DownloadStatus.QUEUED) {
                if (activeJobs.containsKey(existing.id)) {
                    return DownloadEnqueueResult.AlreadyRunning(existing.toModel(liveProgress.value[existing.id]))
                }
            }
            resume(existing.id)
            return DownloadEnqueueResult.Resumed(
                existing.copy(status = DownloadStatus.QUEUED.name).toModel(null),
            )
        }

        if (conflictStrategy == DownloadConflictStrategy.ASK) {
            val conflict = exporter.inspectExistingFile(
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
        val notificationId = DownloadNotificationManager.NOTIFICATION_ID_BASE +
            ((taskId.hashCode() and 0x7FFFFFFF) % 4000)

        val entity = DownloadTaskEntity(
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
        downloadDao.upsertTask(entity)

        val model = entity.toModel(null)
        startForegroundServiceFor(model)
        return DownloadEnqueueResult.Started(model)
    }

    override fun pause(taskId: String) {
        pauseRequested.add(taskId)
        val activeJob = activeJobs.remove(taskId)
        if (activeJob != null) {
            activeJob.cancel()
        } else {
            scope.launch {
                val entity = downloadDao.getTask(taskId) ?: return@launch
                val now = System.currentTimeMillis()
                downloadDao.updateTaskStatus(taskId, DownloadStatus.PAUSED.name, null, now)
                clearLiveProgress(taskId)
                val pausedTask = entity.copy(
                    status = DownloadStatus.PAUSED.name,
                    errorMessage = null,
                    updatedAtMs = now,
                ).toModel(null)
                dispatchNotificationUpdate(pausedTask)
            }
        }
    }

    override fun resume(taskId: String) {
        pauseRequested.remove(taskId)
        cancelRequested.remove(taskId)
        scope.launch {
            val entity = downloadDao.getTask(taskId) ?: return@launch
            if (activeJobs.containsKey(taskId)) return@launch
            val now = System.currentTimeMillis()
            downloadDao.updateTaskStatus(taskId, DownloadStatus.QUEUED.name, null, now)
            val queued = entity.copy(
                status = DownloadStatus.QUEUED.name,
                errorMessage = null,
                updatedAtMs = now,
            ).toModel(null)
            startForegroundServiceFor(queued)
        }
    }

    override fun retry(taskId: String) {
        resume(taskId)
    }

    override fun cancel(taskId: String) {
        cancelRequested.add(taskId)
        pauseRequested.remove(taskId)
        val activeJob = activeJobs.remove(taskId)
        if (activeJob != null) {
            activeJob.cancel()
        } else {
            scope.launch {
                cleanupCancelledTask(taskId)
            }
        }
    }

    internal fun pauseAllActive() {
        val ids = activeJobs.keys.toList()
        ids.forEach { pause(it) }
    }

    internal fun startExecutionFromService(taskId: String) {
        if (activeJobs.containsKey(taskId)) return
        pauseRequested.remove(taskId)
        cancelRequested.remove(taskId)

        val job = scope.launch {
            val initial = downloadDao.getTask(taskId) ?: return@launch
            dispatchNotificationUpdate(initial.copy(status = DownloadStatus.RUNNING.name).toModel(null))

            try {
                val completedEntity = engine.download(taskId) { snapshot ->
                    if (!activeJobs.containsKey(taskId)) return@download
                    liveProgress.update { it + (taskId to snapshot) }
                    scope.launch {
                        if (!activeJobs.containsKey(taskId)) return@launch
                        val current = downloadDao.getTask(taskId) ?: return@launch
                        if (current.status == DownloadStatus.RUNNING.name) {
                            dispatchNotificationUpdate(current.toModel(snapshot))
                        }
                    }
                }
                clearLiveProgress(taskId)
                activeJobs.remove(taskId)
                dispatchNotificationUpdate(completedEntity.toModel(null))
            } catch (_: CancellationException) {
                clearLiveProgress(taskId)
                activeJobs.remove(taskId)
                when {
                    cancelRequested.remove(taskId) -> {
                        cleanupCancelledTask(taskId)
                    }
                    pauseRequested.remove(taskId) -> {
                        val current = downloadDao.getTask(taskId)
                        if (current != null) {
                            val now = System.currentTimeMillis()
                            downloadDao.updateTaskStatus(taskId, DownloadStatus.PAUSED.name, null, now)
                            val paused = current.copy(
                                status = DownloadStatus.PAUSED.name,
                                errorMessage = null,
                                updatedAtMs = now,
                            ).toModel(null)
                            dispatchNotificationUpdate(paused)
                        }
                    }
                    else -> {
                        val current = downloadDao.getTask(taskId)
                        if (current != null && current.status == DownloadStatus.RUNNING.name) {
                            val now = System.currentTimeMillis()
                            downloadDao.updateTaskStatus(taskId, DownloadStatus.PAUSED.name, null, now)
                            dispatchNotificationUpdate(
                                current.copy(status = DownloadStatus.PAUSED.name, updatedAtMs = now).toModel(null),
                            )
                        }
                    }
                }
            } catch (error: Throwable) {
                Timber.w(error, "Download failed for task %s", taskId)
                clearLiveProgress(taskId)
                activeJobs.remove(taskId)
                val message = error.message?.takeIf { it.isNotBlank() } ?: error::class.java.simpleName
                val now = System.currentTimeMillis()
                downloadDao.updateTaskStatus(taskId, DownloadStatus.FAILED.name, message, now)
                val failed = downloadDao.getTask(taskId)?.toModel(null)
                if (failed != null) {
                    dispatchNotificationUpdate(failed)
                }
            }
        }

        activeJobs[taskId] = job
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
            val stale = downloadDao.getTasksByStatuses(
                listOf(DownloadStatus.RUNNING.name, DownloadStatus.QUEUED.name),
            )
            val now = System.currentTimeMillis()
            stale.forEach { entity ->
                downloadDao.updateTaskStatus(entity.id, DownloadStatus.PAUSED.name, null, now)
                val paused = entity.copy(
                    status = DownloadStatus.PAUSED.name,
                    errorMessage = null,
                    updatedAtMs = now,
                ).toModel(null)
                notificationManager.notifyTask(paused)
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

    private suspend fun dispatchNotificationUpdate(task: DownloadTask) {
        val nextActive = findAnotherActiveTask(excludingTaskId = task.id)
        val callback = onTaskNotificationUpdated
        if (callback != null) {
            callback(task, nextActive)
        } else {
            notificationManager.notifyTask(task)
        }
        if (!task.isActive && activeJobs.isEmpty() && nextActive == null) {
            onAllActiveFinished?.invoke(task.status == DownloadStatus.CANCELLED)
        }
    }

    private suspend fun findAnotherActiveTask(excludingTaskId: String): DownloadTask? {
        val activeIds = activeJobs.keys.filter { it != excludingTaskId }
        for (id in activeIds) {
            val entity = downloadDao.getTask(id) ?: continue
            val model = entity.toModel(liveProgress.value[id])
            if (model.isActive) return model
        }
        return null
    }

    private fun clearLiveProgress(taskId: String) {
        liveProgress.update { it - taskId }
    }

    private fun DownloadTaskEntity.toModel(snapshot: DownloadProgressSnapshot?): DownloadTask {
        val parsedStatus = runCatching { DownloadStatus.valueOf(status) }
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

    private companion object {
        private const val STAGING_DIR_NAME = "downloads_staging"
    }
}
