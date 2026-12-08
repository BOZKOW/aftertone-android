package io.github.bozkow.vibevisualizer.lyrics

/** Previewing a future line must not evict the singer, even during its final fraction of a second. */
internal fun holdSingerDuringPreview(position: Double, nextStart: Double?, singerEnd: Double?): Boolean =
    nextStart != null && singerEnd != null && position < nextStart && position < singerEnd
