package tv.sakura.app.feature.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tv.sakura.app.core.AppContainer
import tv.sakura.app.core.Load
import tv.sakura.app.core.data.Anime
import tv.sakura.app.core.data.HomeDashboard
import tv.sakura.app.core.data.WatchEvent
import tv.sakura.app.core.network.apiCall
import tv.sakura.app.core.network.userMessage
import tv.sakura.app.core.toLoad

/** The website's home tabs, in its order, with the list each one reads. */
enum class HomeTab(val label: String, val apiType: String) {
    Trending("Trending", "trending"),
    Latest("Latest", "latest"),
    TopRated("Top Rated", "top-rated"),
    Popular("Popular", "popular"),
}

@Immutable
data class TabList(
    val items: List<Anime> = emptyList(),
    /** Last page fetched from /anime/:type; 0 means only the dashboard preview so far. */
    val page: Int = 0,
    val hasMore: Boolean = true,
    val loadingMore: Boolean = false,
    val error: String? = null,
)

@Immutable
data class HomeState(
    val dashboard: Load<HomeDashboard> = Load.Loading,
    val continueWatching: List<WatchEvent> = emptyList(),
    val refreshing: Boolean = false,
    val tab: HomeTab = HomeTab.Trending,
    val lists: Map<HomeTab, TabList> = emptyMap(),
) {
    val current: TabList get() = lists[tab] ?: TabList()
}

class HomeViewModel(private val app: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state.asStateFlow()
    val session = app.session.state

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val messages: SharedFlow<String> = _messages

    private val pageJobs = HashMap<HomeTab, Job>()

    init {
        load(force = false)
        // Continue Watching follows the login state.
        viewModelScope.launch {
            app.session.state.distinctUntilChangedBy { it.isLoggedIn }.collect { loadHistory() }
        }
    }

    fun refresh() {
        _state.update { it.copy(refreshing = true) }
        load(force = true)
        viewModelScope.launch { loadHistory() }
    }

    fun retry() {
        _state.update { it.copy(dashboard = Load.Loading) }
        load(force = true)
    }

    private fun load(force: Boolean) = viewModelScope.launch {
        val result = app.anime.home(force)
        _state.update { s ->
            // Keep showing old content if a refresh fails.
            val next = if (result.isFailure && s.dashboard is Load.Ready) s.dashboard else result.toLoad()
            val d = result.getOrNull()
            val lists = if (d == null) s.lists else mapOf(
                HomeTab.Trending to TabList(d.trending),
                HomeTab.Latest to TabList(d.latest),
                HomeTab.TopRated to TabList(d.topRated),
                HomeTab.Popular to TabList(d.popular),
            )
            s.copy(dashboard = next, refreshing = false, lists = lists)
        }
    }

    fun selectTab(tab: HomeTab) {
        _state.update { it.copy(tab = tab) }
        if (_state.value.current.items.isEmpty()) loadMore()
    }

    /** Next page of the current tab (the website's "See More", here as endless scrolling). */
    fun loadMore() {
        val tab = _state.value.tab
        val list = _state.value.lists[tab] ?: TabList()
        if (!list.hasMore || list.loadingMore || pageJobs[tab]?.isActive == true) return
        setList(tab) { it.copy(loadingMore = true, error = null) }
        pageJobs[tab] = viewModelScope.launch {
            val page = list.page + 1
            app.anime.list(tab.apiType, page, 18).onSuccess { res ->
                setList(tab) { l ->
                    val seen = l.items.mapTo(HashSet()) { it.id }
                    val fresh = res.results.filter { seen.add(it.id) }
                    l.copy(
                        items = l.items + fresh,
                        page = page,
                        hasMore = res.results.isNotEmpty() && page < res.pagination.totalPages,
                        loadingMore = false,
                    )
                }
            }.onFailure { e -> setList(tab) { it.copy(loadingMore = false, error = e.userMessage) } }
        }
    }

    private fun setList(tab: HomeTab, transform: (TabList) -> TabList) =
        _state.update { s -> s.copy(lists = s.lists + (tab to transform(s.lists[tab] ?: TabList()))) }

    fun toggleWatchlist(anime: Anime) = viewModelScope.launch {
        app.session.toggleWatchlist(anime)
            .onSuccess { added -> _messages.emit(if (added) "Added to watchlist" else "Removed from watchlist") }
            .onFailure { _messages.emit("Failed to update watchlist.") }
    }

    fun toggleFavorite(anime: Anime) = viewModelScope.launch {
        app.session.toggleFavorite(anime)
            .onSuccess { added -> _messages.emit(if (added) "Added to favorites" else "Removed from favorites") }
            .onFailure { _messages.emit("Failed to update favorites.") }
    }

    private suspend fun loadHistory() {
        if (!app.session.isLoggedInNow) {
            _state.update { it.copy(continueWatching = emptyList()) }
            return
        }
        apiCall { app.api.history(12).history }.onSuccess { history ->
            // One entry per anime: the most recent episode.
            val latest = history.filter { it.animeId != null }.distinctBy { it.animeId!!.id }
            _state.update { it.copy(continueWatching = latest) }
        }
    }
}
