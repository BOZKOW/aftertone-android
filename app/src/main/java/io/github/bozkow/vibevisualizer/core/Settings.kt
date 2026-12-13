package io.github.bozkow.vibevisualizer.core

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.util.Locale

/* ================= settings (one store) =================
   The same settings, names and defaults as the web app (its DEF), so a settings backup copied from the web app can
   be pasted here and the other way round, plus a few that only make sense on a phone (the a… ones). */

val LANGS = listOf(
    "en" to "English", "cs" to "Czech", "sk" to "Slovak", "de" to "German", "es" to "Spanish", "fr" to "French",
    "it" to "Italian", "pt" to "Portuguese", "pl" to "Polish", "nl" to "Dutch", "sv" to "Swedish", "da" to "Danish",
    "no" to "Norwegian", "fi" to "Finnish", "hu" to "Hungarian", "ro" to "Romanian", "el" to "Greek", "tr" to "Turkish",
    "uk" to "Ukrainian", "ru" to "Russian", "ar" to "Arabic", "he" to "Hebrew", "hi" to "Hindi", "th" to "Thai",
    "vi" to "Vietnamese", "id" to "Indonesian", "tl" to "Filipino", "ja" to "Japanese", "ko" to "Korean",
    "zh-CN" to "Chinese (Simplified)", "zh-TW" to "Chinese (Traditional)",
)

private fun navLang(): String {
    val l = Locale.getDefault().toLanguageTag().lowercase()
    val m = LANGS.find { it.first.lowercase() == l } ?: LANGS.find { it.first.split('-')[0] == l.split('-')[0] }
    return m?.first ?: "en"
}

object Defaults {
    val S: Map<String, Any> = linkedMapOf(
        "lyricsEnabled" to false,
        "lspace" to true,
        "lstyle" to "focus",   // Aftertone Focus first; Bloom and Spring remain selectable.
        "xFocus" to true, "bgStyle" to "dynamic", "lfont" to "vv", "uiFont" to "vv", "lsimple" to false, "lminimal" to false,
        "lhover" to true, "lduet" to true, "lcredLast" to false, "lsmooth" to true, "learly" to false, "learlyMs" to 250,
        "lseekFade" to true, "lnotice" to true, "aRestCover" to true, "aPreload" to true, "aCoverLine" to true, "fpscap" to "60", "credPos" to "corner", "cvNoArt" to false, "cvShrink" to false, "cvSpicy" to true,
        "capDev" to "", "romMode" to "replace", "tr" to false, "trTo" to navLang(), "trSkip" to "", "theme" to "cover",
        "c1" to "#ff5a5f", "c2" to "#4f8cff", "auto" to true, "boost" to 100, "resp" to 0, "blur" to 0, "bars" to 72,
        "gap" to 28, "glow" to false, "barGlass" to false, "round" to true, "scale" to "1", "fps" to false, "bgblur" to 60, "bri" to 70,
        "sat" to 170, "bgspeed" to 100, "online" to true, "volume" to 100, "view" to "both",
        "lprov" to "spicy:1,spotify:1,lrclib:1,netease:1", "loff" to 0, "lsize" to 100, "lblur" to true,
        "winterMode" to "december", "winterReact" to true, "winterWhen" to "all", "winterAmount" to 100,
        "winterFrost" to true, "winterAlways" to false, "winterLyrics" to true,
        "canvasOn" to true, "cvCameraSoft" to true, "cvPlayerBlur" to "both", "low" to false, "anim" to "system", "lDesync" to "ask", "design" to "glass",
        "uiHide" to "idle", "xRefCred" to true, "xScrub" to true, "xSkeleton" to true, "xKeep" to true, "xBgPop" to true,
        "xRefSimple" to true, "ljoin" to false, "lbgBr" to false,   // (xRefSimple: Bloom is always refreshed since 0.52.0; ljoin: ljoinMode != "off", for backups)
        // Android only
        "aCap" to "phone",      // what the bars hear: phone (everything the phone plays), mic
        "aKeepOn" to true,      // keep the screen on while music plays
        "aPip" to true,         // picture-in-picture when you leave the app while music plays
        "aHaptics" to true,     // a light tick on taps and toggles
        "aSession" to true,     // the Spotify app on this phone for timing and controls (needs notification access)
        "aLock" to false,       // show over the lock screen
        "aAmbient" to false,    // ambient mode: untouched while music plays, the lyrics and the song alone on black
        "aAmbientSec" to "30",  // how long untouched before it dims
        "aAmbClock" to true,    //   what it shows, as an always-on display: the clock and date
        "aAmbBattery" to true,  //   the battery
        "aAmbCover" to true,    //   the cover
        "aAmbSong" to true,     //   the song's name
        "aAmbLyrics" to true,   //   the lyrics
        "aAmbBars" to true,    //   the bars
        "aAmbBg" to "black",    //   black, or the player dimmed (dim)
        "aAmbBright" to 10,     //   the screen at most this bright (%)
        "aAmbShift" to true,    //   drifts a little every minute (OLED burn-in)
        "aPipSize" to 100,      // the lyrics' size in picture-in-picture (%)
        "aSaverLow" to true,    // Low performance mode while the phone's Power saving is on
        "aOtherApps" to true,   // follow other music apps (YouTube Music, SoundCloud…) through their media sessions
        // the player screen
        "aHideSec" to "3",      //   seconds untouched before the controls hide
        "aLike" to true,        //   the heart beside a Spotify song
        "spRevive" to true,
        "aCalm" to false,
        "lmerge" to false,     // optional safe word timing borrowed from other enabled lyrics sources
        "lbetter" to false,     // lyrics: word timing over your order of sources (Spicy Lyrics Mobile's way); off: your order decides       // Motion sickness: less movement (lyrics fade from line to line, names end in "…", a still background)     // the Spotify app closed by Android mid-song: started again
        "aLyrCover" to true,    //   upright, the Lyrics screen: a small cover beside the song's name
        "aTitle" to "m",        //   the song name's size: s, m, l
        "aMarquee" to true,     //   long names scroll
        "aSeek" to "normal",    //   the seek bar: thin, normal, thick
        "aCoverR" to 22,        //   the cover's corners (dp)
        "aTopLine" to true,     // the line at the top: where it plays from and on
        "aYear" to true,        // the release year beside the artist
        "aMotionCover" to true, // Apple Music's animated covers, where an album has one
        "aMotionFirst" to false, // legacy backup key; Canvas and animated covers now play together where a cover shows
        "aBgHex" to "",         // the Color background: #RRGGBB, or empty for the cover's
        "ljoinPace" to false,   // Join split words: each syllable's letters at that syllable's own speed
        "ljoinMode" to "off",   // Join split words (Spicy Lyrics 6.5.0): off, full (all words), steady (steadily sung), held (held words); off by default again as in 6.5.10
        "aUpNext" to true,      // Up next: the next song at the lyrics' foot in a song's last 30 s (Spicy Lyrics 6.5.0)
        "lkeep30" to false,     // Keep lyrics longer: found lyrics kept 30 days instead of 7 (Spicy Lyrics Mobile 0.20)
        "lstatic" to "basic",   // Auto-scroll for lyrics without timing: off, basic (holds still through quiet parts; Spicy Lyrics Mobile 0.20)
        "xLiquid" to false,     // Liquid glass (Experiments): shared controls, cards and sheets refract their backdrop
        "cvLyrA" to 25,         // how much of the Canvas video shows behind the lyrics (%; 0: only its soft glow)
        "aPipTop" to false,     // the small window: the line being sung at the top
        "aBar1" to "where",     //   the four buttons under the controls (Settings always last): where, audio, bars,
        "aBar2" to "bars",      //   resync, timing, tr, rom, canvas, like, none
        "aBar3" to "timing",
        "aBar4" to "resync",
        "aBar5" to "again",     //   (a fifth since 0.46.0: look the lyrics up again; "rotate" turns the screen)
        "aWgSize" to "m",       // the home screen widget: lyrics size (s, m, l)
        "aWgSong" to true,      //   the song under the lyrics
        "aWgCtl" to true,       //   play / pause, previous, next
        "aWgBg" to "cover",     //   background: cover (blurred), black, clear
        "aHideStatus" to true, // hide the status bar (swipe down to see it)
        "aHideNav" to true,    // hide the navigation bar (swipe up to see it)
        "aTrSvc" to "google",   // the translation service: google, deepl, libre, openai (any OpenAI-compatible), gemini
        "aDesign" to "glass",   // the design: Glass only since 0.50.0 (kept so old backups still read)
    )
}

class Settings(ctx: Context) {
    private val sp: SharedPreferences = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
    // one state per setting: a screen that reads a setting is only redrawn when that one changes
    private val v = HashMap<String, MutableState<Any>>().also { m -> Defaults.S.forEach { (k, d) -> m[k] = mutableStateOf(d) } }
    private val main = Handler(Looper.getMainLooper())
    private val saveRun = Runnable { sp.edit().putString("S", toJson().toString()).apply() }
    /** No settings were saved yet when the app started: a new install (only then may your server's settings come in). */
    val fresh = !sp.contains("S")
    var onChange: ((String) -> Unit)? = null

    init {
        sp.getString("S", null)?.let { runCatching { val saved = JSONObject(it); fromJson(saved, emptySet(), notify = false); if (!saved.has("lyricsEnabled")) v.getValue("lyricsEnabled").value = true } }
        // once, for settings saved by 0.0.7 or older: 60 fps unless a frame rate was chosen (120 Hz heats the phone up),
        // and the bars in every view
        if (sp.getInt("mig", 0) < 1) {
            if (sp.contains("S")) { if (s("fpscap") == "0") v.getValue("fpscap").value = "60"; v.getValue("view").value = "both" }
            sp.edit().putString("S", toJson().toString()).putInt("mig", 1).apply()
        }
        // once (0.1.4): One UI is gone; whoever chose it gets Glass
        if (sp.getInt("mig", 0) < 2) {
            if (s("aDesign") == "oneui") v.getValue("aDesign").value = "glass"
            sp.edit().putString("S", toJson().toString()).putInt("mig", 2).apply()
        }
        // once (0.52.0): Background vocal pop-out is on by default, as in Spicy Lyrics 6.5.0 (it was off for everyone before)
        if (sp.getInt("mig", 0) < 3) {
            v.getValue("xBgPop").value = true
            sp.edit().putString("S", toJson().toString()).putInt("mig", 3).apply()
        }
        // Migration 4 once changed the control-region blur. That mode is retired; retain the migration marker.
        if (sp.getInt("mig", 0) < 4) {
            sp.edit().putString("S", toJson().toString()).putInt("mig", 4).apply()
        }
        if (sp.getInt("mig", 0) < 5) {
            // Defaults no longer contain the retired dancer keys; persist the filtered settings.
            sp.edit().putString("S", toJson().toString()).putInt("mig", 5).apply()
        }
        if (s("winterMode") == "always") v.getValue("winterMode").value = "december"
        if (s("aDesign") != "glass") v.getValue("aDesign").value = "glass"   // Glass only since 0.50.0 (saved settings or a backup may say "android")
        v.getValue("lstyle").value = style()   // from Simple lyrics mode and Focus mode as they are (older settings, a backup)
        // the Lyrics and Visualizer buttons are gone with their screens (0.38.0): the bars and Lyrics timing instead
        for (k in listOf("aBar1", "aBar2", "aBar3", "aBar4", "aBar5")) v.getValue(k).let { st -> when (st.value) { "lyrics" -> st.value = "bars"; "viz" -> st.value = "timing" } }
    }

    /** The lyrics' style as Simple lyrics mode and Focus mode make it (Focus wins when both were on). */
    private fun style() = if (b("xFocus")) "focus" else if (b("lsimple")) "simple" else "spicy"
    private var syncing = false

    operator fun get(k: String): Any = if (k == "cvCameraSoft" && (v["cvPlayerBlur"]?.value in setOf("cover", "both"))) true
        else visualizerSetting(k, v[k]?.value ?: Defaults.S.getValue(k))
    fun b(k: String): Boolean = get(k) as Boolean
    fun i(k: String): Int = (get(k) as Number).toInt()
    fun s(k: String): String = get(k) as String
    fun changed(k: String) = get(k) != Defaults.S[k]

    fun set(k: String, value: Any) {
        val d = Defaults.S[k] ?: return
        val x: Any = when { k == "lstyle" -> supportedLyricsStyle(value as? String, b("xFocus"), b("lsimple")); d is Int -> (value as Number).toInt(); else -> visualizerSetting(k, value) }
        if (k == "lstyle" && !syncing) {
            syncing = true
            set("xFocus", x == "focus"); set("lsimple", x == "simple")
            syncing = false
        }
        val st = v[k] ?: return
        if (st.value == x) return
        st.value = x
        persist()
        onChange?.invoke(k)
        // Settings → Lyrics → Lyrics style is Simple lyrics mode and Focus mode as one choice: kept in step both ways
        if (k == "ljoinMode") set("ljoin", x != "off")   // the old switch, for backups and the web app
        else if ((k == "lsimple" || k == "xFocus") && !syncing) { set("lstyle", style()) }
    }

    fun reset(k: String) = set(k, Defaults.S.getValue(k))
    var resetting = false; private set
    fun resetAll() {
        val changed = Defaults.S.keys.filter { get(it) != Defaults.S[it] }
        // Install the whole default snapshot first: dependent callbacks must never see a half-reset style.
        Defaults.S.forEach { (k, d) -> v.getValue(k).value = d }
        persist()
        resetting = true
        try { changed.forEach { onChange?.invoke(it) } } finally { resetting = false }
    }

    private fun persist() { main.removeCallbacks(saveRun); main.postDelayed(saveRun, 300) }
    /** Writes the settings now and waits for it (leaving the app, before an update replaces it): nothing changed in the
     *  last moments is lost when the process ends. */
    @android.annotation.SuppressLint("ApplySharedPref")   // on purpose: the process may end right after
    fun flush() { main.removeCallbacks(saveRun); sp.edit().putString("S", toJson().toString()).commit() }

    fun toJson(): JSONObject = JSONObject().also { o -> Defaults.S.keys.forEach { k -> o.put(k, get(k)) } }

    /** Takes every known setting of the right type (as the web app does); returns how many. */
    fun fromJson(o: JSONObject, skip: Set<String>, notify: Boolean = true): Int {
        var n = 0
        for ((k, d) in Defaults.S) {
            if (k in skip || !o.has(k)) continue
            val x = o.opt(k)
            val ok: Any? = when (d) {
                is Boolean -> x as? Boolean
                is Int -> (x as? Number)?.toInt()
                is String -> x as? String
                else -> null
            }
            if (ok != null) { if (notify) set(k, ok) else v[k]?.value = visualizerSetting(k, ok); n++ }
        }
        if (listOf("lstyle", "xFocus", "lsimple").any { it !in skip && o.has(it) }) {
            val explicit = if ("lstyle" !in skip && o.has("lstyle")) o.optString("lstyle") else null
            val chosen = supportedLyricsStyle(explicit, if (o.has("xFocus")) b("xFocus") else false, if (o.has("lsimple")) b("lsimple") else true)
            if (notify) set("lstyle", chosen) else {
                v.getValue("lstyle").value = chosen
                v.getValue("xFocus").value = chosen == "focus"
                v.getValue("lsimple").value = chosen == "simple"
            }
        }
        // the old "Use system font" checkbox
        if (o.optBoolean("sysFont", false) && !o.has("lfont")) { if (notify) set("lfont", "system") else v["lfont"]?.value = "system" }
        // the Join split words switch before 0.52.0 (saved settings, a backup): on was the steadily sung words' join
        if (o.has("ljoin") && !o.has("ljoinMode")) { val m = if (o.optBoolean("ljoin")) "steady" else "off"; if (notify) set("ljoinMode", m) else v["ljoinMode"]?.value = m }
        return n
    }
}

/** Things that aren't settings: your server, the Spotify Client ID, the Canvas endpoint, the Spotify login. */
class Config(ctx: Context) {
    private val sp = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val sec = ctx.getSharedPreferences("secrets", Context.MODE_PRIVATE)
    // the translation services' addresses, keys and models: kept on this phone, out of backups (and not wiped with the
    // Spotify login, which clears "secrets")
    private val tk = ctx.getSharedPreferences("trkeys", Context.MODE_PRIVATE)
    var trVer by mutableStateOf(0); private set
    fun trKey(name: String): String = tk.getString(name, "") ?: ""
    fun saveTrKey(name: String, v: String) { tk.edit().putString(name, v.trim()).apply(); trVer++ }

    var server by mutableStateOf(sp.getString("server", "") ?: "")
    /** Without a server (chosen in the setup guide or Settings → Server & connection): the address, if one was saved, is
     *  left alone and not used; everything that can runs on the phone. */
    var local by mutableStateOf(sp.getBoolean("local", false))
        private set
    var spotId by mutableStateOf(sp.getString("spotId", "") ?: "")
        private set
    var canvasUrl by mutableStateOf(sp.getString("canvasUrl", null)?.takeUnless { it == "/api/canvas?id={id}" } ?: "")
        private set
    var setupDone by mutableStateOf(sp.getBoolean("setup", false))
        private set

    // the Spotify login (PKCE): access token, refresh token, when it runs out, what it may do
    var spAccess by mutableStateOf(sec.getString("access", "") ?: "")
        private set
    var spRefresh: String = sec.getString("refresh", "") ?: ""
        private set
    var spExp: Long = sec.getLong("exp", 0)
        private set
    var spScope: String = sec.getString("scope", "") ?: ""
        private set

    fun saveServer(u: String) { server = normServer(u); sp.edit().putString("server", server).apply() }
    fun saveLocal(v: Boolean) { local = v; sp.edit().putBoolean("local", v).apply() }
    fun saveSpotId(id: String) { spotId = id.trim(); sp.edit().putString("spotId", spotId).apply() }
    fun saveCanvasUrl(u: String) { canvasUrl = u; sp.edit().putString("canvasUrl", u).apply() }
    fun saveSetup(done: Boolean) { setupDone = done; sp.edit().putBoolean("setup", done).apply() }

    fun setSpotify(access: String, refresh: String?, expiresIn: Long, scope: String?) {
        spAccess = access
        if (!refresh.isNullOrEmpty()) spRefresh = refresh
        spExp = System.currentTimeMillis() + expiresIn * 1000 - 30000
        if (!scope.isNullOrEmpty()) spScope = scope
        sec.edit().putString("access", spAccess).putString("refresh", spRefresh).putLong("exp", spExp).putString("scope", spScope).apply()
    }

    /** A login kept on your server by the old app or the web app on this phone: only its refresh token is needed. */
    fun adoptSpotify(refresh: String, scope: String) {
        spRefresh = refresh; spScope = scope; spExp = 0; spAccess = "pending"
        sec.edit().putString("access", spAccess).putString("refresh", spRefresh).putLong("exp", 0).putString("scope", spScope).apply()
    }

    fun clearSpotify() {
        spAccess = ""; spRefresh = ""; spExp = 0; spScope = ""
        sec.edit().clear().apply()
    }

    fun forgetAll() {
        sp.edit().clear().apply(); sec.edit().clear().apply(); tk.edit().clear().apply()
        server = ""; local = false; spotId = ""; canvasUrl = ""; setupDone = false; clearSpotify()
    }

    companion object {
        fun normServer(u: String): String {
            var s = u.trim()
            if (s.isEmpty()) return ""
            if (!s.startsWith("http://", true) && !s.startsWith("https://", true)) s = "https://$s"
            // only the address: a pasted link to a page on the server (…/index.html, …/#settings) still means the server
            return Regex("^(https?://[^/?#\\s]+)", RegexOption.IGNORE_CASE).find(s)?.groupValues?.get(1)?.lowercase() ?: s.trimEnd('/')
        }
    }
}
