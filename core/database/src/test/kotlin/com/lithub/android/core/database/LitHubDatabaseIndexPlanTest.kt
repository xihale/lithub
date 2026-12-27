package com.lithub.android.core.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID
import kotlin.system.measureNanoTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class LitHubDatabaseIndexPlanTest {
    @Test
    fun `fresh v9 database uses NOCASE and createdAtMs updatedAtMs indexes in query plans`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val database =
                Room
                    .inMemoryDatabaseBuilder(context, LitHubDatabase::class.java)
                    .allowMainThreadQueries()
                    .build()
            try {
                seedDatabase(database, repoCount = 50, prCount = 50, historyCount = 50, downloadCount = 50)
                assertIndexedQueryPlans(database.openHelper.readableDatabase)
            } finally {
                database.close()
            }
        }

    @Test
    fun `MIGRATION_8_9 preserves rows, case-insensitive lookups, and indexed query plans`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val dbName = "migration_8_9_test_${UUID.randomUUID()}.db"
            val dbFile = context.getDatabasePath(dbName)
            dbFile.parentFile?.mkdirs()

            try {
                createV8DatabaseFile(dbFile)

                // Open with Room using MIGRATION_8_9 + MIGRATION_9_10 and NO destructive fallback
                // so schema mismatches fail fast.
                val migratedDb =
                    Room
                        .databaseBuilder(context, LitHubDatabase::class.java, dbName)
                        .addMigrations(
                            LitHubDatabase.MIGRATION_8_9,
                            LitHubDatabase.MIGRATION_9_10,
                            LitHubDatabase.MIGRATION_10_11,
                            LitHubDatabase.MIGRATION_11_12,
                            LitHubDatabase.MIGRATION_12_13,
                            LitHubDatabase.MIGRATION_13_14,
                        ).allowMainThreadQueries()
                        .build()
                try {
                    // Verify row preservation across all migrated & non-migrated tables.
                    val allRepos = migratedDb.repoDao().getAllOnce()
                    assertEquals(2, allRepos.size)
                    assertEquals("repo-1", allRepos.first().id)

                    // Verify case-insensitive repo lookups work identically after rebuild.
                    val byGet = migratedDb.repoDao().getByFullName("OCTOCAT", "HELLO-WORLD")
                    assertNotNull(byGet)
                    assertEquals("repo-1", byGet!!.id)
                    assertEquals("OctoCat", byGet.owner)
                    assertEquals("Hello-World", byGet.name)

                    val byObserve = migratedDb.repoDao().observeByFullName("xihale", "LITHUB").first()
                    assertNotNull(byObserve)
                    assertEquals("repo-2", byObserve!!.id)

                    // Verify active_pull_requests row preservation and case-insensitive lookup.
                    val allPrs = migratedDb.homeCacheDao().getActivePrsOnce()
                    assertEquals(2, allPrs.size)
                    val prMatch = migratedDb.homeCacheDao().observeActivePrByKey("OCTOCAT/HELLO-WORLD", 42).first()
                    assertNotNull(prMatch)
                    assertEquals("pr-1", prMatch!!.id)
                    assertEquals("Fix collation", prMatch.title)

                    // Verify search_history, download_tasks, and saved_replies preservation.
                    val recentHistory = migratedDb.searchHistoryDao().observeRecent(limit = 10).first()
                    assertEquals(listOf("kotlin", "room"), recentHistory.map { it.query })

                    val allDownloads = migratedDb.downloadDao().observeAllTasks().first()
                    assertEquals(listOf("dl-2", "dl-1"), allDownloads.map { it.id })

                    val activeDownloads = migratedDb.downloadDao().getTasksByStatuses(listOf("QUEUED", "RUNNING"))
                    assertEquals(listOf("dl-1", "dl-2"), activeDownloads.map { it.id })

                    val savedReplies = migratedDb.savedReplyDao().observeAll().first()
                    assertEquals(1, savedReplies.size)
                    assertEquals("LGTM", savedReplies.first().title)

                    // Verify migrated activity_events rows default targetKind and targetJson.
                    val activityEvents = migratedDb.homeCacheDao().getActivityEventsOnce()
                    assertEquals(1, activityEvents.size)
                    assertEquals("evt-1", activityEvents.first().id)
                    assertEquals("#42", activityEvents.first().targetRef)
                    assertEquals("REPOSITORY", activityEvents.first().targetKind)
                    assertEquals(null, activityEvents.first().targetJson)

                    // Verify MIGRATION_13_14 allows persisting targetJson on activity_events.
                    val targetJson =
                        """{"type":"com.lithub.android.core.model.EventTarget.PullRequest",""" +
                            """"number":42,"commentId":99}"""
                    val typedActivityRow =
                        activityEvents.first().copy(
                            id = "evt-2",
                            orderIndex = 1,
                            targetKind = "PULL_REQUEST",
                            targetJson = targetJson,
                        )
                    migratedDb.homeCacheDao().upsertActivityEvents(listOf(typedActivityRow))
                    val updatedActivityEvents = migratedDb.homeCacheDao().getActivityEventsOnce()
                    assertEquals(2, updatedActivityEvents.size)
                    assertEquals(null, updatedActivityEvents[0].targetJson)
                    assertEquals(typedActivityRow.targetJson, updatedActivityEvents[1].targetJson)

                    // Verify EXPLAIN QUERY PLAN on the upgraded v8->v9 database uses all new/rebuilt indexes.
                    assertIndexedQueryPlans(migratedDb.openHelper.readableDatabase)
                } finally {
                    migratedDb.close()
                }
            } finally {
                dbFile.delete()
                File("${dbFile.path}-wal").delete()
                File("${dbFile.path}-shm").delete()
            }
        }

    @Test
    fun `MIGRATION_9_10 preserves following_events with null targetJson and supports writing it`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val dbName = "migration_9_10_test_${UUID.randomUUID()}.db"
            val dbFile = context.getDatabasePath(dbName)
            dbFile.parentFile?.mkdirs()

            try {
                // Seed a v8 database, migrate it to v9 using MIGRATION_8_9, and insert legacy following_events rows.
                createV8DatabaseFile(dbFile)
                val sqlite = SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READWRITE)
                try {
                    sqlite.execSQL(
                        """
                        INSERT INTO `following_events` (
                            `id`, `type`, `actorLogin`, `actorAvatarUrl`, `repoFullName`,
                            `summary`, `createdAt`, `orderIndex`
                        ) VALUES (
                            'legacy-evt-1', 'PullRequestEvent', 'octocat', 'https://avatars.example/o.png',
                            'octocat/hello-world', 'opened pull request #42 in octocat/hello-world', '2h', 0
                        )
                        """.trimIndent(),
                    )
                } finally {
                    sqlite.close()
                }

                // Open with Room using MIGRATION_8_9 + MIGRATION_9_10 and NO destructive fallback.
                val migratedDb =
                    Room
                        .databaseBuilder(context, LitHubDatabase::class.java, dbName)
                        .addMigrations(
                            LitHubDatabase.MIGRATION_8_9,
                            LitHubDatabase.MIGRATION_9_10,
                            LitHubDatabase.MIGRATION_10_11,
                            LitHubDatabase.MIGRATION_11_12,
                            LitHubDatabase.MIGRATION_12_13,
                            LitHubDatabase.MIGRATION_13_14,
                        ).allowMainThreadQueries()
                        .build()
                try {
                    val legacyRows = migratedDb.homeCacheDao().getFollowingEventsOnce()
                    assertEquals(1, legacyRows.size)
                    assertEquals("legacy-evt-1", legacyRows.first().id)
                    assertEquals("octocat/hello-world", legacyRows.first().repoFullName)
                    assertEquals(null, legacyRows.first().targetJson)

                    val updatedRow =
                        legacyRows.first().copy(
                            id = "typed-evt-2",
                            orderIndex = 1,
                            targetJson =
                                """{"type":"com.lithub.android.core.model.EventTarget.PullRequest","number":42}""",
                        )
                    migratedDb.homeCacheDao().upsertFollowingEvents(listOf(updatedRow))

                    val allRows = migratedDb.homeCacheDao().getFollowingEventsOnce()
                    assertEquals(2, allRows.size)
                    assertEquals(null, allRows[0].targetJson)
                    assertEquals(updatedRow.targetJson, allRows[1].targetJson)
                } finally {
                    migratedDb.close()
                }
            } finally {
                dbFile.delete()
                File("${dbFile.path}-wal").delete()
                File("${dbFile.path}-shm").delete()
            }
        }

    @Test
    fun `populated dataset query plans and before-vs-after timings show indexed execution`() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val v8DbFile = File(context.cacheDir, "bench_v8_${UUID.randomUUID()}.db")
            val v9Db =
                Room
                    .inMemoryDatabaseBuilder(context, LitHubDatabase::class.java)
                    .allowMainThreadQueries()
                    .build()

            val rowCount = 400
            try {
                val v8Sqlite = SQLiteDatabase.openOrCreateDatabase(v8DbFile, null)
                try {
                    createV8Schema(v8Sqlite)
                    seedRawV8Tables(v8Sqlite, rowCount)
                    seedDatabase(
                        v9Db,
                        repoCount = rowCount,
                        prCount = rowCount,
                        historyCount = rowCount,
                        downloadCount = rowCount,
                    )

                    val v9Readable = v9Db.openHelper.readableDatabase

                    // Verify v8 lacked the NOCASE/new indexes (full scans or temp B-trees).
                    val v8RepoPlan =
                        explainQueryPlan(
                            v8Sqlite,
                            "SELECT * FROM repos WHERE owner = ? COLLATE NOCASE AND name = ? COLLATE NOCASE LIMIT 1",
                            arrayOf("OWNER-350", "REPO-350"),
                        )
                    assertFalse(
                        "v8 repos query should bypass BINARY index: $v8RepoPlan",
                        v8RepoPlan.contains("USING INDEX"),
                    )

                    val v8PrPlan =
                        explainQueryPlan(
                            v8Sqlite,
                            "SELECT * FROM active_pull_requests " +
                                "WHERE repoFullName = ? COLLATE NOCASE AND number = ? LIMIT 1",
                            arrayOf("OWNER/REPO-350", "350"),
                        )
                    assertFalse("v8 PR query should scan table: $v8PrPlan", v8PrPlan.contains("USING INDEX"))

                    val v8HistoryPlan =
                        explainQueryPlan(
                            v8Sqlite,
                            "SELECT * FROM search_history ORDER BY updatedAtMs DESC LIMIT 20",
                            emptyArray(),
                        )
                    assertTrue(
                        "v8 search_history should require temp B-tree sort: $v8HistoryPlan",
                        v8HistoryPlan.contains("TEMP B-TREE"),
                    )

                    val v8DownloadAllPlan =
                        explainQueryPlan(
                            v8Sqlite,
                            "SELECT * FROM download_tasks ORDER BY createdAtMs DESC",
                            emptyArray(),
                        )
                    assertTrue(
                        "v8 download_tasks observeAll should require temp B-tree sort: $v8DownloadAllPlan",
                        v8DownloadAllPlan.contains("TEMP B-TREE"),
                    )

                    // Verify v9 uses indexes for all queries.
                    assertIndexedQueryPlans(v9Readable)

                    // Warmup + measure before (v8) vs after (v9) timings.
                    val iterations = 50
                    val repoSql =
                        "SELECT * FROM repos WHERE owner = ? COLLATE NOCASE AND name = ? COLLATE NOCASE LIMIT 1"
                    val prSql =
                        "SELECT * FROM active_pull_requests " +
                            "WHERE repoFullName = ? COLLATE NOCASE AND number = ? LIMIT 1"
                    val historySql = "SELECT * FROM search_history ORDER BY updatedAtMs DESC LIMIT 20"
                    val dlAllSql = "SELECT * FROM download_tasks ORDER BY createdAtMs DESC"
                    val dlStatusSql = "SELECT * FROM download_tasks WHERE status IN (?, ?) ORDER BY createdAtMs ASC"

                    repeat(10) {
                        runRawQuery(v8Sqlite, repoSql, arrayOf("OWNER-350", "REPO-350"))
                        runSupportQuery(v9Readable, repoSql, arrayOf("OWNER-350", "REPO-350"))
                        runRawQuery(v8Sqlite, prSql, arrayOf("OWNER/REPO-350", "350"))
                        runSupportQuery(v9Readable, prSql, arrayOf("OWNER/REPO-350", "350"))
                        runRawQuery(v8Sqlite, historySql, emptyArray())
                        runSupportQuery(v9Readable, historySql, emptyArray())
                        runRawQuery(v8Sqlite, dlAllSql, emptyArray())
                        runSupportQuery(v9Readable, dlAllSql, emptyArray())
                        runRawQuery(v8Sqlite, dlStatusSql, arrayOf("QUEUED", "RUNNING"))
                        runSupportQuery(v9Readable, dlStatusSql, arrayOf("QUEUED", "RUNNING"))
                    }

                    val v8RepoNs =
                        measureNanoTime {
                            repeat(iterations) { runRawQuery(v8Sqlite, repoSql, arrayOf("OWNER-350", "REPO-350")) }
                        }
                    val v9RepoNs =
                        measureNanoTime {
                            repeat(
                                iterations,
                            ) { runSupportQuery(v9Readable, repoSql, arrayOf("OWNER-350", "REPO-350")) }
                        }
                    val v8PrNs =
                        measureNanoTime {
                            repeat(iterations) { runRawQuery(v8Sqlite, prSql, arrayOf("OWNER/REPO-350", "350")) }
                        }
                    val v9PrNs =
                        measureNanoTime {
                            repeat(iterations) { runSupportQuery(v9Readable, prSql, arrayOf("OWNER/REPO-350", "350")) }
                        }
                    val v8HistoryNs =
                        measureNanoTime {
                            repeat(iterations) { runRawQuery(v8Sqlite, historySql, emptyArray()) }
                        }
                    val v9HistoryNs =
                        measureNanoTime {
                            repeat(iterations) { runSupportQuery(v9Readable, historySql, emptyArray()) }
                        }
                    val v8DlAllNs =
                        measureNanoTime {
                            repeat(iterations) { runRawQuery(v8Sqlite, dlAllSql, emptyArray()) }
                        }
                    val v9DlAllNs =
                        measureNanoTime {
                            repeat(iterations) { runSupportQuery(v9Readable, dlAllSql, emptyArray()) }
                        }
                    val v8DlStatusNs =
                        measureNanoTime {
                            repeat(iterations) { runRawQuery(v8Sqlite, dlStatusSql, arrayOf("QUEUED", "RUNNING")) }
                        }
                    val v9DlStatusNs =
                        measureNanoTime {
                            repeat(
                                iterations,
                            ) { runSupportQuery(v9Readable, dlStatusSql, arrayOf("QUEUED", "RUNNING")) }
                        }

                    println(
                        "Room index benchmark ($rowCount rows, $iterations iterations): " +
                            "repos(v8=${v8RepoNs / 1_000_000.0}ms vs v9=${v9RepoNs / 1_000_000.0}ms), " +
                            "activePr(v8=${v8PrNs / 1_000_000.0}ms vs v9=${v9PrNs / 1_000_000.0}ms), " +
                            "searchHistory(v8=${v8HistoryNs / 1_000_000.0}ms vs v9=${v9HistoryNs / 1_000_000.0}ms), " +
                            "downloadAll(v8=${v8DlAllNs / 1_000_000.0}ms vs v9=${v9DlAllNs / 1_000_000.0}ms), " +
                            "downloadByStatus(" +
                            "v8=${v8DlStatusNs / 1_000_000.0}ms vs v9=${v9DlStatusNs / 1_000_000.0}ms)",
                    )

                    // Confirm case-insensitive DAO results on populated v9 dataset.
                    val matchedRepo = v9Db.repoDao().getByFullName("OWNER-350", "REPO-350")
                    assertNotNull(matchedRepo)
                    assertEquals("repo-350", matchedRepo!!.id)

                    val matchedPr = v9Db.homeCacheDao().observeActivePrByKey("OWNER/REPO-350", 350).first()
                    assertNotNull(matchedPr)
                    assertEquals("pr-350", matchedPr!!.id)
                } finally {
                    v8Sqlite.close()
                }
            } finally {
                v9Db.close()
                v8DbFile.delete()
            }
        }

    private fun assertIndexedQueryPlans(db: SupportSQLiteDatabase) {
        val repoPlan =
            explainQueryPlan(
                db,
                "SELECT * FROM repos WHERE owner = ? COLLATE NOCASE AND name = ? COLLATE NOCASE LIMIT 1",
                arrayOf("XIHALE", "LITHUB-1"),
            )
        assertTrue(
            "Expected repos lookup to use index_repos_owner_name, got: $repoPlan",
            repoPlan.contains("USING INDEX index_repos_owner_name"),
        )

        val prPlan =
            explainQueryPlan(
                db,
                "SELECT * FROM active_pull_requests WHERE repoFullName = ? COLLATE NOCASE AND number = ? LIMIT 1",
                arrayOf("XIHALE/LITHUB-1", 1),
            )
        assertTrue(
            "Expected active_pull_requests lookup to use index_active_pull_requests_repoFullName_number, got: $prPlan",
            prPlan.contains("USING INDEX index_active_pull_requests_repoFullName_number"),
        )

        val historyPlan =
            explainQueryPlan(
                db,
                "SELECT * FROM search_history ORDER BY updatedAtMs DESC LIMIT 20",
                emptyArray(),
            )
        assertTrue(
            "Expected search_history recent query to use index_search_history_updatedAtMs, got: $historyPlan",
            historyPlan.contains("USING INDEX index_search_history_updatedAtMs"),
        )
        assertFalse(
            "Expected search_history recent query to avoid TEMP B-TREE, got: $historyPlan",
            historyPlan.contains("TEMP B-TREE"),
        )

        val downloadAllPlan =
            explainQueryPlan(
                db,
                "SELECT * FROM download_tasks ORDER BY createdAtMs DESC",
                emptyArray(),
            )
        assertTrue(
            "Expected download_tasks observeAllTasks to use index_download_tasks_createdAtMs, got: $downloadAllPlan",
            downloadAllPlan.contains("USING INDEX index_download_tasks_createdAtMs"),
        )
        assertFalse(
            "Expected download_tasks observeAllTasks to avoid TEMP B-TREE, got: $downloadAllPlan",
            downloadAllPlan.contains("TEMP B-TREE"),
        )

        val downloadSingleStatusPlan =
            explainQueryPlan(
                db,
                "SELECT * FROM download_tasks WHERE status IN (?) ORDER BY createdAtMs ASC",
                arrayOf("QUEUED"),
            )
        assertTrue(
            "Expected single-status download_tasks query to use " +
                "index_download_tasks_status_createdAtMs, got: $downloadSingleStatusPlan",
            downloadSingleStatusPlan.contains("USING INDEX index_download_tasks_status_createdAtMs"),
        )
        assertFalse(
            "Expected single-status download_tasks query to avoid TEMP B-TREE, got: $downloadSingleStatusPlan",
            downloadSingleStatusPlan.contains("TEMP B-TREE"),
        )

        val downloadMultiStatusPlan =
            explainQueryPlan(
                db,
                "SELECT * FROM download_tasks WHERE status IN (?, ?) ORDER BY createdAtMs ASC",
                arrayOf("QUEUED", "RUNNING"),
            )
        assertTrue(
            "Expected multi-status download_tasks query to use a status index, got: $downloadMultiStatusPlan",
            downloadMultiStatusPlan.contains("USING INDEX index_download_tasks_status_"),
        )
    }

    private fun explainQueryPlan(
        db: SupportSQLiteDatabase,
        sql: String,
        bindArgs: Array<Any>,
    ): String {
        val details = mutableListOf<String>()
        db.query("EXPLAIN QUERY PLAN $sql", bindArgs).use { cursor ->
            val detailIdx = cursor.getColumnIndex("detail").takeIf { it >= 0 } ?: (cursor.columnCount - 1)
            while (cursor.moveToNext()) {
                details.add(cursor.getString(detailIdx))
            }
        }
        return details.joinToString(" | ")
    }

    private fun explainQueryPlan(
        db: SQLiteDatabase,
        sql: String,
        bindArgs: Array<String>,
    ): String {
        val details = mutableListOf<String>()
        db.rawQuery("EXPLAIN QUERY PLAN $sql", bindArgs).use { cursor ->
            val detailIdx = cursor.getColumnIndex("detail").takeIf { it >= 0 } ?: (cursor.columnCount - 1)
            while (cursor.moveToNext()) {
                details.add(cursor.getString(detailIdx))
            }
        }
        return details.joinToString(" | ")
    }

    private fun runRawQuery(
        db: SQLiteDatabase,
        sql: String,
        args: Array<String>,
    ): Int {
        var count = 0
        db.rawQuery(sql, args).use { cursor ->
            while (cursor.moveToNext()) count++
        }
        return count
    }

    private fun runSupportQuery(
        db: SupportSQLiteDatabase,
        sql: String,
        args: Array<Any>,
    ): Int {
        var count = 0
        db.query(sql, args).use { cursor ->
            while (cursor.moveToNext()) count++
        }
        return count
    }

    private suspend fun seedDatabase(
        db: LitHubDatabase,
        repoCount: Int,
        prCount: Int,
        historyCount: Int,
        downloadCount: Int,
    ) {
        val repos =
            List(repoCount) { i ->
                RepoEntity(
                    id = "repo-$i",
                    owner = "Owner-$i",
                    name = "Repo-$i",
                    description = "Desc $i",
                    primaryLanguage = "Kotlin",
                    languageColorHex = 0xFFA97BFFL,
                    starsCount = i,
                    forksCount = i / 2,
                    openIssuesCount = 1,
                    openPrsCount = 1,
                    defaultBranch = "main",
                    isStarred = false,
                    isPinned = i < 3,
                    isPrivate = false,
                    updatedAtRelative = "1h ago",
                    readmePreview = "README $i",
                )
            }
        db.repoDao().replaceAll(repos)

        val prs =
            List(prCount) { i ->
                ActivePrEntity(
                    id = "pr-$i",
                    repoFullName = "Owner/Repo-$i",
                    number = i,
                    title = "PR #$i",
                    body = "Body $i",
                    authorLogin = "octocat",
                    authorAvatarUrl = "https://example.com/a.png",
                    state = "OPEN",
                    sourceBranch = "feat-$i",
                    targetBranch = "main",
                    createdAtRelative = "1h ago",
                    additions = 10,
                    deletions = 2,
                    changedFilesCount = 1,
                    checksPassed = 1,
                    checksTotal = 1,
                    checksStatus = "SUCCESS",
                    labelsJoined = "",
                    isDraft = false,
                    orderIndex = i,
                )
            }
        db.homeCacheDao().replaceActivePrs(prs)

        for (i in 0 until historyCount) {
            db.searchHistoryDao().upsert(
                SearchHistoryEntity(
                    query = "query-$i",
                    scope = "repos",
                    updatedAtMs = 1_000L + i,
                ),
            )
        }

        val statuses = listOf("QUEUED", "RUNNING", "COMPLETED", "FAILED")
        for (i in 0 until downloadCount) {
            db.downloadDao().upsertTask(
                DownloadTaskEntity(
                    id = "dl-$i",
                    url = "https://example.com/file-$i.apk",
                    resolvedUrl = null,
                    fileName = "file-$i.apk",
                    partFilePath = "/tmp/file-$i.part",
                    savedUri = null,
                    mimeType = "application/octet-stream",
                    etag = null,
                    lastModified = null,
                    totalBytes = 1024L,
                    downloadedBytes = 0L,
                    threadCount = 1,
                    supportsRange = true,
                    expectedSha256 = null,
                    overwriteExisting = false,
                    status = statuses[i % statuses.size],
                    errorMessage = null,
                    notificationId = i,
                    createdAtMs = 1_000L + i,
                    updatedAtMs = 2_000L + i,
                ),
            )
        }
    }

    private fun createV8DatabaseFile(dbFile: File) {
        val db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            createV8Schema(db)
            db.execSQL(
                """
                INSERT INTO `repos` VALUES (
                    'repo-1', 'OctoCat', 'Hello-World', 'Sample repo', 'Kotlin',
                    0, 500, 100, 5, 2, 'main', 1, 1, 0, '1h ago', '# Hello'
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO `repos` VALUES (
                    'repo-2', 'Xihale', 'LitHub', 'Android client', 'Kotlin',
                    0, 200, 20, 3, 1, 'main', 0, 0, 0, '2h ago', '# LitHub'
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO `active_pull_requests` VALUES (
                    'pr-1', 'OctoCat/Hello-World', 42, 'Fix collation', 'Body 1',
                    'octocat', 'https://example.com/1.png', 'OPEN', 'feat/1', 'main',
                    '1h ago', 10, 2, 1, 1, 1, 'SUCCESS', '', 0, 0
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO `active_pull_requests` VALUES (
                    'pr-2', 'Xihale/LitHub', 7, 'Add index', 'Body 2',
                    'xihale', 'https://example.com/2.png', 'OPEN', 'feat/2', 'main',
                    '2h ago', 20, 4, 2, 2, 2, 'SUCCESS', '', 0, 1
                )
                """.trimIndent(),
            )
            db.execSQL("INSERT INTO `search_history` (`query`, `scope`, `updatedAtMs`) VALUES ('room', 'repos', 1000)")
            db.execSQL(
                "INSERT INTO `search_history` (`query`, `scope`, `updatedAtMs`) VALUES ('kotlin', 'repos', 2000)",
            )
            db.execSQL(
                "INSERT INTO `saved_replies` (`title`, `body`, `updatedAtMs`) VALUES ('LGTM', 'Looks good!', 3000)",
            )
            db.execSQL(
                """
                INSERT INTO `activity_events` VALUES (
                    'evt-1', 'octocat', 'commented on', 'OctoCat/Hello-World', '#42', '5m ago', 0
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO `download_tasks` VALUES (
                    'dl-1', 'https://example.com/1.apk', NULL, '1.apk', '/tmp/1.part',
                    NULL, 'application/octet-stream', NULL, NULL, 1000, 100, 1, 1,
                    NULL, 0, 'QUEUED', NULL, 1, 1000, 1500
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO `download_tasks` VALUES (
                    'dl-2', 'https://example.com/2.apk', NULL, '2.apk', '/tmp/2.part',
                    NULL, 'application/octet-stream', NULL, NULL, 2000, 500, 1, 1,
                    NULL, 0, 'RUNNING', NULL, 2, 2000, 2500
                )
                """.trimIndent(),
            )
            db.version = 8
        } finally {
            db.close()
        }
    }

    private fun createV8Schema(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `repos` (
                `id` TEXT NOT NULL, `owner` TEXT NOT NULL, `name` TEXT NOT NULL,
                `description` TEXT NOT NULL, `primaryLanguage` TEXT NOT NULL,
                `languageColorHex` INTEGER NOT NULL, `starsCount` INTEGER NOT NULL,
                `forksCount` INTEGER NOT NULL, `openIssuesCount` INTEGER NOT NULL,
                `openPrsCount` INTEGER NOT NULL, `defaultBranch` TEXT NOT NULL,
                `isStarred` INTEGER NOT NULL, `isPinned` INTEGER NOT NULL,
                `isPrivate` INTEGER NOT NULL, `updatedAtRelative` TEXT NOT NULL,
                `readmePreview` TEXT NOT NULL, PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_repos_owner_name` ON `repos` (`owner`, `name`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_repos_isPinned_starsCount` ON `repos` (`isPinned`, `starsCount`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `notifications` (
                `id` TEXT NOT NULL, `repoFullName` TEXT NOT NULL, `title` TEXT NOT NULL,
                `subjectType` TEXT NOT NULL, `subjectNumber` INTEGER, `reason` TEXT NOT NULL,
                `authorLogin` TEXT NOT NULL, `updatedAtRelative` TEXT NOT NULL,
                `isUnread` INTEGER NOT NULL, `isSaved` INTEGER NOT NULL, `isDone` INTEGER NOT NULL,
                `groupSection` TEXT NOT NULL, `subjectUrl` TEXT, `latestCommentUrl` TEXT,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_notifications_isDone_isUnread` " +
                "ON `notifications` (`isDone`, `isUnread`)",
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `active_pull_requests` (
                `id` TEXT NOT NULL, `repoFullName` TEXT NOT NULL, `number` INTEGER NOT NULL,
                `title` TEXT NOT NULL, `body` TEXT NOT NULL, `authorLogin` TEXT NOT NULL,
                `authorAvatarUrl` TEXT NOT NULL, `state` TEXT NOT NULL,
                `sourceBranch` TEXT NOT NULL, `targetBranch` TEXT NOT NULL,
                `createdAtRelative` TEXT NOT NULL, `additions` INTEGER NOT NULL,
                `deletions` INTEGER NOT NULL, `changedFilesCount` INTEGER NOT NULL,
                `checksPassed` INTEGER NOT NULL, `checksTotal` INTEGER NOT NULL,
                `checksStatus` TEXT NOT NULL, `labelsJoined` TEXT NOT NULL,
                `isDraft` INTEGER NOT NULL, `orderIndex` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_active_pull_requests_orderIndex` " +
                "ON `active_pull_requests` (`orderIndex`)",
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `activity_events` (
                `id` TEXT NOT NULL, `actorLogin` TEXT NOT NULL, `actionSummary` TEXT NOT NULL,
                `repoFullName` TEXT NOT NULL, `targetRef` TEXT NOT NULL,
                `timestampRelative` TEXT NOT NULL, `orderIndex` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_activity_events_orderIndex` ON `activity_events` (`orderIndex`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `following_events` (
                `id` TEXT NOT NULL, `type` TEXT NOT NULL, `actorLogin` TEXT NOT NULL,
                `actorAvatarUrl` TEXT NOT NULL, `repoFullName` TEXT NOT NULL,
                `summary` TEXT NOT NULL, `createdAt` TEXT NOT NULL, `orderIndex` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_following_events_orderIndex` ON `following_events` (`orderIndex`)",
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `cache_metadata` (
                `key` TEXT NOT NULL, `updatedAtMs` INTEGER NOT NULL, PRIMARY KEY(`key`)
            )
            """.trimIndent(),
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `search_history` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `query` TEXT NOT NULL, `scope` TEXT NOT NULL, `updatedAtMs` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_search_history_query_scope` " +
                "ON `search_history` (`query`, `scope`)",
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `saved_replies` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL, `body` TEXT NOT NULL, `updatedAtMs` INTEGER NOT NULL
            )
            """.trimIndent(),
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `offline_pending_actions` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `accountLogin` TEXT NOT NULL, `actionType` TEXT NOT NULL,
                `targetKey` TEXT NOT NULL, `payloadJson` TEXT NOT NULL,
                `status` TEXT NOT NULL, `retryCount` INTEGER NOT NULL,
                `createdAtMs` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_offline_pending_actions_accountLogin_status_createdAtMs` " +
                "ON `offline_pending_actions` (`accountLogin`, `status`, `createdAtMs`)",
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `download_tasks` (
                `id` TEXT NOT NULL, `url` TEXT NOT NULL, `resolvedUrl` TEXT,
                `fileName` TEXT NOT NULL, `partFilePath` TEXT NOT NULL,
                `savedUri` TEXT, `mimeType` TEXT, `etag` TEXT, `lastModified` TEXT,
                `totalBytes` INTEGER NOT NULL, `downloadedBytes` INTEGER NOT NULL,
                `threadCount` INTEGER NOT NULL, `supportsRange` INTEGER NOT NULL,
                `expectedSha256` TEXT, `overwriteExisting` INTEGER NOT NULL,
                `status` TEXT NOT NULL, `errorMessage` TEXT, `notificationId` INTEGER NOT NULL,
                `createdAtMs` INTEGER NOT NULL, `updatedAtMs` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_download_tasks_url` ON `download_tasks` (`url`)")
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_download_tasks_status_updatedAtMs` " +
                "ON `download_tasks` (`status`, `updatedAtMs`)",
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `download_chunks` (
                `taskId` TEXT NOT NULL, `chunkIndex` INTEGER NOT NULL,
                `startByte` INTEGER NOT NULL, `endByte` INTEGER NOT NULL,
                `downloadedBytes` INTEGER NOT NULL,
                PRIMARY KEY(`taskId`, `chunkIndex`),
                FOREIGN KEY(`taskId`) REFERENCES `download_tasks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_download_chunks_taskId` ON `download_chunks` (`taskId`)")

        db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)")
        db.execSQL(
            "INSERT OR REPLACE INTO room_master_table (id, identity_hash) " +
                "VALUES(42, '91236a8a3759958cab89cf1c861fa67c')",
        )
    }

    private fun seedRawV8Tables(
        db: SQLiteDatabase,
        rowCount: Int,
    ) {
        val statuses = listOf("QUEUED", "RUNNING", "COMPLETED", "FAILED")
        db.beginTransaction()
        try {
            for (i in 0 until rowCount) {
                db.execSQL(
                    "INSERT INTO `repos` VALUES (?, ?, ?, ?, 'Kotlin', 0, ?, ?, 1, 1, 'main', 0, ?, 0, '1h ago', ?)",
                    arrayOf<Any>(
                        "repo-$i",
                        "Owner-$i",
                        "Repo-$i",
                        "Desc $i",
                        i,
                        i / 2,
                        if (i < 3) 1 else 0,
                        "README $i",
                    ),
                )
                db.execSQL(
                    "INSERT INTO `active_pull_requests` VALUES (?, ?, ?, ?, ?, 'octocat', " +
                        "'https://example.com/a.png', 'OPEN', ?, 'main', '1h ago', " +
                        "10, 2, 1, 1, 1, 'SUCCESS', '', 0, ?)",
                    arrayOf<Any>("pr-$i", "Owner/Repo-$i", i, "PR #$i", "Body $i", "feat-$i", i),
                )
                db.execSQL(
                    "INSERT INTO `search_history` (`query`, `scope`, `updatedAtMs`) VALUES (?, 'repos', ?)",
                    arrayOf<Any>("query-$i", 1_000L + i),
                )
                db.execSQL(
                    "INSERT INTO `download_tasks` VALUES (?, ?, NULL, ?, ?, NULL, 'application/octet-stream', " +
                        "NULL, NULL, 1024, 0, 1, 1, NULL, 0, ?, NULL, ?, ?, ?)",
                    arrayOf<Any>(
                        "dl-$i",
                        "https://example.com/file-$i.apk",
                        "file-$i.apk",
                        "/tmp/file-$i.part",
                        statuses[i % statuses.size],
                        i,
                        1_000L + i,
                        2_000L + i,
                    ),
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
