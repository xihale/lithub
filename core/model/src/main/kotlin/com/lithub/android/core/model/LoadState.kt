package com.lithub.android.core.model

/**
 * Shared load-state contract across LitHub screens and sections.
 *
 * Explicitly distinguishes initial loading, ready content, true empty state,
 * full error with no cached data, and stale cached content with an inline error.
 */
sealed interface LoadState<out T> {
    /** Initial load with no cached data available yet. */
    data object Loading : LoadState<Nothing>

    /** Ready content, optionally revalidating in the background. */
    data class Content<T>(
        val data: T,
        override val isRefreshing: Boolean = false,
    ) : LoadState<T>

    /** Load completed successfully with no items to display. */
    data object Empty : LoadState<Nothing>

    /** Load failed and no cached data is available to display. */
    data class Error(
        val message: String,
        val error: GitHubError? = null,
    ) : LoadState<Nothing>

    /** Cached data remains visible and interactive while reporting a refresh failure. */
    data class StaleContent<T>(
        val data: T,
        val errorMessage: String,
        override val isRefreshing: Boolean = false,
        val error: GitHubError? = null,
    ) : LoadState<T>

    val dataOrNull: T?
        get() =
            when (this) {
                is Content -> data
                is StaleContent -> data
                Loading, Empty, is Error -> null
            }

    val errorMessageOrNull: String?
        get() =
            when (this) {
                is Error -> message
                is StaleContent -> errorMessage
                Loading, Empty, is Content -> null
            }

    val githubErrorOrNull: GitHubError?
        get() =
            when (this) {
                is Error -> error
                is StaleContent -> error
                Loading, Empty, is Content -> null
            }

    val isLoading: Boolean
        get() = this is Loading

    val isRefreshing: Boolean
        get() = false

    val hasData: Boolean
        get() = dataOrNull != null
}

/**
 * Transitions the current [LoadState] to a loading/refreshing state while preserving
 * any already-cached data on screen.
 */
fun <T> LoadState<T>.toLoadingOrRefreshing(): LoadState<T> =
    when (this) {
        is LoadState.Content -> copy(isRefreshing = true)
        is LoadState.StaleContent -> LoadState.Content(data = data, isRefreshing = true)
        LoadState.Loading, LoadState.Empty, is LoadState.Error -> LoadState.Loading
    }

/**
 * Transitions to [LoadState.Empty] when [isEmpty] returns true, or [LoadState.Content] otherwise.
 */
fun <T> loadStateOfSuccess(
    data: T,
    isEmpty: (T) -> Boolean = { false },
): LoadState<T> =
    if (isEmpty(data)) {
        LoadState.Empty
    } else {
        LoadState.Content(data = data, isRefreshing = false)
    }

/**
 * Transitions to [LoadState.StaleContent] if cached data is already present, or [LoadState.Error]
 * when no cached data is available.
 */
fun <T> LoadState<T>.toFailure(
    errorMessage: String,
    error: GitHubError? = null,
): LoadState<T> =
    when (this) {
        is LoadState.Content ->
            LoadState.StaleContent(
                data = data,
                errorMessage = errorMessage,
                isRefreshing = false,
                error = error,
            )
        is LoadState.StaleContent ->
            copy(
                errorMessage = errorMessage,
                isRefreshing = false,
                error = error,
            )
        LoadState.Loading, LoadState.Empty, is LoadState.Error -> LoadState.Error(errorMessage, error)
    }

fun <T> LoadState<T>.toFailure(error: GitHubError): LoadState<T> =
    toFailure(
        errorMessage =
            GitHubErrorFormatter.run {
                error.defaultEnglish()
            },
        error = error,
    )
