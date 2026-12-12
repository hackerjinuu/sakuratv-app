package tv.sakura.app.core.anilist

import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.add
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import tv.sakura.app.core.network.AppJson
import java.io.IOException

@Serializable
data class AlTitle(val english: String? = null, val romaji: String? = null) {
    val best: String get() = english?.takeIf { it.isNotBlank() } ?: romaji.orEmpty()
}

@Serializable
data class AlCover(val extraLarge: String? = null, val large: String? = null, val color: String? = null)

@Serializable
data class AlNextEpisode(val episode: Int = 0, val airingAt: Long = 0)

@Serializable
data class AlMedia(
    val id: Int = 0,
    val idMal: Int? = null,
    val title: AlTitle = AlTitle(),
    val bannerImage: String? = null,
    val coverImage: AlCover? = null,
    val nextAiringEpisode: AlNextEpisode? = null,
    val isAdult: Boolean = false,
    val popularity: Int = 0,
)

@Serializable
data class AlAiring(val episode: Int = 0, val airingAt: Long = 0, val media: AlMedia = AlMedia())

/**
 * Small client for AniList's public GraphQL API: wide banner art, next-episode times and
 * airing schedules. It sends only anime ids, never anything about the user.
 */
class AniListClient(private val http: OkHttpClient) {
    private val mediaCache = LruCache<String, AlMedia>(96)

    /** Banner, cover and next airing episode for one show, by AniList id or else MAL id. */
    suspend fun media(anilistId: Int?, malId: Int?): AlMedia? {
        val key = anilistId?.let { "al:$it" } ?: malId?.let { "mal:$it" } ?: return null
        mediaCache.get(key)?.let { return it }
        val vars = buildJsonObject { if (anilistId != null) put("id", anilistId) else put("mal", malId) }
        val data = query(MEDIA_QUERY, vars)
        val media = data["Media"]?.let { AppJson.decodeFromJsonElement<AlMedia>(it) } ?: return null
        mediaCache.put(key, media)
        return media
    }

    /** Episodes airing between two unix times (seconds), optionally only for some shows. */
    suspend fun airingBetween(from: Long, to: Long, mediaIds: List<Int>? = null, maxPages: Int = 3): List<AlAiring> {
        val out = mutableListOf<AlAiring>()
        for (page in 1..maxPages) {
            val vars = buildJsonObject {
                put("from", from)
                put("to", to)
                put("page", page)
                if (mediaIds != null) putJsonArray("ids") { mediaIds.forEach { add(it) } }
            }
            val pageObj = query(if (mediaIds != null) AIRING_FOR_QUERY else AIRING_ALL_QUERY, vars)["Page"]?.jsonObject ?: break
            pageObj["airingSchedules"]?.let { out += AppJson.decodeFromJsonElement<List<AlAiring>>(it) }
            val hasNext = pageObj["pageInfo"]?.jsonObject?.get("hasNextPage")?.toString() == "true"
            if (!hasNext) break
        }
        return out
    }

    private suspend fun query(query: String, variables: JsonObject): JsonObject = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("query", query)
            put("variables", variables)
        }.toString().toRequestBody(JSON)
        val request = Request.Builder()
            .url("https://graphql.anilist.co")
            .header("Accept", "application/json")
            .post(body)
            .build()
        http.newCall(request).execute().use { res ->
            val text = res.body?.string().orEmpty()
            if (!res.isSuccessful) throw IOException("AniList ${res.code}")
            AppJson.parseToJsonElement(text).jsonObject["data"]?.jsonObject ?: throw IOException("AniList: no data")
        }
    }

    private companion object {
        val JSON = "application/json".toMediaType()

        const val MEDIA_FIELDS = "id idMal isAdult popularity title { english romaji } coverImage { extraLarge large color }"

        val MEDIA_QUERY = """
            query (${'$'}id: Int, ${'$'}mal: Int) {
              Media(id: ${'$'}id, idMal: ${'$'}mal, type: ANIME) {
                $MEDIA_FIELDS bannerImage nextAiringEpisode { episode airingAt }
              }
            }
        """.trimIndent()

        val AIRING_ALL_QUERY = """
            query (${'$'}from: Int, ${'$'}to: Int, ${'$'}page: Int) {
              Page(page: ${'$'}page, perPage: 50) {
                pageInfo { hasNextPage }
                airingSchedules(airingAt_greater: ${'$'}from, airingAt_lesser: ${'$'}to, sort: TIME) {
                  episode airingAt media { $MEDIA_FIELDS }
                }
              }
            }
        """.trimIndent()

        val AIRING_FOR_QUERY = """
            query (${'$'}from: Int, ${'$'}to: Int, ${'$'}page: Int, ${'$'}ids: [Int]) {
              Page(page: ${'$'}page, perPage: 50) {
                pageInfo { hasNextPage }
                airingSchedules(airingAt_greater: ${'$'}from, airingAt_lesser: ${'$'}to, mediaId_in: ${'$'}ids, sort: TIME) {
                  episode airingAt media { $MEDIA_FIELDS }
                }
              }
            }
        """.trimIndent()
    }
}
