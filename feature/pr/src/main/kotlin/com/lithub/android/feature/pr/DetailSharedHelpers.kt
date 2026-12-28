package com.lithub.android.feature.pr

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.data.ComposerAutocompleteUiState
import com.lithub.android.core.designsystem.component.ClipboardCopyRequest
import com.lithub.android.core.designsystem.component.ClipboardFeedbackHost
import com.lithub.android.core.designsystem.component.ClipboardFeedbackMessages
import com.lithub.android.core.designsystem.component.ComposerTriggerToken
import com.lithub.android.core.designsystem.component.LitHubBackHandler
import com.lithub.android.core.designsystem.component.LitHubCommentComposerBar
import com.lithub.android.core.designsystem.component.LitHubCommentSectionHeader
import com.lithub.android.core.designsystem.component.LitHubHaptics
import com.lithub.android.core.designsystem.component.LitHubMarkdown
import com.lithub.android.core.designsystem.component.LitHubMarkdownComposer
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubPredictiveBackContainer
import com.lithub.android.core.designsystem.component.LitHubUnsavedDraftGuardState
import com.lithub.android.core.designsystem.component.SyncZenChromeAtTop
import com.lithub.android.core.designsystem.component.ZenScrollChromeState
import com.lithub.android.core.designsystem.component.copyTextWithFeedback
import com.lithub.android.core.designsystem.component.rememberLitHubHaptics
import com.lithub.android.core.designsystem.component.rememberLitHubUnsavedDraftGuard
import com.lithub.android.core.designsystem.component.rememberZenScrollChromeState
import com.lithub.android.core.designsystem.component.resolve
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.LocalGitHubWebBaseUrl
import com.lithub.android.core.model.ComposerSuggestion
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubUrlBuilder
import com.lithub.android.core.model.SavedReply
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import com.lithub.android.core.designsystem.R as DesignSystemR

@Immutable
internal data class DetailThreadUrls(
    val baseRawImageUrl: String?,
    val baseWebUrl: String?,
    val pageWebUrl: String?,
    val fallbackPageWebUrl: String,
    val defaultBlobBaseUrl: String?,
)

internal fun buildDetailThreadUrls(
    repoFullName: String,
    number: Int,
    entityPathSegment: String,
    webBaseUrl: String,
): DetailThreadUrls {
    val parts = repoFullName.split('/', limit = 2)
    val owner = parts.getOrNull(0)?.trim().orEmpty()
    val repo = parts.getOrNull(1)?.trim().orEmpty()
    val hasValidRepo = parts.size == 2 && owner.isNotEmpty() && repo.isNotEmpty()
    val normalizedWebBase = GitHubUrlBuilder.normalizeWebBaseUrl(webBaseUrl)
    val pageWebUrl = if (hasValidRepo) "$normalizedWebBase/$owner/$repo/$entityPathSegment/$number" else null
    return DetailThreadUrls(
        baseRawImageUrl =
            if (hasValidRepo) GitHubUrlBuilder.rawBaseUrl(owner, repo, "HEAD", webBaseUrl = webBaseUrl) else null,
        baseWebUrl =
            if (hasValidRepo) GitHubUrlBuilder.blobBaseUrl(owner, repo, "HEAD", webBaseUrl = webBaseUrl) else null,
        pageWebUrl = pageWebUrl,
        fallbackPageWebUrl = pageWebUrl ?: "$normalizedWebBase/$repoFullName/$entityPathSegment/$number",
        defaultBlobBaseUrl = GitHubUrlBuilder.blobBaseUrlOrNull(repoFullName),
    )
}

@Composable
internal fun rememberDetailThreadUrls(
    repoFullName: String,
    number: Int,
    entityPathSegment: String,
    webBaseUrl: String = LocalGitHubWebBaseUrl.current,
): DetailThreadUrls =
    remember(repoFullName, number, entityPathSegment, webBaseUrl) {
        buildDetailThreadUrls(repoFullName, number, entityPathSegment, webBaseUrl)
    }

@Immutable
internal data class DetailComposerLinkHandlers(
    val baseWebUrl: String? = null,
    val onOpenUrl: ((String) -> Unit)? = null,
    val onUserClick: ((String) -> Unit)? = null,
)

@Immutable
internal data class DetailComposerExtras(
    val savedReplies: List<SavedReply> = emptyList(),
    val onOpenSavedRepliesSettings: (() -> Unit)? = null,
    val autocomplete: ComposerAutocompleteUiState = ComposerAutocompleteUiState(),
    val onTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
    val links: DetailComposerLinkHandlers = DetailComposerLinkHandlers(),
)

internal class DetailChromeFeedback(
    val snackbarHostState: SnackbarHostState,
    val haptics: LitHubHaptics,
    val context: Context,
    val coroutineScope: CoroutineScope,
    val copiedValueFormat: String,
    val copyFailedMessage: String,
)

internal class DetailChromeVisibility(
    val explicitImmersiveActive: Boolean,
    val hideTopChrome: Boolean,
    val hideBottomChrome: Boolean,
)

internal class DetailChromeStates(
    val explicitImmersiveState: MutableState<Boolean>,
    val commentFullscreenState: MutableState<Boolean>,
    val timelineEventsExpandedState: MutableState<Boolean>,
    val hasScrolledToTargetCommentState: MutableState<Boolean>,
    val highlightedCommentIdState: MutableState<Long?>,
    val visibility: DetailChromeVisibility,
)

@Stable
internal class DetailScreenChromeState(
    val commentFocusRequester: FocusRequester,
    val listState: LazyListState,
    val scrollChromeState: ZenScrollChromeState,
    val commentDraftGuard: LitHubUnsavedDraftGuardState,
    private val feedback: DetailChromeFeedback,
    private val states: DetailChromeStates,
) {
    val snackbarHostState: SnackbarHostState get() = feedback.snackbarHostState
    val haptics: LitHubHaptics get() = feedback.haptics
    val explicitImmersiveActive: Boolean get() = states.visibility.explicitImmersiveActive
    val hideTopChrome: Boolean get() = states.visibility.hideTopChrome
    val hideBottomChrome: Boolean get() = states.visibility.hideBottomChrome

    var isExplicitImmersive: Boolean by states.explicitImmersiveState
    var isCommentFullscreen: Boolean by states.commentFullscreenState
    var timelineEventsExpanded: Boolean by states.timelineEventsExpandedState
    var hasScrolledToTargetComment: Boolean by states.hasScrolledToTargetCommentState
    var highlightedCommentId: Long? by states.highlightedCommentIdState

    fun copyToClipboard(
        label: String,
        text: String,
        feedbackMessage: String,
    ) {
        copyTextWithFeedback(
            context = feedback.context,
            request = ClipboardCopyRequest(label = label, text = text),
            messages = ClipboardFeedbackMessages(copied = feedbackMessage, failed = feedback.copyFailedMessage),
            feedbackHost = ClipboardFeedbackHost(feedback.coroutineScope, feedback.snackbarHostState, feedback.haptics),
        )
    }

    fun copyUrl(
        label: String,
        url: String,
    ) {
        copyToClipboard(label, url, String.format(feedback.copiedValueFormat, url))
    }
}

@Composable
internal fun rememberDetailScreenChromeState(
    repoFullName: String,
    entityNumber: Int,
    targetCommentId: Long?,
    hasCommentDraft: Boolean,
    isPostingComment: Boolean,
    onClearCommentDraft: () -> Unit,
    onBack: () -> Unit,
): DetailScreenChromeState {
    val zenMode = LitHubTheme.zenMode
    val feedback = rememberDetailChromeFeedback()
    val commentFocusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val explicitImmersiveState = rememberSaveable(repoFullName, entityNumber) { mutableStateOf(false) }
    val commentFullscreenState = rememberSaveable(repoFullName, entityNumber) { mutableStateOf(false) }
    val timelineEventsExpandedState = rememberSaveable(repoFullName, entityNumber) { mutableStateOf(false) }
    val hasScrolledToTargetCommentState =
        rememberSaveable(repoFullName, entityNumber, targetCommentId) { mutableStateOf(false) }
    val highlightedCommentIdState =
        remember(repoFullName, entityNumber, targetCommentId) { mutableStateOf<Long?>(null) }
    val scrollChromeState = rememberZenScrollChromeState(enabled = zenMode.isImmersiveReadingActive)
    SyncZenChromeAtTop(listState = listState, chromeState = scrollChromeState)

    val visibility =
        rememberDetailChromeVisibility(
            isImmersiveReadingActive = zenMode.isImmersiveReadingActive,
            isExplicitImmersive = explicitImmersiveState.value,
            hasCommentDraft = hasCommentDraft,
            listState = listState,
            scrollChromeState = scrollChromeState,
        )

    LaunchedEffect(zenMode.isImmersiveReadingActive) {
        if (!zenMode.isImmersiveReadingActive) {
            explicitImmersiveState.value = false
            scrollChromeState.show()
        }
    }

    val commentDraftGuard =
        rememberLitHubUnsavedDraftGuard(
            hasUnsavedChanges = hasCommentDraft,
            isSubmitting = isPostingComment,
            onConfirmExit = {
                onClearCommentDraft()
                onBack()
            },
            interceptSystemBack = !visibility.explicitImmersiveActive,
        )

    LitHubBackHandler(
        enabled = visibility.explicitImmersiveActive,
        onBack = { explicitImmersiveState.value = false },
    )

    return DetailScreenChromeState(
        commentFocusRequester = commentFocusRequester,
        listState = listState,
        scrollChromeState = scrollChromeState,
        commentDraftGuard = commentDraftGuard,
        feedback = feedback,
        states =
            DetailChromeStates(
                explicitImmersiveState = explicitImmersiveState,
                commentFullscreenState = commentFullscreenState,
                timelineEventsExpandedState = timelineEventsExpandedState,
                hasScrolledToTargetCommentState = hasScrolledToTargetCommentState,
                highlightedCommentIdState = highlightedCommentIdState,
                visibility = visibility,
            ),
    )
}

@Composable
private fun rememberDetailChromeFeedback(): DetailChromeFeedback =
    DetailChromeFeedback(
        snackbarHostState = remember { SnackbarHostState() },
        haptics = rememberLitHubHaptics(),
        context = LocalContext.current,
        coroutineScope = rememberCoroutineScope(),
        copiedValueFormat = stringResource(DesignSystemR.string.designsystem_clipboard_copied_value),
        copyFailedMessage = stringResource(DesignSystemR.string.designsystem_clipboard_copy_failed),
    )

@Composable
private fun rememberDetailChromeVisibility(
    isImmersiveReadingActive: Boolean,
    isExplicitImmersive: Boolean,
    hasCommentDraft: Boolean,
    listState: LazyListState,
    scrollChromeState: ZenScrollChromeState,
): DetailChromeVisibility {
    val isAtBottom by remember(listState) { derivedStateOf { !listState.canScrollForward } }
    return DetailChromeVisibility(
        explicitImmersiveActive = isImmersiveReadingActive && isExplicitImmersive,
        hideTopChrome = isImmersiveReadingActive && (isExplicitImmersive || !scrollChromeState.isChromeVisible),
        hideBottomChrome =
            isImmersiveReadingActive &&
                !hasCommentDraft &&
                (isExplicitImmersive || (!scrollChromeState.isChromeVisible && !isAtBottom)),
    )
}

@Composable
internal fun <T> DetailScreenChromeEffects(
    chrome: DetailScreenChromeState,
    commentFocusRequestId: Int,
    snackbar: DetailSnackbarState<T>?,
    snackbarError: GitHubError?,
    onClearSnackbar: (Long?) -> Unit,
    onPerformSnackbarUndo: (T) -> Unit,
) {
    val context = LocalContext.current
    LaunchedEffect(commentFocusRequestId) {
        if (commentFocusRequestId > 0) {
            runCatching { chrome.commentFocusRequester.requestFocus() }.fold(onSuccess = {}, onFailure = {})
        }
    }

    LaunchedEffect(snackbar, snackbarError) {
        val message = snackbarError?.resolve(context) ?: snackbar?.message?.resolve(context) ?: return@LaunchedEffect
        val actionLabel = if (snackbarError == null) snackbar?.actionLabel?.resolve(context) else null
        val undoAction = if (snackbarError == null) snackbar?.undoAction else null
        val result =
            chrome.snackbarHostState.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                duration = if (actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
        onClearSnackbar(snackbar?.id)
        if (result == SnackbarResult.ActionPerformed && undoAction != null) {
            onPerformSnackbarUndo(undoAction)
        }
    }
}

@Composable
internal fun DetailCommentFullscreenComposerOverlay(
    commentDraft: StateFlow<String>,
    subtitle: String,
    isPosting: Boolean,
    cursorToStartRequestId: Int,
    onDraftChange: (String) -> Unit,
    onCollapse: () -> Unit,
    onSend: () -> Unit,
    composerExtras: DetailComposerExtras = DetailComposerExtras(),
) {
    LitHubPredictiveBackContainer(
        enabled = true,
        onBack = { if (!isPosting) onCollapse() },
        modifier = Modifier.fillMaxSize(),
    ) {
        val draft by commentDraft.collectAsStateWithLifecycle()
        CommentFullscreenComposer(
            subtitle = subtitle,
            draft = draft,
            isPosting = isPosting,
            cursorToStartRequestId = cursorToStartRequestId,
            onDraftChange = onDraftChange,
            onCollapse = onCollapse,
            onSend = onSend,
            savedReplies = composerExtras.savedReplies,
            onOpenSavedRepliesSettings = composerExtras.onOpenSavedRepliesSettings,
            suggestions = composerExtras.autocomplete.suggestions,
            isLoadingSuggestions = composerExtras.autocomplete.isLoading,
            onTriggerChanged = composerExtras.onTriggerChanged,
            baseWebUrl = composerExtras.links.baseWebUrl,
            onOpenUrl = composerExtras.links.onOpenUrl,
            onUserClick = composerExtras.links.onUserClick,
        )
    }
}

@Composable
internal fun DetailFloatingCommentComposerBar(
    draft: String,
    isPosting: Boolean,
    focusRequester: FocusRequester,
    cursorToStartRequestId: Int,
    onDraftChange: (String) -> Unit,
    onExpand: () -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
    savedReplies: List<SavedReply> = emptyList(),
    onOpenSavedRepliesSettings: (() -> Unit)? = null,
    suggestions: List<ComposerSuggestion> = emptyList(),
    isLoadingSuggestions: Boolean = false,
    onTriggerChanged: ((ComposerTriggerToken?) -> Unit)? = null,
    baseWebUrl: String? = null,
    onOpenUrl: ((String) -> Unit)? = null,
    onUserClick: ((String) -> Unit)? = null,
    contextBanner: (@Composable () -> Unit)? = null,
) {
    LitHubCommentComposerBar(
        draft = draft,
        onDraftChange = onDraftChange,
        onSubmit = onSend,
        placeholder = stringResource(R.string.pr_comment_placeholder),
        isPosting = isPosting,
        focusRequester = focusRequester,
        docked = true,
        applyBottomInsets = true,
        maxLines = 15,
        submitContentDescription = stringResource(DesignSystemR.string.designsystem_comments_send_cd),
        surfaceColor = LitHubTheme.extendedColors.codeWell,
        cursorToStartRequestId = cursorToStartRequestId,
        baseWebUrl = baseWebUrl,
        previewContent = {
            LitHubMarkdown(
                markdown = draft,
                baseWebUrl = baseWebUrl,
                onLinkClick = onOpenUrl,
                onUserClick = onUserClick,
            )
        },
        onExpand = onExpand,
        savedReplies = savedReplies,
        showSavedRepliesAction = true,
        onOpenSavedRepliesSettings = onOpenSavedRepliesSettings,
        suggestions = suggestions,
        isLoadingSuggestions = isLoadingSuggestions,
        onTriggerChanged = onTriggerChanged,
        onLinkClick = onOpenUrl,
        onUserClick = onUserClick,
        contextBanner = contextBanner,
        modifier = modifier,
    )
}

@Composable
internal fun DetailEditEntityBottomSheet(
    @StringRes titleRes: Int,
    titleDraftFlow: StateFlow<String>,
    bodyDraftFlow: StateFlow<String>,
    hasUnsavedChangesFlow: StateFlow<Boolean>,
    isSaving: Boolean,
    showDiscardDialog: Boolean,
    onTitleChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onKeepEditing: () -> Unit,
    onConfirmDiscard: () -> Unit,
    onSave: () -> Unit,
    composerExtras: DetailComposerExtras = DetailComposerExtras(),
) {
    val titleDraft by titleDraftFlow.collectAsStateWithLifecycle()
    val bodyDraft by bodyDraftFlow.collectAsStateWithLifecycle()
    val hasUnsavedChanges by hasUnsavedChangesFlow.collectAsStateWithLifecycle()
    DetailEditSheetScaffold(
        title = stringResource(titleRes),
        isSaving = isSaving,
        canSave = titleDraft.isNotBlank(),
        contentHorizontalPadding = 0.dp,
        hasUnsavedChanges = hasUnsavedChanges,
        showDiscardDialog = showDiscardDialog,
        onDismiss = onDismiss,
        onKeepEditing = onKeepEditing,
        onConfirmDiscard = onConfirmDiscard,
        onSave = onSave,
    ) {
        LitHubOutlinedTextField(
            value = titleDraft,
            onValueChange = onTitleChange,
            label = { Text(stringResource(R.string.pr_field_title)) },
            singleLine = true,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
        )

        LitHubMarkdownComposer(
            text = bodyDraft,
            onTextChange = onBodyChange,
            placeholder = stringResource(R.string.pr_field_description_md),
            enabled = !isSaving,
            minEditorHeight = 200.dp,
            savedReplies = composerExtras.savedReplies,
            showSavedRepliesAction = true,
            onOpenSavedRepliesSettings = composerExtras.onOpenSavedRepliesSettings,
            suggestions = composerExtras.autocomplete.suggestions,
            isLoadingSuggestions = composerExtras.autocomplete.isLoading,
            onTriggerChanged = composerExtras.onTriggerChanged,
            horizontalContentPadding = 20.dp,
            baseWebUrl = composerExtras.links.baseWebUrl,
            onLinkClick = composerExtras.links.onOpenUrl,
            onUserClick = composerExtras.links.onUserClick,
        )
    }
}

internal fun LazyListScope.detailDiscussionSectionHeader(
    key: String,
    timelinePartition: DetailTimelinePartition,
    contentType: Any? = null,
) {
    item(key = key, contentType = contentType) {
        val commentCount = timelinePartition.totalCommentCount
        val showActivityOnly = commentCount == 0 && timelinePartition.displayEvents.isNotEmpty()
        LitHubCommentSectionHeader(
            title =
                stringResource(
                    if (showActivityOnly) {
                        R.string.pr_section_activity
                    } else {
                        R.string.pr_section_discussion
                    },
                ),
            count = if (showActivityOnly) timelinePartition.displayEvents.size else commentCount,
            modifier =
                Modifier.padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 18.dp,
                    bottom = 10.dp,
                ),
        )
    }
}
