package tv.sakura.app.core.network

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

/**
 * The cookie session flow of the website's lib/api.js, against a fake backend:
 * CSRF header, CSRF refetch, one shared refresh, and logout on a dead session.
 */
class SessionInterceptorTest {
    private lateinit var server: MockWebServer
    private lateinit var jar: PersistentCookieJar
    private lateinit var client: OkHttpClient
    private val requests = CopyOnWriteArrayList<RecordedRequest>()
    private var loggedIn = true
    private var endedWith: String? = null

    // Fake backend state
    @Volatile private var accessValid = false
    @Volatile private var refreshWorks = true
    @Volatile private var csrfRejectsOnce = false
    @Volatile private var refreshCalls = 0

    private val signals = object : SessionSignals {
        override fun isLoggedIn() = loggedIn
        override fun onSessionEnded(code: String?) { endedWith = code; loggedIn = false }
    }

    @Before fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requests += request
                val cookies = request.getHeader("Cookie").orEmpty()
                return when (request.path) {
                    "/api/auth/csrf" -> MockResponse().addHeader("Set-Cookie", "stv_csrf=tok1; Path=/; Max-Age=3600").setBody("{}")
                    "/api/auth/refresh" -> {
                        refreshCalls++
                        if (refreshWorks && request.getHeader("X-CSRF-Token") == "tok1") {
                            accessValid = true
                            MockResponse().addHeader("Set-Cookie", "stv_at=new$refreshCalls; Path=/; Max-Age=900").setBody("{\"success\":true}")
                        } else MockResponse().setResponseCode(401).setBody("{\"code\":\"SESSION_EXPIRED\"}")
                    }
                    "/api/user/watchlist" -> when {
                        request.getHeader("X-CSRF-Token") != "tok1" -> MockResponse().setResponseCode(403).setBody("{\"code\":\"CSRF\"}")
                        csrfRejectsOnce -> { csrfRejectsOnce = false; MockResponse().setResponseCode(403).setBody("{\"code\":\"CSRF\"}") }
                        !accessValid -> MockResponse().setResponseCode(401).setBody("{\"code\":\"TOKEN_EXPIRED\"}")
                        else -> MockResponse().setBody("{\"success\":true}")
                    }
                    "/api/user/full-profile" ->
                        if (accessValid && "stv_at=" in cookies) MockResponse().setBody("{\"success\":true}")
                        else MockResponse().setResponseCode(401).setBody("{\"code\":\"TOKEN_EXPIRED\"}")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()
        val site = server.url("/")
        jar = PersistentCookieJar(InMemoryCookieStorage())
        client = OkHttpClient.Builder().cookieJar(jar).addInterceptor(SessionInterceptor(jar, site, signals)).build()
    }

    @After fun tearDown() = server.shutdown()

    private fun post(path: String) = client.newCall(
        Request.Builder().url(server.url(path)).post("{}".toRequestBody()).build()
    ).execute()

    private fun get(path: String) = client.newCall(Request.Builder().url(server.url(path)).build()).execute()

    @Test fun `fetches a csrf token before the first state-changing request`() {
        accessValid = true
        post("/api/user/watchlist").use { assertEquals(200, it.code) }
        assertEquals(listOf("/api/auth/csrf", "/api/user/watchlist"), requests.map { it.path })
        assertEquals("tok1", requests.last().getHeader("X-CSRF-Token"))
    }

    @Test fun `get requests never carry a csrf header`() {
        accessValid = true
        jar.saveFromResponse(server.url("/"), listOf(okhttp3.Cookie.parse(server.url("/"), "stv_at=a; Path=/; Max-Age=900")!!))
        get("/api/user/full-profile").use { assertEquals(200, it.code) }
        assertNull(requests.single().getHeader("X-CSRF-Token"))
    }

    @Test fun `rejected csrf token is refetched and the request retried once`() {
        accessValid = true
        csrfRejectsOnce = true
        post("/api/user/watchlist").use { assertEquals(200, it.code) }
        assertEquals(2, requests.count { it.path == "/api/auth/csrf" })
    }

    @Test fun `expired access token is refreshed and the request retried`() {
        post("/api/user/watchlist").use { assertEquals(200, it.code) }
        assertEquals(1, refreshCalls)
        assertTrue(jar.value(server.url("/"), "stv_at")!!.startsWith("new"))
        assertNull(endedWith)
    }

    @Test fun `parallel expired requests share one refresh`() {
        val threads = (1..4).map { Thread { get("/api/user/full-profile").close() } }
        threads.forEach(Thread::start)
        threads.forEach(Thread::join)
        assertEquals(1, refreshCalls)
    }

    @Test fun `a session that cannot be refreshed logs the user out`() {
        refreshWorks = false
        post("/api/user/watchlist").use { assertEquals(401, it.code) }
        assertEquals("TOKEN_EXPIRED", endedWith)
    }

    @Test fun `logged-out users are not refreshed on NO_SESSION`() {
        loggedIn = false
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = MockResponse().setResponseCode(401).setBody("{\"code\":\"NO_SESSION\"}").also { requests += request }
        }
        get("/api/user/history").use { assertEquals(401, it.code) }
        assertEquals(listOf("/api/user/history"), requests.map { it.path })
        assertNull(endedWith)
    }
}
