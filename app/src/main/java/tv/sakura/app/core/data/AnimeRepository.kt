package tv.sakura.app.core.data

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import tv.sakura.app.core.network.DashboardDecoder
import tv.sakura.app.core.network.EmbedPolicy
import tv.sakura.app.core.network.SakuraApi
import tv.sakura.app.core.network.apiCall

/**
 * Catalogue data with a small in-memory cache, so going back and forth between
 * screens is instant. Card data seen in any list is kept as a preview, so a
 * detail screen can draw its poster and title immediately while the full
 * record loads.
 */
class AnimeRepository(private val api: SakuraApi) {
    private val previews = object : LinkedHashMap<String, Anime>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Anime>?) = size > 400
    }
    private val details = object : LinkedHashMap<String, Anime>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Anime>?) = size > 40
    }
    private val lock = Mutex()
    private var dashboard: Pair<Long, HomeDashboard>? = null
    private var genres: List<Genre>? = null

    fun remember(anime: Anime) {
        if (anime.id.isNotBlank()) synchronized(previews) { previews[anime.id] = anime }
    }

    fun preview(id: String): Anime? =
        synchronized(details) { details[id] } ?: synchronized(previews) { previews[id] }

    fun cachedDetail(id: String): Anime? = synchronized(details) { details[id] }

    suspend fun home(force: Boolean = false): Result<HomeDashboard> = lock.withLock {
        val cached = dashboard
        if (!force && cached != null && System.currentTimeMillis() - cached.first < 60_000) {
            return Result.success(cached.second)
        }
        apiCall {
            DashboardDecoder.decode(api.homeDashboard().string(), HomeDashboard.serializer())
        }.onSuccess { d ->
            dashboard = System.currentTimeMillis() to d
            (d.trending + d.popular + d.topRated + d.latest).forEach(::remember)
        }
    }

    suspend fun list(type: String, page: Int, limit: Int = 24): Result<AnimePage> =
        apiCall { api.animeList(type, page, limit) }.onSuccess { it.results.forEach(::remember) }

    suspend fun search(params: Map<String, String>): Result<AnimePage> =
        apiCall { api.search(params) }.onSuccess { it.results.forEach(::remember) }

    suspend fun genres(): Result<List<Genre>> {
        genres?.let { return Result.success(it) }
        return apiCall { api.genres().results }.onSuccess { genres = it }
    }

    suspend fun detail(id: String): Result<Anime> =
        apiCall { api.anime(id) }.onSuccess { a ->
            synchronized(details) { details[id] = a }
            a.relatedByGenre?.forEach(::remember)
        }

    suspend fun characters(id: String): Result<List<Character>> = apiCall { api.characters(id).characters }

    /**
     * Episode players, merged exactly like the website's useEpisodeSources.js:
     * the backend's servers (Zokoanime, uploads) and Anilut's, asked in parallel.
     * It fails only when both fail. Each server gets an audio track (dub, sub or
     * hindi); ravok.buzz becomes "Anilut Main" and is listed first, then backend
     * servers, then the other Anilut ones, then Zokoanime.
     */
    suspend fun sources(anime: Anime, episode: Int): Result<List<StreamSource>> = coroutineScope {
        val title = (anime.titleEnglish?.takeIf { it.isNotBlank() } ?: anime.title).trim()
        val backend = async {
            apiCall {
                val res = api.episodeSources(anime.id, episode)
                val hosts = res.allowedHosts.ifEmpty { listOf(EmbedPolicy.ZOKOANIME_HOST) }
                res.sources.filter {
                    it.provider != "sample" && !it.id.startsWith("sample-") && EmbedPolicy.isSafeEmbedUrl(it.embedUrl, hosts)
                }
            }
        }
        val anilut = async {
            if (title.isEmpty()) Result.success(emptyList())
            else apiCall {
                api.streamSources(
                    title = title,
                    episode = episode,
                    season = anime.seasonNumber ?: 0,
                    kind = if (anime.isMovie) "movie" else "series",
                ).sources.filter { EmbedPolicy.isAnilutSource(it.id, it.embedUrl) }
            }
        }
        val results = listOf(backend.await(), anilut.await())
        if (results.none { it.isSuccess }) return@coroutineScope Result.failure(results.first().exceptionOrNull()!!)
        Result.success(mergeSources(results.mapNotNull { it.getOrNull() }))
    }

    companion object {
        fun trackOf(source: StreamSource): String = when {
            source.provider == "zokoanime" -> if (source.track == "dub") "dub" else "sub"
            source.track in listOf("dub", "sub", "hindi") -> source.track!!
            source.track == "hsub" -> "sub"
            else -> "hindi"
        }

        fun mergeSources(lists: List<List<StreamSource>>): List<StreamSource> {
            val seen = HashSet<String>()
            var ravok = 0
            val merged = lists.flatten().mapNotNull { s ->
                if (s.embedUrl.isBlank() || !seen.add(s.embedUrl)) return@mapNotNull null
                val main = EmbedPolicy.isRavokUrl(s.embedUrl)
                if (main) ravok++
                s.copy(
                    track = trackOf(s),
                    server = if (main) (if (ravok == 1) "Anilut Main" else "Anilut Main $ravok") else s.server,
                    isMain = main,
                )
            }
            fun priority(s: StreamSource) = when {
                s.isMain -> 0
                s.provider == "zokoanime" -> 3
                s.id.startsWith("anilut-") -> 2
                else -> 1
            }
            return merged.sortedBy(::priority)
        }
    }
}
