package com.lithub.android.core.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class SavedSearchDaoTest {
    @Test
    fun `DAO supports CRUD, ordering, pinning, match count updates, and account-scoped clearing`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val db =
                Room
                    .inMemoryDatabaseBuilder(context, LitHubDatabase::class.java)
                    .allowMainThreadQueries()
                    .build()
            try {
                val savedSearchDao = db.savedSearchDao()
                val savedReplyDao = db.savedReplyDao()
                val searchHistoryDao = db.searchHistoryDao()

                assertEquals(-1, savedSearchDao.getMaxSortOrder())

                val firstId =
                    savedSearchDao.upsert(
                        SavedSearchEntity(
                            name = "Urgent PRs",
                            query = "is:open is:pr review-requested:@me label:urgent",
                            scope = "PULL_REQUESTS",
                            issuePrStateFilter = "OPEN",
                            issuePrSort = "RECENTLY_UPDATED",
                            pinnedToHome = true,
                            sortOrder = 0,
                            lastMatchCount = null,
                            lastCountUpdatedAtMs = null,
                            createdAtMs = 1_000L,
                            updatedAtMs = 1_000L,
                        ),
                    )
                val secondId =
                    savedSearchDao.upsert(
                        SavedSearchEntity(
                            name = "Kotlin Repos",
                            query = "language:kotlin stars:>5000",
                            scope = "REPOSITORIES",
                            issuePrStateFilter = null,
                            issuePrSort = null,
                            pinnedToHome = false,
                            sortOrder = 1,
                            lastMatchCount = null,
                            lastCountUpdatedAtMs = null,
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
                searchHistoryDao.upsert(
                    SearchHistoryEntity(
                        query = "compose",
                        scope = "REPOSITORIES",
                        updatedAtMs = 1_500L,
                    ),
                )

                assertEquals(listOf(firstId, secondId), savedSearchDao.observeAll().first().map { it.id })
                assertEquals(listOf(firstId), savedSearchDao.observePinnedToHome().first().map { it.id })
                assertEquals(1, savedSearchDao.getMaxSortOrder())

                // Update match count
                savedSearchDao.updateMatchCount(
                    id = firstId,
                    lastMatchCount = 12,
                    lastCountUpdatedAtMs = 3_000L,
                )
                val updatedFirst = savedSearchDao.getById(firstId)!!
                assertEquals(12, updatedFirst.lastMatchCount)
                assertEquals(3_000L, updatedFirst.lastCountUpdatedAtMs)

                // Pin second and reorder
                savedSearchDao.setPinnedToHome(id = secondId, pinnedToHome = true, updatedAtMs = 3_500L)
                savedSearchDao.reorder(listOf(secondId, firstId), updatedAtMs = 4_000L)
                assertEquals(listOf(secondId, firstId), savedSearchDao.observeAll().first().map { it.id })
                assertEquals(listOf(secondId, firstId), savedSearchDao.observePinnedToHome().first().map { it.id })

                // Clearing search history leaves saved searches intact
                searchHistoryDao.clearAll()
                assertEquals(2, savedSearchDao.observeAll().first().size)

                // Unpin and delete one
                savedSearchDao.setPinnedToHome(id = secondId, pinnedToHome = false, updatedAtMs = 4_500L)
                assertEquals(listOf(firstId), savedSearchDao.observePinnedToHome().first().map { it.id })
                assertFalse(savedSearchDao.getById(secondId)!!.pinnedToHome)

                savedSearchDao.deleteById(secondId)
                assertNull(savedSearchDao.getById(secondId))
                assertEquals(listOf(firstId), savedSearchDao.observeAll().first().map { it.id })

                // Account-scoped clearing wipes saved_searches while preserving device-level saved_replies
                db.clearAccountScopedTables()
                assertTrue(savedSearchDao.observeAll().first().isEmpty())
                assertEquals(1, savedReplyDao.observeAll().first().size)

                // Re-insert and verify clearAllUserData wipes everything
                savedSearchDao.upsert(
                    SavedSearchEntity(
                        name = "Temp",
                        query = "is:open",
                        scope = "ISSUES",
                        issuePrStateFilter = "OPEN",
                        issuePrSort = null,
                        pinnedToHome = true,
                        sortOrder = 0,
                        lastMatchCount = 3,
                        lastCountUpdatedAtMs = 5_000L,
                        createdAtMs = 5_000L,
                        updatedAtMs = 5_000L,
                    ),
                )
                db.clearAllUserData()
                assertTrue(savedSearchDao.observeAll().first().isEmpty())
                assertTrue(savedReplyDao.observeAll().first().isEmpty())
            } finally {
                db.close()
            }
        }

    @Test
    @Suppress("MaxLineLength")
    fun `Room MIGRATION_12_13 upgrades version 12 database without data loss`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val dbName = "lithub_migration_12_13_test.db"
            context.deleteDatabase(dbName)
            val dbFile = context.getDatabasePath(dbName)
            dbFile.parentFile?.mkdirs()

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
                    "CREATE INDEX IF NOT EXISTS `index_repos_isPinned_starsCount` ON `repos` (`isPinned`, `starsCount`)",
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
                    "CREATE TABLE IF NOT EXISTS `activity_events` (`id` TEXT NOT NULL, `actorLogin` TEXT NOT NULL, `actionSummary` TEXT NOT NULL, `repoFullName` TEXT NOT NULL, `targetRef` TEXT NOT NULL, `timestampRelative` TEXT NOT NULL, `orderIndex` INTEGER NOT NULL, `targetKind` TEXT NOT NULL DEFAULT 'REPOSITORY', PRIMARY KEY(`id`))",
                )
                sqlite.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_activity_events_orderIndex` ON `activity_events` (`orderIndex`)",
                )
                sqlite.execSQL(
                    "CREATE TABLE IF NOT EXISTS `following_events` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `actorLogin` TEXT NOT NULL, `actorAvatarUrl` TEXT NOT NULL, `repoFullName` TEXT NOT NULL, `summary` TEXT NOT NULL, `createdAt` TEXT NOT NULL, `orderIndex` INTEGER NOT NULL, `targetJson` TEXT, PRIMARY KEY(`id`))",
                )
                sqlite.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_following_events_orderIndex` ON `following_events` (`orderIndex`)",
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
                    "CREATE TABLE IF NOT EXISTS `saved_inbox_filters` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `baseFilter` TEXT NOT NULL, `repoFullName` TEXT, `reason` TEXT, `searchQuery` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, `createdAtMs` INTEGER NOT NULL, `updatedAtMs` INTEGER NOT NULL)",
                )
                sqlite.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_saved_inbox_filters_sortOrder_id` ON `saved_inbox_filters` (`sortOrder`, `id`)",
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

                // Seed v12 data
                sqlite.execSQL(
                    "INSERT INTO `search_history` (`query`, `scope`, `updatedAtMs`) VALUES ('is:open bug', 'ISSUES', 5000)",
                )
                sqlite.execSQL(
                    "INSERT INTO `saved_inbox_filters` (`name`, `baseFilter`, `repoFullName`, `reason`, `searchQuery`, `sortOrder`, `createdAtMs`, `updatedAtMs`) VALUES ('Triage', 'UNREAD', NULL, NULL, '', 0, 5000, 5000)",
                )
                sqlite.version = 12
            } finally {
                sqlite.close()
            }

            val migratedDb =
                Room
                    .databaseBuilder(context, LitHubDatabase::class.java, dbName)
                    .openHelperFactory(FrameworkSQLiteOpenHelperFactory())
                    .addMigrations(LitHubDatabase.MIGRATION_12_13, LitHubDatabase.MIGRATION_13_14)
                    .allowMainThreadQueries()
                    .build()
            try {
                // Existing v12 data is preserved
                val history = migratedDb.searchHistoryDao().observeRecent(10).first()
                assertEquals(1, history.size)
                assertEquals("is:open bug", history.first().query)

                val inboxFilters = migratedDb.savedInboxFilterDao().observeAll().first()
                assertEquals(1, inboxFilters.size)
                assertEquals("Triage", inboxFilters.first().name)

                // New saved_searches table works
                val insertedId =
                    migratedDb.savedSearchDao().upsert(
                        SavedSearchEntity(
                            name = "Urgent PRs",
                            query = "is:open is:pr label:urgent",
                            scope = "PULL_REQUESTS",
                            issuePrStateFilter = "OPEN",
                            issuePrSort = "NEWEST",
                            pinnedToHome = true,
                            sortOrder = 0,
                            lastMatchCount = 7,
                            lastCountUpdatedAtMs = 6_000L,
                            createdAtMs = 6_000L,
                            updatedAtMs = 6_000L,
                        ),
                    )
                val saved = migratedDb.savedSearchDao().observePinnedToHome().first()
                assertEquals(1, saved.size)
                assertEquals(insertedId, saved.first().id)
                assertEquals("Urgent PRs", saved.first().name)
                assertEquals(7, saved.first().lastMatchCount)
            } finally {
                migratedDb.close()
                context.deleteDatabase(dbName)
            }
        }

    private suspend fun seedPinnedEntities(
        dao: SavedSearchDao,
        count: Int,
    ): List<Long> =
        (1..count).map { index ->
            dao.upsert(
                SavedSearchEntity(
                    name = "Pinned $index",
                    query = "topic:item$index",
                    scope = "REPOSITORIES",
                    issuePrStateFilter = null,
                    issuePrSort = null,
                    pinnedToHome = true,
                    sortOrder = index - 1,
                    lastMatchCount = null,
                    lastCountUpdatedAtMs = null,
                    createdAtMs = 1_000L,
                    updatedAtMs = 1_000L,
                ),
            )
        }

    @Test
    fun `updateMatchCounts updates multiple rows in one transaction with one observer emission`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val db =
                Room
                    .inMemoryDatabaseBuilder(context, LitHubDatabase::class.java)
                    .allowMainThreadQueries()
                    .build()
            try {
                val savedSearchDao = db.savedSearchDao()
                val ids = seedPinnedEntities(savedSearchDao, count = 6)

                val allEmissions = Channel<List<SavedSearchEntity>>(Channel.UNLIMITED)
                val pinnedEmissions = Channel<List<SavedSearchEntity>>(Channel.UNLIMITED)
                val allJob = launch(Dispatchers.IO) { savedSearchDao.observeAll().collect { allEmissions.send(it) } }
                val pinnedJob =
                    launch(Dispatchers.IO) { savedSearchDao.observePinnedToHome().collect { pinnedEmissions.send(it) } }
                try {
                    assertEquals(6, withTimeout(5_000L) { allEmissions.receive() }.size)
                    assertEquals(6, withTimeout(5_000L) { pinnedEmissions.receive() }.size)

                    // Empty batch triggers zero updates and zero observer emissions
                    savedSearchDao.updateMatchCounts(countsById = emptyMap(), lastCountUpdatedAtMs = 1_500L)
                    delay(100L)
                    assertNull(allEmissions.tryReceive().getOrNull())
                    assertNull(pinnedEmissions.tryReceive().getOrNull())

                    // Batched update for N = 6 rows triggers exactly 1 emission on both observers
                    val batchCounts = ids.mapIndexed { index, id -> id to (index + 1) * 10 }.toMap()
                    savedSearchDao.updateMatchCounts(countsById = batchCounts, lastCountUpdatedAtMs = 2_000L)

                    val batchAll = withTimeout(5_000L) { allEmissions.receive() }
                    val batchPinned = withTimeout(5_000L) { pinnedEmissions.receive() }
                    delay(100L)
                    assertNull(allEmissions.tryReceive().getOrNull())
                    assertNull(pinnedEmissions.tryReceive().getOrNull())
                    assertEquals(listOf(10, 20, 30, 40, 50, 60), batchAll.map { it.lastMatchCount })
                    assertEquals(listOf(10, 20, 30, 40, 50, 60), batchPinned.map { it.lastMatchCount })
                    assertTrue(batchAll.all { it.lastCountUpdatedAtMs == 2_000L })

                    // Baseline comparison: 6 individual updateMatchCount calls produce 6 emissions
                    var unbatchedEmissions = 0
                    ids.forEachIndexed { index, id ->
                        savedSearchDao.updateMatchCount(id, (index + 1) * 100, 3_000L + index)
                        withTimeout(5_000L) { allEmissions.receive() }
                        withTimeout(5_000L) { pinnedEmissions.receive() }
                        unbatchedEmissions++
                    }
                    assertEquals(6, unbatchedEmissions)
                } finally {
                    allJob.cancel()
                    pinnedJob.cancel()
                }
            } finally {
                db.close()
            }
        }
}
