package io.github.bozkow.vibevisualizer.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.Visualizer
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import io.github.bozkow.vibevisualizer.core.now
import io.github.bozkow.vibevisualizer.core.S
import io.github.bozkow.vibevisualizer.media.Outputs
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A ring of mono samples written by one thread and read by the frame loop. */
class Ring(bits: Int = 17) {
    private val cap = 1 shl bits; private val mask = cap - 1
    private val buf = FloatArray(cap)
    @Volatile var written = 0L      // frames written in total
        private set

    fun write(x: Float) { buf[(written and mask.toLong()).toInt()] = x; written++ }
    fun clear() { written = 0L; buf.fill(0f) }

    /** The n samples that end at frame [end] (clamped to what's kept). */
    fun read(end: Long, out: FloatArray) {
        val n = out.size; val w = written
        val e = end.coerceIn(min(w, n.toLong()), w)
        val oldest = max(0L, w - cap + 1)
        for (i in 0 until n) { val f = e - n + i; out[i] = if (f < oldest || f < 0) 0f else buf[(f and mask.toLong()).toInt()] }
    }
}

/** Your own files: ExoPlayer hands every decoded sample to this tap (no permission needed). The tap runs ahead of
 *  what you hear by the audio buffer, so the samples are found by the playback position, not taken as they come. */
@OptIn(UnstableApi::class)
object FileTap : TeeAudioProcessor.AudioBufferSink {
    val ring = Ring()
    @Volatile var sampleRate = 48000
        private set
    @Volatile var flushes = 0
        private set
    private val timeline = LocalAudioTimeline()
    private var channels = 2; private var encoding = C.ENCODING_PCM_16BIT

    override fun flush(sampleRateHz: Int, channelCount: Int, enc: Int) {
        sampleRate = sampleRateHz; channels = max(1, channelCount); encoding = enc
        timeline.flushed(ring.written, sampleRateHz); flushes++
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        val b = buffer.duplicate().order(ByteOrder.nativeOrder())
        val ch = channels
        when (encoding) {
            C.ENCODING_PCM_16BIT -> while (b.remaining() >= 2 * ch) { var s = 0f; repeat(ch) { s += b.short / 32768f }; ring.write(s / ch) }
            C.ENCODING_PCM_FLOAT -> while (b.remaining() >= 4 * ch) { var s = 0f; repeat(ch) { s += b.float }; ring.write(s / ch) }
            C.ENCODING_PCM_24BIT -> while (b.remaining() >= 3 * ch) { var s = 0f; repeat(ch) { val v = (b.get().toInt() and 0xff) or ((b.get().toInt() and 0xff) shl 8) or (b.get().toInt() shl 16); s += v / 8388608f }; ring.write(s / ch) }
            C.ENCODING_PCM_32BIT -> while (b.remaining() >= 4 * ch) { var s = 0f; repeat(ch) { s += b.int / 2147483648f }; ring.write(s / ch) }
            else -> b.position(b.limit())
        }
    }

    fun positionChanged(posMs: Double) { timeline.positionChanged(posMs) }
    /** Gapless items keep their samples in the same ring, rebased to the next item’s zero. */
    fun nextItem(oldDurMs: Double) { timeline.nextItem(oldDurMs) }
    fun read(posMs: Double, out: FloatArray) = ring.read(timeline.frameAt(posMs), out)

}

/** Everything the phone plays (the Spotify app too), through Android's Visualizer on the output mix. It turns the
 *  spectrum into the same 1024 bins the bars use; only the spectrum is read, nothing is recorded. (From the old app.) */
class PhoneSound : Visualizer.OnDataCaptureListener {
    private var vis: Visualizer? = null
    private val out = FloatArray(1024)
    private var smooth = FloatArray(0)
    private var captureAt = 0.0
    private var levelAt = Double.NEGATIVE_INFINITY
    @Volatile private var captureGain = 1f
    @Volatile private var volumeDb: Float? = null
    @Volatile private var rawPeak = 0f
    @Volatile private var outputType: Int? = null

    private fun volumeGain(t: Double): Float {
        if (!S.b("auto")) {
            captureGain=1f; volumeDb=null; outputType=null; levelAt=Double.NEGATIVE_INFINITY
            return 1f
        }
        if (t-levelAt >= 250.0) {
            val level = Outputs.captureLevel()
            outputType=level?.deviceType; volumeDb=level?.attenuationDb
            captureGain=speakerCaptureGain(level?.deviceType,level?.attenuationDb,level?.muted ?: false)
            levelAt=t
        }
        return captureGain
    }

    fun captureInfo(): String = "phone capture: running=$running · output type=${outputType ?: "unknown"} · raw FFT peak=$rawPeak · speaker compensation=$captureGain × · volume curve=${volumeDb ?: "unavailable"} dB"

    @Volatile var seq = 0; private set
    @Volatile var heardAt = 0.0; private set     // last time there was any sound
    var error: String? = null; private set
    val running get() = vis != null

    @Synchronized fun start(): Boolean {
        if (vis != null) return true
        error = null
        return try {
            vis = Visualizer(0).apply {
                enabled = false
                captureSize = min(1024, Visualizer.getCaptureSizeRange()[1])
                scalingMode = Visualizer.SCALING_MODE_AS_PLAYED   // preserve passage loudness; AutoGain provides bounded sensitivity
                setDataCaptureListener(this@PhoneSound, Visualizer.getMaxCaptureRate(), false, true)
                enabled = true
            }
            true
        } catch (t: Throwable) { error = t.javaClass.simpleName + (t.message?.let { ": $it" } ?: ""); stop(); false }
    }

    @Synchronized fun stop() {
        vis?.let { runCatching { it.enabled = false }; runCatching { it.release() } }
        vis = null
        out.fill(0f); smooth.fill(0f); heardAt = 0.0; captureAt = 0.0
        levelAt=Double.NEGATIVE_INFINITY; captureGain=1f; volumeDb=null; rawPeak=0f; outputType=null
    }

    override fun onWaveFormDataCapture(v: Visualizer?, wave: ByteArray?, rate: Int) {}

    override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, samplingRateMilliHz: Int) {
        // fft: [Re0, Re(n/2), Re1, Im1, Re2, Im2, ...], n/2 bins over 0 .. rate/2
        val f = fft ?: return
        val n = f.size / 2; if (n < 2) return
        val half = samplingRateMilliHz / 2000f
        synchronized(this) {
            if (smooth.size != n) smooth = FloatArray(n)
            val captured = now()
            // Output routes/drivers deliver FFT callbacks at different rates. Keep the same
            // response time rather than making headphones with slower callbacks feel delayed.
            val keep = if (captureAt == 0.0) 0f else captureSmoothing(captured-captureAt)
            captureAt = captured
            val gain=volumeGain(captured)
            var peak=0f
            var any = false
            for (k in 0 until n) {
                val m = if (k == 0) abs(f[0].toFloat()) else hypot(f[2 * k].toFloat(), f[2 * k + 1].toFloat())
                smooth[k] = smooth[k] * keep + m * (1f-keep)
                if (m > peak) peak=m
                if (m > 1.5f) any = true
            }
            for (i in 0 until 1024) {
                val x = (i * 24000f / 1024) / half * n; val j = x.toInt()
                val m = if (j >= n - 1) 0f else smooth[j] + (smooth[j + 1] - smooth[j]) * (x - j)
                out[i] = capturedFrequencyLevel(m,gain)
            }
            rawPeak=peak
            if (any && gain > 0f) heardAt = now()
            seq++
        }
    }

    @Synchronized fun copy(dst: FloatArray) = System.arraycopy(out, 0, dst, 0, 1024)
}

/** The microphone: the room's sound (a speaker playing nearby). */
class Mic {
    val ring = Ring(15)
    @Volatile private var rec: AudioRecord? = null
    private var th: Thread? = null
    val sampleRate = 48000
    var error: String? = null; private set
    val running get() = rec != null

    fun permitted(ctx: Context) = ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun start(ctx: Context): Boolean {
        if (rec != null) return true
        if (!permitted(ctx)) { error = "no microphone permission"; return false }
        return try {
            val min = AudioRecord.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT)
            val r = AudioRecord(MediaRecorder.AudioSource.UNPROCESSED, sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT, max(min, 8192))
            if (r.state != AudioRecord.STATE_INITIALIZED) { r.release(); throw IllegalStateException("microphone busy") }
            r.startRecording(); rec = r
            th = Thread({
                val b = FloatArray(1024)
                while (rec === r) { val n = r.read(b, 0, b.size, AudioRecord.READ_BLOCKING); if (n > 0) for (i in 0 until n) ring.write(b[i]) else if (n < 0) break }
            }, "vv-mic").apply { isDaemon = true; start() }
            true
        } catch (t: Throwable) { error = t.message ?: t.javaClass.simpleName; stop(); false }
    }

    fun stop() { val r = rec; rec = null; r?.let { runCatching { it.stop() }; runCatching { it.release() } }; th = null }
}
