package com.lithub.android.feature.pr

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.data.PullRequestDetailExtras
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.PendingPullRequestReview
import com.lithub.android.core.model.PullRequestReviewThread
import com.lithub.android.core.model.ThreadSubscriptionState
import com.lithub.android.core.model.ThreadSubscriptionStatus
import com.lithub.android.core.model.TrackedItemKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class ThreadSubscriptionCoordinatorState(
    val subscriptionState: ThreadSubscriptionState? = null,
    val viewerCanSubscribe: Boolean = false,
    val isUpdatingSubscription: Boolean = false,
)

internal data class ThreadSubscriptionLoadRequest(
    val owner: String,
    val repo: String,
    val number: Int,
    val isPullRequest: Boolean,
    val isSignedIn: Boolean,
    val isActiveThread: () -> Boolean,
)

internal data class ThreadSubscriptionToggleRequest(
    val subscribableId: String?,
    val canToggle: Boolean,
    val isActiveThread: () -> Boolean,
)

internal class ThreadSubscriptionCoordinator(
    private val repository: LitHubRepository,
    private val scope: CoroutineScope,
    private val onStateChanged: (ThreadSubscriptionCoordinatorState) -> Unit = {},
) {
    private val _state = MutableStateFlow(ThreadSubscriptionCoordinatorState())
    val state: StateFlow<ThreadSubscriptionCoordinatorState> = _state.asStateFlow()

    private var subscriptionJob: Job? = null
    private var subscriptionMutationVersion: Long = 0L

    fun reset() {
        subscriptionJob?.cancel()
        subscriptionMutationVersion++
        val next = ThreadSubscriptionCoordinatorState()
        _state.value = next
        onStateChanged(next)
    }

    fun onSignedOut() {
        reset()
    }

    fun cancelLoad() {
        subscriptionJob?.cancel()
    }

    fun captureMutationVersion(): Long = subscriptionMutationVersion

    fun applyLoadedStatus(
        status: ThreadSubscriptionStatus,
        capturedVersion: Long,
        isActiveThread: () -> Boolean,
    ) {
        if (isActiveThread() && subscriptionMutationVersion == capturedVersion) {
            updateSubscriptionState(_state, onStateChanged) {
                it.copy(
                    subscriptionState = status.state,
                    viewerCanSubscribe = status.viewerCanSubscribe,
                )
            }
        }
    }

    fun loadThreadSubscription(request: ThreadSubscriptionLoadRequest) {
        subscriptionJob?.cancel()
        val canLoad =
            request.isSignedIn &&
                request.owner.isNotBlank() &&
                request.repo.isNotBlank() &&
                request.number > 0
        if (!canLoad) return

        val capturedVersion = subscriptionMutationVersion
        subscriptionJob =
            scope.launch {
                val result =
                    runCatching {
                        repository.getThreadSubscription(
                            owner = request.owner,
                            repo = request.repo,
                            number = request.number,
                            isPullRequest = request.isPullRequest,
                        )
                    }.fold(
                        onSuccess = { it },
                        onFailure = { error ->
                            if (error is CancellationException) throw error
                            Result.failure(error)
                        },
                    )
                result.onSuccess { status ->
                    if (request.isActiveThread() && subscriptionMutationVersion == capturedVersion) {
                        updateSubscriptionState(_state, onStateChanged) {
                            it.copy(
                                subscriptionState = status.state,
                                viewerCanSubscribe = status.viewerCanSubscribe,
                            )
                        }
                    }
                }
            }
    }

    fun toggleSubscription(
        request: ThreadSubscriptionToggleRequest,
        onSuccess: (UiText) -> Unit,
        onError: (GitHubError) -> Unit,
    ) {
        val nodeId = request.subscribableId?.takeIf { it.isNotBlank() } ?: return
        if (!request.canToggle || _state.value.isUpdatingSubscription) return

        val previousState = _state.value.subscriptionState
        val targetState = nextThreadSubscriptionState(previousState)
        val mutationVersion = ++subscriptionMutationVersion
        updateSubscriptionState(_state, onStateChanged) {
            it.copy(
                subscriptionState = targetState,
                isUpdatingSubscription = true,
            )
        }
        scope.launch {
            repository
                .updateThreadSubscription(subscribableId = nodeId, state = targetState)
                .onSuccess { confirmedState ->
                    if (request.isActiveThread() && subscriptionMutationVersion == mutationVersion) {
                        updateSubscriptionState(_state, onStateChanged) {
                            it.copy(
                                subscriptionState = confirmedState,
                                isUpdatingSubscription = false,
                            )
                        }
                        onSuccess(threadSubscriptionSnackbarMessage(confirmedState))
                    }
                }.onFailure { error ->
                    if (request.isActiveThread() && subscriptionMutationVersion == mutationVersion) {
                        updateSubscriptionState(_state, onStateChanged) {
                            it.copy(
                                subscriptionState = previousState,
                                isUpdatingSubscription = false,
                            )
                        }
                        onError(GitHubErrorFormatter.classify(error))
                    }
                }
        }
    }

    fun toggleTracked(
        owner: String,
        repo: String,
        number: Int,
        isPullRequest: Boolean,
        onToggled: (nowTracked: Boolean, message: UiText) -> Unit,
    ) {
        if (owner.isBlank() || repo.isBlank() || number <= 0) return
        scope.launch {
            val key =
                TrackedItemKey(
                    owner = owner,
                    repo = repo,
                    number = number,
                    isPullRequest = isPullRequest,
                )
            val nowTracked = repository.toggleManualTrackedItem(key)
            val resId =
                when {
                    isPullRequest && nowTracked -> R.string.pr_tracking_pr
                    isPullRequest -> R.string.pr_stopped_tracking_pr
                    nowTracked -> R.string.pr_tracking_issue
                    else -> R.string.pr_stopped_tracking_issue
                }
            onToggled(nowTracked, UiText.StringResource(resId, number))
        }
    }
}

private inline fun updateSubscriptionState(
    state: MutableStateFlow<ThreadSubscriptionCoordinatorState>,
    onStateChanged: (ThreadSubscriptionCoordinatorState) -> Unit,
    transform: (ThreadSubscriptionCoordinatorState) -> ThreadSubscriptionCoordinatorState,
) {
    var updated = state.value
    state.update { current ->
        transform(current).also { updated = it }
    }
    onStateChanged(updated)
}

private suspend fun <T> runWithUnimplementedFallback(
    primary: suspend () -> T,
    fallback: suspend () -> T,
): T =
    try {
        primary()
    } catch (_: UnsupportedOperationException) {
        fallback()
    } catch (_: NotImplementedError) {
        fallback()
    } catch (error: IllegalStateException) {
        if (error.message?.contains("Unexpected", ignoreCase = true) == true) {
            fallback()
        } else {
            throw error
        }
    }

private suspend fun <T> runOptionalResult(block: suspend () -> Result<T>): Result<T> =
    try {
        block()
    } catch (error: UnsupportedOperationException) {
        Result.failure(error)
    } catch (error: NotImplementedError) {
        Result.failure(error)
    } catch (error: IllegalStateException) {
        Result.failure(error)
    }

internal suspend fun <T> LitHubRepository.withForceRefreshCompat(block: suspend () -> T): T {
    var invoked = false
    return runWithUnimplementedFallback(
        primary = {
            withForceRefresh {
                invoked = true
                block()
            }
        },
        fallback = {
            if (invoked) throw UnsupportedOperationException("Force refresh block failed")
            block()
        },
    )
}

internal suspend fun LitHubRepository.getPullRequestDetailExtrasCompat(
    owner: String,
    repo: String,
    number: Int,
): Result<PullRequestDetailExtras> =
    runWithUnimplementedFallback(
        primary = { getPullRequestDetailExtras(owner, repo, number) },
        fallback = {
            val subscriptionResult =
                runOptionalResult { getThreadSubscription(owner, repo, number, isPullRequest = true) }
            val pendingResult =
                runOptionalResult { getPendingPullRequestReview(owner, repo, number) }
            if (subscriptionResult.isFailure && pendingResult.isFailure) {
                Result.failure(
                    subscriptionResult.exceptionOrNull()
                        ?: pendingResult.exceptionOrNull()
                        ?: IllegalStateException("Failed to fetch pull request extras"),
                )
            } else {
                Result.success(
                    PullRequestDetailExtras(
                        subscription = subscriptionResult.getOrNull(),
                        pendingReview = pendingResult.getOrNull(),
                    ),
                )
            }
        },
    )

internal data class DiffReviewMetadataLoadOutcome(
    val reviewThreadsResult: Result<List<PullRequestReviewThread>>,
    val pendingReviewResult: Result<PendingPullRequestReview?>,
)

internal suspend fun LitHubRepository.getPullRequestDiffReviewMetadataOutcomeCompat(
    owner: String,
    repo: String,
    number: Int,
): DiffReviewMetadataLoadOutcome =
    runWithUnimplementedFallback(
        primary = {
            getPullRequestDiffReviewMetadata(owner, repo, number).fold(
                onSuccess = { metadata ->
                    DiffReviewMetadataLoadOutcome(
                        reviewThreadsResult = Result.success(metadata.reviewThreads),
                        pendingReviewResult = Result.success(metadata.pendingReview),
                    )
                },
                onFailure = { error ->
                    DiffReviewMetadataLoadOutcome(
                        reviewThreadsResult = Result.failure(error),
                        pendingReviewResult = Result.failure(error),
                    )
                },
            )
        },
        fallback = {
            val threadsResult = getPullRequestReviewThreads(owner, repo, number)
            val pendingResult =
                runWithUnimplementedFallback(
                    primary = { getPendingPullRequestReview(owner, repo, number) },
                    fallback = { Result.success(null) },
                )
            DiffReviewMetadataLoadOutcome(
                reviewThreadsResult = threadsResult,
                pendingReviewResult = pendingResult,
            )
        },
    )
