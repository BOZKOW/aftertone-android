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
