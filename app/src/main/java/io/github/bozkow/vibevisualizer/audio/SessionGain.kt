package io.github.bozkow.vibevisualizer.audio

import kotlin.math.*
import org.json.JSONArray
import org.json.JSONObject

/** Persisted distribution of positive band levels, not audio samples or track metadata. */
internal data class GainSnapshot(val reference: Float, val weights: List<Double>)
internal data class LearnedRange(val low: Float, val high: Float)

/** A bounded listening-history reference: quiet passages and isolated peaks do not drive fast AGC. */
internal class SessionGain(snapshot: GainSnapshot? = null) {
    private val cold = AutoGain()
    private val weights = DoubleArray(BINS)
    private var weight = 0.0
    private var sinceRange = 0.0
    private var range: LearnedRange? = null
    private var anchor = Float.NaN
    private var overloadedMs = 0.0

    init {
        if (snapshot != null && valid(snapshot)) {
            snapshot.weights.forEachIndexed { i,w -> weights[i]=w }
            weight=weights.sum()
            if (weight > 0) { anchor=snapshot.reference; cold.restoreLevel(anchor) }
            updateRange()
        }
    }

    fun gain(raw: FloatArray, n: Int, dt: Double): Float {
        val fallback = cold.gain(raw,n,dt)
        val level = cold.inputLevel
        val elapsed = dt.takeIf { it.isFinite() }?.coerceIn(0.0,100.0) ?: 0.0
        if (level.isFinite() && level >= MIN && elapsed > 0) {
            val bin = (ln((level.coerceAtMost(MAX)/MIN).toDouble()) / LOG_SPAN * BINS).toInt().coerceIn(0,BINS-1)
            weights[bin]+=elapsed; weight+=elapsed; sinceRange+=elapsed
            // Bound history at 30 minutes of sound; retain its distribution when reducing weight.
            if (weight > WINDOW_MS) { for(i in weights.indices) weights[i]*=.5; weight*=.5 }
            if (sinceRange >= 1000 || range == null && weight >= WARM_MS) { updateRange(); sinceRange=0.0 }
        }
        val learned=range
        if (weight < WARM_MS || learned == null) return fallback
        if (!anchor.isFinite()) anchor=cold.level
        // The upper reference leaves quiet passages quiet; the lower reference bounds the span.
        val reference=learned.low + (learned.high-learned.low)*.9f
        fun gainAt(value: Float) = min(AutoGain.MAX,1.25f*sqrt(AutoGain.TARGET/max(value,AutoGain.TARGET/(AutoGain.MAX*AutoGain.MAX))))
        if (!level.isFinite() || level < MIN) { overloadedMs=0.0; return gainAt(anchor) }
        overloadedMs = if (level*gainAt(anchor)>1.35f) overloadedMs+elapsed else 0.0
        // Recover headroom only for a newly learned, much louder range. Ordinary loud
        // sections within the established range keep the slow reference and their impact.
        val tau = if (overloadedMs>450 && reference>anchor*2) 900.0 else 30_000.0
        anchor += (reference-anchor)*(1-exp(-elapsed/tau)).toFloat()
        return gainAt(anchor)
    }

    private fun updateRange() {
        if (weight < WARM_MS) return
        fun quantile(fraction: Double): Float {
            var sum=0.0
            for(i in weights.indices) {
                sum+=weights[i]
                if(sum >= weight*fraction) return (MIN*exp((i+.5)/BINS*LOG_SPAN)).toFloat()
            }
            return MAX
        }
        range=LearnedRange(quantile(.05),quantile(.95))
    }

    fun learnedRange(): LearnedRange? = range
    fun snapshot() = GainSnapshot(if(weight >= WARM_MS && anchor.isFinite()) anchor else cold.level,weights.toList())

    companion object {
        const val BINS=64
        const val MIN=.004f
        const val MAX=8f
        const val WARM_MS=5000.0
        const val WINDOW_MS=1_800_000.0
        private val LOG_SPAN=ln((MAX/MIN).toDouble())
        fun valid(s: GainSnapshot) = s.reference.isFinite() && s.reference in MIN..MAX &&
            s.weights.size==BINS && s.weights.all { it.isFinite() && it >= 0 && it <= WINDOW_MS } && s.weights.sum() <= WINDOW_MS+100
    }
}

/** Versioned numeric-only calibration; malformed profiles are discarded independently. */
internal object GainMemoryCodec {
    val inputs=setOf("phone","file","mic")
    fun encode(profiles: Map<String,List<GainSnapshot>>): String {
        val content=JSONObject()
        profiles.filterKeys { it in inputs }.forEach { (key,bands) ->
            content.put(key,JSONArray().also { arr -> bands.forEach { band ->
                arr.put(JSONObject().put("reference",band.reference).put("weights",JSONArray(band.weights)))
            } })
        }
        return JSONObject().put("version",1).put("profiles",content).toString()
    }
    fun decode(text: String?): Map<String,List<GainSnapshot>> {
        if(text==null || text.length>128_000) return emptyMap()
        return runCatching {
            val root=JSONObject(text)
            if(root.optInt("version")!=1) return emptyMap()
            val profiles=root.optJSONObject("profiles") ?: return emptyMap()
            inputs.mapNotNull { key -> runCatching {
                val bands=profiles.optJSONArray(key) ?: return@runCatching null
                if(bands.length()!=3) return@runCatching null
                val decoded=(0..2).map { i ->
                    val entry=bands.getJSONObject(i); val values=entry.getJSONArray("weights")
                    require(values.length()==SessionGain.BINS)
                    GainSnapshot(entry.getDouble("reference").toFloat(),(0 until values.length()).map(values::getDouble)).also { require(SessionGain.valid(it)) }
                }
                key to decoded
            }.getOrNull() }.toMap()
        }.getOrDefault(emptyMap())
    }
}
