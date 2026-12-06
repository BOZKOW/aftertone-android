package io.github.bozkow.vibevisualizer.ui

import kotlin.math.sin

/** Positive wrapping with a padded horizontal boundary: a visible flake never jumps across the viewport. */
internal fun snowX(seed: Float, drift: Double, phase: Float, width: Float, padding: Float): Float {
    val span = width + padding * 2
    val x = seed.toDouble() * span + drift + sin(drift * .001 + phase * 6.283185) * padding * .35
    return (((x + padding) % span + span) % span - padding).toFloat()
}
