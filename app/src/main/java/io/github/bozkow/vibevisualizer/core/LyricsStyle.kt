package io.github.bozkow.vibevisualizer.core

/** Bloom replaces retired Spring selections; legacy Focus settings remain Focus. */
internal fun supportedLyricsStyle(style: String?, legacyFocus: Boolean): String = when (style) {
    "focus" -> "focus"
    "simple", "spicy" -> "simple"
    else -> if (legacyFocus) "focus" else "simple"
}
