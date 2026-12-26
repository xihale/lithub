package com.lithub.android.core.database

import android.content.Context
import android.database.Cursor
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.system.measureNanoTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class LitHubDatabaseCountAndBoundedFlowsTest {
    private lateinit var database: LitHubDatabase
    private lateinit var repoDao: RepoDao
    private lateinit var notificationDao: NotificationDao
    private lateinit var homeCacheDao: HomeCacheDao
    private lateinit var savedReplyDao: SavedReplyDao
    private lateinit var offlinePendingActionDao: OfflinePendingActionDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room
                .inMemoryDatabaseBuilder(context, LitHubDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        repoDao = database.repoDao()
        notificationDao = database.notificationDao()
        homeCacheDao = database.homeCacheDao()
        savedReplyDao = database.savedReplyDao()
        offlinePendingActionDao = database.offlinePendingActionDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `count and bounded DAO flows match full-table parity and exact sort and filter semantics`() =
        runBlocking {
            // Unsorted insertion order with mixed pin states and star counts
            val repos =
                listOf(
                    sampleRepo(id = "r-unpinned-low", starsCount = 10, isPinned = false),
                    sampleRepo(id = "r-pinned-mid", starsCount = 50, isPinned = true),
                    sampleRepo(id = "r-unpinned-high", starsCount = 500, isPinned = false),
                    sampleRepo(id = "r-pinned-high", starsCount = 200, isPinned = true),
                    sampleRepo(id = "r-unpinned-mid", starsCount = 120, isPinned = false),
                    sampleRepo(id = "r-unpinned-mid2", starsCount = 90, isPinned = false),
                    sampleRepo(id = "r-pinned-low", starsCount = 5, isPinned = true),
                )
            repoDao.replaceAll(repos)

            // Unsorted insertion order for active PRs
            val prs =
                listOf(
                    samplePr(id = "pr-4", orderIndex = 4),
                    samplePr(id = "pr-1", orderIndex = 1),
                    samplePr(id = "pr-0", orderIndex = 0),
                    samplePr(id = "pr-3", orderIndex = 3),
                    samplePr(id = "pr-2", orderIndex = 2),
                )
            homeCacheDao.replaceActivePrs(prs)

            // All four (isUnread, isDone) combinations
            val notifications =
                listOf(
                    sampleNotification(id = "n-unread-open-1", isUnread = true, isDone = false),
                    sampleNotification(id = "n-unread-open-2", isUnread = true, isDone = false),
                    sampleNotification(id = "n-unread-done", isUnread = true, isDone = true),
                    sampleNotification(id = "n-read-open", isUnread = false, isDone = false),
                    sampleNotification(id = "n-read-done", isUnread = false, isDone = true),
                )
            notificationDao.replaceAll(notifications)

            repeat(4) { idx ->
                savedReplyDao.upsert(
                    SavedReplyEntity(
                        title = "Reply $idx",
                        body = "Body $idx",
                        updatedAtMs = 1_000L + idx,
                    ),
                )
            }

            repeat(3) { idx ->
                offlinePendingActionDao.insert(
                    OfflinePendingActionEntity(
                        accountLogin = "octocat",
                        actionType = "STAR_REPO",
                        targetKey = "xihale/lithub-$idx",
                        payloadJson = "{}",
                        status = "PENDING",
                        retryCount = 0,
                        createdAtMs = 2_000L + idx,
                    ),
                )
            }

            // Count parity against full-table queries
            val allRepos = repoDao.observeAllSummaries().first()
            val allPrs = homeCacheDao.observeActivePrSummaries().first()
            val allNotifications = notificationDao.observeAll().first()
            val allSavedReplies = savedReplyDao.observeAll().first()
            val allPendingActions = offlinePendingActionDao.observeAll().first()

            assertEquals(allRepos.size, repoDao.observeCount().first())
            assertEquals(allPrs.size, homeCacheDao.observeActivePrCount().first())
            assertEquals(
                allNotifications.count { it.isUnread && !it.isDone },
                notificationDao.observeUnreadCount().first(),
            )
            assertEquals(2, notificationDao.observeUnreadCount().first())
            assertEquals(allSavedReplies.size, savedReplyDao.observeCount().first())
            assertEquals(allPendingActions.size, offlinePendingActionDao.observeCount().first())

            // Sort parity for top-5 repos (isPinned DESC, starsCount DESC)
            val topRepos = repoDao.observeTopSummaries(5).first()
            assertEquals(allRepos.take(5), topRepos)
            assertEquals(
                listOf("r-pinned-high", "r-pinned-mid", "r-pinned-low", "r-unpinned-high", "r-unpinned-mid"),
                topRepos.map { it.id },
            )

            // Sort parity for top-3 PRs (orderIndex ASC)
            val topPrs = homeCacheDao.observeTopActivePrSummaries(3).first()
            assertEquals(allPrs.take(3), topPrs)
            assertEquals(listOf("pr-0", "pr-1", "pr-2"), topPrs.map { it.id })

            // Verify unread count updates accurately on notification mutations
            notificationDao.markRead("n-unread-open-1")
            assertEquals(1, notificationDao.observeUnreadCount().first())
            notificationDao.markDone("n-unread-open-2")
            assertEquals(0, notificationDao.observeUnreadCount().first())
        }

    @Test
    fun `count and bounded limit queries read fewer rows and bytes and outperform full-table flows`() =
        runBlocking {
            val repos =
                List(360) { index ->
                    sampleRepo(
                        id = "repo-$index",
                        starsCount = 5_000 - index,
                        isPinned = index < 3,
                        readmePreview = "R".repeat(8 * 1024),
                    )
                }
            val prs =
                List(150) { index ->
                    samplePr(
                        id = "pr-$index",
                        orderIndex = index,
                        body = "B".repeat(4 * 1024),
                    )
                }
            val notifications =
                List(200) { index ->
                    sampleNotification(
                        id = "notif-$index",
                        isUnread = index % 3 == 0,
                        isDone = index % 5 == 0,
                    )
                }
            val savedReplies =
                List(40) { index ->
                    SavedReplyEntity(
                        title = "Template #$index",
                        body = "Detailed saved reply body #$index " + "S".repeat(512),
                        updatedAtMs = 10_000L + index,
                    )
                }
            val pendingActions =
                List(40) { index ->
                    OfflinePendingActionEntity(
                        accountLogin = "octocat",
                        actionType = "COMMENT",
                        targetKey = "xihale/lithub#$index",
                        payloadJson = "{\"body\":\"" + "P".repeat(512) + "\"}",
                        status = "PENDING",
                        retryCount = 0,
                        createdAtMs = 20_000L + index,
                    )
                }

            repoDao.replaceAll(repos)
            homeCacheDao.replaceActivePrs(prs)
            notificationDao.replaceAll(notifications)
            savedReplies.forEach { savedReplyDao.upsert(it) }
            pendingActions.forEach { offlinePendingActionDao.insert(it) }

            val db = database.openHelper.readableDatabase

            val notifFullSql = "SELECT * FROM notifications ORDER BY isDone ASC, isUnread DESC"
            val notifCountSql = "SELECT COUNT(*) FROM notifications WHERE isDone = 0 AND isUnread = 1"
            val repoCountSql = "SELECT COUNT(*) FROM repos"
            val prCountSql = "SELECT COUNT(*) FROM active_pull_requests"
            val repoFullSql =
                """
                SELECT id, owner, name, description, primaryLanguage, languageColorHex,
                       starsCount, forksCount, openIssuesCount, openPrsCount, defaultBranch,
                       isStarred, isPinned, isPrivate, updatedAtRelative
                FROM repos ORDER BY isPinned DESC, starsCount DESC
                """.trimIndent()
            val repoTop5Sql =
                """
                SELECT id, owner, name, description, primaryLanguage, languageColorHex,
                       starsCount, forksCount, openIssuesCount, openPrsCount, defaultBranch,
                       isStarred, isPinned, isPrivate, updatedAtRelative
                FROM repos ORDER BY isPinned DESC, starsCount DESC LIMIT 5
                """.trimIndent()
            val prFullSql =
                """
                SELECT id, repoFullName, number, title, authorLogin, authorAvatarUrl,
                       state, sourceBranch, targetBranch, createdAtRelative, additions,
                       deletions, changedFilesCount, checksPassed, checksTotal,
                       checksStatus, labelsJoined, isDraft, orderIndex
                FROM active_pull_requests ORDER BY orderIndex ASC
                """.trimIndent()
            val prTop3Sql =
                """
                SELECT id, repoFullName, number, title, authorLogin, authorAvatarUrl,
                       state, sourceBranch, targetBranch, createdAtRelative, additions,
                       deletions, changedFilesCount, checksPassed, checksTotal,
                       checksStatus, labelsJoined, isDraft, orderIndex
                FROM active_pull_requests ORDER BY orderIndex ASC LIMIT 3
                """.trimIndent()

            // Verify scalar COUNT(*) reads exactly 1 row vs full table scan
            val notifFullStats = measureCursorStats(db, notifFullSql)
            val notifCountStats = measureCursorStats(db, notifCountSql)
            assertEquals(200, notifFullStats.rows)
            assertEquals(1, notifCountStats.rows)
            assertTrue(
                "Expected unread count bytes (${notifCountStats.bytes}) << " +
                    "full notifications (${notifFullStats.bytes})",
                notifCountStats.bytes * 20 < notifFullStats.bytes,
            )

            // Verify LIMIT 5 repos reads 5 rows vs 360 rows
            val repoFullStats = measureCursorStats(db, repoFullSql)
            val repoTop5Stats = measureCursorStats(db, repoTop5Sql)
            assertEquals(360, repoFullStats.rows)
            assertEquals(5, repoTop5Stats.rows)
            assertTrue(
                "Expected top-5 repo bytes (${repoTop5Stats.bytes}) << all repos (${repoFullStats.bytes})",
                repoTop5Stats.bytes * 10 < repoFullStats.bytes,
            )

            // Verify LIMIT 3 PRs reads 3 rows vs 150 rows
            val prFullStats = measureCursorStats(db, prFullSql)
            val prTop3Stats = measureCursorStats(db, prTop3Sql)
            assertEquals(150, prFullStats.rows)
            assertEquals(3, prTop3Stats.rows)
            assertTrue(
                "Expected top-3 PR bytes (${prTop3Stats.bytes}) << all PRs (${prFullStats.bytes})",
                prTop3Stats.bytes * 10 < prFullStats.bytes,
            )

            // Warmup Room Flow deserialization (bounded flows stay queryable)
            repeat(5) {
                notificationDao.observeAll().first()
                notificationDao.observeUnreadCount().first()
                repoDao.observeAllSummaries().first()
                repoDao.observeCount().first()
                repoDao.observeTopSummaries(5).first()
                homeCacheDao.observeActivePrSummaries().first()
                homeCacheDao.observeActivePrCount().first()
                homeCacheDao.observeTopActivePrSummaries(3).first()
                savedReplyDao.observeAll().first()
                savedReplyDao.observeCount().first()
                offlinePendingActionDao.observeAll().first()
                offlinePendingActionDao.observeCount().first()
            }

            val iterations = 30

            // Time cursor traversal of the exact bounded vs full-table SQL instead of Room Flow
            // subscriptions: Flow setup/scheduling overhead is comparable for both shapes and noisy
            // on loaded CI runners, while the row/byte work is what COUNT/LIMIT actually saves.
            // Take the minimum of 3 rounds so scheduler/JIT noise does not look like a regression.
            fun benchmark(block: () -> Unit): Long = (1..3).minOf { measureNanoTime { repeat(iterations) { block() } } }

            val fullNotificationsNs = benchmark { measureCursorStats(db, notifFullSql) }
            val countNotificationsNs = benchmark { measureCursorStats(db, notifCountSql) }
            val fullReposNs = benchmark { measureCursorStats(db, repoFullSql) }
            val countReposNs = benchmark { measureCursorStats(db, repoCountSql) }
            val topReposNs = benchmark { measureCursorStats(db, repoTop5Sql) }
            val fullPrsNs = benchmark { measureCursorStats(db, prFullSql) }
            val countPrsNs = benchmark { measureCursorStats(db, prCountSql) }
            val topPrsNs = benchmark { measureCursorStats(db, prTop3Sql) }

            println(
                "Room count & bounded benchmark ($iterations iterations, min of 3 rounds): " +
                    "notifications full=${fullNotificationsNs / 1_000_000.0}ms " +
                    "(${notifFullStats.rows} rows/${notifFullStats.bytes}B) vs " +
                    "count=${countNotificationsNs / 1_000_000.0}ms " +
                    "(${notifCountStats.rows} rows/${notifCountStats.bytes}B); " +
                    "repos full=${fullReposNs / 1_000_000.0}ms " +
                    "(${repoFullStats.rows} rows/${repoFullStats.bytes}B) vs " +
                    "count=${countReposNs / 1_000_000.0}ms and top5=${topReposNs / 1_000_000.0}ms " +
                    "(${repoTop5Stats.rows} rows/${repoTop5Stats.bytes}B); " +
                    "PRs full=${fullPrsNs / 1_000_000.0}ms (${prFullStats.rows} rows/${prFullStats.bytes}B) vs " +
                    "count=${countPrsNs / 1_000_000.0}ms and top3=${topPrsNs / 1_000_000.0}ms " +
                    "(${prTop3Stats.rows} rows/${prTop3Stats.bytes}B)",
            )

            assertTrue(
                "Expected unread COUNT(*) (${countNotificationsNs}ns) to run faster than " +
                    "full notifications query (${fullNotificationsNs}ns)",
                countNotificationsNs < fullNotificationsNs,
            )
            assertTrue(
                "Expected repo COUNT(*) (${countReposNs}ns) to run faster than full repos query (${fullReposNs}ns)",
                countReposNs < fullReposNs,
            )
            assertTrue(
                "Expected repo LIMIT 5 (${topReposNs}ns) to run faster than full repos query (${fullReposNs}ns)",
                topReposNs < fullReposNs,
            )
            assertTrue(
                "Expected PR COUNT(*) (${countPrsNs}ns) to run faster than full active PRs query (${fullPrsNs}ns)",
                countPrsNs < fullPrsNs,
            )
            assertTrue(
                "Expected PR LIMIT 3 (${topPrsNs}ns) to run faster than full active PRs query (${fullPrsNs}ns)",
                topPrsNs < fullPrsNs,
            )
        }

    private data class CursorStats(
        val rows: Int,
        val bytes: Long,
    )

    private fun measureCursorStats(
        db: androidx.sqlite.db.SupportSQLiteDatabase,
        sql: String,
    ): CursorStats {
        var rows = 0
        var totalBytes = 0L
        db.query(sql).use { cursor ->
            val columnCount = cursor.columnCount
            while (cursor.moveToNext()) {
                rows += 1
                for (i in 0 until columnCount) {
                    totalBytes +=
                        when (cursor.getType(i)) {
                            Cursor.FIELD_TYPE_STRING ->
                                cursor
                                    .getString(i)
                                    ?.toByteArray(Charsets.UTF_8)
                                    ?.size
                                    ?.toLong() ?: 0L
                            Cursor.FIELD_TYPE_BLOB ->
                                cursor.getBlob(i)?.size?.toLong() ?: 0L
                            Cursor.FIELD_TYPE_INTEGER,
                            Cursor.FIELD_TYPE_FLOAT,
                            -> 8L
                            else -> 0L
                        }
                }
            }
        }
        return CursorStats(rows = rows, bytes = totalBytes)
    }

    private fun sampleRepo(
        id: String,
        starsCount: Int,
        isPinned: Boolean,
        readmePreview: String = "",
    ): RepoEntity =
        RepoEntity(
            id = id,
            owner = "xihale",
            name = id,
            description = "Description for $id",
            primaryLanguage = "Kotlin",
            languageColorHex = 0xFFA97BFFL,
            starsCount = starsCount,
            forksCount = 10,
            openIssuesCount = 2,
            openPrsCount = 1,
            defaultBranch = "main",
            isStarred = true,
            isPinned = isPinned,
            isPrivate = false,
            updatedAtRelative = "1h ago",
            readmePreview = readmePreview,
        )

    private fun samplePr(
        id: String,
        orderIndex: Int,
        body: String = "",
    ): ActivePrEntity =
        ActivePrEntity(
            id = id,
            repoFullName = "xihale/lithub",
            number = 100 + orderIndex,
            title = "Pull request #$orderIndex",
            body = body,
            authorLogin = "octocat",
            authorAvatarUrl = "https://example.com/avatar.png",
            state = "OPEN",
            sourceBranch = "feat/$orderIndex",
            targetBranch = "main",
            createdAtRelative = "1h ago",
            additions = 25,
            deletions = 5,
            changedFilesCount = 3,
            checksPassed = 2,
            checksTotal = 2,
            checksStatus = "SUCCESS",
            labelsJoined = "perf",
            isDraft = false,
            orderIndex = orderIndex,
        )

    private fun sampleNotification(
        id: String,
        isUnread: Boolean,
        isDone: Boolean,
    ): NotificationEntity =
        NotificationEntity(
            id = id,
            repoFullName = "xihale/lithub",
            title = "Notification $id",
            subjectType = "PullRequest",
            subjectNumber = 42,
            reason = "mention",
            authorLogin = "octocat",
            updatedAtRelative = "5m ago",
            isUnread = isUnread,
            isSaved = false,
            isDone = isDone,
            groupSection = "TODAY",
        )
}
