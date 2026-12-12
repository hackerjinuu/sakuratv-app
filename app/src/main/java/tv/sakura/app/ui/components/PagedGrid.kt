package tv.sakura.app.ui.components

import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import tv.sakura.app.core.PagedState
import tv.sakura.app.core.data.Anime

/** Calls [onLoadMore] when the last visible item gets within [buffer] items of the end. */
@Composable
fun LazyGridState.OnNearEnd(buffer: Int = 8, onLoadMore: () -> Unit) {
    LaunchedEffect(this) {
        snapshotFlow {
            val info = layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && last >= info.totalItemsCount - buffer
        }.distinctUntilChanged().filter { it }.collect { onLoadMore() }
    }
}

@Composable
fun AnimeGrid(
    state: PagedState<Anime>,
    onAnime: (Anime, String) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    sharedPrefix: String,
    modifier: Modifier = Modifier,
    gridState: LazyGridState = rememberLazyGridState(),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    header: (@Composable () -> Unit)? = null,
    empty: @Composable () -> Unit = {},
) {
    gridState.OnNearEnd(onLoadMore = onLoadMore)
    LazyVerticalGrid(
        // Three posters across on phones, more on wider screens.
        columns = GridCells.Adaptive(104.dp),
        state = gridState,
        modifier = modifier.testTag("anime_grid"),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        if (header != null) item(key = "header", span = { GridItemSpan(maxLineSpan) }, contentType = "header") { header() }
        when {
            state.initialLoading -> items(9, key = { "sk$it" }, contentType = { "skeleton" }) { SiteAnimeCardSkeleton() }
            state.items.isEmpty() && state.error != null ->
                item(key = "error", span = { GridItemSpan(maxLineSpan) }) { ErrorState(state.error, onRetry) }
            state.items.isEmpty() -> item(key = "empty", span = { GridItemSpan(maxLineSpan) }) { empty() }
            else -> {
                items(state.items, key = { it.id }, contentType = { "card" }) { anime ->
                    val shared = "$sharedPrefix-${anime.id}"
                    SiteAnimeCard(anime, onClick = { onAnime(anime, shared) }, sharedKey = shared)
                }
                if (state.error != null) {
                    item(key = "pageError", span = { GridItemSpan(maxLineSpan) }) { ErrorState(state.error, onRetry) }
                }
                item(key = "more", span = { GridItemSpan(maxLineSpan) }, contentType = "more") { LoadingMore(state.loadingMore) }
            }
        }
    }
}
