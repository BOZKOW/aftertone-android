package io.github.bozkow.vibevisualizer.ui

import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.staticCompositionLocalOf

/** Layout bounds only, never the current audio amplitudes: the blur edge must not bounce with the bars. */
internal class LyricsBleedBoundary {
    val bars = mutableStateMapOf<Any, Float>()
    val bottom get() = bars.values.minOrNull()
}
internal val LocalLyricsBleedBoundary = staticCompositionLocalOf<LyricsBleedBoundary?> { null }
internal fun visualizerMaximumTop(top: Float, height: Float): Float = top + height * .11f
internal fun lyricBleedBelow(areaBottom: Float, available: Float, limit: Float?): Int =
    if (limit == null) 0 else (limit - areaBottom).coerceIn(0f, available.coerceAtLeast(0f)).toInt()
