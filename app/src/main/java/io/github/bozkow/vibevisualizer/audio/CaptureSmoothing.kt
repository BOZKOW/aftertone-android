package io.github.bozkow.vibevisualizer.audio

/** Same time-domain response regardless of the output driver's FFT callback frequency. */
internal fun captureSmoothing(elapsedMs: Double): Float =
    kotlin.math.exp(-elapsedMs.coerceIn(0.0,250.0)/19.05).toFloat()
