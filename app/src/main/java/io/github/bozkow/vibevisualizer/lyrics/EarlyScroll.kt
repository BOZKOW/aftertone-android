package io.github.bozkow.vibevisualizer.lyrics

/** Previewing a future line must not evict the singer, even during its final fraction of a second. */
internal fun holdSingerDuringPreview(position: Double, nextStart: Double?, singerEnd: Double?): Boolean =
    nextStart != null && singerEnd != null && position < nextStart && position < singerEnd

/** Limit preview travel in viewport coordinates, including intermediate tween/glide frames. */
internal fun previewScrollFloor(scroll: Float, singerRowTop: Float, safeTop: Float): Float =
    maxOf(scroll, safeTop - singerRowTop)
