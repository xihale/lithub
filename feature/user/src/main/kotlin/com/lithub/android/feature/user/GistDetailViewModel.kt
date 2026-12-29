package com.lithub.android.feature.user

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.AuthRepository
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.designsystem.component.toUiText
import com.lithub.android.core.model.AuthState
import com.lithub.android.core.model.GistCommentItem
import com.lithub.android.core.model.GistSummary
import com.lithub.android.core.model.GitHubEndpointProvider
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import com.lithub.android.core.model.GitHubUrlBuilder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class GistDetailUiState(
    val gistId: String = "",
    val gist: GistSummary = GistSummary(id = ""),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: GitHubError? = null,
    val comments: ImmutableList<GistCommentItem> = persistentListOf(),
    val isLoadingComments: Boolean = false,
    val commentsError: GitHubError? = null,
    val commentsPage: Int = 1,
    val hasMoreComments: Boolean = false,
    val isLoadingMoreComments: Boolean = false,
    val commentsLoadMoreError: GitHubError? = null,
    val isPostingComment: Boolean = false,
    val editingGist: GistSummary? = null,
    val isUpdatingGist: Boolean = false,
    val updateGistError: UiText? = null,
    val deletingGist: GistSummary? = null,
    val isDeletingGist: Boolean = false,
    val isDeleted: Boolean = false,
    val mutationVersion: Int = 0,
    val currentUserLogin: String? = null,
    val snackbarMessage: UiText? = null,
    val snackbarError: GitHubError? = null,
) {
    val isOwner: Boolean
        get() =
            !currentUserLogin.isNullOrBlank() &&
                gist.ownerLogin.isNotBlank() &&
                gist.ownerLogin.equals(currentUserLogin, ignoreCase = true)
}

@HiltViewModel
class GistDetailViewModel internal constructor(
    private val repository: LitHubRepository,
    private val authRepository: AuthRepository,
    private val externalScope: CoroutineScope? = null,
    private val endpointProvider: GitHubEndpointProvider = GitHubEndpointProvider.Default,
) : ViewModel() {
    @Inject
    constructor(
        repository: LitHubRepository,
        authRepository: AuthRepository,
        endpointProvider: GitHubEndpointProvider,
    ) : this(
        repository = repository,
        authRepository = authRepository,
        externalScope = null,
        endpointProvider = endpointProvider,
    )

    private val scope: CoroutineScope
        get() = externalScope ?: viewModelScope

    private val _uiState =
        MutableStateFlow(
            GistDetailUiState(
                currentUserLogin = (authRepository.authState.value as? AuthState.SignedIn)?.user?.login,
            ),
        )
    val uiState: StateFlow<GistDetailUiState> = _uiState.asStateFlow()

    private var activeGistId: String = ""
    private var ownerHint: String? = null
    private var detailJob: Job? = null
    private var commentsJob: Job? = null
    private var loadMoreCommentsJob: Job? = null

    init {
        scope.launch {
            authRepository.authState.collect { auth ->
                val login = (auth as? AuthState.SignedIn)?.user?.login
                _uiState.update { it.copy(currentUserLogin = login) }
            }
        }
    }

    fun load(
        gistId: String,
        owner: String? = null,
    ) {
        val cleanId = gistId.trim()
        if (cleanId.isEmpty()) return
        val cleanOwner = owner?.trim()?.takeIf { it.isNotEmpty() }
        if (activeGistId == cleanId && ownerHint == cleanOwner && !_uiState.value.isDeleted) {
            return
        }
        activeGistId = cleanId
        ownerHint = cleanOwner
        detailJob?.cancel()
        commentsJob?.cancel()
        loadMoreCommentsJob?.cancel()

        val placeholder =
            GistSummary(
                id = cleanId,
                ownerLogin = cleanOwner.orEmpty(),
                htmlUrl = buildGistHtmlUrl(cleanId, cleanOwner),
            )
        _uiState.update {
            it.copy(
                gistId = cleanId,
                gist = placeholder,
                isLoading = true,
                isRefreshing = false,
                errorMessage = null,
                comments = persistentListOf(),
                isLoadingComments = true,
                commentsError = null,
                commentsPage = 1,
                hasMoreComments = false,
                isLoadingMoreComments = false,
                commentsLoadMoreError = null,
                isPostingComment = false,
                editingGist = null,
                isUpdatingGist = false,
                updateGistError = null,
                deletingGist = null,
                isDeletingGist = false,
                isDeleted = false,
            )
        }
        detailJob =
            scope.launch {
                fetchGistDetail(cleanId, cleanOwner)
            }
        commentsJob =
            scope.launch {
                fetchGistComments(cleanId)
            }
    }

    fun refresh() {
        val gistId = activeGistId
        if (gistId.isEmpty() || _uiState.value.isRefreshing) return
        val hint = ownerHint
        detailJob?.cancel()
        commentsJob?.cancel()
        loadMoreCommentsJob?.cancel()
        _uiState.update {
            it.copy(
                isRefreshing = true,
                errorMessage = null,
                commentsError = null,
                isLoadingMoreComments = false,
                commentsLoadMoreError = null,
            )
        }
        detailJob =
            scope.launch {
                try {
                    repository.withForceRefresh {
                        coroutineScope {
                            val detailDeferred = async { fetchGistDetail(gistId, hint) }
                            val commentsDeferred = async { fetchGistComments(gistId) }
                            detailDeferred.await()
                            commentsDeferred.await()
                        }
                    }
                } finally {
                    _uiState.update {
                        if (it.gistId == gistId) {
                            it.copy(isRefreshing = false)
                        } else {
                            it
                        }
                    }
                }
            }
    }

    fun retry() {
        val gistId = activeGistId
        if (gistId.isEmpty()) return
        val current = _uiState.value.gist
        if (current.files.any { it.content != null }) {
            refresh()
            return
        }
        val hint = ownerHint
        detailJob?.cancel()
        commentsJob?.cancel()
        loadMoreCommentsJob?.cancel()
        _uiState.update {
            it.copy(
                isLoading = true,
                isRefreshing = false,
                errorMessage = null,
                isLoadingMoreComments = false,
                commentsLoadMoreError = null,
            )
        }
        detailJob =
            scope.launch {
                fetchGistDetail(gistId, hint)
            }
        commentsJob =
            scope.launch {
                fetchGistComments(gistId)
            }
    }

    fun retryComments() {
        val gistId = activeGistId
        if (gistId.isEmpty()) return
        commentsJob?.cancel()
        loadMoreCommentsJob?.cancel()
        commentsJob =
            scope.launch {
                fetchGistComments(gistId)
            }
    }

    fun loadMoreComments() {
        val gistId = activeGistId
        val state = _uiState.value
        if (gistId.isEmpty() || !state.hasMoreComments) return
        if (state.isLoadingMoreComments || state.isLoadingComments) return
        val nextPage = state.commentsPage + 1
        _uiState.update {
            if (it.gistId == gistId) {
                it.copy(isLoadingMoreComments = true, commentsLoadMoreError = null)
            } else {
                it
            }
        }
        loadMoreCommentsJob?.cancel()
        loadMoreCommentsJob =
            scope.launch {
                repository.getGistComments(gistId, page = nextPage).fold(
                    onSuccess = { paged ->
                        _uiState.update { current ->
                            if (current.gistId != gistId) return@update current
                            val existingIds = current.comments.mapTo(HashSet()) { it.id }
                            val appended = paged.items.filterNot { it.id in existingIds }
                            current.copy(
                                comments = (current.comments + appended).toImmutableList(),
                                commentsPage = paged.page,
                                hasMoreComments = paged.hasNextPage,
                                isLoadingMoreComments = false,
                                commentsLoadMoreError = null,
                            )
                        }
                    },
                    onFailure = { error ->
                        if (error is CancellationException) throw error
                        _uiState.update { current ->
                            if (current.gistId != gistId) return@update current
                            current.copy(
                                isLoadingMoreComments = false,
                                commentsLoadMoreError = GitHubErrorFormatter.classify(error),
                            )
                        }
                    },
                )
            }
    }

    fun postComment(
        body: String,
        onSuccess: () -> Unit = {},
    ) {
        val gistId = activeGistId
        val trimmed = body.trim()
        if (gistId.isEmpty() || trimmed.isEmpty() || _uiState.value.isPostingComment) return

        _uiState.update { it.copy(isPostingComment = true) }
        scope.launch {
            repository.addGistComment(gistId, trimmed).fold(
                onSuccess = { created ->
                    if (activeGistId != gistId) return@fold
                    _uiState.update { current ->
                        current.copy(
                            gist = current.gist.copy(commentsCount = current.gist.commentsCount + 1),
                            comments = (current.comments + created).toImmutableList(),
                            isPostingComment = false,
                            snackbarMessage = UiText.StringResource(R.string.user_gist_snackbar_comment_posted),
                        )
                    }
                    onSuccess()
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    if (activeGistId != gistId) return@fold
                    _uiState.update {
                        it.copy(
                            isPostingComment = false,
                            snackbarError = GitHubErrorFormatter.classify(error),
                            snackbarMessage = null,
                        )
                    }
                },
            )
        }
    }

    fun openEditGistDialog() {
        val state = _uiState.value
        if (!state.isOwner) return
        _uiState.update {
            it.copy(
                editingGist = state.gist,
                updateGistError = null,
            )
        }
    }

    fun dismissEditGistDialog() {
        if (_uiState.value.isUpdatingGist) return
        _uiState.update {
            it.copy(
                editingGist = null,
                updateGistError = null,
            )
        }
    }

    fun updateGist(
        description: String,
        originalFilename: String?,
        filename: String,
        content: String,
    ) {
        val gistId = activeGistId
        if (gistId.isEmpty() || _uiState.value.isUpdatingGist || !_uiState.value.isOwner) return
        val cleanFilename = filename.trim()
        if (cleanFilename.isEmpty()) {
            _uiState.update {
                it.copy(updateGistError = UiText.StringResource(R.string.user_gist_validation_filename_required))
            }
            return
        }
        if (content.isBlank()) {
            _uiState.update {
                it.copy(updateGistError = UiText.StringResource(R.string.user_gist_validation_content_required))
            }
            return
        }

        val filesPayload =
            buildMap<String, String?> {
                if (!originalFilename.isNullOrBlank() && originalFilename != cleanFilename) {
                    put(originalFilename, null)
                }
                put(cleanFilename, content)
            }

        val hint = ownerHint
        _uiState.update { it.copy(isUpdatingGist = true, updateGistError = null) }
        scope.launch {
            repository
                .updateGist(
                    gistId = gistId,
                    description = description.trim(),
                    files = filesPayload,
                ).fold(
                    onSuccess = { updated ->
                        if (activeGistId != gistId) return@fold
                        _uiState.update { current ->
                            current.copy(
                                gist = mergeFallbackMetadata(updated, current.gist.ownerLogin, hint),
                                editingGist = null,
                                isUpdatingGist = false,
                                updateGistError = null,
                                mutationVersion = current.mutationVersion + 1,
                                snackbarMessage = UiText.StringResource(R.string.user_gist_snackbar_updated),
                            )
                        }
                    },
                    onFailure = { error ->
                        if (error is CancellationException) throw error
                        if (activeGistId != gistId) return@fold
                        _uiState.update {
                            it.copy(
                                isUpdatingGist = false,
                                updateGistError = GitHubErrorFormatter.classify(error).toUiText(),
                            )
                        }
                    },
                )
        }
    }

    fun requestDeleteGist() {
        val state = _uiState.value
        if (!state.isOwner) return
        _uiState.update { it.copy(deletingGist = state.gist) }
    }

    fun dismissDeleteGistDialog() {
        if (_uiState.value.isDeletingGist) return
        _uiState.update { it.copy(deletingGist = null) }
    }

    fun confirmDeleteGist() {
        val target = _uiState.value.deletingGist ?: return
        if (_uiState.value.isDeletingGist || !_uiState.value.isOwner) return
        val gistId = target.id
        _uiState.update { it.copy(isDeletingGist = true) }
        scope.launch {
            repository.deleteGist(gistId).fold(
                onSuccess = {
                    if (activeGistId != gistId) return@fold
                    detailJob?.cancel()
                    commentsJob?.cancel()
                    _uiState.update {
                        it.copy(
                            deletingGist = null,
                            isDeletingGist = false,
                            isDeleted = true,
                            mutationVersion = it.mutationVersion + 1,
                            snackbarMessage = UiText.StringResource(R.string.user_gist_snackbar_deleted),
                        )
                    }
                },
                onFailure = { error ->
                    if (error is CancellationException) throw error
                    if (activeGistId != gistId) return@fold
                    _uiState.update {
                        it.copy(
                            deletingGist = null,
                            isDeletingGist = false,
                            snackbarError = GitHubErrorFormatter.classify(error),
                            snackbarMessage = null,
                        )
                    }
                },
            )
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null, snackbarError = null) }
    }

    private suspend fun fetchGistDetail(
        gistId: String,
        hint: String?,
    ) {
        repository.getGistDetail(gistId).fold(
            onSuccess = { detail ->
                _uiState.update { current ->
                    if (current.gistId == gistId) {
                        current.copy(
                            gist = mergeFallbackMetadata(detail, current.gist.ownerLogin, hint),
                            isLoading = false,
                            errorMessage = null,
                        )
                    } else {
                        current
                    }
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                _uiState.update { current ->
                    if (current.gistId == gistId) {
                        current.copy(
                            isLoading = false,
                            errorMessage = GitHubErrorFormatter.classify(error),
                        )
                    } else {
                        current
                    }
                }
            },
        )
    }

    private suspend fun fetchGistComments(gistId: String) {
        loadMoreCommentsJob?.cancel()
        _uiState.update {
            if (it.gistId == gistId) {
                it.copy(
                    isLoadingComments = true,
                    commentsError = null,
                    isLoadingMoreComments = false,
                    commentsLoadMoreError = null,
                )
            } else {
                it
            }
        }
        repository.getGistComments(gistId, page = 1).fold(
            onSuccess = { paged ->
                _uiState.update {
                    if (it.gistId == gistId) {
                        it.copy(
                            comments = paged.items.distinctBy { comment -> comment.id }.toImmutableList(),
                            isLoadingComments = false,
                            commentsError = null,
                            commentsPage = paged.page,
                            hasMoreComments = paged.hasNextPage,
                            isLoadingMoreComments = false,
                            commentsLoadMoreError = null,
                        )
                    } else {
                        it
                    }
                }
            },
            onFailure = { error ->
                if (error is CancellationException) throw error
                _uiState.update {
                    if (it.gistId == gistId) {
                        it.copy(
                            isLoadingComments = false,
                            commentsError = GitHubErrorFormatter.classify(error),
                            hasMoreComments = false,
                            isLoadingMoreComments = false,
                            commentsLoadMoreError = null,
                        )
                    } else {
                        it
                    }
                }
            },
        )
    }

    private fun mergeFallbackMetadata(
        detail: GistSummary,
        existingOwner: String,
        hint: String?,
    ): GistSummary {
        val resolvedOwner = detail.ownerLogin.ifBlank { existingOwner.ifBlank { hint.orEmpty() } }
        val resolvedHtmlUrl = detail.htmlUrl.ifBlank { buildGistHtmlUrl(detail.id, resolvedOwner.ifBlank { null }) }
        return if (resolvedOwner == detail.ownerLogin && resolvedHtmlUrl == detail.htmlUrl) {
            detail
        } else {
            detail.copy(ownerLogin = resolvedOwner, htmlUrl = resolvedHtmlUrl)
        }
    }

    private fun buildGistHtmlUrl(
        gistId: String,
        owner: String?,
    ): String {
        val gistBase = GitHubUrlBuilder.gistBaseUrl(endpointProvider.webBaseUrl)
        return if (!owner.isNullOrBlank()) {
            "$gistBase/$owner/$gistId"
        } else {
            "$gistBase/$gistId"
        }
    }
}
