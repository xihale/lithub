package com.lithub.android.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.system.measureNanoTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class LitHubDatabaseProjectionBenchmarkTest {
    private lateinit var database: LitHubDatabase
    private lateinit var repoDao: RepoDao
    private lateinit var notificationDao: NotificationDao
    private lateinit var homeCacheDao: HomeCacheDao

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
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `projection queries omit large blobs, preserve detail fallbacks, and outperform SELECT star`() =
        runBlocking {
            val repoReadme = "# Repository README\n" + "R".repeat(30 * 1024)
            val prBody = "## Pull Request Description\n" + "B".repeat(15 * 1024)

            val repos =
                List(50) { index ->
                    RepoEntity(
                        id = "repo-$index",
                        owner = "xihale",
                        name = "lithub-$index",
                        description = "Repository description $index",
                        primaryLanguage = "Kotlin",
                        languageColorHex = 0xFFA97BFFL,
                        starsCount = 1_000 - index,
                        forksCount = 100 + index,
                        openIssuesCount = 10 + index,
                        openPrsCount = 2,
                        defaultBranch = "main",
                        isStarred = index % 2 == 0,
                        isPinned = index < 5,
                        isPrivate = false,
                        updatedAtRelative = "2h ago",
                        readmePreview = repoReadme,
                    )
                }
            val prs =
                List(20) { index ->
                    ActivePrEntity(
                        id = "pr-$index",
                        repoFullName = "xihale/lithub-$index",
                        number = 100 + index,
                        title = "Optimize projection #$index",
                        body = prBody,
                        authorLogin = "octocat",
                        authorAvatarUrl = "https://example.com/avatar.png",
                        state = "OPEN",
                        sourceBranch = "feat/proj-$index",
                        targetBranch = "main",
                        createdAtRelative = "1h ago",
                        additions = 120,
                        deletions = 40,
                        changedFilesCount = 6,
                        checksPassed = 4,
                        checksTotal = 4,
                        checksStatus = "SUCCESS",
                        labelsJoined = "perf\u001Fdatabase",
                        isDraft = false,
                        orderIndex = index,
                    )
                }

            repoDao.replaceAll(repos)
            homeCacheDao.replaceActivePrs(prs)

            // Verify RepoSummaryProjection omits readmePreview while preserving all metadata and ordering.
            val repoSummaries = repoDao.observeAllSummaries().first()
            assertEquals(50, repoSummaries.size)
            assertEquals("repo-0", repoSummaries.first().id)
            assertEquals("lithub-0", repoSummaries.first().name)
            assertTrue(repoSummaries.first().isPinned)
            assertEquals(1_000, repoSummaries.first().starsCount)
            assertFalse(
                "RepoSummaryProjection must not declare readmePreview",
                RepoSummaryProjection::class.java.declaredFields.any { it.name == "readmePreview" },
            )

            // Verify single-item repo query still loads full 30 KB readmePreview.
            val fullRepo = repoDao.observeByFullName("XIHALE", "LITHUB-0").first()
            assertNotNull(fullRepo)
            assertEquals(repoReadme.length, fullRepo!!.readmePreview.length)

            // Verify ActivePrSummaryProjection omits body while preserving orderIndex ASC ordering.
            val prSummaries = homeCacheDao.observeActivePrSummaries().first()
            assertEquals(20, prSummaries.size)
            assertEquals((0 until 20).toList(), prSummaries.map { it.orderIndex })
            assertFalse(
                "ActivePrSummaryProjection must not declare body",
                ActivePrSummaryProjection::class.java.declaredFields.any { it.name == "body" },
            )

            // Verify single-item PR query loads full 15 KB body with case-insensitive repoFullName lookup.
            val fullPr = homeCacheDao.observeActivePrByKey("XIHALE/LITHUB-7", 107).first()
            assertNotNull(fullPr)
            assertEquals(prBody.length, fullPr!!.body.length)
            assertEquals("pr-7", fullPr.id)

            // Measure raw SQLite cursor byte volume for projection vs SELECT *.
            val db = database.openHelper.readableDatabase
            val fullRepoBytes =
                measureCursorPayloadBytes(
                    db,
                    "SELECT * FROM repos ORDER BY isPinned DESC, starsCount DESC",
                )
            val projectedRepoBytes =
                measureCursorPayloadBytes(
                    db,
                    """
                    SELECT id, owner, name, description, primaryLanguage, languageColorHex,
                           starsCount, forksCount, openIssuesCount, openPrsCount, defaultBranch,
                           isStarred, isPinned, isPrivate, updatedAtRelative
                    FROM repos ORDER BY isPinned DESC, starsCount DESC
                    """.trimIndent(),
                )
            val fullPrSql = "SELECT * FROM active_pull_requests ORDER BY orderIndex ASC"
            val projectedPrSql =
                """
                SELECT id, repoFullName, number, title, authorLogin, authorAvatarUrl,
                       state, sourceBranch, targetBranch, createdAtRelative, additions,
                       deletions, changedFilesCount, checksPassed, checksTotal,
                       checksStatus, labelsJoined, isDraft, orderIndex
                FROM active_pull_requests ORDER BY orderIndex ASC
                """.trimIndent()
            val fullPrBytes = measureCursorPayloadBytes(db, fullPrSql)
            val projectedPrBytes = measureCursorPayloadBytes(db, projectedPrSql)

            assertTrue(
                "Expected projected repos cursor bytes ($projectedRepoBytes) << full SELECT * ($fullRepoBytes)",
                projectedRepoBytes * 10 < fullRepoBytes,
            )
            assertTrue(
                "Expected projected PRs cursor bytes ($projectedPrBytes) << full SELECT * ($fullPrBytes)",
                projectedPrBytes * 10 < fullPrBytes,
            )

            // Warmup before timing Room Flow and SQLite cursor deserialization.
            repeat(5) {
                repoDao.observeAll().first()
                repoDao.observeAllSummaries().first()
                homeCacheDao.getActivePrsOnce()
                homeCacheDao.observeActivePrSummaries().first()
                measureCursorPayloadBytes(db, fullPrSql)
                measureCursorPayloadBytes(db, projectedPrSql)
            }

            val iterations = 25
            val fullRepoNs =
                measureNanoTime {
                    repeat(iterations) { repoDao.observeAll().first() }
                }
            val projectedRepoNs =
                measureNanoTime {
                    repeat(iterations) { repoDao.observeAllSummaries().first() }
                }
            // Compare PR projection vs SELECT * via identical SQLite cursor reads so the benchmark
            // measures projection savings rather than Room Flow observer setup vs suspend one-shot overhead.
            val fullPrNs =
                measureNanoTime {
                    repeat(iterations) { measureCursorPayloadBytes(db, fullPrSql) }
                }
            val projectedPrNs =
                measureNanoTime {
                    repeat(iterations) { measureCursorPayloadBytes(db, projectedPrSql) }
                }

            println(
                "Room projection benchmark ($iterations iterations): " +
                    "repos SELECT*=${fullRepoNs / 1_000_000.0}ms (${fullRepoBytes}B) vs " +
                    "projection=${projectedRepoNs / 1_000_000.0}ms (${projectedRepoBytes}B); " +
                    "PRs SELECT*=${fullPrNs / 1_000_000.0}ms (${fullPrBytes}B) vs " +
                    "projection=${projectedPrNs / 1_000_000.0}ms (${projectedPrBytes}B)",
            )

            assertTrue(
                "Expected observeAllSummaries (${projectedRepoNs}ns) to run faster than observeAll (${fullRepoNs}ns)",
                projectedRepoNs < fullRepoNs,
            )
            assertTrue(
                "Expected projected PR query (${projectedPrNs}ns) to run faster than SELECT * (${fullPrNs}ns)",
                projectedPrNs < fullPrNs,
            )
        }

    @Test
    fun `targeted notification flag projection and in-place pin updates use indexes and outperform full-table scans`() =
        runBlocking {
            val repoReadme = "# Repository README\n" + "R".repeat(30 * 1024)
            val repos =
                List(200) { index ->
                    RepoEntity(
                        id = "repo-$index",
                        owner = "xihale",
                        name = "lithub-$index",
                        description = "Repository description $index",
                        primaryLanguage = "Kotlin",
                        languageColorHex = 0xFFA97BFFL,
                        starsCount = 10_000 - index,
                        forksCount = 100 + index,
                        openIssuesCount = 10 + index,
                        openPrsCount = 2,
                        defaultBranch = "main",
                        isStarred = index % 2 == 0,
                        isPinned = index < 10,
                        isPrivate = false,
                        updatedAtRelative = "2h ago",
                        readmePreview = "$repoReadme-$index",
                    )
                }
            val notifications =
                List(2_000) { index ->
                    NotificationEntity(
                        id = "notif-$index",
                        repoFullName = "xihale/lithub-${index % 200}",
                        title = "Notification thread title #$index with enough detail to mirror realistic rows",
                        subjectType = if (index % 2 == 0) "PullRequest" else "Issue",
                        subjectNumber = 100 + index,
                        reason = "REVIEW_REQUESTED",
                        authorLogin = "octocat",
                        updatedAtRelative = "2026-01-01T00:00:00Z",
                        isUnread = index % 3 == 0,
                        isSaved = index % 5 == 0,
                        isDone = index % 7 == 0,
                        groupSection = "Today",
                        subjectUrl = "https://api.github.com/repos/xihale/lithub/pulls/$index",
                        latestCommentUrl = "https://api.github.com/repos/xihale/lithub/issues/comments/$index",
                    )
                }

            repoDao.replaceAll(repos)
            notificationDao.replaceAll(notifications)

            // 1. Verify EXPLAIN QUERY PLAN uses primary-key and (isPinned, starsCount) indexes.
            val db = database.openHelper.readableDatabase
            val flagPlan =
                explainQueryPlan(
                    db,
                    "SELECT id, isSaved, isDone FROM notifications WHERE id IN (?, ?, ?)",
                    arrayOf("notif-10", "notif-500", "notif-1999"),
                )
            assertTrue(
                "Expected notification flag query to use primary key index, got: $flagPlan",
                flagPlan.contains("USING INDEX sqlite_autoindex_notifications_1"),
            )

            val clearPinnedPlan =
                explainQueryPlan(
                    db,
                    "UPDATE repos SET isPinned = 0 WHERE isPinned = 1",
                    emptyArray(),
                )
            assertTrue(
                "Expected clearAllPinned to use index_repos_isPinned_starsCount, got: $clearPinnedPlan",
                clearPinnedPlan.contains("USING INDEX index_repos_isPinned_starsCount"),
            )

            val unpinNotInPlan =
                explainQueryPlan(
                    db,
                    "UPDATE repos SET isPinned = 0 WHERE isPinned = 1 AND id NOT IN (?, ?)",
                    arrayOf("repo-0", "repo-1"),
                )
            assertTrue(
                "Expected unpinNotIn to use index_repos_isPinned_starsCount, got: $unpinNotInPlan",
                unpinNotInPlan.contains("USING INDEX index_repos_isPinned_starsCount"),
            )

            val pinIdsPlan =
                explainQueryPlan(
                    db,
                    "UPDATE repos SET isPinned = 1 WHERE isPinned = 0 AND id IN (?, ?)",
                    arrayOf("repo-10", "repo-11"),
                )
            assertTrue(
                "Expected pinIds to use an index lookup, got: $pinIdsPlan",
                pinIdsPlan.contains("USING INDEX sqlite_autoindex_repos_1") ||
                    pinIdsPlan.contains("USING INDEX index_repos_isPinned_starsCount"),
            )

            // 2. Functional checks for getFlagsByIdsBatch (empty, duplicates, >500 chunking).
            assertTrue(notificationDao.getFlagsByIdsBatch(emptyList()).isEmpty())

            val incomingIds = (0 until 30).map { "notif-${it * 50}" }
            val fetchedFlags = notificationDao.getFlagsByIdsBatch(incomingIds + incomingIds.take(5))
            assertEquals(30, fetchedFlags.size)
            val flagsById = fetchedFlags.associateBy { it.id }
            incomingIds.forEachIndexed { idx, id ->
                val expectedIndex = idx * 50
                val flag = flagsById[id]
                assertNotNull(flag)
                assertEquals(expectedIndex % 5 == 0, flag!!.isSaved)
                assertEquals(expectedIndex % 7 == 0, flag.isDone)
            }

            val largeBatchIds = (0 until 650).map { "notif-$it" }
            val largeBatchFlags = notificationDao.getFlagsByIdsBatch(largeBatchIds)
            assertEquals(650, largeBatchFlags.size)

            // 3. Measure cursor bytes and runtime: getFlagsByIdsBatch(30) vs getAllOnce().
            val fullNotifBytes =
                measureCursorPayloadBytes(
                    db,
                    "SELECT * FROM notifications ORDER BY isDone ASC, isUnread DESC",
                )
            val placeholders = incomingIds.joinToString(",") { "'$it'" }
            val projectedNotifBytes =
                measureCursorPayloadBytes(
                    db,
                    "SELECT id, isSaved, isDone FROM notifications WHERE id IN ($placeholders)",
                )
            assertTrue(
                "Expected flag projection cursor bytes ($projectedNotifBytes) << full getAllOnce ($fullNotifBytes)",
                projectedNotifBytes * 10 < fullNotifBytes,
            )

            repeat(5) {
                notificationDao.getAllOnce()
                notificationDao.getFlagsByIdsBatch(incomingIds)
            }
            val notifIterations = 25
            val fullNotifNs =
                measureNanoTime {
                    repeat(notifIterations) { notificationDao.getAllOnce() }
                }
            val targetedNotifNs =
                measureNanoTime {
                    repeat(notifIterations) { notificationDao.getFlagsByIdsBatch(incomingIds) }
                }
            assertTrue(
                "Expected getFlagsByIdsBatch (${targetedNotifNs}ns) to run faster than getAllOnce (${fullNotifNs}ns)",
                targetedNotifNs < fullNotifNs,
            )

            // 4. Functional checks for syncPinnedIds (normal, empty, >500 chunked, readmePreview preservation).
            val targetPinned = listOf("repo-0", "repo-15", "repo-42", "repo-199")
            repoDao.syncPinnedIds(targetPinned)
            val pinnedAfterSync =
                repoDao
                    .observeAllSummaries()
                    .first()
                    .filter { it.isPinned }
                    .map { it.id }
                    .toSet()
            assertEquals(targetPinned.toSet(), pinnedAfterSync)
            val repo42 = repoDao.getByFullName("xihale", "lithub-42")
            assertNotNull(repo42)
            assertTrue(repo42!!.isPinned)
            assertEquals("$repoReadme-42", repo42.readmePreview)

            repoDao.syncPinnedIds(emptyList())
            assertTrue(repoDao.observeAllSummaries().first().none { it.isPinned })

            val bulkPinned = (0 until 550).map { "repo-$it" }
            repoDao.syncPinnedIds(bulkPinned)
            val pinnedAfterBulk =
                repoDao
                    .observeAllSummaries()
                    .first()
                    .filter { it.isPinned }
                    .map { it.id }
                    .toSet()
            assertEquals((0 until 200).map { "repo-$it" }.toSet(), pinnedAfterBulk)

            // 5. Benchmark syncPinnedIds vs full-table read-modify-write (getAllOnce + upsertAll).
            val toggleSetA = listOf("repo-0", "repo-1", "repo-2", "repo-10", "repo-11")
            val toggleSetB = listOf("repo-0", "repo-1", "repo-3", "repo-12", "repo-13")

            suspend fun legacySyncPinnedIds(pinnedIds: List<String>) {
                val pinnedSet = pinnedIds.toSet()
                val all = repoDao.getAllOnce()
                val changed =
                    all.mapNotNull { entity ->
                        val shouldPin = entity.id in pinnedSet
                        if (entity.isPinned != shouldPin) entity.copy(isPinned = shouldPin) else null
                    }
                if (changed.isNotEmpty()) {
                    repoDao.upsertAll(changed)
                }
            }

            repoDao.syncPinnedIds(toggleSetA)
            repeat(3) {
                legacySyncPinnedIds(toggleSetB)
                legacySyncPinnedIds(toggleSetA)
                repoDao.syncPinnedIds(toggleSetB)
                repoDao.syncPinnedIds(toggleSetA)
            }
            val pinIterations = 15
            val legacyPinNs =
                measureNanoTime {
                    repeat(pinIterations) { index ->
                        legacySyncPinnedIds(if (index % 2 == 0) toggleSetB else toggleSetA)
                    }
                }
            val targetedPinNs =
                measureNanoTime {
                    repeat(pinIterations) { index ->
                        repoDao.syncPinnedIds(if (index % 2 == 0) toggleSetB else toggleSetA)
                    }
                }

            println(
                "Room targeted query benchmark: " +
                    "notifications getAllOnce=${fullNotifNs / 1_000_000.0}ms (${fullNotifBytes}B) vs " +
                    "getFlagsByIdsBatch=${targetedNotifNs / 1_000_000.0}ms (${projectedNotifBytes}B); " +
                    "repos legacyPin=${legacyPinNs / 1_000_000.0}ms vs " +
                    "syncPinnedIds=${targetedPinNs / 1_000_000.0}ms",
            )

            assertTrue(
                "Expected syncPinnedIds (${targetedPinNs}ns) to run faster than " +
                    "legacy read-modify-write (${legacyPinNs}ns)",
                targetedPinNs < legacyPinNs,
            )

            val preservedRepo = repoDao.getByFullName("xihale", "lithub-12")
            assertNotNull(preservedRepo)
            assertEquals("$repoReadme-12", preservedRepo!!.readmePreview)
        }

    private fun explainQueryPlan(
        db: androidx.sqlite.db.SupportSQLiteDatabase,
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

    private fun measureCursorPayloadBytes(
        db: androidx.sqlite.db.SupportSQLiteDatabase,
        sql: String,
    ): Long {
        var totalBytes = 0L
        db.query(sql).use { cursor ->
            val columnCount = cursor.columnCount
            while (cursor.moveToNext()) {
                for (i in 0 until columnCount) {
                    totalBytes +=
                        when (cursor.getType(i)) {
                            android.database.Cursor.FIELD_TYPE_STRING ->
                                cursor
                                    .getString(i)
                                    ?.toByteArray(Charsets.UTF_8)
                                    ?.size
                                    ?.toLong() ?: 0L
                            android.database.Cursor.FIELD_TYPE_BLOB ->
                                cursor.getBlob(i)?.size?.toLong() ?: 0L
                            android.database.Cursor.FIELD_TYPE_INTEGER,
                            android.database.Cursor.FIELD_TYPE_FLOAT,
                            -> 8L
                            else -> 0L
                        }
                }
            }
        }
        return totalBytes
    }
}
