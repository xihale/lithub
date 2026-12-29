package com.lithub.android.feature.repo

import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.download.FileDownloadController
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.CreatedIssue
import com.lithub.android.core.model.DownloadTask
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubUser
import com.lithub.android.core.model.IssueContactLink
import com.lithub.android.core.model.IssueFormElement
import com.lithub.android.core.model.IssueTemplate
import com.lithub.android.core.model.IssueTemplateConfig
import com.lithub.android.core.model.IssueTemplateDiscoveryResult
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.PullRequestTemplate
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.RepoSummary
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.lang.reflect.Proxy

class RepoComposerTemplatesAndTriageTest {
    private data class RecordedCreateIssue(
        val title: String,
        val body: String,
        val labels: List<String>,
        val assignees: List<String>,
        val milestone: Int?,
    )

    private class Harness(
        viewerCanPush: Boolean = false,
        viewerCanTriage: Boolean? = null,
        val issueTemplatesResult: IssueTemplateDiscoveryResult = IssueTemplateDiscoveryResult(),
        var issueTemplatesProvider: (() -> Result<IssueTemplateDiscoveryResult>)? = null,
        val prTemplatesByRef: Map<String?, List<PullRequestTemplate>> = emptyMap(),
    ) {
        val sampleRepo =
            RepoSummary(
                id = "1",
                owner = "xihale",
                name = "lithub",
                description = "LitHub Android client",
                primaryLanguage = "Kotlin",
                languageColorHex = 0xFFA97BFF,
                starsCount = 10,
                forksCount = 2,
                openIssuesCount = 1,
                openPrsCount = 0,
                defaultBranch = "main",
                readmePreview = "# LitHub",
                viewerCanPush = viewerCanPush,
                viewerCanTriage = viewerCanTriage,
            )

        val repoFlow = MutableStateFlow<RepoSummary?>(sampleRepo)
        val prsFlow = MutableStateFlow<List<PullRequestDetail>>(emptyList())
        val authFlow =
            MutableStateFlow<AuthState>(
                AuthState.SignedIn(
                    user = GitHubUser(login = "contributor", name = "Contributor", avatarUrl = ""),
                ),
            )
        val downloadsFlow = MutableStateFlow<List<DownloadTask>>(emptyList())

        val createdIssues = mutableListOf<RecordedCreateIssue>()
        val prTemplateRefsRequested = mutableListOf<String?>()
        var issueTemplateLoadCount = 0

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
                    name == "getRepoOverview" -> sampleRepo
                    name.startsWith("getIssueTemplates") -> {
                        issueTemplateLoadCount += 1
                        val result = issueTemplatesProvider?.invoke() ?: Result.success(issueTemplatesResult)
                        unboxResult(result)
                    }
                    name.startsWith("getPullRequestTemplates") -> {
                        val ref = args[2] as String?
                        prTemplateRefsRequested += ref
                        unboxResult(Result.success(prTemplatesByRef[ref].orEmpty()))
                    }
                    name.startsWith("createIssue") -> {
                        @Suppress("UNCHECKED_CAST")
                        createdIssues +=
                            RecordedCreateIssue(
                                title = args[2] as String,
                                body = args[3] as String,
                                labels = args[4] as List<String>,
                                assignees = args[5] as List<String>,
                                milestone = args[6] as Int?,
                            )
                        unboxResult(
                            Result.success(
                                CreatedIssue(
                                    number = 42,
                                    title = args[2] as String,
                                    htmlUrl = "https://github.com/xihale/lithub/issues/42",
                                ),
                            ),
                        )
                    }
                    name.startsWith("getRepoIssuesPaged") -> {
                        unboxResult(
                            Result.success(PagedResult<Any>(items = emptyList(), page = 1, hasNextPage = false)),
                        )
                    }
                    else ->
                        when (method.returnType) {
                            Flow::class.java -> flowOf<Any>()
                            Result::class.java -> unboxResult(Result.success(emptyList<Any>()))
                            Boolean::class.javaPrimitiveType -> false
                            Int::class.javaPrimitiveType -> 0
                            Long::class.javaPrimitiveType -> 0L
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

        val vmScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val viewModel =
            RepoViewModel(
                repository = repository,
                authRepository = authRepository,
                downloadController = downloadController,
                viewModelScope = vmScope,
            )
        private val collectorJob =
            vmScope.launch {
                viewModel.uiState.collect {}
            }

        suspend fun awaitState(predicate: (RepoUiState) -> Boolean) {
            repeat(50) {
                if (predicate(viewModel.uiState.value)) return
                delay(15)
            }
            assertTrue("Timed out waiting for expected RepoUiState", predicate(viewModel.uiState.value))
        }

        fun close() {
            collectorJob.cancel()
            vmScope.cancel()
        }
    }

    @Test
    fun `createIssue omits triage metadata for non-collaborators and forwards it for triage collaborators`() =
        runBlocking {
            val nonCollaborator = Harness(viewerCanPush = false, viewerCanTriage = false)
            try {
                nonCollaborator.viewModel.loadRepo("xihale", "lithub")
                nonCollaborator.awaitState { it.repo != null }
                assertFalse(nonCollaborator.viewModel.uiState.value.canTriageIssues)

                nonCollaborator.viewModel.createIssue(
                    title = "Bug report",
                    body = "Details",
                    labels = listOf("bug"),
                    assignees = listOf("octocat"),
                    milestone = 3,
                )
                nonCollaborator.awaitState { nonCollaborator.createdIssues.isNotEmpty() }

                val recorded = nonCollaborator.createdIssues.single()
                assertEquals("Bug report", recorded.title)
                assertTrue(recorded.labels.isEmpty())
                assertTrue(recorded.assignees.isEmpty())
                assertNull(recorded.milestone)
            } finally {
                nonCollaborator.close()
            }

            val triageCollaborator = Harness(viewerCanPush = false, viewerCanTriage = true)
            try {
                triageCollaborator.viewModel.loadRepo("xihale", "lithub")
                triageCollaborator.awaitState { it.repo != null && it.canTriageIssues }
                assertTrue(triageCollaborator.viewModel.uiState.value.canTriageIssues)

                triageCollaborator.viewModel.createIssue(
                    title = "Triage issue",
                    body = "Body",
                    labels = listOf("bug", "p1"),
                    assignees = listOf("octocat"),
                    milestone = 5,
                )
                triageCollaborator.awaitState { triageCollaborator.createdIssues.isNotEmpty() }

                val recorded = triageCollaborator.createdIssues.single()
                assertEquals(listOf("bug", "p1"), recorded.labels)
                assertEquals(listOf("octocat"), recorded.assignees)
                assertEquals(5, recorded.milestone)
            } finally {
                triageCollaborator.close()
            }
        }

    @Test
    fun `openIssueComposer loads issue templates and config asynchronously`() =
        runBlocking {
            val discovery =
                IssueTemplateDiscoveryResult(
                    templates =
                        listOf(
                            IssueTemplate.Markdown(
                                id = ".github/ISSUE_TEMPLATE/bug.md",
                                fileName = "bug.md",
                                path = ".github/ISSUE_TEMPLATE/bug.md",
                                name = "Bug Report",
                                about = "File a bug",
                                title = "[Bug]: ",
                                body = "Steps",
                                labels = listOf("bug"),
                            ),
                        ),
                    config =
                        IssueTemplateConfig(
                            blankIssuesEnabled = false,
                            contactLinks =
                                listOf(
                                    IssueContactLink(
                                        name = "Discussions",
                                        url = "https://github.com/xihale/lithub/discussions",
                                        about = "Ask questions",
                                    ),
                                ),
                        ),
                )
            val harness = Harness(issueTemplatesResult = discovery)
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                harness.viewModel.openIssueComposer()
                harness.awaitState { it.issuesSheet.hasLoadedTemplates && !it.issuesSheet.isLoadingTemplates }

                val sheet = harness.viewModel.uiState.value.issuesSheet
                assertTrue(sheet.isComposerOpen)
                assertEquals(1, sheet.issueTemplates.size)
                assertFalse(sheet.issueTemplateConfig.blankIssuesEnabled)
                assertEquals(1, sheet.issueTemplateConfig.contactLinks.size)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `openPrComposer and loadPrTemplates fetch pull request templates for selected base branch`() =
        runBlocking {
            val mainTemplates =
                listOf(
                    PullRequestTemplate(
                        name = "Pull request template",
                        path = ".github/pull_request_template.md",
                        body = "## Main PR checklist",
                    ),
                )
            val releaseTemplates =
                listOf(
                    PullRequestTemplate(
                        name = "Release hotfix",
                        path = ".github/PULL_REQUEST_TEMPLATE/hotfix.md",
                        body = "## Hotfix checklist",
                    ),
                    PullRequestTemplate(
                        name = "Release feature",
                        path = ".github/PULL_REQUEST_TEMPLATE/feature.md",
                        body = "## Feature checklist",
                    ),
                )
            val harness =
                Harness(
                    prTemplatesByRef =
                        mapOf(
                            "main" to mainTemplates,
                            "release/1.0" to releaseTemplates,
                        ),
                )
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                harness.viewModel.openPrComposer()
                harness.awaitState {
                    !it.pullRequestsSheet.isLoadingPrTemplates && it.pullRequestsSheet.prTemplates.size == 1
                }
                assertEquals("main", harness.viewModel.uiState.value.pullRequestsSheet.prTemplatesBranch)
                assertEquals(
                    "## Main PR checklist",
                    harness.viewModel.uiState.value.pullRequestsSheet.prTemplates[0]
                        .body,
                )

                harness.viewModel.loadPrTemplates("release/1.0")
                harness.awaitState {
                    !it.pullRequestsSheet.isLoadingPrTemplates && it.pullRequestsSheet.prTemplates.size == 2
                }
                assertEquals("release/1.0", harness.viewModel.uiState.value.pullRequestsSheet.prTemplatesBranch)
                assertEquals(listOf("main", "release/1.0"), harness.prTemplateRefsRequested)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `failed template load records error keeps retry unblocked and recovers`() =
        runBlocking {
            val recoveredTemplate =
                IssueTemplate.Markdown(
                    id = ".github/ISSUE_TEMPLATE/bug.md",
                    fileName = "bug.md",
                    path = ".github/ISSUE_TEMPLATE/bug.md",
                    name = "Bug Report",
                    about = "File a bug",
                    title = "[Bug]: ",
                    body = "Steps",
                    labels = listOf("bug"),
                )
            var nextResult: Result<IssueTemplateDiscoveryResult> =
                Result.failure(IOException("Network unavailable"))
            val harness = Harness(issueTemplatesProvider = { nextResult })
            try {
                harness.viewModel.loadRepo("xihale", "lithub")
                harness.awaitState { it.repo != null }

                // First open fails -> records templateLoadError and keeps hasLoadedTemplates = false
                harness.viewModel.openIssueComposer()
                harness.awaitState { !it.issuesSheet.isLoadingTemplates && it.issuesSheet.templateLoadError != null }

                val failedSheet = harness.viewModel.uiState.value.issuesSheet
                assertFalse(failedSheet.hasLoadedTemplates)
                assertEquals(GitHubError.NetworkError, failedSheet.templateLoadError)
                assertEquals(1, harness.issueTemplateLoadCount)

                // Reopening composer retries automatically because hasLoadedTemplates is still false
                nextResult = Result.failure(RuntimeException("HTTP 500 Internal Server Error"))
                harness.viewModel.dismissIssueComposer()
                harness.viewModel.openIssueComposer()
                harness.awaitState {
                    !it.issuesSheet.isLoadingTemplates &&
                        it.issuesSheet.templateLoadError == GitHubError.ServerUnavailable
                }
                assertFalse(harness.viewModel.uiState.value.issuesSheet.hasLoadedTemplates)
                assertEquals(2, harness.issueTemplateLoadCount)

                // Forced retry (from chooser Retry button) clears error and loads templates
                nextResult = Result.success(IssueTemplateDiscoveryResult(templates = listOf(recoveredTemplate)))
                harness.viewModel.loadIssueTemplates(force = true)
                harness.awaitState {
                    it.issuesSheet.hasLoadedTemplates &&
                        !it.issuesSheet.isLoadingTemplates &&
                        it.issuesSheet.issueTemplates.size == 1
                }

                val recoveredSheet = harness.viewModel.uiState.value.issuesSheet
                assertTrue(recoveredSheet.hasLoadedTemplates)
                assertNull(recoveredSheet.templateLoadError)
                assertNotNull(recoveredSheet.issueTemplates.singleOrNull())
                assertEquals(3, harness.issueTemplateLoadCount)
            } finally {
                harness.close()
            }
        }

    @Test
    fun `matchIssueTemplate matches fileName case-insensitively before path fallback`() {
        val markdownTemplate =
            IssueTemplate.Markdown(
                id = ".github/ISSUE_TEMPLATE/bug.md",
                fileName = "bug.md",
                path = ".github/ISSUE_TEMPLATE/bug.md",
                name = "Bug Report",
            )
        val yamlTemplate =
            IssueTemplate.YamlForm(
                id = ".github/ISSUE_TEMPLATE/bug_report.yml",
                fileName = "bug_report.yml",
                path = ".github/ISSUE_TEMPLATE/bug_report.yml",
                name = "Bug Form",
            )
        val templates = listOf(markdownTemplate, yamlTemplate)

        assertEquals(yamlTemplate, matchIssueTemplate(templates, "BUG_REPORT.YML"))
        assertEquals(markdownTemplate, matchIssueTemplate(templates, ".github/ISSUE_TEMPLATE/bug.md"))
        assertEquals(markdownTemplate, matchIssueTemplate(templates, "/.github/issue_template/bug.md"))
        assertNull(matchIssueTemplate(templates, "missing.yml"))
        assertNull(matchIssueTemplate(templates, "   "))
    }

    @Test
    fun `resolveInitialMilestoneNumber matches positive integer number then case-insensitive title`() {
        val milestones =
            listOf(
                RepoMilestone(number = 1, title = "v1.0"),
                RepoMilestone(number = 4, title = "v2.0"),
            )

        assertEquals(4, resolveInitialMilestoneNumber(milestones, "4"))
        assertEquals(4, resolveInitialMilestoneNumber(milestones, "V2.0"))
        assertEquals(1, resolveInitialMilestoneNumber(milestones, " v1.0 "))
        assertNull(resolveInitialMilestoneNumber(milestones, "0"))
        assertNull(resolveInitialMilestoneNumber(milestones, "-2"))
        assertNull(resolveInitialMilestoneNumber(milestones, "v9.9"))
        assertNull(resolveInitialMilestoneNumber(milestones, "   "))
    }

    @Test
    fun `resolveTemplatePrefill merges URL overrides and respects triage permission`() {
        val yamlTemplate =
            IssueTemplate.YamlForm(
                id = "bug-form",
                fileName = "bug_report.yml",
                path = ".github/ISSUE_TEMPLATE/bug_report.yml",
                name = "Bug Report",
                title = "[Bug]: ",
                labels = listOf("bug"),
                assignees = listOf("maintainer"),
                elements =
                    listOf(
                        IssueFormElement.Input(
                            fieldKey = "version",
                            id = "version",
                            label = "Version",
                            value = "1.0",
                        ),
                    ),
            )
        val markdownTemplate =
            IssueTemplate.Markdown(
                id = "bug-md",
                fileName = "bug.md",
                path = ".github/ISSUE_TEMPLATE/bug.md",
                name = "Bug Markdown",
                title = "[Bug]: ",
                body = "Default steps",
                labels = listOf("bug"),
                assignees = listOf("maintainer"),
            )

        val yamlTriage =
            resolveTemplatePrefill(
                template = yamlTemplate,
                initialTitle = null,
                initialBody = null,
                initialLabels = listOf("p1"),
                initialAssignees = listOf("alice", "bob"),
                canTriageIssues = true,
            )
        assertEquals("${ISSUE_COMPOSER_MODE_YAML_PREFIX}bug-form", yamlTriage.modeKey)
        assertEquals("[Bug]: ", yamlTriage.title)
        assertEquals(setOf("bug", "p1"), yamlTriage.labels)
        assertEquals(setOf("maintainer", "alice", "bob"), yamlTriage.assignees)
        assertEquals("1.0", yamlTriage.formValues.textValues["version"])

        val markdownOverride =
            resolveTemplatePrefill(
                template = markdownTemplate,
                initialTitle = "Crash",
                initialBody = "Trace",
                initialLabels = listOf("urgent"),
                initialAssignees = listOf("alice"),
                canTriageIssues = true,
            )
        assertEquals(ISSUE_COMPOSER_MODE_MARKDOWN, markdownOverride.modeKey)
        assertEquals("Crash", markdownOverride.title)
        assertEquals("Trace", markdownOverride.body)
        assertEquals(setOf("bug", "urgent"), markdownOverride.labels)
        assertEquals(setOf("maintainer", "alice"), markdownOverride.assignees)

        val nonTriage =
            resolveTemplatePrefill(
                template = markdownTemplate,
                initialTitle = "Crash",
                initialBody = "Trace",
                initialLabels = listOf("urgent"),
                initialAssignees = listOf("alice"),
                canTriageIssues = false,
            )
        assertEquals("Crash", nonTriage.title)
        assertEquals("Trace", nonTriage.body)
        assertTrue(nonTriage.labels.isEmpty())
        assertTrue(nonTriage.assignees.isEmpty())
    }
}
