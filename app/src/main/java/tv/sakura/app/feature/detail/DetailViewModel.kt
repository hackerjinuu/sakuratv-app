package tv.sakura.app.feature.detail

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
)

class DetailViewModel(private val app: AppContainer, private val id: String) : ViewModel() {
    private val _state = MutableStateFlow(
        DetailState(anime = app.anime.preview(id), fullLoaded = app.anime.cachedDetail(id) != null)
    )
    val state: StateFlow<DetailState> = _state.asStateFlow()
    val session = app.session.state

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val messages: SharedFlow<String> = _messages

    init { load() }

    fun load() {
        _state.update { it.copy(error = null) }
        viewModelScope.launch {
            app.anime.detail(id)
                .onSuccess { a -> _state.update { it.copy(anime = a, fullLoaded = true) } }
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
