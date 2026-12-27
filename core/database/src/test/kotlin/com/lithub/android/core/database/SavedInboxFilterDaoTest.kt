package com.lithub.android.core.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class SavedInboxFilterDaoTest {
    @Test
    fun `DAO supports create, sort ordering, reorder, update, delete, and account-scoped clearing`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val db =
                Room
                    .inMemoryDatabaseBuilder(context, LitHubDatabase::class.java)
                    .allowMainThreadQueries()
                    .build()
            try {
                val filterDao = db.savedInboxFilterDao()
                val savedReplyDao = db.savedReplyDao()
                val notificationDao = db.notificationDao()

                assertEquals(-1, filterDao.getMaxSortOrder())

                val firstId =
                    filterDao.upsert(
                        SavedInboxFilterEntity(
                            name = "Mobile Reviews",
                            baseFilter = "UNREAD",
                            repoFullName = "acme/mobile",
                            reason = "REVIEW_REQUESTED",
                            searchQuery = "crash",
                            sortOrder = 0,
                            createdAtMs = 1_000L,
                            updatedAtMs = 1_000L,
                        ),
                    )
                val secondId =
                    filterDao.upsert(
                        SavedInboxFilterEntity(
                            name = "Mentions",
                            baseFilter = "MENTIONS",
                            repoFullName = null,
                            reason = null,
                            searchQuery = "",
                            sortOrder = 1,
                            createdAtMs = 2_000L,
                            updatedAtMs = 2_000L,
                        ),
                    )
                savedReplyDao.upsert(
                    SavedReplyEntity(
                        title = "LGTM",
                        body = "Looks good!",
                        updatedAtMs = 1_000L,
                    ),
                )
                notificationDao.replaceAll(
                    listOf(
                        NotificationEntity(
                            id = "n-1",
                            repoFullName = "acme/mobile",
                            title = "Fix crash",
                            subjectType = "PullRequest",
                            subjectNumber = 12,
                            reason = "REVIEW_REQUESTED",
                            authorLogin = "alice",
                            updatedAtRelative = "1m ago",
                            isUnread = true,
                            isSaved = false,
                            isDone = false,
                            groupSection = "TODAY",
                        ),
                    ),
                )

                assertEquals(listOf(firstId, secondId), filterDao.observeAll().first().map { it.id })
                assertEquals(1, filterDao.getMaxSortOrder())

                filterDao.reorder(listOf(secondId, firstId), updatedAtMs = 3_000L)
                assertEquals(listOf(secondId, firstId), filterDao.observeAll().first().map { it.id })

                // Account-scoped clearing wipes saved inbox filters and notifications, while preserving saved_replies
                db.clearAccountScopedTables()
                assertTrue(filterDao.observeAll().first().isEmpty())
                assertTrue(notificationDao.observeAll().first().isEmpty())
                assertEquals(1, savedReplyDao.observeAll().first().size)

                // Re-insert and verify clearAllUserData wipes everything
                filterDao.upsert(
                    SavedInboxFilterEntity(
                        name = "Temp",
                        baseFilter = "UNREAD",
                        repoFullName = null,
                        reason = null,
                        searchQuery = "",
                        sortOrder = 0,
                        createdAtMs = 4_000L,
                        updatedAtMs = 4_000L,
                    ),
                )
                db.clearAllUserData()
                assertTrue(filterDao.observeAll().first().isEmpty())
                assertTrue(savedReplyDao.observeAll().first().isEmpty())
            } finally {
                db.close()
            }
        }

    @Test
    fun `Room MIGRATION_9_10 upgrades version 9 database and preserves existing tables`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val dbName = "lithub_migration_9_10_test.db"
            context.deleteDatabase(dbName)
            val dbFile = context.getDatabasePath(dbName)
            dbFile.parentFile?.mkdirs()

            // Create a version 9 SQLite database with existing tables and rows
            val sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
            try {
                sqlite.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `repos` (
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
                sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_repos_owner_name` ON `repos` (`owner`, `name`)")
                sqlite.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_repos_isPinned_starsCount` " +
                        "ON `repos` (`isPinned`, `starsCount`)",
                )
                sqlite.execSQL(
                    "CREATE TABLE IF NOT EXISTS `notifications` (`id` TEXT NOT NULL, `repoFullName` TEXT NOT NULL, `title` TEXT NOT NULL, `subjectType` TEXT NOT NULL, `subjectNumber` INTEGER, `reason` TEXT NOT NULL, `authorLogin` TEXT NOT NULL, `updatedAtRelative` TEXT NOT NULL, `isUnread` INTEGER NOT NULL, `isSaved` INTEGER NOT NULL, `isDone` INTEGER NOT NULL, `groupSection` TEXT NOT NULL, `subjectUrl` TEXT, `latestCommentUrl` TEXT, PRIMARY KEY(`id`))",
                )
                sqlite.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_notifications_isDone_isUnread` ON `notifications` (`isDone`, `isUnread`)",
                )
                sqlite.execSQL(
                    "CREATE TABLE IF NOT EXISTS `active_pull_requests` (`id` TEXT NOT NULL, `repoFullName` TEXT NOT NULL COLLATE NOCASE, `number` INTEGER NOT NULL, `title` TEXT NOT NULL, `body` TEXT NOT NULL, `authorLogin` TEXT NOT NULL, `authorAvatarUrl` TEXT NOT NULL, `state` TEXT NOT NULL, `sourceBranch` TEXT NOT NULL, `targetBranch` TEXT NOT NULL, `createdAtRelative` TEXT NOT NULL, `additions` INTEGER NOT NULL, `deletions` INTEGER NOT NULL, `changedFilesCount` INTEGER NOT NULL, `checksPassed` INTEGER NOT NULL, `checksTotal` INTEGER NOT NULL, `checksStatus` TEXT NOT NULL, `labelsJoined` TEXT NOT NULL, `isDraft` INTEGER NOT NULL, `orderIndex` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                )
                sqlite.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_active_pull_requests_orderIndex` ON `active_pull_requests` (`orderIndex`)",
                )
                sqlite.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_active_pull_requests_repoFullName_number` ON `active_pull_requests` (`repoFullName`, `number`)",
                )
                sqlite.execSQL(
                    "CREATE TABLE IF NOT EXISTS `activity_events` (`id` TEXT NOT NULL, `actorLogin` TEXT NOT NULL, `actionSummary` TEXT NOT NULL, `repoFullName` TEXT NOT NULL, `targetRef` TEXT NOT NULL, `timestampRelative` TEXT NOT NULL, `orderIndex` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                )
                sqlite.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_activity_events_orderIndex` ON `activity_events` (`orderIndex`)",
                )
                sqlite.execSQL(
                    "CREATE TABLE IF NOT EXISTS `following_events` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `actorLogin` TEXT NOT NULL, `actorAvatarUrl` TEXT NOT NULL, `repoFullName` TEXT NOT NULL, `summary` TEXT NOT NULL, `createdAt` TEXT NOT NULL, `orderIndex` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                )
                sqlite.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_following_events_orderIndex` " +
                        "ON `following_events` (`orderIndex`)",
                )
                sqlite.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cache_metadata` (`key` TEXT NOT NULL, `updatedAtMs` INTEGER NOT NULL, PRIMARY KEY(`key`))",
                )
                sqlite.execSQL(
                    "CREATE TABLE IF NOT EXISTS `search_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `query` TEXT NOT NULL, `scope` TEXT NOT NULL, `updatedAtMs` INTEGER NOT NULL)",
                )
                sqlite.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_search_history_query_scope` ON `search_history` (`query`, `scope`)",
                )
                sqlite.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_search_history_updatedAtMs` ON `search_history` (`updatedAtMs`)",
                )
                sqlite.execSQL(
                    "CREATE TABLE IF NOT EXISTS `saved_replies` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `body` TEXT NOT NULL, `updatedAtMs` INTEGER NOT NULL)",
                )
                sqlite.execSQL(
                    "CREATE TABLE IF NOT EXISTS `offline_pending_actions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `accountLogin` TEXT NOT NULL, `actionType` TEXT NOT NULL, `targetKey` TEXT NOT NULL, `payloadJson` TEXT NOT NULL, `status` TEXT NOT NULL, `retryCount` INTEGER NOT NULL, `createdAtMs` INTEGER NOT NULL)",
                )
                sqlite.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_offline_pending_actions_accountLogin_status_createdAtMs` ON `offline_pending_actions` (`accountLogin`, `status`, `createdAtMs`)",
                )
                sqlite.execSQL(
                    "CREATE TABLE IF NOT EXISTS `download_tasks` (`id` TEXT NOT NULL, `url` TEXT NOT NULL, `resolvedUrl` TEXT, `fileName` TEXT NOT NULL, `partFilePath` TEXT NOT NULL, `savedUri` TEXT, `mimeType` TEXT, `etag` TEXT, `lastModified` TEXT, `totalBytes` INTEGER NOT NULL, `downloadedBytes` INTEGER NOT NULL, `threadCount` INTEGER NOT NULL, `supportsRange` INTEGER NOT NULL, `expectedSha256` TEXT, `overwriteExisting` INTEGER NOT NULL, `status` TEXT NOT NULL, `errorMessage` TEXT, `notificationId` INTEGER NOT NULL, `createdAtMs` INTEGER NOT NULL, `updatedAtMs` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                )
                sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_download_tasks_url` ON `download_tasks` (`url`)")
                sqlite.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_download_tasks_status_updatedAtMs` ON `download_tasks` (`status`, `updatedAtMs`)",
                )
                sqlite.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_download_tasks_createdAtMs` ON `download_tasks` (`createdAtMs`)",
                )
                sqlite.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_download_tasks_status_createdAtMs` ON `download_tasks` (`status`, `createdAtMs`)",
                )
                sqlite.execSQL(
                    "CREATE TABLE IF NOT EXISTS `download_chunks` (`taskId` TEXT NOT NULL, `chunkIndex` INTEGER NOT NULL, `startByte` INTEGER NOT NULL, `endByte` INTEGER NOT NULL, `downloadedBytes` INTEGER NOT NULL, PRIMARY KEY(`taskId`, `chunkIndex`), FOREIGN KEY(`taskId`) REFERENCES `download_tasks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                sqlite.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_download_chunks_taskId` ON `download_chunks` (`taskId`)",
                )

                // Seed existing v9 rows
                sqlite.execSQL(
                    """
                    INSERT INTO `notifications` (
                        `id`, `repoFullName`, `title`, `subjectType`, `subjectNumber`, `reason`,
                        `authorLogin`, `updatedAtRelative`, `isUnread`, `isSaved`, `isDone`, `groupSection`, `subjectUrl`, `latestCommentUrl`
                    ) VALUES (
                        'notif-v9', 'octocat/hello-world', 'Existing v9 notification', 'PullRequest', 99,
                        'REVIEW_REQUESTED', 'octocat', '5m ago', 1, 0, 0, 'TODAY', NULL, NULL
                    )
                    """.trimIndent(),
                )
                sqlite.execSQL(
                    "INSERT INTO `saved_replies` (`title`, `body`, `updatedAtMs`) VALUES ('Ship it', 'LGTM!', 12345)",
                )
                sqlite.version = 9
            } finally {
                sqlite.close()
            }

            // Open with Room at version 11 using MIGRATION_9_10 + MIGRATION_10_11 (no destructive fallback!)
            val migratedDb =
                Room
                    .databaseBuilder(context, LitHubDatabase::class.java, dbName)
                    .openHelperFactory(FrameworkSQLiteOpenHelperFactory())
                    .addMigrations(
                        LitHubDatabase.MIGRATION_9_10,
                        LitHubDatabase.MIGRATION_10_11,
                        LitHubDatabase.MIGRATION_11_12,
                        LitHubDatabase.MIGRATION_12_13,
                        LitHubDatabase.MIGRATION_13_14,
                    ).allowMainThreadQueries()
                    .build()
            try {
                // Existing v9 data is preserved
                val notifications = migratedDb.notificationDao().observeAll().first()
                assertEquals(1, notifications.size)
                assertEquals("notif-v9", notifications.first().id)

                val savedReplies = migratedDb.savedReplyDao().observeAll().first()
                assertEquals(1, savedReplies.size)
                assertEquals("Ship it", savedReplies.first().title)

                // New saved_inbox_filters table is usable
                val insertedId =
                    migratedDb.savedInboxFilterDao().upsert(
                        SavedInboxFilterEntity(
                            name = "Post-migration preset",
                            baseFilter = "REVIEW",
                            repoFullName = "octocat/hello-world",
                            reason = "REVIEW_REQUESTED",
                            searchQuery = "",
                            sortOrder = 0,
                            createdAtMs = 1_000L,
                            updatedAtMs = 1_000L,
                        ),
                    )
                val presets = migratedDb.savedInboxFilterDao().observeAll().first()
                assertEquals(1, presets.size)
                assertEquals(insertedId, presets.first().id)
                assertEquals("Post-migration preset", presets.first().name)
            } finally {
                migratedDb.close()
                context.deleteDatabase(dbName)
            }
        }
}
