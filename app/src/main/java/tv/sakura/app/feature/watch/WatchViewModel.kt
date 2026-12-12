package tv.sakura.app.feature.watch

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import tv.sakura.app.core.AppContainer
import tv.sakura.app.core.Load
import tv.sakura.app.core.data.Anime
import tv.sakura.app.core.data.Character
import tv.sakura.app.core.data.Comment
import tv.sakura.app.core.data.StreamSource
import tv.sakura.app.core.data.VotesResponse
import tv.sakura.app.core.network.apiCall
import tv.sakura.app.core.network.userMessage
import tv.sakura.app.core.toLoad

@Immutable
data class WatchState(
    val anime: Anime? = null,
    val animeError: String? = null,
    val episode: Int = 0,
    val sources: Load<List<StreamSource>> = Load.Loading,
    /** The audio track the viewer picked; "hindi" first, like the website. */
    val selectedTrack: String = "hindi",
    val currentId: String? = null,
    val failedIds: Set<String> = emptySet(),
    /** The player is up (the website's showRealPlayer); before that a poster with a play button. */
    val started: Boolean = false,
    /** Waiting for the player page to load; after 15 s the next server is tried. */
    val playerLoading: Boolean = false,
    val autoPlay: Boolean = false,
    val autoNext: Boolean = true,
    val autoSkip: Boolean = false,
    /** Where the viewer left off (seconds), from /user/progress. */
    val savedTime: Int = 0,
    val skipNotice: String? = null,
    val comments: Load<List<Comment>> = Load.Loading,
    val posting: Boolean = false,
    val votes: VotesResponse? = null,
    val characters: List<Character> = emptyList(),
) {
    /** Episode numbers from the catalogue; a movie or a show without a list has episode 1. */
    val episodes: List<Int>
        get() = anime?.episodesList?.mapNotNull { it.number }?.distinct()?.sorted()?.ifEmpty { null }
            ?: anime?.episodes?.takeIf { it > 0 }?.let { (1..it).toList() }
            ?: listOf(1)
    val episodeTitle: String?
        get() = anime?.episodesList?.firstOrNull { it.number == episode }?.title
            ?.takeIf { it.isNotBlank() && it != "Unknown Title" }

    private val all: List<StreamSource> get() = sources.dataOrNull.orEmpty()

    /** The picked track if it has servers, else Hindi, then Sub, then Dub. */
    val activeTrack: String
        get() = if (all.any { it.track == selectedTrack }) selectedTrack
        else listOf("hindi", "sub", "dub").firstOrNull { t -> all.any { it.track == t } } ?: selectedTrack

    val trackSources: List<StreamSource> get() = activeTrack.let { t -> all.filter { it.track == t } }
    fun trackCount(track: String) = all.count { it.track == track }

    /** The chosen server in the active track, or else the first one that hasn't failed. */
    val currentSource: StreamSource?
        get() = trackSources.let { list -> list.firstOrNull { it.id == currentId } ?: list.firstOrNull { it.id !in failedIds } }

    val allFailed: Boolean get() = trackSources.isNotEmpty() && trackSources.all { it.id in failedIds }
}

class WatchViewModel(private val app: AppContainer, private val id: String, requestedEpisode: Int) : ViewModel() {
    private val prefs = app.playerPrefs
    private val _state = MutableStateFlow(
        WatchState(
            anime = app.anime.cachedDetail(id) ?: app.anime.preview(id),
            episode = requestedEpisode.coerceAtLeast(1),
            autoPlay = prefs.getBoolean("autoPlay", false),
            autoNext = prefs.getBoolean("autoNext", true),
            autoSkip = prefs.getBoolean("autoSkip", false),
        )
    )
    val state: StateFlow<WatchState> = _state.asStateFlow()
    val session = app.session.state

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val messages: SharedFlow<String> = _messages

    private var sourcesJob: Job? = null
    private var commentsJob: Job? = null

    init {
        loadAnime(requestedEpisode)
        viewModelScope.launch {
            app.anime.characters(id).onSuccess { list -> _state.update { it.copy(characters = list) } }
        }
        loadVotes()
    }

    private fun loadAnime(requestedEpisode: Int) = viewModelScope.launch {
        _state.update { it.copy(animeError = null) }
        app.anime.detail(id).onSuccess { anime ->
            _state.update { it.copy(anime = anime) }
            // Like the website: the requested episode if it exists, else the first one.
            val episodes = _state.value.episodes
            val ep = if (requestedEpisode in episodes) requestedEpisode else episodes.first()
            selectEpisode(ep, force = true)
        }.onFailure { e -> _state.update { it.copy(animeError = e.userMessage) } }
    }

    fun retryAnime() = loadAnime(_state.value.episode)

    /** Set when the episode changes because the last one ended with Auto Next on. */
    private var keepPlaying = false

    fun selectEpisode(ep: Int, force: Boolean = false) {
        if (!force && ep == _state.value.episode && _state.value.sources !is Load.Failed) return
        flushProgress()
        // Like the website: the player stays up for the next episode with Auto Play, or after Auto Next.
        val play = keepPlaying || _state.value.autoPlay
        keepPlaying = false
        _state.update {
            it.copy(
                episode = ep, currentId = null, failedIds = emptySet(), started = play, playerLoading = play,
                savedTime = 0, skipNotice = null,
            )
        }
        loadSources()
        loadComments()
        recordHistory(ep)
        loadProgress(ep)
    }

    fun nextEpisode() = neighbour(+1)
    fun previousEpisode() = neighbour(-1)
    private fun neighbour(step: Int) {
        val s = _state.value
        val i = s.episodes.indexOf(s.episode)
        s.episodes.getOrNull(i + step)?.let { selectEpisode(it) }
    }
    val hasNext: Boolean get() = _state.value.let { s -> s.episodes.indexOf(s.episode) in 0 until s.episodes.lastIndex }

    /** "Try again" after every server failed: forget the failures and ask for servers again. */
    fun retrySources() {
        _state.update { it.copy(failedIds = emptySet(), currentId = null, started = false, playerLoading = false) }
        loadSources()
    }

    private fun loadSources() {
        val anime = _state.value.anime ?: return
        val ep = _state.value.episode
        sourcesJob?.cancel()
        _state.update { it.copy(sources = Load.Loading) }
        sourcesJob = viewModelScope.launch {
            // Same 20 second limit as useEpisodeSources.js.
            val result = withTimeoutOrNull(20_000) { app.anime.sources(anime, ep) }
            val load = when {
                result == null -> Load.Failed("Video servers took too long to answer.")
                result.isFailure -> Load.Failed("Video servers are unavailable. Please retry.")
                else -> result.toLoad()
            }
            _state.update { it.copy(sources = load) }
            if (_state.value.started) startLoadTimer()
        }
    }

    fun play() {
        if (_state.value.currentSource == null) return
        _state.update { it.copy(started = true, playerLoading = true) }
        startLoadTimer()
    }

    fun selectServer(id: String) {
        _state.update { it.copy(currentId = id, failedIds = it.failedIds - id, playerLoading = it.started) }
        startLoadTimer()
    }

    fun selectTrack(track: String) {
        _state.update { s ->
            val first = s.sources.dataOrNull.orEmpty().let { all ->
                all.firstOrNull { it.track == track && it.id !in s.failedIds } ?: all.firstOrNull { it.track == track }
            }
            s.copy(selectedTrack = track, currentId = first?.id, playerLoading = s.started && first != null)
        }
        startLoadTimer()
    }

    // ---- Player loading: a cross-origin player can't report errors, so one that hasn't
    // loaded in 15 s counts as failed and the next server is tried (VideoPlayerSection.jsx).
    private var loadTimer: Job? = null

    private fun startLoadTimer() {
        loadTimer?.cancel()
        val s = _state.value
        if (!s.started || !s.playerLoading) return
        val current = s.currentSource?.id ?: return
        loadTimer = viewModelScope.launch {
            delay(15_000)
            markServerFailed(current)
        }
    }

    fun onPlayerLoaded() {
        loadTimer?.cancel()
        _state.update { it.copy(playerLoading = false) }
    }

    fun markServerFailed(failedId: String?) {
        failedId ?: return
        _state.update { s ->
            val failed = s.failedIds + failedId
            val next = s.trackSources.firstOrNull { it.id != failedId && it.id !in failed }
            if (next != null) s.copy(failedIds = failed, currentId = next.id, playerLoading = true)
            else s.copy(failedIds = failed, started = false, playerLoading = false)
        }
        startLoadTimer()
    }

    // ---- Auto Play / Auto Next / Auto Skip ----
    fun setAutoPlay(on: Boolean) { prefs.edit().putBoolean("autoPlay", on).apply(); _state.update { it.copy(autoPlay = on) } }
    fun setAutoNext(on: Boolean) { prefs.edit().putBoolean("autoNext", on).apply(); _state.update { it.copy(autoNext = on) } }
    fun setAutoSkip(on: Boolean) { prefs.edit().putBoolean("autoSkip", on).apply(); _state.update { it.copy(autoSkip = on) } }

    fun onSkipped(outro: Boolean) {
        _state.update { it.copy(skipNotice = if (outro) "Skipped outro" else "Skipped intro") }
        viewModelScope.launch {
            delay(3000)
            _state.update { it.copy(skipNotice = null) }
        }
    }

    /** The Zokoanime player finished the episode: count it as watched, then maybe go on. */
    fun onEnded(autoNextFromPlayer: Boolean?) {
        val d = pending?.second ?: lastDuration
        if (d > 0) saveProgress(d, d, immediate = true)
        if ((autoNextFromPlayer ?: _state.value.autoNext) && hasNext) {
            keepPlaying = true
            nextEpisode()
        }
    }

    // ---- Watch progress (Zokoanime reports the playback position) ----
    private var lastSavedAt = 0L
    private var pending: Pair<Double, Double>? = null
    private var lastDuration = 0.0

    private fun loadProgress(ep: Int) {
        if (!app.session.isLoggedInNow) return
        viewModelScope.launch {
            apiCall { app.api.progress(id, ep) }.onSuccess { p ->
                if (_state.value.episode == ep && p.currentTime > 0) _state.update { it.copy(savedTime = p.currentTime.toInt()) }
            }
        }
    }

    fun saveProgress(currentTime: Double, duration: Double, immediate: Boolean = false) {
        if (!app.session.isLoggedInNow || !currentTime.isFinite()) return
        val fallback = _state.value.anime?.episodesList?.firstOrNull { it.number == _state.value.episode }?.durationSeconds?.toDouble() ?: 0.0
        val total = if (duration.isFinite() && duration > 0) duration else fallback
        pending = currentTime to total
        if (total > 0) lastDuration = total
        val now = System.currentTimeMillis()
        if (!immediate && now - lastSavedAt < 20_000) return
        lastSavedAt = now
        send(_state.value.episode)
    }

    private fun flushProgress() {
        send(_state.value.episode)
        lastDuration = 0.0
    }

    /** Paused: save the position now instead of waiting for the 20 second throttle. */
    fun flushProgressNow() {
        lastSavedAt = System.currentTimeMillis()
        send(_state.value.episode)
    }

    private fun send(ep: Int) {
        val (t, d) = pending ?: return
        pending = null
        if (ep < 1) return
        app.appScope.launch {
            apiCall {
                app.api.saveProgress(id, ep, buildJsonObject { put("currentTime", t.toInt()); put("duration", d.toInt()) })
            }
        }
    }

    override fun onCleared() = flushProgress()

    private fun recordHistory(ep: Int) {
        if (!app.session.isLoggedInNow) return
        viewModelScope.launch {
            apiCall { app.api.recordHistory(buildJsonObject { put("animeId", id); put("episode", ep) }) }
        }
    }

    // ---- Comments ----
    fun loadComments() {
        val ep = _state.value.episode
        commentsJob?.cancel()
        _state.update { it.copy(comments = Load.Loading) }
        commentsJob = viewModelScope.launch {
            val result = apiCall { app.api.comments(id, ep).comments }
            _state.update { it.copy(comments = result.toLoad()) }
        }
    }

    fun postComment(text: String, spoiler: Boolean, onDone: () -> Unit) {
        val content = text.trim()
        if (content.isEmpty() || _state.value.posting) return
        _state.update { it.copy(posting = true) }
        viewModelScope.launch {
            apiCall {
                app.api.postComment(id, _state.value.episode, buildJsonObject { put("content", content); put("isSpoiler", spoiler) }).comment
            }.onSuccess { comment ->
                if (comment != null) updateComments { listOf(comment) + it }
                onDone()
                _messages.emit("Comment posted (+5 XP)")
            }.onFailure { _messages.emit(it.userMessage) }
            _state.update { it.copy(posting = false) }
        }
    }

    fun postReply(commentId: String, text: String, onDone: () -> Unit) {
        val content = text.trim()
        if (content.isEmpty()) return
        viewModelScope.launch {
            apiCall {
                app.api.postReply(commentId, buildJsonObject { put("content", content); put("isSpoiler", false) }).comment
            }.onSuccess { updated ->
                if (updated != null) updateComments { list -> list.map { if (it.id == commentId) updated else it } }
                onDone()
            }.onFailure { _messages.emit(it.userMessage) }
        }
    }

    /** Optimistic like toggle, reverted if the server says no. */
    fun likeComment(commentId: String) {
        val me = app.session.state.value.user?.id ?: return
        val toggle: (List<String>) -> List<String> = { if (me in it) it - me else it + me }
        updateComments { list -> list.map { if (it.id == commentId) it.copy(likes = toggle(it.likes)) else it } }
        viewModelScope.launch {
            apiCall { app.api.likeComment(commentId) }.onFailure {
                updateComments { list -> list.map { if (it.id == commentId) it.copy(likes = toggle(it.likes)) else it } }
                _messages.emit(it.userMessage)
            }
        }
    }

    fun likeReply(commentId: String, replyId: String) {
        val me = app.session.state.value.user?.id ?: return
        val toggle: (List<String>) -> List<String> = { if (me in it) it - me else it + me }
        val apply = {
            updateComments { list ->
                list.map { c ->
                    if (c.id != commentId) c
                    else c.copy(replies = c.replies.map { r -> if (r.id == replyId) r.copy(likes = toggle(r.likes)) else r })
                }
            }
        }
        apply()
        viewModelScope.launch {
            apiCall { app.api.likeReply(commentId, replyId) }.onFailure { apply(); _messages.emit(it.userMessage) }
        }
    }

    private fun updateComments(transform: (List<Comment>) -> List<Comment>) = _state.update { s ->
        val list = s.comments.dataOrNull ?: emptyList()
        s.copy(comments = Load.Ready(transform(list)))
    }

    // ---- Votes ----
    private fun loadVotes() = viewModelScope.launch {
        apiCall { app.api.votes(id) }.onSuccess { v -> _state.update { it.copy(votes = v) } }
    }

    fun vote(type: String) {
        val before = _state.value.votes ?: VotesResponse()
        if (before.userVote == type) return
        // Move the user's vote in the counts right away.
        val counts = before.voteCounts.let { c ->
            fun adj(key: String, v: Int) = v + (if (key == type) 1 else 0) - (if (key == before.userVote) 1 else 0)
            c.copy(
                bad = adj("bad", c.bad), good = adj("good", c.good), excellent = adj("excellent", c.excellent),
                total = c.total + if (before.userVote == null) 1 else 0,
            )
        }
        _state.update { it.copy(votes = VotesResponse(counts, type)) }
        viewModelScope.launch {
            apiCall { app.api.vote(id, buildJsonObject { put("voteType", type) }) }
                .onSuccess { _messages.emit("Thanks for voting!") }
                .onFailure { e -> _state.update { it.copy(votes = before) }; _messages.emit(e.userMessage) }
        }
    }
}
