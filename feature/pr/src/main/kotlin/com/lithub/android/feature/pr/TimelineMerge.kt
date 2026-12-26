package com.lithub.android.feature.pr

import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.model.PagedResult
import com.lithub.android.core.model.PrTimelineEvent

internal data class TimelineTailMergeResult(
    val timelineEvents: List<PrTimelineEvent>,
    val timelineCurrentPage: Int,
    val timelineLastPage: Int,
    val timelineHasMore: Boolean,
)

internal fun resolveTimelineTailTargetPage(
    timelineCurrentPage: Int,
    timelineLastPage: Int?,
): Int = timelineLastPage ?: timelineCurrentPage.coerceAtLeast(1)

internal suspend fun fetchTimelineTailPage(
    repository: LitHubRepository,
    owner: String,
    repo: String,
    number: Int,
    targetPage: Int,
): Result<PagedResult<PrTimelineEvent>> =
    repository.withForceRefresh {
        repository.getIssueTimelinePaged(owner, repo, number, page = targetPage)
    }

internal fun mergeTimelineTailPage(
    existingEvents: List<PrTimelineEvent>,
    currentPage: Int,
    lastPage: Int?,
    hasMore: Boolean,
    targetPage: Int,
    pageResult: PagedResult<PrTimelineEvent>,
): TimelineTailMergeResult {
    val updatedLastPage =
        pageResult.lastPage
            ?: if (pageResult.hasNextPage) targetPage + 1 else maxOf(lastPage ?: 1, targetPage)
    val fetchedCurrentTail = targetPage <= currentPage || currentPage == 0
    return TimelineTailMergeResult(
        timelineEvents = mergeTimelineEvents(existingEvents, pageResult.items),
        timelineCurrentPage =
            if (fetchedCurrentTail) {
                maxOf(currentPage, pageResult.page)
            } else {
                currentPage
            },
        timelineLastPage = updatedLastPage,
        timelineHasMore = if (fetchedCurrentTail) pageResult.hasNextPage else hasMore,
    )
}

internal fun mergeTimelineEvents(
    existing: List<PrTimelineEvent>,
    incoming: List<PrTimelineEvent>,
): List<PrTimelineEvent> {
    if (existing.isEmpty()) return incoming
    if (incoming.isEmpty()) return existing
    val merged = existing.toMutableList()
    val indexById = HashMap<String, Int>(existing.size)
    existing.forEachIndexed { idx, event ->
        if (event.id.isNotBlank()) {
            indexById[event.id] = idx
        }
    }
    for (event in incoming) {
        val existingIdx = if (event.id.isNotBlank()) indexById[event.id] else null
        if (existingIdx != null) {
            merged[existingIdx] = event
        } else {
            if (event.id.isNotBlank()) {
                indexById[event.id] = merged.size
            }
            merged.add(event)
        }
    }
    return merged
}
