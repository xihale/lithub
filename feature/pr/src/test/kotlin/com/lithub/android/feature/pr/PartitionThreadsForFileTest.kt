package com.lithub.android.feature.pr

import com.lithub.android.core.model.DiffHunk
import com.lithub.android.core.model.DiffLine
import com.lithub.android.core.model.DiffLineType
import com.lithub.android.core.model.PullRequestReviewThread
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PartitionThreadsForFileTest {
    private fun thread(
        id: String,
        line: Int?,
        diffSide: String = "RIGHT",
        isOutdated: Boolean = false,
    ) = PullRequestReviewThread(
        threadId = id,
        isResolved = false,
        line = line,
        diffSide = diffSide,
        isOutdated = isOutdated,
    )

    private class CountingDiffLineList(
        private val delegate: List<DiffLine>,
        private val onElementRead: () -> Unit,
    ) : AbstractList<DiffLine>() {
        override val size: Int get() = delegate.size

        override fun get(index: Int): DiffLine {
            onElementRead()
            return delegate[index]
        }
    }

    private fun legacyThreadMatchesDiffLine(
        thread: PullRequestReviewThread,
        line: DiffLine,
    ): Boolean {
        val targetLine = thread.line ?: return false
        return if (thread.diffSide.equals("LEFT", ignoreCase = true)) {
            line.oldLineNumber == targetLine
        } else {
            line.newLineNumber == targetLine || (line.newLineNumber == null && line.oldLineNumber == targetLine)
        }
    }

    private fun legacyPartitionThreadsForFile(
        hunks: List<DiffHunk>,
        threads: List<PullRequestReviewThread>,
    ): Pair<Map<Int, ImmutableList<PullRequestReviewThread>>, ImmutableList<PullRequestReviewThread>> {
        if (threads.isEmpty()) return emptyMap<Int, ImmutableList<PullRequestReviewThread>>() to persistentListOf()
        val byHunk = LinkedHashMap<Int, MutableList<PullRequestReviewThread>>()
        val unmatched = mutableListOf<PullRequestReviewThread>()
        threads.forEach { thread ->
            val matchedIdx =
                hunks.indexOfFirst { hunk ->
                    hunk.lines.any { line -> legacyThreadMatchesDiffLine(thread, line) }
                }
            if (matchedIdx >= 0) {
                byHunk.getOrPut(matchedIdx) { mutableListOf() }.add(thread)
            } else {
                unmatched.add(thread)
            }
        }
        return byHunk.mapValues { (_, list) -> list.toImmutableList() } to unmatched.toImmutableList()
    }

    @Test
    fun `matches LEFT and RIGHT sides including case-insensitive LEFT and RIGHT fallback to oldLineNumber`() {
        val hunks =
            listOf(
                DiffHunk(
                    header = "@@ -10,3 +20,3 @@",
                    lines =
                        listOf(
                            DiffLine(
                                oldLineNumber = 10,
                                newLineNumber = 20,
                                content = "ctx",
                                type = DiffLineType.CONTEXT,
                            ),
                            DiffLine(
                                oldLineNumber = 11,
                                newLineNumber = null,
                                content = "del",
                                type = DiffLineType.DELETE,
                            ),
                            DiffLine(
                                oldLineNumber = null,
                                newLineNumber = 21,
                                content = "add",
                                type = DiffLineType.ADD,
                            ),
                        ),
                ),
                DiffHunk(
                    header = "@@ -50,2 +60,2 @@",
                    lines =
                        listOf(
                            DiffLine(
                                oldLineNumber = 50,
                                newLineNumber = 60,
                                content = "ctx2",
                                type = DiffLineType.CONTEXT,
                            ),
                        ),
                ),
            )

        val tLeftUpper = thread("left-upper", line = 10, diffSide = "LEFT")
        val tLeftLower = thread("left-lower", line = 11, diffSide = "left")
        val tLeftMixed = thread("left-mixed", line = 50, diffSide = "Left")
        val tRightContext = thread("right-ctx", line = 20, diffSide = "RIGHT")
        val tRightAdd = thread("right-add", line = 21, diffSide = "right")
        val tRightFallbackToOld = thread("right-fallback", line = 11, diffSide = "RIGHT")
        // Context line has oldLineNumber=10 and newLineNumber=20; RIGHT must NOT match oldLineNumber=10
        val tRightDoesNotMatchOldWhenNewPresent = thread("right-no-old-match", line = 10, diffSide = "RIGHT")
        // LEFT must NOT match newLineNumber=21 when oldLineNumber is null
        val tLeftDoesNotMatchNew = thread("left-no-new-match", line = 21, diffSide = "LEFT")

        val allThreads =
            listOf(
                tLeftUpper,
                tLeftLower,
                tLeftMixed,
                tRightContext,
                tRightAdd,
                tRightFallbackToOld,
                tRightDoesNotMatchOldWhenNewPresent,
                tLeftDoesNotMatchNew,
            )

        val (byHunk, unmatched) = partitionThreadsForFile(hunks, allThreads)
        val (expectedByHunk, expectedUnmatched) = legacyPartitionThreadsForFile(hunks, allThreads)

        assertEquals(expectedByHunk, byHunk)
        assertEquals(expectedUnmatched, unmatched)
        assertEquals(
            listOf(tLeftUpper, tLeftLower, tRightContext, tRightAdd, tRightFallbackToOld),
            byHunk[0],
        )
        assertEquals(listOf(tLeftMixed), byHunk[1])
        assertEquals(
            listOf(tRightDoesNotMatchOldWhenNewPresent, tLeftDoesNotMatchNew),
            unmatched,
        )
    }

    @Test
    fun `places null line and outdated or unmatched threads into unmatched list preserving order`() {
        val hunks =
            listOf(
                DiffHunk(
                    header = "@@ -1,2 +1,2 @@",
                    lines =
                        listOf(
                            DiffLine(oldLineNumber = 1, newLineNumber = 1, content = "a", type = DiffLineType.CONTEXT),
                            DiffLine(oldLineNumber = 2, newLineNumber = 2, content = "b", type = DiffLineType.ADD),
                        ),
                ),
            )

        val tNull1 = thread("null-1", line = null, diffSide = "RIGHT")
        val tMatched1 = thread("matched-1", line = 1, diffSide = "RIGHT")
        val tOutdated = thread("outdated", line = 999, diffSide = "RIGHT", isOutdated = true)
        val tNull2 = thread("null-2", line = null, diffSide = "LEFT")
        val tMatched2 = thread("matched-2", line = 2, diffSide = "RIGHT")
        val tUnmatchedLeft = thread("unmatched-left", line = 888, diffSide = "LEFT")

        val threads = listOf(tNull1, tMatched1, tOutdated, tNull2, tMatched2, tUnmatchedLeft)
        val (byHunk, unmatched) = partitionThreadsForFile(hunks, threads)

        assertEquals(mapOf(0 to listOf(tMatched1, tMatched2)), byHunk)
        assertEquals(listOf(tNull1, tOutdated, tNull2, tUnmatchedLeft), unmatched)
    }

    @Test
    fun `duplicate line numbers across hunks always match the first hunk`() {
        val hunks =
            listOf(
                DiffHunk(
                    header = "@@ -1,2 +1,2 @@",
                    lines =
                        listOf(
                            DiffLine(
                                oldLineNumber = 10,
                                newLineNumber = 20,
                                content = "hunk0",
                                type = DiffLineType.CONTEXT,
                            ),
                        ),
                ),
                DiffHunk(
                    header = "@@ -10,2 +20,2 @@",
                    lines =
                        listOf(
                            DiffLine(
                                oldLineNumber = 10,
                                newLineNumber = 20,
                                content = "hunk1-dup",
                                type = DiffLineType.CONTEXT,
                            ),
                            DiffLine(
                                oldLineNumber = 30,
                                newLineNumber = 40,
                                content = "hunk1-unique",
                                type = DiffLineType.CONTEXT,
                            ),
                        ),
                ),
                DiffHunk(
                    header = "@@ -30,1 +40,1 @@",
                    lines =
                        listOf(
                            DiffLine(
                                oldLineNumber = 30,
                                newLineNumber = 40,
                                content = "hunk2-dup",
                                type = DiffLineType.CONTEXT,
                            ),
                        ),
                ),
            )

        val tLeftDup = thread("left-dup", line = 10, diffSide = "LEFT")
        val tRightDup = thread("right-dup", line = 20, diffSide = "RIGHT")
        val tSecondHunkDup = thread("second-hunk-dup", line = 40, diffSide = "RIGHT")

        val threads = listOf(tLeftDup, tRightDup, tSecondHunkDup)
        val (byHunk, unmatched) = partitionThreadsForFile(hunks, threads)

        assertEquals(listOf(tLeftDup, tRightDup), byHunk[0])
        assertEquals(listOf(tSecondHunkDup), byHunk[1])
        assertEquals(null, byHunk[2])
        assertTrue(unmatched.isEmpty())
    }

    @Test
    fun `handles empty threads empty hunks and hunks with no lines`() {
        val nonEmptyHunks =
            listOf(
                DiffHunk(
                    header = "@@ -1,1 +1,1 @@",
                    lines = listOf(DiffLine(1, 1, "x", DiffLineType.CONTEXT)),
                ),
            )
        val sampleThreads =
            listOf(
                thread("t1", line = 1, diffSide = "RIGHT"),
                thread("t2", line = 2, diffSide = "LEFT"),
            )

        // Empty threads -> empty map and empty unmatched
        val (emptyThreadsByHunk, emptyThreadsUnmatched) = partitionThreadsForFile(nonEmptyHunks, emptyList())
        assertTrue(emptyThreadsByHunk.isEmpty())
        assertTrue(emptyThreadsUnmatched.isEmpty())

        // Empty hunks -> all threads unmatched in original order
        val (emptyHunksByHunk, emptyHunksUnmatched) = partitionThreadsForFile(emptyList<DiffHunk>(), sampleThreads)
        assertTrue(emptyHunksByHunk.isEmpty())
        assertEquals(sampleThreads, emptyHunksUnmatched)

        // Both empty
        val (bothEmptyByHunk, bothEmptyUnmatched) = partitionThreadsForFile(emptyList<DiffHunk>(), emptyList())
        assertTrue(bothEmptyByHunk.isEmpty())
        assertTrue(bothEmptyUnmatched.isEmpty())

        // Hunks with empty lines -> all threads unmatched
        val lineLessHunks = listOf(DiffHunk(header = "@@ -0,0 +0,0 @@", lines = emptyList()))
        val (lineLessByHunk, lineLessUnmatched) = partitionThreadsForFile(lineLessHunks, sampleThreads)
        assertTrue(lineLessByHunk.isEmpty())
        assertEquals(sampleThreads, lineLessUnmatched)
    }

    @Test
    fun `memoized DiffHunkLineIndex produces identical partitions across thread updates`() {
        val hunks =
            listOf(
                DiffHunk(
                    header = "@@ -1,3 +1,3 @@",
                    lines =
                        listOf(
                            DiffLine(1, 1, "a", DiffLineType.CONTEXT),
                            DiffLine(2, null, "b", DiffLineType.DELETE),
                            DiffLine(null, 2, "c", DiffLineType.ADD),
                        ),
                ),
                DiffHunk(
                    header = "@@ -10,2 +10,2 @@",
                    lines =
                        listOf(
                            DiffLine(10, 10, "d", DiffLineType.CONTEXT),
                        ),
                ),
            )
        val index = buildDiffHunkLineIndex(hunks)

        val initialThreads =
            listOf(
                thread("t1", line = 1, diffSide = "RIGHT"),
                thread("t2", line = 99, diffSide = "RIGHT"),
            )
        val updatedThreads =
            initialThreads +
                listOf(
                    thread("t3", line = 2, diffSide = "LEFT"),
                    thread("t4", line = 10, diffSide = "RIGHT"),
                    thread("t5", line = null, diffSide = "RIGHT"),
                )

        assertEquals(
            partitionThreadsForFile(hunks, initialThreads),
            partitionThreadsForFile(index, initialThreads),
        )
        assertEquals(
            partitionThreadsForFile(hunks, updatedThreads),
            partitionThreadsForFile(index, updatedThreads),
        )
    }

    @Test
    fun `regression test visits each diff line at most once during index construction and never scans per thread`() {
        var lineReadCount = 0
        val hunkCount = 20
        val linesPerHunk = 50
        val totalLines = hunkCount * linesPerHunk

        val hunks =
            List(hunkCount) { hunkIdx ->
                val baseLine = hunkIdx * 100 + 1
                val rawLines =
                    List(linesPerHunk) { offset ->
                        val lineNum = baseLine + offset
                        DiffLine(
                            oldLineNumber = lineNum,
                            newLineNumber = lineNum + 10,
                            content = "line $lineNum",
                            type = DiffLineType.CONTEXT,
                        )
                    }
                DiffHunk(
                    header = "@@ -$baseLine,$linesPerHunk +${baseLine + 10},$linesPerHunk @@",
                    lines = CountingDiffLineList(rawLines) { lineReadCount++ },
                )
            }

        // Empty threads must return immediately without touching any diff line
        val emptyResult = partitionThreadsForFile(hunks, emptyList())
        assertTrue(emptyResult.first.isEmpty())
        assertTrue(emptyResult.second.isEmpty())
        assertEquals(0, lineReadCount)

        // Building the index must visit each diff line at most once
        val index = buildDiffHunkLineIndex(hunks)
        assertEquals(totalLines, lineReadCount)

        // Partitioning many matched and unmatched threads with the memoized index must touch 0 diff lines
        val threads =
            List(100) { idx ->
                if (idx % 2 == 0) {
                    val targetHunk = idx % hunkCount
                    val targetLine = targetHunk * 100 + 1 + (idx % linesPerHunk) + 10
                    thread("matched-$idx", line = targetLine, diffSide = "RIGHT")
                } else {
                    thread("unmatched-$idx", line = 999_000 + idx, diffSide = "RIGHT", isOutdated = true)
                }
            }
        val (indexedByHunk, indexedUnmatched) = partitionThreadsForFile(index, threads)
        assertEquals(totalLines, lineReadCount)
        assertEquals(50, indexedUnmatched.size)
        assertEquals(50, indexedByHunk.values.sumOf { it.size })

        // Calling partitionThreadsForFile(hunks, threads) directly must also visit each diff line at most once
        lineReadCount = 0
        val (directByHunk, directUnmatched) = partitionThreadsForFile(hunks, threads)
        assertEquals(totalLines, lineReadCount)
        assertEquals(indexedByHunk, directByHunk)
        assertEquals(indexedUnmatched, directUnmatched)
    }

    private fun buildSyntheticBenchmarkFixture(
        hunkCount: Int,
        linesPerHunk: Int,
        threadCount: Int,
    ): Pair<List<DiffHunk>, List<PullRequestReviewThread>> {
        val hunks =
            List(hunkCount) { hunkIdx ->
                val baseOld = hunkIdx * 150 + 1
                val baseNew = hunkIdx * 150 + 21
                val lines =
                    List(linesPerHunk) { offset ->
                        when (offset % 5) {
                            0 -> DiffLine(baseOld + offset, null, "deleted $offset", DiffLineType.DELETE)
                            1 -> DiffLine(null, baseNew + offset, "added $offset", DiffLineType.ADD)
                            else ->
                                DiffLine(
                                    baseOld + offset,
                                    baseNew + offset,
                                    "context $offset",
                                    DiffLineType.CONTEXT,
                                )
                        }
                    }
                DiffHunk(header = "@@ -$baseOld,$linesPerHunk +$baseNew,$linesPerHunk @@", lines = lines)
            }
        val threads =
            List(threadCount) { idx ->
                when (idx % 4) {
                    0 -> {
                        val hunkIdx = idx % hunkCount
                        val lineNum = hunkIdx * 150 + 1 + ((idx * 3) % linesPerHunk)
                        thread("left-$idx", line = lineNum, diffSide = "LEFT")
                    }
                    1 -> {
                        val hunkIdx = (hunkCount - 1) - (idx % hunkCount)
                        val lineNum = hunkIdx * 150 + 21 + ((idx * 7) % linesPerHunk)
                        thread("right-$idx", line = lineNum, diffSide = "RIGHT")
                    }
                    2 -> thread("outdated-$idx", line = 500_000 + idx, diffSide = "RIGHT", isOutdated = true)
                    else -> thread("null-$idx", line = null, diffSide = "RIGHT")
                }
            }
        return hunks to threads
    }

    @Test
    fun `benchmark compares legacy nested scan vs indexed O(L + T) and memoized O(T) partitioning`() {
        val (hunks, threads) =
            buildSyntheticBenchmarkFixture(
                hunkCount = 50,
                linesPerHunk = 100,
                threadCount = 200,
            )

        // Verify exact functional equivalence
        val legacyResult = legacyPartitionThreadsForFile(hunks, threads)
        val indexedResult = partitionThreadsForFile(hunks, threads)
        val memoizedIndex = buildDiffHunkLineIndex(hunks)
        val memoizedResult = partitionThreadsForFile(memoizedIndex, threads)

        assertEquals(legacyResult, indexedResult)
        assertEquals(legacyResult, memoizedResult)

        // Warm up JIT
        repeat(10) {
            legacyPartitionThreadsForFile(hunks, threads)
            partitionThreadsForFile(hunks, threads)
            partitionThreadsForFile(memoizedIndex, threads)
        }

        val iterations = 50
        val legacyStartNs = System.nanoTime()
        repeat(iterations) { legacyPartitionThreadsForFile(hunks, threads) }
        val legacyMs = (System.nanoTime() - legacyStartNs) / 1_000_000.0 / iterations

        val indexedStartNs = System.nanoTime()
        repeat(iterations) { partitionThreadsForFile(hunks, threads) }
        val indexedMs = (System.nanoTime() - indexedStartNs) / 1_000_000.0 / iterations

        val memoizedStartNs = System.nanoTime()
        repeat(iterations) { partitionThreadsForFile(memoizedIndex, threads) }
        val memoizedMs = (System.nanoTime() - memoizedStartNs) / 1_000_000.0 / iterations

        val speedup = if (indexedMs > 0.0) legacyMs / indexedMs else Double.POSITIVE_INFINITY
        println(
            "PartitionThreadsBenchmark (5000 lines, 50 hunks, 200 threads, avg over $iterations runs): " +
                "legacyMs=${"%.4f".format(legacyMs)}, " +
                "indexedMs=${"%.4f".format(indexedMs)}, " +
                "memoizedLookupMs=${"%.4f".format(memoizedMs)}, " +
                "speedup=${"%.2f".format(speedup)}x",
        )
        assertTrue(
            "Expected indexed O(L + T) partitioning (${"%.4f".format(indexedMs)} ms) to be faster than " +
                "legacy O(T * L) scan (${"%.4f".format(legacyMs)} ms)",
            indexedMs < legacyMs,
        )
    }
}
