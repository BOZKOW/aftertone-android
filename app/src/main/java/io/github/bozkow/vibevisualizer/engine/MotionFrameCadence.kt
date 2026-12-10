package io.github.bozkow.vibevisualizer.engine

/** Artwork follows its decoded frame rate within the user's performance limit. Palette analysis stays at 5Hz. */
internal fun motionFrameIntervalMs(frameRate: Float, performanceCap: Int, active: Boolean): Double {
    if (!active) return 200.0
    val rate = frameRate.takeIf { it.isFinite() && it > 0 } ?: 30f
    val limited = minOf(rate,(performanceCap.takeIf { it in 1..120 } ?: 60).toFloat())
    return 1000.0/limited
}
