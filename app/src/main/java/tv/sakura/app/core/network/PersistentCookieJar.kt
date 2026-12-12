package tv.sakura.app.core.network

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Where the cookie jar keeps its data between launches. */
interface CookieStorage {
    fun load(): String?
    fun save(data: String?)
}

class InMemoryCookieStorage : CookieStorage {
    private var data: String? = null
    override fun load() = data
    override fun save(data: String?) { this.data = data }
}

/**
 * A browser-like cookie jar: the backend's httpOnly session cookies (stv_at,
 * stv_rt) and the readable CSRF cookie (stv_csrf) live here. Cookies with an
 * expiry survive app restarts through [CookieStorage] (encrypted on device, see
 * [KeystoreCookieStorage]); session cookies stay in memory like in a browser.
 */
class PersistentCookieJar(private val storage: CookieStorage) : CookieJar {
    private data class Key(val name: String, val domain: String, val path: String)

    private val cookies = LinkedHashMap<Key, Cookie>()

    init {
        storage.load()?.lineSequence()?.forEach { line ->
            val tab = line.indexOf('\t')
            if (tab <= 0) return@forEach
            val url = "https://${line.substring(0, tab)}/".toHttpUrlOrNull() ?: return@forEach
            Cookie.parse(url, line.substring(tab + 1))?.let { cookies[it.key()] = it }
        }
        removeExpired()
    }

    private fun Cookie.key() = Key(name, domain, path)

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        var changed = false
        for (cookie in cookies) {
            this.cookies.remove(cookie.key())
            if (cookie.expiresAt > System.currentTimeMillis()) this.cookies[cookie.key()] = cookie
            changed = true
        }
        if (changed) persist()
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        if (removeExpired()) persist()
        return cookies.values.filter { it.matches(url) }
    }

    /** Value of a cookie that would be sent to [url], e.g. the CSRF token. */
    @Synchronized
    fun value(url: HttpUrl, name: String): String? =
        loadForRequest(url).firstOrNull { it.name == name }?.value

    @Synchronized
    fun clear() {
        cookies.clear()
        persist()
    }

    private fun removeExpired(): Boolean {
        val now = System.currentTimeMillis()
        return cookies.entries.removeAll { it.value.expiresAt <= now }
    }

    private fun persist() {
        val data = cookies.values
            .filter { it.persistent }
            .joinToString("\n") { "${it.domain}\t$it" }
        storage.save(data.ifEmpty { null })
    }
}
