package tv.sakura.app.core.network

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Same cases as the website's tests/player.test.jsx for isSafeEmbedUrl. */
class EmbedPolicyTest {
    private val hosts = listOf("youtube.com", "youtube-nocookie.com", "vimeo.com")

    @Test fun `allows https players on listed hosts`() {
        assertTrue(EmbedPolicy.isSafeEmbedUrl("https://www.youtube-nocookie.com/embed/aqz-KE-bpKQ", hosts))
        assertTrue(EmbedPolicy.isSafeEmbedUrl("https://player.vimeo.com/video/76979871", hosts))
    }

    @Test fun `rejects unsafe urls`() {
        listOf(
            "javascript:alert(1)",
            "data:text/html,<script>alert(1)</script>",
            "http://www.youtube-nocookie.com/embed/x",
            "https://evil.example/embed",
            "https://youtube.com.evil.example/embed",
            "https://user:pw@www.youtube.com/embed/x",
            "https://www.youtube.com:8443/embed/x",
            "",
            null,
        ).forEach { assertFalse("should reject $it", EmbedPolicy.isSafeEmbedUrl(it, hosts)) }
    }

    @Test fun `rejects overly long urls`() {
        assertFalse(EmbedPolicy.isSafeEmbedUrl("https://youtube.com/" + "a".repeat(2100), hosts))
    }

    @Test fun `keeps only anilut sources on anilut hosts`() {
        assertTrue(EmbedPolicy.isAnilutSource("anilut-0", "https://filesforever.link/embed/one"))
        assertTrue(EmbedPolicy.isAnilutSource("anilut-1", "https://rubystm.com/e/two.html"))
        assertFalse(EmbedPolicy.isAnilutSource("other-0", "https://rubystm.com/e/two.html"))
        assertFalse(EmbedPolicy.isAnilutSource("anilut-0", "https://www.youtube.com/embed/x"))
        // Subdomains of Anilut hosts are not accepted (exact host match, like useEpisodeSources.js).
        assertFalse(EmbedPolicy.isAnilutSource("anilut-0", "https://cdn.rubystm.com/e/two.html"))
    }
}
