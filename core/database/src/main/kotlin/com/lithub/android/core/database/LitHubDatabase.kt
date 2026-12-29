package com.lithub.android.core.database

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

private const val NOTIFICATION_DAO_BATCH_CHUNK_SIZE = 500
private const val REPO_DAO_BATCH_CHUNK_SIZE = 500
private const val OFFLINE_ACTION_DAO_BATCH_CHUNK_SIZE = 500

@Entity(
    tableName = "repos",
    indices = [
        Index(value = ["owner", "name"]),
        Index(value = ["isPinned", "starsCount"]),
    ],
)
data class RepoEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val owner: String,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val description: String,
    val primaryLanguage: String,
    val languageColorHex: Long,
    val starsCount: Int,
    val forksCount: Int,
    val openIssuesCount: Int,
    val openPrsCount: Int,
    val defaultBranch: String,
    val isStarred: Boolean,
    val isPinned: Boolean,
    val isPrivate: Boolean,
    val updatedAtRelative: String,
    val readmePreview: String,
)

data class RepoSummaryProjection(
    val id: String,
    val owner: String,
    val name: String,
    val description: String,
    val primaryLanguage: String,
    val languageColorHex: Long,
    val starsCount: Int,
    val forksCount: Int,
    val openIssuesCount: Int,
    val openPrsCount: Int,
    val defaultBranch: String,
    val isStarred: Boolean,
    val isPinned: Boolean,
    val isPrivate: Boolean,
    val updatedAtRelative: String,
)

@Entity(
    tableName = "notifications",
    indices = [
        Index(value = ["isDone", "isUnread"]),
    ],
)
data class NotificationEntity(
    @PrimaryKey val id: String,
    val repoFullName: String,
    val title: String,
    val subjectType: String,
    val subjectNumber: Int?,
    val reason: String,
    val authorLogin: String,
    val updatedAtRelative: String,
    val isUnread: Boolean,
    val isSaved: Boolean,
    val isDone: Boolean,
    val groupSection: String,
    val subjectUrl: String? = null,
    val latestCommentUrl: String? = null,
)

data class NotificationFlagProjection(
    val id: String,
    val isSaved: Boolean,
    val isDone: Boolean,
)

@Dao
interface RepoDao {
    @Query("SELECT * FROM repos ORDER BY isPinned DESC, starsCount DESC")
    fun observeAll(): Flow<List<RepoEntity>>

    @Query(
        """
        SELECT
            id,
            owner,
            name,
            description,
            primaryLanguage,
            languageColorHex,
            starsCount,
            forksCount,
            openIssuesCount,
            openPrsCount,
            defaultBranch,
            isStarred,
            isPinned,
            isPrivate,
            updatedAtRelative
        FROM repos
        ORDER BY isPinned DESC, starsCount DESC
        """,
    )
    fun observeAllSummaries(): Flow<List<RepoSummaryProjection>>

    @Query("SELECT COUNT(*) FROM repos")
    fun observeCount(): Flow<Int>

    @Query(
        """
        SELECT
            id,
            owner,
            name,
            description,
            primaryLanguage,
            languageColorHex,
            starsCount,
            forksCount,
            openIssuesCount,
            openPrsCount,
            defaultBranch,
            isStarred,
            isPinned,
            isPrivate,
            updatedAtRelative
        FROM repos
        ORDER BY isPinned DESC, starsCount DESC
        LIMIT :limit
        """,
    )
    fun observeTopSummaries(limit: Int): Flow<List<RepoSummaryProjection>>

    @Query("SELECT * FROM repos WHERE owner = :owner COLLATE NOCASE AND name = :name COLLATE NOCASE LIMIT 1")
    fun observeByFullName(
        owner: String,
        name: String,
    ): Flow<RepoEntity?>

    @Query("SELECT * FROM repos ORDER BY isPinned DESC, starsCount DESC")
    suspend fun getAllOnce(): List<RepoEntity>

    @Query("SELECT * FROM repos WHERE owner = :owner COLLATE NOCASE AND name = :name COLLATE NOCASE LIMIT 1")
    suspend fun getByFullName(
        owner: String,
        name: String,
    ): RepoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(repos: List<RepoEntity>)

    @Query(
        "UPDATE repos SET isStarred = NOT isStarred, " +
            "starsCount = CASE WHEN isStarred = 1 THEN starsCount - 1 ELSE starsCount + 1 END " +
            "WHERE id = :repoId",
    )
    suspend fun toggleStar(repoId: String)

    @Query("UPDATE repos SET isPinned = 0 WHERE isPinned = 1")
    suspend fun clearAllPinned()

    @Query("UPDATE repos SET isPinned = 0 WHERE isPinned = 1 AND id NOT IN (:pinnedIds)")
    suspend fun unpinNotIn(pinnedIds: List<String>)

    @Query("UPDATE repos SET isPinned = 1 WHERE isPinned = 0 AND id IN (:pinnedIds)")
    suspend fun pinIds(pinnedIds: List<String>)

    @Transaction
    suspend fun syncPinnedIds(pinnedIds: List<String>) {
        val uniqueIds = pinnedIds.distinct()
        if (uniqueIds.isEmpty()) {
            clearAllPinned()
            return
        }
        if (uniqueIds.size <= REPO_DAO_BATCH_CHUNK_SIZE) {
            unpinNotIn(uniqueIds)
            pinIds(uniqueIds)
        } else {
            clearAllPinned()
            uniqueIds.chunked(REPO_DAO_BATCH_CHUNK_SIZE).forEach { chunk ->
                pinIds(chunk)
            }
        }
    }

    @Query("SELECT COUNT(*) FROM repos")
    suspend fun count(): Int

    @Query("DELETE FROM repos")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(repos: List<RepoEntity>) {
        deleteAll()
        if (repos.isNotEmpty()) {
            upsertAll(repos)
        }
    }
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications ORDER BY isDone ASC, isUnread DESC")
    fun observeAll(): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM notifications WHERE isDone = 0 AND isUnread = 1")
    fun observeUnreadCount(): Flow<Int>

    @Query("SELECT * FROM notifications ORDER BY isDone ASC, isUnread DESC")
    suspend fun getAllOnce(): List<NotificationEntity>

    @Query("SELECT id, isSaved, isDone FROM notifications WHERE id IN (:ids)")
    suspend fun getFlagsByIds(ids: List<String>): List<NotificationFlagProjection>

    @Transaction
    suspend fun getFlagsByIdsBatch(ids: List<String>): List<NotificationFlagProjection> {
        if (ids.isEmpty()) return emptyList()
        val uniqueIds = ids.distinct()
        return if (uniqueIds.size <= NOTIFICATION_DAO_BATCH_CHUNK_SIZE) {
            getFlagsByIds(uniqueIds)
        } else {
            buildList(uniqueIds.size) {
                uniqueIds.chunked(NOTIFICATION_DAO_BATCH_CHUNK_SIZE).forEach { chunk ->
                    addAll(getFlagsByIds(chunk))
                }
            }
        }
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(notifications: List<NotificationEntity>)

    @Query("UPDATE notifications SET isDone = 0 WHERE id = :id")
    suspend fun unmarkDone(id: String)

    @Query("UPDATE notifications SET isSaved = NOT isSaved WHERE id = :id")
    suspend fun toggleSaved(id: String)

    @Query("UPDATE notifications SET isUnread = 0 WHERE id = :id")
    suspend fun markRead(id: String)

    @Query("UPDATE notifications SET isUnread = 1 WHERE id = :id")
    suspend fun markUnread(id: String)

    @Query("UPDATE notifications SET isDone = 1, isUnread = 0 WHERE id IN (:ids)")
    suspend fun markDoneIds(ids: List<String>)

    @Query("UPDATE notifications SET isUnread = 0 WHERE id IN (:ids)")
    suspend fun markReadIds(ids: List<String>)

    @Query("UPDATE notifications SET isUnread = 1 WHERE id IN (:ids)")
    suspend fun markUnreadIds(ids: List<String>)

    @Query("UPDATE notifications SET isSaved = NOT isSaved WHERE id IN (:ids)")
    suspend fun toggleSavedIds(ids: List<String>)

    @Transaction
    suspend fun markDoneBatch(ids: List<String>) {
        if (ids.isEmpty()) return
        ids.chunked(NOTIFICATION_DAO_BATCH_CHUNK_SIZE).forEach { chunk ->
            markDoneIds(chunk)
        }
    }

    @Transaction
    suspend fun markReadBatch(ids: List<String>) {
        if (ids.isEmpty()) return
        ids.chunked(NOTIFICATION_DAO_BATCH_CHUNK_SIZE).forEach { chunk ->
            markReadIds(chunk)
        }
    }

    @Transaction
    suspend fun markUnreadBatch(ids: List<String>) {
        if (ids.isEmpty()) return
        ids.chunked(NOTIFICATION_DAO_BATCH_CHUNK_SIZE).forEach { chunk ->
            markUnreadIds(chunk)
        }
    }

    @Transaction
    suspend fun toggleSavedBatch(ids: List<String>) {
        if (ids.isEmpty()) return
        ids.chunked(NOTIFICATION_DAO_BATCH_CHUNK_SIZE).forEach { chunk ->
            toggleSavedIds(chunk)
        }
    }

    @Query("UPDATE notifications SET isUnread = 0")
    suspend fun markAllRead()

    @Query("SELECT COUNT(*) FROM notifications")
    suspend fun count(): Int

    @Query("DELETE FROM notifications")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(notifications: List<NotificationEntity>) {
        deleteAll()
        if (notifications.isNotEmpty()) {
            upsertAll(notifications)
        }
    }
}

@Entity(
    tableName = "active_pull_requests",
    indices = [
        Index(value = ["orderIndex"]),
        Index(value = ["repoFullName", "number"]),
    ],
)
data class ActivePrEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val repoFullName: String,
    val number: Int,
    val title: String,
    val body: String,
    val authorLogin: String,
    val authorAvatarUrl: String,
    val state: String,
    val sourceBranch: String,
    val targetBranch: String,
    val createdAtRelative: String,
    val additions: Int,
    val deletions: Int,
    val changedFilesCount: Int,
    val checksPassed: Int,
    val checksTotal: Int,
    val checksStatus: String,
    val labelsJoined: String,
    val isDraft: Boolean,
    val orderIndex: Int,
)

data class ActivePrSummaryProjection(
    val id: String,
    val repoFullName: String,
    val number: Int,
    val title: String,
    val authorLogin: String,
    val authorAvatarUrl: String,
    val state: String,
    val sourceBranch: String,
    val targetBranch: String,
    val createdAtRelative: String,
    val additions: Int,
    val deletions: Int,
    val changedFilesCount: Int,
    val checksPassed: Int,
    val checksTotal: Int,
    val checksStatus: String,
    val labelsJoined: String,
    val isDraft: Boolean,
    val orderIndex: Int,
)

@Entity(
    tableName = "activity_events",
    indices = [
        Index(value = ["orderIndex"]),
    ],
)
data class ActivityEventEntity(
    @PrimaryKey val id: String,
    val actorLogin: String,
    val actionSummary: String,
    val repoFullName: String,
    val targetRef: String,
    val timestampRelative: String,
    val orderIndex: Int,
    val targetKind: String = "REPOSITORY",
    val targetJson: String? = null,
)

@Entity(
    tableName = "following_events",
    indices = [
        Index(value = ["orderIndex"]),
    ],
)
data class FollowingEventEntity(
    @PrimaryKey val id: String,
    val type: String,
    val actorLogin: String,
    val actorAvatarUrl: String,
    val repoFullName: String,
    val summary: String,
    val createdAt: String,
    val orderIndex: Int,
    val targetJson: String? = null,
)

@Entity(tableName = "cache_metadata")
data class CacheMetadataEntity(
    @PrimaryKey val key: String,
    val updatedAtMs: Long,
)

@Dao
interface HomeCacheDao {
    @Query(
        """
        SELECT
            id,
            repoFullName,
            number,
            title,
            authorLogin,
            authorAvatarUrl,
            state,
            sourceBranch,
            targetBranch,
            createdAtRelative,
            additions,
            deletions,
            changedFilesCount,
            checksPassed,
            checksTotal,
            checksStatus,
            labelsJoined,
            isDraft,
            orderIndex
        FROM active_pull_requests
        ORDER BY orderIndex ASC
        """,
    )
    fun observeActivePrSummaries(): Flow<List<ActivePrSummaryProjection>>

    @Query("SELECT COUNT(*) FROM active_pull_requests")
    fun observeActivePrCount(): Flow<Int>

    @Query(
        """
        SELECT
            id,
            repoFullName,
            number,
            title,
            authorLogin,
            authorAvatarUrl,
            state,
            sourceBranch,
            targetBranch,
            createdAtRelative,
            additions,
            deletions,
            changedFilesCount,
            checksPassed,
            checksTotal,
            checksStatus,
            labelsJoined,
            isDraft,
            orderIndex
        FROM active_pull_requests
        ORDER BY orderIndex ASC
        LIMIT :limit
        """,
    )
    fun observeTopActivePrSummaries(limit: Int): Flow<List<ActivePrSummaryProjection>>

    @Query(
        """
        SELECT * FROM active_pull_requests
        WHERE repoFullName = :repoFullName COLLATE NOCASE AND number = :number
        LIMIT 1
        """,
    )
    fun observeActivePrByKey(
        repoFullName: String,
        number: Int,
    ): Flow<ActivePrEntity?>

    @Query("SELECT * FROM active_pull_requests ORDER BY orderIndex ASC")
    suspend fun getActivePrsOnce(): List<ActivePrEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActivePrs(items: List<ActivePrEntity>)

    @Query("DELETE FROM active_pull_requests")
    suspend fun deleteAllActivePrs()

    @Transaction
    suspend fun replaceActivePrs(items: List<ActivePrEntity>) {
        deleteAllActivePrs()
        if (items.isNotEmpty()) {
            upsertActivePrs(items)
        }
    }

    @Query("SELECT * FROM activity_events ORDER BY orderIndex ASC")
    fun observeActivityEvents(): Flow<List<ActivityEventEntity>>

    @Query("SELECT * FROM activity_events ORDER BY orderIndex ASC")
    suspend fun getActivityEventsOnce(): List<ActivityEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActivityEvents(items: List<ActivityEventEntity>)

    @Query("DELETE FROM activity_events")
    suspend fun deleteAllActivityEvents()

    @Transaction
    suspend fun replaceActivityEvents(items: List<ActivityEventEntity>) {
        deleteAllActivityEvents()
        if (items.isNotEmpty()) {
            upsertActivityEvents(items)
        }
    }

    @Query("SELECT * FROM following_events ORDER BY orderIndex ASC")
    fun observeFollowingEvents(): Flow<List<FollowingEventEntity>>

    @Query("SELECT * FROM following_events ORDER BY orderIndex ASC")
    suspend fun getFollowingEventsOnce(): List<FollowingEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFollowingEvents(items: List<FollowingEventEntity>)

    @Query("DELETE FROM following_events")
    suspend fun deleteAllFollowingEvents()

    @Transaction
    suspend fun replaceFollowingEvents(items: List<FollowingEventEntity>) {
        deleteAllFollowingEvents()
        if (items.isNotEmpty()) {
            upsertFollowingEvents(items)
        }
    }

    @Query("SELECT * FROM cache_metadata WHERE `key` = :key LIMIT 1")
    suspend fun getMetadata(key: String): CacheMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMetadata(entity: CacheMetadataEntity)

    @Query("DELETE FROM cache_metadata")
    suspend fun deleteAllMetadata()
}

@Entity(
    tableName = "search_history",
    indices = [
        Index(value = ["query", "scope"], unique = true),
        Index(value = ["updatedAtMs"]),
    ],
)
data class SearchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val query: String,
    val scope: String,
    val updatedAtMs: Long,
)

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY updatedAtMs DESC LIMIT :limit")
    fun observeRecent(limit: Int = 20): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: SearchHistoryEntity): Long

    @Query("DELETE FROM search_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM search_history")
    suspend fun clearAll()
}

@Entity(tableName = "saved_replies")
data class SavedReplyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val body: String,
    val updatedAtMs: Long,
)

@Dao
interface SavedReplyDao {
    @Query("SELECT * FROM saved_replies ORDER BY updatedAtMs DESC, id DESC")
    fun observeAll(): Flow<List<SavedReplyEntity>>

    @Query("SELECT COUNT(*) FROM saved_replies")
    fun observeCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SavedReplyEntity): Long

    @Query("DELETE FROM saved_replies WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM saved_replies")
    suspend fun deleteAll()
}

@Entity(
    tableName = "saved_inbox_filters",
    indices = [
        Index(value = ["sortOrder", "id"]),
    ],
)
data class SavedInboxFilterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val baseFilter: String,
    val repoFullName: String?,
    val reason: String?,
    val searchQuery: String,
    val sortOrder: Int,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Dao
interface SavedInboxFilterDao {
    @Query("SELECT * FROM saved_inbox_filters ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<SavedInboxFilterEntity>>

    @Query("SELECT * FROM saved_inbox_filters WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SavedInboxFilterEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM saved_inbox_filters")
    suspend fun getMaxSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SavedInboxFilterEntity): Long

    @Query("UPDATE saved_inbox_filters SET sortOrder = :sortOrder, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun updateSortOrder(
        id: Long,
        sortOrder: Int,
        updatedAtMs: Long,
    )

    @Transaction
    suspend fun reorder(
        orderedIds: List<Long>,
        updatedAtMs: Long,
    ) {
        orderedIds.distinct().forEachIndexed { index, id ->
            updateSortOrder(id = id, sortOrder = index, updatedAtMs = updatedAtMs)
        }
    }

    @Query("DELETE FROM saved_inbox_filters WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM saved_inbox_filters")
    suspend fun deleteAll()
}

@Entity(
    tableName = "saved_searches",
    indices = [
        Index(value = ["sortOrder", "id"]),
        Index(value = ["pinnedToHome", "sortOrder", "id"]),
    ],
)
data class SavedSearchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val query: String,
    val scope: String,
    val issuePrStateFilter: String?,
    val issuePrSort: String?,
    val pinnedToHome: Boolean,
    val sortOrder: Int,
    val lastMatchCount: Int?,
    val lastCountUpdatedAtMs: Long?,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Dao
interface SavedSearchDao {
    @Query("SELECT * FROM saved_searches ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<SavedSearchEntity>>

    @Query("SELECT * FROM saved_searches WHERE pinnedToHome = 1 ORDER BY sortOrder ASC, id ASC")
    fun observePinnedToHome(): Flow<List<SavedSearchEntity>>

    @Query("SELECT * FROM saved_searches ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllOnce(): List<SavedSearchEntity>

    @Query("SELECT * FROM saved_searches WHERE pinnedToHome = 1 ORDER BY sortOrder ASC, id ASC")
    suspend fun getPinnedToHomeOnce(): List<SavedSearchEntity>

    @Query("SELECT * FROM saved_searches WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SavedSearchEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM saved_searches")
    suspend fun getMaxSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SavedSearchEntity): Long

    @Query("UPDATE saved_searches SET sortOrder = :sortOrder, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun updateSortOrder(
        id: Long,
        sortOrder: Int,
        updatedAtMs: Long,
    )

    @Transaction
    suspend fun reorder(
        orderedIds: List<Long>,
        updatedAtMs: Long,
    ) {
        orderedIds.distinct().forEachIndexed { index, id ->
            updateSortOrder(id = id, sortOrder = index, updatedAtMs = updatedAtMs)
        }
    }

    @Query("UPDATE saved_searches SET pinnedToHome = :pinnedToHome, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun setPinnedToHome(
        id: Long,
        pinnedToHome: Boolean,
        updatedAtMs: Long,
    )

    @Query(
        "UPDATE saved_searches SET lastMatchCount = :lastMatchCount, " +
            "lastCountUpdatedAtMs = :lastCountUpdatedAtMs WHERE id = :id",
    )
    suspend fun updateMatchCount(
        id: Long,
        lastMatchCount: Int,
        lastCountUpdatedAtMs: Long,
    )

    @Transaction
    suspend fun updateMatchCounts(
        countsById: Map<Long, Int>,
        lastCountUpdatedAtMs: Long,
    ) {
        if (countsById.isEmpty()) return
        countsById.forEach { (id, count) ->
            updateMatchCount(
                id = id,
                lastMatchCount = count,
                lastCountUpdatedAtMs = lastCountUpdatedAtMs,
            )
        }
    }

    @Query("DELETE FROM saved_searches WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM saved_searches")
    suspend fun deleteAll()
}

@Entity(
    tableName = "offline_pending_actions",
    indices = [
        Index(value = ["accountLogin", "status", "createdAtMs"]),
    ],
)
data class OfflinePendingActionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val accountLogin: String,
    val actionType: String,
    val targetKey: String,
    val payloadJson: String,
    val status: String,
    val retryCount: Int,
    val createdAtMs: Long,
)

data class OfflinePendingActionStatusUpdate(
    val id: Long,
    val status: String,
    val retryCount: Int,
)

@Dao
interface OfflinePendingActionDao {
    @Query("SELECT * FROM offline_pending_actions ORDER BY createdAtMs ASC, id ASC")
    fun observeAll(): Flow<List<OfflinePendingActionEntity>>

    @Query("SELECT * FROM offline_pending_actions WHERE status = :status ORDER BY createdAtMs ASC, id ASC")
    suspend fun getByStatus(status: String = "PENDING"): List<OfflinePendingActionEntity>

    @Query(
        """
        SELECT * FROM offline_pending_actions
        WHERE accountLogin IN (:accountLogins) AND status = :status
        ORDER BY createdAtMs ASC, id ASC
        """,
    )
    suspend fun getByAccountLoginsAndStatus(
        accountLogins: List<String>,
        status: String = "PENDING",
    ): List<OfflinePendingActionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: OfflinePendingActionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<OfflinePendingActionEntity>): List<Long>

    @Query("UPDATE offline_pending_actions SET status = :status, retryCount = :retryCount WHERE id = :id")
    suspend fun updateStatus(
        id: Long,
        status: String,
        retryCount: Int,
    )

    @Query("UPDATE offline_pending_actions SET status = :status, retryCount = :retryCount WHERE id IN (:ids)")
    suspend fun updateStatusByIds(
        ids: List<Long>,
        status: String,
        retryCount: Int,
    )

    @Query("DELETE FROM offline_pending_actions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM offline_pending_actions WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Transaction
    suspend fun reconcileReplayResults(
        deleteIds: List<Long>,
        statusUpdates: List<OfflinePendingActionStatusUpdate>,
    ) {
        if (deleteIds.isNotEmpty()) {
            deleteIds.chunked(OFFLINE_ACTION_DAO_BATCH_CHUNK_SIZE).forEach { chunk ->
                deleteByIds(chunk)
            }
        }
        if (statusUpdates.isNotEmpty()) {
            statusUpdates
                .groupBy { it.status to it.retryCount }
                .forEach { (statusAndRetry, group) ->
                    val (status, retryCount) = statusAndRetry
                    group
                        .map { it.id }
                        .chunked(OFFLINE_ACTION_DAO_BATCH_CHUNK_SIZE)
                        .forEach { chunk ->
                            updateStatusByIds(
                                ids = chunk,
                                status = status,
                                retryCount = retryCount,
                            )
                        }
                }
        }
    }

    @Query("DELETE FROM offline_pending_actions")
    suspend fun deleteAll()
}

fun interface DatabaseCleaner {
    fun clearAllUserData()

    fun clearAccountScopedTables() = clearAllUserData()
}

@Database(
    entities = [
        RepoEntity::class,
        NotificationEntity::class,
        ActivePrEntity::class,
        ActivityEventEntity::class,
        FollowingEventEntity::class,
        CacheMetadataEntity::class,
        SearchHistoryEntity::class,
        SavedReplyEntity::class,
        SavedInboxFilterEntity::class,
        SavedSearchEntity::class,
        OfflinePendingActionEntity::class,
        DownloadTaskEntity::class,
        DownloadChunkEntity::class,
    ],
    version = 14,
    exportSchema = true,
)
abstract class LitHubDatabase :
    RoomDatabase(),
    DatabaseCleaner {
    abstract fun repoDao(): RepoDao

    abstract fun notificationDao(): NotificationDao

    abstract fun homeCacheDao(): HomeCacheDao

    abstract fun searchHistoryDao(): SearchHistoryDao

    abstract fun savedReplyDao(): SavedReplyDao

    abstract fun savedInboxFilterDao(): SavedInboxFilterDao

    abstract fun savedSearchDao(): SavedSearchDao

    abstract fun offlinePendingActionDao(): OfflinePendingActionDao

    abstract fun downloadDao(): DownloadDao

    /**
     * Wipes all Room tables and truncates the WAL journal so signed-out user data
     * does not linger on disk. Must be called off the main thread.
     */
    override fun clearAllUserData() {
        clearAllTables()
        runCatching {
            openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").close()
        }.getOrElse { }
    }

    /**
     * Wipes only account-scoped Room tables (`repos`, `notifications`, `active_pull_requests`,
     * `activity_events`, `following_events`, `cache_metadata`, `offline_pending_actions`,
     * `saved_inbox_filters`) without deleting device-level `download_tasks`, `download_chunks`,
     * or `saved_replies`.
     * Must be called off the main thread.
     */
    override fun clearAccountScopedTables() {
        runInTransaction {
            val db = openHelper.writableDatabase
            ACCOUNT_SCOPED_TABLES.forEach { table ->
                db.execSQL("DELETE FROM `$table`")
            }
        }
        invalidationTracker.refreshVersionsAsync()
        runCatching {
            openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").close()
        }.getOrElse { }
    }

    companion object {
        internal val ACCOUNT_SCOPED_TABLES: List<String> =
            listOf(
                "repos",
                "notifications",
                "active_pull_requests",
                "activity_events",
                "following_events",
                "cache_metadata",
                "offline_pending_actions",
                "saved_inbox_filters",
                "saved_searches",
            )
        val MIGRATION_1_2: Migration =
            object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_repos_owner_name` ON `repos` (`owner`, `name`)")
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_repos_isPinned_starsCount` ON `repos` (`isPinned`, " +
                            "`starsCount`)",
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_notifications_isDone_isUnread` ON `notifications` " +
                            "(`isDone`, `isUnread`)",
                    )
                }
            }

        val MIGRATION_2_3: Migration =
            object : Migration(2, 3) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `active_pull_requests` (
                            `id` TEXT NOT NULL,
                            `repoFullName` TEXT NOT NULL,
                            `number` INTEGER NOT NULL,
                            `title` TEXT NOT NULL,
                            `body` TEXT NOT NULL,
                            `authorLogin` TEXT NOT NULL,
                            `authorAvatarUrl` TEXT NOT NULL,
                            `state` TEXT NOT NULL,
                            `sourceBranch` TEXT NOT NULL,
                            `targetBranch` TEXT NOT NULL,
                            `createdAtRelative` TEXT NOT NULL,
                            `additions` INTEGER NOT NULL,
                            `deletions` INTEGER NOT NULL,
                            `changedFilesCount` INTEGER NOT NULL,
                            `checksPassed` INTEGER NOT NULL,
                            `checksTotal` INTEGER NOT NULL,
                            `checksStatus` TEXT NOT NULL,
                            `labelsJoined` TEXT NOT NULL,
                            `isDraft` INTEGER NOT NULL,
                            `orderIndex` INTEGER NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_active_pull_requests_orderIndex` ON " +
                            "`active_pull_requests` (`orderIndex`)",
                    )

                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `activity_events` (
                            `id` TEXT NOT NULL,
                            `actorLogin` TEXT NOT NULL,
                            `actionSummary` TEXT NOT NULL,
                            `repoFullName` TEXT NOT NULL,
                            `targetRef` TEXT NOT NULL,
                            `timestampRelative` TEXT NOT NULL,
                            `orderIndex` INTEGER NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_activity_events_orderIndex` ON `activity_events` " +
                            "(`orderIndex`)",
                    )

                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `following_events` (
                            `id` TEXT NOT NULL,
                            `type` TEXT NOT NULL,
                            `actorLogin` TEXT NOT NULL,
                            `actorAvatarUrl` TEXT NOT NULL,
                            `repoFullName` TEXT NOT NULL,
                            `summary` TEXT NOT NULL,
                            `createdAt` TEXT NOT NULL,
                            `orderIndex` INTEGER NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_following_events_orderIndex` ON `following_events` " +
                            "(`orderIndex`)",
                    )

                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `cache_metadata` (
                            `key` TEXT NOT NULL,
                            `updatedAtMs` INTEGER NOT NULL,
                            PRIMARY KEY(`key`)
                        )
                        """.trimIndent(),
                    )
                }
            }

        val MIGRATION_3_4: Migration =
            object : Migration(3, 4) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `search_history` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `query` TEXT NOT NULL,
                            `scope` TEXT NOT NULL,
                            `updatedAtMs` INTEGER NOT NULL
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        "CREATE UNIQUE INDEX IF NOT EXISTS `index_search_history_query_scope` ON `search_history` " +
                            "(`query`, `scope`)",
                    )
                }
            }

        val MIGRATION_4_5: Migration =
            object : Migration(4, 5) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `saved_replies` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `title` TEXT NOT NULL,
                            `body` TEXT NOT NULL,
                            `updatedAtMs` INTEGER NOT NULL
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `offline_pending_actions` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `accountLogin` TEXT NOT NULL,
                            `actionType` TEXT NOT NULL,
                            `targetKey` TEXT NOT NULL,
                            `payloadJson` TEXT NOT NULL,
                            `status` TEXT NOT NULL,
                            `retryCount` INTEGER NOT NULL,
                            `createdAtMs` INTEGER NOT NULL
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_offline_pending_actions_accountLogin_status_createdAtMs` " +
                            "ON `offline_pending_actions` (`accountLogin`, `status`, `createdAtMs`)",
                    )
                }
            }

        val MIGRATION_5_6: Migration =
            object : Migration(5, 6) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `download_tasks` (
                            `id` TEXT NOT NULL,
                            `url` TEXT NOT NULL,
                            `resolvedUrl` TEXT,
                            `fileName` TEXT NOT NULL,
                            `partFilePath` TEXT NOT NULL,
                            `savedUri` TEXT,
                            `mimeType` TEXT,
                            `etag` TEXT,
                            `lastModified` TEXT,
                            `totalBytes` INTEGER NOT NULL,
                            `downloadedBytes` INTEGER NOT NULL,
                            `threadCount` INTEGER NOT NULL,
                            `supportsRange` INTEGER NOT NULL,
                            `status` TEXT NOT NULL,
                            `errorMessage` TEXT,
                            `notificationId` INTEGER NOT NULL,
                            `createdAtMs` INTEGER NOT NULL,
                            `updatedAtMs` INTEGER NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent(),
                    )
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_download_tasks_url` ON `download_tasks` (`url`)")
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_download_tasks_status_updatedAtMs` ON " +
                            "`download_tasks` (`status`, `updatedAtMs`)",
                    )
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `download_chunks` (
                            `taskId` TEXT NOT NULL,
                            `chunkIndex` INTEGER NOT NULL,
                            `startByte` INTEGER NOT NULL,
                            `endByte` INTEGER NOT NULL,
                            `downloadedBytes` INTEGER NOT NULL,
                            PRIMARY KEY(`taskId`, `chunkIndex`),
                            FOREIGN KEY(`taskId`) REFERENCES `download_tasks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_download_chunks_taskId` " +
                            "ON `download_chunks` (`taskId`)",
                    )
                }
            }

        val MIGRATION_6_7: Migration =
            object : Migration(6, 7) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE `download_tasks` ADD COLUMN `expectedSha256` TEXT")
                    db.execSQL(
                        "ALTER TABLE `download_tasks` " +
                            "ADD COLUMN `overwriteExisting` INTEGER NOT NULL DEFAULT 0",
                    )
                }
            }

        val MIGRATION_7_8: Migration =
            object : Migration(7, 8) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE `notifications` ADD COLUMN `subjectUrl` TEXT")
                    db.execSQL("ALTER TABLE `notifications` ADD COLUMN `latestCommentUrl` TEXT")
                }
            }

        val MIGRATION_8_9: Migration =
            object : Migration(8, 9) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `repos_new` (
                            `id` TEXT NOT NULL,
                            `owner` TEXT NOT NULL COLLATE NOCASE,
                            `name` TEXT NOT NULL COLLATE NOCASE,
                            `description` TEXT NOT NULL,
                            `primaryLanguage` TEXT NOT NULL,
                            `languageColorHex` INTEGER NOT NULL,
                            `starsCount` INTEGER NOT NULL,
                            `forksCount` INTEGER NOT NULL,
                            `openIssuesCount` INTEGER NOT NULL,
                            `openPrsCount` INTEGER NOT NULL,
                            `defaultBranch` TEXT NOT NULL,
                            `isStarred` INTEGER NOT NULL,
                            `isPinned` INTEGER NOT NULL,
                            `isPrivate` INTEGER NOT NULL,
                            `updatedAtRelative` TEXT NOT NULL,
                            `readmePreview` TEXT NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        """
                        INSERT INTO `repos_new` (
                            `id`, `owner`, `name`, `description`, `primaryLanguage`,
                            `languageColorHex`, `starsCount`, `forksCount`, `openIssuesCount`,
                            `openPrsCount`, `defaultBranch`, `isStarred`, `isPinned`,
                            `isPrivate`, `updatedAtRelative`, `readmePreview`
                        )
                        SELECT
                            `id`, `owner`, `name`, `description`, `primaryLanguage`,
                            `languageColorHex`, `starsCount`, `forksCount`, `openIssuesCount`,
                            `openPrsCount`, `defaultBranch`, `isStarred`, `isPinned`,
                            `isPrivate`, `updatedAtRelative`, `readmePreview`
                        FROM `repos`
                        """.trimIndent(),
                    )
                    db.execSQL("DROP TABLE `repos`")
                    db.execSQL("ALTER TABLE `repos_new` RENAME TO `repos`")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_repos_owner_name` ON `repos` (`owner`, `name`)")
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_repos_isPinned_starsCount` " +
                            "ON `repos` (`isPinned`, `starsCount`)",
                    )

                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `active_pull_requests_new` (
                            `id` TEXT NOT NULL,
                            `repoFullName` TEXT NOT NULL COLLATE NOCASE,
                            `number` INTEGER NOT NULL,
                            `title` TEXT NOT NULL,
                            `body` TEXT NOT NULL,
                            `authorLogin` TEXT NOT NULL,
                            `authorAvatarUrl` TEXT NOT NULL,
                            `state` TEXT NOT NULL,
                            `sourceBranch` TEXT NOT NULL,
                            `targetBranch` TEXT NOT NULL,
                            `createdAtRelative` TEXT NOT NULL,
                            `additions` INTEGER NOT NULL,
                            `deletions` INTEGER NOT NULL,
                            `changedFilesCount` INTEGER NOT NULL,
                            `checksPassed` INTEGER NOT NULL,
                            `checksTotal` INTEGER NOT NULL,
                            `checksStatus` TEXT NOT NULL,
                            `labelsJoined` TEXT NOT NULL,
                            `isDraft` INTEGER NOT NULL,
                            `orderIndex` INTEGER NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        """
                        INSERT INTO `active_pull_requests_new` (
                            `id`, `repoFullName`, `number`, `title`, `body`,
                            `authorLogin`, `authorAvatarUrl`, `state`, `sourceBranch`,
                            `targetBranch`, `createdAtRelative`, `additions`, `deletions`,
                            `changedFilesCount`, `checksPassed`, `checksTotal`, `checksStatus`,
                            `labelsJoined`, `isDraft`, `orderIndex`
                        )
                        SELECT
                            `id`, `repoFullName`, `number`, `title`, `body`,
                            `authorLogin`, `authorAvatarUrl`, `state`, `sourceBranch`,
                            `targetBranch`, `createdAtRelative`, `additions`, `deletions`,
                            `changedFilesCount`, `checksPassed`, `checksTotal`, `checksStatus`,
                            `labelsJoined`, `isDraft`, `orderIndex`
                        FROM `active_pull_requests`
                        """.trimIndent(),
                    )
                    db.execSQL("DROP TABLE `active_pull_requests`")
                    db.execSQL("ALTER TABLE `active_pull_requests_new` RENAME TO `active_pull_requests`")
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_active_pull_requests_orderIndex` " +
                            "ON `active_pull_requests` (`orderIndex`)",
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_active_pull_requests_repoFullName_number` " +
                            "ON `active_pull_requests` (`repoFullName`, `number`)",
                    )

                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_search_history_updatedAtMs` " +
                            "ON `search_history` (`updatedAtMs`)",
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_download_tasks_createdAtMs` " +
                            "ON `download_tasks` (`createdAtMs`)",
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_download_tasks_status_createdAtMs` " +
                            "ON `download_tasks` (`status`, `createdAtMs`)",
                    )
                }
            }

        val MIGRATION_9_10: Migration =
            object : Migration(9, 10) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "ALTER TABLE `activity_events` ADD COLUMN `targetKind` TEXT NOT NULL DEFAULT 'REPOSITORY'",
                    )
                }
            }

        val MIGRATION_10_11: Migration =
            object : Migration(10, 11) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `saved_inbox_filters` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `name` TEXT NOT NULL,
                            `baseFilter` TEXT NOT NULL,
                            `repoFullName` TEXT,
                            `reason` TEXT,
                            `searchQuery` TEXT NOT NULL,
                            `sortOrder` INTEGER NOT NULL,
                            `createdAtMs` INTEGER NOT NULL,
                            `updatedAtMs` INTEGER NOT NULL
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_saved_inbox_filters_sortOrder_id` " +
                            "ON `saved_inbox_filters` (`sortOrder`, `id`)",
                    )
                }
            }

        val MIGRATION_11_12: Migration =
            object : Migration(11, 12) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE `following_events` ADD COLUMN `targetJson` TEXT")
                }
            }

        val MIGRATION_12_13: Migration =
            object : Migration(12, 13) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `saved_searches` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `name` TEXT NOT NULL,
                            `query` TEXT NOT NULL,
                            `scope` TEXT NOT NULL,
                            `issuePrStateFilter` TEXT,
                            `issuePrSort` TEXT,
                            `pinnedToHome` INTEGER NOT NULL,
                            `sortOrder` INTEGER NOT NULL,
                            `lastMatchCount` INTEGER,
                            `lastCountUpdatedAtMs` INTEGER,
                            `createdAtMs` INTEGER NOT NULL,
                            `updatedAtMs` INTEGER NOT NULL
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_saved_searches_sortOrder_id` " +
                            "ON `saved_searches` (`sortOrder`, `id`)",
                    )
                    db.execSQL(
                        "CREATE INDEX IF NOT EXISTS `index_saved_searches_pinnedToHome_sortOrder_id` " +
                            "ON `saved_searches` (`pinnedToHome`, `sortOrder`, `id`)",
                    )
                }
            }

        val MIGRATION_13_14: Migration =
            object : Migration(13, 14) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE `activity_events` ADD COLUMN `targetJson` TEXT")
                }
            }
    }
}
