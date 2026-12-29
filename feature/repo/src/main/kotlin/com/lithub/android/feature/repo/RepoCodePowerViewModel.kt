package com.lithub.android.feature.repo

import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lithub.android.core.data.LitHubRepository
import com.lithub.android.core.designsystem.component.UiText
import com.lithub.android.core.designsystem.component.toUiText
import com.lithub.android.core.model.BlameRange
import com.lithub.android.core.model.CodeSearchMatch
import com.lithub.android.core.model.CommitCommentItem
import com.lithub.android.core.model.CommitSummary
import com.lithub.android.core.model.GitHubError
import com.lithub.android.core.model.GitHubErrorFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.util.PriorityQueue
import javax.inject.Inject

internal enum class CodeFinderMode {
    FILES,
    CODE_SEARCH,
}

internal enum class FileEditMode {
    CREATE,
    EDIT,
    DELETE,
}

internal enum class FileCommitTarget {
    DIRECT,
    NEW_BRANCH_PR,
}

@Immutable
internal data class FileEditSheetState(
    val isOpen: Boolean = false,
    val mode: FileEditMode = FileEditMode.EDIT,
    val originalSha: String? = null,
    val commitTarget: FileCommitTarget = FileCommitTarget.DIRECT,
    val showDiscardDialog: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: UiText? = null,
)

@Immutable
internal data class IndexedFilePath(
    val path: String,
    val pathLower: String,
    val fileNameLower: String,
)

@Immutable
internal data class BlameUiState(
    val isEnabled: Boolean = false,
    val baseFileKey: String? = null,
    val fileKey: String? = null,
    val baseRef: String = "",
    val activeRef: String = "",
    val priorRefStack: ImmutableList<String> = persistentListOf(),
    val ranges: ImmutableList<BlameRange> = persistentListOf(),
    val overrideLines: ImmutableList<String>? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: GitHubError? = null,
)

@Immutable
internal data class RepoCodePowerUiState(
    // B2: File Jump & Repo Code Search
    val isFinderOpen: Boolean = false,
    val finderMode: CodeFinderMode = CodeFinderMode.FILES,
    val treeLoadedKey: String? = null,
    val allFilePaths: ImmutableList<String> = persistentListOf(),
    val indexedFilePaths: ImmutableList<IndexedFilePath> = persistentListOf(),
    val isLoadingTree: Boolean = false,
    val treeError: GitHubError? = null,
    val codeMatches: ImmutableList<CodeSearchMatch> = persistentListOf(),
    val isSearchingCode: Boolean = false,
    val hasSearchedCode: Boolean = false,
    val codeSearchError: GitHubError? = null,
    // B3: File Edit / Create / Delete
    val editSheet: FileEditSheetState = FileEditSheetState(),
    val actionMessage: UiText? = null,
    val actionError: GitHubError? = null,
    // B4: Single-File Commit History
    val isFileHistoryOpen: Boolean = false,
    val fileHistoryPath: String = "",
    val fileHistoryCommits: ImmutableList<CommitSummary> = persistentListOf(),
    val isLoadingFileHistory: Boolean = false,
    val fileHistoryError: GitHubError? = null,
    val fileHistoryLoadMoreError: GitHubError? = null,
    val fileHistoryPage: Int = 1,
    val fileHistoryHasMore: Boolean = false,
    val isLoadingMoreFileHistory: Boolean = false,
    // B4: Commit Comments
    val commitCommentsKey: String? = null,
    val commitComments: ImmutableList<CommitCommentItem> = persistentListOf(),
    val isLoadingCommitComments: Boolean = false,
    val commitCommentsError: GitHubError? = null,
    val isPostingCommitComment: Boolean = false,
    val commitCommentError: GitHubError? = null,
    // Inline Git Blame
    val blame: BlameUiState = BlameUiState(),
)

private const val DRAFT_SHARING_STOP_TIMEOUT_MS = 5_000L
private const val BLAME_CACHE_MAX_ENTRIES = 24

@HiltViewModel
class RepoCodePowerViewModel
    @VisibleForTesting
    internal constructor(
        private val repository: LitHubRepository,
        private val customScope: CoroutineScope?,
    ) : ViewModel() {
        @Inject
        constructor(repository: LitHubRepository) : this(
            repository = repository,
            customScope = null,
        )

        private val scope: CoroutineScope
            get() = customScope ?: viewModelScope

        private val mutableUiState = MutableStateFlow(RepoCodePowerUiState())
        internal val uiState: StateFlow<RepoCodePowerUiState> = mutableUiState.asStateFlow()

        private val mutableFileQuery = MutableStateFlow("")
        internal val fileQuery: StateFlow<String> = mutableFileQuery.asStateFlow()

        private val mutableCodeQuery = MutableStateFlow("")
        internal val codeQuery: StateFlow<String> = mutableCodeQuery.asStateFlow()

        private val mutableCommitCommentDraft = MutableStateFlow("")
        internal val commitCommentDraft: StateFlow<String> = mutableCommitCommentDraft.asStateFlow()

        private val mutableEditPath = MutableStateFlow("")
        internal val editPath: StateFlow<String> = mutableEditPath.asStateFlow()

        private val mutableEditContent = MutableStateFlow("")
        internal val editContent: StateFlow<String> = mutableEditContent.asStateFlow()

        private val mutableEditCommitMessage = MutableStateFlow("")
        internal val editCommitMessage: StateFlow<String> = mutableEditCommitMessage.asStateFlow()

        private val mutableEditNewBranchName = MutableStateFlow("")
        internal val editNewBranchName: StateFlow<String> = mutableEditNewBranchName.asStateFlow()

        private val mutableEditPrTitle = MutableStateFlow("")
        internal val editPrTitle: StateFlow<String> = mutableEditPrTitle.asStateFlow()

        private val mutableEditPrBody = MutableStateFlow("")
        internal val editPrBody: StateFlow<String> = mutableEditPrBody.asStateFlow()

        private val editInitialPath = MutableStateFlow("")
        private val editInitialContent = MutableStateFlow("")
        private val editInitialCommitMessage = MutableStateFlow("")
        private val editInitialPrTitle = MutableStateFlow("")
        private val editInitialPrBody = MutableStateFlow("")

        private val draftSharingStarted: SharingStarted =
            if (customScope != null) {
                SharingStarted.Eagerly
            } else {
                SharingStarted.WhileSubscribed(DRAFT_SHARING_STOP_TIMEOUT_MS)
            }

        internal val hasCommitCommentDraft: StateFlow<Boolean> =
            mutableCommitCommentDraft
                .map { it.isNotBlank() }
                .distinctUntilChanged()
                .stateIn(
                    scope = scope,
                    started = draftSharingStarted,
                    initialValue = false,
                )

        private val hasEditPathOrContentChange: Flow<Boolean> =
            combine(
                mutableEditPath,
                editInitialPath,
                mutableEditContent,
                editInitialContent,
            ) { path, initialPath, content, initialContent ->
                path != initialPath || content != initialContent
            }.distinctUntilChanged()

        private val hasEditCommitOrPrTitleChange: Flow<Boolean> =
            combine(
                mutableEditCommitMessage,
                editInitialCommitMessage,
                mutableEditPrTitle,
                editInitialPrTitle,
            ) { commitMessage, initialCommitMessage, prTitle, initialPrTitle ->
                commitMessage != initialCommitMessage || prTitle != initialPrTitle
            }.distinctUntilChanged()

        private val hasEditPrBodyChange: Flow<Boolean> =
            combine(mutableEditPrBody, editInitialPrBody) { prBody, initialPrBody ->
                prBody != initialPrBody
            }.distinctUntilChanged()

        internal val hasUnsavedEditChanges: StateFlow<Boolean> =
            combine(
                mutableUiState.map { it.editSheet.isOpen }.distinctUntilChanged(),
                hasEditPathOrContentChange,
                hasEditCommitOrPrTitleChange,
                hasEditPrBodyChange,
            ) { isOpen, pathOrContentChanged, commitOrPrTitleChanged, prBodyChanged ->
                isOpen && (pathOrContentChanged || commitOrPrTitleChanged || prBodyChanged)
            }.distinctUntilChanged()
                .stateIn(
                    scope = scope,
                    started = draftSharingStarted,
                    initialValue = false,
                )

        private var treeLoadJob: Job? = null
        private var codeSearchJob: Job? = null
        private var fileHistoryJob: Job? = null
        private var commitCommentsJob: Job? = null
        private var blameJob: Job? = null

        private data class CachedBlameEntry(
            val ranges: ImmutableList<BlameRange>,
            val overrideLines: ImmutableList<String>?,
        )

        private val blameCache =
            LinkedHashMap<String, CachedBlameEntry>(BLAME_CACHE_MAX_ENTRIES, 0.75f, true)

        // --- B2: File Jump & Repo Code Search ---

        internal fun openFinder(
            owner: String,
            repo: String,
            ref: String,
            initialMode: CodeFinderMode = CodeFinderMode.FILES,
        ) {
            mutableUiState.update {
                it.copy(
                    isFinderOpen = true,
                    finderMode = initialMode,
                )
            }
            if (initialMode == CodeFinderMode.FILES) {
                ensureFileTreeLoaded(owner = owner, repo = repo, ref = ref)
            }
        }

        internal fun closeFinder() {
            mutableUiState.update { it.copy(isFinderOpen = false) }
        }

        internal fun setFinderMode(
            mode: CodeFinderMode,
            owner: String,
            repo: String,
            ref: String,
        ) {
            mutableUiState.update { it.copy(finderMode = mode) }
            if (mode == CodeFinderMode.FILES) {
                ensureFileTreeLoaded(owner = owner, repo = repo, ref = ref)
            }
        }

        internal fun setFileQuery(query: String) {
            mutableFileQuery.value = query
        }

        internal fun setCodeQuery(query: String) {
            mutableCodeQuery.value = query
        }

        internal fun ensureFileTreeLoaded(
            owner: String,
            repo: String,
            ref: String,
            force: Boolean = false,
        ) {
            val cleanRef = ref.ifBlank { "HEAD" }
            val key = "$owner/$repo@$cleanRef"
            val current = mutableUiState.value
            if (!force && current.treeLoadedKey == key && current.allFilePaths.isNotEmpty()) {
                return
            }
            treeLoadJob?.cancel()
            treeLoadJob =
                scope.launch {
                    mutableUiState.update {
                        it.copy(
                            isLoadingTree = true,
                            treeError = null,
                        )
                    }
                    repository
                        .getRepoFileTree(
                            owner = owner,
                            repo = repo,
                            ref = cleanRef,
                        ).onSuccess { paths ->
                            val (immutablePaths, indexedPaths) =
                                withContext(Dispatchers.Default) {
                                    paths.toImmutableList() to indexFilePaths(paths)
                                }
                            mutableUiState.update {
                                it.copy(
                                    treeLoadedKey = key,
                                    allFilePaths = immutablePaths,
                                    indexedFilePaths = indexedPaths,
                                    isLoadingTree = false,
                                    treeError = null,
                                )
                            }
                        }.onFailure { error ->
                            mutableUiState.update {
                                it.copy(
                                    isLoadingTree = false,
                                    treeError = GitHubErrorFormatter.classify(error),
                                )
                            }
                        }
                }
        }

        internal fun searchCodeInRepo(
            owner: String,
            repo: String,
        ) {
            val query = mutableCodeQuery.value.trim()
            if (query.isBlank()) {
                codeSearchJob?.cancel()
                mutableUiState.update {
                    it.copy(
                        codeMatches = persistentListOf(),
                        isSearchingCode = false,
                        hasSearchedCode = false,
                        codeSearchError = null,
                    )
                }
                return
            }
            codeSearchJob?.cancel()
            codeSearchJob =
                scope.launch {
                    mutableUiState.update {
                        it.copy(
                            isSearchingCode = true,
                            codeSearchError = null,
                        )
                    }
                    repository
                        .searchCodePaged(
                            query = "$query repo:$owner/$repo",
                            page = 1,
                        ).onSuccess { paged ->
                            mutableUiState.update {
                                it.copy(
                                    codeMatches = paged.items.toImmutableList(),
                                    isSearchingCode = false,
                                    hasSearchedCode = true,
                                    codeSearchError = null,
                                )
                            }
                        }.onFailure { error ->
                            mutableUiState.update {
                                it.copy(
                                    isSearchingCode = false,
                                    hasSearchedCode = true,
                                    codeSearchError = GitHubErrorFormatter.classify(error),
                                )
                            }
                        }
                }
        }

        // --- B3: Quick File Create / Edit / Delete + Commit / PR ---

        internal fun openCreateFileSheet(currentDirectory: String) {
            val prefix = currentDirectory.trim().trim('/').let { if (it.isEmpty()) "" else "$it/" }
            val suffix = (System.currentTimeMillis() % 10_000L).toString().padStart(4, '0')
            editInitialPath.value = prefix
            editInitialContent.value = ""
            editInitialCommitMessage.value = ""
            editInitialPrTitle.value = ""
            editInitialPrBody.value = ""
            mutableEditPath.value = prefix
            mutableEditContent.value = ""
            mutableEditCommitMessage.value = ""
            mutableEditNewBranchName.value = "patch-$suffix"
            mutableEditPrTitle.value = ""
            mutableEditPrBody.value = ""
            mutableUiState.update {
                it.copy(
                    editSheet =
                        FileEditSheetState(
                            isOpen = true,
                            mode = FileEditMode.CREATE,
                            originalSha = null,
                            commitTarget = FileCommitTarget.DIRECT,
                            showDiscardDialog = false,
                            isSubmitting = false,
                            errorMessage = null,
                        ),
                )
            }
        }

        internal fun openEditFileSheet(
            path: String,
            content: String,
            knownSha: String? = null,
        ) {
            val fileName = path.substringAfterLast('/')
            val suffix = (System.currentTimeMillis() % 10_000L).toString().padStart(4, '0')
            val defaultMessage = "Update $fileName"
            editInitialPath.value = path
            editInitialContent.value = content
            editInitialCommitMessage.value = defaultMessage
            editInitialPrTitle.value = defaultMessage
            editInitialPrBody.value = ""
            mutableEditPath.value = path
            mutableEditContent.value = content
            mutableEditCommitMessage.value = defaultMessage
            mutableEditNewBranchName.value = "patch-$suffix"
            mutableEditPrTitle.value = defaultMessage
            mutableEditPrBody.value = ""
            mutableUiState.update {
                it.copy(
                    editSheet =
                        FileEditSheetState(
                            isOpen = true,
                            mode = FileEditMode.EDIT,
                            originalSha = knownSha?.takeIf { sha -> sha.isNotBlank() },
                            commitTarget = FileCommitTarget.DIRECT,
                            showDiscardDialog = false,
                            isSubmitting = false,
                            errorMessage = null,
                        ),
                )
            }
        }

        internal fun openDeleteFileSheet(
            path: String,
            knownSha: String? = null,
        ) {
            val fileName = path.substringAfterLast('/')
            val suffix = (System.currentTimeMillis() % 10_000L).toString().padStart(4, '0')
            val defaultMessage = "Delete $fileName"
            editInitialPath.value = path
            editInitialContent.value = ""
            editInitialCommitMessage.value = defaultMessage
            editInitialPrTitle.value = defaultMessage
            editInitialPrBody.value = ""
            mutableEditPath.value = path
            mutableEditContent.value = ""
            mutableEditCommitMessage.value = defaultMessage
            mutableEditNewBranchName.value = "patch-$suffix"
            mutableEditPrTitle.value = defaultMessage
            mutableEditPrBody.value = ""
            mutableUiState.update {
                it.copy(
                    editSheet =
                        FileEditSheetState(
                            isOpen = true,
                            mode = FileEditMode.DELETE,
                            originalSha = knownSha?.takeIf { sha -> sha.isNotBlank() },
                            commitTarget = FileCommitTarget.DIRECT,
                            showDiscardDialog = false,
                            isSubmitting = false,
                            errorMessage = null,
                        ),
                )
            }
        }

        private fun hasUnsavedEditDraftChanges(): Boolean =
            mutableUiState.value.editSheet.isOpen &&
                (
                    mutableEditPath.value != editInitialPath.value ||
                        mutableEditContent.value != editInitialContent.value ||
                        mutableEditCommitMessage.value != editInitialCommitMessage.value ||
                        mutableEditPrTitle.value != editInitialPrTitle.value ||
                        mutableEditPrBody.value != editInitialPrBody.value
                )

        private fun resetEditDrafts() {
            mutableEditPath.value = ""
            mutableEditContent.value = ""
            mutableEditCommitMessage.value = ""
            mutableEditNewBranchName.value = ""
            mutableEditPrTitle.value = ""
            mutableEditPrBody.value = ""
            editInitialPath.value = ""
            editInitialContent.value = ""
            editInitialCommitMessage.value = ""
            editInitialPrTitle.value = ""
            editInitialPrBody.value = ""
        }

        private fun clearEditSheetErrorIfNeeded() {
            if (mutableUiState.value.editSheet.errorMessage != null) {
                mutableUiState.update { it.copy(editSheet = it.editSheet.copy(errorMessage = null)) }
            }
        }

        internal fun requestDismissEditSheet() {
            val sheet = mutableUiState.value.editSheet
            if (!sheet.isOpen || sheet.isSubmitting) return
            if (hasUnsavedEditDraftChanges()) {
                mutableUiState.update {
                    it.copy(editSheet = it.editSheet.copy(showDiscardDialog = true))
                }
            } else {
                dismissEditSheet()
            }
        }

        internal fun keepEditingEditSheet() {
            mutableUiState.update {
                it.copy(editSheet = it.editSheet.copy(showDiscardDialog = false))
            }
        }

        internal fun dismissEditSheet() {
            if (mutableUiState.value.editSheet.isSubmitting) return
            mutableUiState.update {
                it.copy(editSheet = FileEditSheetState())
            }
            resetEditDrafts()
        }

        internal fun updateEditPath(path: String) {
            val mode = mutableUiState.value.editSheet.mode
            val cleanName = path.trim().substringAfterLast('/')
            val currentCommitMessage = mutableEditCommitMessage.value
            val autoMsg =
                if (mode == FileEditMode.CREATE &&
                    (currentCommitMessage.isBlank() || currentCommitMessage.startsWith("Create "))
                ) {
                    if (cleanName.isNotBlank()) "Create $cleanName" else ""
                } else {
                    currentCommitMessage
                }
            val currentPrTitle = mutableEditPrTitle.value
            val autoPrTitle =
                if (mode == FileEditMode.CREATE &&
                    (currentPrTitle.isBlank() || currentPrTitle.startsWith("Create "))
                ) {
                    autoMsg
                } else {
                    currentPrTitle
                }
            mutableEditPath.value = path
            mutableEditCommitMessage.value = autoMsg
            mutableEditPrTitle.value = autoPrTitle
            clearEditSheetErrorIfNeeded()
        }

        internal fun updateEditContent(content: String) {
            mutableEditContent.value = content
            clearEditSheetErrorIfNeeded()
        }

        internal fun updateEditCommitMessage(message: String) {
            mutableEditCommitMessage.value = message
            clearEditSheetErrorIfNeeded()
        }

        internal fun updateEditCommitTarget(target: FileCommitTarget) {
            mutableUiState.update {
                it.copy(editSheet = it.editSheet.copy(commitTarget = target, errorMessage = null))
            }
        }

        internal fun updateEditNewBranchName(branchName: String) {
            mutableEditNewBranchName.value = branchName
            clearEditSheetErrorIfNeeded()
        }

        internal fun updateEditPrTitle(title: String) {
            mutableEditPrTitle.value = title
            clearEditSheetErrorIfNeeded()
        }

        internal fun updateEditPrBody(body: String) {
            mutableEditPrBody.value = body
            clearEditSheetErrorIfNeeded()
        }

        internal fun submitFileEdit(
            owner: String,
            repo: String,
            baseBranch: String,
            onCompleted: (mode: FileEditMode, path: String, committedDirectly: Boolean) -> Unit,
        ) {
            val sheet = mutableUiState.value.editSheet
            if (sheet.isSubmitting) return

            val rawPath = mutableEditPath.value
            val editContentSnapshot = mutableEditContent.value
            val rawCommitMessage = mutableEditCommitMessage.value
            val rawNewBranchName = mutableEditNewBranchName.value
            val rawPrTitle = mutableEditPrTitle.value
            val rawPrBody = mutableEditPrBody.value

            val cleanPath = rawPath.trim().trimStart('/')
            if (cleanPath.isBlank() || cleanPath.endsWith("/")) {
                mutableUiState.update {
                    it.copy(
                        editSheet =
                            it.editSheet.copy(
                                errorMessage = UiText.StringResource(R.string.repo_code_edit_error_invalid_file_path),
                            ),
                    )
                }
                return
            }
            val fileName = cleanPath.substringAfterLast('/')
            val commitMessage =
                rawCommitMessage.trim().ifBlank {
                    when (sheet.mode) {
                        FileEditMode.CREATE -> "Create $fileName"
                        FileEditMode.EDIT -> "Update $fileName"
                        FileEditMode.DELETE -> "Delete $fileName"
                    }
                }
            val createPr = sheet.commitTarget == FileCommitTarget.NEW_BRANCH_PR
            val targetBranch =
                if (createPr) {
                    rawNewBranchName.trim().removePrefix("refs/heads/")
                } else {
                    baseBranch.trim()
                }
            if (createPr && targetBranch.isBlank()) {
                mutableUiState.update {
                    it.copy(
                        editSheet =
                            it.editSheet.copy(
                                errorMessage = UiText.StringResource(R.string.repo_code_edit_error_missing_branch_name),
                            ),
                    )
                }
                return
            }
            if (createPr && targetBranch == baseBranch.trim()) {
                mutableUiState.update {
                    it.copy(
                        editSheet =
                            it.editSheet.copy(
                                errorMessage =
                                    UiText.StringResource(
                                        R.string.repo_code_edit_error_branch_same_as_base,
                                        baseBranch,
                                    ),
                            ),
                    )
                }
                return
            }

            scope.launch {
                mutableUiState.update {
                    it.copy(
                        editSheet =
                            it.editSheet.copy(
                                isSubmitting = true,
                                showDiscardDialog = false,
                                errorMessage = null,
                            ),
                    )
                }

                // Resolve file SHA if editing or deleting an existing file
                val resolvedSha: String? =
                    when (sheet.mode) {
                        FileEditMode.CREATE -> null
                        FileEditMode.EDIT, FileEditMode.DELETE -> {
                            sheet.originalSha?.takeIf { it.isNotBlank() }
                                ?: resolveFileSha(owner = owner, repo = repo, path = cleanPath, ref = baseBranch)
                        }
                    }

                if (sheet.mode != FileEditMode.CREATE && resolvedSha.isNullOrBlank()) {
                    Timber.w(
                        "Could not resolve current file SHA for %s/%s:%s on %s",
                        owner,
                        repo,
                        cleanPath,
                        baseBranch,
                    )
                    mutableUiState.update {
                        it.copy(
                            editSheet =
                                it.editSheet.copy(
                                    isSubmitting = false,
                                    errorMessage =
                                        UiText.StringResource(
                                            R.string.repo_code_edit_error_file_version_unavailable,
                                            baseBranch,
                                        ),
                                ),
                        )
                    }
                    return@launch
                }

                // Step 1 (optional): Create new branch
                if (createPr) {
                    val branchResult =
                        repository.createBranch(
                            owner = owner,
                            repo = repo,
                            newBranchName = targetBranch,
                            fromBranch = baseBranch,
                        )
                    if (branchResult.isFailure) {
                        val branchFailure = branchResult.exceptionOrNull()
                        Timber.w(branchFailure, "Failed to create branch %s from %s", targetBranch, baseBranch)
                        mutableUiState.update {
                            it.copy(
                                editSheet =
                                    it.editSheet.copy(
                                        isSubmitting = false,
                                        errorMessage =
                                            (
                                                branchFailure?.let(GitHubErrorFormatter::classify)
                                                    ?: GitHubError.Unknown
                                            ).toUiText(),
                                    ),
                            )
                        }
                        return@launch
                    }
                }

                // Step 2: Upsert or Delete file on targetBranch
                val fileOpError: Throwable? =
                    when (sheet.mode) {
                        FileEditMode.CREATE, FileEditMode.EDIT -> {
                            repository
                                .upsertRepoFile(
                                    owner = owner,
                                    repo = repo,
                                    path = cleanPath,
                                    contentUtf8 = editContentSnapshot,
                                    commitMessage = commitMessage,
                                    branch = targetBranch,
                                    sha = resolvedSha,
                                ).exceptionOrNull()
                        }
                        FileEditMode.DELETE -> {
                            repository
                                .deleteRepoFile(
                                    owner = owner,
                                    repo = repo,
                                    path = cleanPath,
                                    commitMessage = commitMessage,
                                    branch = targetBranch,
                                    sha = requireNotNull(resolvedSha),
                                ).exceptionOrNull()
                        }
                    }

                if (fileOpError != null) {
                    mutableUiState.update {
                        it.copy(
                            editSheet =
                                it.editSheet.copy(
                                    isSubmitting = false,
                                    errorMessage = GitHubErrorFormatter.classify(fileOpError).toUiText(),
                                ),
                        )
                    }
                    return@launch
                }

                // Step 3 (optional): Open Pull Request
                var feedbackMessage: UiText? = null
                var feedbackError: GitHubError? = null
                if (createPr) {
                    val prTitle = rawPrTitle.trim().ifBlank { commitMessage }
                    val prBody = rawPrBody.trim().ifBlank { null }
                    val prResult =
                        repository.createPullRequest(
                            owner = owner,
                            repo = repo,
                            title = prTitle,
                            body = prBody,
                            head = targetBranch,
                            base = baseBranch,
                        )
                    prResult.fold(
                        onSuccess = { pr ->
                            feedbackMessage =
                                UiText.StringResource(
                                    R.string.repo_code_action_opened_pr,
                                    pr.number,
                                    targetBranch,
                                    baseBranch,
                                )
                        },
                        onFailure = { error ->
                            feedbackError = GitHubErrorFormatter.classify(error)
                        },
                    )
                } else {
                    feedbackMessage =
                        when (sheet.mode) {
                            FileEditMode.CREATE ->
                                UiText.StringResource(
                                    R.string.repo_code_action_created_file,
                                    cleanPath,
                                    targetBranch,
                                )
                            FileEditMode.EDIT ->
                                UiText.StringResource(
                                    R.string.repo_code_action_committed_file,
                                    fileName,
                                    targetBranch,
                                )
                            FileEditMode.DELETE ->
                                UiText.StringResource(
                                    R.string.repo_code_action_deleted_file,
                                    cleanPath,
                                    targetBranch,
                                )
                        }
                }

                mutableUiState.update {
                    it.copy(
                        treeLoadedKey = if (!createPr) null else it.treeLoadedKey,
                        editSheet = FileEditSheetState(),
                        actionMessage = feedbackMessage,
                        actionError = feedbackError,
                    )
                }
                resetEditDrafts()
                onCompleted(sheet.mode, cleanPath, !createPr)
            }
        }

        private suspend fun resolveFileSha(
            owner: String,
            repo: String,
            path: String,
            ref: String,
        ): String? {
            val parentDir = path.substringBeforeLast('/', missingDelimiterValue = "")
            val entries =
                repository
                    .getRepoDirectoryContents(
                        owner = owner,
                        repo = repo,
                        path = parentDir,
                        ref = ref.ifBlank { null },
                    ).getOrNull() ?: return null
            return entries.firstOrNull { it.path == path }?.sha?.takeIf { it.isNotBlank() }
        }

        internal fun consumeActionMessage() {
            mutableUiState.update { it.copy(actionMessage = null, actionError = null) }
        }

        // --- B4: Single-File Commit History ---

        internal fun openFileHistory(
            owner: String,
            repo: String,
            path: String,
            ref: String,
        ) {
            mutableUiState.update {
                it.copy(
                    isFileHistoryOpen = true,
                    fileHistoryPath = path,
                    fileHistoryCommits = persistentListOf(),
                    isLoadingFileHistory = true,
                    fileHistoryError = null,
                    fileHistoryLoadMoreError = null,
                    fileHistoryPage = 1,
                    fileHistoryHasMore = false,
                    isLoadingMoreFileHistory = false,
                )
            }
            loadFileHistoryPage(owner = owner, repo = repo, path = path, ref = ref, page = 1, append = false)
        }

        internal fun loadMoreFileHistory(
            owner: String,
            repo: String,
            ref: String,
        ) {
            val state = mutableUiState.value
            if (state.isLoadingFileHistory || state.isLoadingMoreFileHistory || !state.fileHistoryHasMore) return
            val nextPage = state.fileHistoryPage + 1
            mutableUiState.update { it.copy(isLoadingMoreFileHistory = true, fileHistoryLoadMoreError = null) }
            loadFileHistoryPage(
                owner = owner,
                repo = repo,
                path = state.fileHistoryPath,
                ref = ref,
                page = nextPage,
                append = true,
            )
        }

        internal fun retryFileHistory(
            owner: String,
            repo: String,
            ref: String,
        ) {
            val path = mutableUiState.value.fileHistoryPath
            if (path.isBlank()) return
            openFileHistory(owner = owner, repo = repo, path = path, ref = ref)
        }

        internal fun closeFileHistory() {
            mutableUiState.update { it.copy(isFileHistoryOpen = false) }
        }

        private fun loadFileHistoryPage(
            owner: String,
            repo: String,
            path: String,
            ref: String,
            page: Int,
            append: Boolean,
        ) {
            fileHistoryJob?.cancel()
            fileHistoryJob =
                scope.launch {
                    repository
                        .getRepoFileCommitsPaged(
                            owner = owner,
                            repo = repo,
                            path = path,
                            ref = ref.ifBlank { null },
                            page = page,
                        ).onSuccess { paged ->
                            mutableUiState.update { state ->
                                val merged =
                                    if (append) {
                                        (state.fileHistoryCommits + paged.items).distinctBy { it.sha }
                                    } else {
                                        paged.items
                                    }
                                state.copy(
                                    fileHistoryCommits = merged.toImmutableList(),
                                    isLoadingFileHistory = false,
                                    isLoadingMoreFileHistory = false,
                                    fileHistoryError = null,
                                    fileHistoryLoadMoreError = null,
                                    fileHistoryPage = page,
                                    fileHistoryHasMore = paged.hasNextPage,
                                )
                            }
                        }.onFailure { error ->
                            val classified = GitHubErrorFormatter.classify(error)
                            mutableUiState.update { state ->
                                if (append) {
                                    state.copy(
                                        isLoadingFileHistory = false,
                                        isLoadingMoreFileHistory = false,
                                        fileHistoryLoadMoreError = classified,
                                    )
                                } else {
                                    state.copy(
                                        isLoadingFileHistory = false,
                                        isLoadingMoreFileHistory = false,
                                        fileHistoryError = classified,
                                        fileHistoryLoadMoreError = null,
                                    )
                                }
                            }
                        }
                }
        }

        // --- B4: Commit Comments ---

        internal fun loadCommitComments(
            owner: String,
            repo: String,
            sha: String,
            force: Boolean = false,
        ) {
            if (owner.isBlank() || repo.isBlank() || sha.isBlank()) return
            val key = "$owner/$repo@$sha"
            if (!force &&
                mutableUiState.value.commitCommentsKey == key &&
                !mutableUiState.value.isLoadingCommitComments
            ) {
                return
            }
            commitCommentsJob?.cancel()
            commitCommentsJob =
                scope.launch {
                    mutableUiState.update {
                        it.copy(
                            commitCommentsKey = key,
                            commitComments = if (it.commitCommentsKey == key) it.commitComments else persistentListOf(),
                            isLoadingCommitComments = true,
                            commitCommentsError = null,
                            commitCommentError = null,
                        )
                    }
                    repository
                        .getCommitComments(
                            owner = owner,
                            repo = repo,
                            sha = sha,
                        ).onSuccess { comments ->
                            mutableUiState.update {
                                it.copy(
                                    commitCommentsKey = key,
                                    commitComments = comments.toImmutableList(),
                                    isLoadingCommitComments = false,
                                    commitCommentsError = null,
                                )
                            }
                        }.onFailure { error ->
                            mutableUiState.update {
                                it.copy(
                                    isLoadingCommitComments = false,
                                    commitCommentsError = GitHubErrorFormatter.classify(error),
                                )
                            }
                        }
                }
        }

        internal fun updateCommitCommentDraft(draft: String) {
            mutableCommitCommentDraft.value = draft
            if (mutableUiState.value.commitCommentError != null) {
                mutableUiState.update { it.copy(commitCommentError = null) }
            }
        }

        internal fun submitCommitComment(
            owner: String,
            repo: String,
            sha: String,
        ) {
            val body = mutableCommitCommentDraft.value.trim()
            if (body.isBlank() || mutableUiState.value.isPostingCommitComment) return
            if (owner.isBlank() || repo.isBlank() || sha.isBlank()) return

            val key = "$owner/$repo@$sha"
            scope.launch {
                mutableUiState.update {
                    it.copy(
                        isPostingCommitComment = true,
                        commitCommentError = null,
                    )
                }
                repository
                    .addCommitComment(
                        owner = owner,
                        repo = repo,
                        sha = sha,
                        body = body,
                    ).onSuccess { created ->
                        var matched = false
                        mutableUiState.update { state ->
                            if (state.commitCommentsKey != key) return@update state
                            matched = true
                            state.copy(
                                commitComments = (state.commitComments + created).toImmutableList(),
                                isPostingCommitComment = false,
                                commitCommentError = null,
                            )
                        }
                        if (matched) {
                            mutableCommitCommentDraft.value = ""
                        }
                    }.onFailure { error ->
                        if (mutableUiState.value.commitCommentsKey != key) return@onFailure
                        mutableUiState.update {
                            it.copy(
                                isPostingCommitComment = false,
                                commitCommentError = GitHubErrorFormatter.classify(error),
                            )
                        }
                    }
            }
        }

        // --- Inline Git Blame ---

        private data class BlameLoadRequest(
            val owner: String,
            val repo: String,
            val path: String,
            val targetRef: String,
            val fetchFileLines: Boolean,
            val force: Boolean,
            val isRefresh: Boolean = false,
        )

        private fun BlameUiState.hasActiveState(): Boolean =
            isEnabled || isLoading || ranges.isNotEmpty() || error != null

        internal fun toggleBlame(
            owner: String,
            repo: String,
            path: String,
            ref: String,
        ) {
            if (mutableUiState.value.blame.isEnabled) {
                disableBlame()
                return
            }
            val cleanOwner = owner.trim()
            val cleanRepo = repo.trim()
            val cleanPath = path.trim().trimStart('/')
            val cleanRef = ref.trim().ifEmpty { "HEAD" }
            if (cleanOwner.isEmpty() || cleanRepo.isEmpty() || cleanPath.isEmpty()) return

            val baseKey = blameCacheKey(cleanOwner, cleanRepo, cleanRef, cleanPath)
            mutableUiState.update {
                it.copy(
                    blame =
                        BlameUiState(
                            isEnabled = true,
                            baseFileKey = baseKey,
                            fileKey = baseKey,
                            baseRef = cleanRef,
                            activeRef = cleanRef,
                        ),
                )
            }
            loadBlame(
                BlameLoadRequest(
                    owner = cleanOwner,
                    repo = cleanRepo,
                    path = cleanPath,
                    targetRef = cleanRef,
                    fetchFileLines = false,
                    force = false,
                ),
            )
        }

        internal fun syncBlameContext(
            owner: String,
            repo: String,
            path: String?,
            ref: String,
            eligible: Boolean,
        ) {
            val current = mutableUiState.value.blame
            val cleanPath = path?.trim()?.trimStart('/').orEmpty()
            val cleanOwner = owner.trim()
            val cleanRepo = repo.trim()
            val hasValidTarget = cleanPath.isNotEmpty() && cleanOwner.isNotEmpty() && cleanRepo.isNotEmpty()
            if (!eligible || !hasValidTarget) {
                if (current.hasActiveState()) {
                    disableBlame()
                }
                return
            }
            if (!current.isEnabled) return

            val cleanRef = ref.trim().ifEmpty { "HEAD" }
            val expectedBaseKey = blameCacheKey(cleanOwner, cleanRepo, cleanRef, cleanPath)
            if (current.baseFileKey != expectedBaseKey) {
                mutableUiState.update {
                    it.copy(
                        blame =
                            BlameUiState(
                                isEnabled = true,
                                baseFileKey = expectedBaseKey,
                                fileKey = expectedBaseKey,
                                baseRef = cleanRef,
                                activeRef = cleanRef,
                            ),
                    )
                }
                loadBlame(
                    BlameLoadRequest(
                        owner = cleanOwner,
                        repo = cleanRepo,
                        path = cleanPath,
                        targetRef = cleanRef,
                        fetchFileLines = false,
                        force = false,
                    ),
                )
            }
        }

        internal fun retryBlame(
            owner: String,
            repo: String,
            path: String,
        ) {
            reloadActiveBlame(owner = owner, repo = repo, path = path, isRefresh = false)
        }

        internal fun refreshBlame(
            owner: String,
            repo: String,
            path: String,
        ) {
            reloadActiveBlame(owner = owner, repo = repo, path = path, isRefresh = true)
        }

        private fun reloadActiveBlame(
            owner: String,
            repo: String,
            path: String,
            isRefresh: Boolean,
        ) {
            val current = mutableUiState.value.blame
            if (!current.isEnabled || current.activeRef.isBlank()) return
            val cleanOwner = owner.trim()
            val cleanRepo = repo.trim()
            val cleanPath = path.trim().trimStart('/')
            if (cleanOwner.isEmpty() || cleanRepo.isEmpty() || cleanPath.isEmpty()) return

            loadBlame(
                BlameLoadRequest(
                    owner = cleanOwner,
                    repo = cleanRepo,
                    path = cleanPath,
                    targetRef = current.activeRef,
                    fetchFileLines = current.priorRefStack.isNotEmpty(),
                    force = true,
                    isRefresh = isRefresh,
                ),
            )
        }

        internal fun openPriorBlame(
            owner: String,
            repo: String,
            path: String,
            parentSha: String,
        ) {
            val current = mutableUiState.value.blame
            val cleanParent = parentSha.trim()
            if (!current.isEnabled || cleanParent.isEmpty() || current.activeRef == cleanParent) return
            val cleanOwner = owner.trim()
            val cleanRepo = repo.trim()
            val cleanPath = path.trim().trimStart('/')
            if (cleanOwner.isEmpty() || cleanRepo.isEmpty() || cleanPath.isEmpty()) return

            val nextStack = (current.priorRefStack + current.activeRef).toImmutableList()
            val targetKey = blameCacheKey(cleanOwner, cleanRepo, cleanParent, cleanPath)
            mutableUiState.update { state ->
                state.copy(
                    blame =
                        state.blame.copy(
                            fileKey = targetKey,
                            activeRef = cleanParent,
                            priorRefStack = nextStack,
                        ),
                )
            }
            loadBlame(
                BlameLoadRequest(
                    owner = cleanOwner,
                    repo = cleanRepo,
                    path = cleanPath,
                    targetRef = cleanParent,
                    fetchFileLines = true,
                    force = false,
                ),
            )
        }

        internal fun stepBackPriorBlame(
            owner: String,
            repo: String,
            path: String,
        ) {
            val current = mutableUiState.value.blame
            if (!current.isEnabled || current.priorRefStack.isEmpty()) return
            val cleanOwner = owner.trim()
            val cleanRepo = repo.trim()
            val cleanPath = path.trim().trimStart('/')
            if (cleanOwner.isEmpty() || cleanRepo.isEmpty() || cleanPath.isEmpty()) return

            val previousRef = current.priorRefStack.last()
            val remainingStack = current.priorRefStack.dropLast(1).toImmutableList()
            val targetKey = blameCacheKey(cleanOwner, cleanRepo, previousRef, cleanPath)
            mutableUiState.update { state ->
                state.copy(
                    blame =
                        state.blame.copy(
                            fileKey = targetKey,
                            activeRef = previousRef,
                            priorRefStack = remainingStack,
                        ),
                )
            }
            loadBlame(
                BlameLoadRequest(
                    owner = cleanOwner,
                    repo = cleanRepo,
                    path = cleanPath,
                    targetRef = previousRef,
                    fetchFileLines = remainingStack.isNotEmpty(),
                    force = false,
                ),
            )
        }

        internal fun returnToOriginalBlameRef(
            owner: String,
            repo: String,
            path: String,
        ) {
            val current = mutableUiState.value.blame
            if (!current.isEnabled || current.priorRefStack.isEmpty()) return
            val cleanOwner = owner.trim()
            val cleanRepo = repo.trim()
            val cleanPath = path.trim().trimStart('/')
            if (cleanOwner.isEmpty() || cleanRepo.isEmpty() || cleanPath.isEmpty()) return

            val originalRef = current.baseRef.ifBlank { current.priorRefStack.first() }
            val targetKey = blameCacheKey(cleanOwner, cleanRepo, originalRef, cleanPath)
            mutableUiState.update { state ->
                state.copy(
                    blame =
                        state.blame.copy(
                            fileKey = targetKey,
                            activeRef = originalRef,
                            priorRefStack = persistentListOf(),
                        ),
                )
            }
            loadBlame(
                BlameLoadRequest(
                    owner = cleanOwner,
                    repo = cleanRepo,
                    path = cleanPath,
                    targetRef = originalRef,
                    fetchFileLines = false,
                    force = false,
                ),
            )
        }

        private fun disableBlame() {
            blameJob?.cancel()
            blameJob = null
            mutableUiState.update { it.copy(blame = BlameUiState()) }
        }

        private fun loadBlame(request: BlameLoadRequest) {
            val key = blameCacheKey(request.owner, request.repo, request.targetRef, request.path)
            val cached =
                if (request.force) {
                    null
                } else {
                    blameCache[key]?.takeUnless { request.fetchFileLines && it.overrideLines == null }
                }
            if (cached != null) {
                blameJob?.cancel()
                blameJob = null
                applyBlameUpdateIfActive(key) { blame ->
                    blame.copy(
                        ranges = cached.ranges,
                        overrideLines = if (request.fetchFileLines) cached.overrideLines else null,
                        isLoading = false,
                        isRefreshing = false,
                        error = null,
                    )
                }
                return
            }

            blameJob?.cancel()
            blameJob =
                scope.launch {
                    fetchAndApplyBlame(request = request, key = key)
                }
        }

        private suspend fun fetchAndApplyBlame(
            request: BlameLoadRequest,
            key: String,
        ) {
            applyBlameUpdateIfActive(key) { blame ->
                blame.copy(
                    ranges = if (request.isRefresh) blame.ranges else persistentListOf(),
                    overrideLines = if (request.isRefresh) blame.overrideLines else null,
                    isLoading = !request.isRefresh || blame.ranges.isEmpty(),
                    isRefreshing = request.isRefresh,
                    error = null,
                )
            }
            val (blameResult, linesResult) =
                coroutineScope {
                    val blameDeferred =
                        async {
                            repository.getRepoFileBlame(request.owner, request.repo, request.path, request.targetRef)
                        }
                    val linesDeferred = async { fetchHistoricalBlameLines(request) }
                    blameDeferred.await() to linesDeferred.await()
                }
            val failure = blameResult.exceptionOrNull() ?: linesResult.exceptionOrNull()
            if (failure != null) {
                val classified = GitHubErrorFormatter.classify(failure)
                applyBlameUpdateIfActive(key) { blame ->
                    blame.copy(
                        ranges = if (request.fetchFileLines) persistentListOf() else blame.ranges,
                        overrideLines = if (request.fetchFileLines) null else blame.overrideLines,
                        isLoading = false,
                        isRefreshing = false,
                        error = classified,
                    )
                }
                return
            }
            val immutableRanges = blameResult.getOrThrow().toImmutableList()
            val historicalLines = linesResult.getOrThrow()
            if (!request.fetchFileLines || historicalLines != null) {
                putBlameCache(key, CachedBlameEntry(ranges = immutableRanges, overrideLines = historicalLines))
            }
            applyBlameUpdateIfActive(key) { blame ->
                blame.copy(
                    ranges = immutableRanges,
                    overrideLines = historicalLines,
                    isLoading = false,
                    isRefreshing = false,
                    error = null,
                )
            }
        }

        private suspend fun fetchHistoricalBlameLines(request: BlameLoadRequest): Result<ImmutableList<String>?> {
            if (!request.fetchFileLines) return Result.success(null)
            return repository
                .getRepoFileContent(
                    owner = request.owner,
                    repo = request.repo,
                    path = request.path,
                    ref = request.targetRef,
                ).map { file -> file.lines.toImmutableList() }
        }

        private inline fun applyBlameUpdateIfActive(
            key: String,
            crossinline transform: (BlameUiState) -> BlameUiState,
        ) {
            mutableUiState.update { state ->
                if (!state.blame.isEnabled || state.blame.fileKey != key) {
                    state
                } else {
                    state.copy(blame = transform(state.blame))
                }
            }
        }

        private fun putBlameCache(
            key: String,
            entry: CachedBlameEntry,
        ) {
            blameCache[key] = entry
            while (blameCache.size > BLAME_CACHE_MAX_ENTRIES) {
                val eldestKey = blameCache.entries.firstOrNull()?.key ?: break
                blameCache.remove(eldestKey)
            }
        }
    }

internal fun blameCacheKey(
    owner: String,
    repo: String,
    ref: String,
    path: String,
): String = "${owner.trim()}/${repo.trim()}@${ref.trim().ifEmpty { "HEAD" }}:${path.trim().trimStart('/')}"

internal fun indexFilePaths(paths: List<String>): ImmutableList<IndexedFilePath> {
    if (paths.isEmpty()) return persistentListOf()
    return paths
        .map { path ->
            val pathLower = path.lowercase()
            IndexedFilePath(
                path = path,
                pathLower = pathLower,
                fileNameLower = pathLower.substringAfterLast('/'),
            )
        }.toImmutableList()
}

private class ScoredFilePath(
    val score: Int,
    val path: String,
)

private fun compareRankAsc(
    scoreA: Int,
    pathA: String,
    scoreB: Int,
    pathB: String,
): Int {
    val scoreCmp = scoreA.compareTo(scoreB)
    if (scoreCmp != 0) return scoreCmp
    val lengthCmp = pathA.length.compareTo(pathB.length)
    if (lengthCmp != 0) return lengthCmp
    return pathA.compareTo(pathB)
}

/**
 * Ranks repository file paths against a user query using instant fuzzy matching:
 * 1. Exact file name match
 * 2. File name prefix match
 * 3. File name substring match
 * 4. Full path substring match
 * 5. Ordered character subsequence match (fuzzy)
 */
internal fun filterAndRankFilePaths(
    paths: List<IndexedFilePath>,
    rawQuery: String,
    limit: Int = 100,
): List<String> {
    if (limit <= 0 || paths.isEmpty()) return emptyList()
    val query = rawQuery.trim().lowercase()
    if (query.isEmpty()) {
        val count = minOf(limit, paths.size)
        return List(count) { index -> paths[index].path }
    }

    // Bounded max-heap of size `limit`: worst of the current top-K stays at the head.
    val topK =
        PriorityQueue<ScoredFilePath>(limit) { a, b ->
            compareRankAsc(b.score, b.path, a.score, a.path)
        }

    for (i in paths.indices) {
        val entry = paths[i]
        val score = fuzzyPathScore(entry = entry, queryLower = query)
        if (score < 0) continue

        if (topK.size < limit) {
            topK.offer(ScoredFilePath(score = score, path = entry.path))
        } else {
            val worst = topK.peek()!!
            if (compareRankAsc(score, entry.path, worst.score, worst.path) < 0) {
                topK.poll()
                topK.offer(ScoredFilePath(score = score, path = entry.path))
            }
        }
    }

    if (topK.isEmpty()) return emptyList()
    val size = topK.size
    val result = MutableList(size) { "" }
    for (i in size - 1 downTo 0) {
        result[i] = topK.poll()!!.path
    }
    return result
}

private fun fuzzyPathScore(
    entry: IndexedFilePath,
    queryLower: String,
): Int {
    val fileNameLower = entry.fileNameLower
    if (fileNameLower == queryLower) return 0
    if (fileNameLower.startsWith(queryLower)) {
        return 10 + (fileNameLower.length - queryLower.length)
    }
    val fileNameIndex = fileNameLower.indexOf(queryLower)
    if (fileNameIndex >= 0) return 100 + fileNameIndex

    val pathLower = entry.pathLower
    val pathIndex = pathLower.indexOf(queryLower)
    if (pathIndex >= 0) return 300 + pathIndex

    // Ordered subsequence match
    var qi = 0
    var gaps = 0
    var lastMatch = -1
    for (i in pathLower.indices) {
        if (pathLower[i] == queryLower[qi]) {
            if (lastMatch >= 0 && i > lastMatch + 1) {
                gaps += (i - lastMatch - 1)
            }
            lastMatch = i
            qi++
            if (qi == queryLower.length) {
                return 600 + gaps
            }
        }
    }
    return -1
}
