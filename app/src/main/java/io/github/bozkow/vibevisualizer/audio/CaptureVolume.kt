package io.github.bozkow.vibevisualizer.audio

import android.media.AudioDeviceInfo
import kotlin.math.log10
import kotlin.math.pow

internal fun isBuiltinSpeakerOutput(type: Int?): Boolean =
    type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER || type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE

/** Undo a bounded amount of known speaker-mixer attenuation, never normalize individual beats.
 * Unknown routes/curves remain unchanged. The cap limits amplification of 8-bit FFT quantization. */
internal fun speakerCaptureGain(type: Int?, attenuationDb: Float?, muted: Boolean): Float {
    if (!isBuiltinSpeakerOutput(type)) return 1f
    if (muted) return 0f
    if (attenuationDb == null || !attenuationDb.isFinite()) return 1f
    return 10f.pow((-attenuationDb).coerceIn(0f,18f)/20f)
}

/** Apply compensation before logarithmic compression so passage dynamics remain intact. */
internal fun capturedFrequencyLevel(magnitude: Float, gain: Float): Float {
    val db=20f*log10((magnitude.coerceAtLeast(0f)*gain).coerceAtLeast(1e-3f)/128f)
    return ((db+48f)/48f*255f).coerceIn(0f,255f)
}
