package tv.sakura.app.core.network

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

/** What the interceptor needs to know about, and tell, the rest of the app. */
interface SessionSignals {
    fun isLoggedIn(): Boolean
    fun onSessionEnded(code: String?)
}

/**
 * The website's lib/api.js, for OkHttp:
 * - State-changing requests send the CSRF token (the readable `stv_csrf` cookie)
 *   in an X-CSRF-Token header, fetching one first if there is none.
 * - A 403 with code CSRF fetches a fresh token and retries once.
 * - When the 15-minute access token has expired, the session is refreshed once
 *   (shared by all requests in flight) and the request is retried.
 * - If the session can't be refreshed (expired, revoked, banned), the app is
 *   told the user is logged out.
 */
class SessionInterceptor(
    private val cookieJar: PersistentCookieJar,
    private val siteUrl: HttpUrl,
    private val signals: SessionSignals,
) : Interceptor {

    private val refreshLock = Any()

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val path = original.url.encodedPath
        if (original.url.host != siteUrl.host || !path.startsWith("/api/")) return chain.proceed(original)

        val isAuthCall = AUTH_CALL.containsMatchIn(path)
        val accessBefore = cookieJar.value(siteUrl, ACCESS_COOKIE)

        var response = chain.proceed(withCsrf(chain, original))

        if (response.code == 403 && !isAuthCall && response.errorCode() == "CSRF") {
            response.close()
            fetchCsrf(chain)
            response = chain.proceed(withCsrf(chain, original))
        }

        if (response.code == 401 && !isAuthCall) {
            val code = response.errorCode()
            val canRefresh = code == "TOKEN_EXPIRED" || (code == "NO_SESSION" && signals.isLoggedIn())
            if (canRefresh && refresh(chain, accessBefore)) {
                response.close()
                response = chain.proceed(withCsrf(chain, original))
            } else if (signals.isLoggedIn() && code in SESSION_OVER) {
                signals.onSessionEnded(code)
            }
        }
        return response
    }

    private fun withCsrf(chain: Interceptor.Chain, request: Request): Request {
        if (request.method in SAFE_METHODS) return request
        val token = cookieJar.value(siteUrl, CSRF_COOKIE) ?: run {
            fetchCsrf(chain)
            cookieJar.value(siteUrl, CSRF_COOKIE)
        }
        return if (token == null) request else request.newBuilder().header("X-CSRF-Token", token).build()
    }

    private fun fetchCsrf(chain: Interceptor.Chain) {
        runCatching {
            chain.proceed(Request.Builder().url(siteUrl.resolve("/api/auth/csrf")!!).get().build()).close()
        }
    }

    /**
     * Refresh once for everyone: if another request already renewed the access
     * cookie while this one waited for the lock, reuse that result.
     */
    private fun refresh(chain: Interceptor.Chain, accessBefore: String?): Boolean = synchronized(refreshLock) {
        val accessNow = cookieJar.value(siteUrl, ACCESS_COOKIE)
        if (accessNow != null && accessNow != accessBefore) return true
        val request = withCsrf(
            chain,
            Request.Builder()
                .url(siteUrl.resolve("/api/auth/refresh")!!)
                .post(ByteArray(0).toRequestBody(null))
                .build(),
        )
        runCatching { chain.proceed(request).use { it.isSuccessful } }.getOrDefault(false)
    }

    private fun Response.errorCode(): String? = runCatching {
        val body = peekBody(64 * 1024).string()
        (AppJson.parseToJsonElement(body) as? JsonObject)?.get("code")?.jsonPrimitive?.contentOrNull
    }.getOrNull()

    companion object {
        const val CSRF_COOKIE = "stv_csrf"
        const val ACCESS_COOKIE = "stv_at"
        private val SAFE_METHODS = setOf("GET", "HEAD", "OPTIONS")
        private val AUTH_CALL = Regex("/auth/(login|register|refresh|logout)\\b")
        private val SESSION_OVER = setOf(
            "SESSION_REVOKED", "ACCOUNT_BANNED", "SESSION_EXPIRED", "NO_SESSION", "INVALID_TOKEN", "TOKEN_EXPIRED",
        )
    }
}
