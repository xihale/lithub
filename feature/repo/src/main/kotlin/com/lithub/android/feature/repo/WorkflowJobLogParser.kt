package com.lithub.android.feature.repo

internal const val LOG_VIEWER_INITIAL_MAX_LINES = 1000
private val ANSI_ESCAPE_REGEX = Regex("\u001B\\[[;\\d]*[ -/]*[@-~]")
private val LOG_TIMESTAMP_REGEX = Regex("^(\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(?:\\.\\d+)?Z)(\\s+|$)")

internal data class LogGroupInfo(
    val groupId: Int,
    val headerLineIndex: Int,
    val title: String,
    val childLineCount: Int,
)

internal data class ParsedLogLine(
    val originalIndex: Int,
    val cleanLine: String,
    val timestampEndIndex: Int,
    val content: String,
    val isError: Boolean,
    val isWarning: Boolean,
    val groupStartId: Int? = null,
    val isGroupEnd: Boolean = false,
    val enclosingGroupIds: List<Int> = emptyList(),
)

internal data class ParsedJobLog(
    val lines: List<ParsedLogLine>,
    val groups: Map<Int, LogGroupInfo>,
    val errorLineIndices: List<Int>,
) {
    val totalLines: Int get() = lines.size

    companion object {
        val EMPTY =
            ParsedJobLog(
                lines = emptyList(),
                groups = emptyMap(),
                errorLineIndices = emptyList(),
            )
    }
}

internal data class VisibleLogRow(
    val originalLineIndex: Int,
    val displayLineNumber: Int,
    val line: ParsedLogLine,
    val groupInfo: LogGroupInfo?,
    val isGroupCollapsed: Boolean,
)

internal fun parseJobLog(rawLogs: String): ParsedJobLog {
    if (rawLogs.isEmpty()) return ParsedJobLog.EMPTY
    val rawLines =
        rawLogs.replace("\r\n", "\n").replace("\r", "\n").split("\n").let { split ->
            if (split.size > 1 && split.last().isEmpty()) split.dropLast(1) else split
        }
    if (rawLines.isEmpty()) return ParsedJobLog.EMPTY

    val parsedLines = ArrayList<ParsedLogLine>(rawLines.size)
    val errorLineIndices = ArrayList<Int>()
    val openGroupStack = ArrayDeque<OpenGroupBuilder>()
    var currentEnclosingGroupIds: List<Int> = emptyList()
    val completedGroups = LinkedHashMap<Int, LogGroupInfo>()

    rawLines.forEachIndexed { index, rawLine ->
        val cleanLine = sanitizeLogLine(rawLine)
        val tsMatch = LOG_TIMESTAMP_REGEX.find(cleanLine)
        val timestampEndIndex = if (tsMatch != null) tsMatch.range.last + 1 else 0
        val content = if (timestampEndIndex > 0) cleanLine.substring(timestampEndIndex) else cleanLine

        val isGroupStart = content.startsWith("##[group]")
        val isGroupEnd = !isGroupStart && content.startsWith("##[endgroup]")

        val isError = !isGroupStart && !isGroupEnd && isLogErrorContent(content)
        val isWarning = !isGroupStart && !isGroupEnd && !isError && isLogWarningContent(content)

        if (isError) {
            errorLineIndices.add(index)
        }

        when {
            isGroupStart -> {
                val enclosing = currentEnclosingGroupIds
                val title = content.removePrefix("##[group]").trim().ifEmpty { "Group" }
                openGroupStack.forEach { it.childCount++ }
                openGroupStack.addLast(
                    OpenGroupBuilder(
                        groupId = index,
                        headerLineIndex = index,
                        title = title,
                    ),
                )
                currentEnclosingGroupIds = openGroupStack.map { it.groupId }
                parsedLines.add(
                    ParsedLogLine(
                        originalIndex = index,
                        cleanLine = cleanLine,
                        timestampEndIndex = timestampEndIndex,
                        content = content,
                        isError = false,
                        isWarning = false,
                        groupStartId = index,
                        isGroupEnd = false,
                        enclosingGroupIds = enclosing,
                    ),
                )
            }

            isGroupEnd -> {
                val enclosing = currentEnclosingGroupIds
                val closed = if (openGroupStack.isNotEmpty()) openGroupStack.removeLast() else null
                if (closed != null) {
                    completedGroups[closed.groupId] =
                        LogGroupInfo(
                            groupId = closed.groupId,
                            headerLineIndex = closed.headerLineIndex,
                            title = closed.title,
                            childLineCount = closed.childCount,
                        )
                    currentEnclosingGroupIds =
                        if (openGroupStack.isEmpty()) emptyList() else openGroupStack.map { it.groupId }
                }
                parsedLines.add(
                    ParsedLogLine(
                        originalIndex = index,
                        cleanLine = cleanLine,
                        timestampEndIndex = timestampEndIndex,
                        content = content,
                        isError = false,
                        isWarning = false,
                        groupStartId = null,
                        isGroupEnd = closed != null,
                        enclosingGroupIds = enclosing,
                    ),
                )
            }

            else -> {
                openGroupStack.forEach { it.childCount++ }
                parsedLines.add(
                    ParsedLogLine(
                        originalIndex = index,
                        cleanLine = cleanLine,
                        timestampEndIndex = timestampEndIndex,
                        content = content,
                        isError = isError,
                        isWarning = isWarning,
                        groupStartId = null,
                        isGroupEnd = false,
                        enclosingGroupIds = currentEnclosingGroupIds,
                    ),
                )
            }
        }
    }

    // Close any unclosed ##[group] blocks at EOF
    while (openGroupStack.isNotEmpty()) {
        val open = openGroupStack.removeLast()
        completedGroups[open.groupId] =
            LogGroupInfo(
                groupId = open.groupId,
                headerLineIndex = open.headerLineIndex,
                title = open.title,
                childLineCount = open.childCount,
            )
    }

    return ParsedJobLog(
        lines = parsedLines,
        groups = completedGroups,
        errorLineIndices = errorLineIndices,
    )
}

private fun sanitizeLogLine(rawLine: String): String {
    val withoutAnsi = if (rawLine.indexOf('\u001B') >= 0) ANSI_ESCAPE_REGEX.replace(rawLine, "") else rawLine
    return if (withoutAnsi.indexOf('\t') >= 0) withoutAnsi.replace("\t", "    ") else withoutAnsi
}

internal fun isLogErrorContent(content: String): Boolean =
    content.contains("##[error]", ignoreCase = true) ||
        content.contains("Error:", ignoreCase = true) ||
        content.contains("FAILED") ||
        content.contains("FAILURE:", ignoreCase = true)

internal fun isLogWarningContent(content: String): Boolean =
    content.contains("##[warning]", ignoreCase = true) ||
        content.contains("Warning:", ignoreCase = true) ||
        content.contains("WARN:", ignoreCase = true)

private const val CANCELLATION_CHECK_MASK = 0xFF

internal fun findSearchMatchLineIndices(
    parsedLog: ParsedJobLog,
    query: String,
    checkCancelled: () -> Unit = {},
): List<Int> {
    val trimmed = query.trim()
    if (trimmed.isEmpty() || parsedLog.lines.isEmpty()) return emptyList()
    val matches = ArrayList<Int>()
    parsedLog.lines.forEachIndexed { index, line ->
        if (index and CANCELLATION_CHECK_MASK == 0) {
            checkCancelled()
        }
        if (!line.isGroupEnd && line.cleanLine.contains(trimmed, ignoreCase = true)) {
            matches.add(line.originalIndex)
        }
    }
    return matches
}

internal fun expandGroupsForLine(
    parsedLog: ParsedJobLog,
    originalLineIndex: Int,
    collapsedGroupIds: Set<Int>,
): Set<Int> {
    if (collapsedGroupIds.isEmpty()) return collapsedGroupIds
    val line = parsedLog.lines.getOrNull(originalLineIndex) ?: return collapsedGroupIds
    if (line.enclosingGroupIds.isEmpty()) return collapsedGroupIds
    val toRemove = line.enclosingGroupIds.filter { it in collapsedGroupIds }
    if (toRemove.isEmpty()) return collapsedGroupIds
    return collapsedGroupIds - toRemove.toSet()
}

internal fun buildVisibleLogRows(
    parsedLog: ParsedJobLog,
    showAllLines: Boolean,
    collapsedGroupIds: Set<Int>,
    initialMaxLines: Int = LOG_VIEWER_INITIAL_MAX_LINES,
): List<VisibleLogRow> {
    if (parsedLog.lines.isEmpty()) return emptyList()
    val limit =
        if (showAllLines || parsedLog.lines.size <= initialMaxLines) {
            parsedLog.lines.size
        } else {
            initialMaxLines
        }
    val rows = ArrayList<VisibleLogRow>(limit)
    for (i in 0 until limit) {
        val line = parsedLog.lines[i]
        if (line.isGroupEnd) continue
        if (collapsedGroupIds.isNotEmpty() && line.enclosingGroupIds.any { it in collapsedGroupIds }) {
            continue
        }
        val groupInfo = line.groupStartId?.let { parsedLog.groups[it] }
        val isCollapsed = line.groupStartId != null && line.groupStartId in collapsedGroupIds
        rows.add(
            VisibleLogRow(
                originalLineIndex = line.originalIndex,
                displayLineNumber = line.originalIndex + 1,
                line = line,
                groupInfo = groupInfo,
                isGroupCollapsed = isCollapsed,
            ),
        )
    }
    return rows
}

internal fun findVisibleLogRowIndex(
    visibleRows: List<VisibleLogRow>,
    targetOriginalLineIndex: Int,
): Int? {
    var low = 0
    var high = visibleRows.lastIndex
    while (low <= high) {
        val mid = (low + high) ushr 1
        val midOriginalIndex = visibleRows[mid].originalLineIndex
        when {
            midOriginalIndex < targetOriginalLineIndex -> low = mid + 1
            midOriginalIndex > targetOriginalLineIndex -> high = mid - 1
            else -> return mid
        }
    }
    return null
}

private class OpenGroupBuilder(
    val groupId: Int,
    val headerLineIndex: Int,
    val title: String,
    var childCount: Int = 0,
)
