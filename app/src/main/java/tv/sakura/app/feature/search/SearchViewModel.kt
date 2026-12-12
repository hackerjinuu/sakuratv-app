package tv.sakura.app.feature.search

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tv.sakura.app.core.AppContainer
import tv.sakura.app.core.Page
import tv.sakura.app.core.PagedLoader
import tv.sakura.app.core.data.Anime
import tv.sakura.app.core.data.Genre

enum class SortOption(val apiValue: String, val label: String) {
    Popularity("popularity", "Popular"),
    Trending("trending", "Trending"),
    Score("score", "Top Rated"),
    Latest("latest", "Latest"),
}

val TYPES = listOf("All", "TV", "TV Short", "Movie", "OVA", "ONA", "Special")
val STATUSES = listOf("All", "Finished Airing", "Currently Airing", "Not yet aired")

@Immutable
data class SearchFilters(
    val genres: Set<String> = emptySet(),
    val type: String = "All",
    val status: String = "All",
    val year: Int? = null,
    val minScore: Int = 0,
    val sort: SortOption = SortOption.Popularity,
) {
    val activeCount: Int
        get() = genres.size + (if (type != "All") 1 else 0) + (if (status != "All") 1 else 0) +
            (if (year != null) 1 else 0) + (if (minScore > 0) 1 else 0)
}

@Immutable
data class SearchUi(
    val query: String = "",
    val filters: SearchFilters = SearchFilters(),
    val gridView: Boolean = true,
    val genres: List<Genre> = emptyList(),
)

class SearchViewModel(private val app: AppContainer, initialQuery: String, initialGenre: String) : ViewModel() {
    private val _ui = MutableStateFlow(
        SearchUi(
            query = initialQuery,
            filters = SearchFilters(genres = if (initialGenre.isBlank()) emptySet() else setOf(initialGenre)),
        )
    )
    val ui: StateFlow<SearchUi> = _ui.asStateFlow()

    val loader = PagedLoader<Anime>(viewModelScope, key = { it.id }) { page ->
        app.anime.search(params(page)).map { Page(it.results, it.pagination.totalPages, it.pagination.totalResults) }
    }

    init {
        loader.reset()
        viewModelScope.launch {
            app.anime.genres().onSuccess { list -> _ui.update { it.copy(genres = list.take(40)) } }
        }
        // Typing searches after a short pause; filter changes search at once.
        @OptIn(FlowPreview::class)
        viewModelScope.launch {
            _ui.map { it.query.trim() }.distinctUntilChanged().drop(1).debounce(350).collect { loader.reset() }
        }
    }

    private fun params(page: Int): Map<String, String> {
        val s = _ui.value
        val f = s.filters
        return buildMap {
            put("page", page.toString())
            put("limit", "24")
            put("sort", f.sort.apiValue)
            s.query.trim().takeIf { it.isNotEmpty() }?.let { put("q", it) }
            if (f.genres.isNotEmpty()) put("genre", f.genres.joinToString(","))
            if (f.type != "All") put("type", f.type)
            if (f.status != "All") put("status", f.status)
            f.year?.let { put("year", it.toString()) }
            if (f.minScore > 0) put("score", f.minScore.toString())
        }
    }

    fun setQuery(q: String) = _ui.update { it.copy(query = q.take(100)) }

    fun setFilters(filters: SearchFilters) {
        if (filters == _ui.value.filters) return
        _ui.update { it.copy(filters = filters) }
        loader.reset()
    }

    fun toggleView() = _ui.update { it.copy(gridView = !it.gridView) }
}
