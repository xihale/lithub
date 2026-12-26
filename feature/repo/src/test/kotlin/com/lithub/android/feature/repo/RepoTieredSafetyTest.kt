package com.lithub.android.feature.repo

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.download.FileDownloadController
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.DownloadTask
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.WorkflowRunItem
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class RepoTieredSafetyTest {
    private data class StarCall(
        val owner: String,
        val repo: String,
        val starred: Boolean,
    )

    private class TestHarness(
        initialStarred: Boolean = true,
        initialStarsCount: Int = 10,
    ) {
        val sampleRepo =
            RepoSummary(
                id = "1",
                owner = "xihale",
                name = "lithub",
                description = "LitHub Android client",
                primaryLanguage = "Kotlin",
                languageColorHex = 0xFFA97BFF,
                starsCount = initialStarsCount,
                forksCount = 2,
                openIssuesCount = 1,
                openPrsCount = 0,
                defaultBranch = "main",
                readmePreview = "# LitHub",
                isStarred = initialStarred,
                viewerCanPush = true,
            )

        val repoFlow = MutableStateFlow<RepoSummary?>(sampleRepo)
        val prsFlow = MutableStateFlow<List<PullRequestDetail>>(emptyList())
        val authFlow =
            MutableStateFlow<AuthState>(
                AuthState.SignedIn(
                    user = GitHubUser(login = "viewer", name = "Viewer", avatarUrl = ""),
                ),
            )
        val downloadsFlow = MutableStateFlow<List<DownloadTask>>(emptyList())
        val setRepoStarredCalls = mutableListOf<StarCall>()
        val toggleStarCalls = mutableListOf<Pair<String, String>>()

        private fun unboxResult(result: Result<*>): Any? {
            val valueField = Result::class.java.getDeclaredField("value")
            valueField.isAccessible = true
            return valueField.get(result)
        }

        val repository: LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, args ->
                val name = method.name
                when {
                    name == "observeRepo" -> repoFlow
                    name == "observeActivePullRequests" -> prsFlow
                    name == "getRepoOverview" -> {
                        val owner = args[0] as String
                        val repoName = args[1] as String
                        sampleRepo.copy(owner = owner, name = repoName)
                    }
                    name.startsWith("setRepoStarred") -> {
                        val owner = args[0] as String
                        val repoName = args[1] as String
                        val starred = args[2] as Boolean
                        setRepoStarredCalls += StarCall(owner, repoName, starred)
                        unboxResult(Result.success(starred))
                    }
                    name.startsWith("toggleStar") -> {
                        val owner = args[0] as String
                        val repoName = args[1] as String
                        toggleStarCalls += owner to repoName
                        Unit
                    }
                    else ->
                        when (method.returnType) {
                            Flow::class.java -> flowOf<Any>()
                            Result::class.java -> unboxResult(Result.success(emptyList<Any>()))
                            Boolean::class.javaPrimitiveType -> false
                            Int::class.javaPrimitiveType -> 0
                            else -> null
                        }
                }
            } as LitHubRepository

        val authRepository: AuthRepository =
            Proxy.newProxyInstance(
                AuthRepository::class.java.classLoader,
                arrayOf(AuthRepository::class.java),
            ) { _, method, _ ->
                when (method.name) {
                    "getAuthState" -> authFlow
                    else -> null
                }
            } as AuthRepository

        val downloadController: FileDownloadController =
            Proxy.newProxyInstance(
                FileDownloadController::class.java.classLoader,
                arrayOf(FileDownloadController::class.java),
            ) { _, method, _ ->
                when (method.name) {
                    "observeDownloads" -> downloadsFlow
                    else -> null
                }
            } as FileDownloadController

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val viewModel =
            RepoViewModel(
                repository = repository,
                authRepository = authRepository,
                downloadController = downloadController,
                viewModelScope = scope,
            )
        private val collector = scope.launch { viewModel.uiState.collect {} }

        suspend fun awaitState(predicate: (RepoUiState) -> Boolean) {
            repeat(50) {
                if (predicate(viewModel.uiState.value)) return
                delay(20)
            }
        }

        fun close() {
            collector.cancel()
            scope.cancel()
        }
    }

    @Test
    fun `starSheet requires unstar confirmation while loading or when in any star list`() {
        val loadingState =
            RepoStarListsSheetState(
                isOpen = true,
                isLoading = true,
                initialListIds = persistentSetOf(),
            )
        val inListState =
            RepoStarListsSheetState(
                isOpen = true,
                isLoading = false,
                initialListIds = persistentSetOf("list-1"),
            )
        val zeroListsState =
            RepoStarListsSheetState(
                isOpen = true,
                isLoading = false,
                initialListIds = persistentSetOf(),
            )

        assertTrue(loadingState.requiresUnstarConfirmation)
        assertTrue(inListState.requiresUnstarConfirmation)
        assertFalse(zeroListsState.requiresUnstarConfirmation)
    }

    @Test
    fun `formatWorkflowRunCancelLabel formats title and run number with fallbacks`() {
        val withTitleAndNumber =
            WorkflowRunItem(
                id = "100",
                name = "CI",
                displayTitle = "Build & Test",
                runNumber = 42,
            )
        val withNameOnly =
            WorkflowRunItem(
                id = "101",
                name = "Release",
                displayTitle = "",
                runNumber = 0,
            )
        val blank =
            WorkflowRunItem(
                id = "102",
                name = "",
                displayTitle = "",
                runNumber = 0,
            )

        assertEquals("Build & Test (#42)", formatWorkflowRunCancelLabel(withTitleAndNumber))
        assertEquals("Release", formatWorkflowRunCancelLabel(withNameOnly))
        assertEquals("Workflow run", formatWorkflowRunCancelLabel(blank))
    }

    @Test
    fun `unstarRepo then undoUnstarRepo restores star state and count`() =
        runBlocking {
            val harness = TestHarness(initialStarred = true, initialStarsCount = 10)
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo?.isStarred == true }

                var unstarSucceeded = false
                harness.viewModel.unstarRepo { result -> unstarSucceeded = result.isSuccess }
                harness.awaitState { it.repo?.isStarred == false }

                assertTrue(unstarSucceeded)
                assertEquals(
                    9,
                    harness.viewModel.uiState.value.repo
                        ?.starsCount,
                )
                assertEquals(listOf(StarCall("xihale", "lithub", false)), harness.setRepoStarredCalls)

                var undoSucceeded = false
                harness.viewModel.undoUnstarRepo { result -> undoSucceeded = result.isSuccess }
                harness.awaitState { it.repo?.isStarred == true }

                assertTrue(undoSucceeded)
                assertEquals(
                    10,
                    harness.viewModel.uiState.value.repo
                        ?.starsCount,
                )
                assertEquals(
                    listOf(
                        StarCall("xihale", "lithub", false),
                        StarCall("xihale", "lithub", true),
                    ),
                    harness.setRepoStarredCalls,
                )
            } finally {
                harness.close()
            }
        }

    @Test
    fun `undoUnstarRepo ignores duplicate undo invocations`() =
        runBlocking {
            val harness = TestHarness(initialStarred = true, initialStarsCount = 10)
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo?.isStarred == true }

                harness.viewModel.unstarRepo()
                harness.awaitState { it.repo?.isStarred == false }

                harness.viewModel.undoUnstarRepo()
                harness.viewModel.undoUnstarRepo()
                harness.awaitState { it.repo?.isStarred == true }

                assertEquals(1, harness.setRepoStarredCalls.count { it.starred })
            } finally {
                harness.close()
            }
        }

    @Test
    fun `undoUnstarRepo is ignored after switching repositories`() =
        runBlocking {
            val harness = TestHarness(initialStarred = true, initialStarsCount = 10)
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo?.isStarred == true }

                harness.viewModel.unstarRepo()
                harness.awaitState { it.repo?.isStarred == false }

                harness.repoFlow.value = harness.sampleRepo.copy(owner = "other", name = "repo", isStarred = false)
                harness.viewModel.loadRepo("other", "repo")
                harness.awaitState { it.repo?.fullName == "other/repo" }

                harness.viewModel.undoUnstarRepo()
                delay(50)

                assertEquals(0, harness.setRepoStarredCalls.count { it.starred })
            } finally {
                harness.close()
            }
        }

    @Test
    fun `undoUnstarRepo is ignored after another star mutation`() =
        runBlocking {
            val harness = TestHarness(initialStarred = true, initialStarsCount = 10)
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo?.isStarred == true }

                harness.viewModel.unstarRepo()
                harness.awaitState { it.repo?.isStarred == false }

                harness.viewModel.toggleStar()
                delay(50)

                harness.viewModel.undoUnstarRepo()
                delay(50)

                assertEquals(1, harness.toggleStarCalls.size)
                assertEquals(0, harness.setRepoStarredCalls.count { it.starred })
            } finally {
                harness.close()
            }
        }
}
