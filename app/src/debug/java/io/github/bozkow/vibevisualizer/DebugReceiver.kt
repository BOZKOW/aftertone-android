package io.github.bozkow.vibevisualizer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import io.github.bozkow.vibevisualizer.core.Defaults
import io.github.bozkow.vibevisualizer.core.S
import io.github.bozkow.vibevisualizer.engine.E
import io.github.bozkow.vibevisualizer.engine.Lyr
import io.github.bozkow.vibevisualizer.lyrics.Credit
import io.github.bozkow.vibevisualizer.lyrics.Person

/** Debug builds only (app/src/debug): a test on the emulator sets any setting and opens any Settings page or pop-up
 *  directly, as Settings would, without finding them on screen:
 *  adb shell am broadcast -n io.github.bozkow.vibevisualizer/.DebugReceiver --es set lstyle --es to focus
 *  … --es page lyrics (or close) · … --es sheet timing (or close) · … --es year 2024 · … --es dj 1 (Spotify's DJ starts talking) · … --es canvas 1 (look up a Canvas for this song)
 *  · … --es files content://media/external/file/1,content://… (play these files one after another: Up next) · … --es seek 150 (s)
 *  · … --es debugInfo 1 (Copy debug info in logcat, tag VV-dbg) · … --es orientation landscape|portrait|auto */
class DebugReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val set = i.getStringExtra("set"); val to = i.getStringExtra("to")
        val page = i.getStringExtra("page"); val sheet = i.getStringExtra("sheet")
        Handler(Looper.getMainLooper()).post {
            i.getStringExtra("lyricsCooldown")?.let(LyricsCooldownProbe::run)
            i.getStringExtra("appRegression")?.let(AppRegressionProbe::run)
            i.getStringExtra("creditsPreview")?.let(CreditsPreview::show)
            if (i.hasExtra("spicyFileProbe")) SpicyFileProbe.run()
            if (i.hasExtra("focusOverlapProbe")) FocusOverlapProbe.run()
            if (i.hasExtra("renderProbe")) RenderProbe.run()
            if (i.hasExtra("localAudioProbe")) LocalAudioProbe.run()
            if (i.hasExtra("coverRecovery")) CoverRecoveryProbe.run()
            if (i.hasExtra("sessionRecovery")) SessionRecoveryProbe.run(c.applicationContext)
            if (set != null && to != null) Defaults.S[set]?.let { d ->
                S.set(set, when (d) { is Boolean -> to == "true"; is Int -> to.toInt(); else -> to })
            }
            i.getStringExtra("year")?.let { E.year = it }
            if (i.hasExtra("dj")) E.onSpDj()
            i.getStringExtra("toast")?.let { E.toast(it, "warn") }
            // --es canvas 1: the Canvas is looked up for the song that plays, as for a Spotify song (your files never ask);
            // with Vibe.cfg.canvasUrl an https video, that video is its Canvas (tests "Animated cover before Canvas")
            if (i.hasExtra("canvas")) io.github.bozkow.vibevisualizer.engine.CanvasVideo.lookup(
                io.github.bozkow.vibevisualizer.lyrics.SongMeta(title = E.title, artist = E.artist, album = E.album), E.coverTok)
            // the lyrics' credit names a maker with this picture, and an uploader with --es uploader (Lyr's setter is private)
            i.getStringExtra("avatar")?.let { a ->
                val up = i.getStringExtra("uploader")?.let { Person("uploader", null, null, it) }
                Lyr::class.java.getDeclaredMethod("setCredit", Credit::class.java).apply { isAccessible = true }
                    .invoke(Lyr, Credit("spicy_lyrics", uploader = up, maker = Person("maker", null, null, a)))
            }
            i.getStringExtra("files")?.let { f ->
                val us = f.split(',').map { android.net.Uri.parse(it.trim()) }
                io.github.bozkow.vibevisualizer.core.Vibe.scope.launch {
                    val r = io.github.bozkow.vibevisualizer.engine.Files.sort(us)
                    android.util.Log.i("VV-dbg", "files: ${us.size} given, ${r.audio.size} audio, ${r.lyrics.size} lyrics")
                    E.openFiles(us)
                }
            }
            i.getStringExtra("seek")?.toDoubleOrNull()?.let { io.github.bozkow.vibevisualizer.media.Local.seek((it * 1000).toLong()) }
            i.getStringExtra("tempoLookup")?.let { id ->
                io.github.bozkow.vibevisualizer.core.Vibe.scope.launch {
                    val m = io.github.bozkow.vibevisualizer.lyrics.SongMeta(
                        id = id.takeIf { it.length == 22 }.orEmpty(), isrc = id.takeIf { it.length == 12 }.orEmpty(),
                        title = i.getStringExtra("tempoTitle").orEmpty(), artist = i.getStringExtra("tempoArtist").orEmpty(),
                        duration = i.getStringExtra("tempoDuration")?.toDoubleOrNull() ?: 0.0)
                    val bpm = io.github.bozkow.vibevisualizer.engine.SongTempo.find(m, i.getStringExtra("tempoNetwork") != "false")
                    android.util.Log.i("VV-tempo", "Catalog lookup: $id BPM=$bpm")
                }
            }
            if (i.hasExtra("artworkRecovery")) {
                val native = io.github.bozkow.vibevisualizer.media.MediaApps.cover()
                if (E.src == "media" && native != null) {
                    io.github.bozkow.vibevisualizer.engine.Visuals.setCover(null)
                    E.onMediaMeta()
                    android.util.Log.i("VV-art-recovery", "missing artwork restored=" + (io.github.bozkow.vibevisualizer.engine.Visuals.cover === native))
                } else android.util.Log.i("VV-art-recovery", "No native artwork available for probe")
            }
            if (i.hasExtra("creditProbe")) {
                val c = Lyr.credit
                val j = org.json.JSONObject().put("trackId", Lyr.curSong()?.id)
                for ((role, person) in listOf("maker" to c?.maker, "uploader" to c?.uploader)) {
                    j.put(role, person?.let { org.json.JSONObject().put("id", it.id).put("username", it.username).put("avatar", it.avatar) })
                }
                android.util.Log.i("VV-credit", j.toString())
            }
            if (i.hasExtra("polishPrefs")) android.util.Log.i("VV-polish", listOf("xLiquid", "winterMode", "winterWhen").joinToString { it + "=" + S[it] })
            i.getStringExtra("avatarProbe")?.let { url ->
                io.github.bozkow.vibevisualizer.core.Vibe.scope.launch {
                    val start = android.os.SystemClock.elapsedRealtime()
                    val pair = kotlinx.coroutines.coroutineScope {
                        val one = async { io.github.bozkow.vibevisualizer.engine.Images.loadAvatar(url, 96) }
                        val two = async { io.github.bozkow.vibevisualizer.engine.Images.loadAvatar(url, 96) }
                        one.await() to two.await()
                    }
                    android.util.Log.i("VV-avatar", "concurrent stills=" + (pair.first != null && pair.second != null) + " ms=" + (android.os.SystemClock.elapsedRealtime()-start))
                    val moving = io.github.bozkow.vibevisualizer.engine.Images.loadMoving(url, 96)
                    android.util.Log.i("VV-avatar", "animation=" + (moving != null))
                }
            }
            if (i.hasExtra("debugInfo")) android.util.Log.i("VV-dbg", Lyr.debugInfo())
            i.getStringExtra("canvasLocal")?.let { u ->
                if (u == "off") { CreditsPreview.stopCanvas(); io.github.bozkow.vibevisualizer.engine.CanvasVideo.clear(false) }
                else io.github.bozkow.vibevisualizer.engine.CanvasVideo.setLocal(android.net.Uri.parse(u))
            }
            if (i.hasExtra("canvasMove")) Handler(Looper.getMainLooper()).postDelayed({ CreditsPreview.moveCanvas() }, 1200)
            i.getStringExtra("pipAt")?.toDoubleOrNull()?.let { E.clockOverride = it; E.poke() }
            if (i.hasExtra("pip")) E.activity?.enterPictureInPictureMode(android.app.PictureInPictureParams.Builder()
                .setAspectRatio(android.util.Rational(16, 9)).build())
            i.getStringExtra("orientation")?.let { o -> E.activity?.requestedOrientation = when (o) {
                "landscape" -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                "portrait" -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                else -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            } }
            if (page != null) { if (page == "close") E.settingsPage = null else E.openSettings(page) }
            if (sheet != null) E.sheet = if (sheet == "close") null else sheet
        }
    }
}
