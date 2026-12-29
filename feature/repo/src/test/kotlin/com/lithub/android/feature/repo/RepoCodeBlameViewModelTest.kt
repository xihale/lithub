package com.lithub.android.feature.repo

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.BlameRange
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.GitHubError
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

    private fun createPriorRefRepository(
        rangesByRef: Map<String, List<BlameRange>>,
        fetchedRefs: MutableList<String>,
    ): FakeBlameRepository =
        FakeBlameRepository(
            blameHandler = { _, _, _, ref ->
                fetchedRefs += ref
                Result.success(rangesByRef[ref].orEmpty())
            },
            fileContentHandler = { _, _, path, ref ->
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
        private val blameHandler: (String, String, String, String) -> Result<List<BlameRange>>,
        private val fileContentHandler: (String, String, String, String?) -> Result<CodeFile> =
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
