package io.github.bozkow.vibevisualizer.audio

/** Decoded PCM follows playback events, never the first visualizer frame or when the UI resumes. */
internal class LocalAudioTimeline {
    @Volatile private var basePositionMs = 0.0
    @Volatile private var baseFrame = 0L
    @Volatile private var rate = 48000
    fun positionChanged(positionMs: Double) { basePositionMs = positionMs.coerceAtLeast(0.0) }
    fun flushed(written: Long, sampleRate: Int) { baseFrame = written; rate = sampleRate }
    fun nextItem(oldDurationMs: Double) {
        baseFrame += ((oldDurationMs - basePositionMs) * rate / 1000).toLong()
        basePositionMs = 0.0
    }
    fun frameAt(positionMs: Double): Long = baseFrame + ((positionMs - basePositionMs) * rate / 1000).toLong()
}
