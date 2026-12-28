package com.lithub.android.feature.pr

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.PrTimelineEvent
import com.lithub.android.core.model.SimpleUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class ThreadTimelineState(
    val timelineEvents: List<PrTimelineEvent> = emptyList(),
    val isLoadingTimeline: Boolean = false,
    val timelineCurrentPage: Int = 0,
    val timelineLastPage: Int? = null,
    val timelineHasMore: Boolean = false,
    val isLoadingMoreTimeline: Boolean = false,
    val timelineError: GitHubError? = null,
    val timelineLoadMoreError: GitHubError? = null,
)

internal class ThreadTimelineCoordinator(
    private val repository: LitHubRepository,
    private val scope: CoroutineScope,
    private val onSeedParticipants: (List<SimpleUser>) -> Unit = {},
    private val onStateChanged: (ThreadTimelineState) -> Unit = {},
) {
    private val _state = MutableStateFlow(ThreadTimelineState())
    val state: StateFlow<ThreadTimelineState> = _state.asStateFlow()

    private var timelineJob: Job? = null
    private var loadMoreTimelineJob: Job? = null

    fun reset() {
        timelineJob?.cancel()
        loadMoreTimelineJob?.cancel()
        val next = ThreadTimelineState()
        _state.value = next
        onStateChanged(next)
    }

    fun loadTimeline(
        owner: String,
        repo: String,
        number: Int,
        isRefresh: Boolean,
        isActiveThread: () -> Boolean,
    ) {
        if (owner.isBlank() || repo.isBlank() || number <= 0) return
        timelineJob?.cancel()
        loadMoreTimelineJob?.cancel()
        timelineJob =
            scope.launch {
                updateTimelineState(_state, onStateChanged) {
                    it.copy(
                        isLoadingTimeline = true,
                        isLoadingMoreTimeline = false,
                        timelineError = null,
                        timelineLoadMoreError = null,
                    )
                }
                val result =
                    if (isRefresh) {
                        repository.withForceRefresh {
                            repository.getIssueTimelinePaged(owner, repo, number, page = 1)
                        }
                    } else {
                        repository.getIssueTimelinePaged(owner, repo, number, page = 1)
                    }
                result
                    .onSuccess { pageResult ->
                        if (isActiveThread()) {
                            seedTimelineParticipants(pageResult.items, onSeedParticipants)
                            updateTimelineState(_state, onStateChanged) {
                                it.copy(
                                    timelineEvents = pageResult.items,
                                    isLoadingTimeline = false,
                                    timelineCurrentPage = pageResult.page,
                                    timelineLastPage = pageResult.lastPage,
                                    timelineHasMore = pageResult.hasNextPage,
                                    isLoadingMoreTimeline = false,
                                    timelineError = null,
                                    timelineLoadMoreError = null,
                                )
                            }
                        }
                    }.onFailure { error ->
                        if (isActiveThread()) {
                            updateTimelineState(_state, onStateChanged) {
                                it.copy(
                                    isLoadingTimeline = false,
                                    timelineError = GitHubErrorFormatter.classify(error),
                                )
                            }
                        }
                    }
            }
    }

    fun retryTimeline(
        owner: String,
        repo: String,
        number: Int,
        isActiveThread: () -> Boolean,
    ) {
        val hasValidTarget = owner.isNotBlank() && repo.isNotBlank() && number > 0
        if (!hasValidTarget || _state.value.isLoadingTimeline) return
        loadTimeline(
            owner = owner,
            repo = repo,
            number = number,
            isRefresh = false,
            isActiveThread = isActiveThread,
        )
    }

    fun loadNextTimelinePage(
        owner: String,
        repo: String,
        number: Int,
        isActiveThread: () -> Boolean,
    ) {
        val current = _state.value
        val canLoadNext =
            owner.isNotBlank() &&
                repo.isNotBlank() &&
                number > 0 &&
                current.timelineHasMore &&
                !current.isLoadingTimeline &&
                !current.isLoadingMoreTimeline
        if (!canLoadNext) return

        val nextPage = current.timelineCurrentPage.coerceAtLeast(1) + 1
        loadMoreTimelineJob?.cancel()
        loadMoreTimelineJob =
            scope.launch {
                updateTimelineState(_state, onStateChanged) {
                    it.copy(isLoadingMoreTimeline = true, timelineLoadMoreError = null)
                }
                repository
                    .getIssueTimelinePaged(owner, repo, number, page = nextPage)
                    .onSuccess { pageResult ->
                        if (isActiveThread()) {
                            seedTimelineParticipants(pageResult.items, onSeedParticipants)
                            updateTimelineState(_state, onStateChanged) { state ->
                                state.copy(
                                    timelineEvents = mergeTimelineEvents(state.timelineEvents, pageResult.items),
                                    timelineCurrentPage = pageResult.page,
                                    timelineLastPage = pageResult.lastPage ?: state.timelineLastPage,
                                    timelineHasMore = pageResult.hasNextPage,
                                    isLoadingMoreTimeline = false,
                                    timelineLoadMoreError = null,
                                )
                            }
                        }
                    }.onFailure { error ->
                        if (isActiveThread()) {
                            updateTimelineState(_state, onStateChanged) { state ->
                                state.copy(
                                    isLoadingMoreTimeline = false,
                                    timelineLoadMoreError = GitHubErrorFormatter.classify(error),
                                )
                            }
                        }
                    }
            }
    }

    fun refreshTimelineTail(
        owner: String,
        repo: String,
        number: Int,
        isActiveThread: () -> Boolean,
    ) {
        if (owner.isBlank() || repo.isBlank() || number <= 0) return
        val current = _state.value
        val targetPage = resolveTimelineTailTargetPage(current.timelineCurrentPage, current.timelineLastPage)
        timelineJob?.cancel()
        timelineJob =
            scope.launch {
                fetchTimelineTailPage(repository, owner, repo, number, targetPage)
                    .onSuccess { pageResult ->
                        if (isActiveThread()) {
                            seedTimelineParticipants(pageResult.items, onSeedParticipants)
                            updateTimelineState(_state, onStateChanged) { state ->
                                val merged =
                                    mergeTimelineTailPage(
                                        existingEvents = state.timelineEvents,
                                        currentPage = state.timelineCurrentPage,
                                        lastPage = state.timelineLastPage,
                                        hasMore = state.timelineHasMore,
                                        targetPage = targetPage,
                                        pageResult = pageResult,
                                    )
                                state.copy(
                                    timelineEvents = merged.timelineEvents,
                                    timelineCurrentPage = merged.timelineCurrentPage,
                                    timelineLastPage = merged.timelineLastPage,
                                    timelineHasMore = merged.timelineHasMore,
                                )
                            }
                        }
                    }
            }
    }

    fun updateTimelineEvents(transform: (List<PrTimelineEvent>) -> List<PrTimelineEvent>) {
        updateTimelineState(_state, onStateChanged) { state ->
            state.copy(timelineEvents = transform(state.timelineEvents))
        }
    }
}

private fun seedTimelineParticipants(
    events: List<PrTimelineEvent>,
    onSeedParticipants: (List<SimpleUser>) -> Unit,
) {
    val participants =
        events.mapNotNull { event ->
            if (event.eventType.equals("commented", ignoreCase = true) && event.actorLogin.isNotBlank()) {
                SimpleUser(login = event.actorLogin, avatarUrl = event.actorAvatarUrl)
            } else {
                null
            }
        }
    if (participants.isNotEmpty()) {
        onSeedParticipants(participants)
    }
}

private inline fun updateTimelineState(
    state: MutableStateFlow<ThreadTimelineState>,
    onStateChanged: (ThreadTimelineState) -> Unit,
    transform: (ThreadTimelineState) -> ThreadTimelineState,
) {
    var updated = state.value
    state.update { current ->
        transform(current).also { updated = it }
    }
    onStateChanged(updated)
}
