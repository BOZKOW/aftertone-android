package io.github.bozkow.vibevisualizer

import android.util.Log
import io.github.bozkow.vibevisualizer.audio.Audio
import io.github.bozkow.vibevisualizer.audio.FileTap
import io.github.bozkow.vibevisualizer.core.Vibe
import io.github.bozkow.vibevisualizer.engine.E
import io.github.bozkow.vibevisualizer.media.Local
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Read-only numeric diagnostics. No audio output, playback commands, song names or file addresses. */
object LocalAudioProbe {
    fun run() = Vibe.scope.launch {
        val samples = FloatArray(2048)
        repeat(12) {
            FileTap.read(Local.positionMs(), samples)
            var sum = 0.0; var peak = 0f
            for (s in samples) { sum += s*s; peak = maxOf(peak,kotlin.math.abs(s)) }
            Log.i("VV-local-audio", "file=${E.src == "file"} playing=${Local.playing()} live=${Audio.realAudio} " +
                "positionMs=${Local.positionMs().toLong()} rate=${FileTap.sampleRate} written=${FileTap.ring.written} flushes=${FileTap.flushes} " +
                "rms=${kotlin.math.sqrt(sum/samples.size)} peak=$peak clippedBins=${Audio.data.count { it >= 254f }} " +
                "barMax=${Audio.vals.maxOrNull() ?: 0f} barMean=${Audio.vals.average()}")
            delay(250)
        }
    }
}
