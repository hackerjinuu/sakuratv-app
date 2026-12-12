package tv.sakura.app.core.network

import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PersistentCookieJarTest {
    private val site = "https://sakuratv.example/".toHttpUrl()
    private val api = "https://sakuratv.example/api/auth/refresh".toHttpUrl()

    private fun cookie(header: String) = Cookie.parse(site, header)!!

    @Test fun `persistent cookies survive a restart, session cookies do not`() {
        val storage = InMemoryCookieStorage()
        PersistentCookieJar(storage).saveFromResponse(
            site,
            listOf(cookie("stv_csrf=abc; Path=/; Max-Age=3600"), cookie("temp=1; Path=/")),
        )
        val reopened = PersistentCookieJar(storage)
        assertEquals("abc", reopened.value(site, "stv_csrf"))
        assertNull(reopened.value(site, "temp"))
    }

    @Test fun `path-scoped refresh cookie is only sent to auth endpoints`() {
        val jar = PersistentCookieJar(InMemoryCookieStorage())
        jar.saveFromResponse(site, listOf(cookie("stv_rt=r1; Path=/api/auth; Max-Age=3600; HttpOnly; Secure")))
        assertEquals("r1", jar.value(api, "stv_rt"))
        assertNull(jar.value(site, "stv_rt"))
    }

    @Test fun `expired cookie clears the stored value`() {
        val jar = PersistentCookieJar(InMemoryCookieStorage())
        jar.saveFromResponse(site, listOf(cookie("stv_at=a; Path=/; Max-Age=3600")))
        jar.saveFromResponse(site, listOf(cookie("stv_at=; Path=/; Max-Age=0")))
        assertNull(jar.value(site, "stv_at"))
    }
}
