package io.github.bozkow.vibevisualizer.spotify

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.app.NotificationManagerCompat
import io.github.bozkow.vibevisualizer.media.LyricClock

/** Only here so Android lists Vibe Visualizer under notification access: with it, the app can see the media
 *  sessions of the music apps on this phone, the Spotify app's and the others' (what plays, where in the song, and
 *  their controls). No notification is read. */
class SessionListener : NotificationListenerService() {
    override fun onListenerConnected() { current = this; SpotifyApp.refresh(this); io.github.bozkow.vibevisualizer.media.MediaApps.refresh(this) }
    override fun onListenerDisconnected() {
        if (current === this) current = null
        SpotifyApp.stop(); io.github.bozkow.vibevisualizer.media.MediaApps.stop()
        requestRebind(ComponentName(this, SessionListener::class.java))
    }
    companion object { var current: SessionListener? = null; private set }
}

/** A music app's player on this phone, through its media session (with notification access): what plays, where in
 *  the song (Spicy Lyrics Mobile's lyric clock), the cover, and play / pause / skip / seek. [accept] says which apps'
 *  sessions it follows. [SpotifyApp] follows the Spotify app, [io.github.bozkow.vibevisualizer.media.MediaApps] any
 *  other music app. */
open class SessionFollower(private val accept: (String) -> Boolean) {
    private val main = Handler(Looper.getMainLooper())
    private var msm: MediaSessionManager? = null
    private var comp: ComponentName? = null
    private var ctrl: MediaController? = null
    private var listening = false
    var recovering by androidx.compose.runtime.mutableStateOf(false); private set
    private var lastLocal = true
    private var retainedInactive = false

    val connected = mutableStateOf(false)   // notification access given and such an app has a session
    var pkg = ""; private set               // the app followed
    var title = ""; var artist = ""; var album = ""; var durMs = 0L
        private set
    protected var art: android.graphics.Bitmap? = null   // the cover the app shows for its song
    private var state: PlaybackState? = null
    // where the song is, kept from the app's position reports (Spicy Lyrics Mobile's lyric clock): jitter under a
    // frame doesn't move the lyrics, and a stale pause report doesn't throw them back
    private val clock = LyricClock(SystemClock.elapsedRealtime())
    private var awaitingReport = false   // a new song whose first report hasn't come yet
    private var resyncNext = false       // "Resync": the next playing report is taken outright
    private var lastReportAt = 0L
    // Spotify's buffering report at the end of a song, skipped: the last song's, not news for the next one (Spicy
    // Lyrics Mobile 0.16: taken as the next song's first report, its lyrics started at the old song's end)
    private var endBuffering: LyricClock.Report? = null
    // when a report last took the clock back to a song's start with no new song named: with crossfade, gapless
    // playback, Automix and the DJ, Spotify can report the next song's start a few seconds before it names it
    private var backAt = 0L

    var onTrack: (() -> Unit)? = null       // a new song started in the app
    var onState: (() -> Unit)? = null       // played, paused or seeked
    var onMeta: (() -> Unit)? = null        // the details changed (the cover often comes after the name)

    private val sessions = MediaSessionManager.OnActiveSessionsChangedListener { list -> pick(list) }

    // A queued callback from an old token must not tear down the new controller.
    private var cb: MediaController.Callback = object : MediaController.Callback() {}
    private fun callbacks(token: android.media.session.MediaSession.Token) = object : MediaController.Callback() {
        override fun onMetadataChanged(m: MediaMetadata?) { if (ctrl?.sessionToken == token) readMeta(m, true) }
        override fun onPlaybackStateChanged(s: PlaybackState?) {
            if (ctrl?.sessionToken != token) return
            note("state " + (s?.state ?: -1) + " pos " + (s?.position ?: -1) + " speed " + (s?.playbackSpeed ?: 0f))
            state = s; report(s); onState?.invoke()
            if (!active(s)) { main.removeCallbacks(recheck); main.postDelayed(recheck, STICK_MS + 50) }
        }
        override fun onAudioInfoChanged(info: MediaController.PlaybackInfo) {
            if (ctrl?.sessionToken != token) return
            val here = info.playbackType != MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE
            if (here != lastLocal) { lastLocal = here; onState?.invoke() }
        }
        override fun onSessionDestroyed() { if (ctrl?.sessionToken == token) lost() }
    }

    protected open fun preserveAfterLoss(packageName: String) = packageName == SpotifyApp.PKG
    protected open fun controlUnavailable(packageName: String) {
        if (packageName == SpotifyApp.PKG) SpotifyApp.open(io.github.bozkow.vibevisualizer.core.Vibe.app)
    }

    /** The app followed is gone ([pkg]) while it played: its session ended without a pause first (Android closed it). */
    open fun onLost(pkg: String) {}
    private fun lost() {
        // Losing a Connect controller must never start local playback or steal a remote device's session.
        val wasLocalPlayback = state?.state == PlaybackState.STATE_PLAYING && local
        val p = pkg
        attach(null, preserveAfterLoss(p) && title.isNotEmpty())
        if (wasLocalPlayback && p.isNotEmpty()) onLost(p)
    }

    fun refresh(ctx: Context, rebind: Boolean = true) {
        val app = ctx.applicationContext
        SpotifyApp.access.value = SpotifyApp.hasAccess(app)
        if (!SpotifyApp.access.value) { stop(); return }
        if (listening) {
            runCatching {
                pick(msm?.getActiveSessions(comp))
                ctrl?.let { c ->
                    // A surviving token does not prove callbacks are current after backgrounding or a service restart.
                    if (rebind) { c.unregisterCallback(cb); c.registerCallback(cb, main) }
                    val live = c.playbackState
                    val changed = state?.state != live?.state || state?.position != live?.position ||
                        state?.lastPositionUpdateTime != live?.lastPositionUpdateTime || state?.playbackSpeed != live?.playbackSpeed
                    state = live
                    readMeta(c.metadata, true)
                    report(state)
                    if (rebind || changed) onState?.invoke()
                }
            }.onFailure { listening = false; runCatching { msm?.removeOnActiveSessionsChangedListener(sessions) } }
            if (listening) return
        }
        msm = app.getSystemService(MediaSessionManager::class.java)
        comp = ComponentName(app, SessionListener::class.java)
        runCatching {
            msm!!.addOnActiveSessionsChangedListener(sessions, comp, main)
            listening = true
            pick(msm!!.getActiveSessions(comp))
        }
    }

    /** Reconcile Android position without network requests; a large backwards jump also checks the song metadata. */
    fun pollPosition() {
        val c = ctrl ?: return
        val live = runCatching { c.playbackState }.getOrNull() ?: return
        val changed = state?.state != live.state || state?.playbackSpeed != live.playbackSpeed
        val now = SystemClock.elapsedRealtime()
        val speed = if (live.state == PlaybackState.STATE_PLAYING && live.playbackSpeed <= 0f) 1f else live.playbackSpeed
        val rawNow = live.position + if (live.state == PlaybackState.STATE_PLAYING && live.lastPositionUpdateTime > 0)
            ((now - live.lastPositionUpdateTime).coerceAtLeast(0L) * speed).toLong() else 0L
        val wentBack = live.position >= 0 && rawNow < clock.positionAt(now) - 3_000
        state = live
        // A new song may also have lost its metadata callback. Read artwork only on a large backwards jump,
        // not on every position sample (which would repeatedly parcel/decode large bitmaps).
        if (wentBack) runCatching { readMeta(c.metadata, true) }
        report(live)
        // Position changes alone must not trigger Web API catch-up or restart artwork/lyrics lookups.
        if (changed) onState?.invoke()
    }

    fun stop() {
        if (listening) runCatching { msm?.removeOnActiveSessionsChangedListener(sessions) }
        listening = false; attach(null)
    }

    /* The session followed is kept while it plays or is between states, and for 2 s after it stops: playing on a
       Spotify Connect speaker, the phone's Spotify session drops out now and then while another one for the same
       speaker plays on, and each switch threw the lyrics back to the start (Spicy Lyrics Mobile's SessionStickiness). */
    private val STICK_MS = 2000L
    private var stoppedAt = 0L   // when the followed session stopped playing (0: it plays)
    private val recheck = Runnable { runCatching { pick(msm?.getActiveSessions(comp)) } }

    private fun active(s: PlaybackState?) = when (s?.state) {
        PlaybackState.STATE_PLAYING, PlaybackState.STATE_BUFFERING, PlaybackState.STATE_CONNECTING, PlaybackState.STATE_FAST_FORWARDING,
        PlaybackState.STATE_REWINDING, PlaybackState.STATE_SKIPPING_TO_NEXT, PlaybackState.STATE_SKIPPING_TO_PREVIOUS, PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM -> true
        else -> false
    }

    private fun pick(list: List<MediaController>?) {
        val sp = list.orEmpty().filter { accept(it.packageName) }
        val now = SystemClock.elapsedRealtime()
        val cur = sp.firstOrNull { it.sessionToken == ctrl?.sessionToken }
        if (cur != null) {
            if (active(cur.playbackState)) { stoppedAt = 0; return }
            if (stoppedAt == 0L) stoppedAt = now
            val left = STICK_MS - (now - stoppedAt)
            if (left > 0) { main.removeCallbacks(recheck); main.postDelayed(recheck, left + 50); return }
        }
        val best = sp.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: sp.firstOrNull()
        if (cur == null && ctrl != null && best?.playbackState?.state != PlaybackState.STATE_PLAYING) {
            // Android's active-session list is discovery, not the lifetime of a controller. A paused or Connect
            // session may become inactive while its token, callbacks and transport controls still work.
            val alive = runCatching { ctrl!!.playbackState != null || ctrl!!.metadata != null }.getOrDefault(false)
            if (alive) {
                if (!retainedInactive) note("retained inactive controller")
                retainedInactive = true
                return
            }
        }
        if (cur != null && best?.playbackState?.state != PlaybackState.STATE_PLAYING) return   // paused, and nothing else plays: stay
        stoppedAt = 0
        if (best?.sessionToken != ctrl?.sessionToken) { if (best == null && ctrl != null) lost() else attach(best) }
    }

    private fun attach(c: MediaController?, keep: Boolean = false) {
        val at = SystemClock.elapsedRealtime()
        val held = clock.positionAt(at).coerceAtMost(if (durMs > 0) durMs else Long.MAX_VALUE)
        ctrl?.let { runCatching { it.unregisterCallback(cb) } }
        ctrl = c; stoppedAt = 0; retainedInactive = false; main.removeCallbacks(recheck)
        awaitingReport = false; resyncNext = false; endBuffering = null; backAt = 0
        if (c == null && keep) {
            // Last-known metadata is retained, but time and media stop immediately. Never invent remote progress.
            recovering = true; connected.value = false
            state = PlaybackState.Builder().setState(PlaybackState.STATE_PAUSED, held, 0f, at).build()
            clock.onReport(LyricClock.Report(PlaybackState.STATE_PAUSED, false, held, at, 0f), at, snap = true)
            note("session destroyed; held last-known song")
            onState?.invoke(); return
        }
        recovering = false; pkg = c?.packageName ?: ""
        clock.reset(at)
        if (c == null) { connected.value = false; state = null; title = ""; artist = ""; album = ""; durMs = 0; art = null; artUri = ""; spotifyId = ""; lastLocal = true; onState?.invoke(); return }
        lastLocal = c.playbackInfo?.playbackType != MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE
        cb = callbacks(c.sessionToken)
        c.registerCallback(cb, main)
        connected.value = true
        state = c.playbackState
        readMeta(c.metadata, true)
        report(state, force = true, snap = true)
        onState?.invoke()
    }

    /* ---- what the player told us, for "Copy debug info" (0.58.3: the DJ still glitched on the owner's phone and couldn't
       be seen here; the last 60 events, the app's own decisions among them) ---- */
    private val trace = ArrayDeque<String>()
    private val t0 = SystemClock.elapsedRealtime()
    fun note(what: String) {
        val ms = SystemClock.elapsedRealtime() - t0
        synchronized(trace) { trace.addLast("%.1f %s".format(ms / 1000.0, what)); while (trace.size > 60) trace.removeFirst() }
    }
    fun traceText(): String = synchronized(trace) { trace.joinToString("\n") }

    private fun readMeta(m: MediaMetadata?, notify: Boolean) {
        val t = m?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: ""
        val a = m?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: ""
        val oldTitle = title; val oldArtist = artist; val oldAlbum = album; val oldDuration = durMs; val oldId = spotifyId
        title = t
        artist = a
        album = m?.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
        durMs = m?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0
        art = m?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: m?.getBitmap(MediaMetadata.METADATA_KEY_ART) ?: m?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON) ?: m?.description?.iconBitmap
        artworkUris = listOfNotNull(m?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI), m?.getString(MediaMetadata.METADATA_KEY_ART_URI), m?.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI), m?.description?.iconUri?.toString())
            .map(::mediaArtworkAddress).filter { it.isNotBlank() }.distinct()
        artUri = artworkUris.firstOrNull().orEmpty()
        mediaFileUri = m?.description?.mediaUri?.toString()?.takeIf { it.startsWith("content://") || it.startsWith("file://") }
        // the Spotify song ID the player gives with it, if it gives one (Spicy Lyrics Mobile's sessionSpotifyId): the Canvas,
        // Spicy Lyrics and Spotify's own lyrics are found by it, without asking Spotify's Web API
        spotifyId = sequenceOf(m?.description?.mediaId, m?.getString(MediaMetadata.METADATA_KEY_MEDIA_ID), m?.description?.mediaUri?.toString())
            .mapNotNull { spotifyTrackId(it) }.firstOrNull() ?: ""
        val changed = t != oldTitle || a != oldArtist || sessionRecordingChanged(oldId, spotifyId, oldAlbum, album, oldDuration, durMs)
        if (notify) note("meta '" + t + "' by '" + artist + "' " + durMs + "ms art=" + (art?.let { it.width.toString() + "px#" + it.generationId } ?: "none") + (if (artUri.isNotEmpty()) " uri" else "") + (if (spotifyId.isNotEmpty()) " id" else "") + (if (changed) " NEW" else ""))
        if (notify && changed && t.isNotEmpty()) { report(state, force = true, trackChanged = true); onTrack?.invoke() }
        if (notify) onMeta?.invoke()
    }

    /** A position report into the clock. force: take it even if it isn't new; snap: move the clock to it outright
     *  rather than count it as a vote. (Spicy Lyrics Mobile's reconcileClock.) */
    private fun report(s: PlaybackState?, force: Boolean = false, trackChanged: Boolean = false, snap: Boolean = trackChanged) {
        if (s == null || s.position < 0) return
        val playing = s.state == PlaybackState.STATE_PLAYING
        val relayed = !local
        // a player that says it plays at speed 0 still plays (Spicy Lyrics Mobile 0.16.0: it froze the lyrics)
        val speed = if (playing && s.playbackSpeed <= 0f) 1f else s.playbackSpeed
        val r = LyricClock.Report(s.state, playing, s.position, s.lastPositionUpdateTime, speed, relayed)
        // Spotify reports buffering at its end position about a second before the next song starts: stopping the
        // clock there would freeze a line that runs to the end, so it carries on until the next song's report
        if (!trackChanged && s.state == PlaybackState.STATE_BUFFERING && clock.isPlaying && durMs > 0 && s.position >= durMs - 2000) { endBuffering = r; return }
        val fresh = clock.isFresh(r) && r != endBuffering; val now = SystemClock.elapsedRealtime()
        if (trackChanged && (r == endBuffering || (!fresh && now - lastReportAt > 1000))) {
            // the next song's start, reported before its name came: that report is the new song's (brought to now)
            if (r != endBuffering && backAt > 0 && now - backAt < 15000) { backAt = 0; awaitingReport = false; clock.onReport(r, now, snap = true); return }
            // the report we have is the previous song's position: the new song starts from 0 until the app reports
            clock.startTrack(now, speed, playing); awaitingReport = true; return
        }
        if (!force && !fresh) return
        val resync = resyncNext && fresh && playing; if (resync) resyncNext = false
        val first = awaitingReport && fresh; if (first) awaitingReport = false
        if (fresh) lastReportAt = now
        val was = clock.positionAt(now)
        clock.onReport(r, now, snap = snap || resync || first)
        if (trackChanged) backAt = 0
        else if (fresh && playing && s.position < 30000 && was - clock.positionAt(now) > 3000) backAt = now   // back to a start
    }

    /** No report from the app since its song changed: where Spotify's Web API says the song is ([ms] now) moves the
     *  clock, when it's well off (crossfade, Automix, the DJ starting a song past its start). The app's own first
     *  report still wins. */
    fun webPosition(ms: Double) {
        if (!awaitingReport) return
        val now = SystemClock.elapsedRealtime()
        if (kotlin.math.abs(clock.positionAt(now) - ms) > 1500) clock.seekTo(ms.toLong().coerceAtLeast(0L), now)
    }

    /** "Resync": the last report is taken outright now, and so is the next one. */
    fun resync() {
        val s = ctrl?.playbackState ?: return
        report(s, force = true, snap = s.state == PlaybackState.STATE_PLAYING)
        resyncNext = true
    }

    val playing get() = state?.state == PlaybackState.STATE_PLAYING

    /** Where the app is in the song right now (ms). */
    fun positionMs(): Double? {
        val s = state ?: return null
        if (s.position < 0) return null
        val p = clock.positionAt(SystemClock.elapsedRealtime())
        return (if (durMs > 0) minOf(p, durMs) else p).toDouble()
    }

    fun hasCover() = art != null

    /** The app's cover for what it plays now (readable: a hardware bitmap is copied). */
    /** The Spotify song ID of what plays, when the player gives one ("" otherwise). */
    var spotifyId = ""; protected set

    /** The player's own buttons (shuffle, repeat, like…), as it publishes them with its state: (action, name, icon). */
    class Custom(val action: String, val name: String, val icon: android.graphics.drawable.Drawable?) {
        /** What it is, by its name, as Spicy Lyrics Mobile tells them (players only give a name). */
        val kind get() = "$name $action".lowercase().let { t -> when {
            "shuffle" in t -> "shuffle"
            "repeat" in t || "loop" in t -> "repeat"
            "like" in t || "heart" in t || "favo" in t || "liked songs" in t || "save" in t || "library" in t || "add to" in t || "remove from" in t -> "like"
            else -> "other"
        } }
    }
    private val icons = HashMap<String, android.graphics.drawable.Drawable?>()
    /** The player's own buttons now. */
    fun customs(): List<Custom> {
        val s = ctrl?.playbackState ?: return emptyList()
        val p = pkg
        return s.customActions.orEmpty().map { a ->
            val ic = if (a.icon == 0) null else icons.getOrPut("$p/${a.icon}") {
                runCatching { io.github.bozkow.vibevisualizer.core.Vibe.app.packageManager.getResourcesForApplication(p).getDrawable(a.icon, null) }.getOrNull()
            }
            Custom(a.action, a.name?.toString().orEmpty(), ic)
        }
    }
    /** Presses one of the player's own buttons. */
    fun custom(action: String) {
        val c = ctrl ?: return
        val extras = c.playbackState?.customActions?.firstOrNull { it.action == action }?.extras
        runCatching { c.transportControls.sendCustomAction(action, extras) }
    }

    /** The picture's address, when the app gives one (a web address, or Spotify's own "spotify:image:…", as Spicy Lyrics reads it). */
    var artUri = ""; protected set
    private var artworkUris: List<String> = emptyList()
    var mediaFileUri: String? = null; private set
    fun artUrls(): List<String> = artworkUris
    fun artUrl(): String? = mediaArtworkAddress(artUri).takeIf { it.isNotBlank() }

    fun cover(): android.graphics.Bitmap? = art?.takeIf { !it.isRecycled }
        ?.let { if (it.config == android.graphics.Bitmap.Config.HARDWARE) it.copy(android.graphics.Bitmap.Config.ARGB_8888, false) else it }

    /** The app's cover, if it plays that song. */
    fun artFor(name: String, durationMs: Double): android.graphics.Bitmap? = art?.takeIf { matches(name, durationMs) && !it.isRecycled }
        ?.let { if (it.config == android.graphics.Bitmap.Config.HARDWARE) it.copy(android.graphics.Bitmap.Config.ARGB_8888, false) else it }

    /** Is the song named the one the app plays? */
    fun matches(name: String, durationMs: Double): Boolean {
        if (!connected.value || title.isEmpty()) return false
        val a = name.lowercase().trim(); val b = title.lowercase().trim()
        return (a == b || a.startsWith(b) || b.startsWith(a)) && (durMs <= 0 || kotlin.math.abs(durMs - durationMs) < 2500)
    }

    /** The next song in the app's queue, when the app shares it: (title, artist, length in ms or 0). */
    data class QueueSong(val title: String, val artist: String, val durationMs: Long, val cover: String, val album: String, val id: String, val uri: String)
    fun nextInQueue(): QueueSong? {
        val c = ctrl ?: return null
        val q = runCatching { c.queue }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return null
        val at = c.playbackState?.activeQueueItemId ?: return null
        val i = q.indexOfFirst { it.queueId == at }; if (i < 0) return null
        val item = q.getOrNull(i + 1) ?: return null
        val d = item.description
        val t = d.title?.toString().orEmpty(); if (t.isEmpty()) return null
        val cover = d.iconBitmap?.takeUnless { it.isRecycled }?.let { io.github.bozkow.vibevisualizer.engine.Images.retainCover("$pkg/${item.queueId}", it) }
            ?: mediaArtworkAddress(d.iconUri?.toString()).ifEmpty { mediaArtworkAddress(d.extras?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)) }
        val uri = d.mediaUri?.toString() ?: d.mediaId.orEmpty()
        return QueueSong(t, d.subtitle?.toString().orEmpty(), d.extras?.getLong(MediaMetadata.METADATA_KEY_DURATION, 0L) ?: 0L,
            cover, d.extras?.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty(), spotifyTrackId(d.mediaId) ?: spotifyTrackId(uri).orEmpty(), uri)
    }

    private fun command(send: (MediaController) -> Unit) {
        val c = ctrl
        if (c == null) { controlUnavailable(pkg); return }
        runCatching { send(c) }.onFailure { lost(); controlUnavailable(pkg) }
    }
    fun play() = command { it.transportControls.play() }
    fun pause() = command { it.transportControls.pause() }
    fun next() = command { it.transportControls.skipToNext() }
    fun previous() = command { it.transportControls.skipToPrevious() }
    fun seek(ms: Long) = command { c -> c.transportControls.seekTo(ms); clock.seekTo(ms, SystemClock.elapsedRealtime()) }
    val canControl get() = ctrl != null
    /** Keep the last routing fact through a reconnect, so remote playback never starts an idle visualizer. */
    val local get() = runCatching { ctrl?.playbackInfo?.playbackType?.let { it != MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE } }.getOrNull() ?: lastLocal

}

/** The Spotify app on this phone, through its media session: exact timing without asking the Web API, instant
 *  song changes, and play / pause / skip / seek that work without Spotify Premium. */
object SpotifyApp : SessionFollower({ it == "com.spotify.music" }) {
    const val PKG = "com.spotify.music"
    val access = mutableStateOf(false)      // notification access given

    fun hasAccess(ctx: Context) = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

    fun installed(ctx: Context) = runCatching { ctx.packageManager.getPackageInfo(PKG, 0); true }.getOrDefault(false)

    /** Request supported native media resumption only for an unexpectedly lost local playing session.
     * Remote/paused sessions never trigger this. Spotify's browser service refuses this client, so do not bind it. */
    private var revivedAt = 0L
    override fun onLost(pkg: String) {
        if (!io.github.bozkow.vibevisualizer.core.S.b("spRevive")) return
        val now = SystemClock.elapsedRealtime(); if (revivedAt != 0L && now - revivedAt < 120_000) return; revivedAt = now
        val ctx = io.github.bozkow.vibevisualizer.core.Vibe.app
        fun key(a: Int) {
            val intent = android.content.Intent(android.content.Intent.ACTION_MEDIA_BUTTON).setPackage(PKG)
            val receiver = ctx.packageManager.queryBroadcastReceivers(intent, 0).firstOrNull { it.activityInfo.exported }?.activityInfo ?: return
            ctx.sendBroadcast(intent.setComponent(ComponentName(receiver.packageName, receiver.name))
                .putExtra(android.content.Intent.EXTRA_KEY_EVENT, android.view.KeyEvent(a, android.view.KeyEvent.KEYCODE_MEDIA_PLAY)))
        }
        runCatching { key(android.view.KeyEvent.ACTION_DOWN); key(android.view.KeyEvent.ACTION_UP) }
            .onSuccess { note("native Spotify resumption requested") }
            .onFailure { note("native Spotify resumption unavailable") }
    }

    fun open(ctx: Context) {
        runCatching { ctx.packageManager.getLaunchIntentForPackage(PKG)?.let { ctx.startActivity(it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    }
}

/** A Spotify track ID in what a player gives ("spotify:track:…", an open.spotify.com address, or the ID itself), or null. */
fun spotifyTrackId(v: String?): String? {
    val t = v?.trim().orEmpty()
    val c = when {
        t.startsWith("spotify:track:") -> t.substringAfterLast(':')
        "/track/" in t -> t.substringAfter("/track/").substringBefore('?').substringBefore('/')
        else -> t
    }
    return c.takeIf { it.length == 22 && it.all(Char::isLetterOrDigit) }
}
