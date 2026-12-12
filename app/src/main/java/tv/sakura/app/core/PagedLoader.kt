package tv.sakura.app.core

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tv.sakura.app.core.network.userMessage

@Immutable
data class PagedState<T>(
    val items: List<T> = emptyList(),
    val initialLoading: Boolean = true,
    val loadingMore: Boolean = false,
    val endReached: Boolean = false,
    val error: String? = null,
    val total: Int? = null,
)

/** One page result: the items and how many pages exist. */
data class Page<T>(val items: List<T>, val totalPages: Int, val totalResults: Int? = null)

/** Infinite scrolling: loads page after page as the list nears its end. */
class PagedLoader<T>(
    private val scope: CoroutineScope,
    private val key: (T) -> Any,
    private val fetch: suspend (page: Int) -> Result<Page<T>>,
) {
    private val _state = MutableStateFlow(PagedState<T>())
    val state: StateFlow<PagedState<T>> = _state.asStateFlow()
    private var nextPage = 1
    private var job: Job? = null

    /** Start over (e.g. when the search changes). Cancels a page in flight. */
    fun reset() {
        job?.cancel()
        nextPage = 1
        _state.value = PagedState()
        load()
    }

    fun loadMore() {
        val s = _state.value
        if (s.initialLoading || s.loadingMore || s.endReached || s.error != null || job?.isActive == true) return
        load()
    }

    fun retry() {
        _state.update { it.copy(error = null, initialLoading = it.items.isEmpty()) }
        load()
    }

    private fun load() {
        val page = nextPage
        _state.update { it.copy(loadingMore = page > 1, error = null) }
        job = scope.launch {
            fetch(page).onSuccess { result ->
                nextPage = page + 1
                _state.update { s ->
                    // Pages can overlap when the catalogue changes; never show a card twice.
                    val seen = s.items.mapTo(HashSet(), key)
                    s.copy(
                        items = s.items + result.items.filter { seen.add(key(it)) },
                        initialLoading = false,
                        loadingMore = false,
                        endReached = page >= result.totalPages || result.items.isEmpty(),
                        total = result.totalResults,
                    )
                }
            }.onFailure { e ->
                _state.update { it.copy(initialLoading = false, loadingMore = false, error = e.userMessage) }
            }
        }
    }
}
