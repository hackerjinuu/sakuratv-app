package tv.sakura.app.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import tv.sakura.app.core.data.HomeDashboard
import java.util.Base64

class DashboardDecoderTest {
    @Before fun setUp() {
        DashboardDecoder.base64Decode = { Base64.getDecoder().decode(it) }
    }

    private fun b64(s: String) = Base64.getEncoder().encodeToString(s.toByteArray())

    @Test fun `decodes base64 wrapped dashboard`() {
        val inner = """{"success":true,"trending":[{"_id":"a1","title":"Frieren"}],"watchlist":["a1"]}"""
        val result = DashboardDecoder.decode("""{"status":true,"data":"${b64(inner)}"}""", HomeDashboard.serializer())
        assertEquals("Frieren", result.trending.single().title)
        assertEquals(listOf("a1"), result.watchlist)
    }

    @Test fun `accepts plain json`() {
        val result = DashboardDecoder.decode("""{"success":true,"popular":[{"_id":"b2","title":"Naruto"}]}""", HomeDashboard.serializer())
        assertEquals("Naruto", result.popular.single().title)
        assertEquals(emptyList<Any>(), result.trending)
    }

    @Test fun `wrapped error becomes ApiException with the message`() {
        val e = assertThrows(ApiException::class.java) {
            DashboardDecoder.decode("""{"status":false,"data":"${b64("Maintenance")}"}""", HomeDashboard.serializer())
        }
        assertEquals("Maintenance", e.message)
    }
}
