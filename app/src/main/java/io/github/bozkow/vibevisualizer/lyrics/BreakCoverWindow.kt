package io.github.bozkow.vibevisualizer.lyrics

/** Leave enough time for the bounded return animation before Focus pre-roll begins. */
internal fun breakCoverWindow(position: Double, lastVocalEnd: Double, nextVocalStart: Double, focus: Boolean): Boolean =
    nextVocalStart - lastVocalEnd >= COVER_BREAK && position >= lastVocalEnd && position < nextVocalStart - if (focus) .8 else 2.0
