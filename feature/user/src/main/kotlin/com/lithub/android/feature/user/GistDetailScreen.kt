package com.lithub.android.feature.user

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.core.designsystem.component.resolve

@Composable
fun GistDetailScreen(
    gistId: String,
    owner: String? = null,
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit = {},
    onUserClick: ((String) -> Unit)? = null,
    viewModel: GistDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(gistId, owner) {
        viewModel.load(gistId = gistId, owner = owner)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(uiState.isDeleted) {
        if (uiState.isDeleted) {
            onBack()
        }
    }

    LaunchedEffect(uiState.snackbarMessage, uiState.snackbarError) {
        val message = uiState.snackbarError?.resolve(context) ?: uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    GistDetailScreen(
        gist = uiState.gist,
        isLoading = uiState.isLoading,
        errorMessage = uiState.errorMessage,
        onRetry = viewModel::retry,
        isRefreshing = uiState.isRefreshing,
        onRefresh = viewModel::refresh,
        onOpenUrl = onOpenUrl,
        onBack = onBack,
        onUserClick = onUserClick,
        isOwnProfile = uiState.isOwner,
        comments = uiState.comments,
        isLoadingComments = uiState.isLoadingComments,
        commentsError = uiState.commentsError,
        hasMoreComments = uiState.hasMoreComments,
        isLoadingMoreComments = uiState.isLoadingMoreComments,
        commentsLoadMoreError = uiState.commentsLoadMoreError,
        hasLoadedAdditionalCommentsPage = uiState.commentsPage > 1,
        isPostingComment = uiState.isPostingComment,
        onRetryComments = viewModel::retryComments,
        onLoadMoreComments = viewModel::loadMoreComments,
        onPostComment = viewModel::postComment,
        onEditGist = viewModel::openEditGistDialog,
        onDeleteGist = viewModel::requestDeleteGist,
        snackbarHostState = snackbarHostState,
    )

    val editingGist = uiState.editingGist
    if (editingGist != null) {
        GistEditorDialog(
            existingGist = editingGist,
            isSubmitting = uiState.isUpdatingGist,
            errorMessage = uiState.updateGistError,
            onSave = { description, originalFilename, filename, content, _ ->
                viewModel.updateGist(
                    description = description,
                    originalFilename = originalFilename,
                    filename = filename,
                    content = content,
                )
            },
            onDismiss = viewModel::dismissEditGistDialog,
        )
    }

    val deletingGist = uiState.deletingGist
    if (deletingGist != null) {
        DeleteGistConfirmDialog(
            gist = deletingGist,
            isDeleting = uiState.isDeletingGist,
            onConfirm = viewModel::confirmDeleteGist,
            onDismiss = viewModel::dismissDeleteGistDialog,
        )
    }
}
