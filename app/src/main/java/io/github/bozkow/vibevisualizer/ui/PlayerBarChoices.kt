package io.github.bozkow.vibevisualizer.ui

internal val LYRICS_BAR_ACTIONS = setOf("resync", "timing", "tr", "rom", "addlyr", "again")
private val PLAYER_BAR_ACTIONS = setOf("where", "audio", "bars", "canvas", "like", "songs", "rotate", "none")

/** Resolve display-only replacements; saved lyric shortcuts come back when lyrics are enabled. */
internal fun playerBarChoices(saved: List<String>, lyricsEnabled: Boolean): List<String> {
    val choices = saved.map { when (it) { "lyrics" -> "bars"; "viz" -> "timing"; else -> it } }
    if (lyricsEnabled) return choices
    val used = choices.filter { it in PLAYER_BAR_ACTIONS && it != "none" }.toMutableSet()
    return choices.map { choice ->
        if (choice in PLAYER_BAR_ACTIONS) choice else {
            val replacement = listOf("audio", "canvas", "rotate", "songs", "where", "bars", "like").first {
                it !in used && !(it == "audio" && "where" in used) && !(it == "where" && "audio" in used)
            }
            used.add(replacement)
            replacement
        }
    }
}
