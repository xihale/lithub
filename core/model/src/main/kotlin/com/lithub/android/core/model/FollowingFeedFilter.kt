package com.lithub.android.core.model

import java.time.Instant

data class FollowingFeedPreferences(
    val mutedOrgs: Set<String> = emptySet(),
    val mutedRepos: Set<String> = emptySet(),
    val mutedActors: Set<String> = emptySet(),
    val hideStarForkNoise: Boolean = true,
    val collapseRepeatedEvents: Boolean = true,
) {
    val activeMuteCount: Int
        get() = mutedOrgs.size + mutedRepos.size + mutedActors.size

    fun normalized(): FollowingFeedPreferences =
        copy(
            mutedOrgs = mutedOrgs.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet(),
            mutedRepos = mutedRepos.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet(),
            mutedActors = mutedActors.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet(),
        )
}

data class FollowingEventDisplayItem(
    val event: GitHubEventItem,
    val count: Int = 1,
    val summaryText: String = event.summary,
)

object FollowingFeedProcessor {
    private val NOISE_EVENT_TYPES = setOf("WatchEvent", "ForkEvent")
    private val TARGET_NUMBER_REGEX = Regex("""#(\d+)""")
    private val PUSH_BRANCH_REGEX = Regex("""pushed to\s+(\S+)\s+in\s+""", RegexOption.IGNORE_CASE)

    private class SortableEvent(
        val event: GitHubEventItem,
        val createdAtEpochMillis: Long,
        val numericId: Long,
    )

    private val SORTABLE_EVENT_COMPARATOR =
        Comparator<SortableEvent> { a, b ->
            val timeComparison = b.createdAtEpochMillis.compareTo(a.createdAtEpochMillis)
            if (timeComparison != 0) return@Comparator timeComparison
            val numericIdComparison = b.numericId.compareTo(a.numericId)
            if (numericIdComparison != 0) return@Comparator numericIdComparison
            b.event.id.compareTo(a.event.id)
        }

    fun process(
        events: List<GitHubEventItem>,
        preferences: FollowingFeedPreferences,
    ): List<FollowingEventDisplayItem> {
        val filtered = filterAndSort(events, preferences)
        return collapse(filtered, enabled = preferences.collapseRepeatedEvents)
    }

    fun filterAndSort(
        events: List<GitHubEventItem>,
        preferences: FollowingFeedPreferences,
    ): List<GitHubEventItem> {
        val mutedOrgs =
            preferences.mutedOrgs
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .toSet()
        val mutedRepos =
            preferences.mutedRepos
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .toSet()
        val mutedActors =
            preferences.mutedActors
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .toSet()

        val filtered =
            events.filter { event ->
                val repoLower = event.repoFullName.trim().lowercase()
                val orgLower = repoLower.substringBefore('/', "")
                val actorLower = event.actorLogin.trim().lowercase()

                if (preferences.hideStarForkNoise && event.type in NOISE_EVENT_TYPES) {
                    return@filter false
                }
                if (orgLower.isNotEmpty() && orgLower in mutedOrgs) {
                    return@filter false
                }
                if (repoLower.isNotEmpty() && repoLower in mutedRepos) {
                    return@filter false
                }
                if (actorLower.isNotEmpty() && actorLower in mutedActors) {
                    return@filter false
                }
                true
            }

        // Deduplicate by ID first, then precompute sort keys once per unique event before sorting
        // strictly by createdAt descending (GitHub received_events API orders by delivery/event ID
        // rather than created_at).
        val seen = HashSet<String>(filtered.size)
        val sortable = ArrayList<SortableEvent>(filtered.size)
        for (event in filtered) {
            if (seen.add(event.id)) {
                sortable.add(
                    SortableEvent(
                        event = event,
                        createdAtEpochMillis = parseEpochMillisOrMin(event.createdAt),
                        numericId = event.id.toLongOrNull() ?: Long.MIN_VALUE,
                    ),
                )
            }
        }
        sortable.sortWith(SORTABLE_EVENT_COMPARATOR)
        return List(sortable.size) { index -> sortable[index].event }
    }

    fun collapse(
        sortedEvents: List<GitHubEventItem>,
        enabled: Boolean,
    ): List<FollowingEventDisplayItem> {
        if (!enabled) {
            return sortedEvents.map { FollowingEventDisplayItem(event = it, count = 1, summaryText = it.summary) }
        }

        val groups = LinkedHashMap<String, MutableList<GitHubEventItem>>()
        for (event in sortedEvents) {
            val key = buildCollapseKey(event)
            if (key == null) {
                groups["__single_${event.id}"] = mutableListOf(event)
            } else {
                groups.getOrPut(key) { mutableListOf() }.add(event)
            }
        }

        return groups.values.map { bucket ->
            val head = bucket.first()
            val count = bucket.size
            if (count <= 1) {
                FollowingEventDisplayItem(event = head, count = 1, summaryText = head.summary)
            } else {
                FollowingEventDisplayItem(
                    event = head,
                    count = count,
                    summaryText = formatCollapsedSummary(head.summary, count),
                )
            }
        }
    }

    private fun buildCollapseKey(event: GitHubEventItem): String? {
        val actor = event.actorLogin.trim().lowercase()
        val repo = event.repoFullName.trim().lowercase()
        val type = event.type.trim()

        return when (type) {
            "IssueCommentEvent",
            "PullRequestReviewCommentEvent",
            "PullRequestReviewEvent",
            "IssuesEvent",
            "PullRequestEvent",
            -> {
                val number = TARGET_NUMBER_REGEX.find(event.summary)?.groupValues?.getOrNull(1)
                if (number != null) "$type|$actor|$repo|#$number" else null
            }
            "PushEvent" -> {
                val branch =
                    PUSH_BRANCH_REGEX
                        .find(event.summary)
                        ?.groupValues
                        ?.getOrNull(1)
                        ?.lowercase()
                if (branch != null) "$type|$actor|$repo|$branch" else "$type|$actor|$repo"
            }
            else -> null
        }
    }

    private fun formatCollapsedSummary(
        summary: String,
        count: Int,
    ): String {
        val trimmed = summary.trim()
        return when {
            trimmed.startsWith("commented on ", ignoreCase = true) ->
                "commented $count times on ${trimmed.substring("commented on ".length)}"
            trimmed.startsWith("reviewed ", ignoreCase = true) ->
                "reviewed $count times: ${trimmed.substring("reviewed ".length)}"
            trimmed.startsWith("pushed to ", ignoreCase = true) ->
                "pushed $count times to ${trimmed.substring("pushed to ".length)}"
            else -> "$trimmed (×$count)"
        }
    }

    private fun parseEpochMillisOrMin(isoTimestamp: String): Long {
        val trimmed = isoTimestamp.trim()
        if (trimmed.isEmpty()) return Long.MIN_VALUE
        return runCatching { Instant.parse(trimmed).toEpochMilli() }.getOrDefault(Long.MIN_VALUE)
    }
}
