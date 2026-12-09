package io.github.bozkow.vibevisualizer.engine

import io.github.bozkow.vibevisualizer.core.Net
import io.github.bozkow.vibevisualizer.lyrics.SongMeta
import io.github.bozkow.vibevisualizer.lyrics.SpicyRecording
import io.github.bozkow.vibevisualizer.lyrics.firstArtist
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/** Use only matching recordings of a known album; an ambiguous date is better left blank. */
internal fun matchingReleaseYear(song: SongMeta, hits: JSONArray): String? {
    val years = (0 until hits.length()).mapNotNull { i ->
        val hit = hits.optJSONObject(i) ?: return@mapNotNull null
        if (!coverSearchMatch(song, hit.optString("trackName"), hit.optString("artistName"), hit.optString("collectionName"))) return@mapNotNull null
        val duration = hit.optLong("trackTimeMillis") / 1000.0
        if (song.duration > 0 && duration > 0 && kotlin.math.abs(song.duration - duration) > 5) return@mapNotNull null
        tagYear(null, hit.optString("releaseDate"))
    }.distinct()
    return years.singleOrNull()
}

/** Spotify's public embedded track metadata identifies this exact release, including compilation editions. */
internal fun spotifyReleaseYear(song: SongMeta, track: JSONObject): String? {
    if (!SpicyRecording.matches(song, song.id, track)) return null
    val date = track.optJSONObject("releaseDate")?.optString("isoString") ?: return null
    return tagYear(null, date)
}

internal object ReleaseYear {
    private data class Entry(val at: Long, val value: String?)
    private val cache = LinkedHashMap<String, Entry>()
    suspend fun find(song: SongMeta): String? {
        if (song.title.isBlank() || song.artist.isBlank()) return null
        val key = listOf(song.id, song.title, song.artist, song.album, song.duration.toInt()).joinToString("|")
        val now = android.os.SystemClock.elapsedRealtime()
        cache[key]?.takeIf { now - it.at in 0 until 3600_000L }?.let { return it.value }
        if (Regex("[A-Za-z0-9]{22}").matches(song.id)) {
            try {
                val response = Net.fetch("https://open.spotify.com/embed/track/${song.id}", "release-year", timeoutMs = 12_000)
                val value = if (response.ok) SpicyRecording.entity(response.text)?.let { spotifyReleaseYear(song, it) } else null
                if (value != null) { remember(key, now, value); return value }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { } // Public metadata can be unavailable; try the independently matched catalog.
        }
        val q = URLEncoder.encode("${firstArtist(song.artist)} ${song.title}", "UTF-8")
        val response = Net.fetch("https://itunes.apple.com/search?entity=song&limit=10&term=$q", "release-year", timeoutMs = 15_000)
        if (!response.ok) return null
        val hits = response.json()?.optJSONArray("results") ?: return null
        val value = matchingReleaseYear(song, hits)
        remember(key, now, value)
        return value
    }
    private fun remember(key: String, now: Long, value: String?) {
        cache[key] = Entry(now, value)
        if (cache.size > 128) cache.remove(cache.keys.first())
    }
}
