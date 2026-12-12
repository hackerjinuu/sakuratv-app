package tv.sakura.app.feature.detail

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayTargetTest {
    private val episodes = (1..12).toList()

    @Test fun `no history plays from the start`() {
        assertEquals(null to "Play", DetailState().playTarget(episodes))
    }

    @Test fun `half-watched episode continues`() {
        val s = DetailState(lastEpisode = 5, progress = mapOf(5 to 0.4f))
        assertEquals(5 to "Continue EP 5", s.playTarget(episodes))
    }

    @Test fun `finished episode moves to the next one`() {
        val s = DetailState(lastEpisode = 5, progress = mapOf(5 to 0.95f))
        assertEquals(6 to "Play EP 6", s.playTarget(episodes))
    }

    @Test fun `finished last episode offers a rewatch`() {
        val s = DetailState(lastEpisode = 12, progress = mapOf(12 to 1f))
        assertEquals(1 to "Watch again", s.playTarget(episodes))
    }
}
