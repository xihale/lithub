package com.lithub.android.feature.repo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lithub.android.core.designsystem.component.LitHubAlertDialog
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubLabelChip
import com.lithub.android.core.designsystem.component.LitHubMarkdown
import com.lithub.android.core.designsystem.component.LitHubModalBottomSheet
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubSegmentedControl
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.asString
import com.lithub.android.core.designsystem.component.parseGitHubHexColor
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubMonoMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.IssueContactLink
import com.lithub.android.core.model.IssueFormElement
import com.lithub.android.core.model.IssueFormValues
import com.lithub.android.core.model.IssueTemplate
import com.lithub.android.core.model.IssueTemplateConfig
import com.lithub.android.core.model.IssueTemplateParser
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.SimpleUser

private val COMPOSER_MARKDOWN_SHORTCUTS: List<Pair<String, Pair<String, Int>>> =
    listOf(
        "H" to ("## " to "## ".length),
        "B" to ("****" to 2),
        "`" to ("``" to 1),
        "Task" to ("- [ ] " to "- [ ] ".length),
        "Code" to ("```\n\n```" to "```\n".length),
    )

private const val ISSUE_COMPOSER_MODE_CHOOSER = "chooser"
private const val ISSUE_COMPOSER_MODE_MARKDOWN = "markdown"
private const val ISSUE_COMPOSER_MODE_YAML_PREFIX = "yaml:"

private val StringSetSaver =
    listSaver<Set<String>, String>(
        save = { it.toList() },
        restore = { it.toSet() },
    )

private val IssueFormValuesSaver =
    listSaver<IssueFormValues, Any>(
        save = { values ->
            listOf(
                HashMap(values.textValues),
                HashMap(values.dropdownSelections.mapValues { ArrayList(it.value) }),
                HashMap(values.checkboxSelections.mapValues { ArrayList(it.value) }),
            )
        },
        restore = { saved ->
            @Suppress("UNCHECKED_CAST")
            val textValues = (saved.getOrNull(0) as? Map<String, String>).orEmpty()

            @Suppress("UNCHECKED_CAST")
            val dropdownSelections = (saved.getOrNull(1) as? Map<String, List<String>>).orEmpty()

            @Suppress("UNCHECKED_CAST")
            val checkboxSelections =
                (saved.getOrNull(2) as? Map<String, List<Int>>)
                    .orEmpty()
                    .mapValues { it.value.toSet() }
            IssueFormValues(
                textValues = textValues,
                dropdownSelections = dropdownSelections,
                checkboxSelections = checkboxSelections,
            )
        },
    )

private sealed interface IssueComposerMode {
    data object Chooser : IssueComposerMode

    data object Markdown : IssueComposerMode

    data class YamlForm(
        val form: IssueTemplate.YamlForm,
    ) : IssueComposerMode
}

private sealed interface PendingTemplateSelection {
    data object Blank : PendingTemplateSelection

    data class Markdown(
        val template: IssueTemplate.Markdown,
    ) : PendingTemplateSelection

    data class YamlForm(
        val template: IssueTemplate.YamlForm,
    ) : PendingTemplateSelection

    data class RawMalformed(
        val template: IssueTemplate.Malformed,
    ) : PendingTemplateSelection
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NewIssueComposerFlow(
    repoFullName: String,
    state: RepoIssuesSheetState,
    canTriageIssues: Boolean,
    onLoadTriageOptions: (IssueComposerTriageKind, Boolean) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    onOpenUrl: (String) -> Unit = onOpenExternalUrl,
    onUserClick: (String) -> Unit = {},
    onCancel: () -> Unit,
    onSubmit: (
        title: String,
        body: String,
        labels: List<String>,
        assignees: List<String>,
        milestone: Int?,
    ) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val haptics = rememberLitHubHaptics()
    val hasChooserOptions = state.issueTemplates.isNotEmpty() || state.issueTemplateConfig.contactLinks.isNotEmpty()

    var modeKey by rememberSaveable {
        mutableStateOf(
            if (state.hasLoadedTemplates && hasChooserOptions) {
                ISSUE_COMPOSER_MODE_CHOOSER
            } else {
                ISSUE_COMPOSER_MODE_MARKDOWN
            },
        )
    }
    val mode =
        when {
            modeKey == ISSUE_COMPOSER_MODE_CHOOSER -> IssueComposerMode.Chooser
            modeKey.startsWith(ISSUE_COMPOSER_MODE_YAML_PREFIX) -> {
                val templateId = modeKey.removePrefix(ISSUE_COMPOSER_MODE_YAML_PREFIX)
                val form =
                    state.issueTemplates
                        .filterIsInstance<IssueTemplate.YamlForm>()
                        .firstOrNull { it.id == templateId }
                if (form != null) IssueComposerMode.YamlForm(form) else IssueComposerMode.Markdown
            }
            else -> IssueComposerMode.Markdown
        }
    var hasAutoOpenedChooser by rememberSaveable {
        mutableStateOf(state.hasLoadedTemplates && hasChooserOptions)
    }

    var title by rememberSaveable { mutableStateOf("") }
    var bodyValue by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var formValues by rememberSaveable(stateSaver = IssueFormValuesSaver) { mutableStateOf(IssueFormValues()) }
    var validationErrors by rememberSaveable(stateSaver = StringSetSaver) { mutableStateOf<Set<String>>(emptySet()) }
    var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Write, 1 = Preview

    var selectedLabels by rememberSaveable(stateSaver = StringSetSaver) { mutableStateOf<Set<String>>(emptySet()) }
    var selectedAssignees by rememberSaveable(stateSaver = StringSetSaver) { mutableStateOf<Set<String>>(emptySet()) }
    var selectedMilestoneNumber by rememberSaveable { mutableStateOf<Int?>(null) }
    var activeTriagePicker by remember { mutableStateOf<IssueComposerTriageKind?>(null) }
    var pendingSelection by remember { mutableStateOf<PendingTemplateSelection?>(null) }

    val hasNonEmptyDraft =
        when (mode) {
            IssueComposerMode.Chooser -> false
            IssueComposerMode.Markdown -> title.isNotBlank() || bodyValue.text.isNotBlank()
            is IssueComposerMode.YamlForm ->
                title.isNotBlank() ||
                    formValues.textValues.values.any { it.isNotBlank() }
        }

    LaunchedEffect(state.hasLoadedTemplates, hasChooserOptions) {
        if (state.hasLoadedTemplates && hasChooserOptions && !hasAutoOpenedChooser) {
            hasAutoOpenedChooser = true
            if (mode == IssueComposerMode.Markdown && title.isBlank() && bodyValue.text.isBlank()) {
                modeKey = ISSUE_COMPOSER_MODE_CHOOSER
            }
        }
    }

    val applySelection: (PendingTemplateSelection) -> Unit = { selection ->
        activeTab = 0
        validationErrors = emptySet()
        when (selection) {
            PendingTemplateSelection.Blank -> {
                title = ""
                bodyValue = TextFieldValue("")
                formValues = IssueFormValues()
                selectedLabels = emptySet()
                selectedAssignees = emptySet()
                selectedMilestoneNumber = null
                modeKey = ISSUE_COMPOSER_MODE_MARKDOWN
            }
            is PendingTemplateSelection.Markdown -> {
                title = selection.template.title
                bodyValue = TextFieldValue(selection.template.body)
                formValues = IssueFormValues()
                if (canTriageIssues) {
                    selectedLabels = selection.template.labels.toSet()
                    selectedAssignees = selection.template.assignees.toSet()
                }
                modeKey = ISSUE_COMPOSER_MODE_MARKDOWN
            }
            is PendingTemplateSelection.YamlForm -> {
                title = selection.template.title
                bodyValue = TextFieldValue("")
                formValues = IssueTemplateParser.initialFormValues(selection.template.elements)
                if (canTriageIssues) {
                    selectedLabels = selection.template.labels.toSet()
                    selectedAssignees = selection.template.assignees.toSet()
                }
                modeKey = "$ISSUE_COMPOSER_MODE_YAML_PREFIX${selection.template.id}"
            }
            is PendingTemplateSelection.RawMalformed -> {
                title = ""
                bodyValue = TextFieldValue(selection.template.rawContent)
                formValues = IssueFormValues()
                modeKey = ISSUE_COMPOSER_MODE_MARKDOWN
            }
        }
    }

    val requestSelection: (PendingTemplateSelection) -> Unit = { selection ->
        if (hasNonEmptyDraft) {
            pendingSelection = selection
        } else {
            applySelection(selection)
        }
    }

    if (pendingSelection != null) {
        LitHubAlertDialog(
            onDismissRequest = { pendingSelection = null },
            title = { Text("Replace current draft?") },
            text = {
                Text("Applying this template will replace your current issue title and body.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val next = pendingSelection
                        pendingSelection = null
                        if (next != null) applySelection(next)
                    },
                ) {
                    Text("Replace")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingSelection = null }) {
                    Text(stringResource(R.string.repo_action_cancel))
                }
            },
        )
    }

    val openPicker = activeTriagePicker
    if (openPicker != null && canTriageIssues) {
        IssueComposerTriagePickerSheet(
            kind = openPicker,
            state = state,
            selectedLabels = selectedLabels,
            selectedAssignees = selectedAssignees,
            selectedMilestoneNumber = selectedMilestoneNumber,
            onToggleLabel = { name ->
                selectedLabels = if (name in selectedLabels) selectedLabels - name else selectedLabels + name
            },
            onToggleAssignee = { login ->
                selectedAssignees =
                    if (login in selectedAssignees) {
                        selectedAssignees - login
                    } else {
                        selectedAssignees + login
                    }
            },
            onSelectMilestone = { number ->
                selectedMilestoneNumber = number
            },
            onRetry = { onLoadTriageOptions(openPicker, true) },
            onDismiss = { activeTriagePicker = null },
        )
    }

    if (mode == IssueComposerMode.Chooser) {
        IssueTemplateChooserContent(
            repoFullName = repoFullName,
            templates = state.issueTemplates,
            config = state.issueTemplateConfig,
            onSelectMarkdown = { requestSelection(PendingTemplateSelection.Markdown(it)) },
            onSelectYamlForm = { requestSelection(PendingTemplateSelection.YamlForm(it)) },
            onSelectMalformedRaw = { requestSelection(PendingTemplateSelection.RawMalformed(it)) },
            onSelectBlank = { requestSelection(PendingTemplateSelection.Blank) },
            onOpenContactLink = { onOpenExternalUrl(it.url) },
            onCancel = onCancel,
        )
        return
    }

    val activeYamlForm = (mode as? IssueComposerMode.YamlForm)?.form
    val bodyFocusRequester = remember { FocusRequester() }
    val scrollState = rememberScrollState()
    val canSubmit = title.isNotBlank() && !state.isCreatingIssue

    val insertMarkdown: (String, Int) -> Unit = { snippet, cursorOffset ->
        val text = bodyValue.text
        val start = bodyValue.selection.start.coerceIn(0, text.length)
        val end = bodyValue.selection.end.coerceIn(start, text.length)
        val updated = text.substring(0, start) + snippet + text.substring(end)
        val nextCursor = (start + cursorOffset).coerceIn(0, updated.length)
        bodyValue =
            TextFieldValue(
                text = updated,
                selection = TextRange(nextCursor),
            )
        bodyFocusRequester.requestFocus()
    }

    val submitAction: () -> Unit = {
        if (activeYamlForm != null) {
            val missing = IssueTemplateParser.validateYamlForm(activeYamlForm.elements, formValues)
            if (missing.isNotEmpty()) {
                validationErrors = missing
                haptics.reject()
            } else {
                validationErrors = emptySet()
                val serialized =
                    IssueTemplateParser.serializeYamlFormToMarkdown(
                        elements = activeYamlForm.elements,
                        values = formValues,
                    )
                onSubmit(
                    title.trim(),
                    serialized,
                    if (canTriageIssues) selectedLabels.toList() else emptyList(),
                    if (canTriageIssues) selectedAssignees.toList() else emptyList(),
                    if (canTriageIssues) selectedMilestoneNumber else null,
                )
            }
        } else {
            onSubmit(
                title.trim(),
                bodyValue.text,
                if (canTriageIssues) selectedLabels.toList() else emptyList(),
                if (canTriageIssues) selectedAssignees.toList() else emptyList(),
                if (canTriageIssues) selectedMilestoneNumber else null,
            )
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                LitHubTopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = { if (!state.isCreatingIssue) onCancel() },
                            enabled = !state.isCreatingIssue,
                        ) {
                            Icon(
                                imageVector = LitHubIcons.Close,
                                contentDescription = stringResource(R.string.repo_action_close),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    },
                    title = {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = activeYamlForm?.name ?: "New Issue",
                                style =
                                    MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = repoFullName,
                                style = LitHubMonoMetaTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    actions = {
                        if (hasChooserOptions && !state.isCreatingIssue) {
                            TextButton(
                                onClick = { modeKey = ISSUE_COMPOSER_MODE_CHOOSER },
                            ) {
                                Text(
                                    text = "Templates",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        TextButton(
                            onClick = submitAction,
                            enabled = canSubmit,
                            modifier = Modifier.padding(end = 6.dp),
                        ) {
                            if (state.isCreatingIssue) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.repo_action_create),
                                    style =
                                        MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    color =
                                        if (canSubmit) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            extended.textTertiary
                                        },
                                )
                            }
                        }
                    },
                )
                if (state.isLoadingTemplates) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = extended.codeWell,
                    )
                } else {
                    LitHubHairlineDivider()
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .imePadding(),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                if (title.isEmpty()) {
                    Text(
                        text = "Issue title",
                        style =
                            MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        color = extended.textTertiary,
                    )
                }
                val titleFieldState = rememberTextFieldState(initialText = title)
                val currentTitle by rememberUpdatedState(title)
                LaunchedEffect(title) {
                    if (titleFieldState.text.toString() != title) {
                        titleFieldState.edit {
                            replace(0, length, title)
                            selection = TextRange(title.length)
                        }
                    }
                }
                LaunchedEffect(titleFieldState) {
                    snapshotFlow { titleFieldState.text.toString() }
                        .collect { updated ->
                            if (updated != currentTitle) {
                                title = updated
                            }
                        }
                }
                BasicTextField(
                    state = titleFieldState,
                    enabled = !state.isCreatingIssue,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle =
                        MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions =
                        KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Next,
                        ),
                    onKeyboardAction = {
                        if (activeYamlForm == null) {
                            bodyFocusRequester.requestFocus()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (canTriageIssues) {
                LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                IssueComposerTriageBar(
                    availableLabels = state.availableLabels,
                    selectedLabels = selectedLabels,
                    selectedAssignees = selectedAssignees,
                    selectedMilestone =
                        state.availableMilestones.firstOrNull {
                            it.number == selectedMilestoneNumber
                        },
                    enabled = !state.isCreatingIssue,
                    onOpenPicker = { kind ->
                        onLoadTriageOptions(kind, false)
                        activeTriagePicker = kind
                    },
                )
            }

            LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)

            ComposerWritePreviewToggle(
                selectedTab = activeTab,
                onSelectTab = { activeTab = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )

            LitHubHairlineDivider()

            val previewMarkdown =
                remember(activeYamlForm, formValues, bodyValue.text) {
                    if (activeYamlForm != null) {
                        IssueTemplateParser.serializeYamlFormToMarkdown(
                            elements = activeYamlForm.elements,
                            values = formValues,
                        )
                    } else {
                        bodyValue.text
                    }
                }

            if (activeTab == 1) {
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(scrollState)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    if (previewMarkdown.isBlank()) {
                        Text(
                            text = "Nothing to preview yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = extended.textTertiary,
                        )
                    } else {
                        LitHubMarkdown(
                            markdown = previewMarkdown,
                            onLinkClick = onOpenUrl,
                            onUserClick = onUserClick,
                        )
                    }
                }
            } else if (activeYamlForm != null) {
                YamlIssueFormBody(
                    form = activeYamlForm,
                    values = formValues,
                    validationErrors = validationErrors,
                    enabled = !state.isCreatingIssue,
                    onOpenUrl = onOpenUrl,
                    onUserClick = onUserClick,
                    onValuesChange = { updated, changedKey ->
                        formValues = updated
                        if (changedKey in validationErrors) {
                            validationErrors = validationErrors - changedKey
                        }
                    },
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                )
            } else {
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(scrollState)
                            .clickable(enabled = !state.isCreatingIssue) {
                                bodyFocusRequester.requestFocus()
                            }.padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    if (bodyValue.text.isEmpty()) {
                        Text(
                            text = "Describe the issue, steps to reproduce, or add Markdown…",
                            style = MaterialTheme.typography.bodyLarge,
                            color = extended.textTertiary,
                        )
                    }
                    val bodyFieldState =
                        rememberTextFieldState(
                            initialText = bodyValue.text,
                            initialSelection = bodyValue.selection,
                        )
                    val currentBodyValue by rememberUpdatedState(bodyValue)
                    LaunchedEffect(bodyValue) {
                        if (bodyFieldState.text.toString() != bodyValue.text ||
                            bodyFieldState.selection != bodyValue.selection
                        ) {
                            bodyFieldState.edit {
                                replace(0, length, bodyValue.text)
                                selection =
                                    TextRange(
                                        bodyValue.selection.start.coerceIn(0, length),
                                        bodyValue.selection.end.coerceIn(0, length),
                                    )
                            }
                        }
                    }
                    LaunchedEffect(bodyFieldState) {
                        snapshotFlow { bodyFieldState.text.toString() to bodyFieldState.selection }
                            .collect { (text, selection) ->
                                if (text != currentBodyValue.text || selection != currentBodyValue.selection) {
                                    bodyValue = TextFieldValue(text = text, selection = selection)
                                }
                            }
                    }
                    BasicTextField(
                        state = bodyFieldState,
                        enabled = !state.isCreatingIssue,
                        textStyle =
                            MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions =
                            KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                            ),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 220.dp)
                                .focusRequester(bodyFocusRequester),
                    )
                }
            }

            if (activeTab == 0 && activeYamlForm == null) {
                ComposerMarkdownToolbar(
                    enabled = !state.isCreatingIssue,
                    onInsert = insertMarkdown,
                )
            }
        }
    }
}

@Composable
internal fun ComposerWritePreviewToggle(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    LitHubSegmentedControl(
        options = listOf("Write", "Preview"),
        selectedIndex = selectedTab,
        onSelect = onSelectTab,
        modifier = modifier,
    )
}

@Composable
internal fun ComposerMarkdownToolbar(
    enabled: Boolean,
    onInsert: (snippet: String, cursorOffset: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Column(modifier = modifier.fillMaxWidth()) {
        LitHubHairlineDivider()
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(extended.codeWell)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier =
                    Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                COMPOSER_MARKDOWN_SHORTCUTS.forEach { (label, insertion) ->
                    val (snippet, offset) = insertion
                    Text(
                        text = label,
                        style =
                            MaterialTheme.typography.labelMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium,
                            ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier =
                            Modifier
                                .clickable(enabled = enabled) {
                                    onInsert(snippet, offset)
                                }.padding(horizontal = 10.dp, vertical = 10.dp),
                    )
                }
            }
            Text(
                text = "Markdown",
                style = MaterialTheme.typography.labelSmall,
                color = extended.textTertiary,
                modifier = Modifier.padding(end = 8.dp),
            )
        }
    }
}

@Composable
private fun IssueTemplateChooserContent(
    repoFullName: String,
    templates: List<IssueTemplate>,
    config: IssueTemplateConfig,
    onSelectMarkdown: (IssueTemplate.Markdown) -> Unit,
    onSelectYamlForm: (IssueTemplate.YamlForm) -> Unit,
    onSelectMalformedRaw: (IssueTemplate.Malformed) -> Unit,
    onSelectBlank: () -> Unit,
    onOpenContactLink: (IssueContactLink) -> Unit,
    onCancel: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val hasValidTemplates = templates.any { it !is IssueTemplate.Malformed }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                LitHubTopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onCancel) {
                            Icon(
                                imageVector = LitHubIcons.Close,
                                contentDescription = stringResource(R.string.repo_action_close),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    },
                    title = {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = "Choose a template",
                                style =
                                    MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = repoFullName,
                                style = LitHubMonoMetaTextStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                )
                LitHubHairlineDivider()
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding(),
        ) {
            items(
                items = templates,
                key = { it.id },
            ) { template ->
                when (template) {
                    is IssueTemplate.YamlForm -> {
                        TemplateChooserRow(
                            title = template.name,
                            subtitle = template.description,
                            badge = "Form",
                            onClick = { onSelectYamlForm(template) },
                        )
                    }
                    is IssueTemplate.Markdown -> {
                        TemplateChooserRow(
                            title = template.name,
                            subtitle = template.about,
                            badge = "Markdown",
                            onClick = { onSelectMarkdown(template) },
                        )
                    }
                    is IssueTemplate.Malformed -> {
                        MalformedTemplateRow(
                            template = template,
                            onEditRaw = { onSelectMalformedRaw(template) },
                            onOpenBlank = onSelectBlank,
                        )
                    }
                }
                LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
            }

            if (config.contactLinks.isNotEmpty()) {
                item(key = "contact-links-header") {
                    Text(
                        text = "Other resources",
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.textTertiary,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 6.dp),
                    )
                }
                items(
                    items = config.contactLinks,
                    key = { "${it.name}:${it.url}" },
                ) { link ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { onOpenContactLink(link) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = link.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (link.about.isNotBlank()) {
                                Text(
                                    text = link.about,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Icon(
                            imageVector = LitHubIcons.OpenInNew,
                            contentDescription = stringResource(R.string.repo_open_in_browser),
                            tint = extended.textTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                }
            }

            if (config.blankIssuesEnabled || !hasValidTemplates) {
                item(key = "blank-issue-option") {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onSelectBlank)
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Open a blank issue",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "Start with an empty Markdown issue composer.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = LitHubIcons.ChevronRight,
                            contentDescription = null,
                            tint = extended.textTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplateChooserRow(
    title: String,
    subtitle: String,
    badge: String,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                RepoMicroTag(
                    label = badge,
                    containerColor = extended.surfaceInset,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = LitHubIcons.ChevronRight,
            contentDescription = null,
            tint = extended.textTertiary,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun MalformedTemplateRow(
    template: IssueTemplate.Malformed,
    onEditRaw: () -> Unit,
    onOpenBlank: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = LitHubIcons.ErrorOutline,
                contentDescription = null,
                tint = extended.coral,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = template.fileName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = "Could not parse YAML form: ${template.errorMessage}",
            style = MaterialTheme.typography.bodySmall,
            color = extended.coral,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onEditRaw, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                Text("Edit raw template")
            }
            TextButton(onClick = onOpenBlank, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                Text("Open blank issue")
            }
        }
    }
}

@Composable
private fun YamlIssueFormBody(
    form: IssueTemplate.YamlForm,
    values: IssueFormValues,
    validationErrors: Set<String>,
    enabled: Boolean,
    onOpenUrl: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onValuesChange: (IssueFormValues, changedKey: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    Column(
        modifier =
            modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (validationErrors.isNotEmpty()) {
            Text(
                text = "Please complete all required fields marked with *.",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = extended.coral,
            )
        }
        form.elements.forEach { element ->
            val isError = element.fieldKey in validationErrors
            when (element) {
                is IssueFormElement.MarkdownText -> {
                    LitHubMarkdown(
                        markdown = element.value,
                        onLinkClick = onOpenUrl,
                        onUserClick = onUserClick,
                    )
                }
                is IssueFormElement.Input -> {
                    YamlFormTextField(
                        label = element.label,
                        description = element.description,
                        placeholder = element.placeholder,
                        value = values.textValues[element.fieldKey].orEmpty(),
                        required = element.required,
                        isError = isError,
                        enabled = enabled,
                        singleLine = true,
                        renderHint = null,
                        onValueChange = { updated ->
                            onValuesChange(
                                values.copy(textValues = values.textValues + (element.fieldKey to updated)),
                                element.fieldKey,
                            )
                        },
                    )
                }
                is IssueFormElement.Textarea -> {
                    YamlFormTextField(
                        label = element.label,
                        description = element.description,
                        placeholder = element.placeholder,
                        value = values.textValues[element.fieldKey].orEmpty(),
                        required = element.required,
                        isError = isError,
                        enabled = enabled,
                        singleLine = false,
                        renderHint = element.render,
                        onValueChange = { updated ->
                            onValuesChange(
                                values.copy(textValues = values.textValues + (element.fieldKey to updated)),
                                element.fieldKey,
                            )
                        },
                    )
                }
                is IssueFormElement.Dropdown -> {
                    YamlFormDropdownField(
                        element = element,
                        selectedOptions = values.dropdownSelections[element.fieldKey].orEmpty(),
                        isError = isError,
                        enabled = enabled,
                        onSelectionChange = { nextSelection ->
                            onValuesChange(
                                values.copy(
                                    dropdownSelections =
                                        values.dropdownSelections +
                                            (element.fieldKey to nextSelection),
                                ),
                                element.fieldKey,
                            )
                        },
                    )
                }
                is IssueFormElement.Checkboxes -> {
                    YamlFormCheckboxesField(
                        element = element,
                        checkedIndices = values.checkboxSelections[element.fieldKey].orEmpty(),
                        isError = isError,
                        enabled = enabled,
                        onToggle = { index ->
                            val current = values.checkboxSelections[element.fieldKey].orEmpty()
                            val next = if (index in current) current - index else current + index
                            onValuesChange(
                                values.copy(
                                    checkboxSelections = values.checkboxSelections + (element.fieldKey to next),
                                ),
                                element.fieldKey,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun YamlFormTextField(
    label: String,
    description: String,
    placeholder: String,
    value: String,
    required: Boolean,
    isError: Boolean,
    enabled: Boolean,
    singleLine: Boolean,
    renderHint: String?,
    onValueChange: (String) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = if (required) "$label *" else label,
                style = MaterialTheme.typography.titleSmall,
                color = if (isError) extended.coral else MaterialTheme.colorScheme.onSurface,
            )
            if (!renderHint.isNullOrBlank()) {
                RepoMicroTag(
                    label = renderHint,
                    containerColor = extended.surfaceInset,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (description.isNotBlank()) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LitHubOutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder =
                if (placeholder.isNotBlank()) {
                    { Text(placeholder) }
                } else {
                    null
                },
            singleLine = singleLine,
            minLines = if (singleLine) 1 else 4,
            maxLines = if (singleLine) 1 else 12,
            isError = isError,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
        if (isError) {
            Text(
                text = "This field is required.",
                style = MaterialTheme.typography.bodySmall,
                color = extended.coral,
            )
        }
    }
}

@Composable
private fun YamlFormDropdownField(
    element: IssueFormElement.Dropdown,
    selectedOptions: List<String>,
    isError: Boolean,
    enabled: Boolean,
    onSelectionChange: (List<String>) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    var expanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = if (element.required) "${element.label} *" else element.label,
            style = MaterialTheme.typography.titleSmall,
            color = if (isError) extended.coral else MaterialTheme.colorScheme.onSurface,
        )
        if (element.description.isNotBlank()) {
            Text(
                text = element.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(extended.codeWell, LitHubControlShape)
                        .then(
                            if (isError) {
                                Modifier.border(1.dp, extended.coral, LitHubControlShape)
                            } else {
                                Modifier
                            },
                        ).clickable(enabled = enabled) { expanded = true }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val displayText =
                    if (selectedOptions.isEmpty()) {
                        "None"
                    } else {
                        selectedOptions.joinToString(", ")
                    }
                Text(
                    text = displayText,
                    style = MaterialTheme.typography.bodyMedium,
                    color =
                        if (selectedOptions.isEmpty()) {
                            extended.textTertiary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = LitHubIcons.KeyboardArrowDown,
                    contentDescription = null,
                    tint = extended.textTertiary,
                    modifier = Modifier.size(18.dp),
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                shape = LitHubControlShape,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                if (!element.multiple && !element.required) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "None",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        onClick = {
                            onSelectionChange(emptyList())
                            expanded = false
                        },
                    )
                }
                element.options.forEach { option ->
                    val isSelected = option in selectedOptions
                    DropdownMenuItem(
                        text = { Text(option) },
                        trailingIcon =
                            if (isSelected) {
                                {
                                    Icon(
                                        imageVector = LitHubIcons.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else {
                                null
                            },
                        onClick = {
                            if (element.multiple) {
                                val next =
                                    if (isSelected) {
                                        selectedOptions - option
                                    } else {
                                        selectedOptions + option
                                    }
                                onSelectionChange(next)
                            } else {
                                onSelectionChange(listOf(option))
                                expanded = false
                            }
                        },
                    )
                }
            }
        }
        if (isError) {
            Text(
                text = "Please select an option.",
                style = MaterialTheme.typography.bodySmall,
                color = extended.coral,
            )
        }
    }
}

@Composable
private fun YamlFormCheckboxesField(
    element: IssueFormElement.Checkboxes,
    checkedIndices: Set<Int>,
    isError: Boolean,
    enabled: Boolean,
    onToggle: (Int) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val haptics = rememberLitHubHaptics()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = element.label,
            style = MaterialTheme.typography.titleSmall,
            color = if (isError) extended.coral else MaterialTheme.colorScheme.onSurface,
        )
        if (element.description.isNotBlank()) {
            Text(
                text = element.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        element.options.forEachIndexed { index, option ->
            val checked = index in checkedIndices
            val optionError = isError && option.required && !checked
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(enabled = enabled) {
                            if (checked) haptics.toggleOff() else haptics.toggleOn()
                            onToggle(index)
                        }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = {
                        if (checked) haptics.toggleOff() else haptics.toggleOn()
                        onToggle(index)
                    },
                    enabled = enabled,
                )
                Text(
                    text = if (option.required) "${option.label} *" else option.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (optionError) extended.coral else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (isError) {
            Text(
                text = "Please check all required items.",
                style = MaterialTheme.typography.bodySmall,
                color = extended.coral,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IssueComposerTriageBar(
    availableLabels: List<RepoLabel>,
    selectedLabels: Set<String>,
    selectedAssignees: Set<String>,
    selectedMilestone: RepoMilestone?,
    enabled: Boolean,
    onOpenPicker: (IssueComposerTriageKind) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val labelColors =
        remember(availableLabels) {
            availableLabels.associate { it.name to it.colorHex }
        }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TriageActionChip(
                icon = LitHubIcons.LocalOffer,
                label = if (selectedLabels.isEmpty()) "Labels" else "Labels (${selectedLabels.size})",
                active = selectedLabels.isNotEmpty(),
                enabled = enabled,
                onClick = { onOpenPicker(IssueComposerTriageKind.LABELS) },
            )
            TriageActionChip(
                icon = LitHubIcons.Person,
                label = if (selectedAssignees.isEmpty()) "Assignees" else "Assignees (${selectedAssignees.size})",
                active = selectedAssignees.isNotEmpty(),
                enabled = enabled,
                onClick = { onOpenPicker(IssueComposerTriageKind.ASSIGNEES) },
            )
            TriageActionChip(
                icon = LitHubIcons.Schedule,
                label = selectedMilestone?.title ?: "Milestone",
                active = selectedMilestone != null,
                enabled = enabled,
                onClick = { onOpenPicker(IssueComposerTriageKind.MILESTONE) },
            )
        }

        if (selectedLabels.isNotEmpty() || selectedAssignees.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                selectedLabels.forEach { labelName ->
                    LitHubLabelChip(
                        name = labelName,
                        colorHex = labelColors[labelName],
                    )
                }
                selectedAssignees.forEach { login ->
                    RepoMicroTag(
                        label = "@$login",
                        containerColor = extended.surfaceInset,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun TriageActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val containerColor = if (active) MaterialTheme.colorScheme.primaryContainer else extended.surfaceInset
    val contentColor =
        if (active) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }

    Row(
        modifier =
            Modifier
                .clip(LitHubControlShape)
                .background(containerColor)
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IssueComposerTriagePickerSheet(
    kind: IssueComposerTriageKind,
    state: RepoIssuesSheetState,
    selectedLabels: Set<String>,
    selectedAssignees: Set<String>,
    selectedMilestoneNumber: Int?,
    onToggleLabel: (String) -> Unit,
    onToggleAssignee: (String) -> Unit,
    onSelectMilestone: (Int?) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState =
        rememberBottomSheetState(
            SheetValue.Hidden,
            setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    val isLoading =
        when (kind) {
            IssueComposerTriageKind.LABELS -> state.isLoadingLabels
            IssueComposerTriageKind.ASSIGNEES -> state.isLoadingAssignees
            IssueComposerTriageKind.MILESTONE -> state.isLoadingMilestones
        }
    val error: GitHubError? =
        when (kind) {
            IssueComposerTriageKind.LABELS -> state.labelsError
            IssueComposerTriageKind.ASSIGNEES -> state.assigneesError
            IssueComposerTriageKind.MILESTONE -> state.milestonesError
        }

    LitHubModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = kind.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Button(
                    onClick = onDismiss,
                    shape = LitHubControlShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text("Done", style = MaterialTheme.typography.labelLarge)
                }
            }

            when {
                isLoading -> {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                }
                error != null -> {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = error.asString(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = LitHubTheme.extendedColors.coral,
                        )
                        TextButton(onClick = onRetry) {
                            Text(stringResource(R.string.repo_action_retry))
                        }
                    }
                }
                else -> {
                    TriagePickerListContent(
                        kind = kind,
                        availableLabels = state.availableLabels,
                        selectedLabels = selectedLabels,
                        availableAssignees = state.availableAssignees,
                        selectedAssignees = selectedAssignees,
                        availableMilestones = state.availableMilestones,
                        selectedMilestoneNumber = selectedMilestoneNumber,
                        onToggleLabel = onToggleLabel,
                        onToggleAssignee = onToggleAssignee,
                        onSelectMilestone = onSelectMilestone,
                    )
                }
            }
        }
    }
}

@Composable
private fun TriagePickerListContent(
    kind: IssueComposerTriageKind,
    availableLabels: List<RepoLabel>,
    selectedLabels: Set<String>,
    availableAssignees: List<SimpleUser>,
    selectedAssignees: Set<String>,
    availableMilestones: List<RepoMilestone>,
    selectedMilestoneNumber: Int?,
    onToggleLabel: (String) -> Unit,
    onToggleAssignee: (String) -> Unit,
    onSelectMilestone: (Int?) -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    LazyColumn(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp),
    ) {
        when (kind) {
            IssueComposerTriageKind.LABELS -> {
                if (availableLabels.isEmpty()) {
                    item(key = "empty-labels") {
                        TriageEmptyRow("No labels found in this repository.")
                    }
                } else {
                    items(items = availableLabels, key = { it.name }) { label ->
                        val isSelected = label.name in selectedLabels
                        val dotColor =
                            remember(label.colorHex, extended.textTertiary) {
                                parseGitHubHexColor(label.colorHex, extended.textTertiary)
                            }
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleLabel(label.name) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(dotColor),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = label.name,
                                    style =
                                        MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Medium,
                                        ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (label.description.isNotBlank()) {
                                    Text(
                                        text = label.description,
                                        style = LitHubMetaTextStyle,
                                        color = extended.textTertiary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = LitHubIcons.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                    }
                }
            }
            IssueComposerTriageKind.ASSIGNEES -> {
                if (availableAssignees.isEmpty()) {
                    item(key = "empty-assignees") {
                        TriageEmptyRow("No assignable users found.")
                    }
                } else {
                    items(items = availableAssignees, key = { it.login }) { user ->
                        val isSelected = user.login in selectedAssignees
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleAssignee(user.login) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            LitHubAvatar(
                                avatarUrl = user.avatarUrl.ifBlank { null },
                                fallbackName = user.login,
                                size = 28.dp,
                            )
                            Text(
                                text = user.login,
                                style =
                                    MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                    ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = LitHubIcons.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                    }
                }
            }
            IssueComposerTriageKind.MILESTONE -> {
                item(key = "clear-milestone") {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { onSelectMilestone(null) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "No milestone",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        if (selectedMilestoneNumber == null) {
                            Icon(
                                imageVector = LitHubIcons.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                }
                if (availableMilestones.isEmpty()) {
                    item(key = "empty-milestones") {
                        TriageEmptyRow("No open milestones in this repository.")
                    }
                } else {
                    items(items = availableMilestones, key = { it.number }) { milestone ->
                        val isSelected = milestone.number == selectedMilestoneNumber
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectMilestone(milestone.number) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = milestone.title,
                                    style =
                                        MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Medium,
                                        ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${milestone.openIssues} open · ${milestone.closedIssues} closed",
                                    style = LitHubMetaTextStyle,
                                    color = extended.textTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = LitHubIcons.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun TriageEmptyRow(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = LitHubTheme.extendedColors.textTertiary,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
    )
}
