package com.lithub.android.navigation

import com.lithub.android.core.model.SearchScope
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale

private const val SECTION_ROOT_SEGMENT_COUNT = 3
private const val SECTION_SUBSEGMENT_INDEX = 3
private const val SECTION_DETAIL_SEGMENT_INDEX = 4
private const val ISSUE_NEW_SEGMENT_COUNT = 4
private const val ISSUE_NEW_CHOOSE_SEGMENT_COUNT = 5
private const val ACTIONS_TARGET_SEGMENT_COUNT = 5
private const val ACTIONS_JOB_SEGMENT_COUNT = 7
private const val ACTIONS_JOB_KEYWORD_INDEX = 5
private const val ACTIONS_JOB_ID_INDEX = 6
private const val NETWORK_MEMBERS_SEGMENT_COUNT = 4

internal fun parseSearchPath(
    segments: List<String>,
    rawQuery: String?,
): LitHubRoute? {
    val query = extractQueryParams(rawQuery, "q").firstOrNull()?.takeIf { it.isNotBlank() }
    val rawType = extractQueryParams(rawQuery, "type").firstOrNull()?.trim()
    val parsedScope = if (rawType.isNullOrEmpty()) null else parseSearchScope(rawType)
    return if (segments.size == 1 && (rawType.isNullOrEmpty() || parsedScope != null)) {
        LitHubRoute.Search(query = query, scope = parsedScope)
    } else {
        null
    }
}

internal fun parseSearchScope(rawType: String): SearchScope? =
    when (rawType.lowercase(Locale.ROOT)) {
        "repositories" -> SearchScope.REPOSITORIES
        "users" -> SearchScope.USERS
        "issues" -> SearchScope.ISSUES
        "pullrequests" -> SearchScope.PULL_REQUESTS
        "code" -> SearchScope.CODE
        "commits" -> SearchScope.COMMITS
        else -> null
    }

internal fun parseIssuesPath(
    owner: String,
    repo: String,
    segments: List<String>,
    uri: URI,
    parseCommentId: (String?) -> Long?,
): LitHubRoute? =
    when {
        segments.size == SECTION_ROOT_SEGMENT_COUNT -> LitHubRoute.RepoIssues(owner = owner, repo = repo)
        segments.size == ISSUE_NEW_SEGMENT_COUNT &&
            segments[SECTION_SUBSEGMENT_INDEX].equals("new", ignoreCase = true) ->
            parseNewIssueRoute(owner, repo, uri.rawQuery)
        segments.size == ISSUE_NEW_CHOOSE_SEGMENT_COUNT &&
            segments[SECTION_SUBSEGMENT_INDEX].equals("new", ignoreCase = true) &&
            segments[SECTION_DETAIL_SEGMENT_INDEX].equals("choose", ignoreCase = true) ->
            LitHubRoute.RepoIssues(
                owner = owner,
                repo = repo,
                openComposer = true,
                preferChooser = true,
            )
        segments.size == ISSUE_NEW_SEGMENT_COUNT -> {
            val number = segments[SECTION_SUBSEGMENT_INDEX].toIntOrNull()?.takeIf { it > 0 }
            number?.let {
                IssueDetailRoute(
                    owner = owner,
                    repo = repo,
                    number = it,
                    targetCommentId = parseCommentId(uri.fragment),
                )
            }
        }
        else -> null
    }

private fun parseNewIssueRoute(
    owner: String,
    repo: String,
    rawQuery: String?,
): LitHubRoute.RepoIssues {
    val title = extractQueryParams(rawQuery, "title").firstOrNull()?.takeIf { it.isNotBlank() }
    val body = extractQueryParams(rawQuery, "body").firstOrNull()?.takeIf { it.isNotBlank() }
    val labels =
        extractQueryParams(rawQuery, "labels")
            .flatMap { it.split(',') }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    return LitHubRoute.RepoIssues(
        owner = owner,
        repo = repo,
        openComposer = true,
        preferChooser = false,
        initialTitle = title,
        initialBody = body,
        initialLabels = labels,
    )
}

internal fun parseActionsPath(
    owner: String,
    repo: String,
    segments: List<String>,
): LitHubRoute? =
    when {
        segments.size == SECTION_ROOT_SEGMENT_COUNT -> LitHubRoute.RepoActions(owner = owner, repo = repo)
        segments.size == ACTIONS_TARGET_SEGMENT_COUNT &&
            segments[SECTION_SUBSEGMENT_INDEX].equals("workflows", ignoreCase = true) -> {
            val workflowFile = segments[SECTION_DETAIL_SEGMENT_INDEX].trim().takeIf { it.isNotEmpty() }
            workflowFile?.let {
                LitHubRoute.RepoActions(owner = owner, repo = repo, workflowFile = it)
            }
        }
        segments.size == ACTIONS_TARGET_SEGMENT_COUNT &&
            segments[SECTION_SUBSEGMENT_INDEX].equals("runs", ignoreCase = true) -> {
            val runId = segments[SECTION_DETAIL_SEGMENT_INDEX].toLongOrNull()?.takeIf { it > 0L }
            runId?.let { LitHubRoute.WorkflowRunDetail(owner = owner, repo = repo, runId = it) }
        }
        segments.size == ACTIONS_JOB_SEGMENT_COUNT &&
            segments[SECTION_SUBSEGMENT_INDEX].equals("runs", ignoreCase = true) &&
            segments[ACTIONS_JOB_KEYWORD_INDEX].equals("job", ignoreCase = true) -> {
            val runId = segments[SECTION_DETAIL_SEGMENT_INDEX].toLongOrNull()?.takeIf { it > 0L }
            val jobId = segments[ACTIONS_JOB_ID_INDEX].toLongOrNull()?.takeIf { it > 0L }
            if (runId != null && jobId != null) {
                LitHubRoute.WorkflowRunDetail(owner = owner, repo = repo, runId = runId, jobId = jobId)
            } else {
                null
            }
        }
        else -> null
    }

internal fun parseNetworkPath(
    owner: String,
    repo: String,
    segments: List<String>,
): LitHubRoute? =
    if (segments.size == NETWORK_MEMBERS_SEGMENT_COUNT &&
        segments[SECTION_SUBSEGMENT_INDEX].equals("members", ignoreCase = true)
    ) {
        LitHubRoute.RepoForks(owner = owner, repo = repo)
    } else {
        null
    }

internal fun extractQueryParams(
    rawQuery: String?,
    key: String,
): List<String> {
    if (rawQuery.isNullOrBlank()) return emptyList()
    return buildList {
        for (pair in rawQuery.split('&')) {
            if (pair.isEmpty()) continue
            val idx = pair.indexOf('=')
            val rawName = if (idx >= 0) pair.substring(0, idx) else pair
            val name =
                runCatching {
                    URLDecoder.decode(rawName, StandardCharsets.UTF_8.name())
                }.getOrDefault(rawName)
            if (name == key) {
                val rawValue = if (idx >= 0) pair.substring(idx + 1) else ""
                add(
                    runCatching {
                        URLDecoder.decode(rawValue, StandardCharsets.UTF_8.name())
                    }.getOrDefault(rawValue),
                )
            }
        }
    }
}
