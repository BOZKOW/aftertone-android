package io.github.bozkow.vibevisualizer.core

/** A bounded monotonic sliding window; rejected calls do not extend the cooldown. */
internal class RequestGate(private val capacity: Int, private val windowMs: Long) {
    init { require(capacity > 0 && windowMs > 0) }
    private val accepted = java.util.ArrayDeque<Long>()
    @Synchronized fun count(now: Long): Int {
        while (accepted.isNotEmpty() && now - accepted.first >= windowMs) accepted.removeFirst()
        return accepted.size
    }
    @Synchronized fun waitMs(now: Long, record: Boolean = true, reserve: Int = 0): Long {
        while (accepted.isNotEmpty() && now - accepted.first >= windowMs) accepted.removeFirst()
        require(reserve in 0 until capacity)
        if (accepted.size >= capacity - reserve) return (windowMs - (now - accepted.first)).coerceAtLeast(1)
        if (record) accepted.addLast(now)
        return 0
    }
}

/** Lower-priority discovery must not spend the preferred source/Canvas allowance. */
internal enum class RequestPriority(val globalReserve: Int, val hostReserve: Int) {
    PRIMARY(0, 0), AVATAR(20, 5), FALLBACK(40, 10), SPECULATIVE(60, 15);

    companion object {
        fun select(speculative: Boolean, primary: Boolean, service: String?): RequestPriority = when {
            speculative -> SPECULATIVE
            primary || service in setOf("canvas", "artwork", "appconfig") -> PRIMARY
            service == "avatar" -> AVATAR
            service != null -> FALLBACK
            else -> SPECULATIVE
        }
    }
}
