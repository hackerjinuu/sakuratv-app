package tv.sakura.app.feature.profile

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import tv.sakura.app.core.AppContainer
import tv.sakura.app.core.Load
import tv.sakura.app.core.data.Anime
import tv.sakura.app.core.data.FullProfile
import tv.sakura.app.core.data.WatchEvent
import tv.sakura.app.core.network.apiCall
import tv.sakura.app.core.network.userMessage
import tv.sakura.app.core.toLoad

@Immutable
data class ProfileState(
    val profile: Load<FullProfile> = Load.Loading,
    val history: List<WatchEvent> = emptyList(),
    val refreshing: Boolean = false,
    val claiming: String? = null,
)

class ProfileViewModel(private val app: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(ProfileState())
    val state: StateFlow<ProfileState> = _state.asStateFlow()
    val session = app.session.state

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val messages: SharedFlow<String> = _messages

    init {
        viewModelScope.launch {
            app.session.state.distinctUntilChangedBy { it.isLoggedIn }.collect { if (it.isLoggedIn) load() }
        }
    }

    fun load() = viewModelScope.launch {
        if (_state.value.profile !is Load.Ready) _state.update { it.copy(profile = Load.Loading) }
        val result = app.session.refreshProfile()
        _state.update { s ->
            s.copy(
                profile = if (result.isFailure && s.profile is Load.Ready) s.profile else result.toLoad(),
                refreshing = false,
            )
        }
        apiCall { app.api.history(50).history }.onSuccess { h -> _state.update { it.copy(history = h.filter { e -> e.animeId != null }) } }
    }

    fun refresh() {
        _state.update { it.copy(refreshing = true) }
        load()
    }

    fun remove(anime: Anime, watchlist: Boolean) = viewModelScope.launch {
        val r = if (watchlist) app.session.toggleWatchlist(anime) else app.session.toggleFavorite(anime)
        r.onSuccess { _messages.emit(if (watchlist) "Removed from watchlist" else "Removed from favorites") }
            .onFailure { _messages.emit(it.userMessage) }
    }

    fun claim(badge: String) = viewModelScope.launch {
        _state.update { it.copy(claiming = badge) }
        apiCall { app.api.claimReward(buildJsonObject { put("badgeName", badge) }) }
            .onSuccess { _messages.emit(it.message ?: "Reward claimed!"); load() }
            .onFailure { _messages.emit(it.userMessage) }
        _state.update { it.copy(claiming = null) }
    }

    fun setTag(milestone: String) = viewModelScope.launch {
        apiCall { app.api.setNameTag(buildJsonObject { put("newTag", milestone) }) }
            .onSuccess { _messages.emit("Name tag updated"); load() }
            .onFailure { _messages.emit(it.userMessage) }
    }

    fun logout(onDone: () -> Unit) = viewModelScope.launch {
        app.session.logout()
        _state.value = ProfileState()
        onDone()
    }
}
