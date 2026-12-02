package io.github.bozkow.vibevisualizer.engine

import java.net.URLEncoder

/** Deliberately typed/limited diagnostics. Never accept a full preferences dump, lookup log, crash log or server config. */
object ProblemReport {
    const val ISSUES = "https://github.com/BOZKOW/vibe-visualizer-android/issues"
    data class Details(val version: String, val device: String, val android: String, val orientation: String,
        val glass: String, val fps: String, val low: Boolean, val background: String,
        val canvasBlur: Boolean, val controlsBackdrop: String, val blurAmount: Int,
        val song: String = "", val artist: String = "", val musicApp: String = "", val source: String = "none",
        val provider: String = "none", val playing: Boolean = false, val remote: Boolean = false,
        val online: Boolean = true, val serviceReachable: Boolean = false,
        val settings: Map<String, String> = emptyMap())

    fun body(description: String, details: Details?): String = buildString {
        append("## Problem\n\n").append(description.trim()).append("\n")
        if (details != null) {
            append("\n## Technical details\n\n")
            fun line(value: String) = value.replace(Regex("[\\r\\n\\t]"), " ").take(180)
            append("- Current song: ${line(details.song).ifBlank { "none" }}\n- Artist: ${line(details.artist).ifBlank { "unknown" }}\n")
            append("- Music app: ${line(details.musicApp).ifBlank { "none" }}\n- Playback source: ${details.source.takeIf { it in setOf("none","media","spotify","file") } ?: "other"}\n")
            append("- Playing: ${details.playing} · remote: ${details.remote}\n- Lyrics provider: ${line(details.provider)}\n")
            append("- Internet: ${details.online} · shared service reachable: ${details.serviceReachable}\n")
            append("- App: ${details.version}\n- Device: ${details.device}\n- Android: ${details.android}\n")
            append("- Orientation: ${details.orientation}\n- Glass: ${details.glass}\n- Frame cap: ${details.fps.takeIf { it.matches(Regex("[0-9]{1,3}")) } ?: "unknown"}\n")
            append("- Low performance mode: ${details.low}\n- Background: ${details.background.takeIf { it in setOf("dynamic", "cover", "artist", "color", "none") } ?: "other"}\n")
            append("- Canvas blur: ${details.canvasBlur}\n- Behind controls: ${details.controlsBackdrop.takeIf { it in setOf("none", "dark", "blur", "both", "automatic") } ?: "other"}\n- Blur amount: ${details.blurAmount}%\n")
            val boolKeys = setOf("auto","xLiquid","canvasOn","cvNoArt","cvShrink","cvSpicy","cvCameraSoft","aMotionCover","aRestCover","tr","lmerge","aSession","spRevive","winterLyrics","winterFrost")
            val numberKeys = setOf("boost","resp","bars","bri","sat","bgblur","cvLyrA","loff","lsize","winterAmount")
            val enumKeys = mapOf("aCap" to setOf("phone","mic","off"), "lstyle" to setOf("focus","spicy","simple"), "romMode" to setOf("off","below","replace"), "winterMode" to setOf("off","always","december"), "view" to setOf("both","lyrics"))
            val safe = details.settings.filter { (k,v) -> when { k in boolKeys -> v in setOf("true","false"); k in numberKeys -> v.matches(Regex("-?[0-9]{1,6}")); else -> v in enumKeys[k].orEmpty() } }
            if (safe.isNotEmpty()) { append("\n### Relevant settings\n\n");safe.toSortedMap().forEach { (k,v)->append("- $k: $v\n") } }
        }
    }

    private fun encode(value: String) = URLEncoder.encode(value, "UTF-8")
    fun blankUrl(title: String) = "$ISSUES/new?title=${encode(title.trim())}"
    /** Keep large/Unicode reports out of oversized query strings: the UI offers copy-and-paste instead. */
    fun draftUrl(title: String, report: String): String? =
        (blankUrl(title) + "&body=" + encode(report)).takeIf { it.length <= 7500 }
}
