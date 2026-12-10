package io.github.bozkow.vibevisualizer.engine

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.BatteryManager
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.bozkow.vibevisualizer.audio.Audio
import io.github.bozkow.vibevisualizer.core.Net
import io.github.bozkow.vibevisualizer.core.S
import io.github.bozkow.vibevisualizer.core.Server
import io.github.bozkow.vibevisualizer.core.Vibe
import io.github.bozkow.vibevisualizer.core.clockLeft
import io.github.bozkow.vibevisualizer.core.fmtTime
import io.github.bozkow.vibevisualizer.core.now
import io.github.bozkow.vibevisualizer.core.wall
import io.github.bozkow.vibevisualizer.lyrics.TrackNameCleaner
import io.github.bozkow.vibevisualizer.lyrics.SongMeta
import io.github.bozkow.vibevisualizer.lyrics.Match
import io.github.bozkow.vibevisualizer.lyrics.firstArtist
import io.github.bozkow.vibevisualizer.media.Local
import io.github.bozkow.vibevisualizer.media.MediaApps
import io.github.bozkow.vibevisualizer.spotify.Spotify
import io.github.bozkow.vibevisualizer.spotify.SpotifyApp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.lang.ref.WeakReference
import java.net.URLEncoder
import kotlin.math.max
import kotlin.math.min

/** The app's state and its frame loop: what plays, the clock, the bars, the background, notices and problems. */
object E {
    /* ---- what plays ---- */
    var src by mutableStateOf("none")            // none | file | spotify | media (another music app on this phone)
        internal set
    var title by mutableStateOf("")
    var artist by mutableStateOf("")
    var year by mutableStateOf("")                 // when the song came out, if known
    var album by mutableStateOf("")                // the album it's on, if known (what an animated cover is found by)
    var status by mutableStateOf("")               // where the cover came from, "Spotify", "Searching for cover…"
    private var trackVersion by mutableIntStateOf(0)
    var trackVer: Int
        get() = trackVersion
        set(value) { if (value != trackVersion) { PlayerTransitions.songChanged(); trackVersion = value } }
    var coverTok = 0
        private set
    /** A new song: its token, and whether it came hard on the last (within 1.2 s: skipping through songs), when what's
     *  looked up for it waits a moment and gives up if another comes ([quickChange]). */
    private var tokAt = 0L
    var quickChange = false; private set
    private fun newTok(): Int { val n = android.os.SystemClock.uptimeMillis(); quickChange = n - tokAt < 1200; tokAt = n; return ++coverTok }
    var curArtistId = ""
    var playingState by mutableStateOf(false)
        internal set

    /* ---- the screen ---- */
    var visible = false                            // the activity is on screen (or in picture-in-picture)
        private set
    var inPip by mutableStateOf(false)
    // one screen since 0.38.0: the cover, the lyrics and the bars together (the big cover when a song has none); the
    // Now Playing and Visualizer screens are gone. Kept as a value for what reads it
    var screen by mutableStateOf("lyrics")
    var wide by mutableStateOf(false)               // side by side (landscape, tablets): the lyrics are always on screen
    var uiHidden by mutableStateOf(false)
    // Settings fully over the player, under their heavy blur: its own blurs rest (the video's, the lines', the lyrics' ends), as
    // nothing of them can be seen there, each is a full pass, and Settings were slow; it moves on at half the rate too
    var quiet by mutableStateOf(false)
    var wakeTap = false                            // this touch only brought the controls back
    var ambient by mutableStateOf(false)           // Ambient mode: untouched while music plays, the lyrics and the song on black
        private set
    var unlock: ((() -> Unit) -> Unit)? = null     // over the lock screen: asks to unlock, then goes on
    var settingsPage by mutableStateOf<String?>(null)
    var wizard by mutableStateOf(false)
    var sheet by mutableStateOf<String?>(null)    // audio | net | devices
    var timeText by mutableStateOf("0:00 / 0:00")
    var seekFrac by mutableFloatStateOf(0f)
    var seeking = false
        private set
    private var quietSeek = false                  // a seek started while the controls were hidden: they stay hidden
    var fpsText by mutableStateOf("")
    val barsTick = mutableLongStateOf(0)
    val bgTick = mutableLongStateOf(0)
    /** One more each frame the engine draws (at the frame limit, Settings → Performance & battery): what moves by the clock
     *  (the seek bar, a sliding name) reads it, so it moves on the app's frames, never on frames of its own. An animation
     *  of Compose's runs at the screen's rate (120 Hz) whatever the limit, and the seek bar's never stopped: the whole app
     *  was drawn 120 times a second all the time (heat). */
    val drawTick = mutableLongStateOf(0)
    val sec = mutableIntStateOf(0)                 // ticks every second (countdowns)
    private var actRef: WeakReference<Activity>? = null
    val activity: Activity? get() = actRef?.get()

    /* ---- notices: every error and warning at the top, where "Playing from …" goes (one-offs for a few seconds, problems
       until they're solved); good news in a snackbar at the bottom; a dialog only for a question you asked for ---- */
    class Act(val label: String, val pri: Boolean = false, val fn: (() -> Unit)? = null)
    class Snack(val msg: String, val kind: String = "ok", val action: Act? = null, val long: Boolean = false, val onDismiss: (() -> Unit)? = null, val sub: String = "", val steps: List<String> = emptyList()) { val id = ++noteSeq }
    class Ask(val title: String, val msg: String, val actions: List<Act>)
    /** id: offline | server | spotify | wait (its icon); act: the one thing to do about it */
    /** Something the top of the screen says. [steps]: what to do about it (its detail screen lists them); [ok]: what
     *  OK does besides closing that screen (a one-off notice is put away; null: what's still wrong stays). */
    class Prob(val pr: Int, val k: String, val id: String, val t: String, val s: String, val act: Act? = null, val steps: List<String> = emptyList(),
               val img: String? = null, val ok: (() -> Unit)? = null)   // ([img]: a picture for its icon, Up next's cover; [ok] last, as a trailing lambda)
    private var noteSeq = 0L
    val snacks = mutableStateListOf<Snack>()       // the first one is on screen, the others wait their turn
    val notes = mutableStateListOf<Snack>()        // the same for errors and warnings, at the top
    var ask by mutableStateOf<Ask?>(null)

    /** Every message goes to the space at the top: hard errors with their one button, notices (good news, warnings,
     *  waits) as words alone, with nothing to press. */
    fun snack(n: Snack) {
        // only errors are shown since 0.58.0 (the owner: "get rid of all the notifications except errors, not warnings")
        if (n.kind != "err") return
        if (notes.any { it.msg == n.msg }) return
        notes.add(n); while (notes.size > 4) notes.removeAt(1)
        // good news (white: up to date, in sync, copied…) goes by itself after 5 s, its button unpressed; red and
        // yellow ones stay until OK
        if (n.kind == "ok" && n.action == null) Vibe.scope.launch {
            val t0 = android.os.SystemClock.uptimeMillis(); delay(5000)
            while (true) {   // (longer while its words are still on their way to their end)
                val need = maxOf(readMs[n.msg] ?: 0L, readMs[n.sub] ?: 0L, readMs[n.msg + "  ·  " + n.sub] ?: 0L)
                val left = need - (android.os.SystemClock.uptimeMillis() - t0); if (left <= 0) break; delay(left)
            }
            noteDone(n, false)
        }
    }

    /** How long a notice's words need on screen (ms) to slide to their end and be read there (NoticeText tells, by the
     *  words): its turn at the top, or a good one's time before it goes, lasts at least that ("they disappeared before the
     *  line scrolled to the end"). */
    val readMs = java.util.concurrent.ConcurrentHashMap<String, Long>()
    fun readNeed(p: Prob?): Long = if (p == null) 0L else maxOf(readMs[p.t] ?: 0L, readMs[p.s] ?: 0L, readMs[p.t + "  ·  " + p.s] ?: 0L,
        readMs["UP NEXT  " + p.t + (if (p.s.isNotEmpty()) "  ·  " + p.s else "")] ?: 0L)   // (Up next's one line)

    /** A one-off error or warning is done: its button was pressed, or its time is up. */
    fun noteDone(n: Snack, acted: Boolean) {
        if (!notes.remove(n)) return
        if (acted) n.action?.fn?.invoke() else n.onDismiss?.invoke()
    }

    /** Everything the top of the screen says, most important first (the space under the top line shows them in turn):
     *  one-off notices (the next one waits its turn; OK puts one away, it doesn't go by itself), what's wrong until
     *  it's solved (OK can't put that away), lyrics that couldn't load, and an update on
     *  its way. Tapped, one opens its detail screen: what's wrong, what to do, OK. */
    fun notices(homeScreen: Boolean = false): List<Prob> {
        val out = ArrayList<Prob>()
        notes.firstOrNull()?.let { n ->
            val k = when (n.kind) { "err" -> "err"; "ok" -> "ok"; else -> "wait" }
            out.add(Prob(0, k, "note" + n.id, n.msg, n.sub, n.action?.let { a -> Act(a.label) { noteDone(n, true) } }, n.steps) { noteDone(n, false) })
        }
        out.addAll(problems(homeScreen))
        val m = Lyr.msg
        if (!homeScreen && m != null && m.err) out.add(Prob(0, "err", "lyrics", m.msg, m.sub, m.actions.firstOrNull { it.pri } ?: m.actions.firstOrNull(),
            listOf("Try again, or another source: Settings → Help & about → Last lookup.", "Check which sources are on, and their order: Settings → Lyrics → Sources.")))
        if (Updates.downloading) out.add(Prob(0, "wait", "update", "Downloading the update", (Updates.progress * 100).toInt().toString() + "%",
            steps = listOf("When it's down, Android asks to install it over this version; your settings and saved lyrics stay.")))
        // Up next (Spicy Lyrics 6.5.0): in a song's last 30 s, the next song, its cover the icon and its name beside it
        val nx = Preload.shown
        if (!homeScreen && nx != null && !inPip && !ambient) out.add(Prob(0, "next", "upnext", nx.title, nx.artist,
            steps = listOf("It plays after this song, as the queue has it now.", "Settings → Lyrics → Up next turns this off."), img = nx.cover.ifEmpty { null }))
        // what's still wrong stays at the top until it's solved: its OK only closes its screen (a one-off notice's OK
        // puts it away). Only errors since 0.58.0: no warnings, waits, good news or Up next (it has its line upright)
        return out.filter { it.k == "err" }
    }

    /** The notice whose detail screen is open (tapped at the top), or null. */
    var noticeOpen by mutableStateOf<Prob?>(null)

    /** A short message: errors and warnings at the top, the rest at the bottom. Errors are saved in the error log on
     *  your server too. */
    fun toast(msg: String, kind: String = "err", @Suppress("UNUSED_PARAMETER") ms: Long = 0) {
        if (msg.isEmpty()) return
        if (kind == "err") Reports.report("notice", msg)
        snack(Snack(msg, kind))
    }

    /** "Copied": Android 13 and newer show their own confirmation. */
    fun copied(what: String) { if (android.os.Build.VERSION.SDK_INT < 33) toast("$what copied", "ok") }

    /** Everything that's wrong right now, most important first, in a few words each. */
    fun problems(homeScreen: Boolean): List<Prob> {
        sec.intValue   // re-read every second (countdowns)
        val out = ArrayList<Prob>()
        val sp = Spotify.connected && (homeScreen || src == "spotify")
        if (!Net.online.value) out.add(Prob(100, "err", "offline", "No internet", "Lyrics and Spotify come back when you’re online.",
            steps = listOf("Check that Wi-Fi or mobile data is on, and Airplane mode is off.", "Your own files keep playing, with the lyrics already found; the rest comes back by itself once you're online.")))
        else {
            if (S.lyrics && Ping.serverDown) out.add(Prob(90, "err", "server", "Can’t reach the lyrics service", "Other lyrics sources still work.",
                Act("Service status") { runCatching { activity?.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(io.github.bozkow.vibevisualizer.core.HostedBackend.STATUS))) } },
                listOf("Check your Wi-Fi or mobile connection.", "Open Service status below to check for an outage.", "The app retries automatically; your own files and other lyrics sources remain available.")))
            if (src == "media" && MediaApps.recovering) out.add(Prob(85, "wait", "media-recovery", "Waiting for Spotify", "Last-known song shown; playback timing is paused.",
                Act("Open Spotify") { SpotifyApp.open(Vibe.app) },
                listOf("Open Spotify to let it restore its Android controls, then return to Aftertone.", "The last artwork and lyrics stay visible while the connection recovers.", "For One UI, add Spotify to Battery → Background usage limits → Never sleeping apps.")))
            if (src == "spotify" && !Spotify.connected) out.add(Prob(80, "err", "spotify", "Spotify isn’t connected", "Log in again to follow what you play.", Act("Connect") { spLogin() },
                listOf("Connect (below) and log in to Spotify.", "Its Client ID is in Settings → Music apps & Spotify.")))
            else if (sp && Spotify.errMsg.isNotEmpty()) out.add(Prob(70, "err", "spotify", "Spotify isn’t answering", Spotify.errMsg.substringBefore(". ").take(90), Act("Try again") { Spotify.poll() },
                listOf("Spotify may be busy for a moment: the app asks again by itself.", "Try again (below), or check the internet.")))
            if (S.lyrics && Lyr.provList().any { it.on && it.k == "spicy" } && !io.github.bozkow.vibevisualizer.core.HostedBackend.ready())
                out.add(Prob(75, "warn", "installation-verification", "Lyrics verification needed", "Verify this installation to use the hosted provider.",
                    Act("Verify installation") { io.github.bozkow.vibevisualizer.core.HostedBackend.verify(Vibe.app) },
                    listOf("Open Verify installation below and complete the browser check.", "Return to Aftertone when verification finishes.", "Local lyrics and other available providers keep working. Verification does not grant Spicy Lyrics application approval.")))
            // Spicy Lyrics down or under maintenance (its own status page says so), while it's one of your sources
            SpicyStatus.now?.takeIf { SpicyStatus.used() }?.let { ev ->
                val local = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT)
                out.add(Prob(50, "wait", "spicy", if (ev.maint) "Spicy Lyrics is under maintenance" else "Spicy Lyrics is having trouble", ev.name + " · other sources are used meanwhile",
                    Act("Status page") { runCatching { activity?.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ev.link))) } },
                    listOfNotNull(ev.text.takeIf { it.isNotEmpty() }?.let { "Spicy Lyrics says: " + it.take(220) },
                        "Lyrics come from your other sources meanwhile (LRCLIB, NetEase…); their order is in Settings → Lyrics → Sources.",
                        "Nothing to do: this goes once Spicy Lyrics' status page says all is online again (checked every 10 minutes, last at " + local.format(java.util.Date(SpicyStatus.checkedAt)) + ").")))
            }
            if (sp && wall() < Spotify.backoff) out.add(Prob(40, "wait", "wait", "Spotify paused requests", "Back in " + clockLeft((Spotify.backoff - wall()) / 1000.0) + (if (homeScreen) "" else " · the lyrics keep running"),
                steps = listOf("Spotify asked the app to wait: it asks again by itself when the time's up.", "The lyrics keep running meanwhile.")))
        }
        return out.sortedByDescending { it.pr }
    }

    /* ---- the clock ---- */
    fun playing(): Boolean = when (src) { "file" -> Local.playing(); "spotify" -> Spotify.spPlaying(); "media" -> MediaApps.playing; else -> false }
    internal var clockOverride: Double? = null      // screenshot tests: a fixed point in the song
    fun curTime(): Double = clockOverride ?: when (src) {
        "spotify" -> min(Spotify.curMs(), Spotify.durationMs()) / 1000
        "file" -> Local.positionMs() / 1000
        "media" -> (MediaApps.positionMs() ?: 0.0) / 1000
        else -> 0.0
    }
    fun curDur(): Double = when (src) { "spotify" -> Spotify.durationMs() / 1000; "file" -> Local.durationMs() / 1000; "media" -> MediaApps.durMs / 1000.0; else -> 0.0 }

    /** The artist, with the release year beside it (Settings → Player screen → Release year; Spicy Lyrics Mobile 0.18). */
    fun byLine() = if (S.b("aYear") && year.isNotEmpty()) listOf(artist, year).filter { it.isNotEmpty() }.joinToString(" · ") else artist

    fun reduceMotion(): Boolean = S.calm || S.str("anim") == "off" || (S.str("anim") != "on" && systemAnimOff())   // (Motion sickness: always)
    private fun systemAnimOff() = io.github.bozkow.vibevisualizer.core.SystemMotion.scale == 0f

    /* ================= sources ================= */

    fun setSource(s: String) {
        if (s == "spotify") {
            if (!Spotify.connected) { spLogin(); return }
            if (src == "spotify") return
            Local.pause(); src = "spotify"; Spotify.start()
        } else if (s == "media") {
            if (src == "media") return
            Spotify.stop(); Local.pause(); src = "media"; onMediaTrack(force = true)
        } else { Spotify.stop(); src = s }
        updPlay(); poke()
    }

    /* ---- another music app (YouTube Music, SoundCloud…) ---- */

    /** Another music app started playing: followed, unless something here already plays (your files, or Spotify). */
    /** Bumps when a music app's player changes (its own buttons' icons with it). */
    val mediaVer = androidx.compose.runtime.mutableIntStateOf(0)
    fun onMediaState() {
        mediaVer.intValue++
        if (src == "media") { updPlay(); CanvasVideo.syncPlay(); if (!MediaApps.connected.value && !MediaApps.recovering) { title = "Nothing playing"; artist = "Play something in a music app"; resetCover(); Lyr.clear("") }; return }
        if (!S.b("aOtherApps") || MediaApps.title.isEmpty()) return
        // A paused Android session is still a valid song/controller on a fresh launch.
        // Do not steal an already selected source merely because another app has paused metadata.
        if (!MediaApps.playing && src != "none") return
        val busy = (src == "file" && Local.playing()) || (src == "spotify" && Spotify.spPlaying())
        if (!busy) setSource("media")
    }

    /** A new song in the app followed: its name (cleaned of "(Official Video)" and the like), its cover (or one
     *  found online), and its lyrics found by name and length. No Canvas: that needs a Spotify song. */
    fun onMediaTrack(force: Boolean = false, settled: Boolean = false) {
        if (src != "media") return
        val t0 = MediaApps.title; if (t0.isEmpty()) return
        // into or out of Spotify's DJ only once it holds for 1.5 s: while the DJ talks over a song's start, the Spotify app
        // swaps its item between the DJ and the song again and again, and everything switched with it every second (the owner)
        val djNow = MediaApps.pkg == SpotifyApp.PKG && isDjItem(MediaApps.artist, MediaApps.durMs)
        MediaApps.note("app: track '" + t0 + "' dj=" + dj + " djNow=" + djNow + (if (settled) " settled" else "") + (if (force) " force" else ""))
        if (!settled && !force && djNow != dj && title.isNotEmpty()) {
            djSettle?.cancel()
            val key = t0 + "|" + MediaApps.artist
            djSettle = Vibe.scope.launch { delay(1500); if (MediaApps.title + "|" + MediaApps.artist == key) onMediaTrack(settled = true) }
            return
        }
        djSettle?.cancel()
        val tn = TrackNameCleaner.clean(t0, MediaApps.artist)
        val nt = tn.title.ifEmpty { t0 }; val na = tn.artist.ifEmpty { MediaApps.artist }
        if (!force && nt == title && na == artist && !io.github.bozkow.vibevisualizer.spotify.sessionRecordingChanged(
                mediaId, MediaApps.spotifyId, album, MediaApps.album, ((mediaMeta?.duration ?: 0.0) * 1000).toLong(), MediaApps.durMs)) return
        curArtistId = ""
        // Spotify's DJ talking (the Spotify app names it "Up next" by "DJ X", a few seconds long): its note and its own picture
        if (MediaApps.pkg == SpotifyApp.PKG && isDjItem(MediaApps.artist, MediaApps.durMs)) {
            // already in the DJ: only its name and a new picture (each update of the DJ's item cleared everything and set it
            // all up again: the owner's "the DJ is still tweaking")
            if (dj) {
                if (title != t0 || artist != MediaApps.artist) { title = t0; artist = MediaApps.artist }
                val b = MediaApps.cover()
                if (b != null) { val n = picNews(b); if (n > 0) { keepPic(b); mediaArt = setCoverBitmap(b, "From " + MediaApps.appName(), coverTok, quiet = n == 1) } }
                updPlay(); return
            }
            newTok(); dj = true; CanvasVideo.clear(false); Audio.dropBars()
            title = t0; artist = MediaApps.artist; year = ""; album = ""; status = ""; trackVer++
            val djArt = MediaApps.cover(); keepPic(djArt)
            mediaArt = setCoverBitmap(djArt, "From " + MediaApps.appName(), coverTok)
            Lyr.clear("Lyrics aren’t available with the DJ", "The DJ talks between the songs and mixes them together, so there’s nothing to line lyrics up with. They’re back with the next song.", "none", always = true)
            updPlay(); return
        }
        dj = false
        val tok = newTok()
        CanvasVideo.clear(false); Audio.dropBars()
        title = nt; artist = na; year = MediaApps.year; album = MediaApps.album; status = ""; trackVer++
        // the player's Spotify song ID, when it gives one: the Canvas and the lyrics sources that need it (0.57.0, all local)
        val sid = MediaApps.spotifyId
        mediaId = sid
        val meta = SongMeta(id = sid, uri = if (sid.isNotEmpty()) "spotify:track:$sid" else "", title = nt, artist = na, album = MediaApps.album, duration = MediaApps.durMs / 1000.0, year = year)
        mediaMeta = meta
        resolveReleaseYear(meta, tok)
        Lyr.load(meta, tok)
        if (sid.isNotEmpty()) CanvasVideo.lookup(meta, tok)
        Preload.songStarted()
        // The player's own artwork is authoritative, including black-and-white covers. Later metadata can refine it.
        mediaArtUrl = ""
        val bm0 = MediaApps.cover()
        keepPic(bm0)
        mediaArt = bm0 != null && setCoverBitmap(bm0, "From " + MediaApps.appName(), tok)
        if (mediaArt) upgradeMediaArtwork(tok)
        // (what's on screen stays until there's something else: only with no cover in the end the default colours)
        if (!mediaArt) Vibe.scope.launch {
            delay(700)   // (the real picture often follows the name within a moment)
            if (tok != coverTok || mediaArt) return@launch
            // no picture with it, but its address (the Spotify app's spotify:image:…, read as Spicy Lyrics reads it): covers
            // went missing in 0.57.0, the owner's report
            for (u in MediaApps.artUrls()) if (setCover(u, "From " + MediaApps.appName(), tok, canApply = { !mediaArt })) { mediaArt = true; return@launch }
            MediaApps.mediaFileUri?.let { uri ->
                val art = Images.embedded(uri)
                if (tok == coverTok && !mediaArt && setCoverBitmap(art, "From " + MediaApps.appName(), tok)) { mediaArt = true; return@launch }
            }
            if (tok != coverTok || mediaArt) return@launch
            // Nothing found: take any artwork that arrived meanwhile, else the defaults.
            val last = { if (!mediaArt) { val b = MediaApps.cover(); if (b != null) setCoverBitmap(b, "From " + MediaApps.appName(), tok) else resetCover(holdLast = true) } }
            if (S.b("online")) { status = "Searching for cover…"; if (!findCover(meta, tok, canApply = { !mediaArt }) && tok == coverTok) { status = "No new cover found"; last() } }
            else { delay(1500); if (tok == coverTok) last() }
        }
        updPlay()
    }
    private var mediaArt = false

    /** The app's details changed without a new song: its cover often comes a moment after the name. */
    fun onMediaMeta() {
        mediaVer.intValue++
        if (src != "media") return
        if (MediaApps.year.isNotBlank()) year = MediaApps.year
        MediaApps.album.takeIf { it.isNotBlank() }?.let { album = it }
        mediaMeta = mediaMeta?.let { m -> m.copy(album = MediaApps.album.ifBlank { m.album },
            duration = if (MediaApps.durMs > 0) MediaApps.durMs / 1000.0 else m.duration) }
        // An exact Spotify ID arriving after a name search must refine both lyrics and Canvas.
        val sid = MediaApps.spotifyId
        if (!dj && sid.isNotEmpty() && sid != mediaId) {
            mediaId = sid
            mediaMeta?.let { old ->
                val exact = old.copy(id = sid, uri = "spotify:track:$sid", album = MediaApps.album.ifBlank { old.album },
                    duration = if (MediaApps.durMs > 0) MediaApps.durMs / 1000.0 else old.duration)
                mediaMeta = exact
                resolveReleaseYear(exact, coverTok)
                Lyr.load(exact, coverTok); CanvasVideo.lookup(exact, coverTok)
            }
        }
        val bm = MediaApps.cover()
        // a new picture for the same song (the real cover after the placeholder) replaces it; the same one again doesn't
        val news = if (bm != null) { if (Visuals.cover == null) 2 else picNews(bm) } else 0
        if (bm != null && news > 0) {
            keepPic(bm)
            mediaArt = setCoverBitmap(bm, "From " + MediaApps.appName(), coverTok, quiet = news == 1) || mediaArt
            upgradeMediaArtwork(coverTok); return
        }
        if (mediaArt && bm != null) { upgradeMediaArtwork(coverTok); return }   // Native bitmaps take priority over all URL/search results.
        if (bm != null) { mediaArt = setCoverBitmap(bm, "From " + MediaApps.appName(), coverTok, quiet = false); return }
        val u = MediaApps.artUrl() ?: return
        if (u == mediaArtUrl) return
        mediaArtUrl = u; val tok = coverTok
        Vibe.scope.launch {
            for (address in MediaApps.artUrls()) {
                if (tok != coverTok || MediaApps.hasCover()) return@launch
                if (setCover(address, "From " + MediaApps.appName(), tok, canApply = { MediaApps.artUrl() == u && !MediaApps.hasCover() })) { mediaArt = true; return@launch }
            }
            if (tok == coverTok) mediaArtUrl = "" // A failed/denied URI must not permanently suppress later metadata retries.
        }
    }
    fun sharpenCoverForBreak() { upgradeMediaArtwork(coverTok, important = true) }

    private var releaseYearJob: kotlinx.coroutines.Job? = null
    private fun resolveReleaseYear(song: SongMeta, tok: Int) {
        releaseYearJob?.cancel()
        if (year.isNotBlank() || !S.b("aYear") || !S.b("online")) return
        releaseYearJob = Vibe.scope.launch {
            try {
                delay(1800) // Do not compete with artwork/Canvas/lyrics on a track change or while skipping.
                if (tok != coverTok || year.isNotBlank()) return@launch
                val found = ReleaseYear.find(song) ?: return@launch
                if (tok == coverTok && year.isBlank()) year = found
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { } // Missing optional metadata cannot block playback or artwork.
        }
    }

    private var artworkUpgradeJob: kotlinx.coroutines.Job? = null
    private var artworkUpgradeKey = ""
    private var artworkUpgradeAt = -60_000L

    private fun upgradeMediaArtwork(tok: Int, important: Boolean = false) {
        if (dj || !S.b("online") || (Visuals.cover?.width ?: 0) >= 1200) return
        val source = src
        val original = if (source == "media") MediaApps.artUrl() else if (source == "spotify") Spotify.meta?.takeIf { it.title == title && it.artist == artist }?.cover?.takeIf { it.isNotBlank() } ?: SpotifyApp.artUrl() else null
        val want = (if (source == "media") mediaMeta else Lyr.curSong())?.takeIf { it.title == title && it.artist == artist } ?: return
        val current = Visuals.cover ?: return
        val signature = picSig(current)
        val key = "$tok|$source|${signature?.contentHashCode()}|${original ?: "${want.artist}|${want.title}|${want.album}"}"
        val at = android.os.SystemClock.elapsedRealtime()
        if (key == artworkUpgradeKey && (artworkUpgradeJob?.isActive == true || at - artworkUpgradeAt < if (important) 10_000 else 60_000)) return
        artworkUpgradeJob?.cancel()
        artworkUpgradeKey = key; artworkUpgradeAt = at
        artworkUpgradeJob = Vibe.scope.launch {
            try {
                if (quickChange) { delay(700); if (tok != coverTok) return@launch }
                fun stillCurrent() = tok == coverTok && src == source && (source != "media" || mediaArt && MediaApps.artUrl() == original)
                fun improve(image: android.graphics.Bitmap?): Boolean {
                    if (image == null || !stillCurrent() || !samePic(picSig(image), signature) || image.width <= (Visuals.cover?.width ?: 0)) return false
                    keepPic(image)
                    Visuals.upgradeCover(image)
                    return true
                }
                if (original != null) {
                    try { improve(Images.load(io.github.bozkow.vibevisualizer.spotify.fullArtworkAddress(original), 1600, fresh = important)) }
                    catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (_: Exception) { } // A failed player URI must not prevent the exact-release fallback.
                }
                if (!stillCurrent() || (Visuals.cover?.width ?: 0) >= 1200 || want.artist.isBlank()) return@launch
                val q = firstArtist(want.artist) + " " + want.title
                val results = Net.getJson("https://itunes.apple.com/search?media=music&entity=song&limit=5&term=" + URLEncoder.encode(q, "UTF-8")).optJSONArray("results") ?: return@launch
                val hits = (0 until results.length()).map { results.getJSONObject(it) }.filter {
                    coverSearchMatch(want, it.optString("trackName"), it.optString("artistName"), it.optString("collectionName"))
                }
                for (hit in hits.take(2)) {
                    if (!stillCurrent()) return@launch
                    val url = hit.optString("artworkUrl100").replace("100x100bb", "1600x1600bb")
                    if (url.isNotBlank() && improve(Images.load(url, 1600))) break
                }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { } // Keep valid artwork, and permit a later bounded retry.
        }
    }

    private var djSettle: kotlinx.coroutines.Job? = null
    private var mediaId = ""
    private var mediaArtUrl = ""
    private var mediaArtGen = 0
    private var mediaArtSig: IntArray? = null
    private var mediaArtW = 0

    /** Is [bm] another picture than the one shown? 0 the same, 1 the same one sharper, 2 a different one. The Spotify app
     *  sends its picture again with every update as a new image (20 in a third of a second as a song starts and all through
     *  the DJ, at 300 and 540 px: the owner's debug info, 0.58.3), and each one played the cover's change and faded the
     *  colours anew: the DJ "switching songs every second". So what it shows is compared, not which image it is. */
    private fun picNews(bm: android.graphics.Bitmap): Int {
        if (bm.generationId == mediaArtGen) return 0
        val s = picSig(bm) ?: return 2
        if (!samePic(s, mediaArtSig)) return 2
        mediaArtGen = bm.generationId
        return if (bm.width > mediaArtW * 1.2f) 1 else 0
    }
    private fun keepPic(bm: android.graphics.Bitmap?) { mediaArtGen = bm?.generationId ?: 0; mediaArtSig = bm?.let { picSig(it) }; mediaArtW = bm?.width ?: 0 }

    /** A picture's 8×8 average colours (from a 128 px copy, so the 300 and 540 px versions of a cover come out the same). */
    private fun picSig(bm: android.graphics.Bitmap): IntArray? = runCatching {
        val s = android.graphics.Bitmap.createScaledBitmap(bm, 128, 128, true)
        val px = IntArray(128 * 128); s.getPixels(px, 0, 128, 0, 0, 128, 128)
        IntArray(64 * 3).also { o ->
            for (y in 0 until 128) for (x in 0 until 128) {
                val c = px[y * 128 + x]; val i = ((y / 16) * 8 + x / 16) * 3
                o[i] += (c shr 16) and 255; o[i + 1] += (c shr 8) and 255; o[i + 2] += c and 255
            }
            for (i in o.indices) o[i] /= 256
        }
    }.getOrNull()
    private fun samePic(a: IntArray?, b: IntArray?): Boolean {
        if (a == null || b == null || a.size != b.size) return false
        var d = 0L; for (i in a.indices) d += kotlin.math.abs(a[i] - b[i])
        return d / a.size < 10   // (on average less than 10 of 255 apart)
    }

    private var mediaMeta: SongMeta? = null

    fun netKick() = Ping.kick()

    fun spLogin() { activity?.let { Spotify.login(it) } ?: toast("Open the app to log in to Spotify", "warn") }

    fun askScope(what: String = "To control playback") {
        ask = Ask("Reconnect Spotify?", "$what, Spotify needs one more permission. You’ll log in again in the browser.", listOf(Act("Not now"), Act("Reconnect", pri = true) { spLogin() }))
    }

    fun spIdle() { title = "Nothing playing"; artist = "Play something in Spotify"; year = ""; status = ""; Lyr.clear(""); CanvasVideo.clear(false); updPlay() }

    fun onSpUpdate() { updPlay(); CanvasVideo.syncPlay() }

    /** The Spotify app on this phone changed song: its name and cover show at once, without waiting for the Web API
     *  to name it (which brings its id, and with it the lyrics and the Canvas, a moment later). */
    private var appShown = ""; private var appArt = false
    fun onAppSong(t: String, a: String, art: android.graphics.Bitmap?) {
        if (t.isEmpty() || t == title || src != "spotify" || aheadId.isNotEmpty()) return   // (a skip from here: shown already)
        // the DJ talking, as the Spotify app names it ("Up next" in your language, by "DJ X", a few seconds long): the Web API
        // didn't always say so (an item of an unknown kind), and its lookups for a song called "Up next" found nothing or
        // the wrong thing (the owner: the DJ "doesn't work"). Its note shows, with the DJ's own picture
        if (isDjItem(a, SpotifyApp.durMs)) {
            if (!dj) onSpDj()
            djApp = true   // (also when the Web API saw the DJ first: the app's next song ends it)
            title = t; artist = a; album = SpotifyApp.album; trackVer++; appShown = t
            djCover()
            return
        }
        // the DJ handed over to a song: the Web API may have named it already, while the DJ still talked (onSpTrack waited)
        if (dj && djApp) {
            dj = false; djApp = false
            val m = Spotify.meta
            if (m != null && SpotifyApp.matches(m.title, m.duration * 1000)) { onSpTrack(m); return }
        }
        // while the DJ talks: the app's name for it and its picture, if any. The lyrics wait for the Web API to name a song: from
        // here they went on "loading" until it did, as onSpDj has nothing more to do once in the DJ
        if (dj) { title = t; artist = a; album = SpotifyApp.album; trackVer++; appShown = t; appArt = art != null && setCoverBitmap(art, "From the Spotify app", coverTok); return }
        val tok = newTok()
        Audio.dropBars(); CanvasVideo.clear(true); Lyr.loading()
        title = t; artist = a; year = SpotifyApp.year; album = SpotifyApp.album; status = "Spotify"; trackVer++
        resolveReleaseYear(SongMeta(id = SpotifyApp.spotifyId, title = t, artist = a, album = album, duration = SpotifyApp.durMs / 1000.0), tok)
        appShown = t; earlyId = ""
        appArt = art != null && setCoverBitmap(art, "From the Spotify app", tok)   // (none yet: the last one stays until the Web API's)
        // the song found ahead in your queue: its lyrics and Canvas start now, before Spotify's Web API names it
        Preload.nextFor(t, SpotifyApp.durMs.toDouble())?.let { m -> earlyId = m.id; Lyr.load(m, tok); CanvasVideo.lookup(m, tok) }
    }
    private var earlyId = ""   // the song the Spotify app started with what was found ahead

    /** Next pressed here, with the next song found ahead: its name, cover, lyrics and Canvas (got ready while the song
     *  before played) show at once, without waiting for Spotify to name it; its time counts from the press meanwhile. */
    private var aheadId = ""
    private fun showAhead(m: SongMeta) {
        if (m.id.isEmpty() || m.title.isEmpty()) return
        val tok = newTok()
        Audio.dropBars(); CanvasVideo.clear(true)
        title = m.title; artist = m.artist; year = m.year; album = m.album; status = "Spotify"; trackVer++
        aheadId = m.id; appShown = ""; appArt = false; earlyId = ""
        Spotify.skippedTo(m)
        Vibe.scope.launch { if (m.cover.isNotEmpty()) setCover(m.cover, "", tok) }   // (didn't load: onSpTrack tries more, and only then the default colours)
        Lyr.load(m, tok); CanvasVideo.lookup(m, tok)
    }

    /** Spotify still names the song before 8 s after Next (the skip failed, or went elsewhere): back to what plays. */
    fun aheadGone() {
        if (aheadId.isEmpty()) return
        aheadId = ""
        Spotify.meta?.let { onSpTrack(it) }
    }

    /** Spotify's DJ talking between songs: nothing to line lyrics up with, as Spicy Lyrics says; they're back with the
     *  next song (onSpTrack). The last cover and its colours stay: each time the DJ spoke they went to the default ones and
     *  back. */
    var dj = false; private set

    /** The Spotify app's details changed without a new name (its picture often comes after the name): while the DJ talks,
     *  the picture is the DJ's own, which the Web API never gives (the owner: "the DJ keeps the last cover"). */
    fun onAppMeta() {
        if (src != "spotify") return
        if (SpotifyApp.year.isNotBlank()) year = SpotifyApp.year
        if (dj) { djCover(); return }
        // Metadata artwork often arrives after the song name, or after a failed network lookup. Fill only this
        // song's missing artwork; don't restart an already loaded cover's transition on repeated Spotify metadata.
        if (loadedCoverTok == coverTok || !SpotifyApp.matches(title, curDur() * 1000)) return
        val tok = coverTok
        SpotifyApp.artFor(title, curDur() * 1000)?.let { bm ->
            if (setCoverBitmap(bm, "From the Spotify app", tok)) appArt = true
            return
        }
        SpotifyApp.artUrl()?.let { u -> Vibe.scope.launch {
            if (tok == coverTok && loadedCoverTok != tok && setCover(u, "From the Spotify app", tok)) appArt = true
        } }
    }
    private var djArtKey = ""
    /** The DJ's picture from the Spotify app: its bitmap, or the address it gives (loaded); each picture once. */
    private fun djCover() {
        val bm = SpotifyApp.cover()
        val key = SpotifyApp.title + "|" + (bm?.generationId?.toString() ?: SpotifyApp.artUri)
        if (key == djArtKey || (bm == null && SpotifyApp.artUrl() == null)) return
        djArtKey = key
        if (bm != null) { appArt = setCoverBitmap(bm, "From the Spotify app", coverTok); return }
        val u = SpotifyApp.artUrl() ?: return
        val tok = coverTok
        Vibe.scope.launch { if (tok == coverTok && dj) setCover(u, "From the Spotify app", tok) }
    }
    private var djApp = false   // the DJ as the Spotify app named it (isDjItem), so the app's next song ends it
    fun onSpDj() {
        if (dj) { updPlay(); return }
        dj = true; newTok(); aheadId = ""; appShown = ""; earlyId = ""
        Audio.dropBars(); CanvasVideo.clear(false)
        val named = SpotifyApp.title.isNotEmpty() && SpotifyApp.title != title   // the Spotify app's name for it, when it has moved on
        title = if (named) SpotifyApp.title else "DJ"; artist = if (named) SpotifyApp.artist else "Spotify"; year = ""; album = ""; status = "Spotify"; trackVer++
        if (named) appShown = title
        // the DJ's own picture, as the Spotify app shows it (the Web API often names the DJ first, and the app's report of the
        // same name then changed nothing: the last song's cover stayed, the owner's screenshot); it may come a moment later
        djArtKey = ""; djCover()
        // its note shows also with No lyrics notice off: it's about the DJ, not a song without lyrics
        Lyr.clear("Lyrics aren’t available with the DJ", "The DJ talks between the songs and mixes them together, so there’s nothing to line lyrics up with. They’re back with the next song.", "none", always = true)
        updPlay()
    }

    fun onSpTrack(m: SongMeta) {
        // the Web API names the song the DJ is about to play while the DJ still talks in the Spotify app: it waits for the app
        // to move on to it (onAppSong), or the song's lyrics showed over the DJ's voice
        if (dj && djApp && SpotifyApp.connected.value && isDjItem(SpotifyApp.artist, SpotifyApp.durMs)) return
        dj = false; djApp = false
        curArtistId = m.artistId
        Spotify.likeCheck(m)
        // already showing from the Spotify app: no second drop of the bars, no title animating in again, and the cover
        // only gets sharper
        Preload.arrived(m.id)
        // shown at the press already (Next here, found ahead): it carries on as it is
        val ahead = aheadId.isNotEmpty() && aheadId == m.id
        val same = ahead || (appShown.isNotEmpty() && appShown == SpotifyApp.title && SpotifyApp.matches(m.title, m.duration * 1000))
        val quiet = ahead || (same && appArt)
        val early = ahead || (same && earlyId == m.id)   // its lyrics and Canvas are already on their way: they carry on
        appShown = ""; appArt = false; earlyId = ""; aheadId = ""
        if (!same) Audio.dropBars()   // the bars drop and grow back with the new song
        val tok = if (early) coverTok else newTok()
        if (!early) CanvasVideo.clear(true)
        title = m.title; artist = m.artist; year = m.year; album = m.album; status = "Spotify"; if (!same) trackVer++
        Vibe.scope.launch {
            // Spotify's cover; once more past the cache if it doesn't load, then its smaller size
            var ok = m.cover.isNotEmpty() && setCover(m.cover, "", tok, quiet = quiet)
            if (!ok && tok == coverTok && m.cover.isNotEmpty()) { delay(500); ok = setCover(m.cover, "", tok, fresh = true) }
            if (!ok && tok == coverTok && m.coverSmall.isNotEmpty()) ok = setCover(m.coverSmall, "", tok, fresh = true)
            if (tok == coverTok) coverNote = if (ok) "from Spotify" else if (m.cover.isEmpty()) "Spotify gave none" else "Spotify’s didn’t load: " + Images.lastError
            // no cover from Spotify (or it didn't load): the Spotify app on this phone shows one for the same song
            if (!ok && tok == coverTok) SpotifyApp.artFor(m.title, m.duration * 1000)?.let { ok = setCoverBitmap(it, "From the Spotify app", tok); if (ok) coverNote += " · from the Spotify app" }
            if (!ok && tok == coverTok && loadedCoverTok != tok) {
                if (S.b("online")) { status = "Searching for cover…"; ok = findCover(m, tok); if (!ok && tok == coverTok && loadedCoverTok != tok) { status = "No new cover found"; resetCover(holdLast = true) } }
                else resetCover(holdLast = true)
                if (tok == coverTok) coverNote += if (ok) " · found online" else " · none online"
            }
        }
        if (!early) { Lyr.load(m, tok); CanvasVideo.lookup(m, tok) }
        Preload.songStarted()
        updPlay()
    }

    /* ---- your own files ---- */
    fun openFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        Vibe.scope.launch {
            val r = Files.sort(uris)
            r.lyrics.takeIf { it.isNotEmpty() }?.let { Files.addLyrics(it, r.audio.isEmpty() && it.size == 1) }
            // the song's own token: a new one would also cancel its lyrics while they're still being found
            r.images.firstOrNull()?.let { u -> if (!setCover(u.toString(), "Custom cover", coverTok)) toast("That image couldn’t be read", "warn") }
            r.videos.firstOrNull()?.let { CanvasVideo.setLocal(it) }
            if (r.audio.isNotEmpty()) { Spotify.stop(); src = "file"; Local.open(r.audio); poke() }
        }
    }

    /** A song of your own starts: title from the file name until its tags are read, then cover and lyrics. */
    fun onFileItem(uri: Uri, name: String) {
        curArtistId = ""
        val tok = newTok()
        CanvasVideo.clear(false); Audio.dropBars()   // (the last cover stays until this song's is read: at the end, the default colours if it has none)
        val fn = fileSong(name, null)
        title = fn.title; artist = fn.artist; year = ""; album = ""; status = ""; trackVer++
        Lyr.loading()
        Vibe.scope.launch {
            val tags = Files.tags(uri)
            if (tok != coverTok) return@launch
            val meta = fileSong(name, tags).copy(uri = uri.toString())
            title = meta.title; artist = meta.artist; year = meta.year; album = meta.album
            Lyr.load(meta, tok)
            Preload.songStarted()
            Local.setMeta(title, artist, tags.picture)
            if (tags.picture != null && setCoverBitmap(Images.decode(tags.picture), "Embedded cover", tok)) return@launch
            // Android's own album art for the file: its picture, or a cover.jpg / folder.jpg next to it
            Files.androidArt(uri)?.let { if (tok == coverTok && setCoverBitmap(it, "From this phone", tok)) return@launch }
            if (tok != coverTok) return@launch
            if (!S.b("online")) { status = "No new cover"; resetCover(holdLast = true); return@launch }
            status = "Searching for cover…"
            if (!findCover(meta.copy(title = meta.title.ifEmpty { Files.clean(name) }), tok) && tok == coverTok) { status = "No new cover found"; resetCover(holdLast = true) }
        }
        updPlay()
    }

    /** A file's song as the lookups name it: its tags' title and artist (cleaned), else what its name says
     *  ("03 - Artist - Song (Official Video).mp3" → Song by Artist, Spicy Lyrics Mobile's name cleaner). */
    fun fileSong(name: String, tags: Files.Tags?): SongMeta {
        return io.github.bozkow.vibevisualizer.lyrics.localTrackIdentity(name, tags?.title, tags?.artist, tags?.album,
            (tags?.durationMs ?: 0L) / 1000.0, tags?.year.orEmpty())
    }

    fun onFileState() { updPlay(); CanvasVideo.syncPlay() }

    /* ================= cover pipeline ================= */

    suspend fun setCover(url: String, label: String, tok: Int, fresh: Boolean = false, quiet: Boolean = false, canApply: () -> Boolean = { true }): Boolean {
        if (tok != coverTok || !canApply()) return false
        // skipping through songs: only the cover of the one you stop on is loaded and its colours worked out
        if (quickChange && tok == coverTok && !fresh) { kotlinx.coroutines.delay(400); if (tok != coverTok) return false }
        val bm = Images.load(url, fresh = fresh) ?: return false
        return if (canApply()) setCoverBitmap(bm, label, tok, quiet) else false
    }

    /** Where this song's cover came from, or why none did (Settings → Help & about → debug info). */
    var coverNote = ""; private set
    private var loadedCoverTok = -1

    fun setCoverBitmap(bm: android.graphics.Bitmap?, label: String, tok: Int, quiet: Boolean = false): Boolean {
        if (bm == null || tok != coverTok) return false
        loadedCoverTok = tok
        if (coverNote == "Keeping the last artwork until a replacement is available") coverNote = ""
        Visuals.setCover(bm, quiet)
        if (label.isNotEmpty() || src != "spotify") status = label
        if (S.bgStyle != "dynamic") Background.applyStill()
        return true
    }

    fun resetCover(holdLast: Boolean = false) {
        if (holdLast && Visuals.cover != null) { coverNote = "Keeping the last artwork until a replacement is available"; return }
        loadedCoverTok = -1; Visuals.setCover(null); if (S.bgStyle != "dynamic") Background.applyStill()
    }

    /** A missing queue cover is looked up separately; it never replaces the currently playing song's artwork. */
    suspend fun upcomingCover(want: SongMeta): String? {
        if (want.artist.isBlank()) return null
        return try {
            val q = firstArtist(want.artist) + " " + want.title
            val data = Net.getJson("https://itunes.apple.com/search?media=music&entity=song&limit=10&term=" + URLEncoder.encode(q, "UTF-8"))
            val results = data.optJSONArray("results") ?: return null
            val artist = Match.key(firstArtist(want.artist))
            val hits = (0 until results.length()).map { results.getJSONObject(it) }.filter {
                Match.key(it.optString("artistName")) == artist && Match.sameTitle(it.optString("trackName"), want.title)
            }.sortedByDescending { want.album.isNotEmpty() && Match.key(it.optString("collectionName")) == Match.key(want.album) }
            hits.take(3).firstNotNullOfOrNull { hit ->
                hit.optString("artworkUrl100").takeIf { it.isNotEmpty() }?.let { url ->
                    if (Images.load(url, 128) != null) url else null
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { null }
    }

    // Apple Music artwork via Apple's official iTunes Search API (no key needed)
    private suspend fun appleCover(q: String, tok: Int, want: SongMeta? = null, canApply: () -> Boolean = { true }): Boolean {
        try {
            val d = Net.getJson("https://itunes.apple.com/search?media=music&entity=song&limit=10&term=" + URLEncoder.encode(q, "UTF-8"))
            val a = d.optJSONArray("results") ?: return false
            var res = (0 until a.length()).map { a.getJSONObject(it) }
            if (want != null) {   // only the same song: its title (with or without a version note) and, when known, its artist
                fun albumOk(r: JSONObject) = want.album.isNotEmpty() && Match.key(r.optString("collectionName")) == Match.key(want.album)
                val matched = res.filter { coverSearchMatch(want, it.optString("trackName"), it.optString("artistName"), it.optString("collectionName")) }
                // Without an album, several different releases are ambiguous: do not guess their cover.
                res = if (want.album.isBlank() && matched.map { Match.key(it.optString("collectionName")) }.distinct().size > 1) emptyList()
                    else matched.sortedByDescending { albumOk(it) }.take(3)
            }
            for (r in res) {
                if (tok != coverTok || !canApply()) return true
                val u = r.optString("artworkUrl100").replace("100x100bb", "1000x1000bb")
                if (u.isNotEmpty() && setCover(u, "Found online · " + r.optString("artistName") + " – " + r.optString("trackName"), tok, canApply = canApply)) return true
            }
        } catch (_: Exception) {}
        return false
    }

    /** A cover found online, only when it's this song's: the first search result used to be taken as it came, so
     *  another song's cover often showed. */
    suspend fun findCover(want: SongMeta, tok: Int, canApply: () -> Boolean = { true }): Boolean {
        if (want.title.isEmpty() || want.artist.isBlank()) return false
        if (tok != coverTok || !canApply()) return true
        if (appleCover((if (want.artist.isNotEmpty()) firstArtist(want.artist) + " " else "") + want.title, tok, want, canApply)) return true
        if (tok != coverTok || !canApply()) return true
        // MusicBrainz by the album, when there is one (a release is an album, not a song)
        if (want.album.isEmpty() || want.artist.isEmpty()) return false
        try {
            val q = "release:\"" + want.album.replace("\"", "") + "\" AND artist:\"" + firstArtist(want.artist).replace("\"", "") + "\""
            val d = Net.getJson("https://musicbrainz.org/ws/2/release/?fmt=json&limit=5&query=" + URLEncoder.encode(q, "UTF-8"))
            val a = d.optJSONArray("releases") ?: return false
            val ar = Match.key(firstArtist(want.artist))
            for (i in 0 until a.length()) {
                if (tok != coverTok || !canApply()) return true
                val r = a.getJSONObject(i)
                val credit = r.optJSONArray("artist-credit")?.let { c -> (0 until c.length()).joinToString(" ") { c.optJSONObject(it)?.optString("name") ?: "" } } ?: ""
                if (Match.key(r.optString("title")) != Match.key(want.album) || Match.key(firstArtist(credit)) != ar) continue
                if (setCover("https://coverartarchive.org/release/" + r.optString("id") + "/front-500", "Found online · " + r.optString("title"), tok, canApply = canApply)) return true
            }
        } catch (_: Exception) {}
        return false
    }

    /* ================= transport ================= */

    private fun updPlay() { val p = playing(); if (p != playingState) { playingState = p; activeAt = wall() } }

    fun toggle() {   // (the button that calls it ticks: one click a tap)
        when (src) {
            "spotify" -> Spotify.toggle()
            "file" -> Local.toggle()
            "media" -> if (MediaApps.playing) MediaApps.pause() else MediaApps.play()
            else -> FilePicker.pickAudio()
        }
    }

    /** Skipping too fast (the buttons, headphones, a keyboard, the small window): a skip at most every 350 ms and five in
     *  4 s; more are let go (each asked Spotify again, and started a song's lookups over: rate limits, heat). */
    private val skips = ArrayDeque<Long>()
    private fun skipOk(): Boolean {
        val n = android.os.SystemClock.uptimeMillis()
        while (skips.isNotEmpty() && n - skips.first() > 4000) skips.removeFirst()
        if ((skips.isNotEmpty() && n - skips.last() < 350) || skips.size >= 5) return false
        skips.addLast(n); return true
    }

    fun prev() { if (!skipOk()) return; when (src) { "spotify" -> Spotify.previous(); "file" -> Local.previous(); "media" -> MediaApps.previous() } }
    fun next() {
        if (!skipOk()) return
        when (src) {
            "spotify" -> { Spotify.next(); if (S.b("aPreload")) Preload.skip()?.let { showAhead(it) } }
            "file" -> Local.next(); "media" -> MediaApps.next()
        }
    }
    fun canNext() = src == "spotify" || src == "media" || (src == "file" && Local.hasNext())

    /** Jump to a time (seconds) in whatever is playing; used by the lyrics. */
    fun seekTo(sec: Double): Boolean {
        val s = max(0.0, sec)
        if (src == "file" && Local.durationMs() > 0) { Local.seek((s * 1000).toLong()); return true }
        if (src == "spotify" && (Spotify.spState != null || Spotify.appTiming())) { Spotify.seek((s * 1000).toLong()); return true }
        if (src == "media" && MediaApps.durMs > 0) { MediaApps.seek((s * 1000).toLong()); return true }
        return false
    }

    fun seekFraction(f: Float) { val d = curDur(); if (d > 0) seekTo(f * d) }

    fun nudgeVol(d: Int) {
        if (src == "spotify") { Spotify.device?.volume?.let { Spotify.setVolume(it + d) }; return }
        S.set("volume", (S.i("volume") + d).coerceIn(0, 100))
    }

    /* ================= controls hide while music plays ================= */
    private var bakeJob: Job? = null
    private var activeAt = 0L   // the last touch or play / pause: the frame loop slows down a while after
    /** Paused and untouched for a few seconds: nothing on screen moves much, 30 frames a second are enough. */
    fun idle() = !playingState && wall() - activeAt > 3000 && sheet == null

    fun poke() {
        activeAt = wall()
        if (uiHidden) uiHidden = false
        if (ambient) { ambient = false; CanvasVideo.syncPlay() }
    }

    /** A touch that leaves the hidden controls away (the seek bar, translate, romanize): still a touch for Ambient
     *  mode's wait and the frame rate. */
    fun nudge() { activeAt = wall() }

    /** Ambient mode may dim the screen: on, music plays, nothing's open, the app is on screen (not in a small window). */
    private fun canRemainAmbient() = S.b("aAmbient") && settingsPage == null && sheet == null && !wizard && !seeking && !inPip && visible
    private fun canAmbient() = playingState && canRemainAmbient()

    /** The controls may hide: music plays, nothing's open over the player, nobody's dragging the seek bar. */
    private fun canHide() = playingState && S.str("uiHide") != "never" && settingsPage == null && sheet == null && !wizard && (!seeking || quietSeek)

    /** The seek bar is dragged (or let go). Touched while the controls are hidden, it only seeks: they stay away. */
    fun seekDrag(on: Boolean) {
        if (on && !seeking) quietSeek = uiHidden
        seeking = on
        if (quietSeek) activeAt = wall() else poke()
    }

    /** Checked a few times a second (it used to be decided only at a touch, so when the music started later, they never
     *  hid): three seconds untouched while music plays and they go; touch brings them back. */
    private fun hideTick() {
        val amb = canAmbient()
        if (!ambient && amb && wall() - activeAt > (S.str("aAmbientSec").toIntOrNull() ?: 30) * 1000L) { ambient = true; CanvasVideo.syncPlay() }   // the Canvas rests
        else if (ambient && !canRemainAmbient()) { ambient = false; CanvasVideo.syncPlay() }
        val can = canHide() || ambient
        if (!uiHidden && can && wall() - activeAt > (S.str("aHideSec").toIntOrNull() ?: 3) * 1000L) uiHidden = true
        // Playback/session reports can briefly pause or disconnect without a touch. They must not reveal the controls.
        // Touch and keyboard actions wake through poke(); opening a screen or disabling auto-hide still reveals them.
        else if (uiHidden && (S.str("uiHide") == "never" || settingsPage != null || sheet != null && sheet != "credits" || wizard)) uiHidden = false
    }

    @Suppress("UNUSED_PARAMETER") fun show(s: String) { poke() }   // (one screen: a shortcut or a key just wakes it)
    fun lyricsVisible() = S.lyrics && (inPip || (ambient && S.b("aAmbLyrics")) || ((wide || screen == "lyrics") && (settingsPage == null || !S.low) && !wizard))   // they go on under Settings' blur   // they go on behind Settings' blur
    fun goHome() { settingsPage = null; screen = "player" }

    /** Settings, on [page], or on the list of pages to pick from ("" while it's open on the list). */
    fun openSettings(page: String? = null) = unlocked { settingsPage = page ?: ""; poke() }

    /** A sheet over the player (devices, audio): over the lock screen, once you've unlocked. */
    fun openSheet(s: String) = unlocked { sheet = s }
    fun closeSheet() {
        val closing = sheet ?: return
        sheet = null
        if (closing == "credits") nudge() else poke()
    }

    /** Settings and the menus aren't for whoever picks up a locked phone: over the lock screen they ask to unlock first. */
    private fun unlocked(go: () -> Unit) { unlock?.invoke(go) ?: go() }

    /** Ambient mode: does anything keep moving (the lyrics word by word, the bars, the player behind it)? With only the clock on
     *  screen nothing needs to be drawn between its changes, and a variable-rate (LTPO) screen can idle right down. */
    fun ambientMoves() = S.b("aAmbBars") || (S.b("aAmbLyrics") && Lyr.lines > 0) || S.str("aAmbBg") == "dim"

    /* ================= the frame loop ================= */
    private var last = 0.0; private var fAcc = 0.0; private var fPrev = 0.0; private var lastUi = 0.0
    private var fc = 0; private var ft = 0.0
    private var wasActive = false
    private var movedAt = 0.0
    private var secAt = 0L

    fun frame(t: Double) {
        Lyr.checkRetention()
        Perf.tick(t)
        // Limit frame rate: time adds up between screen refreshes and a frame is drawn once a whole frame's worth has
        // passed, so 60 on a 120 Hz screen really gives 60
        val cap = S.str("fpscap").toIntOrNull() ?: 0
        // paused with nothing moving and no touch for 2 s (no bars, no colours gliding, no seeking): 30 a second are plenty;
        // a touch brings the full rate back at once
        val still = t - movedAt > 2000 && wall() - activeAt > 2000
        // (Ambient mode: slowly, so the screen can slow down too: see MainActivity's refresh rate)
        val iv = 1000.0 / min(if (cap > 0) cap else 240, if (ambient) (if (ambientMoves()) 30 else 4) else if (S.low || still) 30 else 240)
        fAcc += min(t - (if (fPrev == 0.0) t else fPrev), 100.0); fPrev = t
        if (fAcc < iv - .5) return
        fAcc = min(fAcc - iv, iv)
        drawTick.longValue++
        val dt = min(t - (if (last == 0.0) t else last), 50.0); last = t
        if (wall() - secAt >= 1000) { secAt = wall(); sec.intValue++ }
        // Settings over the player: it goes on under their blur 15 to 30 times a second, not at the screen's rate,
        // so Settings get most of the phone
        val under = settingsPage != null
        slowDt += dt
        val step = !under || t - slowAt >= (if (quiet) 66 else 33)
        if (step) {
            Audio.sample(slowDt, t); Audio.beatTick(t, slowDt)
            slowAt = t; Background.tick(t, slowDt); slowDt = 0.0; Lyr.tick(t)
        }
        Desync.tick(t)
        uiTick(t)
        if (Visuals.palDirty) Visuals.buildPal()
        val palMoving = Visuals.palTick(t)
        val pl = playing()
        val active = pl || Audio.mxv > .003f || Audio.idleK > .005f || palMoving
        if ((active || wasActive) && step) barsTick.longValue++
        wasActive = active
        if (active || seeking || ambient) movedAt = t
        if (S.b("fps")) { fc++; if (t - ft > 500) { fpsText = "${Math.round(fc * 1000 / (t - ft))} fps"; fc = 0; ft = t } }
    }

    private var slowAt = 0.0; private var slowDt = 0.0

    private var sessionPositionAt = 0.0
    private var sessionCheckAt = 0.0
    private fun uiTick(t: Double) {
        if (t - lastUi < 240) return
        lastUi = t
        SpicyStatus.tick()
        if (visible && t - sessionPositionAt >= 500) {
            sessionPositionAt = t
            when (src) { "spotify" -> SpotifyApp.pollPosition(); "media" -> MediaApps.pollPosition() }
        }
        if (visible && t - sessionCheckAt >= 15_000) {
            sessionCheckAt = t
            SpotifyApp.refresh(Vibe.app, rebind = false); MediaApps.refresh(Vibe.app, rebind = false)
        }
        updPlay()
        val d = curDur(); val c = curTime()
        val tt = fmtTime(c) + " / " + fmtTime(d)
        if (tt != timeText) timeText = tt
        if (!seeking) seekFrac = if (d > 0) (c / d).toFloat().coerceIn(0f, 1f) else 0f
        if (src == "file") Local.tickSession()
        hideTick()
    }

    /* ================= the activity ================= */

    fun attach(a: Activity) { actRef = WeakReference(a) }

    fun onVisible(v: Boolean) {
        if (visible == v) return
        visible = v
        Audio.applyCapture()
        if (v) {
            Vibe.scope.launch { io.github.bozkow.vibevisualizer.core.HostedConfig.refresh(force = true) }
            SpotifyApp.refresh(Vibe.app); MediaApps.refresh(Vibe.app)
            if (!dj) {
                val current = if (src == "media") mediaMeta else if (src == "spotify") Spotify.meta else null
                current?.takeIf { it.id.isNotEmpty() }?.let { CanvasVideo.recover(it, coverTok) }
            }
            if (src == "spotify") Spotify.poll()
            Spotify.loginCheck()
            Ping.kick()
            Background.resume()
        }
    }

    private val vib by lazy { Vibe.app.getSystemService(android.os.Vibrator::class.java) }
    /** A light tick on a tap or a toggle (Settings → Player screen → Haptic feedback): a click played on the vibrator
     *  itself. The view's CONTEXT_CLICK it asked for before plays nothing on some phones (Samsung's), and the phone's
     *  own touch vibration being off silenced it too, so the setting seemed to do nothing. As strong as the phone's
     *  touch feedback; with that off, as its media vibration (this setting asks for it). */
    fun haptic() {
        if (!S.b("aHaptics")) return
        val v = vib?.takeIf { it.hasVibrator() } ?: return
        val fx = android.os.VibrationEffect.createPredefined(android.os.VibrationEffect.EFFECT_CLICK)
        val touchOn = runCatching { android.provider.Settings.System.getInt(Vibe.app.contentResolver, android.provider.Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0 }.getOrDefault(true)
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= 33) v.vibrate(fx, android.os.VibrationAttributes.createForUsage(if (touchOn) android.os.VibrationAttributes.USAGE_TOUCH else android.os.VibrationAttributes.USAGE_MEDIA))
            else @Suppress("DEPRECATION") v.vibrate(fx, android.media.AudioAttributes.Builder().setUsage(if (touchOn) android.media.AudioAttributes.USAGE_ASSISTANCE_SONIFICATION else android.media.AudioAttributes.USAGE_MEDIA).build())
        }
    }

    /* ================= settings changed ================= */
    fun onSetting(k: String) {
        if (k.startsWith("aWg") || k == "lfont") io.github.bozkow.vibevisualizer.widget.Widgets.refresh()
        when (k) {
            "lyricsEnabled" -> { if (S.lyrics) Lyr.reloadCurrent() else Lyr.disable(); io.github.bozkow.vibevisualizer.widget.Widgets.refresh() }
            "theme", "c1", "c2" -> Visuals.palDirty = true
            "bars" -> { Audio.setupBands(); Visuals.palDirty = true }
            "bgblur", "bri", "sat" -> { Visuals.palDirty = true; bakeJob?.cancel(); bakeJob = Vibe.scope.launch { delay(150); Visuals.bake(false); Background.applyStill(); if (S.bgStyle == "dynamic") AnimatedCover.refreshBackground() } }   // once the slider rests
            "bgStyle", "aBgHex" -> { Background.applyStill(); Visuals.palDirty = true; if (S.bgStyle == "dynamic") AnimatedCover.refreshBackground() else Visuals.clearMotionFrame() }
            "low" -> { Audio.setupBands(); Visuals.palDirty = true; CanvasVideo.applyMode(); Perf.lowByHand() }   // (Perf sets it back to "auto" when Power saving did it)
            "aSaverLow" -> if (S.b("aSaverLow")) Perf.saverCheck(force = true)
            // Refined credits are the credits under the lyrics: turning one on turns on the other (they did nothing
            // with the credits in the corner)
            "xRefCred" -> { if (!Vibe.settings.resetting && S.b("xRefCred") && S.credPos != "lyrics") S.set("credPos", "lyrics"); Lyr.relayout() }
            "credPos" -> { if (!Vibe.settings.resetting && S.credPos == "lyrics" && !S.b("xRefCred")) S.set("xRefCred", true); Lyr.relayout() }
            "winterMode", "winterLyrics" -> Lyr.relayout()
            "uiHide" -> poke()
            "canvasOn", "cvNoArt" -> {
                CanvasVideo.applyMode()
                // turned on during a song: look for its Canvas now, not from the next song
                if (k == "canvasOn" && S.canvasOn && src == "spotify" && !CanvasVideo.active) Spotify.meta?.let { CanvasVideo.lookup(it, coverTok) }
            }
            "aCap" -> Audio.applyCapture()
            "aSession" -> SpotifyApp.refresh(Vibe.app)
            "volume" -> Local.applyVolume()
            "ljoinMode", "ljoinPace", "lbgBr", "lsimple", "romMode", "lfont" -> Lyr.restyle()
            "aCalm" -> { Lyr.restyle(); Lyr.relayout(); Background.resume() }   // (Motion sickness: the words' springs at rest, the lines placed anew)
            "lprov", "lbetter", "lmerge" -> { Lyr.cacheClear(); Lyr.reloadCurrent() }
            "tr", "trTo", "trSkip", "aTrSvc" -> Lyr.decorate()
            "lnotice" -> Lyr.noticeChanged()
            "lsize", "xFocus", "xBgPop", "lduet", "view", "credPos", "xRefCred", "lcredLast", "lminimal", "xKeep", "lspace" -> Lyr.relayout()
        }
        if (k == "romMode") Lyr.decorate()
        if (k == "lsimple") Lyr.relayout()   // Background Vocal Pop-Out and the line spacing depend on it: the rows change height
        barsTick.longValue++
    }

    /* ================= closing the app ================= */
    private var quitting = false
    /** The app was closed (swiped away from Recents, or its small window dismissed): your settings are saved, the
     *  music, the bars' listening, the Canvas and the Spotify app's link stop, and the process ends, instead of going
     *  on in the background. Android keeps notification access bound to a running app, so that link lets go first
     *  (it's asked for again when the app opens). */
    fun quit() {
        if (quitting) return
        quitting = true
        Vibe.settings.flush()
        runCatching { Spotify.stop() }; runCatching { SpotifyApp.stop() }; runCatching { Audio.stopAll() }; runCatching { CanvasVideo.release() }
        runCatching { io.github.bozkow.vibevisualizer.spotify.SessionListener.current?.requestUnbind() }
        runCatching { Vibe.app.stopService(Intent(Vibe.app, io.github.bozkow.vibevisualizer.media.PlaybackService::class.java)) }
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ android.os.Process.killProcess(android.os.Process.myPid()) }, 400)
    }

    /* ================= battery: offer Low performance mode when it's low ================= */
    fun batteryCheck() {
        val bm = Vibe.app.getSystemService(BatteryManager::class.java) ?: return
        val lvl = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        if (!bm.isCharging && lvl in 1..20) Perf.suggest("battery", lvl / 100.0)
        val pm = Vibe.app.getSystemService(PowerManager::class.java)
        if (pm?.isPowerSaveMode == true && !S.low && !S.b("aSaverLow")) Perf.suggest("saver", 0.0)   // with "With Power saving" on, it's turned on instead
    }

    fun shareIntent(text: String) = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
}

/** An item the Spotify app plays that is its DJ talking, not a song: by its DJ's name ("DJ X", Spotify's DJ; "DJ Livi", the
 *  Spanish one) and, when its length is known, a short one (the owner's showed 0:05). A real song by an artist of that name
 *  runs longer than 90 s. */
fun isDjItem(artist: String, durMs: Long): Boolean {
    val a = artist.trim()
    if (!a.equals("DJ X", ignoreCase = true) && !a.equals("DJ Livi", ignoreCase = true)) return false
    return durMs <= 0 || durMs < 90_000
}
