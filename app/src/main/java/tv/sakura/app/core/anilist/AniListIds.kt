package tv.sakura.app.core.anilist

import tv.sakura.app.core.AppContainer
import tv.sakura.app.core.data.Anime
import tv.sakura.app.core.network.apiCall

/**
 * The AniList id for one of our anime, from (in order) the remembered map, the record
 * itself, or the full record from our API / AniList's MAL lookup. Remembered once found.
 */
suspend fun AppContainer.aniListIdFor(anime: Anime): Int? {
    aniListIds.getInt(anime.id, 0).takeIf { it > 0 }?.let { return it }
    var full = anime
    if (full.anilistId == null && full.malId == null) {
        full = apiCall { api.anime(anime.id) }.getOrNull() ?: return null
    }
    val id = full.anilistId ?: full.malId?.let { mal -> runCatching { aniList.media(null, mal)?.id }.getOrNull() }
    if (id != null && id > 0) aniListIds.edit().putInt(anime.id, id).apply()
    return id
}

/** Reverse lookup for remembered ids: AniList id → our anime id. */
fun AppContainer.ourIdForAniList(aniListId: Int): String? =
    aniListIds.all.entries.firstOrNull { (it.value as? Int) == aniListId }?.key
