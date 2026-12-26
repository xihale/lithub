package com.lithub.android.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "download_tasks",
    indices = [
        Index(value = ["url"]),
        Index(value = ["status", "updatedAtMs"]),
        Index(value = ["createdAtMs"]),
        Index(value = ["status", "createdAtMs"]),
    ],
)
data class DownloadTaskEntity(
    @PrimaryKey val id: String,
    val url: String,
    val resolvedUrl: String?,
    val fileName: String,
    val partFilePath: String,
    val savedUri: String?,
    val mimeType: String?,
    val etag: String?,
    val lastModified: String?,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val threadCount: Int,
    val supportsRange: Boolean,
    val expectedSha256: String? = null,
    val overwriteExisting: Boolean = false,
    val status: String,
    val errorMessage: String?,
    val notificationId: Int,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Entity(
    tableName = "download_chunks",
    primaryKeys = ["taskId", "chunkIndex"],
    foreignKeys = [
        ForeignKey(
            entity = DownloadTaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["taskId"]),
    ],
)
data class DownloadChunkEntity(
    val taskId: String,
    val chunkIndex: Int,
    val startByte: Long,
    val endByte: Long,
    val downloadedBytes: Long,
)

@Dao
interface DownloadDao {
    @Query("SELECT * FROM download_tasks ORDER BY createdAtMs DESC")
    fun observeAllTasks(): Flow<List<DownloadTaskEntity>>

    @Query("SELECT * FROM download_tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTask(taskId: String): DownloadTaskEntity?

    @Query(
        """
        SELECT * FROM download_tasks
        WHERE url = :url AND status IN ('QUEUED', 'RUNNING', 'PAUSED', 'FAILED')
        ORDER BY updatedAtMs DESC
        LIMIT 1
        """,
    )
    suspend fun findReusableTaskByUrl(url: String): DownloadTaskEntity?

    @Query("SELECT * FROM download_tasks WHERE status IN (:statuses) ORDER BY createdAtMs ASC")
    suspend fun getTasksByStatuses(statuses: List<String>): List<DownloadTaskEntity>

    @Upsert
    suspend fun upsertTask(task: DownloadTaskEntity)

    @Query(
        """
        UPDATE download_tasks
        SET downloadedBytes = :downloadedBytes, updatedAtMs = :updatedAtMs
        WHERE id = :taskId
        """,
    )
    suspend fun updateTaskProgress(
        taskId: String,
        downloadedBytes: Long,
        updatedAtMs: Long,
    )

    @Query(
        """
        UPDATE download_tasks
        SET status = :status, errorMessage = :errorMessage, updatedAtMs = :updatedAtMs
        WHERE id = :taskId
        """,
    )
    suspend fun updateTaskStatus(
        taskId: String,
        status: String,
        errorMessage: String?,
        updatedAtMs: Long,
    )

    @Query(
        """
        UPDATE download_tasks
        SET status = 'COMPLETED',
            downloadedBytes = :downloadedBytes,
            totalBytes = :totalBytes,
            savedUri = :savedUri,
            errorMessage = NULL,
            updatedAtMs = :updatedAtMs
        WHERE id = :taskId
        """,
    )
    suspend fun markTaskCompleted(
        taskId: String,
        downloadedBytes: Long,
        totalBytes: Long,
        savedUri: String?,
        updatedAtMs: Long,
    )

    @Query("DELETE FROM download_tasks WHERE id = :taskId")
    suspend fun deleteTask(taskId: String)

    @Query("SELECT * FROM download_chunks WHERE taskId = :taskId ORDER BY chunkIndex ASC")
    suspend fun getChunks(taskId: String): List<DownloadChunkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChunks(chunks: List<DownloadChunkEntity>)

    @Query(
        """
        UPDATE download_chunks
        SET downloadedBytes = :downloadedBytes
        WHERE taskId = :taskId AND chunkIndex = :chunkIndex
        """,
    )
    suspend fun updateChunkProgress(
        taskId: String,
        chunkIndex: Int,
        downloadedBytes: Long,
    )

    @Transaction
    suspend fun updateChunkAndTaskProgress(
        taskId: String,
        chunkIndex: Int,
        chunkDownloadedBytes: Long,
        taskDownloadedBytes: Long,
        updatedAtMs: Long,
    ) {
        updateChunkProgress(taskId, chunkIndex, chunkDownloadedBytes)
        updateTaskProgress(taskId, taskDownloadedBytes, updatedAtMs)
    }

    @Query("DELETE FROM download_chunks WHERE taskId = :taskId")
    suspend fun deleteChunksForTask(taskId: String)
}
