package com.lithub.android.feature.pr

import com.lithub.android.core.model.PrTimelineEvent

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
