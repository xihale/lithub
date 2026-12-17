package com.lithub.android.feature.search

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.outlined.Adjust
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.LitHubFloatingDock
import com.lithub.android.core.designsystem.component.LitHubGroupedCard
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubStatusPill
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.theme.LitHubCodeTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.PrState
import com.lithub.android.core.model.PullRequestDetail
import com.lithub.android.core.model.RepoSummary
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(
    onOpenRepo: (owner: String, name: String) -> Unit = { _, _ -> },
    onOpenPr: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    SearchCodeScreen(
        onOpenRepo = onOpenRepo,
        onOpenPr = onOpenPr,
        modifier = modifier,
        viewModel = viewModel,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchCodeScreen(
    onOpenRepo: (owner: String, name: String) -> Unit = { _, _ -> },
    onOpenPr: (repoFullName: String, number: Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    // Start positioned at line 18 (index 17) so the hero Theme.kt composable & line 25 match are immediately visible
    val codeListState = rememberLazyListState(initialFirstVisibleItemIndex = 17)
    var showSymbolsSheet by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(modifier = Modifier.height(10.dp))

                SearchInputBar(
                    query = uiState.query,
                    onQueryChange = viewModel::onQueryChange,
                    onClear = viewModel::clearQuery,
                )

                Spacer(modifier = Modifier.height(12.dp))

                ScopeFilterRow(
                    activeScope = uiState.activeScope,
                    onSelectScope = viewModel::selectScope,
                )

                Spacer(modifier = Modifier.height(14.dp))

                when (uiState.activeScope) {
                    SearchScope.CODE -> {
                        CodeBrowserContent(
                            uiState = uiState,
                            listState = codeListState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        )
                    }
                    SearchScope.REPOS -> {
                        ReposResultsList(
                            repos = uiState.repos,
                            query = uiState.query,
                            onClearQuery = viewModel::clearQuery,
                            onOpenRepo = onOpenRepo,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        )
                    }
                    SearchScope.ISSUES -> {
                        IssuesResultsList(
                            issues = uiState.issues,
                            query = uiState.query,
                            onClearQuery = viewModel::clearQuery,
                            onOpenIssue = { issue ->
                                val parts = issue.repoFullName.split("/")
                                if (parts.size == 2) {
                                    onOpenRepo(parts[0], parts[1])
                                } else {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Opened #${issue.number}")
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        )
                    }
                    SearchScope.PRS -> {
                        PrsResultsList(
                            pullRequests = uiState.pullRequests,
                            query = uiState.query,
                            onClearQuery = viewModel::clearQuery,
                            onOpenPr = onOpenPr,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        )
                    }
                }
            }

            if (uiState.activeScope == SearchScope.CODE) {
                CodeBrowserFloatingDock(
                    showBlame = uiState.showBlame,
                    onSymbolsClick = { showSymbolsSheet = true },
                    onBlameClick = viewModel::toggleBlame,
                    onCopyClick = {
                        clipboardManager.setText(AnnotatedString(uiState.rawCodeText))
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Copied ${uiState.fileName} to clipboard")
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }

    if (showSymbolsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSymbolsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LitHubTheme.extendedColors.cardSurface,
        ) {
            SymbolsSheetContent(
                fileName = uiState.fileName,
                symbols = uiState.symbols,
                onSelectSymbol = { symbol ->
                    showSymbolsSheet = false
                    viewModel.focusLine(symbol.lineNumber)
                    coroutineScope.launch {
                        val targetIndex = (symbol.lineNumber - 1).coerceIn(0, uiState.codeLines.lastIndex)
                        codeListState.animateScrollToItem(targetIndex)
                    }
                },
            )
        }
    }
}

@Composable
private fun SearchInputBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        shape = CircleShape,
        color = extended.cardSurface,
        border = BorderStroke(1.dp, extended.hairline),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.outline,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search code, repos, issues, PRs",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.outline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.outline,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScopeFilterRow(
    activeScope: SearchScope,
    onSelectScope: (SearchScope) -> Unit,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(SearchScope.entries, key = { it.name }) { scope ->
            val selected = scope == activeScope
            val containerColor by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                label = "scopeChipBg",
            )
            val contentColor by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                label = "scopeChipFg",
            )
            Surface(
                onClick = { onSelectScope(scope) },
                shape = CircleShape,
                color = containerColor,
                modifier = Modifier.heightIn(min = 38.dp),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = scope.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = contentColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun CodeBrowserContent(
    uiState: SearchUiState,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val horizontalScrollState = rememberScrollState()

    Column(modifier = modifier) {
        // Middle-ellipsized monospace breadcrumb + amber match count pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Description,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.outline,
            )
            Text(
                text = uiState.fileBreadcrumb,
                style = LitHubMonoMetaTextStyle.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis,
                modifier = Modifier.weight(1f),
            )
            val matchLabel = when {
                uiState.query.isBlank() -> "${uiState.codeLines.size} lines"
                uiState.matchCount == 1 -> "1 match"
                else -> "${uiState.matchCount} matches"
            }
            LitHubStatusPill(
                label = matchLabel,
                tone = if (uiState.matchCount > 0 && uiState.query.isNotBlank()) {
                    LitHubStatusTone.WARNING
                } else {
                    LitHubStatusTone.NEUTRAL
                },
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Sunlit / dark-slate LitHubGroupedCard wrapping recessed code well
        LitHubGroupedCard(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = 84.dp),
            contentPadding = PaddingValues(10.dp),
        ) {
            val wellShape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(wellShape)
                    .background(extended.codeWell)
                    .border(1.dp, extended.hairline, wellShape),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(horizontalScrollState),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    items(
                        items = uiState.codeLines,
                        key = { it.lineNumber },
                    ) { line ->
                        val isMatch = line.lineNumber in uiState.matchedLineNumbers
                        val isFocused = line.lineNumber == uiState.focusedLineNumber && uiState.query.isBlank()
                        CodeViewerLineRow(
                            entry = line,
                            query = uiState.query.trim(),
                            isMatch = isMatch,
                            isFocused = isFocused,
                            showBlame = uiState.showBlame,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeViewerLineRow(
    entry: CodeLineEntry,
    query: String,
    isMatch: Boolean,
    isFocused: Boolean,
    showBlame: Boolean,
) {
    val extended = LitHubTheme.extendedColors
    val rowBackground = when {
        isMatch -> extended.matchHighlightBackground
        isFocused -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else -> Color.Transparent
    }

    val syntaxText = rememberKotlinSyntaxLine(
        line = entry.content,
        highlightToken = if (isMatch) query else "",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBackground)
            .padding(end = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Leading amber accent bar on matched lines
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(24.dp)
                .background(if (isMatch) extended.amber else Color.Transparent),
        )

        if (showBlame) {
            Text(
                text = "${entry.blameAuthor.padEnd(5)} ${entry.blameAge.padStart(2)}",
                style = LitHubCodeTextStyle.copy(fontSize = 11.5.sp),
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .padding(start = 8.dp, end = 8.dp)
                    .width(72.dp),
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(18.dp)
                    .background(extended.hairline),
            )
        }

        // Tabular line number
        Text(
            text = entry.lineNumber.toString(),
            style = LitHubCodeTextStyle,
            color = if (isMatch) extended.amber else MaterialTheme.colorScheme.outline,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .width(38.dp)
                .padding(end = 12.dp),
        )

        Text(
            text = syntaxText,
            style = LitHubCodeTextStyle,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(vertical = 2.dp),
        )
    }
}

@Composable
private fun rememberKotlinSyntaxLine(
    line: String,
    highlightToken: String,
): AnnotatedString {
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val outline = MaterialTheme.colorScheme.outline
    val purple = LitHubTheme.extendedColors.purple
    val amber = LitHubTheme.extendedColors.amber

    return remember(line, highlightToken, primary, onSurface, outline, purple, amber) {
        val keywords = setOf(
            "package", "import", "fun", "val", "var", "private", "public", "internal",
            "if", "else", "return", "object", "class", "Boolean", "true", "false", "Unit",
        )
        buildAnnotatedString {
            val trimmed = line.trimStart()
            if (trimmed.startsWith("//") || trimmed.startsWith("/*") || trimmed.startsWith("*")) {
                withStyle(SpanStyle(color = outline)) {
                    append(line)
                }
            } else {
                var i = 0
                while (i < line.length) {
                    val ch = line[i]
                    when {
                        ch == '@' -> {
                            val start = i
                            i++
                            while (i < line.length && (line[i].isLetterOrDigit() || line[i] == '_')) i++
                            withStyle(SpanStyle(color = purple)) {
                                append(line.substring(start, i))
                            }
                        }
                        ch.isLetter() || ch == '_' -> {
                            val start = i
                            while (i < line.length && (line[i].isLetterOrDigit() || line[i] == '_')) i++
                            val token = line.substring(start, i)
                            val color = if (token in keywords) primary else onSurface
                            withStyle(SpanStyle(color = color)) {
                                append(token)
                            }
                        }
                        else -> {
                            withStyle(SpanStyle(color = onSurface)) {
                                append(ch)
                            }
                            i++
                        }
                    }
                }
            }

            if (highlightToken.isNotEmpty()) {
                var searchFrom = 0
                while (searchFrom < line.length) {
                    val matchIndex = line.indexOf(highlightToken, startIndex = searchFrom, ignoreCase = true)
                    if (matchIndex < 0) break
                    addStyle(
                        style = SpanStyle(
                            color = amber,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        start = matchIndex,
                        end = matchIndex + highlightToken.length,
                    )
                    searchFrom = matchIndex + highlightToken.length
                }
            }
        }
    }
}

@Composable
private fun CodeBrowserFloatingDock(
    showBlame: Boolean,
    onSymbolsClick: () -> Unit,
    onBlameClick: () -> Unit,
    onCopyClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    LitHubFloatingDock(modifier = modifier) {
        DockActionButton(
            icon = Icons.Rounded.DataObject,
            label = "Symbols",
            contentColor = MaterialTheme.colorScheme.onSurface,
            onClick = onSymbolsClick,
        )
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(20.dp)
                .background(extended.hairline),
        )
        DockActionButton(
            icon = Icons.Rounded.History,
            label = "Blame",
            contentColor = if (showBlame) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            onClick = onBlameClick,
        )
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(20.dp)
                .background(extended.hairline),
        )
        DockActionButton(
            icon = Icons.Rounded.ContentCopy,
            label = "Copy",
            contentColor = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            onClick = onCopyClick,
        )
    }
}

@Composable
private fun DockActionButton(
    icon: ImageVector,
    label: String,
    contentColor: Color,
    fontWeight: FontWeight = FontWeight.Medium,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(18.dp),
            tint = contentColor,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 13.5.sp,
                fontWeight = fontWeight,
            ),
            color = contentColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun SymbolsSheetContent(
    fileName: String,
    symbols: List<CodeSymbol>,
    onSelectSymbol: (CodeSymbol) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        Text(
            text = "Symbols in $fileName",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(12.dp))
        symbols.forEachIndexed { index, symbol ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { onSelectSymbol(symbol) }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LitHubStatusPill(label = symbol.kind, tone = LitHubStatusTone.INFO)
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = symbol.name,
                    style = LitHubMonoMetaTextStyle.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "L${symbol.lineNumber}",
                    style = LitHubMonoMetaTextStyle,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            if (index < symbols.lastIndex) LitHubHairlineDivider()
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun ReposResultsList(
    repos: List<RepoSummary>,
    query: String,
    onClearQuery: () -> Unit,
    onOpenRepo: (owner: String, name: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (repos.isEmpty()) {
        SearchEmptyState(
            scopeLabel = "repositories",
            query = query,
            onClearQuery = onClearQuery,
            modifier = modifier,
        )
        return
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "repos-card") {
            LitHubGroupedCard(contentPadding = PaddingValues(0.dp)) {
                repos.forEachIndexed { index, repo ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenRepo(repo.owner, repo.name) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${repo.owner} / ${repo.name}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = repo.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color(repo.languageColorHex)),
                                    )
                                    Text(
                                        text = repo.primaryLanguage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.StarOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.outline,
                                    )
                                    Text(
                                        text = repo.starsCount.toString(),
                                        style = LitHubMonoMetaTextStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.outline,
                        )
                    }
                    if (index < repos.lastIndex) LitHubHairlineDivider(startIndent = 16.dp)
                }
            }
        }
    }
}

@Composable
private fun IssuesResultsList(
    issues: List<IssueSearchItem>,
    query: String,
    onClearQuery: () -> Unit,
    onOpenIssue: (IssueSearchItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (issues.isEmpty()) {
        SearchEmptyState(
            scopeLabel = "issues",
            query = query,
            onClearQuery = onClearQuery,
            modifier = modifier,
        )
        return
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "issues-card") {
            LitHubGroupedCard(contentPadding = PaddingValues(0.dp)) {
                issues.forEachIndexed { index, issue ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenIssue(issue) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Adjust,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp),
                            tint = if (issue.isOpen) LitHubTheme.extendedColors.emerald else LitHubTheme.extendedColors.purple,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = issue.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${issue.repoFullName} #${issue.number} · ${issue.authorLogin} · ${issue.updatedAtRelative}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.outline,
                        )
                    }
                    if (index < issues.lastIndex) LitHubHairlineDivider(startIndent = 46.dp)
                }
            }
        }
    }
}

@Composable
private fun PrsResultsList(
    pullRequests: List<PullRequestDetail>,
    query: String,
    onClearQuery: () -> Unit,
    onOpenPr: (repoFullName: String, number: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (pullRequests.isEmpty()) {
        SearchEmptyState(
            scopeLabel = "pull requests",
            query = query,
            onClearQuery = onClearQuery,
            modifier = modifier,
        )
        return
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "prs-card") {
            LitHubGroupedCard(contentPadding = PaddingValues(0.dp)) {
                pullRequests.forEachIndexed { index, pr ->
                    val tone = when (pr.state) {
                        PrState.OPEN -> LitHubStatusTone.OPEN
                        PrState.MERGED -> LitHubStatusTone.MERGED
                        PrState.CLOSED -> LitHubStatusTone.CLOSED
                        PrState.DRAFT -> LitHubStatusTone.DRAFT
                    }
                    val iconTint = when (pr.state) {
                        PrState.OPEN -> LitHubTheme.extendedColors.emerald
                        PrState.MERGED -> LitHubTheme.extendedColors.purple
                        PrState.CLOSED -> LitHubTheme.extendedColors.coral
                        PrState.DRAFT -> MaterialTheme.colorScheme.outline
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenPr(pr.repoFullName, pr.number) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MergeType,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp),
                            tint = iconTint,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pr.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LitHubStatusPill(
                                    label = pr.state.name.lowercase().replaceFirstChar { it.uppercase() },
                                    tone = tone,
                                )
                                Text(
                                    text = "${pr.repoFullName} #${pr.number}",
                                    style = LitHubMonoMetaTextStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.outline,
                        )
                    }
                    if (index < pullRequests.lastIndex) LitHubHairlineDivider(startIndent = 46.dp)
                }
            }
        }
    }
}

@Composable
private fun SearchEmptyState(
    scopeLabel: String,
    query: String,
    onClearQuery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        LitHubGroupedCard(contentPadding = PaddingValues(20.dp)) {
            Text(
                text = "No matching $scopeLabel",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (query.isBlank()) {
                    "Type a keyword above to filter $scopeLabel."
                } else {
                    "Nothing in $scopeLabel matched \"$query\"."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (query.isNotBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    onClick = onClearQuery,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.heightIn(min = 38.dp),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Clear filter",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}
