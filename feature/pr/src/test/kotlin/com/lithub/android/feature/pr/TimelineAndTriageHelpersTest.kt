package com.lithub.android.feature.pr

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.ActivityEvent
import com.lithub.android.core.model.CodeFile
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.CodeTheme
import com.lithub.android.core.model.CommentReaction
import com.lithub.android.core.model.CommitDetail
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.ContributionCalendar
import com.lithub.android.core.model.CreateRepoRequest
import com.lithub.android.core.model.CreatedIssue
import com.lithub.android.core.model.CreatedRepo
import com.lithub.android.core.model.DiffFile
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.GitHubEventItem
import com.lithub.android.core.model.IssueDetail
import com.lithub.android.core.model.IssueSummary
import com.lithub.android.core.model.NotificationItem
import com.lithub.android.core.model.OrgTeamSummary
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrReviewSummary
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.PullRequestReviewThread
import com.lithub.android.core.model.ReleaseItem
import com.lithub.android.core.model.RepoBranchItem
import com.lithub.android.core.model.RepoContentItem
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.RepoSummary
import com.lithub.android.core.model.RepoWatchState
import com.lithub.android.core.model.SimpleUser
import com.lithub.android.core.model.ThemeMode
import com.lithub.android.core.model.TimelineComment
import com.lithub.android.core.model.UserProfileDetail
import com.lithub.android.core.model.UserSummary
import com.lithub.android.core.model.WorkflowJobItem
import com.lithub.android.core.model.WorkflowRunItem
import com.lithub.android.core.model.WorkflowSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class TimelineAndTriageHelpersTest {
    private fun event(
        id: String,
        type: String = "commented",
        body: String = "",
    ) = PrTimelineEvent(
        id = id,
        eventType = type,
        actorLogin = "octocat",
        createdAt = "just now",
        body = body,
    )

    @Test
    fun resolveTimelineTailTargetPage_prefersLastPageOtherwiseCoercesCurrentPage() {
        assertEquals(5, resolveTimelineTailTargetPage(timelineCurrentPage = 2, timelineLastPage = 5))
        assertEquals(3, resolveTimelineTailTargetPage(timelineCurrentPage = 3, timelineLastPage = null))
        assertEquals(1, resolveTimelineTailTargetPage(timelineCurrentPage = 0, timelineLastPage = null))
        assertEquals(1, resolveTimelineTailTargetPage(timelineCurrentPage = -2, timelineLastPage = null))
    }

    @Test
    fun mergeTimelineTailPage_whenTailAheadOfCurrentPage_keepsCurrentPageAndHasMore() {
        val existing = listOf(event("p1-0"), event("p2-0"))
        val pageResult =
            PagedResult(
                items = listOf(event("p5-0", body = "new")),
                page = 5,
                hasNextPage = false,
                lastPage = 5,
            )

        val merged =
            mergeTimelineTailPage(
                existingEvents = existing,
                currentPage = 2,
                lastPage = 5,
                hasMore = true,
                targetPage = 5,
                pageResult = pageResult,
            )

        assertEquals(listOf("p1-0", "p2-0", "p5-0"), merged.timelineEvents.map { it.id })
        assertEquals(2, merged.timelineCurrentPage)
        assertEquals(5, merged.timelineLastPage)
        assertTrue(merged.timelineHasMore)
    }

    @Test
    fun mergeTimelineTailPage_whenAtCurrentTailOrInitialLoad_advancesPageAndUpdatesHasMore() {
        val existing = listOf(event("1", body = "old"))
        val pageResult =
            PagedResult(
                items = listOf(event("1", body = "updated"), event("2")),
                page = 2,
                hasNextPage = true,
                lastPage = null,
            )

        val merged =
            mergeTimelineTailPage(
                existingEvents = existing,
                currentPage = 2,
                lastPage = 2,
                hasMore = false,
                targetPage = 2,
                pageResult = pageResult,
            )

        assertEquals(listOf("1", "2"), merged.timelineEvents.map { it.id })
        assertEquals("updated", merged.timelineEvents[0].body)
        assertEquals(2, merged.timelineCurrentPage)
        assertEquals(3, merged.timelineLastPage)
        assertTrue(merged.timelineHasMore)

        val initialMerged =
            mergeTimelineTailPage(
                existingEvents = emptyList(),
                currentPage = 0,
                lastPage = null,
                hasMore = true,
                targetPage = 1,
                pageResult = PagedResult(items = listOf(event("10")), page = 1, hasNextPage = false, lastPage = null),
            )
        assertEquals(1, initialMerged.timelineCurrentPage)
        assertEquals(1, initialMerged.timelineLastPage)
        assertFalse(initialMerged.timelineHasMore)
    }

    @Test
    fun fetchTimelineTailPage_usesForceRefreshAndDelegatesTargetPage() =
        runBlocking {
            val repo = FakeTriageAndTailRepository()
            val result = fetchTimelineTailPage(repo, "octocat", "hello", number = 42, targetPage = 4)

            assertTrue(result.isSuccess)
            assertEquals(listOf(Triple("octocat/hello#42", 4, true)), repo.tailCalls)
        }

    @Test
    fun hasLoadedTriageOptions_checksCorrectCollectionPerKind() {
        val labels = listOf(RepoLabel(name = "bug", colorHex = "ff0000"))
        val users = listOf(SimpleUser(login = "alice", avatarUrl = ""))
        val milestones = listOf(RepoMilestone(number = 1, title = "v1.0"))

        assertTrue(hasLoadedTriageOptions(TriagePickerKind.LABELS, labels, emptyList(), emptyList()))
        assertFalse(hasLoadedTriageOptions(TriagePickerKind.LABELS, emptyList(), users, milestones))

        assertTrue(hasLoadedTriageOptions(TriagePickerKind.ASSIGNEES, emptyList(), users, emptyList()))
        assertFalse(hasLoadedTriageOptions(TriagePickerKind.REVIEWERS, emptyList(), users, emptyList()))
        assertTrue(
            hasLoadedTriageOptions(
                kind = TriagePickerKind.REVIEWERS,
                labels = emptyList(),
                assignees = users,
                milestones = emptyList(),
                orgTeamsLoaded = true,
            ),
        )
        assertFalse(hasLoadedTriageOptions(TriagePickerKind.REVIEWERS, labels, emptyList(), milestones))

        assertTrue(hasLoadedTriageOptions(TriagePickerKind.MILESTONE, emptyList(), emptyList(), milestones))
        assertFalse(hasLoadedTriageOptions(TriagePickerKind.MILESTONE, labels, users, emptyList()))
    }

    @Test
    fun fetchTriageOptions_dispatchesAllKindsAndClassifiesFailures() =
        runBlocking {
            val repo = FakeTriageAndTailRepository()

            val labelsResult = fetchTriageOptions(repo, "octocat", "hello", TriagePickerKind.LABELS)
            assertEquals(TriageOptionsFetchResult.Labels(repo.labels), labelsResult)

            val assigneesResult = fetchTriageOptions(repo, "octocat", "hello", TriagePickerKind.ASSIGNEES)
            assertEquals(TriageOptionsFetchResult.Assignees(repo.assignees), assigneesResult)

            val reviewersResult = fetchTriageOptions(repo, "octocat", "hello", TriagePickerKind.REVIEWERS)
            assertEquals(TriageOptionsFetchResult.Reviewers(repo.assignees, repo.orgTeams), reviewersResult)

            val milestoneResult = fetchTriageOptions(repo, "octocat", "hello", TriagePickerKind.MILESTONE)
            assertEquals(TriageOptionsFetchResult.Milestones(repo.milestones), milestoneResult)

            val failure = IOException("network down")
            repo.failureToThrow = failure
            val expectedError = GitHubErrorFormatter.classify(failure)

            assertEquals(
                TriageOptionsFetchResult.Failure(expectedError),
                fetchTriageOptions(repo, "octocat", "hello", TriagePickerKind.LABELS),
            )
            assertEquals(
                TriageOptionsFetchResult.Failure(expectedError),
                fetchTriageOptions(repo, "octocat", "hello", TriagePickerKind.ASSIGNEES),
            )
            assertEquals(
                TriageOptionsFetchResult.Failure(expectedError),
                fetchTriageOptions(repo, "octocat", "hello", TriagePickerKind.REVIEWERS),
            )
            assertEquals(
                TriageOptionsFetchResult.Failure(expectedError),
                fetchTriageOptions(repo, "octocat", "hello", TriagePickerKind.MILESTONE),
            )
        }

    @Test
    fun fetchTriageOptions_reviewersTreats403And404OrgTeamsAsEmptyList() =
        runBlocking {
            val repo = FakeTriageAndTailRepository()
            for (statusCode in listOf(403, 404)) {
                repo.orgTeamsError =
                    HttpException(
                        Response.error<Any>(
                            statusCode,
                            """{"message":"Not Found"}""".toResponseBody("application/json".toMediaType()),
                        ),
                    )
                val result = fetchTriageOptions(repo, "octocat", "hello", TriagePickerKind.REVIEWERS)
                assertEquals(TriageOptionsFetchResult.Reviewers(repo.assignees, emptyList()), result)
            }
        }
}

private class FakeTriageAndTailRepository : LitHubRepository {
    var forceRefreshDepth = 0
    val tailCalls = mutableListOf<Triple<String, Int, Boolean>>()
    val labels = listOf(RepoLabel(name = "bug", colorHex = "d73a4a"))
    val orgTeams = listOf(OrgTeamSummary(id = 1L, name = "Android Core", slug = "android-core"))
    var orgTeamsError: Throwable? = null
    val assignees = listOf(SimpleUser(login = "octocat", avatarUrl = ""))
    val milestones = listOf(RepoMilestone(number = 7, title = "Q4"))
    var failureToThrow: Throwable? = null

    override suspend fun <T> withForceRefresh(block: suspend () -> T): T {
        forceRefreshDepth += 1
        return try {
            block()
        } finally {
            forceRefreshDepth -= 1
        }
    }

    override suspend fun getIssueTimelinePaged(
        owner: String,
        repo: String,
        number: Int,
        page: Int,
    ): Result<PagedResult<PrTimelineEvent>> {
        tailCalls += Triple("$owner/$repo#$number", page, forceRefreshDepth > 0)
        return Result.success(
            PagedResult(
                items = emptyList(),
                page = page,
                hasNextPage = false,
                lastPage = page,
            ),
        )
    }

    override suspend fun getRepoLabels(
        owner: String,
        repo: String,
    ): Result<List<RepoLabel>> = failureToThrow?.let { Result.failure(it) } ?: Result.success(labels)

    override suspend fun getRepoAssignees(
        owner: String,
        repo: String,
    ): Result<List<SimpleUser>> = failureToThrow?.let { Result.failure(it) } ?: Result.success(assignees)

    override suspend fun getRepoMilestones(
        owner: String,
        repo: String,
        state: String,
    ): Result<List<RepoMilestone>> = failureToThrow?.let { Result.failure(it) } ?: Result.success(milestones)

    override fun observeAllRepos(): Flow<List<RepoSummary>> = flowOf(emptyList())

    override fun observeRepo(
        owner: String,
        name: String,
    ): Flow<RepoSummary?> = flowOf(null)

    override fun observeActivePullRequests(): Flow<List<PullRequestDetail>> = flowOf(emptyList())

    override fun observePullRequest(
        repoFullName: String,
        number: Int,
    ): Flow<PullRequestDetail?> = flowOf(null)

    override fun observeNotifications(): Flow<List<NotificationItem>> = flowOf(emptyList())

    override fun observeDiffFiles(
        repoFullName: String,
        prNumber: Int,
    ): Flow<List<DiffFile>> = flowOf(emptyList())

    override fun observeActivityEvents(): Flow<List<ActivityEvent>> = flowOf(emptyList())

    override suspend fun getRepoOverview(
        owner: String,
        name: String,
    ): RepoSummary? = null

    override suspend fun getPullRequestDetail(
        repoFullName: String,
        number: Int,
    ): PullRequestDetail = TODO()

    override suspend fun getDiffFiles(
        repoFullName: String,
        number: Int,
    ): List<DiffFile> = emptyList()

    override fun searchRepos(query: String): Flow<List<RepoSummary>> = flowOf(emptyList())

    override fun searchRepos(
        query: String,
        sort: String?,
    ): Flow<List<RepoSummary>> = flowOf(emptyList())

    override fun searchUsers(
        query: String,
        sort: String?,
    ): Flow<List<UserSummary>> = flowOf(emptyList())

    override fun searchCode(query: String): Flow<List<CodeSearchMatch>> = flowOf(emptyList())

    override suspend fun setThemeMode(mode: ThemeMode) {}

    override fun observeCodeTheme(): Flow<CodeTheme> = flowOf(CodeTheme.VITESSE)

    override suspend fun setCodeTheme(theme: CodeTheme) {}

    override suspend fun toggleStar(
        owner: String,
        name: String,
    ) {}

    override suspend fun toggleNotificationSaved(notificationId: String) {}

    override suspend fun markNotificationReadResult(notificationId: String): Result<Unit> = Result.success(Unit)

    override suspend fun markAllNotificationsRead(): Result<Unit> = Result.success(Unit)

    override suspend fun toggleDiffFileViewed(
        repoFullName: String,
        prNumber: Int,
        filePath: String,
    ) {}

    override suspend fun createIssue(
        owner: String,
        repo: String,
        title: String,
        body: String,
        labels: List<String>,
        assignees: List<String>,
        milestone: Int?,
    ): Result<CreatedIssue> = TODO()

    override suspend fun getRepoDirectoryContents(
        owner: String,
        repo: String,
        path: String,
        ref: String?,
    ): Result<List<RepoContentItem>> = TODO()

    override suspend fun getRepoFileContent(
        owner: String,
        repo: String,
        path: String,
        ref: String?,
    ): Result<CodeFile> = TODO()

    override suspend fun refreshAll(): Result<Unit> = Result.success(Unit)

    override suspend fun clearLocalData() {}

    override suspend fun getUserProfile(username: String): Result<UserProfileDetail> = TODO()

    override suspend fun getUserRepos(
        username: String,
        sort: String,
    ): Result<List<RepoSummary>> = TODO()

    override suspend fun getUserStarredRepos(username: String): Result<List<RepoSummary>> = TODO()

    override suspend fun getAuthenticatedUserStarredRepos(): Result<List<RepoSummary>> = TODO()

    override suspend fun getUserFollowers(username: String): Result<List<UserSummary>> = TODO()

    override suspend fun getUserFollowing(username: String): Result<List<UserSummary>> = TODO()

    override suspend fun getUserPublicEvents(
        username: String,
        isOrganization: Boolean,
    ): Result<List<GitHubEventItem>> = TODO()

    override suspend fun getUserContributionCalendar(username: String): Result<ContributionCalendar> = TODO()

    override suspend fun getReceivedEvents(username: String?): Result<List<GitHubEventItem>> = TODO()

    override suspend fun getUserGists(username: String): Result<List<GistSummary>> = TODO()

    override suspend fun getGistDetail(gistId: String): Result<GistSummary> = TODO()

    override suspend fun followUser(username: String): Result<Unit> = TODO()

    override suspend fun unfollowUser(username: String): Result<Unit> = TODO()

    override suspend fun createRepository(request: CreateRepoRequest): Result<CreatedRepo> = TODO()

    override suspend fun getRepoBranches(
        owner: String,
        repo: String,
    ): Result<List<RepoBranchItem>> = TODO()

    override suspend fun getRepoTags(
        owner: String,
        repo: String,
    ): Result<List<RepoBranchItem>> = TODO()

    override suspend fun getRepoCommits(
        owner: String,
        repo: String,
        branch: String?,
    ): Result<List<CommitSummary>> = TODO()

    override suspend fun getCommitDetail(
        owner: String,
        repo: String,
        sha: String,
    ): Result<CommitDetail> = TODO()

    override suspend fun getRepoReleases(
        owner: String,
        repo: String,
    ): Result<List<ReleaseItem>> = TODO()

    override suspend fun getRepoWorkflowRuns(
        owner: String,
        repo: String,
    ): Result<List<WorkflowRunItem>> = TODO()

    override suspend fun getWorkflowRunJobs(
        owner: String,
        name: String,
        runId: Long,
    ): Result<List<WorkflowJobItem>> = TODO()

    override suspend fun getWorkflowJobLogs(
        owner: String,
        name: String,
        jobId: Long,
    ): Result<String> = TODO()

    override suspend fun getRepoContributors(
        owner: String,
        repo: String,
    ): Result<List<UserSummary>> = TODO()

    override suspend fun getRepoStargazers(
        owner: String,
        repo: String,
    ): Result<List<UserSummary>> = TODO()

    override suspend fun setRepoWatchState(
        owner: String,
        repo: String,
        state: RepoWatchState,
    ): Result<RepoWatchState> = TODO()

    override suspend fun forkRepository(
        owner: String,
        repo: String,
    ): Result<RepoSummary> = TODO()

    override suspend fun getRepoForksPaged(
        owner: String,
        repo: String,
        sort: String,
        page: Int,
        perPage: Int,
    ): Result<PagedResult<RepoSummary>> = TODO()

    override suspend fun getRepoIssues(
        owner: String,
        repo: String,
        state: String,
        includePullRequests: Boolean,
    ): Result<List<IssueSummary>> = TODO()

    override suspend fun getIssueDetail(
        owner: String,
        repo: String,
        number: Int,
    ): Result<IssueDetail> = TODO()

    override suspend fun postIssueComment(
        owner: String,
        repo: String,
        number: Int,
        body: String,
    ): Result<TimelineComment> = TODO()

    override suspend fun updateIssue(
        owner: String,
        repo: String,
        number: Int,
        title: String?,
        body: String?,
        state: String?,
        stateReason: String?,
        assignees: List<String>?,
        milestone: Int?,
    ): Result<IssueDetail> = TODO()

    override suspend fun postPullRequestComment(
        repoFullName: String,
        prNumber: Int,
        body: String,
    ): Result<TimelineComment> = TODO()

    override suspend fun submitPullRequestReview(
        repoFullName: String,
        prNumber: Int,
        event: String,
        body: String,
    ): Result<Unit> = TODO()

    override suspend fun mergePullRequest(
        repoFullName: String,
        prNumber: Int,
        mergeMethod: String,
        commitTitle: String?,
        commitMessage: String?,
    ): Result<Unit> = TODO()

    override suspend fun updatePullRequest(
        repoFullName: String,
        prNumber: Int,
        title: String?,
        body: String?,
        state: String?,
    ): Result<PullRequestDetail> = TODO()

    override suspend fun getPullRequestCommits(
        repoFullName: String,
        prNumber: Int,
    ): Result<List<CommitSummary>> = TODO()

    override suspend fun getPullRequestReviews(
        owner: String,
        repo: String,
        number: Int,
    ): Result<List<PrReviewSummary>> = TODO()

    override suspend fun getIssueTimeline(
        owner: String,
        repo: String,
        number: Int,
        page: Int,
    ): Result<List<PrTimelineEvent>> = TODO()

    override suspend fun setIssueLabels(
        owner: String,
        repo: String,
        number: Int,
        labels: List<String>,
    ): Result<List<RepoLabel>> = TODO()

    override suspend fun setIssueAssignees(
        owner: String,
        repo: String,
        number: Int,
        assignees: List<String>,
    ): Result<IssueDetail> = TODO()

    override suspend fun setIssueMilestone(
        owner: String,
        repo: String,
        number: Int,
        milestoneNumber: Int?,
    ): Result<IssueDetail> = TODO()

    override suspend fun requestPullRequestReviewers(
        owner: String,
        repo: String,
        pullNumber: Int,
        reviewers: List<String>,
        teamReviewers: List<String>,
    ): Result<Unit> = TODO()

    override suspend fun removePullRequestReviewers(
        owner: String,
        repo: String,
        pullNumber: Int,
        reviewers: List<String>,
        teamReviewers: List<String>,
    ): Result<Unit> = TODO()

    override suspend fun getOrgTeams(org: String): Result<List<OrgTeamSummary>> {
        failureToThrow?.let { return Result.failure(it) }
        orgTeamsError?.let { return Result.failure(it) }
        return Result.success(orgTeams)
    }

    override suspend fun markPullRequestReadyForReview(pullRequestNodeId: String): Result<Unit> = TODO()

    override suspend fun convertPullRequestToDraft(pullRequestNodeId: String): Result<Unit> = TODO()

    override suspend fun lockIssue(
        owner: String,
        repo: String,
        number: Int,
        lockReason: String?,
    ): Result<Unit> = TODO()

    override suspend fun unlockIssue(
        owner: String,
        repo: String,
        number: Int,
    ): Result<Unit> = TODO()

    override suspend fun getPullRequestReviewThreads(
        owner: String,
        repo: String,
        number: Int,
    ): Result<List<PullRequestReviewThread>> = TODO()

    override suspend fun resolveReviewThread(threadId: String): Result<Unit> = TODO()

    override suspend fun unresolveReviewThread(threadId: String): Result<Unit> = TODO()

    override suspend fun updateIssueComment(
        owner: String,
        repo: String,
        commentId: Long,
        body: String,
    ): Result<TimelineComment> = TODO()

    override suspend fun deleteIssueComment(
        owner: String,
        repo: String,
        commentId: Long,
    ): Result<Unit> = TODO()

    override suspend fun getIssueCommentReactions(
        owner: String,
        repo: String,
        commentId: Long,
    ): Result<List<CommentReaction>> = TODO()

    override suspend fun getIssueReactions(
        owner: String,
        repo: String,
        number: Int,
    ): Result<List<CommentReaction>> = TODO()

    override suspend fun deleteIssueReaction(
        owner: String,
        repo: String,
        number: Int,
        reactionId: Long,
    ): Result<Unit> = TODO()

    override suspend fun toggleIssueReaction(
        owner: String,
        repo: String,
        number: Int,
        content: String,
    ): Result<Boolean> = TODO()

    override suspend fun deleteIssueCommentReaction(
        owner: String,
        repo: String,
        commentId: Long,
        reactionId: Long,
    ): Result<Unit> = TODO()

    override suspend fun toggleIssueCommentReaction(
        owner: String,
        repo: String,
        commentId: Long,
        content: String,
    ): Result<Boolean> = TODO()

    override suspend fun createPullRequest(
        owner: String,
        repo: String,
        title: String,
        body: String?,
        head: String,
        base: String,
        draft: Boolean,
    ): Result<PullRequestDetail> = TODO()

    override suspend fun rerunWorkflowRun(
        owner: String,
        repo: String,
        runId: Long,
    ): Result<Unit> = TODO()

    override suspend fun rerunWorkflowFailedJobs(
        owner: String,
        repo: String,
        runId: Long,
    ): Result<Unit> = TODO()

    override suspend fun cancelWorkflowRun(
        owner: String,
        repo: String,
        runId: Long,
    ): Result<Unit> = TODO()

    override suspend fun getRepoWorkflows(
        owner: String,
        repo: String,
    ): Result<List<WorkflowSummary>> = TODO()

    override suspend fun dispatchWorkflow(
        owner: String,
        repo: String,
        workflowId: Long,
        ref: String,
        inputs: Map<String, String>,
    ): Result<Unit> = TODO()
}
