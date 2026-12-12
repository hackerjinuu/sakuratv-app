package tv.sakura.app.feature.detail

import tv.sakura.app.core.network.apiCall
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tv.sakura.app.core.AppContainer
import tv.sakura.app.core.data.Anime
import tv.sakura.app.core.network.userMessage

@Immutable
data class DetailState(
    /** Card data shown at once, replaced by the full record when it arrives. */
    val anime: Anime? = null,
    val fullLoaded: Boolean = false,
    val error: String? = null,
    /** Wide AniList banner art, when the show has one. */
    val banner: String? = null,
    /** The next episode's number and air time (unix seconds), for shows still airing. */
    val nextEpisode: Int? = null,
    val nextAiringAt: Long? = null,
    /** Watched share (0..1) per episode, from the viewer's history. */
    val progress: Map<Int, Float> = emptyMap(),
    /** The episode the viewer watched most recently. */
    val lastEpisode: Int? = null,
) {
    /** Where Play goes, and what it says: "Continue EP 5", "Play EP 6" or "Play". */
    fun playTarget(episodes: List<Int>): Pair<Int?, String> {
        val last = lastEpisode ?: return null to "Play"
        val done = (progress[last] ?: 0f) >= 0.9f
        if (!done) return last to "Continue EP $last"
        val next = episodes.firstOrNull { it > last }
        return if (next != null) next to "Play EP $next" else (episodes.firstOrNull() ?: 1) to "Watch again"
    }
}

class DetailViewModel(private val app: AppContainer, private val id: String) : ViewModel() {
    private val _state = MutableStateFlow(
        DetailState(
            anime = app.anime.preview(id),
            fullLoaded = app.anime.cachedDetail(id) != null,
            banner = app.aniListIds.getString("banner:$id", null),
        )
    )
    val state: StateFlow<DetailState> = _state.asStateFlow()
    val session = app.session.state

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val messages: SharedFlow<String> = _messages

    init {
        load()
        loadProgress()
    }

    /** Banner and next airing time from AniList; quietly does nothing if AniList is unreachable. */
    private fun loadArtwork(anime: Anime) {
        viewModelScope.launch {
            val media = runCatching { app.aniList.media(anime.anilistId, anime.malId) }.getOrNull() ?: return@launch
            app.aniListIds.edit().apply {
                if (media.id > 0) putInt(anime.id, media.id)
                media.bannerImage?.let { putString("banner:${anime.id}", it) }
            }.apply()
            _state.update {
                it.copy(
                    banner = media.bannerImage,
                    nextEpisode = media.nextAiringEpisode?.episode,
                    nextAiringAt = media.nextAiringEpisode?.airingAt,
                )
            }
        }
    }

    /** The viewer's progress on this show, from their recent history. */
    fun loadProgress() {
        if (!app.session.isLoggedIn()) return
        viewModelScope.launch {
            val events = apiCall { app.api.history(50) }.getOrNull()?.history.orEmpty().filter { it.animeId?.id == id }
            if (events.isEmpty()) return@launch
            _state.update { s ->
                s.copy(
                    progress = events.associate { e -> e.episodeNumber to (e.progress / 100.0).toFloat().coerceIn(0f, 1f) },
                    lastEpisode = events.first().episodeNumber,
                )
            }
        }
    }

    fun load() {
        _state.update { it.copy(error = null) }
        viewModelScope.launch {
            app.anime.detail(id)
                .onSuccess { a -> _state.update { it.copy(anime = a, fullLoaded = true) }; loadArtwork(a) }
                .onFailure { e -> _state.update { it.copy(error = e.userMessage) } }
        }
    }

    fun toggleWatchlist() = toggle(watchlist = true)
    fun toggleFavorite() = toggle(watchlist = false)

    private fun toggle(watchlist: Boolean) {
        val anime = _state.value.anime ?: return
        viewModelScope.launch {
            val result = if (watchlist) app.session.toggleWatchlist(anime) else app.session.toggleFavorite(anime)
            result.onSuccess { added ->
                _messages.emit(
                    when {
                        watchlist && added -> "Added to your watchlist"
                        watchlist -> "Removed from your watchlist"
                        added -> "Added to favorites"
                        else -> "Removed from favorites"
                    }
                )
            }.onFailure { _messages.emit(it.userMessage) }
        }
    }
}
