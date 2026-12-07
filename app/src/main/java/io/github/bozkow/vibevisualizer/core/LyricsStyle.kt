package io.github.bozkow.vibevisualizer.core

/** Keep modern selections authoritative while accepting older boolean-style backups. */
internal fun supportedLyricsStyle(style: String?, legacyFocus: Boolean, legacySimple: Boolean = true): String = when (style) {
    "focus", "simple", "spicy" -> style
    else -> if (legacyFocus) "focus" else if (legacySimple) "simple" else "spicy"
}

/** Focus always pins attribution; switching away restores the saved placement. */
internal fun effectiveCreditPosition(focus: Boolean, saved: String): String =
    if (focus || saved != "lyrics") "corner" else "lyrics"
