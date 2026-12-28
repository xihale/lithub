package com.lithub.android.feature.pr

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.OrgTeamSummary
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.SimpleUser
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

class ThreadTriageCoordinatorTest {
    private class FakeTriageRepo : LitHubRepository by unimplementedRepo {
        var labelFetchCount = 0
        var setLabelsGate: CompletableDeferred<Result<List<RepoLabel>>>? = null
        var setLabelsResult: Result<List<RepoLabel>> = Result.success(listOf(RepoLabel("bug")))
        var setMilestoneResult: Result<IssueDetail> =
            Result.success(
                IssueDetail(
                    owner = "acme",
                    repo = "lithub",
                    number = 1,
                    title = "t",
                    state = "OPEN",
                    author = "octocat",
                    milestone = "v1.0",
                    milestoneNumber = 1,
                ),
            )

        override suspend fun getRepoLabels(
            owner: String,
            repo: String,
        ): Result<List<RepoLabel>> {
            labelFetchCount++
            return Result.success(listOf(RepoLabel("bug"), RepoLabel("enhancement")))
        }

        override suspend fun getRepoAssignees(
            owner: String,
            repo: String,
        ): Result<List<SimpleUser>> = Result.success(listOf(SimpleUser("octocat")))

        override suspend fun getOrgTeams(org: String): Result<List<OrgTeamSummary>> =
            Result.success(listOf(OrgTeamSummary(id = 1L, name = "Core", slug = "core")))

        override suspend fun getRepoMilestones(
            owner: String,
            repo: String,
            state: String,
        ): Result<List<RepoMilestone>> = Result.success(listOf(RepoMilestone(number = 1, title = "v1.0")))

        override suspend fun setIssueLabels(
            owner: String,
            repo: String,
            number: Int,
            labels: List<String>,
        ): Result<List<RepoLabel>> = setLabelsGate?.await() ?: setLabelsResult

        override suspend fun setIssueMilestone(
            owner: String,
            repo: String,
            number: Int,
            milestoneNumber: Int?,
        ): Result<IssueDetail> = setMilestoneResult
    }

    @Test
    fun openPickerCachesOptionsAndResetRespectsPreserveRepoCache() {
        val repo = FakeTriageRepo()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val coordinator = ThreadTriageCoordinator(repo, scope)
        try {
            val openRequest =
                TriagePickerOpenRequest(
                    kind = TriagePickerKind.LABELS,
                    owner = "acme",
                    repo = "lithub",
                    initialLabels = setOf("bug"),
                    initialUsers = emptySet(),
                    initialMilestoneNumber = null,
                    isActiveRepo = { true },
                )
            coordinator.openPicker(openRequest)
            assertEquals(1, repo.labelFetchCount)
            assertEquals(
                listOf("bug", "enhancement"),
                coordinator.state.value.repoLabels
                    .map { it.name },
            )

            // Second open reuses cache without refetching
            coordinator.dismissPicker()
            coordinator.openPicker(openRequest)
            assertEquals(1, repo.labelFetchCount)

            // retryLoadOptions forces a refetch
            coordinator.retryLoadOptions("acme", "lithub", isActiveRepo = { true })
            assertEquals(2, repo.labelFetchCount)

            // reset(preserveRepoCache = true) keeps cached labels
            coordinator.reset(preserveRepoCache = true)
            assertNull(coordinator.state.value.activeTriagePicker)
            assertEquals(2, coordinator.state.value.repoLabels.size)

            // reset(preserveRepoCache = false) clears cache
            coordinator.reset(preserveRepoCache = false)
            assertTrue(
                coordinator.state.value.repoLabels
                    .isEmpty(),
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun saveLabelsSelection_handlesOptimisticRollbackAndStaleThreadGuard() {
        val repo = FakeTriageRepo()
        val gate = CompletableDeferred<Result<List<RepoLabel>>>()
        repo.setLabelsGate = gate
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val coordinator = ThreadTriageCoordinator(repo, scope)
        val optimistic = mutableListOf<List<String>>()
        val failed = mutableListOf<Pair<List<String>, GitHubError>>()
        var activeThread = 1
        try {
            coordinator.openPicker(
                TriagePickerOpenRequest(
                    kind = TriagePickerKind.LABELS,
                    owner = "acme",
                    repo = "lithub",
                    initialLabels = setOf("bug"),
                    initialUsers = emptySet(),
                    initialMilestoneNumber = null,
                    isActiveRepo = { true },
                ),
            )
            coordinator.toggleLabel("enhancement")
            assertEquals(setOf("bug", "enhancement"), coordinator.state.value.triageSelectedLabels)

            val callbacks =
                TriageSaveCallbacks(
                    onOptimisticLabels = { optimistic += it },
                    onLabelsSaved = { _, _ -> error("Unexpected save") },
                    onLabelsFailed = { prev, err -> failed += prev to err },
                    onOptimisticAssignees = {},
                    onAssigneesSaved = { _, _ -> },
                    onAssigneesFailed = { _, _ -> },
                    onOptimisticMilestone = { _, _ -> },
                    onMilestoneSaved = { _, _, _ -> },
                    onMilestoneFailed = { _, _, _ -> },
                )
            coordinator.saveSelection(
                request =
                    TriageSaveRequest(
                        owner = "acme",
                        repo = "lithub",
                        number = 1,
                        currentLabels = listOf("bug"),
                        currentAssignees = emptyList(),
                        currentMilestone = null,
                        currentMilestoneNumber = null,
                        isActiveThread = { activeThread == 1 },
                    ),
                callbacks = callbacks,
            )
            assertTrue(coordinator.state.value.isSavingTriage)
            assertEquals(listOf("bug", "enhancement"), optimistic.single())

            gate.complete(Result.failure(IOException("failed")))
            assertFalse(coordinator.state.value.isSavingTriage)
            assertEquals(1, failed.size)
            assertEquals(listOf("bug"), failed.single().first)

            // Stale thread suppresses late completion
            val staleGate = CompletableDeferred<Result<List<RepoLabel>>>()
            repo.setLabelsGate = staleGate
            coordinator.saveSelection(
                request =
                    TriageSaveRequest(
                        owner = "acme",
                        repo = "lithub",
                        number = 1,
                        currentLabels = listOf("bug"),
                        currentAssignees = emptyList(),
                        currentMilestone = null,
                        currentMilestoneNumber = null,
                        isActiveThread = { activeThread == 1 },
                    ),
                callbacks = callbacks,
            )
            activeThread = 2
            coordinator.reset()
            staleGate.complete(Result.failure(IOException("late")))
            assertEquals(1, failed.size)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun saveReviewers_delegatesToCustomReviewerHook() {
        val repo = FakeTriageRepo()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val coordinator = ThreadTriageCoordinator(repo, scope)
        var capturedUsers: Set<String> = emptySet()
        var capturedTeams: Set<String> = emptySet()
        try {
            coordinator.openPicker(
                TriagePickerOpenRequest(
                    kind = TriagePickerKind.REVIEWERS,
                    owner = "acme",
                    repo = "lithub",
                    initialLabels = emptySet(),
                    initialUsers = emptySet(),
                    initialTeams = emptySet(),
                    initialMilestoneNumber = null,
                    isActiveRepo = { true },
                ),
            )
            coordinator.toggleUser("octocat")
            coordinator.toggleTeam("core")

            coordinator.saveSelection(
                request =
                    TriageSaveRequest(
                        owner = "acme",
                        repo = "lithub",
                        number = 7,
                        currentLabels = emptyList(),
                        currentAssignees = emptyList(),
                        currentMilestone = null,
                        currentMilestoneNumber = null,
                        isActiveThread = { true },
                    ),
                callbacks =
                    TriageSaveCallbacks(
                        onOptimisticLabels = {},
                        onLabelsSaved = { _, _ -> },
                        onLabelsFailed = { _, _ -> },
                        onOptimisticAssignees = {},
                        onAssigneesSaved = { _, _ -> },
                        onAssigneesFailed = { _, _ -> },
                        onOptimisticMilestone = { _, _ -> },
                        onMilestoneSaved = { _, _, _ -> },
                        onMilestoneFailed = { _, _, _ -> },
                        onSaveReviewers = { users, teams, setSaving, completePicker ->
                            capturedUsers = users
                            capturedTeams = teams
                            setSaving(true)
                            assertTrue(coordinator.state.value.isSavingTriage)
                            completePicker()
                        },
                    ),
            )
            assertEquals(setOf("octocat"), capturedUsers)
            assertEquals(setOf("core"), capturedTeams)
            assertNull(coordinator.state.value.activeTriagePicker)
            assertFalse(coordinator.state.value.isSavingTriage)
        } finally {
            scope.cancel()
        }
    }

    private companion object {
        private val unimplementedRepo: LitHubRepository =
            Proxy.newProxyInstance(
                LitHubRepository::class.java.classLoader,
                arrayOf(LitHubRepository::class.java),
            ) { _, method, _ ->
                throw UnsupportedOperationException("Unexpected call: ${method.name}")
            } as LitHubRepository
    }
}
