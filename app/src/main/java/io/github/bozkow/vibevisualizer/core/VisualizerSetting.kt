package io.github.bozkow.vibevisualizer.core

/** Old backups may contain retired off choices; keep visualization available for local playback. */
internal fun visualizerSetting(key: String, value: Any): Any = when {
    key == "view" -> "both"
    key == "aAmbBars" -> true
    key == "aCap" && value == "off" -> "phone"
    else -> value
}
