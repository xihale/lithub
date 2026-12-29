package com.lithub.android.feature.pr

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.PullRequestDetailExtras
import com.lithub.android.core.data.PullRequestDiffReviewMetadata
import com.lithub.android.core.model.CursorPagedResult
import com.lithub.android.core.model.IssueRelationships
import com.lithub.android.core.model.LinkedIssueSummary
import com.lithub.android.core.model.PendingPullRequestReview
import com.lithub.android.core.model.PullRequestRelationships
import com.lithub.android.core.model.ThreadSubscriptionStatus
import java.lang.reflect.Proxy

internal abstract class PrTestRepositoryBase(
    delegate: LitHubRepository = strictUnimplementedLitHubRepository(),
) : LitHubRepository by delegate {
    override suspend fun <T> withForceRefresh(block: suspend () -> T): T = block()

    override suspend fun getThreadSubscription(
        owner: String,
        repo: String,
        number: Int,
        isPullRequest: Boolean,
    ): Result<ThreadSubscriptionStatus> =
        Result.failure(UnsupportedOperationException("Thread subscription not supported"))

    override suspend fun getPendingPullRequestReview(
        owner: String,
        repo: String,
        number: Int,
    ): Result<PendingPullRequestReview?> = Result.success(null)

    override suspend fun getPullRequestDetailExtras(
        owner: String,
        repo: String,
        number: Int,
    ): Result<PullRequestDetailExtras> = super.getPullRequestDetailExtras(owner, repo, number)

    override suspend fun getPullRequestDiffReviewMetadata(
        owner: String,
        repo: String,
        number: Int,
    ): Result<PullRequestDiffReviewMetadata> = super.getPullRequestDiffReviewMetadata(owner, repo, number)

    override suspend fun getIssueRelationships(
        owner: String,
        repo: String,
        number: Int,
        first: Int,
    ): Result<IssueRelationships> = Result.success(IssueRelationships())

    override suspend fun getMoreIssueSubIssues(
        owner: String,
        repo: String,
        number: Int,
        after: String,
        first: Int,
    ): Result<CursorPagedResult<LinkedIssueSummary>> =
        Result.success(CursorPagedResult(items = emptyList(), hasNextPage = false))

    override suspend fun getPullRequestRelationships(
        owner: String,
        repo: String,
        number: Int,
    ): Result<PullRequestRelationships> = Result.success(PullRequestRelationships())
}

internal fun strictUnimplementedLitHubRepository(): LitHubRepository =
    Proxy.newProxyInstance(
        LitHubRepository::class.java.classLoader,
        arrayOf(LitHubRepository::class.java),
    ) { _, method, _ ->
        throw UnsupportedOperationException("Unexpected call to LitHubRepository.${method.name}")
    } as LitHubRepository
