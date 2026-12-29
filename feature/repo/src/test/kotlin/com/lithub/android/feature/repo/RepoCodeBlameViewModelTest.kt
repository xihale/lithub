package com.lithub.android.feature.repo

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.BlameRange
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.GitHubError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

class RepoCodeBlameViewModelTest {
    @Test
    fun blame_toggleCachesByFileRef_andTurningOffClearsActiveState() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            var blameFetchCount = 0
            val mainRanges = listOf(sampleBlameRange(sha = "e2c133c", parentSha = "8a4f21b"))
            val repo =
                FakeBlameRepository(
                    blameHandler = { _, _, _, _ ->
                        blameFetchCount++
                        Result.success(mainRanges)
                    },
                )
            val vm = RepoCodePowerViewModel(repo, customScope = scope)

            vm.toggleBlame(owner = "xihale", repo = "lithub", path = "src/App.kt", ref = "main")
            assertTrue(vm.uiState.value.blame.isEnabled)
            assertFalse(vm.uiState.value.blame.isLoading)
            assertEquals(mainRanges, vm.uiState.value.blame.ranges)
            assertEquals("xihale/lithub@main:src/App.kt", vm.uiState.value.blame.fileKey)
            assertEquals(1, blameFetchCount)

            vm.toggleBlame(owner = "xihale", repo = "lithub", path = "src/App.kt", ref = "main")
            assertFalse(vm.uiState.value.blame.isEnabled)
            assertTrue(
                vm.uiState.value.blame.ranges
                    .isEmpty(),
            )

            vm.toggleBlame(owner = "xihale", repo = "lithub", path = "src/App.kt", ref = "main")
            assertTrue(vm.uiState.value.blame.isEnabled)
            assertEquals(mainRanges, vm.uiState.value.blame.ranges)
            assertEquals(1, blameFetchCount)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun blame_priorRefStackNavigatesBackAndReturnsToBaseBranchFromCache() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val fetchedRefs = mutableListOf<String>()
            val rangesByRef =
                mapOf(
                    "main" to listOf(sampleBlameRange(sha = "commit-main", parentSha = "parent-1")),
                    "parent-1" to listOf(sampleBlameRange(sha = "parent-1", parentSha = "parent-2")),
                    "parent-2" to listOf(sampleBlameRange(sha = "parent-2", parentSha = null)),
                )
            val vm = RepoCodePowerViewModel(createPriorRefRepository(rangesByRef, fetchedRefs), customScope = scope)

            vm.toggleBlame(owner = "xihale", repo = "lithub", path = "src/App.kt", ref = "main")
            assertEquals("main", vm.uiState.value.blame.activeRef)

            vm.openPriorBlame(owner = "xihale", repo = "lithub", path = "src/App.kt", parentSha = "parent-1")
            assertEquals("parent-1", vm.uiState.value.blame.activeRef)
            assertEquals(listOf("main"), vm.uiState.value.blame.priorRefStack)
            assertEquals(listOf("// lines at parent-1"), vm.uiState.value.blame.overrideLines)

            vm.openPriorBlame(owner = "xihale", repo = "lithub", path = "src/App.kt", parentSha = "parent-2")
            assertEquals(listOf("main", "parent-1"), vm.uiState.value.blame.priorRefStack)

            vm.stepBackPriorBlame(owner = "xihale", repo = "lithub", path = "src/App.kt")
            assertEquals("parent-1", vm.uiState.value.blame.activeRef)
            assertEquals(rangesByRef["parent-1"], vm.uiState.value.blame.ranges)

            vm.returnToOriginalBlameRef(owner = "xihale", repo = "lithub", path = "src/App.kt")
            assertEquals("main", vm.uiState.value.blame.activeRef)
            assertTrue(
                vm.uiState.value.blame.priorRefStack
                    .isEmpty(),
            )
            assertEquals(rangesByRef["main"], vm.uiState.value.blame.ranges)
            assertNull(vm.uiState.value.blame.overrideLines)
            assertEquals(listOf("main", "parent-1", "parent-2"), fetchedRefs)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun blame_syncContextReloadsOnBranchOrFileChange_andDisablesOnIneligibleFiles() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val mainA = listOf(sampleBlameRange(sha = "main-a", parentSha = "p1"))
            val devA = listOf(sampleBlameRange(sha = "dev-a", parentSha = "p2"))
            val repo =
                FakeBlameRepository(
                    blameHandler = { _, _, path, ref ->
                        when ("$ref:$path") {
                            "main:A.kt" -> Result.success(mainA)
                            "dev:A.kt" -> Result.success(devA)
                            else -> Result.success(emptyList())
                        }
                    },
                )
            val vm = RepoCodePowerViewModel(repo, customScope = scope)

            vm.toggleBlame(owner = "xihale", repo = "lithub", path = "A.kt", ref = "main")
            assertEquals(mainA, vm.uiState.value.blame.ranges)

            vm.syncBlameContext(owner = "xihale", repo = "lithub", path = "A.kt", ref = "dev", eligible = true)
            assertEquals("dev", vm.uiState.value.blame.activeRef)
            assertEquals(devA, vm.uiState.value.blame.ranges)

            vm.syncBlameContext(owner = "xihale", repo = "lithub", path = "logo.png", ref = "dev", eligible = false)
            assertFalse(vm.uiState.value.blame.isEnabled)
            assertTrue(
                vm.uiState.value.blame.ranges
                    .isEmpty(),
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun blame_errorStateAndRetryRecovery() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            var shouldFail = true
            val recoveredRanges = listOf(sampleBlameRange(sha = "abc1234", parentSha = null))
            val repo =
                FakeBlameRepository(
                    blameHandler = { _, _, _, _ ->
                        if (shouldFail) {
                            Result.failure(IOException("timeout"))
                        } else {
                            Result.success(recoveredRanges)
                        }
                    },
                )
            val vm = RepoCodePowerViewModel(repo, customScope = scope)

            vm.toggleBlame(owner = "xihale", repo = "lithub", path = "src/App.kt", ref = "main")
            assertTrue(vm.uiState.value.blame.isEnabled)
            assertFalse(vm.uiState.value.blame.isLoading)
            assertTrue(vm.uiState.value.blame.error is GitHubError.NetworkError)
            assertTrue(
                vm.uiState.value.blame.ranges
                    .isEmpty(),
            )

            shouldFail = false
            vm.retryBlame(owner = "xihale", repo = "lithub", path = "src/App.kt")
            assertNull(vm.uiState.value.blame.error)
            assertEquals(recoveredRanges, vm.uiState.value.blame.ranges)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun blame_refreshBypassesCache_tracksIsRefreshing_andClearsPriorError() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            var fetchCount = 0
            val initialRanges = listOf(sampleBlameRange(sha = "aaa1111", parentSha = "p0"))
            val refreshedRanges = listOf(sampleBlameRange(sha = "bbb2222", parentSha = "aaa1111"))
            val recoveredRanges = listOf(sampleBlameRange(sha = "ccc3333", parentSha = "bbb2222"))
            val pendingRefresh = CompletableDeferred<Result<List<BlameRange>>>()
            var nextResult: Result<List<BlameRange>> = Result.success(initialRanges)
            var useDeferred = false
            val repo =
                FakeBlameRepository(
                    blameHandler = { _, _, _, _ ->
                        fetchCount++
                        if (useDeferred) pendingRefresh.await() else nextResult
                    },
                )
            val vm = RepoCodePowerViewModel(repo, customScope = scope)

            vm.toggleBlame(owner = "xihale", repo = "lithub", path = "src/App.kt", ref = "main")
            assertEquals(1, fetchCount)
            assertEquals(initialRanges, vm.uiState.value.blame.ranges)
            assertFalse(vm.uiState.value.blame.isRefreshing)

            useDeferred = true
            vm.refreshBlame(owner = "xihale", repo = "lithub", path = "src/App.kt")
            assertTrue(vm.uiState.value.blame.isRefreshing)
            assertFalse(vm.uiState.value.blame.isLoading)
            assertEquals(initialRanges, vm.uiState.value.blame.ranges)

            pendingRefresh.complete(Result.success(refreshedRanges))
            assertEquals(2, fetchCount)
            assertFalse(vm.uiState.value.blame.isRefreshing)
            assertEquals(refreshedRanges, vm.uiState.value.blame.ranges)
            assertNull(vm.uiState.value.blame.error)

            useDeferred = false
            nextResult = Result.failure(IOException("offline"))
            vm.refreshBlame(owner = "xihale", repo = "lithub", path = "src/App.kt")
            assertFalse(vm.uiState.value.blame.isRefreshing)
            assertTrue(vm.uiState.value.blame.error is GitHubError.NetworkError)

            nextResult = Result.success(recoveredRanges)
            vm.refreshBlame(owner = "xihale", repo = "lithub", path = "src/App.kt")
            assertFalse(vm.uiState.value.blame.isRefreshing)
            assertNull(vm.uiState.value.blame.error)
            assertEquals(recoveredRanges, vm.uiState.value.blame.ranges)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun blame_refreshOnHistoricalRevisionPreservesPriorRefStackAndRefetchesOverrideLines() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            var parentBlameCount = 0
            var parentFileCount = 0
            val mainRanges = listOf(sampleBlameRange(sha = "commit-main", parentSha = "parent-1"))
            val parentRangesV1 = listOf(sampleBlameRange(sha = "parent-1-v1", parentSha = "parent-2"))
            val parentRangesV2 = listOf(sampleBlameRange(sha = "parent-1-v2", parentSha = "parent-2"))
            val repo =
                FakeBlameRepository(
                    blameHandler = { _, _, _, ref ->
                        when (ref) {
                            "main" -> Result.success(mainRanges)
                            "parent-1" -> {
                                parentBlameCount++
                                Result.success(if (parentBlameCount == 1) parentRangesV1 else parentRangesV2)
                            }
                            else -> Result.success(emptyList())
                        }
                    },
                    fileContentHandler = { _, _, path, ref ->
                        parentFileCount++
                        Result.success(
                            CodeFile(
                                repoFullName = "xihale/lithub",
                                path = path,
                                branch = ref ?: "HEAD",
                                language = "kotlin",
                                lines = listOf("// v$parentFileCount at $ref"),
                            ),
                        )
                    },
                )
            val vm = RepoCodePowerViewModel(repo, customScope = scope)

            vm.toggleBlame(owner = "xihale", repo = "lithub", path = "src/App.kt", ref = "main")
            vm.openPriorBlame(owner = "xihale", repo = "lithub", path = "src/App.kt", parentSha = "parent-1")
            assertEquals("parent-1", vm.uiState.value.blame.activeRef)
            assertEquals(listOf("main"), vm.uiState.value.blame.priorRefStack)
            assertEquals(parentRangesV1, vm.uiState.value.blame.ranges)
            assertEquals(listOf("// v1 at parent-1"), vm.uiState.value.blame.overrideLines)

            vm.refreshBlame(owner = "xihale", repo = "lithub", path = "src/App.kt")
            assertEquals("parent-1", vm.uiState.value.blame.activeRef)
            assertEquals(listOf("main"), vm.uiState.value.blame.priorRefStack)
            assertEquals(parentRangesV2, vm.uiState.value.blame.ranges)
            assertEquals(listOf("// v2 at parent-1"), vm.uiState.value.blame.overrideLines)
            assertFalse(vm.uiState.value.blame.isRefreshing)
            assertEquals(2, parentBlameCount)
            assertEquals(2, parentFileCount)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun blame_priorRefFileContentFailure_failsClosedWithoutCachingAndRecoversOnRetry() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val fetchedRefs = mutableListOf<String>()
            var fileFetchCount = 0
            var failFileContent = true
            val parentRanges = listOf(sampleBlameRange(sha = "parent-1", parentSha = "parent-2"))
            val rangesByRef =
                mapOf(
                    "main" to listOf(sampleBlameRange(sha = "commit-main", parentSha = "parent-1")),
                    "parent-1" to parentRanges,
                )
            val repo =
                createPriorRefRepository(rangesByRef, fetchedRefs) { path, ref ->
                    fileFetchCount++
                    if (failFileContent) {
                        Result.failure(IOException("historical content unavailable"))
                    } else {
                        Result.success(CodeFile("xihale/lithub", path, ref ?: "HEAD", "kotlin", listOf("// at $ref")))
                    }
                }
            val vm = RepoCodePowerViewModel(repo, customScope = scope)

            vm.toggleBlame(owner = "xihale", repo = "lithub", path = "src/App.kt", ref = "main")
            vm.openPriorBlame(owner = "xihale", repo = "lithub", path = "src/App.kt", parentSha = "parent-1")
            assertEquals("parent-1", vm.uiState.value.blame.activeRef)
            assertEquals(listOf("main"), vm.uiState.value.blame.priorRefStack)
            assertTrue(vm.uiState.value.blame.error is GitHubError.NetworkError)
            assertTrue(
                vm.uiState.value.blame.ranges
                    .isEmpty(),
            )
            assertNull(vm.uiState.value.blame.overrideLines)
            assertFalse(vm.uiState.value.blame.isLoading)

            vm.stepBackPriorBlame(owner = "xihale", repo = "lithub", path = "src/App.kt")
            vm.openPriorBlame(owner = "xihale", repo = "lithub", path = "src/App.kt", parentSha = "parent-1")
            assertEquals(listOf("main", "parent-1", "parent-1"), fetchedRefs)
            assertEquals(2, fileFetchCount)
            assertTrue(vm.uiState.value.blame.error is GitHubError.NetworkError)

            failFileContent = false
            vm.retryBlame(owner = "xihale", repo = "lithub", path = "src/App.kt")
            assertNull(vm.uiState.value.blame.error)
            assertEquals(parentRanges, vm.uiState.value.blame.ranges)
            assertEquals(listOf("// at parent-1"), vm.uiState.value.blame.overrideLines)
            assertFalse(vm.uiState.value.blame.isLoading)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun blame_refreshFailureOnPriorRevision_clearsHistoricalLinesAndSetsError() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            var failFileContent = false
            val parentRanges = listOf(sampleBlameRange(sha = "parent-1", parentSha = "parent-2"))
            val rangesByRef =
                mapOf(
                    "main" to listOf(sampleBlameRange(sha = "commit-main", parentSha = "parent-1")),
                    "parent-1" to parentRanges,
                )
            val repo =
                createPriorRefRepository(rangesByRef, mutableListOf()) { path, ref ->
                    if (failFileContent) {
                        Result.failure(IOException("refresh timeout"))
                    } else {
                        Result.success(CodeFile("xihale/lithub", path, ref ?: "HEAD", "kotlin", listOf("// at $ref")))
                    }
                }
            val vm = RepoCodePowerViewModel(repo, customScope = scope)

            vm.toggleBlame(owner = "xihale", repo = "lithub", path = "src/App.kt", ref = "main")
            vm.openPriorBlame(owner = "xihale", repo = "lithub", path = "src/App.kt", parentSha = "parent-1")
            assertEquals(parentRanges, vm.uiState.value.blame.ranges)
            assertEquals(listOf("// at parent-1"), vm.uiState.value.blame.overrideLines)

            failFileContent = true
            vm.refreshBlame(owner = "xihale", repo = "lithub", path = "src/App.kt")
            assertTrue(vm.uiState.value.blame.error is GitHubError.NetworkError)
            assertTrue(
                vm.uiState.value.blame.ranges
                    .isEmpty(),
            )
            assertNull(vm.uiState.value.blame.overrideLines)
            assertFalse(vm.uiState.value.blame.isLoading)
            assertFalse(vm.uiState.value.blame.isRefreshing)
            assertEquals(listOf("main"), vm.uiState.value.blame.priorRefStack)
        } finally {
            scope.cancel()
        }
    }

    private fun createPriorRefRepository(
        rangesByRef: Map<String, List<BlameRange>>,
        fetchedRefs: MutableList<String>,
        fileContentHandler: suspend (path: String, ref: String?) -> Result<CodeFile> = { path, ref ->
            Result.success(
                CodeFile(
                    repoFullName = "xihale/lithub",
                    path = path,
                    branch = ref ?: "HEAD",
                    language = "kotlin",
                    lines = listOf("// lines at $ref"),
                ),
            )
        },
    ): FakeBlameRepository =
        FakeBlameRepository(
            blameHandler = { _, _, _, ref ->
                fetchedRefs += ref
                Result.success(rangesByRef[ref].orEmpty())
            },
            fileContentHandler = { _, _, path, ref -> fileContentHandler(path, ref) },
        )

    private fun sampleBlameRange(
        sha: String,
        parentSha: String?,
    ): BlameRange =
        BlameRange(
            startingLine = 1,
            endingLine = 5,
            age = 9,
            commitSha = sha,
            abbreviatedSha = sha.take(7),
            messageHeadline = "Message for $sha",
            committedDate = "2026-12-26T10:00:00Z",
            authorName = "xihale",
            parentCommitSha = parentSha,
        )

    private class FakeBlameRepository(
        private val blameHandler: suspend (String, String, String, String) -> Result<List<BlameRange>>,
        private val fileContentHandler: suspend (String, String, String, String?) -> Result<CodeFile> =
            { _, _, _, _ -> Result.failure(UnsupportedOperationException("Not configured")) },
    ) : LitHubRepository by unimplementedRepo {
        override suspend fun getRepoFileBlame(
            owner: String,
            repo: String,
            path: String,
            ref: String,
        ): Result<List<BlameRange>> = blameHandler(owner, repo, path, ref)

        override suspend fun getRepoFileContent(
            owner: String,
            repo: String,
            path: String,
            ref: String?,
        ): Result<CodeFile> = fileContentHandler(owner, repo, path, ref)
    }

    companion object {
        private val unimplementedRepo: LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                error("Unexpected call to LitHubRepository.${method.name}")
            } as LitHubRepository
    }
}
