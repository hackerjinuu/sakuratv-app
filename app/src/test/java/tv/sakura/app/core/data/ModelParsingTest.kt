package tv.sakura.app.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import tv.sakura.app.core.network.AppJson

class ModelParsingTest {
    @Test fun `anime tolerates csv-style values`() {
        val json = """{"_id":"x","title":"Bleach","title_english":"","episodes":"366","score":"","aired_from_year":2004.0,
            "rating":13,"genres":"Action, Adventure ,","episodes_list":[{"episode_number":"1","title":null}],"unknown":{"a":1}}"""
        val a = AppJson.decodeFromString(Anime.serializer(), json)
        assertEquals(366, a.episodes)
        assertNull(a.score)
        assertEquals(2004, a.year)
        assertEquals("13", a.rating)
        assertEquals("Bleach", a.displayTitle) // blank english title falls back
        assertEquals(listOf("Action", "Adventure"), a.genreList)
        assertEquals(1, a.episodesList!!.single().number)
    }

    @Test fun `populated or bare references both parse`() {
        val json = """{"comments":[
            {"_id":"c1","userId":{"_id":"u1","username":"rin","nameTag":"Rookie Diver"},"content":"hi","likes":["u2"],
             "replies":[{"_id":"r1","userId":"u3","content":"yo"}]},
            {"_id":"c2","userId":null,"content":"orphan"}]}"""
        val res = AppJson.decodeFromString(CommentsResponse.serializer(), json)
        assertEquals("rin", res.comments[0].userId!!.username)
        assertEquals("u3", res.comments[0].replies.single().userId!!.id)
        assertNull(res.comments[1].userId)
    }

    @Test fun `history entries with populated anime`() {
        val json = """{"success":true,"history":[{"_id":"h1","animeId":{"_id":"a1","title":"One Piece","image_url":"x"},"episodeNumber":1000,"progress":42.5}]}"""
        val res = AppJson.decodeFromString(HistoryResponse.serializer(), json)
        assertEquals("One Piece", res.history.single().animeId!!.title)
        assertEquals(1000, res.history.single().episodeNumber)
    }
}
