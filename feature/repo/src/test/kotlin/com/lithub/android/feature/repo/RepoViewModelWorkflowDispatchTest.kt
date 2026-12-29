package com.lithub.android.feature.repo

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.download.FileDownloadController
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.DownloadTask
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.model.WorkflowDispatchInputType
import com.lithub.android.core.model.WorkflowDispatchMalformedReason
import com.lithub.android.core.model.WorkflowSummary
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class RepoViewModelWorkflowDispatchTest {
    private class DispatchHarness {
        val repoSummary =
            RepoSummary(
                id = "1",
                owner = "xihale",
                name = "lithub",
                description = "LitHub Android client",
                primaryLanguage = "Kotlin",
                languageColorHex = 0xFFA97BFF,
                starsCount = 100,
                forksCount = 12,
                openIssuesCount = 24,
                openPrsCount = 5,
                defaultBranch = "main",
                readmePreview = "# LitHub",
                viewerCanPush = true,
                isStarred = false,
            )

        val repoFlow = MutableStateFlow<RepoSummary?>(repoSummary)
        val authFlow =
            MutableStateFlow<AuthState>(
                AuthState.SignedIn(GitHubUser(login = "viewer", name = "Viewer", avatarUrl = "")),
            )
        val downloadsFlow = MutableStateFlow<List<DownloadTask>>(emptyList())

        var fileContentHandler: suspend (path: String, ref: String?) -> Result<CodeFile> = { path, ref ->
            Result.success(
                CodeFile(
                    repoFullName = "xihale/lithub",
                    path = path,
                    branch = ref ?: "main",
                    language = "YAML",
                    lines = listOf("on: workflow_dispatch"),
                ),
            )
        }
        var environmentsResult: Result<List<String>> = Result.success(listOf("staging", "production"))
        var environmentsHandler: suspend () -> Result<List<String>> = { environmentsResult }
        var workflowsResult: Result<List<WorkflowSummary>> =
            Result.success(
                listOf(WorkflowSummary(id = 1L, name = "Deploy", path = ".github/workflows/deploy.yml")),
            )
        var environmentsCallCount = 0
        var workflowsCallCount = 0
        var forceRefreshCount = 0
        var dispatchedWorkflowId: Long? = null
        var dispatchedRef: String? = null
        var dispatchedInputs: Map<String, String>? = null

        private fun unboxResult(result: Result<*>): Any? {
            val valueField = Result::class.java.getDeclaredField("value")
            valueField.isAccessible = true
            return valueField.get(result)
        }

        private val baseRepoProxy: LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                when (method.returnType) {
                    Flow::class.java -> flowOf<Any>()
                    Result::class.java -> unboxResult(Result.success(emptyList<Any>()))
                    Boolean::class.javaPrimitiveType -> false
                    Int::class.javaPrimitiveType -> 0
                    else -> null
                }
            } as LitHubRepository

        val repository: LitHubRepository =
            object : LitHubRepository by baseRepoProxy {
                override fun observeRepo(
                    owner: String,
                    name: String,
                ): Flow<RepoSummary?> = repoFlow

                override suspend fun getRepoOverview(
                    owner: String,
                    name: String,
                ): RepoSummary = repoSummary

                override fun observeSavedReplies(): Flow<List<SavedReply>> = flowOf(emptyList())

                override suspend fun <T> withForceRefresh(block: suspend () -> T): T {
                    forceRefreshCount += 1
                    return block()
                }

                override suspend fun getRepoFileContent(
                    owner: String,
                    repo: String,
                    path: String,
                    ref: String?,
                ): Result<CodeFile> = fileContentHandler(path, ref)

                override suspend fun getRepoWorkflows(
                    owner: String,
                    repo: String,
                ): Result<List<WorkflowSummary>> {
                    workflowsCallCount += 1
                    return workflowsResult
                }

                override suspend fun getRepoEnvironments(
                    owner: String,
                    repo: String,
                ): Result<List<String>> {
                    environmentsCallCount += 1
                    return environmentsHandler()
                }

                override suspend fun dispatchWorkflow(
                    owner: String,
                    repo: String,
                    workflowId: Long,
                    ref: String,
                    inputs: Map<String, String>,
                ): Result<Unit> {
                    dispatchedWorkflowId = workflowId
                    dispatchedRef = ref
                    dispatchedInputs = inputs
                    return Result.success(Unit)
                }
            }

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

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val viewModel =
            RepoViewModel(
                repository = repository,
                authRepository = authRepository,
                downloadController = downloadController,
                viewModelScope = scope,
            )

        init {
            viewModel.loadRepo("xihale", "lithub")
        }

        suspend fun awaitActions(predicate: (RepoActionsSheetState) -> Boolean) {
            repeat(100) {
                if (predicate(viewModel.actionsState.value)) return
                delay(20)
            }
            assertTrue(
                "Timed out waiting for RepoActionsSheetState condition: ${viewModel.actionsState.value}",
                predicate(viewModel.actionsState.value),
            )
        }

        fun close() {
            scope.cancel()
        }
    }

    @Test
    fun `loadWorkflowDispatchInputs parses YAML inputs and loads environments when needed`() =
        runBlocking {
            val harness = DispatchHarness()
            try {
                harness.fileContentHandler = { path, ref ->
                    Result.success(
                        CodeFile(
                            repoFullName = "xihale/lithub",
                            path = path,
                            branch = ref ?: "main",
                            language = "YAML",
                            lines =
                                """
                                name: Deploy
                                on:
                                  workflow_dispatch:
                                    inputs:
                                      env:
                                        type: environment
                                        required: true
                                        default: staging
                                      dry_run:
                                        type: boolean
                                        default: false
                                """.trimIndent().lines(),
                        ),
                    )
                }

                harness.viewModel.loadWorkflowDispatchInputs(".github/workflows/deploy.yml", "main")
                harness.awaitActions {
                    !it.dispatchInputsState.isLoading &&
                        it.dispatchInputsState.inputs.size == 2 &&
                        it.dispatchInputsState.hasLoadedEnvironments
                }

                val inputsState = harness.viewModel.actionsState.value.dispatchInputsState
                assertEquals(".github/workflows/deploy.yml", inputsState.workflowPath)
                assertEquals("main", inputsState.ref)
                assertEquals(WorkflowDispatchInputType.ENVIRONMENT, inputsState.inputs[0].type)
                assertEquals(listOf("staging", "production"), inputsState.environments)
                assertNull(inputsState.loadError)
                assertNull(inputsState.parseError)
                assertTrue(inputsState.hasWorkflowDispatchTrigger)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `loadWorkflowDispatchInputs reports missing trigger and malformed YAML without blocking`() =
        runBlocking {
            val harness = DispatchHarness()
            try {
                harness.fileContentHandler = { path, ref ->
                    Result.success(
                        CodeFile(
                            repoFullName = "xihale/lithub",
                            path = path,
                            branch = ref ?: "main",
                            language = "YAML",
                            lines = listOf("on: push", "jobs: {}"),
                        ),
                    )
                }
                harness.viewModel.loadWorkflowDispatchInputs(".github/workflows/ci.yml", "main")
                harness.awaitActions {
                    !it.dispatchInputsState.isLoading && !it.dispatchInputsState.hasWorkflowDispatchTrigger
                }
                assertFalse(harness.viewModel.actionsState.value.dispatchInputsState.hasWorkflowDispatchTrigger)

                harness.fileContentHandler = { path, ref ->
                    Result.success(
                        CodeFile(
                            repoFullName = "xihale/lithub",
                            path = path,
                            branch = ref ?: "main",
                            language = "YAML",
                            lines = listOf("on:", "  workflow_dispatch:", "    inputs: [broken"),
                        ),
                    )
                }
                harness.viewModel.loadWorkflowDispatchInputs(".github/workflows/broken.yml", "dev")
                harness.awaitActions {
                    !it.dispatchInputsState.isLoading && it.dispatchInputsState.parseError != null
                }
                assertEquals(
                    WorkflowDispatchMalformedReason.INVALID_YAML_SYNTAX,
                    harness.viewModel.actionsState.value.dispatchInputsState.parseError,
                )
            } finally {
                harness.close()
            }
        }

    @Test
    fun `switching branches cancels stale YAML fetch and dismissing clears state`() =
        runBlocking {
            val harness = DispatchHarness()
            try {
                val firstStarted = CompletableDeferred<Unit>()
                val firstGate = CompletableDeferred<Unit>()
                harness.fileContentHandler = { path, ref ->
                    if (ref == "slow-branch") {
                        firstStarted.complete(Unit)
                        firstGate.await()
                    }
                    Result.success(
                        CodeFile(
                            repoFullName = "xihale/lithub",
                            path = path,
                            branch = ref ?: "main",
                            language = "YAML",
                            lines =
                                """
                                on:
                                  workflow_dispatch:
                                    inputs:
                                      branch_marker:
                                        type: string
                                        default: $ref
                                """.trimIndent().lines(),
                        ),
                    )
                }

                harness.viewModel.loadWorkflowDispatchInputs(".github/workflows/release.yml", "slow-branch")
                firstStarted.await()
                harness.viewModel.loadWorkflowDispatchInputs(".github/workflows/release.yml", "fast-branch")
                firstGate.complete(Unit)

                harness.awaitActions {
                    !it.dispatchInputsState.isLoading &&
                        it.dispatchInputsState.ref == "fast-branch" &&
                        it.dispatchInputsState.inputs
                            .firstOrNull()
                            ?.defaultValue == "fast-branch"
                }
                assertEquals("fast-branch", harness.viewModel.actionsState.value.dispatchInputsState.ref)

                harness.viewModel.dismissDispatchWorkflowSheet()
                assertEquals(DispatchWorkflowInputsState(), harness.viewModel.actionsState.value.dispatchInputsState)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `dispatchWorkflow forwards inputs map to repository`() =
        runBlocking {
            val harness = DispatchHarness()
            try {
                val payload = mapOf("version" to "1.0.0", "dry_run" to "true")
                harness.viewModel.dispatchWorkflow(workflowId = 42L, ref = "release/1.0", inputs = payload)
                harness.awaitActions { !it.isDispatchingWorkflow && harness.dispatchedWorkflowId == 42L }

                assertEquals(42L, harness.dispatchedWorkflowId)
                assertEquals("release/1.0", harness.dispatchedRef)
                assertEquals(payload, harness.dispatchedInputs)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `openDispatchWorkflowSheet prefetches environments before YAML parsing completes`() =
        runBlocking {
            val harness = DispatchHarness()
            try {
                val yamlGate = CompletableDeferred<Unit>()
                val yamlStarted = CompletableDeferred<Unit>()
                harness.fileContentHandler = { path, ref ->
                    yamlStarted.complete(Unit)
                    yamlGate.await()
                    Result.success(
                        CodeFile(
                            repoFullName = "xihale/lithub",
                            path = path,
                            branch = ref ?: "main",
                            language = "YAML",
                            lines =
                                listOf(
                                    "on:",
                                    "  workflow_dispatch:",
                                    "    inputs:",
                                    "      env:",
                                    "        type: environment",
                                ),
                        ),
                    )
                }

                harness.viewModel.openDispatchWorkflowSheet()
                harness.viewModel.loadWorkflowDispatchInputs(".github/workflows/deploy.yml", "main")
                yamlStarted.await()

                harness.awaitActions { it.dispatchInputsState.hasLoadedEnvironments }
                assertEquals(1, harness.environmentsCallCount)
                assertEquals(
                    listOf("staging", "production"),
                    harness.viewModel.actionsState.value.dispatchInputsState.environments,
                )
                assertTrue(harness.viewModel.actionsState.value.dispatchInputsState.isLoading)

                yamlGate.complete(Unit)
                harness.awaitActions { !it.dispatchInputsState.isLoading && it.dispatchInputsState.inputs.size == 1 }
                assertEquals(1, harness.environmentsCallCount)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `dismissing preserves loaded environments and reopening makes zero repeat environment requests`() =
        runBlocking {
            val harness = DispatchHarness()
            try {
                harness.fileContentHandler = { path, ref ->
                    Result.success(
                        CodeFile(
                            repoFullName = "xihale/lithub",
                            path = path,
                            branch = ref ?: "main",
                            language = "YAML",
                            lines =
                                listOf(
                                    "on:",
                                    "  workflow_dispatch:",
                                    "    inputs:",
                                    "      env:",
                                    "        type: environment",
                                ),
                        ),
                    )
                }

                harness.viewModel.openDispatchWorkflowSheet()
                harness.viewModel.loadWorkflowDispatchInputs(".github/workflows/deploy.yml", "main")
                harness.awaitActions {
                    !it.dispatchInputsState.isLoading &&
                        it.dispatchInputsState.inputs.size == 1 &&
                        it.dispatchInputsState.hasLoadedEnvironments
                }
                assertEquals(1, harness.environmentsCallCount)

                harness.viewModel.dismissDispatchWorkflowSheet()
                val afterDismiss = harness.viewModel.actionsState.value.dispatchInputsState
                assertEquals("", afterDismiss.workflowPath)
                assertEquals("", afterDismiss.ref)
                assertTrue(afterDismiss.inputs.isEmpty())
                assertFalse(afterDismiss.isLoadingEnvironments)
                assertTrue(afterDismiss.hasLoadedEnvironments)
                assertEquals(listOf("staging", "production"), afterDismiss.environments)

                harness.viewModel.openDispatchWorkflowSheet()
                harness.viewModel.loadWorkflowDispatchInputs(".github/workflows/deploy.yml", "main")
                harness.awaitActions { !it.dispatchInputsState.isLoading && it.dispatchInputsState.inputs.size == 1 }
                assertEquals(1, harness.environmentsCallCount)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `dismissing during in-flight environment prefetch clears loading flag so reopen retries`() =
        runBlocking {
            val harness = DispatchHarness()
            try {
                val firstStarted = CompletableDeferred<Unit>()
                val firstGate = CompletableDeferred<Unit>()
                harness.environmentsHandler = {
                    if (harness.environmentsCallCount == 1) {
                        firstStarted.complete(Unit)
                        firstGate.await()
                    }
                    Result.success(listOf("staging", "production"))
                }

                harness.viewModel.openDispatchWorkflowSheet()
                firstStarted.await()
                harness.viewModel.dismissDispatchWorkflowSheet()

                val afterDismiss = harness.viewModel.actionsState.value.dispatchInputsState
                assertFalse(afterDismiss.isLoadingEnvironments)
                assertFalse(afterDismiss.hasLoadedEnvironments)

                harness.viewModel.openDispatchWorkflowSheet()
                harness.awaitActions { it.dispatchInputsState.hasLoadedEnvironments }
                assertEquals(2, harness.environmentsCallCount)
                assertEquals(
                    listOf("staging", "production"),
                    harness.viewModel.actionsState.value.dispatchInputsState.environments,
                )
            } finally {
                harness.close()
            }
        }

    @Test
    fun `dispatchWorkflow success preserves loaded environments while clearing workflow inputs`() =
        runBlocking {
            val harness = DispatchHarness()
            try {
                harness.viewModel.openDispatchWorkflowSheet()
                harness.viewModel.loadWorkflowDispatchInputs(".github/workflows/deploy.yml", "main")
                harness.awaitActions {
                    !it.dispatchInputsState.isLoading && it.dispatchInputsState.hasLoadedEnvironments
                }

                harness.viewModel.dispatchWorkflow(workflowId = 1L, ref = "main")
                harness.awaitActions { !it.isDispatchingWorkflow && !it.isDispatchSheetOpen }

                val afterDispatch = harness.viewModel.actionsState.value.dispatchInputsState
                assertEquals("", afterDispatch.workflowPath)
                assertTrue(afterDispatch.inputs.isEmpty())
                assertTrue(afterDispatch.hasLoadedEnvironments)
                assertEquals(listOf("staging", "production"), afterDispatch.environments)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `loadRepoWorkflows uses withForceRefresh only when refreshing`() =
        runBlocking {
            val harness = DispatchHarness()
            try {
                harness.viewModel.loadRepoWorkflows(isRefresh = false)
                harness.awaitActions { !it.isLoadingWorkflows && it.workflows.size == 1 }
                assertEquals(1, harness.workflowsCallCount)
                assertEquals(0, harness.forceRefreshCount)

                harness.viewModel.loadRepoWorkflows(isRefresh = true)
                harness.awaitActions { !it.isRefreshing && harness.workflowsCallCount == 2 }
                assertEquals(1, harness.forceRefreshCount)
            } finally {
                harness.close()
            }
        }
}
