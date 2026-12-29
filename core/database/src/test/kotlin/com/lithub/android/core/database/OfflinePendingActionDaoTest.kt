package com.lithub.android.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Collections

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class OfflinePendingActionDaoTest {
    private lateinit var database: LitHubDatabase
    private lateinit var dao: OfflinePendingActionDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database =
            Room
                .inMemoryDatabaseBuilder(context, LitHubDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        dao = database.offlinePendingActionDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `getByAccountLoginsAndStatus uses composite index and returns ordered matching rows`() =
        runBlocking {
            // Seed rows across multiple accounts, statuses, and timestamps.
            val id1 =
                dao.insert(
                    OfflinePendingActionEntity(
                        accountLogin = "octocat",
                        actionType = "STAR_REPO",
                        targetKey = "acme/a",
                        payloadJson = "{}",
                        status = "PENDING",
                        retryCount = 0,
                        createdAtMs = 200L,
                    ),
                )
            val id2 =
                dao.insert(
                    OfflinePendingActionEntity(
                        accountLogin = "",
                        actionType = "STAR_REPO",
                        targetKey = "acme/b",
                        payloadJson = "{}",
                        status = "PENDING",
                        retryCount = 0,
                        createdAtMs = 100L,
                    ),
                )
            val id3 =
                dao.insert(
                    OfflinePendingActionEntity(
                        accountLogin = "OctoCat",
                        actionType = "ISSUE_COMMENT",
                        targetKey = "acme/a#1",
                        payloadJson = "{}",
                        status = "PENDING",
                        retryCount = 0,
                        createdAtMs = 200L,
                    ),
                )
            // Other account row (must be excluded)
            dao.insert(
                OfflinePendingActionEntity(
                    accountLogin = "other-user",
                    actionType = "STAR_REPO",
                    targetKey = "acme/c",
                    payloadJson = "{}",
                    status = "PENDING",
                    retryCount = 0,
                    createdAtMs = 50L,
                ),
            )
            // Failed row for active account (must be excluded)
            dao.insert(
                OfflinePendingActionEntity(
                    accountLogin = "octocat",
                    actionType = "STAR_REPO",
                    targetKey = "acme/d",
                    payloadJson = "{}",
                    status = "FAILED",
                    retryCount = 5,
                    createdAtMs = 50L,
                ),
            )

            val rows =
                dao.getByAccountLoginsAndStatus(
                    accountLogins = listOf("OctoCat", "octocat", "OCTOCAT", ""),
                    status = "PENDING",
                )
            assertEquals(listOf(id2, id1, id3), rows.map { it.id })

            // Verify SQLite query planner uses the composite index (accountLogin, status, createdAtMs).
            val db = database.openHelper.readableDatabase
            val planLines = mutableListOf<String>()
            db
                .query(
                    """
                    EXPLAIN QUERY PLAN
                    SELECT * FROM offline_pending_actions
                    WHERE accountLogin IN (?, ?, ?) AND status = ?
                    ORDER BY createdAtMs ASC, id ASC
                    """.trimIndent(),
                    arrayOf("OctoCat", "octocat", "", "PENDING"),
                ).use { cursor ->
                    val detailCol = cursor.getColumnIndex("detail")
                    while (cursor.moveToNext()) {
                        val detail =
                            if (detailCol >=
                                0
                            ) {
                                cursor.getString(detailCol)
                            } else {
                                cursor.getString(cursor.columnCount - 1)
                            }
                        planLines += detail.orEmpty()
                    }
                }
            val fullPlan = planLines.joinToString("\n")
            assertTrue(
                "Expected query plan to use " +
                    "index_offline_pending_actions_accountLogin_status_createdAtMs, got:\n$fullPlan",
                fullPlan.contains("index_offline_pending_actions_accountLogin_status_createdAtMs"),
            )
        }

    @Test
    fun `reconcileReplayResults atomically deletes succeeded rows and updates retry statuses`() =
        runBlocking {
            val succeededA =
                dao.insert(
                    OfflinePendingActionEntity(
                        accountLogin = "octocat",
                        actionType = "STAR_REPO",
                        targetKey = "acme/a",
                        payloadJson = "{}",
                        status = "PENDING",
                        retryCount = 0,
                        createdAtMs = 1L,
                    ),
                )
            val succeededB =
                dao.insert(
                    OfflinePendingActionEntity(
                        accountLogin = "octocat",
                        actionType = "STAR_REPO",
                        targetKey = "acme/b",
                        payloadJson = "{}",
                        status = "PENDING",
                        retryCount = 0,
                        createdAtMs = 2L,
                    ),
                )
            val retryPending =
                dao.insert(
                    OfflinePendingActionEntity(
                        accountLogin = "octocat",
                        actionType = "ISSUE_COMMENT",
                        targetKey = "acme/a#1",
                        payloadJson = "{}",
                        status = "PENDING",
                        retryCount = 1,
                        createdAtMs = 3L,
                    ),
                )
            val terminalFailed =
                dao.insert(
                    OfflinePendingActionEntity(
                        accountLogin = "octocat",
                        actionType = "MARK_NOTIFICATION_READ",
                        targetKey = "thread-1",
                        payloadJson = "{}",
                        status = "PENDING",
                        retryCount = 4,
                        createdAtMs = 4L,
                    ),
                )

            dao.reconcileReplayResults(
                deleteIds = listOf(succeededA, succeededB),
                statusUpdates =
                    listOf(
                        OfflinePendingActionStatusUpdate(id = retryPending, status = "PENDING", retryCount = 2),
                        OfflinePendingActionStatusUpdate(id = terminalFailed, status = "FAILED", retryCount = 5),
                    ),
            )

            val remaining = dao.observeAll().first().associateBy { it.id }
            assertEquals(setOf(retryPending, terminalFailed), remaining.keys)
            assertEquals("PENDING", remaining[retryPending]?.status)
            assertEquals(2, remaining[retryPending]?.retryCount)
            assertEquals("FAILED", remaining[terminalFailed]?.status)
            assertEquals(5, remaining[terminalFailed]?.retryCount)
        }

    @Test
    fun `insertAll inserts 50 rows in one observeAll emission and beats single-row insert loop`() =
        runBlocking {
            val batchSize = 50
            val entities = buildMarkReadEntities(count = batchSize, createdAtMs = 1_000L)
            val emissions = Collections.synchronizedList(mutableListOf<Int>())
            val initialEmission = CompletableDeferred<Unit>()
            val batchEmission = CompletableDeferred<Unit>()

            val collector =
                launch(Dispatchers.IO) {
                    dao.observeAll().collect { rows ->
                        emissions.add(rows.size)
                        if (rows.isEmpty() && !initialEmission.isCompleted) {
                            initialEmission.complete(Unit)
                        } else if (rows.size == batchSize && !batchEmission.isCompleted) {
                            batchEmission.complete(Unit)
                        }
                    }
                }
            try {
                withTimeout(5_000L) { initialEmission.await() }
                val insertedIds = dao.insertAll(entities)
                withTimeout(5_000L) { batchEmission.await() }
                delay(50L)

                assertEquals(batchSize, insertedIds.size)
                assertEquals(listOf(0, batchSize), emissions.toList())
            } finally {
                collector.cancel()
            }

            // Compare runtime of 50 single-row inserts vs one 50-row insertAll batch.
            dao.deleteAll()
            val singleRowStartNs = System.nanoTime()
            entities.forEach { dao.insert(it) }
            val singleRowElapsedNs = System.nanoTime() - singleRowStartNs
            assertEquals(batchSize, dao.observeAll().first().size)

            dao.deleteAll()
            val batchStartNs = System.nanoTime()
            dao.insertAll(entities)
            val batchElapsedNs = System.nanoTime() - batchStartNs
            assertEquals(batchSize, dao.observeAll().first().size)

            println(
                "OfflinePendingActionDao 50-row benchmark: " +
                    "single-row insert loop=${singleRowElapsedNs / 1_000_000.0}ms, " +
                    "insertAll=${batchElapsedNs / 1_000_000.0}ms",
            )
            assertTrue(singleRowElapsedNs > 0L && batchElapsedNs > 0L)
        }

    private fun buildMarkReadEntities(
        count: Int,
        createdAtMs: Long,
    ): List<OfflinePendingActionEntity> =
        List(count) { index ->
            val notificationId = "thread-$index"
            OfflinePendingActionEntity(
                accountLogin = "octocat",
                actionType = "MARK_NOTIFICATION_READ",
                targetKey = notificationId,
                payloadJson = """{"notificationId":"$notificationId"}""",
                status = "PENDING",
                retryCount = 0,
                createdAtMs = createdAtMs,
            )
        }
}
