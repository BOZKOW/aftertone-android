package io.github.bozkow.vibevisualizer.engine

import io.github.bozkow.vibevisualizer.lyrics.SongMeta
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ReleaseYearTest {
    private val song = SongMeta(title = "Song", artist = "Artist", album = "Album", duration = 180.0)
    private fun hit(year: Int, title: String = "Song", duration: Int = 180000) =
        """{"trackName":"$title","artistName":"Artist","collectionName":"Album","releaseDate":"$year-04-01T00:00:00Z","trackTimeMillis":$duration}"""
    @Test fun onlyConfidentRecordingDatesAreShown() {
        assertEquals("2024", matchingReleaseYear(song, JSONArray("[${hit(2024)}]")))
        assertNull(matchingReleaseYear(song, JSONArray("[${hit(2024, "Other")}]")))
        assertNull(matchingReleaseYear(song, JSONArray("[${hit(2024, duration = 240000)}]")))
        assertNull(matchingReleaseYear(song, JSONArray("[${hit(2024)},${hit(2023)}]")))
        assertEquals("2024", matchingReleaseYear(song.copy(album = ""), JSONArray("[${hit(2024)}]")))
        assertNull(matchingReleaseYear(song.copy(album = ""), JSONArray("[${hit(2024)},${hit(2023)}]")))
    }
    @Test fun exactSpotifyReleaseWorksWithoutAlbumOrAppleCatalogEntry() {
        val wanted = song.copy(id = "1234567890123456789012", album = "")
        val track = JSONObject("""{"id":"1234567890123456789012","type":"track","name":"Song","artists":[{"name":"Artist"}],"duration":180000,"releaseDate":{"isoString":"2022-12-20T00:00:00Z"}}""")
        assertEquals("2022", spotifyReleaseYear(wanted, track))
        assertNull(spotifyReleaseYear(wanted.copy(id = "other"), track))
        assertNull(spotifyReleaseYear(wanted.copy(title = "Song (Remix)"), track))
        assertNull(spotifyReleaseYear(wanted.copy(artist = "Other"), track))
        assertNull(spotifyReleaseYear(wanted.copy(duration = 100.0), track))
        track.remove("releaseDate")
        assertNull(spotifyReleaseYear(wanted, track))
    }
}
