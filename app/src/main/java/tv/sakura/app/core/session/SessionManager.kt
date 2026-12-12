package tv.sakura.app.core.session

import android.content.Context
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import tv.sakura.app.core.data.Anime
import tv.sakura.app.core.data.FullProfile
import tv.sakura.app.core.data.User
import tv.sakura.app.core.network.AppJson
import tv.sakura.app.core.network.PersistentCookieJar
import tv.sakura.app.core.network.SakuraApi
import tv.sakura.app.core.network.SessionSignals
import tv.sakura.app.core.network.apiCall

@Immutable
data class SessionState(
    val isLoggedIn: Boolean = false,
    val user: User? = null,
    val watchlist: List<Anime> = emptyList(),
    val favorites: List<Anime> = emptyList(),
) {
    val watchlistIds: Set<String> = watchlist.mapTo(HashSet()) { it.id }
    val favoriteIds: Set<String> = favorites.mapTo(HashSet()) { it.id }
}

/**
 * Who is logged in, like the website's lib/profileStore.js. The session itself is
 * the httpOnly cookie in [PersistentCookieJar]; this only remembers *whether*
 * someone is logged in and their public profile, so screens can render at once.
 * The server stays the source of truth and is checked on launch.
 */
class SessionManager(
    context: Context,
    private val api: SakuraApi,
    private val cookieJar: PersistentCookieJar,
    private val scope: CoroutineScope,
) : SessionSignals {

    @Serializable
    private data class Saved(val isLoggedIn: Boolean = false, val user: User? = null)

    private val prefs = context.getSharedPreferences("profile", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(loadSaved())
    val state: StateFlow<SessionState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    /** One-off notices for the whole app, e.g. "your session ended". */
    val messages: SharedFlow<String> = _messages

    val isLoggedInNow: Boolean get() = _state.value.isLoggedIn

    private fun loadSaved(): SessionState {
        val saved = prefs.getString(KEY, null)
            ?.let { runCatching { AppJson.decodeFromString(Saved.serializer(), it) }.getOrNull() }
            ?: Saved()
        return SessionState(isLoggedIn = saved.isLoggedIn, user = saved.user)
    }

    private fun persist(state: SessionState) {
        val saved = Saved(state.isLoggedIn, state.user)
        prefs.edit().putString(KEY, AppJson.encodeToString(Saved.serializer(), saved)).apply()
    }

    private fun set(transform: (SessionState) -> SessionState) {
        _state.update(transform)
        persist(_state.value)
    }

    private fun clearLocal() {
        cookieJar.clear()
        set { SessionState() }
    }

    // ---- SessionSignals (called by the network layer) ----
    override fun isLoggedIn() = _state.value.isLoggedIn

    override fun onSessionEnded(code: String?) {
        if (!_state.value.isLoggedIn) return
        clearLocal()
        val message = when (code) {
            "ACCOUNT_BANNED" -> "Your account has been suspended."
            "SESSION_REVOKED" -> "You were logged out from another device."
            else -> "Your session ended. Please log in again."
        }
        scope.launch { _messages.emit(message) }
    }

    // ---- Account ----
    suspend fun login(email: String, password: String): Result<User> = apiCall {
        val res = api.login(buildJsonObject { put("email", email.trim()); put("password", password) })
        val user = res.user ?: error("Login failed")
        set { SessionState(isLoggedIn = true, user = user) }
        scope.launch { refreshProfile() }
        user
    }

    suspend fun register(username: String, email: String, password: String, confirm: String): Result<User> = apiCall {
        val res = api.register(buildJsonObject {
            put("username", username.trim()); put("email", email.trim())
            put("password", password); put("confirmPassword", confirm)
        })
        val user = res.user ?: error("Registration failed")
        set { SessionState(isLoggedIn = true, user = user) }
        user
    }

    /** Ends the session on the server (clears the cookies), then locally. */
    suspend fun logout() {
        apiCall { api.logout() }
        clearLocal()
    }

    suspend fun logoutEverywhere(): Result<Unit> = apiCall {
        api.logoutAll()
        clearLocal()
    }

    /** Loads the full profile; also confirms the session is still valid. */
    suspend fun refreshProfile(): Result<FullProfile> {
        if (!isLoggedIn()) return Result.failure(IllegalStateException("Not logged in"))
        val result = apiCall { api.fullProfile() }
        result.onSuccess { profile ->
            val p = profile.profile
            set { s ->
                s.copy(
                    user = (s.user ?: User()).copy(
                        id = p.id, username = p.username, email = p.email ?: s.user?.email,
                        xp = p.xp, level = p.level, badges = p.badges, profileImage = p.profileImage,
                        nameTag = p.nameTag, emailVerified = p.isEmailVerified,
                        totalComments = p.totalComments, totalReplies = p.totalReplies, createdAt = p.createdAt,
                    ),
                    watchlist = profile.watchlist,
                    favorites = profile.favorites,
                )
            }
        }.onFailure { e ->
            if ((e as? tv.sakura.app.core.network.ApiException)?.status == 401) clearLocal()
        }
        return result
    }

    fun updateUser(transform: (User) -> User) = set { s -> s.copy(user = s.user?.let(transform)) }

    // ---- Lists (optimistic, rolled back on failure; profileStore.toggleList) ----
    suspend fun toggleWatchlist(anime: Anime): Result<Boolean> = toggle(anime, isWatchlist = true)
    suspend fun toggleFavorite(anime: Anime): Result<Boolean> = toggle(anime, isWatchlist = false)

    private suspend fun toggle(anime: Anime, isWatchlist: Boolean): Result<Boolean> {
        if (!isLoggedIn() || anime.id.isBlank()) return Result.failure(IllegalStateException("Log in to save anime."))
        val before = _state.value
        val list = if (isWatchlist) before.watchlist else before.favorites
        val isIn = list.any { it.id == anime.id }
        val next = if (isIn) list.filterNot { it.id == anime.id } else listOf(anime) + list
        set { if (isWatchlist) it.copy(watchlist = next) else it.copy(favorites = next) }
        return apiCall {
            if (isIn) {
                if (isWatchlist) api.removeFromWatchlist(anime.id) else api.removeFromFavorites(anime.id)
            } else {
                val body = buildJsonObject { put("animeId", anime.id) }
                val res = if (isWatchlist) api.addToWatchlist(body) else api.addToFavorites(body)
                res.anime?.let { full ->
                    set { s ->
                        val replace = { l: List<Anime> -> l.map { if (it.id == full.id) full else it } }
                        if (isWatchlist) s.copy(watchlist = replace(s.watchlist)) else s.copy(favorites = replace(s.favorites))
                    }
                }
            }
            !isIn
        }.onFailure {
            set { s -> if (isWatchlist) s.copy(watchlist = before.watchlist) else s.copy(favorites = before.favorites) }
        }
    }

    private companion object { const val KEY = "profile-storage" }
}
