package io.github.bozkow.vibevisualizer.lyrics

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class KugouCandidatesTest {
    private val song = SongMeta(title = "Song", artist = "Artist", duration = 180.0)
    private fun hit(title: String = "Song", artist: String = "Artist", duration: Long = 180_000) =
        JSONObject().put("song", title).put("singer", artist).put("duration", duration).put("id", "123").put("accesskey", "test")
    @Test fun unrelatedFirstCandidateDoesNotHideTheMatchingRecording() {
        val wanted = hit(duration = 180_100)
        assertEquals(listOf(wanted), kugouCandidates(JSONArray().put(hit("Song (Remix)")).put(hit(artist="Other")).put(wanted), song))
    }
    @Test fun durationUnitsAndRecordingVersionsAreValidatedBeforeDownloading() {
        assertTrue(kugouCandidates(JSONArray().put(hit(duration=240_000)).put(hit("Song (Live)")), song).isEmpty())
        assertTrue(kugouCandidates(JSONArray().put(hit().apply { remove("accesskey") }), song).isEmpty())
        val nearest = hit(duration=180_100)
        val found = kugouCandidates(JSONArray().put(hit(duration=185_000)).put(nearest), song)
        assertSame(nearest, found.first())
    }
}
