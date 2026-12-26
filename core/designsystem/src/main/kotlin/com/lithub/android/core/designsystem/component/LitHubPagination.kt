package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.R
import com.lithub.android.core.designsystem.theme.LitHubControlShape
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.GitHubError
import kotlinx.coroutines.flow.distinctUntilChanged

@Immutable
data class LitHubPaginationState(
    val hasMore: Boolean,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadMoreError: GitHubError? = null,
    val hasLoadedAdditionalPage: Boolean = false,
)

@Composable
fun LitHubPaginationEffect(
    listState: LazyListState,
    itemCount: Int,
    state: LitHubPaginationState,
    onLoadMore: () -> Unit,
    prefetchDistance: Int = 4,
    enabled: Boolean = true,
) {
    val currentOnLoadMore by rememberUpdatedState(onLoadMore)
    LaunchedEffect(
        listState,
        itemCount,
        state.hasMore,
        state.isLoading,
        state.isLoadingMore,
        state.loadMoreError,
        prefetchDistance,
        enabled,
    ) {
        if (
            !enabled ||
            !state.hasMore ||
            state.isLoading ||
            state.isLoadingMore ||
            state.loadMoreError != null ||
            itemCount <= 0
        ) {
            return@LaunchedEffect
        }
        snapshotFlow {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            totalItems > 0 && lastVisible >= (totalItems - prefetchDistance).coerceAtLeast(0)
        }.distinctUntilChanged()
            .collect { nearBottom ->
                if (nearBottom) {
                    currentOnLoadMore()
                }
            }
    }
}

@Composable
fun LitHubPaginationFooter(
    state: LitHubPaginationState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    loadingLabel: String = stringResource(R.string.designsystem_pagination_loading_more),
    retryLabel: String = stringResource(R.string.designsystem_pagination_retry),
    endOfListLabel: String? = null,
    verticalPadding: Dp = 14.dp,
) {
    val extended = LitHubTheme.extendedColors
    val showEndOfList = !state.hasMore && state.hasLoadedAdditionalPage && !endOfListLabel.isNullOrBlank()
    when {
        state.isLoadingMore -> {
            LitHubPaginationLoadingFooter(
                modifier = modifier,
                label = loadingLabel,
                verticalPadding = verticalPadding,
                textStyle = MaterialTheme.typography.labelMedium,
                textColor = extended.textTertiary,
                indicatorColor = MaterialTheme.colorScheme.primary,
            )
        }
        state.loadMoreError != null -> {
            val errorVerticalPadding = (verticalPadding - 6.dp).coerceAtLeast(4.dp)
            Row(
                modifier =
                    modifier
                        .fillMaxWidth()
                        .padding(
                            start = 16.dp,
                            end = 8.dp,
                            top = errorVerticalPadding,
                            bottom = errorVerticalPadding,
                        ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                Text(
                    text = state.loadMoreError.asString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                TextButton(
                    onClick = onRetry,
                    shape = LitHubControlShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    colors =
                        ButtonDefaults.textButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = MaterialTheme.colorScheme.primary,
                        ),
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                ) {
                    Text(
                        text = retryLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                    )
                }
            }
        }
        showEndOfList -> {
            Box(
                modifier =
                    modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = verticalPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = endOfListLabel.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = extended.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

fun LazyListScope.litHubPaginationFooter(
    state: LitHubPaginationState,
    onRetry: () -> Unit,
    key: Any = "lithub_pagination_footer",
    contentType: Any = "pagination_footer",
    loadingLabel: String? = null,
    retryLabel: String? = null,
    endOfListLabel: String? = null,
    verticalPadding: Dp = 14.dp,
    modifier: Modifier = Modifier,
) {
    val showEndOfList = !state.hasMore && state.hasLoadedAdditionalPage && !endOfListLabel.isNullOrBlank()
    if (!state.isLoadingMore && state.loadMoreError == null && !showEndOfList) {
        return
    }
    item(key = key, contentType = contentType) {
        LitHubPaginationFooter(
            state = state,
            onRetry = onRetry,
            modifier = modifier,
            loadingLabel = loadingLabel ?: stringResource(R.string.designsystem_pagination_loading_more),
            retryLabel = retryLabel ?: stringResource(R.string.designsystem_pagination_retry),
            endOfListLabel = endOfListLabel,
            verticalPadding = verticalPadding,
        )
    }
}
