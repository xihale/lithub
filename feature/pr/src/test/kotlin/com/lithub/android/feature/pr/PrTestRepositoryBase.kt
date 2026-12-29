package com.lithub.android.feature.pr

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.PullRequestDetailExtras
import com.lithub.android.core.data.PullRequestDiffReviewMetadata
import com.lithub.android.core.model.PendingPullRequestReview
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
}

internal fun strictUnimplementedLitHubRepository(): LitHubRepository =
    Proxy.newProxyInstance(
        LitHubRepository::class.java.classLoader,
        arrayOf(LitHubRepository::class.java),
    ) { _, method, _ ->
        throw UnsupportedOperationException("Unexpected call to LitHubRepository.${method.name}")
    } as LitHubRepository
