package io.github.bozkow.vibevisualizer.lyrics

import org.json.JSONObject

/** Immutable verified upstream-fetch provenance. Never replace this when a cached value is copied or saved.
 * Only the agreed v1 response headers establish this; receipt/cache-save time never does. */
data class LyricsProvenance(val fetchedAtMs: Long, val expiresAtMs: Long, val generation: Long) {
    fun valid(now: Long, generation: Long, days: Int): Boolean =
        this.generation == generation && fetchedAtMs > 0 && expiresAtMs > fetchedAtMs &&
            expiresAtMs <= fetchedAtMs + MAX_AGE && now >= fetchedAtMs &&
            now < minOf(expiresAtMs, fetchedAtMs + days.coerceIn(1, 30) * DAY)
    fun json() = JSONObject().put("basis", "upstream-v1").put("fetched", fetchedAtMs).put("expires", expiresAtMs).put("generation", generation)
    companion object {
        const val DAY = 86_400_000L
        const val MAX_AGE = 30 * DAY
        fun read(o: JSONObject?) = o?.takeIf { it.optString("basis") == "upstream-v1" }?.let {
            LyricsProvenance(it.optLong("fetched"), it.optLong("expires"), it.optLong("generation", -1))
        }
        fun upstream(version: String?, fetched: String?, expires: String?, now: Long, generation: Long, days: Int): LyricsProvenance? {
            if (version != "1") return null
            val f = fetched?.toLongOrNull() ?: return null
            val e = expires?.toLongOrNull() ?: return null
            if (f <= 0 || f > now || e <= f || e-f > MAX_AGE || now >= e) return null
            return LyricsProvenance(f,minOf(e,f + days.coerceIn(1,30)*DAY),generation).takeIf { it.valid(now,generation,days) }
        }
        fun combine(inputs: List<LyricsProvenance>): LyricsProvenance? = inputs.takeIf { it.isNotEmpty() }?.let {
            LyricsProvenance(it.minOf { p -> p.fetchedAtMs }, it.minOf { p -> p.expiresAtMs },
                it.map { p -> p.generation }.distinct().singleOrNull() ?: -1)
        }
    }
}

/** Wall-clock rollback invalidates older generations. Monotonic time prevents a live clock freeze
 * or backwards adjustment from extending a lease; persisted high-water time protects process restarts. */
class RetentionClock(private var highWater: Long, generation: Long = 0, persistedElapsed: Long? = null) {
    var generation = generation; private set
    private var lastWall = highWater
    private var lastElapsed: Long? = persistedElapsed
    @Synchronized fun now(wall: Long, elapsed: Long): Long {
        if (wall < lastWall) generation++
        val step = lastElapsed?.let { (elapsed-it).coerceAtLeast(0) } ?: 0
        highWater = maxOf(highWater + step, wall)
        lastWall = wall; lastElapsed = elapsed
        return highWater
    }
}

fun LyricsResult.spicyDerived(): Boolean = provenance != null || prov == "spicy" ||
    credit?.hasSpicySource() == true || label.contains("Spicy Lyrics", true) ||
    credit?.via?.contains("Spicy Lyrics", true) == true

fun LyricsResult.retained(now: Long, generation: Long, days: Int): Boolean =
    !spicyDerived() || provenance?.valid(now, generation, days) == true

/** All access paths (including lookahead/containsKey) validate; writes cannot refresh provenance. */
class RetainedLyricsMap(private val valid: (LyricsResult) -> Boolean) : LinkedHashMap<String, LyricsResult>() {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, LyricsResult>?): Boolean = size > 128
    override fun get(key: String): LyricsResult? = super.get(key)?.let { if (valid(it)) it else { remove(key); null } }
    override fun containsKey(key: String) = get(key) != null
    override fun put(key: String, value: LyricsResult): LyricsResult? = if (valid(value)) super.put(key,value) else remove(key)
    fun prune() { entries.removeAll { !valid(it.value) } }
}

fun derivedProvenance(inputs: List<LyricsResult>): LyricsProvenance? =
    if (inputs.any { it.spicyDerived() && it.provenance == null }) LyricsProvenance(0,0,-1)
    else LyricsProvenance.combine(inputs.mapNotNull { it.provenance })

/** A derived cache value cannot outlive its input, including a translation-only/romanization-only entry. */
data class RetainedTranslation<T>(val value: T, val provenance: LyricsProvenance?) {
    fun retained(now: Long, generation: Long, days: Int) = provenance?.valid(now,generation,days) != false
}

fun widgetLyricsDeadline(result: LyricsResult, now: Long): Long =
    result.provenance?.let { minOf(it.expiresAtMs, it.fetchedAtMs + 7 * LyricsProvenance.DAY) }
        ?: (now + 7 * LyricsProvenance.DAY)


fun nextWidgetDeadline(previousSong: String?, previousDeadline: Long, song: String, proposed: Long): Long =
    if (previousSong == song && previousDeadline > 0) minOf(previousDeadline,proposed) else proposed


private fun Credit.hasSpicySource(): Boolean = source == "spicy_lyrics" || additional.any { it.hasSpicySource() }
