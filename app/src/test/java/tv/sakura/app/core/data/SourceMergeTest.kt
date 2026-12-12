package tv.sakura.app.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import tv.sakura.app.core.network.EmbedPolicy

/** The same merge the website's useEpisodeSources.js does, with the live answers for an episode. */
class SourceMergeTest {
    private val backend = listOf(
        StreamSource("zokoanime-1", "Zokoanime (Sub)", "https://zokoanime.video/stream/mal/38000/1/sub?color=e50914", "zokoanime", track = "sub"),
        StreamSource("zokoanime-2", "Zokoanime (HSub)", "https://zokoanime.video/stream/mal/38000/1/hsub?color=e50914", "zokoanime", track = "hsub"),
        StreamSource("zokoanime-3", "Zokoanime (Dub)", "https://zokoanime.video/stream/mal/38000/1/dub?color=e50914", "zokoanime", track = "dub"),
    )
    private val anilut = listOf(
        StreamSource("anilut-0", "Anilut 1", "https://ravok.buzz/video/b51a"),
        StreamSource("anilut-1", "Anilut 2", "https://rubystm.com/e/x.html"),
        StreamSource("anilut-2", "Anilut 3", "https://vidmoly.net/embed-o.html"),
    )

    @Test fun ravokIsMainAndFirst_thenAnilut_thenZokoanime() {
        val merged = AnimeRepository.mergeSources(listOf(backend, anilut))
        assertEquals(listOf("Anilut Main", "Anilut 2", "Anilut 3", "Zokoanime (Sub)", "Zokoanime (HSub)", "Zokoanime (Dub)"), merged.map { it.server })
        assertTrue(merged.first().isMain)
    }

    @Test fun tracks() {
        val byId = AnimeRepository.mergeSources(listOf(backend, anilut)).associate { it.id to it.track }
        assertEquals("sub", byId["zokoanime-1"])
        assertEquals("sub", byId["zokoanime-2"]) // HSub counts as Sub
        assertEquals("dub", byId["zokoanime-3"])
        assertEquals("hindi", byId["anilut-0"])
        assertEquals("hindi", byId["anilut-2"])
    }

    @Test fun duplicateUrlsAreDropped() {
        val merged = AnimeRepository.mergeSources(listOf(anilut, anilut.take(1)))
        assertEquals(3, merged.size)
    }

    @Test fun ravokPassesTheAnilutFilter() {
        assertTrue(EmbedPolicy.isAnilutSource("anilut-0", "https://ravok.buzz/video/abc"))
        assertFalse(EmbedPolicy.isAnilutSource("zokoanime-1", "https://ravok.buzz/video/abc"))
        assertFalse(EmbedPolicy.isAnilutSource("anilut-9", "https://evil.example/video"))
    }

    @Test fun zokoanimeUrls() {
        val base = "https://zokoanime.video/stream/anilist/38000/1/sub?color=e50914"
        assertTrue(EmbedPolicy.isZokoanimeManaged(base))
        assertFalse(EmbedPolicy.isZokoanimeEmbed("https://zokoanime.video/other/page"))
        assertEquals(
            "https://zokoanime.video/stream/ani/38000/1/sub?color=e50914&autoplay=1&time=95&asi=1&autonext=0",
            EmbedPolicy.buildZokoanimeUrl(base, autoplay = true, autoNext = false, autoSkip = true, time = 95),
        )
    }
}
