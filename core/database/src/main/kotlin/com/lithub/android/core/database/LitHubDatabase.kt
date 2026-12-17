package com.lithub.android.core.database

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "repos")
data class RepoEntity(
    @PrimaryKey val id: String,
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
    val readmePreview: String,
)

@Entity(tableName = "notifications")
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
)

@Dao
interface RepoDao {
    @Query("SELECT * FROM repos ORDER BY isPinned DESC, starsCount DESC")
    fun observeAll(): Flow<List<RepoEntity>>

    @Query("SELECT * FROM repos WHERE isPinned = 1 ORDER BY starsCount DESC")
    fun observePinned(): Flow<List<RepoEntity>>

    @Query("SELECT * FROM repos WHERE owner = :owner AND name = :name LIMIT 1")
    fun observeByFullName(owner: String, name: String): Flow<RepoEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(repos: List<RepoEntity>)

    @Query("UPDATE repos SET isStarred = NOT isStarred, starsCount = CASE WHEN isStarred = 1 THEN starsCount - 1 ELSE starsCount + 1 END WHERE id = :repoId")
    suspend fun toggleStar(repoId: String)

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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(notifications: List<NotificationEntity>)

    @Query("UPDATE notifications SET isDone = 1, isUnread = 0 WHERE id = :id")
    suspend fun markDone(id: String)

    @Query("UPDATE notifications SET isSaved = NOT isSaved WHERE id = :id")
    suspend fun toggleSaved(id: String)

    @Query("UPDATE notifications SET isUnread = 0 WHERE id = :id")
    suspend fun markRead(id: String)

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

@Database(
    entities = [RepoEntity::class, NotificationEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class LitHubDatabase : RoomDatabase() {
    abstract fun repoDao(): RepoDao
    abstract fun notificationDao(): NotificationDao
}
