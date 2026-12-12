package tv.sakura.app.core.network

import java.net.URI

/**
 * Which video player pages may load in the player view. Ported from the website's
 * lib/embed.js (`isSafeEmbedUrl`) and lib/anilutHosts.mjs, plus the backend's
 * default embed allow-list (services/embedPolicy.js).
 */
object EmbedPolicy {
    val ANILUT_HOSTS = listOf(
        "rubystm.com", "filesforever.link", "vidc.upns.pro", "vidmoly.net",
        "abyssplayer.com", "blakiteapi.xyz", "ravok.buzz", "voe.sx", "vidara.to",
    )
    private val BACKEND_HOSTS = listOf(
        "youtube.com", "youtube-nocookie.com", "youtu.be", "vimeo.com",
        "mediadelivery.net", "zokoanime.video",
    )
    val ALLOWED_HOSTS: List<String> = ANILUT_HOSTS + BACKEND_HOSTS

    /** Same rules as isSafeEmbedUrl: https only, no credentials, no custom port, allow-listed host. */
    fun isSafeEmbedUrl(value: String?, allowedHosts: List<String> = ALLOWED_HOSTS): Boolean {
        if (value == null || value.length > 2048) return false
        val uri = runCatching { URI(value) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        if (uri.rawUserInfo != null) return false
        if (uri.port != -1 && uri.port != 443) return false
        val host = uri.host?.lowercase() ?: return false
        return isAllowedHost(host, allowedHosts)
    }

    fun isAllowedHost(host: String, allowedHosts: List<String> = ALLOWED_HOSTS): Boolean {
        val h = host.lowercase().trimEnd('.')
        return allowedHosts.any { h == it || h.endsWith(".$it") }
    }

    /** Sources from /stream-sources are kept only when they are Anilut players (useEpisodeSources.js). */
    fun isAnilutSource(id: String, embedUrl: String): Boolean {
        if (!id.startsWith("anilut-") || !isSafeEmbedUrl(embedUrl, ANILUT_HOSTS)) return false
        val host = runCatching { URI(embedUrl).host?.lowercase() }.getOrNull() ?: return false
        return host in ANILUT_HOSTS || isRavokHost(host)
    }

    fun isRavokHost(host: String) = host == "ravok.buzz" || host.endsWith(".ravok.buzz")

    fun isRavokUrl(value: String?): Boolean =
        value != null && runCatching { URI(value).host?.lowercase() }.getOrNull()?.let(::isRavokHost) == true

    // ---- Zokoanime (lib/embed.js) ----
    const val ZOKOANIME_ORIGIN = "https://zokoanime.video"
    const val ZOKOANIME_HOST = "zokoanime.video"
    private val ZOKOANIME_PATH = Regex("""^/(stream|kiwi)/(mal|ani|anilist)/\d{1,12}/\d{1,5}/(sub|hsub|dub)/?$""", RegexOption.IGNORE_CASE)

    /** A Zokoanime player page. It refuses to run in a sandboxed iframe, so it gets none. */
    fun isZokoanimeEmbed(value: String?): Boolean {
        if (!isSafeEmbedUrl(value, listOf(ZOKOANIME_HOST))) return false
        return ZOKOANIME_PATH.matches(URI(value).rawPath ?: return false)
    }

    /** The managed `/stream/` player, which takes query options and talks over postMessage. */
    fun isZokoanimeManaged(value: String?): Boolean =
        isZokoanimeEmbed(value) && URI(value).rawPath.lowercase().startsWith("/stream/")

    /** buildZokoanimeEmbedUrl: ?autoplay, ?time, ?asi (auto skip intro) and ?autonext. */
    fun buildZokoanimeUrl(base: String, autoplay: Boolean, autoNext: Boolean, autoSkip: Boolean, time: Int): String {
        if (!isZokoanimeManaged(base)) return base
        val uri = URI(base)
        val path = uri.rawPath.replace(Regex("^/stream/anilist/", RegexOption.IGNORE_CASE), "/stream/ani/")
        val params = LinkedHashMap<String, String>()
        uri.rawQuery?.split('&')?.filter { it.isNotEmpty() }?.forEach {
            val i = it.indexOf('=')
            if (i > 0) params[it.substring(0, i)] = it.substring(i + 1) else params[it] = ""
        }
        params["autoplay"] = if (autoplay) "1" else "0"
        if (time > 0) params["time"] = time.toString() else params.remove("time")
        params["asi"] = if (autoSkip) "1" else "0"
        params["autonext"] = if (autoNext) "1" else "0"
        val query = params.entries.joinToString("&") { (k, v) -> if (v.isEmpty()) k else "$k=$v" }
        return "https://${uri.rawAuthority}$path?$query"
    }
}
