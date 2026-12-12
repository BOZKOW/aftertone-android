package io.github.bozkow.vibevisualizer.engine

import org.json.JSONObject
import io.github.bozkow.vibevisualizer.lyrics.LyricsProvenance
import io.github.bozkow.vibevisualizer.lyrics.RetentionRuntime
import io.github.bozkow.vibevisualizer.lyrics.RetainedLyricsMap
import io.github.bozkow.vibevisualizer.lyrics.spicyDerived

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.bozkow.vibevisualizer.BuildConfig
import io.github.bozkow.vibevisualizer.core.Net
import io.github.bozkow.vibevisualizer.core.NetError
import io.github.bozkow.vibevisualizer.core.Resp
import io.github.bozkow.vibevisualizer.core.S
import io.github.bozkow.vibevisualizer.core.Server
import io.github.bozkow.vibevisualizer.core.Vibe
import io.github.bozkow.vibevisualizer.core.now
import io.github.bozkow.vibevisualizer.core.wall
import io.github.bozkow.vibevisualizer.lyrics.Credit
import io.github.bozkow.vibevisualizer.lyrics.Google
import io.github.bozkow.vibevisualizer.lyrics.Line
import io.github.bozkow.vibevisualizer.lyrics.LyricsCache
import io.github.bozkow.vibevisualizer.lyrics.LyricsRenderer
import io.github.bozkow.vibevisualizer.lyrics.LyricsResult
import io.github.bozkow.vibevisualizer.lyrics.Match
import io.github.bozkow.vibevisualizer.lyrics.CatalogueTitles
import io.github.bozkow.vibevisualizer.lyrics.KrcCodec
import io.github.bozkow.vibevisualizer.lyrics.KuwoLyrics
import io.github.bozkow.vibevisualizer.lyrics.QrcCodec
import io.github.bozkow.vibevisualizer.lyrics.MyLyrics
import io.github.bozkow.vibevisualizer.lyrics.Parsed
import io.github.bozkow.vibevisualizer.lyrics.Romanizer
import io.github.bozkow.vibevisualizer.lyrics.Translators
import io.github.bozkow.vibevisualizer.lyrics.SongMeta
import io.github.bozkow.vibevisualizer.lyrics.SourceParse
import io.github.bozkow.vibevisualizer.lyrics.BackoffLadder
import io.github.bozkow.vibevisualizer.lyrics.firstArtist
import io.github.bozkow.vibevisualizer.lyrics.checkPace
import io.github.bozkow.vibevisualizer.lyrics.fromText
import io.github.bozkow.vibevisualizer.lyrics.guessLatin
import io.github.bozkow.vibevisualizer.lyrics.interludes
import io.github.bozkow.vibevisualizer.lyrics.lineLang
import io.github.bozkow.vibevisualizer.lyrics.nonLatin
import io.github.bozkow.vibevisualizer.lyrics.parseLRC
import io.github.bozkow.vibevisualizer.lyrics.parseSpicy
import io.github.bozkow.vibevisualizer.lyrics.spicyQuery
import io.github.bozkow.vibevisualizer.lyrics.songKeys
import io.github.bozkow.vibevisualizer.media.Outputs
import io.github.bozkow.vibevisualizer.media.PlayerDelays
import io.github.bozkow.vibevisualizer.spotify.Spotify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import io.github.bozkow.vibevisualizer.lyrics.toJson
import io.github.bozkow.vibevisualizer.lyrics.LyricsMerge
import io.github.bozkow.vibevisualizer.lyrics.lyricsCandidateBeats
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.net.URLEncoder
import kotlin.math.abs

/** A source that doesn't apply right now (provider unavailable or installation not verified): skipped, not an error. */
class SkipError(msg: String) : Exception(msg)

/** The lyrics: finding them (every source in your order until one has the song), keeping them, translating and
 *  romanizing them, and their clock. */
object Lyr {
    val view = LyricsRenderer()

    // what's showing
    var L: List<Line> = emptyList(); private set
    var lsync = false; private set
    var credit by mutableStateOf<Credit?>(null); private set
    var label by mutableStateOf(""); private set
    var lines by mutableIntStateOf(0); private set                // how many lines (the UI only needs to know when it changes)
    class Msg(val msg: String, val sub: String = "", val kind: String = "", val actions: List<E.Act> = emptyList(), val err: Boolean = false)
    var msg by mutableStateOf<Msg?>(null); private set
    var empty by mutableStateOf(false); private set           // the lookup is done and there are no lyrics: the cover takes their place
    var needRom by mutableStateOf(false); private set
    var needTr by mutableStateOf(false); private set
    var needSync by mutableStateOf(false); private set
    class Look(val p: String, val st: String, val ms: Long?)
    val lookupLog = mutableStateListOf<Look>()
    var lookupSong by mutableStateOf(""); private set
    var savedCount by mutableIntStateOf(0); private set
    var filesCount by mutableIntStateOf(0); private set

    private class Cur(val m: SongMeta, val key: String, val skip: List<String>)
    private var cur by mutableStateOf<Cur?>(null)   // late recording IDs/tags also refresh metadata consumers
    private val lcache = RetainedLyricsMap(RetentionRuntime::valid)
    private var lyAskAt = 0L
    private var loadJob: Job? = null
    private var loadT: Job? = null

    // the clock: the song's time, stretched to the lyrics' version, plus the offsets and any desync fix
    var lPace = 1.0; private set
    var lAdj = 0.0
    var songOffMs by mutableIntStateOf(0); private set
    fun lyrT() = E.curTime() * lPace + offS()
    /** Every offset on top of the song's time (s): yours, this song's, this output's, the player app's and any desync fix. */
    private fun offS() = (S.loff + songOffMs + Outputs.lyricsOffMs(E.src) + PlayerDelays.ms()) / 1000.0 + lAdj

    fun curSong(): SongMeta? = cur?.m
    fun presentationResult(): LyricsResult? = activeResult?.takeIf { cooldown.remainingMs() == 0L && activeToken == E.coverTok && RetentionRuntime.valid(it) }

    init {
        view.durFn = { E.curDur() }; view.silentFn = { io.github.bozkow.vibevisualizer.audio.Audio.silentMs() }; view.reduceMotion = { E.reduceMotion() }; view.lineAtTop = { if (E.inPip) S.b("aPipTop") else !E.wide && !E.ambient }; view.softScroll = { E.wide && !E.inPip }; view.pipScroll = { E.inPip }; view.quiet = { E.quiet } }

    /* ================= sources ================= */

    data class Prov(val name: String, val desc: String)
    val PROVS = linkedMapOf(
        "local" to Prov("Your lyrics files", "TTML or LRC files you added · kept on this phone"),
        "spicy" to Prov("Spicy Lyrics", "community word-synced lyrics · shared HTTPS service"),
        "amll" to Prov("AMLL TTML DB", "community word-synced TTML lyrics (CC0), found by the Spotify track"),
        "unison" to Prov("Unison", "community word-synced lyrics from Better Lyrics, credited to who synced them"),
        "spotify" to Prov("Musixmatch via Spotify", "Spotify-delivered lyrics · hosted access required · unavailable unless enabled by the service · unofficial"),
        "lrclib" to Prov("LRCLIB", "free, open lyrics database"),
        "netease" to Prov("NetEase Cloud Music", "strong for Japanese, Chinese, Korean · unofficial"),
        "lrcmux" to Prov("LRCMux", "word-synced lyrics gathered from other catalogues (KuGou, LRCLIB, …)"),
        "lrcred" to Prov("lrc.red", "Apple Music’s lyrics, often word-synced, found by the song’s recording code · unofficial"),
        "kugou" to Prov("KuGou", "word-synced, strong for Chinese songs · sends the title and artist to servers in China · unofficial"),
        "qq" to Prov("QQ Music", "word-synced, strong for Chinese songs · sends the title and artist to servers in China · unofficial"),
        "kuwo" to Prov("Kuwo", "word-synced, strong for Chinese songs · sends the title and artist to servers in China · unofficial"),
    )
    // off until you turn them on (Settings → Lyrics → Sources), as in Spicy Lyrics Mobile: they're catalogues in China
    private val OFF_BY_DEFAULT = setOf("kugou", "qq", "kuwo")
    val PROVIDERS = mapOf("musixmatch" to "Musixmatch", "amll" to "AMLL TTML DB", "spicy_lyrics" to "Spicy Lyrics", "apple_music" to "Apple Music", "spotify" to "Spotify", "lrclib" to "LRCLIB", "netease" to "NetEase Cloud Music", "unison" to "Unison", "lrcmux" to "LRCMux", "lrcred" to "lrc.red", "kugou" to "KuGou", "qq" to "QQ Music", "kuwo" to "Kuwo")
    // the sources that can have word-synced lyrics: once line-synced ones are showing, only these are still asked
    private val WORDY = setOf("local", "spicy", "amll", "unison", "lrcmux", "lrcred", "kugou", "qq", "kuwo")

    data class PItem(val k: String, val on: Boolean)
    fun provList(): List<PItem> {
        val out = ArrayList<PItem>(); val seen = HashSet<String>()
        S.str("lprov").split(',').forEach { x -> val kv = x.split(':'); val k = kv[0]; if (PROVS.containsKey(k) && seen.add(k)) out.add(PItem(k, kv.getOrNull(1) != "0")) }
        PROVS.keys.forEach { k -> if (k !in seen) { if (k == "local") out.add(0, PItem(k, true)) else out.add(PItem(k, k !in OFF_BY_DEFAULT)) } }   // your own files come first
        return out
    }
    fun setProv(list: List<PItem>) { S.set("lprov", list.joinToString(",") { it.k + ":" + (if (it.on) 1 else 0) }); lcache.clear() }

    private fun server(path: String): String = io.github.bozkow.vibevisualizer.core.HostedBackend.BASE + path

    private fun dbg(m: String) { if (BuildConfig.DEBUG) android.util.Log.d("VV-lyrics", m) }

    private suspend fun fromLocal(m: SongMeta): LyricsResult? {
        dbg("local keys: " + songKeys(m))
        for (k in songKeys(m)) {
            val v = MyLyrics.get(k) ?: continue
            val r = runCatching { fromText(v.text) }.onFailure { dbg("your file ${v.name}: $it") }.getOrNull() ?: continue
            if (r.lines.isEmpty()) continue
            return LyricsResult(r.lines, r.sync, v.name, Credit("file", name = v.name, writers = r.writers))
        }
        return null
    }

    private val verifiedSpicyTracks = LinkedHashMap<String, JSONObject>()

    private suspend fun fromSpicy(m: SongMeta): LyricsResult? {
        val hosted = io.github.bozkow.vibevisualizer.core.HostedBackend
        if (!hosted.ready()) throw SkipError("Verify this installation in Enable Lyrics; no account needed")
        if (io.github.bozkow.vibevisualizer.BuildConfig.BUILD_TYPE == "debug") android.util.Log.d("VV-hosted", "lookup: verified")
        hosted.keepAlive()
        val base = hosted.BASE + "/api/lyrics"
        val ask = spicyQuery(m) ?: return null
        suspend fun get(q: String) = try { Net.fetch("$base?$q", "spicy", headers = mapOf("Cache-Control" to "no-store, no-cache")) } catch (e: NetError) { Ping.kick(); throw Exception("the lyrics service could not be reached; check status.bozkow.cz") }
        val r = get(ask)
        val j = r.json()
        if (r.code == 404) return null
        if (r.code == 503 && j?.optString("code") == "no_key") throw SkipError("the shared lyrics provider is not configured")
        hosted.rejected(r.code, j?.optString("code"))
        if (r.code == 401 && j?.optString("code") == "credential_required") throw SkipError("Verify this installation again in Enable Lyrics")
        if (r.code == 429) throw Exception("rate limited, try again in a bit")
        if (!r.ok) throw Exception(j?.optString("error")?.ifEmpty { null } ?: "HTTP ${r.code}")
        val json = j ?: throw Exception("not JSON")
        if (m.file.isNotBlank() && m.id.isBlank() && m.isrc.isBlank()) {
            val id = io.github.bozkow.vibevisualizer.lyrics.SpicyRecording.responseId(json)
                ?: throw SkipError("search returned no verifiable track ID")
            val track = verifiedSpicyTracks[id] ?: run {
                val html = Net.fetch("https://open.spotify.com/embed/track/$id")
                if (!html.ok) throw SkipError("could not verify the search result")
                io.github.bozkow.vibevisualizer.lyrics.SpicyRecording.entity(html.text)
                    ?.also { verifiedSpicyTracks[id] = it; if (verifiedSpicyTracks.size > 32) verifiedSpicyTracks.remove(verifiedSpicyTracks.keys.first()) }
                    ?: throw SkipError("could not verify the search result")
            }
            if (!io.github.bozkow.vibevisualizer.lyrics.SpicyRecording.matches(m, id, track))
                throw SkipError("search result is a different recording")
        }
        val parsed = try { parseSpicy(json, m.duration) } catch (_: Exception) { throw Exception("Unrecognized lyrics provider response") }
        val provenance = LyricsProvenance.upstream(r.header("X-Aftertone-Provenance-Version"),
            r.header("X-Aftertone-Upstream-Fetched-At"), r.header("X-Aftertone-Content-Expires-At"),
            RetentionRuntime.now(), RetentionRuntime.generation, RetentionRuntime.days)
            ?: throw SkipError("Spicy lyrics need verified cache-age information from the shared service; other sources remain available")
        val result = LyricsResult(parsed.lines, parsed.sync, parsed.label, parsed.credit, parsed.srcDur, "spicy", provenance, listOf(r.text))
        if (m.file.isNotBlank() && !io.github.bozkow.vibevisualizer.lyrics.SpicyRecording.fitsDuration(result, m.duration))
            throw SkipError("lyrics timing does not fit this file")
        return result
    }

    // AMLL TTML DB (github.com/amll-dev/amll-ttml-db, CC0): word-synced TTML files named by Spotify track id
    private suspend fun fromAmll(m: SongMeta): LyricsResult? {
        val id = Spotify.idFor(m) ?: return null
        val r = Net.fetch("https://raw.githubusercontent.com/amll-dev/amll-ttml-db/main/spotify-lyrics/" + URLEncoder.encode(id, "UTF-8") + ".ttml", "amll")
        if (r.code == 404) return null
        if (!r.ok) throw Exception("HTTP ${r.code}")
        val t = fromText(r.text); if (t.lines.isEmpty()) return null
        return LyricsResult(t.lines, t.sync, "AMLL TTML DB", Credit("amll", writers = t.writers))
    }

    private suspend fun fromSpotifyLyrics(m: SongMeta): LyricsResult? {
        if (!io.github.bozkow.vibevisualizer.core.HostedConfig.spotifyLyricsAvailable) throw SkipError("Spotify Lyrics is temporarily unavailable on the shared service")
        if (!io.github.bozkow.vibevisualizer.core.HostedBackend.ready()) throw SkipError("Verify this installation in Enable Lyrics")
        val base = server("/api/spotify-lyrics")
        val id = Spotify.idFor(m) ?: return null
        val r = try { Net.fetch("$base?id=" + URLEncoder.encode(id, "UTF-8"), "spotifylyr") } catch (e: NetError) { Ping.kick(); throw Exception("the lyrics service could not be reached; check status.bozkow.cz") }
        val j = r.json()
        if (r.code == 404) return null
        if (r.code == 503 && j?.optString("code") == "no_cookie") throw SkipError("Spotify Lyrics is temporarily unavailable on the shared service")
        if (!r.ok) throw Exception(j?.optString("error")?.ifEmpty { null } ?: "HTTP ${r.code}")
        return SourceParse.spotify(j)
    }

    private suspend fun fromLrclib(m: SongMeta): LyricsResult? {
        suspend fun get(u: String): org.json.JSONObject? {   // a free service that sometimes answers 503/429 under load: retry with backoff
            var i = 0
            while (true) {
                val r = try { Net.fetch(u, "lrclib") } catch (e: NetError) { if (i < 2) { delay(1000L * (i + 1)); i++; continue }; throw Exception("offline or blocked") }
                if (r.code == 404) return null
                if (r.ok) return r.json() ?: r.jsonArray()?.let { a -> org.json.JSONObject().put("_list", a) }
                if ((r.code >= 500 || r.code == 429) && i < 2) { delay((r.header("Retry-After")?.toLongOrNull() ?: 0) * 1000L + if (r.header("Retry-After") == null) 1200L * (i + 1) else 0); i++; continue }
                throw Exception(if (r.code == 503) "the service is busy right now (HTTP 503), try again in a moment" else "HTTP ${r.code}")
            }
        }
        fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
        var q = "track_name=" + enc(m.title) + "&artist_name=" + enc(m.artist)
        if (m.album.isNotEmpty()) q += "&album_name=" + enc(m.album)
        if (m.duration > 0) q += "&duration=" + Math.round(m.duration)
        var d: org.json.JSONObject? = null; var getErr: Exception? = null
        try { d = get("https://lrclib.net/api/get?$q") } catch (e: Exception) { getErr = e }   // exact lookup failed: still try search
        if (d == null) {
            val s = get("https://lrclib.net/api/search?" + if (m.artist.isNotEmpty()) "track_name=" + enc(m.title) + "&artist_name=" + enc(m.artist) else "q=" + enc(m.title))
            val a = s?.optJSONArray("_list")
            if (a != null && a.length() > 0) {   // several versions: the synced one closest in length to this song
                val items = (0 until a.length()).map { a.getJSONObject(it) }
                fun off(x: org.json.JSONObject) = if (m.duration > 0 && x.optDouble("duration", 0.0) > 0) abs(x.optDouble("duration") - m.duration) else 99.0
                d = items.sortedWith(compareBy<org.json.JSONObject>({ if (it.optString("syncedLyrics").isNotEmpty() && !it.isNull("syncedLyrics")) 0 else 1 }, { off(it) })).first()
            }
        }
        if (d == null) { if (getErr != null) throw getErr; return null }
        return SourceParse.lrclib(d)
    }

    private suspend fun fromNetease(m: SongMeta): LyricsResult? {
        if (m.title.isEmpty()) return null
        if (!Server.set) return fromNeteaseHere(m)   // without a server: asked from the phone, as the server asks it
        val base = server("/api/netease")
        val q = "title=" + URLEncoder.encode(m.title, "UTF-8") + "&artist=" + URLEncoder.encode(m.artist.split(',')[0].trim(), "UTF-8") + "&duration=" + Math.round(m.duration)
        val r = try { Net.fetch("$base?$q", "netease") } catch (e: NetError) { Ping.kick(); throw Exception("the lyrics service could not be reached; check status.bozkow.cz") }
        val j = r.json()
        if (r.code == 404) return null
        if (!r.ok) throw Exception(j?.optString("error")?.ifEmpty { null } ?: "HTTP ${r.code}")
        return SourceParse.netease(j)
    }

    /** NetEase Cloud Music asked from the phone (its unofficial API, as your server asks it): the best match by name, artist
     *  and length (a title, or the artist and the length, must match: never "some song"), then its lyrics with their
     *  translation and romanization. */
    private suspend fun fromNeteaseHere(m: SongMeta): LyricsResult? {
        val h = mapOf("User-Agent" to "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0 Safari/537.36", "Referer" to "https://music.163.com/")
        val artist = firstArtist(m.artist)
        // names compared without brackets, case and punctuation (letters of every script kept)
        fun norm(s: String) = s.lowercase().replace(Regex("\\s*[(\\[（【].*?[)\\]）】]"), "").replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
        val r = try { Net.fetch("https://music.163.com/api/search/get?" + "s=" + URLEncoder.encode((m.title + " " + artist).trim(), "UTF-8") + "&type=1&limit=10", "netease", "GET", h) }
            catch (e: NetError) { throw Exception("NetEase could not be reached") }
        if (!r.ok) throw Exception("NetEase answered HTTP ${r.code}")
        val songs = r.json()?.optJSONObject("result")?.optJSONArray("songs") ?: return null
        val t = norm(m.title); val a = norm(artist)
        var best: org.json.JSONObject? = null; var score = -1
        for (k in 0 until songs.length()) {
            val s = songs.optJSONObject(k) ?: continue
            val n = norm(s.optString("name"))
            var sc = if (n == t) 4 else if (t.isNotEmpty() && n.isNotEmpty() && (n.contains(t) || t.contains(n))) 2 else 0
            val ar = s.optJSONArray("artists")
            val arts = norm((0 until (ar?.length() ?: 0)).joinToString(" ") { ar!!.optJSONObject(it)?.optString("name").orEmpty() })
            if (a.isNotEmpty() && arts.contains(a)) sc += 3
            val dur = s.optDouble("duration", 0.0) / 1000
            if (m.duration > 0 && dur > 0 && abs(dur - m.duration) <= 4) sc += 2
            if (sc > score) { best = s; score = sc }
        }
        val b = best ?: return null
        if (score < 4) return null
        val ly = Net.fetch("https://music.163.com/api/song/lyric?id=" + b.optLong("id") + "&lv=1&kv=1&tv=-1&rv=-1", "netease", "GET", h).json() ?: return null
        if (ly.optBoolean("nolyric") || ly.optBoolean("uncollected")) return null
        return SourceParse.netease(org.json.JSONObject().put("lrc", ly.optJSONObject("lrc")?.optString("lyric").orEmpty())
            .put("tlyric", ly.optJSONObject("tlyric")?.optString("lyric").orEmpty()).put("romalrc", ly.optJSONObject("romalrc")?.optString("lyric").orEmpty()))
    }

    // the same song by its names: equal once case, accents and punctuation are gone (Spicy Lyrics Mobile's matcher)
    private fun sameArtist(theirs: String, ours: String): Boolean {
        val a = Match.key(theirs); val b = Match.key(ours)
        return a.isNotEmpty() && b.isNotEmpty() && (a == b || a.contains(b) || b.contains(a) || Match.key(firstArtist(ours)).let { it.isNotEmpty() && a.contains(it) })
    }

    // Unison (unison.boidu.dev, Better Lyrics' community lyrics), as Spicy Lyrics Mobile asks it: by name, then a search
    private suspend fun fromUnison(m: SongMeta): LyricsResult? {
        if (m.title.isEmpty()) return null
        fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
        fun fits(o: org.json.JSONObject) = Match.sameTitle(o.optString("song").ifEmpty { o.optString("title") }, m.title) && sameArtist(o.optString("artist"), m.artist)
        suspend fun get(u: String): Resp? { val r = Net.fetch(u, "unison"); if (r.code == 404) return null; if (!r.ok) throw Exception("HTTP ${r.code}"); return r }
        get("https://unison.boidu.dev/lyrics?song=" + enc(m.title) + "&artist=" + enc(firstArtist(m.artist)))?.json()?.optJSONObject("data")?.let { d -> if (fits(d)) SourceParse.unison(d)?.let { return it } }
        val hits = get("https://unison.boidu.dev/lyrics/search?q=" + enc(firstArtist(m.artist) + " " + m.title))?.json()?.optJSONArray("data") ?: return null
        val id = (0 until hits.length()).mapNotNull { hits.optJSONObject(it) }.firstOrNull(::fits)?.opt("id")?.toString() ?: return null
        return get("https://unison.boidu.dev/lyrics/" + enc(id))?.json()?.optJSONObject("data")?.let(SourceParse::unison)
    }

    /* ---- more catalogues (as Spicy Lyrics Mobile asks them; their formats in lyrics/ChineseCatalogues.kt) ---- */

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    /** A catalogue's search hit is this song: title, artist and length. */
    private fun hitIs(title: String, artist: String, secs: Int, m: SongMeta) = CatalogueTitles.sameTitle(title, m.title) &&
        CatalogueTitles.sameArtist(artist, m.artist, title, m.title, secs, Math.round(m.duration).toInt()) && CatalogueTitles.sameLength(secs, Math.round(m.duration).toInt())

    // lrc.red (lrc.red): Apple Music's lyrics by the recording's ISRC; Spotify says it, a search finds it otherwise
    private suspend fun fromLrcRed(m: SongMeta): LyricsResult? {
        if (m.title.isEmpty()) return null
        suspend fun song(isrc: String): LyricsResult? {
            val r = Net.fetch("https://lrc.red/s/" + enc(isrc) + ".song.json", "lrcred")
            if (r.code == 404) return null
            if (!r.ok) throw Exception("HTTP ${r.code}")
            return SourceParse.lrcred(r.json() ?: return null)
        }
        if (m.isrc.isNotEmpty()) return song(m.isrc)
        val r = Net.fetch("https://lrc.red/search.json?q=" + enc(m.title + " " + firstArtist(m.artist)), "lrcred")
        if (!r.ok) throw Exception("HTTP ${r.code}")
        val hits = r.json()?.optJSONArray("hits") ?: return null
        val isrcs = (0 until hits.length()).mapNotNull { hits.optJSONObject(it) }
            .filter { hitIs(it.optString("title"), it.optString("artist"), Math.round(it.optDouble("duration", 0.0)).toInt(), m) }.map { it.optString("isrc") }.filter { it.isNotEmpty() }
        for (isrc in isrcs.take(3)) song(isrc)?.let { return it }
        return null
    }

    // KuGou: a search, the song's lyrics candidates, then its word-synced KRC (or its LRC)
    private suspend fun fromKugou(m: SongMeta): LyricsResult? {
        if (m.title.isEmpty()) return null
        val kw = enc(firstArtist(m.artist) + " " + m.title)
        val s = Net.fetch("https://mobileservice.kugou.com/api/v3/search/song?format=json&keyword=$kw&page=1&pagesize=8", "kugou")
        if (!s.ok) throw Exception("HTTP ${s.code}")
        val songs = s.json()?.optJSONObject("data")?.optJSONArray("info") ?: return null
        for (i in 0 until songs.length()) {
            val o = songs.optJSONObject(i) ?: continue
            val secs = o.optInt("duration")
            if (!hitIs(o.optString("songname"), o.optString("singername"), secs, m)) continue
            val hash = o.optString("hash"); if (hash.isEmpty()) continue
            val response = Net.fetch("https://krcs.kugou.com/search?ver=1&man=yes&client=mobi&keyword=$kw&duration=${secs * 1000}&hash=" + enc(hash), "kugou")
            if (!response.ok) throw Exception("HTTP ${response.code}")
            val candidates = response.json()?.optJSONArray("candidates") ?: continue
            for (candidate in io.github.bozkow.vibevisualizer.lyrics.kugouCandidates(candidates, m)) {
                val id = candidate.optString("id"); val key = candidate.optString("accesskey")
                for (fmt in listOf("krc", "lrc")) {
                    val downloaded = Net.fetch("https://lyrics.kugou.com/download?ver=1&client=pc&id=" + enc(id) + "&accesskey=" + enc(key) + "&fmt=$fmt&charset=utf8", "kugou")
                    if (downloaded.code == 404) continue
                    if (!downloaded.ok) throw Exception("HTTP ${downloaded.code}")
                    val content = downloaded.json()?.optString("content")?.takeIf { it.isNotBlank() } ?: continue
                    val result = if (fmt == "krc") KrcCodec.decode(content)?.let { SourceParse.catalogue(KrcCodec.lines(it), true, "KuGou", "kugou", m.title, m.artist) }
                        else runCatching { String(java.util.Base64.getDecoder().decode(content), Charsets.UTF_8) }.getOrNull()?.let { SourceParse.catalogue(parseLRC(it), true, "KuGou", "kugou", m.title, m.artist) }
                    if (result != null && result.lines.any { !it.dots && it.text.isNotBlank() }) return result
                }
            }
        }
        return null
    }

    // QQ Music: a search, then the song's word-synced QRC (encrypted) or its LRC
    private suspend fun fromQq(m: SongMeta): LyricsResult? {
        if (m.title.isEmpty()) return null
        val ref = mapOf("Referer" to "https://y.qq.com/")
        val q = org.json.JSONObject().put("req_1", org.json.JSONObject().put("module", "music.search.SearchCgiService").put("method", "DoSearchForQQMusicDesktop")
            .put("param", org.json.JSONObject().put("num_per_page", 8).put("page_num", 1).put("query", firstArtist(m.artist) + " " + m.title).put("search_type", 0)))
        val s = Net.fetch("https://u.y.qq.com/cgi-bin/musicu.fcg", "qq", "POST", ref, q.toString().toByteArray(), "application/json")
        if (!s.ok) throw Exception("HTTP ${s.code}")
        val root = s.json() ?: throw Exception("not JSON")
        val req = root.optJSONObject("req_1")
        if (root.optInt("code") != 0 || req == null || req.optInt("code") != 0) throw Exception("the search is busy, try again later")   // QQ throttles an address for a while
        val list = req.optJSONObject("data")?.optJSONObject("body")?.optJSONObject("song")?.optJSONArray("list") ?: return null
        for (i in 0 until list.length()) {
            val o = list.optJSONObject(i) ?: continue
            val singers = o.optJSONArray("singer")?.let { a -> (0 until a.length()).joinToString(" ") { a.optJSONObject(it)?.optString("name") ?: "" } } ?: ""
            if (!hitIs(o.optString("name"), singers, o.optInt("interval"), m)) continue
            val mid = o.optString("mid"); if (mid.isEmpty()) continue
            val pl = org.json.JSONObject().put("comm", org.json.JSONObject().put("ct", "19").put("cv", "1873").put("uin", "0"))
                .put("req", org.json.JSONObject().put("module", "music.musichallSong.PlayLyricInfo").put("method", "GetPlayLyricInfo")
                    .put("param", org.json.JSONObject().put("songMID", mid).put("qrc", 1).put("qrc_t", 0).put("trans", 1).put("roma", 1).put("crypt", 1)))
            val v = Net.fetch("https://u.y.qq.com/cgi-bin/musicu.fcg", "qq", "POST", ref, pl.toString().toByteArray(), "application/json").json()?.optJSONObject("req")?.optJSONObject("data")?.optString("lyric") ?: ""
            val qrc = when { v.trim().startsWith("[") -> v; v.length > 64 && v.all { it.isWhitespace() || it in "0123456789abcdefABCDEF" } -> QrcCodec.decrypt(v); else -> null }
            qrc?.let(QrcCodec::toTtml)?.let { fromText(it) }?.let { t -> SourceParse.catalogue(t.lines, true, "QQ Music", "qq", m.title, m.artist)?.let { return it } }
            val lrc = Net.fetch("https://c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg?songmid=" + enc(mid) + "&format=json&nobase64=1", "qq", headers = ref).json()?.optString("lyric") ?: ""
            if (lrc.isNotBlank()) SourceParse.catalogue(parseLRC(lrc), true, "QQ Music", "qq", m.title, m.artist)?.let { return it }
        }
        return null
    }

    // Kuwo: a search, then the song's lyrics with word timing where it has it
    private suspend fun fromKuwo(m: SongMeta): LyricsResult? {
        if (m.title.isEmpty()) return null
        val ref = mapOf("Referer" to "https://www.kuwo.cn/")
        // without the last ones the search leaves out licensed originals and returns only covers and remixes
        val s = Net.fetch("https://search.kuwo.cn/r.s?all=" + enc(firstArtist(m.artist) + " " + m.title) + "&ft=music&client=kt&cluster=0&pn=0&rn=8&rformat=json&encoding=utf8" +
            "&vipver=1&strategy=2012&mobi=1&issubtitle=1&show_copyright_off=1", "kuwo", headers = ref)
        if (!s.ok) throw Exception("HTTP ${s.code}")
        var fallback: LyricsResult? = null
        val songs = KuwoLyrics.search(s.text).filter { hitIs(it.title, it.artist, it.seconds, m) && (!KuwoLyrics.CUT.containsMatchIn(it.title) || KuwoLyrics.CUT.containsMatchIn(m.title)) }
        for (song in songs.take(KuwoLyrics.TRIES)) {
            val r = Net.fetch("https://newlyric.kuwo.cn/newlyric.lrc?" + KuwoLyrics.query(song.rid), "kuwo", headers = ref)
            if (!r.ok) continue
            val text = KuwoLyrics.body(r.body) ?: continue
            KuwoLyrics.krc(text)?.let { SourceParse.catalogue(KrcCodec.lines(it), true, "Kuwo", "kuwo", m.title, m.artist) }?.let { return it }   // the first word-timed one
            if (fallback == null) fallback = SourceParse.catalogue(parseLRC(KuwoLyrics.lrc(text)), true, "Kuwo", "kuwo", m.title, m.artist)
        }
        return fallback
    }

    // LRCMux (api.lrcmux.dev): word-synced lyrics it gathers from other catalogues, matched by title and length
    private suspend fun fromLrcmux(m: SongMeta): LyricsResult? {
        if (m.title.isEmpty() || m.duration <= 0) return null
        fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
        val r = Net.fetch("https://api.lrcmux.dev/get?artist=" + enc(firstArtist(m.artist)) + "&title=" + enc(m.title) + "&duration=" + Math.round(m.duration) + "&format=json&level=word", "lrcmux")
        if (r.code == 404) return null
        if (!r.ok) throw Exception("HTTP ${r.code}")
        val j = r.json() ?: throw Exception("not JSON")
        return SourceParse.lrcmux(j, m.title, m.album)
    }

    /* ================= one lookup ================= */

    /** Every source in your order until one has the song. skip: sources not to ask (another source for this song);
     *  fresh: past the saved lyrics. */
    private val cooldown get() = io.github.bozkow.vibevisualizer.core.LyricsRequests.cooldown
    private var cooldownJob: Job? = null
    fun rateLimited() {
        if (!S.lyrics || cooldown.remainingMs() == 0L) return
        loadJob?.cancel(); decorateJob?.cancel(); romJob?.cancel(); creditPrefetchJob?.cancel(); trTok++
        clear("Whoa, slow down!", "Lyrics are paused for a minute. They will retry automatically.", "wait", always = true)
        if (cooldownJob?.isActive == true) return
        cooldownJob = Vibe.scope.launch {
            while (cooldown.remainingMs() > 0) delay(cooldown.remainingMs())
            cooldownJob = null
            if (S.lyrics) { val c = cur; if (c != null) load(c.m, E.coverTok, c.skip) else clear("", kind = "none") }
        }
    }
    private val lookupGate = io.github.bozkow.vibevisualizer.core.RequestGate(8, 10_000)
    fun load(m: SongMeta, tok: Int, skip: List<String> = emptyList(), fresh: Boolean = false) {
        loadJob?.cancel()
        cur = Cur(m, keyOf(m), skip)
        if (S.lyrics && cooldown.remainingMs() > 0) { rateLimited(); return }
        if (!S.lyrics) { disable(); return }
        loadJob = Vibe.scope.launch { doLoad(m, tok, skip, fresh) }
    }

    private suspend fun doLoad(m: SongMeta, tok: Int, skip: List<String>, fresh: Boolean) {
        if (cooldown.remainingMs() > 0) { rateLimited(); return }
        if (lookupGate.waitMs(android.os.SystemClock.elapsedRealtime()) > 0) {
            io.github.bozkow.vibevisualizer.core.LyricsRequests.pause(); return
        }
        loading()
        val quick = wall() - lyAskAt < 1200; lyAskAt = wall()
        // skipping through songs: only ask for the one you stop on (lyrics got ready ahead show at once)
        val ready = !fresh && (lcache.containsKey(keyOf(m)) || soft.containsKey(softKey(m)))
        if (quick && !fresh && !ready) { delay(650); if (tok != E.coverTok) return }
        val skipS = skip.toSet(); val order = provList().filter { it.on && it.k !in skipS }.map { it.k }
        val log = ArrayList<Look>()
        fun note(p: String, st: String, ms: Long? = null) { log.add(Look(p, st, ms)); if (tok == E.coverTok) { lookupLog.clear(); lookupLog.addAll(log) } }
        lookupLog.clear(); lookupSong = (if (m.artist.isNotEmpty()) m.artist + " – " else "") + m.title
        if (order.isEmpty()) { if (skipS.isNotEmpty()) return otherDone(m, tok); clear("All lyrics sources are off", "", "none", listOf(E.Act("Settings", pri = true) { E.openSettings("lyrics") })); return }
        val key = keyOf(m)
        cur = Cur(m, key, skip)
        var cached: LyricsResult? = null
        if (!fresh) {
            if (order[0] == "local") { val r = runCatching { fromLocal(m) }.getOrNull(); if (tok != E.coverTok) return; if (r != null) { r.prov = "local"; note("local", "found"); apply(r); return } }   // your own file wins, also over saved lyrics
            cached = lcache[key]?.takeIf { !SourceParse.placeholder(it.lines) }
            cached?.let { r -> note(r.prov ?: "?", "from memory; checking sources above it"); apply(r) }
            val saved = if (cached == null) LyricsCache.get(key) else null; if (tok != E.coverTok) return
            when {
                // a "no lyrics" note saved before it was told apart: looked up again
                saved is LyricsCache.Got.Hit && !SourceParse.placeholder(saved.r.lines) -> { cached = saved.r; lcache[key] = saved.r; note(saved.r.prov ?: "?", "saved on this device; checking sources above it"); apply(saved.r) }
                saved is LyricsCache.Got.Miss -> { note("—", "saved: no lyrics"); clear("No lyrics for this song", "None of your sources had it lately.", "none", listOf(E.Act("Look again") { clearSong() })); return }
                else -> {}
            }
        }
        val errs = ArrayList<String>()
        var cacheMiss = true
        var answered = false   // a source answered (not found): a failing one doesn't make it "couldn't load"
        // Spicy Lyrics Mobile's lookup: the first source asks alone (one request usually settles the song); if it misses
        // or takes over a second, the rest are asked together. Better timing wins (word-synced over line-synced over
        // not synced), your order breaks ties. The first answer shows as soon as every source above it is done, and a
        // better-timed one that lands in the next few seconds replaces it.
        class Got(val r: LyricsResult?, val e: Exception?, val ms: Long)
        val asks = HashMap<String, Deferred<Got>>()
        val done = HashMap<String, Got>()        // answers in so far, in any order
        var best: LyricsResult? = cached
        var shown: LyricsResult? = cached
        var mergedSignature: String? = null          // on screen now (an early answer, or the best so far)
        // looked up ahead without the song's length: shown at once, and the usual lookup checks it
        if (!fresh && skipS.isEmpty()) soft.remove(softKey(m))?.takeIf(RetentionRuntime::valid)?.let { r -> shown = r; note(r.prov ?: "?", "looked up ahead"); apply(r) }
        val place = order.withIndex().associate { it.value to it.index }
        fun usable(r: LyricsResult?) = r != null && r.lines.any { !it.dots } && !SourceParse.placeholder(r.lines)
        fun canBeat(p: String) = best.let { b -> b == null || (p != b.prov && (
            (place[p] ?: 99) < (place[b.prov] ?: 99) || rank(b) == 0 ||
            (rank(b) < top && p in WORDY) || (S.b("lmerge") && p in WORDY && LyricsMerge.needsTiming(b)))) }
        val resting = order.associateWith { ladder(it).openUntil(wall()) }
        val preferred = order.firstOrNull { p -> resting[p] == null && p != "local" &&
            (p != "spotify" || io.github.bozkow.vibevisualizer.core.HostedConfig.spotifyLyricsAvailable) && (p != "spicy" || io.github.bozkow.vibevisualizer.core.HostedBackend.ready()) }
        coroutineScope {
            fun ask(p: String): Deferred<Got> = asks.getOrPut(p) { async {
                val a = now()
                val g = try { Got(timed(p, m, primary = p == preferred), null, (now() - a).toLong()) }
                catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { Got(null, e, (now() - a).toLong()) }
                done[p] = g; g
            } }
            // a slow source above shouldn't hold back lyrics that are already here: after 1.5 s the best answer in so far
            // shows (better timed first, then your order); a higher-priority answer can replace it until this lookup finishes
            launch {
                delay(1500)
                while (shown == null && tok == E.coverTok) {
                    val pick = done.entries.filter { usable(it.value.r) }.maxWithOrNull(compareBy<Map.Entry<String, Got>> { rank(it.value.r!!) }.thenByDescending { place[it.key] ?: 99 })
                    if (pick != null) {
                        val r = pick.value.r!!
                        r.prov = pick.key
                        shown = r
                        note(pick.key, "shown early, while a source above it answers")
                        apply(r)
                        break
                    }
                    delay(200)
                }
            }
            fun fanOut() { for (q in order) if (resting[q] == null && canBeat(q)) ask(q) }
            var fanned = false
            for (p in order) {
                if (!canBeat(p)) continue
                resting[p]?.let { until -> note(p, "resting after errors, back at " + java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(until))) }
                if (resting[p] != null) continue
                val d = ask(p)
                val lead = !fanned && p != "local"
                var g: Got? = if (lead) withTimeoutOrNull(700) { d.await() } else null
                if (lead && g == null) { fanned = true; fanOut() }
                if (g == null) g = d.await()
                if (tok != E.coverTok) break
                val r = g.r
                when {
                    g.e is SkipError -> { cacheMiss = false; note(p, "skipped: " + g.e.message) }
                    g.e != null -> {
                        note(p, "failed: " + (g.e.message ?: g.e.javaClass.simpleName), g.ms)
                        errs.add(PROVS.getValue(p).name + ": " + (g.e.message ?: "error"))
                        if (p != "local") ladder(p).failure(wall())
                        if (p == "spicy") SpicyStatus.failed()   // is it them? (their status page)
                    }
                    r != null && SourceParse.placeholder(r.lines) -> { ladder(p).success(); answered = true; note(p, "not found (only a “no lyrics” note)", g.ms) }
                    r != null && r.lines.any { !it.dots } -> {
                        ladder(p).success()
                        r.prov = p
                        val b = best
                        val better = lyricsCandidateBeats(rank(r), place[p] ?: 99, b?.let(::rank), place[b?.prov] ?: 99)
                        note(p, "found: " + (if (r.sync) (if (r.lines.any { it.words != null }) "word-synced" else "line-synced") else "not synced") + if (b != null && !better) " (not used)" else "", g.ms)
                        if (better) {
                            best = r

                            // on screen unless an early answer is there that this doesn't beat: better timed, or as well timed
                            // from higher in your order. Each request has its own timeout; no extra wall-clock cut-off
                            // may discard a higher-priority answer that is still in flight.
                            val s = shown
                            val beats = s == null || (s !== r && lyricsCandidateBeats(rank(r), place[p] ?: 99, rank(s), place[s.prov] ?: 99))
                            if (beats) { shown = r; apply(r) }
                            if (tok != E.coverTok) break
                        }
                        val base = best
                        if (base != null) {
                            val answers = order.mapNotNull { q -> (done[q]?.r ?: cached?.takeIf { it.prov == q })?.also { it.prov = q } }
                                .filter { RetentionRuntime.valid(it) && usable(it) }
                            val words = answers.firstOrNull() ?: base
                            val merged = if (S.b("lmerge")) withContext(Dispatchers.Default) { LyricsMerge.merge(words, answers.filter { it !== words }, m.title, m.artist) } else null
                            if (tok != E.coverTok) break
                            val signature = merged?.toJson()?.toString()
                            val presentation = if (merged != null && signature == mergedSignature && shown != null) shown!! else merged ?: base
                            if (merged != null) mergedSignature = signature
                            if (skipS.isEmpty()) { lcache[key] = presentation; LyricsCache.put(key, presentation); refreshCounts() }
                            if (merged != null || shown === base || shown == null || lyricsCandidateBeats(rank(base), place[base.prov] ?: 99, shown?.let(::rank), place[shown?.prov] ?: 99)) {
                                if (shown !== presentation) { shown = presentation; apply(presentation) }
                            }
                        }
                    }
                    else -> { ladder(p).success(); answered = true; note(p, "not found", g.ms) }
                }
                if (lead) { fanned = true; fanOut() }
            }
            coroutineContext.cancelChildren()   // what's still out can't do better
        }
        if (tok != E.coverTok || best != null) return
        if (skipS.isNotEmpty()) return otherDone(m, tok)
        if (errs.isEmpty() && cacheMiss) LyricsCache.put(key, null)   // remember "none" for a day; failures aren't remembered
        // only when no source could answer is it an error; else there are none, and the ones that failed are asked again
        // next time (nothing is remembered then)
        if (errs.isNotEmpty() && answered) clear("No lyrics for this song", errs.joinToString(" · ") { it.substringBefore(":") } + " didn’t answer; the rest had none.", "none", listOf(
            E.Act("Try again", pri = true) { ladders.clear(); lcache.remove(key); Vibe.scope.launch { LyricsCache.del(key) }; load(m, E.coverTok) }))
        else if (errs.isNotEmpty()) clear("Couldn’t load lyrics", errs.first(), "none", listOf(
            E.Act("Try again", pri = true) { ladders.clear(); lcache.remove(key); Vibe.scope.launch { LyricsCache.del(key) }; load(m, E.coverTok) },
            E.Act("Copy details") { copy(m.artist + " – " + m.title + "\n" + errs.joinToString("\n")); E.copied("Details") }), err = true)
        else clear("No lyrics for this song", "It may be instrumental. You can add your own .lrc or .ttml file.", "none", listOf(E.Act("Add a file") { FilePicker.lyrics?.invoke(true) }))
    }

    /** Bound active source work; waiting for a concurrency slot must not consume its network budget. */
    private val fallbackSlots = kotlinx.coroutines.sync.Semaphore(3)
    private suspend fun timed(p: String, m: SongMeta, primary: Boolean = false): LyricsResult? {
        cooldown.check()
        var r: LyricsResult? = null
        val trace = io.github.bozkow.vibevisualizer.core.LookupRequestTrace(primary)
        val limit = 60_000L
        val queued = !primary && p != "local"
        val completed = kotlinx.coroutines.withContext(trace) {
            if (queued) trace.phase = "waiting for fallback slot"
            sourceRequestBudget(if (queued) fallbackSlots else null, limit) {
                trace.phase = "preparing source"
                cooldown.check()
                r = fetchFrom(p, m); cooldown.check(); true
            }
        }
        if (completed == null) {
            val detail = "no answer in ${limit/1000} s (${trace.phase})"
            if (kotlin.coroutines.coroutineContext[io.github.bozkow.vibevisualizer.core.SpeculativeRequest.Key] == null)
                Reports.report("lookup timeout", "$p: $detail", "lyrics")
            throw Exception(detail)
        }
        return r
    }

    private fun keyOf(m: SongMeta) = listOf(io.github.bozkow.vibevisualizer.lyrics.onlineLyricsIdentity(m), provList().filter { it.on }.joinToString(",") { it.k } + (if (S.b("lbetter")) "+w" else "+o") + (if (S.b("lmerge")) "+merge1" else "")).joinToString("|").let { if (m.file.isNotBlank()) it else it.lowercase() }
    private fun softKey(m: SongMeta) = if (m.file.isNotBlank()) io.github.bozkow.vibevisualizer.lyrics.onlineLyricsIdentity(m) else (m.artist + "|" + m.title).lowercase()
    private val soft = RetainedLyricsMap(RetentionRuntime::valid)   // looked up ahead for a song whose length wasn't known yet

    /** The next song's lyrics, looked up ahead while this one plays and kept (in memory and on this phone), so they show
     *  the moment it starts. Quietly: nothing on screen changes, no source is rested for failing here, and a failure
     *  isn't remembered. The first source asks alone; unless it has word timing, the rest that could do better together. */
    suspend fun preload(m: SongMeta) {
        if (!S.lyrics || cooldown.remainingMs() > 0) return
        val key = keyOf(m)
        if (lcache.containsKey(key) || soft.containsKey(softKey(m))) return
        if (LyricsCache.get(key) !is LyricsCache.Got.Absent) return
        val order = provList().filter { it.on && it.k != "local" }.map { it.k }.filter { ladder(it).openUntil(wall()) == null }
        if (order.isEmpty()) return
        var best: LyricsResult? = null; var bestAt = 99; var errs = false
        fun take(p: String, r: LyricsResult?) {
            if (r == null || !RetentionRuntime.valid(r) || r.lines.none { !it.dots } || SourceParse.placeholder(r.lines)) return
            val i = order.indexOf(p); val b = best
            if (b == null || rank(r) > rank(b) || (rank(r) == rank(b) && i < bestAt)) { r.prov = p; best = r; bestAt = i }
        }
        suspend fun ask(p: String): LyricsResult? = try { timed(p, m) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { errs = true; null }
        take(order[0], ask(order[0]))
        if (best.let { it == null || rank(it) < top }) coroutineScope {
            order.drop(1).filter { p -> best.let { b -> b == null || rank(b) == 0 || (rank(b) == 1 && top == 2 && p in WORDY) } }
                .map { p -> async { p to ask(p) } }.map { it.await() }.forEach { (p, r) -> take(p, r) }
        }
        cooldown.check()
        val r = best
        if (m.duration <= 0) { if (r != null) { soft[softKey(m)] = r; while (soft.size > 10) soft.remove(soft.keys.first()) }; return }
        if (r != null) { lcache[key] = r; LyricsCache.put(key, r) }
        else if (!errs) LyricsCache.put(key, null)   // "none" for a day, as a lookup would
    }

    private suspend fun fetchFrom(p: String, m: SongMeta): LyricsResult? = when (p) {
        "local" -> fromLocal(m); "spicy" -> fromSpicy(m); "amll" -> fromAmll(m); "spotify" -> fromSpotifyLyrics(m)
        "lrclib" -> fromLrclib(m); "unison" -> fromUnison(m); "lrcmux" -> fromLrcmux(m)
        "lrcred" -> fromLrcRed(m); "kugou" -> fromKugou(m); "qq" -> fromQq(m); "kuwo" -> fromKuwo(m); else -> fromNetease(m)
    }

    /** How well timed, for choosing between sources: 2 word-synced, 1 line-synced, 0 not synced. Your order decides
     *  between synced ones (word and line timing both count as 1): a source lower down was used over Spicy Lyrics'
     *  community lyrics just for having word timing ("it prefers KuGou"). With Settings → Lyrics → Word timing over your
     *  order (`lbetter`), word timing beats line timing again, as in Spicy Lyrics Mobile. */
    private fun rank(r: LyricsResult): Int { val k = if (!r.sync) 0 else if (r.lines.any { it.words != null }) 2 else 1; return if (S.b("lbetter")) k else minOf(k, 1) }
    private val top get() = if (S.b("lbetter")) 2 else 1   // the best rank there is: no source below can beat it

    // a source that fails twice in a row rests a while, longer each time (Spicy Lyrics Mobile's back-off ladder)
    private val ladders = HashMap<String, BackoffLadder>()
    private fun ladder(p: String) = synchronized(ladders) { ladders.getOrPut(p) { BackoffLadder() } }

    /** "Wrong lyrics?": the next source in your order for this song (not saved); after the last one, back to the first. */
    fun other() {
        val c = cur
        if (c == null || (L.isEmpty() && c.skip.isEmpty())) { E.toast("No lyrics to replace", "warn"); return }
        val used = if (L.isNotEmpty() && credit != null) (c.skip + listOfNotNull(prov())).filter { it.isNotEmpty() } else c.skip
        E.toast("Trying another source…", "ok")
        load(c.m, E.coverTok, used, true)
    }

    // the source that found the lyrics showing: from the lookup, not the credit, which can name where that source got them
    // (Spicy Lyrics says "apple_music" for some songs, so "Wrong lyrics?" asked Spicy Lyrics again)
    private var shownProv: String? = null
    private fun prov(): String? = shownProv ?: when (val s = credit?.source) { "spicy_lyrics" -> "spicy"; "file" -> "local"; else -> s }
    private fun otherDone(m: SongMeta, tok: Int) { E.toast("No other source has this song", "warn"); if (tok == E.coverTok) load(m, tok) }

    /* ================= on screen ================= */

    /** A song change: the old lyrics fade out, and "Looking for lyrics…" only shows if finding the new ones takes a while. */
    fun disable() { loadJob?.cancel(); decorateJob?.cancel(); creditPrefetchJob?.cancel(); romJob?.cancel(); trTok++; clear("", kind = "none"); lookupLog.clear() }

    fun loading() {
        if (!S.lyrics) { disable(); return }
        loadT?.cancel()
        val was = empty   // from one song without lyrics to the next, the big cover stays while looking
        if (L.isNotEmpty() && !S.low && !E.reduceMotion()) view.leave() else clear("", "", "")
        empty = was
        loadT = Vibe.scope.launch { delay(500); clear("Looking for lyrics…", "", "load"); empty = was }
    }

    fun clear(m: String, sub: String = "", kind: String = "", actions: List<E.Act> = emptyList(), err: Boolean = false, always: Boolean = false) {
        if (S.lyrics && cooldown.remainingMs() > 0 && kind != "wait") return
        loadT?.cancel(); view.freeEnd()
        activeResult = null; activeToken = -1
        L = emptyList(); lsync = false; credit = null; label = ""; shownProv = null
        render(null, false)
        empty = kind == "none"
        msg = if (m.isEmpty() || (kind == "none" && !err && !always && !S.b("lnotice"))) null else Msg(m, sub, kind, actions, err)   // ([always]: the DJ's note, not a "no lyrics" one)
    }

    private var activeResult: LyricsResult? = null
    private var activeToken = -1
    private var retentionSweepAt = 0L
    private var retentionStarted = false
    /** Called before drawing; also by an independent coroutine while paused/backgrounded. */
    fun checkRetention() {
        if (!retentionStarted) {
            retentionStarted = true
            Vibe.scope.launch { while (true) { delay(1000); checkRetention() } }
            Vibe.scope.launch(Dispatchers.IO) {
                if (LyricsCache.prune() > 0) io.github.bozkow.vibevisualizer.lyrics.LyricsRetentionJob.schedule(Vibe.app)
                Net.purgeHostedLyricsCache()
            }
        }
        if (activeResult?.let { !RetentionRuntime.valid(it) } == true) {
            decorateJob?.cancel(); romJob?.cancel(); creditPrefetchJob?.cancel(); trTok++
            // No leave/fade: an expired line must not remain in the renderer's outgoing presentation.
            clear("Saved lyrics expired", "Connect to look up this song again.", "expired", always = true)
        }
        val elapsed = android.os.SystemClock.elapsedRealtime()
        if (elapsed - retentionSweepAt >= 1000) {
            retentionSweepAt = elapsed; lcache.prune(); soft.prune()
            trCache.entries.removeAll { !RetentionRuntime.valid(it.value.provenance) }
        }
    }

    private fun apply(r: LyricsResult) {
        if (!S.lyrics || cooldown.remainingMs() > 0 || !RetentionRuntime.valid(r)) return
        activeResult = r; activeToken = E.coverTok
        loadT?.cancel(); view.freeEnd(); songOffLoad(); Outputs.refresh()
        lPace = checkPace(r, E.curDur())
        Desync.song()
        creditPrefetchJob?.cancel()
        creditPrefetchJob = Vibe.scope.launch {
            kotlinx.coroutines.supervisorScope {
                r.credit?.let { io.github.bozkow.vibevisualizer.lyrics.attributionPeople(it).mapNotNull { p -> p.second.avatar } }.orEmpty().distinct().forEach { url ->
                    launch { Images.loadAvatar(url,96) }
                }
            }
        }
        credit = r.credit ?: if (r.label.isNotEmpty()) Credit(null) else null
        shownProv = r.prov ?: if (r.credit?.source == "file") "local" else null
        val vocalLines = io.github.bozkow.vibevisualizer.lyrics.parenthesizedVocals(r)
        L = (if (r.sync) interludes(vocalLines) else vocalLines.filter { !it.dots }).map { it.copy() }
        lsync = r.sync
        romJob?.cancel(); romDone = false; romJob = null
        msg = null; empty = false
        render(r.label, false)
        view.enter()
        decorate(true)
    }

    /** One of your files, opened for the song that's playing. */
    fun applyFile(p: Parsed, name: String) {
        if (cooldown.remainingMs() > 0) { rateLimited(); return }
        val r = LyricsResult(p.lines, p.sync, name, Credit("file", name = name, writers = p.writers))
        apply(r)
        cur?.let { c -> lcache.remove(c.key); Vibe.scope.launch { LyricsCache.del(c.key) } }
    }

    private fun render(lbl: String?, quiet: Boolean) {
        if (!quiet && lbl != null) label = lbl
        if (activeResult?.let { !RetentionRuntime.valid(it) } == true) { checkRetention(); return }
        view.set(L, lsync, quiet)
        lines = L.size
        updNeed()
    }

    // show the Translate / Romanize buttons only when the lyrics on screen need them
    private fun skipLangs(): Set<String> = S.trSkip.split(',').filter { it.isNotEmpty() }.toMutableSet().also { it.add(S.trTo.split('-')[0]) }
    private fun updNeed() {
        val ls = L.filter { !it.dots && (it.text.isNotEmpty() || !it.bg.isNullOrEmpty()) }
        val latin = ls.filter { !nonLatin(it.text) }.map { it.text }
        val song = if (latin.isNotEmpty()) guessLatin(latin) else null
        val skip = skipLangs()
        needRom = ls.any { l -> nonLatin(l.text) || l.bg?.any { io.github.bozkow.vibevisualizer.lyrics.hasNonLatinLetters(it.text) } == true }   // (background vocals in another script too)
        needTr = ls.any { !skip.contains(if (nonLatin(it.text)) lineLang(it.text, null) else song) }
        needSync = lsync && ls.isNotEmpty()
    }

    /* ---- translation + romanization ---- */
    private var decorateJob: Job? = null
    private var creditPrefetchJob: Job? = null
    private var trTok = 0
    // Keys are hashes, not retained copies of the song text.
    private val trCache = HashMap<String, io.github.bozkow.vibevisualizer.lyrics.RetainedTranslation<Google.Res>>()
    private var romDone = false
    private var romJob: Deferred<Unit>? = null

    fun decorate(fresh: Boolean = false) {
        if (!S.lyrics) return
        checkRetention()
        val source = activeResult ?: return
        val tok = ++trTok
        decorateJob?.cancel()
        decorateJob = Vibe.scope.launch {
            val ls = L.filter { !it.dots && (it.text.isNotEmpty() || !it.bg.isNullOrEmpty()) }
            L.forEach { l -> l.tr = null; l.rom = null; l.bg?.forEach { it.tr = null } }
            // background vocals are translated too, each under its own line (they ride along in the same request)
            val bgs = ls.flatMap { l -> l.bg.orEmpty().filter { it.text.isNotBlank() } }
            val wantRom = S.romMode != "off" && ls.any { l -> nonLatin(l.text) || l.bg?.any { io.github.bozkow.vibevisualizer.lyrics.hasNonLatinLetters(it.text) } == true }; val wantTr = S.tr
            if (ls.isEmpty() || (!wantRom && !wantTr)) { if (L.isNotEmpty() && !fresh) render(null, true); return@launch }
            // romanization/translation that came with the lyrics is used first; Google fills the gaps. Translations that
            // don't say their language (the Spicy Lyrics API's, a doubled LRC's) are told by the phone; when it can't
            // tell, they're taken for English
            val skip0 = skipLangs()
            val ownL = if (wantTr) ownLang(ls.filter { it.apiTr != null && it.apiTrLang == null }.joinToString("\n") { it.apiTr!! })?.split('-')?.get(0) else null
            if (tok != trTok || !RetentionRuntime.valid(source)) return@launch
            fun trOk(l: Line) = l.apiTr != null && S.trTo.split('-')[0] == (l.apiTrLang ?: ownL ?: "en")
            if (wantRom && !romDone) {
                val job = romJob ?: Vibe.scope.async { runCatching { Romanizer.romanizeLyrics(ls) }; romDone = true }.also { romJob = it }
                render(null, true)   // show the lyrics right away; the romanization follows
                job.await(); if (tok != trTok || !RetentionRuntime.valid(source)) return@launch
            }
            ls.forEach { l ->
                l.romSyl = false
                if (wantRom && nonLatin(l.text)) {
                    if (l.sylRom != null) { l.rom = l.sylRom; l.romSyl = true }   // per syllable, timed with the singing
                    else if (l.apiRom != null) { l.rom = l.apiRom; l.romSyl = l.words?.any { it.rom != null } == true }
                    else if (l.lineRom != null) l.rom = l.lineRom
                }
                if (wantTr && trOk(l) && !skip0.contains(lineLang(l.text, null))) l.tr = l.apiTr
            }
            val needRom = wantRom && (ls.any { nonLatin(it.text) && it.rom == null } || bgs.any { io.github.bozkow.vibevisualizer.lyrics.hasNonLatinLetters(it.text) && !io.github.bozkow.vibevisualizer.lyrics.backgroundWordReading(it) && io.github.bozkow.vibevisualizer.lyrics.backgroundLineReading(it) == null })
            val needTr = ls.any { wantTr && it.tr == null && !trOk(it) } || (wantTr && bgs.isNotEmpty())
            if (!needRom && !needTr) { render(null, true); return@launch }
            val texts = ls.map { it.text } + bgs.map { it.text }
            // Google gives the translation and the romanization in one; another service translates, and Google only fills
            // romanization the phone couldn't do
            val svc = S.str("aTrSvc").takeIf { needTr } ?: "google"
            val rawKey = svc + "|" + S.trTo + "|" + texts.joinToString("\n") + "|" + source.provenance
            val key = java.security.MessageDigest.getInstance("SHA-256").digest(rawKey.toByteArray()).joinToString("") { "%02x".format(it) }
            val res = trCache[key]?.takeIf { RetentionRuntime.valid(it.provenance) }?.value ?: try {
                (if (svc == "google") Google.all(texts, S.trTo)
                else {
                    val o = Translators.translate(svc, texts, S.trTo)
                    val rom = if (needRom) runCatching { Google.all(texts, S.trTo).rom }.getOrDefault(emptyList()) else emptyList()
                    Google.Res(o.tr, rom, o.lang)
                }).also { if (RetentionRuntime.valid(source)) {
                    if (trCache.size >= 128) trCache.remove(trCache.keys.first())
                    trCache[key] = io.github.bozkow.vibevisualizer.lyrics.RetainedTranslation(it, source.provenance)
                } }
            } catch (e: Exception) { if (tok == trTok && Net.online.value) E.toast("Translation isn’t available: " + (e.message ?: "try again later"), "warn"); render(null, true); return@launch }   // (offline: "No internet" says it already)
            if (tok != trTok || !RetentionRuntime.valid(source)) return@launch
            val skip = skipLangs()
            ls.forEachIndexed { i, l ->
                val rom = res.rom.getOrNull(i); val tr = res.tr.getOrNull(i)
                if (wantRom && nonLatin(l.text) && l.rom == null && rom != null && rom != l.text) l.rom = rom
                if (wantTr && l.tr == null && !trOk(l) && tr != null && !skip.contains(lineLang(l.text, res.lang)) && !tr.equals(l.text, ignoreCase = true)) l.tr = tr
            }
            if (wantRom) bgs.forEachIndexed { k, b ->
                val reading = res.rom.getOrNull(ls.size + k)
                if (io.github.bozkow.vibevisualizer.lyrics.hasNonLatinLetters(b.text) && !io.github.bozkow.vibevisualizer.lyrics.backgroundWordReading(b) && io.github.bozkow.vibevisualizer.lyrics.backgroundLineReading(b) == null && !reading.isNullOrBlank() && !io.github.bozkow.vibevisualizer.lyrics.hasNonLatinLetters(reading) && reading != b.text) {
                    b.rom = reading; b.romOwn = true
                }
            }
            if (wantTr) bgs.forEachIndexed { k, b ->
                val tr = res.tr.getOrNull(ls.size + k)
                if (tr != null && !skip.contains(lineLang(b.text, res.lang)) && !tr.equals(b.text, ignoreCase = true) && !tr.equals(bgBareText(b.text), ignoreCase = true)) b.tr = tr
            }
            render(null, true)
        }
    }

    /** A background vocal without the brackets around it, to tell an untranslated one ("(ooh)" back as "ooh"). */
    private fun bgBareText(t: String) = t.trim().removePrefix("(").removeSuffix(")").trim()

    /** The language of [text], by the phone's own language identification (nothing is sent anywhere; Spicy Lyrics Mobile
     *  0.18's SystemLanguageDetector); null when it isn't sure. */
    private val ownLangs = LinkedHashMap<String, String?>()
    private suspend fun ownLang(text: String): String? {
        if (text.isBlank()) return null
        if (ownLangs.containsKey(text)) return ownLangs[text]
        val lang = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching {
                val tc = Vibe.app.getSystemService(android.view.textclassifier.TextClassificationManager::class.java)?.textClassifier ?: return@runCatching null
                val a = tc.detectLanguage(android.view.textclassifier.TextLanguage.Request.Builder(text.take(2000)).build())
                if (a.localeHypothesisCount == 0) return@runCatching null
                val top = a.getLocale(0)
                top.toLanguageTag().takeIf { a.getConfidenceScore(top) >= .8f }
            }.getOrNull()
        }
        ownLangs[text] = lang; while (ownLangs.size > 20) ownLangs.remove(ownLangs.keys.first())
        return lang
    }

    fun restyle() { if (L.isNotEmpty()) render(null, true) else view.restyle() }
    fun relayout() = view.relayout()
    fun noticeChanged() { if (!S.b("lnotice") && msg?.kind == "none") msg = null }
    fun cacheClear() { lcache.clear(); soft.clear() }

    /* ---- every frame ---- */
    fun tick(t: Double) {
        if (!S.lyrics) return
        view.frame(t, lyrT(), E.lyricsVisible() && L.isNotEmpty())
    }

    /** A line was tapped: jump there. */
    fun tap(i: Int) {
        val l = L.getOrNull(i) ?: return
        if (view.dragged) return
        view.freeEnd()
        val t = l.t ?: return
        if (lsync && E.seekTo((t - offS()) / lPace - if (S.b("lseekFade") && E.src == "spotify") .3 else 0.0)) { view.tapped(i); E.haptic() }
    }

    /* ---- timing ---- */
    private val songOffPrefs by lazy { Vibe.app.getSharedPreferences("songoff", android.content.Context.MODE_PRIVATE) }
    private fun songKey(): String = Spotify.spId?.let { "id:$it" } ?: cur?.key ?: ""
    private fun songOffLoad() { songOffMs = songOffPrefs.getInt(songKey(), 0) }
    /** This song's own delay (Spicy Lyrics Mobile's "song delay"), on top of the general timing offset. */
    fun songOffSet(ms: Int) {
        val k = songKey(); if (k.isEmpty()) return
        songOffMs = ms.coerceIn(-5000, 5000)
        songOffPrefs.edit().apply { if (songOffMs != 0) putInt(k, songOffMs) else remove(k) }.apply()
        view.restAll()
    }

    fun nudge(ms: Int) {   // ] earlier, [ later
        val v = (S.loff + ms).coerceIn(-3000, 3000)
        S.set("loff", v)
    }

    private var resyncing = false
    var spinAt by mutableStateOf(0L); private set
    /** Manual resync: fresh readings from Spotify, the most exact one wins, snapped (no gliding); undoes a desync fix. */
    fun resync() {
        if (resyncing) return
        resyncing = true; spinAt = wall()
        Vibe.scope.launch {
            try {
                val moved = if (E.src == "spotify") Spotify.resync() else { if (E.src == "media") io.github.bozkow.vibevisualizer.media.MediaApps.resync(); null }
                val undo = lAdj != 0.0; lAdj = 0.0; Desync.reset(true)
                view.restAll()
                E.toast(if (moved == null || abs(moved) < 40) "In sync" else "Moved " + String.format(java.util.Locale.getDefault(), "%.2f", abs(moved) / 1000) + " s " + if (moved > 0) "ahead" else "back", "ok")
                @Suppress("UNUSED_VARIABLE") val u = undo
            } catch (e: Exception) { E.toast("Couldn’t resync right now", "warn") }
            finally { resyncing = false }
        }
    }

    /* ---- Settings → Lyrics cache ---- */
    fun refreshCounts() { Vibe.scope.launch { savedCount = LyricsCache.prune(); filesCount = MyLyrics.count() } }

    fun clearSong() {
        if (cooldown.remainingMs() > 0) { rateLimited(); return }
        val c = cur ?: run { E.toast("No song is playing", "warn"); return }
        lcache.remove(c.key); trCache.clear()
        Vibe.scope.launch { LyricsCache.del(c.key); refreshCounts(); E.toast("Cleared · fetching again", "ok"); load(c.m, E.coverTok) }
    }
    fun resetSong() { val c = cur ?: run { E.toast("No song is playing", "warn"); return }; lcache.remove(c.key); load(c.m, E.coverTok) }
    /** Every saved lyric and translation, and what this session still holds of them; then the song that's playing is
     *  looked up again (Spicy Lyrics Mobile 0.18). */
    fun clearStored() { Vibe.scope.launch { LyricsCache.clear(); lcache.clear(); soft.clear(); trCache.clear(); refreshCounts(); E.toast("Stored lyrics cleared", "ok"); reloadCurrent() } }
    fun clearFiles() { Vibe.scope.launch { MyLyrics.clear(); refreshCounts(); E.toast("Your lyrics files were removed", "ok") } }
    fun reloadCurrent() { cur?.let { load(it.m, E.coverTok) } }

    fun testSpicy(out: (String) -> Unit) {
        val current = curSong()?.takeIf { E.src != "none" && it.title == E.title && it.artist == E.artist }
        if (E.src != "none" && current == null) { out("Wait for the current song’s metadata, then try again."); return }
        val target = io.github.bozkow.vibevisualizer.lyrics.spicyDiagnosticTarget(current)
        val context = if (current == null) "Sample connection check" else "Current song"
        val m = target
        if (m.file.isNotBlank() && m.artist.isBlank() && m.id.isBlank() && m.isrc.isBlank()) {
            out("Current song: “${m.title}”. Add artist metadata before searching Spicy Lyrics safely."); return
        }
        out("$context: checking “${m.title}”…")
        Vibe.scope.launch {
            try {
                val r = fromSpicy(m)
                out(if (r != null && r.lines.isNotEmpty()) "$context: ${r.lines.size} lines for “${m.title}” (" + (if (r.sync) "synced" else "not synced") + ")."
                    else "$context: connected, but Spicy Lyrics has no verified lyrics for “${m.title}”.")
            } catch (e: SkipError) {
                out(when {
                    e.message?.contains("key") == true -> "The shared lyrics provider is not configured."
                    e.message?.contains("provider_unavailable") == true -> "The shared lyrics service is temporarily unavailable."
                    else -> "$context: result not accepted — ${e.message}."
                })
            } catch (e: Exception) { out("$context: failed — " + e.message) }
        }
    }

    fun copy(text: String) {
        val cm = Vibe.app.getSystemService(ClipboardManager::class.java)
        cm?.setPrimaryClip(ClipData.newPlainText("Aftertone", text))
    }

    fun debugInfo(): String = listOf(
        "Aftertone debug info",
        "app: Android ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
        "device: Android ${Build.VERSION.RELEASE} · ${Build.MANUFACTURER} ${Build.MODEL}",
        "service: https://vibe.bozkow.cz" + " · " + Ping.label,
        "source: " + E.src + (if (E.src != "none") " · " + (if (E.playing()) "playing" else "paused") else "") + " · view: " + S.view + " · design: " + S.str("aDesign") + (if (S.low) " · low performance" else ""),
        "song: " + (cur?.m?.let { it.artist + " – " + it.title + (Spotify.spId?.let { id -> " ($id)" } ?: "") } ?: "—"),
        "lyrics: " + (if (L.isNotEmpty()) (if (lsync) "synced" else "not synced") + " from " + (PROVS[prov() ?: ""]?.name ?: "?") else "none") + " · offset ${S.loff} ms · this song ${songOffMs} ms · ${Outputs.route.label} ${Outputs.offMs} ms" + (if (Outputs.here(E.src)) "" else " (not playing here)"),
        "winter: mode=" + S.str("winterMode") + " · song=" + Winter.song() + " · icy lyrics=" + Winter.icyLyrics(),
        "cover: " + E.coverNote.ifEmpty { "—" } + (Visuals.cover?.let { " · ${it.width}×${it.height}" } ?: " · missing"),
        AnimatedCover.debugInfo(),
        "song changes: " + (when (E.src) { "spotify" -> Spotify.paceNote(); "media" -> "follows " + io.github.bozkow.vibevisualizer.media.MediaApps.appName() + " (" + io.github.bozkow.vibevisualizer.media.MediaApps.pkg + ")"; else -> "—" }),
        "camera cutout: " + io.github.bozkow.vibevisualizer.ui.cutoutNote(E.activity?.window?.decorView),
        "screen: " + (E.activity?.display?.let { d -> "${d.refreshRate.toInt()} Hz now · modes " + d.supportedModes.map { it.refreshRate.toInt() }.distinct().sorted().joinToString(", ") } ?: "?") + (if (E.ambient) " · Always-on display" else ""),
        "service timings: " + listOf("spicy", "canvas", "avatar", "lrclib", "netease").mapNotNull { name -> Net.stats[name]?.let { "$name HTTP ${it.status ?: "?"} ${it.ms ?: "?"}ms (${((wall() - it.at) / 1000).coerceAtLeast(0)}s ago)" } }.joinToString("; "),
        "network allowance: " + Net.allowanceInfo(),
        io.github.bozkow.vibevisualizer.audio.Audio.phone.captureInfo(),
        io.github.bozkow.vibevisualizer.audio.Audio.calibrationInfo(),
        "last lookup: " + (lookupLog.joinToString("; ") { it.p + " " + it.st + (it.ms?.let { m -> " ${m}ms" } ?: "") }.ifEmpty { "—" }),
        "sources: " + S.str("lprov"),
        "problems: " + E.problems(false).joinToString("; ") { it.t },
        "music app events (seconds since the app started; the last 60):",
        io.github.bozkow.vibevisualizer.media.MediaApps.traceText().ifEmpty { "—" },
    ).joinToString("\n")
}
