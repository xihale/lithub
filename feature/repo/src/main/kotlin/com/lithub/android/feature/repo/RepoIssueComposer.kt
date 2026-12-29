package com.lithub.android.feature.repo

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lithub.android.core.designsystem.component.ComposerTriggerToken
import com.lithub.android.core.designsystem.component.LitHubComposerScaffold
import com.lithub.android.core.designsystem.component.LitHubDestructiveConfirmDialog
import com.lithub.android.core.designsystem.component.LitHubDropdownMenu
import com.lithub.android.core.designsystem.component.LitHubDropdownMenuItem
import com.lithub.android.core.designsystem.component.LitHubErrorState
import com.lithub.android.core.designsystem.component.LitHubFullScreenSheetScaffold
import com.lithub.android.core.designsystem.component.LitHubHairlineDivider
import com.lithub.android.core.designsystem.component.LitHubLabelChip
import com.lithub.android.core.designsystem.component.LitHubLiveRegionText
import com.lithub.android.core.designsystem.component.LitHubMarkdown
import com.lithub.android.core.designsystem.component.LitHubMarkdownComposer
import com.lithub.android.core.designsystem.component.LitHubMinTouchTargetSize
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubSegmentedControl
import com.lithub.android.core.designsystem.component.LitHubTouchTarget
import com.lithub.android.core.designsystem.component.LitHubTriagePickerContent
import com.lithub.android.core.designsystem.component.LitHubTriagePickerSheet
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.rememberSyncedTextFieldState
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalReducedMotion
import com.lithub.android.core.designsystem.theme.scrollToRespectingMotion
import com.lithub.android.core.model.ComposerSuggestion
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.IssueContactLink
import com.lithub.android.core.model.IssueFormElement
import com.lithub.android.core.model.IssueFormValues
import com.lithub.android.core.model.IssueTemplate
import com.lithub.android.core.model.IssueTemplateConfig
import com.lithub.android.core.model.IssueTemplateMalformedReason
import com.lithub.android.core.model.IssueTemplateParser
import com.lithub.android.core.model.RepoLabel
import com.lithub.android.core.model.RepoMilestone
import com.lithub.android.core.model.SavedReply
import com.lithub.android.core.designsystem.R as DesignSystemR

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

@Composable
internal fun NewIssueComposerFlow(
    repoFullName: String,
    state: RepoIssuesSheetState,
    canTriageIssues: Boolean,
    onLoadTriageOptions: (IssueComposerTriageKind, Boolean) -> Unit,
    onRetryTemplates: () -> Unit = {},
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
    savedReplies: List<SavedReply> = emptyList(),
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    composerSuggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingComposerSuggestions: Boolean = false,
    onComposerTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val haptics = rememberLitHubHaptics()
    val baseWebUrl = remember(repoFullName) { GitHubUrlBuilder.blobBaseUrlOrNull(repoFullName) }
    val hasChooserOptions = state.issueTemplates.isNotEmpty() || state.issueTemplateConfig.contactLinks.isNotEmpty()
    val hasRequestedTemplate = !state.composerInitialTemplate.isNullOrBlank()
    val hasInitialPrefill =
        !state.composerInitialTitle.isNullOrBlank() ||
            !state.composerInitialBody.isNullOrBlank() ||
            state.composerInitialLabels.isNotEmpty() ||
            state.composerInitialAssignees.isNotEmpty() ||
            !state.composerInitialMilestone.isNullOrBlank()
    val startInChooser =
        state.hasLoadedTemplates &&
            hasChooserOptions &&
            !hasRequestedTemplate &&
            (state.composerPreferChooser || !hasInitialPrefill)

    var modeKey by rememberSaveable {
        mutableStateOf(
            if (startInChooser) {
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
        mutableStateOf(
            startInChooser ||
                (!hasRequestedTemplate && hasInitialPrefill && !state.composerPreferChooser),
        )
    }
    var hasResolvedInitialTemplate by rememberSaveable {
        mutableStateOf(!hasRequestedTemplate)
    }

    var title by rememberSaveable { mutableStateOf(state.composerInitialTitle.orEmpty()) }
    val bodyState = rememberTextFieldState(initialText = state.composerInitialBody.orEmpty())
    var formValues by rememberSaveable(stateSaver = IssueFormValuesSaver) { mutableStateOf(IssueFormValues()) }
    var validationErrors by rememberSaveable(stateSaver = StringSetSaver) { mutableStateOf<Set<String>>(emptySet()) }
    var validationAttempt by remember { mutableIntStateOf(0) }
    var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Write, 1 = Preview

    var matchedTemplateLabels by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf<Set<String>>(emptySet())
    }
    var matchedTemplateAssignees by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf<Set<String>>(emptySet())
    }
    var baselineTitle by rememberSaveable { mutableStateOf(state.composerInitialTitle.orEmpty()) }
    var baselineBody by rememberSaveable { mutableStateOf(state.composerInitialBody.orEmpty()) }
    var baselineLabels by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf(if (canTriageIssues) state.composerInitialLabels.toSet() else emptySet())
    }
    var baselineAssignees by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf(if (canTriageIssues) state.composerInitialAssignees.toSet() else emptySet())
    }
    var baselineMilestoneNumber by rememberSaveable { mutableStateOf<Int?>(null) }

    var selectedLabels by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf(if (canTriageIssues) state.composerInitialLabels.toSet() else emptySet())
    }
    var hasAppliedInitialLabels by rememberSaveable {
        mutableStateOf(canTriageIssues || state.composerInitialLabels.isEmpty())
    }
    var selectedAssignees by rememberSaveable(stateSaver = StringSetSaver) {
        mutableStateOf(if (canTriageIssues) state.composerInitialAssignees.toSet() else emptySet())
    }
    var hasAppliedInitialAssignees by rememberSaveable {
        mutableStateOf(canTriageIssues || state.composerInitialAssignees.isEmpty())
    }
    var selectedMilestoneNumber by rememberSaveable { mutableStateOf<Int?>(null) }
    var hasAppliedInitialMilestone by rememberSaveable {
        mutableStateOf(state.composerInitialMilestone.isNullOrBlank())
    }
    var hasUserEditedText by rememberSaveable { mutableStateOf(false) }
    var hasUserEditedLabels by rememberSaveable { mutableStateOf(false) }
    var hasUserEditedAssignees by rememberSaveable { mutableStateOf(false) }
    var hasUserEditedMilestone by rememberSaveable { mutableStateOf(false) }
    var activeTriagePicker by remember { mutableStateOf<IssueComposerTriageKind?>(null) }
    var pendingSelection by remember { mutableStateOf<PendingTemplateSelection?>(null) }

    val hasNonEmptyDraft =
        title.isNotBlank() ||
            bodyState.text.isNotBlank() ||
            formValues.textValues.values.any { it.isNotBlank() }

    LaunchedEffect(canTriageIssues, state.composerInitialMilestone) {
        if (canTriageIssues) {
            if (!hasAppliedInitialLabels && !hasUserEditedLabels) {
                hasAppliedInitialLabels = true
                val combinedLabels = matchedTemplateLabels + state.composerInitialLabels
                if (selectedLabels.isEmpty() && combinedLabels.isNotEmpty()) {
                    selectedLabels = combinedLabels
                    baselineLabels = combinedLabels
                }
            }
            if (!hasAppliedInitialAssignees && !hasUserEditedAssignees) {
                hasAppliedInitialAssignees = true
                val combinedAssignees = matchedTemplateAssignees + state.composerInitialAssignees
                if (selectedAssignees.isEmpty() && combinedAssignees.isNotEmpty()) {
                    selectedAssignees = combinedAssignees
                    baselineAssignees = combinedAssignees
                }
            }
            val needsInitialMilestone =
                !state.composerInitialMilestone.isNullOrBlank() && !hasAppliedInitialMilestone
            if (needsInitialMilestone && state.availableMilestones.isEmpty() && !state.isLoadingMilestones) {
                onLoadTriageOptions(IssueComposerTriageKind.MILESTONE, false)
            }
        }
    }

    LaunchedEffect(canTriageIssues, state.availableMilestones, state.composerInitialMilestone) {
        if (!canTriageIssues || hasAppliedInitialMilestone || hasUserEditedMilestone) {
            return@LaunchedEffect
        }
        if (state.availableMilestones.isNotEmpty()) {
            val resolved =
                resolveInitialMilestoneNumber(
                    availableMilestones = state.availableMilestones,
                    requestedMilestone = state.composerInitialMilestone,
                )
            hasAppliedInitialMilestone = true
            if (resolved != null && selectedMilestoneNumber == null) {
                selectedMilestoneNumber = resolved
                baselineMilestoneNumber = resolved
            }
        }
    }

    LaunchedEffect(state.hasLoadedTemplates, state.issueTemplates, hasChooserOptions) {
        if (!state.hasLoadedTemplates) return@LaunchedEffect
        if (hasRequestedTemplate && !hasResolvedInitialTemplate) {
            hasResolvedInitialTemplate = true
            hasAutoOpenedChooser = true
            val userEditedBody = bodyState.text.toString() != state.composerInitialBody.orEmpty()
            if (!hasUserEditedText && !userEditedBody) {
                val matched =
                    matchIssueTemplate(
                        templates = state.issueTemplates,
                        requestedTemplate = state.composerInitialTemplate,
                    )
                if (matched != null) {
                    val resolved =
                        resolveTemplatePrefill(
                            template = matched,
                            initialPrefill =
                                IssueComposerInitialPrefill(
                                    title = state.composerInitialTitle,
                                    body = state.composerInitialBody,
                                    labels = state.composerInitialLabels,
                                    assignees = state.composerInitialAssignees,
                                ),
                            canTriageIssues = canTriageIssues,
                        )
                    matchedTemplateLabels = resolved.templateLabels
                    matchedTemplateAssignees = resolved.templateAssignees
                    title = resolved.title
                    baselineTitle = resolved.title
                    if (resolved.body.isEmpty()) {
                        bodyState.clearText()
                    } else {
                        bodyState.setTextAndPlaceCursorAtEnd(resolved.body)
                    }
                    baselineBody = resolved.body
                    formValues = resolved.formValues
                    if (canTriageIssues) {
                        hasAppliedInitialLabels = true
                        hasAppliedInitialAssignees = true
                        if (!hasUserEditedLabels) {
                            selectedLabels = resolved.labels
                            baselineLabels = resolved.labels
                        }
                        if (!hasUserEditedAssignees) {
                            selectedAssignees = resolved.assignees
                            baselineAssignees = resolved.assignees
                        }
                    } else {
                        if (resolved.templateLabels.isNotEmpty()) {
                            hasAppliedInitialLabels = false
                        }
                        if (resolved.templateAssignees.isNotEmpty()) {
                            hasAppliedInitialAssignees = false
                        }
                    }
                    modeKey = resolved.modeKey
                } else {
                    val hasNoInitialText =
                        state.composerInitialTitle.isNullOrBlank() && state.composerInitialBody.isNullOrBlank()
                    val isEditorEmpty = title.isBlank() && bodyState.text.isBlank()
                    if (hasChooserOptions && hasNoInitialText && isEditorEmpty) {
                        modeKey = ISSUE_COMPOSER_MODE_CHOOSER
                    }
                }
            }
        } else if (hasChooserOptions && !hasAutoOpenedChooser) {
            hasAutoOpenedChooser = true
            if (mode == IssueComposerMode.Markdown && title.isBlank() && bodyState.text.isBlank()) {
                modeKey = ISSUE_COMPOSER_MODE_CHOOSER
            }
        }
    }

    val applySelection: (PendingTemplateSelection) -> Unit = { selection ->
        activeTab = 0
        validationErrors = emptySet()
        validationAttempt = 0
        hasAppliedInitialLabels = true
        hasAppliedInitialAssignees = true
        hasResolvedInitialTemplate = true
        hasAutoOpenedChooser = true
        when (selection) {
            PendingTemplateSelection.Blank -> {
                title = ""
                bodyState.clearText()
                formValues = IssueFormValues()
                selectedLabels = emptySet()
                selectedAssignees = emptySet()
                selectedMilestoneNumber = null
                hasAppliedInitialMilestone = true
                baselineTitle = ""
                baselineBody = ""
                baselineLabels = emptySet()
                baselineAssignees = emptySet()
                baselineMilestoneNumber = null
                modeKey = ISSUE_COMPOSER_MODE_MARKDOWN
            }
            is PendingTemplateSelection.Markdown -> {
                title = selection.template.title
                bodyState.setTextAndPlaceCursorAtEnd(selection.template.body)
                formValues = IssueFormValues()
                baselineTitle = selection.template.title
                baselineBody = selection.template.body
                if (canTriageIssues) {
                    val templateLabels = selection.template.labels.toSet()
                    val templateAssignees = selection.template.assignees.toSet()
                    selectedLabels = templateLabels
                    selectedAssignees = templateAssignees
                    baselineLabels = templateLabels
                    baselineAssignees = templateAssignees
                }
                modeKey = ISSUE_COMPOSER_MODE_MARKDOWN
            }
            is PendingTemplateSelection.YamlForm -> {
                title = selection.template.title
                bodyState.clearText()
                formValues = IssueTemplateParser.initialFormValues(selection.template.elements)
                baselineTitle = selection.template.title
                baselineBody = ""
                if (canTriageIssues) {
                    val templateLabels = selection.template.labels.toSet()
                    val templateAssignees = selection.template.assignees.toSet()
                    selectedLabels = templateLabels
                    selectedAssignees = templateAssignees
                    baselineLabels = templateLabels
                    baselineAssignees = templateAssignees
                }
                modeKey = "$ISSUE_COMPOSER_MODE_YAML_PREFIX${selection.template.id}"
            }
            is PendingTemplateSelection.RawMalformed -> {
                title = ""
                bodyState.setTextAndPlaceCursorAtEnd(selection.template.rawContent)
                formValues = IssueFormValues()
                baselineTitle = ""
                baselineBody = selection.template.rawContent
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
        LitHubDestructiveConfirmDialog(
            title = stringResource(R.string.repo_issue_composer_replace_draft_title),
            message = stringResource(R.string.repo_issue_composer_replace_draft_message),
            confirmLabel = stringResource(R.string.repo_issue_composer_replace_confirm),
            dismissLabel = stringResource(R.string.repo_action_cancel),
            onConfirm = {
                val next = pendingSelection
                pendingSelection = null
                if (next != null) applySelection(next)
            },
            onDismiss = { pendingSelection = null },
        )
    }

    val openPicker = activeTriagePicker
    if (openPicker != null && canTriageIssues) {
        val pickerTitle = stringResource(openPicker.titleRes)
        val isLoading =
            when (openPicker) {
                IssueComposerTriageKind.LABELS -> state.isLoadingLabels
                IssueComposerTriageKind.ASSIGNEES -> state.isLoadingAssignees
                IssueComposerTriageKind.MILESTONE -> state.isLoadingMilestones
            }
        val errorMessage: GitHubError? =
            when (openPicker) {
                IssueComposerTriageKind.LABELS -> state.labelsError
                IssueComposerTriageKind.ASSIGNEES -> state.assigneesError
                IssueComposerTriageKind.MILESTONE -> state.milestonesError
            }
        val pickerContent =
            when (openPicker) {
                IssueComposerTriageKind.LABELS ->
                    LitHubTriagePickerContent.Labels(
                        availableLabels = state.availableLabels,
                        selectedLabels = selectedLabels,
                        onToggleLabel = { name ->
                            hasUserEditedLabels = true
                            selectedLabels =
                                if (name in selectedLabels) selectedLabels - name else selectedLabels + name
                        },
                    )
                IssueComposerTriageKind.ASSIGNEES ->
                    LitHubTriagePickerContent.Users(
                        availableUsers = state.availableAssignees,
                        selectedUsers = selectedAssignees,
                        onToggleUser = { login ->
                            hasUserEditedAssignees = true
                            selectedAssignees =
                                if (login in selectedAssignees) {
                                    selectedAssignees - login
                                } else {
                                    selectedAssignees + login
                                }
                        },
                    )
                IssueComposerTriageKind.MILESTONE ->
                    LitHubTriagePickerContent.Milestones(
                        availableMilestones = state.availableMilestones,
                        selectedMilestoneNumber = selectedMilestoneNumber,
                        onSelectMilestone = { number ->
                            hasUserEditedMilestone = true
                            selectedMilestoneNumber = number
                        },
                    )
            }
        LitHubTriagePickerSheet(
            title = pickerTitle,
            primaryActionLabel = stringResource(DesignSystemR.string.designsystem_triage_action_done),
            content = pickerContent,
            isLoading = isLoading,
            errorMessage = errorMessage,
            onRetry = { onLoadTriageOptions(openPicker, true) },
            onPrimaryAction = { activeTriagePicker = null },
            onDismiss = { activeTriagePicker = null },
            primaryActionEnabled = true,
        )
    }

    if (mode == IssueComposerMode.Chooser) {
        IssueTemplateChooserContent(
            repoFullName = repoFullName,
            templates = state.issueTemplates,
            config = state.issueTemplateConfig,
            isLoadingTemplates = state.isLoadingTemplates,
            templateLoadError = state.templateLoadError,
            onRetryTemplates = onRetryTemplates,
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
    val initialYamlValues =
        remember(activeYamlForm) {
            activeYamlForm?.let { IssueTemplateParser.initialFormValues(it.elements) }
        }
    val hasUnsavedChanges =
        if (activeYamlForm != null) {
            title.trim() != baselineTitle.trim() ||
                formValues != initialYamlValues ||
                (
                    canTriageIssues &&
                        (
                            selectedLabels != baselineLabels ||
                                selectedAssignees != baselineAssignees ||
                                selectedMilestoneNumber != baselineMilestoneNumber
                        )
                )
        } else {
            title.trim() != baselineTitle.trim() ||
                bodyState.text.toString().trim() != baselineBody.trim() ||
                (
                    canTriageIssues &&
                        (
                            selectedLabels != baselineLabels ||
                                selectedAssignees != baselineAssignees ||
                                selectedMilestoneNumber != baselineMilestoneNumber
                        )
                )
        }

    val submitAction: () -> Unit = {
        if (activeYamlForm != null) {
            val missing = IssueTemplateParser.validateYamlForm(activeYamlForm.elements, formValues)
            if (missing.isNotEmpty()) {
                validationErrors = missing
                activeTab = 0
                validationAttempt += 1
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
                bodyState.text.toString(),
                if (canTriageIssues) selectedLabels.toList() else emptyList(),
                if (canTriageIssues) selectedAssignees.toList() else emptyList(),
                if (canTriageIssues) selectedMilestoneNumber else null,
            )
        }
    }

    LitHubComposerScaffold(
        title = activeYamlForm?.name ?: stringResource(R.string.repo_issue_composer_new_issue),
        subtitle = repoFullName,
        hasUnsavedChanges = hasUnsavedChanges,
        isSubmitting = state.isCreatingIssue,
        onDismiss = onCancel,
        closeContentDescription = stringResource(R.string.repo_action_close),
        actions = {
            if ((hasChooserOptions || state.templateLoadError != null) && !state.isCreatingIssue) {
                TextButton(
                    onClick = { modeKey = ISSUE_COMPOSER_MODE_CHOOSER },
                ) {
                    Text(
                        text = stringResource(R.string.repo_issue_composer_templates),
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
        topBarBanner = {
            if (state.isLoadingTemplates) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = extended.codeWell,
                )
            } else {
                LitHubHairlineDivider()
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
                        text = stringResource(R.string.repo_issue_composer_title_placeholder),
                        style =
                            MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        color = extended.textTertiary,
                    )
                }
                val titleFieldState =
                    rememberSyncedTextFieldState(
                        value = title,
                        onValueChange = { updated ->
                            if (updated != title) {
                                hasUserEditedText = true
                                title = updated
                            }
                        },
                    )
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

            if (activeYamlForm != null) {
                ComposerWritePreviewToggle(
                    selectedTab = activeTab,
                    onSelectTab = { activeTab = it },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )

                LitHubHairlineDivider()

                val previewMarkdown =
                    remember(activeYamlForm, formValues) {
                        IssueTemplateParser.serializeYamlFormToMarkdown(
                            elements = activeYamlForm.elements,
                            values = formValues,
                        )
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
                                text = stringResource(DesignSystemR.string.designsystem_composer_nothing_to_preview),
                                style = MaterialTheme.typography.bodyMedium,
                                color = extended.textTertiary,
                            )
                        } else {
                            LitHubMarkdown(
                                markdown = previewMarkdown,
                                baseWebUrl = baseWebUrl,
                                onLinkClick = onOpenUrl,
                                onUserClick = onUserClick,
                            )
                        }
                    }
                } else {
                    YamlIssueFormBody(
                        form = activeYamlForm,
                        values = formValues,
                        validationErrors = validationErrors,
                        validationAttempt = validationAttempt,
                        enabled = !state.isCreatingIssue,
                        baseWebUrl = baseWebUrl,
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
                }
            } else {
                LitHubMarkdownComposer(
                    state = bodyState,
                    placeholder = stringResource(R.string.repo_issue_composer_body_placeholder),
                    enabled = !state.isCreatingIssue,
                    minEditorHeight = 220.dp,
                    fillAvailableHeight = true,
                    focusRequester = bodyFocusRequester,
                    savedReplies = savedReplies,
                    showSavedRepliesAction = true,
                    onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
                    suggestions = composerSuggestions,
                    isLoadingSuggestions = isLoadingComposerSuggestions,
                    onTriggerChanged = onComposerTriggerChanged,
                    baseWebUrl = baseWebUrl,
                    onLinkClick = onOpenUrl,
                    onUserClick = onUserClick,
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxWidth(),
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
        options =
            listOf(
                stringResource(DesignSystemR.string.designsystem_comments_write),
                stringResource(DesignSystemR.string.designsystem_comments_preview),
            ),
        selectedIndex = selectedTab,
        onSelect = onSelectTab,
        modifier = modifier,
    )
}

@Composable
private fun IssueTemplateChooserContent(
    repoFullName: String,
    templates: List<IssueTemplate>,
    config: IssueTemplateConfig,
    isLoadingTemplates: Boolean,
    templateLoadError: GitHubError?,
    onRetryTemplates: () -> Unit,
    onSelectMarkdown: (IssueTemplate.Markdown) -> Unit,
    onSelectYamlForm: (IssueTemplate.YamlForm) -> Unit,
    onSelectMalformedRaw: (IssueTemplate.Malformed) -> Unit,
    onSelectBlank: () -> Unit,
    onOpenContactLink: (IssueContactLink) -> Unit,
    onCancel: () -> Unit,
) {
    val extended = LitHubTheme.extendedColors
    val hasValidTemplates = templates.any { it !is IssueTemplate.Malformed }

    LitHubFullScreenSheetScaffold(
        title = stringResource(R.string.repo_issue_composer_choose_template),
        subtitle = repoFullName,
        onBack = onCancel,
        navigationIcon = LitHubIcons.Close,
        navigationContentDescription = stringResource(R.string.repo_action_close),
        topBarBanner = {
            if (isLoadingTemplates) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = extended.codeWell,
                )
            } else {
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
            if (templateLoadError != null) {
                item(key = "template-load-error") {
                    LitHubErrorState(
                        error = templateLoadError,
                        retryLabel = stringResource(R.string.repo_action_retry),
                        onRetry = onRetryTemplates,
                    )
                    LitHubHairlineDivider(startIndent = 16.dp, endIndent = 16.dp)
                }
            }

            items(
                items = templates,
                key = { it.id },
            ) { template ->
                when (template) {
                    is IssueTemplate.YamlForm -> {
                        TemplateChooserRow(
                            title = template.name,
                            subtitle = template.description,
                            badge = stringResource(R.string.repo_issue_composer_badge_form),
                            onClick = { onSelectYamlForm(template) },
                        )
                    }
                    is IssueTemplate.Markdown -> {
                        TemplateChooserRow(
                            title = template.name,
                            subtitle = template.about,
                            badge = stringResource(R.string.repo_issue_composer_badge_markdown),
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
                        text = stringResource(R.string.repo_issue_composer_other_resources),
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
                                text = stringResource(R.string.repo_issue_composer_open_blank_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.repo_issue_composer_open_blank_subtitle),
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
            text = stringResource(malformedTemplateReasonRes(template.reason)),
            style = MaterialTheme.typography.bodySmall,
            color = extended.coral,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onEditRaw, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                Text(stringResource(R.string.repo_issue_composer_edit_raw_template))
            }
            TextButton(onClick = onOpenBlank, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                Text(stringResource(R.string.repo_issue_composer_open_blank_action))
            }
        }
    }
}

@StringRes
private fun malformedTemplateReasonRes(reason: IssueTemplateMalformedReason): Int =
    when (reason) {
        IssueTemplateMalformedReason.INVALID_SYNTAX -> R.string.repo_issue_composer_malformed_invalid_syntax
        IssueTemplateMalformedReason.MISSING_TOP_LEVEL_MAPPING ->
            R.string.repo_issue_composer_malformed_invalid_structure
        IssueTemplateMalformedReason.MISSING_REQUIRED_FIELDS ->
            R.string.repo_issue_composer_malformed_missing_fields
        IssueTemplateMalformedReason.UNSUPPORTED_BODY_ELEMENTS ->
            R.string.repo_issue_composer_malformed_unsupported_elements
    }

@Composable
internal fun YamlIssueFormBody(
    form: IssueTemplate.YamlForm,
    values: IssueFormValues,
    validationErrors: Set<String>,
    enabled: Boolean,
    onOpenUrl: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onValuesChange: (IssueFormValues, changedKey: String) -> Unit,
    modifier: Modifier = Modifier,
    validationAttempt: Int = 0,
    baseWebUrl: String? = null,
) {
    val extended = LitHubTheme.extendedColors
    val scrollState = rememberScrollState()
    val reducedMotion = LocalReducedMotion.current

    LaunchedEffect(validationAttempt) {
        if (validationAttempt > 0) {
            scrollState.scrollToRespectingMotion(0, reducedMotion)
        }
    }

    Column(
        modifier =
            modifier
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (validationErrors.isNotEmpty()) {
            LitHubLiveRegionText(
                text = stringResource(R.string.repo_issue_composer_required_fields_error),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = extended.coral,
            )
        }
        form.elements.forEach { element ->
            YamlFormElementItem(
                element = element,
                values = values,
                isError = element.fieldKey in validationErrors,
                enabled = enabled,
                baseWebUrl = baseWebUrl,
                onOpenUrl = onOpenUrl,
                onUserClick = onUserClick,
                onValuesChange = onValuesChange,
            )
        }
    }
}

@Composable
private fun YamlFormElementItem(
    element: IssueFormElement,
    values: IssueFormValues,
    isError: Boolean,
    enabled: Boolean,
    baseWebUrl: String?,
    onOpenUrl: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onValuesChange: (IssueFormValues, changedKey: String) -> Unit,
) {
    when (element) {
        is IssueFormElement.MarkdownText ->
            LitHubMarkdown(
                markdown = element.value,
                baseWebUrl = baseWebUrl,
                onLinkClick = onOpenUrl,
                onUserClick = onUserClick,
            )
        is IssueFormElement.Input ->
            YamlFormTextElementItem(
                fieldKey = element.fieldKey,
                label = element.label,
                description = element.description,
                placeholder = element.placeholder,
                required = element.required,
                singleLine = true,
                renderHint = null,
                values = values,
                isError = isError,
                enabled = enabled,
                onValuesChange = onValuesChange,
            )
        is IssueFormElement.Textarea ->
            YamlFormTextElementItem(
                fieldKey = element.fieldKey,
                label = element.label,
                description = element.description,
                placeholder = element.placeholder,
                required = element.required,
                singleLine = false,
                renderHint = element.render,
                values = values,
                isError = isError,
                enabled = enabled,
                onValuesChange = onValuesChange,
            )
        is IssueFormElement.Dropdown ->
            YamlFormDropdownElementItem(element, values, isError, enabled, onValuesChange)
        is IssueFormElement.Checkboxes ->
            YamlFormCheckboxesElementItem(element, values, isError, enabled, onValuesChange)
    }
}

@Composable
private fun YamlFormDropdownElementItem(
    element: IssueFormElement.Dropdown,
    values: IssueFormValues,
    isError: Boolean,
    enabled: Boolean,
    onValuesChange: (IssueFormValues, changedKey: String) -> Unit,
) {
    YamlFormDropdownField(
        element = element,
        selectedOptions = values.dropdownSelections[element.fieldKey].orEmpty(),
        isError = isError,
        enabled = enabled,
        onSelectionChange = { nextSelection ->
            onValuesChange(
                values.copy(dropdownSelections = values.dropdownSelections + (element.fieldKey to nextSelection)),
                element.fieldKey,
            )
        },
    )
}

@Composable
private fun YamlFormCheckboxesElementItem(
    element: IssueFormElement.Checkboxes,
    values: IssueFormValues,
    isError: Boolean,
    enabled: Boolean,
    onValuesChange: (IssueFormValues, changedKey: String) -> Unit,
) {
    YamlFormCheckboxesField(
        element = element,
        checkedIndices = values.checkboxSelections[element.fieldKey].orEmpty(),
        isError = isError,
        enabled = enabled,
        onToggle = { index ->
            val current = values.checkboxSelections[element.fieldKey].orEmpty()
            val next = if (index in current) current - index else current + index
            onValuesChange(
                values.copy(checkboxSelections = values.checkboxSelections + (element.fieldKey to next)),
                element.fieldKey,
            )
        },
    )
}

@Composable
private fun YamlFormTextElementItem(
    fieldKey: String,
    label: String,
    description: String,
    placeholder: String,
    required: Boolean,
    singleLine: Boolean,
    renderHint: String?,
    values: IssueFormValues,
    isError: Boolean,
    enabled: Boolean,
    onValuesChange: (IssueFormValues, changedKey: String) -> Unit,
) {
    YamlFormTextField(
        label = label,
        description = description,
        placeholder = placeholder,
        value = values.textValues[fieldKey].orEmpty(),
        required = required,
        isError = isError,
        enabled = enabled,
        singleLine = singleLine,
        renderHint = renderHint,
        onValueChange = { updated ->
            onValuesChange(
                values.copy(textValues = values.textValues + (fieldKey to updated)),
                fieldKey,
            )
        },
    )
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
            LitHubLiveRegionText(
                text = stringResource(R.string.repo_dispatch_input_required_error),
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
                        stringResource(R.string.repo_dispatch_input_clear_selection)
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
            LitHubDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                if (!element.multiple && !element.required) {
                    LitHubDropdownMenuItem(
                        text = stringResource(R.string.repo_dispatch_input_clear_selection),
                        secondary = true,
                        onClick = {
                            onSelectionChange(emptyList())
                            expanded = false
                        },
                    )
                }
                element.options.forEach { option ->
                    val isSelected = option in selectedOptions
                    LitHubDropdownMenuItem(
                        text = option,
                        selected = isSelected,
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
            LitHubLiveRegionText(
                text = stringResource(R.string.repo_issue_composer_select_option_error),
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
                        .heightIn(min = LitHubMinTouchTargetSize)
                        .toggleable(
                            value = checked,
                            enabled = enabled,
                            role = Role.Checkbox,
                            onValueChange = { nextChecked ->
                                if (nextChecked) haptics.toggleOn() else haptics.toggleOff()
                                onToggle(index)
                            },
                        ).padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = null,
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
            LitHubLiveRegionText(
                text = stringResource(R.string.repo_issue_composer_check_required_error),
                style = MaterialTheme.typography.bodySmall,
                color = extended.coral,
            )
        }
    }
}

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
                label =
                    if (selectedLabels.isEmpty()) {
                        stringResource(R.string.repo_issue_composer_labels)
                    } else {
                        stringResource(R.string.repo_issue_composer_labels_count, selectedLabels.size)
                    },
                active = selectedLabels.isNotEmpty(),
                enabled = enabled,
                onClick = { onOpenPicker(IssueComposerTriageKind.LABELS) },
            )
            TriageActionChip(
                icon = LitHubIcons.Person,
                label =
                    if (selectedAssignees.isEmpty()) {
                        stringResource(R.string.repo_issue_composer_assignees)
                    } else {
                        stringResource(R.string.repo_issue_composer_assignees_count, selectedAssignees.size)
                    },
                active = selectedAssignees.isNotEmpty(),
                enabled = enabled,
                onClick = { onOpenPicker(IssueComposerTriageKind.ASSIGNEES) },
            )
            TriageActionChip(
                icon = LitHubIcons.Schedule,
                label = selectedMilestone?.title ?: stringResource(R.string.repo_issue_composer_milestone),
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
internal fun TriageActionChip(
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

    LitHubTouchTarget(
        onClick = onClick,
        enabled = enabled,
    ) {
        Row(
            modifier =
                Modifier
                    .clip(LitHubControlShape)
                    .background(containerColor)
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
}
